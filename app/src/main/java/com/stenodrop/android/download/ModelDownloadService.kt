package com.stenodrop.android.download

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.stenodrop.android.MainActivity
import com.stenodrop.android.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Runs the one-time setup download as a foreground service instead of a
 * plain ViewModel coroutine.
 *
 * Real devices reported "Download failed: Software caused connection abort"
 * partway through the ~466 MB download — Android's background network
 * restrictions killing the socket because the app wasn't considered
 * foreground-important enough. [ModelDownloader] now resumes instead of
 * restarting from zero, but a foreground service also makes the OS far less
 * likely to kill the connection in the first place, exactly like
 * [com.stenodrop.android.transcribe.TranscriptionService] already does for
 * the transcription queue (spec AC 6).
 *
 * Progress is exposed via a process-wide [StateFlow] rather than a bound
 * Binder — simpler, and correct here because the Service and the
 * ViewModel that observes it always run in the same process.
 */
class ModelDownloadService : Service() {

    private val serviceJob = SupervisorJob()
    private val scope = CoroutineScope(Dispatchers.Default + serviceJob)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, buildNotification(0, 0))

        val downloader = ModelDownloader(filesDir)
        scope.launch {
            downloader.download { progress ->
                _progress.value = progress
                when (progress) {
                    is DownloadProgress.InProgress ->
                        updateNotification(progress.bytesRead, progress.totalBytes)
                    is DownloadProgress.Done, is DownloadProgress.Failed -> {
                        stopForeground(STOP_FOREGROUND_DETACH)
                        stopSelf()
                    }
                }
            }
        }

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceJob.cancel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Setup progress",
                NotificationManager.IMPORTANCE_LOW,
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(bytesRead: Long, totalBytes: Long): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val percent = if (totalBytes > 0) (bytesRead * 100 / totalBytes).toInt() else 0

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Setting up StenoDrop")
            .setContentText(if (totalBytes > 0) "Downloading voice recognition software — $percent%" else "Starting…")
            .setSmallIcon(R.drawable.ic_notification)
            .setOngoing(true)
            .setProgress(100, percent, totalBytes <= 0)
            .setContentIntent(openIntent)
            .build()
    }

    private fun updateNotification(bytesRead: Long, totalBytes: Long) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification(bytesRead, totalBytes))
    }

    companion object {
        private val _progress = MutableStateFlow<DownloadProgress?>(null)
        val progress: StateFlow<DownloadProgress?> get() = _progress

        private const val CHANNEL_ID = "model_download_progress"
        private const val NOTIFICATION_ID = 2001
    }
}

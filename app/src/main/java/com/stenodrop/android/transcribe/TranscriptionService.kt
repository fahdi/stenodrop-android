package com.stenodrop.android.transcribe

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.stenodrop.android.MainActivity
import com.stenodrop.android.R
import com.stenodrop.android.ingest.FolderIngest
import com.stenodrop.android.queue.JobStatus
import com.stenodrop.android.queue.QueueAction
import com.stenodrop.android.queue.QueueState
import com.stenodrop.android.queue.TranscriptionJob
import com.stenodrop.android.queue.reduce
import com.stenodrop.android.settings.SettingsRepository
import com.stenodrop.whisper.WhisperContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File

/**
 * Foreground service that runs the batch queue sequentially so a multi-file
 * job survives the screen turning off / app backgrounding (spec AC 6:
 * "batch of 10 files completes with screen off").
 */
class TranscriptionService : Service() {

    private val serviceJob = SupervisorJob()
    private val scope = CoroutineScope(Dispatchers.Default + serviceJob)

    private val _queueState = MutableStateFlow(QueueState())
    val queueState: StateFlow<QueueState> get() = _queueState

    private var whisperContext: WhisperContext? = null
    private val binder = LocalBinder()

    inner class LocalBinder : android.os.Binder() {
        fun service(): TranscriptionService = this@TranscriptionService
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val treeUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent?.getParcelableExtra(EXTRA_TREE_URI, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra(EXTRA_TREE_URI)
        }
        startForeground(NOTIFICATION_ID, buildNotification(0, 0))

        if (treeUri != null) {
            scope.launch { runBatch(treeUri) }
        }

        return START_NOT_STICKY
    }

    private suspend fun runBatch(treeUri: Uri) {
        val ingested = FolderIngest.scan(this, treeUri)
        val settings = SettingsRepository(this).settings.first()

        _queueState.value = reduce(
            _queueState.value,
            QueueAction.AddJobs(ingested.map { it.job }),
        )

        val modelFile = File(filesDir, "ggml-small.bin")
        val whisper = whisperContext
            ?: WhisperContext.createContextFromFile(modelFile.absolutePath).also { whisperContext = it }
        val engine = TranscriptionEngine(this, whisper)

        var completed = 0
        for (file in ingested) {
            _queueState.value = reduce(_queueState.value, QueueAction.StartNext)
            updateNotification(completed, ingested.size, file.job.displayName)

            try {
                val result = engine.transcribe(file, settings.language, settings.translate)
                _queueState.value = reduce(
                    _queueState.value,
                    QueueAction.Complete(
                        id = file.job.id,
                        savedFileName = result.savedFile.name ?: file.outputName,
                        savedFileUri = result.savedFile.uri.toString(),
                    ),
                )
            } catch (e: Exception) {
                _queueState.value = reduce(
                    _queueState.value,
                    QueueAction.Fail(file.job.id, e.message ?: "Unknown error"),
                )
            }
            completed++
            updateNotification(completed, ingested.size, null)
        }

        stopForeground(STOP_FOREGROUND_DETACH)
        stopSelf()
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceJob.cancel()
        scope.launch(Dispatchers.Default) { whisperContext?.release() }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Transcription progress",
                NotificationManager.IMPORTANCE_LOW,
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(completed: Int, total: Int, currentFile: String? = null): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )

        val contentText = if (total > 0) {
            "Transcribing $completed/$total" + (currentFile?.let { ": $it" } ?: "")
        } else {
            "Preparing batch..."
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("StenoDrop")
            .setContentText(contentText)
            .setSmallIcon(R.drawable.ic_notification)
            .setOngoing(true)
            .setProgress(total, completed, total == 0)
            .setContentIntent(openIntent)
            .build()
    }

    private fun updateNotification(completed: Int, total: Int, currentFile: String?) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification(completed, total, currentFile))
    }

    companion object {
        const val EXTRA_TREE_URI = "tree_uri"
        private const val CHANNEL_ID = "transcription_progress"
        private const val NOTIFICATION_ID = 1001
    }
}

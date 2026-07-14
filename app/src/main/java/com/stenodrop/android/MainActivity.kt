package com.stenodrop.android

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.net.Uri
import android.os.Bundle
import android.os.IBinder
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import com.stenodrop.android.ingest.FolderIngest
import com.stenodrop.android.queue.JobStatus
import com.stenodrop.android.queue.QueueState
import com.stenodrop.android.queue.TranscriptionJob
import com.stenodrop.android.transcribe.TranscriptionService
import com.stenodrop.android.ui.screens.QueueScreen
import com.stenodrop.android.ui.screens.SetupScreen
import com.stenodrop.android.ui.screens.SetupUiState
import com.stenodrop.android.ui.screens.TranscriptScreen
import com.stenodrop.android.ui.theme.StenoDropTheme
import kotlinx.coroutines.launch

private sealed class Screen {
    data object Setup : Screen()
    data object Queue : Screen()
    data class Transcript(val fileName: String, val text: String) : Screen()
}

class MainActivity : ComponentActivity() {

    private val viewModel: AppViewModel by viewModels()

    private var boundService: TranscriptionService? = null
    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            val service = (binder as? TranscriptionService.LocalBinder)?.service() ?: return
            boundService = service
            lifecycleScope.launch {
                service.queueState.collect { state -> viewModel.updateQueueState(state) }
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            boundService = null
        }
    }

    private val pickFolderLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri: Uri? ->
        if (uri != null) {
            FolderIngest.takePersistablePermission(this, uri)
            val ingested = FolderIngest.scan(this, uri)
            viewModel.updateQueueJobs(ingested.map { it.job })

            val serviceIntent = Intent(this, TranscriptionService::class.java)
                .putExtra(TranscriptionService.EXTRA_TREE_URI, uri)
            startForegroundService(serviceIntent)
            bindService(serviceIntent, serviceConnection, Context.BIND_AUTO_CREATE)
        }
    }

    private val pickFilesLauncher = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            val jobs = uris.map { uri ->
                TranscriptionJob(id = uri.toString(), displayName = uri.lastPathSegment ?: "audio")
            }
            viewModel.updateQueueJobs(jobs)
            // Individual-file picks are ingested directly by the service in a
            // follow-up pass; the MVP's primary flow is folder ingest (#5).
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            StenoDropTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AppRoot()
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (boundService != null) {
            unbindService(serviceConnection)
            boundService = null
        }
    }

    private fun readTranscript(uriString: String): String = try {
        contentResolver.openInputStream(Uri.parse(uriString))
            ?.bufferedReader(Charsets.UTF_8)
            ?.use { it.readText() }
            ?: "(could not read transcript)"
    } catch (e: Exception) {
        "(could not read transcript: ${e.message})"
    }

    @androidx.compose.runtime.Composable
    private fun AppRoot() {
        val setupState by viewModel.setupState.collectAsState()
        val queueState by viewModel.queueState.collectAsState()
        val settings by viewModel.settings.collectAsState()

        var screen by remember { mutableStateOf<Screen>(Screen.Setup) }

        LaunchedEffect(setupState) {
            if (setupState is SetupUiState.Ready && screen is Screen.Setup) {
                screen = Screen.Queue
            }
        }

        when (val current = screen) {
            is Screen.Setup -> SetupScreen(
                state = setupState,
                onDownloadClick = { viewModel.startDownload() },
            )

            is Screen.Queue -> QueueScreen(
                jobs = queueState.jobs,
                language = settings.language,
                translate = settings.translate,
                onPickFiles = { pickFilesLauncher.launch(arrayOf("audio/*")) },
                onPickFolder = { pickFolderLauncher.launch(null) },
                onLanguageChange = { viewModel.setLanguage(it) },
                onTranslateChange = { viewModel.setTranslate(it) },
                onJobClick = { job ->
                    val status = job.status
                    if (status is JobStatus.Done) {
                        val text = status.savedFileUri?.let { readTranscript(it) }
                            ?: "(transcript unavailable -- saved as ${status.savedFileName})"
                        screen = Screen.Transcript(job.displayName, text)
                    }
                },
            )

            is Screen.Transcript -> {
                val context = LocalContext.current
                val clipboard = LocalClipboardManager.current
                TranscriptScreen(
                    fileName = current.fileName,
                    text = current.text,
                    onCopy = { clipboard.setText(AnnotatedString(current.text)) },
                    onShare = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, current.text)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, current.fileName))
                    },
                )
            }
        }
    }
}

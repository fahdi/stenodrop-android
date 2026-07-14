package com.stenodrop.android

import android.app.Application
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.stenodrop.android.download.DownloadProgress
import com.stenodrop.android.download.ModelDownloadService
import com.stenodrop.android.download.ModelDownloader
import com.stenodrop.android.queue.QueueState
import com.stenodrop.android.queue.TranscriptionJob
import com.stenodrop.android.settings.SettingsRepository
import com.stenodrop.android.settings.TranscriptionSettings
import com.stenodrop.android.ui.screens.SetupUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val downloader = ModelDownloader(application.filesDir)
    private val settingsRepository = SettingsRepository(application)

    private val _setupState = MutableStateFlow<SetupUiState>(
        if (downloader.isModelReady()) SetupUiState.Ready else SetupUiState.NeedsDownload
    )
    val setupState: StateFlow<SetupUiState> = _setupState.asStateFlow()

    private val _queueState = MutableStateFlow(QueueState())
    val queueState: StateFlow<QueueState> = _queueState.asStateFlow()

    private val _settings = MutableStateFlow(TranscriptionSettings())
    val settings: StateFlow<TranscriptionSettings> = _settings.asStateFlow()

    init {
        viewModelScope.launch {
            settingsRepository.settings.collect { _settings.value = it }
        }
        // The download itself runs in ModelDownloadService (a foreground
        // service — real devices kill a plain background socket mid-transfer
        // with "Software caused connection abort"); this just mirrors its
        // progress into UI state.
        viewModelScope.launch {
            ModelDownloadService.progress.collect { progress ->
                if (progress != null) {
                    _setupState.value = when (progress) {
                        is DownloadProgress.InProgress ->
                            SetupUiState.Downloading(progress.bytesRead, progress.totalBytes)
                        is DownloadProgress.Done -> SetupUiState.Ready
                        is DownloadProgress.Failed -> SetupUiState.Failed(progress.reason)
                    }
                }
            }
        }
    }

    fun startDownload() {
        ContextCompat.startForegroundService(
            getApplication(),
            Intent(getApplication(), ModelDownloadService::class.java),
        )
    }

    fun setLanguage(language: String) {
        viewModelScope.launch { settingsRepository.setLanguage(language) }
    }

    fun setTranslate(translate: Boolean) {
        viewModelScope.launch { settingsRepository.setTranslate(translate) }
    }

    fun updateQueueJobs(jobs: List<TranscriptionJob>) {
        _queueState.value = _queueState.value.copy(jobs = jobs)
    }

    /** Mirrors the bound TranscriptionService's live queue state (job status updates as the batch runs). */
    fun updateQueueState(state: QueueState) {
        _queueState.value = state
    }
}

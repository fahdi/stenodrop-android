package com.stenodrop.android.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

sealed class SetupUiState {
    data object NeedsDownload : SetupUiState()
    data class Downloading(val bytesRead: Long, val totalBytes: Long) : SetupUiState()
    data class Failed(val reason: String) : SetupUiState()
    data object Ready : SetupUiState()
}

/**
 * Gates the app until the whisper model is present and valid. Mirrors the
 * desktop app's setup flow: explanation + Download button with progress.
 */
@Composable
fun SetupScreen(
    state: SetupUiState,
    onDownloadClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SetupIllustration(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .padding(bottom = 24.dp),
            animate = state is SetupUiState.NeedsDownload || state is SetupUiState.Downloading,
        )

        Text(
            text = "StenoDrop needs to set up its voice recognition software once (about " +
                "466 MB). After that, everything works completely offline — no internet needed.",
            style = MaterialTheme.typography.bodyLarge,
        )

        androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 24.dp))

        when (state) {
            is SetupUiState.NeedsDownload -> {
                Button(onClick = onDownloadClick) {
                    Text("Download & Set Up")
                }
            }

            is SetupUiState.Downloading -> {
                val fraction = if (state.totalBytes > 0) {
                    (state.bytesRead.toFloat() / state.totalBytes.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
                Column(modifier = Modifier.fillMaxWidth()) {
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = "${(fraction * 100).toInt()}%",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }

            is SetupUiState.Failed -> {
                Text(
                    text = "Setup was interrupted: ${state.reason}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                Text(
                    text = "No progress was lost — tap Retry to pick up where it left off.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 4.dp),
                )
                androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 12.dp))
                Button(onClick = onDownloadClick) {
                    Text("Retry")
                }
            }

            is SetupUiState.Ready -> {
                Text("Setup complete — ready to transcribe.", style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

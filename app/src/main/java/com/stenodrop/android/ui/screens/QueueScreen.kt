package com.stenodrop.android.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.stenodrop.android.queue.JobStatus
import com.stenodrop.android.queue.TranscriptionJob
import com.stenodrop.android.settings.SUPPORTED_LANGUAGES

/** Home/Queue screen: pick files/folder, job list with per-row status, language + translate controls. */
@Composable
fun QueueScreen(
    jobs: List<TranscriptionJob>,
    language: String,
    translate: Boolean,
    onPickFiles: () -> Unit,
    onPickFolder: () -> Unit,
    onLanguageChange: (String) -> Unit,
    onTranslateChange: (Boolean) -> Unit,
    onJobClick: (TranscriptionJob) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize().padding(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(onClick = onPickFiles) { Text("Pick files") }
            OutlinedButton(onClick = onPickFolder) { Text("Pick folder") }
        }

        androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 16.dp))

        LanguageAndTranslateRow(
            language = language,
            translate = translate,
            onLanguageChange = onLanguageChange,
            onTranslateChange = onTranslateChange,
        )

        androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 16.dp))

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(jobs, key = { it.id }) { job ->
                JobRow(job = job, onClick = { onJobClick(job) })
            }
        }
    }
}

@Composable
private fun LanguageAndTranslateRow(
    language: String,
    translate: Boolean,
    onLanguageChange: (String) -> Unit,
    onTranslateChange: (Boolean) -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val currentLabel = SUPPORTED_LANGUAGES.firstOrNull { it.first == language }?.second ?: language

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            OutlinedButton(onClick = { menuExpanded = true }) {
                Text(currentLabel)
            }
            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                SUPPORTED_LANGUAGES.forEach { (code, label) ->
                    DropdownMenuItem(
                        text = { Text(label) },
                        onClick = {
                            onLanguageChange(code)
                            menuExpanded = false
                        },
                    )
                }
            }
        }

        Row {
            Text("Translate to English", modifier = Modifier.padding(end = 8.dp))
            Switch(checked = translate, onCheckedChange = onTranslateChange)
        }
    }
}

@Composable
private fun JobRow(job: TranscriptionJob, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(job.displayName, style = MaterialTheme.typography.bodyLarge)
                Text(statusLabel(job.status), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }

    if (job.status is JobStatus.Done) {
        // Rows for completed jobs are tappable to open the transcript view.
        Row(modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onClick, modifier = Modifier.padding(start = 12.dp, bottom = 8.dp)) {
                Text("View transcript")
            }
        }
    }
}

private fun statusLabel(status: JobStatus): String = when (status) {
    is JobStatus.Queued -> "Queued"
    is JobStatus.Transcribing -> "Transcribing…"
    is JobStatus.Done -> "Done — saved as ${status.savedFileName}"
    is JobStatus.Failed -> "Failed — ${status.reason}"
}

package com.stenodrop.android.transcribe

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.stenodrop.android.decode.AudioDecoder
import com.stenodrop.android.guard.shouldForceUrduRerun
import com.stenodrop.android.ingest.IngestedFile
import com.stenodrop.whisper.WhisperContext

/** Result of transcribing one file: the produced text and the .txt DocumentFile it was saved to. */
data class TranscriptionResult(val text: String, val savedFile: DocumentFile)

/**
 * Ties together decode (#4) -> whisper JNI (#2) -> language guard (#6) ->
 * SAF write-beside-source (#5) for a single ingested file.
 */
class TranscriptionEngine(
    private val context: Context,
    private val whisper: WhisperContext,
) {
    suspend fun transcribe(
        file: IngestedFile,
        language: String,
        translate: Boolean,
    ): TranscriptionResult {
        val pfd = context.contentResolver.openFileDescriptor(file.source.uri, "r")
            ?: error("Could not open ${file.source.uri}")

        val pcm = pfd.use { AudioDecoder.decodeToMono16kFloat(it.fileDescriptor) }

        var text = whisper.transcribe(pcm, language = language, translate = translate)

        if (shouldForceUrduRerun(language, translate, text)) {
            text = whisper.transcribe(pcm, language = "ur", translate = translate)
        }

        val outFile = file.parentFolder.createFile("text/plain", file.outputName)
            ?: error("Could not create output file ${file.outputName}")

        context.contentResolver.openOutputStream(outFile.uri)?.use { stream ->
            stream.write(text.toByteArray(Charsets.UTF_8))
        } ?: error("Could not open output stream for ${outFile.uri}")

        return TranscriptionResult(text, outFile)
    }
}

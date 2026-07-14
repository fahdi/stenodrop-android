package com.stenodrop.android.download

import com.stenodrop.android.model.ModelValidationResult
import com.stenodrop.android.model.validateDownload
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Where the ggml-small model lives upstream. */
const val MODEL_DOWNLOAD_URL =
    "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-small.bin"

const val MODEL_FILE_NAME = "ggml-small.bin"

sealed class DownloadProgress {
    data class InProgress(val bytesRead: Long, val totalBytes: Long) : DownloadProgress()
    data class Done(val file: File) : DownloadProgress()
    data class Failed(val reason: String) : DownloadProgress()
}

/**
 * Downloads the ggml-small model to [destinationDir]/[MODEL_FILE_NAME],
 * reporting progress via [onProgress], and validates the result against the
 * same HTTP-status/size rules unit-tested in ModelValidationTest.
 *
 * Writes to a `.part` temp file first. Real devices routinely kill the
 * socket mid-transfer with `SocketException: Software caused connection
 * abort` (background network restrictions) — the confirmed customer-facing
 * failure this class defends against. Rather than discarding progress on
 * every interruption, a partial `.part` file is resumed with an HTTP
 * `Range` request (the upstream CDN advertises `Accept-Ranges: bytes`);
 * only a server that can't or won't honor the range forces a clean restart.
 */
class ModelDownloader(
    private val destinationDir: File,
    private val urlProvider: () -> URL = { URL(MODEL_DOWNLOAD_URL) },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val maxAttempts: Int = 4,
    private val validator: (Int, Long) -> ModelValidationResult = ::validateDownload,
) {
    fun modelFile(): File = File(destinationDir, MODEL_FILE_NAME)

    private fun partFile(): File = File(destinationDir, "$MODEL_FILE_NAME.part")

    fun isModelReady(): Boolean {
        val file = modelFile()
        return file.exists() &&
            validateDownload(httpStatus = 200, byteSize = file.length()) == ModelValidationResult.Valid
    }

    /**
     * Runs entirely on [ioDispatcher]. This must never run on the caller's
     * dispatcher: launched from `viewModelScope.launch { }` (Main), the
     * blocking HttpURLConnection calls below throw
     * `NetworkOnMainThreadException` on every real device — an exception
     * with a *null* message, which used to surface to users as the opaque
     * "Unknown download error".
     */
    suspend fun download(onProgress: (DownloadProgress) -> Unit): Unit = withContext(ioDispatcher) {
        destinationDir.mkdirs()
        val tempFile = partFile()
        var lastFailureReason = "Unknown download error"

        for (attempt in 1..maxAttempts) {
            val existingBytes = if (tempFile.exists()) tempFile.length() else 0L
            var connection: HttpURLConnection? = null
            var succeeded = false

            try {
                connection = (urlProvider().openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 15_000
                    readTimeout = 45_000
                    if (existingBytes > 0) setRequestProperty("Range", "bytes=$existingBytes-")
                }
                val status = connection.responseCode
                val isResuming = existingBytes > 0 && status == HttpURLConnection.HTTP_PARTIAL

                // Requested a range but the server doesn't support it (plain 200):
                // the bytes we have can't be trusted to align with a full response.
                if (existingBytes > 0 && !isResuming) {
                    tempFile.delete()
                }

                if (status != HttpURLConnection.HTTP_OK && status != HttpURLConnection.HTTP_PARTIAL) {
                    lastFailureReason = "Download failed: HTTP $status"
                } else {
                    val startingBytes = if (isResuming) existingBytes else 0L
                    val expectedTotal = connection.contentLengthLong
                    val totalBytes = if (expectedTotal >= 0) startingBytes + expectedTotal else -1L

                    var bytesRead = startingBytes
                    connection.inputStream.use { input ->
                        FileOutputStream(tempFile, isResuming).use { output ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                val n = input.read(buffer)
                                if (n < 0) break
                                output.write(buffer, 0, n)
                                bytesRead += n
                                onProgress(DownloadProgress.InProgress(bytesRead, totalBytes))
                            }
                        }
                    }

                    // Some real devices end the stream early with no exception at all
                    // (silent truncation) — the same "connection abort" symptom, just
                    // without Java surfacing it as one. Treat a short transfer the same
                    // as a thrown error: keep the bytes, resume on the next attempt.
                    if (totalBytes >= 0 && bytesRead < totalBytes) {
                        lastFailureReason = "Connection closed early: got $bytesRead of $totalBytes bytes"
                    } else {
                        when (val validation = validator(status, tempFile.length())) {
                            is ModelValidationResult.Valid -> {
                                val finalFile = modelFile()
                                if (finalFile.exists()) finalFile.delete()
                                tempFile.renameTo(finalFile)
                                onProgress(DownloadProgress.Done(finalFile))
                                succeeded = true
                            }
                            is ModelValidationResult.Invalid.BadHttpStatus ->
                                lastFailureReason = "Download failed: HTTP ${validation.status}"
                            is ModelValidationResult.Invalid.TooSmall ->
                                // A genuinely short/corrupt transfer, not a network exception.
                                // Keep the bytes — the next attempt's Range request will try
                                // to extend them rather than starting over.
                                lastFailureReason = "Download incomplete: only ${validation.byteSize} bytes"
                        }
                    }
                }
            } catch (e: Exception) {
                // Preserve tempFile on transient errors (aborted connection, timeout,
                // DNS hiccup, etc.) so the next attempt — or a user-tapped Retry —
                // resumes instead of re-downloading everything from zero.
                lastFailureReason = e.message ?: e.javaClass.simpleName
            } finally {
                connection?.disconnect()
            }

            if (succeeded) return@withContext
        }

        onProgress(DownloadProgress.Failed(lastFailureReason))
    }
}

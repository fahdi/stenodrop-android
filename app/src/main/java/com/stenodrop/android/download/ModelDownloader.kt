package com.stenodrop.android.download

import com.stenodrop.android.model.ModelValidationResult
import com.stenodrop.android.model.validateDownload
import java.io.File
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
 * Writes to a `.part` temp file first so a killed/backgrounded download never
 * leaves a corrupt file at the final path that Setup would mistake for a
 * ready model.
 */
class ModelDownloader(
    private val destinationDir: File,
    private val urlProvider: () -> URL = { URL(MODEL_DOWNLOAD_URL) },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    fun modelFile(): File = File(destinationDir, MODEL_FILE_NAME)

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
        val tempFile = File(destinationDir, "$MODEL_FILE_NAME.part")
        var connection: HttpURLConnection? = null
        try {
            connection = (urlProvider().openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 15_000
                readTimeout = 30_000
            }
            val status = connection.responseCode
            val totalBytes = connection.contentLengthLong

            if (status != 200) {
                onProgress(DownloadProgress.Failed("Download failed: HTTP $status"))
                return@withContext
            }

            destinationDir.mkdirs()
            connection.inputStream.use { input ->
                tempFile.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var bytesRead = 0L
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        bytesRead += n
                        onProgress(DownloadProgress.InProgress(bytesRead, totalBytes))
                    }
                }
            }

            val validation = validateDownload(httpStatus = status, byteSize = tempFile.length())
            when (validation) {
                is ModelValidationResult.Valid -> {
                    val finalFile = modelFile()
                    if (finalFile.exists()) finalFile.delete()
                    tempFile.renameTo(finalFile)
                    onProgress(DownloadProgress.Done(finalFile))
                }
                is ModelValidationResult.Invalid.BadHttpStatus -> {
                    tempFile.delete()
                    onProgress(DownloadProgress.Failed("Download failed: HTTP ${validation.status}"))
                }
                is ModelValidationResult.Invalid.TooSmall -> {
                    tempFile.delete()
                    onProgress(DownloadProgress.Failed("Download incomplete: only ${validation.byteSize} bytes"))
                }
            }
        } catch (e: Exception) {
            tempFile.delete()
            // Some exceptions (NetworkOnMainThreadException, InterruptedIOException)
            // carry a null message by design — name the type so a failure is never
            // reported as a bare "Unknown download error".
            onProgress(DownloadProgress.Failed(e.message ?: e.javaClass.simpleName))
        } finally {
            connection?.disconnect()
        }
    }
}

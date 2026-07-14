package com.stenodrop.android.download

import java.io.BufferedOutputStream
import java.net.ServerSocket
import java.net.URL
import java.nio.charset.StandardCharsets
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Regression coverage for the real on-device failure ("Download failed:
 * Unknown download error"): [ModelDownloader.download] used to perform its
 * blocking HttpURLConnection I/O directly on whatever dispatcher the caller
 * happened to be on. Called from `viewModelScope.launch { }` (Main), every
 * real device throws `android.os.NetworkOnMainThreadException` — which has
 * a *null* message, so the catch-all fell back to the opaque generic string.
 */
class ModelDownloaderTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    /** Wraps a real dispatcher but records whether it was ever asked to run work. */
    private class RecordingDispatcher(private val delegate: CoroutineDispatcher) : CoroutineDispatcher() {
        var dispatchCount = 0
            private set

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            dispatchCount++
            delegate.dispatch(context, block)
        }
    }

    @Test
    fun `download body runs on the injected IO dispatcher, never on the caller's dispatcher`() = runTest {
        val recording = RecordingDispatcher(Dispatchers.IO)
        val downloader = ModelDownloader(
            destinationDir = tempFolder.root,
            // Loopback port with nothing listening: fails fast (connection refused),
            // no real network egress needed.
            urlProvider = { URL("http://127.0.0.1:1") },
            ioDispatcher = recording,
        )

        var lastProgress: DownloadProgress? = null
        downloader.download { lastProgress = it }

        assertTrue(
            "ModelDownloader must withContext(ioDispatcher) around its blocking I/O — " +
                "otherwise it runs on the caller's dispatcher and crashes with " +
                "NetworkOnMainThreadException (null message) on a real device.",
            recording.dispatchCount > 0,
        )
        assertTrue(
            "expected the connection-refused failure to be reported, got $lastProgress",
            lastProgress is DownloadProgress.Failed,
        )
    }

    @Test
    fun `when a failure has no message, the reason names the exception type instead of a generic string`() = runTest {
        val downloader = ModelDownloader(
            destinationDir = tempFolder.root,
            urlProvider = { throw RuntimeException() },
        )

        var lastProgress: DownloadProgress? = null
        downloader.download { lastProgress = it }

        val failed = lastProgress as DownloadProgress.Failed
        assertEquals("RuntimeException", failed.reason)
    }

    @Test
    fun `downloads bytes from a real socket and flags an undersized result as incomplete`() = runTest {
        val server = ServerSocket(0)
        val body = "not the real model, just a tiny test payload"
        val serverThread = Thread {
            server.accept().use { socket ->
                // Drain the request line/headers before writing a response.
                socket.getInputStream().bufferedReader(StandardCharsets.UTF_8).readLine()
                val out = BufferedOutputStream(socket.getOutputStream())
                val bodyBytes = body.toByteArray(StandardCharsets.UTF_8)
                out.write(
                    (
                        "HTTP/1.1 200 OK\r\n" +
                            "Content-Length: ${bodyBytes.size}\r\n" +
                            "Connection: close\r\n\r\n"
                        ).toByteArray(StandardCharsets.UTF_8),
                )
                out.write(bodyBytes)
                out.flush()
            }
        }
        serverThread.start()

        try {
            val downloader = ModelDownloader(
                destinationDir = tempFolder.root,
                urlProvider = { URL("http://127.0.0.1:${server.localPort}/") },
            )

            val progress = mutableListOf<DownloadProgress>()
            downloader.download { progress.add(it) }

            val failed = progress.last() as DownloadProgress.Failed
            assertTrue(
                "expected an incomplete-download message, got: ${failed.reason}",
                failed.reason.contains("incomplete", ignoreCase = true),
            )
            assertTrue(
                "the .part temp file must be cleaned up on failure",
                tempFolder.root.listFiles()?.none { it.name.endsWith(".part") } ?: true,
            )
        } finally {
            server.close()
            serverThread.join(2_000)
        }
    }
}

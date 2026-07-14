package com.stenodrop.android.download

import com.stenodrop.android.model.ModelValidationResult
import java.io.BufferedOutputStream
import java.io.File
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
 * Regression coverage for two real on-device failures reported by customers:
 *
 * 1. "Download failed: Unknown download error" — [ModelDownloader.download]
 *    used to perform its blocking HttpURLConnection I/O directly on whatever
 *    dispatcher the caller happened to be on. Called from
 *    `viewModelScope.launch { }` (Main), every real device throws
 *    `NetworkOnMainThreadException` — a *null*-message exception. Fixed in
 *    v0.1.1 via `withContext(ioDispatcher)`.
 *
 * 2. "Download failed: Software caused connection abort" — Android kills the
 *    socket mid-transfer (background network restriction), and every retry
 *    truncated the `.part` file and restarted the 466 MB download from zero,
 *    so it never got anywhere. The download server (confirmed via curl)
 *    supports `Accept-Ranges: bytes`, so the real fix is to actually resume
 *    from where a previous attempt left off instead of discarding it.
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

    /** Accepts any non-empty payload as "valid" so tests can use tiny bodies instead of 400MB. */
    private val alwaysValid: (Int, Long) -> ModelValidationResult = { _, byteSize ->
        if (byteSize > 0) ModelValidationResult.Valid else ModelValidationResult.Invalid.TooSmall(byteSize)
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
            maxAttempts = 1,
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
    fun `when every attempt fails with no message, the reason names the exception type`() = runTest {
        val downloader = ModelDownloader(
            destinationDir = tempFolder.root,
            urlProvider = { throw RuntimeException() },
            maxAttempts = 1,
        )

        var lastProgress: DownloadProgress? = null
        downloader.download { lastProgress = it }

        val failed = lastProgress as DownloadProgress.Failed
        assertEquals("RuntimeException", failed.reason)
    }

    /** Minimal raw-socket HTTP server for exercising the real byte-reading loop. */
    private class FakeServer(private val handler: (requestLine: String, headers: List<String>) -> ByteArray) {
        val server = ServerSocket(0)
        val port get() = server.localPort

        fun acceptOnce() {
            server.accept().use { socket ->
                val reader = socket.getInputStream().bufferedReader(StandardCharsets.UTF_8)
                val requestLine = reader.readLine() ?: ""
                val headers = generateSequence { reader.readLine() }.takeWhile { it.isNotEmpty() }.toList()
                val out = BufferedOutputStream(socket.getOutputStream())
                out.write(handler(requestLine, headers))
                out.flush()
            }
        }

        fun close() = server.close()
    }

    private fun httpResponse(status: String, headers: Map<String, String>, body: ByteArray): ByteArray {
        val head = StringBuilder("HTTP/1.1 $status\r\n")
        headers.forEach { (k, v) -> head.append("$k: $v\r\n") }
        head.append("\r\n")
        return head.toString().toByteArray(StandardCharsets.UTF_8) + body
    }

    @Test
    fun `resumes an interrupted download from the existing bytes via a Range request`() = runTest {
        val existingPrefix = "first half, already on disk. "
        val remainder = "second half, streamed by the resumed request."
        File(tempFolder.root, "$MODEL_FILE_NAME.part").writeText(existingPrefix)

        val fake = FakeServer { _, headers ->
            val rangeHeader = headers.find { it.startsWith("Range:", ignoreCase = true) }
            assertTrue("expected a Range request for the resumed bytes, got headers: $headers", rangeHeader != null)
            assertTrue(
                "expected Range to ask for bytes after the existing ${existingPrefix.length}, got: $rangeHeader",
                rangeHeader!!.contains("bytes=${existingPrefix.toByteArray(StandardCharsets.UTF_8).size}-"),
            )
            val body = remainder.toByteArray(StandardCharsets.UTF_8)
            httpResponse(
                "206 Partial Content",
                mapOf("Content-Length" to body.size.toString(), "Connection" to "close"),
                body,
            )
        }
        val thread = Thread { fake.acceptOnce() }
        thread.start()

        try {
            val downloader = ModelDownloader(
                destinationDir = tempFolder.root,
                urlProvider = { URL("http://127.0.0.1:${fake.port}/") },
                validator = alwaysValid,
            )

            val progress = mutableListOf<DownloadProgress>()
            downloader.download { progress.add(it) }

            val done = progress.last()
            assertTrue("expected Done, got $done", done is DownloadProgress.Done)
            val finalText = (done as DownloadProgress.Done).file.readText()
            assertEquals(
                "resumed download must be the existing prefix followed by the new bytes, not overwritten",
                existingPrefix + remainder,
                finalText,
            )

            val firstUpdate = progress.first { it is DownloadProgress.InProgress } as DownloadProgress.InProgress
            assertTrue(
                "progress must start counting from the already-downloaded bytes, not reset to 0",
                firstUpdate.bytesRead >= existingPrefix.toByteArray(StandardCharsets.UTF_8).size,
            )
        } finally {
            fake.close()
            thread.join(2_000)
        }
    }

    @Test
    fun `starts over when the server ignores the Range request and returns 200`() = runTest {
        val staleBytes = "stale partial bytes from a previous attempt"
        File(tempFolder.root, "$MODEL_FILE_NAME.part").writeText(staleBytes)

        val freshBody = "the complete fresh payload, sent in full because ranges aren't supported here"
        val fake = FakeServer { _, _ ->
            val body = freshBody.toByteArray(StandardCharsets.UTF_8)
            httpResponse("200 OK", mapOf("Content-Length" to body.size.toString(), "Connection" to "close"), body)
        }
        val thread = Thread { fake.acceptOnce() }
        thread.start()

        try {
            val downloader = ModelDownloader(
                destinationDir = tempFolder.root,
                urlProvider = { URL("http://127.0.0.1:${fake.port}/") },
                validator = alwaysValid,
            )

            val progress = mutableListOf<DownloadProgress>()
            downloader.download { progress.add(it) }

            val done = progress.last() as DownloadProgress.Done
            assertEquals(
                "a 200 response to a Range request means the server can't resume — " +
                    "stale bytes must be discarded, not prepended to the fresh payload",
                freshBody,
                done.file.readText(),
            )
        } finally {
            fake.close()
            thread.join(2_000)
        }
    }

    @Test
    fun `retries automatically and succeeds by resuming after a mid-stream connection abort`() = runTest {
        val firstChunk = "bytes delivered before the connection was aborted. "
        val secondChunk = "the rest of the file, delivered after resuming."

        val abortingServer = ServerSocket(0)
        val abortThread = Thread {
            abortingServer.accept().use { socket ->
                socket.getInputStream().bufferedReader(StandardCharsets.UTF_8).readLine()
                val bodyStart = firstChunk.toByteArray(StandardCharsets.UTF_8)
                val out = BufferedOutputStream(socket.getOutputStream())
                // Advertise a much larger body than we actually send, then cut the
                // connection — simulates "Software caused connection abort" mid-transfer.
                out.write(
                    httpResponse(
                        "200 OK",
                        mapOf("Content-Length" to (bodyStart.size + secondChunk.length).toString()),
                        bodyStart,
                    ),
                )
                out.flush()
                socket.close()
            }
        }
        abortThread.start()

        val resumeServer = FakeServer { _, headers ->
            assertTrue(
                "the retry must resume with a Range request using the bytes kept from the aborted attempt",
                headers.any { it.startsWith("Range:", ignoreCase = true) },
            )
            val body = secondChunk.toByteArray(StandardCharsets.UTF_8)
            httpResponse(
                "206 Partial Content",
                mapOf("Content-Length" to body.size.toString(), "Connection" to "close"),
                body,
            )
        }
        val resumeThread = Thread { resumeServer.acceptOnce() }
        resumeThread.start()

        try {
            var call = 0
            val downloader = ModelDownloader(
                destinationDir = tempFolder.root,
                urlProvider = {
                    call++
                    if (call == 1) {
                        URL("http://127.0.0.1:${abortingServer.localPort}/")
                    } else {
                        URL("http://127.0.0.1:${resumeServer.port}/")
                    }
                },
                validator = alwaysValid,
            )

            val progress = mutableListOf<DownloadProgress>()
            downloader.download { progress.add(it) }

            assertTrue(
                "a mid-stream abort must be recovered from automatically, never surfaced as a failure " +
                    "to the caller when a later attempt succeeds",
                progress.none { it is DownloadProgress.Failed },
            )
            val done = progress.last()
            assertTrue("expected Done after resuming, got $done", done is DownloadProgress.Done)
            assertEquals(firstChunk + secondChunk, (done as DownloadProgress.Done).file.readText())
        } finally {
            abortingServer.close()
            resumeServer.close()
            abortThread.join(2_000)
            resumeThread.join(2_000)
        }
    }

    @Test
    fun `gives up after the maximum attempts, reports the failure once, and preserves the partial file for a future resume`() = runTest {
        val downloader = ModelDownloader(
            destinationDir = tempFolder.root,
            urlProvider = { URL("http://127.0.0.1:1") }, // always connection-refused
            maxAttempts = 3,
        )
        File(tempFolder.root, "$MODEL_FILE_NAME.part").writeText("bytes from a previous session")

        val progress = mutableListOf<DownloadProgress>()
        downloader.download { progress.add(it) }

        assertEquals(1, progress.count { it is DownloadProgress.Failed })
        assertTrue(
            "the .part file must survive a connection failure so a later Retry can resume it",
            File(tempFolder.root, "$MODEL_FILE_NAME.part").exists(),
        )
    }
}

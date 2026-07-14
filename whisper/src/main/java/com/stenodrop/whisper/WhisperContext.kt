package com.stenodrop.whisper

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

/**
 * Wraps a loaded whisper.cpp model context. whisper.cpp is not thread-safe
 * for concurrent calls against the same context, so all work is funneled
 * through a single-thread dispatcher.
 */
class WhisperContext internal constructor(
    private var ptr: Long,
    private val native: WhisperNative,
) {

    private val scope: CoroutineScope = CoroutineScope(
        Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    )

    /**
     * Transcribe [pcm] (16kHz mono float samples in [-1, 1]) using whisper.cpp.
     *
     * @param language ISO 639-1 code (e.g. "ur", "en") or "auto" for
     *   language-detection.
     * @param translate when true, whisper translates the result to English;
     *   otherwise the transcript stays in the source language/script.
     */
    suspend fun transcribe(
        pcm: FloatArray,
        language: String,
        translate: Boolean,
        numThreads: Int = Runtime.getRuntime().availableProcessors().coerceIn(1, 4),
    ): String = withContext(scope.coroutineContext) {
        check(ptr != 0L) { "WhisperContext has been released" }
        native.fullTranscribe(ptr, numThreads, pcm, language, translate)
    }

    suspend fun release() = withContext(scope.coroutineContext) {
        if (ptr != 0L) {
            native.freeContext(ptr)
            ptr = 0
        }
    }

    companion object {
        fun createContextFromFile(filePath: String): WhisperContext {
            val ptr = WhisperLib.initContext(filePath)
            check(ptr != 0L) { "Couldn't create whisper context from $filePath" }
            return WhisperContext(ptr, WhisperLib)
        }

        fun getSystemInfo(): String = WhisperLib.getSystemInfo()
    }
}

package com.stenodrop.whisper

import android.util.Log

private const val LOG_TAG = "WhisperLib"

/**
 * Thin JNI surface. Loads the native library on first touch and exposes the
 * whisper.cpp entry points used by [WhisperContext]. Implements [WhisperNative]
 * so production code can depend on the interface while tests substitute a fake.
 */
internal object WhisperLib : WhisperNative {
    init {
        Log.d(LOG_TAG, "Loading libwhisper.so")
        System.loadLibrary("whisper")
    }

    external override fun initContext(modelPath: String): Long
    external override fun freeContext(contextPtr: Long)
    external override fun fullTranscribe(
        contextPtr: Long,
        numThreads: Int,
        audioData: FloatArray,
        language: String,
        translate: Boolean,
    ): String
    external override fun getSystemInfo(): String
}

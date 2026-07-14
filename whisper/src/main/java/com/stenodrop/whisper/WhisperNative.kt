package com.stenodrop.whisper

/**
 * Seam between [WhisperContext]'s pure contract (thread confinement, argument
 * plumbing, release semantics) and the actual JNI call into whisper.cpp.
 * Production uses [WhisperLib]; tests substitute a fake so the contract is
 * verifiable on the JVM without loading a native library.
 */
internal interface WhisperNative {
    fun initContext(modelPath: String): Long
    fun freeContext(contextPtr: Long)
    fun fullTranscribe(
        contextPtr: Long,
        numThreads: Int,
        audioData: FloatArray,
        language: String,
        translate: Boolean,
    ): String
    fun getSystemInfo(): String
}

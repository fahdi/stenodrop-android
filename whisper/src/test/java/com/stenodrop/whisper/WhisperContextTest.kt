package com.stenodrop.whisper

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeWhisperNative(
    private val transcribeResult: String = "hello world",
) : WhisperNative {
    var freedPtr: Long? = null
    var lastNumThreads: Int? = null
    var lastAudioData: FloatArray? = null
    var lastLanguage: String? = null
    var lastTranslate: Boolean? = null
    var transcribeCallCount = 0

    override fun initContext(modelPath: String): Long = 1L

    override fun freeContext(contextPtr: Long) {
        freedPtr = contextPtr
    }

    override fun fullTranscribe(
        contextPtr: Long,
        numThreads: Int,
        audioData: FloatArray,
        language: String,
        translate: Boolean,
    ): String {
        transcribeCallCount++
        lastNumThreads = numThreads
        lastAudioData = audioData
        lastLanguage = language
        lastTranslate = translate
        return transcribeResult
    }

    override fun getSystemInfo(): String = "fake-system-info"
}

class WhisperContextTest {

    @Test
    fun `transcribe forwards pcm, language, and translate to the native layer`() = runTest {
        val native = FakeWhisperNative(transcribeResult = "salaam duniya")
        val context = WhisperContext(ptr = 42L, native = native)
        val pcm = floatArrayOf(0.1f, -0.2f, 0.3f)

        val result = context.transcribe(pcm, language = "ur", translate = false, numThreads = 2)

        assertEquals("salaam duniya", result)
        assertEquals("ur", native.lastLanguage)
        assertEquals(false, native.lastTranslate)
        assertTrue(pcm.contentEquals(native.lastAudioData))
        assertEquals(2, native.lastNumThreads)
    }

    @Test
    fun `transcribe with translate true is forwarded correctly`() = runTest {
        val native = FakeWhisperNative(transcribeResult = "hello world")
        val context = WhisperContext(ptr = 42L, native = native)

        val result = context.transcribe(floatArrayOf(0f), language = "ur", translate = true)

        assertEquals("hello world", result)
        assertEquals(true, native.lastTranslate)
    }

    @Test
    fun `transcribe defaults language to auto when requested by caller`() = runTest {
        val native = FakeWhisperNative()
        val context = WhisperContext(ptr = 1L, native = native)

        context.transcribe(floatArrayOf(0f), language = "auto", translate = false)

        assertEquals("auto", native.lastLanguage)
    }

    @Test
    fun `release frees the native context exactly once`() = runTest {
        val native = FakeWhisperNative()
        val context = WhisperContext(ptr = 7L, native = native)

        context.release()

        assertEquals(7L, native.freedPtr)
    }

    @Test
    fun `release is idempotent and does not double-free`() = runTest {
        val native = FakeWhisperNative()
        val context = WhisperContext(ptr = 7L, native = native)

        context.release()
        native.freedPtr = null // reset marker to detect a second free call
        context.release()

        assertEquals(null, native.freedPtr)
    }

    @Test(expected = IllegalStateException::class)
    fun `transcribe after release throws`() = runTest {
        val native = FakeWhisperNative()
        val context = WhisperContext(ptr = 7L, native = native)

        context.release()
        context.transcribe(floatArrayOf(0f), language = "en", translate = false)
    }

    @Test
    fun `numThreads defaults to at least one and no more than four`() = runTest {
        val native = FakeWhisperNative()
        val context = WhisperContext(ptr = 1L, native = native)

        context.transcribe(floatArrayOf(0f), language = "en", translate = false)

        val used = requireNotNull(native.lastNumThreads)
        assertTrue("expected 1..4 threads, got $used", used in 1..4)
    }
}

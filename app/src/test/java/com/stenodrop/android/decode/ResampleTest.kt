package com.stenodrop.android.decode

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ResampleTest {

    private fun assertClose(expected: Float, actual: Float, epsilon: Float = 1e-3f) {
        assertTrue("expected $expected but was $actual", abs(expected - actual) < epsilon)
    }

    @Test
    fun `stereo to mono averages channels`() {
        // 2 channels, 2 frames, already at 16kHz so no resampling needed.
        val input = floatArrayOf(
            1.0f, -1.0f, // frame 0: L=1.0, R=-1.0 -> mono 0.0
            0.5f, 0.5f,  // frame 1: L=0.5, R=0.5 -> mono 0.5
        )

        val result = toMono16kFloat(input, sourceChannels = 2, sourceSampleRate = 16_000)

        assertEquals(2, result.size)
        assertClose(0.0f, result[0])
        assertClose(0.5f, result[1])
    }

    @Test
    fun `mono passthrough at 16kHz is unchanged`() {
        val input = floatArrayOf(0.1f, 0.2f, 0.3f, -0.4f)

        val result = toMono16kFloat(input, sourceChannels = 1, sourceSampleRate = 16_000)

        assertEquals(4, result.size)
        for (i in input.indices) assertClose(input[i], result[i])
    }

    @Test
    fun `downsamples 48kHz to 16kHz at one third the length`() {
        // 48000 samples at 48kHz = 1 second -> 16000 samples at 16kHz.
        val input = FloatArray(48_000) { it / 48_000f }

        val result = toMono16kFloat(input, sourceChannels = 1, sourceSampleRate = 48_000)

        // Allow +/-1 sample for interpolation edge rounding.
        assertTrue(abs(result.size - 16_000) <= 1)
    }

    @Test
    fun `upsamples 8kHz to 16kHz at double the length`() {
        val input = FloatArray(8_000) { it / 8_000f }

        val result = toMono16kFloat(input, sourceChannels = 1, sourceSampleRate = 8_000)

        assertTrue(abs(result.size - 16_000) <= 1)
    }

    @Test
    fun `44_1kHz to 16kHz produces expected sample count`() {
        val input = FloatArray(44_100) { 0f } // 1 second of silence at 44.1kHz

        val result = toMono16kFloat(input, sourceChannels = 1, sourceSampleRate = 44_100)

        assertTrue(abs(result.size - 16_000) <= 1)
    }

    @Test
    fun `resampled values stay within source amplitude bounds`() {
        val input = FloatArray(48_000) { i -> kotlin.math.sin(2.0 * Math.PI * 440.0 * i / 48_000.0).toFloat() }

        val result = toMono16kFloat(input, sourceChannels = 1, sourceSampleRate = 48_000)

        for (sample in result) {
            assertTrue("sample $sample out of [-1.05, 1.05]", sample in -1.05f..1.05f)
        }
    }

    @Test
    fun `empty input produces empty output`() {
        val result = toMono16kFloat(FloatArray(0), sourceChannels = 1, sourceSampleRate = 16_000)
        assertEquals(0, result.size)
    }

    @Test
    fun `stereo 44_1kHz downmixes and resamples together`() {
        val frames = 44_100
        val input = FloatArray(frames * 2) { i ->
            if (i % 2 == 0) 1.0f else -1.0f // L=1.0, R=-1.0 every frame -> mono 0.0
        }

        val result = toMono16kFloat(input, sourceChannels = 2, sourceSampleRate = 44_100)

        assertTrue(abs(result.size - 16_000) <= 1)
        for (sample in result) assertClose(0.0f, sample, epsilon = 0.01f)
    }

    @Test
    fun `pcm16 to float conversion scales into -1 to 1 range`() {
        val pcm16 = shortArrayOf(Short.MIN_VALUE, 0, Short.MAX_VALUE)

        val result = pcm16ToFloat(pcm16)

        assertClose(-1.0f, result[0])
        assertClose(0.0f, result[1])
        assertClose(1.0f, result[2], epsilon = 0.001f)
    }
}

package com.stenodrop.android.decode

/** Target sample rate required by whisper.cpp. */
const val WHISPER_SAMPLE_RATE = 16_000

/**
 * Downmixes interleaved [input] (channel-interleaved, [-1, 1] float samples)
 * from [sourceChannels]/[sourceSampleRate] to mono 16kHz float via linear
 * interpolation resampling. Pure math -- no Android framework dependency --
 * so it's independently testable from the MediaCodec/MediaExtractor
 * decode pipeline that produces [input].
 */
fun toMono16kFloat(input: FloatArray, sourceChannels: Int, sourceSampleRate: Int): FloatArray {
    if (input.isEmpty()) return FloatArray(0)

    val frameCount = input.size / sourceChannels
    val mono = FloatArray(frameCount)
    for (frame in 0 until frameCount) {
        var sum = 0f
        for (ch in 0 until sourceChannels) {
            sum += input[frame * sourceChannels + ch]
        }
        mono[frame] = sum / sourceChannels
    }

    if (sourceSampleRate == WHISPER_SAMPLE_RATE) return mono

    val outLength = ((mono.size.toLong() * WHISPER_SAMPLE_RATE) / sourceSampleRate).toInt()
    if (outLength <= 0) return FloatArray(0)

    val ratio = (mono.size - 1).toDouble() / (outLength - 1).coerceAtLeast(1).toDouble()
    val out = FloatArray(outLength)
    for (i in 0 until outLength) {
        val srcPos = i * ratio
        val srcIndex = srcPos.toInt().coerceIn(0, mono.size - 1)
        val nextIndex = (srcIndex + 1).coerceAtMost(mono.size - 1)
        val frac = (srcPos - srcIndex).toFloat()
        out[i] = mono[srcIndex] * (1 - frac) + mono[nextIndex] * frac
    }
    return out
}

/** Converts signed 16-bit PCM samples to float in [-1, 1]. */
fun pcm16ToFloat(pcm16: ShortArray): FloatArray =
    FloatArray(pcm16.size) { i -> pcm16[i] / 32768f }

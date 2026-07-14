package com.stenodrop.android.decode

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.io.FileDescriptor
import java.nio.ByteBuffer
import java.nio.ByteOrder

class AudioDecodeException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Decodes a single audio file (given as an open [FileDescriptor], since SAF
 * documents don't expose a real filesystem path) into 16kHz mono float PCM
 * ready for whisper.cpp, using MediaExtractor + MediaCodec (no ffmpeg).
 *
 * Per-file failures throw [AudioDecodeException] with a message suitable for
 * surfacing in the queue UI; callers are expected to catch this per-file so a
 * single bad file doesn't stop the batch (see QueueReducer's Fail action).
 */
object AudioDecoder {

    fun decodeToMono16kFloat(fd: FileDescriptor): FloatArray {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(fd)
            val trackIndex = selectAudioTrack(extractor)
                ?: throw AudioDecodeException("No audio track found")
            extractor.selectTrack(trackIndex)
            val format = extractor.getTrackFormat(trackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME)
                ?: throw AudioDecodeException("Missing MIME type")
            val sourceSampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val sourceChannels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)

            val codec = MediaCodec.createDecoderByType(mime)
            try {
                codec.configure(format, null, null, 0)
                codec.start()

                val pcm = runDecodeLoop(codec, extractor)
                return toMono16kFloat(pcm, sourceChannels, sourceSampleRate)
            } finally {
                codec.stop()
                codec.release()
            }
        } catch (e: AudioDecodeException) {
            throw e
        } catch (e: Exception) {
            throw AudioDecodeException("Failed to decode audio: ${e.message}", e)
        } finally {
            extractor.release()
        }
    }

    private fun selectAudioTrack(extractor: MediaExtractor): Int? {
        for (i in 0 until extractor.trackCount) {
            val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith("audio/")) return i
        }
        return null
    }

    private fun runDecodeLoop(codec: MediaCodec, extractor: MediaExtractor): FloatArray {
        val bufferInfo = MediaCodec.BufferInfo()
        val outputChunks = mutableListOf<ShortArray>()
        var sawInputEof = false
        var sawOutputEof = false
        val timeoutUs = 10_000L

        while (!sawOutputEof) {
            if (!sawInputEof) {
                val inputIndex = codec.dequeueInputBuffer(timeoutUs)
                if (inputIndex >= 0) {
                    val inputBuffer = codec.getInputBuffer(inputIndex)
                        ?: throw AudioDecodeException("Null input buffer")
                    val sampleSize = extractor.readSampleData(inputBuffer, 0)
                    if (sampleSize < 0) {
                        codec.queueInputBuffer(inputIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        sawInputEof = true
                    } else {
                        codec.queueInputBuffer(inputIndex, 0, sampleSize, extractor.sampleTime, 0)
                        extractor.advance()
                    }
                }
            }

            val outputIndex = codec.dequeueOutputBuffer(bufferInfo, timeoutUs)
            if (outputIndex >= 0) {
                val outputBuffer = codec.getOutputBuffer(outputIndex)
                if (outputBuffer != null && bufferInfo.size > 0) {
                    outputBuffer.order(ByteOrder.LITTLE_ENDIAN)
                    outputBuffer.position(bufferInfo.offset)
                    outputBuffer.limit(bufferInfo.offset + bufferInfo.size)
                    val shortBuffer = outputBuffer.asShortBuffer()
                    val chunk = ShortArray(shortBuffer.remaining())
                    shortBuffer.get(chunk)
                    outputChunks.add(chunk)
                }
                codec.releaseOutputBuffer(outputIndex, false)
                if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                    sawOutputEof = true
                }
            }
        }

        val totalSamples = outputChunks.sumOf { it.size }
        val combined = ShortArray(totalSamples)
        var offset = 0
        for (chunk in outputChunks) {
            chunk.copyInto(combined, offset)
            offset += chunk.size
        }
        return pcm16ToFloat(combined)
    }
}

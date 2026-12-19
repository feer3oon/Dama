package com.dama.editor.render

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer

/**
 * Scales PCM 16-bit samples by a gain, with optional fade in / fade out.
 * Used for clip volume and for background music envelopes.
 */
class VolumeAudioProcessor(
    private val volume: Float,
    private val fadeInMs: Long = 0L,
    private val fadeOutMs: Long = 0L,
    private val totalDurationUs: Long = 0L
) : BaseAudioProcessor() {

    private var framesProcessed = 0L
    private var totalFrames = 0L

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        totalFrames = if (totalDurationUs > 0L) {
            totalDurationUs * inputAudioFormat.sampleRate / 1_000_000L
        } else 0L
        return inputAudioFormat
    }

    override fun isActive(): Boolean =
        volume != 1f || fadeInMs > 0L || fadeOutMs > 0L

    override fun queueInput(inputBuffer: ByteBuffer) {
        val bytesRemaining = inputBuffer.remaining()
        if (bytesRemaining <= 0) return
        val frameSize = inputAudioFormat.bytesPerFrame
        val frameCount = bytesRemaining / frameSize
        if (frameCount <= 0) return

        val output = replaceOutputBuffer(frameCount * frameSize)
        for (f in 0 until frameCount) {
            val gain = gainAt(framesProcessed + f)
            for (c in 0 until inputAudioFormat.channelCount) {
                val sample = inputBuffer.short
                val scaled = (sample * gain).toInt().coerceIn(-32768, 32767).toShort()
                output.putShort(scaled)
            }
        }
        output.flip()
        inputBuffer.position(inputBuffer.limit())
        framesProcessed += frameCount
    }

    private fun gainAt(frame: Long): Float {
        var gain = volume
        val sampleRate = inputAudioFormat.sampleRate
        if (fadeInMs > 0L) {
            val fadeFrames = fadeInMs * sampleRate / 1000L
            if (fadeFrames > 0L && frame < fadeFrames) {
                gain *= frame.toFloat() / fadeFrames.toFloat()
            }
        }
        if (fadeOutMs > 0L && totalFrames > 0L) {
            val fadeFrames = fadeOutMs * sampleRate / 1000L
            val start = totalFrames - fadeFrames
            if (fadeFrames > 0L && frame > start) {
                gain *= ((totalFrames - frame).toFloat() / fadeFrames.toFloat()).coerceIn(0f, 1f)
            }
        }
        return gain
    }

    override fun onQueueEndOfStream() = Unit
    override fun onFlush() {
        framesProcessed = 0L
    }

    override fun onReset() {
        framesProcessed = 0L
    }
}

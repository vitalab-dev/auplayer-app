package com.example.data.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Real-time stereo Left/Right channel balance processor for Media3 ExoPlayer.
 * [balance] ranges from -1.0f (full Left) through 0.0f (center) to +1.0f (full Right).
 */
@UnstableApi
class StereoBalanceAudioProcessor : BaseAudioProcessor() {

    @Volatile
    private var balance: Float = 0f

    fun setBalance(value: Float) {
        balance = value.coerceIn(-1f, 1f)
    }

    fun getBalance(): Float = balance

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        return if (
            inputAudioFormat.encoding == C.ENCODING_PCM_16BIT &&
            inputAudioFormat.channelCount == 2
        ) {
            inputAudioFormat
        } else {
            AudioFormat.NOT_SET
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val currentBalance = balance
        val out = replaceOutputBuffer(remaining)

        if (abs(currentBalance) < 0.005f) {
            out.put(inputBuffer)
            out.flip()
            return
        }

        val leftGain = if (currentBalance > 0f) 1f - currentBalance else 1f
        val rightGain = if (currentBalance < 0f) 1f + currentBalance else 1f

        val frames = remaining / 4
        var i = 0
        while (i < frames) {
            val leftSample = inputBuffer.short.toInt()
            val rightSample = inputBuffer.short.toInt()

            val scaledLeft = (leftSample * leftGain).roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            val scaledRight = (rightSample * rightGain).roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()

            out.putShort(scaledLeft)
            out.putShort(scaledRight)
            i++
        }

        // Copy any trailing partial bytes defensively
        while (inputBuffer.hasRemaining()) {
            out.put(inputBuffer.get())
        }
        out.flip()
    }
}

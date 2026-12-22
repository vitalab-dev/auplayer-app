package com.example.data.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object VisualizerBus {
    const val BAND_COUNT = 36
    private val zeroBands = FloatArray(BAND_COUNT)
    private val _bands = MutableStateFlow(FloatArray(BAND_COUNT))
    val bands: StateFlow<FloatArray> = _bands.asStateFlow()

    fun update(values: FloatArray) {
        _bands.value = values.copyOf()
    }

    fun clear() {
        _bands.value = zeroBands
    }
}

/**
 * Zero-permission real-time PCM spectrum analyzer placed in ExoPlayer's AudioSink pipeline.
 * Uses a continuous 512-sample sliding ring buffer, continuous log-frequency sampling up to ~12.5 kHz,
 * perceptual tilt compensation, and adaptive AGC for fluid, expressive radial spectrum animation.
 */
@UnstableApi
class SpectrumAnalyzerProcessor : BaseAudioProcessor() {

    private val fftSize = 512
    private val ringBuffer = FloatArray(fftSize)
    private var ringWriteIdx = 0
    private var ringFilled = 0

    private val real = FloatArray(fftSize)
    private val imag = FloatArray(fftSize)
    private val hann = FloatArray(fftSize) { i ->
        (0.5f * (1f - cos(2.0 * PI * i / (fftSize - 1)).toFloat()))
    }
    private val magnitudes = FloatArray(fftSize / 2)
    private val smoothedBands = FloatArray(VisualizerBus.BAND_COUNT)
    private val bandPeaks = FloatArray(VisualizerBus.BAND_COUNT) { 0.02f }
    private val frameWork = FloatArray(VisualizerBus.BAND_COUNT)
    private var adaptivePeak = 0.06f

    private val bitRev = IntArray(fftSize).also { arr ->
        val bits = 9 // log2(512)
        for (i in 0 until fftSize) {
            var rev = 0
            var x = i
            for (b in 0 until bits) {
                rev = (rev shl 1) or (x and 1)
                x = x ushr 1
            }
            arr[i] = rev
        }
    }

    // Active audible FFT range: bins 1..52% of Nyquist (skipping silent >12.5 kHz region) mapped logarithmically
    private val bandPositions: FloatArray = FloatArray(VisualizerBus.BAND_COUNT) { bandIdx ->
        val minBin = 1.0
        val maxBin = (fftSize / 2) * 0.52
        val t = bandIdx.toDouble() / (VisualizerBus.BAND_COUNT - 1).coerceAtLeast(1)
        (minBin * Math.pow(maxBin / minBin, t)).toFloat()
    }

    @Volatile
    private var lastEmitNs: Long = 0L

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        return if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT &&
            inputAudioFormat.channelCount in 1..2
        ) {
            inputAudioFormat
        } else {
            AudioFormat.NOT_SET
        }
    }

    override fun onFlush() {
        ringBuffer.fill(0f)
        ringWriteIdx = 0
        ringFilled = 0
        adaptivePeak = 0.06f
        bandPeaks.fill(0.02f)
        smoothedBands.fill(0f)
        VisualizerBus.clear()
    }

    override fun onReset() {
        ringBuffer.fill(0f)
        ringWriteIdx = 0
        ringFilled = 0
        adaptivePeak = 0.06f
        bandPeaks.fill(0.02f)
        smoothedBands.fill(0f)
        VisualizerBus.clear()
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        val bytesPerFrame = channels * 2
        val availableFrames = remaining / bytesPerFrame
        val startPos = inputBuffer.position()
        val norm = 1f / 32768f

        // Read contiguous trailing samples at 1:1 native sample rate to preserve high frequencies cleanly
        var frameIdx = max(0, availableFrames - fftSize)
        while (frameIdx < availableFrames) {
            val byteOffset = startPos + frameIdx * bytesPerFrame
            val sample = if (channels == 2) {
                val left = inputBuffer.getShort(byteOffset).toInt()
                val right = inputBuffer.getShort(byteOffset + 2).toInt()
                ((left + right) * 0.5f) * norm
            } else {
                inputBuffer.getShort(byteOffset).toFloat() * norm
            }
            ringBuffer[ringWriteIdx] = sample
            ringWriteIdx = (ringWriteIdx + 1) % fftSize
            if (ringFilled < fftSize) ringFilled++
            frameIdx++
        }

        val nowNs = System.nanoTime()
        if (ringFilled >= 128 && nowNs - lastEmitNs >= 22_000_000L) {
            lastEmitNs = nowNs
            analyzeRingBuffer()
        }

        val out = replaceOutputBuffer(remaining)
        out.put(inputBuffer)
        out.flip()
    }

    private fun analyzeRingBuffer() {
        for (i in 0 until fftSize) {
            val srcIdx = (ringWriteIdx + i) % fftSize
            val revIdx = bitRev[i]
            real[revIdx] = ringBuffer[srcIdx] * hann[i]
            imag[revIdx] = 0f
        }

        var size = 2
        while (size <= fftSize) {
            val half = size ushr 1
            val angleStep = (-2.0 * PI / size)
            for (start in 0 until fftSize step size) {
                for (k in 0 until half) {
                    val angle = angleStep * k
                    val wr = cos(angle).toFloat()
                    val wi = sin(angle).toFloat()
                    val evenIdx = start + k
                    val oddIdx = evenIdx + half
                    val tr = wr * real[oddIdx] - wi * imag[oddIdx]
                    val ti = wr * imag[oddIdx] + wi * real[oddIdx]
                    real[oddIdx] = real[evenIdx] - tr
                    imag[oddIdx] = imag[evenIdx] - ti
                    real[evenIdx] += tr
                    imag[evenIdx] += ti
                }
            }
            size = size shl 1
        }

        val magScale = 1f / (fftSize * 0.25f)
        for (bin in 1 until fftSize / 2) {
            val re = real[bin]
            val im = imag[bin]
            magnitudes[bin] = sqrt(re * re + im * im) * magScale
        }

        var frameMaxMag = 0.004f
        val maxBandIdx = VisualizerBus.BAND_COUNT - 1
        for (b in 0 until VisualizerBus.BAND_COUNT) {
            val pos = bandPositions[b]
            val lo = pos.toInt().coerceIn(1, magnitudes.lastIndex)
            val hi = min(lo + 1, magnitudes.lastIndex)
            val frac = pos - lo
            val raw = magnitudes[lo] + (magnitudes[hi] - magnitudes[lo]) * frac
            val ratio = b.toFloat() / max(1, maxBandIdx)
            // Perceptual high-frequency boost so mids and highs dance visibly alongside bass
            val weighted = raw * (1.0f + 0.9f * ratio)
            frameWork[b] = weighted
            if (weighted > frameMaxMag) frameMaxMag = weighted

            val bp = bandPeaks[b]
            bandPeaks[b] = if (weighted > bp) {
                bp * 0.60f + weighted * 0.40f
            } else {
                max(0.006f, bp * 0.992f)
            }
        }

        adaptivePeak = if (frameMaxMag > adaptivePeak) {
            adaptivePeak * 0.62f + frameMaxMag * 0.38f
        } else {
            max(0.025f, adaptivePeak * 0.985f)
        }

        for (b in 0 until VisualizerBus.BAND_COUNT) {
            val effectiveScale = max(0.008f, adaptivePeak * 0.38f + bandPeaks[b] * 0.62f)
            val rel = (frameWork[b] / effectiveScale).coerceIn(0f, 1.05f)
            val shaped = rel.coerceIn(0f, 1f).pow(0.75f)
            val prev = smoothedBands[b]
            val next = if (shaped >= prev) {
                prev + (shaped - prev) * 0.78f
            } else {
                prev * 0.72f + shaped * 0.28f
            }
            smoothedBands[b] = next.coerceIn(0f, 1f)
            frameWork[b] = smoothedBands[b]
        }

        VisualizerBus.update(frameWork)
    }
}

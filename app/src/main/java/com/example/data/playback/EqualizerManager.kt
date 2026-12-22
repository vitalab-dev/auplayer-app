package com.example.data.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer

class EqualizerManager(audioSessionId: Int) {
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null

    init {
        if (audioSessionId != 0) {
            try {
                equalizer = Equalizer(0, audioSessionId).apply { enabled = true }
                bassBoost = BassBoost(0, audioSessionId).apply { enabled = true }
            } catch (e: Exception) {
                // Audio effects not supported or unavailable on device
            }
        }
    }

    fun applyBandsDb(bandsDb: List<Float>) {
        val eq = equalizer ?: return
        try {
            val count = eq.numberOfBands.toInt()
            val range = eq.bandLevelRange
            val minMb = range[0].toInt()
            val maxMb = range[1].toInt()
            for (i in 0 until minOf(count, bandsDb.size)) {
                val millibels = (bandsDb[i] * 100f).toInt().coerceIn(minMb, maxMb).toShort()
                eq.setBandLevel(i.toShort(), millibels)
            }
        } catch (e: Exception) {
            // Ignore unsupported band update
        }
    }

    fun setBandLevel(band: Short, level: Short) {
        try {
            equalizer?.setBandLevel(band, level)
        } catch (e: Exception) {
            // Ignore
        }
    }

    fun setBassBoostStrength(strength: Short) {
        try {
            val clamped = strength.toInt().coerceIn(0, 1000).toShort()
            bassBoost?.setStrength(clamped)
        } catch (e: Exception) {
            // Ignore
        }
    }

    fun release() {
        try {
            equalizer?.release()
            bassBoost?.release()
        } catch (e: Exception) {
            // Ignore
        }
        equalizer = null
        bassBoost = null
    }
}

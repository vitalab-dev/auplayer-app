package com.example.data.audio

import android.content.Context
import android.media.MediaMetadataRetriever
import android.os.Build
import android.provider.OpenableColumns
import com.example.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

data class AudioQualityMetadata(
    val formatShort: String = "АУДИО",
    val formatDetailed: String = "—",
    val bitrate: String = "—",
    val sampleRate: String = "—",
    val bitsPerSample: String? = null,
    val bitrateKbps: Long? = null,
    val sampleRateHz: Int? = null,
    val fileSize: String = "—",
    val path: String = "—",
    val isHiRes: Boolean = false
) {
    fun compactBadge(): String {
        val sr = sampleRateHz?.takeIf { it > 0 }?.let { hz ->
            if (hz % 1000 == 0) "${hz / 1000} kHz"
            else String.format(Locale.US, "%.1f kHz", hz / 1000f)
        }
        val br = bitrateKbps?.takeIf { it > 0L }?.let { "$it kbps" }
        val isLossless = formatShort in setOf("FLAC", "WAV", "ALAC", "APE", "DSD", "AIFF")
        return if (isLossless) {
            listOfNotNull(
                formatShort,
                bitsPerSample,
                sr ?: br
            ).joinToString(" · ")
        } else {
            listOfNotNull(
                formatShort,
                br ?: sr
            ).joinToString(" · ")
        }
    }
}

object AudioFormatReader {
    suspend fun read(context: Context, song: Song): AudioQualityMetadata = withContext(Dispatchers.IO) {
        var mime: String? = null
        var bitrateBps: Long? = null
        var sampleRateHz: Int? = null
        var bitsPerSampleVal: Int? = null

        val retriever = MediaMetadataRetriever()
        runCatching {
            if (song.uri.scheme == "file" && !song.uri.path.isNullOrBlank()) {
                retriever.setDataSource(song.uri.path)
            } else {
                retriever.setDataSource(context, song.uri)
            }
            mime = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
            bitrateBps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                sampleRateHz = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull()
                bitsPerSampleVal = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE)?.toIntOrNull()
            }
        }
        runCatching { retriever.release() }

        val sizeBytes = runCatching {
            when {
                !song.filePath.isNullOrBlank() && File(song.filePath).exists() -> File(song.filePath).length()
                song.uri.scheme == "file" && !song.uri.path.isNullOrBlank() -> File(song.uri.path!!).length()
                song.uri.scheme == "content" -> {
                    context.contentResolver.query(song.uri, arrayOf(OpenableColumns.SIZE), null, null, null)
                        ?.use { c -> if (c.moveToFirst()) c.getLong(0) else null }
                        ?: context.contentResolver.openAssetFileDescriptor(song.uri, "r")?.use { it.length }
                }
                else -> null
            }
        }.getOrNull()?.takeIf { it > 0L }

        val ext = song.filePath?.substringAfterLast('.', "")?.uppercase(Locale.getDefault())
            ?.takeIf { it.length in 2..5 }
        val mimeShort = mime?.substringAfter('/')?.uppercase(Locale.getDefault())
            ?.replace("MPEG", "MP3")
            ?.replace("X-WAV", "WAV")
            ?.replace("MP4", "M4A")
            ?.replace("X-MATROSKA", "MKA")
            ?.replace("X-FLAC", "FLAC")

        val formatShort = ext ?: mimeShort ?: "АУДИО"
        val formatDetailed = when {
            ext != null && mime != null -> "$ext ($mime)"
            mimeShort != null -> mimeShort
            ext != null -> ext
            else -> "Аудио"
        }

        val retrieverBitrateKbps = bitrateBps?.takeIf { it > 0L }?.let { it / 1000L }
        val estimatedBitrateKbps = if (sizeBytes != null && song.duration > 1000L) {
            ((sizeBytes * 8.0) / (song.duration / 1000.0) / 1000.0).toLong().takeIf { it > 16L }
        } else null
        val bitrateKbps = retrieverBitrateKbps ?: estimatedBitrateKbps
        val bitrateLabel = bitrateKbps?.let { "$it кбит/с" } ?: "—"
        val sampleRateLabel = sampleRateHz?.takeIf { it > 0 }?.let { hz ->
            if (hz % 1000 == 0) {
                "${hz / 1000} кГц"
            } else {
                String.format(Locale.US, "%.1f кГц", hz / 1000f)
            }
        } ?: "—"
        val bitsLabel = bitsPerSampleVal?.takeIf { it >= 16 }?.let { "$it-bit" }
        val isLossless = formatShort in setOf("FLAC", "WAV", "ALAC", "APE", "DSD", "AIFF")
        val isHiRes = isLossless && (
            (sampleRateHz ?: 0) >= 48000 ||
                (bitsPerSampleVal ?: 0) >= 24 ||
                (bitrateKbps ?: 0L) >= 1000L
            )

        AudioQualityMetadata(
            formatShort = formatShort,
            formatDetailed = formatDetailed,
            bitrate = bitrateLabel,
            sampleRate = sampleRateLabel,
            bitsPerSample = bitsLabel,
            bitrateKbps = bitrateKbps,
            sampleRateHz = sampleRateHz,
            fileSize = sizeBytes?.let { formatFileSize(it) } ?: "—",
            path = song.filePath?.takeIf { it.isNotBlank() } ?: song.uri.toString(),
            isHiRes = isHiRes
        )
    }

    private fun formatFileSize(bytes: Long): String {
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        return when {
            mb >= 1.0 -> String.format(Locale.US, "%.2f МБ", mb)
            kb >= 1.0 -> String.format(Locale.US, "%.0f КБ", kb)
            else -> "$bytes Б"
        }
    }
}

package com.example.data.repository

import android.content.Context
import com.example.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.charset.Charset

data class LyricsLine(
    val timeMs: Long?,
    val text: String
)

data class SongLyrics(
    val lines: List<LyricsLine>,
    val isSynced: Boolean,
    val sourceLabel: String,
    val rawText: String
)

class LyricsRepository(private val appContext: Context) {

    private val lrcTagRegex = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")

    suspend fun loadLyrics(song: Song): SongLyrics? = withContext(Dispatchers.IO) {
        // 1. User-saved custom lyrics in app internal storage
        val customFile = customLyricsFile(song.id)
        if (customFile.exists() && customFile.length() > 0L) {
            val raw = runCatching { customFile.readText(Charsets.UTF_8) }.getOrNull()
            if (!raw.isNullOrBlank()) {
                return@withContext parseLyrics(raw, "Сохранённый текст")
            }
        }

        // 2. Sidecar .lrc or .txt next to audio file
        val filePath = song.filePath
        if (!filePath.isNullOrBlank()) {
            val audioFile = File(filePath)
            val baseName = audioFile.nameWithoutExtension
            val parent = audioFile.parentFile
            if (parent != null) {
                val lrcFile = File(parent, "$baseName.lrc")
                if (lrcFile.exists() && lrcFile.canRead()) {
                    val raw = runCatching { lrcFile.readText(Charsets.UTF_8) }.getOrNull()
                    if (!raw.isNullOrBlank()) {
                        return@withContext parseLyrics(raw, "Файл .lrc")
                    }
                }
                val txtFile = File(parent, "$baseName.txt")
                if (txtFile.exists() && txtFile.canRead()) {
                    val raw = runCatching { txtFile.readText(Charsets.UTF_8) }.getOrNull()
                    if (!raw.isNullOrBlank()) {
                        return@withContext parseLyrics(raw, "Файл .txt")
                    }
                }
            }
        }

        // 3. Embedded ID3v2 USLT lyrics tag (MP3)
        val embedded = readEmbeddedId3Lyrics(song)
        if (!embedded.isNullOrBlank()) {
            return@withContext parseLyrics(embedded, "Тег аудиофайла")
        }

        null
    }

    suspend fun saveCustomLyrics(songId: Long, rawText: String): SongLyrics? = withContext(Dispatchers.IO) {
        val file = customLyricsFile(songId)
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) {
            if (file.exists()) file.delete()
            return@withContext null
        }
        file.parentFile?.mkdirs()
        file.writeText(trimmed, Charsets.UTF_8)
        parseLyrics(trimmed, "Сохранённый текст")
    }

    private fun customLyricsFile(songId: Long): File {
        return File(File(appContext.filesDir, "lyrics"), "track_$songId.lrc")
    }

    private fun parseLyrics(raw: String, sourceLabel: String): SongLyrics {
        val timedLines = mutableListOf<LyricsLine>()
        val plainLines = mutableListOf<LyricsLine>()

        raw.lineSequence().forEach { originalLine ->
            val trimmed = originalLine.trim()
            if (trimmed.isEmpty()) {
                plainLines.add(LyricsLine(null, ""))
                return@forEach
            }
            val matches = lrcTagRegex.findAll(trimmed).toList()
            if (matches.isNotEmpty()) {
                val text = lrcTagRegex.replace(trimmed, "").trim()
                if (text.isNotEmpty()) {
                    matches.forEach { match ->
                        val min = match.groupValues[1].toLongOrNull() ?: 0L
                        val sec = match.groupValues[2].toLongOrNull() ?: 0L
                        val fracStr = match.groupValues[3]
                        val fracMs = when (fracStr.length) {
                            0 -> 0L
                            1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                            2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                            else -> (fracStr.take(3).toLongOrNull() ?: 0L)
                        }
                        timedLines.add(LyricsLine(min * 60_000L + sec * 1_000L + fracMs, text))
                    }
                }
            } else if (!trimmed.startsWith("[") || !trimmed.endsWith("]")) {
                plainLines.add(LyricsLine(null, trimmed))
            }
        }

        return if (timedLines.isNotEmpty()) {
            SongLyrics(
                lines = timedLines.sortedBy { it.timeMs ?: 0L },
                isSynced = true,
                sourceLabel = sourceLabel,
                rawText = raw
            )
        } else {
            val cleaned = plainLines.dropWhile { it.text.isEmpty() }.dropLastWhile { it.text.isEmpty() }
            SongLyrics(
                lines = cleaned,
                isSynced = false,
                sourceLabel = sourceLabel,
                rawText = raw
            )
        }
    }

    private fun readEmbeddedId3Lyrics(song: Song): String? {
        return runCatching {
            appContext.contentResolver.openInputStream(song.uri)?.use { stream ->
                val header = ByteArray(10)
                if (stream.read(header) != 10) return null
                if (header[0] != 'I'.code.toByte() || header[1] != 'D'.code.toByte() || header[2] != '3'.code.toByte()) {
                    return null
                }
                val majorVersion = header[3].toInt() and 0xFF
                if (majorVersion !in 3..4) return null

                val tagSize = ((header[6].toInt() and 0x7F) shl 21) or
                    ((header[7].toInt() and 0x7F) shl 14) or
                    ((header[8].toInt() and 0x7F) shl 7) or
                    (header[9].toInt() and 0x7F)
                val safeTagSize = tagSize.coerceAtMost(512 * 1024)
                val body = ByteArray(safeTagSize)
                var totalRead = 0
                while (totalRead < safeTagSize) {
                    val read = stream.read(body, totalRead, safeTagSize - totalRead)
                    if (read <= 0) break
                    totalRead += read
                }

                var offset = 0
                while (offset + 10 <= totalRead) {
                    val frameId = String(body, offset, 4, Charsets.ISO_8859_1)
                    if (frameId.all { it == '\u0000' }) break
                    val frameSize = if (majorVersion == 4) {
                        ((body[offset + 4].toInt() and 0x7F) shl 21) or
                            ((body[offset + 5].toInt() and 0x7F) shl 14) or
                            ((body[offset + 6].toInt() and 0x7F) shl 7) or
                            (body[offset + 7].toInt() and 0x7F)
                    } else {
                        ((body[offset + 4].toInt() and 0xFF) shl 24) or
                            ((body[offset + 5].toInt() and 0xFF) shl 16) or
                            ((body[offset + 6].toInt() and 0xFF) shl 8) or
                            (body[offset + 7].toInt() and 0xFF)
                    }
                    if (frameSize <= 0 || offset + 10 + frameSize > totalRead) break

                    if (frameId == "USLT" && frameSize > 4) {
                        val contentStart = offset + 10
                        val encoding = body[contentStart].toInt() and 0xFF
                        // Skip encoding (1 byte) + language (3 bytes)
                        val textBytesStart = contentStart + 4
                        val textBytesLen = frameSize - 4
                        return decodeUslt(body, textBytesStart, textBytesLen, encoding)
                    }
                    offset += 10 + frameSize
                }
                null
            }
        }.getOrNull()
    }

    private fun decodeUslt(data: ByteArray, start: Int, length: Int, encoding: Int): String? {
        if (length <= 0) return null
        val (charset: Charset, isDoubleNull: Boolean) = when (encoding) {
            0 -> Charsets.ISO_8859_1 to false
            1 -> Charsets.UTF_16 to true
            2 -> Charsets.UTF_16BE to true
            3 -> Charsets.UTF_8 to false
            else -> Charsets.UTF_8 to false
        }
        // Skip short content descriptor terminated by null byte(s)
        var lyricsStart = start
        val end = start + length
        if (isDoubleNull) {
            while (lyricsStart + 1 < end) {
                if (data[lyricsStart].toInt() == 0 && data[lyricsStart + 1].toInt() == 0) {
                    lyricsStart += 2
                    break
                }
                lyricsStart += 2
            }
        } else {
            while (lyricsStart < end) {
                if (data[lyricsStart].toInt() == 0) {
                    lyricsStart += 1
                    break
                }
                lyricsStart += 1
            }
        }
        val effectiveStart = if (lyricsStart < end) lyricsStart else start
        return String(data, effectiveStart, end - effectiveStart, charset)
            .replace("\r\n", "\n")
            .trim()
            .takeIf { it.isNotBlank() }
    }

}

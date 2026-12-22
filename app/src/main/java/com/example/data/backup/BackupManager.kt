package com.example.data.backup

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.model.Song
import com.example.data.preference.FullSettingsSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter

data class ImportedPlaylist(
    val name: String,
    val songIds: List<Long>,
    val totalEntries: Int
)

data class ImportedFullBackup(
    val settings: FullSettingsSnapshot,
    val excludedFolders: Set<String>,
    val favoriteSongIds: List<Long>,
    val playlists: List<ImportedPlaylist>,
    val totalFavoriteEntries: Int
)

/**
 * Handles zero-permission SAF export/import for both:
 * 1) Standard `.m3u` playlists (compatible with other music players)
 * 2) Full `.json` backups (playlists, favorites, hidden folders + all app & audio settings)
 */
object BackupManager {

    private const val BACKUP_VERSION = 1

    suspend fun exportPlaylistsM3u(
        context: Context,
        uri: Uri,
        playlists: List<Pair<String, List<Long>>>,
        allSongs: List<Song>,
        favoriteIds: Set<Long>
    ): String = withContext(Dispatchers.IO) {
        val songMap = allSongs.associateBy { it.id }
        val sections = buildList {
            playlists.forEach { (name, ids) ->
                val resolved = ids.mapNotNull { songMap[it] }
                if (resolved.isNotEmpty()) add(name to resolved)
            }
            if (isEmpty() && favoriteIds.isNotEmpty()) {
                val favSongs = allSongs.filter { favoriteIds.contains(it.id) }
                if (favSongs.isNotEmpty()) add("Избранное" to favSongs)
            }
        }

        if (sections.isEmpty()) {
            return@withContext "Нет плейлистов или избранных треков для экспорта"
        }

        val sb = StringBuilder()
        sb.appendLine("#EXTM3U")
        sb.appendLine("# Exported by AuPlayer")
        var totalTracks = 0
        sections.forEach { (name, tracks) ->
            sb.appendLine("#PLAYLIST:$name")
            tracks.forEach { song ->
                val sec = (song.duration / 1000L).coerceAtLeast(0L)
                sb.appendLine("#EXTINF:$sec,${song.artist} - ${song.title}")
                sb.appendLine(song.filePath?.takeIf { it.isNotBlank() } ?: song.uri.toString())
                totalTracks++
            }
        }

        context.contentResolver.openOutputStream(uri)?.use { out ->
            OutputStreamWriter(out, Charsets.UTF_8).use { writer ->
                writer.write(sb.toString())
            }
        } ?: error("Не удалось открыть файл для записи")

        "Экспортировано плейлистов: ${sections.size} (треков: $totalTracks)"
    }

    suspend fun importPlaylistsM3u(
        context: Context,
        uri: Uri,
        allSongs: List<Song>
    ): List<ImportedPlaylist> = withContext(Dispatchers.IO) {
        val defaultName = resolveDisplayName(context, uri)
            ?.substringBeforeLast('.')
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: "Импорт M3U"

        val lines = context.contentResolver.openInputStream(uri)?.use { input ->
            BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readLines()
        } ?: error("Не удалось прочитать файл")

        val matcher = SongMatcher(allSongs)
        val result = mutableListOf<ImportedPlaylist>()
        var currentName = defaultName
        val currentIds = LinkedHashSet<Long>()
        var currentTotal = 0
        var pendingExtInf: String? = null

        fun flushSection() {
            if (currentTotal > 0) {
                result.add(
                    ImportedPlaylist(
                        name = currentName,
                        songIds = currentIds.toList(),
                        totalEntries = currentTotal
                    )
                )
            }
            currentIds.clear()
            currentTotal = 0
            pendingExtInf = null
        }

        lines.forEach { raw ->
            val line = raw.trim().removePrefix("\uFEFF")
            when {
                line.isEmpty() || line.equals("#EXTM3U", ignoreCase = true) -> Unit
                line.startsWith("#PLAYLIST:", ignoreCase = true) -> {
                    flushSection()
                    val parsed = line.substringAfter(':').trim()
                    if (parsed.isNotEmpty()) currentName = parsed
                }
                line.startsWith("#EXTINF:", ignoreCase = true) -> {
                    pendingExtInf = line.substringAfter(',', missingDelimiterValue = "").trim()
                }
                line.startsWith("#") -> Unit
                else -> {
                    currentTotal++
                    val matched = matcher.matchM3uEntry(location = line, extInf = pendingExtInf)
                    if (matched != null) {
                        currentIds.add(matched.id)
                    }
                    pendingExtInf = null
                }
            }
        }
        flushSection()
        result
    }

    suspend fun exportFullBackupJson(
        context: Context,
        uri: Uri,
        settings: FullSettingsSnapshot,
        excludedFolders: Set<String>,
        favoriteIds: Set<Long>,
        playlists: List<Pair<String, List<Long>>>,
        allSongs: List<Song>
    ): String = withContext(Dispatchers.IO) {
        val songMap = allSongs.associateBy { it.id }

        val root = JSONObject().apply {
            put("app", "AuPlayer")
            put("version", BACKUP_VERSION)
            put("exportedAt", System.currentTimeMillis())

            put("settings", JSONObject().apply {
                put("themeMode", settings.themeMode)
                put("accentColor", settings.accentColor)
                put("dynamicAccentEnabled", settings.dynamicAccentEnabled)
                put("minDurationSeconds", settings.minDurationSeconds)
                put("sortOrder", settings.sortOrder)
                put("sortAscending", settings.sortAscending)
                put("sleepFadeEnabled", settings.sleepFadeEnabled)
                put("miniPlayerSwipeEnabled", settings.miniPlayerSwipeEnabled)
                put("hapticsEnabled", settings.hapticsEnabled)
                put("skipSilenceEnabled", settings.skipSilenceEnabled)
                put("smoothFadeEnabled", settings.smoothFadeEnabled)
                put("crossfadeSeconds", settings.crossfadeSeconds)
                put("audioBalance", settings.audioBalance.toDouble())
                put("playbackSpeed", settings.playbackSpeed.toDouble())
                put("shuffleEnabled", settings.shuffleEnabled)
                put("repeatMode", settings.repeatMode)
                put("eqPresetName", settings.eqPresetName)
                put("eqBands", JSONArray().apply { settings.eqBands.forEach { put(it.toDouble()) } })
                put("bassBoost", settings.bassBoost.toDouble())
            })

            put("excludedFolders", JSONArray().apply {
                excludedFolders.sorted().forEach { put(it) }
            })

            put("favorites", JSONArray().apply {
                favoriteIds.mapNotNull { songMap[it] }.forEach { put(songToJson(it)) }
            })

            put("playlists", JSONArray().apply {
                playlists.forEach { (name, ids) ->
                    put(JSONObject().apply {
                        put("name", name)
                        put("tracks", JSONArray().apply {
                            ids.mapNotNull { songMap[it] }.forEach { put(songToJson(it)) }
                        })
                    })
                }
            })
        }

        context.contentResolver.openOutputStream(uri)?.use { out ->
            OutputStreamWriter(out, Charsets.UTF_8).use { writer ->
                writer.write(root.toString(2))
            }
        } ?: error("Не удалось открыть файл для записи")

        "Бэкап сохранён: настройки, избранное (${favoriteIds.size}), плейлисты (${playlists.size}), скрытые папки (${excludedFolders.size})"
    }

    suspend fun importFullBackupJson(
        context: Context,
        uri: Uri,
        allSongs: List<Song>
    ): ImportedFullBackup = withContext(Dispatchers.IO) {
        val raw = context.contentResolver.openInputStream(uri)?.use { input ->
            BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
        } ?: error("Не удалось прочитать файл")

        val root = JSONObject(raw)
        val settingsObj = root.optJSONObject("settings") ?: JSONObject()
        val bandsArr = settingsObj.optJSONArray("eqBands")
        val bands = if (bandsArr != null && bandsArr.length() == 5) {
            List(5) { idx -> bandsArr.optDouble(idx, 0.0).toFloat() }
        } else {
            listOf(0f, 0f, 0f, 0f, 0f)
        }

        val defaults = FullSettingsSnapshot()
        val settings = FullSettingsSnapshot(
            themeMode = settingsObj.optString("themeMode", defaults.themeMode),
            accentColor = settingsObj.optString("accentColor", defaults.accentColor),
            dynamicAccentEnabled = settingsObj.optBoolean("dynamicAccentEnabled", defaults.dynamicAccentEnabled),
            minDurationSeconds = settingsObj.optInt("minDurationSeconds", defaults.minDurationSeconds),
            sortOrder = settingsObj.optString("sortOrder", defaults.sortOrder),
            sortAscending = settingsObj.optBoolean("sortAscending", defaults.sortAscending),
            sleepFadeEnabled = settingsObj.optBoolean("sleepFadeEnabled", defaults.sleepFadeEnabled),
            miniPlayerSwipeEnabled = settingsObj.optBoolean("miniPlayerSwipeEnabled", defaults.miniPlayerSwipeEnabled),
            hapticsEnabled = settingsObj.optBoolean("hapticsEnabled", defaults.hapticsEnabled),
            skipSilenceEnabled = settingsObj.optBoolean("skipSilenceEnabled", defaults.skipSilenceEnabled),
            smoothFadeEnabled = settingsObj.optBoolean("smoothFadeEnabled", defaults.smoothFadeEnabled),
            crossfadeSeconds = settingsObj.optInt("crossfadeSeconds", defaults.crossfadeSeconds),
            audioBalance = settingsObj.optDouble("audioBalance", defaults.audioBalance.toDouble()).toFloat(),
            playbackSpeed = settingsObj.optDouble("playbackSpeed", defaults.playbackSpeed.toDouble()).toFloat(),
            shuffleEnabled = settingsObj.optBoolean("shuffleEnabled", defaults.shuffleEnabled),
            repeatMode = settingsObj.optInt("repeatMode", defaults.repeatMode),
            eqPresetName = settingsObj.optString("eqPresetName", defaults.eqPresetName),
            eqBands = bands,
            bassBoost = settingsObj.optDouble("bassBoost", defaults.bassBoost.toDouble()).toFloat()
        )

        val excluded = LinkedHashSet<String>()
        val exclArr = root.optJSONArray("excludedFolders")
        if (exclArr != null) {
            for (i in 0 until exclArr.length()) {
                val path = exclArr.optString(i).trim()
                if (path.isNotEmpty()) excluded.add(path)
            }
        }

        val matcher = SongMatcher(allSongs)

        val favIds = LinkedHashSet<Long>()
        val favArr = root.optJSONArray("favorites")
        val totalFavs = favArr?.length() ?: 0
        if (favArr != null) {
            for (i in 0 until favArr.length()) {
                val obj = favArr.optJSONObject(i) ?: continue
                matcher.matchJsonEntry(obj)?.let { favIds.add(it.id) }
            }
        }

        val playlists = mutableListOf<ImportedPlaylist>()
        val plArr = root.optJSONArray("playlists")
        if (plArr != null) {
            for (i in 0 until plArr.length()) {
                val plObj = plArr.optJSONObject(i) ?: continue
                val name = plObj.optString("name").trim().ifEmpty { "Плейлист ${i + 1}" }
                val tracksArr = plObj.optJSONArray("tracks")
                val trackIds = LinkedHashSet<Long>()
                val count = tracksArr?.length() ?: 0
                if (tracksArr != null) {
                    for (j in 0 until tracksArr.length()) {
                        val tObj = tracksArr.optJSONObject(j) ?: continue
                        matcher.matchJsonEntry(tObj)?.let { trackIds.add(it.id) }
                    }
                }
                playlists.add(ImportedPlaylist(name = name, songIds = trackIds.toList(), totalEntries = count))
            }
        }

        ImportedFullBackup(
            settings = settings,
            excludedFolders = excluded,
            favoriteSongIds = favIds.toList(),
            playlists = playlists,
            totalFavoriteEntries = totalFavs
        )
    }

    private fun songToJson(song: Song): JSONObject = JSONObject().apply {
        put("id", song.id)
        put("title", song.title)
        put("artist", song.artist)
        put("album", song.album)
        put("uri", song.uri.toString())
        put("filePath", song.filePath ?: "")
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')
    }

    private class SongMatcher(songs: List<Song>) {
        private val byId = songs.associateBy { it.id }
        private val byUri = songs.associateBy { it.uri.toString() }
        private val byPath = songs.mapNotNull { s ->
            s.filePath?.takeIf { it.isNotBlank() }?.let { it.lowercase() to s }
        }.toMap()
        private val byFileName = songs.mapNotNull { s ->
            val name = s.filePath?.takeIf { it.isNotBlank() }?.let { File(it).name }
                ?: s.uri.lastPathSegment?.substringAfterLast('/')
            name?.takeIf { it.isNotBlank() }?.let { it.lowercase() to s }
        }.toMap()
        private val byArtistTitle = songs.associateBy {
            "${it.artist.trim().lowercase()} - ${it.title.trim().lowercase()}"
        }
        private val byTitle = songs.associateBy { it.title.trim().lowercase() }

        fun matchM3uEntry(location: String, extInf: String?): Song? {
            byUri[location]?.let { return it }
            val normalizedPath = location.replace('\\', '/').lowercase()
            byPath[normalizedPath]?.let { return it }
            val fileName = normalizedPath.substringAfterLast('/')
            if (fileName.isNotEmpty()) {
                byFileName[fileName]?.let { return it }
                val stem = fileName.substringBeforeLast('.')
                byTitle[stem]?.let { return it }
            }
            if (!extInf.isNullOrBlank()) {
                val infoNorm = extInf.trim().lowercase()
                byArtistTitle[infoNorm]?.let { return it }
                val titlePart = infoNorm.substringAfter(" - ", missingDelimiterValue = infoNorm).trim()
                byTitle[titlePart]?.let { return it }
            }
            return null
        }

        fun matchJsonEntry(obj: JSONObject): Song? {
            val path = obj.optString("filePath").trim()
            if (path.isNotEmpty()) {
                byPath[path.lowercase()]?.let { return it }
                byFileName[File(path).name.lowercase()]?.let { return it }
            }
            val uriStr = obj.optString("uri").trim()
            if (uriStr.isNotEmpty()) {
                byUri[uriStr]?.let { return it }
            }
            val title = obj.optString("title").trim().lowercase()
            val artist = obj.optString("artist").trim().lowercase()
            if (title.isNotEmpty() && artist.isNotEmpty()) {
                byArtistTitle["$artist - $title"]?.let { return it }
            }
            val id = obj.optLong("id", Long.MIN_VALUE)
            if (id != Long.MIN_VALUE) {
                val candidate = byId[id]
                if (candidate != null && (title.isEmpty() || candidate.title.trim().lowercase() == title)) {
                    return candidate
                }
            }
            if (title.isNotEmpty()) {
                byTitle[title]?.let { return it }
            }
            return null
        }
    }
}

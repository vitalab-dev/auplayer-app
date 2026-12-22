package com.example.data.repository

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.util.Size
import androidx.documentfile.provider.DocumentFile
import com.example.data.model.Song
import com.example.ui.FolderNode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class LocalAudioRepository(private val appContext: Context) {

    suspend fun getLocalSongs(
        minDurationSeconds: Int = 30
    ): List<Song> = withContext(Dispatchers.IO) {
        val songs = mutableListOf<Song>()
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI

        val projectionList = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.IS_MUSIC,
            MediaStore.Audio.Media.IS_RINGTONE,
            MediaStore.Audio.Media.IS_NOTIFICATION,
            MediaStore.Audio.Media.IS_ALARM
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projectionList.add(MediaStore.Audio.Media.RELATIVE_PATH)
        }

        val minDurationMs = (minDurationSeconds.coerceAtLeast(0)) * 1000L
        val selection = if (minDurationMs > 0L) {
            "${MediaStore.Audio.Media.DURATION} >= ? OR ${MediaStore.Audio.Media.DURATION} IS NULL"
        } else {
            null
        }
        val selectionArgs = if (minDurationMs > 0L) arrayOf(minDurationMs.toString()) else null
        val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"

        appContext.contentResolver.query(
            collection,
            projectionList.toTypedArray(),
            selection,
            selectionArgs,
            sortOrder
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val albumIdColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val dataColumn = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
            val dateAddedColumn = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
            val displayNameColumn = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
            val mimeColumn = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
            val isMusicColumn = cursor.getColumnIndex(MediaStore.Audio.Media.IS_MUSIC)
            val isRingtoneColumn = cursor.getColumnIndex(MediaStore.Audio.Media.IS_RINGTONE)
            val isNotifColumn = cursor.getColumnIndex(MediaStore.Audio.Media.IS_NOTIFICATION)
            val isAlarmColumn = cursor.getColumnIndex(MediaStore.Audio.Media.IS_ALARM)
            val relPathColumn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
            } else -1

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val filePath = if (dataColumn >= 0) cursor.getString(dataColumn) else null
                val displayName = if (displayNameColumn >= 0) cursor.getString(displayNameColumn) else null
                val mime = if (mimeColumn >= 0) cursor.getString(mimeColumn)?.lowercase().orEmpty() else ""
                val isMusic = isMusicColumn >= 0 && cursor.getInt(isMusicColumn) != 0
                val isSystemTone = (isRingtoneColumn >= 0 && cursor.getInt(isRingtoneColumn) != 0) ||
                    (isNotifColumn >= 0 && cursor.getInt(isNotifColumn) != 0) ||
                    (isAlarmColumn >= 0 && cursor.getInt(isAlarmColumn) != 0)

                // Skip system tones (ringtones/notifications/alarms) unless explicitly marked as music
                if (isSystemTone && !isMusic) continue

                val ext = (filePath ?: displayName).orEmpty()
                    .substringAfterLast('.', "")
                    .lowercase()
                val isSupportedAudio = isMusic ||
                    ext in AUDIO_EXTENSIONS ||
                    ext == "mp4" ||
                    mime.startsWith("audio/") ||
                    mime == "application/ogg" ||
                    mime == "application/flac" ||
                    mime == "application/x-flac"
                if (!isSupportedAudio) continue

                val contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                var duration = cursor.getLong(durationColumn)
                if (duration <= 0L && minDurationMs > 0L) {
                    duration = probeDurationMs(contentUri, filePath)
                }
                if (minDurationMs > 0L && duration < minDurationMs) continue

                val title = cursor.getString(titleColumn)?.takeIf { it.isNotBlank() }
                    ?: displayName?.substringBeforeLast('.')?.takeIf { it.isNotBlank() }
                    ?: "Без названия"
                val rawArtist = cursor.getString(artistColumn)
                val artist = if (rawArtist.isNullOrBlank() || rawArtist == "<unknown>") "Неизвестный исполнитель" else rawArtist
                val rawAlbum = cursor.getString(albumColumn)
                val album = if (rawAlbum.isNullOrBlank() || rawAlbum == "<unknown>") "Неизвестный альбом" else rawAlbum
                val albumId = cursor.getLong(albumIdColumn)
                val dateAdded = if (dateAddedColumn >= 0) cursor.getLong(dateAddedColumn) else 0L
                val relPath = if (relPathColumn >= 0) cursor.getString(relPathColumn) else null

                val (folderName, folderPath) = resolveFolder(filePath, relPath)
                val albumArtUri = getAlbumArtUri(id, albumId, filePath)

                songs.add(
                    Song(
                        id = id,
                        title = title,
                        artist = artist,
                        album = album,
                        duration = duration,
                        uri = contentUri,
                        albumArtUri = albumArtUri,
                        folderName = folderName,
                        folderPath = folderPath,
                        filePath = filePath,
                        dateAdded = dateAdded
                    )
                )
            }
        }

        songs
    }

    private fun probeDurationMs(uri: Uri, filePath: String?): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            if (!filePath.isNullOrBlank()) {
                retriever.setDataSource(filePath)
            } else {
                retriever.setDataSource(appContext, uri)
            }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun resolveFolder(filePath: String?, relativePath: String?): Pair<String, String> {
        if (!filePath.isNullOrBlank()) {
            val parent = File(filePath).parentFile
            if (parent != null) {
                val name = parent.name.ifBlank { "Память устройства" }
                return name to parent.absolutePath
            }
        }
        if (!relativePath.isNullOrBlank()) {
            val cleaned = relativePath.trimEnd('/', '\\')
            val name = cleaned.substringAfterLast('/').ifBlank { "Музыка" }
            return name to cleaned
        }
        return "Музыка" to "Music"
    }

    private fun getAlbumArtUri(songId: Long, albumId: Long, filePath: String?): Uri? {
        val cached = File(appContext.cacheDir, "album_arts/art_$songId.jpg")
        if (cached.exists()) {
            return Uri.fromFile(cached)
        }
        val sourceUri = if (albumId > 0) {
            ContentUris.withAppendedId(
                Uri.parse("content://media/external/audio/albumart"),
                albumId
            )
        } else {
            ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, songId)
        }

        try {
            val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && albumId <= 0) {
                runCatching {
                    appContext.contentResolver.loadThumbnail(sourceUri, Size(300, 300), null)
                }.getOrNull()
            } else {
                appContext.contentResolver.openInputStream(sourceUri)?.use { inputStream ->
                    BitmapFactory.decodeStream(inputStream)
                }
            }
            if (bitmap != null) {
                val savedFile = saveBitmapToCache(songId, bitmap)
                bitmap.recycle()
                if (savedFile != null && savedFile.exists()) {
                    return Uri.fromFile(savedFile)
                }
            }
        } catch (_: Exception) {
        }

        return sourceUri
    }

    private fun saveBitmapToCache(songId: Long, bitmap: Bitmap): File? {
        return try {
            val cacheDir = File(appContext.cacheDir, "album_arts")
            if (!cacheDir.exists()) cacheDir.mkdirs()
            val file = File(cacheDir, "art_$songId.jpg")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            file
        } catch (_: Exception) {
            null
        }
    }

    suspend fun resolveSongsFromUris(
        uris: List<Uri>,
        librarySongs: List<Song>
    ): List<Song> = withContext(Dispatchers.IO) {
        val libraryByUri = librarySongs.associateBy { it.uri.toString() }
        val libraryByPath = librarySongs.filter { !it.filePath.isNullOrBlank() }.associateBy { it.filePath!! }

        uris.distinct().mapNotNull { uri ->
            // Try matching against current library
            libraryByUri[uri.toString()]
                ?: (if (uri.scheme == "file" && !uri.path.isNullOrBlank()) libraryByPath[uri.path] else null)
                ?: parseExternalSong(uri)
        }
    }

    private fun parseExternalSong(
        uri: Uri,
        folderNameOverride: String? = null,
        folderPathOverride: String? = null
    ): Song? {
        var displayName: String? = null
        if (uri.scheme == "content") {
            runCatching {
                appContext.contentResolver.query(
                    uri,
                    arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                        if (nameIdx >= 0) displayName = cursor.getString(nameIdx)
                    }
                }
            }
        }
        if (displayName.isNullOrBlank()) {
            displayName = uri.lastPathSegment?.substringAfterLast('/')
        }
        val fallbackTitle = displayName?.substringBeforeLast('.')?.ifBlank { null } ?: "Аудиофайл"

        var title: String? = null
        var artist: String? = null
        var album: String? = null
        var duration = 0L
        var albumArtUri: Uri? = null

        val retriever = MediaMetadataRetriever()
        try {
            if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
                retriever.setDataSource(uri.path)
            } else {
                try {
                    retriever.setDataSource(appContext, uri)
                } catch (_: Exception) {
                    appContext.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                        retriever.setDataSource(pfd.fileDescriptor)
                    }
                }
            }
            title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
            duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L

            val pic = retriever.embeddedPicture
            if (pic != null && pic.isNotEmpty()) {
                val artFile = File(appContext.cacheDir, "album_arts/ext_${kotlin.math.abs(uri.toString().hashCode())}.jpg")
                artFile.parentFile?.mkdirs()
                FileOutputStream(artFile).use { it.write(pic) }
                albumArtUri = Uri.fromFile(artFile)
            }
        } catch (_: Exception) {
            // If retriever fails, we still allow playback via MediaPlayer/MediaItem
        } finally {
            runCatching { retriever.release() }
        }

        val resolvedTitle = title?.takeIf { it.isNotBlank() } ?: fallbackTitle
        val resolvedArtist = if (artist.isNullOrBlank() || artist == "<unknown>") "Неизвестный исполнитель" else artist
        val resolvedAlbum = if (album.isNullOrBlank() || album == "<unknown>") "Внешний файл" else album
        val hash = fnv1a64(uri.toString())
        val deterministicId = 0x6000000000000000L or (hash and 0x0FFFFFFFFFFFFFFFL)

        return Song(
            id = deterministicId,
            title = resolvedTitle,
            artist = resolvedArtist,
            album = resolvedAlbum,
            duration = duration,
            uri = uri,
            albumArtUri = albumArtUri,
            folderName = folderNameOverride ?: "Внешние файлы",
            folderPath = folderPathOverride ?: uri.path ?: "external",
            filePath = if (uri.scheme == "file") uri.path else null,
            dateAdded = System.currentTimeMillis() / 1000L
        )
    }

    private fun fnv1a64(input: String): Long {
        var hash = -3750763034362895579L // 0xcbf29ce484222325
        for (i in input.indices) {
            hash = hash xor input[i].code.toLong()
            hash *= 1099511628211L
        }
        return hash
    }

    suspend fun scanAddedFolderTrees(
        treeUriStrings: Set<String>,
        librarySongs: List<Song>
    ): List<FolderNode> = withContext(Dispatchers.IO) {
        if (treeUriStrings.isEmpty()) return@withContext emptyList()

        val byUri = librarySongs.associateBy { it.uri.toString() }
        val byRelativeSuffix = HashMap<String, Song>(librarySongs.size * 2)
        librarySongs.forEach { song ->
            val path = song.filePath
            if (!path.isNullOrBlank()) {
                val normalized = normalizeStorageRelativePath(path)
                if (normalized.isNotEmpty()) {
                    byRelativeSuffix[normalized.lowercase()] = song
                }
            } else if (song.folderPath.isNotBlank()) {
                val normalizedDir = normalizeStorageRelativePath(song.folderPath)
                val fileName = song.uri.lastPathSegment?.substringAfterLast('/')
                    ?: "${song.title}.${extHintFor(song)}"
                if (normalizedDir.isNotEmpty() && fileName.isNotBlank()) {
                    byRelativeSuffix["$normalizedDir/$fileName".lowercase()] = song
                }
            }
        }

        treeUriStrings.mapNotNull { uriStr ->
            runCatching {
                val treeUri = Uri.parse(uriStr)
                val rootDoc = DocumentFile.fromTreeUri(appContext, treeUri) ?: return@runCatching null
                if (!rootDoc.exists()) return@runCatching null
                val rootRelPath = extractTreeRelativePath(treeUri)
                val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
                val rootName = rootDoc.name?.takeIf { it.isNotBlank() }
                    ?: rootRelPath.substringAfterLast('/').ifBlank { "Папка" }
                scanDocumentNode(
                    treeUri = treeUri,
                    docId = rootDocId,
                    doc = rootDoc,
                    nodeId = "saf_root:$uriStr",
                    displayName = rootName,
                    nodeUri = uriStr,
                    isUserRoot = true,
                    relativeDirPath = rootRelPath,
                    byUri = byUri,
                    byRelativeSuffix = byRelativeSuffix
                )
            }.getOrNull()
        }
    }

    private fun extHintFor(song: Song): String {
        val fromUri = song.uri.lastPathSegment?.substringAfterLast('.', "")
        return if (!fromUri.isNullOrBlank() && fromUri.length <= 5) fromUri else "mp3"
    }

    private fun scanDocumentNode(
        treeUri: Uri,
        docId: String?,
        doc: DocumentFile?,
        nodeId: String,
        displayName: String,
        nodeUri: String,
        isUserRoot: Boolean,
        relativeDirPath: String,
        byUri: Map<String, Song>,
        byRelativeSuffix: Map<String, Song>
    ): FolderNode {
        val childDirs = mutableListOf<FolderNode>()
        val tracks = mutableListOf<Song>()

        val fastChildren = if (!docId.isNullOrBlank()) {
            queryChildDocumentsFast(treeUri, docId)
        } else null

        if (fastChildren != null) {
            for (child in fastChildren) {
                if (child.name.startsWith(".")) continue
                if (child.isDirectory) {
                    val childRel = if (relativeDirPath.isBlank()) child.name else "$relativeDirPath/${child.name}"
                    val subNode = scanDocumentNode(
                        treeUri = treeUri,
                        docId = child.docId,
                        doc = null,
                        nodeId = "saf:${child.uri}",
                        displayName = child.name,
                        nodeUri = child.uri.toString(),
                        isUserRoot = false,
                        relativeDirPath = childRel,
                        byUri = byUri,
                        byRelativeSuffix = byRelativeSuffix
                    )
                    if (subNode.trackCount > 0) {
                        childDirs.add(subNode)
                    }
                } else if (isAudioCandidate(child.uri, child.name, child.mimeType)) {
                    val childRelFile = if (relativeDirPath.isBlank()) child.name else "$relativeDirPath/${child.name}"
                    val matched = byUri[child.uri.toString()]
                        ?: byRelativeSuffix[childRelFile.lowercase()]
                        ?: parseExternalSong(
                            uri = child.uri,
                            folderNameOverride = displayName,
                            folderPathOverride = relativeDirPath.ifBlank { nodeUri }
                        )
                    if (matched != null) {
                        tracks.add(matched)
                    }
                }
            }
        } else {
            val resolvedDoc = doc ?: DocumentFile.fromSingleUri(appContext, Uri.parse(nodeUri))
            val children = runCatching { resolvedDoc?.listFiles() }.getOrNull().orEmpty()
            for (child in children) {
                val childName = child.name?.takeIf { it.isNotBlank() } ?: continue
                if (childName.startsWith(".")) continue
                if (child.isDirectory) {
                    val childRel = if (relativeDirPath.isBlank()) childName else "$relativeDirPath/$childName"
                    val childId = runCatching { DocumentsContract.getDocumentId(child.uri) }.getOrNull()
                    val subNode = scanDocumentNode(
                        treeUri = treeUri,
                        docId = childId,
                        doc = child,
                        nodeId = "saf:${child.uri}",
                        displayName = childName,
                        nodeUri = child.uri.toString(),
                        isUserRoot = false,
                        relativeDirPath = childRel,
                        byUri = byUri,
                        byRelativeSuffix = byRelativeSuffix
                    )
                    if (subNode.trackCount > 0) {
                        childDirs.add(subNode)
                    }
                } else if (!child.isDirectory && isAudioDocumentFile(child, childName)) {
                    val childRelFile = if (relativeDirPath.isBlank()) childName else "$relativeDirPath/$childName"
                    val matched = byUri[child.uri.toString()]
                        ?: byRelativeSuffix[childRelFile.lowercase()]
                        ?: parseExternalSong(
                            uri = child.uri,
                            folderNameOverride = displayName,
                            folderPathOverride = relativeDirPath.ifBlank { nodeUri }
                        )
                    if (matched != null) {
                        tracks.add(matched)
                    }
                }
            }
        }

        val totalCount = tracks.size + childDirs.sumOf { it.trackCount }
        return FolderNode(
            id = nodeId,
            name = displayName,
            uri = nodeUri,
            isUserRoot = isUserRoot,
            path = relativeDirPath.ifBlank { nodeUri },
            subfolders = childDirs,
            directTracks = tracks,
            trackCount = totalCount
        )
    }

    private data class FastDocEntry(
        val docId: String,
        val uri: Uri,
        val name: String,
        val mimeType: String?,
        val isDirectory: Boolean
    )

    private fun queryChildDocumentsFast(treeUri: Uri, parentDocId: String): List<FastDocEntry>? {
        val childrenUri = runCatching {
            DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        }.getOrNull() ?: return null

        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        return runCatching {
            val result = mutableListOf<FastDocEntry>()
            appContext.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                if (idIdx < 0 || nameIdx < 0) return null
                while (cursor.moveToNext()) {
                    val cId = cursor.getString(idIdx)?.takeIf { it.isNotBlank() } ?: continue
                    val cName = cursor.getString(nameIdx)?.takeIf { it.isNotBlank() } ?: continue
                    val cMime = if (mimeIdx >= 0) cursor.getString(mimeIdx) else null
                    val cUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, cId)
                    result.add(
                        FastDocEntry(
                            docId = cId,
                            uri = cUri,
                            name = cName,
                            mimeType = cMime,
                            isDirectory = cMime == DocumentsContract.Document.MIME_TYPE_DIR
                        )
                    )
                }
            } ?: return null
            result
        }.getOrNull()
    }

    private fun isAudioCandidate(uri: Uri, fileName: String, rawMime: String?): Boolean {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        if (ext in AUDIO_EXTENSIONS) return true

        val mime = rawMime?.lowercase()
        if (mime != null) {
            if (mime.startsWith("audio/")) return true
            if (mime == "application/ogg" || mime == "application/flac" || mime == "application/x-flac") {
                return true
            }
        }
        if (ext == "mp4") {
            return hasAudioStream(uri)
        }
        return false
    }

    private fun isAudioDocumentFile(doc: DocumentFile, fileName: String): Boolean {
        val mime = runCatching { doc.type }.getOrNull()
        return isAudioCandidate(doc.uri, fileName, mime)
    }

    private fun hasAudioStream(uri: Uri): Boolean {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(appContext, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"
        } catch (_: Exception) {
            false
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun extractTreeRelativePath(treeUri: Uri): String {
        val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull().orEmpty()
        return if (docId.contains(':')) {
            docId.substringAfter(':').trim('/')
        } else {
            docId.trim('/')
        }
    }

    fun normalizeStorageRelativePath(fullPath: String): String {
        val normalized = fullPath.replace('\\', '/')
        val primaryPrefix = "/storage/emulated/0/"
        if (normalized.startsWith(primaryPrefix, ignoreCase = true)) {
            return normalized.substring(primaryPrefix.length).trim('/')
        }
        val sdcardPrefix = "/sdcard/"
        if (normalized.startsWith(sdcardPrefix, ignoreCase = true)) {
            return normalized.substring(sdcardPrefix.length).trim('/')
        }
        val storageRegex = Regex("^/storage/[^/]+/(.*)$")
        val match = storageRegex.matchEntire(normalized)
        if (match != null) {
            return match.groupValues[1].trim('/')
        }
        return normalized.trim('/')
    }

    companion object {
        private val AUDIO_EXTENSIONS = setOf(
            "mp3", "flac", "wav", "m4a", "aac", "ogg", "opus",
            "wma", "alac", "aiff", "m4b", "3gp", "amr"
        )
    }
}

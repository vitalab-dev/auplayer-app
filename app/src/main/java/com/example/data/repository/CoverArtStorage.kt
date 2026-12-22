package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.data.local.entity.SongMetadataOverrideEntity
import com.example.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object CoverArtStorage {
    private const val DIR_NAME = "custom_covers"
    private const val MAX_DIM_PX = 1024

    suspend fun saveCustomCover(
        context: Context,
        songId: Long,
        sourceUri: Uri
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, DIR_NAME)
            if (!dir.exists()) dir.mkdirs()

            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                BitmapFactory.decodeStream(input, null, boundsOpts)
            }
            val srcW = boundsOpts.outWidth.coerceAtLeast(1)
            val srcH = boundsOpts.outHeight.coerceAtLeast(1)
            var sampleSize = 1
            while ((srcW / sampleSize) > MAX_DIM_PX * 2 || (srcH / sampleSize) > MAX_DIM_PX * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                BitmapFactory.decodeStream(input, null, decodeOpts)
            } ?: return@withContext null

            val finalBitmap = if (decoded.width > MAX_DIM_PX || decoded.height > MAX_DIM_PX) {
                val scale = MAX_DIM_PX.toFloat() / maxOf(decoded.width, decoded.height).toFloat()
                val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
                val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            deleteCoversForSong(context, songId)
            val outFile = File(dir, "cover_${songId}_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { out ->
                finalBitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
            finalBitmap.recycle()
            outFile.absolutePath
        }.getOrNull()
    }

    suspend fun deleteCoversForSong(context: Context, songId: Long) = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, DIR_NAME)
        if (!dir.exists()) return@withContext
        val prefix = "cover_${songId}_"
        dir.listFiles()?.forEach { file ->
            if (file.name.startsWith(prefix)) {
                runCatching { file.delete() }
            }
        }
    }

    fun applyOverride(song: Song, override: SongMetadataOverrideEntity?): Song {
        if (override == null) return song
        val resolvedArt: Uri? = when {
            override.clearArt -> null
            !override.customArtPath.isNullOrBlank() -> {
                val file = File(override.customArtPath)
                if (file.exists()) Uri.fromFile(file) else song.albumArtUri
            }
            else -> song.albumArtUri
        }
        return song.copy(
            title = override.customTitle?.takeIf { it.isNotBlank() } ?: song.title,
            artist = override.customArtist?.takeIf { it.isNotBlank() } ?: song.artist,
            album = override.customAlbum?.takeIf { it.isNotBlank() } ?: song.album,
            albumArtUri = resolvedArt,
            hasMetadataOverride = true
        )
    }
}

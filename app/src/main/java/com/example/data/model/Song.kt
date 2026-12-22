package com.example.data.model

import android.net.Uri

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val duration: Long,
    val uri: Uri,
    val albumArtUri: Uri?,
    val folderName: String = "Музыка",
    val folderPath: String = "",
    val filePath: String? = null,
    val isFavorite: Boolean = false,
    val dateAdded: Long = 0L,
    val hasMetadataOverride: Boolean = false
)

package com.example.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Song
import com.example.ui.AudioPlayerViewModel
import com.example.ui.theme.NeumorphicStyle
import com.example.ui.theme.NeumorphicTheme
import com.example.ui.theme.neumorphic

@Composable
fun PlaylistDialog(
    viewModel: AudioPlayerViewModel,
    onDismiss: () -> Unit,
    targetSong: Song? = null
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = NeumorphicTheme.colors
    var newPlaylistName by remember { mutableStateOf("") }
    val resolvedSong = targetSong ?: uiState.currentSong

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
                .neumorphic(NeumorphicStyle.Raised(cornerRadius = 24.dp, shadowElevation = 4.dp)),
            shape = RoundedCornerShape(24.dp),
            color = colors.surfaceDialog
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Плейлисты",
                    color = colors.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )

                if (resolvedSong != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = resolvedSong.title,
                        color = colors.textMuted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    placeholder = { Text("Название нового плейлиста", color = colors.textMuted, fontSize = 13.sp) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .neumorphic(NeumorphicStyle.Inset(cornerRadius = 12.dp))
                        .testTag("playlist_name_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                        cursorColor = colors.accent
                    ),
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(modifier = Modifier.height(14.dp))

                NeumorphicButton(
                    text = "Создать плейлист",
                    enabled = newPlaylistName.isNotBlank(),
                    onClick = {
                        viewModel.createPlaylist(
                            name = newPlaylistName,
                            addCurrentSong = resolvedSong != null,
                            targetSong = resolvedSong
                        )
                        newPlaylistName = ""
                    },
                    cornerRadius = 12.dp,
                    shadowElevation = 4.dp,
                    fontSize = 14.sp,
                    inactiveTextColor = colors.textPrimary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("create_playlist_button")
                )

                if (uiState.playlists.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
                    ) {
                        items(uiState.playlists, key = { it.playlistId }) { playlist ->
                            val isInPlaylist = resolvedSong != null &&
                                uiState.playlistSongMap[playlist.playlistId]?.contains(resolvedSong.id) == true
                            val label = if (isInPlaylist) "✓ ${playlist.name}" else playlist.name
                            NeumorphicButton(
                                text = label,
                                isActive = isInPlaylist,
                                enabled = resolvedSong != null,
                                onClick = {
                                    resolvedSong?.let {
                                        viewModel.toggleSongInPlaylist(playlist.playlistId, it.id)
                                    }
                                },
                                cornerRadius = 12.dp,
                                shadowElevation = 3.dp,
                                fontSize = 14.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp)
                                    .testTag("playlist_item_${playlist.playlistId}")
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                NeumorphicButton(
                    text = "Закрыть",
                    onClick = onDismiss,
                    cornerRadius = 12.dp,
                    shadowElevation = 4.dp,
                    fontSize = 14.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("playlist_close_button")
                )
            }
        }
    }
}

@Composable
fun RenamePlaylistDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val colors = NeumorphicTheme.colors
    var name by remember(initialName) { mutableStateOf(initialName) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
                .neumorphic(NeumorphicStyle.Raised(cornerRadius = 24.dp, shadowElevation = 6.dp)),
            shape = RoundedCornerShape(24.dp),
            color = colors.surfaceDialog
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Переименовать плейлист",
                    color = colors.textPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text("Название плейлиста", color = colors.textMuted, fontSize = 13.sp) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .neumorphic(NeumorphicStyle.Inset(cornerRadius = 12.dp))
                        .testTag("rename_playlist_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                        cursorColor = colors.accent
                    ),
                    shape = RoundedCornerShape(12.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NeumorphicButton(
                        text = "Отмена",
                        onClick = onDismiss,
                        cornerRadius = 12.dp,
                        shadowElevation = 3.dp,
                        fontSize = 14.sp,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("rename_playlist_cancel_button")
                    )

                    NeumorphicButton(
                        text = "Сохранить",
                        inactiveTextColor = colors.accent,
                        enabled = name.isNotBlank(),
                        onClick = {
                            onConfirm(name.trim())
                            onDismiss()
                        },
                        cornerRadius = 12.dp,
                        shadowElevation = 4.dp,
                        fontSize = 14.sp,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("rename_playlist_save_button")
                    )
                }
            }
        }
    }
}


package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.model.Song
import com.example.ui.theme.NeumorphicStyle
import com.example.ui.theme.NeumorphicTheme
import com.example.ui.theme.neumorphic

@Composable
fun TagEditorDialog(
    song: Song,
    onDismiss: () -> Unit,
    onSave: (title: String, artist: String, album: String, pickedCoverUri: Uri?, removeCover: Boolean) -> Unit,
    onResetToOriginal: (() -> Unit)? = null
) {
    val colors = NeumorphicTheme.colors
    var title by remember(song.id) { mutableStateOf(song.title) }
    var artist by remember(song.id) { mutableStateOf(song.artist) }
    var album by remember(song.id) { mutableStateOf(song.album) }
    var pickedCoverUri by remember(song.id) { mutableStateOf<Uri?>(null) }
    var removeCover by remember(song.id) { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedCoverUri = uri
            removeCover = false
        }
    }

    val previewUri: Uri? = when {
        removeCover -> null
        pickedCoverUri != null -> pickedCoverUri
        else -> song.albumArtUri
    }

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
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Теги и обложка",
                    color = colors.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )

                // Cover Art Preview & Zero-Permission Photo Picker controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .neumorphic(NeumorphicStyle.Inset(cornerRadius = 18.dp, shadowElevation = 4.dp))
                            .padding(5.dp)
                            .clip(RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        TrackAlbumArtImage(
                            artUri = previewUri,
                            contentDescription = "Обложка трека",
                            modifier = Modifier.fillMaxSize(),
                            shape = RoundedCornerShape(14.dp)
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NeumorphicButton(
                            text = "Выбрать обложку",
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            cornerRadius = 12.dp,
                            shadowElevation = 3.dp,
                            fontSize = 13.sp,
                            inactiveTextColor = colors.accent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                                .testTag("tag_editor_pick_cover_button")
                        )

                        if (previewUri != null) {
                            NeumorphicButton(
                                text = "Убрать обложку",
                                onClick = {
                                    pickedCoverUri = null
                                    removeCover = true
                                },
                                cornerRadius = 12.dp,
                                shadowElevation = 3.dp,
                                fontSize = 12.sp,
                                inactiveTextColor = colors.textMuted,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(38.dp)
                                    .testTag("tag_editor_clear_cover_button")
                            )
                        } else if (removeCover && song.albumArtUri != null) {
                            NeumorphicButton(
                                text = "Вернуть текущую",
                                onClick = { removeCover = false },
                                cornerRadius = 12.dp,
                                shadowElevation = 3.dp,
                                fontSize = 12.sp,
                                inactiveTextColor = colors.textMuted,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(38.dp)
                                    .testTag("tag_editor_restore_cover_button")
                            )
                        }
                    }
                }

                TagTextField(
                    label = "Название трека",
                    value = title,
                    onValueChange = { title = it },
                    testTag = "tag_editor_title_input"
                )

                TagTextField(
                    label = "Исполнитель",
                    value = artist,
                    onValueChange = { artist = it },
                    testTag = "tag_editor_artist_input"
                )

                TagTextField(
                    label = "Альбом",
                    value = album,
                    onValueChange = { album = it },
                    testTag = "tag_editor_album_input"
                )

                if (song.hasMetadataOverride && onResetToOriginal != null) {
                    NeumorphicButton(
                        text = "Сбросить к исходным тегам файла",
                        onClick = {
                            onResetToOriginal()
                            onDismiss()
                        },
                        cornerRadius = 12.dp,
                        shadowElevation = 3.dp,
                        fontSize = 12.sp,
                        inactiveTextColor = colors.textMuted,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .testTag("tag_editor_reset_button")
                    )
                }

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
                            .testTag("tag_editor_cancel_button")
                    )

                    NeumorphicButton(
                        text = "Сохранить",
                        inactiveTextColor = colors.accent,
                        enabled = title.isNotBlank(),
                        onClick = {
                            onSave(title, artist, album, pickedCoverUri, removeCover)
                            onDismiss()
                        },
                        cornerRadius = 12.dp,
                        shadowElevation = 4.dp,
                        fontSize = 14.sp,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("tag_editor_save_button")
                    )
                }
            }
        }
    }
}

@Composable
private fun TagTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    testTag: String
) {
    val colors = NeumorphicTheme.colors
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            color = colors.textMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(start = 4.dp)
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .neumorphic(NeumorphicStyle.Inset(cornerRadius = 12.dp))
                .testTag(testTag),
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
    }
}

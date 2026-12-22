package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import com.example.data.audio.AudioFormatReader
import com.example.data.audio.AudioQualityMetadata
import com.example.data.model.Song
import com.example.ui.theme.AppIcons
import com.example.ui.theme.NeumorphicStyle
import com.example.ui.theme.NeumorphicTheme
import com.example.ui.theme.neumorphic
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackActionSheet(
    song: Song,
    isFavorite: Boolean,
    playCount: Int,
    onDismiss: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueueEnd: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onEditTags: () -> Unit,
    onExcludeTrack: () -> Unit
) {
    val colors = NeumorphicTheme.colors
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showFileInfo by remember { mutableStateOf(false) }
    var showExcludeConfirmation by remember { mutableStateOf(false) }
    var fileInfo by remember(song.id) { mutableStateOf<AudioQualityMetadata?>(null) }

    LaunchedEffect(showFileInfo, song.id) {
        if (showFileInfo && fileInfo == null) {
            fileInfo = AudioFormatReader.read(context, song)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceDialog,
        dragHandle = { BottomSheetDefaults.DragHandle(color = colors.textMuted.copy(alpha = 0.45f)) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Track summary header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .neumorphic(NeumorphicStyle.Inset(cornerRadius = 16.dp, shadowElevation = 4.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .neumorphic(NeumorphicStyle.CircleRaised(shadowElevation = 3.dp))
                        .padding(3.dp)
                        .clip(CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    TrackAlbumArtImage(
                        artUri = song.albumArtUri,
                        contentDescription = "Обложка трека",
                        modifier = Modifier.fillMaxSize(),
                        shape = CircleShape
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        color = colors.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${song.artist} • ${song.album}",
                        color = colors.textMuted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatTrackDuration(song.duration),
                        color = colors.textMuted,
                        fontSize = 12.sp
                    )
                    if (playCount > 0) {
                        Text(
                            text = "♪ $playCount×",
                            color = colors.accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            TrackActionRow(
                icon = AppIcons.QueueMusic,
                title = "Воспроизвести следующим",
                subtitle = "Поставить сразу после текущего трека",
                onClick = {
                    onPlayNext()
                    onDismiss()
                },
                testTag = "track_action_play_next"
            )

            TrackActionRow(
                icon = AppIcons.PlaylistAdd,
                title = "Добавить в конец очереди",
                subtitle = "Добавить в текущий список воспроизведения",
                onClick = {
                    onAddToQueueEnd()
                    onDismiss()
                },
                testTag = "track_action_add_queue"
            )

            TrackActionRow(
                icon = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                title = if (isFavorite) "Убрать из избранного" else "В избранное",
                subtitle = if (isFavorite) "Трек находится в избранном" else "Отметить любимый трек",
                isActive = isFavorite,
                onClick = {
                    onToggleFavorite()
                    onDismiss()
                },
                testTag = "track_action_favorite"
            )

            TrackActionRow(
                icon = AppIcons.PlaylistAddCheck,
                title = "Добавить в плейлист",
                subtitle = "Выбрать или создать плейлист",
                onClick = {
                    onDismiss()
                    onAddToPlaylist()
                },
                testTag = "track_action_playlist"
            )

            TrackActionRow(
                icon = Icons.Default.Edit,
                title = "Теги и обложка",
                subtitle = if (song.hasMetadataOverride) "Изменено вручную • Нажмите для правки"
                else "Изменить название, артиста, альбом или обложку",
                isActive = song.hasMetadataOverride,
                onClick = {
                    onDismiss()
                    onEditTags()
                },
                testTag = "track_action_edit_tags"
            )

            TrackActionRow(
                icon = Icons.Default.Share,
                title = "Поделиться файлом",
                subtitle = "Отправить аудио через другое приложение",
                onClick = {
                    shareAudioSong(context, song)
                    onDismiss()
                },
                testTag = "track_action_share"
            )

            TrackActionRow(
                icon = Icons.Default.Info,
                title = "О файле",
                subtitle = "Формат, битрейт, размер и расположение",
                trailingIcon = if (showFileInfo) AppIcons.ExpandLess else AppIcons.ExpandMore,
                isActive = showFileInfo,
                onClick = { showFileInfo = !showFileInfo },
                testTag = "track_action_info"
            )

            TrackActionRow(
                icon = AppIcons.DeleteOutline,
                title = "Удалить из плеера",
                subtitle = "Скрыть трек из медиатеки и очереди (без удаления файла)",
                onClick = { showExcludeConfirmation = true },
                testTag = "track_action_exclude"
            )

            AnimatedVisibility(visible = showFileInfo) {
                val info = fileInfo
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .neumorphic(NeumorphicStyle.Inset(cornerRadius = 14.dp, shadowElevation = 3.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (info == null) {
                        Text(
                            text = "Чтение метаданных...",
                            color = colors.textMuted,
                            fontSize = 12.sp
                        )
                    } else {
                        FileInfoLine("Формат", info.formatDetailed)
                        FileInfoLine("Битрейт", info.bitrate)
                        FileInfoLine("Частота", info.sampleRate)
                        info.bitsPerSample?.let { FileInfoLine("Разрядность", it) }
                        FileInfoLine("Размер", info.fileSize)
                        FileInfoLine("Длительность", formatTrackDuration(song.duration))
                        FileInfoLine("Альбом", song.album)
                        FileInfoLine("Папка", song.folderName)
                        FileInfoLine("Путь", info.path)
                    }
                }
            }
        }
    }

    if (showExcludeConfirmation) {
        Dialog(onDismissRequest = { showExcludeConfirmation = false }) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight()
                    .neumorphic(NeumorphicStyle.Raised(cornerRadius = 24.dp, shadowElevation = 4.dp)),
                shape = RoundedCornerShape(24.dp),
                color = colors.surfaceDialog
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Удалить из плеера?",
                        color = colors.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Трек «${song.title}» будет скрыт из всех списков медиатеки и очереди воспроизведения.\n\nФизический файл на устройстве не удаляется. При необходимости вы сможете восстановить его в разделе «Настройки → Медиатека → Скрытые треки».",
                        color = colors.textMuted,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        NeumorphicButton(
                            text = "Отмена",
                            onClick = { showExcludeConfirmation = false },
                            cornerRadius = 12.dp,
                            shadowElevation = 3.dp,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("exclude_dialog_cancel")
                        )
                        NeumorphicButton(
                            text = "Удалить",
                            inactiveTextColor = colors.accent,
                            onClick = {
                                showExcludeConfirmation = false
                                onDismiss()
                                onExcludeTrack()
                            },
                            cornerRadius = 12.dp,
                            shadowElevation = 4.dp,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("exclude_dialog_confirm")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
    isActive: Boolean = false,
    trailingIcon: ImageVector? = null
) {
    val colors = NeumorphicTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val tint: Color = if (isActive || isPressed) colors.accent else colors.textPrimary
    val style = if (isPressed) {
        NeumorphicStyle.Inset(cornerRadius = 14.dp, shadowElevation = 4.dp)
    } else {
        NeumorphicStyle.Raised(cornerRadius = 14.dp, shadowElevation = 4.dp)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .neumorphic(style)
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                indication = ripple(color = colors.accent.copy(alpha = 0.16f)),
                interactionSource = interactionSource,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = if (isActive) colors.accent else colors.accent.copy(alpha = 0.88f),
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = tint,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = colors.textMuted,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (trailingIcon != null) {
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                tint = colors.textMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun FileInfoLine(label: String, value: String) {
    val colors = NeumorphicTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "$label:",
            color = colors.textMuted,
            fontSize = 12.sp,
            modifier = Modifier.width(96.dp)
        )
        Text(
            text = value,
            color = colors.textPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
    }
}

private fun shareAudioSong(context: Context, song: Song) {
    runCatching {
        val shareUri: Uri = when (song.uri.scheme) {
            "content" -> song.uri
            "file" -> {
                val file = File(song.uri.path ?: song.filePath.orEmpty())
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            }
            else -> {
                val path = song.filePath
                if (!path.isNullOrBlank() && File(path).exists()) {
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(path))
                } else {
                    song.uri
                }
            }
        }
        val mime = context.contentResolver.getType(shareUri) ?: "audio/*"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, shareUri)
            putExtra(Intent.EXTRA_SUBJECT, "${song.artist} — ${song.title}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Поделиться треком"))
    }.onFailure {
        Toast.makeText(context, "Не удалось поделиться файлом", Toast.LENGTH_SHORT).show()
    }
}

private fun formatTrackDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%d:%02d".format(min, sec)
}

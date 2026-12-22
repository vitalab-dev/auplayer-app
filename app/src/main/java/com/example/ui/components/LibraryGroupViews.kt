package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.model.Song
import com.example.ui.AlbumGroup
import com.example.ui.FolderGroup
import com.example.ui.PlaylistGroup
import com.example.ui.SmartPlaylistGroup
import com.example.ui.SmartPlaylistKind
import com.example.ui.theme.AppIcons
import com.example.ui.theme.NeumorphicStyle
import com.example.ui.theme.NeumorphicTheme
import com.example.ui.theme.neumorphic
import java.util.concurrent.TimeUnit

@Composable
fun GroupDrillDownHeader(
    title: String,
    subtitle: String,
    canPlayAll: Boolean,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    modifier: Modifier = Modifier,
    trailingExtra: (@Composable RowScope.() -> Unit)? = null
) {
    val colors = NeumorphicTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        NeumorphicIconButton(
            onClick = onBack,
            size = 38.dp,
            inactiveTint = colors.textPrimary,
            shadowElevation = 3.dp,
            modifier = Modifier.testTag("group_back_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Назад к списку",
                modifier = Modifier.size(18.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.accent,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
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

        if (trailingExtra != null) {
            trailingExtra()
        }

        if (canPlayAll) {
            NeumorphicIconButton(
                onClick = onPlayAll,
                size = 38.dp,
                shadowElevation = 3.dp,
                inactiveTint = colors.accent,
                modifier = Modifier.testTag("group_play_all_button")
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Воспроизвести всё",
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun AlbumGroupList(
    groups: List<AlbumGroup>,
    currentSongId: Long?,
    isPlaying: Boolean = false,
    onSelectAlbum: (AlbumGroup) -> Unit,
    onPlayAlbum: (List<Song>) -> Unit,
    onDeleteAlbum: (AlbumGroup) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NeumorphicTheme.colors
    var deletingAlbum by remember { mutableStateOf<AlbumGroup?>(null) }

    if (groups.isEmpty()) {
        EmptyLibraryPlaceholder(
            icon = AppIcons.Album,
            message = "Альбомы не найдены",
            modifier = modifier
        )
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(groups, key = { it.name }) { group ->
            val containsCurrent = currentSongId != null && group.songs.any { it.id == currentSongId }
            var menuExpanded by remember(group.name) { mutableStateOf(false) }

            GroupRowCard(
                title = group.name,
                subtitle = "${group.artist} • ${formatTrackCount(group.songs.size)}",
                isActive = containsCurrent,
                isPlayActive = containsCurrent && isPlaying,
                onClick = { onSelectAlbum(group) },
                onPlayClick = { onPlayAlbum(group.songs) },
                trailingExtra = {
                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(34.dp)
                                .testTag("album_menu_${group.name.hashCode()}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Действия с альбомом ${group.name}",
                                tint = colors.textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            modifier = Modifier.background(colors.surfaceDialog)
                        ) {
                            if (group.songs.isNotEmpty()) {
                                DropdownMenuItem(
                                    text = { Text("Воспроизвести альбом", color = colors.textPrimary, fontSize = 14.sp) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = null,
                                            tint = colors.accent
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onPlayAlbum(group.songs)
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Удалить альбом из плеера", color = colors.accent, fontSize = 14.sp) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = AppIcons.DeleteOutline,
                                        contentDescription = null,
                                        tint = colors.accent
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    deletingAlbum = group
                                },
                                modifier = Modifier.testTag("album_menu_delete_${group.name.hashCode()}")
                            )
                        }
                    }
                },
                testTag = "album_group_${group.name.hashCode()}",
                leadingContent = {
                    val art = group.albumArtUri
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .neumorphic(NeumorphicStyle.CircleInset(shadowElevation = 3.dp))
                            .padding(3.dp)
                            .clip(CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        TrackAlbumArtImage(
                            artUri = art,
                            contentDescription = group.name,
                            modifier = Modifier.fillMaxSize(),
                            shape = CircleShape
                        )
                    }
                }
            )
        }
    }

    deletingAlbum?.let { target ->
        Dialog(onDismissRequest = { deletingAlbum = null }) {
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
                        text = "Удалить альбом из плеера?",
                        color = colors.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Альбом «${target.name}» (${formatTrackCount(target.songs.size)}) будет скрыт из медиатеки и очереди воспроизведения.\n\nФизические файлы на устройстве не удаляются. При необходимости скрытые треки можно восстановить в разделе «Настройки → Медиатека → Скрытые треки».",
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
                            onClick = { deletingAlbum = null },
                            cornerRadius = 12.dp,
                            shadowElevation = 3.dp,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("album_delete_dialog_cancel")
                        )
                        NeumorphicButton(
                            text = "Удалить",
                            inactiveTextColor = colors.accent,
                            onClick = {
                                val confirmed = target
                                deletingAlbum = null
                                onDeleteAlbum(confirmed)
                            },
                            cornerRadius = 12.dp,
                            shadowElevation = 4.dp,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("album_delete_dialog_confirm")
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FolderGroupList(
    groups: List<FolderGroup>,
    currentSongId: Long?,
    onSelectFolder: (FolderGroup) -> Unit,
    onPlayFolder: (List<Song>) -> Unit,
    modifier: Modifier = Modifier
) {
    if (groups.isEmpty()) {
        EmptyLibraryPlaceholder(
            icon = AppIcons.FolderOpen,
            message = "Папки не найдены",
            modifier = modifier
        )
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(groups, key = { it.path.ifEmpty { it.name } }) { group ->
            val containsCurrent = currentSongId != null && group.songs.any { it.id == currentSongId }
            GroupRowCard(
                title = group.name,
                subtitle = formatTrackCount(group.songs.size),
                isActive = containsCurrent,
                onClick = { onSelectFolder(group) },
                onPlayClick = { onPlayFolder(group.songs) },
                testTag = "folder_group_${group.path.hashCode()}",
                leadingContent = {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .neumorphic(NeumorphicStyle.Inset(cornerRadius = 12.dp, shadowElevation = 3.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = AppIcons.Folder,
                            contentDescription = null,
                            tint = if (containsCurrent) NeumorphicTheme.colors.accent else NeumorphicTheme.colors.textMuted,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            )
        }
    }
}

@Composable
fun PlaylistGroupList(
    groups: List<PlaylistGroup>,
    smartGroups: List<SmartPlaylistGroup>,
    currentSongId: Long?,
    isPlaying: Boolean = false,
    onCreatePlaylistClick: () -> Unit,
    onSelectPlaylist: (PlaylistGroup) -> Unit,
    onPlayPlaylist: (List<Song>) -> Unit,
    onRenamePlaylist: (Long, String) -> Unit,
    onDuplicatePlaylist: (Long) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onSelectSmartPlaylist: (SmartPlaylistKind) -> Unit,
    onPlaySmartPlaylist: (List<Song>) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NeumorphicTheme.colors
    var renamingPlaylist by remember { mutableStateOf<PlaylistGroup?>(null) }
    var deletingPlaylist by remember { mutableStateOf<PlaylistGroup?>(null) }

    Column(modifier = modifier.fillMaxWidth()) {
        NeumorphicButton(
            text = "+ Создать плейлист",
            onClick = onCreatePlaylistClick,
            cornerRadius = 12.dp,
            shadowElevation = 4.dp,
            fontSize = 13.sp,
            inactiveTextColor = colors.textPrimary,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp)
                .height(42.dp)
                .testTag("library_create_playlist_button")
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (smartGroups.isNotEmpty()) {
                item(key = "smart_playlists_header") {
                    Text(
                        text = "Умные плейлисты",
                        color = colors.textMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                    )
                }

                items(smartGroups, key = { "smart_${it.kind.name}" }) { smart ->
                    val containsCurrent = currentSongId != null && smart.songs.any { it.id == currentSongId }
                    val smartIcon = when (smart.kind) {
                        SmartPlaylistKind.RECENTLY_ADDED -> AppIcons.Schedule
                        SmartPlaylistKind.MOST_PLAYED -> AppIcons.TrendingUp
                        SmartPlaylistKind.FAVORITES -> Icons.Default.Favorite
                        SmartPlaylistKind.UNPLAYED -> AppIcons.Explore
                    }
                    GroupRowCard(
                        title = smart.kind.title,
                        subtitle = "${smart.kind.subtitle} • ${formatTrackCount(smart.songs.size)}",
                        isActive = containsCurrent,
                        isPlayActive = containsCurrent && isPlaying,
                        onClick = { onSelectSmartPlaylist(smart.kind) },
                        onPlayClick = if (smart.songs.isNotEmpty()) {
                            { onPlaySmartPlaylist(smart.songs) }
                        } else null,
                        testTag = "smart_playlist_${smart.kind.name.lowercase()}",
                        leadingContent = {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .neumorphic(NeumorphicStyle.Inset(cornerRadius = 12.dp, shadowElevation = 3.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = smartIcon,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    )
                }
            }

            item(key = "user_playlists_header") {
                Text(
                    text = "Мои плейлисты",
                    color = colors.textMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                )
            }

            if (groups.isEmpty()) {
                item(key = "user_playlists_empty") {
                    EmptyLibraryPlaceholder(
                        icon = AppIcons.PlaylistPlay,
                        message = "Создайте свой первый плейлист выше"
                    )
                }
            } else {
                items(groups, key = { it.playlist.playlistId }) { group ->
                    val containsCurrent = currentSongId != null && group.songs.any { it.id == currentSongId }
                    var menuExpanded by remember(group.playlist.playlistId) { mutableStateOf(false) }

                    GroupRowCard(
                        title = group.playlist.name,
                        subtitle = formatTrackCount(group.songs.size),
                        isActive = containsCurrent,
                        isPlayActive = containsCurrent && isPlaying,
                        onClick = { onSelectPlaylist(group) },
                        onPlayClick = if (group.songs.isNotEmpty()) {
                            { onPlayPlaylist(group.songs) }
                        } else null,
                        trailingExtra = {
                            Box {
                                IconButton(
                                    onClick = { menuExpanded = true },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(34.dp)
                                        .testTag("playlist_menu_${group.playlist.playlistId}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MoreVert,
                                        contentDescription = "Действия с плейлистом",
                                        tint = colors.textMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                DropdownMenu(
                                    expanded = menuExpanded,
                                    onDismissRequest = { menuExpanded = false },
                                    modifier = Modifier.background(colors.surfaceDialog)
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Переименовать", color = colors.textPrimary, fontSize = 14.sp) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = null,
                                                tint = colors.accent
                                            )
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            renamingPlaylist = group
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Дублировать", color = colors.textPrimary, fontSize = 14.sp) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = AppIcons.ContentCopy,
                                                contentDescription = null,
                                                tint = colors.textPrimary
                                            )
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            onDuplicatePlaylist(group.playlist.playlistId)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Удалить плейлист", color = colors.accent, fontSize = 14.sp) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = AppIcons.DeleteOutline,
                                                contentDescription = null,
                                                tint = colors.accent
                                            )
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            deletingPlaylist = group
                                        },
                                        modifier = Modifier.testTag("playlist_menu_delete_${group.playlist.playlistId}")
                                    )
                                }
                            }
                        },
                        testTag = "playlist_group_${group.playlist.playlistId}",
                        leadingContent = {
                            val playlistArt = group.songs.firstOrNull { it.albumArtUri != null }?.albumArtUri
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .neumorphic(NeumorphicStyle.Inset(cornerRadius = 12.dp, shadowElevation = 3.dp))
                                    .padding(3.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                TrackAlbumArtImage(
                                    artUri = playlistArt,
                                    contentDescription = group.playlist.name,
                                    modifier = Modifier.fillMaxSize(),
                                    shape = RoundedCornerShape(10.dp)
                                )
                            }
                        }
                    )
                }
            }
        }
    }

    renamingPlaylist?.let { target ->
        RenamePlaylistDialog(
            initialName = target.playlist.name,
            onDismiss = { renamingPlaylist = null },
            onConfirm = { newName ->
                onRenamePlaylist(target.playlist.playlistId, newName)
            }
        )
    }

    deletingPlaylist?.let { target ->
        Dialog(onDismissRequest = { deletingPlaylist = null }) {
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
                        text = "Удалить плейлист?",
                        color = colors.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Плейлист «${target.playlist.name}» (${formatTrackCount(target.songs.size)}) будет удалён.\n\nАудиофайлы на устройстве не удаляются.",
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
                            onClick = { deletingPlaylist = null },
                            cornerRadius = 12.dp,
                            shadowElevation = 3.dp,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("playlist_delete_dialog_cancel")
                        )
                        NeumorphicButton(
                            text = "Удалить",
                            inactiveTextColor = colors.accent,
                            onClick = {
                                val confirmed = target
                                deletingPlaylist = null
                                onDeletePlaylist(confirmed.playlist.playlistId)
                            },
                            cornerRadius = 12.dp,
                            shadowElevation = 4.dp,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("playlist_delete_dialog_confirm")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupRowCard(
    title: String,
    subtitle: String,
    isActive: Boolean,
    isPlayActive: Boolean = false,
    onClick: () -> Unit,
    onPlayClick: (() -> Unit)?,
    trailingExtra: (@Composable () -> Unit)? = null,
    testTag: String,
    leadingContent: @Composable () -> Unit
) {
    val colors = NeumorphicTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isHighlighted = isActive || isPressed

    val titleColor by animateColorAsState(
        targetValue = if (isHighlighted) colors.accent else colors.textPrimary,
        animationSpec = tween(durationMillis = 120),
        label = "group_title_color"
    )
    val style = if (isPressed) {
        NeumorphicStyle.Inset(cornerRadius = 16.dp)
    } else {
        NeumorphicStyle.Raised(cornerRadius = 16.dp, shadowElevation = 4.dp)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .neumorphic(style)
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = colors.accent.copy(alpha = 0.14f)),
                onClick = onClick
            )
            .padding(12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        leadingContent()

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = titleColor,
                fontSize = 15.sp,
                fontWeight = if (isHighlighted) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = colors.textMuted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (trailingExtra != null) {
            trailingExtra()
        }

        if (onPlayClick != null) {
            NeumorphicCompactPlayButton(
                isPlaying = isPlayActive,
                onClick = onPlayClick,
                modifier = Modifier.testTag("${testTag}_play")
            )
        }
    }
}

@Composable
fun EmptyLibraryPlaceholder(
    icon: ImageVector,
    message: String,
    modifier: Modifier = Modifier
) {
    val colors = NeumorphicTheme.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.textMuted,
                modifier = Modifier.size(40.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = message,
                color = colors.textMuted,
                fontSize = 14.sp
            )
        }
    }
}

fun formatTrackCount(count: Int): String {
    val mod100 = count % 100
    val mod10 = count % 10
    val word = when {
        mod100 in 11..14 -> "треков"
        mod10 == 1 -> "трек"
        mod10 in 2..4 -> "трека"
        else -> "треков"
    }
    return "$count $word"
}

fun formatGroupCount(count: Int, one: String, few: String, many: String): String {
    val mod100 = count % 100
    val mod10 = count % 10
    val word = when {
        mod100 in 11..14 -> many
        mod10 == 1 -> one
        mod10 in 2..4 -> few
        else -> many
    }
    return "$count $word"
}

fun formatDurationShort(ms: Long): String {
    val safeMs = ms.coerceAtLeast(0L)
    val totalMinutes = TimeUnit.MILLISECONDS.toMinutes(safeMs)
    val seconds = TimeUnit.MILLISECONDS.toSeconds(safeMs) - TimeUnit.MINUTES.toSeconds(totalMinutes)
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return if (hours > 0L) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%d:%02d", minutes, seconds)
    }
}

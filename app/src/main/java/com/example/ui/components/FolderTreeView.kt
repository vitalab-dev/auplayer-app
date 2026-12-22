package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.model.Song
import com.example.ui.FolderNode
import com.example.ui.theme.AppIcons
import com.example.ui.theme.LocalHapticsEnabled
import com.example.ui.theme.NeumorphicStyle
import com.example.ui.theme.NeumorphicTheme
import com.example.ui.theme.neumorphic

sealed interface FolderTreeRowItem {
    val rowKey: String
    val depth: Int

    data class FolderItem(
        val node: FolderNode,
        override val depth: Int,
        val isExpanded: Boolean,
        val hasActiveTrackInside: Boolean
    ) : FolderTreeRowItem {
        override val rowKey: String = "dir_${node.id}_d$depth"
    }

    data class TrackItem(
        val parentNodeId: String,
        val song: Song,
        val folderTracks: List<Song>,
        override val depth: Int
    ) : FolderTreeRowItem {
        override val rowKey: String = "trk_${parentNodeId}_${song.id}_${song.uri.hashCode()}_d$depth"
    }
}

fun collectExpandableFolderIds(nodes: List<FolderNode>): Set<String> {
    val ids = LinkedHashSet<String>()
    fun walk(list: List<FolderNode>) {
        list.forEach { node ->
            if (node.subfolders.isNotEmpty() || node.directTracks.isNotEmpty()) {
                ids.add(node.id)
            }
            if (node.subfolders.isNotEmpty()) {
                walk(node.subfolders)
            }
        }
    }
    walk(nodes)
    return ids
}

private fun flattenFolderTree(
    nodes: List<FolderNode>,
    expandedFolderIds: Set<String>,
    currentSongId: Long?
): List<FolderTreeRowItem> {
    val rows = mutableListOf<FolderTreeRowItem>()

    fun containsSong(node: FolderNode, songId: Long): Boolean {
        if (node.directTracks.any { it.id == songId }) return true
        return node.subfolders.any { containsSong(it, songId) }
    }

    fun appendLevel(list: List<FolderNode>, depth: Int) {
        list.forEach { node ->
            val isExpanded = expandedFolderIds.contains(node.id)
            val hasActive = currentSongId != null && containsSong(node, currentSongId)
            rows.add(
                FolderTreeRowItem.FolderItem(
                    node = node,
                    depth = depth,
                    isExpanded = isExpanded,
                    hasActiveTrackInside = hasActive
                )
            )
            if (isExpanded) {
                // 1. Subfolders (collapsed by default) indented by depth + 1
                appendLevel(node.subfolders, depth + 1)
                // 2. Direct audio files in this folder immediately below subfolders
                val queueSource = node.collectAllTracks().ifEmpty { node.directTracks }
                node.directTracks.forEach { song ->
                    rows.add(
                        FolderTreeRowItem.TrackItem(
                            parentNodeId = node.id,
                            song = song,
                            folderTracks = queueSource,
                            depth = depth + 1
                        )
                    )
                }
            }
        }
    }

    appendLevel(nodes, 0)
    return rows
}

@Composable
fun FolderTreeView(
    nodes: List<FolderNode>,
    expandedFolderIds: Set<String>,
    currentSongId: Long?,
    isAudioPlaying: Boolean,
    favoriteSongIds: Set<Long>,
    playCounts: Map<Long, Int>,
    isScanning: Boolean,
    onToggleExpand: (String) -> Unit,
    onPlayFolder: (FolderNode) -> Unit,
    onRemoveFolder: (FolderNode) -> Unit,
    onPlayTrack: (Song, List<Song>) -> Unit,
    onPlayPauseTrack: (Song, List<Song>) -> Unit,
    onToggleFavorite: (Song) -> Unit,
    onShowTrackActions: (Song) -> Unit,
    onAddFolderClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NeumorphicTheme.colors
    var folderPendingRemoval by remember { mutableStateOf<FolderNode?>(null) }
    val flattenedRows = remember(nodes, expandedFolderIds, currentSongId) {
        flattenFolderTree(nodes, expandedFolderIds, currentSongId)
    }

    when {
        isScanning && nodes.isEmpty() -> {
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(
                        color = colors.accent,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(32.dp)
                    )
                    Text(
                        text = "Сканирование дерева папок...",
                        color = colors.textMuted,
                        fontSize = 13.sp
                    )
                }
            }
        }

        nodes.isEmpty() -> {
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = AppIcons.FolderOpen,
                        contentDescription = null,
                        tint = colors.textMuted,
                        modifier = Modifier.size(42.dp)
                    )
                    Text(
                        text = "Папки с аудио пока не найдены",
                        color = colors.textMuted,
                        fontSize = 14.sp
                    )
                    NeumorphicButton(
                        text = "＋ Папка",
                        onClick = onAddFolderClick,
                        cornerRadius = 12.dp,
                        shadowElevation = 4.dp,
                        fontSize = 13.sp,
                        inactiveTextColor = colors.textPrimary,
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("empty_add_folder_button")
                    )
                }
            }
        }

        else -> {
            LazyColumn(
                modifier = modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isScanning) {
                    item(key = "scanning_banner") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                color = colors.accent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Обновление добавленных папок...",
                                color = colors.textMuted,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                items(
                    items = flattenedRows,
                    key = { it.rowKey }
                ) { row ->
                    when (row) {
                        is FolderTreeRowItem.FolderItem -> {
                            FolderTreeNodeRow(
                                item = row,
                                isAudioPlaying = isAudioPlaying,
                                onToggleExpand = { onToggleExpand(row.node.id) },
                                onPlayFolder = { onPlayFolder(row.node) },
                                onRequestRemove = { folderPendingRemoval = row.node }
                            )
                        }

                        is FolderTreeRowItem.TrackItem -> {
                            val isActive = row.song.id == currentSongId
                            FolderTreeTrackRow(
                                song = row.song,
                                depth = row.depth,
                                isActive = isActive,
                                isPlaying = isActive && isAudioPlaying,
                                playCount = playCounts[row.song.id] ?: 0,
                                onClick = { onPlayTrack(row.song, row.folderTracks) },
                                onLongClick = { onShowTrackActions(row.song) },
                                onPlayPauseClick = { onPlayPauseTrack(row.song, row.folderTracks) },
                                onMoreClick = { onShowTrackActions(row.song) }
                            )
                        }
                    }
                }
            }
        }
    }

    folderPendingRemoval?.let { target ->
        Dialog(onDismissRequest = { folderPendingRemoval = null }) {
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
                        text = "Удалить папку из плеера?",
                        color = colors.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (target.isUserRoot) {
                            "Папка «${target.name}» будет убрана из списка добавленных папок плеера.\n\nФизические файлы и сама папка на устройстве не удаляются. При необходимости её можно снова добавить кнопкой «＋ Папка»."
                        } else {
                            "Папка «${target.name}» и её треки будут скрыты из дерева плеера.\n\nФизические файлы на устройстве не удаляются. Восстановить скрытые папки можно в разделе «Настройки → Медиатека → Скрытые папки»."
                        },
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
                            onClick = { folderPendingRemoval = null },
                            cornerRadius = 12.dp,
                            shadowElevation = 3.dp,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("folder_remove_dialog_cancel")
                        )
                        NeumorphicButton(
                            text = "Удалить",
                            inactiveTextColor = colors.accent,
                            onClick = {
                                val confirmed = target
                                folderPendingRemoval = null
                                onRemoveFolder(confirmed)
                            },
                            cornerRadius = 12.dp,
                            shadowElevation = 4.dp,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("folder_remove_dialog_confirm")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IndentationGuideWrapper(
    depth: Int,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = NeumorphicTheme.colors
    val clampedDepth = depth.coerceIn(0, 6)
    val indentStepDp = 16.dp
    val lineColor = colors.textMuted.copy(alpha = 0.22f)

    Box(modifier = Modifier.fillMaxWidth()) {
        if (clampedDepth > 0) {
            Canvas(
                modifier = Modifier
                    .matchParentSize()
            ) {
                val stepPx = indentStepDp.toPx()
                val strokePx = 1.5.dp.toPx()
                for (level in 0 until clampedDepth) {
                    val x = level * stepPx + stepPx * 0.45f
                    drawLine(
                        color = lineColor,
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = strokePx,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = indentStepDp * clampedDepth),
            content = content
        )
    }
}

@Composable
private fun FolderTreeNodeRow(
    item: FolderTreeRowItem.FolderItem,
    isAudioPlaying: Boolean,
    onToggleExpand: () -> Unit,
    onPlayFolder: () -> Unit,
    onRequestRemove: () -> Unit
) {
    var menuExpanded by remember(item.node.id) { mutableStateOf(false) }
    val colors = NeumorphicTheme.colors
    val haptics = LocalHapticFeedback.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val node = item.node
    val canExpand = node.subfolders.isNotEmpty() || node.directTracks.isNotEmpty()
    val chevronRotation by animateFloatAsState(
        targetValue = if (item.isExpanded) 90f else 0f,
        animationSpec = tween(220),
        label = "folder_chevron_rot"
    )
    val subtitle = buildString {
        if (node.subfolders.isNotEmpty()) {
            append(formatGroupCount(node.subfolders.size, "подпапка", "подпапки", "подпапок"))
            append(" • ")
        }
        append(formatTrackCount(node.trackCount))
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val rowStyle = if (isPressed) {
        NeumorphicStyle.Inset(cornerRadius = 15.dp, shadowElevation = 4.dp)
    } else {
        NeumorphicStyle.Raised(cornerRadius = 15.dp, shadowElevation = 4.dp)
    }

    IndentationGuideWrapper(depth = item.depth) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .neumorphic(rowStyle)
                .clip(RoundedCornerShape(15.dp))
                .clickable(
                    enabled = canExpand,
                    interactionSource = interactionSource,
                    indication = ripple(color = colors.accent.copy(alpha = 0.16f)),
                    role = Role.Button,
                    onClick = {
                        if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleExpand()
                    }
                )
                .padding(horizontal = 10.dp, vertical = 9.dp)
                .testTag("folder_tree_node_${node.id.hashCode()}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Chevron
            Icon(
                imageVector = Icons.Default.KeyboardArrowRight,
                contentDescription = if (item.isExpanded) "Свернуть папку" else "Развернуть папку",
                tint = if (canExpand) {
                    if (item.isExpanded || item.hasActiveTrackInside) colors.accent else colors.textMuted
                } else colors.textMuted.copy(alpha = 0.3f),
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer { rotationZ = chevronRotation }
            )

            // Folder Icon Badge
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .neumorphic(NeumorphicStyle.Inset(cornerRadius = 11.dp, shadowElevation = 2.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when {
                        item.isExpanded -> AppIcons.FolderOpen
                        node.isUserRoot -> AppIcons.CreateNewFolder
                        else -> AppIcons.Folder
                    },
                    contentDescription = null,
                    tint = if (item.hasActiveTrackInside || node.isUserRoot) colors.accent else colors.textMuted,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = node.name,
                    color = if (item.hasActiveTrackInside) colors.accent else colors.textPrimary,
                    fontSize = 14.sp,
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

            Box {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(bounded = true, color = colors.accent.copy(alpha = 0.2f)),
                            role = Role.Button,
                            onClick = { menuExpanded = true }
                        )
                        .testTag("folder_menu_${node.id.hashCode()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Действия с папкой ${node.name}",
                        tint = colors.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    modifier = Modifier.background(colors.surfaceDialog)
                ) {
                    if (node.trackCount > 0) {
                        DropdownMenuItem(
                            text = { Text("Воспроизвести папку", color = colors.textPrimary, fontSize = 14.sp) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    tint = colors.accent
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onPlayFolder()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Удалить папку из плеера", color = colors.accent, fontSize = 14.sp) },
                        leadingIcon = {
                            Icon(
                                imageVector = AppIcons.DeleteOutline,
                                contentDescription = null,
                                tint = colors.accent
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onRequestRemove()
                        },
                        modifier = Modifier.testTag("folder_menu_remove_${node.id.hashCode()}")
                    )
                }
            }

            if (node.trackCount > 0) {
                NeumorphicCompactPlayButton(
                    isPlaying = item.hasActiveTrackInside && isAudioPlaying,
                    onClick = onPlayFolder,
                    contentDescription = if (item.hasActiveTrackInside && isAudioPlaying) {
                        "Пауза ${node.name}"
                    } else {
                        "Воспроизвести папку ${node.name}"
                    },
                    modifier = Modifier.testTag("play_folder_${node.id.hashCode()}")
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderTreeTrackRow(
    song: Song,
    depth: Int,
    isActive: Boolean,
    isPlaying: Boolean,
    playCount: Int,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onMoreClick: () -> Unit
) {
    val colors = NeumorphicTheme.colors
    val haptics = LocalHapticFeedback.current
    val hapticsEnabled = LocalHapticsEnabled.current

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val cardStyle = if (isPressed || isActive) {
        NeumorphicStyle.Inset(cornerRadius = 14.dp, shadowElevation = 4.dp)
    } else {
        NeumorphicStyle.Raised(cornerRadius = 14.dp, shadowElevation = 3.dp)
    }

    IndentationGuideWrapper(depth = depth) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .neumorphic(cardStyle)
                .clip(RoundedCornerShape(14.dp))
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = ripple(color = colors.accent.copy(alpha = 0.16f)),
                    onClick = {
                        if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClick()
                    },
                    onLongClick = {
                        if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongClick()
                    }
                )
                .padding(start = 10.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)
                .testTag("folder_tree_track_${song.id}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .neumorphic(NeumorphicStyle.CircleRaised(shadowElevation = 2.dp))
                    .padding(2.dp)
                    .clip(CircleShape),
                contentAlignment = Alignment.Center
            ) {
                TrackAlbumArtImage(
                    artUri = song.albumArtUri,
                    contentDescription = song.title,
                    modifier = Modifier.fillMaxSize(),
                    shape = CircleShape
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    color = if (isActive) colors.accent else colors.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append(song.artist)
                        if (song.duration > 0L) {
                            append(" • ")
                            append(formatDurationShort(song.duration))
                        }
                        if (playCount > 0) {
                            append(" • ♪$playCount")
                        }
                    },
                    color = colors.textMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = {
                    if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onMoreClick()
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(32.dp)
                    .testTag("folder_tree_track_more_${song.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "Меню трека",
                    tint = colors.textMuted,
                    modifier = Modifier.size(17.dp)
                )
            }

            NeumorphicCompactPlayButton(
                isPlaying = isPlaying,
                onClick = onPlayPauseClick,
                modifier = Modifier.testTag("folder_tree_track_play_${song.id}")
            )
        }
    }
}

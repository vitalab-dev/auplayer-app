package com.example.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Song
import com.example.data.preference.TrackSortOrder
import com.example.ui.AudioPlayerViewModel
import com.example.ui.HistoryMode
import com.example.ui.MusicFilter
import com.example.ui.MusicUiState
import com.example.ui.PlaylistSortOrder
import com.example.ui.components.*
import com.example.ui.theme.AppIcons
import com.example.ui.theme.LocalHapticsEnabled
import com.example.ui.theme.NeumorphicStyle
import com.example.ui.theme.NeumorphicTheme
import com.example.ui.theme.neumorphic

@Composable
fun LibraryScreen(
    viewModel: AudioPlayerViewModel,
    onNavigateToNowPlaying: () -> Unit,
    onNavigateToSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = NeumorphicTheme.colors
    val context = LocalContext.current

    var showSortOptions by remember { mutableStateOf(false) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var actionSheetSong by remember { mutableStateOf<Song?>(null) }
    var playlistTargetSong by remember { mutableStateOf<Song?>(null) }
    var tagEditorSong by remember { mutableStateOf<Song?>(null) }
    var isPlaylistReorderMode by remember(uiState.selectedPlaylistId) { mutableStateOf(false) }
    var detailPlaylistPendingDelete by remember(uiState.selectedPlaylistId) { mutableStateOf<Pair<Long, String>?>(null) }
    var detailPlaylistPendingRename by remember(uiState.selectedPlaylistId) { mutableStateOf<Pair<Long, String>?>(null) }
    var detailAlbumPendingDelete by remember(uiState.selectedAlbum) { mutableStateOf<String?>(null) }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {}
            viewModel.addRootFolderUri(treeUri)
            Toast.makeText(context, "Папка добавлена в дерево", Toast.LENGTH_SHORT).show()
        }
    }

    val hasDrillDown = uiState.selectedAlbum != null ||
        uiState.selectedFolder != null ||
        uiState.selectedPlaylistId != null ||
        uiState.selectedSmartPlaylist != null
    val isHistoryTab = uiState.selectedFilter == MusicFilter.RECENT
    val isPlaylistDrillDown = uiState.selectedFilter == MusicFilter.PLAYLISTS &&
        (uiState.selectedPlaylistId != null || uiState.selectedSmartPlaylist != null)
    val isShowingGroupCards = !hasDrillDown && (
        uiState.selectedFilter == MusicFilter.ALBUMS ||
            uiState.selectedFilter == MusicFilter.FOLDERS ||
            uiState.selectedFilter == MusicFilter.PLAYLISTS
        )

    BackHandler(
        enabled = hasDrillDown ||
            uiState.selectedFilter == MusicFilter.PLAYLISTS ||
            uiState.selectedFilter == MusicFilter.RECENT
    ) {
        viewModel.clearGroupSelection()
    }

    LaunchedEffect(uiState.useManualPlaylistOrder) {
        if (!uiState.useManualPlaylistOrder) {
            isPlaylistReorderMode = false
        }
    }

    val songs = remember(
        uiState.songs,
        uiState.selectedFilter,
        uiState.selectedAlbum,
        uiState.selectedFolder,
        uiState.selectedPlaylistId,
        uiState.selectedSmartPlaylist,
        uiState.playlistSongMap,
        uiState.playlistOrderedSongIds,
        uiState.useManualPlaylistOrder,
        uiState.searchQuery,
        uiState.favoriteSongIds,
        uiState.sortOrder,
        uiState.sortAscending,
        uiState.recentSongIds,
        uiState.playCounts,
        uiState.historyMode
    ) {
        viewModel.filteredSongs()
    }

    LaunchedEffect(uiState.songs.size) {
        if (uiState.songs.isEmpty()) {
            viewModel.loadLibraryIfPermitted()
        }
    }

    val albumGroups = remember(
        uiState.songs,
        uiState.searchQuery,
        uiState.sortOrder,
        uiState.sortAscending
    ) {
        viewModel.albumGroups()
    }

    val folderTreeNodes = remember(
        uiState.songs,
        uiState.userFolderTreeNodes,
        uiState.excludedFolders,
        uiState.excludedSongIds,
        uiState.searchQuery,
        uiState.sortOrder,
        uiState.sortAscending
    ) {
        viewModel.folderTree()
    }
    val allExpandableFolderIds = remember(folderTreeNodes) {
        collectExpandableFolderIds(folderTreeNodes)
    }
    val totalFolderTracks = remember(folderTreeNodes) {
        folderTreeNodes.sumOf { it.trackCount }
    }

    val playlistGroups = remember(
        uiState.playlists,
        uiState.playlistOrderedSongIds,
        uiState.songs,
        uiState.searchQuery,
        uiState.playlistSortOrder,
        uiState.playlistSortAscending,
        uiState.sortOrder,
        uiState.sortAscending,
        uiState.useManualPlaylistOrder
    ) {
        viewModel.playlistGroups()
    }

    val smartPlaylistGroups = remember(
        uiState.songs,
        uiState.favoriteSongIds,
        uiState.playCounts,
        uiState.searchQuery,
        uiState.sortOrder,
        uiState.sortAscending
    ) {
        viewModel.smartPlaylistGroups()
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(colors.backgroundTop, colors.backgroundBottom)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        val useNavRail = maxWidth >= 640.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useNavRail) {
                LibraryNavigationRail(
                    uiState = uiState,
                    onSelectFilter = { viewModel.setFilter(it) },
                    onOpenPlayer = onNavigateToNowPlaying,
                    onOpenSettings = onNavigateToSettings
                )
            }

            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                    Spacer(modifier = Modifier.height(if (useNavRail) 12.dp else 14.dp))

                    if (!useNavRail) {
                        // Portrait Header: Playlists + History (left), Centered Cover + actions, Settings (right)
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.align(Alignment.TopStart),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Tactile3DCircleButton(
                                    onClick = {
                                        if (uiState.selectedFilter == MusicFilter.PLAYLISTS) {
                                            viewModel.setFilter(MusicFilter.ALL)
                                        } else {
                                            viewModel.setFilter(MusicFilter.PLAYLISTS)
                                        }
                                    },
                                    size = 42.dp,
                                    isActive = uiState.selectedFilter == MusicFilter.PLAYLISTS,
                                    inactiveTint = colors.textPrimary,
                                    modifier = Modifier.testTag("library_playlists_button")
                                ) {
                                    Icon(
                                        imageVector = AppIcons.PlaylistPlay,
                                        contentDescription = "Плейлисты",
                                        modifier = Modifier.size(21.dp)
                                    )
                                }

                                Tactile3DCircleButton(
                                    onClick = {
                                        if (uiState.selectedFilter == MusicFilter.RECENT) {
                                            viewModel.setFilter(MusicFilter.ALL)
                                        } else {
                                            viewModel.setFilter(MusicFilter.RECENT)
                                        }
                                    },
                                    size = 42.dp,
                                    isActive = uiState.selectedFilter == MusicFilter.RECENT,
                                    inactiveTint = colors.textPrimary,
                                    modifier = Modifier.testTag("library_history_button")
                                ) {
                                    Icon(
                                        imageVector = AppIcons.History,
                                        contentDescription = "История и частые",
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }

                            Tactile3DCircleButton(
                                onClick = onNavigateToSettings,
                                size = 42.dp,
                                inactiveTint = colors.textPrimary,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .testTag("library_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = "Настройки",
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                val coverInteraction = remember { MutableInteractionSource() }
                                val coverPressed by coverInteraction.collectIsPressedAsState()

                                Box(
                                    modifier = Modifier
                                        .size(80.dp)
                                        .neumorphic(
                                            if (coverPressed) NeumorphicStyle.CircleInset(shadowElevation = 6.dp)
                                            else NeumorphicStyle.CircleRaised(shadowElevation = 8.dp)
                                        )
                                        .padding(6.dp)
                                        .clip(CircleShape)
                                        .clickable(
                                            interactionSource = coverInteraction,
                                            indication = ripple(color = colors.accent.copy(alpha = 0.16f)),
                                            onClick = onNavigateToNowPlaying
                                        )
                                        .testTag("library_cover_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val coverUri = if (uiState.currentSong != null) {
                                        uiState.currentSong?.albumArtUri
                                    } else {
                                        uiState.songs.firstOrNull { it.albumArtUri != null }?.albumArtUri
                                    }
                                    TrackAlbumArtImage(
                                        artUri = coverUri,
                                        contentDescription = "Обложка плейлиста",
                                        modifier = Modifier.fillMaxSize(),
                                        shape = CircleShape
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val isFav = uiState.currentSong != null &&
                                        uiState.favoriteSongIds.contains(uiState.currentSong?.id)

                                    NeumorphicIconButton(
                                        onClick = { uiState.currentSong?.let { viewModel.toggleFavorite(it) } },
                                        size = 42.dp,
                                        isActive = isFav,
                                        enabled = uiState.currentSong != null,
                                        modifier = Modifier.testTag("library_favorite_button")
                                    ) {
                                        Icon(
                                            imageVector = if (isFav) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                                            contentDescription = "Избранное",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }

                                    NeumorphicIconButton(
                                        onClick = onNavigateToNowPlaying,
                                        size = 42.dp,
                                        isActive = uiState.isPlaying,
                                        modifier = Modifier.testTag("library_open_player_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = "Открыть плеер",
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                    }

                    // Search Bar
                    OutlinedTextField(
                        value = uiState.searchQuery,
                        onValueChange = { viewModel.setSearchQuery(it) },
                        placeholder = {
                            Text(
                                "Поиск треков или исполнителей...",
                                color = colors.textMuted,
                                fontSize = 14.sp
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = "Поиск", tint = colors.textMuted)
                        },
                        trailingIcon = if (uiState.searchQuery.isNotEmpty()) {
                            {
                                IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Очистить поиск",
                                        tint = colors.textMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        } else null,
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .neumorphic(NeumorphicStyle.Inset(cornerRadius = 16.dp))
                            .testTag("library_search_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            disabledContainerColor = Color.Transparent,
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary,
                            cursorColor = colors.accent
                        ),
                        shape = RoundedCornerShape(16.dp)
                    )

                    if (!useNavRail) {
                        Spacer(modifier = Modifier.height(12.dp))

                        // 4 Filter Buttons - evenly distributed with equal width
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MusicFilter.primaryTabs.forEach { filter ->
                                val isSelected = uiState.selectedFilter == filter
                                val label = when (filter) {
                                    MusicFilter.ALL -> "Все"
                                    MusicFilter.FAVORITES -> "Избранное"
                                    MusicFilter.ALBUMS -> "Альбомы"
                                    MusicFilter.FOLDERS -> "Папки"
                                    MusicFilter.PLAYLISTS -> "Плейлисты"
                                    MusicFilter.RECENT -> "История"
                                }
                                NeumorphicButton(
                                    text = label,
                                    isActive = isSelected,
                                    onClick = { viewModel.setFilter(filter) },
                                    cornerRadius = 10.dp,
                                    shadowElevation = 3.dp,
                                    fontSize = 11.sp,
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                        .testTag("filter_tab_${filter.name.lowercase()}")
                                )
                            }
                        }
                    }

                    // History mode toggle bar (Недавние / Часто слушаемые)
                    if (isHistoryTab) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HistoryMode.entries.forEach { mode ->
                                NeumorphicButton(
                                    text = mode.label,
                                    isActive = uiState.historyMode == mode,
                                    onClick = { viewModel.setHistoryMode(mode) },
                                    cornerRadius = 10.dp,
                                    shadowElevation = 3.dp,
                                    fontSize = 12.sp,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .testTag("history_mode_${mode.name.lowercase()}")
                                )
                            }
                            if (uiState.recentSongIds.isNotEmpty() || uiState.playCounts.isNotEmpty()) {
                                NeumorphicIconButton(
                                    onClick = {
                                        viewModel.clearListeningHistory()
                                        Toast.makeText(context, "История очищена", Toast.LENGTH_SHORT).show()
                                    },
                                    size = 38.dp,
                                    shadowElevation = 3.dp,
                                    modifier = Modifier.testTag("history_clear_button")
                                ) {
                                    Icon(
                                        imageVector = AppIcons.DeleteSweep,
                                        contentDescription = "Очистить историю",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Drill-down header when inside an Album / Folder / Playlist
                    if (hasDrillDown) {
                        Spacer(modifier = Modifier.height(10.dp))
                        val (headerTitle, headerSub) = when {
                            uiState.selectedAlbum != null ->
                                uiState.selectedAlbum!! to "Альбом • ${formatTrackCount(songs.size)}"
                            uiState.selectedFolder != null -> {
                                val name = songs.firstOrNull()?.folderName
                                    ?: uiState.selectedFolder!!.substringAfterLast('/')
                                name to "Папка • ${formatTrackCount(songs.size)}"
                            }
                            uiState.selectedSmartPlaylist != null -> {
                                val smart = uiState.selectedSmartPlaylist!!
                                smart.title to "Умный плейлист • ${formatTrackCount(songs.size)}"
                            }
                            else -> {
                                val plName = uiState.playlists
                                    .firstOrNull { it.playlistId == uiState.selectedPlaylistId }?.name
                                    ?: "Плейлист"
                                plName to "Плейлист • ${formatTrackCount(songs.size)}"
                            }
                        }
                        GroupDrillDownHeader(
                            title = headerTitle,
                            subtitle = headerSub,
                            canPlayAll = songs.isNotEmpty(),
                            onBack = { viewModel.clearGroupSelection() },
                            onPlayAll = {
                                songs.firstOrNull()?.let { first ->
                                    viewModel.playSong(first, sourceList = songs)
                                    onNavigateToNowPlaying()
                                }
                            },
                            trailingExtra = when {
                                uiState.selectedPlaylistId != null -> {
                                    {
                                        val activePlaylistId = uiState.selectedPlaylistId!!
                                        val activePlaylistName = uiState.playlists
                                            .firstOrNull { it.playlistId == activePlaylistId }?.name
                                            ?: "Плейлист"
                                        var detailMenuExpanded by remember(activePlaylistId) { mutableStateOf(false) }

                                        if (songs.size > 1 && uiState.searchQuery.isBlank()) {
                                            val active = isPlaylistReorderMode
                                            val reorderInteraction = remember { MutableInteractionSource() }
                                            val isReorderPressed by reorderInteraction.collectIsPressedAsState()
                                            val reorderDepressed = active || isReorderPressed
                                            Row(
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .height(38.dp)
                                                    .tactile3DPillSurface(cornerRadius = 10.dp, isDepressed = reorderDepressed)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable(
                                                        interactionSource = reorderInteraction,
                                                        indication = ripple(color = colors.accent.copy(alpha = 0.16f)),
                                                        role = Role.Button,
                                                        onClick = {
                                                            val next = !isPlaylistReorderMode
                                                            if (next) {
                                                                viewModel.setUseManualPlaylistOrder()
                                                            }
                                                            isPlaylistReorderMode = next
                                                        }
                                                    )
                                                    .padding(horizontal = 10.dp)
                                                    .testTag("playlist_reorder_toggle"),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = AppIcons.SwapVert,
                                                    contentDescription = "Изменить порядок треков",
                                                    tint = if (active) colors.accent else colors.textPrimary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = "Порядок",
                                                    color = if (active) colors.accent else colors.textPrimary,
                                                    fontSize = 11.sp,
                                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                                    maxLines = 1
                                                )
                                            }
                                        }

                                        Box {
                                            NeumorphicIconButton(
                                                onClick = { detailMenuExpanded = true },
                                                size = 38.dp,
                                                shadowElevation = 3.dp,
                                                inactiveTint = colors.textMuted,
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("playlist_detail_menu_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.MoreVert,
                                                    contentDescription = "Действия с плейлистом",
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            DropdownMenu(
                                                expanded = detailMenuExpanded,
                                                onDismissRequest = { detailMenuExpanded = false },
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
                                                        detailMenuExpanded = false
                                                        detailPlaylistPendingRename = activePlaylistId to activePlaylistName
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
                                                        detailMenuExpanded = false
                                                        detailPlaylistPendingDelete = activePlaylistId to activePlaylistName
                                                    },
                                                    modifier = Modifier.testTag("playlist_detail_menu_delete")
                                                )
                                            }
                                        }
                                    }
                                }

                                uiState.selectedAlbum != null -> {
                                    {
                                        val activeAlbumName = uiState.selectedAlbum!!
                                        var albumMenuExpanded by remember(activeAlbumName) { mutableStateOf(false) }

                                        Box {
                                            NeumorphicIconButton(
                                                onClick = { albumMenuExpanded = true },
                                                size = 38.dp,
                                                shadowElevation = 3.dp,
                                                inactiveTint = colors.textMuted,
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("album_detail_menu_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.MoreVert,
                                                    contentDescription = "Действия с альбомом",
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            DropdownMenu(
                                                expanded = albumMenuExpanded,
                                                onDismissRequest = { albumMenuExpanded = false },
                                                modifier = Modifier.background(colors.surfaceDialog)
                                            ) {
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
                                                        albumMenuExpanded = false
                                                        detailAlbumPendingDelete = activeAlbumName
                                                    },
                                                    modifier = Modifier.testTag("album_detail_menu_delete")
                                                )
                                            }
                                        }
                                    }
                                }

                                else -> null
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    val isPlaylistsOverview = isShowingGroupCards && uiState.selectedFilter == MusicFilter.PLAYLISTS
                    val isFoldersOverview = isShowingGroupCards && uiState.selectedFilter == MusicFilter.FOLDERS
                    val isUserPlaylistDrillDown = uiState.selectedPlaylistId != null
                    val isSmartPlaylistDrillDown = uiState.selectedSmartPlaylist != null
                    val showSortBar = !isHistoryTab && !isSmartPlaylistDrillDown

                    // Count + Sort bar
                    val countText = when {
                        isShowingGroupCards && uiState.selectedFilter == MusicFilter.ALBUMS ->
                            formatGroupCount(albumGroups.size, "альбом", "альбома", "альбомов")
                        isFoldersOverview ->
                            "${folderTreeNodes.size} корн. пап. • $totalFolderTracks трек."
                        isPlaylistsOverview ->
                            "${formatGroupCount(playlistGroups.size, "плейлист", "плейлиста", "плейлистов")} • ${smartPlaylistGroups.size} умных"
                        else -> formatTrackCount(songs.size)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = when {
                                isPlaylistsOverview ->
                                    "Плейлисты • $countText"
                                isHistoryTab ->
                                    "${uiState.historyMode.label} • $countText"
                                isUserPlaylistDrillDown && isPlaylistReorderMode ->
                                    "$countText • режим порядка"
                                else -> countText
                            },
                            color = colors.textMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                                .testTag("library_track_count")
                        )

                        if (showSortBar) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                when {
                                    isFoldersOverview -> {
                                        val allExpanded = allExpandableFolderIds.isNotEmpty() &&
                                            uiState.expandedFolderIds.containsAll(allExpandableFolderIds)
                                        val folderSortRotation by animateFloatAsState(
                                            targetValue = if (uiState.sortAscending) 0f else 180f,
                                            animationSpec = tween(220),
                                            label = "folder_sort_arrow_rot"
                                        )

                                        // + Папка 3D tactile button
                                        val addFolderInteraction = remember { MutableInteractionSource() }
                                        val isAddFolderPressed by addFolderInteraction.collectIsPressedAsState()
                                        Row(
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .height(36.dp)
                                                .tactile3DPillSurface(cornerRadius = 12.dp, isDepressed = isAddFolderPressed)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable(
                                                    interactionSource = addFolderInteraction,
                                                    indication = ripple(color = colors.accent.copy(alpha = 0.18f)),
                                                    role = Role.Button,
                                                    onClick = { folderPickerLauncher.launch(null) }
                                                )
                                                .padding(horizontal = 11.dp)
                                                .testTag("add_folder_tree_button"),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "＋ Папка",
                                                color = colors.textPrimary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1
                                            )
                                        }

                                        // Compact ⇅ Expand All / Collapse All 3D circular toggle button
                                        Tactile3DCircleButton(
                                            onClick = {
                                                viewModel.toggleExpandCollapseAllFolders(allExpandableFolderIds)
                                            },
                                            size = 36.dp,
                                            isActive = allExpanded,
                                            enabled = allExpandableFolderIds.isNotEmpty(),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("folders_expand_collapse_all_button")
                                        ) {
                                            Text(
                                                text = "⇅",
                                                color = if (allExpanded) colors.accent else colors.textPrimary,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }

                                        // Circular neumorphic Sort Arrow button (↑ / ↓) with smooth rotation
                                        NeumorphicIconButton(
                                            onClick = { viewModel.toggleSortDirection() },
                                            size = 36.dp,
                                            inactiveTint = if (!uiState.sortAscending) colors.accent else colors.textPrimary,
                                            shadowElevation = 3.dp,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("library_sort_direction_button")
                                        ) {
                                            Icon(
                                                imageVector = AppIcons.ArrowUpward,
                                                contentDescription = if (uiState.sortAscending) {
                                                    "Папки и треки по возрастанию"
                                                } else {
                                                    "Папки и треки по убыванию"
                                                },
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .graphicsLayer { rotationZ = folderSortRotation }
                                            )
                                        }
                                    }

                                    isPlaylistsOverview -> {
                                        SortToggleChip(
                                            label = uiState.playlistSortOrder.label,
                                            isExpanded = showSortOptions,
                                            onClick = { showSortOptions = !showSortOptions },
                                            modifier = Modifier.testTag("playlist_sort_toggle_button")
                                        )

                                        NeumorphicIconButton(
                                            onClick = { viewModel.togglePlaylistSortDirection() },
                                            size = 36.dp,
                                            inactiveTint = if (!uiState.playlistSortAscending) colors.accent else colors.textPrimary,
                                            shadowElevation = 3.dp,
                                            modifier = Modifier.testTag("playlist_sort_direction_button")
                                        ) {
                                            Icon(
                                                imageVector = if (uiState.playlistSortAscending) {
                                                    AppIcons.ArrowUpward
                                                } else {
                                                    AppIcons.ArrowDownward
                                                },
                                                contentDescription = if (uiState.playlistSortAscending) {
                                                    "Плейлисты по возрастанию"
                                                } else {
                                                    "Плейлисты по убыванию"
                                                },
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }

                                    isUserPlaylistDrillDown -> {
                                        SortToggleChip(
                                            label = if (uiState.useManualPlaylistOrder) "Свой" else uiState.sortOrder.label,
                                            isExpanded = showSortOptions,
                                            onClick = { showSortOptions = !showSortOptions },
                                            modifier = Modifier.testTag("library_sort_toggle_button")
                                        )

                                        NeumorphicIconButton(
                                            onClick = { viewModel.toggleSortDirection() },
                                            size = 36.dp,
                                            inactiveTint = if (!uiState.useManualPlaylistOrder && !uiState.sortAscending) colors.accent else colors.textPrimary,
                                            shadowElevation = 3.dp,
                                            modifier = Modifier.testTag("library_sort_direction_button")
                                        ) {
                                            Icon(
                                                imageVector = if (uiState.sortAscending) {
                                                    AppIcons.ArrowUpward
                                                } else {
                                                    AppIcons.ArrowDownward
                                                },
                                                contentDescription = if (uiState.sortAscending) {
                                                    "По возрастанию"
                                                } else {
                                                    "По убыванию"
                                                },
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }

                                    else -> {
                                        if (!isShowingGroupCards) {
                                            SortToggleChip(
                                                label = uiState.sortOrder.label,
                                                isExpanded = showSortOptions,
                                                onClick = { showSortOptions = !showSortOptions },
                                                modifier = Modifier.testTag("library_sort_toggle_button")
                                            )
                                        }

                                        NeumorphicIconButton(
                                            onClick = { viewModel.toggleSortDirection() },
                                            size = 36.dp,
                                            inactiveTint = if (!uiState.sortAscending) colors.accent else colors.textPrimary,
                                            shadowElevation = 3.dp,
                                            modifier = Modifier.testTag("library_sort_direction_button")
                                        ) {
                                            Icon(
                                                imageVector = if (uiState.sortAscending) {
                                                    AppIcons.ArrowUpward
                                                } else {
                                                    AppIcons.ArrowDownward
                                                },
                                                contentDescription = if (uiState.sortAscending) {
                                                    "По возрастанию"
                                                } else {
                                                    "По убыванию"
                                                },
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = showSortOptions && showSortBar && (!isShowingGroupCards || isPlaylistsOverview),
                        enter = expandVertically(animationSpec = tween(180)) + fadeIn(animationSpec = tween(150)),
                        exit = shrinkVertically(animationSpec = tween(160)) + fadeOut(animationSpec = tween(120))
                    ) {
                        when {
                            isPlaylistsOverview -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 10.dp, bottom = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PlaylistSortOrder.entries.forEach { order ->
                                        NeumorphicButton(
                                            text = order.label,
                                            isActive = uiState.playlistSortOrder == order,
                                            onClick = { viewModel.setPlaylistSortOrder(order) },
                                            cornerRadius = 10.dp,
                                            shadowElevation = 3.dp,
                                            fontSize = 11.sp,
                                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(38.dp)
                                                .testTag("playlist_sort_${order.name.lowercase()}")
                                        )
                                    }
                                }
                            }

                            isUserPlaylistDrillDown -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 10.dp, bottom = 4.dp)
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    NeumorphicButton(
                                        text = "Свой",
                                        isActive = uiState.useManualPlaylistOrder,
                                        onClick = { viewModel.setUseManualPlaylistOrder() },
                                        cornerRadius = 10.dp,
                                        shadowElevation = 3.dp,
                                        fontSize = 11.sp,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .height(38.dp)
                                            .testTag("playlist_sort_manual")
                                    )
                                    TrackSortOrder.entries.forEach { order ->
                                        NeumorphicButton(
                                            text = order.label,
                                            isActive = !uiState.useManualPlaylistOrder && uiState.sortOrder == order,
                                            onClick = { viewModel.setSortOrder(order) },
                                            cornerRadius = 10.dp,
                                            shadowElevation = 3.dp,
                                            fontSize = 11.sp,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .height(38.dp)
                                                .testTag("library_sort_${order.name.lowercase()}")
                                        )
                                    }
                                }
                            }

                            else -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 10.dp, bottom = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TrackSortOrder.entries.forEach { order ->
                                        NeumorphicButton(
                                            text = order.label,
                                            isActive = uiState.sortOrder == order,
                                            onClick = { viewModel.setSortOrder(order) },
                                            cornerRadius = 10.dp,
                                            shadowElevation = 3.dp,
                                            fontSize = 11.sp,
                                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(38.dp)
                                                .testTag("library_sort_${order.name.lowercase()}")
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                }

                // Main List Content
                when {
                    uiState.selectedFilter == MusicFilter.ALBUMS && uiState.selectedAlbum == null -> {
                        AlbumGroupList(
                            groups = albumGroups,
                            currentSongId = uiState.currentSong?.id,
                            isPlaying = uiState.isPlaying,
                            onSelectAlbum = { viewModel.selectAlbum(it.name) },
                            onPlayAlbum = { list ->
                                val containsCurrent = uiState.currentSong?.let { cur -> list.any { it.id == cur.id } } == true
                                if (containsCurrent && uiState.isPlaying) {
                                    viewModel.togglePlayPause()
                                } else {
                                    list.firstOrNull()?.let { viewModel.playSong(it, sourceList = list) }
                                }
                            },
                            onDeleteAlbum = { group ->
                                viewModel.excludeAlbum(group.name)
                                Toast.makeText(context, "Альбом «${group.name}» удалён из плеера", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    uiState.selectedFilter == MusicFilter.FOLDERS && uiState.selectedFolder == null -> {
                        FolderTreeView(
                            nodes = folderTreeNodes,
                            expandedFolderIds = uiState.expandedFolderIds,
                            currentSongId = uiState.currentSong?.id,
                            isAudioPlaying = uiState.isPlaying,
                            favoriteSongIds = uiState.favoriteSongIds,
                            playCounts = uiState.playCounts,
                            isScanning = uiState.isScanningFolders,
                            onToggleExpand = { folderId -> viewModel.toggleFolderExpanded(folderId) },
                            onPlayFolder = { node ->
                                val tracks = node.collectAllTracks()
                                val containsCurrent = uiState.currentSong?.let { cur ->
                                    tracks.any { it.id == cur.id }
                                } == true
                                if (containsCurrent && uiState.isPlaying) {
                                    viewModel.togglePlayPause()
                                } else {
                                    tracks.firstOrNull()?.let { viewModel.playSong(it, sourceList = tracks) }
                                }
                            },
                            onRemoveFolder = { node ->
                                viewModel.excludeFolderNode(node)
                                val msg = if (node.isUserRoot) {
                                    "Папка «${node.name}» убрана из списка"
                                } else {
                                    "Папка «${node.name}» скрыта из плеера"
                                }
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            },
                            onPlayTrack = { song, folderTracks ->
                                viewModel.playSong(song, sourceList = folderTracks)
                            },
                            onPlayPauseTrack = { song, folderTracks ->
                                if (uiState.currentSong?.id == song.id) {
                                    viewModel.togglePlayPause()
                                } else {
                                    viewModel.playSong(song, sourceList = folderTracks)
                                }
                            },
                            onToggleFavorite = { viewModel.toggleFavorite(it) },
                            onShowTrackActions = { actionSheetSong = it },
                            onAddFolderClick = { folderPickerLauncher.launch(null) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    uiState.selectedFilter == MusicFilter.PLAYLISTS &&
                        uiState.selectedPlaylistId == null &&
                        uiState.selectedSmartPlaylist == null -> {
                        PlaylistGroupList(
                            groups = playlistGroups,
                            smartGroups = smartPlaylistGroups,
                            currentSongId = uiState.currentSong?.id,
                            isPlaying = uiState.isPlaying,
                            onCreatePlaylistClick = { showCreatePlaylistDialog = true },
                            onSelectPlaylist = { viewModel.selectPlaylist(it.playlist.playlistId) },
                            onPlayPlaylist = { list ->
                                val containsCurrent = uiState.currentSong?.let { cur -> list.any { it.id == cur.id } } == true
                                if (containsCurrent && uiState.isPlaying) {
                                    viewModel.togglePlayPause()
                                } else {
                                    list.firstOrNull()?.let { viewModel.playSong(it, sourceList = list) }
                                }
                            },
                            onRenamePlaylist = { id, newName ->
                                viewModel.renamePlaylist(id, newName)
                                Toast.makeText(context, "Плейлист переименован", Toast.LENGTH_SHORT).show()
                            },
                            onDuplicatePlaylist = { id ->
                                viewModel.duplicatePlaylist(id)
                                Toast.makeText(context, "Создана копия плейлиста", Toast.LENGTH_SHORT).show()
                            },
                            onDeletePlaylist = { id ->
                                viewModel.deletePlaylist(id)
                                Toast.makeText(context, "Плейлист удалён", Toast.LENGTH_SHORT).show()
                            },
                            onSelectSmartPlaylist = { viewModel.selectSmartPlaylist(it) },
                            onPlaySmartPlaylist = { list ->
                                val containsCurrent = uiState.currentSong?.let { cur -> list.any { it.id == cur.id } } == true
                                if (containsCurrent && uiState.isPlaying) {
                                    viewModel.togglePlayPause()
                                } else {
                                    list.firstOrNull()?.let { viewModel.playSong(it, sourceList = list) }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    uiState.isRefreshingLibrary && songs.isEmpty() -> {
                        EmptyLibraryPlaceholder(
                            icon = AppIcons.MusicNote,
                            message = "Загрузка медиатеки...",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    songs.isEmpty() -> {
                        EmptyLibraryPlaceholder(
                            icon = if (isHistoryTab) AppIcons.History else AppIcons.MusicOff,
                            message = when {
                                uiState.selectedFilter == MusicFilter.FAVORITES -> "Нет избранных треков"
                                isHistoryTab && uiState.historyMode == HistoryMode.RECENT ->
                                    "История прослушиваний пока пуста"
                                isHistoryTab && uiState.historyMode == HistoryMode.MOST_PLAYED ->
                                    "Пока нет статистики прослушиваний"
                                uiState.selectedSmartPlaylist != null -> "Подходящих треков пока нет"
                                uiState.selectedPlaylistId != null -> "В этом плейлисте пока нет треков"
                                else -> "Треки не найдены"
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    else -> {
                        val activePlaylistId = uiState.selectedPlaylistId
                        val canReorderHere = activePlaylistId != null &&
                            isPlaylistReorderMode &&
                            uiState.useManualPlaylistOrder &&
                            uiState.searchQuery.isBlank()
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
                                val isPlayingThis = uiState.currentSong?.id == song.id
                                val playCountBadge = if (
                                    (isHistoryTab && uiState.historyMode == HistoryMode.MOST_PLAYED) ||
                                    uiState.selectedSmartPlaylist == com.example.ui.SmartPlaylistKind.MOST_PLAYED
                                ) {
                                    uiState.playCounts[song.id] ?: 0
                                } else 0
                                TrackRowItem(
                                    song = song,
                                    isActive = isPlayingThis,
                                    isPlaying = uiState.isPlaying,
                                    playCountBadge = playCountBadge,
                                    progress = if (isPlayingThis && uiState.totalDuration > 0) {
                                        uiState.currentPosition.toFloat() / uiState.totalDuration.toFloat()
                                    } else 0f,
                                    onItemClick = {
                                        viewModel.playSong(song, sourceList = songs)
                                        onNavigateToNowPlaying()
                                    },
                                    onPlayPauseClick = {
                                        if (isPlayingThis) {
                                            viewModel.togglePlayPause()
                                        } else {
                                            viewModel.playSong(song, sourceList = songs)
                                        }
                                    },
                                    onMoreClick = if (!canReorderHere) {
                                        { actionSheetSong = song }
                                    } else null,
                                    canMoveUp = canReorderHere && index > 0,
                                    canMoveDown = canReorderHere && index < songs.lastIndex,
                                    onMoveUp = if (canReorderHere) {
                                        { viewModel.moveSongInPlaylist(activePlaylistId, index, index - 1) }
                                    } else null,
                                    onMoveDown = if (canReorderHere) {
                                        { viewModel.moveSongInPlaylist(activePlaylistId, index, index + 1) }
                                    } else null,
                                    onRemoveFromPlaylist = if (canReorderHere) {
                                        { viewModel.removeSongFromPlaylist(activePlaylistId, song.id) }
                                    } else null
                                )
                            }
                        }
                    }
                }

                // Persistent Mini-Player Bar at bottom
                androidx.compose.animation.AnimatedVisibility(
                    visible = uiState.currentSong != null,
                    enter = slideInVertically(animationSpec = tween(220)) { it } + fadeIn(animationSpec = tween(180)),
                    exit = slideOutVertically(animationSpec = tween(180)) { it } + fadeOut(animationSpec = tween(140))
                ) {
                    uiState.currentSong?.let { current ->
                        val miniProgress = if (uiState.totalDuration > 0L) {
                            uiState.currentPosition.toFloat() / uiState.totalDuration.toFloat()
                        } else 0f
                        MiniPlayerBar(
                            song = current,
                            isPlaying = uiState.isPlaying,
                            progress = miniProgress,
                            swipeEnabled = uiState.miniPlayerSwipeEnabled,
                            onOpenPlayer = onNavigateToNowPlaying,
                            onPlayPause = { viewModel.togglePlayPause() },
                            onNext = { viewModel.skipToNext() },
                            onPrevious = { viewModel.skipToPrevious() }
                        )
                    }
                }
            }
        }
    }

    actionSheetSong?.let { target ->
        TrackActionSheet(
            song = target,
            isFavorite = uiState.favoriteSongIds.contains(target.id),
            playCount = uiState.playCounts[target.id] ?: 0,
            onDismiss = { actionSheetSong = null },
            onPlayNext = {
                val msg = viewModel.playNext(target)
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            },
            onAddToQueueEnd = {
                val msg = viewModel.addToQueueEnd(target)
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            },
            onToggleFavorite = { viewModel.toggleFavorite(target) },
            onAddToPlaylist = { playlistTargetSong = target },
            onEditTags = { tagEditorSong = target },
            onExcludeTrack = {
                viewModel.excludeSong(target)
                Toast.makeText(context, "Трек «${target.title}» удален из плеера", Toast.LENGTH_SHORT).show()
            }
        )
    }

    tagEditorSong?.let { editing ->
        TagEditorDialog(
            song = editing,
            onDismiss = { tagEditorSong = null },
            onSave = { title, artist, album, pickedCoverUri, removeCover ->
                viewModel.saveSongTags(
                    song = editing,
                    title = title,
                    artist = artist,
                    album = album,
                    pickedCoverUri = pickedCoverUri,
                    removeCover = removeCover
                )
                Toast.makeText(context, "Теги обновлены", Toast.LENGTH_SHORT).show()
            },
            onResetToOriginal = {
                viewModel.resetSongTags(editing.id)
                Toast.makeText(context, "Восстановлены исходные теги", Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (showCreatePlaylistDialog) {
        PlaylistDialog(
            viewModel = viewModel,
            onDismiss = { showCreatePlaylistDialog = false }
        )
    }

    playlistTargetSong?.let { songForPlaylist ->
        PlaylistDialog(
            viewModel = viewModel,
            targetSong = songForPlaylist,
            onDismiss = { playlistTargetSong = null }
        )
    }

    detailPlaylistPendingRename?.let { (playlistId, currentName) ->
        RenamePlaylistDialog(
            initialName = currentName,
            onDismiss = { detailPlaylistPendingRename = null },
            onConfirm = { newName ->
                viewModel.renamePlaylist(playlistId, newName)
                Toast.makeText(context, "Плейлист переименован", Toast.LENGTH_SHORT).show()
            }
        )
    }

    detailPlaylistPendingDelete?.let { (playlistId, playlistName) ->
        Dialog(onDismissRequest = { detailPlaylistPendingDelete = null }) {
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
                        text = "Плейлист «$playlistName» будет удалён.\n\nАудиофайлы на устройстве не удаляются.",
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
                            onClick = { detailPlaylistPendingDelete = null },
                            cornerRadius = 12.dp,
                            shadowElevation = 3.dp,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("detail_playlist_delete_cancel")
                        )
                        NeumorphicButton(
                            text = "Удалить",
                            inactiveTextColor = colors.accent,
                            onClick = {
                                detailPlaylistPendingDelete = null
                                viewModel.deletePlaylist(playlistId)
                                Toast.makeText(context, "Плейлист удалён", Toast.LENGTH_SHORT).show()
                            },
                            cornerRadius = 12.dp,
                            shadowElevation = 4.dp,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("detail_playlist_delete_confirm")
                        )
                    }
                }
            }
        }
    }

    detailAlbumPendingDelete?.let { albumName ->
        Dialog(onDismissRequest = { detailAlbumPendingDelete = null }) {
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
                        text = "Альбом «$albumName» будет скрыт из медиатеки и очереди воспроизведения.\n\nФизические файлы на устройстве не удаляются. При необходимости скрытые треки можно восстановить в разделе «Настройки → Медиатека → Скрытые треки».",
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
                            onClick = { detailAlbumPendingDelete = null },
                            cornerRadius = 12.dp,
                            shadowElevation = 3.dp,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("detail_album_delete_cancel")
                        )
                        NeumorphicButton(
                            text = "Удалить",
                            inactiveTextColor = colors.accent,
                            onClick = {
                                detailAlbumPendingDelete = null
                                viewModel.excludeAlbum(albumName)
                                Toast.makeText(context, "Альбом «$albumName» удалён из плеера", Toast.LENGTH_SHORT).show()
                            },
                            cornerRadius = 12.dp,
                            shadowElevation = 4.dp,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("detail_album_delete_confirm")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryNavigationRail(
    uiState: MusicUiState,
    onSelectFilter: (MusicFilter) -> Unit,
    onOpenPlayer: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val colors = NeumorphicTheme.colors
    val navItems = listOf(
        Triple(MusicFilter.ALL, "Все треки", AppIcons.MusicNote),
        Triple(MusicFilter.FAVORITES, "Избранное", Icons.Default.Favorite),
        Triple(MusicFilter.ALBUMS, "Альбомы", AppIcons.Album),
        Triple(MusicFilter.FOLDERS, "Папки", AppIcons.Folder),
        Triple(MusicFilter.PLAYLISTS, "Плейлисты", AppIcons.PlaylistPlay),
        Triple(MusicFilter.RECENT, "История", AppIcons.History)
    )

    Column(
        modifier = Modifier
            .width(172.dp)
            .fillMaxHeight()
            .padding(start = 14.dp, top = 12.dp, bottom = 12.dp)
            .neumorphic(NeumorphicStyle.Raised(cornerRadius = 22.dp, shadowElevation = 6.dp))
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Brand cover shortcut
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onOpenPlayer)
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .neumorphic(NeumorphicStyle.CircleInset(shadowElevation = 3.dp))
                    .padding(3.dp)
                    .clip(CircleShape),
                contentAlignment = Alignment.Center
            ) {
                val art = if (uiState.currentSong != null) {
                    uiState.currentSong.albumArtUri
                } else {
                    uiState.songs.firstOrNull { it.albumArtUri != null }?.albumArtUri
                }
                TrackAlbumArtImage(
                    artUri = art,
                    contentDescription = "AuPlayer",
                    modifier = Modifier.fillMaxSize(),
                    shape = CircleShape
                )
            }
            Text(
                text = "AuPlayer",
                color = colors.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            navItems.forEach { (filter, label, icon) ->
                RailNavItem(
                    label = label,
                    icon = icon,
                    isActive = uiState.selectedFilter == filter,
                    onClick = { onSelectFilter(filter) },
                    testTag = "rail_tab_${filter.name.lowercase()}"
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        RailNavItem(
            label = "Настройки",
            icon = Icons.Default.Settings,
            isActive = false,
            onClick = onOpenSettings,
            testTag = "rail_settings_button"
        )
    }
}

@Composable
private fun RailNavItem(
    label: String,
    icon: ImageVector,
    isActive: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val colors = NeumorphicTheme.colors
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current
    val style = if (isActive) {
        NeumorphicStyle.Inset(cornerRadius = 12.dp, shadowElevation = 4.dp)
    } else {
        NeumorphicStyle.Raised(cornerRadius = 12.dp, shadowElevation = 2.dp)
    }
    val tint = if (isActive) colors.accent else colors.textMuted

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .neumorphic(style)
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = colors.accent.copy(alpha = 0.15f)),
                role = Role.Tab,
                onClick = {
                    if (hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onClick()
                }
            )
            .padding(horizontal = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            color = if (isActive) colors.accent else colors.textPrimary,
            fontSize = 12.sp,
            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrackRowItem(
    song: Song,
    isActive: Boolean,
    isPlaying: Boolean,
    progress: Float,
    onItemClick: () -> Unit,
    onPlayPauseClick: () -> Unit,
    playCountBadge: Int = 0,
    onMoreClick: (() -> Unit)? = null,
    canMoveUp: Boolean = false,
    canMoveDown: Boolean = false,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
    onRemoveFromPlaylist: (() -> Unit)? = null
) {
    val colors = NeumorphicTheme.colors
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isDepressed = isActive || isPressed

    val titleColor by animateColorAsState(
        targetValue = if (isDepressed) colors.accent else colors.textPrimary,
        animationSpec = tween(durationMillis = 120),
        label = "track_title_color"
    )

    val containerStyle = if (isDepressed) {
        NeumorphicStyle.Inset(cornerRadius = 16.dp)
    } else {
        NeumorphicStyle.Raised(cornerRadius = 16.dp, shadowElevation = 4.dp)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .neumorphic(containerStyle)
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                interactionSource = interactionSource,
                indication = ripple(color = colors.accent.copy(alpha = 0.14f)),
                onClick = onItemClick,
                onLongClick = if (onMoreClick != null) {
                    {
                        if (hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        onMoreClick()
                    }
                } else null
            )
            .padding(start = 14.dp, end = 10.dp, top = 12.dp, bottom = 12.dp)
            .testTag("track_row_${song.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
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

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isActive) {
                        AnimatedEqualizerBars(
                            isPlaying = isPlaying,
                            color = colors.accent,
                            barCount = 3,
                            modifier = Modifier.size(width = 14.dp, height = 12.dp)
                        )
                    }
                    Text(
                        text = song.title,
                        color = titleColor,
                        fontSize = 15.sp,
                        fontWeight = if (isDepressed) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${song.artist} • ${formatDurationShort(song.duration)}",
                        color = colors.textMuted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (playCountBadge > 0) {
                        Text(
                            text = "♪ ${playCountBadge}×",
                            color = colors.accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }

                if (isActive) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.88f)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(colors.trackBackground)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress.coerceIn(0f, 1f))
                                .fillMaxHeight()
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(colors.accent, colors.accentSecondary, colors.progressEnd)
                                    )
                                )
                        )
                    }
                }
            }

            if (onMoveUp != null || onMoveDown != null || onRemoveFromPlaylist != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (onMoveUp != null) {
                        IconButton(
                            onClick = onMoveUp,
                            enabled = canMoveUp,
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("playlist_track_up_${song.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowUp,
                                contentDescription = "Выше",
                                tint = if (canMoveUp) colors.accent else colors.textMuted.copy(alpha = 0.35f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    if (onMoveDown != null) {
                        IconButton(
                            onClick = onMoveDown,
                            enabled = canMoveDown,
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("playlist_track_down_${song.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = "Ниже",
                                tint = if (canMoveDown) colors.accent else colors.textMuted.copy(alpha = 0.35f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    if (onRemoveFromPlaylist != null) {
                        IconButton(
                            onClick = onRemoveFromPlaylist,
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("playlist_track_remove_${song.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Убрать из плейлиста",
                                tint = colors.textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            } else {
                if (onMoreClick != null) {
                    IconButton(
                        onClick = {
                            if (hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onMoreClick()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(34.dp)
                            .testTag("track_more_button_${song.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Действия с треком",
                            tint = colors.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                NeumorphicCompactPlayButton(
                    isPlaying = isActive && isPlaying,
                    onClick = onPlayPauseClick,
                    modifier = Modifier.testTag("track_play_button_${song.id}")
                )
            }
        }
    }
}

@Composable
private fun SortToggleChip(
    label: String,
    isExpanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NeumorphicTheme.colors
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isDepressed = isExpanded || isPressed

    val contentColor by animateColorAsState(
        targetValue = if (isDepressed) colors.accent else colors.textMuted,
        animationSpec = tween(durationMillis = 120),
        label = "sort_chip_content_color"
    )
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = tween(durationMillis = 80),
        label = "sort_chip_scale"
    )
    Row(
        modifier = modifier
            .height(36.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                clip = false
            }
            .tactile3DPillSurface(cornerRadius = 10.dp, isDepressed = isDepressed)
            .clip(RoundedCornerShape(10.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = colors.accent.copy(alpha = 0.16f)),
                role = Role.Button,
                onClick = {
                    if (hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onClick()
                }
            )
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = AppIcons.Sort,
            contentDescription = "Сортировка",
            tint = contentColor,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            color = contentColor,
            fontSize = 12.sp,
            fontWeight = if (isDepressed) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1
        )
        Icon(
            imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(16.dp)
        )
    }
}

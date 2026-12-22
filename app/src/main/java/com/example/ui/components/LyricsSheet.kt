package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.AudioPlayerViewModel
import com.example.ui.theme.AppIcons
import com.example.ui.theme.NeumorphicStyle
import com.example.ui.theme.NeumorphicTheme
import com.example.ui.theme.neumorphic

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsSheet(
    viewModel: AudioPlayerViewModel,
    onDismiss: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = NeumorphicTheme.colors
    val song = uiState.currentSong
    val lyrics = uiState.currentLyrics
    val listState = rememberLazyListState()

    var isEditing by remember(song?.id) { mutableStateOf(false) }
    var draftText by remember(song?.id, lyrics?.rawText) { mutableStateOf(lyrics?.rawText.orEmpty()) }

    val activeLineIndex = remember(lyrics, uiState.currentPosition) {
        if (lyrics == null || !lyrics.isSynced) -1
        else {
            lyrics.lines.indexOfLast { line ->
                val t = line.timeMs ?: return@indexOfLast false
                t <= uiState.currentPosition + 150L
            }
        }
    }

    LaunchedEffect(activeLineIndex, isEditing) {
        if (!isEditing && activeLineIndex >= 0 && lyrics != null && activeLineIndex < lyrics.lines.size) {
            listState.animateScrollToItem(index = (activeLineIndex - 1).coerceAtLeast(0))
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.backgroundBottom,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.76f)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Текст песни",
                        color = colors.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = buildString {
                            append(song?.title ?: "Нет трека")
                            if (lyrics != null) {
                                append(" • ")
                                append(lyrics.sourceLabel)
                            }
                        },
                        color = colors.textMuted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (song != null) {
                    NeumorphicIconButton(
                        onClick = {
                            if (!isEditing) {
                                draftText = lyrics?.rawText.orEmpty()
                            }
                            isEditing = !isEditing
                        },
                        size = 40.dp,
                        isActive = isEditing,
                        shadowElevation = 3.dp,
                        modifier = Modifier.testTag("lyrics_edit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Редактировать текст",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            when {
                isEditing -> {
                    Text(
                        text = "Поддерживается обычный текст и формат .lrc с таймкодами [мм:сс.сс]",
                        color = colors.textMuted,
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = draftText,
                        onValueChange = { draftText = it },
                        placeholder = {
                            Text(
                                text = "[00:05.00] Первая строка песни...",
                                color = colors.textMuted,
                                fontSize = 13.sp
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .neumorphic(NeumorphicStyle.Inset(cornerRadius = 16.dp))
                            .testTag("lyrics_editor_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary,
                            cursorColor = colors.accent
                        ),
                        shape = RoundedCornerShape(16.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        NeumorphicButton(
                            text = "Отмена",
                            onClick = { isEditing = false },
                            cornerRadius = 12.dp,
                            shadowElevation = 3.dp,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("lyrics_cancel_edit_button")
                        )
                        NeumorphicButton(
                            text = "Сохранить",
                            isActive = true,
                            onClick = {
                                viewModel.saveCustomLyrics(draftText)
                                isEditing = false
                            },
                            cornerRadius = 12.dp,
                            shadowElevation = 3.dp,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("lyrics_save_button")
                        )
                    }
                }

                uiState.isLoadingLyrics -> {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = colors.accent)
                    }
                }

                lyrics == null || lyrics.lines.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .neumorphic(NeumorphicStyle.Inset(cornerRadius = 18.dp))
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = AppIcons.Lyrics,
                                contentDescription = null,
                                tint = colors.textMuted,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Текст песни не найден",
                                color = colors.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Добавьте файл .lrc рядом с треком, используйте MP3 с тегом USLT или вставьте текст вручную.",
                                color = colors.textMuted,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                            if (song != null) {
                                Spacer(modifier = Modifier.height(16.dp))
                                NeumorphicButton(
                                    text = "Добавить текст",
                                    onClick = { isEditing = true },
                                    cornerRadius = 12.dp,
                                    shadowElevation = 4.dp,
                                    inactiveTextColor = colors.textPrimary,
                                    modifier = Modifier
                                        .height(44.dp)
                                        .testTag("lyrics_add_button")
                                )
                            }
                        }
                    }
                }

                else -> {
                    if (lyrics.isSynced) {
                        Text(
                            text = "Нажмите на строку, чтобы перейти к этому моменту",
                            color = colors.textMuted,
                            fontSize = 11.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .neumorphic(NeumorphicStyle.Inset(cornerRadius = 18.dp)),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        itemsIndexed(lyrics.lines) { index, line ->
                            val isActive = lyrics.isSynced && index == activeLineIndex
                            val lineColor by animateColorAsState(
                                targetValue = when {
                                    isActive -> colors.accent
                                    lyrics.isSynced -> colors.textMuted
                                    else -> colors.textPrimary
                                },
                                animationSpec = tween(durationMillis = 180),
                                label = "lyrics_line_color"
                            )
                            val clickableModifier = if (line.timeMs != null) {
                                Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { viewModel.seekTo(line.timeMs) }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            } else {
                                Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            }

                            Text(
                                text = line.text.ifEmpty { " " },
                                color = lineColor,
                                fontSize = if (isActive) 18.sp else 15.sp,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(clickableModifier)
                                    .testTag("lyrics_line_$index")
                            )
                        }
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
                inactiveTextColor = colors.textPrimary,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("lyrics_close_button")
            )
        }
    }
}

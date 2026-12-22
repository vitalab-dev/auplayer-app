package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.AudioPlayerViewModel
import com.example.ui.theme.NeumorphicStyle
import com.example.ui.theme.NeumorphicTheme
import com.example.ui.theme.neumorphic

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueSheet(
    viewModel: AudioPlayerViewModel,
    onDismiss: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = NeumorphicTheme.colors
    val queue = uiState.queue

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.backgroundBottom,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.74f)
                .navigationBarsPadding()
                .padding(vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Очередь воспроизведения",
                    color = colors.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = formatTrackCount(queue.size),
                    color = colors.textMuted,
                    fontSize = 12.sp
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (queue.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Очередь пуста",
                        color = colors.textMuted,
                        fontSize = 14.sp
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp)
                ) {
                    itemsIndexed(queue, key = { index, song -> "${song.id}_$index" }) { index, song ->
                        val isCurrent = index == uiState.currentQueueIndex ||
                            (uiState.currentQueueIndex !in queue.indices && uiState.currentSong?.id == song.id)
                        val interactionSource = remember { MutableInteractionSource() }
                        val isPressed by interactionSource.collectIsPressedAsState()
                        val isDepressed = isCurrent || isPressed

                        val titleColor by animateColorAsState(
                            targetValue = if (isDepressed) colors.accent else colors.textPrimary,
                            animationSpec = tween(durationMillis = 120),
                            label = "queue_item_title_color"
                        )
                        val indexColor by animateColorAsState(
                            targetValue = if (isDepressed) colors.accent else colors.textMuted,
                            animationSpec = tween(durationMillis = 120),
                            label = "queue_item_index_color"
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .neumorphic(
                                    if (isDepressed) NeumorphicStyle.Inset(cornerRadius = 14.dp)
                                    else NeumorphicStyle.Raised(cornerRadius = 14.dp, shadowElevation = 4.dp)
                                )
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = ripple(color = colors.accent.copy(alpha = 0.16f)),
                                    onClick = { viewModel.playQueueIndex(index) }
                                )
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("queue_item_${song.id}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "${index + 1}",
                                    color = indexColor,
                                    fontSize = 12.sp,
                                    fontWeight = if (isDepressed) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier.width(22.dp)
                                )

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = song.title,
                                        color = titleColor,
                                        fontSize = 14.sp,
                                        fontWeight = if (isDepressed) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${song.artist} • ${formatDurationShort(song.duration)}",
                                        color = colors.textMuted,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                NeumorphicIconButton(
                                    onClick = { viewModel.moveQueueItem(index, index - 1) },
                                    size = 32.dp,
                                    enabled = index > 0,
                                    shadowElevation = 2.dp,
                                    modifier = Modifier.testTag("queue_up_$index")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowUp,
                                        contentDescription = "Переместить вверх",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }

                                NeumorphicIconButton(
                                    onClick = { viewModel.moveQueueItem(index, index + 1) },
                                    size = 32.dp,
                                    enabled = index < queue.lastIndex,
                                    shadowElevation = 2.dp,
                                    modifier = Modifier.testTag("queue_down_$index")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowDown,
                                        contentDescription = "Переместить вниз",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }

                                NeumorphicIconButton(
                                    onClick = { viewModel.removeQueueItem(index) },
                                    size = 32.dp,
                                    shadowElevation = 2.dp,
                                    modifier = Modifier.testTag("queue_remove_$index")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Удалить из очереди",
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            NeumorphicButton(
                text = "Закрыть",
                onClick = onDismiss,
                cornerRadius = 12.dp,
                shadowElevation = 4.dp,
                fontSize = 14.sp,
                inactiveTextColor = colors.textPrimary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(48.dp)
                    .testTag("queue_close_button")
            )
        }
    }
}

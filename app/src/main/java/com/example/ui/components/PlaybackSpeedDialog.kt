package com.example.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.AudioPlayerViewModel
import com.example.ui.theme.NeumorphicStyle
import com.example.ui.theme.NeumorphicTheme
import com.example.ui.theme.neumorphic
import kotlin.math.abs

@Composable
fun PlaybackSpeedDialog(
    viewModel: AudioPlayerViewModel,
    onDismiss: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = NeumorphicTheme.colors
    val speedRows = listOf(
        listOf(0.5f, 0.75f, 1.0f),
        listOf(1.25f, 1.5f, 2.0f)
    )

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
                    text = "Скорость воспроизведения",
                    color = colors.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Текущая: ${formatSpeedLabel(uiState.playbackSpeed)}",
                    color = if (abs(uiState.playbackSpeed - 1.0f) > 0.01f) colors.accent else colors.textMuted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )

                Spacer(modifier = Modifier.height(20.dp))

                speedRows.forEachIndexed { rowIndex, rowSpeeds ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowSpeeds.forEach { speed ->
                            val isSelected = abs(uiState.playbackSpeed - speed) < 0.01f
                            NeumorphicButton(
                                text = formatSpeedLabel(speed),
                                isActive = isSelected,
                                onClick = { viewModel.setPlaybackSpeed(speed) },
                                cornerRadius = 12.dp,
                                shadowElevation = 4.dp,
                                fontSize = 14.sp,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("speed_option_${(speed * 100).toInt()}")
                            )
                        }
                    }
                    if (rowIndex < speedRows.lastIndex) {
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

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
                        .testTag("speed_close_button")
                )
            }
        }
    }
}

fun formatSpeedLabel(speed: Float): String {
    return when {
        abs(speed - 0.5f) < 0.01f -> "0.5x"
        abs(speed - 0.75f) < 0.01f -> "0.75x"
        abs(speed - 1.0f) < 0.01f -> "1.0x"
        abs(speed - 1.25f) < 0.01f -> "1.25x"
        abs(speed - 1.5f) < 0.01f -> "1.5x"
        abs(speed - 2.0f) < 0.01f -> "2.0x"
        else -> String.format("%.2fx", speed)
    }
}

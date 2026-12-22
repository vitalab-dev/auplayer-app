package com.example.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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

@Composable
fun SleepTimerDialog(
    viewModel: AudioPlayerViewModel,
    onDismiss: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = NeumorphicTheme.colors
    val options = listOf(0, 15, 30, 45, 60, 90)
    val activeMinutes = uiState.sleepTimerMinutes
    val remainingSec = uiState.sleepTimerRemainingSec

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
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Таймер сна",
                    color = colors.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = if (remainingSec > 0) {
                        "Осталось: ${formatCountdown(remainingSec)}"
                    } else {
                        "Таймер выключен"
                    },
                    color = if (remainingSec > 0) colors.accent else colors.textMuted,
                    fontSize = 13.sp,
                    fontWeight = if (remainingSec > 0) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.testTag("sleep_timer_status")
                )

                Spacer(modifier = Modifier.height(16.dp))

                options.forEach { minutes ->
                    val isSelected = activeMinutes == minutes
                    val label = if (minutes == 0) "Выключить таймер" else "$minutes минут"

                    NeumorphicButton(
                        text = label,
                        isActive = isSelected,
                        onClick = { viewModel.setSleepTimer(minutes) },
                        cornerRadius = 12.dp,
                        shadowElevation = 4.dp,
                        fontSize = 14.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp)
                            .height(46.dp)
                            .testTag("sleep_timer_option_$minutes")
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Плавное затухание звука (15 сек)",
                    color = colors.textMuted,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NeumorphicButton(
                        text = "Вкл",
                        isActive = uiState.sleepTimerFadeEnabled,
                        onClick = { viewModel.setSleepTimerFadeEnabled(true) },
                        cornerRadius = 10.dp,
                        shadowElevation = 3.dp,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .testTag("sleep_fade_on")
                    )
                    NeumorphicButton(
                        text = "Выкл",
                        isActive = !uiState.sleepTimerFadeEnabled,
                        onClick = { viewModel.setSleepTimerFadeEnabled(false) },
                        cornerRadius = 10.dp,
                        shadowElevation = 3.dp,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .testTag("sleep_fade_off")
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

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
                        .testTag("sleep_timer_close_button")
                )
            }
        }
    }
}

fun formatCountdown(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return String.format("%02d:%02d", mins, secs)
}

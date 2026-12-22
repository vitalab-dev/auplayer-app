package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.AudioPlayerViewModel
import com.example.ui.EqualizerPreset
import com.example.ui.theme.AppIcons
import com.example.ui.theme.NeumorphicStyle
import com.example.ui.theme.NeumorphicTheme
import com.example.ui.theme.neumorphic
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun EqualizerDialog(
    viewModel: AudioPlayerViewModel,
    onDismiss: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = NeumorphicTheme.colors
    val presets = listOf(
        EqualizerPreset.NORMAL,
        EqualizerPreset.ROCK,
        EqualizerPreset.POP,
        EqualizerPreset.JAZZ
    )
    val bandLabels = listOf("60 Гц", "230 Гц", "910 Гц", "4 кГц", "14 кГц")
    val bands = uiState.equalizerBands
    val bassBoostPercent = (uiState.bassBoostStrength / 10f).roundToInt().coerceIn(0, 100)
    val isBassBoostActive = uiState.bassBoostStrength > 1f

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
                    text = "Эквалайзер и Бас",
                    color = colors.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Режим: ${uiState.equalizerPreset.label}",
                    color = if (uiState.isEqualizerActive) colors.accent else colors.textMuted,
                    fontSize = 12.sp
                )

                Spacer(modifier = Modifier.height(18.dp))

                // Evenly distributed preset buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presets.forEach { preset ->
                        val isSelected = uiState.equalizerPreset == preset
                        NeumorphicButton(
                            text = preset.label,
                            isActive = isSelected,
                            onClick = { viewModel.selectEqualizerPreset(preset) },
                            cornerRadius = 10.dp,
                            shadowElevation = 3.dp,
                            fontSize = 11.sp,
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .testTag("eq_preset_${preset.name.lowercase()}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                bandLabels.forEachIndexed { index, label ->
                    val value = bands.getOrElse(index) { 0f }
                    BandSlider(
                        label = label,
                        value = value,
                        valueSuffix = " дБ",
                        sliderTestTag = "eq_band_slider_$index",
                        onValueChange = { viewModel.setEqualizerBand(index, it) }
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Distinct highlighted Bass Boost card (unipolar 0%..100%)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .neumorphic(
                            if (isBassBoostActive) NeumorphicStyle.Inset(cornerRadius = 16.dp, shadowElevation = 5.dp)
                            else NeumorphicStyle.Raised(cornerRadius = 16.dp, shadowElevation = 4.dp)
                        )
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("bass_boost_section")
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(colors.accent.copy(alpha = 0.16f))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = AppIcons.GraphicEq,
                                            contentDescription = null,
                                            tint = colors.accent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "БАС-БУСТ",
                                            color = colors.accent,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 1.sp,
                                            modifier = Modifier.testTag("bass_boost_label")
                                        )
                                    }
                                }
                            }

                            Text(
                                text = "$bassBoostPercent%",
                                color = if (isBassBoostActive) colors.accent else colors.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Slider(
                            value = uiState.bassBoostStrength,
                            onValueChange = { viewModel.setBassBoost(it) },
                            valueRange = 0f..1000f,
                            colors = SliderDefaults.colors(
                                thumbColor = colors.accent,
                                activeTrackColor = colors.accent,
                                inactiveTrackColor = colors.trackBackground
                            ),
                            modifier = Modifier.testTag("bass_boost_slider")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                NeumorphicButton(
                    text = "Готово",
                    onClick = onDismiss,
                    cornerRadius = 12.dp,
                    shadowElevation = 4.dp,
                    fontSize = 14.sp,
                    inactiveTextColor = colors.textPrimary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("eq_done_button")
                )
            }
        }
    }
}

@Composable
fun BandSlider(
    label: String,
    value: Float,
    min: Float = -10f,
    max: Float = 10f,
    valueSuffix: String = "",
    decimals: Int = 1,
    sliderTestTag: String = "",
    onValueChange: (Float) -> Unit
) {
    val colors = NeumorphicTheme.colors
    val isActive = abs(value) > 0.05f

    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, color = colors.textMuted, fontSize = 12.sp)
            val displayValue = if (abs(value) <= 0.05f) 0f else value
            val formatted = if (decimals == 0) "%.0f".format(displayValue) else "%.1f".format(displayValue)
            Text(
                text = "$formatted$valueSuffix",
                color = if (isActive) colors.accent else colors.textPrimary,
                fontSize = 12.sp,
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal
            )
        }

        BipolarCenterSlider(
            value = value,
            min = min,
            max = max,
            centerSnapThreshold = 0.25f,
            sliderTestTag = sliderTestTag,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

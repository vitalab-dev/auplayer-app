package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.BuildConfig
import com.example.ui.theme.NeumorphicStyle
import com.example.ui.theme.NeumorphicTheme
import com.example.ui.theme.neumorphic

object AuPlayerReleaseInfo {
    const val DEVELOPER = "vitalab-dev"
    const val PRIVACY_URL = "https://vitalab-dev.github.io/auplayer-privacy/"
}

private val releaseHighlights = listOf(
    "100% офлайн-плеер для музыки и длинных аудиокниг (.mp3, .m4a, .m4b, .flac, .ogg, .opus, .wav) — без рекламы, трекеров и сетевых запросов.",
    "Дерево папок и вложенных подпапок с быстрым подключением каталогов (＋ Папка) и поддержкой внешних файлов из проводника и мессенджеров.",
    "Плейлисты, умные подборки, история прослушиваний, 5-полосный эквалайзер, бас-буст, кроссфейд, баланс Л/П, скорость 0.5×–2.0× и таймер сна.",
    "Экспорт и импорт плейлистов в .m3u и полная резервная копия медиатеки и настроек в .json.",
    "Тексты песен (.lrc / .txt / ID3 USLT), редактор тегов и обложек, виджет 4×1 и управление с гарнитуры и экрана блокировки."
)

@Composable
fun AboutAppDialog(
    onOpenPrivacyPolicy: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = NeumorphicTheme.colors
    val uriHandler = LocalUriHandler.current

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
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AppIconFallbackArt(
                        modifier = Modifier.size(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        contentDescription = "AuPlayer"
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "О приложении AuPlayer",
                            color = colors.textPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Версия ${BuildConfig.VERSION_NAME} • Разработчик: ${AuPlayerReleaseInfo.DEVELOPER}",
                            color = colors.textMuted,
                            fontSize = 12.sp
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .neumorphic(NeumorphicStyle.Inset(cornerRadius = 16.dp, shadowElevation = 3.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Что нового в v${BuildConfig.VERSION_NAME}",
                        color = colors.accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )

                    releaseHighlights.forEach { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(colors.accent)
                            )
                            Text(
                                text = item,
                                color = colors.textPrimary,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = "Политика конфиденциальности онлайн:",
                        color = colors.textMuted,
                        fontSize = 11.sp
                    )
                    Text(
                        text = AuPlayerReleaseInfo.PRIVACY_URL,
                        color = colors.accent,
                        fontSize = 12.sp,
                        textDecoration = TextDecoration.Underline,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                runCatching { uriHandler.openUri(AuPlayerReleaseInfo.PRIVACY_URL) }
                                    .onFailure { onOpenPrivacyPolicy() }
                            }
                            .padding(vertical = 2.dp)
                            .testTag("about_privacy_url_link")
                    )
                }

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
                        .testTag("about_dialog_close_button")
                )
            }
        }
    }
}

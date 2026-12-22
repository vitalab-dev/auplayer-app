package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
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
import com.example.ui.theme.AppIcons
import com.example.ui.theme.NeumorphicStyle
import com.example.ui.theme.NeumorphicTheme
import com.example.ui.theme.neumorphic

@Composable
fun PrivacyPolicyDialog(
    onDismiss: () -> Unit
) {
    val colors = NeumorphicTheme.colors
    val uriHandler = LocalUriHandler.current

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.82f)
                .neumorphic(NeumorphicStyle.Raised(cornerRadius = 24.dp, shadowElevation = 4.dp)),
            shape = RoundedCornerShape(24.dp),
            color = colors.surfaceDialog
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(22.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = AppIcons.PrivacyTip,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "Политика конфиденциальности",
                            color = colors.textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "AuPlayer • ${AuPlayerReleaseInfo.DEVELOPER}",
                            color = colors.textMuted,
                            fontSize = 11.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .neumorphic(NeumorphicStyle.Inset(cornerRadius = 16.dp, shadowElevation = 4.dp))
                        .padding(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        PolicySection(
                            title = "1. Общие положения",
                            body = "Приложение AuPlayer является офлайн-аудиоплеером для воспроизведения музыкальных файлов, хранящихся на вашем устройстве. Мы уважаем вашу приватность: приложение не требует регистрации и не собирает персональные данные."
                        )
                        PolicySection(
                            title = "2. Сбор и передача данных",
                            body = "AuPlayer не собирает, не анализирует и не передаёт на сторонние серверы ваше имя, адрес электронной почты, геолокацию, контакты, список аудиофайлов или историю прослушиваний. В приложении отсутствует встроенная реклама и сторонние трекеры."
                        )
                        PolicySection(
                            title = "3. Локальное хранение на устройстве",
                            body = "Все пользовательские настройки (выбранная тема, акцентный цвет, сортировка, скорость воспроизведения, параметры эквалайзера, позиция последнего трека, избранное, плейлисты и добавленные вручную тексты песен) сохраняются исключительно локально в памяти вашего устройства."
                        )
                        PolicySection(
                            title = "4. Используемые разрешения",
                            body = "• Доступ к аудиофайлам (READ_MEDIA_AUDIO / READ_EXTERNAL_STORAGE) — требуется только для поиска и воспроизведения локального аудио, чтения обложек и связанных файлов текстов (.lrc / .txt).\n" +
                                "• Уведомления и фоновое воспроизведение (POST_NOTIFICATIONS / FOREGROUND_SERVICE_MEDIA_PLAYBACK) — используются для продолжения воспроизведения при свёрнутом приложении и отображения кнопок управления в шторке и на экране блокировки.\n" +
                                "• Bluetooth (BLUETOOTH_CONNECT / BLUETOOTH_SCAN без доступа к геолокации) — необязательное разрешение для отображения заряда подключённой гарнитуры на экране плеера."
                        )
                        PolicySection(
                            title = "5. Управление данными и удаление",
                            body = "Вы полностью контролируете свои данные. Очистка кэша и данных приложения в системных настройках Android или удаление AuPlayer полностью удалит все сохранённые плейлисты, настройки и тексты песен. Исходные аудиофайлы на устройстве при этом не изменяются и не удаляются."
                        )
                        PolicySection(
                            title = "6. Актуальная версия и связь",
                            body = "Официальная политика конфиденциальности опубликована по адресу ниже:"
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
                                }
                                .padding(vertical = 2.dp)
                                .testTag("privacy_policy_url_link")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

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
                        .testTag("privacy_policy_close_button")
                )
            }
        }
    }
}

@Composable
private fun PolicySection(
    title: String,
    body: String
) {
    val colors = NeumorphicTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            color = colors.accent,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = body,
            color = colors.textPrimary,
            fontSize = 12.sp,
            lineHeight = 18.sp
        )
    }
}

package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.AppIcons
import com.example.ui.theme.LocalHapticsEnabled
import com.example.ui.theme.NeumorphicStyle
import com.example.ui.theme.NeumorphicTheme
import com.example.ui.theme.neumorphic

private data class GuideChecklistItem(
    val id: String,
    val title: String,
    val hint: String
)

private data class GuideManualSection(
    val id: String,
    val icon: ImageVector,
    val title: String,
    val summary: String,
    val points: List<String>
)

private enum class GuideTab(val label: String) {
    CHECKLIST("Чек-лист"),
    MANUAL("Инструкция")
}

object AuPlayerGuideContent {
    const val TOTAL_CHECKLIST_STEPS = 10
}

private val checklistItems = listOf(
    GuideChecklistItem(
        id = "step_filter_duration",
        title = "1. Скройте короткие звуки и рингтоны",
        hint = "В разделе «Фильтр коротких аудио» выберите порог (например, 30 сек), чтобы в списке осталась только музыка."
    ),
    GuideChecklistItem(
        id = "step_hide_folders",
        title = "2. Исключите ненужные папки",
        hint = "Откройте «Медиатека → Скрытые папки» и скройте записи диктофона, голосовые сообщения или рабочие файлы."
    ),
    GuideChecklistItem(
        id = "step_theme_accent",
        title = "3. Настройте тему и цвет акцента",
        hint = "Выберите Тёмную, Светлую или Системную тему. Попробуйте «Динамический цвет из обложки» — плеер будет подстраиваться под трек."
    ),
    GuideChecklistItem(
        id = "step_sort_library",
        title = "4. Отсортируйте медиатеку под себя",
        hint = "На главном экране нажмите чип сортировки (Название, Артист, Альбом, Длит.) и стрелку ↑/↓ для обратного порядка."
    ),
    GuideChecklistItem(
        id = "step_track_menu",
        title = "5. Попробуйте меню трека (⋮ или долгое нажатие)",
        hint = "Поставьте трек следующим, добавьте в конец очереди, отправьте файл другу или откройте «О файле» для просмотра битрейта и формата."
    ),
    GuideChecklistItem(
        id = "step_create_playlist",
        title = "6. Соберите свой плейлист",
        hint = "Нажмите кнопку плейлистов в левом верхнем углу библиотеки и создайте подборку. Треки можно добавлять и из меню ⋮, и с экрана плеера."
    ),
    GuideChecklistItem(
        id = "step_audio_tuning",
        title = "7. Подстройте звук под наушники",
        hint = "Откройте эквалайзер и «БАС-БУСТ» в плеере. В настройках проверьте пропуск тишины, плавную паузу, кроссфейд и баланс Л/П."
    ),
    GuideChecklistItem(
        id = "step_lyrics_speed",
        title = "8. Проверьте тексты песен и скорость",
        hint = "На экране плеера нажмите «Текст песни» (в .lrc можно тапать по строкам для перемотки) или «Скорость» (0.5×–2.0×)."
    ),
    GuideChecklistItem(
        id = "step_widget_notif",
        title = "9. Добавьте виджет 4×1 и уведомления",
        hint = "В настройках нажмите «Добавить виджет на экран» — его можно растянуть по ширине и высоте. Управляйте музыкой и со шторки уведомлений."
    ),
    GuideChecklistItem(
        id = "step_backup",
        title = "10. Сохраните резервную копию",
        hint = "В разделе «Экспорт и резервная копия» сохраните файл .json — в нём хранятся плейлисты, избранное, скрытые папки и все настройки."
    )
)

private val manualSections = listOf(
    GuideManualSection(
        id = "library",
        icon = AppIcons.LibraryMusic,
        title = "Библиотека, поиск и сортировка",
        summary = "Главный экран, вкладки и быстрый поиск",
        points = listOf(
            "Вкладки под строкой поиска: «Все», «Избранное», «Альбомы» и «Папки».",
            "Слева вверху находятся быстрые кнопки «Плейлисты» и «История». На планшетах и в альбомном режиме они вынесены в боковую панель.",
            "Поиск ищет сразу по названию трека, исполнителю, альбому и имени папки.",
            "Нажмите на чип сортировки, чтобы раскрыть варианты (Название, Артист, Альбом, Длит.), а стрелка справа меняет направление ↑ / ↓.",
            "Внутри альбома, папки или плейлиста можно нажать «Воспроизвести всё» — и список сразу попадёт в очередь.",
            "Круглая обложка вверху и мини-плеер внизу открывают полноэкранный плеер."
        )
    ),
    GuideManualSection(
        id = "history",
        icon = AppIcons.History,
        title = "История и статистика",
        summary = "Недавние треки и любимые повторы",
        points = listOf(
            "Откройте раздел «История» (иконка часов слева вверху или в боковой панели).",
            "Режим «Недавние» показывает треки в порядке последних прослушиваний.",
            "Режим «Часто слушаемые» сортирует по количеству запусков и показывает счётчик «♪ N×».",
            "Кнопка корзины справа очищает историю и счётчики (аудиофайлы на телефоне не затрагиваются)."
        )
    ),
    GuideManualSection(
        id = "track_menu",
        icon = Icons.Default.MoreVert,
        title = "Меню трека (⋮ и долгое нажатие)",
        summary = "Управление очередью, отправка и сведения о файле",
        points = listOf(
            "Нажмите кнопку «⋮» справа от трека или удерживайте строку трека пальцем.",
            "«Воспроизвести следующим» — ставит трек сразу после текущего.",
            "«Добавить в конец очереди» — дописывает трек в хвост текущего списка.",
            "«В избранное» и «Добавить в плейлист» — быстрое сохранение без запуска трека.",
            "«Поделиться файлом» — отправляет аудиофайл в мессенджер или другое приложение.",
            "«О файле» — раскрывает формат/MIME, битрейт, частоту дискретизации, размер, папку и полный путь."
        )
    ),
    GuideManualSection(
        id = "player",
        icon = AppIcons.PlayCircle,
        title = "Экран плеера и жесты",
        summary = "Обложка, свайпы и верхняя панель",
        points = listOf(
            "Свайп влево/вправо по вращающейся обложке переключает трек.",
            "Верхняя панель: Назад, Таймер сна, Очередь, Плейлисты, Эквалайзер и Настройки.",
            "Повтор работает в 3 режимах: выключен → повторять весь список → повторять один трек.",
            "Полосу перемотки можно как перетаскивать, так и просто нажать в нужное место.",
            "Активный трек в списке, мини-плеере и плеере отмечен живыми полосками эквалайзера.",
            "Позиция последнего трека, режим перемешивания, повтор, скорость и эквалайзер сохраняются автоматически после закрытия."
        )
    ),
    GuideManualSection(
        id = "queue",
        icon = AppIcons.QueueMusic,
        title = "Очередь воспроизведения",
        summary = "Порядок треков «на лету»",
        points = listOf(
            "Откройте очередь через иконку списка в верхней панели плеера.",
            "Нажмите на любой трек, чтобы сразу перейти к нему.",
            "Меняйте порядок стрелками вверх/вниз или убирайте лишние треки из текущей очереди — сами файлы на устройстве остаются на месте."
        )
    ),
    GuideManualSection(
        id = "lyrics_speed",
        icon = AppIcons.Lyrics,
        title = "Тексты песен и скорость",
        summary = "Караоке .lrc, редактор и темп 0.5×–2.0×",
        points = listOf(
            "AuPlayer автоматически ищет синхронизированный файл .lrc или .txt рядом с треком, а также встроенный текст в ID3-тегах (USLT).",
            "В синхронизированном тексте (.lrc) активная строка подсвечивается — нажмите на любую строку, чтобы перемотать к этому моменту.",
            "Если текста нет, его можно вставить или отредактировать вручную — он сохранится локально для этого трека.",
            "Кнопка «Скорость» меняет темп воспроизведения от 0.5× до 2.0× (удобно для подкастов, аудиокниг и обучения)."
        )
    ),
    GuideManualSection(
        id = "eq_timer",
        icon = AppIcons.Equalizer,
        title = "Эквалайзер и таймер сна",
        summary = "Пресеты, БАС-БУСТ и плавное затухание",
        points = listOf(
            "Доступны готовые пресеты (Норм, Рок, Поп, Джаз) и ручная настройка 5 частотных полос.",
            "Отдельный регулятор «БАС-БУСТ» усиливает низкие частоты.",
            "Таймер сна автоматически ставит музыку на паузу через заданное время, показывая обратный отсчёт на экране плеера.",
            "При включённом плавном затухании громкость мягко снижается за последние 15 секунд перед паузой."
        )
    ),
    GuideManualSection(
        id = "audio_comfort",
        icon = AppIcons.GraphicEq,
        title = "Комфортный звук (в настройках)",
        summary = "Пропуск тишины, кроссфейд и баланс Л/П",
        points = listOf(
            "«Пропуск тишины» автоматически ускоряет длинные паузы в треках и подкастах.",
            "«Плавный старт и пауза» мягко изменяет громкость (~0.26 с) вместо резкого щелчка.",
            "«Кроссфейд» (2–8 сек) делает мягкое затухание в конце трека и плавный вход следующего.",
            "«Баланс Л / П» смещает громкость между левым и правым каналом в реальном времени (удобно, если один наушник играет тише). Кнопка «Центр» сбрасывает баланс в 0%."
        )
    ),
    GuideManualSection(
        id = "widget_notif",
        icon = AppIcons.Widgets,
        title = "Виджет 4×1 и уведомления",
        summary = "Управление без открытия приложения",
        points = listOf(
            "Нажмите «Добавить виджет на экран» в настройках или выберите AuPlayer в меню виджетов телефона.",
            "Базовый размер 4×1 можно свободно растягивать: в форматах 4×2 и 4×3+ появляются крупная обложка, альбом и дополнительные элементы.",
            "Переключение треков на виджете выполняется кнопками (система Android не поддерживает горизонтальный свайп внутри виджетов).",
            "В шторке уведомлений и на экране блокировки доступны Пауза, Назад, Вперёд и кнопка «Избранное».",
            "На Android 13+ разрешение уведомлений необязательно — если отказали при первом запуске, его всегда можно включить вверху настроек."
        )
    ),
    GuideManualSection(
        id = "backup_ui",
        icon = AppIcons.Backup,
        title = "Оформление, папки и бэкапы",
        summary = "Темы, вибрация, .m3u и полный .json",
        points = listOf(
            "«Динамический цвет из обложки» извлекает главный цвет текущей обложки и плавно перекрашивает акценты интерфейса.",
            "В разделе «Интерфейс и жесты» отключаются вибрация кнопок и свайп по мини-плееру.",
            "«Скрытые папки» убирают лишние директории из медиатеки без удаления файлов.",
            "«Экспорт / Импорт .m3u» — стандартный формат только для плейлистов, подходит для переноса из других плееров.",
            "«Сохранить / Восстановить .json» — полный бэкап AuPlayer: плейлисты, избранное, скрытые папки, тема, акцент, эквалайзер, скорость и все аудио-настройки.",
            "При повороте экрана или на планшете интерфейс автоматически адаптируется (боковая навигация и двухколоночный плеер)."
        )
    )
)

@Composable
fun UserGuideDialog(
    checkedSteps: Set<String>,
    onToggleStep: (String) -> Unit,
    onResetChecklist: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = NeumorphicTheme.colors
    var activeTab by remember { mutableStateOf(GuideTab.CHECKLIST) }
    var expandedSectionIds by remember { mutableStateOf(setOf(manualSections.first().id)) }

    val completedCount = checklistItems.count { checkedSteps.contains(it.id) }
    val totalCount = checklistItems.size
    val progress by animateFloatAsState(
        targetValue = if (totalCount > 0) completedCount.toFloat() / totalCount.toFloat() else 0f,
        animationSpec = tween(durationMillis = 260),
        label = "guide_checklist_progress"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 560.dp)
                .fillMaxHeight(0.86f)
                .neumorphic(NeumorphicStyle.Raised(cornerRadius = 24.dp, shadowElevation = 4.dp)),
            shape = RoundedCornerShape(24.dp),
            color = colors.surfaceDialog
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = AppIcons.MenuBook,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(23.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Инструкция и чек-лист",
                            color = colors.textPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "AuPlayer • быстрый старт и подсказки",
                            color = colors.textMuted,
                            fontSize = 11.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Tab switcher: Чек-лист | Инструкция
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GuideTab.entries.forEach { tab ->
                        val label = if (tab == GuideTab.CHECKLIST) {
                            "${tab.label} ($completedCount/$totalCount)"
                        } else {
                            tab.label
                        }
                        NeumorphicButton(
                            text = label,
                            isActive = activeTab == tab,
                            onClick = { activeTab = tab },
                            cornerRadius = 11.dp,
                            shadowElevation = 3.dp,
                            fontSize = 12.sp,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .testTag("guide_tab_${tab.name.lowercase()}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (activeTab == GuideTab.CHECKLIST) {
                    // Progress header
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .tactile3DPillSurface(cornerRadius = 14.dp, isDepressed = true)
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (completedCount == totalCount) {
                                    "Готово! Вы освоили AuPlayer"
                                } else {
                                    "Отмечайте шаги по мере знакомства"
                                },
                                color = if (completedCount == totalCount) colors.accent else colors.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            if (completedCount > 0) {
                                Text(
                                    text = "Сбросить",
                                    color = colors.accent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable(onClick = onResetChecklist)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                        .testTag("guide_reset_checklist_button")
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(colors.trackBackground)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                                    .fillMaxHeight()
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(
                                                colors.accent,
                                                colors.accentSecondary,
                                                colors.progressEnd
                                            )
                                        )
                                    )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 2.dp, vertical = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        checklistItems.forEach { item ->
                            val isChecked = checkedSteps.contains(item.id)
                            ChecklistStepCard(
                                item = item,
                                isChecked = isChecked,
                                onToggle = { onToggleStep(item.id) }
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                } else {
                    // Expand/collapse all helper row
                    val allExpanded = expandedSectionIds.size == manualSections.size
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Нажмите на раздел для подсказок",
                            color = colors.textMuted,
                            fontSize = 11.sp
                        )
                        Text(
                            text = if (allExpanded) "Свернуть всё" else "Развернуть всё",
                            color = colors.accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    expandedSectionIds = if (allExpanded) {
                                        emptySet()
                                    } else {
                                        manualSections.map { it.id }.toSet()
                                    }
                                }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .testTag("guide_expand_all_button")
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 2.dp, vertical = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        manualSections.forEach { section ->
                            val isExpanded = expandedSectionIds.contains(section.id)
                            ManualAccordionCard(
                                section = section,
                                isExpanded = isExpanded,
                                onToggle = {
                                    expandedSectionIds = if (isExpanded) {
                                        expandedSectionIds - section.id
                                    } else {
                                        expandedSectionIds + section.id
                                    }
                                }
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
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
                        .testTag("guide_close_button")
                )
            }
        }
    }
}

@Composable
private fun ChecklistStepCard(
    item: GuideChecklistItem,
    isChecked: Boolean,
    onToggle: () -> Unit
) {
    val colors = NeumorphicTheme.colors
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current
    val checkBg by animateColorAsState(
        targetValue = if (isChecked) colors.accent else colors.trackBackground,
        animationSpec = tween(durationMillis = 160),
        label = "checklist_box_color"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tactile3DPillSurface(cornerRadius = 14.dp, isDepressed = isChecked)
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Checkbox,
                onClick = {
                    if (hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onToggle()
                }
            )
            .padding(horizontal = 12.dp, vertical = 11.dp)
            .testTag("guide_check_${item.id}"),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .padding(top = 2.dp)
                .size(24.dp)
                .clip(CircleShape)
                .background(checkBg),
            contentAlignment = Alignment.Center
        ) {
            if (isChecked) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Выполнено",
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = item.title,
                color = if (isChecked) colors.textMuted else colors.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                textDecoration = if (isChecked) TextDecoration.LineThrough else TextDecoration.None
            )
            Text(
                text = item.hint,
                color = colors.textMuted.copy(alpha = if (isChecked) 0.72f else 1f),
                fontSize = 11.5.sp,
                lineHeight = 16.sp
            )
        }
    }
}

@Composable
private fun ManualAccordionCard(
    section: GuideManualSection,
    isExpanded: Boolean,
    onToggle: () -> Unit
) {
    val colors = NeumorphicTheme.colors
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .tactile3DPillSurface(cornerRadius = 14.dp, isDepressed = isExpanded)
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = {
                    if (hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onToggle()
                }
            )
            .padding(horizontal = 13.dp, vertical = 11.dp)
            .testTag("guide_section_${section.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = section.icon,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = section.title,
                    color = if (isExpanded) colors.accent else colors.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = section.summary,
                    color = colors.textMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = if (isExpanded) AppIcons.ExpandLess else AppIcons.ExpandMore,
                contentDescription = if (isExpanded) "Свернуть" else "Развернуть",
                tint = if (isExpanded) colors.accent else colors.textMuted,
                modifier = Modifier.size(20.dp)
            )
        }

        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically(tween(180)) + fadeIn(tween(150)),
            exit = shrinkVertically(tween(150)) + fadeOut(tween(120))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, start = 2.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                section.points.forEach { point ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "•",
                            color = colors.accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = point,
                            color = colors.textPrimary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

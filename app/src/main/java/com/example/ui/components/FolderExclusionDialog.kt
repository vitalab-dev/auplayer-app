package com.example.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.ui.FolderGroup
import com.example.ui.theme.AppIcons
import com.example.ui.theme.NeumorphicStyle
import com.example.ui.theme.NeumorphicTheme
import com.example.ui.theme.neumorphic

@Composable
fun FolderExclusionDialog(
    folders: List<FolderGroup>,
    excludedFolders: Set<String>,
    onToggleFolder: (String) -> Unit,
    onShowAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = NeumorphicTheme.colors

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
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Скрытые папки",
                    color = colors.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Исключите папки с записями диктофона, голосовыми или системными звуками из медиатеки.",
                    color = colors.textMuted,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )

                if (folders.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .neumorphic(NeumorphicStyle.Inset(cornerRadius = 14.dp, shadowElevation = 3.dp))
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Папки с аудиофайлами пока не найдены",
                            color = colors.textMuted,
                            fontSize = 13.sp
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 310.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(vertical = 4.dp, horizontal = 2.dp)
                    ) {
                        items(folders, key = { it.path }) { folder ->
                            val isHidden = excludedFolders.contains(folder.path)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .neumorphic(
                                        if (isHidden) {
                                            NeumorphicStyle.Inset(cornerRadius = 14.dp, shadowElevation = 3.dp)
                                        } else {
                                            NeumorphicStyle.Raised(cornerRadius = 14.dp, shadowElevation = 3.dp)
                                        }
                                    )
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (isHidden) AppIcons.FolderOff else AppIcons.Folder,
                                    contentDescription = null,
                                    tint = if (isHidden) colors.textMuted else colors.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${folder.name} (${folder.songs.size})",
                                        color = if (isHidden) colors.textMuted else colors.textPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = folder.path,
                                        color = colors.textMuted.copy(alpha = 0.8f),
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                NeumorphicButton(
                                    text = if (isHidden) "Скрыта" else "Видна",
                                    isActive = isHidden,
                                    onClick = { onToggleFolder(folder.path) },
                                    cornerRadius = 10.dp,
                                    shadowElevation = 2.dp,
                                    fontSize = 11.sp,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .height(36.dp)
                                        .testTag("folder_toggle_${folder.name}")
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (excludedFolders.isNotEmpty()) {
                        NeumorphicButton(
                            text = "Показать все",
                            onClick = onShowAll,
                            cornerRadius = 12.dp,
                            shadowElevation = 3.dp,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("folder_show_all_button")
                        )
                    }
                    NeumorphicButton(
                        text = "Готово",
                        onClick = onDismiss,
                        cornerRadius = 12.dp,
                        shadowElevation = 4.dp,
                        fontSize = 14.sp,
                        inactiveTextColor = colors.textPrimary,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("folder_exclusion_close_button")
                    )
                }
            }
        }
    }
}

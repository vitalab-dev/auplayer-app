package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.audio.HeadsetBatteryMonitor
import com.example.ui.components.NeumorphicButton
import com.example.ui.theme.AppIcons
import com.example.ui.theme.NeumorphicStyle
import com.example.ui.theme.NeumorphicTheme
import com.example.ui.theme.neumorphic
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberMultiplePermissionsState

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun PermissionScreen(
    onAudioPermissionGranted: () -> Unit = {},
    onPermissionsGranted: @Composable () -> Unit
) {
    val colors = NeumorphicTheme.colors
    val context = LocalContext.current
    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    val permissionsList = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> listOf(
            Manifest.permission.READ_MEDIA_AUDIO,
            Manifest.permission.POST_NOTIFICATIONS,
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.BLUETOOTH_SCAN
        )
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> listOf(
            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.BLUETOOTH_SCAN
        )
        else -> listOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    val permissionsState = rememberMultiplePermissionsState(permissions = permissionsList)
    // Only audio access blocks entry; notification & Bluetooth permissions are optional and can be enabled later in Settings.
    val isAudioGranted = permissionsState.permissions.any {
        it.permission == audioPermission && it.status.isGranted
    }
    val isBluetoothGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        permissionsState.permissions.any {
            it.permission == Manifest.permission.BLUETOOTH_CONNECT && it.status.isGranted
        }
    } else true

    LaunchedEffect(isAudioGranted) {
        if (isAudioGranted) {
            onAudioPermissionGranted()
        }
    }

    LaunchedEffect(isBluetoothGranted) {
        if (isBluetoothGranted) {
            HeadsetBatteryMonitor.refreshAsync(context)
        }
    }

    if (isAudioGranted) {
        onPermissionsGranted()
    } else {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(colors.backgroundTop, colors.backgroundBottom)
                    )
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.widthIn(max = 420.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(100.dp)
                        .neumorphic(NeumorphicStyle.CircleRaised(shadowElevation = 10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = AppIcons.MusicNote,
                        contentDescription = "Музыка",
                        tint = colors.accent,
                        modifier = Modifier.size(48.dp)
                    )
                }

                Spacer(modifier = Modifier.height(32.dp))

                Text(
                    text = "Требуется доступ к аудио",
                    color = colors.textPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Чтобы найти и воспроизводить музыку на устройстве, предоставьте доступ к аудиофайлам. Уведомления можно разрешить сразу или позже в настройках.",
                    color = colors.textMuted,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(36.dp))

                NeumorphicButton(
                    text = "Предоставить доступ",
                    onClick = { permissionsState.launchMultiplePermissionRequest() },
                    cornerRadius = 14.dp,
                    shadowElevation = 6.dp,
                    fontSize = 16.sp,
                    inactiveTextColor = colors.textPrimary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("grant_permissions_button")
                )
            }
        }
    }
}

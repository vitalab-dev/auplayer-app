package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.data.audio.HeadsetBatteryMonitor
import com.example.ui.AudioPlayerViewModel
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.screens.PermissionScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.NeumorphicTheme
import kotlinx.coroutines.flow.MutableStateFlow

import android.net.Uri

class MainActivity : ComponentActivity() {
    private val viewModel: AudioPlayerViewModel by viewModels()
    private val openNowPlayingTrigger = MutableStateFlow(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (intent?.getBooleanExtra(EXTRA_OPEN_NOW_PLAYING, false) == true) {
            openNowPlayingTrigger.value = true
        }
        val hasExternalAction = intent?.action in listOf(
            Intent.ACTION_VIEW,
            Intent.ACTION_SEND,
            Intent.ACTION_SEND_MULTIPLE
        )
        if (savedInstanceState == null || hasExternalAction) {
            handleIncomingAudioIntent(intent)
        }
        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val shouldOpenNowPlaying by openNowPlayingTrigger.collectAsStateWithLifecycle()
            MyApplicationTheme(
                themeMode = uiState.themeMode,
                accentColor = uiState.accentColor,
                dynamicAccentColor = if (uiState.dynamicAccentEnabled) uiState.dynamicAccentColor else null,
                hapticsEnabled = uiState.hapticsEnabled
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = NeumorphicTheme.colors.backgroundBottom
                ) {
                    PermissionScreen(
                        onAudioPermissionGranted = {
                            viewModel.loadLibraryIfPermitted()
                        }
                    ) {
                        MusicPlayerApp(
                            viewModel = viewModel,
                            shouldOpenNowPlaying = shouldOpenNowPlaying,
                            onNowPlayingOpened = { openNowPlayingTrigger.value = false }
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.loadLibraryIfPermitted()
        HeadsetBatteryMonitor.ensureStarted(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_NOW_PLAYING, false)) {
            openNowPlayingTrigger.value = true
        }
        handleIncomingAudioIntent(intent)
    }

    private fun handleIncomingAudioIntent(intent: Intent?) {
        if (intent == null) return
        val uris = extractAudioUris(intent)
        if (uris.isNotEmpty()) {
            uris.forEach { uri ->
                try {
                    contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } catch (_: Exception) {}
                try {
                    grantUriPermission(packageName, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } catch (_: Exception) {}
            }
            openNowPlayingTrigger.value = true
            viewModel.handleExternalAudioUris(uris) {
                openNowPlayingTrigger.value = true
            }
        }
    }

    private fun extractAudioUris(intent: Intent): List<Uri> {
        val uris = mutableListOf<Uri>()
        when (intent.action) {
            Intent.ACTION_VIEW -> {
                intent.data?.let { uris.add(it) }
            }
            Intent.ACTION_SEND -> {
                @Suppress("DEPRECATION")
                val stream = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri
                }
                if (stream != null) {
                    uris.add(stream)
                } else if (intent.data != null) {
                    uris.add(intent.data!!)
                }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                @Suppress("DEPRECATION")
                val streamList = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                }
                if (!streamList.isNullOrEmpty()) {
                    uris.addAll(streamList.filterNotNull())
                }
            }
        }
        intent.clipData?.let { clipData ->
            for (i in 0 until clipData.itemCount) {
                clipData.getItemAt(i)?.uri?.let { clipUri ->
                    if (!uris.contains(clipUri)) {
                        uris.add(clipUri)
                    }
                }
            }
        }
        return uris.distinct()
    }

    companion object {
        const val EXTRA_OPEN_NOW_PLAYING = "com.example.extra.OPEN_NOW_PLAYING"
    }
}

@Composable
fun MusicPlayerApp(
    viewModel: AudioPlayerViewModel,
    shouldOpenNowPlaying: Boolean = false,
    onNowPlayingOpened: () -> Unit = {}
) {
    val navController = rememberNavController()
    val context = LocalContext.current

    var btPromptAttempted by rememberSaveable { mutableStateOf(false) }
    val bluetoothPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.any { it }) {
            HeadsetBatteryMonitor.refreshAsync(context)
        }
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !btPromptAttempted) {
            val missing = listOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN
            ).filter { perm ->
                ContextCompat.checkSelfPermission(context, perm) != PackageManager.PERMISSION_GRANTED
            }
            if (missing.isNotEmpty()) {
                btPromptAttempted = true
                bluetoothPermissionsLauncher.launch(missing.toTypedArray())
            }
        }
    }

    LaunchedEffect(shouldOpenNowPlaying) {
        if (shouldOpenNowPlaying) {
            val currentRoute = navController.currentDestination?.route
            if (currentRoute != "now_playing") {
                navController.navigate("now_playing") {
                    launchSingleTop = true
                }
            }
            onNowPlayingOpened()
        }
    }

    NavHost(
        navController = navController,
        startDestination = "library",
        enterTransition = {
            fadeIn(animationSpec = tween(320)) + slideInVertically(animationSpec = tween(320)) { it / 12 }
        },
        exitTransition = { fadeOut(animationSpec = tween(240)) },
        popEnterTransition = { fadeIn(animationSpec = tween(320)) },
        popExitTransition = {
            fadeOut(animationSpec = tween(240)) + slideOutVertically(animationSpec = tween(240)) { it / 12 }
        }
    ) {
        composable("library") {
            LibraryScreen(
                viewModel = viewModel,
                onNavigateToNowPlaying = {
                    navController.navigate("now_playing")
                },
                onNavigateToSettings = {
                    navController.navigate("settings")
                }
            )
        }
        composable("now_playing") {
            NowPlayingScreen(
                viewModel = viewModel,
                onBack = {
                    navController.popBackStack()
                },
                onNavigateToSettings = {
                    navController.navigate("settings") {
                        launchSingleTop = true
                    }
                }
            )
        }
        composable(
            route = "settings",
            enterTransition = {
                fadeIn(animationSpec = tween(300)) + slideInHorizontally(animationSpec = tween(300)) { it / 6 }
            },
            popExitTransition = {
                fadeOut(animationSpec = tween(240)) + slideOutHorizontally(animationSpec = tween(240)) { it / 6 }
            }
        ) {
            SettingsScreen(
                viewModel = viewModel,
                onBack = {
                    navController.popBackStack()
                }
            )
        }
    }
}

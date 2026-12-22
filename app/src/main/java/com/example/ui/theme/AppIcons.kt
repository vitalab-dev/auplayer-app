package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Self-contained 24x24 Material vector icons replacing `material-icons-extended`
 * so the release APK carries zero unnecessary icon library bloat.
 */
object AppIcons {

    private fun icon(
        name: String,
        pathData: String,
        autoMirror: Boolean = false
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
        autoMirror = autoMirror
    ).apply {
        addPath(
            pathData = PathParser().parsePathString(pathData).toNodes(),
            pathFillType = PathFillType.NonZero,
            fill = SolidColor(Color.Black)
        )
    }.build()

    val Album: ImageVector by lazy {
        icon(
            "Album",
            "M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM12,16.5c-2.49,0 -4.5,-2.01 -4.5,-4.5S9.51,7.5 12,7.5s4.5,2.01 4.5,4.5 -2.01,4.5 -4.5,4.5zM12,11c-0.55,0 -1,0.45 -1,1s0.45,1 1,1 1,-0.45 1,-1 -0.45,-1 -1,-1z"
        )
    }

    val ArrowDownward: ImageVector by lazy {
        icon(
            "ArrowDownward",
            "M20,12l-1.41,-1.41L13,16.17V4h-2v12.17l-5.58,-5.59L4,12l8,8 8,-8z"
        )
    }

    val ArrowUpward: ImageVector by lazy {
        icon(
            "ArrowUpward",
            "M4,12l1.41,1.41L11,7.83V20h2V7.83l5.58,5.59L20,12l-8,-8 -8,8z"
        )
    }

    val Audiotrack: ImageVector by lazy {
        icon(
            "Audiotrack",
            "M12,3v9.28c-0.47,-0.17 -0.97,-0.28 -1.5,-0.28C8.01,12 6,14.01 6,16.5S8.01,21 10.5,21c2.31,0 4.2,-1.75 4.45,-4H15V6h4V3h-7z"
        )
    }

    val Backup: ImageVector by lazy {
        icon(
            "Backup",
            "M19.35,10.04C18.67,6.59 15.64,4 12,4 9.11,4 6.6,5.64 5.35,8.04 2.34,8.36 0,10.91 0,14c0,3.31 2.69,6 6,6h13c2.76,0 5,-2.24 5,-5 0,-2.64 -2.05,-4.78 -4.65,-4.96zM14,13v4h-4v-4H7l5,-5 5,5h-3z"
        )
    }

    val ColorLens: ImageVector by lazy {
        icon(
            "ColorLens",
            "M12,3c-4.97,0 -9,4.03 -9,9 0,4.97 4.03,9 9,9 0.83,0 1.5,-0.67 1.5,-1.5 0,-0.39 -0.15,-0.74 -0.39,-1.01 -0.23,-0.26 -0.38,-0.61 -0.38,-0.99 0,-0.83 0.67,-1.5 1.5,-1.5H16c2.76,0 5,-2.24 5,-5 0,-4.42 -4.03,-8 -9,-8zM6.5,12c-0.83,0 -1.5,-0.67 -1.5,-1.5S5.67,9 6.5,9 8,9.67 8,10.5 7.33,12 6.5,12zM9.5,8C8.67,8 8,7.33 8,6.5S8.67,5 9.5,5s1.5,0.67 1.5,1.5S10.33,8 9.5,8zM14.5,8c-0.83,0 -1.5,-0.67 -1.5,-1.5S13.67,5 14.5,5s1.5,0.67 1.5,1.5S15.33,8 14.5,8zM17.5,12c-0.83,0 -1.5,-0.67 -1.5,-1.5S16.67,9 17.5,9s1.5,0.67 1.5,1.5 -0.67,1.5 -1.5,1.5z"
        )
    }

    val ContentCopy: ImageVector by lazy {
        icon(
            "ContentCopy",
            "M16,1H4c-1.1,0 -2,0.9 -2,2v14h2V3h12V1zM19,5H8c-1.1,0 -2,0.9 -2,2v14c0,1.1 0.9,2 2,2h11c1.1,0 2,-0.9 2,-2V7c0,-1.1 -0.9,-2 -2,-2zM19,21H8V7h11v14z"
        )
    }

    val CreateNewFolder: ImageVector by lazy {
        icon(
            "CreateNewFolder",
            "M20,6h-8l-2,-2H4c-1.11,0 -1.99,0.89 -1.99,2L2,18c0,1.11 0.89,2 2,2h16c1.11,0 2,-0.89 2,-2V8c0,-1.11 -0.89,-2 -2,-2zM19,14h-3v3h-2v-3h-3v-2h3V9h2v3h3v2z"
        )
    }

    val DeleteOutline: ImageVector by lazy {
        icon(
            "DeleteOutline",
            "M6,19c0,1.1 0.9,2 2,2h8c1.1,0 2,-0.9 2,-2V7H6v12zM8,9h8v10H8V9zM15.5,4l-1,-1h-5l-1,1H5v2h14V4z"
        )
    }

    val DeleteSweep: ImageVector by lazy {
        icon(
            "DeleteSweep",
            "M15,16h4v2h-4v-2zM15,8h7v2h-7v-2zM15,12h6v2h-6v-2zM3,18c0,1.1 0.9,2 2,2h6c1.1,0 2,-0.9 2,-2V8H3v10zM14,5h-3l-1,-1H6L5,5H2v2h12V5z"
        )
    }

    val Equalizer: ImageVector by lazy {
        icon(
            "Equalizer",
            "M10,20h4V4h-4v16zM4,20h4v-8H4v8zM16,9v11h4V9h-4z"
        )
    }

    val ExpandLess: ImageVector by lazy {
        icon(
            "ExpandLess",
            "M12,8l-6,6 1.41,1.41L12,10.83l4.59,4.58L18,14z"
        )
    }

    val ExpandMore: ImageVector by lazy {
        icon(
            "ExpandMore",
            "M16.59,8.59L12,13.17 7.41,8.59 6,10l6,6 6,-6z"
        )
    }

    val Explore: ImageVector by lazy {
        icon(
            "Explore",
            "M12,10.9c-0.61,0 -1.1,0.49 -1.1,1.1s0.49,1.1 1.1,1.1c0.61,0 1.1,-0.49 1.1,-1.1s-0.49,-1.1 -1.1,-1.1zM12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM14.19,14.19L6,18l3.81,-8.19L18,6l-3.81,8.19z"
        )
    }

    val FilterList: ImageVector by lazy {
        icon(
            "FilterList",
            "M10,18h4v-2h-4v2zM3,6v2h18V6H3zM6,13h12v-2H6v2z"
        )
    }

    val Folder: ImageVector by lazy {
        icon(
            "Folder",
            "M10,4H4c-1.1,0 -1.99,0.9 -1.99,2L2,18c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V8c0,-1.1 -0.9,-2 -2,-2h-8l-2,-2z"
        )
    }

    val FolderOff: ImageVector by lazy {
        icon(
            "FolderOff",
            "M20,6h-8l-2,-2H6.83l14.96,14.96C21.92,18.67 22,18.35 22,18V8c0,-1.1 -0.9,-2 -2,-2zM2.1,2.1L0.69,3.51l1.56,1.56C2.1,5.35 2,5.66 2,6v12c0,1.1 0.9,2 2,2h13.17l3.31,3.31 1.41,-1.41L2.1,2.1z"
        )
    }

    val FolderOpen: ImageVector by lazy {
        icon(
            "FolderOpen",
            "M20,6h-8l-2,-2H4c-1.1,0 -1.99,0.9 -1.99,2L2,18c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V8c0,-1.1 -0.9,-2 -2,-2zM20,18H4V8h16v10z"
        )
    }

    val GraphicEq: ImageVector by lazy {
        icon(
            "GraphicEq",
            "M7,18h2V6H7v12zM11,22h2V2h-2v20zM3,14h2v-4H3v4zM15,18h2V6h-2v12zM19,10v4h2v-4h-2z"
        )
    }

    val Headphones: ImageVector by lazy {
        icon(
            "Headphones",
            "M12,3a9,9 0 0,0 -9,9v7c0,1.1 0.9,2 2,2h4v-8H5v-1c0,-3.87 3.13,-7 7,-7s7,3.13 7,7v1h-4v8h4c1.1,0 2,-0.9 2,-2v-7a9,9 0 0,0 -9,-9z"
        )
    }

    val HelpOutline: ImageVector by lazy {
        icon(
            "HelpOutline",
            "M11,18h2v-2h-2v2zM12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM12,20c-4.41,0 -8,-3.59 -8,-8s3.59,-8 8,-8 8,3.59 8,8 -3.59,8 -8,8zM12,6c-2.21,0 -4,1.79 -4,4h2c0,-1.1 0.9,-2 2,-2s2,0.9 2,2c0,2 -3,1.75 -3,5h2c0,-2.25 3,-2.5 3,-5 0,-2.21 -1.79,-4 -4,-4z",
            autoMirror = true
        )
    }

    val HighQuality: ImageVector by lazy {
        icon(
            "HighQuality",
            "M19,4H5c-1.11,0 -2,0.9 -2,2v12c0,1.1 0.89,2 2,2h14c1.1,0 2,-0.9 2,-2V6c0,-1.1 -0.9,-2 -2,-2zM11,15H9.5v-2h-2v2H6V9h1.5v2.5h2V9H11v6zM18,14c0,0.55 -0.45,1 -1,1h-0.75v1.5h-1.5V15H14c-0.55,0 -1,-0.45 -1,-1v-4c0,-0.55 0.45,-1 1,-1h3c0.55,0 1,0.45 1,1v4zM14.5,13.5h2v-3h-2v3z"
        )
    }

    val History: ImageVector by lazy {
        icon(
            "History",
            "M13,3c-4.97,0 -9,4.03 -9,9H1l3.89,3.89 0.07,0.14L9,12H6c0,-3.87 3.13,-7 7,-7s7,3.13 7,7 -3.13,7 -7,7c-1.93,0 -3.68,-0.79 -4.94,-2.06l-1.42,1.42C8.27,19.99 10.51,21 13,21c4.97,0 9,-4.03 9,-9s-4.03,-9 -9,-9zM12,8v5l4.28,2.54 0.72,-1.21 -3.5,-2.08V8H12z"
        )
    }

    val LibraryMusic: ImageVector by lazy {
        icon(
            "LibraryMusic",
            "M20,2H8c-1.1,0 -2,0.9 -2,2v12c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2V4c0,-1.1 -0.9,-2 -2,-2zM18,7h-3v5.5c0,1.38 -1.12,2.5 -2.5,2.5S10,13.88 10,12.5s1.12,-2.5 2.5,-2.5c0.57,0 1.08,0.19 1.5,0.51V5h4v2zM4,6H2v14c0,1.1 0.9,2 2,2h14v-2H4V6z"
        )
    }

    val Lyrics: ImageVector by lazy {
        icon(
            "Lyrics",
            "M14,9c0,-2.04 1.24,-3.79 3,-4.57V4c0,-1.1 -0.9,-2 -2,-2H4C2.9,2 2.01,2.9 2.01,4L2,22l4,-4h9c1.1,0 2,-0.9 2,-2v-2.42C15.24,12.8 14,11.05 14,9zM10,14H6v-2h4v2zM13,11H6V9h7v2zM13,8H6V6h7v2zM20,6.18C19.69,6.07 19.35,6 19,6c-1.66,0 -3,1.34 -3,3s1.34,3 3,3 3,-1.34 3,-3V3h2V1h-4v5.18z"
        )
    }

    val MenuBook: ImageVector by lazy {
        icon(
            "MenuBook",
            "M21,5c-1.11,-0.35 -2.33,-0.5 -3.5,-0.5 -1.95,0 -4.05,0.4 -5.5,1.5 -1.45,-1.1 -3.55,-1.5 -5.5,-1.5S2.45,4.9 1,6v14.65c0,0.25 0.25,0.5 0.5,0.5 0.1,0 0.15,-0.05 0.25,-0.05C3.1,20.45 5.05,20 6.5,20c1.95,0 4.05,0.4 5.5,1.5 1.35,-0.85 3.8,-1.5 5.5,-1.5 1.65,0 3.35,0.3 4.75,1.05 0.1,0.05 0.15,0.05 0.25,0.05 0.25,0 0.5,-0.25 0.5,-0.5V6c-0.6,-0.45 -1.25,-0.75 -2,-1zM21,18.5c-1.1,-0.35 -2.3,-0.5 -3.5,-0.5 -1.7,0 -4.15,0.65 -5.5,1.5V8c1.35,-0.85 3.8,-1.5 5.5,-1.5 1.2,0 2.4,0.15 3.5,0.5v11.5z",
            autoMirror = true
        )
    }

    val MusicNote: ImageVector by lazy {
        icon(
            "MusicNote",
            "M12,3v10.55c-0.59,-0.34 -1.27,-0.55 -2,-0.55 -2.21,0 -4,1.79 -4,4s1.79,4 4,4 4,-1.79 4,-4V7h4V3h-6z"
        )
    }

    val MusicOff: ImageVector by lazy {
        icon(
            "MusicOff",
            "M4.27,3L3,4.27l9,9v0.28c-0.59,-0.34 -1.27,-0.55 -2,-0.55 -2.21,0 -4,1.79 -4,4s1.79,4 4,4 4,-1.79 4,-4v-1.73L19.73,21 21,19.73 4.27,3zM14,7h4V3h-6v5.18l2,2z"
        )
    }

    val NotificationsActive: ImageVector by lazy {
        icon(
            "NotificationsActive",
            "M7.58,4.08L6.15,2.65C3.75,4.48 2.17,7.3 2.03,10.5h2c0.15,-2.65 1.51,-4.97 3.55,-6.42zM19.97,10.5h2c-0.15,-3.2 -1.73,-6.02 -4.12,-7.85l-1.42,1.43c2.02,1.45 3.39,3.77 3.54,6.42zM18,11c0,-3.07 -1.64,-5.64 -4.5,-6.32V4c0,-0.83 -0.67,-1.5 -1.5,-1.5s-1.5,0.67 -1.5,1.5v0.68C7.63,5.36 6,7.92 6,11v5l-2,2v1h16v-1l-2,-2v-5zM12,22c0.14,0 0.27,-0.01 0.4,-0.04 0.65,-0.14 1.18,-0.58 1.44,-1.18 0.1,-0.24 0.15,-0.5 0.15,-0.78h-4c0.01,1.1 0.9,2 2.01,2z"
        )
    }

    val Palette: ImageVector by lazy {
        icon(
            "Palette",
            "M12,22C6.49,22 2,17.51 2,12S6.49,2 12,2s10,4.04 10,9c0,3.31 -2.69,6 -6,6h-1.77c-0.28,0 -0.5,0.22 -0.5,0.5 0,0.12 0.05,0.23 0.13,0.33 0.41,0.47 0.64,1.06 0.64,1.67 0,1.38 -1.12,2.5 -2.5,2.5zM6.5,12c-0.83,0 -1.5,-0.67 -1.5,-1.5S5.67,9 6.5,9 8,9.67 8,10.5 7.33,12 6.5,12zM9.5,8C8.67,8 8,7.33 8,6.5S8.67,5 9.5,5s1.5,0.67 1.5,1.5S10.33,8 9.5,8zM14.5,8c-0.83,0 -1.5,-0.67 -1.5,-1.5S13.67,5 14.5,5s1.5,0.67 1.5,1.5S15.33,8 14.5,8zM17.5,12c-0.83,0 -1.5,-0.67 -1.5,-1.5S16.67,9 17.5,9s1.5,0.67 1.5,1.5 -0.67,1.5 -1.5,1.5z"
        )
    }

    val Pause: ImageVector by lazy {
        icon(
            "Pause",
            "M6.5,5h3.5v14H6.5zM14,5h3.5v14H14z"
        )
    }

    val PlayCircle: ImageVector by lazy {
        icon(
            "PlayCircle",
            "M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM10,16.5v-9l6,4.5 -6,4.5z"
        )
    }

    val PlaylistAdd: ImageVector by lazy {
        icon(
            "PlaylistAdd",
            "M14,10H3v2h11V10zM14,6H3v2h11V6zM18,14v-4h-2v4h-4v2h4v4h2v-4h4v-2H18zM3,16h7v-2H3V16z",
            autoMirror = true
        )
    }

    val PlaylistAddCheck: ImageVector by lazy {
        icon(
            "PlaylistAddCheck",
            "M3,10h11v2H3V10zM3,6h11v2H3V6zM3,14h7v2H3V14zM20.59,11.93l-4.25,4.24 -2.12,-2.12 -1.41,1.41L16.34,19 22,13.34 20.59,11.93z",
            autoMirror = true
        )
    }

    val PlaylistPlay: ImageVector by lazy {
        icon(
            "PlaylistPlay",
            "M3,10h11v2H3V10zM3,6h11v2H3V6zM3,14h7v2H3V14zM16,13v8l6,-4L16,13z",
            autoMirror = true
        )
    }

    val PrivacyTip: ImageVector by lazy {
        icon(
            "PrivacyTip",
            "M12,1L3,5v6c0,5.55 3.84,10.74 9,12 5.16,-1.26 9,-6.45 9,-12V5l-9,-4zM11,7h2v2h-2V7zM11,11h2v6h-2v-6z"
        )
    }

    val QueueMusic: ImageVector by lazy {
        icon(
            "QueueMusic",
            "M15,6H3v2h12V6zM15,10H3v2h12V10zM3,16h8v-2H3V16zM17,6v8.18c-0.31,-0.11 -0.65,-0.18 -1,-0.18 -1.66,0 -3,1.34 -3,3s1.34,3 3,3 3,-1.34 3,-3V8h3V6H17z",
            autoMirror = true
        )
    }

    val Repeat: ImageVector by lazy {
        icon(
            "Repeat",
            "M7,7h10v3l4,-4 -4,-4v3H5v6h2V7zM17,17H7v-3l-4,4 4,4v-3h12v-6h-2v4z"
        )
    }

    val RepeatOne: ImageVector by lazy {
        icon(
            "RepeatOne",
            "M7,7h10v3l4,-4 -4,-4v3H5v6h2V7zM17,17H7v-3l-4,4 4,4v-3h12v-6h-2v4zM13,15V9h-1l-2,1v1h1.5v4H13z"
        )
    }

    val Restore: ImageVector by lazy {
        icon(
            "Restore",
            "M13,3c-4.97,0 -9,4.03 -9,9H1l3.89,3.89 0.07,0.14L9,12H6c0,-3.87 3.13,-7 7,-7s7,3.13 7,7 -3.13,7 -7,7c-1.93,0 -3.68,-0.79 -4.94,-2.06l-1.42,1.42C8.27,19.99 10.51,21 13,21c4.97,0 9,-4.03 9,-9s-4.03,-9 -9,-9zM12,8v5l4.28,2.54 0.72,-1.21 -3.5,-2.08V8H12z"
        )
    }

    val Schedule: ImageVector by lazy {
        icon(
            "Schedule",
            "M11.99,2C6.47,2 2,6.48 2,12s4.47,10 9.99,10C17.52,22 22,17.52 22,12S17.52,2 11.99,2zM12,20c-4.42,0 -8,-3.58 -8,-8s3.58,-8 8,-8 8,3.58 8,8 -3.58,8 -8,8zM12.5,7H11v6l5.25,3.15 0.75,-1.23 -4.5,-2.67z"
        )
    }

    val Shuffle: ImageVector by lazy {
        icon(
            "Shuffle",
            "M10.59,9.17L5.41,4 4,5.41l5.17,5.17 1.42,-1.41zM14.5,4l2.04,2.04L4,18.59 5.41,20 17.96,7.46 20,9.5V4h-5.5zM14.83,13.41l-1.41,1.41 3.13,3.13L14.5,20H20v-5.5l-2.04,2.04 -3.13,-3.13z"
        )
    }

    val SkipNext: ImageVector by lazy {
        icon(
            "SkipNext",
            "M6,18l8.5,-6L6,6v12zM16,6v12h2V6h-2z"
        )
    }

    val SkipPrevious: ImageVector by lazy {
        icon(
            "SkipPrevious",
            "M6,6h2v12H6zM9.5,12l8.5,6V6z"
        )
    }

    val Sort: ImageVector by lazy {
        icon(
            "Sort",
            "M3,18h6v-2H3v2zM3,6v2h18V6H3zM3,13h12v-2H3v2z",
            autoMirror = true
        )
    }

    val Speed: ImageVector by lazy {
        icon(
            "Speed",
            "M20.38,8.57l-1.23,1.85a8,8 0 0,1 -0.22,7.58H5.07A8,8 0 0,1 15.58,6.85l1.85,-1.23A10,10 0 0,0 3.35,19a2,2 0 0,0 1.72,1h13.85a2,2 0 0,0 1.74,-1 10,10 0 0,0 -0.27,-10.44zM10.59,15.41a2,2 0 0,0 2.83,0l5.66,-8.49 -8.49,5.66a2,2 0 0,0 0,2.83z"
        )
    }

    val SwapVert: ImageVector by lazy {
        icon(
            "SwapVert",
            "M16,17.01V10h-2v7.01h-3L15,21l4,-3.99h-3zM9,3L5,6.99h3V14h2V6.99h3L9,3z"
        )
    }

    val Timer: ImageVector by lazy {
        icon(
            "Timer",
            "M15,1H9v2h6V1zM11,14h2V8h-2v6zM19.03,7.39l1.42,-1.42c-0.43,-0.51 -0.9,-0.99 -1.41,-1.41l-1.42,1.42A8.962,8.962 0 0,0 12,4c-4.97,0 -9,4.03 -9,9s4.02,9 9,9 9,-4.03 9,-9c0,-2.12 -0.74,-4.07 -1.97,-5.61zM12,20c-3.87,0 -7,-3.13 -7,-7s3.13,-7 7,-7 7,3.13 7,7 -3.13,7 -7,7z"
        )
    }

    val TouchApp: ImageVector by lazy {
        icon(
            "TouchApp",
            "M9,11.24V7.5C9,6.12 10.12,5 11.5,5S14,6.12 14,7.5v3.74c1.21,-0.81 2,-2.18 2,-3.74C16,5.01 13.99,3 11.5,3S7,5.01 7,7.5c0,1.56 0.79,2.93 2,3.74zM18.84,15.87l-4.54,-2.26c-0.17,-0.07 -0.35,-0.11 -0.54,-0.11H13v-6c0,-0.83 -0.67,-1.5 -1.5,-1.5S10,6.67 10,7.5v10.74l-3.43,-0.72c-0.08,-0.01 -0.15,-0.03 -0.24,-0.03 -0.31,0 -0.59,0.13 -0.79,0.33l-0.79,0.8 4.94,4.94c0.27,0.27 0.65,0.44 1.06,0.44h6.79c0.75,0 1.33,-0.55 1.44,-1.28l0.75,-5.27c0.01,-0.07 0.02,-0.14 0.02,-0.2 0,-0.62 -0.38,-1.16 -0.91,-1.38z"
        )
    }

    val TrendingUp: ImageVector by lazy {
        icon(
            "TrendingUp",
            "M16,6l2.29,2.29 -4.88,4.88 -4,-4L2,16.59 3.41,18l6,-6 4,4 6.3,-6.29L22,12V6z"
        )
    }

    val Waves: ImageVector by lazy {
        icon(
            "Waves",
            "M17,16.99c-1.35,0 -2.2,-0.42 -2.95,-0.81 -0.65,-0.33 -1.18,-0.6 -2.05,-0.6s-1.4,0.27 -2.05,0.6C9.2,16.57 8.35,17 7,17s-2.2,-0.43 -2.95,-0.81c-0.65,-0.33 -1.18,-0.6 -2.05,-0.6v-2c1.35,0 2.2,0.42 2.95,0.81 0.65,0.33 1.18,0.6 2.05,0.6s1.4,-0.27 2.05,-0.6C9.8,14.01 10.65,13.59 12,13.59s2.2,0.42 2.95,0.81c0.65,0.33 1.18,0.6 2.05,0.6s1.4,-0.27 2.05,-0.6c0.75,-0.39 1.6,-0.81 2.95,-0.81v2c-0.87,0 -1.4,0.27 -2.05,0.6 -0.75,0.38 -1.6,0.8 -2.95,0.8zM17,11.49c-1.35,0 -2.2,-0.42 -2.95,-0.81 -0.65,-0.33 -1.18,-0.6 -2.05,-0.6s-1.4,0.27 -2.05,0.6C9.2,11.07 8.35,11.5 7,11.5s-2.2,-0.43 -2.95,-0.81c-0.65,-0.33 -1.18,-0.6 -2.05,-0.6v-2c1.35,0 2.2,0.42 2.95,0.81 0.65,0.33 1.18,0.6 2.05,0.6s1.4,-0.27 2.05,-0.6C9.8,8.51 10.65,8.09 12,8.09s2.2,0.42 2.95,0.81c0.65,0.33 1.18,0.6 2.05,0.6s1.4,-0.27 2.05,-0.6c0.75,-0.39 1.6,-0.81 2.95,-0.81v2c-0.87,0 -1.4,0.27 -2.05,0.6 -0.75,0.38 -1.6,0.8 -2.95,0.8zM19.95,5.99c-0.75,0.38 -1.6,0.8 -2.95,0.8 -1.35,0 -2.2,-0.42 -2.95,-0.81 -0.65,-0.33 -1.18,-0.6 -2.05,-0.6s-1.4,0.27 -2.05,0.6C9.2,6.37 8.35,6.8 7,6.8s-2.2,-0.43 -2.95,-0.81C3.4,5.66 2.87,5.39 2,5.39v-2c1.35,0 2.2,0.42 2.95,0.81 0.65,0.33 1.18,0.6 2.05,0.6s1.4,-0.27 2.05,-0.6C9.8,3.81 10.65,3.39 12,3.39s2.2,0.42 2.95,0.81c0.65,0.33 1.18,0.6 2.05,0.6s1.4,-0.27 2.05,-0.6c0.75,-0.39 1.6,-0.81 2.95,-0.81v2c-0.87,0 -1.4,0.27 -2.05,0.6zM17,20.5c-1.35,0 -2.2,-0.42 -2.95,-0.81 -0.65,-0.33 -1.18,-0.6 -2.05,-0.6s-1.4,0.27 -2.05,0.6C9.2,20.08 8.35,20.5 7,20.5s-2.2,-0.42 -2.95,-0.81c-0.65,-0.33 -1.18,-0.6 -2.05,-0.6v-2c1.35,0 2.2,0.42 2.95,0.81 0.65,0.33 1.18,0.6 2.05,0.6s1.4,-0.27 2.05,-0.6C9.8,17.52 10.65,17.1 12,17.1s2.2,0.42 2.95,0.81c0.65,0.33 1.18,0.6 2.05,0.6s1.4,-0.27 2.05,-0.6c0.75,-0.39 1.6,-0.81 2.95,-0.81v2c-0.87,0 -1.4,0.27 -2.05,0.6 -0.75,0.39 -1.6,0.8 -2.95,0.8z"
        )
    }

    val Widgets: ImageVector by lazy {
        icon(
            "Widgets",
            "M13,13v8h8v-8h-8zM3,21h8v-8H3v8zM3,3v8h8V3H3zM16.66,1.69L11,7.34 16.66,13l5.66,-5.66 -5.66,-5.65z"
        )
    }
}

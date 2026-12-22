# ProGuard / R8 rules for AuPlayer release builds

-keepattributes SourceFile,LineNumberTable
-keepattributes Signature,InnerClasses,EnclosingMethod

# Keep Jetpack Glance ActionCallback implementations instantiated via reflection
-keep class * implements androidx.glance.appwidget.action.ActionCallback {
    public <init>();
}
-keep class com.example.widget.** { *; }

# Keep Media3 session service and custom audio processor
-keep class com.example.data.playback.PlaybackService { *; }
-keep class com.example.data.playback.StereoBalanceAudioProcessor { *; }

# Keep Room database & entities
-keep class * extends androidx.room.RoomDatabase { *; }
-keep class com.example.data.local.** { *; }

# Keep Android FileProvider
-keep class androidx.core.content.FileProvider { *; }

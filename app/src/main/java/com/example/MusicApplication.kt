package com.example

import android.app.Application
import com.example.data.audio.HeadsetBatteryMonitor

class MusicApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        HeadsetBatteryMonitor.ensureStarted(this)
    }
}

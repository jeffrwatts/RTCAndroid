package com.jeffrwatts.rtcandroid

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate

class RTCApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AuthStateManager.initialize(applicationContext)

        // Hack because current icons are black.
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
    }
}
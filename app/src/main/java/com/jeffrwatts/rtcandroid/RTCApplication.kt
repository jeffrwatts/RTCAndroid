package com.jeffrwatts.rtcandroid

import android.app.Application

class RTCApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AuthStateManager.initialize(applicationContext)
    }
}
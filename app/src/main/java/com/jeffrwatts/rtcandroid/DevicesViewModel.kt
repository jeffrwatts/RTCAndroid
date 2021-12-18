package com.jeffrwatts.rtcandroid

import androidx.lifecycle.ViewModel

import net.openid.appauth.AuthState

class DevicesViewModel (private val authState: AuthState): ViewModel() {
    fun getDevices (projectId: String) {
    }
}
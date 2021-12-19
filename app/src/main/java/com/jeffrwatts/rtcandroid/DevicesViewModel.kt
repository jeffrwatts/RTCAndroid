package com.jeffrwatts.rtcandroid

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.engine.cio.*
import io.ktor.client.request.*
import io.ktor.client.response.*
import io.ktor.http.*
import kotlinx.coroutines.launch

import net.openid.appauth.AuthState

class DevicesViewModel (private val authState: AuthState): ViewModel() {
    fun getDevices (endpoint: String, projectId: String) {
    }
}
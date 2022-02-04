package com.jeffrwatts.rtcandroid

import android.content.Context
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.Gson
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.engine.cio.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import net.openid.appauth.AuthState
import net.openid.appauth.AuthorizationException
import net.openid.appauth.AuthorizationService

class NestDeviceViewModel : ViewModel() {
    private var devices = MutableLiveData<List<NestDevice>>()

    fun getDevices(context: Context, forceRefresh: Boolean): LiveData<List<NestDevice>> {
        if (devices.value.isNullOrEmpty() || forceRefresh) {
            val authservice = AuthorizationService(context)
            AuthStateManager.getCurrent().performActionWithFreshTokens(authservice, object: AuthState.AuthStateAction{
                override fun execute(accessToken: String?, idToken: String?, ex: AuthorizationException?) {
                    if (!accessToken.isNullOrEmpty()) {
                        loadDevices(accessToken)
                    }
                }
            })
        }
        return devices
    }

    private fun loadDevices(accessToken: String) {
        viewModelScope.launch {
            val client = HttpClient(CIO)
            val uri = String.format("%s/enterprises/%s/devices", Constants.sdm_endpoint, Constants.sdm_projectid)
            val statement = client.request<HttpStatement>(uri) {
                // Configure request parameters exposed by HttpRequestBuilder
                method = HttpMethod.Get
                headers {
                    append(HttpHeaders.Authorization, "Bearer $accessToken")
                }
            }

            statement.execute { response ->
                val devicesResponse = response.receive<String>()
                val parsedDeviceResponse = Gson().fromJson<NestDevices>(devicesResponse, NestDevices::class.java)
                devices.postValue(parsedDeviceResponse.devices)
            }
        }
    }
}
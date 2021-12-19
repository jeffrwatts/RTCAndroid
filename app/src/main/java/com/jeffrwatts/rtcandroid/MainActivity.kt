package com.jeffrwatts.rtcandroid

import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.Toast
import androidx.core.content.edit
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.engine.cio.*
import io.ktor.client.request.*
import io.ktor.client.response.*
import io.ktor.http.*
import io.ktor.util.*
import kotlinx.coroutines.*
import net.openid.appauth.*
import org.json.JSONException
import org.json.JSONObject
import java.lang.Exception
import kotlin.coroutines.CoroutineContext
import kotlin.reflect.jvm.internal.impl.serialization.deserialization.descriptors.DeserializedMemberDescriptor

@KtorExperimentalAPI
class MainActivity : AppCompatActivity() {
    // If receiving an empty device list, go to https://nestservices.google.com/partnerconnections and enable the devices.
    companion object {
        private val TAG =MainActivity::javaClass.name
        private const val AUTH_REQUEST_CODE = 1

        private const val client_id = "621112447096-dsnss8dhnt6jiq759u4dfs6db6s4i05k.apps.googleusercontent.com"
        private const val redirect_uri = "com.googleusercontent.apps.621112447096-dsnss8dhnt6jiq759u4dfs6db6s4i05k:/oauth2redirect"
        private const val authorization_scope = "openid email profile https://www.googleapis.com/auth/sdm.service"
        private const val discovery_uri = "https://accounts.google.com/"

        private const val sdm_endpoint = "https://smartdevicemanagement.googleapis.com/v1"
        private const val sdm_projectid = "802051ff-ce2c-4cd6-a9d8-d20e97f87f93"

        private const val STORE_NAME = "AuthState"
        private const val KEY_STATE = "state"
    }

    private lateinit var buttonGetDevices: Button
    private lateinit var buttonAuthenticate: Button
    private var authServiceConfig: AuthorizationServiceConfiguration? = null
    private lateinit var authService: AuthorizationService
    private var authState: AuthState = AuthState()

    private lateinit var sharedPrefs: SharedPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        testParsing()

        sharedPrefs = getSharedPreferences(STORE_NAME, MODE_PRIVATE)
        authState = readState()

        authService = AuthorizationService(this)

        AuthorizationServiceConfiguration.fetchFromIssuer(
            Uri.parse(discovery_uri),
            AuthorizationServiceConfiguration.RetrieveConfigurationCallback() { serviceConfiguration, ex ->
                if (ex != null) {
                    Log.e(TAG, "failed to fetch configuration")
                    return@RetrieveConfigurationCallback
                }
                authServiceConfig = serviceConfiguration
                buttonAuthenticate.isEnabled = true
                buttonGetDevices.isEnabled = authState.isAuthorized
            })

        buttonAuthenticate = findViewById<Button>(R.id.buttonAuthenticate)
        buttonAuthenticate.isEnabled = false
        buttonAuthenticate.setOnClickListener {
            doAuthorization()
        }

        buttonGetDevices = findViewById<Button>(R.id.buttonGetDevices)
        buttonGetDevices.isEnabled = false
        buttonGetDevices.setOnClickListener {
            getDevices()
        }
    }

    private fun doAuthorization() {
        authServiceConfig?.let {
            val authRequest = AuthorizationRequest.Builder(it, client_id, ResponseTypeValues.CODE, Uri.parse(redirect_uri))
                .setScope(authorization_scope)
                .build()
            val authIntent = authService.getAuthorizationRequestIntent(authRequest)

            startActivityForResult(authIntent, AUTH_REQUEST_CODE)
        }
    }

    private fun getDevices() {
        authState.performActionWithFreshTokens(authService, object: AuthState.AuthStateAction {
            override fun execute(
                accessToken: String?,
                idToken: String?,
                ex: AuthorizationException?
            ) {
                accessToken?.let {
                    doGetDevices(it)
                }
            }
        })
    }

    private fun doGetDevices(accessToken: String) = CoroutineScope(Dispatchers.IO).launch {
        val client = HttpClient(CIO)
        val uri = String.format("%s/enterprises/%s/devices", sdm_endpoint, sdm_projectid)
        val response: HttpResponse = client.request (uri){
            // Configure request parameters exposed by HttpRequestBuilder
            method = HttpMethod.Get
            headers {
                append(HttpHeaders.Authorization, "Bearer $accessToken")
            }
        }
        if (response.status == HttpStatusCode.OK) {
            val devicesResponse = response.receive<String>()
            val devices = Gson().fromJson<Devices>(devicesResponse, Devices::class.java)
            Log.d(TAG, "Response OK.")
        } else {
            Log.d(TAG, "Response Failed.")
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == AUTH_REQUEST_CODE) {
            val auth_response = AuthorizationResponse.fromIntent(data!!)
            val ex = AuthorizationException.fromIntent(data)
            authState.update(auth_response, ex)
            writeState(authState)

            auth_response?.let {
                authService.performTokenRequest(it.createTokenExchangeRequest(), object : AuthorizationService.TokenResponseCallback {
                    override fun onTokenRequestCompleted(
                        token_response: TokenResponse?,
                        ex: AuthorizationException?
                    ) {
                        authState.update(token_response, ex)
                        writeState(authState)
                        token_response?.let {
                            buttonGetDevices.isEnabled = true
                        }

                        ex?.let {
                            Toast.makeText(this@MainActivity, "Token Request Failed {${it.errorDescription}}", Toast.LENGTH_LONG).show()
                        }
                    }
                })
            }
            ex?.let {
                Toast.makeText(this@MainActivity, "Auth Request Failed {${it.errorDescription}}", Toast.LENGTH_LONG).show()
            }
        } else {
            Toast.makeText(this@MainActivity, "onActivityResult failed {${resultCode}}", Toast.LENGTH_LONG).show()
        }
    }

    private fun readState(): AuthState {
        val currentState = sharedPrefs.getString(KEY_STATE, null)
        currentState?.let {
            return try {
                AuthState.jsonDeserialize(it)
            } catch (e: JSONException) {
                AuthState()
            }
        }
        return AuthState()
    }

    private fun writeState(authState: AuthState?) {
        sharedPrefs.edit {
            if (authState != null)
                putString(KEY_STATE, authState.jsonSerializeString())
            else {
                remove(KEY_STATE)
            }
        }
    }

    private fun writeGetDevicesResponse(response: String) {
        getSharedPreferences("getDevicesResponse", MODE_PRIVATE).edit {
            putString("getDevicesResponse", response)
        }
    }

    private fun readGetDevicesResponse(): String? {
        return getSharedPreferences("getDevicesResponse", MODE_PRIVATE).getString("getDevicesResponse", "")
    }

    private fun testParsing () {
        val devicesResponse = readGetDevicesResponse()
        devicesResponse?.let {
            try {
                val devices = Gson().fromJson<Devices>(devicesResponse, Devices::class.java)
                val device = devices.devices[0]
                val deviceName = device.name
                val deviceType = device.assignee
            } catch (e: Exception) {
                Log.e(TAG, "Parsing Failed", e)
            }
        }
    }
}
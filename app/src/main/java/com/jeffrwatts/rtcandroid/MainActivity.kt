package com.jeffrwatts.rtcandroid

import android.content.Intent
import android.net.Uri
import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.Toast
import com.google.gson.Gson
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.engine.cio.*
import io.ktor.client.request.*
import io.ktor.client.response.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.util.*
import kotlinx.coroutines.*
import net.openid.appauth.*

@ExperimentalCoroutinesApi
@KtorExperimentalAPI
class MainActivity : AppCompatActivity() {
    // If receiving an empty device list, go to https://nestservices.google.com/partnerconnections and enable the devices.

    companion object {
        private val TAG = "MainActivity"
        private const val AUTH_REQUEST_CODE = 1
    }

    private lateinit var buttonGetDevices: Button
    private lateinit var buttonAuthenticate: Button
    private lateinit var authService: AuthorizationService
    private var authServiceConfig: AuthorizationServiceConfiguration? = null
    private var devices: List<Device> = emptyList()
    private var useFirebase = false


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        authService = AuthorizationService(this)

        AuthorizationServiceConfiguration.fetchFromIssuer(
            Uri.parse(Constants.discovery_uri),
            AuthorizationServiceConfiguration.RetrieveConfigurationCallback() { serviceConfiguration, ex ->
                if (ex != null) {
                    Log.e(TAG, "failed to fetch configuration")
                    return@RetrieveConfigurationCallback
                }
                authServiceConfig = serviceConfiguration
                buttonAuthenticate.isEnabled = true
                buttonGetDevices.isEnabled = AuthStateManager.getCurrent().isAuthorized
            })

        val buttonServeCamera = findViewById<Button>(R.id.buttonServeCamera)
        buttonServeCamera.setOnClickListener {
            val intent = Intent(this, ServeCameraActivity::class.java)
            intent.putExtra(Constants.extra_use_firebase, useFirebase)
            startActivity(intent)
        }

        val buttonViewCamera = findViewById<Button>(R.id.buttonViewCamera)
        buttonViewCamera.setOnClickListener {
            val intent = Intent(this, ViewCameraActivity::class.java)
            intent.putExtra(Constants.extra_use_firebase, useFirebase)
            startActivity(intent)
        }

        val buttonSignaling = findViewById<Button>(R.id.buttonSignalingClient)
        buttonSignaling.text = if (useFirebase) "Signaling: Firebase" else "Signaling: WebSocket"
        buttonSignaling.setOnClickListener {
            useFirebase = !useFirebase
            buttonSignaling.text = if (useFirebase) "Signaling: Firebase" else "Signaling: WebSocket"
        }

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

        updateDevices()
    }

    private fun doAuthorization() {
        authServiceConfig?.let {
            val authRequest = AuthorizationRequest.Builder(it, Constants.client_id, ResponseTypeValues.CODE, Uri.parse(Constants.redirect_uri))
                .setScope(Constants.authorization_scope)
                .build()
            val authIntent = authService.getAuthorizationRequestIntent(authRequest)

            startActivityForResult(authIntent, AUTH_REQUEST_CODE)
        }
    }

    private fun getDevices() {
        AuthStateManager.getCurrent().performActionWithFreshTokens(authService, object: AuthState.AuthStateAction {
            override fun execute(accessToken: String?, idToken: String?, ex: AuthorizationException?) {
                accessToken?.let {
                    CoroutineScope(Dispatchers.IO).launch {
                        val client = HttpClient(CIO)
                        val uri = String.format("%s/enterprises/%s/devices", Constants.sdm_endpoint, Constants.sdm_projectid)
                        val statement = client.request<HttpStatement>(uri){
                            // Configure request parameters exposed by HttpRequestBuilder
                            method = HttpMethod.Get
                            headers {
                                append(HttpHeaders.Authorization, "Bearer $accessToken")
                            }
                        }

                        statement.execute { response->
                            if (response.status == HttpStatusCode.OK) {
                                val devicesResponse = response.receive<String>()
                                val parsedDeviceResponse = Gson().fromJson<Devices>(devicesResponse, Devices::class.java)
                                devices = parsedDeviceResponse.devices
                                runOnUiThread {
                                    if (devices.isNullOrEmpty()) {
                                        Toast.makeText(this@MainActivity, "No Devices Found", Toast.LENGTH_LONG).show()
                                    }
                                    updateDevices()
                                }
                            } else {
                                runOnUiThread {
                                    Toast.makeText(this@MainActivity, "get devices returned ${response.status}", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    }
                }
            }
        })
    }

    private fun updateDevices() {
        val buttonDevice0 = findViewById<Button>(R.id.buttonDevice0)
        val buttonDevice1 = findViewById<Button>(R.id.buttonDevice1)
        val buttonDevice2 = findViewById<Button>(R.id.buttonDevice2)
        val buttonDevice3 = findViewById<Button>(R.id.buttonDevice3)

        if (!devices.isNullOrEmpty()) {
            buttonDevice0.visibility = View.VISIBLE
            buttonDevice0.text = devices[0].traits.deviceInfoTrait.customName
            buttonDevice0.setOnClickListener {
                val intent = Intent(this, ViewCameraActivity::class.java)
                intent.putExtra(Constants.extra_device_name, devices[0].name)
                startActivity(intent)
            }

            buttonDevice1.visibility = View.VISIBLE
            buttonDevice1.text = devices[1].traits.deviceInfoTrait.customName
            buttonDevice1.setOnClickListener {
                val intent = Intent(this, ViewCameraActivity::class.java)
                intent.putExtra(Constants.extra_device_name, devices[1].name)
                startActivity(intent)
            }

            buttonDevice2.visibility = View.VISIBLE
            buttonDevice2.text = devices[2].traits.deviceInfoTrait.customName
            buttonDevice2.setOnClickListener {
                val intent = Intent(this, ViewCameraActivity::class.java)
                intent.putExtra(Constants.extra_device_name, devices[2].name)
                startActivity(intent)
            }

            buttonDevice3.visibility = View.VISIBLE
            buttonDevice3.text = devices[3].traits.deviceInfoTrait.customName
            buttonDevice3.setOnClickListener {
                val intent = Intent(this, ViewCameraActivity::class.java)
                intent.putExtra(Constants.extra_device_name, devices[3].name)
                startActivity(intent)
            }
        } else {
            buttonDevice0.visibility = View.GONE
            buttonDevice1.visibility = View.GONE
            buttonDevice2.visibility = View.GONE
            buttonDevice3.visibility = View.GONE
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == AUTH_REQUEST_CODE) {
            val auth_response = AuthorizationResponse.fromIntent(data!!)
            val ex = AuthorizationException.fromIntent(data)
            AuthStateManager.updateAfterAuthorization(auth_response, ex)

            auth_response?.let {
                authService.performTokenRequest(it.createTokenExchangeRequest(), object : AuthorizationService.TokenResponseCallback {
                    override fun onTokenRequestCompleted(
                        token_response: TokenResponse?,
                        ex: AuthorizationException?
                    ) {
                        AuthStateManager.updateAfterTokenResponse(token_response, ex)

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
}
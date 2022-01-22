package com.jeffrwatts.rtcandroid

import android.content.Intent
import android.net.Uri
import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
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
import androidx.recyclerview.widget.DividerItemDecoration




@ExperimentalCoroutinesApi
class MainActivity : AppCompatActivity() {
    // If receiving an empty device list, go to https://nestservices.google.com/partnerconnections and enable the devices.

    companion object {
        private val TAG = "MainActivity"
        private const val AUTH_REQUEST_CODE = 1
    }

    private lateinit var nestDeviceAdapter: NestDeviceAdapter
    private lateinit var buttonRefreshDevices: Button
    private lateinit var buttonAuthenticate: Button
    private lateinit var nestDevicesView: RecyclerView
    private lateinit var authService: AuthorizationService
    private var authServiceConfig: AuthorizationServiceConfiguration? = null
    private var useUnifiedPlan = false

    private val nestDeviceViewModel by lazy { ViewModelProvider(this).get(NestDeviceViewModel::class.java) }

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
                buttonRefreshDevices.isEnabled = AuthStateManager.getCurrent().isAuthorized
            })

        val buttonServeCamera = findViewById<Button>(R.id.buttonServeCamera)
        buttonServeCamera.setOnClickListener {
            val intent = Intent(this, ServeCameraActivity::class.java)
            intent.putExtra(Constants.extra_use_unified_plan, useUnifiedPlan)
            startActivity(intent)
        }

        val buttonViewCamera = findViewById<Button>(R.id.buttonViewCamera)
        buttonViewCamera.setOnClickListener {
            val intent = Intent(this, ViewCameraActivity::class.java)
            intent.putExtra(Constants.extra_use_unified_plan, useUnifiedPlan)
            intent.putExtra(Constants.extra_device_friendly_name, "Remote Android Camera")
            startActivity(intent)
        }

        val buttonSdpPlan = findViewById<Button>(R.id.buttonSdpPlan)
        buttonSdpPlan.text = if (useUnifiedPlan) "SDP: Unified" else "SDP: PlanB"
        buttonSdpPlan.setOnClickListener {
            useUnifiedPlan = !useUnifiedPlan
            buttonSdpPlan.text = if (useUnifiedPlan) "SDP: Unified" else "SDP: PlanB"
        }

        val buttonLoopBackTest = findViewById<Button>(R.id.buttonLoopBackTest)
        buttonLoopBackTest.setOnClickListener {
            val intent = Intent(this, RTCLoopbackActivity::class.java)
            startActivity(intent)
        }

        buttonAuthenticate = findViewById<Button>(R.id.buttonAuthenticate)
        buttonAuthenticate.isEnabled = false
        buttonAuthenticate.setOnClickListener {
            doAuthorization()
        }

        buttonRefreshDevices = findViewById<Button>(R.id.buttonRefreshDevices)
        buttonRefreshDevices.isEnabled = false
        buttonRefreshDevices.setOnClickListener {
            refreshDeviceList(forceRefresh = true)
        }

        nestDevicesView = findViewById(R.id.recyclerViewNestDevices)
        nestDeviceAdapter = NestDeviceAdapter { device ->
            val intent = Intent(this, ViewCameraActivity::class.java)
            intent.putExtra(Constants.extra_use_unified_plan, useUnifiedPlan)
            intent.putExtra(Constants.extra_device_name, device.name)
            intent.putExtra(Constants.extra_device_friendly_name, device.traits.deviceInfoTrait.customName)
            startActivity(intent)
        }

        val layoutManager = LinearLayoutManager(this)
        nestDevicesView.setLayoutManager(layoutManager);
        val dividerItemDecoration = DividerItemDecoration(nestDevicesView.context, layoutManager.orientation)
        nestDevicesView.addItemDecoration(dividerItemDecoration)
        nestDevicesView.adapter = nestDeviceAdapter
        refreshDeviceList(forceRefresh = false)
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

    private fun refreshDeviceList (forceRefresh: Boolean) {
        nestDeviceViewModel.getDevices(this, forceRefresh = forceRefresh).observe(this, { devices ->
            val itemsBefore = nestDeviceAdapter.itemCount
            nestDeviceAdapter.submitList(devices)
            val itemsAfter = nestDeviceAdapter.itemCount
            Log.d(TAG, "Items Before: ${itemsBefore}, Items After: ${itemsAfter}")
        })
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
                            buttonRefreshDevices.isEnabled = true
                            refreshDeviceList(forceRefresh = false)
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
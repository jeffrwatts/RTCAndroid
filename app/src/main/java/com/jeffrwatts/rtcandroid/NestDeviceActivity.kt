package com.jeffrwatts.rtcandroid

import android.content.Intent
import android.net.Uri
import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.Toast
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.DividerItemDecoration
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.ExperimentalCoroutinesApi
import net.openid.appauth.*

@ExperimentalCoroutinesApi
class NestDeviceActivity : AppCompatActivity() {
    companion object {
        private val TAG = "NestDeviceActivity"
        private val AUTH_REQUEST_CODE = 1
    }

    private lateinit var nestDeviceAdapter: NestDeviceAdapter
    private val nestDeviceViewModel by lazy { ViewModelProvider(this).get(NestDeviceViewModel::class.java) }

    private val buttonRefreshDevices: Button by lazy { findViewById(R.id.buttonRefreshDevices) }
    private val buttonAuthenticate: Button by lazy { findViewById(R.id.buttonAuthenticate) }
    private val nestDevicesView: RecyclerView by lazy { findViewById(R.id.recyclerViewNestDevices) }

    private lateinit var authService: AuthorizationService
    private var authServiceConfig: AuthorizationServiceConfiguration? = null


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_nest_device)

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

        buttonAuthenticate.isEnabled = false
        buttonAuthenticate.setOnClickListener {
            doAuthorization()
        }

        buttonRefreshDevices.isEnabled = false
        buttonRefreshDevices.setOnClickListener {
            refreshDeviceList(forceRefresh = true)
        }

        nestDeviceAdapter = NestDeviceAdapter { device ->
            val intent = Intent(this, ViewCameraActivity::class.java)
            intent.putExtra(Constants.extra_device_name, device.name)
            intent.putExtra(Constants.extra_device_friendly_name, device.traits.deviceInfoTrait.customName)

            if (device.type.contentEquals(NestDeviceAdapter.NestDeviceViewHolder.typeDOORBELL)) {
                // Flip height and width on doorbell.
                intent.putExtra(Constants.extra_device_video_width, device.traits.cameraLiveStreamTrait.maxVideoResolution.height)
                intent.putExtra(Constants.extra_device_video_height, device.traits.cameraLiveStreamTrait.maxVideoResolution.width)
            } else {
                intent.putExtra(Constants.extra_device_video_width, device.traits.cameraLiveStreamTrait.maxVideoResolution.width)
                intent.putExtra(Constants.extra_device_video_height, device.traits.cameraLiveStreamTrait.maxVideoResolution.height)
            }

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
                            Toast.makeText(this@NestDeviceActivity, "Token Request Failed {${it.errorDescription}}", Toast.LENGTH_LONG).show()
                        }
                    }
                })
            }
            ex?.let {
                Toast.makeText(this, "Auth Request Failed {${it.errorDescription}}", Toast.LENGTH_LONG).show()
            }
        } else {
            Toast.makeText(this, "onActivityResult failed {${resultCode}}", Toast.LENGTH_LONG).show()
        }
    }
}
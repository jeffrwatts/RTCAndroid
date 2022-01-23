package com.jeffrwatts.rtcandroid

import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.features.*
import io.ktor.client.request.*
import io.ktor.client.request.request
import io.ktor.client.response.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.util.*
import kotlinx.android.synthetic.main.activity_view_camera.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import net.openid.appauth.AuthState
import net.openid.appauth.AuthorizationException
import net.openid.appauth.AuthorizationService
import org.json.JSONObject
import org.webrtc.*
import java.lang.Exception

@ExperimentalCoroutinesApi
class ViewCameraActivity : AppCompatActivity() {
    companion object {
        const val TAG = "ViewCameraActivity"
    }

    private var device_name: String? = null

    private val buttonCreateOffer: Button by lazy { findViewById(R.id.buttonCreateOffer) }
    private val buttonSendOffer: Button by lazy { findViewById(R.id.buttonSendOffer) }
    private val surfaceViewRenderer: SurfaceViewRenderer by lazy { findViewById(R.id.surfaceView) }

    private lateinit var rtcClient: RTCClient
    private lateinit var signalingChannel: SignalingChannel
    private var offer: SessionDescription? = null

    private fun isNestDevice(): Boolean {return !device_name.isNullOrBlank()}

    private lateinit var authService: AuthorizationService

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_view_camera)

        // Get Configuration
        device_name = intent.getStringExtra(Constants.extra_device_name)
        val textViewDeviceFriendlyName = findViewById<TextView>(R.id.textViewDeviceName)
        val deviceFriendlyName = intent.getStringExtra(Constants.extra_device_friendly_name)
        textViewDeviceFriendlyName.text = "Device Name: $deviceFriendlyName"

        buttonCreateOffer.isEnabled = false
        buttonCreateOffer.setOnClickListener {
            rtcClient.createOffer(object : AppSdpObserver() {
                override fun onCreateSuccess(p0: SessionDescription?) {
                    super.onCreateSuccess(p0)
                    offer = p0
                    runOnUiThread { buttonSendOffer.isEnabled = true }
                }
            })
        }

        buttonSendOffer.isEnabled = false
        buttonSendOffer.setOnClickListener {
            offer?.let {
                if (!isNestDevice()) {
                    signalingChannel.sendSessionDescription(it)
                } else {
                    sendOffer(it.description)
                }
            }
        }

        val buttonClose = findViewById<Button>(R.id.buttonClose)
        buttonClose.setOnClickListener {
            rtcClient.close()
            finish()
        }

        // Instantiate auth service in case this is a Nest Camera.
        authService = AuthorizationService(this)

        // Create RTC Peer Connection.
        val useUnifiedPlan = intent.getBooleanExtra(Constants.extra_use_unified_plan, false)
        val sdpSemantics = if (useUnifiedPlan) PeerConnection.SdpSemantics.UNIFIED_PLAN else PeerConnection.SdpSemantics.PLAN_B
        createRTCPeerConnection(sdpSemantics)

        // Instantiate the signaling channel.
        createSignalingChannel()
    }

    private fun createRTCPeerConnection(sdpSemantics: PeerConnection.SdpSemantics) {
        rtcClient = RTCClient(applicationContext, sdpSemantics)
        rtcClient.createPeerConnection(peerConnectionObserver)
        rtcClient.initSurfaceView(surfaceViewRenderer)
    }

    private fun createSignalingChannel() {
        signalingChannel = SignalingChannel()
        signalingChannel.onConnectionEstablished = { runOnUiThread { buttonCreateOffer.isEnabled = true } }
        signalingChannel.onError = { e-> runOnUiThread { Toast.makeText(this, e.localizedMessage, Toast.LENGTH_LONG).show() } }
        signalingChannel.onIceCandidateReceived = { iceCandidate -> rtcClient.addIceCandidate(iceCandidate) }

        signalingChannel.onAnswerReceived = { sessionDescription -> rtcClient.onRemoteSessionReceived(sessionDescription) }

        signalingChannel.connect()
    }

    private fun buildGenerateWbRtcCommand (sdpOffer: String): String {
        val jsonCommand = JSONObject("{ \"command\" : \"sdm.devices.commands.CameraLiveStream.GenerateWebRtcStream\"}")
        val jsonSdpOffer = JSONObject()
        jsonSdpOffer.put("sdpOffer", sdpOffer)
        jsonCommand.put("params", jsonSdpOffer)
        val json = jsonCommand.toString()
        return json
    }

    private fun sendOffer(sdpOffer: String) {
        AuthStateManager.getCurrent().performActionWithFreshTokens(authService, object: AuthState.AuthStateAction{
            override fun execute(accessToken: String?, idToken: String?, ex: AuthorizationException?) {
                accessToken?.let {
                    CoroutineScope(Dispatchers.IO).launch {
                        val client = HttpClient(CIO)
                        val uri = String.format("%s/%s/:executeCommand", Constants.sdm_endpoint, device_name)
                        val statement = client.request<HttpStatement> (uri){
                            // Configure request parameters exposed by HttpRequestBuilder
                            method = HttpMethod.Post
                            headers {
                                append(HttpHeaders.Authorization, "Bearer $accessToken")
                            }

                            val command = buildGenerateWbRtcCommand(sdpOffer)
                            body = command
                        }

                        try {
                            statement.execute { response ->
                                runOnUiThread {
                                    Toast.makeText(this@ViewCameraActivity, "Got Answer!!!", Toast.LENGTH_LONG).show()
                                }
                                Log.d(TAG, "GenerateWbRtcCommand::Success")
                            }

                        } catch (e: Exception) {
                            runOnUiThread {
                                Toast.makeText(this@ViewCameraActivity, "Failed!", Toast.LENGTH_LONG).show()
                            }
                            Log.e(TAG, "GenerateWebRtcCommand::Failed", e)
                        }
                    }
                }
            }
        })
    }

    private val peerConnectionObserver = object: AppPeerConnectionObserver() {
        override fun onSignalingChange(p0: PeerConnection.SignalingState?) {
            runOnUiThread { findViewById<TextView>(R.id.textViewSignalingState).text = "Signaling State: ${RTCUtils.SignalingStateToString(p0)}"; }
        }

        override fun onIceConnectionChange(p0: PeerConnection.IceConnectionState?) {
            runOnUiThread { findViewById<TextView>(R.id.textViewIceConnectionState).text = "Ice Connection State: ${RTCUtils.IceConnectionStateToString(p0)}" }
        }

        override fun onIceGatheringChange(p0: PeerConnection.IceGatheringState?) {
            runOnUiThread { findViewById<TextView>(R.id.textViewIceGatheringState).text = "Ice Gathering State: ${RTCUtils.IceGatheringStateToString(p0)}" }
        }

        override fun onIceCandidate(p0: IceCandidate?) {
            if (!isNestDevice()) { signalingChannel.sendIceCandidate(p0) }
        }

        override fun onAddStream(p0: MediaStream?) {
            p0?.videoTracks?.get(0)?.addSink(surfaceViewRenderer)
        }

        override fun onAddTrack(p0: RtpReceiver?, p1: Array<out MediaStream>?) {
            val videoTrack = p0?.track() as VideoTrack
            videoTrack.addSink(surfaceViewRenderer)
        }
    }
}
package com.jeffrwatts.rtcandroid

import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import com.google.rpc.context.AttributeContext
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
import java.lang.StringBuilder

@ExperimentalCoroutinesApi
class ViewCameraActivity : AppCompatActivity() {
    companion object {
        const val TAG = "ViewCameraActivity"
    }

    private var device_name: String? = null

    private lateinit var buttonCreateOffer: Button
    private lateinit var buttonSendOffer: Button
    private lateinit var surfaceViewRenderer: SurfaceViewRenderer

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

        buttonCreateOffer = findViewById<Button>(R.id.buttonCreateOffer)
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

        buttonSendOffer = findViewById<Button>(R.id.buttonSendOffer)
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

        surfaceViewRenderer = findViewById<SurfaceViewRenderer>(R.id.surfaceView)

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
        signalingChannel = SocketSignalingChannel()
        signalingChannel.connect(object: SignalingChannelListener{
            override fun onConnectionEstablished() {
                // We've established the signaling channel, enable UI.
                runOnUiThread { buttonCreateOffer.isEnabled = true }
            }

            override fun onError(e: Exception) {
                runOnUiThread {
                    Toast.makeText(this@ViewCameraActivity, e.localizedMessage, Toast.LENGTH_LONG).show()
                }
            }

            override fun onOfferReceived(description: SessionDescription) {
                // Should not happen in viewer context.
                Log.d(TAG, "onOfferReceived")
            }

            override fun onAnswerReceived(description: SessionDescription) {
                rtcClient.onRemoteSessionReceived(description)
            }

            override fun onIceCandidateReceived(iceCandidate: IceCandidate) {
                rtcClient.addIceCandidate(iceCandidate)
            }
        })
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

    private fun registerDataChannelObserver() {
        rtcClient.registerDataChannelObserver(object: DataChannel.Observer {
            override fun onBufferedAmountChange(p0: Long) {
                Log.d(TAG, "onBufferedAmountChange ${p0}")
            }

            override fun onStateChange() {
                Log.d(TAG, "onStateChange")
            }

            override fun onMessage(p0: DataChannel.Buffer?) {
                val message = p0?.data.toString()
                Log.d(TAG, "onMessage")
            }
        })
    }

    private val peerConnectionObserver = object: PeerConnection.Observer {
        override fun onSignalingChange(p0: PeerConnection.SignalingState?) {
            runOnUiThread {
                val signalingState: String = when (p0) {
                    PeerConnection.SignalingState.CLOSED -> "Signaling State: CLOSED"
                    PeerConnection.SignalingState.HAVE_LOCAL_OFFER -> "Signaling State: HAVE_LOCAL_OFFER"
                    PeerConnection.SignalingState.HAVE_LOCAL_PRANSWER -> "Signaling State: HAVE_LOCAL_PRANSWER"
                    PeerConnection.SignalingState.HAVE_REMOTE_OFFER -> "Signaling State: HAVE_REMOTE_OFFER"
                    PeerConnection.SignalingState.HAVE_REMOTE_PRANSWER -> "Signaling State: HAVE_REMOTE_PRANSWER"
                    PeerConnection.SignalingState.STABLE -> "Signaling State: STABLE"
                    else -> "Signaling State: UNKNOWN"
                }
                findViewById<TextView>(R.id.textViewSignalingState).text = signalingState;
                Log.d(TAG, "onSignalingChange: $signalingState")
            }
        }

        override fun onIceConnectionChange(p0: PeerConnection.IceConnectionState?) {
            runOnUiThread {
                val iceConnectionState: String = when (p0) {
                    PeerConnection.IceConnectionState.CHECKING -> "Ice Connection State: CHECKING"
                    PeerConnection.IceConnectionState.COMPLETED -> "Ice Connection State: COMPLETED"
                    PeerConnection.IceConnectionState.CLOSED -> "Ice Connection State: CLOSED"
                    PeerConnection.IceConnectionState.CONNECTED -> "Ice Connection State: CONNECTED"
                    PeerConnection.IceConnectionState.DISCONNECTED -> "Ice Connection State: DISCONNECTED"
                    PeerConnection.IceConnectionState.FAILED -> "Ice Connection State: FAILED"
                    PeerConnection.IceConnectionState.NEW -> "Ice Connection State: NEW"
                    else -> "Ice Connection State: UNKNOWN"
                }
                findViewById<TextView>(R.id.textViewIceConnectionState).text = iceConnectionState
                Log.d(TAG, "onIceConnectionChange: $iceConnectionState")
            }
        }

        override fun onIceConnectionReceivingChange(p0: Boolean) {
            Log.d(TAG, "onIceConnectionReceivingChange")
        }

        override fun onIceGatheringChange(p0: PeerConnection.IceGatheringState?) {
            runOnUiThread {
                val iceGatheringState: String = when (p0) {
                    PeerConnection.IceGatheringState.COMPLETE -> "Ice Gathering State: COMPLETE"
                    PeerConnection.IceGatheringState.GATHERING -> "Ice Gathering State: GATHERING"
                    PeerConnection.IceGatheringState.NEW -> "Ice Gathering State: NEW"
                    else -> "Ice Gathering State: UNKNOWN"
                }
                findViewById<TextView>(R.id.textViewIceGatheringState).text = iceGatheringState
                Log.d(TAG, "onIceGatheringChange: $iceGatheringState")
            }
            Log.d(TAG, "onIceGatheringChange")
        }

        override fun onIceCandidate(p0: IceCandidate?) {
            Log.d(TAG, "onIceCandidate")
            if (!isNestDevice()) {
                signalingChannel.sendIceCandidate(p0)
            }
            rtcClient.addIceCandidate(p0)
        }

        override fun onIceCandidatesRemoved(p0: Array<out IceCandidate>?) {
            Log.d(TAG, "onIceCandidatesRemoved")
        }

        override fun onAddStream(p0: MediaStream?) {
            Log.d(TAG, "onAddStream")
            p0?.videoTracks?.get(0)?.addSink(surfaceViewRenderer)
        }

        override fun onRemoveStream(p0: MediaStream?) {
            Log.d(TAG, "onRemoveStream")
        }

        override fun onDataChannel(p0: DataChannel?) {
            Log.d(TAG, "onDataChannel")
        }

        override fun onRenegotiationNeeded() {
            Log.d(TAG, "onRenegotiationNeeded")
        }

        override fun onAddTrack(p0: RtpReceiver?, p1: Array<out MediaStream>?) {
            Log.d(TAG, "onAddTrack")
        }
    }
}
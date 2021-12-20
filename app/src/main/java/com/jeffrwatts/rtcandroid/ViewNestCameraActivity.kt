package com.jeffrwatts.rtcandroid

import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.Toast
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.engine.cio.*
import io.ktor.client.request.*
import io.ktor.client.response.*
import io.ktor.http.*
import io.ktor.util.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.io.readUTF8Line
import kotlinx.coroutines.launch
import net.openid.appauth.AuthState
import net.openid.appauth.AuthorizationException
import net.openid.appauth.AuthorizationService
import org.json.JSONObject
import org.webrtc.*
import java.lang.Exception
import java.lang.StringBuilder

class ViewNestCameraActivity : AppCompatActivity() {
    private val TAG = "ViewCameraActivity"

    companion object {
        const val extra_device_name = "device_name"
    }

    private var device_name: String? = null

    private var sdpOffer: SessionDescription? = null
    private var peerConnection: PeerConnection? = null
    private val rootEglBase: EglBase = EglBase.create()

    private lateinit var buttonCreateOffer: Button
    private lateinit var buttonSendOffer: Button
    private lateinit var surfaceViewRenderer: SurfaceViewRenderer

    private lateinit var authService: AuthorizationService
    private lateinit var authStateManager: AuthStateManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_view_nest_camera)

        device_name = intent.getStringExtra(extra_device_name)
        if (device_name.isNullOrEmpty()) {
            finish()
        }

        authService = AuthorizationService(this)
        authStateManager = AuthStateManager(applicationContext)

        buttonCreateOffer = findViewById<Button>(R.id.buttonCreateOffer)
        buttonCreateOffer.isEnabled = false
        buttonCreateOffer.setOnClickListener {
            createOffer()
        }

        buttonSendOffer = findViewById<Button>(R.id.buttonSendOffer)
        buttonSendOffer.isEnabled = false
        buttonSendOffer.setOnClickListener {
            sdpOffer?.description?.let {
                sendOffer(it)
            }
        }

        surfaceViewRenderer = findViewById<SurfaceViewRenderer>(R.id.surfaceView)
        surfaceViewRenderer.run {
            setMirror(true)
            setEnableHardwareScaler(true)
            init(rootEglBase.eglBaseContext, null)
        }

        val peerConnectionFactory = createPeerConnectionFactory()

        peerConnectionFactory?.let {
            Log.d(TAG, "Created PeerConnectionFactory.")
            createPeerConnection(it)
        }
    }

    private fun createPeerConnectionFactory(): PeerConnectionFactory? {
        return try {
            val options = PeerConnectionFactory.InitializationOptions.builder(applicationContext)
                .setEnableInternalTracer(true)
                .setFieldTrials("WebRTC-H264HighProfile/Enabled/")
                .createInitializationOptions()

            PeerConnectionFactory.initialize(options)

            PeerConnectionFactory.builder()
                .setVideoDecoderFactory(DefaultVideoDecoderFactory(rootEglBase.eglBaseContext))
                .setOptions(PeerConnectionFactory.Options().apply {
                    disableEncryption = true
                    disableNetworkMonitor = true
                })
                .createPeerConnectionFactory()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to create PeerConnectionFactory.", e)
            null
        }
    }

    private fun createPeerConnection (peerConnectionFactory: PeerConnectionFactory) {
        try {
            val iceServers = listOf(
                PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer()
            )

            peerConnection = peerConnectionFactory.createPeerConnection(iceServers, object: PeerConnection.Observer {
                override fun onSignalingChange(p0: PeerConnection.SignalingState?) {
                    Log.d(TAG, "onSignalingChange: ${p0?.name}")
                }

                override fun onIceConnectionChange(p0: PeerConnection.IceConnectionState?) {
                    Log.d(TAG, "onIceConnectionChange: ${p0?.name}")
                }

                override fun onIceConnectionReceivingChange(p0: Boolean) {
                    Log.d(TAG, "onIceConnectionReceivingChange: ${p0}")
                }

                override fun onIceGatheringChange(p0: PeerConnection.IceGatheringState?) {
                    Log.d(TAG, "onIceGatheringChange ${p0?.name}")
                }

                override fun onIceCandidate(p0: IceCandidate?) {
                    Log.d(TAG, "onIceCandidate: ${p0?.serverUrl}")
                    peerConnection?.addIceCandidate(p0)
                }

                override fun onIceCandidatesRemoved(p0: Array<out IceCandidate>?) {
                    Log.d(TAG, "onIceCandidatesRemoved")
                }

                override fun onAddStream(p0: MediaStream?) {
                    Log.d(TAG, "onAddStream")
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
            })
            buttonCreateOffer.isEnabled = true
            buttonSendOffer.isEnabled = true
        } catch (e: Exception) {
            Toast.makeText(this@ViewNestCameraActivity, "Failed createPeerConnection", Toast.LENGTH_LONG).show()
            Log.e(TAG, "Failed createPeerConnection", e)
        }
    }

    private fun createOffer () {
        peerConnection?.let {
            val constraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("maxHeight", "480"))
                mandatory.add(MediaConstraints.KeyValuePair("maxWidth", "640"))
            }

            it.createDataChannel("dataSendChannel", DataChannel.Init())

            it.createOffer(object: SdpObserver{
                override fun onCreateSuccess(p0: SessionDescription?) {
                    Log.d(TAG, "createOffer::onCreateSuccess")
                    sdpOffer = p0
                    it.setLocalDescription(object: SdpObserver{
                        override fun onCreateSuccess(p0: SessionDescription?) {
                            Log.d(TAG, "setLocalDescription::onCreateSuccess")
                        }

                        override fun onSetSuccess() {
                            Log.d(TAG, "setLocalDescription::onSetSuccess")
                        }

                        override fun onCreateFailure(p0: String?) {
                            Log.d(TAG, "setLocalDescription::onCreateFailure: ${p0}")
                            runOnUiThread {
                                Toast.makeText(this@ViewNestCameraActivity, "SetLocalDescription: onCreateFailure.", Toast.LENGTH_LONG).show()
                            }
                        }

                        override fun onSetFailure(p0: String?) {
                            Log.d(TAG, "setLocalDescription::onSetFailure: ${p0}")
                            runOnUiThread {
                                Toast.makeText(this@ViewNestCameraActivity, "SetLocalDescription: onSetFailure ${p0}.", Toast.LENGTH_LONG).show()
                            }
                        }
                    }, p0)
                }

                override fun onSetSuccess() {
                    Log.d(TAG, "createOffer::onSetSuccess")
                }

                override fun onCreateFailure(p0: String?) {
                    Log.d(TAG, "createOffer::onCreateFailure: ${p0}")
                    runOnUiThread {
                        Toast.makeText(this@ViewNestCameraActivity, "CreateOffer: onCreateFailure.", Toast.LENGTH_LONG).show()
                    }
                }

                override fun onSetFailure(p0: String?) {
                    Log.d(TAG, "createOffer::onSetFailure: ${p0}")
                    runOnUiThread {
                        Toast.makeText(this@ViewNestCameraActivity, "CreateOffer: onSetFailure.", Toast.LENGTH_LONG).show()
                    }
                }
            }, constraints)
        }
    }

    private fun buildGenerateWbRtcCommand (sdpOffer: String): String {
        val jsonCommand = JSONObject("{ \"command\" : \"sdm.devices.commands.CameraLiveStream.GenerateWebRtcStream\"}")
        val jsonSdpOffer = JSONObject()
        jsonSdpOffer.put("sdpOffer", sdpOffer)
        jsonCommand.put("params", jsonSdpOffer)
        val json = jsonCommand.toString()
        return json
    }

    @KtorExperimentalAPI
    private fun sendOffer(sdpOffer: String) {
        authStateManager.getCurrent().performActionWithFreshTokens(authService, object: AuthState.AuthStateAction{
            override fun execute(accessToken: String?, idToken: String?, ex: AuthorizationException?) {
                accessToken?.let {
                    CoroutineScope(Dispatchers.IO).launch {
                        val client = HttpClient(CIO)
                        val uri = String.format("%s/%s/:executeCommand", Constants.sdm_endpoint, device_name)
                        val response: HttpResponse = client.request (uri){
                            // Configure request parameters exposed by HttpRequestBuilder
                            method = HttpMethod.Post
                            headers {
                                append(HttpHeaders.Authorization, "Bearer $accessToken")
                            }
                            val command = buildGenerateWbRtcCommand(sdpOffer)
                            body = command
                        }

                        //val responseBody = response.receive<String>()
                        if (response.status == HttpStatusCode.OK) {
                            Log.d(TAG, "GenerateWbRtcCommand::Success")
                        } else {
                            val errorResponse = StringBuilder()
                            var errorResponseLine = response.content.readUTF8Line()
                            while (!errorResponseLine.isNullOrEmpty()) {
                                errorResponse.append(errorResponseLine.toString())
                                errorResponseLine = response.content.readUTF8Line()
                            }
                            val errorString = errorResponse.toString()
                            Log.d(TAG, "GenerateWbRtcCommand: ${errorString}")
                        }
                    }
                }
            }
        })
    }
}
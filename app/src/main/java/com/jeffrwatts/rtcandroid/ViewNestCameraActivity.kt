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

@KtorExperimentalAPI
class ViewNestCameraActivity : AppCompatActivity() {
    private val TAG = "ViewCameraActivity"

    companion object {
        const val extra_device_name = "device_name"
    }

    private lateinit var buttonCreateOffer: Button
    private lateinit var buttonSendOffer: Button
    private lateinit var surfaceViewRenderer: SurfaceViewRenderer

    private val rootEglBase: EglBase = EglBase.create()
    private var peerConnectionFactory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var videoCapturer: VideoCapturer? = null
    private var localVideoSource: VideoSource? = null
    private var localVideoTrack: VideoTrack? = null

    private var localSessionDescription: SessionDescription? = null

    private var device_name: String? = null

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

        // Native WebRTC library relies on SurfaceViewRenderer view to output the video data.
        // It’s a SurfaceView that is setup to work will the callbacks of other WebRTC functionalities.
        surfaceViewRenderer = findViewById<SurfaceViewRenderer>(R.id.surfaceView)
        surfaceViewRenderer.run {
            setMirror(true)
            setEnableHardwareScaler(true)
            init(rootEglBase.eglBaseContext, null)
        }

        buttonCreateOffer = findViewById<Button>(R.id.buttonCreateOffer)
        buttonCreateOffer.isEnabled = false
        buttonCreateOffer.setOnClickListener {
            createOffer()
        }

        buttonSendOffer = findViewById<Button>(R.id.buttonSendOffer)
        buttonSendOffer.isEnabled = false
        buttonSendOffer.setOnClickListener {
            localSessionDescription?.description?.let {
                sendOffer(it)
            }
        }

        createPeerConnectionFactory()
        peerConnectionFactory?.let {
            createPeerConnection(it)
            peerConnection?.let {
                buttonCreateOffer.isEnabled = true
            }
        }
    }

    private fun createPeerConnectionFactory() {
        try {
            // Initialize PeerConnectionFactory options with tracer and H264
            val options = PeerConnectionFactory.InitializationOptions.builder(applicationContext)
                .setEnableInternalTracer(true)
                .setFieldTrials("WebRTC-H264HighProfile/Enabled/")
                .createInitializationOptions()

            PeerConnectionFactory.initialize(options)

            // Set up with DefaultVideoDecoder.
            peerConnectionFactory = PeerConnectionFactory.builder()
                .setVideoDecoderFactory(DefaultVideoDecoderFactory(rootEglBase.eglBaseContext))
                .setVideoEncoderFactory(DefaultVideoEncoderFactory(rootEglBase.eglBaseContext, true, true))
                .setOptions(PeerConnectionFactory.Options().apply {
                    disableEncryption = true
                    disableNetworkMonitor = true
                })
                .createPeerConnectionFactory()
        } catch (e: Exception) {
            Log.e(TAG, "createPeerConnectionFactory", e)
            Toast.makeText(this, "createPeerConnectionFactory: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
        }
    }

    private fun createPeerConnection (peerConnectionFactory: PeerConnectionFactory) {
        try {
            val iceServers = listOf(PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer())

            peerConnection = peerConnectionFactory.createPeerConnection(iceServers, object: PeerConnectionObserver() {
                override fun onIceCandidate(p0: IceCandidate?) {
                    super.onIceCandidate(p0)
                    peerConnection?.addIceCandidate(p0)
                }

                override fun onAddStream(p0: MediaStream?) {
                    super.onAddStream(p0)
                    //p0?.videoTracks?.get(0)?.addSink(remote_view)
                }
            })
        } catch (e: Exception) {
            Log.e(TAG, "createPeerConnection", e)
            Toast.makeText(this, "createPeerConnection: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
        }
    }

    private fun createOffer () {
        peerConnection?.let {
            val constraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            }

            it.createDataChannel("dataSendChannel", DataChannel.Init())

            it.createOffer(object: SdpObserver{
                override fun onCreateSuccess(p0: SessionDescription?) {
                    Log.d(TAG, "createOffer::onCreateSuccess")
                    localSessionDescription = p0
                    it.setLocalDescription(object: SdpObserver{
                        override fun onCreateSuccess(p0: SessionDescription?) {
                            Log.d(TAG, "setLocalDescription::onCreateSuccess")
                        }

                        override fun onSetSuccess() {
                            Log.d(TAG, "setLocalDescription::onSetSuccess")
                            runOnUiThread {
                                buttonSendOffer.isEnabled = true
                            }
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
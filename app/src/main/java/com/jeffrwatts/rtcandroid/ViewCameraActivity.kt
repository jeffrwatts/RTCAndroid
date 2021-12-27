package com.jeffrwatts.rtcandroid

import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.util.Log
import android.widget.Button
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.request.*
import io.ktor.client.response.*
import io.ktor.http.*
import io.ktor.util.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.io.readUTF8Line
import kotlinx.coroutines.launch
import net.openid.appauth.AuthState
import net.openid.appauth.AuthorizationException
import net.openid.appauth.AuthorizationService
import org.json.JSONObject
import org.webrtc.*
import java.lang.StringBuilder

@KtorExperimentalAPI
@ExperimentalCoroutinesApi
class ViewCameraActivity : AppCompatActivity() {
    companion object {
        const val TAG = "ViewCameraActivity"
    }

    private var device_name: String? = null
    private var useFirebase = true

    private lateinit var buttonCreateOffer: Button
    private lateinit var buttonSendOffer: Button
    private lateinit var buttonSendData: Button
    private lateinit var surfaceViewRenderer: SurfaceViewRenderer

    private lateinit var rtcClient: RTCClient
    private lateinit var signalingChannel: SignalingChannel
    private var offer: SessionDescription? = null

    private fun isNestDevice(): Boolean {return !device_name.isNullOrBlank()}

    private lateinit var authService: AuthorizationService
    private lateinit var authStateManager: AuthStateManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_view_camera)

        device_name = intent.getStringExtra(Constants.extra_device_name)
        useFirebase = intent.getBooleanExtra(Constants.extra_use_firebase, true)

        authService = AuthorizationService(this)
        authStateManager = AuthStateManager(applicationContext)

        rtcClient = RTCClient(applicationContext)

        val created = rtcClient.createPeerConnection(object: PeerConnectionObserver(){
            override fun onIceCandidate(p0: IceCandidate?) {
                super.onIceCandidate(p0)
                p0?.let {
                    if (!isNestDevice()) {
                        signalingChannel.sendIceCandidate("camera", it)
                    }
                }
                rtcClient.addIceCandidate(p0)
            }

            override fun onAddStream(p0: MediaStream?) {
                super.onAddStream(p0)
                p0?.videoTracks?.get(0)?.addSink(surfaceViewRenderer)
            }
        })

        signalingChannel = if (useFirebase) FirebaseSignalingChannel() else SocketSignalingChannel()
        signalingChannel.connect("viewer", object: SignalingChannelListener{
            override fun onConnectionEstablished() {
                Log.d(TAG, "SignalingClient:onConnectionEstablished")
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

        surfaceViewRenderer = findViewById<SurfaceViewRenderer>(R.id.surfaceView)
        rtcClient.initSurfaceView(surfaceViewRenderer)

        buttonCreateOffer = findViewById<Button>(R.id.buttonCreateOffer)
        buttonCreateOffer.isEnabled = created
        buttonCreateOffer.setOnClickListener {
            rtcClient.createOffer(object: AppSdpObserver(){
                override fun onCreateSuccess(p0: SessionDescription?) {
                    super.onCreateSuccess(p0)
                    offer = p0
                    registerDataChannelObserver()
                    runOnUiThread {
                        buttonSendOffer.isEnabled = true
                        buttonSendData.isEnabled = true
                    }
                }
            })
        }

        buttonSendOffer = findViewById<Button>(R.id.buttonSendOffer)
        buttonSendOffer.isEnabled = false
        buttonSendOffer.setOnClickListener {
            offer?.let {
                if (!isNestDevice()) {
                    signalingChannel.sendSessionDescription("camera", it)
                } else {
                    sendOffer(it.description)
                }
            }
        }

        buttonSendData = findViewById<Button>(R.id.buttonSendData)
        buttonSendData.isEnabled = false
        buttonSendData.setOnClickListener {
            rtcClient.sendData(DataChannel.Buffer(java.nio.ByteBuffer.wrap("message".toByteArray()), false))
        }

        val buttonClose = findViewById<Button>(R.id.buttonClose)
        buttonClose.setOnClickListener {
            rtcClient.close()
            finish()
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
}
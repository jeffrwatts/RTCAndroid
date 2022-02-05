package com.jeffrwatts.rtcandroid

import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.util.Log
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import com.google.gson.Gson
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.engine.cio.*
import io.ktor.client.features.*
import io.ktor.client.request.*
import io.ktor.client.request.request
import io.ktor.client.response.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.util.*
import io.ktor.utils.io.*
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
import java.nio.ByteBuffer

@ExperimentalCoroutinesApi
class ViewCameraActivity : AppCompatActivity() {
    companion object {
        private const val TAG = "ViewCameraActivity"
    }

    private var device_name: String? = null

    private val buttonSendOffer: Button by lazy { findViewById(R.id.buttonSendOffer) }
    private val surfaceViewRenderer: SurfaceViewRenderer by lazy { findViewById(R.id.surfaceView) }
    private val buttonSendDataChannel: Button by lazy { findViewById(R.id.buttonSendData) }

    private lateinit var rtcClient: RTCClient
    private lateinit var signalingChannel: SignalingChannel
    private var sendDataChannel: DataChannel? = null
    private var recvDataChannel: DataChannel? = null

    private fun isNestDevice(): Boolean {return !device_name.isNullOrBlank()}
    private var nestSdpAnswer: NestSdpAnswer? = null

    private lateinit var authService: AuthorizationService

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_view_camera)

        // Get Configuration
        device_name = intent.getStringExtra(Constants.extra_device_name)
        val textViewDeviceFriendlyName = findViewById<TextView>(R.id.textViewDeviceName)
        val deviceFriendlyName = intent.getStringExtra(Constants.extra_device_friendly_name)
        textViewDeviceFriendlyName.text = "Device Name: $deviceFriendlyName"

        buttonSendOffer.isEnabled = false
        buttonSendOffer.setOnClickListener { sendOffer() }

        buttonSendDataChannel.isEnabled = false
        buttonSendDataChannel.setOnClickListener { sendData() }

        val buttonClose = findViewById<Button>(R.id.buttonClose)
        buttonClose.setOnClickListener {
            rtcClient.close()
            sendDataChannel?.close()
            recvDataChannel?.close()
            finish()
        }

        // Instantiate auth service in case this is a Nest Camera.
        authService = AuthorizationService(this)

        // Create RTC Peer Connection.
        createRTCPeerConnection()

        // Instantiate the signaling channel, if this is not a Nest device.
        if (isNestDevice()) {
            buttonSendOffer.isEnabled = true
        } else {
            createSignalingChannel()
        }

    }

    private fun createRTCPeerConnection() {
        rtcClient = RTCClient(applicationContext)
        rtcClient.createPeerConnection(peerConnectionObserver)
        rtcClient.initSurfaceView(surfaceViewRenderer)
        sendDataChannel = rtcClient.createDataChannel(Constants.viewer_data_channel)
        sendDataChannel?.registerObserver(object: AppDataChannelObserver(){
            override fun onStateChange() {
                runOnUiThread {
                    buttonSendDataChannel.isEnabled = (sendDataChannel?.state() == DataChannel.State.OPEN)
                }
            }
        })
    }

    private fun createSignalingChannel() {
        signalingChannel = SignalingChannel()
        signalingChannel.onConnectionEstablished = {
            runOnUiThread {
                buttonSendOffer.isEnabled = true
            }
        }
        signalingChannel.onError = { e-> runOnUiThread { Toast.makeText(this, e.localizedMessage, Toast.LENGTH_LONG).show() } }
        signalingChannel.onIceCandidateReceived = { iceCandidate -> rtcClient.addIceCandidate(iceCandidate) }

        signalingChannel.onAnswerReceived = { sessionDescription -> rtcClient.onRemoteSessionReceived(sessionDescription) }

        signalingChannel.connect()
    }

    private fun buildGenerateWbRtcCommand (sdpOffer: String): String {
        val jsonCommand = JSONObject("{ \"command\" : \"sdm.devices.commands.CameraLiveStream.GenerateWebRtcStream\"}")
        val jsonSdpOffer = JSONObject()
        jsonSdpOffer.put("offerSdp", sdpOffer) // offer_sdp differs from documentation.  Suspect a break here for future 400 errors.
        jsonCommand.put("params", jsonSdpOffer)
        val json = jsonCommand.toString()
        return json
    }

    private fun sendData() {
        sendDataChannel?.send(DataChannel.Buffer(ByteBuffer.wrap("From Viewer".encodeToByteArray()),false))
    }

    private fun sendOffer() {
        buttonSendOffer.isEnabled = false
        if (isNestDevice()) {
            val width = intent.getIntExtra(Constants.extra_device_video_width, 640)
            val height = intent.getIntExtra(Constants.extra_device_video_height, 480)
            sizeVideo(width,height)
        }
        rtcClient.createOffer(object : AppSdpObserver() {
            override fun onCreateSuccess(p0: SessionDescription?) {
                p0?.let { sessionDescription ->
                    if (!isNestDevice()) {
                        signalingChannel.sendSessionDescription(p0)
                    } else {
                        sendOfferToNestDevice(p0.description)
                    }
                }
            }
        })
    }

    private fun sendOfferToNestDevice(sdpOffer: String) {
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
                                onNestDeviceAnswer(response.receive())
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

    private fun onNestDeviceAnswer(responseBody: String) {
        val nestSdpAnswerResponse = Gson().fromJson(responseBody, NestSdpAnswerResponse::class.java)
        nestSdpAnswer = nestSdpAnswerResponse.results
        nestSdpAnswer?.let { answer->
            rtcClient.onRemoteSessionReceived(SessionDescription(SessionDescription.Type.ANSWER, answer.answerSdp))
        }
    }

    private fun sizeVideo(width: Int, height: Int) {
        val aspectRatio = width.toFloat() / height.toFloat()

        if (aspectRatio > 1) {
            surfaceViewRenderer.layoutParams.height = (surfaceViewRenderer.measuredWidth / aspectRatio).toInt()
        } else {
            surfaceViewRenderer.layoutParams.width = (surfaceViewRenderer.measuredHeight * aspectRatio).toInt()
        }
        surfaceViewRenderer.setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
        surfaceViewRenderer.setMirror(false)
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

        override fun onAddTrack(p0: RtpReceiver?, p1: Array<out MediaStream>?) {
            p0?.let { rtpReceiver ->
                rtpReceiver.track()?.let { mediaStreamTrack ->
                    if (mediaStreamTrack is VideoTrack) {
                        mediaStreamTrack.addSink(surfaceViewRenderer)
                    }
                    if (mediaStreamTrack is AudioTrack) {
                        mediaStreamTrack.setEnabled(true)
                        mediaStreamTrack.setVolume(100.0)
                    }
                }
            }
        }

        override fun onDataChannel(p0: DataChannel?) {
            // onDataChannel appears to be called twice.  Once with the DataChannel that we receive data on, and once
            // with what appears to be the channel we send data on, but is different in terms of ID and label.
            // So if we want to store a reference to that dataChannel that is incoming, compare against that
            // channels label.  Alternatively, it also appears to work that you can simply register another observer
            // on every callback and still get messages passed.
            p0?.let { dataChannel ->
                Log.d(TAG, "onDataChannel: ${RTCUtils.DataChannelToString(dataChannel)}")
                if (dataChannel.label().contentEquals(Constants.camera_data_channel,false)) {
                    Log.d(TAG, "Matched Data Channel")
                    recvDataChannel = dataChannel
                    recvDataChannel?.registerObserver(object: AppDataChannelObserver(){
                        override fun onMessage(p0: DataChannel.Buffer?) {
                            p0?.let { buffer ->
                                val message = if(buffer.binary) "Binary Data" else charset("UTF_8").decode(buffer.data)
                                runOnUiThread {
                                    Toast.makeText(this@ViewCameraActivity, message, Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    })
                }
            }
        }
    }
}
package com.jeffrwatts.rtcandroid

import android.Manifest
import android.content.pm.PackageManager
import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.CheckBox
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.webrtc.*
import java.nio.ByteBuffer

@ExperimentalCoroutinesApi
class ServeCameraActivity : AppCompatActivity() {
    companion object {
        private const val TAG = "ServeCameraActivity"
        private const val CAMERA_AUDIO_PERMISSION_REQUEST_CODE = 1
    }

    private val buttonStartCapture: Button by lazy { findViewById(R.id.buttonStartCapture) }
    private val buttonEndCapture: Button by lazy { findViewById(R.id.buttonEndCapture) }
    private val surfaceViewRenderer: SurfaceViewRenderer by lazy { findViewById(R.id.surfaceView) }
    private val buttonSendDataChannel: Button by lazy { findViewById(R.id.buttonSendData) }

    private lateinit var rtcClient: RTCClient
    private lateinit var signalingChannel: SignalingChannel
    private var sendDataChannel: DataChannel? = null
    private var recvDataChannel: DataChannel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_serve_camera)

        buttonStartCapture.isEnabled = false
        buttonStartCapture.setOnClickListener {
            val captureStarted = rtcClient.startLocalVideoCapture(surfaceViewRenderer)
            if (findViewById<CheckBox>(R.id.checkBoxIncludeAudio).isChecked) {
                rtcClient.startLocalAudioCapture()
            }
            buttonEndCapture.isEnabled = captureStarted
            buttonStartCapture.isEnabled = !captureStarted
        }

        buttonEndCapture.isEnabled = false
        buttonEndCapture.setOnClickListener {
            rtcClient.close()
            sendDataChannel?.close()
            recvDataChannel?.close()
            finish()
        }

        buttonSendDataChannel.isEnabled = false
        buttonSendDataChannel.setOnClickListener { sendData() }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED
            || ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO), CAMERA_AUDIO_PERMISSION_REQUEST_CODE)
        } else {
            onCameraAudioPermissionsGranted()
        }
    }

    private fun onCameraAudioPermissionsGranted() {
        rtcClient = RTCClient(applicationContext)
        rtcClient.createPeerConnection(peerConnectionObserver)
        rtcClient.initSurfaceView(surfaceViewRenderer)
        sendDataChannel = rtcClient.createDataChannel(Constants.camera_data_channel)
        sendDataChannel?.registerObserver(object: AppDataChannelObserver(){
            override fun onStateChange() {
                runOnUiThread {
                    buttonSendDataChannel.isEnabled = (sendDataChannel?.state() == DataChannel.State.OPEN)
                }
            }
        })

        signalingChannel = SignalingChannel()
        signalingChannel.onConnectionEstablished = {
            runOnUiThread {
                buttonStartCapture.isEnabled = true
            }
        }
        signalingChannel.onError = { e-> runOnUiThread { Toast.makeText(this, e.localizedMessage, Toast.LENGTH_LONG).show() } }
        signalingChannel.onIceCandidateReceived = { iceCandidate -> rtcClient.addIceCandidate(iceCandidate) }

        signalingChannel.onOfferReceived = { sessionDescription ->
            rtcClient.onRemoteSessionReceived(sessionDescription)
            rtcClient.createAnswer(object : AppSdpObserver() {
                override fun onCreateSuccess(p0: SessionDescription?) {
                    signalingChannel.sendSessionDescription(p0)
                }
            })
        }

        signalingChannel.connect()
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
            signalingChannel.sendIceCandidate( p0)
        }

        override fun onDataChannel(p0: DataChannel?) {
            p0?.let { dataChannel ->
                Log.d(TAG, "onDataChannel: ${RTCUtils.DataChannelToString(dataChannel)}")
                if (dataChannel.label().contentEquals(Constants.viewer_data_channel,false)) {
                    Log.d(TAG, "Matched Data Channel")
                    recvDataChannel = dataChannel
                    recvDataChannel?.registerObserver(object: AppDataChannelObserver(){
                        override fun onMessage(p0: DataChannel.Buffer?) {
                            p0?.let { buffer ->
                                val message = if(buffer.binary) "Binary Data" else charset("UTF_8").decode(buffer.data)
                                runOnUiThread {
                                    Toast.makeText(this@ServeCameraActivity, message, Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    })
                }
            }
        }
    }

    private fun sendData() {
        sendDataChannel?.send(DataChannel.Buffer(ByteBuffer.wrap("From Camera".encodeToByteArray()),false))
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == CAMERA_AUDIO_PERMISSION_REQUEST_CODE && grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
            onCameraAudioPermissionsGranted()
        } else {
            Toast.makeText(this, "Camera Permission Denied", Toast.LENGTH_LONG).show()
        }
    }
}
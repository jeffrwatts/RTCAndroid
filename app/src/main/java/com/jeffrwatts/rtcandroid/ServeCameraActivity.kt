package com.jeffrwatts.rtcandroid

import android.Manifest
import android.content.pm.PackageManager
import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.webrtc.*

@ExperimentalCoroutinesApi
class ServeCameraActivity : AppCompatActivity() {
    companion object {
        private const val TAG = "ServeCameraActivity"
        private const val CAMERA_AUDIO_PERMISSION_REQUEST_CODE = 1
    }

    private var sdpSemantics = PeerConnection.SdpSemantics.PLAN_B

    private val buttonStartCapture: Button by lazy { findViewById(R.id.buttonStartCapture) }
    private val buttonEndCapture: Button by lazy { findViewById(R.id.buttonEndCapture) }
    private val surfaceViewRenderer: SurfaceViewRenderer by lazy { findViewById(R.id.surfaceView) }

    private lateinit var rtcClient: RTCClient
    private lateinit var signalingChannel: SignalingChannel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_serve_camera)

        val useUnifiedPlan = intent.getBooleanExtra(Constants.extra_use_unified_plan, false)
        sdpSemantics = if (useUnifiedPlan) PeerConnection.SdpSemantics.UNIFIED_PLAN else PeerConnection.SdpSemantics.PLAN_B

        buttonStartCapture.isEnabled = false
        buttonStartCapture.setOnClickListener {
            val captureStarted = rtcClient.startLocalVideoCapture(surfaceViewRenderer)
            buttonEndCapture.isEnabled = captureStarted
            buttonStartCapture.isEnabled = !captureStarted
        }

        buttonEndCapture.isEnabled = false
        buttonEndCapture.setOnClickListener {
            rtcClient.close()
            finish()
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)!= PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), CAMERA_AUDIO_PERMISSION_REQUEST_CODE)
        } else {
            onCameraPermissionGranted()
        }
    }

    private fun onCameraPermissionGranted() {
        rtcClient = RTCClient(applicationContext, sdpSemantics)
        rtcClient.createPeerConnection(peerConnectionObserver)
        rtcClient.initSurfaceView(surfaceViewRenderer)

        signalingChannel = SignalingChannel()
        signalingChannel.onConnectionEstablished = { runOnUiThread { buttonStartCapture.isEnabled = true } }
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
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == CAMERA_AUDIO_PERMISSION_REQUEST_CODE && grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
            onCameraPermissionGranted()
        } else {
            Toast.makeText(this, "Camera Permission Denied", Toast.LENGTH_LONG).show()
        }
    }
}
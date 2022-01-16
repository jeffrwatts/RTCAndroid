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
import io.ktor.util.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.webrtc.*
import java.lang.Exception

@ExperimentalCoroutinesApi
class ServeCameraActivity : AppCompatActivity() {
    companion object {
        private const val TAG = "ServeCameraActivity"
        private const val CAMERA_AUDIO_PERMISSION_REQUEST_CODE = 1
    }

    private var sdpSemantics = PeerConnection.SdpSemantics.PLAN_B

    private lateinit var buttonStartCapture: Button
    private lateinit var buttonEndCapture: Button
    private lateinit var surfaceViewRenderer: SurfaceViewRenderer

    private lateinit var rtcClient: RTCClient
    private lateinit var signalingChannel: SignalingChannel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_serve_camera)

        val useUnifiedPlan = intent.getBooleanExtra(Constants.extra_use_unified_plan, false)
        sdpSemantics = if (useUnifiedPlan) PeerConnection.SdpSemantics.UNIFIED_PLAN else PeerConnection.SdpSemantics.PLAN_B

        buttonStartCapture = findViewById<Button>(R.id.buttonStartCapture)
        buttonStartCapture.isEnabled = false
        buttonStartCapture.setOnClickListener {
            val captureStarted = rtcClient.startLocalVideoCapture(surfaceViewRenderer)
            buttonEndCapture.isEnabled = captureStarted
            buttonStartCapture.isEnabled = !captureStarted
        }

        buttonEndCapture = findViewById<Button>(R.id.buttonEndCapture)
        buttonEndCapture.isEnabled = false
        buttonEndCapture.setOnClickListener {
            rtcClient.close()
            finish()
        }

        surfaceViewRenderer = findViewById<SurfaceViewRenderer>(R.id.surfaceView)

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

        signalingChannel = SocketSignalingChannel()
        signalingChannel.connect(object: SignalingChannelListener{
            override fun onConnectionEstablished() {
                runOnUiThread { buttonStartCapture.isEnabled = true }
            }

            override fun onError(e: Exception) {
                runOnUiThread {
                    Toast.makeText(this@ServeCameraActivity, e.localizedMessage, Toast.LENGTH_LONG).show()
                }
            }

            override fun onOfferReceived(description: SessionDescription) {
                // Should not happen in viewer context.
                rtcClient.onRemoteSessionReceived(description)
                rtcClient.createAnswer(object : AppSdpObserver() {
                    override fun onCreateSuccess(p0: SessionDescription?) {
                        super.onCreateSuccess(p0)
                        signalingChannel.sendSessionDescription(p0)
                    }
                })
            }

            override fun onAnswerReceived(description: SessionDescription) {
                Log.d(TAG, "onAnswerReceived should not happen in this context.")
            }

            override fun onIceCandidateReceived(iceCandidate: IceCandidate) {
                rtcClient.addIceCandidate(iceCandidate)
            }
        })
    }

    private fun registerDataChannelObserver() {
        rtcClient.registerDataChannelObserver(object: DataChannel.Observer {
            override fun onBufferedAmountChange(p0: Long) {
                Log.d(ViewCameraActivity.TAG, "onBufferedAmountChange ${p0}")
            }

            override fun onStateChange() {
                Log.d(ViewCameraActivity.TAG, "onStateChange")
            }

            override fun onMessage(p0: DataChannel.Buffer?) {
                val message = p0?.data.toString()
                Log.d(ViewCameraActivity.TAG, "onMessage")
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
                findViewById<TextView>(R.id.textViewSignalingState).text = signalingState
                Log.d(ViewCameraActivity.TAG, "onSignalingChange: $signalingState")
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
                Log.d(ViewCameraActivity.TAG, "onIceConnectionChange: $iceConnectionState")
            }
        }

        override fun onIceConnectionReceivingChange(p0: Boolean) {
            Log.d(ViewCameraActivity.TAG, "onIceConnectionReceivingChange")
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
                Log.d(ViewCameraActivity.TAG, "onIceGatheringChange: $iceGatheringState")
            }
            Log.d(ViewCameraActivity.TAG, "onIceGatheringChange")
        }

        override fun onIceCandidate(p0: IceCandidate?) {
            Log.d(ViewCameraActivity.TAG, "onIceCandidate")
            signalingChannel.sendIceCandidate( p0)
            rtcClient.addIceCandidate(p0)
        }

        override fun onIceCandidatesRemoved(p0: Array<out IceCandidate>?) {
            Log.d(ViewCameraActivity.TAG, "onIceCandidatesRemoved")
        }

        override fun onAddStream(p0: MediaStream?) {
            Log.d(ViewCameraActivity.TAG, "onAddStream")
        }

        override fun onRemoveStream(p0: MediaStream?) {
            Log.d(ViewCameraActivity.TAG, "onRemoveStream")
        }

        override fun onDataChannel(p0: DataChannel?) {
            Log.d(ViewCameraActivity.TAG, "onDataChannel")
        }

        override fun onRenegotiationNeeded() {
            Log.d(ViewCameraActivity.TAG, "onRenegotiationNeeded")
        }

        override fun onAddTrack(p0: RtpReceiver?, p1: Array<out MediaStream>?) {
            Log.d(ViewCameraActivity.TAG, "onAddTrack")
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
package com.jeffrwatts.rtcandroid

import android.Manifest
import android.content.pm.PackageManager
import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import io.ktor.util.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.webrtc.*

@KtorExperimentalAPI
@ExperimentalCoroutinesApi
class ServeCameraActivity : AppCompatActivity() {
    companion object {
        private const val TAG = "ServeCameraActivity"
        private const val CAMERA_AUDIO_PERMISSION_REQUEST_CODE = 1
    }

    private var useFirebase = true

    private lateinit var buttonStartCapture: Button
    private lateinit var buttonEndCapture: Button
    private lateinit var surfaceViewRenderer: SurfaceViewRenderer

    private lateinit var rtcClient: RTCClient
    private lateinit var signalingChannel: SignalingChannel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_serve_camera)

        useFirebase = intent.getBooleanExtra(Constants.extra_use_firebase, true)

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

        val buttonSendData = findViewById<Button>(R.id.buttonSendData)
        buttonSendData.setOnClickListener {
            rtcClient.sendData(DataChannel.Buffer(java.nio.ByteBuffer.wrap("message".toByteArray()), false))
        }

        surfaceViewRenderer = findViewById<SurfaceViewRenderer>(R.id.surfaceView)

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)!= PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), CAMERA_AUDIO_PERMISSION_REQUEST_CODE)
        } else {
            onCameraPermissionGranted()
        }
    }

    private fun onCameraPermissionGranted() {
        rtcClient = RTCClient(applicationContext)

        val created = rtcClient.createPeerConnection(object: PeerConnectionObserver(){
            override fun onIceCandidate(p0: IceCandidate?) {
                super.onIceCandidate(p0)
                p0?.let {
                    signalingChannel.sendIceCandidate("viewer", it)
                }
                rtcClient.addIceCandidate(p0)
            }

            override fun onAddStream(p0: MediaStream?) {
                super.onAddStream(p0)
                p0?.videoTracks?.get(0)?.addSink(surfaceViewRenderer)
            }
        })

        buttonStartCapture.isEnabled = created

        rtcClient.initSurfaceView(surfaceViewRenderer)
        signalingChannel = if (useFirebase) FirebaseSignalingChannel() else SocketSignalingChannel()
        signalingChannel.connect("camera", object: SignalingChannelListener{
            override fun onConnectionEstablished() {
                Log.d(TAG, "SignalingClient:onConnectionEstablished")
            }

            override fun onOfferReceived(description: SessionDescription) {
                // Should not happen in viewer context.
                rtcClient.onRemoteSessionReceived(description)
                rtcClient.createAnswer(object : AppSdpObserver() {
                    override fun onCreateSuccess(p0: SessionDescription?) {
                        super.onCreateSuccess(p0)
                        registerDataChannelObserver()
                        p0?.let {
                            signalingChannel.sendSessionDescription("viewer", it)
                        }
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

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == CAMERA_AUDIO_PERMISSION_REQUEST_CODE && grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
            onCameraPermissionGranted()
        } else {
            Toast.makeText(this, "Camera Permission Denied", Toast.LENGTH_LONG).show()
        }
    }}
package com.jeffrwatts.rtcandroid

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import org.webrtc.*
import java.lang.Exception

class ServeCameraActivity : AppCompatActivity() {
    companion object {
        private const val TAG = "ServeCameraActivity"
        private const val CAMERA_AUDIO_PERMISSION_REQUEST_CODE = 1
        private const val LOCAL_TRACK_ID = "local_track"
    }

    private lateinit var buttonStartCapture: Button
    private lateinit var buttonEndCapture: Button
    private lateinit var surfaceViewRenderer: SurfaceViewRenderer

    private val rootEglBase: EglBase = EglBase.create()
    private var peerConnectionFactory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var videoCapturer: VideoCapturer? = null
    private var localVideoSource: VideoSource? = null
    private var localVideoTrack: VideoTrack? = null
    private var signalingChannel: SignalingChannel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_serve_camera)

        // Native WebRTC library relies on SurfaceViewRenderer view to output the video data.
        // It’s a SurfaceView that is setup to work will the callbacks of other WebRTC functionalities.
        surfaceViewRenderer = findViewById<SurfaceViewRenderer>(R.id.surfaceView)
        surfaceViewRenderer.run {
            setMirror(true)
            setEnableHardwareScaler(true)
            init(rootEglBase.eglBaseContext, null)
        }
        buttonStartCapture = findViewById<Button>(R.id.buttonStartCapture)
        buttonStartCapture.isEnabled = false
        buttonStartCapture.setOnClickListener {
            startCapture()
        }

        buttonEndCapture = findViewById<Button>(R.id.buttonEndCapture)
        buttonEndCapture.isEnabled = false
        buttonEndCapture.setOnClickListener {
            signalingChannel?.destroy()
        }

        createPeerConnectionFactory()
        peerConnectionFactory?.let {
            createPeerConnection(it)
            peerConnection?.let {
                buttonStartCapture.isEnabled = true
            }
        }

        signalingChannel = SignalingChannel("session1", object: SignalingClientListener{
            override fun onConnectionEstablished() {
                Log.d(TAG, "onConnectionEstablished")
            }

            override fun onOfferReceived(description: SessionDescription) {
                Log.d(TAG, "onOfferReceived")
            }

            override fun onAnswerReceived(description: SessionDescription) {
                Log.d(TAG, "onAnswerReceived")
            }

            override fun onIceCandidateReceived(iceCandidate: IceCandidate) {
                Log.d(TAG, "onIceCandidateReceived")
            }

            override fun onCallEnded() {
                Log.d(TAG, "onCallEnded")
            }
        })

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)!= PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), CAMERA_AUDIO_PERMISSION_REQUEST_CODE)
        } else {
            onCameraPermissionGranted()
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

    private fun getVideoCapturer(context: Context) =
        Camera2Enumerator(context).run {
            deviceNames.find {
                isFrontFacing(it)
            }?.let {
                createCapturer(it, null)
            } ?: throw IllegalStateException()
        }

    private fun startCapture () {
        // Get the camera and then create a VideoSource and VideoTrack from the PeerConnectionFactory.
        videoCapturer = getVideoCapturer(applicationContext)
        localVideoSource = peerConnectionFactory?.createVideoSource(false)
        localVideoTrack = peerConnectionFactory?.createVideoTrack(LOCAL_TRACK_ID, localVideoSource)

        // Initialize and start videoCapture device.
        val surfaceTextureHelper = SurfaceTextureHelper.create(Thread.currentThread().name, rootEglBase.eglBaseContext)
        videoCapturer?.initialize(surfaceTextureHelper, surfaceViewRenderer.context, localVideoSource?.capturerObserver)
        videoCapturer?.startCapture(320, 240, 60)

        // Attach the SurfaceViewRenderer to the VideoTrack
        localVideoTrack?.addSink(surfaceViewRenderer)

        // Finally, create a Media Stream, add the current video track, add the video stream to the peerConnection.
        //val localStream = peerConnectionFactory?.createLocalMediaStream(LOCAL_STREAM_ID)
        //localStream?.addTrack(localVideoTrack)
        //peerConnection?.addStream(localStream)
        buttonEndCapture.isEnabled = true
        buttonStartCapture.isEnabled = false
    }

    private fun onCameraPermissionGranted() {
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == CAMERA_AUDIO_PERMISSION_REQUEST_CODE && grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
            onCameraPermissionGranted()
        } else {
            buttonEndCapture.isEnabled = false
            buttonStartCapture.isEnabled = false
            Toast.makeText(this, "Camera Permission Denied", Toast.LENGTH_LONG).show()
        }
    }}
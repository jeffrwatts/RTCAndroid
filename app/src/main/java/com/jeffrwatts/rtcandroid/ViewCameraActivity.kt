package com.jeffrwatts.rtcandroid

import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.Toast
import org.webrtc.*
import java.lang.Exception

class ViewCameraActivity : AppCompatActivity() {
    companion object {
        const val TAG = "ViewCameraActivity"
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
    private var signalingChannel: SignalingChannel? = null

    private var localSessionDescription: SessionDescription? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_view_camera)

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
            localSessionDescription?.let {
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

        signalingChannel = SignalingChannel("viewer", object: SignalingClientListener{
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
                    p0?.let {
                        peerConnection?.addIceCandidate(it)
                        signalingChannel?.sendIceCandidate("camera", it)
                    }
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
                                Toast.makeText(this@ViewCameraActivity, "SetLocalDescription: onCreateFailure.", Toast.LENGTH_LONG).show()
                            }
                        }

                        override fun onSetFailure(p0: String?) {
                            Log.d(TAG, "setLocalDescription::onSetFailure: ${p0}")
                            runOnUiThread {
                                Toast.makeText(this@ViewCameraActivity, "SetLocalDescription: onSetFailure ${p0}.", Toast.LENGTH_LONG).show()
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
                        Toast.makeText(this@ViewCameraActivity, "CreateOffer: onCreateFailure.", Toast.LENGTH_LONG).show()
                    }
                }

                override fun onSetFailure(p0: String?) {
                    Log.d(TAG, "createOffer::onSetFailure: ${p0}")
                    runOnUiThread {
                        Toast.makeText(this@ViewCameraActivity, "CreateOffer: onSetFailure.", Toast.LENGTH_LONG).show()
                    }
                }
            }, constraints)
        }
    }

    private fun sendOffer(localSessionDescription: SessionDescription) {
        signalingChannel?.sendSessionDescription("camera", localSessionDescription)
    }
}
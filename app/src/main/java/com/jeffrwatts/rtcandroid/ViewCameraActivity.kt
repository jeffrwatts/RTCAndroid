package com.jeffrwatts.rtcandroid

import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.Toast
import org.webrtc.*
import java.lang.Exception

class ViewCameraActivity : AppCompatActivity() {
    private val TAG =ViewCameraActivity::javaClass.name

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

    private lateinit var authStateManager: AuthStateManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_view_camera)

        device_name = intent.getStringExtra(extra_device_name)
        if (device_name.isNullOrEmpty()) {
            finish()
        }

        authStateManager = AuthStateManager(applicationContext)

        buttonCreateOffer = findViewById<Button>(R.id.buttonCreateOffer)
        buttonCreateOffer.isEnabled = false
        buttonCreateOffer.setOnClickListener {
            createOffer()
        }

        buttonSendOffer = findViewById<Button>(R.id.buttonSendOffer)
        buttonSendOffer.isEnabled = false
        buttonSendOffer.setOnClickListener {
            sendOffer()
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
                .createInitializationOptions()
            PeerConnectionFactory.initialize(options)
            PeerConnectionFactory.builder().createPeerConnectionFactory()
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
                    Log.d(TAG, "onSignalingChange")
                }

                override fun onIceConnectionChange(p0: PeerConnection.IceConnectionState?) {
                    Log.d(TAG, "onIceConnectionChange")
                }

                override fun onIceConnectionReceivingChange(p0: Boolean) {
                    Log.d(TAG, "onIceConnectionReceivingChange")
                }

                override fun onIceGatheringChange(p0: PeerConnection.IceGatheringState?) {
                    Log.d(TAG, "onIceGatheringChange")
                }

                override fun onIceCandidate(p0: IceCandidate?) {
                    Log.d(TAG, "onIceCandidate")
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
        } catch (e: Exception) {
            Toast.makeText(this@ViewCameraActivity, "Failed createPeerConnection", Toast.LENGTH_LONG).show()
            Log.e(TAG, "Failed createPeerConnection", e)
        }
    }

    private fun createOffer () {
        peerConnection?.let {
            val constraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            }

            it.createOffer(object: SdpObserver{
                override fun onCreateSuccess(p0: SessionDescription?) {
                    Log.d(TAG, "onCreateSuccess")
                    sdpOffer = p0
                    it.setLocalDescription(object: SdpObserver{
                        override fun onCreateSuccess(p0: SessionDescription?) {
                            Log.d(TAG, "onCreateSuccess")
                        }

                        override fun onSetSuccess() {
                            Log.d(TAG, "onSetSuccess")
                            buttonSendOffer.isEnabled = true
                        }

                        override fun onCreateFailure(p0: String?) {
                            Log.d(TAG, "onCreateFailure: ${p0}")
                            runOnUiThread {
                                Toast.makeText(this@ViewCameraActivity, "SetLocalDescription: onCreateFailure.", Toast.LENGTH_LONG).show()
                            }
                        }

                        override fun onSetFailure(p0: String?) {
                            Log.d(TAG, "onSetFailure: ${p0}")
                            runOnUiThread {
                                Toast.makeText(this@ViewCameraActivity, "SetLocalDescription: onSetFailure ${p0}.", Toast.LENGTH_LONG).show()
                            }
                        }
                    }, p0)
                }

                override fun onSetSuccess() {
                    Log.d(TAG, "onSetSuccess")
                }

                override fun onCreateFailure(p0: String?) {
                    Log.d(TAG, "onCreateFailure: ${p0}")
                    runOnUiThread {
                        Toast.makeText(this@ViewCameraActivity, "CreateOffer: onCreateFailure.", Toast.LENGTH_LONG).show()
                    }
                }

                override fun onSetFailure(p0: String?) {
                    Log.d(TAG, "onSetFailure: ${p0}")
                    runOnUiThread {
                        Toast.makeText(this@ViewCameraActivity, "CreateOffer: onSetFailure.", Toast.LENGTH_LONG).show()
                    }
                }
            }, constraints)
        }
    }

    private fun sendOffer() {
        Toast.makeText(this, "TODO", Toast.LENGTH_LONG).show()
    }
}
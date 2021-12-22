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

    private lateinit var rtcClient: RTCClient
    private lateinit var signalingChannel: SignalingChannel
    private var offer: SessionDescription? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_view_camera)

        rtcClient = RTCClient(applicationContext)

        val created = rtcClient.createPeerConnection(object: PeerConnectionObserver(){
            override fun onIceCandidate(p0: IceCandidate?) {
                super.onIceCandidate(p0)
                p0?.let {
                    signalingChannel.sendIceCandidate("camera", it)
                }
                rtcClient.addIceCandidate(p0)
            }

            override fun onAddStream(p0: MediaStream?) {
                super.onAddStream(p0)
                p0?.videoTracks?.get(0)?.addSink(surfaceViewRenderer)
            }
        })

        signalingChannel = SignalingChannel("viewer", object: SignalingClientListener{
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
                    p0?.let {
                        runOnUiThread {
                            buttonSendOffer.isEnabled = true
                        }
                    }
                }
            })
        }

        buttonSendOffer = findViewById<Button>(R.id.buttonSendOffer)
        buttonSendOffer.isEnabled = false
        buttonSendOffer.setOnClickListener {
            offer?.let {
                signalingChannel.sendSessionDescription("camera", it)
            }
        }
    }
}
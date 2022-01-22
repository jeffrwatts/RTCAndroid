package com.jeffrwatts.rtcandroid

import android.content.Context
import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.provider.MediaStore
import android.util.Log
import android.widget.Button
import org.webrtc.*

class RTCLoopbackActivity : AppCompatActivity() {

    companion object {
        const val TAG = "RTCLoopbackActivity"
        const val SERVER_VIDEO_TRACK_ID = "source-video-track"
    }

    private val rootEglBase: EglBase = EglBase.create()
    val iceServers = listOf(PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer())

    private val buttonRunPlanB: Button by lazy { findViewById(R.id.buttonRunPlanB) }
    private val buttonRunUnified: Button by lazy { findViewById(R.id.buttonRunUnified) }
    private val serverSurfaceViewRenderer: SurfaceViewRenderer by lazy { findViewById(R.id.serverSurfaceViewRenderer) }
    private val viewerSurfaceViewRenderer: SurfaceViewRenderer by lazy { findViewById(R.id.viewerSurfaceViewRenderer) }

    private val videoCapturer: VideoCapturer by lazy { getVideoCapturer(context = applicationContext) }
    private val peerConnectionFactory: PeerConnectionFactory by lazy { buildPeerConnectionFactory() }

    private var sdpSemantics = PeerConnection.SdpSemantics.PLAN_B
    private lateinit var serverPeerConnection: PeerConnection
    private lateinit var viewerPeerConnection: PeerConnection

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_local_rtctest)

        buttonRunPlanB.setOnClickListener {
            sdpSemantics = PeerConnection.SdpSemantics.PLAN_B
            runRTC()
            buttonRunPlanB.isEnabled = false
            buttonRunUnified.isEnabled = false
        }

        buttonRunUnified.setOnClickListener {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            runRTC()
            buttonRunPlanB.isEnabled = false
            buttonRunUnified.isEnabled = false
        }
    }

    private fun runRTC() {
        // Create Peer Connection Factory
        val rtcConfig = PeerConnection.RTCConfiguration(iceServers)
        rtcConfig.sdpSemantics = sdpSemantics

        // Create "viewer" PeerConnection
        viewerPeerConnection = peerConnectionFactory.createPeerConnection(rtcConfig, object : PeerConnectionObserver() {
            override fun onIceCandidate(p0: IceCandidate?) {
                serverPeerConnection.addIceCandidate(p0)
            }
            override fun onAddStream(p0: MediaStream?) {
                // Called on PLAN_B only.
                p0?.videoTracks?.get(0)?.addSink(viewerSurfaceViewRenderer)
            }

            override fun onAddTrack(p0: RtpReceiver?, p1: Array<out MediaStream>?) {
                val videoTrack = p0?.track() as VideoTrack
                videoTrack.addSink(viewerSurfaceViewRenderer)
            }
        })!!
        initSurfaceViewRenderer(viewerSurfaceViewRenderer)

        // Create "server" PeerConnection
        serverPeerConnection = peerConnectionFactory.createPeerConnection(rtcConfig, object: PeerConnectionObserver() {
            override fun onIceCandidate(p0: IceCandidate?) {
                viewerPeerConnection.addIceCandidate(p0)
            }
        })!!

        initSurfaceViewRenderer(serverSurfaceViewRenderer)
        val serverVideoTrack = createServerVideoTrack (serverSurfaceViewRenderer)

        if (sdpSemantics == PeerConnection.SdpSemantics.PLAN_B) {
            val localStream = peerConnectionFactory.createLocalMediaStream("Stream")
            localStream.addTrack(serverVideoTrack)
            serverPeerConnection.addStream(localStream)
        }


        val mediaConstraints = MediaConstraints().apply {
            if (sdpSemantics == PeerConnection.SdpSemantics.PLAN_B) {
                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"))
            }
        }

        if (sdpSemantics == PeerConnection.SdpSemantics.UNIFIED_PLAN) {
            val transceiver = viewerPeerConnection.addTransceiver(MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO, RtpTransceiver.RtpTransceiverInit(RtpTransceiver.RtpTransceiverDirection.RECV_ONLY))
            val videoTrack =  transceiver.receiver.track() as VideoTrack
            videoTrack.addSink(viewerSurfaceViewRenderer)
        }

        inspectTranceivers("Before Create Offer.")

        viewerPeerConnection.createOffer(object : AppSdpObserver(){
            override fun onCreateSuccess(offerDescription: SessionDescription?) {
                viewerPeerConnection.setLocalDescription(object : AppSdpObserver(){}, offerDescription)

                // Adds the viewerPeerConnections transceivers to the serverPeerConnections list.
                serverPeerConnection.setRemoteDescription(object : AppSdpObserver(){}, offerDescription)
                inspectTranceivers("After Set Description Offer.")

                // Adds a SEND_ONLY transceiver to the serverPeerConnections list
                if (sdpSemantics == PeerConnection.SdpSemantics.UNIFIED_PLAN) {
                    val transceiver = serverPeerConnection.addTransceiver(MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO, RtpTransceiver.RtpTransceiverInit(RtpTransceiver.RtpTransceiverDirection.SEND_ONLY))
                    transceiver.sender.setTrack(serverVideoTrack, false)
                }

                inspectTranceivers("Before Create Answer.")
                serverPeerConnection.createAnswer(object: AppSdpObserver(){
                    override fun onCreateSuccess(answerDescription: SessionDescription?) {
                        inspectTranceivers("After Create Answer.")
                        serverPeerConnection.setLocalDescription(object : AppSdpObserver(){}, answerDescription)

                        // This does not appear to add the server transceiver to the viewer oddly enough.
                        viewerPeerConnection.setRemoteDescription(object: AppSdpObserver(){}, answerDescription)
                        inspectTranceivers("After Set Description Answer.")
                    }
                }, mediaConstraints)
            }
        }, mediaConstraints)
    }

    override fun onStop() {
        super.onStop()
        inspectTranceivers("STOP")
        videoCapturer.stopCapture()
        serverPeerConnection.close()
        viewerPeerConnection.close()
    }

    open class PeerConnectionObserver() : PeerConnection.Observer {
        override fun onSignalingChange(p0: PeerConnection.SignalingState?) {}
        override fun onIceConnectionChange(p0: PeerConnection.IceConnectionState?) {}
        override fun onIceConnectionReceivingChange(p0: Boolean) {}
        override fun onIceGatheringChange(p0: PeerConnection.IceGatheringState?) {}
        override fun onIceCandidate(p0: IceCandidate?) {}
        override fun onIceCandidatesRemoved(p0: Array<out IceCandidate>?) {}
        override fun onAddStream(p0: MediaStream?) {}
        override fun onRemoveStream(p0: MediaStream?) {}
        override fun onDataChannel(p0: DataChannel?) {}
        override fun onRenegotiationNeeded() {}
        override fun onAddTrack(p0: RtpReceiver?, p1: Array<out MediaStream>?) {}
    }

    private fun buildPeerConnectionFactory() :PeerConnectionFactory {
        val options = PeerConnectionFactory.InitializationOptions.builder(applicationContext)
            .setEnableInternalTracer(true)
            .setFieldTrials("WebRTC-H264HighProfile/Enabled/")
            .createInitializationOptions()
        PeerConnectionFactory.initialize(options)

        return PeerConnectionFactory
            .builder()
            .setVideoDecoderFactory(DefaultVideoDecoderFactory(rootEglBase.eglBaseContext))
            .setVideoEncoderFactory(DefaultVideoEncoderFactory(rootEglBase.eglBaseContext, true, true))
            .createPeerConnectionFactory()
    }

    private fun getVideoCapturer(context: Context) =
        Camera2Enumerator(context).run {
            deviceNames.find {
                isFrontFacing(it)
            }?.let {
                createCapturer(it, null)
            } ?: throw IllegalStateException()
        }

    private fun initSurfaceViewRenderer (surfaceViewRenderer: SurfaceViewRenderer) {
        surfaceViewRenderer.run {
            setMirror(true)
            setEnableHardwareScaler(true)
            init(rootEglBase.eglBaseContext, null)
        }
    }

    private fun createServerVideoTrack (surfaceViewRenderer: SurfaceViewRenderer) : VideoTrack {
        val videoSource = peerConnectionFactory.createVideoSource(false)
        val surfaceTextureHelper = SurfaceTextureHelper.create(Thread.currentThread().name, rootEglBase.eglBaseContext)
        videoCapturer.initialize(surfaceTextureHelper, applicationContext, videoSource.capturerObserver)
        videoCapturer.startCapture(320, 240, 60)

        val videoTrack = peerConnectionFactory.createVideoTrack(SERVER_VIDEO_TRACK_ID, videoSource)
        videoTrack.addSink(surfaceViewRenderer)
        return videoTrack
    }

    private fun inspectTranceivers(logTag: String) {
        if (sdpSemantics == PeerConnection.SdpSemantics.UNIFIED_PLAN) {
            Log.d(TAG, "[$logTag] VIEWER TRANSCEIVERS =========")
            viewerPeerConnection.transceivers.forEach {
                Log.d(TAG, RTCUtils.dumpTransceiverData(it))
            }

            Log.d(TAG, "[$logTag] SERVER TRANSCEIVERS =========")
            serverPeerConnection.transceivers.forEach {
                Log.d(TAG, RTCUtils.dumpTransceiverData(it))
            }

            Log.d (TAG, "============================")
        }
    }
}
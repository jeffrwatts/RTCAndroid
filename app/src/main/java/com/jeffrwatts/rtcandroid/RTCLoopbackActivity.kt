package com.jeffrwatts.rtcandroid

import android.content.Context
import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Button
import org.webrtc.*

class RTCLoopbackActivity : AppCompatActivity() {

    private val rootEglBase: EglBase = EglBase.create()
    val iceServers = listOf(PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer())

    private val buttonRunPlanB: Button by lazy { findViewById(R.id.buttonRunPlanB) }
    private val buttonRunUnified: Button by lazy { findViewById(R.id.buttonRunUnified) }
    private val serverSurfaceViewRenderer: SurfaceViewRenderer by lazy { findViewById(R.id.serverSurfaceViewRenderer) }
    private val viewerSurfaceViewRenderer: SurfaceViewRenderer by lazy { findViewById(R.id.viewerSurfaceViewRenderer) }

    private val videoCapturer: VideoCapturer by lazy { getVideoCapturer(context = applicationContext) }
    private val peerConnectionFactory: PeerConnectionFactory by lazy { buildPeerConnectionFactory() }

    private lateinit var serverPeerConnection: PeerConnection
    private lateinit var viewerPeerConnection: PeerConnection

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_local_rtctest)

        buttonRunPlanB.setOnClickListener {
            runRTC(PeerConnection.SdpSemantics.PLAN_B)
            buttonRunPlanB.isEnabled = false
            buttonRunUnified.isEnabled = false
        }

        buttonRunUnified.setOnClickListener {
            runRTC(PeerConnection.SdpSemantics.UNIFIED_PLAN)
            buttonRunPlanB.isEnabled = false
            buttonRunUnified.isEnabled = false
        }
    }

    private fun runRTC(sdpSemantics: PeerConnection.SdpSemantics) {
        // Create Peer Connection Factory
        val rtcConfig = PeerConnection.RTCConfiguration(iceServers)
        rtcConfig.sdpSemantics = sdpSemantics

        // Create "server" PeerConnection
        serverPeerConnection = peerConnectionFactory.createPeerConnection(rtcConfig, object: PeerConnectionObserver() {
            override fun onIceCandidate(p0: IceCandidate?) {
                viewerPeerConnection.addIceCandidate(p0)
            }
        })!!
        initSurfaceViewRenderer(serverSurfaceViewRenderer)

        // Create "viewer" PeerConnection
        viewerPeerConnection = peerConnectionFactory.createPeerConnection(rtcConfig, object : PeerConnectionObserver() {
            override fun onIceCandidate(p0: IceCandidate?) {
                serverPeerConnection.addIceCandidate(p0)
            }
            override fun onAddStream(p0: MediaStream?) {
                // Called on PLAN_B only.
                p0?.videoTracks?.get(0)?.addSink(viewerSurfaceViewRenderer)
            }
        })!!
        initSurfaceViewRenderer(viewerSurfaceViewRenderer)

        // Start video on the serverPeerConnection.
        startVideoCapture(sdpSemantics, serverSurfaceViewRenderer, serverPeerConnection)

        val mediaConstraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
        }

        viewerPeerConnection.createOffer(object : AppSdpObserver(){
            override fun onCreateSuccess(p0: SessionDescription?) {
                viewerPeerConnection.setLocalDescription(object : AppSdpObserver(){}, p0)
                serverPeerConnection.setRemoteDescription(object : AppSdpObserver(){}, p0)
                serverPeerConnection.createAnswer(object: AppSdpObserver(){
                    override fun onCreateSuccess(p0: SessionDescription?) {
                        serverPeerConnection.setLocalDescription(object : AppSdpObserver(){}, p0)
                        viewerPeerConnection.setRemoteDescription(object: AppSdpObserver(){}, p0)
                    }
                }, mediaConstraints)
            }
        }, mediaConstraints)
    }

    override fun onStop() {
        super.onStop()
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

    open class AppSdpObserver() : SdpObserver {
        override fun onCreateSuccess(p0: SessionDescription?) {}
        override fun onSetSuccess() {}
        override fun onCreateFailure(p0: String?) {}
        override fun onSetFailure(p0: String?) {}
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

    private fun startVideoCapture(sdpSemantics: PeerConnection.SdpSemantics, surfaceViewRenderer: SurfaceViewRenderer, peerConnection: PeerConnection) {
        val videoSource = peerConnectionFactory.createVideoSource(false)
        val surfaceTextureHelper = SurfaceTextureHelper.create(Thread.currentThread().name, rootEglBase.eglBaseContext)
        videoCapturer.initialize(surfaceTextureHelper, surfaceViewRenderer.context, videoSource.capturerObserver)
        videoCapturer.startCapture(320, 240, 60)

        val videoTrack = peerConnectionFactory.createVideoTrack("Track", videoSource)
        videoTrack.addSink(surfaceViewRenderer)

        when (sdpSemantics) {
            PeerConnection.SdpSemantics.PLAN_B -> {
                val localStream = peerConnectionFactory.createLocalMediaStream("Stream")
                localStream.addTrack(videoTrack)
                peerConnection.addStream(localStream)
            }
            PeerConnection.SdpSemantics.UNIFIED_PLAN -> {
                val transceiver = peerConnection.addTransceiver(MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO, RtpTransceiver.RtpTransceiverInit(RtpTransceiver.RtpTransceiverDirection.SEND_ONLY))
                transceiver.sender.setTrack(videoTrack, true)
            }
        }
    }
}
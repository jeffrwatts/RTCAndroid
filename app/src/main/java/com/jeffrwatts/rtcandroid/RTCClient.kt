package com.jeffrwatts.rtcandroid

import android.content.Context
import android.util.Log
import org.webrtc.*
import java.lang.Exception
import java.lang.StringBuilder

class RTCClient (private val context: Context, private val sdpSemantics: PeerConnection.SdpSemantics) {
    companion object {
        const val TAG = "RTCClient"
        private const val LOCAL_TRACK_ID = "local_track"
        private const val LOCAL_STREAM_ID = "local_track"
    }
    private val rootEglBase: EglBase = EglBase.create()

    private var peerConnection: PeerConnection? = null
    private var peerConnectionFactory: PeerConnectionFactory
    private var videoCapturer: VideoCapturer? = null
    private var dataChannel: DataChannel? = null

    private fun getVideoCapturer(context: Context) =
        Camera2Enumerator(context).run {
            deviceNames.find {
                isFrontFacing(it)
            }?.let {
                createCapturer(it, null)
            } ?: throw IllegalStateException()
        }

    private fun buildPeerConnectionFactory(context: Context): PeerConnectionFactory {
        val options = PeerConnectionFactory.InitializationOptions.builder(context)
            .setEnableInternalTracer(true)
            .setFieldTrials("WebRTC-H264HighProfile/Enabled/")
            .createInitializationOptions()
        PeerConnectionFactory.initialize(options)

        return PeerConnectionFactory
            .builder()
            .setVideoDecoderFactory(DefaultVideoDecoderFactory(rootEglBase.eglBaseContext))
            .setVideoEncoderFactory(DefaultVideoEncoderFactory(rootEglBase.eglBaseContext, true, true))
            //.setOptions(PeerConnectionFactory.Options().apply {
            //    disableEncryption = true
            //    disableNetworkMonitor = true
            //} )
            .createPeerConnectionFactory()
    }

    init {
        peerConnectionFactory = buildPeerConnectionFactory(context)
    }

    fun createPeerConnection(observer: PeerConnection.Observer) : Boolean {
        val iceServers = listOf(PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer())
        try {
            val rtcConfig = PeerConnection.RTCConfiguration(iceServers)
            rtcConfig.sdpSemantics = sdpSemantics
            peerConnection = peerConnectionFactory.createPeerConnection(rtcConfig, observer)
        } catch (ex: Exception) {
            Log.e(TAG, "Failed to create Peer Connection", ex)
        }

        return peerConnection != null
    }

    fun initSurfaceView(view: SurfaceViewRenderer) = view.run {
        setMirror(true)
        setEnableHardwareScaler(true)
        init(rootEglBase.eglBaseContext, null)
    }

    fun startLocalVideoCapture(localVideoOutput: SurfaceViewRenderer): Boolean {
        var captureStarted = false
        peerConnection?.let { peer->
            videoCapturer = getVideoCapturer(context)

            videoCapturer?.let { capture->
                // Create a VideoSource.
                val localVideoSource = peerConnectionFactory.createVideoSource(false)

                // Initialize and start the video capture.
                val surfaceTextureHelper = SurfaceTextureHelper.create(Thread.currentThread().name, rootEglBase.eglBaseContext)
                capture.initialize(surfaceTextureHelper, localVideoOutput.context, localVideoSource.capturerObserver)
                capture.startCapture(320, 240, 60)

                // Create a Video Track for the Video Source.
                val localVideoTrack = peerConnectionFactory.createVideoTrack(LOCAL_TRACK_ID, localVideoSource)
                localVideoTrack.addSink(localVideoOutput)

                // Connect the video source to the PeerConnection.
                when (sdpSemantics) {
                    PeerConnection.SdpSemantics.PLAN_B -> {
                        val localStream = peerConnectionFactory.createLocalMediaStream(LOCAL_STREAM_ID)
                        localStream.addTrack(localVideoTrack)
                        peer.addStream(localStream)
                    }
                    PeerConnection.SdpSemantics.UNIFIED_PLAN -> {
                        peerConnection?.addTransceiver(localVideoTrack)
                    }
                }
                captureStarted = true
            }
        }
        return captureStarted
    }

    fun createOffer(sdpObserver: SdpObserver) {
        peerConnection?.let {
            val constraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            }

            dataChannel = it.createDataChannel("sendDataChannel", DataChannel.Init())

            it.createOffer(object : SdpObserver by sdpObserver {
                override fun onCreateSuccess(desc: SessionDescription?) {
                    it.setLocalDescription(object : SdpObserver {
                        override fun onSetFailure(p0: String?) {
                            Log.d(TAG, "setLocalDescrption: onSetFailure - ${p0}")
                        }

                        override fun onSetSuccess() {
                            Log.d(TAG, "setLocalDescription: onSetSuccess")
                        }

                        override fun onCreateSuccess(p0: SessionDescription?) {
                            Log.d(TAG, "setLocalDescription: onCreateSuccess")
                        }

                        override fun onCreateFailure(p0: String?) {
                            Log.d(TAG, "setLocationDescription: onCreateFailure - ${p0}")
                        }
                    }, desc)
                    sdpObserver.onCreateSuccess(desc)
                }
            }, constraints)
        }
    }

    fun createAnswer(sdpObserver: SdpObserver) {
        peerConnection?.let {
            val constraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            }

            it.createDataChannel("sendDataChannel", DataChannel.Init())

            it.createAnswer(object : SdpObserver by sdpObserver {
                override fun onCreateSuccess(p0: SessionDescription?) {
                    it.setLocalDescription(object : SdpObserver {
                        override fun onSetFailure(p0: String?) {
                        }

                        override fun onSetSuccess() {
                        }

                        override fun onCreateSuccess(p0: SessionDescription?) {
                        }

                        override fun onCreateFailure(p0: String?) {
                        }
                    }, p0)
                    sdpObserver.onCreateSuccess(p0)
                }
            }, constraints)
        }
    }

    fun onRemoteSessionReceived(sessionDescription: SessionDescription) {
        peerConnection?.setRemoteDescription(object : SdpObserver {
            override fun onSetFailure(p0: String?) {
                Log.d(TAG, "setRemoteDescription: onSetFailure - ${p0}")
            }

            override fun onSetSuccess() {
                Log.d(TAG, "setRemoteDescription: onSetSuccess")
            }

            override fun onCreateSuccess(p0: SessionDescription?) {
                Log.d(TAG, "setRemoteDescription: onSetSuccess")
            }

            override fun onCreateFailure(p0: String?) {
                Log.d(TAG, "setRemoteDescription: onCreateSuccess - ${p0}")
            }
        }, sessionDescription)
    }

    fun addIceCandidate(iceCandidate: IceCandidate?) {
        peerConnection?.addIceCandidate(iceCandidate)
    }

    fun sendData(buffer: DataChannel.Buffer): Boolean {
        var sentData = false
        dataChannel?.let {
            sentData = it.send(buffer)
        }
        return sentData
    }

    fun registerDataChannelObserver(dataChannelObserver: DataChannel.Observer) {
        dataChannel?.registerObserver(dataChannelObserver)
    }

    fun close () {
        dataChannel?.unregisterObserver()
        dataChannel?.close()
        videoCapturer?.stopCapture()
        peerConnection?.close()
    }
}
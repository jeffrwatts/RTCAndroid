package com.jeffrwatts.rtcandroid

import android.content.Context
import android.util.Log
import org.webrtc.*
import java.lang.Exception
import java.lang.StringBuilder

class RTCClient (private val context: Context) {
    companion object {
        const val TAG = "RTCClient"
        private const val LOCAL_TRACK_ID = "local_track"
        private const val LOCAL_STREAM_ID = "local_track"
    }
    private val rootEglBase: EglBase = EglBase.create()
    private val sdpSemantics = PeerConnection.SdpSemantics.PLAN_B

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
                dumpTransceivers("after startLocalVideoCapture")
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
                            dumpTransceivers("After createOffer: ")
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
                            dumpTransceivers("After createAnswer: ")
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
                dumpTransceivers("After setRemoteDescription: ")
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

    private fun dumpTransceivers(logPrefix: String) {
        // Crashes for PLANB.
        if (sdpSemantics == PeerConnection.SdpSemantics.UNIFIED_PLAN) {
            peerConnection?.transceivers?.forEach { rtpTransceiver ->
                Log.d(TAG, "$logPrefix===${dumpTransceiverData(rtpTransceiver)}")
            }
        }
    }

    private fun dumpMediaStreamTrack(mediaStreamTrack: MediaStreamTrack?): String {
        mediaStreamTrack?.let {
            val state: String = when(it.state()) {
                MediaStreamTrack.State.LIVE -> "LIVE"
                MediaStreamTrack.State.ENDED -> "ENDED"
                else -> "No State"
            }
            return "Track: Enabled: ${it.enabled()} / Kind: $it.kind() / State: $state"
        }
        return "No Track"
    }

    private fun dumpSender(sender: RtpSender): String {
        val id = "ID: ${sender.id()}"

        val codecs = StringBuilder("Codecs: ")
        sender.parameters.codecs.forEach {
            codecs.append(it.name)
            codecs.append("; ")
        }

        val encodings = StringBuilder("Encodings: ")
        sender.parameters.encodings.forEach {
            if (it.rid.isNullOrEmpty()) {
                encodings.append("No RID")
            } else {
                encodings.append(it.rid)
            }
            encodings.append("; ")
        }

        val degradationPreference: String = when (sender.parameters.degradationPreference) {
            RtpParameters.DegradationPreference.BALANCED -> "degradationPreference = BALANCED"
            RtpParameters.DegradationPreference.DISABLED -> "degradationPreference = DISABLED"
            RtpParameters.DegradationPreference.MAINTAIN_FRAMERATE -> "degradationPreference = MAINTAIN_FRAMERATE"
            RtpParameters.DegradationPreference.MAINTAIN_RESOLUTION -> "degradationPreference = MAINTAIN_RESOLUTION"
            else -> "degradationPreference = Unknown"
        }

        val track = dumpMediaStreamTrack(sender.track())
        return "Sender: \r\n\t\t$id\r\n\t\t$codecs\r\n\t\t$encodings\r\n\t\t$degradationPreference\r\n\t\t$track\r\n"
    }

    private fun dumpReceiver(receiver: RtpReceiver): String {
        val id = "ID: ${receiver.id()}"

        val codecs = StringBuilder("Codecs: ")
        receiver.parameters.codecs.forEach {
            codecs.append(it.name)
            codecs.append("; ")
        }

        val encodings = StringBuilder("Encodings: ")
        receiver.parameters.encodings.forEach {
            if (it.rid.isNullOrEmpty()) {
                encodings.append("No RID")
            } else {
                encodings.append(it.rid)
            }
            encodings.append("; ")
        }

        val degradationPreference: String = when (receiver.parameters.degradationPreference) {
            RtpParameters.DegradationPreference.BALANCED -> "degradationPreference = BALANCED"
            RtpParameters.DegradationPreference.DISABLED -> "degradationPreference = DISABLED"
            RtpParameters.DegradationPreference.MAINTAIN_FRAMERATE -> "degradationPreference = MAINTAIN_FRAMERATE"
            RtpParameters.DegradationPreference.MAINTAIN_RESOLUTION -> "degradationPreference = MAINTAIN_RESOLUTION"
            else -> "degradationPreference = Unknown"
        }

        val track = dumpMediaStreamTrack(receiver.track())
        return "Receiver: \r\n\t\t$id\r\n\t\t$codecs\r\n\t\t$encodings\r\n\t\t$degradationPreference\r\n\t\t$track\r\n"
    }

    fun dumpTransceiverData (rtpTransceiver: RtpTransceiver): String {
        val mid = "mid = $rtpTransceiver.mid"

        val mediaType: String = when (rtpTransceiver.mediaType) {
            MediaStreamTrack.MediaType.MEDIA_TYPE_AUDIO -> "mediaType = MEDIA_TYPE_AUDIO"
            MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO -> "mediaType = MEDIA_TYPE_VIDEO"
            else -> "mediaType = <unknown>"
        }

        val currentDirection: String = when(rtpTransceiver.currentDirection) {
            RtpTransceiver.RtpTransceiverDirection.INACTIVE -> "currentDirection = INACTIVE"
            RtpTransceiver.RtpTransceiverDirection.RECV_ONLY -> "currentDirection = RECV_ONLY"
            RtpTransceiver.RtpTransceiverDirection.SEND_ONLY -> "currentDirection = SEND_ONLY"
            RtpTransceiver.RtpTransceiverDirection.SEND_RECV -> "currentDirection = SEND_RECV"
            else -> "currentDirection = <null>"
        }

        val direction: String = when (rtpTransceiver.direction) {
            RtpTransceiver.RtpTransceiverDirection.INACTIVE -> "direction = INACTIVE"
            RtpTransceiver.RtpTransceiverDirection.RECV_ONLY -> "direction = RECV_ONLY"
            RtpTransceiver.RtpTransceiverDirection.SEND_ONLY -> "direction = SEND_ONLY"
            RtpTransceiver.RtpTransceiverDirection.SEND_RECV -> "direction = SEND_RECV"
            else -> "direction = <null>"
        }

        val isStopped = "isStopped = ${rtpTransceiver.isStopped}"

        val sender = dumpSender(rtpTransceiver.sender)
        val receiver = dumpReceiver(rtpTransceiver.receiver)

        return "Tranceiver:\r\n\t$mid\r\n\t$mediaType\r\n\t$direction\r\n\t$currentDirection\r\n\t$isStopped\r\n\t$sender\r\n\t$receiver"
    }

}
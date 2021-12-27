package com.jeffrwatts.rtcandroid

import org.webrtc.IceCandidate
import org.webrtc.SessionDescription

class SocketSignalingChannel : SignalingChannel {
    override fun connect(role: String, listener: SignalingChannelListener) {
        TODO("Not yet implemented")
    }

    override fun sendSessionDescription(
        sendToRole: String,
        localSessionDescription: SessionDescription?
    ) {
        TODO("Not yet implemented")
    }

    override fun sendIceCandidate(sendToRole: String, iceCandidate: IceCandidate?) {
        TODO("Not yet implemented")
    }

    override fun close() {
        TODO("Not yet implemented")
    }
}
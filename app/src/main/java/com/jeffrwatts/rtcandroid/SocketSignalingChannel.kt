package com.jeffrwatts.rtcandroid

import org.webrtc.IceCandidate
import org.webrtc.SessionDescription

class SocketSignalingChannel : SignalingChannel {
    override fun connect(role: String, listener: SignalingChannelListener) {
    }

    override fun sendSessionDescription(sendToRole: String,localSessionDescription: SessionDescription?) {
    }

    override fun sendIceCandidate(sendToRole: String, iceCandidate: IceCandidate?) {
    }

    override fun close() {
    }
}
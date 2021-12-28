package com.jeffrwatts.rtcandroid

import org.webrtc.IceCandidate
import org.webrtc.SessionDescription

class SocketSignalingChannel : SignalingChannel {
    override fun connect(listener: SignalingChannelListener) {
    }

    override fun sendSessionDescription(localSessionDescription: SessionDescription?) {
    }

    override fun sendIceCandidate(iceCandidate: IceCandidate?) {
    }

    override fun close() {
    }
}
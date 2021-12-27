package com.jeffrwatts.rtcandroid

import org.webrtc.IceCandidate
import org.webrtc.SessionDescription

interface SignalingChannel {
    fun connect (role: String, listener: SignalingChannelListener)
    fun sendSessionDescription(sendToRole: String, localSessionDescription: SessionDescription?)
    fun sendIceCandidate(sendToRole: String, iceCandidate: IceCandidate?)
    fun close()
}
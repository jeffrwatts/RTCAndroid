package com.jeffrwatts.rtcandroid

import org.webrtc.IceCandidate
import org.webrtc.SessionDescription

interface SignalingChannel {
    fun connect (listener: SignalingChannelListener)
    fun sendSessionDescription(localSessionDescription: SessionDescription?)
    fun sendIceCandidate(iceCandidate: IceCandidate?)
    fun close()
}
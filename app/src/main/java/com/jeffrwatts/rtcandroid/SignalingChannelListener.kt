package com.jeffrwatts.rtcandroid

import org.webrtc.IceCandidate
import org.webrtc.SessionDescription
import java.lang.Exception

interface SignalingChannelListener {
    fun onConnectionEstablished()
    fun onError(e: Exception)
    fun onOfferReceived(description: SessionDescription)
    fun onAnswerReceived(description: SessionDescription)
    fun onIceCandidateReceived(iceCandidate: IceCandidate)
}
package com.jeffrwatts.rtcandroid

import android.util.Log
import org.webrtc.*
import java.lang.StringBuilder

object RTCUtils {
    const val TAG = "RTCUtils"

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

        val streams = StringBuilder("Streams: ")
        sender.streams.forEach {
            streams.append((it))
            streams.append("; ")
        }

        val degradationPreference: String = when (sender.parameters.degradationPreference) {
            RtpParameters.DegradationPreference.BALANCED -> "degradationPreference = BALANCED"
            RtpParameters.DegradationPreference.DISABLED -> "degradationPreference = DISABLED"
            RtpParameters.DegradationPreference.MAINTAIN_FRAMERATE -> "degradationPreference = MAINTAIN_FRAMERATE"
            RtpParameters.DegradationPreference.MAINTAIN_RESOLUTION -> "degradationPreference = MAINTAIN_RESOLUTION"
            else -> "degradationPreference = Unknown"
        }

        val track = dumpMediaStreamTrack(sender.track())
        return "Sender: \r\n\t\t$id\r\n\t\t$codecs\r\n\t\t$encodings\r\n\t\t$degradationPreference\r\n\t\t$track\r\n\t\t$streams"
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
            else -> {"currentDirection = <null>"}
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
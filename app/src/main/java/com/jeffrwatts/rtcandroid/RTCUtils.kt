package com.jeffrwatts.rtcandroid

import android.util.Log
import org.webrtc.*
import java.lang.StringBuilder

object RTCUtils {
    const val TAG = "RTCUtils"

    fun SignalingStateToString (signalingState: PeerConnection.SignalingState?) : String {
        return when (signalingState) {
            PeerConnection.SignalingState.CLOSED -> "CLOSED"
            PeerConnection.SignalingState.HAVE_LOCAL_OFFER -> "HAVE_LOCAL_OFFER"
            PeerConnection.SignalingState.HAVE_LOCAL_PRANSWER -> "HAVE_LOCAL_PRANSWER"
            PeerConnection.SignalingState.HAVE_REMOTE_OFFER -> "HAVE_REMOTE_OFFER"
            PeerConnection.SignalingState.HAVE_REMOTE_PRANSWER -> "HAVE_REMOTE_PRANSWER"
            PeerConnection.SignalingState.STABLE -> "STABLE"
            null -> "<null>"
            else -> "UNKNOWN"
        }
    }

    fun IceConnectionStateToString( iceConnectionState: PeerConnection.IceConnectionState?) : String {
        return when (iceConnectionState) {
            PeerConnection.IceConnectionState.CHECKING -> "CHECKING"
            PeerConnection.IceConnectionState.COMPLETED -> "COMPLETED"
            PeerConnection.IceConnectionState.CLOSED -> "CLOSED"
            PeerConnection.IceConnectionState.CONNECTED -> "CONNECTED"
            PeerConnection.IceConnectionState.DISCONNECTED -> "DISCONNECTED"
            PeerConnection.IceConnectionState.FAILED -> "IFAILED"
            PeerConnection.IceConnectionState.NEW -> "NEW"
            null -> "<null>"
            else -> "UNKNOWN"
        }
    }

    fun IceGatheringStateToString (iceGatheringState: PeerConnection.IceGatheringState?) : String {
        return when (iceGatheringState) {
            PeerConnection.IceGatheringState.COMPLETE -> "COMPLETE"
            PeerConnection.IceGatheringState.GATHERING -> "GATHERING"
            PeerConnection.IceGatheringState.NEW -> "NEW"
            null -> "<null>"
            else -> "UNKNOWN"
        }
    }

    fun MediaStreamTrackToString(mediaStreamTrack: MediaStreamTrack?): String {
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

    fun RtpSenderToString(sender: RtpSender): String {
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

        val track = MediaStreamTrackToString(sender.track())
        return "Sender: \r\n\t\t$id\r\n\t\t$codecs\r\n\t\t$encodings\r\n\t\t$degradationPreference\r\n\t\t$track\r\n\t\t$streams"
    }

    fun RtpReceiverToString(receiver: RtpReceiver): String {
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

        val track = MediaStreamTrackToString(receiver.track())
        return "Receiver: \r\n\t\t$id\r\n\t\t$codecs\r\n\t\t$encodings\r\n\t\t$degradationPreference\r\n\t\t$track\r\n"
    }

    fun RtpTransceiverToString (rtpTransceiver: RtpTransceiver): String {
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

        val sender = RtpSenderToString(rtpTransceiver.sender)
        val receiver = RtpReceiverToString(rtpTransceiver.receiver)

        return "Tranceiver:\r\n\t$mid\r\n\t$mediaType\r\n\t$direction\r\n\t$currentDirection\r\n\t$isStopped\r\n\t$sender\r\n\t$receiver"
    }

    fun DataChannelStateToString(dataChannelState: DataChannel.State): String {
        return when (dataChannelState) {
            DataChannel.State.CONNECTING -> "CONNECTING"
            DataChannel.State.OPEN -> "OPEN"
            DataChannel.State.CLOSING -> "CLOSING"
            DataChannel.State.CLOSED -> "CLOSED"
            else -> "Unknown"
        }
    }

    fun DataChannelToString(dataChannel: DataChannel?):String {
        dataChannel?.let {
            val id = "id = ${it.id()}"
            val label = "label = ${it.label()}"
            val state = "state = ${it.state()}"

            return "DataChannel: $id; $label; $state"
        }
        return "DataChannel is <null>"
    }
}
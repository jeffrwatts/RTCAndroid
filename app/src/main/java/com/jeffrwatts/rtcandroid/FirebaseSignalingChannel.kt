package com.jeffrwatts.rtcandroid

import android.util.Log
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.webrtc.IceCandidate
import org.webrtc.SessionDescription

class FirebaseSignalingChannel (private val role: String)
    : SignalingChannel,
    CoroutineScope {

     companion object {
         const val TAG = "SignalingChannel"
     }


    private val db = Firebase.firestore
    private val job = Job()
    override val coroutineContext = Dispatchers.IO + job

    private var listener: SignalingChannelListener? = null

    private fun connect() = launch {
        db.enableNetwork().addOnSuccessListener {
            listener?.onConnectionEstablished()
        }

        db.collection("sessions")
            .document(role)
            .addSnapshotListener { snapshot, e ->
                e?.let {
                    Log.e(TAG, "Snapshot Listener Exception", it)
                }

                snapshot?.let { snap->
                    if (!snap.metadata.isFromCache) {
                        snap.data?.let {
                            if (it.containsKey("type")) {
                                val type = it.getOrDefault("type", "").toString()
                                val description = it.getOrDefault("description", "").toString()
                                if (type == "OFFER" && description.isNotEmpty()) {
                                    listener?.onOfferReceived(SessionDescription(SessionDescription.Type.OFFER,description))
                                } else if (type == "ANSWER" && description.isNotEmpty()) {
                                    listener?.onAnswerReceived(SessionDescription(SessionDescription.Type.ANSWER, description))
                                }
                            }
                        }
                    }
                }
            }
        db.collection("sessions").document(role)
            .collection("candidates")
            .addSnapshotListener { snapshot, e ->
                e?.let {
                    Log.e(TAG, "Snapshot Listener Exception", it)
                }

                snapshot?.let { snap->
                    if (!snap.metadata.isFromCache) {
                        snap.documentChanges.forEach {
                            val data = it.document.data
                            if (it.type == DocumentChange.Type.ADDED) {
                                listener?.onIceCandidateReceived(IceCandidate(data["sdpMid"].toString(),
                                    Math.toIntExact(data["sdpMLineIndex"] as Long),
                                    data["sdpCandidate"].toString()))
                            }
                        }
                    }
                }
            }
    }

    override fun connect(listener: SignalingChannelListener) {
        this.listener = listener
        connect()
    }

    override fun sendSessionDescription(localSessionDescription: SessionDescription?) {
        val sendToRole = if (role.contentEquals("camera")) "viewer" else "camera"
        localSessionDescription?.let {
            db.collection("sessions")
                .document(sendToRole)
                .set(it)
        }
    }

    override fun sendIceCandidate(iceCandidate: IceCandidate?) {
        iceCandidate?.let {
            val candidateConstant = hashMapOf(
                "serverUrl" to iceCandidate.serverUrl,
                "sdpMid" to iceCandidate.sdpMid,
                "sdpMLineIndex" to iceCandidate.sdpMLineIndex,
                "sdpCandidate" to iceCandidate.sdp
            )

            val sendToRole = if (role.contentEquals("camera")) "viewer" else "camera"
            db.collection("sessions")
                .document(sendToRole).collection("candidates")
                .document()
                .set(candidateConstant as Map<String, Any>)
        }
    }

    override fun close() {
        job.complete()
    }
}

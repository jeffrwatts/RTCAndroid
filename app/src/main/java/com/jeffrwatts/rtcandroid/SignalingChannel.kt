package com.jeffrwatts.rtcandroid

import android.util.Log
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.webrtc.SessionDescription

class SignalingChannel (private val sessionID: String, private val listener: SignalingClientListener)
    : CoroutineScope {

     companion object {
         const val TAG = "SignalingChannel"
     }
    private val job = Job()
    override val coroutineContext = Dispatchers.IO + job

    val db = Firebase.firestore

    init {
        connect()
    }

    private fun connect() = launch {
        db.enableNetwork().addOnSuccessListener {
            listener.onConnectionEstablished()
        }

        db.collection("sessions")
            .document(sessionID)
            .addSnapshotListener { snapshot, e ->
                val data = snapshot?.data
                Log.d(TAG, "Got Data")
            }
    }

    fun destroy() {
        job.complete()
    }
}
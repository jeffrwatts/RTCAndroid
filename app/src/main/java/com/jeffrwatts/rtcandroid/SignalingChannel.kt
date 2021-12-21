package com.jeffrwatts.rtcandroid

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class SignalingChannel (private val listener: SignalingClientListener)
    : CoroutineScope {
    private val job = Job()
    override val coroutineContext = Dispatchers.IO + job

    init {
        connect()
    }

    private fun connect() = launch {
        listener.onConnectionEstablished()
    }

    fun destroy() {
        job.complete()
    }
}
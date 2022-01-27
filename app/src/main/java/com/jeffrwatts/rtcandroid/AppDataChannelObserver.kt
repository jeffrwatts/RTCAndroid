package com.jeffrwatts.rtcandroid

import android.util.Log
import org.webrtc.DataChannel
import java.lang.ref.WeakReference

open class AppDataChannelObserver (): DataChannel.Observer {
    override fun onBufferedAmountChange(p0: Long) {
    }

    override fun onStateChange() {
    }

    override fun onMessage(p0: DataChannel.Buffer?) {
    }
}
package com.jeffrwatts.rtcandroid

import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoFrame
import org.webrtc.VideoSink

class VideoSyncWrapper (private val surfaceViewRenderer: SurfaceViewRenderer) : VideoSink {
    override fun onFrame(p0: VideoFrame?) {
        surfaceViewRenderer.onFrame(p0)
    }
}
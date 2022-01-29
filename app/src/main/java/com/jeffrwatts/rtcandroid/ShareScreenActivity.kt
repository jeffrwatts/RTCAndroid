package com.jeffrwatts.rtcandroid

import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.os.Handler
import android.util.Log
import android.widget.Button
import org.webrtc.ScreenCapturerAndroid
import java.lang.Exception

class ShareScreenActivity : AppCompatActivity() {
    companion object {
        private const val TAG = "ShareScreenActivity"
        private const val CAPTURE_PERMISSION_REQUEST_CODE = 1
    }

    private var screenCapturer: ScreenCapturerAndroid? = null
    private val mediaProjectionManager by lazy { getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_share_screen)

        findViewById<Button>(R.id.buttonShareScreen).setOnClickListener {
            shareScreen()
        }
    }

    fun shareScreen() {
        startActivityForResult(mediaProjectionManager.createScreenCaptureIntent(), CAPTURE_PERMISSION_REQUEST_CODE)
    }

    fun startCapture(data: Intent) {
        try {
            screenCapturer = ScreenCapturerAndroid(intent, object : MediaProjection.Callback() {
                override fun onStop() {
                    // When screen sharing stopped
                }
            })

            screenCapturer?.startCapture(320, 240, 30)
        } catch (e: Exception) {
            Log.e(TAG, "Exception", e)
        }
    }

    fun stopCapture() {

    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == CAPTURE_PERMISSION_REQUEST_CODE) {
            data?.let {
                startCapture(it)
            };
        }
    }
}
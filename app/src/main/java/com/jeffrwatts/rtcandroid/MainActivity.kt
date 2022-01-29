package com.jeffrwatts.rtcandroid

import android.content.Intent
import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.widget.Button
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.engine.cio.*
import io.ktor.client.request.*
import io.ktor.client.response.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.util.*
import kotlinx.coroutines.*
import net.openid.appauth.*


@ExperimentalCoroutinesApi
class MainActivity : AppCompatActivity() {
    // If receiving an empty device list, go to https://nestservices.google.com/partnerconnections and enable the devices.

    companion object {
        private val TAG = "MainActivity"
    }

    val buttonShareCamera: Button by lazy { findViewById(R.id.buttonShareCamera) }
    val buttonShareScreen: Button by lazy { findViewById(R.id.buttonShareScreen) }
    val buttonViewCamera: Button by lazy { findViewById(R.id.buttonViewCamera) }
    val buttonLoopBackTest: Button by lazy { findViewById(R.id.buttonLoopBackTest) }
    val buttonNestDevices: Button by lazy { findViewById(R.id.buttonNestDevices) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        buttonShareCamera.setOnClickListener { launchActivity(ServeCameraActivity::class.java) }
        buttonShareScreen.setOnClickListener { launchActivity(ShareScreenActivity::class.java) }
        buttonLoopBackTest.setOnClickListener { launchActivity(RTCLoopbackActivity::class.java) }
        buttonNestDevices.setOnClickListener { launchActivity(NestDeviceActivity::class.java) }

        buttonViewCamera.setOnClickListener {
            val intent = Intent(this, ViewCameraActivity::class.java)
            intent.putExtra(Constants.extra_device_friendly_name, "Remote Android Camera")
            startActivity(intent)
        }
    }

    private fun launchActivity(klass: Class<*>) {
        val intent = Intent(this, klass)
        startActivity(intent)
    }
}
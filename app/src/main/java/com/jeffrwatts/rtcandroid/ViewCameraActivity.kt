package com.jeffrwatts.rtcandroid

import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.widget.Toast

class ViewCameraActivity : AppCompatActivity() {
    companion object {
        const val extra_device_name = "device_name"
    }

    private var device_name: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_view_camera)

        device_name = intent.getStringExtra(extra_device_name)

        if (device_name.isNullOrEmpty()) {
            Toast.makeText(this, "No device_name", Toast.LENGTH_LONG).show()
        } else {
            Toast.makeText(this, device_name, Toast.LENGTH_LONG).show()
        }
    }
}
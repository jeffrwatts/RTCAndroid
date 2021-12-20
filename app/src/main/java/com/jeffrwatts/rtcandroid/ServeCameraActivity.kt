package com.jeffrwatts.rtcandroid

import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.widget.Button
import android.widget.Toast

class ServeCameraActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_serve_camera)

        val buttonStartCapture = findViewById<Button>(R.id.buttonStartCapture)
        buttonStartCapture.setOnClickListener {
            Toast.makeText(this, "Start Capture", Toast.LENGTH_LONG).show()
        }

        val buttonEndCapture = findViewById<Button>(R.id.buttonEndCapture)
        buttonEndCapture.setOnClickListener {
            Toast.makeText(this, "End Capture", Toast.LENGTH_LONG).show()
        }
    }
}
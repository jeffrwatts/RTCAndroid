package com.jeffrwatts.rtcandroid

import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.widget.Button
import android.widget.Toast

class ViewCameraActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_view_camera)

        val buttonCreateOffer = findViewById<Button>(R.id.buttonCreateOffer)
        buttonCreateOffer.setOnClickListener {
            Toast.makeText(this, "Create Offer", Toast.LENGTH_LONG).show()
        }

        val buttonSendOffer = findViewById<Button>(R.id.buttonSendOffer)
        buttonSendOffer.setOnClickListener {
            Toast.makeText(this, "Send Offer", Toast.LENGTH_LONG).show()
        }
    }
}
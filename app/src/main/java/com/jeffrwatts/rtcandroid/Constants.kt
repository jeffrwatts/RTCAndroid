package com.jeffrwatts.rtcandroid

class Constants {
    companion object {
        const val client_id = "67560264180-kq2e2fpddcu8j7cf7miccf9bjefnp0g5.apps.googleusercontent.com"
        const val redirect_uri = "com.googleusercontent.apps.67560264180-kq2e2fpddcu8j7cf7miccf9bjefnp0g5:/oauth2redirect"
        const val authorization_scope = "openid email profile https://www.googleapis.com/auth/sdm.service"
        const val discovery_uri = "https://accounts.google.com/"

        const val sdm_endpoint = "https://smartdevicemanagement.googleapis.com/v1"
        const val sdm_projectid = "188154b5-edbd-4c2f-bc71-4b92c2226ab9"

        const val extra_device_name = "device_name"
        const val extra_device_friendly_name = "device_friendly_name"
        const val extra_device_video_width = "device_video_width"
        const val extra_device_video_height = "device_video_height"

        const val camera_data_channel = "camera_data_channel"
        const val viewer_data_channel = "viewer_data_channel"
    }
}
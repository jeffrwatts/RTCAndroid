package com.jeffrwatts.rtcandroid

data class ErrorData (val code: Int, val message: String, val status: String )

data class Error (val error: Error)

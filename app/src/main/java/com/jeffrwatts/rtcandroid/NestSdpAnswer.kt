package com.jeffrwatts.rtcandroid

data class NestSdpAnswer(val answerSdp: String,
                         val expiresAt: String,
                         val medaSessionId: String)

data class NestSdpAnswerResponse (val results: NestSdpAnswer)

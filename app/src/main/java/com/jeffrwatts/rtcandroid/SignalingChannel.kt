package com.jeffrwatts.rtcandroid

import com.google.gson.Gson
import com.google.gson.JsonObject
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.features.json.*
import io.ktor.client.features.websocket.*
import io.ktor.http.cio.websocket.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.ConflatedBroadcastChannel
import org.webrtc.IceCandidate
import org.webrtc.SessionDescription

@ExperimentalCoroutinesApi
class SignalingChannel() : CoroutineScope {
    companion object {
        private const val HOST_ADDRESS = "ktor-signaling-server.herokuapp.com" // "Local testing: 192.168.86.31"
    }

    var onConnectionEstablished: () -> Unit = {}
    var onIceCandidateReceived: (IceCandidate) -> Unit = {}
    var onOfferReceived: (SessionDescription) -> Unit = {}
    var onAnswerReceived: (SessionDescription) -> Unit = {}
    var onError: (Exception) -> Unit = {}

    private val job = Job()
    override val coroutineContext = Dispatchers.IO + job
    private val gson = Gson()

    private val sendChannel = ConflatedBroadcastChannel<String>()

    private val client = HttpClient(CIO) {
        install(WebSockets)
        install(JsonFeature) {
            serializer = GsonSerializer()
        }
    }

    fun connect() = launch {
        try {
            client.ws(host = HOST_ADDRESS, path = "/connect") {
                onConnectionEstablished()
                val sendData = sendChannel.openSubscription()
                try {
                    while (true) {
                        sendData.tryReceive().getOrNull()?.let {
                            outgoing.send(Frame.Text(it))
                        }
                        incoming.tryReceive().getOrNull()?.let { frame ->
                            if (frame is Frame.Text) {
                                val data = frame.readText()
                                val jsonObject = gson.fromJson(data, JsonObject::class.java)
                                withContext(Dispatchers.Main) {
                                    if (jsonObject.has("serverUrl")) {
                                        onIceCandidateReceived(gson.fromJson(jsonObject, IceCandidate::class.java))
                                    } else if (jsonObject.has("type") && jsonObject.get("type").asString == "OFFER") {
                                        onOfferReceived(gson.fromJson(jsonObject, SessionDescription::class.java))
                                    } else if (jsonObject.has("type") && jsonObject.get("type").asString == "ANSWER") {
                                        onAnswerReceived(gson.fromJson(jsonObject, SessionDescription::class.java))
                                    }
                                }
                            }
                        }
                    }
                }
                catch (e: Exception) {
                    onError(e)
                }
            }
        }
        catch (e: Exception) {
            onError(e)
        }
    }

    fun sendSessionDescription(localSessionDescription: SessionDescription?) {
        runBlocking {
            sendChannel.send(gson.toJson(localSessionDescription))
        }
    }

    fun sendIceCandidate(iceCandidate: IceCandidate?) {
        runBlocking {
            sendChannel.send(gson.toJson(iceCandidate))
        }
    }

    fun close() {
    }
}
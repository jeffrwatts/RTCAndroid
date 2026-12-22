# RTCAndroid

An Android app for learning WebRTC: stream one phone's camera or screen to another phone, and
view Google Nest cameras live through Google's Smart Device Management API.

I wrote this by hand from December 2021 to February 2022, before AI coding assistants, using
Google's WebRTC library for Android directly. It led to
[kmmwebrtc](https://github.com/jeffrwatts/kmmwebrtc), the same idea across Android and iOS in
Kotlin Multiplatform, and it uses
[ktor-signaling-server](https://github.com/jeffrwatts/ktor-signaling-server) for signaling.

## What it does

- **Share camera / view camera:** one phone serves its camera, another connects and watches.
  Audio and a data channel are supported.
- **Share screen:** streams the phone's screen using Android's MediaProjection.
- **Nest cameras:** signs in with Google (OAuth through AppAuth), lists the Nest cameras on the
  account, and opens a live WebRTC stream from the one you pick.
- **Loopback test:** both ends of a call on one device, with no network, to debug the media
  path on its own.
- **Connection state UI:** shows each stage of the connection, with debug dumps of the
  transceiver state.

## How it's built

| Part | Notes |
|------|-------|
| `RTCClient` | Wraps the WebRTC `PeerConnection`: offers, answers, ICE candidates, tracks, data channels. SDP semantics is a setting, so Plan B and Unified Plan could be compared. |
| `SignalingChannel` | WebSocket signaling to a small Ktor server, using Kotlin coroutines. It replaced an earlier Firestore version behind the same interface. |
| `AuthStateManager` | Google sign-in and token refresh for the Nest API. |
| `NestDeviceViewModel` | Lists the Nest cameras and survives configuration changes. |
| Activities | Serve camera, view camera, share screen, Nest devices, loopback. |

Libraries: Google WebRTC for Android, Ktor client, AppAuth, AndroidX lifecycle, and Kotlin
coroutines.

## Problems worked through

- **Moving from Plan B to Unified Plan.** Plan B was deprecated, but switching to Unified Plan
  produced no video. I built the loopback test to isolate the problem without a network,
  got Unified Plan working there, then made it the default.
- **Swappable signaling.** Signaling sits behind one interface, so Firestore could be swapped
  for WebSockets without changing the call code.

## Status

A learning project, left once it reached its goals. The signaling server it points to is no
longer hosted. To run it, deploy ktor-signaling-server yourself and update the host in
`SignalingChannel.kt`, and register your own Firebase project and Google Device Access project.

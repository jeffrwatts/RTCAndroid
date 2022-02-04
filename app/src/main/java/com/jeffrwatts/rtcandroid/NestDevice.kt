package com.jeffrwatts.rtcandroid

import com.google.gson.annotations.SerializedName

data class DeviceInfoTrait (val customName: String)

data class Resolution (val width: Int, val height: Int)

data class CameraLiveStreamTrait (val maxVideoResolution: Resolution,
                                  val videoCodecs: List<String>,
                                  val audioCodecs: List<String>,
                                  val supportedProtocols: List<String>)

data class CameraImageTrait (val maxImageResolution: Resolution)

data class Parent (val parent: String, val displayName: String)

data class Traits (@SerializedName(value="sdm.devices.traits.Info") val deviceInfoTrait: DeviceInfoTrait,
                   @SerializedName(value="sdm.devices.traits.CameraLiveStream") val cameraLiveStreamTrait: CameraLiveStreamTrait,
                   @SerializedName(value="sdm.devices.traits.CameraImage") val cameraImageTrait: CameraImageTrait)

data class NestDevice(val name:String,
                  val type: String,
                  val assignee: String,
                  val traits: Traits,
                  val parentRelations: List<Parent>)

data class  NestDevices (val devices: List<NestDevice>)

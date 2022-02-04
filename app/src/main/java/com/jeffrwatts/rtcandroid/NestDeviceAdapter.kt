package com.jeffrwatts.rtcandroid

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import kotlin.text.StringBuilder

class NestDeviceAdapter (private val onClick: (NestDevice)->Unit)
    : ListAdapter<NestDevice, NestDeviceAdapter.NestDeviceViewHolder> (NestDeviceDiffCallback)
{
    class NestDeviceViewHolder(itemView: View, val onClick: (NestDevice) -> Unit) : RecyclerView.ViewHolder(itemView) {
        companion object {
            const val typeCAMERA = "sdm.devices.types.CAMERA"
            const val typeDOORBELL = "sdm.devices.types.DOORBELL"
        }

        private val imageViewDevice: ImageView = itemView.findViewById(R.id.imageViewDevice)
        private val textViewDeviceName: TextView = itemView.findViewById(R.id.textViewDeviceName)
        private val textViewAudioCodecs: TextView = itemView.findViewById(R.id.textViewAudioCodecs)
        private val textViewVideoCodecs: TextView = itemView.findViewById(R.id.textViewVideoCodecs)
        private val textViewSupportedProtocols: TextView = itemView.findViewById(R.id.textViewSupportedProtocols)
        private val textViewMaxVideoResolution: TextView = itemView.findViewById(R.id.textViewMaxVideoResolution)

        private fun listToString(list: List<String>): String {
            val string = StringBuilder()
            val first = true
            list.forEach {
                if (!first) {
                    string.append("; ")
                }
                string.append(it)
            }
            return string.toString()
        }

        private fun resolutionToString(resolution: Resolution): String {
            return "${resolution.width} x ${resolution.height}"
        }

        fun bind(device: NestDevice) {
            if ( device.type.contentEquals(typeCAMERA)) {
                imageViewDevice.setImageResource(R.drawable.nest_cam_outdoor)
            } else if (device.type.contentEquals(typeDOORBELL)) {
                imageViewDevice.setImageResource(R.drawable.nest_doorbell)
            }

            textViewDeviceName.text = device.traits.deviceInfoTrait.customName
            textViewAudioCodecs.text = listToString(device.traits.cameraLiveStreamTrait.audioCodecs)
            textViewVideoCodecs.text = listToString(device.traits.cameraLiveStreamTrait.videoCodecs)
            textViewSupportedProtocols.text = listToString(device.traits.cameraLiveStreamTrait.supportedProtocols)
            textViewMaxVideoResolution.text = resolutionToString(device.traits.cameraLiveStreamTrait.maxVideoResolution)

            itemView.setOnClickListener {
                onClick(device)
            }
        }
    }

    object NestDeviceDiffCallback : DiffUtil.ItemCallback<NestDevice>() {
        override fun areItemsTheSame(oldItem: NestDevice, newItem: NestDevice): Boolean {
            val areItemsTheSame = oldItem.name == newItem.name
            return areItemsTheSame
        }

        override fun areContentsTheSame(oldItem: NestDevice, newItem: NestDevice): Boolean {
            val areContentsTheSame = oldItem == newItem
            return areContentsTheSame
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): NestDeviceViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_nest_device, parent, false)
        return NestDeviceViewHolder(view, onClick)
    }

    override fun onBindViewHolder(holder: NestDeviceViewHolder, position: Int) {
        val device = getItem(position)
        holder.bind(device)
    }
}
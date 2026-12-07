package com.uvindu.linroid.network

import org.json.JSONArray
import org.json.JSONObject

data class NetworkPacket(
    val id: Long = System.currentTimeMillis(),
    val type: String,
    val body: JSONObject = JSONObject(),
    val payloadSize: Long? = null,
    val payloadTransferInfo: JSONObject? = null
) {
    // kde connect communicate with json object using this function convert the json payload to String
    fun toJsonLine(): String {
        val json = JSONObject().apply {
            put("id", id)
            put("type", type)
            put("body", body)
            if (payloadSize != null)
                put("payloadSize", payloadSize)
            if (payloadTransferInfo != null)
                put("payloadTransferInfo", payloadTransferInfo)
        }
        return json.toString() + "\n"
    }

    companion object {
        const val TYPE_IDENTITY = "kdeconnect.identity"
        const val TYPE_PAIR = "kdeconnect.pair"
        const val TYPE_PING = "kdeconnect.ping"
        const val TYPE_BATTERY = "kdeconnect.battery"
        const val TYPE_BATTERY_REQUEST = "kdeconnect.battery.request"
        const val TYPE_CLIPBOARD = "kdeconnect.clipboard"
        const val TYPE_CLIPBOARD_CONNECT = "kdeconnect.clipboard.connect"
        const val TYPE_SHARE_REQUEST = "kdeconnect.share.request"
        const val TYPE_RUNCOMMAND = "kdeconnect.runcommand"
        const val TYPE_RUNCOMMAND_REQUEST = "kdeconnect.runcommand.request"
        const val TYPE_MOUSEPAD_REQUEST = "kdeconnect.mousepad.request"
        const val TYPE_MPRIS = "kdeconnect.mpris"
        const val TYPE_MPRIS_REQUEST = "kdeconnect.mpris.request"
        const val TYPE_SYSTEMVOLUME = "kdeconnect.systemvolume"
        const val TYPE_SYSTEMVOLUME_REQUEST = "kdeconnect.systemvolume.request"
        const val TYPE_FINDMYPHONE_REQUEST = "kdeconnect.findmyphone.request"
        const val TYPE_NOTIFICATION = "kdeconnect.notification"
        const val TYPE_NOTIFICATION_REQUEST = "kdeconnect.notification.request"

        fun fromJson(line: String): NetworkPacket? {
            return try {
                val json = JSONObject(line.trim())
                val type = json.optString("type", "")
                if (type.isEmpty()) return null
                NetworkPacket(
                    id = json.optLong("id", System.currentTimeMillis()),
                    type = type,
                    body = json.optJSONObject("body") ?: JSONObject(),
                    payloadSize = if (json.has("payloadSize")) json.getLong("payloadSize") else null,
                    payloadTransferInfo = json.optJSONObject("payloadTransferInfo")
                )
            } catch (_: Exception) {
                null
            }
        }

        fun jsonArrayOf(items: List<String>): JSONArray = JSONArray(items)
    }
}

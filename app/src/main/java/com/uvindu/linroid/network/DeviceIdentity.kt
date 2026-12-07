package com.uvindu.linroid.network

import android.content.Context
import android.os.Build
import android.provider.Settings
import java.util.UUID
import androidx.core.content.edit
import org.json.JSONObject

object DeviceIdentity{
    private const val PREFS_NAME = "linroid_identity"
    private const val KEY_DEVICE_ID =  "device_id"
    const val PROTOCOL_VERSION = 7
    const val DEFAULT_PORT = 1716

    private val incomingCapabilities = listOf(
        NetworkPacket.TYPE_PING,
        NetworkPacket.TYPE_CLIPBOARD,
        NetworkPacket.TYPE_CLIPBOARD_CONNECT,
        NetworkPacket.TYPE_BATTERY,
        NetworkPacket.TYPE_RUNCOMMAND,
        NetworkPacket.TYPE_MPRIS,
        NetworkPacket.TYPE_SYSTEMVOLUME,
        NetworkPacket.TYPE_SHARE_REQUEST,
        NetworkPacket.TYPE_FINDMYPHONE_REQUEST,
        NetworkPacket.TYPE_NOTIFICATION_REQUEST
    )

    private val outgoingCapabilities = listOf(
        NetworkPacket.TYPE_PING,
        NetworkPacket.TYPE_CLIPBOARD,
        NetworkPacket.TYPE_CLIPBOARD_CONNECT,
        NetworkPacket.TYPE_BATTERY_REQUEST,
        NetworkPacket.TYPE_RUNCOMMAND_REQUEST,
        NetworkPacket.TYPE_MOUSEPAD_REQUEST,
        NetworkPacket.TYPE_MPRIS_REQUEST,
        NetworkPacket.TYPE_SYSTEMVOLUME_REQUEST,
        NetworkPacket.TYPE_SHARE_REQUEST,
        NetworkPacket.TYPE_FINDMYPHONE_REQUEST,
        NetworkPacket.TYPE_NOTIFICATION
    )

    fun getDeviceId(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getString(KEY_DEVICE_ID, null)
        if (!existing.isNullOrBlank())
            return existing

        val generated = UUID.randomUUID().toString().replace("-", "_")
        prefs.edit { putString(KEY_DEVICE_ID, generated) }

        return generated
    }

    fun getDeviceName(context: Context): String {
        val systemName = Settings.Global.getString(
            context.contentResolver,
            Settings.Global.DEVICE_NAME
        )
        return systemName?.takeIf { it.isNotBlank() }
            ?: Build.MODEL?.takeIf { it.isNotBlank() }
            ?: "Linroid"
    }

    fun buildIdentityPacket(
        context: Context,
        tcpPort: Int = DEFAULT_PORT
    ): NetworkPacket {
        val body = JSONObject().apply {
            put("deviceId", getDeviceId(context))
            put("deviceName", getDeviceName(context))
            put("deviceType", "phone")
            put("protocolVersion", PROTOCOL_VERSION)
            put("tcpPort", tcpPort)
            put("incomingCapabilities", NetworkPacket.jsonArrayOf(incomingCapabilities))
            put("outgoingCapabilities", NetworkPacket.jsonArrayOf(outgoingCapabilities))
        }
        return NetworkPacket(
            type = NetworkPacket.TYPE_IDENTITY,
            body = body
        )
    }
}
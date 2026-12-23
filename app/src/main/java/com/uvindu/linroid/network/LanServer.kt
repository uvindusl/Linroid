package com.uvindu.linroid.network

import android.content.Context
import android.util.Log
import com.uvindu.linroid.model.Device
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.ServerSocket

/**
 * Listens on TCP port 1716 for incoming connections initiated by Linux (kdeconnectd).
 */
class LanServer(
    private val context: Context,
    private val expectedPeerCertProvider: (String) -> ByteArray?,
    private val onPeerCert: (String, ByteArray) -> Unit,
    private val onDeviceDiscovered: (Device) -> Unit = {},
    private val onLinkAccepted: (String, LanLink) -> Unit,
    private val onPacketReceived: (String, String, NetworkPacket) -> Unit,
    private val onDisconnected: (String) -> Unit
) {
    private var serverJob: Job? = null
    private var serverSocket: ServerSocket? = null

    fun start(scope: CoroutineScope) {
        if (serverJob?.isActive == true) return
        serverJob = scope.launch(Dispatchers.IO) {
            try {
                val server = ServerSocket(DeviceIdentity.DEFAULT_PORT).apply {
                    reuseAddress = true
                }
                serverSocket = server

                while (isActive) {
                    val client = server.accept()
                    launch {
                        val accepted = LanLink.acceptIncoming(
                            context = context,
                            plainSocket = client,
                            scope = scope,
                            expectedPeerCertProvider = expectedPeerCertProvider,
                            onPeerCert = onPeerCert,
                            onDeviceDiscovered = onDeviceDiscovered,
                            onPacketReceived = onPacketReceived,
                            onDisconnected = onDisconnected
                        )
                        if (accepted != null) {
                            onLinkAccepted(accepted.first, accepted.second)
                        }
                    }
                }
            } catch (e: Exception) {
                if (isActive) {
                    Log.e("LanServer", "TCP server error: ${e.message}")
                }
            }
        }
    }

    fun stop() {
        serverJob?.cancel()
        serverJob = null
        try {
            serverSocket?.close()
        } catch (_: Exception) {
        }
        serverSocket = null
    }
}

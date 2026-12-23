package com.uvindu.linroid.network

import android.content.Context
import android.net.wifi.WifiManager
import android.util.Log
import com.uvindu.linroid.model.Device
import com.uvindu.linroid.model.DeviceType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface

class LanDiscovery(
    private val context: Context
) {
    private val _discoveredDevices = MutableStateFlow<Map<String, Device>>(emptyMap())
    val discoveredDevices: StateFlow<Map<String, Device>> = _discoveredDevices.asStateFlow()

    private var listenerJob: Job? = null
    private var socket: DatagramSocket? = null
    private var multicastLock: WifiManager.MulticastLock? = null

    fun start(scope: CoroutineScope) {
        if (listenerJob?.isActive == true) return
        val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        multicastLock = wifiManager?.createMulticastLock("linroid_discovery")?.apply {
            setReferenceCounted(false)
            acquire()
        }

        listenerJob = scope.launch(Dispatchers.IO) {
            try {
                val udpSocket = DatagramSocket(null).apply {
                    reuseAddress = true
                    broadcast = true
                    bind(InetSocketAddress(DeviceIdentity.DEFAULT_PORT))
                }
                socket = udpSocket

                val buffer = ByteArray(8192)
                val myDeviceId = DeviceIdentity.getDeviceId(context)

                while (isActive) {
                    val datagram = DatagramPacket(buffer, buffer.size)
                    udpSocket.receive(datagram)

                    val raw = String(datagram.data, 0, datagram.length, Charsets.UTF_8)
                    val packet = NetworkPacket.fromJson(raw) ?: continue
                    if (packet.type != NetworkPacket.TYPE_IDENTITY) continue

                    val body = packet.body
                    val deviceId = body.optString("deviceId", "")
                    if (deviceId.isBlank() || deviceId == myDeviceId) continue

                    val name = body.optString("deviceName", "Unknown Linux")
                    val type = parseDeviceType(body.optString("deviceType", "laptop"))
                    val ip = datagram.address?.hostAddress ?: continue

                    val device = Device(
                        id = deviceId,
                        name = name,
                        deviceType = type,
                        linuxDistro = null,
                        ipAddress = ip,
                        isReachable = true
                    )

                    _discoveredDevices.update { current ->
                        val existing = current[deviceId]
                        current + (deviceId to device.copy(isPaired = existing?.isPaired ?: false))
                    }
                }
            } catch (e: Exception) {
                Log.e("LanDiscovery", "UDP listener error: ${e.message}")
            }
        }
    }

    fun broadcastIdentity(scope: CoroutineScope) {
        scope.launch(Dispatchers.IO) {
            try {
                val bytes = DeviceIdentity.buildIdentityPacket(context).toJsonLine().toByteArray(Charsets.UTF_8)
                val targets = getBroadcastAddresses()

                DatagramSocket().use { sendSocket ->
                    sendSocket.broadcast = true
                    for (address in targets) {
                        val packet = DatagramPacket(bytes, bytes.size, address, DeviceIdentity.DEFAULT_PORT)
                        sendSocket.send(packet)
                    }
                }
            } catch (e: Exception) {
                Log.e("LanDiscovery", "Broadcast error: ${e.message}")
            }
        }
    }

    /** Sends a unicast UDP + direct TCP identity packet to a known IP (e.g. Tailscale 100.x.y.z). */
    fun probeHost(ip: String, scope: CoroutineScope) {
        val cleanIp = ip.trim()
        if (cleanIp.isEmpty()) return
        scope.launch(Dispatchers.IO) {
            val payload = DeviceIdentity.buildIdentityPacket(context).toJsonLine()
            val bytes = payload.toByteArray(Charsets.UTF_8)

            // 1. Unicast UDP identity
            try {
                val target = InetAddress.getByName(cleanIp)
                DatagramSocket().use { sendSocket ->
                    sendSocket.send(DatagramPacket(bytes, bytes.size, target, DeviceIdentity.DEFAULT_PORT))
                }
            } catch (e: Exception) {
                Log.e("LanDiscovery", "UDP probe error ($cleanIp): ${e.message}")
            }

            // 2. Direct TCP identity (ensures kdeconnectd sees the phone even if UDP is dropped)
            try {
                java.net.Socket().use { tcp ->
                    tcp.connect(InetSocketAddress(cleanIp, DeviceIdentity.DEFAULT_PORT), 2000)
                    tcp.getOutputStream().apply {
                        write(bytes)
                        flush()
                    }
                }
            } catch (e: Exception) {
                Log.e("LanDiscovery", "TCP probe error ($cleanIp): ${e.message}")
            }
        }
    }

    /** Registers a device discovered via incoming TCP connection (e.g. Tailscale). */
    fun registerDiscoveredDevice(device: Device) {
        _discoveredDevices.update { current ->
            val existing = current[device.id]
            current + (device.id to device.copy(isPaired = existing?.isPaired ?: device.isPaired))
        }
    }

    fun stop() {
        listenerJob?.cancel()
        listenerJob = null
        socket?.close()
        socket = null
        if (multicastLock?.isHeld == true) {
            multicastLock?.release()
        }
    }

    private fun getBroadcastAddresses(): List<InetAddress> {
        val result = mutableSetOf<InetAddress>()
        result.add(InetAddress.getByName("255.255.255.255"))
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return result.toList()
            for (iface in interfaces) {
                if (iface.isLoopback || !iface.isUp) continue
                for (addr in iface.interfaceAddresses) {
                    if (addr.address is Inet4Address) {
                        addr.broadcast?.let { result.add(it) }
                    }
                }
            }
        } catch (_: Exception) {
        }
        return result.toList()
    }

    private fun parseDeviceType(raw: String): DeviceType = when (raw.lowercase()) {
        "laptop" -> DeviceType.LAPTOP
        else -> DeviceType.DESKTOP
    }
}
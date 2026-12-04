package com.uvindu.linroid.ui.viewModel

import android.app.Application
import android.content.Context
import android.util.Base64
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.uvindu.linroid.model.Device
import com.uvindu.linroid.network.LanDiscovery
import com.uvindu.linroid.network.LanLink
import com.uvindu.linroid.network.NetworkPacket
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class LinroidViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("linroid_paired", Context.MODE_PRIVATE)
    private val peerCerts = mutableMapOf<String, ByteArray>()
    private val links = mutableMapOf<String, LanLink>()
    private val discovery = LanDiscovery(application)

    private val _devices = MutableStateFlow<List<Device>>(emptyList())
    val devices: StateFlow<List<Device>> = _devices.asStateFlow()
    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    init {
        discovery.start(viewModelScope)
        discovery.broadcastIdentity(viewModelScope)

        viewModelScope.launch {
            discovery.discoveredDevices.collect {
                deviceMap ->
                    _devices.value = deviceMap.values.map {
                        device ->
                        device.copy(isPaired = isDevicePaired(device.id))
                    }
            }
        }
    }

    fun refresh() {
        discovery.broadcastIdentity(viewModelScope)
    }

    fun clearStatus() {
        _statusMessage.value = null
    }

    // connect via TLS and sends a pairing request to laptop
    fun pairDevice(device: Device) {
        viewModelScope.launch {
            val link = getOrConnectLink(device) ?: return@launch
            if (link.requestPair()) {
                _statusMessage.value = "Pairing request sent to ${device.name}. Accept on Linux!"
            } else {
                _statusMessage.value = "Failed to send pairing request"
            }
        }
    }

    fun unpairDevice(device: Device) {
        viewModelScope.launch {
            links[device.id]?.unpair()
            setPaired(device.id, false)
            _statusMessage.value = "Unpaired from ${device.name}"
        }
    }

    fun pingDevice(device: Device) {
        viewModelScope.launch {
            val link = getOrConnectLink(device) ?: return@launch
            if (link.sendPing()) {
                _statusMessage.value = "Ping sent to ${device.name}!"
            } else {
                _statusMessage.value = "Ping failed"
            }
        }
    }

    private suspend fun getOrConnectLink(device: Device): LanLink? {
        val existing = links[device.id]
        if (existing != null && existing.isConnected) return existing

        val link = LanLink(
            context = getApplication(),
            deviceId = device.id,
            ipAddress = device.ipAddress,
            expectedPeerCert = getSavedCert(device.id),
            onPeerCert = { cert -> peerCerts[device.id] = cert },
            onPacketReceived = { packet -> handlePacket(device.id, device.name, packet) },
            onDisconnected = { links.remove(device.id) }
        )

        val result = link.connect(viewModelScope)
        return if (result.isSuccess) {
            links[device.id] = link
            link
        } else {
            _statusMessage.value = "Connection failed: ${result.exceptionOrNull()?.message}"
            null
        }
    }

    private fun handlePacket(deviceId: String, deviceName: String, packet: NetworkPacket) {
        when (packet.type) {
            NetworkPacket.TYPE_PAIR -> {
                val paired = packet.body.optBoolean("pair", false)
                setPaired(deviceId, paired)
                _statusMessage.value = if (paired) {
                    "Paired with $deviceName!"
                } else {
                    "$deviceName unpaired"
                }
            }
            NetworkPacket.TYPE_PING -> {
                val msg = packet.body.optString("message", "Ping!")
                _statusMessage.value = "$deviceName: $msg"
            }
        }
    }

    private fun isDevicePaired(deviceId: String): Boolean {
        return prefs.getBoolean("paired_$deviceId", false)
    }

    private fun getSavedCert(deviceId: String): ByteArray? {
        if (!isDevicePaired(deviceId)) return null
        val b64 = prefs.getString("cert_$deviceId", null) ?: return null
        return Base64.decode(b64, Base64.NO_WRAP)
    }

    private fun setPaired(deviceId: String, paired: Boolean) {
        prefs.edit {
            putBoolean("paired_$deviceId", paired)
            if (paired) {
                peerCerts[deviceId]?.let {
                    putString("cert_$deviceId", Base64.encodeToString(it, Base64.NO_WRAP))
                }
            } else {
                remove("cert_$deviceId")
            }
        }
        _devices.value = _devices.value.map {
            if (it.id == deviceId) it.copy(isPaired = paired) else it
        }
    }

    override fun onCleared() {
        super.onCleared()
        discovery.stop()
    }

}
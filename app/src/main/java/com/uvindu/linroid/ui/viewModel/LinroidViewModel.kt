package com.uvindu.linroid.ui.viewModel

import android.app.Application
import android.content.Context
import android.util.Base64
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.uvindu.linroid.data.local.LinroidDatabase
import com.uvindu.linroid.data.local.toEntity
import com.uvindu.linroid.data.local.toModel
import com.uvindu.linroid.model.Device
import com.uvindu.linroid.model.DistroTypes
import com.uvindu.linroid.network.LanDiscovery
import com.uvindu.linroid.network.LanLink
import com.uvindu.linroid.network.NetworkPacket
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class LinroidViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("linroid_paired", Context.MODE_PRIVATE)
    private val deviceDao = LinroidDatabase.getDatabase(application).deviceDao()
    private val peerCerts = mutableMapOf<String, ByteArray>()
    private val links = mutableMapOf<String, LanLink>()
    private val discovery = LanDiscovery(application)

    private val _isDatabaseLoaded = MutableStateFlow(false)
    val isDatabaseLoaded: StateFlow<Boolean> = _isDatabaseLoaded.asStateFlow()

    private val _savedDevice = MutableStateFlow<Device?>(null)
    val savedDevice: StateFlow<Device?> = _savedDevice.asStateFlow()

    private val _devices = MutableStateFlow<List<Device>>(emptyList())
    val devices: StateFlow<List<Device>> = _devices.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _remoteClipboard = MutableStateFlow<String?>(null)
    val remoteClipboard: StateFlow<String?> = _remoteClipboard.asStateFlow()

    init {
        discovery.start(viewModelScope)
        discovery.broadcastIdentity(viewModelScope)

        viewModelScope.launch {
            deviceDao.getDeviceDetails().collect { entity ->
                val currentSaved = _savedDevice.value
                val discovered = _devices.value.find { it.id == entity?.id }
                _savedDevice.value = entity?.toModel()?.copy(
                    isReachable = discovered?.isReachable ?: false,
                    batteryLevel = discovered?.batteryLevel ?: currentSaved?.batteryLevel,
                    isCharging = discovered?.isCharging ?: (currentSaved?.isCharging ?: false)
                )
                _isDatabaseLoaded.value = true
            }
        }

        viewModelScope.launch {
            discovery.discoveredDevices.collect { deviceMap ->
                val currentById = _devices.value.associateBy { it.id }
                _devices.value = deviceMap.values.map { device ->
                    val prev = currentById[device.id]
                    device.copy(
                        isPaired = isDevicePaired(device.id),
                        batteryLevel = prev?.batteryLevel,
                        isCharging = prev?.isCharging ?: false
                    )
                }

                // Update reachability on the saved device and auto-fetch battery if online
                _savedDevice.value?.let { saved ->
                    val online = deviceMap[saved.id]
                    val wasReachable = saved.isReachable
                    val nowReachable = online != null
                    _savedDevice.value = saved.copy(
                        ipAddress = online?.ipAddress ?: saved.ipAddress,
                        isReachable = nowReachable
                    )
                    if (nowReachable && !wasReachable) {
                        getOrConnectLink(_savedDevice.value!!)?.requestBattery()
                    }
                }
            }
        }
    }

    fun refresh() {
        discovery.broadcastIdentity(viewModelScope)
        viewModelScope.launch {
            val target = _savedDevice.value
            if (target != null) {
                getOrConnectLink(target)?.requestBattery()
            } else {
                _devices.value.filter { it.isPaired }.forEach { device ->
                    getOrConnectLink(device)?.requestBattery()
                }
            }
        }
    }

    fun clearStatus() {
        _statusMessage.value = null
    }

    fun savePairedDevice(device: Device, distro: DistroTypes = DistroTypes.Omarchy) {
        viewModelScope.launch {
            val entity = device.copy(linuxDistro = distro, isPaired = true).toEntity()
            deviceDao.insertDevice(entity)
        }
    }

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
            links[device.id]?.close()
            links.remove(device.id)
            setPaired(device.id, false)
            deviceDao.deleteDevice(device.id)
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

    fun sendClipboard(device: Device, content: String) {
        if (content.isBlank()) return
        viewModelScope.launch {
            val link = getOrConnectLink(device) ?: return@launch
            if (link.sendClipboard(content)) {
                _statusMessage.value = "Clipboard sent to ${device.name}"
            } else {
                _statusMessage.value = "Failed to send clipboard"
            }
        }
    }

    fun sendTextOrUrl(device: Device, input: String) {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val link = getOrConnectLink(device) ?: return@launch
            val isUrl = trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            val ok = if (isUrl) link.sendUrl(trimmed) else link.sendText(trimmed)
            _statusMessage.value = if (ok) {
                if (isUrl) "URL opened on ${device.name}" else "Text sent to ${device.name}"
            } else {
                "Failed to share"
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
            NetworkPacket.TYPE_BATTERY -> {
                val charge = packet.body.optInt("currentCharge", -1)
                val charging = packet.body.optBoolean("isCharging", false)
                if (charge >= 0) {
                    _devices.value = _devices.value.map {
                        if (it.id == deviceId) {
                            it.copy(batteryLevel = charge, isCharging = charging)
                        } else {
                            it
                        }
                    }
                    _savedDevice.value?.let { saved ->
                        if (saved.id == deviceId) {
                            _savedDevice.value = saved.copy(
                                batteryLevel = charge,
                                isCharging = charging
                            )
                        }
                    }
                }
            }
            NetworkPacket.TYPE_CLIPBOARD,
            NetworkPacket.TYPE_CLIPBOARD_CONNECT -> {
                val content = packet.body.optString("content", "")
                if (content.isNotEmpty()) {
                    _remoteClipboard.value = content
                }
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
        links.values.forEach { it.close() }
        links.clear()
    }
}

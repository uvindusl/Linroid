package com.uvindu.linroid.ui

import androidx.lifecycle.ViewModel
import com.uvindu.linroid.model.Device
import com.uvindu.linroid.model.DeviceType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class DevicesUiState(
    val devices: List<Device> = sampleDevices(),
    val selectedDevice: Device? = null,
    val statusMessage: String? = null
)

class DevicesViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(DevicesUiState())
    val uiState: StateFlow<DevicesUiState> = _uiState.asStateFlow()

    fun selectDevice(device: Device?) {
        _uiState.update { it.copy(selectedDevice = device) }
    }

    fun togglePair(deviceId: String) {
        _uiState.update { state ->
            val updated = state.devices.map { device ->
                if (device.id == deviceId) device.copy(isPaired = !device.isPaired) else device
            }
            val selected = updated.find { it.id == state.selectedDevice?.id }
            state.copy(devices = updated, selectedDevice = selected)
        }
    }

    fun sendPing(device: Device) {
        _uiState.update {
            it.copy(statusMessage = "Ping sent to ${device.name} (mock — real network in Step 3!)")
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun addManualDevice(ip: String) {
        val cleanIp = ip.trim()
        if (cleanIp.isEmpty()) return
        val newDevice = Device(
            id = "manual-$cleanIp",
            name = "Linux PC ($cleanIp)",
            type = DeviceType.DESKTOP,
            ipAddress = cleanIp,
            isReachable = true,
            isPaired = false
        )
        _uiState.update { state ->
            state.copy(
                devices = state.devices + newDevice,
                statusMessage = "Added $cleanIp"
            )
        }
    }
}

private fun sampleDevices(): List<Device> = listOf(
    Device(
        id = "arch-laptop-01",
        name = "Arch Linux Laptop",
        type = DeviceType.LAPTOP,
        ipAddress = "192.168.1.42",
        isReachable = true,
        isPaired = true,
        batteryLevel = 84,
        isCharging = true
    ),
    Device(
        id = "kde-desktop-02",
        name = "Workstation PC",
        type = DeviceType.DESKTOP,
        ipAddress = "192.168.1.105",
        isReachable = true,
        isPaired = false
    )
)

package com.uvindu.linroid.model

enum class DeviceType {
    DESKTOP,
    LAPTOP,
    PHONE,
    TABLET
}

data class Device(
    val id: String,
    val name: String,
    val type: DeviceType,
    val ipAddress: String,
    val isReachable: Boolean = true,
    val isPaired: Boolean = false,
    val batteryLevel: Int? = null,
    val isCharging: Boolean = false
)

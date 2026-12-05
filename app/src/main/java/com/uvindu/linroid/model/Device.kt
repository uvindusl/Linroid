package com.uvindu.linroid.model

data class Device(
    val id: String,
    val name: String,
    val deviceType: DeviceType,
    val linuxDistro: DistroTypes? = null,
    val ipAddress: String,
    val isReachable: Boolean = true,
    val isPaired: Boolean = false,
    val batteryLevel: Int? = null,
    val isCharging: Boolean = false
)

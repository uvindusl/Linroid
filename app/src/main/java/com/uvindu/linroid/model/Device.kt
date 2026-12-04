package com.uvindu.linroid.model

data class Device(
    val id: String,
    val name: String,
    val linuxDistro: DistroTypes,
    val ipAddress: String,
    val isReachable: Boolean = true,
    val isPaired: Boolean = false
)

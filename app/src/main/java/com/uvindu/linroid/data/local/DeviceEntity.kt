package com.uvindu.linroid.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.uvindu.linroid.model.Device
import com.uvindu.linroid.model.DeviceType
import com.uvindu.linroid.model.DistroTypes

@Entity(tableName = "device")
data class DeviceEntity(
    @PrimaryKey(autoGenerate = false)
    val id: String,
    val name: String,
    val deviceType: DeviceType,
    val linuxDistroTypes: DistroTypes?,
    val ipAddress: String,
    val isReachable: Boolean = true,
    val isPaired: Boolean = false
)

fun DeviceEntity.toModel(): Device {
    return Device(
        id = id,
        name = name,
        deviceType = deviceType,
        linuxDistro = linuxDistroTypes,
        ipAddress = ipAddress,
        isReachable = isReachable,
        isPaired = isPaired,
    )
}

fun Device.toEntity(): DeviceEntity {
    return DeviceEntity(
        id = id,
        name = name,
        deviceType = deviceType,
        linuxDistroTypes = linuxDistro,
        ipAddress = ipAddress,
        isReachable = isReachable,
        isPaired = isPaired
    )
}

package com.uvindu.linroid.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.uvindu.linroid.model.DistroTypes
import kotlinx.coroutines.flow.Flow

@Dao
interface DeviceDao {
    @Query("SELECT * FROM device LIMIT 1")
    fun getDeviceDetails(): Flow<DeviceEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDevice(device: DeviceEntity)

    @Query("UPDATE device SET linuxDistroTypes = :distro WHERE id = :deviceId")
    suspend fun updateDistro(deviceId: String, distro: DistroTypes)

    @Query("DELETE FROM device WHERE id = :deviceId")
    suspend fun deleteDevice(deviceId: String)
}

package com.uvindu.linroid.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.uvindu.linroid.model.DeviceType
import com.uvindu.linroid.model.DistroTypes

class LinroidTypeConverters {
    @TypeConverter
    fun fromDeviceType(value: DeviceType): String = value.name

    @TypeConverter
    fun toDeviceType(value: String): DeviceType =
        DeviceType.entries.firstOrNull { it.name == value } ?: DeviceType.DESKTOP

    @TypeConverter
    fun fromDistroType(value: DistroTypes?): String? = value?.name

    @TypeConverter
    fun toDistroType(value: String?): DistroTypes? =
        value?.let { raw -> DistroTypes.entries.firstOrNull { it.name == raw } }
}

@Database(entities = [DeviceEntity::class], version = 1, exportSchema = false)
@TypeConverters(LinroidTypeConverters::class)
abstract class LinroidDatabase: RoomDatabase(){
    abstract fun deviceDao(): DeviceDao

    companion object{
        @Volatile
        private var INSTANT: LinroidDatabase? = null

        fun getDatabase(context: Context): LinroidDatabase {
            return INSTANT ?: synchronized(this) {
                Room.databaseBuilder(
                    context.applicationContext,
                    LinroidDatabase::class.java,
                    "linroid_db"
                )
                    .build().also { INSTANT = it }
            }
        }
    }
}
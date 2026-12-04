package com.uvindu.linroid.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [DeviceEntity::class], version = 1, exportSchema = false)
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
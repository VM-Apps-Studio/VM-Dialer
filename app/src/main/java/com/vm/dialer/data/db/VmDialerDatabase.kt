package com.vm.dialer.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [SpeedDialEntity::class, ContactSimPreferenceEntity::class],
    version = 1,
    exportSchema = true
)
abstract class VmDialerDatabase : RoomDatabase() {
    abstract fun speedDialDao(): SpeedDialDao
    abstract fun contactSimPreferenceDao(): ContactSimPreferenceDao

    companion object {
        @Volatile
        private var INSTANCE: VmDialerDatabase? = null

        fun getInstance(context: Context): VmDialerDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VmDialerDatabase::class.java,
                    "vm_dialer.db"
                ).fallbackToDestructiveMigration().build().also { INSTANCE = it }
            }
        }
    }
}

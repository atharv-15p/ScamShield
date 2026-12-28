
package com.theunstoppables.scamshield.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ScanHistoryEntity::class],
    version = 1,
    exportSchema = false
)
abstract class ScamShieldDatabase : RoomDatabase() {

    abstract fun scanHistoryDao(): ScanHistoryDao

    companion object {
        @Volatile
        private var INSTANCE: ScamShieldDatabase? = null

        fun getDatabase(context: Context): ScamShieldDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    ScamShieldDatabase::class.java,
                    "scamshield_database"
                ).build()

                INSTANCE = instance
                instance
            }
        }
    }
}

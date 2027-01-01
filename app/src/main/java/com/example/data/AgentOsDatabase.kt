package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        WorldSnapshotEntity::class,
        MutationEventEntity::class,
        SpatialMessageEntity::class,
        ClaimLedgerEntryEntity::class,
        ChronicleEntryEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AgentOsDatabase : RoomDatabase() {
    abstract fun agentOsDao(): AgentOsDao

    companion object {
        @Volatile
        private var INSTANCE: AgentOsDatabase? = null

        fun getInstance(context: Context): AgentOsDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AgentOsDatabase::class.java,
                    "agentos_snapshots.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

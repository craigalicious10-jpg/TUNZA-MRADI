// © 2026 Craig. All rights reserved.
package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        LearnerProfileEntity::class,
        PortfolioProjectEntity::class,
        PortfolioItemEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class TunzaDatabase : RoomDatabase() {
    abstract fun tunzaDao(): TunzaDao

    companion object {
        @Volatile
        private var instance: TunzaDatabase? = null

        fun getInstance(context: Context): TunzaDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    TunzaDatabase::class.java,
                    "tunza_mradi_local.db"
                ).build().also { instance = it }
            }
        }
    }
}

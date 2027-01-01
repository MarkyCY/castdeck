package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [CastItemEntity::class],
    version = 1,
    exportSchema = false
)
abstract class CastDeckDatabase : RoomDatabase() {
    abstract fun castItemDao(): CastItemDao

    companion object {
        @Volatile
        private var INSTANCE: CastDeckDatabase? = null

        fun getInstance(context: Context): CastDeckDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CastDeckDatabase::class.java,
                    "castdeck_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

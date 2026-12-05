package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.*

@Database(
    entities = [
        User::class,
        ChatSession::class,
        ChatMessage::class,
        Reel::class,
        Story::class,
        Follow::class
    ],
    version = 10,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun zentroDao(): ZentroDao

    companion object {
        /** 9 -> 10: Pro / Gold VIP flags on users, video url + views on reels (existing local data is kept). */
        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE users ADD COLUMN isPro INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE users ADD COLUMN isGoldVip INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE reels ADD COLUMN videoUrl TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE reels ADD COLUMN viewsCount INTEGER NOT NULL DEFAULT 0")
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "zentro_4k_studio.db"
                ).addMigrations(MIGRATION_9_10).fallbackToDestructiveMigration().build()
                INSTANCE = instance
                instance
            }
        }
    }
}

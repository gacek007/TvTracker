package com.tvtracker.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ShowEntity::class,
        EpisodeEntity::class,
        NotificationEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class TvTrackerDatabase : RoomDatabase() {
    abstract fun showDao(): ShowDao
    abstract fun notificationDao(): NotificationDao

    companion object {
        @Volatile
        private var instance: TvTrackerDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE episodes ADD COLUMN userRating INTEGER")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE shows ADD COLUMN isDropped INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): TvTrackerDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    TvTrackerDatabase::class.java,
                    "tv_tracker.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { instance = it }
            }
        }
    }
}

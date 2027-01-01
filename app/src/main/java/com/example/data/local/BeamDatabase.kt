package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        CategoryEntity::class,
        LiveChannelEntity::class,
        VodEntity::class,
        SeriesEntity::class,
        EpisodeEntity::class,
        EpgProgramEntity::class,
        WatchProgressEntity::class,
        FavoriteEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class BeamDatabase : RoomDatabase() {
    abstract fun beamDao(): BeamDao

    companion object {
        @Volatile
        private var instance: BeamDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE series_items ADD COLUMN lastModified INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE vod_items ADD COLUMN metadataJson TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE series_items ADD COLUMN metadataJson TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE episodes ADD COLUMN metadataJson TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Patch 14: provider order for Default sort.
                // Existing rows default 0; next sync stamps the
                // real fetch order. No data loss.
                db.execSQL("ALTER TABLE vod_items ADD COLUMN providerOrder INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE series_items ADD COLUMN providerOrder INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): BeamDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    BeamDatabase::class.java,
                    "beam_iptv.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { instance = it }
            }
    }
}

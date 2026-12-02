package com.notch.nplayer.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SongEntity::class,
        PlaylistEntity::class,
        PlaylistSongCrossRef::class,
        HiddenFolderEntity::class,
    ],
    version = 4,
    exportSchema = false,
)
abstract class NPlayerDatabase : RoomDatabase() {
    abstract fun songDao(): SongDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun folderDao(): FolderDao

    companion object {

        /** v3 → v4: pistas de en línea (Audius/Jamendo) conviviendo con las locales. */
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE songs ADD COLUMN source TEXT NOT NULL DEFAULT 'local'")
                db.execSQL("ALTER TABLE songs ADD COLUMN remoteId TEXT")
                db.execSQL("ALTER TABLE songs ADD COLUMN artworkUrl TEXT")
                db.execSQL(
                    "ALTER TABLE songs ADD COLUMN isDownloaded INTEGER NOT NULL DEFAULT 0",
                )
            }
        }

        fun build(context: Context): NPlayerDatabase =
            Room.databaseBuilder(context, NPlayerDatabase::class.java, "nplayer.db")
                .addMigrations(MIGRATION_3_4)
                .fallbackToDestructiveMigration()
                .build()
    }
}

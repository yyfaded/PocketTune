package com.pocket.tune.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Song::class, Playlist::class, PlaylistSong::class],
    version = 3,
    exportSchema = false
)
abstract class MusicDatabase : RoomDatabase() {
    abstract fun songDao(): SongDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun playlistSongDao(): PlaylistSongDao

    companion object {
        const val PRESET_FAVORITES_ID = 1L
        const val PRESET_SHORT_VIDEO_ID = 2L

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Older releases seeded these rows; retain collections with content and all user playlists.
                db.execSQL("DELETE FROM playlists WHERE isPreset = 1 AND coverPath IS NULL AND id NOT IN (SELECT playlistId FROM playlist_songs)")
                db.execSQL("UPDATE playlists SET isPreset = 0 WHERE isPreset = 1")
            }
        }

        // v3：歌单手动排序（长按拖动；默认歌单"全部音乐" 2026-10-05 加入）。
        // 老数据全部填 0 → 按 createdAt 次序稳定回落，原顺序不变。
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE playlists ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun build(context: Context): MusicDatabase =
            Room.databaseBuilder(context, MusicDatabase::class.java, "shiyin.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
    }
}

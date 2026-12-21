package com.pocket.tune.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "songs")
data class Song(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val artist: String = "",
    val artworkPath: String? = null,
    val audioPath: String,
    val durationMs: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val playCount: Int = 0,
    val lastPlayedAt: Long? = null,
    val favorite: Boolean = false,
    val note: String = ""
)

@Entity(tableName = "playlists")
data class Playlist(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val coverPath: String? = null,
    val isPreset: Boolean = false,
    /** 手动排序序号（长按拖动排序用；默认歌单"全部音乐" 2026-10-05 加入时一起加的列）。 */
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_songs",
    primaryKeys = ["playlistId", "songId"],
    foreignKeys = [
        ForeignKey(
            entity = Playlist::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = Song::class,
            parentColumns = ["id"],
            childColumns = ["songId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("songId"), Index("playlistId")]
)
data class PlaylistSong(
    val playlistId: Long,
    val songId: Long,
    val position: Int
)

data class PlaylistWithCount(
    @Embedded val playlist: Playlist,
    val songCount: Int,
    /**
     * 歌单没有手动设置封面时，拿歌单里**第一首歌**的封面顶上（按 position 排序，不按全库顺序）。
     * 用户 2026-10-22 要求：封面留空的歌单，进了第一首歌就该有封面，之后仍可手动替换。
     */
    val fallbackCover: String? = null
) {
    /** 卡片实际要画的封面：手动封面优先，否则第一首歌的封面。 */
    val displayCover: String? get() = playlist.coverPath ?: fallbackCover
}

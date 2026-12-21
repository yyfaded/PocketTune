package com.pocket.tune.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SongDao {

    @Insert
    suspend fun insert(song: Song): Long

    @Update
    suspend fun update(song: Song)

    @Delete
    suspend fun delete(song: Song)

    @Query("SELECT * FROM songs WHERE id = :id")
    suspend fun getById(id: Long): Song?

    @Query("SELECT * FROM songs WHERE title = :title AND artist = :artist LIMIT 1")
    suspend fun findExact(title: String, artist: String): Song?

    /** Same title, artist only used to rank: media metadata often carries a different artist string. */
    @Query("SELECT * FROM songs WHERE title = :title ORDER BY CASE WHEN artist = :artist THEN 0 ELSE 1 END LIMIT 1")
    suspend fun findLooseTitle(title: String, artist: String): Song?

    @Query("SELECT * FROM songs WHERE title = :title AND artist = :artist ORDER BY id DESC LIMIT 1")
    fun observeExact(title: String, artist: String): Flow<Song?>

    @Query("SELECT * FROM songs WHERE title = :title ORDER BY id DESC LIMIT 1")
    fun observeByTitle(title: String): Flow<Song?>

    @Query("SELECT * FROM songs WHERE id = :id")
    fun observeById(id: Long): Flow<Song?>

    @Query("SELECT * FROM songs WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<Long>): List<Song>

    @Query("SELECT * FROM songs")
    suspend fun getAll(): List<Song>

    @Query("SELECT * FROM songs ORDER BY createdAt DESC")
    fun observeAllByCreated(): Flow<List<Song>>

    @Query("SELECT * FROM songs WHERE lastPlayedAt IS NOT NULL ORDER BY lastPlayedAt DESC LIMIT :limit")
    fun observeRecentlyPlayed(limit: Int): Flow<List<Song>>

    @Query("SELECT * FROM songs ORDER BY createdAt DESC LIMIT :limit")
    fun observeRecentlyAdded(limit: Int): Flow<List<Song>>

    @Query("SELECT * FROM songs WHERE favorite = 1 ORDER BY COALESCE(lastPlayedAt, 0) DESC")
    fun observeFavorites(): Flow<List<Song>>

    @Query("SELECT * FROM songs ORDER BY title COLLATE NOCASE ASC")
    fun observeAllByTitle(): Flow<List<Song>>

    @Query(
        "SELECT * FROM songs WHERE title LIKE '%' || :query || '%' " +
            "OR artist LIKE '%' || :query || '%' ORDER BY title COLLATE NOCASE ASC"
    )
    fun search(query: String): Flow<List<Song>>

    @Query("UPDATE songs SET playCount = playCount + 1, lastPlayedAt = :now WHERE id = :id")
    suspend fun markPlayed(id: Long, now: Long)

    @Query("SELECT COUNT(*) FROM songs")
    suspend fun count(): Int
}

@Dao
interface PlaylistDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(playlist: Playlist): Long

    @Insert
    suspend fun insert(playlist: Playlist): Long

    @Update
    suspend fun update(playlist: Playlist)

    @Delete
    suspend fun delete(playlist: Playlist)

    @Query("SELECT * FROM playlists WHERE id = :id")
    suspend fun getById(id: Long): Playlist?

    @Query("SELECT * FROM playlists WHERE id = :id")
    fun observeById(id: Long): Flow<Playlist?>

    @Query("SELECT * FROM playlists WHERE name = :name LIMIT 1")
    suspend fun getByName(name: String): Playlist?

    @Query("SELECT MIN(sortOrder) FROM playlists")
    suspend fun minSortOrder(): Int?

    @Query("SELECT MAX(sortOrder) FROM playlists")
    suspend fun maxSortOrder(): Int?

    @Query("SELECT * FROM playlists ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getAll(): List<Playlist>

    @Query("SELECT * FROM playlists ORDER BY sortOrder ASC, createdAt ASC")
    fun observeAll(): Flow<List<Playlist>>

    @Query(
        "SELECT p.*, " +
            "(SELECT COUNT(*) FROM playlist_songs ps WHERE ps.playlistId = p.id) AS songCount, " +
            // 封面兜底：歌单里第一首有封面的歌（按歌单内 position 排，不是全库顺序）。
            "(SELECT s.artworkPath FROM songs s " +
            " INNER JOIN playlist_songs ps2 ON ps2.songId = s.id " +
            " WHERE ps2.playlistId = p.id AND s.artworkPath IS NOT NULL AND s.artworkPath != '' " +
            " ORDER BY ps2.position ASC LIMIT 1) AS fallbackCover " +
            "FROM playlists p ORDER BY p.sortOrder ASC, p.createdAt ASC"
    )
    fun observeAllWithCount(): Flow<List<PlaylistWithCount>>

    @Update
    suspend fun updateAll(playlists: List<Playlist>)
}

@Dao
interface PlaylistSongDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entry: PlaylistSong)

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun delete(playlistId: Long, songId: Long)

    @Query(
        "SELECT s.* FROM songs s INNER JOIN playlist_songs ps ON ps.songId = s.id " +
            "WHERE ps.playlistId = :playlistId ORDER BY ps.position ASC"
    )
    fun observeSongs(playlistId: Long): Flow<List<Song>>

    @Query("SELECT * FROM playlist_songs ORDER BY position ASC")
    fun observeAllLinks(): Flow<List<PlaylistSong>>

    @Query(
        "SELECT s.* FROM songs s INNER JOIN playlist_songs ps ON ps.songId = s.id " +
            "WHERE ps.playlistId = :playlistId ORDER BY ps.position ASC"
    )
    suspend fun getSongs(playlistId: Long): List<Song>

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM playlist_songs WHERE playlistId = :playlistId")
    suspend fun nextPosition(playlistId: Long): Int

    @Query(
        "SELECT EXISTS(" +
            "SELECT 1 FROM playlist_songs ps " +
            "INNER JOIN playlists p ON p.id = ps.playlistId " +
            "WHERE ps.songId = :songId AND p.name != '全部音乐' " +
            "AND (p.name = '我喜欢' OR p.name = '我喜欢的音乐' OR p.name LIKE '%我喜欢' OR p.name LIKE '%我喜欢的音乐')" +
        ")"
    )
    fun observeInFavoritePlaylists(songId: Long): Flow<Boolean>

    @Query(
        "SELECT EXISTS(" +
            "SELECT 1 FROM playlist_songs ps " +
            "INNER JOIN playlists p ON p.id = ps.playlistId " +
            "WHERE ps.songId = :songId AND p.name != '全部音乐' " +
            "AND (p.name = '我喜欢' OR p.name = '我喜欢的音乐' OR p.name LIKE '%我喜欢' OR p.name LIKE '%我喜欢的音乐')" +
        ")"
    )
    suspend fun isInFavoritePlaylists(songId: Long): Boolean

    // 0.9.121 修"播放页歌单名有时候变成全部音乐"：旧查询跨歌单按 position 排序，
    // 而 position 是各歌单内部的序号，跨歌单比较没有意义 —— 一首歌在「全部音乐」和
    // 用户歌单里都是 0 号位时平局，数据库返回顺序不稳定，标题就会来回跳。
    // 现在默认歌单（全库镜像）恒排最后：用户自己的歌单优先，歌单内再按 position。
    @Query(
        "SELECT ps.playlistId FROM playlist_songs ps " +
            "JOIN playlists p ON p.id = ps.playlistId " +
            "WHERE ps.songId = :songId " +
            "ORDER BY CASE WHEN p.name = :defaultName THEN 1 ELSE 0 END ASC, ps.position ASC LIMIT 1"
    )
    fun observePlaylistIdOfSong(songId: Long, defaultName: String): Flow<Long?>

    @Query("UPDATE playlist_songs SET position = :position WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun updatePosition(playlistId: Long, songId: Long, position: Int)

    @Transaction
    suspend fun reorder(playlistId: Long, songIds: List<Long>) {
        for ((index, songId) in songIds.withIndex()) {
            updatePosition(playlistId, songId, index)
        }
    }
}

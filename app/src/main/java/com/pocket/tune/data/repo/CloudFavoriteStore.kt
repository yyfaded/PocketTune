package com.pocket.tune.data.repo

import android.content.Context
import com.pocket.tune.auth.RemoteSong
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Tracks cloud "我喜欢" playlist membership and local un-favorite overrides so that
 * any song inside a user's cloud or local "我喜欢" playlist consistently displays as
 * favorited on the Dynamic Island and disappears from "我喜欢" when un-favorited.
 */
object CloudFavoriteStore {

    private const val PREFS = "cloud_favorite_membership"
    private const val KEY_REMOTE_FAVS = "remote_favs"
    private const val KEY_REMOVED_FAVS = "removed_favs"

    private val lock = Any()
    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version.asStateFlow()

    @Volatile
    private var loaded = false
    private var remoteFavs: MutableSet<String> = mutableSetOf()
    private var removedFavs: MutableSet<String> = mutableSetOf()

    fun songKey(title: String, artist: String): String =
        "${title.trim().lowercase()}|${artist.trim().lowercase()}"

    private fun titleFallbackKey(title: String): String = "${title.trim().lowercase()}|"

    private fun ensureLoaded(context: Context) {
        if (loaded) return
        synchronized(lock) {
            if (loaded) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            remoteFavs = prefs.getStringSet(KEY_REMOTE_FAVS, emptySet()).orEmpty().toMutableSet()
            removedFavs = prefs.getStringSet(KEY_REMOVED_FAVS, emptySet()).orEmpty().toMutableSet()
            loaded = true
        }
    }

    private fun matchesKey(set: Set<String>, title: String, artist: String): Boolean {
        val exact = songKey(title, artist)
        if (exact in set) return true
        return artist.isBlank() && set.any { it.startsWith(titleFallbackKey(title)) }
    }

    fun recordRemoteFavorites(context: Context, songs: List<RemoteSong>) {
        if (songs.isEmpty()) return
        ensureLoaded(context)
        val newKeys = songs.mapNotNull { song ->
            song.title.trim().takeIf { it.isNotEmpty() }?.let { songKey(it, song.artist) }
        }
        if (newKeys.isEmpty()) return
        synchronized(lock) {
            if (remoteFavs.addAll(newKeys)) {
                context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .putStringSet(KEY_REMOTE_FAVS, remoteFavs.toSet())
                    .apply()
                _version.value += 1
            }
        }
    }

    fun setRemoved(context: Context, title: String, artist: String, removed: Boolean) {
        if (title.isBlank()) return
        ensureLoaded(context)
        val key = songKey(title, artist)
        synchronized(lock) {
            val changed = if (removed) removedFavs.add(key) else removedFavs.remove(key)
            if (changed) {
                context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .putStringSet(KEY_REMOVED_FAVS, removedFavs.toSet())
                    .apply()
                _version.value += 1
            }
        }
    }

    fun isRemoved(context: Context, title: String, artist: String): Boolean {
        if (title.isBlank()) return false
        ensureLoaded(context)
        synchronized(lock) {
            return matchesKey(removedFavs, title, artist)
        }
    }

    fun isRemoteFavorite(context: Context, title: String, artist: String): Boolean {
        if (title.isBlank()) return false
        ensureLoaded(context)
        synchronized(lock) {
            if (matchesKey(removedFavs, title, artist)) return false
            return matchesKey(remoteFavs, title, artist)
        }
    }

    fun filterVisibleFavoriteSongs(context: Context, songs: List<RemoteSong>): List<RemoteSong> {
        ensureLoaded(context)
        synchronized(lock) {
            if (removedFavs.isEmpty()) return songs
            return songs.filterNot { matchesKey(removedFavs, it.title, it.artist) }
        }
    }

    /** Clears in-memory state (useful for unit tests). */
    internal fun resetForTesting() {
        synchronized(lock) {
            loaded = false
            remoteFavs.clear()
            removedFavs.clear()
            _version.value = 0
        }
    }
}

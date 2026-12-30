package com.inventsolutions.audiobox.data.repository

import android.content.Context
import com.inventsolutions.audiobox.data.model.MusicPlaylist

class MusicCollectionStore(context: Context) {
    private val preferences = context.getSharedPreferences("audiobox_music_collections", Context.MODE_PRIVATE)

    fun getFavoriteIds(): Set<Long> = preferences.getStringSet(KEY_FAVORITES, emptySet())
        .orEmpty().mapNotNull(String::toLongOrNull).toSet()

    fun toggleFavorite(songId: Long): Set<Long> {
        val updated = getFavoriteIds().toMutableSet().apply {
            if (!add(songId)) remove(songId)
        }
        preferences.edit().putStringSet(KEY_FAVORITES, updated.map(Long::toString).toSet()).apply()
        return updated
    }

    fun getPlaylists(): List<MusicPlaylist> = preferences.getStringSet(KEY_PLAYLIST_NAMES, emptySet())
        .orEmpty().sortedBy { it.lowercase() }.map { name ->
            MusicPlaylist(
                name = name,
                songIds = preferences.getStringSet(playlistKey(name), emptySet())
                    .orEmpty().mapNotNull(String::toLongOrNull).toSet()
            )
        }

    fun createPlaylist(rawName: String): List<MusicPlaylist>? {
        val name = rawName.trim()
        if (name.isEmpty()) return null
        val names = preferences.getStringSet(KEY_PLAYLIST_NAMES, emptySet()).orEmpty().toMutableSet()
        if (names.any { it.equals(name, ignoreCase = true) }) return null
        names.add(name)
        preferences.edit().putStringSet(KEY_PLAYLIST_NAMES, names)
            .putStringSet(playlistKey(name), emptySet()).apply()
        return getPlaylists()
    }

    fun addSongToPlaylist(name: String, songId: Long): List<MusicPlaylist> {
        val ids = preferences.getStringSet(playlistKey(name), emptySet()).orEmpty().toMutableSet()
        ids.add(songId.toString())
        preferences.edit().putStringSet(playlistKey(name), ids).apply()
        return getPlaylists()
    }

    fun removeSongFromPlaylist(name: String, songId: Long): List<MusicPlaylist> {
        val ids = preferences.getStringSet(playlistKey(name), emptySet()).orEmpty().toMutableSet()
        ids.remove(songId.toString())
        preferences.edit().putStringSet(playlistKey(name), ids).apply()
        return getPlaylists()
    }

    fun recordRecentlyPlayed(songId: Long): List<Long> {
        val updated = preferences.getString(KEY_RECENT, "").orEmpty()
            .split(',').mapNotNull(String::toLongOrNull).filterNot { it == songId }
            .let { listOf(songId) + it }.take(MAX_RECENT)
        preferences.edit().putString(KEY_RECENT, updated.joinToString(",")).apply()
        return updated
    }

    fun getRecentlyPlayedIds(): List<Long> = preferences.getString(KEY_RECENT, "").orEmpty()
        .split(',').mapNotNull(String::toLongOrNull).take(MAX_RECENT)

    private fun playlistKey(name: String) = "playlist_${name.lowercase()}"

    private companion object {
        const val KEY_FAVORITES = "favorite_song_ids"
        const val KEY_PLAYLIST_NAMES = "playlist_names"
        const val KEY_RECENT = "recently_played_ids"
        const val MAX_RECENT = 30
    }
}

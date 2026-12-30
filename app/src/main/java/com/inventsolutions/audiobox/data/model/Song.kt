package com.inventsolutions.audiobox.data.model

import android.net.Uri

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val contentUri: Uri,
    val albumArtUri: Uri?
)

data class MusicPlaylist(
    val name: String,
    val songIds: Set<Long>
)

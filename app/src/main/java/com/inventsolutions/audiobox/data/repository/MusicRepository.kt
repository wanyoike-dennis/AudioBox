package com.inventsolutions.audiobox.data.repository

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.inventsolutions.audiobox.data.model.AudioCategory
import com.inventsolutions.audiobox.data.model.AudioLibraryRules
import com.inventsolutions.audiobox.data.model.Song

data class AudioLibrarySnapshot(
    val music: List<Song>,
    val voiceNotes: List<Song>,
    val ringtones: List<Song>
) {
    val allAudio: List<Song> get() = music + voiceNotes + ringtones
}

class MusicRepository(private val context: Context) {

    fun getDeviceAudio(): AudioLibrarySnapshot {
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.ALBUM_ID
        )
        val discovered = mutableListOf<Song>()

        context.contentResolver.query(
            collection,
            projection,
            null,
            null,
            "${MediaStore.Audio.Media.DISPLAY_NAME} COLLATE NOCASE ASC"
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val dataColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
            val artistColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val albumIdColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val duration = cursor.getLong(durationColumn)
                val fileName = cursor.getString(nameColumn).orEmpty()
                val path = cursor.getString(dataColumn).orEmpty()
                if (!AudioLibraryRules.isPlayableFile(fileName, path, duration)) continue

                val rawTitle = cursor.getString(titleColumn)
                    ?.takeUnless { it.isBlank() || it == "<unknown>" }
                    ?: fileName.substringBeforeLast('.')
                val category = AudioLibraryRules.category(fileName, path, duration, rawTitle)
                val albumId = cursor.getLong(albumIdColumn)
                val contentUri = ContentUris.withAppendedId(collection, id)
                val albumArtUri = ContentUris.withAppendedId(
                    Uri.parse("content://media/external/audio/albumart"),
                    albumId
                )
                discovered += Song(
                    id = id,
                    title = when (category) {
                        AudioCategory.VOICE_NOTE -> AudioLibraryRules.voiceNoteTitle(fileName)
                        AudioCategory.RINGTONE -> rawTitle
                        AudioCategory.MUSIC -> AudioLibraryRules.cleanTitle(rawTitle)
                    },
                    artist = cursor.getString(artistColumn)
                        ?.takeUnless { it.isBlank() || it == "<unknown>" } ?: "Unknown artist",
                    album = cursor.getString(albumColumn)
                        ?.takeUnless { it.isBlank() || it == "<unknown>" } ?: "Unknown album",
                    durationMs = duration,
                    contentUri = contentUri,
                    albumArtUri = albumArtUri,
                    category = category,
                    fileName = fileName
                )
            }
        }

        val music = discovered.filter { it.category == AudioCategory.MUSIC }
            .sortedBy { it.title.lowercase() }
        val voiceNotes = discovered.filter { it.category == AudioCategory.VOICE_NOTE }
            .sortedByDescending { it.fileName }
        val ringtones = discovered.filter { it.category == AudioCategory.RINGTONE }
            .sortedBy { it.fileName.lowercase() }
            .mapIndexed { index, song -> song.copy(title = AudioLibraryRules.ringtoneTitle(index)) }

        return AudioLibrarySnapshot(music, voiceNotes, ringtones)
    }
}

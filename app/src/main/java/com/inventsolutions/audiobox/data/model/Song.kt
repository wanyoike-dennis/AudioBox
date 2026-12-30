package com.inventsolutions.audiobox.data.model

import android.net.Uri
import java.text.SimpleDateFormat
import java.util.Locale

enum class AudioCategory { MUSIC, VOICE_NOTE, RINGTONE }

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val contentUri: Uri,
    val albumArtUri: Uri?,
    val category: AudioCategory = AudioCategory.MUSIC,
    val fileName: String = ""
)

data class MusicPlaylist(
    val name: String,
    val songIds: Set<Long>
)

object AudioLibraryRules {
    private val cacheFilePattern = Regex("(?i).*\\.mp3\\.vm$")
    private val voiceNotePattern = Regex("(?i)^AUD-(\\d{8})-WA\\d+")
    private val duplicateTagPattern = Regex("(?i)\\s*\\((?:\\d+\\s*k|copy|\\d+)\\)")

    fun isCacheFile(fileName: String, path: String = ""): Boolean =
        cacheFilePattern.matches(fileName) || cacheFilePattern.matches(path)

    fun isPlayableFile(fileName: String, path: String, durationMs: Long): Boolean =
        durationMs > 0L && !isCacheFile(fileName, path)

    fun isVoiceNote(fileName: String): Boolean =
        voiceNotePattern.containsMatchIn(fileName.substringBeforeLast('.', fileName))

    fun category(fileName: String, path: String, durationMs: Long, title: String = ""): AudioCategory {
        if (isVoiceNote(fileName) || path.contains("WhatsApp Voice Notes", ignoreCase = true)) {
            return AudioCategory.VOICE_NOTE
        }
        if (durationMs < 45_000L ||
            title.contains("ringtone", ignoreCase = true) ||
            fileName.contains("ringtone", ignoreCase = true) ||
            path.contains("ringtone", ignoreCase = true)
        ) {
            return AudioCategory.RINGTONE
        }
        return AudioCategory.MUSIC
    }

    fun cleanTitle(rawTitle: String): String {
        val cleaned = rawTitle
            .replace(duplicateTagPattern, " ")
            .replace(Regex("[_-]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleaned.isBlank()) return "Unknown title"
        return cleaned.lowercase(Locale.getDefault()).split(" ").joinToString(" ") { word ->
            word.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
        }
    }

    fun voiceNoteTitle(fileName: String): String {
        val dateDigits = voiceNotePattern.find(fileName.substringBeforeLast('.', fileName))?.groupValues?.getOrNull(1)
            ?: return "Voice Note"
        val parsed = runCatching {
            SimpleDateFormat("yyyyMMdd", Locale.US).parse(dateDigits)
        }.getOrNull() ?: return "Voice Note"
        return "Voice Note · " + SimpleDateFormat("MMM d", Locale.getDefault()).format(parsed)
    }

    fun ringtoneTitle(index: Int): String = "Ringtone Clip %02d".format(Locale.US, index + 1)
}

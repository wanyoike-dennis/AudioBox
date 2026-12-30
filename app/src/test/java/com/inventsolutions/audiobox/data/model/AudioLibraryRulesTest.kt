package com.inventsolutions.audiobox.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioLibraryRulesTest {

    @Test
    fun cacheFilesAreRecognizedAndExcludedByPattern() {
        assertTrue(AudioLibraryRules.isCacheFile("AFANDE_IN_THE_BOX(128k).mp3.vm"))
        assertFalse(AudioLibraryRules.isCacheFile("AFANDE_IN_THE_BOX.mp3"))
        assertFalse(AudioLibraryRules.isPlayableFile("AFANDE_IN_THE_BOX(128k).mp3.vm", "", 128_000L))
        assertFalse(AudioLibraryRules.isPlayableFile("silent.mp3", "", 0L))
        assertTrue(AudioLibraryRules.isPlayableFile("song.mp3", "/Music/", 180_000L))
    }

    @Test
    fun musicTitlesAreCleanedForDisplay() {
        assertEquals("Abijan", AudioLibraryRules.cleanTitle("ABIJAN(128k)"))
        assertEquals("Afande In The Box", AudioLibraryRules.cleanTitle("AFANDE_IN_THE_BOX"))
        assertEquals("Track", AudioLibraryRules.cleanTitle("Track (copy)"))
    }

    @Test
    fun whatsappVoiceNotesAreClassifiedBeforeShortClipRule() {
        val fileName = "AUD-20261026-WA0008.opus"
        assertTrue(AudioLibraryRules.isVoiceNote(fileName))
        assertEquals(
            AudioCategory.VOICE_NOTE,
            AudioLibraryRules.category(fileName, "", 28_000L)
        )
        assertTrue(AudioLibraryRules.voiceNoteTitle(fileName).startsWith("Voice Note · "))
    }

    @Test
    fun shortAudioAndNamedRingtonesAreSeparatedFromMusic() {
        assertEquals(
            AudioCategory.RINGTONE,
            AudioLibraryRules.category("68594_bdea9ffe(1).mp3", "", 28_000L)
        )
        assertEquals(
            AudioCategory.RINGTONE,
            AudioLibraryRules.category("custom_01.mp3", "/Music/Notifications/", 90_000L, "Ringtone")
        )
        assertEquals("Ringtone Clip 01", AudioLibraryRules.ringtoneTitle(0))
        assertEquals(AudioCategory.MUSIC, AudioLibraryRules.category("song.mp3", "/Music/", 180_000L))
    }
}

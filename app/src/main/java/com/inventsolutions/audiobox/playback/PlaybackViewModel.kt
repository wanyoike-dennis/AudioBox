package com.inventsolutions.audiobox.playback

import android.app.Application
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.content.ComponentName
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.inventsolutions.audiobox.data.model.Song
import android.os.SystemClock
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlaybackUiState(
    val currentSong: Song? = null,
    val isConnected: Boolean = false,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val queueSongs: List<Song> = emptyList(),
    val currentQueueIndex: Int = -1,
    val equalizerAvailable: Boolean = false,
    val equalizerEnabled: Boolean = false,
    val bassBoostEnabled: Boolean = false,
    val bassStrength: Int = 0,
    val equalizerBands: List<EqualizerBandState> = emptyList(),
    val equalizerPreset: String = "Custom"
)

data class EqualizerBandState(
    val index: Int,
    val label: String,
    val level: Int,
    val minLevel: Int,
    val maxLevel: Int,
    val centerFrequencyHz: Int
)

class PlaybackViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = kotlinx.coroutines.flow.MutableStateFlow(PlaybackUiState())
    val uiState = _uiState.asStateFlow()

    private var controller: MediaController? = null
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var pendingQueue: Pair<List<Song>, Int>? = null
    private var pendingRestoreSong: Song? = null
    private var restoreAttempted = false
    private var songLookup: Map<String, Song> = emptyMap()
    private val failedMediaIds = mutableSetOf<String>()
    private var lastResumeSaveAtMs = 0L
    private var lastResumeMediaId: String? = null
    private val resumePreferences
        get() = getApplication<Application>().getSharedPreferences("audiobox_resume", Application.MODE_PRIVATE)
    private val controllerFuture = MediaController.Builder(
        application,
        SessionToken(
            application,
            ComponentName(application, MusicPlaybackService::class.java)
        )
    ).buildAsync()

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            syncState(player)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) {
                controller?.currentMediaItem?.mediaId?.let(failedMediaIds::remove)
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            skipFailedTrack()
        }
    }

    init {
        controllerFuture.addListener(
            {
                runCatching { controllerFuture.get() }.onSuccess { connectedController ->
                    controller = connectedController
                    connectedController.addListener(playerListener)
                    initializeAudioEffects()
                    _uiState.value = _uiState.value.copy(isConnected = true)
                    pendingQueue?.let { (songs, startIndex) ->
                        pendingQueue = null
                        startQueue(connectedController, songs, startIndex)
                    } ?: pendingRestoreSong?.let { song ->
                        pendingRestoreSong = null
                        restoreLastSong(connectedController, song)
                    }
                    syncState(connectedController)
                }
            },
            ContextCompat.getMainExecutor(application)
        )

        viewModelScope.launch {
            while (isActive) {
                controller?.let(::syncState)
                delay(500L)
            }
        }
    }

    fun restoreLastSession(songs: List<Song>) {
        if (restoreAttempted || songs.isEmpty()) return
        restoreAttempted = true
        songLookup = songs.associateBy { it.id.toString() }

        val activeController = controller
        if (activeController?.currentMediaItem != null) {
            syncState(activeController)
            return
        }
        val lastTrackId = resumePreferences.getLong("last_track_id", -1L)
        val lastSong = songs.firstOrNull { it.id == lastTrackId } ?: return
        if (activeController == null) {
            pendingRestoreSong = lastSong
        } else {
            restoreLastSong(activeController, lastSong)
        }
    }

    private fun restoreLastSong(player: MediaController, song: Song) {
        if (player.currentMediaItem != null) return
        songLookup = songLookup + (song.id.toString() to song)
        val metadata = MediaMetadata.Builder()
            .setTitle(song.title)
            .setArtist(song.artist)
            .setAlbumTitle(song.album)
            .setArtworkUri(song.albumArtUri)
            .build()
        val mediaItem = MediaItem.Builder()
            .setMediaId(song.id.toString())
            .setUri(song.contentUri)
            .setMediaMetadata(metadata)
            .build()
        val position = savedResumePosition(song)
        player.setMediaItem(mediaItem, position)
        player.prepare()
        player.pause()
        lastResumeMediaId = song.id.toString()
        lastResumeSaveAtMs = SystemClock.elapsedRealtime()
        syncState(player)
    }

    fun playQueue(songs: List<Song>, startIndex: Int) {
        if (songs.isEmpty() || startIndex !in songs.indices) return
        pendingRestoreSong = null
        restoreAttempted = true
        failedMediaIds.clear()
        songLookup = songs.associateBy { it.id.toString() }
        _uiState.value = _uiState.value.copy(
            currentSong = songs[startIndex],
            positionMs = 0L,
            durationMs = songs[startIndex].durationMs
        )
        val activeController = controller
        if (activeController == null) {
            pendingQueue = songs to startIndex
        } else {
            startQueue(activeController, songs, startIndex)
        }
    }

    private fun startQueue(
        player: MediaController,
        songs: List<Song>,
        startIndex: Int
    ) {
        val mediaItems = songs.map { song ->
            val metadata = MediaMetadata.Builder()
                .setTitle(song.title)
                .setArtist(song.artist)
                .setAlbumTitle(song.album)
                .setArtworkUri(song.albumArtUri)
                .build()

            MediaItem.Builder()
                .setMediaId(song.id.toString())
                .setUri(song.contentUri)
                .setMediaMetadata(metadata)
                .build()
        }
        val startSong = songs[startIndex]
        val resumePosition = savedResumePosition(startSong)
        resumePreferences.edit().putLong("last_track_id", startSong.id).apply()
        player.setMediaItems(mediaItems, startIndex, resumePosition)
        lastResumeMediaId = startSong.id.toString()
        lastResumeSaveAtMs = 0L
        player.prepare()
        player.play()
        syncState(player)
    }

    private fun skipFailedTrack() {
        val player = controller ?: return
        val failedIndex = player.currentMediaItemIndex
        player.currentMediaItem?.mediaId?.let(failedMediaIds::add)

        // Search forward only, so a queue of unreadable files cannot loop forever.
        val nextPlayableIndex = (failedIndex + 1 until player.mediaItemCount)
            .firstOrNull { index ->
                player.getMediaItemAt(index).mediaId !in failedMediaIds
            }

        if (nextPlayableIndex != null) {
            player.seekTo(nextPlayableIndex, 0L)
            player.prepare()
            player.play()
        } else {
            syncState(player)
        }
    }


    private fun initializeAudioEffects() {
        val prefs = getApplication<Application>().getSharedPreferences("audiobox_audio", Application.MODE_PRIVATE)
        val sessionId = prefs.getInt("audio_session_id", 0)
        if (sessionId <= 0) return
        runCatching {
            equalizer = Equalizer(0, sessionId)
            bassBoost = runCatching { BassBoost(0, sessionId) }.getOrNull()
            val eq = equalizer ?: return
            val range = eq.bandLevelRange
            val bands = (0 until eq.numberOfBands.toInt()).map { index ->
                val centerHz = eq.getCenterFreq(index.toShort()) / 1000
                val savedLevel = prefs.getInt("eq_band_$index", 0)
                eq.setBandLevel(index.toShort(), savedLevel.coerceIn(range[0].toInt(), range[1].toInt()).toShort())
                EqualizerBandState(
                    index = index,
                    label = if (centerHz >= 1000) "${centerHz / 1000}k" else centerHz.toString(),
                    level = eq.getBandLevel(index.toShort()).toInt(),
                    minLevel = range[0].toInt(),
                    maxLevel = range[1].toInt(),
                    centerFrequencyHz = eq.getCenterFreq(index.toShort())
                )
            }
            val eqEnabled = prefs.getBoolean("equalizer_enabled", false)
            val bassEnabled = prefs.getBoolean("bass_enabled", false)
            val strength = prefs.getInt("bass_strength", 550).coerceIn(0, 1000)
            bassBoost?.setStrength(strength.toShort())
            eq.enabled = eqEnabled
            bassBoost?.enabled = bassEnabled
            _uiState.value = _uiState.value.copy(
                equalizerAvailable = true,
                equalizerEnabled = eqEnabled,
                bassBoostEnabled = bassEnabled,
                bassStrength = strength,
                equalizerBands = bands,
                equalizerPreset = prefs.getString("eq_preset", "Custom") ?: "Custom"
            )
        }.onFailure {
            releaseAudioEffects()
            _uiState.value = _uiState.value.copy(equalizerAvailable = false)
        }
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        runCatching { equalizer?.enabled = enabled }
        _uiState.value = _uiState.value.copy(equalizerEnabled = enabled)
        saveAudioSetting("equalizer_enabled", enabled)
    }

    fun setBassBoostEnabled(enabled: Boolean) {
        runCatching { bassBoost?.enabled = enabled }
        _uiState.value = _uiState.value.copy(bassBoostEnabled = enabled)
        saveAudioSetting("bass_enabled", enabled)
    }

    fun setBassStrength(strength: Int) {
        val safe = strength.coerceIn(0, 1000)
        runCatching { bassBoost?.setStrength(safe.toShort()) }
        _uiState.value = _uiState.value.copy(bassStrength = safe)
        saveAudioSetting("bass_strength", safe)
    }

    fun setEqualizerBand(index: Int, level: Int) {
        val band = _uiState.value.equalizerBands.getOrNull(index) ?: return
        val safe = level.coerceIn(band.minLevel, band.maxLevel)
        runCatching { equalizer?.setBandLevel(index.toShort(), safe.toShort()) }
        _uiState.value = _uiState.value.copy(
            equalizerBands = _uiState.value.equalizerBands.map {
                if (it.index == index) it.copy(level = safe) else it
            },
            equalizerPreset = "Custom"
        )
        saveAudioSetting("eq_band_$index", safe)
        saveAudioSetting("eq_preset", "Custom")
    }

    fun applyEqualizerPreset(preset: String) {
        if (preset == "Custom") return
        val bands = _uiState.value.equalizerBands
        if (bands.isEmpty()) return
        val updated = bands.map { band ->
            val hz = band.centerFrequencyHz
            val targetDb = when (preset) {
                "Bass" -> when { hz < 120 -> 5; hz < 250 -> 3; hz < 1000 -> 0; else -> -1 }
                "Deep Bass" -> when { hz < 100 -> 8; hz < 250 -> 5; hz < 1000 -> 1; else -> -2 }
                "Vocal" -> when { hz < 250 -> -2; hz < 500 -> 0; hz < 4000 -> 3; else -> 1 }
                "Treble" -> when { hz < 250 -> -2; hz < 1000 -> 0; hz < 4000 -> 2; else -> 4 }
                else -> 0
            }
            val level = (targetDb * 100).coerceIn(band.minLevel, band.maxLevel)
            runCatching { equalizer?.setBandLevel(band.index.toShort(), level.toShort()) }
            saveAudioSetting("eq_band_${band.index}", level)
            band.copy(level = level)
        }
        _uiState.value = _uiState.value.copy(equalizerBands = updated, equalizerPreset = preset)
        saveAudioSetting("eq_preset", preset)
        if (!_uiState.value.equalizerEnabled) setEqualizerEnabled(true)
    }

    private fun saveAudioSetting(key: String, value: Any) {
        getApplication<Application>().getSharedPreferences("audiobox_audio", Application.MODE_PRIVATE)
            .edit().apply {
                when (value) {
                    is Boolean -> putBoolean(key, value)
                    is Int -> putInt(key, value)
                    is String -> putString(key, value)
                }
            }.apply()
    }

    private fun releaseAudioEffects() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        equalizer = null
        bassBoost = null
    }

    fun togglePlayPause() {
        controller?.let { player ->
            if (player.isPlaying) {
                persistCurrentPosition(player, force = true)
                player.pause()
            } else player.play()
            syncState(player)
        }
    }

    fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs.coerceAtLeast(0L))
    }

    fun skipToNext() {
        controller?.seekToNextMediaItem()
    }

    fun skipToPrevious() {
        controller?.let { player ->
            if (player.currentPosition > 3_000L) {
                player.seekTo(0L)
            } else {
                player.seekToPreviousMediaItem()
            }
        }
    }

    fun playQueueItem(index: Int) {
        controller?.let { player ->
            if (index in 0 until player.mediaItemCount) {
                persistCurrentPosition(player, force = true)
                val mediaId = player.getMediaItemAt(index).mediaId
                val song = songLookup[mediaId]
                val resumePosition = song?.let(::savedResumePosition) ?: 0L
                song?.let { resumePreferences.edit().putLong("last_track_id", it.id).apply() }
                player.seekTo(index, resumePosition)
                lastResumeMediaId = mediaId
                lastResumeSaveAtMs = 0L
            }
        }
    }

    fun removeQueueItem(index: Int) {
        controller?.let { player ->
            if (index in 0 until player.mediaItemCount) player.removeMediaItem(index)
            syncState(player)
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        controller?.let { player ->
            if (fromIndex in 0 until player.mediaItemCount && toIndex in 0 until player.mediaItemCount && fromIndex != toIndex) {
                player.moveMediaItem(fromIndex, toIndex)
                syncState(player)
            }
        }
    }

    fun clearQueue() {
        controller?.let { player ->
            player.clearMediaItems()
            failedMediaIds.clear()
            syncState(player)
        }
    }

    fun toggleShuffle() {
        controller?.let { player ->
            player.shuffleModeEnabled = !player.shuffleModeEnabled
            syncState(player)
        }
    }

    fun cycleRepeatMode() {
        controller?.let { player ->
            player.repeatMode = when (player.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
            syncState(player)
        }
    }

    private fun resumeKey(songId: Long): String = "track_position_$songId"

    private fun savedResumePosition(song: Song): Long {
        val saved = resumePreferences.getLong(resumeKey(song.id), 0L).coerceAtLeast(0L)
        return if (song.durationMs > 0L && saved >= song.durationMs - 10_000L) 0L
        else saved.coerceAtMost(song.durationMs.coerceAtLeast(0L))
    }

    private fun persistCurrentPosition(player: Player, force: Boolean = false) {
        val mediaId = player.currentMediaItem?.mediaId ?: return
        val song = songLookup[mediaId] ?: return
        if (mediaId != lastResumeMediaId) {
            resumePreferences.edit().putLong("last_track_id", song.id).apply()
        }
        val now = SystemClock.elapsedRealtime()
        if (!force && mediaId == lastResumeMediaId && now - lastResumeSaveAtMs < 5_000L) return
        val position = if (player.playbackState == Player.STATE_ENDED) 0L else player.currentPosition.coerceAtLeast(0L)
        resumePreferences.edit().putLong(resumeKey(song.id), position).apply()
        lastResumeMediaId = mediaId
        lastResumeSaveAtMs = now
    }
    private fun syncState(player: Player) {
        persistCurrentPosition(player)
        val mediaId = player.currentMediaItem?.mediaId
        val song = mediaId?.let(songLookup::get)
        val duration = player.duration.takeUnless { it == C.TIME_UNSET } ?: 0L
        val queue = (0 until player.mediaItemCount).mapNotNull { index ->
            player.getMediaItemAt(index).mediaId.let(songLookup::get)
        }
        _uiState.value = _uiState.value.copy(
            currentSong = if (mediaId == null) null else song ?: _uiState.value.currentSong,
            isConnected = true,
            isPlaying = player.isPlaying,
            positionMs = player.currentPosition.coerceAtLeast(0L),
            durationMs = duration.coerceAtLeast(0L),
            shuffleEnabled = player.shuffleModeEnabled,
            repeatMode = player.repeatMode,
            queueSongs = queue,
            currentQueueIndex = player.currentMediaItemIndex
        )
    }

    override fun onCleared() {
        controller?.let { persistCurrentPosition(it, force = true) }
        controller?.removeListener(playerListener)
        releaseAudioEffects()
        MediaController.releaseFuture(controllerFuture)
        controller = null
        super.onCleared()
    }
}

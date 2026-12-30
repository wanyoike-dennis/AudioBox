package com.inventsolutions.audiobox.playback

import android.app.Application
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
    val currentQueueIndex: Int = -1
)

class PlaybackViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = kotlinx.coroutines.flow.MutableStateFlow(PlaybackUiState())
    val uiState = _uiState.asStateFlow()

    private var controller: MediaController? = null
    private var pendingQueue: Pair<List<Song>, Int>? = null
    private var songLookup: Map<String, Song> = emptyMap()
    private val failedMediaIds = mutableSetOf<String>()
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
                    _uiState.value = _uiState.value.copy(isConnected = true)
                    pendingQueue?.let { (songs, startIndex) ->
                        pendingQueue = null
                        startQueue(connectedController, songs, startIndex)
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

    fun playQueue(songs: List<Song>, startIndex: Int) {
        if (songs.isEmpty() || startIndex !in songs.indices) return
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
        player.setMediaItems(mediaItems, startIndex, C.TIME_UNSET)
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

    fun togglePlayPause() {
        controller?.let { player ->
            if (player.isPlaying) player.pause() else player.play()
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
            if (index in 0 until player.mediaItemCount) player.seekToDefaultPosition(index)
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

    private fun syncState(player: Player) {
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
        controller?.removeListener(playerListener)
        MediaController.releaseFuture(controllerFuture)
        controller = null
        super.onCleared()
    }
}

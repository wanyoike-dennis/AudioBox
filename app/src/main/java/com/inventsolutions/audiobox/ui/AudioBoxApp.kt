package com.inventsolutions.audiobox.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.inventsolutions.audiobox.core.theme.Emerald
import com.inventsolutions.audiobox.core.theme.Surface
import com.inventsolutions.audiobox.core.theme.SurfaceElevated
import com.inventsolutions.audiobox.core.theme.TextSecondary
import com.inventsolutions.audiobox.data.model.Song
import com.inventsolutions.audiobox.playback.PlaybackViewModel
import com.inventsolutions.audiobox.playback.PlaybackUiState
import com.inventsolutions.audiobox.ui.library.MusicLibraryViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
fun AudioBoxApp(
    libraryViewModel: MusicLibraryViewModel = viewModel(),
    playbackViewModel: PlaybackViewModel = viewModel()
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showNowPlaying by remember { mutableStateOf(false) }
    val libraryState by libraryViewModel.uiState.collectAsState()
    val playbackState by playbackViewModel.uiState.collectAsState()
    val context = LocalContext.current

    val audioPermission = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) libraryViewModel.scanDevice()
    }

    fun requestScan() {
        if (ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED) {
            libraryViewModel.scanDevice()
        } else {
            permissionLauncher.launch(audioPermission)
        }
    }

    BackHandler(enabled = showNowPlaying) {
        showNowPlaying = false
    }

    val tabs = listOf(
        "Library" to Icons.Rounded.LibraryMusic,
        "Albums" to Icons.Rounded.Album,
        "Favorites" to Icons.Rounded.FavoriteBorder,
        "Search" to Icons.Rounded.Search
    )

    Scaffold(
        containerColor = Color.Black,
        bottomBar = {
            if (!showNowPlaying) {
                Column {
                    playbackState.currentSong?.let { song ->
                        MiniPlayer(
                            song = song,
                            isPlaying = playbackState.isPlaying,
                            onOpen = { showNowPlaying = true },
                            onPlayPause = playbackViewModel::togglePlayPause
                        )
                    }
                    NavigationBar(containerColor = Surface) {
                        tabs.forEachIndexed { index, tab ->
                            NavigationBarItem(
                                selected = selectedTab == index,
                                onClick = { selectedTab = index },
                                icon = { Icon(tab.second, contentDescription = tab.first) },
                                label = { Text(tab.first) }
                            )
                        }
                    }
                }
            }
        }
    ) { padding ->
        if (showNowPlaying) {
            NowPlayingScreen(
                state = playbackState,
                onBack = { showNowPlaying = false },
                onPlayPause = playbackViewModel::togglePlayPause,
                onPrevious = playbackViewModel::skipToPrevious,
                onNext = playbackViewModel::skipToNext,
                onSeek = playbackViewModel::seekTo,
                onShuffle = playbackViewModel::toggleShuffle,
                onRepeat = playbackViewModel::cycleRepeatMode,
                modifier = Modifier.padding(padding)
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .padding(padding)
                    .padding(horizontal = 22.dp, vertical = 24.dp)
            ) {
                Text(
                    text = "AUDIOBOX",
                    color = Emerald,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 3.sp
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = when (selectedTab) {
                        1 -> "Your albums"
                        2 -> "Your favorites"
                        3 -> "Find your music"
                        else -> "Your sound."
                    },
                    color = Color.White,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "All your music, in one place.",
                    color = TextSecondary,
                    fontSize = 14.sp
                )
                Spacer(Modifier.height(24.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Emerald.copy(alpha = 0.30f), SurfaceElevated, Surface)
                            )
                        )
                        .padding(20.dp),
                    contentAlignment = Alignment.BottomStart
                ) {
                    Column {
                        Text(
                            "YOUR MUSIC. YOUR RULES.",
                            color = Emerald,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.5.sp
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Press play.\nLeave the world behind.",
                            color = Color.White,
                            fontSize = 23.sp,
                            lineHeight = 28.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(Modifier.height(24.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Your songs",
                        color = Color.White,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (libraryState.hasScanned) "${libraryState.songs.size} TRACKS" else "ON DEVICE",
                        color = Emerald,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(12.dp))

                when {
                    libraryState.isLoading -> {
                        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                            Text("Scanning your music…", color = TextSecondary)
                        }
                    }
                    libraryState.error != null -> {
                        EmptyLibraryState(
                            message = libraryState.error ?: "Something went wrong.",
                            actionLabel = "Try again",
                            modifier = Modifier.weight(1f),
                            onAction = ::requestScan
                        )
                    }
                    libraryState.songs.isNotEmpty() -> {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(libraryState.songs, key = { it.id }) { song ->
                                val index = libraryState.songs.indexOf(song)
                                SongRow(
                                    song = song,
                                    onClick = {
                                        playbackViewModel.playQueue(libraryState.songs, index)
                                        showNowPlaying = true
                                    }
                                )
                            }
                        }
                    }
                    else -> {
                        EmptyLibraryState(
                            message = if (libraryState.hasScanned) {
                                "No music files found on this device."
                            } else {
                                "Scan your device to find music stored offline."
                            },
                            actionLabel = if (libraryState.hasScanned) "Scan again" else "Scan device",
                            modifier = Modifier.weight(1f),
                            onAction = ::requestScan
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniPlayer(
    song: Song,
    isPlaying: Boolean,
    onOpen: () -> Unit,
    onPlayPause: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SurfaceElevated)
            .clickable(onClick = onOpen)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ArtworkCover(song, Modifier.size(42.dp))
        Column(
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
        ) {
            Text(song.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(song.artist, color = TextSecondary, fontSize = 11.sp, maxLines = 1)
        }
        IconButton(onClick = onPlayPause) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = Emerald,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
private fun NowPlayingScreen(
    state: PlaybackUiState,
    onBack: () -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    modifier: Modifier = Modifier
) {
    val song = state.currentSong
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Text(
                "NOW PLAYING",
                modifier = Modifier.weight(1f),
                color = TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp
            )
            Spacer(Modifier.width(48.dp))
        }

        Spacer(Modifier.height(22.dp))
        ArtworkCover(
            song = song,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(28.dp))
        )
        Spacer(Modifier.height(30.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    song?.title ?: "Nothing playing",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    song?.artist ?: "Choose a song from your library",
                    color = TextSecondary,
                    fontSize = 14.sp,
                    maxLines = 1
                )
            }
            Icon(
                Icons.Rounded.FavoriteBorder,
                contentDescription = "Add to favorites",
                tint = TextSecondary,
                modifier = Modifier.size(24.dp)
            )
        }

        Spacer(Modifier.height(26.dp))
        Slider(
            value = state.positionMs.toFloat().coerceIn(0f, state.durationMs.toFloat().coerceAtLeast(1f)),
            onValueChange = { onSeek(it.toLong()) },
            valueRange = 0f..state.durationMs.toFloat().coerceAtLeast(1f),
            enabled = song != null,
            colors = SliderDefaults.colors(
                thumbColor = Emerald,
                activeTrackColor = Emerald,
                inactiveTrackColor = SurfaceElevated
            )
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(formatDuration(state.positionMs), color = TextSecondary, fontSize = 11.sp)
            Text(formatDuration(state.durationMs), color = TextSecondary, fontSize = 11.sp)
        }

        Spacer(Modifier.height(22.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onShuffle) {
                Icon(
                    Icons.Rounded.Shuffle,
                    contentDescription = "Shuffle",
                    tint = if (state.shuffleEnabled) Emerald else TextSecondary,
                    modifier = Modifier.size(23.dp)
                )
            }
            IconButton(onClick = onPrevious, enabled = song != null) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(36.dp))
            }
            IconButton(
                onClick = onPlayPause,
                enabled = song != null,
                modifier = Modifier
                    .size(68.dp)
                    .clip(CircleShape)
                    .background(Emerald)
            ) {
                Icon(
                    if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (state.isPlaying) "Pause" else "Play",
                    tint = Color.Black,
                    modifier = Modifier.size(38.dp)
                )
            }
            IconButton(onClick = onNext, enabled = song != null) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(36.dp))
            }
            IconButton(onClick = onRepeat) {
                Icon(
                    if (state.repeatMode == androidx.media3.common.Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    contentDescription = "Repeat",
                    tint = if (state.repeatMode == androidx.media3.common.Player.REPEAT_MODE_OFF) TextSecondary else Emerald,
                    modifier = Modifier.size(23.dp)
                )
            }
        }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun ArtworkCover(
    song: Song?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val artwork by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = song?.albumArtUri
    ) {
        value = withContext(Dispatchers.IO) {
            song?.albumArtUri?.let { uri ->
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)?.asImageBitmap()
                    }
                }.getOrNull()
            }
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.linearGradient(
                    listOf(Emerald.copy(alpha = 0.32f), SurfaceElevated, Surface)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        if (artwork != null) {
            Image(
                bitmap = artwork!!,
                contentDescription = song?.album?.takeIf { it.isNotBlank() } ?: "Album artwork",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Icon(
                Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = Emerald,
                modifier = Modifier.size(76.dp)
            )
        }
    }
}

@Composable
private fun EmptyLibraryState(
    message: String,
    actionLabel: String,
    modifier: Modifier = Modifier,
    onAction: () -> Unit
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Rounded.LibraryMusic,
                contentDescription = null,
                tint = Emerald,
                modifier = Modifier.size(40.dp)
            )
            Spacer(Modifier.height(14.dp))
            Text(message, color = TextSecondary, fontSize = 13.sp)
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = onAction,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Emerald,
                    contentColor = Color.Black
                )
            ) {
                Text(actionLabel, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun SongRow(
    song: Song,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ArtworkCover(song, Modifier.size(44.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp, end = 8.dp)
        ) {
            Text(
                song.title,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
            Text(
                song.artist,
                color = TextSecondary,
                fontSize = 12.sp,
                maxLines = 1
            )
        }
        Text(
            formatDuration(song.durationMs),
            color = TextSecondary,
            fontSize = 11.sp
        )
    }
}

private fun formatDuration(durationMs: Long): String {
    val totalSeconds = durationMs.coerceAtLeast(0L) / 1_000
    return String.format(
        Locale.getDefault(),
        "%d:%02d",
        totalSeconds / 60,
        totalSeconds % 60
    )
}

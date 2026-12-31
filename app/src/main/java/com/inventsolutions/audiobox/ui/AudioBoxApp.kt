package com.inventsolutions.audiobox.ui

import android.Manifest
import android.content.Intent
import android.content.res.Configuration
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.Player
import com.inventsolutions.audiobox.core.theme.Emerald
import com.inventsolutions.audiobox.core.theme.Surface
import com.inventsolutions.audiobox.core.theme.SurfaceElevated
import com.inventsolutions.audiobox.core.theme.TextSecondary
import com.inventsolutions.audiobox.data.model.AudioLibraryRules
import com.inventsolutions.audiobox.data.model.MusicPlaylist
import com.inventsolutions.audiobox.data.model.Song
import com.inventsolutions.audiobox.playback.PlaybackUiState
import com.inventsolutions.audiobox.playback.PlaybackViewModel
import com.inventsolutions.audiobox.ui.library.MusicLibraryViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

private data class LibraryTab(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

@Composable
fun AudioBoxApp(
    libraryViewModel: MusicLibraryViewModel = viewModel(),
    playbackViewModel: PlaybackViewModel = viewModel()
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showNowPlaying by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var showEqualizer by remember { mutableStateOf(false) }
    var showCreatePlaylist by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var playlistError by remember { mutableStateOf<String?>(null) }
    var selectedPlaylist by remember { mutableStateOf<String?>(null) }
    var selectedAlbum by remember { mutableStateOf<String?>(null) }
    var selectedArtist by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var searchActive by remember { mutableStateOf(false) }

    LaunchedEffect(searchActive) {
        if (searchActive) {
            selectedTab = 0
            selectedPlaylist = null
            selectedAlbum = null
            selectedArtist = null
        }
    }
    val libraryState by libraryViewModel.uiState.collectAsState()
    val playbackState by playbackViewModel.uiState.collectAsState()
    val context = LocalContext.current
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    val audioPermission = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) Manifest.permission.READ_MEDIA_AUDIO
        else Manifest.permission.READ_EXTERNAL_STORAGE
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) libraryViewModel.scanDevice()
    }
    fun requestScan() {
        if (ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED) {
            libraryViewModel.scanDevice()
        } else permissionLauncher.launch(audioPermission)
    }

    LaunchedEffect(Unit) {
        if (ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED) {
            libraryViewModel.scanDevice()
        }
    }

    LaunchedEffect(libraryState.allAudio) {
        if (libraryState.allAudio.isNotEmpty()) {
            playbackViewModel.restoreLastSession(libraryState.allAudio)
        }
    }

    BackHandler(enabled = showNowPlaying && showEqualizer) { showEqualizer = false }
    BackHandler(enabled = showNowPlaying && showQueue && !showEqualizer) { showQueue = false }
    BackHandler(enabled = showNowPlaying && !showQueue && !showEqualizer) { showNowPlaying = false }
    BackHandler(enabled = !showNowPlaying && selectedPlaylist != null) { selectedPlaylist = null }
    BackHandler(enabled = !showNowPlaying && selectedAlbum != null) { selectedAlbum = null }
    BackHandler(enabled = !showNowPlaying && selectedArtist != null) { selectedArtist = null }
    BackHandler(enabled = !showNowPlaying && searchActive) { searchActive = false; searchQuery = "" }
    BackHandler(enabled = !showNowPlaying && selectedTab in 5..8 && selectedAlbum == null && selectedArtist == null) { selectedTab = 0 }

    Scaffold(
        containerColor = Color.Black,
        bottomBar = {
            if (!showNowPlaying) {
                Column {
                    playbackState.currentSong?.let { song ->
                        MiniPlayer(
                            song = song,
                            state = playbackState,
                            isFavorite = song.id in libraryState.favoriteIds,
                            onOpen = { showNowPlaying = true },
                            onPlayPause = playbackViewModel::togglePlayPause,
                            onNext = playbackViewModel::skipToNext,
                            onToggleFavorite = { libraryViewModel.toggleFavorite(song.id) }
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth().background(Color(0xFF080D0B)).padding(horizontal = 10.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val navItems = listOf(
                            Triple("Library", 0, Icons.Rounded.Home),
                            Triple("Recent", 1, Icons.Rounded.History),
                            Triple("Lists", 2, Icons.Rounded.QueueMusic),
                            Triple("Saved", 3, Icons.Rounded.Favorite),
                            Triple("Search", 9, Icons.Rounded.Search)
                        )
                        navItems.forEach { item ->
                            val active = (item.second == selectedTab && !searchActive) || (item.second == 9 && searchActive)
                            Column(
                                Modifier.weight(1f).clickable {
                                    if (item.second == 9) {
                                        selectedTab = 0
                                        selectedPlaylist = null
                                        selectedAlbum = null
                                        selectedArtist = null
                                        searchActive = true
                                    } else {
                                        searchActive = false
                                        selectedTab = item.second
                                        selectedPlaylist = null
                                        selectedAlbum = null
                                        selectedArtist = null
                                    }
                                }.padding(vertical = 3.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(item.third, contentDescription = item.first,
                                    tint = if (active) Emerald else TextSecondary, modifier = Modifier.size(19.dp))
                                Text(item.first, color = if (active) Emerald else TextSecondary, fontSize = 9.sp)
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        if (showNowPlaying && showEqualizer) {
            EqualizerScreen(
                state = playbackState,
                onBack = { showEqualizer = false },
                onEqualizerEnabled = playbackViewModel::setEqualizerEnabled,
                onBassEnabled = playbackViewModel::setBassBoostEnabled,
                onBassStrength = playbackViewModel::setBassStrength,
                onBandLevel = playbackViewModel::setEqualizerBand,
                onPresetSelected = playbackViewModel::applyEqualizerPreset,
                modifier = Modifier.padding(padding)
            )
        } else if (showNowPlaying && showQueue) {
            QueueScreen(
                state = playbackState,
                onBack = { showQueue = false },
                onPlay = playbackViewModel::playQueueItem,
                onMove = playbackViewModel::moveQueueItem,
                onRemove = playbackViewModel::removeQueueItem,
                onClear = { playbackViewModel.clearQueue(); showQueue = false },
                modifier = Modifier.padding(padding)
            )
        } else if (showNowPlaying) {
            NowPlayingScreen(
                state = playbackState,
                isFavorite = playbackState.currentSong?.let { it.id in libraryState.favoriteIds } == true,
                onToggleFavorite = { playbackState.currentSong?.let { libraryViewModel.toggleFavorite(it.id) } },
                onBack = { showNowPlaying = false },
                onPlayPause = playbackViewModel::togglePlayPause,
                onPrevious = playbackViewModel::skipToPrevious,
                onNext = playbackViewModel::skipToNext,
                onSeek = playbackViewModel::seekTo,
                onShuffle = playbackViewModel::toggleShuffle,
                onRepeat = playbackViewModel::cycleRepeatMode,
                onOpenQueue = { showQueue = true },
                onOpenEqualizer = { showEqualizer = true },
                onShare = {
                    playbackState.currentSong?.let { current ->
                        runCatching {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "audio/*"
                                putExtra(Intent.EXTRA_STREAM, current.contentUri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share audio"))
                        }
                    }
                },
                modifier = Modifier.padding(padding)
            )
        } else if (searchActive) {
            val query = searchQuery.trim()
            val searchResults = remember(libraryState.songs, query) {
                if (query.isBlank()) emptyList() else libraryState.songs.filter { song ->
                    formattedTrackTitle(song).contains(query, true) ||
                        song.artist.contains(query, true) ||
                        song.album.contains(query, true) ||
                        song.fileName.contains(query, true)
                }
            }
            Column(
                Modifier.fillMaxSize().background(Color.Black).padding(padding)
                    .padding(horizontal = 22.dp, vertical = 18.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("AUDIOBOX", color = Emerald, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.2.sp)
                        Text("Search", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                        Text(
                            if (query.isBlank()) "Find something to listen to" else "${searchResults.size} matching songs",
                            color = TextSecondary, fontSize = 12.sp
                        )
                    }
                    IconButton(onClick = { searchQuery = "" }, enabled = query.isNotBlank()) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = if (query.isNotBlank()) Emerald else TextSecondary)
                    }
                }
                Spacer(Modifier.height(18.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Songs, artists, albums…", fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = Emerald) },
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Emerald, unfocusedBorderColor = SurfaceElevated,
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        cursorColor = Emerald, focusedContainerColor = Surface,
                        unfocusedContainerColor = Surface
                    )
                )
                Spacer(Modifier.height(16.dp))
                when {
                    libraryState.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Emerald)
                    }
                    query.isBlank() -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Rounded.Search, contentDescription = null, tint = Emerald, modifier = Modifier.size(48.dp))
                            Spacer(Modifier.height(12.dp))
                            Text("Search your music", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                            Text("Find songs by title, artist, album or file name.", color = TextSecondary, fontSize = 12.sp)
                        }
                    }
                    searchResults.isEmpty() -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Rounded.MusicOff, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(42.dp))
                            Spacer(Modifier.height(12.dp))
                            Text("No matching songs", color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text("Try another title, artist or album.", color = TextSecondary, fontSize = 12.sp)
                        }
                    }
                    else -> LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        itemsIndexed(searchResults, key = { _, song -> song.id }) { index, song ->
                            SongRow(
                                song = song,
                                compact = isLandscape,
                                isFavorite = song.id in libraryState.favoriteIds,
                                playlistNames = libraryState.playlists.map { it.name },
                                onClick = {
                                    playbackViewModel.playQueue(searchResults, index)
                                    libraryViewModel.recordSongPlayed(song.id)
                                    showNowPlaying = true
                                },
                                onToggleFavorite = { libraryViewModel.toggleFavorite(song.id) },
                                onAddToPlaylist = { libraryViewModel.addSongToPlaylist(it, song.id) }
                            )
                            if (index < searchResults.lastIndex) HorizontalDivider(color = SurfaceElevated.copy(alpha = 0.55f))
                        }
                    }
                }
            }
        } else {
            Column(
                Modifier.fillMaxSize().background(Color.Black).padding(padding)
                    .padding(horizontal = if (isLandscape) 24.dp else 22.dp,
                        vertical = if (isLandscape) 8.dp else 22.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(top = if (isLandscape) 2.dp else 4.dp, bottom = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("AUDIOBOX", color = Emerald, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.2.sp)
                        Text(
                            when (selectedTab) {
                                1 -> "Recently played"
                                2 -> selectedPlaylist ?: "Your playlists"
                                3 -> "Your favorites"
                                5 -> selectedAlbum ?: "Albums"
                                6 -> selectedArtist ?: "Artists"
                                7 -> "Voice notes"
                                8 -> "Ringtones"
                                else -> "Your music"
                            },
                            color = Color.White, fontSize = if (isLandscape) 22.sp else 27.sp,
                            fontWeight = FontWeight.Bold, letterSpacing = 0.2.sp
                        )
                        Text(
                            "${libraryState.songs.size} songs on this device",
                            color = TextSecondary, fontSize = 12.sp
                        )
                    }
                    IconButton(onClick = ::requestScan, enabled = !libraryState.isLoading) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Scan music", tint = Emerald)
                    }
                }
                if (searchActive) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        singleLine = true,
                        placeholder = { Text("Search songs, artists or albums", fontSize = 13.sp) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = TextSecondary) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = TextSecondary)
                                }
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Emerald,
                            unfocusedBorderColor = SurfaceElevated,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            cursorColor = Emerald,
                            focusedContainerColor = Surface,
                            unfocusedContainerColor = Surface
                        )
                    )
    
                }
                Spacer(Modifier.height(if (isLandscape) 5.dp else 9.dp))
                if (selectedTab == 0) {
                    Row(
                        Modifier.fillMaxWidth().padding(top = 7.dp, bottom = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        ReferenceBrowseTile(
                            "Albums",
                            "${libraryState.songs.map { it.album.trim() }.filter { it.isNotBlank() }.distinct().size} collections",
                            Icons.Rounded.Album,
                            Modifier.weight(1f)
                        ) { selectedTab = 5; selectedAlbum = null; selectedArtist = null }
                        ReferenceBrowseTile(
                            "Artists",
                            "${libraryState.songs.map { it.artist.trim() }.filter { it.isNotBlank() && !it.equals("Unknown artist", true) }.distinct().size} sources",
                            Icons.Rounded.People,
                            Modifier.weight(1f)
                        ) { selectedTab = 6; selectedAlbum = null; selectedArtist = null }
                    }
                }
                androidx.compose.foundation.lazy.LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(end = 4.dp)
                ) {
                    val libraryFilters = listOf(
                        Triple("Songs", 0, Icons.Rounded.MusicNote),
                        Triple("Favorites", 3, Icons.Rounded.Favorite),
                        Triple("Recent", 1, Icons.Rounded.History),
                        Triple("Playlists", 2, Icons.Rounded.QueueMusic),
                        Triple("Voice notes", 7, Icons.Rounded.Mic),
                        Triple("Ringtones", 8, Icons.Rounded.NotificationsActive)
                    )
                    items(libraryFilters.size) { index ->
                        val filter = libraryFilters[index]
                        FilterChip(
                            selected = selectedTab == filter.second,
                            onClick = {
                                selectedTab = filter.second
                                selectedPlaylist = null
                                selectedAlbum = null
                                selectedArtist = null
                                searchQuery = ""
                            },
                            label = { Text(filter.first) },
                            leadingIcon = { Icon(filter.third, contentDescription = null, modifier = Modifier.size(17.dp)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Emerald,
                                selectedLabelColor = Color.Black,
                                selectedLeadingIconColor = Color.Black,
                                containerColor = Surface,
                                labelColor = TextSecondary,
                                iconColor = TextSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true, selected = selectedTab == filter.second,
                                borderColor = SurfaceElevated, selectedBorderColor = Emerald
                            )
                        )
                    }
                }
                Spacer(Modifier.height(if (isLandscape) 3.dp else 7.dp))

                if (selectedTab == 2 && selectedPlaylist == null) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Button(
                            onClick = { newPlaylistName = ""; playlistError = null; showCreatePlaylist = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Emerald, contentColor = Color.Black)
                        ) {
                            Icon(Icons.Rounded.PlaylistAdd, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("New playlist", fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    if (libraryState.playlists.isEmpty()) {
                        EmptyLibraryState("Create your first playlist to organize your music.", "Create playlist", Modifier.weight(1f)) {
                            showCreatePlaylist = true
                        }
                    } else {
                        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(libraryState.playlists, key = { it.name }) { playlist ->
                                PlaylistRow(playlist) { selectedPlaylist = playlist.name }
                            }
                        }
                    }
                } else if (selectedTab == 5 && selectedAlbum == null) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { selectedTab = 0 }) {
                            Icon(Icons.Rounded.ArrowBack, contentDescription = "Back to library", tint = Color.White)
                        }
                        Text("ALBUMS", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                    }
                    val albums = libraryState.songs
                        .filter { it.album.isNotBlank() }
                        .groupBy { it.album.trim() }
                        .toSortedMap(String.CASE_INSENSITIVE_ORDER)
                    if (libraryState.isLoading) {
                        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                            Text("Scanning your music…", color = TextSecondary)
                        }
                    } else if (albums.isEmpty()) {
                        EmptyLibraryState("Albums will appear when music is found on your device.", "Go to library", Modifier.weight(1f)) { selectedTab = 0 }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2), modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            gridItems(albums.entries.toList(), key = { it.key.lowercase(Locale.ROOT) }) { entry ->
                                AlbumBrowseRow(entry.key, entry.value) { selectedAlbum = entry.key }
                            }
                        }
                    }
                } else if (selectedTab == 6 && selectedArtist == null) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { selectedTab = 0 }) {
                            Icon(Icons.Rounded.ArrowBack, contentDescription = "Back to library", tint = Color.White)
                        }
                        Text("ARTISTS", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                    }
                    val artists = libraryState.songs
                        .filter { it.artist.isNotBlank() && !it.artist.equals("Unknown artist", true) }
                        .groupBy { it.artist.trim() }
                        .toSortedMap(String.CASE_INSENSITIVE_ORDER)
                    if (libraryState.isLoading) {
                        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                            Text("Scanning your music…", color = TextSecondary)
                        }
                    } else if (artists.isEmpty()) {
                        EmptyLibraryState("Artists will appear when music is found on your device.", "Go to library", Modifier.weight(1f)) { selectedTab = 0 }
                    } else {
                        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(artists.entries.toList(), key = { it.key.lowercase(Locale.ROOT) }) { entry ->
                                ArtistBrowseRow(entry.key, entry.value.size) { selectedArtist = entry.key }
                            }
                        }
                    }
                } else {
                    val visibleSongs = (if (searchActive) {
                        libraryState.songs
                    } else when (selectedTab) {
                        1 -> libraryState.recentlyPlayedIds.mapNotNull { id -> libraryState.allAudio.find { it.id == id } }
                        2 -> libraryState.allAudio.filter { it.id in (libraryState.playlists.find { p -> p.name == selectedPlaylist }?.songIds ?: emptySet()) }
                        3 -> libraryState.allAudio.filter { it.id in libraryState.favoriteIds }
                        5 -> selectedAlbum?.let { album -> libraryState.songs.filter { it.album.equals(album, true) } } ?: emptyList()
                        6 -> selectedArtist?.let { artist -> libraryState.songs.filter { it.artist.equals(artist, true) } } ?: emptyList()
                        7 -> libraryState.voiceNotes
                        8 -> libraryState.ringtones
                        else -> libraryState.songs
                    }).let { songs ->
                        if (searchQuery.isNotBlank()) {
                            val query = searchQuery.trim()
                            songs.filter { song ->
                                song.title.contains(query, true) ||
                                    song.artist.contains(query, true) ||
                                    song.album.contains(query, true)
                            }
                        } else songs
                    }

                    if (selectedTab == 0 && visibleSongs.isNotEmpty()) {
                        Row(
                            Modifier.fillMaxWidth().padding(top = 5.dp, bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    playbackViewModel.playQueue(visibleSongs, 0)
                                    showNowPlaying = true
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = Emerald, contentColor = Color.Black),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(5.dp))
                                Text("Play all", fontWeight = FontWeight.SemiBold)
                            }
                            OutlinedButton(
                                onClick = {
                                    val shuffled = visibleSongs.shuffled()
                                    playbackViewModel.playQueue(shuffled, 0)
                                    showNowPlaying = true
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                            ) {
                                Icon(Icons.Rounded.Shuffle, contentDescription = null)
                                Spacer(Modifier.width(5.dp))
                                Text("Shuffle", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    if (selectedTab == 5 && selectedAlbum != null) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            ArtworkCover(visibleSongs.firstOrNull(), Modifier.size(116.dp).clip(RoundedCornerShape(14.dp)))
                            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                                Text("ALBUM", color = Emerald, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
                                Spacer(Modifier.height(5.dp))
                                Text(visibleSongs.firstOrNull()?.artist ?: "Various artists", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
                                Spacer(Modifier.height(4.dp))
                                Text("\${visibleSongs.size} songs", color = TextSecondary, fontSize = 12.sp)
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                    } else if (selectedTab == 6 && selectedArtist != null) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(92.dp).clip(CircleShape).background(SurfaceElevated), contentAlignment = Alignment.Center) {
                                Text(selectedArtist?.firstOrNull()?.uppercase() ?: "?", color = Emerald, fontSize = 38.sp, fontWeight = FontWeight.Bold)
                            }
                            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                                Text("ARTIST", color = Emerald, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
                                Spacer(Modifier.height(5.dp))
                                Text("\${visibleSongs.size} songs in your library", color = TextSecondary, fontSize = 13.sp)
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                    }

                    if ((selectedTab == 2 && selectedPlaylist != null) ||
                        (selectedTab == 5 && selectedAlbum != null) ||
                        (selectedTab == 6 && selectedArtist != null)
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = {
                                selectedPlaylist = null
                                selectedAlbum = null
                                selectedArtist = null
                            }) {
                                Icon(Icons.Rounded.ArrowBack, contentDescription = "Back to collection", tint = Color.White)
                            }
                            Text("${visibleSongs.size} songs", color = TextSecondary, fontSize = 12.sp)
                        }
                    } else if (selectedTab != 0) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                when (selectedTab) {
                                    1 -> "Recently played"
                                    3 -> "Favorite songs"
                                    4 -> "Search results"
                                    5 -> "Album tracks"
                                    6 -> "Artist tracks"
                                    7 -> "WhatsApp voice notes"
                                    8 -> "Ringtones and short clips"
                                    else -> "Your songs"
                                },
                                color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                if (selectedTab == 3) "${visibleSongs.size} SAVED" else "${visibleSongs.size} TRACKS",
                                color = Emerald, fontSize = 10.sp, fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    when {
                        libraryState.isLoading -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                            Text("Scanning your music…", color = TextSecondary)
                        }
                        libraryState.error != null -> EmptyLibraryState(
                            libraryState.error ?: "Something went wrong.", "Try again", Modifier.weight(1f), ::requestScan
                        )
                        visibleSongs.isNotEmpty() -> LazyColumn(
                            Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(0.dp)
                        ) {
                            itemsIndexed(visibleSongs, key = { _, song -> song.id }) { index, song ->
                                SongRow(
                                    song = song,
                                    compact = isLandscape,
                                    isFavorite = song.id in libraryState.favoriteIds,
                                    playlistNames = libraryState.playlists.map { it.name },
                                    onClick = {
                                        val queue = if (selectedTab == 0) libraryState.songs else visibleSongs
                                        playbackViewModel.playQueue(queue, queue.indexOfFirst { it.id == song.id })
                                        libraryViewModel.recordSongPlayed(song.id)
                                        showNowPlaying = true
                                    },
                                    onToggleFavorite = { libraryViewModel.toggleFavorite(song.id) },
                                    onAddToPlaylist = { libraryViewModel.addSongToPlaylist(it, song.id) }
                                )
                                if (index < visibleSongs.lastIndex) {
                                    Box(Modifier.fillMaxWidth().padding(start = 58.dp).height(1.dp)
                                        .background(Color.White.copy(alpha = 0.07f)))
                                }
                            }
                        }
                        else -> {
                            val message = when (selectedTab) {
                                1 -> "Songs you play will appear here."
                                2 -> "This playlist is empty. Add songs from your library menu."
                                3 -> "Your favorite songs will appear here."
                                4 -> "No matching songs found."
                                7 -> "No WhatsApp voice notes found."
                                8 -> "No short clips or ringtones found."
                                else -> if (libraryState.hasScanned) "No music files found on this device." else "Scan your device to find music stored offline."
                            }
                            EmptyLibraryState(message, if (selectedTab == 0) "Scan device" else "Go to library", Modifier.weight(1f)) {
                                if (selectedTab == 0) requestScan() else selectedTab = 0
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreatePlaylist) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylist = false },
            containerColor = Surface,
            title = { Text("Create playlist", color = Color.White) },
            text = {
                Column {
                    OutlinedTextField(
                        value = newPlaylistName,
                        onValueChange = { newPlaylistName = it; playlistError = null },
                        singleLine = true,
                        label = { Text("Playlist name") },
                        placeholder = { Text("e.g. Road trip") }
                    )
                    playlistError?.let {
                        Spacer(Modifier.height(6.dp))
                        Text(it, color = Color(0xFFFF7777), fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (libraryViewModel.createPlaylist(newPlaylistName)) {
                        showCreatePlaylist = false
                        selectedTab = 2
                    } else playlistError = "Enter a unique playlist name."
                }) { Text("Create", color = Emerald) }
            },
            dismissButton = { TextButton(onClick = { showCreatePlaylist = false }) { Text("Cancel", color = TextSecondary) } }
        )
    }
}

@Composable
private fun MiniPlayer(
    song: Song,
    state: PlaybackUiState,
    isFavorite: Boolean,
    onOpen: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val progress = if (state.durationMs > 0L) {
        (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Column(
        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)
            .shadow(7.dp, RoundedCornerShape(15.dp))
            .clip(RoundedCornerShape(15.dp))
            .background(SurfaceElevated)
    ) {
        // A quiet, live progress hairline separates playback controls from the library.
        Box(Modifier.fillMaxWidth().height(2.dp).background(Emerald.copy(alpha = 0.16f))) {
            Box(
                Modifier.fillMaxWidth(progress).height(2.dp)
                    .background(Emerald)
            )
        }
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onOpen)
                .padding(start = 10.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ArtworkCover(song, Modifier.size(42.dp))
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Text(song.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(song.artist, color = TextSecondary, fontSize = 11.sp, maxLines = 1)
            }
            IconButton(onClick = onToggleFavorite, modifier = Modifier.size(38.dp)) {
                Icon(
                    if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (isFavorite) "Remove from favorites" else "Add to favorites",
                    tint = if (isFavorite) Emerald else TextSecondary,
                    modifier = Modifier.size(19.dp)
                )
            }
            IconButton(onClick = onNext, modifier = Modifier.size(38.dp)) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Next track", tint = Color.White, modifier = Modifier.size(23.dp))
            }
            IconButton(onClick = onPlayPause, modifier = Modifier.size(42.dp)) {
                Icon(
                    if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (state.isPlaying) "Pause" else "Play",
                    tint = Emerald,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

@Composable
private fun PlaylistRow(playlist: MusicPlaylist, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Surface)
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(Emerald.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.QueueMusic, contentDescription = null, tint = Emerald)
        }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(playlist.name, color = Color.White, fontWeight = FontWeight.SemiBold)
            Text("${playlist.songIds.size} songs", color = TextSecondary, fontSize = 12.sp)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = TextSecondary)
    }
}

@Composable
private fun ReferenceBrowseTile(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier.clip(RoundedCornerShape(13.dp)).background(Surface)
            .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(28.dp).clip(CircleShape).background(Emerald.copy(alpha = 0.13f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = Emerald, modifier = Modifier.size(15.dp))
        }
        Column(Modifier.weight(1f).padding(start = 8.dp)) {
            Text(title, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = TextSecondary, fontSize = 8.sp, maxLines = 1)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(14.dp))
    }
}

@Composable
private fun BrowseCategoryTile(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier.clip(RoundedCornerShape(16.dp))
            .background(Surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp, vertical = if (compact) 8.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = Emerald, modifier = Modifier.size(if (compact) 19.dp else 23.dp))
        Spacer(Modifier.width(if (compact) 7.dp else 10.dp))
        Text(label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.weight(1f))
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun AlbumBrowseRow(album: String, songs: List<Song>, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        ArtworkCover(songs.firstOrNull(), Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(12.dp)))
        Spacer(Modifier.height(9.dp))
        Text(album, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Text(songs.firstOrNull()?.artist?.takeIf { it.isNotBlank() } ?: "Various artists", color = TextSecondary, fontSize = 12.sp, maxLines = 1)
    }
}

@Composable
private fun ArtistBrowseRow(artist: String, songCount: Int, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 11.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(58.dp).clip(CircleShape).background(SurfaceElevated), contentAlignment = Alignment.Center) {
            Text(artist.firstOrNull()?.uppercase() ?: "?", color = Emerald, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.weight(1f).padding(horizontal = 15.dp)) {
            Text(artist, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text("$songCount songs", color = TextSecondary, fontSize = 12.sp)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = "Open artist", tint = TextSecondary)
    }
    Divider(color = SurfaceElevated.copy(alpha = 0.65f), thickness = 0.7.dp)
}

@Composable
private fun SongRow(
    song: Song,
    compact: Boolean = false,
    isFavorite: Boolean,
    playlistNames: List<String>,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: (String) -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    var playlistMenuExpanded by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = if (compact) 5.dp else 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(Modifier.weight(1f).clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
            ArtworkCover(song, Modifier.size(if (compact) 46.dp else 54.dp))
            Column(Modifier.weight(1f).padding(start = if (compact) 10.dp else 13.dp, end = 8.dp)) {
                Text(song.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                Text(song.artist, color = TextSecondary, fontSize = 12.sp, maxLines = 1)
            }
            Text(formatDuration(song.durationMs), color = TextSecondary, fontSize = 11.sp)
        }
        IconButton(onClick = onToggleFavorite) {
            Icon(if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, contentDescription = if (isFavorite) "Remove from favorites" else "Add to favorites", tint = if (isFavorite) Emerald else TextSecondary, modifier = Modifier.size(20.dp))
        }
        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "Song options", tint = TextSecondary)
            }
            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                DropdownMenuItem(
                    text = { Text(if (playlistNames.isEmpty()) "Create a playlist first" else "Add to playlist") },
                    onClick = { menuExpanded = false; if (playlistNames.isNotEmpty()) playlistMenuExpanded = true },
                    leadingIcon = { Icon(Icons.Rounded.PlaylistAdd, contentDescription = null) }
                )
            }
            DropdownMenu(expanded = playlistMenuExpanded, onDismissRequest = { playlistMenuExpanded = false }) {
                playlistNames.forEach { name ->
                    DropdownMenuItem(text = { Text(name) }, onClick = { onAddToPlaylist(name); playlistMenuExpanded = false })
                }
            }
        }
    }
    Divider(
        modifier = Modifier.padding(start = 68.dp, end = 4.dp),
        color = SurfaceElevated.copy(alpha = 0.55f),
        thickness = 0.7.dp
    )
}

@Composable
private fun NowPlayingScreen(
    state: PlaybackUiState,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onBack: () -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    val song = state.currentSong
    var optionsExpanded by remember { mutableStateOf(false) }
    var showTrackDetails by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFF10251F), Color(0xFF080D0B), Color.Black))
        )
    ) {
        val landscape = maxWidth > maxHeight
        val visualizerSize = minOf(maxWidth * 0.88f, maxHeight * 0.51f).coerceIn(240.dp, 420.dp)
        Column(
            Modifier.fillMaxSize().padding(horizontal = if (landscape) 28.dp else 26.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth().height(42.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Back", tint = Color.White)
                }
                Spacer(Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("NOW PLAYING", color = TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Text(song?.let { it.album.ifBlank { "Local audio" } } ?: "AudioBox", color = Color.White, fontSize = 10.sp, maxLines = 1)
                }
                Spacer(Modifier.weight(1f))
                Box {
                    IconButton(onClick = { optionsExpanded = true }, enabled = song != null) {
                        Icon(Icons.Rounded.MoreHoriz, contentDescription = "Track options", tint = Color.White)
                    }
                    DropdownMenu(expanded = optionsExpanded, onDismissRequest = { optionsExpanded = false }) {
                        DropdownMenuItem(text = { Text("Equalizer") }, leadingIcon = { Icon(Icons.Rounded.Equalizer, null) },
                            onClick = { optionsExpanded = false; onOpenEqualizer() })
                        DropdownMenuItem(text = { Text("Track details") }, leadingIcon = { Icon(Icons.Rounded.Info, null) },
                            onClick = { optionsExpanded = false; showTrackDetails = true })
                        DropdownMenuItem(text = { Text("Share audio") }, leadingIcon = { Icon(Icons.Rounded.Share, null) },
                            onClick = { optionsExpanded = false; onShare() })
                    }
                }
            }
            if (landscape) {
                Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(26.dp)) {
                    PlayerVisualizerCard(song, Modifier.weight(0.9f).fillMaxHeight(0.88f))
                    PlayerTrackControls(state, song, isFavorite, onToggleFavorite, onSeek, onPlayPause, onPrevious, onNext, onShuffle, onRepeat, onOpenQueue, Modifier.weight(1.1f))
                }
            } else {
                Column(
                    Modifier.fillMaxWidth().weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceEvenly
                ) {
                    PlayerVisualizerCard(song, Modifier.size(visualizerSize))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(song?.let(::formattedTrackTitle) ?: "Nothing playing", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            Spacer(Modifier.height(4.dp))
                            Text(song?.let(::displayArtist) ?: "Choose a song from your library", color = TextSecondary, fontSize = 12.sp, maxLines = 1)
                            song?.let { Text(trackTechnicalMetadata(it), color = TextSecondary.copy(alpha = 0.72f), fontSize = 9.sp, maxLines = 1) }
                        }
                        IconButton(onClick = onToggleFavorite, enabled = song != null) {
                            Icon(if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = if (isFavorite) "Remove from favorites" else "Add to favorites",
                                tint = if (isFavorite) Emerald else TextSecondary, modifier = Modifier.size(24.dp))
                        }
                    }
                    PlaybackScrubber(state.positionMs, state.durationMs, song != null, onSeek)
                    PlaybackTransportControls(state, song != null, onPlayPause, onPrevious, onNext)
                    PlaybackModeControls(state, onShuffle, onRepeat, onOpenQueue)
                }
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 2.dp).clip(RoundedCornerShape(12.dp))
                        .background(Surface).clickable(onClick = onOpenQueue).padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("UP NEXT", color = TextSecondary, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                    Spacer(Modifier.width(10.dp))
                    Text(state.queueSongs.getOrNull(state.currentQueueIndex + 1)?.let(::formattedTrackTitle) ?: "Queue is empty",
                        color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1)
                    Text(state.queueSongs.getOrNull(state.currentQueueIndex + 1)?.let { formatDuration(it.durationMs) } ?: "—",
                        color = TextSecondary, fontSize = 9.sp)
                }
            }
        }
    }
    if (showTrackDetails && song != null) {
        AlertDialog(
            onDismissRequest = { showTrackDetails = false },
            title = { Text("Track details") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(formattedTrackTitle(song), fontWeight = FontWeight.SemiBold)
                Text("Artist  ·  ${displayArtist(song)}")
                Text("Album  ·  ${song.album.ifBlank { "Unknown album" }}")
                Text("File  ·  ${song.fileName.ifBlank { "Local audio" }}")
                Text("Duration  ·  ${formatDuration(song.durationMs)}")
                Text(trackTechnicalMetadata(song))
            } },
            confirmButton = { TextButton(onClick = { showTrackDetails = false }) { Text("Done", color = Emerald) } },
            containerColor = Surface, titleContentColor = Color.White, textContentColor = TextSecondary
        )
    }
}

@Composable
private fun PlayerVisualizerCard(song: Song?, modifier: Modifier = Modifier) {
    Box(
        modifier.clip(RoundedCornerShape(25.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF244A43), Color(0xFF142C2B), Color(0xFF101D20))))
            .shadow(16.dp, RoundedCornerShape(25.dp)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension * 0.34f
            for (ring in 1..4) {
                drawCircle(Color.White.copy(alpha = 0.055f), radius * ring * 0.52f, center,
                    style = Stroke(width = 1.dp.toPx()))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(76.dp).clip(RoundedCornerShape(17.dp))
                    .background(Color.White.copy(alpha = 0.075f)),
                contentAlignment = Alignment.Center
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf(9, 18, 13, 23, 10).forEachIndexed { index, height ->
                        Box(Modifier.width(5.dp).height(height.dp).clip(CircleShape)
                            .background(if (index == 2) Emerald else Color(0xFF75C8B4)))
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
            Text(song?.let(::formattedTrackTitle) ?: "AUDIOBOX", color = Color.White.copy(alpha = 0.88f),
                fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, maxLines = 1)
            Text(song?.let(::displayArtist) ?: "Offline audio player", color = Color.White.copy(alpha = 0.58f),
                fontSize = 9.sp, maxLines = 1)
        }
    }
}

@Composable
private fun PlayerTrackControls(
    state: PlaybackUiState,
    song: Song?,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onSeek: (Long) -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    onOpenQueue: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier, verticalArrangement = Arrangement.Center) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(song?.let(::formattedTrackTitle) ?: "Nothing playing", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(song?.let(::displayArtist) ?: "Choose a song", color = TextSecondary, fontSize = 12.sp)
            }
            IconButton(onClick = onToggleFavorite, enabled = song != null) {
                Icon(if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, null,
                    tint = if (isFavorite) Emerald else TextSecondary)
            }
        }
        Spacer(Modifier.height(12.dp))
        PlaybackScrubber(state.positionMs, state.durationMs, song != null, onSeek)
        Spacer(Modifier.height(7.dp))
        PlaybackTransportControls(state, song != null, onPlayPause, onPrevious, onNext)
        PlaybackModeControls(state, onShuffle, onRepeat, onOpenQueue)
    }
}

@Composable
private fun PlaybackScrubber(
    positionMs: Long,
    durationMs: Long,
    enabled: Boolean,
    onSeek: (Long) -> Unit
) {
    val safeDuration = durationMs.coerceAtLeast(1L)
    val fraction = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    Canvas(
        Modifier.fillMaxWidth().height(30.dp)
            .pointerInput(safeDuration, enabled) {
                if (enabled) {
                    detectTapGestures { offset ->
                        val ratio = (offset.x / size.width).coerceIn(0f, 1f)
                        onSeek((ratio * safeDuration).toLong())
                    }
                }
            }
            .pointerInput(safeDuration, enabled) {
                if (enabled) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        val ratio = (change.position.x / size.width).coerceIn(0f, 1f)
                        onSeek((ratio * safeDuration).toLong())
                    }
                }
            }
    ) {
        val centerY = size.height / 2f
        val count = 58
        val gap = 3.dp.toPx()
        val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(1f)
        val playedUntil = size.width * fraction
        for (index in 0 until count) {
            val wave = (0.22f + (kotlin.math.abs(kotlin.math.sin(index * 1.17f)) * 0.48f) +
                (kotlin.math.abs(kotlin.math.cos(index * 0.43f)) * 0.22f)).coerceIn(0.18f, 0.92f)
            val barHeight = size.height * wave
            val x = index * (barWidth + gap)
            val color = if (x <= playedUntil) Emerald else Color(0xFF46504D)
            drawLine(color, androidx.compose.ui.geometry.Offset(x + barWidth / 2f, centerY - barHeight / 2f),
                androidx.compose.ui.geometry.Offset(x + barWidth / 2f, centerY + barHeight / 2f),
                strokeWidth = barWidth, cap = StrokeCap.Round)
        }
        drawCircle(Emerald, radius = 3.dp.toPx(),
            center = androidx.compose.ui.geometry.Offset(playedUntil.coerceIn(0f, size.width), centerY))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(formatDuration(positionMs), color = TextSecondary, fontSize = 11.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
        Text(formatDuration(durationMs), color = TextSecondary, fontSize = 11.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
    }
}

@Composable
private fun UpNextHandle(
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.width(38.dp).height(3.dp).clip(CircleShape)
            .background(Color.White.copy(alpha = 0.22f)))
        Spacer(Modifier.height(5.dp))
        Text("UP NEXT", color = TextSecondary.copy(alpha = 0.72f),
            fontSize = 9.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.8.sp)
    }
}

@Composable
private fun PlaybackTransportControls(
    state: PlaybackUiState,
    enabled: Boolean,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPrevious, enabled = enabled, modifier = Modifier.size(54.dp)) {
            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(36.dp))
        }
        IconButton(
            onClick = onPlayPause,
            enabled = enabled,
            modifier = Modifier.size(76.dp).clip(CircleShape).background(Emerald)
        ) {
            Icon(if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (state.isPlaying) "Pause" else "Play",
                tint = Color.Black, modifier = Modifier.size(42.dp))
        }
        IconButton(onClick = onNext, enabled = enabled, modifier = Modifier.size(54.dp)) {
            Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(36.dp))
        }
    }
}

@Composable
private fun PlaybackModeControls(
    state: PlaybackUiState,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    onOpenQueue: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onShuffle, modifier = Modifier.size(52.dp)) {
            Icon(Icons.Rounded.Shuffle, contentDescription = "Shuffle",
                tint = if (state.shuffleEnabled) Emerald else TextSecondary, modifier = Modifier.size(23.dp))
        }
        IconButton(onClick = onRepeat, modifier = Modifier.size(52.dp)) {
            Icon(if (state.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                contentDescription = "Repeat",
                tint = if (state.repeatMode == Player.REPEAT_MODE_OFF) TextSecondary else Emerald,
                modifier = Modifier.size(23.dp))
        }
        IconButton(onClick = onOpenQueue, modifier = Modifier.size(52.dp)) {
            Icon(Icons.Rounded.QueueMusic, contentDescription = "Open queue", tint = Color.White, modifier = Modifier.size(23.dp))
        }
    }
}

@Composable
private fun QueueScreen(
    state: PlaybackUiState,
    onBack: () -> Unit,
    onPlay: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    onRemove: (Int) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier.fillMaxSize().background(Color.Black).padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "Back to player", tint = Color.White)
            }
            Column(Modifier.weight(1f)) {
                Text("PLAYING QUEUE", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Text("${state.queueSongs.size} tracks", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = onClear, enabled = state.queueSongs.isNotEmpty()) {
                Text("Clear", color = if (state.queueSongs.isNotEmpty()) Emerald else TextSecondary)
            }
        }
        Spacer(Modifier.height(12.dp))
        if (state.queueSongs.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.QueueMusic, contentDescription = null, tint = Emerald, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("Your queue is empty", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text("Choose a song to start playing.", color = TextSecondary, fontSize = 13.sp)
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(state.queueSongs, key = { _, song -> song.id }) { index, song ->
                    val isCurrent = index == state.currentQueueIndex
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .background(if (isCurrent) Emerald.copy(alpha = 0.13f) else Surface)
                            .clickable { onPlay(index) }.padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ArtworkCover(song, Modifier.size(46.dp))
                        Column(Modifier.weight(1f).padding(start = 12.dp, end = 6.dp)) {
                            Text(song.title, color = if (isCurrent) Emerald else Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Text(if (isCurrent) "Now playing · ${song.artist}" else song.artist, color = TextSecondary, fontSize = 12.sp, maxLines = 1)
                        }
                        Text(formatDuration(song.durationMs), color = TextSecondary, fontSize = 11.sp)
                        Column {
                            IconButton(onClick = { onMove(index, index - 1) }, enabled = index > 0, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Move up", tint = if (index > 0) Color.White else TextSecondary)
                            }
                            IconButton(onClick = { onMove(index, index + 1) }, enabled = index < state.queueSongs.lastIndex, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Move down", tint = if (index < state.queueSongs.lastIndex) Color.White else TextSecondary)
                            }
                        }
                        IconButton(onClick = { onRemove(index) }, modifier = Modifier.size(38.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remove from queue", tint = TextSecondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtworkCover(song: Song?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val artwork by produceState<ImageBitmap?>(initialValue = null, key1 = song?.albumArtUri) {
        value = withContext(Dispatchers.IO) {
            song?.albumArtUri?.let { uri ->
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it)?.asImageBitmap() }
                }.getOrNull()
            }
        }
    }
    val palettes = listOf(
        listOf(Color(0xFF174D43), Color(0xFF102B36)),
        listOf(Color(0xFF49335F), Color(0xFF1C2344)),
        listOf(Color(0xFF76502D), Color(0xFF30251D)),
        listOf(Color(0xFF28506A), Color(0xFF172A45)),
        listOf(Color(0xFF65404A), Color(0xFF30212F))
    )
    val paletteIndex = ((song?.title?.hashCode() ?: 0) and Int.MAX_VALUE) % palettes.size
    val monogram = song?.title.orEmpty().split(Regex("\\s+"))
        .filter { it.isNotBlank() }.take(2).mapNotNull { it.firstOrNull()?.uppercaseChar() }
        .joinToString("").ifBlank { "♪" }
    Box(
        modifier.clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(palettes[paletteIndex])),
        contentAlignment = Alignment.Center
    ) {
        if (artwork != null) {
            Image(bitmap = artwork!!, contentDescription = song?.album?.takeIf { it.isNotBlank() } ?: "Album artwork", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val compactCover = maxWidth < 80.dp
                if (!compactCover) {
                    Canvas(Modifier.fillMaxSize()) {
                        val center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f)
                        val radius = size.minDimension * 0.39f
                        drawCircle(Color.Black.copy(alpha = 0.20f), radius = radius, center = center)
                        for (groove in 1..8) {
                            drawCircle(
                                color = Color.White.copy(alpha = if (groove % 2 == 0) 0.075f else 0.045f),
                                radius = radius * (0.30f + groove * 0.085f),
                                center = center,
                                style = Stroke(width = size.minDimension * 0.0035f)
                            )
                        }
                        drawCircle(Color.Black.copy(alpha = 0.30f), radius = radius * 0.16f, center = center)
                        drawCircle(Emerald.copy(alpha = 0.75f), radius = radius * 0.035f, center = center)
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        monogram,
                        color = Color.White.copy(alpha = 0.96f),
                        fontSize = if (compactCover) 17.sp else 38.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = if (compactCover) 0.sp else 3.sp,
                        maxLines = 1
                    )
                    if (!compactCover) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            song?.album?.takeIf { it.isNotBlank() }?.uppercase(Locale.getDefault()) ?: "AUDIOBOX SESSIONS",
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyLibraryState(message: String, actionLabel: String, modifier: Modifier = Modifier, onAction: () -> Unit) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Rounded.LibraryMusic, contentDescription = null, tint = Emerald, modifier = Modifier.size(40.dp))
            Spacer(Modifier.height(14.dp))
            Text(message, color = TextSecondary, fontSize = 13.sp)
            Spacer(Modifier.height(18.dp))
            Button(onClick = onAction, colors = ButtonDefaults.buttonColors(containerColor = Emerald, contentColor = Color.Black)) {
                Text(actionLabel, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

private fun formatDuration(durationMs: Long): String {
    val totalSeconds = durationMs.coerceAtLeast(0L) / 1_000
    return String.format(Locale.getDefault(), "%d:%02d", totalSeconds / 60, totalSeconds % 60)
}

 
private fun formattedTrackTitle(song: Song): String {
    val source = song.title.ifBlank { song.fileName.substringBeforeLast('.') }
    return AudioLibraryRules.cleanTitle(source)
}

private fun displayArtist(song: Song): String =
    song.artist.takeIf { it.isNotBlank() && !it.equals("unknown artist", true) } ?: "Local track"

private fun trackTechnicalMetadata(song: Song): String {
    val raw = "${song.fileName} ${song.title}"
    val bitrate = Regex("(?i)(\\d{2,4})\\s*k").find(raw)?.groupValues?.getOrNull(1)
    val format = song.fileName.substringAfterLast('.', "").uppercase(Locale.ROOT)
        .takeIf { it in setOf("MP3", "M4A", "AAC", "FLAC", "WAV", "OGG", "OPUS") } ?: "LOCAL AUDIO"
    return listOfNotNull(bitrate?.let { "$it kbps" }, "Local $format").joinToString(" · ")
}

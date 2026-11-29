package com.hexarhythm

import android.os.Bundle
import android.content.ComponentName
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.AssistChip
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Ink = Color(0xFF090A0F)
private val Panel = Color(0xFF171923)
private val Muted = Color(0xFF9699AA)
private val Violet = Color(0xFF9B7BFF)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = Ink,
                    surface = Panel,
                    primary = Violet,
                    onBackground = Color.White,
                    onSurface = Color.White
                )
            ) {
                HexarhythmApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HexarhythmApp() {
    var selectedTab by remember { mutableStateOf("Home") }
    var query by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<Track>>(emptyList()) }
    var selectedTrack by remember { mutableStateOf<Track?>(null) }
    var isSearching by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var menuTrack by remember { mutableStateOf<Track?>(null) }
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    val artworkWidth = minOf(screenWidth * 0.82f, screenHeight * 0.34f, 380.dp)
    var importedTracks by remember { mutableStateOf(LocalMusicStore.load(context)) }
    var importError by remember { mutableStateOf<String?>(null) }
    val importScope = rememberCoroutineScope()
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            importScope.launch {
                val result = withContext(Dispatchers.IO) { runCatching { LocalMusicStore.import(context, uri) } }
                result.onSuccess { track ->
                    importedTracks = LocalMusicStore.load(context)
                    importError = null
                }.onFailure { error -> importError = error.message ?: "Could not import this audio file." }
            }
        }
    }
    var trendingTracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var trendingLoading by remember { mutableStateOf(true) }
    var trendingError by remember { mutableStateOf(false) }
    var trendingRetry by remember { mutableStateOf(0) }
    var recentlyPlayed by remember { mutableStateOf(TrackStore.loadRecentTracks(context)) }
    var recentSearches by remember { mutableStateOf(TrackStore.loadSearches(context)) }
    var crossfadeEnabled by remember { mutableStateOf(context.getSharedPreferences("playback_settings", 0).getBoolean("crossfade_enabled", true)) }
    var crossfadeSeconds by remember { mutableStateOf(context.getSharedPreferences("playback_settings", 0).getInt("crossfade_seconds", 4).coerceIn(2, 12).toFloat()) }
    var isPlaying by remember { mutableStateOf(false) }
    var isPlayerExpanded by remember { mutableStateOf(false) }
    var showCrossfadeControls by remember { mutableStateOf(false) }
    var playbackPosition by remember { mutableStateOf(0L) }
    var playbackDuration by remember { mutableStateOf(0L) }
    var showLyrics by remember { mutableStateOf(false) }
    var lyrics by remember { mutableStateOf<TrackLyrics?>(null) }
    var lyricsLoading by remember { mutableStateOf(false) }
    var lyricsRetry by remember { mutableStateOf(0) }
    val lyricsListState = rememberLazyListState()
    var favorites by remember { mutableStateOf(TrackStore.loadFavorites(context)) }
    var player by remember { mutableStateOf<MediaController?>(null) }
    var queueVersion by remember { mutableStateOf(0) }
    var shuffleEnabled by remember { mutableStateOf(false) }
    var repeatMode by remember { mutableStateOf(Player.REPEAT_MODE_OFF) }

    DisposableEffect(context) {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener(
            { player = runCatching { future.get() }.getOrNull() },
            ContextCompat.getMainExecutor(context)
        )
        onDispose {
            MediaController.releaseFuture(future)
            player = null
        }
    }

    LaunchedEffect(player) {
        while (player != null) {
            val activePlayer = player
            isPlaying = activePlayer?.isPlaying == true
            playbackPosition = activePlayer?.currentPosition?.coerceAtLeast(0L) ?: 0L
            playbackDuration = activePlayer?.duration?.takeIf { it > 0L } ?: 0L
            shuffleEnabled = activePlayer?.shuffleModeEnabled == true
            repeatMode = activePlayer?.repeatMode ?: Player.REPEAT_MODE_OFF
            kotlinx.coroutines.delay(900)
        }
    }

    DisposableEffect(player, searchResults, favorites, importedTracks) {
        val controller = player
        val listener = object : Player.Listener {
            override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
                queueVersion++
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (mediaItem == null) return
                val streamUrl = mediaItem.localConfiguration?.uri?.toString().orEmpty()
                val knownTrack = (searchResults + favorites + importedTracks).firstOrNull {
                    it.id == mediaItem.mediaId || it.streamUrl == streamUrl
                }
                selectedTrack = knownTrack ?: Track(
                    id = mediaItem.mediaId,
                    title = mediaItem.mediaMetadata.title?.toString()?.ifBlank { "Unknown track" } ?: "Unknown track",
                    artist = mediaItem.mediaMetadata.artist?.toString()?.ifBlank { "Unknown artist" } ?: "Unknown artist",
                    genre = "",
                    artworkUrl = mediaItem.mediaMetadata.artworkUri?.toString(),
                    durationSeconds = 0,
                    streamUrl = streamUrl
                )
                isPlaying = controller?.isPlaying == true
                selectedTrack?.let { TrackStore.addRecent(context, it); recentlyPlayed = TrackStore.loadRecentTracks(context) }
            }

            override fun onIsPlayingChanged(isPlayingNow: Boolean) {
                isPlaying = isPlayingNow
            }
        }
        controller?.addListener(listener)
        onDispose { controller?.removeListener(listener) }
    }

    LaunchedEffect(selectedTrack?.id, lyricsRetry) {
        val track = selectedTrack
        lyrics = null
        showLyrics = false
        if (track != null) {
            lyricsLoading = true
            lyrics = runCatching { LyricsRepository.findLyrics(track) }.getOrNull()
            lyricsLoading = false
        }
    }

    val preferredGenre = remember(recentlyPlayed) {
        recentlyPlayed.map { it.genre.trim() }
            .filter { it.isNotBlank() }
            .groupingBy { it }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key
    }
    val personalizedTracks = remember(recentlyPlayed, trendingTracks, preferredGenre) {
        if (preferredGenre.isNullOrBlank()) emptyList()
        else trendingTracks.filter { track ->
            track.genre.equals(preferredGenre, ignoreCase = true) &&
                recentlyPlayed.none { recent -> recent.id == track.id }
        }.take(10)
    }

    val displayedSearchTracks = remember(query, searchResults, importedTracks) {
        if (query.isBlank()) emptyList()
        else (searchResults + importedTracks.filter {
            it.title.contains(query, ignoreCase = true) || it.artist.contains(query, ignoreCase = true)
        }).distinctBy { it.id }
    }

    val activeLyricIndex = lyrics?.lines?.indexOfLast { it.timestampMs <= playbackPosition } ?: -1

    LaunchedEffect(showLyrics, activeLyricIndex) {
        if (showLyrics && activeLyricIndex >= 0 && lyrics?.isSynced == true && lyrics?.lines?.isNotEmpty() == true) {
            lyricsListState.animateScrollToItem(activeLyricIndex)
        }
    }

    LaunchedEffect(trendingRetry) {
        trendingLoading = true
        trendingError = false
        val result = runCatching { AudiusRepository.trendingTracks() }
        trendingTracks = result.getOrDefault(emptyList())
        trendingError = result.isFailure
        trendingLoading = false
    }

    LaunchedEffect(query, selectedTab) {
        if (selectedTab == "Search" && query.trim().length >= 2) {
            delay(400)
            isSearching = true
            searchError = null
            try {
                searchResults = AudiusRepository.searchTracks(query)
                if (searchResults.isNotEmpty()) {
                    TrackStore.addSearch(context, query.trim())
                    recentSearches = TrackStore.loadSearches(context)
                }
            } catch (error: Exception) {
                searchResults = emptyList()
                searchError = error.message ?: "Couldn't load search results."
            } finally {
                isSearching = false
            }
        } else {
            searchResults = emptyList()
            searchError = null
            isSearching = false
        }
    }

    fun mediaItem(track: Track): MediaItem {
        val metadata = androidx.media3.common.MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setArtworkUri(track.artworkUrl?.let { android.net.Uri.parse(it) })
            .build()
        return MediaItem.Builder().setMediaId(track.id).setUri(track.streamUrl).setMediaMetadata(metadata).build()
    }

    fun playTrack(track: Track, queueContext: List<Track>? = null) {
        selectedTrack = track
        TrackStore.addRecent(context, track)
        recentlyPlayed = TrackStore.loadRecentTracks(context)
        player?.let { controller ->
            val list = queueContext?.takeIf { l -> l.any { it.id == track.id } }?.take(50)
            if (list != null && list.any { it.id == track.id }) {
                // Spotify-style: tapping a track queues the rest of its list so crossfade has a next track.
                controller.setMediaItems(list.map { mediaItem(it) }, list.indexOfFirst { it.id == track.id }, 0L)
            } else {
                controller.setMediaItem(mediaItem(track))
            }
            controller.prepare()
            controller.play()
            isPlaying = true
        }
    }

    fun toggleFavorite(track: Track) {
        favorites = if (favorites.any { it.id == track.id }) favorites.filterNot { it.id == track.id } else favorites + track
        TrackStore.saveFavorites(context, favorites)
    }

    fun addToQueue(track: Track) {
        val controller = player ?: return
        if (controller.mediaItemCount == 0) {
            playTrack(track)
            return
        }
        controller.addMediaItem(mediaItem(track))
        queueVersion++
        android.widget.Toast.makeText(context, "Added to queue", android.widget.Toast.LENGTH_SHORT).show()
    }

    fun playNext(track: Track) {
        val controller = player ?: return
        if (controller.mediaItemCount == 0) {
            playTrack(track)
            return
        }
        controller.addMediaItem(controller.currentMediaItemIndex + 1, mediaItem(track))
        queueVersion++
        android.widget.Toast.makeText(context, "Playing next", android.widget.Toast.LENGTH_SHORT).show()
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Ink) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            if (!isPlayerExpanded) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(40.dp).background(Brush.linearGradient(listOf(Violet, Color(0xFF54D6C8))), RoundedCornerShape(13.dp)), contentAlignment = Alignment.Center) {
                        Text("♫", color = Ink, fontSize = 24.sp, fontWeight = FontWeight.Black)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("HEXARHYTHM", fontSize = 14.sp, fontWeight = FontWeight.Black, letterSpacing = 1.1.sp, maxLines = 1, softWrap = false)
                        Text("YOUR SOUND. YOUR SPACE.", color = Muted, fontSize = 7.sp, letterSpacing = 0.8.sp, maxLines = 1, softWrap = false)
                    }
                    Text("●", color = Color(0xFF54D6C8), fontSize = 11.sp)
                }
            }
            if (!(selectedTrack != null && isPlayerExpanded)) {
            when (selectedTab) {
                "Search" -> {
                    Column(Modifier.weight(1f)) {
                        Text("Search", fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp))
                        TextField(
                            value = query,
                            onValueChange = { query = it },
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                            placeholder = { Text("What do you want to listen to?", color = Muted) },
                            singleLine = true,
                            shape = RoundedCornerShape(22.dp),
                            colors = TextFieldDefaults.colors(focusedContainerColor = Panel, unfocusedContainerColor = Panel, focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent)
                        )
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Trending", "Hip-Hop", "Electronic", "Rock", "Pop", "Lo-fi", "R&B", "Dance").forEach { suggestion ->
                                AssistChip(onClick = { query = if (suggestion == "Trending") "" else suggestion }, label = { Text(suggestion) })
                            }
                        }
                        if (query.isBlank()) {
                            Text("RECENT SEARCHES", color = Violet, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp, modifier = Modifier.padding(start = 22.dp, top = 8.dp, bottom = 6.dp))
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                recentSearches.forEach { term ->
                                    AssistChip(onClick = { query = term }, label = { Text(term, maxLines = 1) })
                                }
                            }
                            Text("TRENDING RIGHT NOW", color = Violet, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp, modifier = Modifier.padding(start = 22.dp, top = 14.dp, bottom = 4.dp))
                            LazyColumn(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp)) {
                                items(trendingTracks, key = { it.id }) { track ->
                                    TrackRow(track, favorites.any { it.id == track.id }, { playTrack(track, trendingTracks) }, { toggleFavorite(track) }, { addToQueue(track) }, { haptics.performHapticFeedback(HapticFeedbackType.LongPress); menuTrack = track })
                                }
                            }
                        } else {
                            when {
                                isSearching -> Text("Finding tracks...", color = Muted, modifier = Modifier.padding(22.dp))
                                searchError != null -> Text("Search unavailable: $searchError", color = Color(0xFFFF8A8A), modifier = Modifier.padding(22.dp))
                                displayedSearchTracks.isEmpty() -> Text(if (query.trim().length < 2) "Type at least two characters to search online, or try a local track title." else "No matching tracks. Try another search.", color = Muted, modifier = Modifier.padding(22.dp))
                                else -> LazyColumn(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)) {
                                    items(displayedSearchTracks, key = { it.id }) { track ->
                                        TrackRow(track, favorites.any { it.id == track.id }, { playTrack(track, displayedSearchTracks) }, { toggleFavorite(track) }, { addToQueue(track) }, { haptics.performHapticFeedback(HapticFeedbackType.LongPress); menuTrack = track })
                                    }
                                }
                            }
                        }
                    }
                }

                "Queue" -> {
                    val activePlayer = player
                    val queueCount = activePlayer?.mediaItemCount ?: 0
                    Column(Modifier.weight(1f)) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text("Up next", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                                Text("$queueCount tracks in your queue", color = Muted, fontSize = 12.sp)
                            }
                            Spacer(Modifier.weight(1f))
                            Text("SHUFFLE", color = if (shuffleEnabled) Violet else Muted, fontSize = 10.sp, modifier = Modifier.clickable {
                                val next = !shuffleEnabled
                                activePlayer?.shuffleModeEnabled = next
                                shuffleEnabled = next
                            }.padding(horizontal = 7.dp, vertical = 10.dp))
                            Text("REPEAT " + when (repeatMode) { Player.REPEAT_MODE_ONE -> "ONE"; Player.REPEAT_MODE_ALL -> "ALL"; else -> "OFF" }, color = if (repeatMode == Player.REPEAT_MODE_OFF) Muted else Violet, fontSize = 10.sp, modifier = Modifier.clickable {
                                val next = when (repeatMode) { Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL; Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE; else -> Player.REPEAT_MODE_OFF }
                                activePlayer?.repeatMode = next
                                repeatMode = next
                            }.padding(horizontal = 7.dp, vertical = 10.dp))
                            Text("CLEAR", color = Violet, fontSize = 11.sp, modifier = Modifier.clickable {
                                activePlayer?.clearMediaItems()
                                queueVersion++
                            }.padding(10.dp))
                        }
                        if (queueCount == 0) {
                            Text("Your queue is empty. Add tracks with the ＋ button while exploring.", color = Muted, modifier = Modifier.padding(22.dp))
                        } else {
                            LazyColumn(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)) {
                                items(queueCount) { index ->
                                    val item = activePlayer?.getMediaItemAt(index)
                                    val metadata = item?.mediaMetadata
                                    val title = metadata?.title?.toString().orEmpty().ifBlank { "Unknown track" }
                                    val artist = metadata?.artist?.toString().orEmpty().ifBlank { "Unknown artist" }
                                    val artwork = metadata?.artworkUri?.toString()
                                    val isCurrent = activePlayer?.currentMediaItemIndex == index
                                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        if (artwork != null) {
                                            AsyncImage(model = artwork, contentDescription = "Track artwork", modifier = Modifier.size(48.dp).background(Panel, RoundedCornerShape(10.dp)))
                                        } else {
                                            Box(Modifier.size(48.dp).background(Panel, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                                                Text("♫", color = Violet, fontSize = 22.sp)
                                            }
                                        }
                                        Column(Modifier.weight(1f).padding(start = 12.dp, end = 6.dp).clickable {
                                            activePlayer?.seekToDefaultPosition(index)
                                            activePlayer?.play()
                                        }) {
                                            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = if (isCurrent) Violet else Color.White, maxLines = 1)
                                            Text(if (isCurrent) "NOW PLAYING · $artist" else artist, color = Muted, fontSize = 11.sp, maxLines = 1)
                                        }
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text("↑", color = if (index > 0) Muted else Color.DarkGray, modifier = Modifier.clickable(enabled = index > 0) {
                                                activePlayer?.moveMediaItem(index, index - 1)
                                                queueVersion++
                                            }.padding(horizontal = 12.dp, vertical = 3.dp))
                                            Text("↓", color = if (index < queueCount - 1) Muted else Color.DarkGray, modifier = Modifier.clickable(enabled = index < queueCount - 1) {
                                                activePlayer?.moveMediaItem(index, index + 1)
                                                queueVersion++
                                            }.padding(horizontal = 12.dp, vertical = 3.dp))
                                        }
                                        Text("×", color = Muted, fontSize = 20.sp, modifier = Modifier.clickable {
                                            activePlayer?.removeMediaItem(index)
                                            queueVersion++
                                        }.padding(start = 10.dp, end = 4.dp))
                                    }
                                }
                            }
                        }
                    }
                    queueVersion
                }
                "Settings" -> {
                    Column(Modifier.weight(1f).padding(horizontal = 22.dp, vertical = 18.dp)) {
                        Text("Settings", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                        Text("Tune your listening experience.", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp, bottom = 24.dp))
                        Row(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(16.dp)).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Automatic crossfade", fontWeight = FontWeight.SemiBold)
                                Text("Blend into the next queued track.", color = Muted, fontSize = 12.sp)
                            }
                            androidx.compose.material3.Switch(
                                checked = crossfadeEnabled,
                                onCheckedChange = {
                                    crossfadeEnabled = it
                                    context.getSharedPreferences("playback_settings", 0).edit().putBoolean("crossfade_enabled", it).apply()
                                }
                            )
                        }
                        Spacer(Modifier.height(22.dp))
                        Text("CROSSFADE DURATION", color = Violet, fontSize = 10.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
                        Text("${crossfadeSeconds.toInt()} seconds", fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                        Slider(
                            value = crossfadeSeconds,
                            onValueChange = { crossfadeSeconds = it },
                            onValueChangeFinished = {
                                context.getSharedPreferences("playback_settings", 0).edit().putInt("crossfade_seconds", crossfadeSeconds.toInt()).apply()
                            },
                            valueRange = 2f..12f,
                            steps = 9,
                            enabled = crossfadeEnabled
                        )
                        Text("Crossfade starts near the end of a track when another track is queued and ready.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                        Spacer(Modifier.height(26.dp))
                        Text("AUDIO PLAYBACK", color = Violet, fontSize = 10.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(10.dp))
                        Column(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(16.dp)).padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Streaming quality", fontWeight = FontWeight.SemiBold)
                                    Text("Best quality supplied by the music source", color = Muted, fontSize = 12.sp)
                                }
                                Text("AUTO", color = Color(0xFF54D6C8), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(10.dp))
                            Text("Hexarhythm does not compress or re-encode streams. Available quality depends on the original upload and Audius stream. Your Bluetooth device and Android audio settings also affect the final output.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                        }
                    }
                }
                "Library" -> {
                    Column(Modifier.weight(1f)) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Your library", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = { importLauncher.launch(arrayOf("audio/*")) }) {
                                Text("+ IMPORT", color = Violet, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (importError != null) {
                            Text(importError ?: "", color = Color(0xFFFF8A8A), fontSize = 12.sp, modifier = Modifier.padding(horizontal = 22.dp))
                        }
                        LazyColumn(
                            Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)
                        ) {
                            item {
                                Text("IMPORTED MUSIC  ·  ${importedTracks.size}", color = Violet, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp, modifier = Modifier.padding(horizontal = 2.dp, vertical = 8.dp))
                                Text(
                                    "USING ${formatStorageSize(importedTracks.sumOf { LocalMusicStore.fileSize(it) })} OF APP STORAGE",
                                    color = Muted,
                                    fontSize = 10.sp,
                                    letterSpacing = 0.8.sp,
                                    modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
                                )
                                if (importedTracks.isEmpty()) {
                                    Text("Import audio files to keep a private copy inside Hexarhythm. You can delete the original files afterward.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 8.dp))
                                }
                            }
                            items(importedTracks, key = { "imported_${it.id}" }) { track ->
                                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(48.dp).background(Panel, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                                        Text("♫", color = Violet, fontSize = 22.sp)
                                    }
                                    Column(Modifier.weight(1f).padding(start = 12.dp).clickable { playTrack(track, importedTracks) }) {
                                        Text(track.title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
                                        Text(track.artist + " · On this device", color = Muted, fontSize = 11.sp, maxLines = 1)
                                        Text(formatStorageSize(LocalMusicStore.fileSize(track)), color = Muted, fontSize = 10.sp)
                                    }
                                    Text(if (favorites.any { it.id == track.id }) "♥" else "♡", color = if (favorites.any { it.id == track.id }) Violet else Muted, fontSize = 19.sp, modifier = Modifier.clickable { toggleFavorite(track) }.padding(8.dp))
                                    Text("＋", color = Muted, fontSize = 18.sp, modifier = Modifier.clickable { addToQueue(track) }.padding(8.dp))
                                    Text("▶", color = Violet, modifier = Modifier.clickable { playTrack(track) }.padding(8.dp))
                                    Text("×", color = Muted, fontSize = 20.sp, modifier = Modifier.clickable {
                                        LocalMusicStore.delete(context, track)
                                        importedTracks = LocalMusicStore.load(context)
                                        if (selectedTrack?.id == track.id) {
                                            player?.stop()
                                            selectedTrack = null
                                        }
                                    }.padding(8.dp))
                                }
                            }
                            item {
                                Text("FAVORITE TRACKS  ·  " + favorites.size, color = Violet, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp, modifier = Modifier.padding(horizontal = 2.dp, vertical = 12.dp))
                                if (favorites.isEmpty()) {
                                    Text("Save tracks with the heart icon and they will stay here.", color = Muted, modifier = Modifier.padding(vertical = 8.dp))
                                }
                            }
                            items(favorites, key = { "favorite_${it.id}" }) { track ->
                                TrackRow(track, true, { playTrack(track, favorites) }, { toggleFavorite(track) }, { addToQueue(track) }, { haptics.performHapticFeedback(HapticFeedbackType.LongPress); menuTrack = track })
                            }
                        }
                    }
                }
                else -> {
                    LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 22.dp)) {
                        item {
                            Text("GOOD MUSIC, ON REPEAT.", color = Violet, fontSize = 10.sp, letterSpacing = 1.8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 22.dp, top = 8.dp))
                            Text(if (recentlyPlayed.isEmpty()) "Find your\nown rhythm." else "Welcome back.", fontSize = 34.sp, lineHeight = 39.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 22.dp, vertical = 8.dp))
                            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp).background(Panel, RoundedCornerShape(18.dp)).clickable { selectedTab = "Search" }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("⌕", color = Muted, fontSize = 22.sp)
                                Text("Search songs, artists, albums...", color = Muted, fontSize = 14.sp, modifier = Modifier.padding(start = 10.dp))
                            }
                        }
                        if (recentlyPlayed.isNotEmpty()) {
                            item {
                                Text("JUMP BACK IN", color = Violet, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp, modifier = Modifier.padding(start = 22.dp, top = 16.dp, bottom = 10.dp))
                                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    items(recentlyPlayed.take(10), key = { "recent_${it.id}" }) { track ->
                                        DiscoveryTrackCard(track, { playTrack(track, recentlyPlayed.take(10)) }, { haptics.performHapticFeedback(HapticFeedbackType.LongPress); menuTrack = track })
                                    }
                                }
                            }
                        }
                        if (personalizedTracks.isNotEmpty() && preferredGenre != null) {
                            item {
                                Text("MADE FOR YOUR ROTATION", color = Violet, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp, modifier = Modifier.padding(start = 22.dp, top = 22.dp, bottom = 4.dp))
                                Text("More ${preferredGenre} based on your listening", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(start = 22.dp, bottom = 10.dp))
                                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    items(personalizedTracks, key = { "personal_${it.id}" }) { track ->
                                        DiscoveryTrackCard(track, { playTrack(track, personalizedTracks) }, { haptics.performHapticFeedback(HapticFeedbackType.LongPress); menuTrack = track })
                                    }
                                }
                            }
                        }
                        item {
                            Text("TRENDING THIS WEEK", color = Violet, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp, modifier = Modifier.padding(start = 22.dp, top = 22.dp, bottom = 10.dp))
                            LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                items(trendingTracks.take(20), key = { "trend_${it.id}" }) { track ->
                                    DiscoveryTrackCard(track, { playTrack(track, trendingTracks.take(20)) }, { haptics.performHapticFeedback(HapticFeedbackType.LongPress); menuTrack = track })
                                }
                            }
                            if (trendingLoading) {
                                Text("Loading trending tracks...", color = Muted, modifier = Modifier.padding(22.dp))
                            } else if (trendingError) {
                                Text("Could not load trending tracks. Check your connection and try again.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp).clickable {
                                    trendingRetry++
                                })
                            } else if (trendingTracks.isEmpty()) {
                                Text("No trending tracks are available right now.", color = Muted, modifier = Modifier.padding(22.dp))
                            }
                            Text("Explore more music in Search.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 22.dp, vertical = 16.dp).clickable { selectedTab = "Search" })
                        }
                    }
                }

            }

            }
            if (selectedTrack != null && isPlayerExpanded) {
                val track = selectedTrack!!
                Column(Modifier.weight(1f).fillMaxWidth().navigationBarsPadding()) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(48.dp)
                                .semantics { contentDescription = "Minimize player" }
                                .clickable { isPlayerExpanded = false; showLyrics = false },
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(Modifier.size(24.dp)) {
                                val stroke = 2.5.dp.toPx()
                                val w = size.width
                                val h = size.height
                                drawLine(Color.White, Offset(w * 0.12f, h * 0.35f), Offset(w * 0.5f, h * 0.68f), strokeWidth = stroke, cap = StrokeCap.Round)
                                drawLine(Color.White, Offset(w * 0.5f, h * 0.68f), Offset(w * 0.88f, h * 0.35f), strokeWidth = stroke, cap = StrokeCap.Round)
                            }
                        }
                        if (showLyrics) {
                            Text("BACK TO PLAYER", color = Violet, fontSize = 11.sp, modifier = Modifier.clickable { showLyrics = false }.padding(10.dp))
                        }
                        Spacer(Modifier.weight(1f))
                        if (showLyrics) {
                            Text("LYRICS", color = Muted, fontSize = 10.sp, letterSpacing = 2.sp, modifier = Modifier.padding(end = 12.dp))
                        }
                    }
                    if (showLyrics) {
                        Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(track.title, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text(track.artist, color = Muted, fontSize = 13.sp, maxLines = 1)
                            when {
                                lyricsLoading -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    Text("Finding lyrics...", color = Muted)
                                }
                                lyrics == null -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    Text(
                                        "Lyrics are not available yet. TAP TO TRY AGAIN",
                                        color = Muted,
                                        modifier = Modifier.clickable { lyricsRetry++ }.padding(24.dp)
                                    )
                                }
                                else -> {
                                    if (!lyrics!!.isSynced) {
                                        Text("UNSYNCED LYRICS", color = Violet, fontSize = 10.sp, modifier = Modifier.padding(8.dp))
                                    }
                                    LazyColumn(state = lyricsListState, modifier = Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(vertical = 24.dp)) {
                                        items(lyrics!!.lines.size) { index ->
                                            val line = lyrics!!.lines[index]
                                            val active = lyrics!!.isSynced && index == activeLyricIndex
                                            Text(
                                                line.text,
                                                color = if (active) Color.White else Muted,
                                                fontSize = if (active) 23.sp else 18.sp,
                                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                                lineHeight = if (active) 31.sp else 27.sp,
                                                modifier = Modifier.fillMaxWidth().clickable {
                                                    if (lyrics!!.isSynced) {
                                                        player?.seekTo(line.timestampMs)
                                                        playbackPosition = line.timestampMs
                                                    }
                                                }.padding(vertical = 10.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.Center) {
                                Text("PREV", color = Color.White, fontSize = 12.sp, modifier = Modifier.clickable { player?.seekToPreviousMediaItem() }.padding(12.dp))
                                Text(if (isPlaying) "PAUSE" else "PLAY", color = Violet, fontSize = 12.sp, modifier = Modifier.clickable {
                                    if (isPlaying) player?.pause() else player?.play()
                                    isPlaying = !isPlaying
                                }.padding(12.dp))
                                Text("NEXT", color = Color.White, fontSize = 12.sp, modifier = Modifier.clickable { player?.seekToNextMediaItem() }.padding(12.dp))
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            if (track.artworkUrl != null) {
                                AsyncImage(
                                    model = track.artworkUrl,
                                    contentDescription = "Album artwork",
                                    modifier = Modifier.size(artworkWidth).background(Panel, RoundedCornerShape(24.dp))
                                )
                            } else {
                                Box(
                                    Modifier.size(artworkWidth).background(
                                        Brush.linearGradient(listOf(Color(0xFF392B65), Color(0xFF172D3D))),
                                        RoundedCornerShape(24.dp)
                                    ),
                                    contentAlignment = Alignment.Center
                                ) { Text("♫", fontSize = 82.sp, color = Color.White) }
                            }
                            Spacer(Modifier.height(20.dp))
                            Text(track.title, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text(track.artist, color = Muted, fontSize = 15.sp, maxLines = 1)
                            Spacer(Modifier.height(12.dp))
                            Slider(
                                value = if (playbackDuration > 0L) playbackPosition.coerceAtMost(playbackDuration).toFloat() else 0f,
                                onValueChange = { playbackPosition = it.toLong() },
                                onValueChangeFinished = { player?.seekTo(playbackPosition) },
                                valueRange = 0f..(playbackDuration.coerceAtLeast(1L).toFloat())
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(formatPlaybackTime(playbackPosition), color = Muted, fontSize = 11.sp)
                                Text(formatPlaybackTime(playbackDuration), color = Muted, fontSize = 11.sp)
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("⏮", color = Color.White, fontSize = 30.sp, modifier = Modifier.clickable {
                                    player?.seekToPreviousMediaItem()
                                }.padding(14.dp))
                                Text(
                                    if (isPlaying) "Ⅱ" else "▶",
                                    color = Violet,
                                    fontSize = 38.sp,
                                    modifier = Modifier.clickable {
                                        if (isPlaying) player?.pause() else player?.play()
                                        isPlaying = !isPlaying
                                    }.padding(horizontal = 26.dp, vertical = 10.dp)
                                )
                                Text("⏭", color = Color.White, fontSize = 30.sp, modifier = Modifier.clickable {
                                    player?.seekToNextMediaItem()
                                }.padding(14.dp))
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                                Text("⤨", color = if (crossfadeEnabled) Violet else Muted, fontSize = 26.sp, modifier = Modifier.clickable { showCrossfadeControls = true }.padding(horizontal = 18.dp, vertical = 8.dp))
                                Text(if (crossfadeEnabled) "CROSSFADE · ${crossfadeSeconds.toInt()}s" else "CROSSFADE OFF", color = Muted, fontSize = 10.sp, modifier = Modifier.clickable { showCrossfadeControls = true }.padding(8.dp))
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "LYRICS",
                                color = Violet,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.background(Panel, RoundedCornerShape(18.dp))
                                    .clickable { showLyrics = true }
                                    .padding(horizontal = 24.dp, vertical = 12.dp)
                            )
                            Spacer(Modifier.height(16.dp))
                        }
                    }
                }
            }

            if (showCrossfadeControls) {
                AlertDialog(
                    onDismissRequest = { showCrossfadeControls = false },
                    title = { Text("Crossfade settings") },
                    text = {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Automatic crossfade", fontWeight = FontWeight.SemiBold)
                                    Text("Blend into the next queued track.", color = Muted, fontSize = 12.sp)
                                }
                                androidx.compose.material3.Switch(checked = crossfadeEnabled, onCheckedChange = {
                                    crossfadeEnabled = it
                                    context.getSharedPreferences("playback_settings", 0).edit().putBoolean("crossfade_enabled", it).apply()
                                })
                            }
                            Spacer(Modifier.height(14.dp))
                            Text("${crossfadeSeconds.toInt()} seconds", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Slider(value = crossfadeSeconds, onValueChange = { crossfadeSeconds = it }, onValueChangeFinished = {
                                context.getSharedPreferences("playback_settings", 0).edit().putInt("crossfade_seconds", crossfadeSeconds.toInt()).apply()
                            }, valueRange = 2f..12f, steps = 9, enabled = crossfadeEnabled)
                            Text("Set how long the outgoing and incoming tracks overlap.", color = Muted, fontSize = 12.sp)
                        }
                    },
                    confirmButton = { TextButton(onClick = { showCrossfadeControls = false }) { Text("Done", color = Violet) } },
                    containerColor = Panel
                )
            }

            menuTrack?.let { track ->
                ModalBottomSheet(
                    onDismissRequest = { menuTrack = null },
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                    containerColor = Panel
                ) {
                    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 12.dp)) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (track.artworkUrl != null) {
                                AsyncImage(model = track.artworkUrl, contentDescription = "Album artwork", modifier = Modifier.size(56.dp).background(Ink, RoundedCornerShape(10.dp)))
                            } else {
                                Box(Modifier.size(56.dp).background(Ink, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) { Text("♫", color = Violet, fontSize = 24.sp) }
                            }
                            Column(Modifier.padding(start = 14.dp)) {
                                Text(track.title, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1)
                                Text(track.artist, color = Muted, fontSize = 13.sp, maxLines = 1)
                            }
                        }
                        val isFav = favorites.any { it.id == track.id }
                        listOf(
                            "Add to queue" to { addToQueue(track) },
                            "Play next" to { playNext(track) },
                            (if (isFav) "Remove from favorites" else "Add to favorites") to { toggleFavorite(track) }
                        ).forEach { (label, action) ->
                            Text(
                                label,
                                fontSize = 16.sp,
                                modifier = Modifier.fillMaxWidth().clickable { action(); menuTrack = null }.padding(horizontal = 20.dp, vertical = 16.dp)
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = selectedTrack != null && !isPlayerExpanded, enter = fadeIn(), exit = fadeOut()) {
                selectedTrack?.let { track ->
                    Column(Modifier.fillMaxWidth().background(Panel)) {
                        Box(Modifier.fillMaxWidth().height(2.dp).background(Color(0xFF30313D))) {
                            Box(
                                Modifier.fillMaxWidth(
                                    if (playbackDuration > 0L) (playbackPosition.toFloat() / playbackDuration).coerceIn(0f, 1f) else 0f
                                ).height(2.dp).background(Violet)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { isPlayerExpanded = true }.padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (track.artworkUrl != null) {
                                AsyncImage(
                                    model = track.artworkUrl,
                                    contentDescription = "Now playing artwork",
                                    modifier = Modifier.size(44.dp).background(Color(0xFF252633), RoundedCornerShape(8.dp))
                                )
                            } else {
                                Box(
                                    Modifier.size(44.dp).background(
                                        Brush.linearGradient(listOf(Violet, Color(0xFF315B64))),
                                        RoundedCornerShape(8.dp)
                                    ),
                                    contentAlignment = Alignment.Center
                                ) { Text("♫", color = Ink, fontSize = 22.sp) }
                            }
                            Column(Modifier.weight(1f).padding(start = 10.dp, end = 4.dp)) {
                                Text(track.title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
                                Text(track.artist, color = Muted, fontSize = 11.sp, maxLines = 1)
                            }
                            Text("⏮", color = Color.White, fontSize = 17.sp, modifier = Modifier.clickable {
                                player?.seekToPreviousMediaItem()
                            }.padding(horizontal = 5.dp, vertical = 10.dp))
                            Text(
                                if (isPlaying) "Ⅱ" else "▶",
                                color = Violet,
                                fontSize = 21.sp,
                                modifier = Modifier.clickable {
                                    if (isPlaying) player?.pause() else player?.play()
                                    isPlaying = !isPlaying
                                }.padding(horizontal = 7.dp, vertical = 8.dp)
                            )
                            Text("⏭", color = Color.White, fontSize = 17.sp, modifier = Modifier.clickable {
                                player?.seekToNextMediaItem()
                            }.padding(horizontal = 5.dp, vertical = 10.dp))
                            Text(
                                "⤨",
                                color = if (crossfadeEnabled) Violet else Muted,
                                fontSize = 20.sp,
                                modifier = Modifier.clickable { showCrossfadeControls = true }.padding(start = 7.dp, end = 3.dp, top = 8.dp, bottom = 8.dp)
                            )
                        }
                    }
                }
            }

            if (!isPlayerExpanded) NavigationBar(
                containerColor = Color(0xFF101119),
                contentColor = Violet,
                tonalElevation = 0.dp
            ) {
                listOf("Home", "Search", "Queue", "Library", "Settings").forEach { tab ->
                    val selected = selectedTab == tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { selectedTab = tab },
                        icon = {
                            Text(
                                when (tab) { "Home" -> "⌂"; "Search" -> "⌕"; "Queue" -> "♫"; "Library" -> "▤"; else -> "⚙" },
                                fontSize = 21.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        label = { Text(tab, fontSize = 10.sp) },
                        alwaysShowLabel = true,
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Violet,
                            selectedTextColor = Color.White,
                            indicatorColor = Color(0xFF30264D),
                            unselectedIconColor = Muted,
                            unselectedTextColor = Muted
                        )
                    )
                }
            }
        }
    }
}

private fun formatStorageSize(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return "%.1f KB".format(kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return "%.1f MB".format(mb)
    return "%.2f GB".format(mb / 1024.0)
}

private fun formatPlaybackTime(milliseconds: Long): String {
    val totalSeconds = (milliseconds.coerceAtLeast(0L) / 1000L).toInt()
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}


@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DiscoveryTrackCard(track: Track, onClick: () -> Unit, onLongClick: () -> Unit) {
    Column(Modifier.width((LocalConfiguration.current.screenWidthDp.dp * 0.39f).coerceIn(132.dp, 176.dp)).combinedClickable(onClick = onClick, onLongClick = onLongClick)) {
        if (track.artworkUrl != null) {
            AsyncImage(model = track.artworkUrl, contentDescription = "Album artwork for ${track.title}", modifier = Modifier.fillMaxWidth().aspectRatio(1f).background(Panel, RoundedCornerShape(12.dp)))
        } else {
            Box(Modifier.fillMaxWidth().aspectRatio(1f).background(Brush.linearGradient(listOf(Color(0xFF392B65), Color(0xFF172D3D))), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                Text("♫", color = Color.White, fontSize = 42.sp)
            }
        }
        Text(track.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(top = 8.dp))
        Text(track.artist, fontSize = 11.sp, color = Muted, maxLines = 1)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrackRow(track: Track, isFavorite: Boolean, onClick: () -> Unit, onFavorite: () -> Unit, onQueue: () -> Unit, onLongClick: (() -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().combinedClickable(onClick = onClick, onLongClick = onLongClick).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (track.artworkUrl != null) {
            AsyncImage(
                model = track.artworkUrl,
                contentDescription = "Track artwork",
                modifier = Modifier.size(50.dp).background(Panel, RoundedCornerShape(12.dp))
            )
        } else {
            Box(
                Modifier.size(50.dp).background(
                    Brush.linearGradient(listOf(Color(0xFF3E3565), Color(0xFF1D4950))),
                    RoundedCornerShape(12.dp)
                ),
                contentAlignment = Alignment.Center
            ) {
                Text("♫", fontSize = 23.sp, color = Color.White)
            }
        }
        Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
            Text(track.title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
            Text(
                if (track.genre.isBlank()) track.artist else "${track.artist} · ${track.genre}",
                color = Muted,
                fontSize = 12.sp,
                maxLines = 1
            )
        }
        Text(if (isFavorite) "♥" else "♡", color = if (isFavorite) Violet else Muted, fontSize = 19.sp, modifier = Modifier.clickable(onClick = onFavorite).padding(horizontal = 7.dp, vertical = 8.dp))
        Text("＋", color = Muted, fontSize = 18.sp, modifier = Modifier.clickable(onClick = onQueue).padding(horizontal = 7.dp, vertical = 8.dp))
        Text("▶", color = Violet, fontSize = 14.sp)
    }
}

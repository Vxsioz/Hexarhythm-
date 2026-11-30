package com.hexarhythm

import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.Animatable
import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.widget.Toast
import android.content.ComponentName
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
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
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

private val Ink = Color(0xFF000000)
private val Panel = Color(0xFF121216)
private val Muted = Color(0xFF9C9CAB)
private val Violet = Color(0xFF9D6BFF)
private val VioletDeep = Color(0xFF4B2A9B)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleAuthRedirect(intent)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = Ink,
                    surface = Panel,
                    primary = Violet,
                    onPrimary = Ink,
                    secondary = Violet,
                    onSecondary = Ink,
                    primaryContainer = Color(0xFF2A1A52),
                    onPrimaryContainer = Color.White,
                    secondaryContainer = Color(0xFF2A2A32),
                    onSecondaryContainer = Color.White,
                    surfaceVariant = Panel,
                    onSurfaceVariant = Muted,
                    surfaceContainer = Panel,
                    surfaceContainerHigh = Panel,
                    surfaceContainerHighest = Color(0xFF1C1C22),
                    outline = Color(0xFF3A3A44),
                    onBackground = Color.White,
                    onSurface = Color.White
                )
            ) {
                HexarhythmApp()
            }
        }
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAuthRedirect(intent)
    }

    private fun handleAuthRedirect(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme == "hexarhythm" && uri.host == "auth" && uri.path == "/callback") {
            Toast.makeText(this, "Email confirmed. Return to Upload and sign in.", Toast.LENGTH_LONG).show()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HexarhythmApp() {
    var selectedTab by remember { mutableStateOf("Home") }
    var extensionRevision by remember { mutableStateOf(0) }
    var query by remember { mutableStateOf("") }
    var profileQuery by remember { mutableStateOf("") }
    var publicProfileResults by remember { mutableStateOf<List<CommunityPublicProfile>>(emptyList()) }
    var selectedPublicProfile by remember { mutableStateOf<CommunityPublicProfile?>(null) }
    var previewProfileTracks by remember { mutableStateOf<List<CommunityTrack>>(emptyList()) }
    var profileSearchLoading by remember { mutableStateOf(false) }
    val profileSearchScope = rememberCoroutineScope()
    var searchResults by remember { mutableStateOf<List<Track>>(emptyList()) }
    var mainstreamResults by remember { mutableStateOf<List<Track>>(emptyList()) }
    var unavailableResults by remember { mutableStateOf<List<UnavailableEntry>>(emptyList()) }
    var selectedTrack by remember { mutableStateOf<Track?>(null) }
    var resolvingTrackId by remember { mutableStateOf<String?>(null) }
    var playbackRequestId by remember { mutableStateOf(0L) }
    val playbackTracks = remember { mutableMapOf<String, Track>() }
    val fallbackTracker = remember { PlaybackFallbackTracker() }
    val playbackScope = rememberCoroutineScope()
    val queueResolutionSemaphore = remember { Semaphore(3) }
    var isSearching by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var searchWarning by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var menuTrack by remember { mutableStateOf<Track?>(null) }
    var playlists by remember { mutableStateOf(TrackStore.loadPlaylists(context)) }
    var libraryView by remember { mutableStateOf<String?>(null) }
    var showCreatePlaylist by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var playlistPickerTarget by remember { mutableStateOf<Track?>(null) }
    var deletePlaylistId by remember { mutableStateOf<String?>(null) }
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
    var extensionCandidate by remember { mutableStateOf<ThirdPartyExtensionPackage?>(null) }
    var extensionError by remember { mutableStateOf<String?>(null) }
    var installedPackages by remember { mutableStateOf(ThirdPartyExtensionStore.installed(context)) }
    val extensionScope = rememberCoroutineScope()
    val extensionImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            extensionScope.launch {
                val raw = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                            ?: error("Could not read the extension manifest.")
                    }
                }
                raw.onSuccess { json ->
                    runCatching { ThirdPartyExtensionPackage.parse(json) }
                        .onSuccess { manifest ->
                            val error = manifest.validate()
                            if (error == null) {
                                extensionCandidate = manifest
                                extensionError = null
                            } else extensionError = error
                        }
                        .onFailure { extensionError = it.message ?: "Invalid extension manifest." }
                }.onFailure { extensionError = it.message ?: "Could not read the extension manifest." }
            }
        }
    }
    var trendingTracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var trendingLoading by remember { mutableStateOf(true) }
    var trendingError by remember { mutableStateOf(false) }
    var trendingRetry by remember { mutableStateOf(0) }
    var communityTrending by remember { mutableStateOf<List<CommunityTrack>>(emptyList()) }
    var recentlyPlayed by remember { mutableStateOf(TrackStore.loadRecentTracks(context)) }
    var recentSearches by remember { mutableStateOf(TrackStore.loadSearches(context)) }
    var crossfadeEnabled by remember { mutableStateOf(context.getSharedPreferences("playback_settings", 0).getBoolean("crossfade_enabled", true)) }
    var crossfadeSeconds by remember { mutableStateOf(context.getSharedPreferences("playback_settings", 0).getInt("crossfade_seconds", 4).coerceIn(2, 12).toFloat()) }
    var isPlaying by remember { mutableStateOf(false) }
    var isPlayerExpanded by remember { mutableStateOf(false) }
    var showCrossfadeControls by remember { mutableStateOf(false) }
    val clock = remember { PlaybackClock() }
    val homeGreeting = remember {
        when (java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Good morning."
            in 12..17 -> "Good afternoon."
            else -> "Good evening."
        }
    }
    val reducedMotion = remember {
        android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    var audioInfo by remember { mutableStateOf<String?>(null) }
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
    var backPressedOnce by remember { mutableStateOf(false) }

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
            clock.position = activePlayer?.currentPosition?.coerceAtLeast(0L) ?: 0L
            clock.duration = activePlayer?.duration?.takeIf { it > 0L } ?: 0L
            if (isPlayerExpanded) audioInfo = activePlayer?.let { describePlayerAudio(it) }
            shuffleEnabled = activePlayer?.shuffleModeEnabled == true
            repeatMode = activePlayer?.repeatMode ?: Player.REPEAT_MODE_OFF
            // Fast only where something on screen needs it (word-level lyrics), slow otherwise to save battery.
            kotlinx.coroutines.delay(
                when {
                    activePlayer?.isPlaying != true -> 1500L
                    isPlayerExpanded && showLyrics -> 120L
                    isPlayerExpanded -> 250L
                    else -> 1000L
                }
            )
        }
    }

    fun mediaItem(track: Track, playableSource: Track = track): MediaItem {
        // Only eligible, full-length sources may reach the player; the queue keeps the catalogue identity.
        val queueEntry = QueueEntry.of(track, playableSource)
            ?: throw IllegalArgumentException("This song has no eligible full-length in-app source.")
        val metadata = androidx.media3.common.MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setSubtitle(playableSource.source)
            .setArtworkUri(track.artworkUrl?.let { android.net.Uri.parse(it) })
            .setExtras(android.os.Bundle().apply {
                putString(TrackProviderIdentity.EXTRA_PROVIDER_KEY, playableSource.providerKey)
                putString(TrackProviderIdentity.EXTRA_IDENTITY_KEY, queueEntry.identityKey)
            })
            .build()
        val playableUri = AudioSourceRegistry.resolve(playableSource)
            ?: throw IllegalArgumentException("No playable audio provider is available for this track.")
        // Keep the catalogue identity in the queue; only the resolved URI comes from the audio provider.
        return MediaItem.Builder().setMediaId(track.id).setUri(playableUri).setMediaMetadata(metadata).build()
    }

    DisposableEffect(player, searchResults, favorites, importedTracks) {
        val controller = player
        val listener = object : Player.Listener {
            override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
                queueVersion++
                val activeController = controller
                if (activeController != null) {
                    val queuedIds = (0 until activeController.mediaItemCount)
                        .mapTo(mutableSetOf()) { index -> activeController.getMediaItemAt(index).mediaId }
                    playbackTracks.keys.retainAll(queuedIds)
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (mediaItem == null) return
                val streamUrl = mediaItem.localConfiguration?.uri?.toString().orEmpty()
                fallbackTracker.onMediaTransition(mediaItem.mediaId, controller?.currentMediaItemIndex ?: -1)
                val knownTrack = playbackTracks[mediaItem.mediaId] ?: (searchResults + mainstreamResults + favorites + importedTracks).firstOrNull {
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

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                val item = controller?.currentMediaItem ?: return
                val mediaId = item.mediaId
                val track = playbackTracks[mediaId] ?: selectedTrack ?: return
                val failedSource = item.mediaMetadata.extras
                    ?.getString(TrackProviderIdentity.EXTRA_PROVIDER_KEY)
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?: item.mediaMetadata.subtitle?.toString()?.trim().orEmpty()
                val itemIndex = controller.currentMediaItemIndex
                if (failedSource.isBlank()) return
                val failureRecord = fallbackTracker.recordFailure(mediaId, itemIndex, failedSource)
                if (!failureRecord.isNewFailure) return
                val excludedSources = failureRecord.excludedProviders
                if (fallbackTracker.hasReachedLimit(mediaId, itemIndex)) {
                    Toast.makeText(context, "No other playable provider is available for this track.", Toast.LENGTH_LONG).show()
                    return
                }
                if (!fallbackTracker.beginResolution(mediaId, itemIndex)) return
                val position = controller.currentPosition.coerceAtLeast(0L)
                val shouldResumePlayback = controller.playWhenReady
                playbackScope.launch {
                    try {
                        val alternative = withContext(Dispatchers.IO) {
                            CatalogRepository.reResolve(
                                track,
                                excludedSources,
                                item.localConfiguration?.uri?.toString(),
                                refreshSameProvider = excludedSources.size <= 1
                            )
                        }
                        val activeController = player
                        val activeItem = activeController?.currentMediaItem
                        val activeProvider = activeItem?.mediaMetadata?.extras
                            ?.getString(TrackProviderIdentity.EXTRA_PROVIDER_KEY)
                            ?.trim()
                            ?.lowercase(java.util.Locale.ROOT)
                        if (alternative == null || activeController == null ||
                            activeItem?.mediaId != mediaId ||
                            activeController.currentMediaItemIndex != itemIndex ||
                            activeProvider != failedSource.lowercase(java.util.Locale.ROOT) ||
                            itemIndex < 0 || itemIndex >= activeController.mediaItemCount
                        ) {
                            if (alternative == null) Toast.makeText(context, "Playback failed. No alternate source was found.", Toast.LENGTH_LONG).show()
                            return@launch
                        }
                        activeController.replaceMediaItem(itemIndex, mediaItem(track, alternative))
                        activeController.seekTo(itemIndex, position)
                        activeController.prepare()
                        if (shouldResumePlayback) activeController.play()
                        Toast.makeText(context, "Switched to ${alternative.source}.", Toast.LENGTH_SHORT).show()
                    } catch (failure: Exception) {
                        Toast.makeText(context, failure.message ?: "Could not switch audio providers.", Toast.LENGTH_LONG).show()
                    } finally {
                        fallbackTracker.finishResolution(mediaId, itemIndex)
                    }
                }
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

    val displayedSearchTracks = remember(query, searchResults, mainstreamResults, importedTracks) {
        if (query.isBlank()) emptyList()
        else TrackMatcher.rankSearch(query, (searchResults + mainstreamResults + importedTracks).distinctBy { it.id }).map { it.track }
    }

    // derivedStateOf: the root only recomposes when the active line actually changes, not on every tick.
    val activeLyricIndex by remember(lyrics) {
        derivedStateOf { lyrics?.let { LyricsRepository.findActiveLyricIndex(it.lines, clock.position) } ?: -1 }
    }

    // Artwork-derived tint for the immersive player backdrop.
    var artworkTint by remember { mutableStateOf(VioletDeep) }
    LaunchedEffect(selectedTrack?.id, selectedTrack?.artworkUrl) {
        val url = selectedTrack?.artworkUrl
        artworkTint = if (url == null) VioletDeep else withContext(Dispatchers.Default) {
            runCatching {
                val result = context.imageLoader.execute(
                    ImageRequest.Builder(context).data(url).size(32).allowHardware(false).build()
                ) as? SuccessResult
                result?.drawable?.toBitmap(32, 32)?.let(::dominantTint)
            }.getOrNull()
        } ?: VioletDeep
    }
    val tintState = animateColorAsState(artworkTint, tween(600), label = "playerTint")
    LaunchedEffect(installedPackages) { ProviderRuntime.refresh(installedPackages) }

    LaunchedEffect(showLyrics, activeLyricIndex) {
        if (showLyrics && activeLyricIndex >= 0 && lyrics?.isSynced == true && lyrics?.lines?.isNotEmpty() == true) {
            lyricsListState.animateScrollToItem(activeLyricIndex)
        }
    }

    LaunchedEffect(Unit) {
        if (CommunityUploadRepository.isConfigured) {
            communityTrending = runCatching { CommunityUploadRepository.loadTrendingCommunityUploads(context) }.getOrDefault(emptyList())
        }
    }

    LaunchedEffect(trendingRetry) {
        trendingLoading = true
        trendingError = false
        val result = runCatching { CatalogRepository.trendingTracks() }
        trendingTracks = result.getOrDefault(emptyList())
        trendingError = result.isFailure
        trendingLoading = false
    }

    LaunchedEffect(query, selectedTab) {
        if (selectedTab == "Search" && query.trim().length >= 2) {
            delay(400)
            isSearching = true
            searchError = null
            searchWarning = null
            val results = CatalogRepository.searchTracks(query)
            searchResults = results.playable
            unavailableResults = results.unavailable
            mainstreamResults = emptyList()
            if (searchResults.isEmpty() && unavailableResults.isEmpty()) {
                searchError = results.failureSummary ?: "No catalogue providers returned results."
            } else {
                searchWarning = results.failureSummary
                TrackStore.addSearch(context, query.trim())
                recentSearches = TrackStore.loadSearches(context)
            }
            isSearching = false
        } else {
            searchResults = emptyList()
            unavailableResults = emptyList()
            mainstreamResults = emptyList()
            searchError = null
            searchWarning = null
            isSearching = false
        }
    }

    // Resolution verifies eligibility and reachability; it never falls back to an external app.
    suspend fun resolvePlaybackSource(track: Track): Track? = CatalogRepository.findPlayableMatch(track)

    fun playTrack(track: Track, queueContext: List<Track>? = null) {
        if (resolvingTrackId == track.id) return
        val requestId = playbackRequestId + 1L
        playbackRequestId = requestId
        playbackScope.launch {
            resolvingTrackId = track.id
            try {
                val source = withContext(Dispatchers.IO) { resolvePlaybackSource(track) }
                if (playbackRequestId != requestId) return@launch
                if (source == null) {
                    android.widget.Toast.makeText(
                        context,
                        "This track has no full-length in-app audio source. Try another provider or a playable match.",
                        android.widget.Toast.LENGTH_LONG
                    ).show()
                    return@launch
                }
                selectedTrack = track
                playbackTracks[track.id] = track
                queueContext?.forEach { playbackTracks[it.id] = it }
                TrackStore.addRecent(context, track)
                recentlyPlayed = TrackStore.loadRecentTracks(context)
                val controller = player ?: run {
                    android.widget.Toast.makeText(context, "Player is still starting. Try again.", android.widget.Toast.LENGTH_SHORT).show()
                    return@launch
                }
                val requestedQueue = queueContext
                    ?.takeIf { items -> items.any { it.identityKey == track.identityKey } }
                    ?.take(50)
                if (requestedQueue != null) {
                    val resolvedQueue = coroutineScope {
                        requestedQueue.map { queuedTrack ->
                            async {
                                val playableSource = if (queuedTrack.identityKey == track.identityKey) {
                                    source
                                } else {
                                    queueResolutionSemaphore.withPermit {
                                        withContext(Dispatchers.IO) {
                                            resolvePlaybackSource(queuedTrack)
                                        }
                                    }
                                }
                                queuedTrack to playableSource
                            }
                        }.awaitAll()
                    }.mapNotNull { (queuedTrack, playableSource) ->
                        playableSource?.let { queuedTrack to it }
                    }
                    if (playbackRequestId != requestId) return@launch
                    resolvedQueue.forEach { (queuedTrack, _) ->
                        playbackTracks[queuedTrack.id] = queuedTrack
                    }
                    val selectedIndex = resolvedQueue.indexOfFirst { (queuedTrack, _) ->
                        queuedTrack.identityKey == track.identityKey
                    }
                    if (selectedIndex >= 0) {
                        controller.setMediaItems(
                            resolvedQueue.map { (queuedTrack, playableSource) ->
                                mediaItem(queuedTrack, playableSource)
                            },
                            selectedIndex,
                            0L
                        )
                        val skipped = requestedQueue.size - resolvedQueue.size
                        if (skipped > 0) {
                            Toast.makeText(
                                context,
                                "Skipped " + skipped + " track(s) without a playable source.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    } else {
                        controller.setMediaItem(mediaItem(track, source))
                    }
                } else {
                    controller.setMediaItem(mediaItem(track, source))
                }
                controller.prepare()
                controller.play()
                isPlaying = true
                if (source.id != track.id || source.source != track.source) {
                    android.widget.Toast.makeText(context, "Playing via ${source.source}", android.widget.Toast.LENGTH_SHORT).show()
                }
            } catch (error: Exception) {
                android.widget.Toast.makeText(context, error.message ?: "Could not start playback.", android.widget.Toast.LENGTH_LONG).show()
            } finally {
                if (playbackRequestId == requestId && resolvingTrackId == track.id) resolvingTrackId = null
            }
        }
    }

    fun toggleFavorite(track: Track) {
        favorites = if (favorites.any { it.identityKey == track.identityKey }) favorites.filterNot { it.identityKey == track.identityKey } else favorites + track
        TrackStore.saveFavorites(context, favorites)
    }

    val queueResolutionMutex = remember { kotlinx.coroutines.sync.Mutex() }

    fun enqueueResolvedTrack(track: Track, playImmediatelyNext: Boolean) {
        val controller = player ?: return
        if (controller.mediaItemCount == 0) {
            playTrack(track)
            return
        }
        playbackScope.launch {
            queueResolutionMutex.withLock {
                val source = withContext(Dispatchers.IO) { resolvePlaybackSource(track) }
                if (source == null) {
                    android.widget.Toast.makeText(context, "No playable source found for this track.", android.widget.Toast.LENGTH_LONG).show()
                    return@withLock
                }
                if (player !== controller) return@withLock
                val resolvedItem = runCatching { mediaItem(track, source) }.getOrElse {
                    android.widget.Toast.makeText(context, it.message ?: "Could not prepare this track.", android.widget.Toast.LENGTH_LONG).show()
                    return@withLock
                }
                playbackTracks[track.id] = track
                if (controller.mediaItemCount == 0) {
                    playTrack(track)
                    return@withLock
                }
                if (playImmediatelyNext) {
                    val insertionIndex = (controller.currentMediaItemIndex + 1).coerceIn(0, controller.mediaItemCount)
                    controller.addMediaItem(insertionIndex, resolvedItem)
                } else {
                    controller.addMediaItem(resolvedItem)
                }
                queueVersion++
                android.widget.Toast.makeText(
                    context,
                    if (playImmediatelyNext) "Playing next" else "Added to queue",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    fun addToQueue(track: Track) = enqueueResolvedTrack(track, false)

    fun playNext(track: Track) = enqueueResolvedTrack(track, true)

    fun savePlaylists(updated: List<Playlist>) {
        playlists = updated
        TrackStore.savePlaylists(context, updated)
    }

    fun addToPlaylist(playlist: Playlist, track: Track) {
        if (playlist.tracks.any { it.identityKey == track.identityKey }) {
            android.widget.Toast.makeText(context, "Already in ${playlist.name}", android.widget.Toast.LENGTH_SHORT).show()
        } else {
            savePlaylists(playlists.map { if (it.id == playlist.id) it.copy(tracks = it.tracks + track) else it })
            android.widget.Toast.makeText(context, "Added to ${playlist.name}", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    fun toggleShuffle() {
        val next = !shuffleEnabled
        player?.shuffleModeEnabled = next
        shuffleEnabled = next
        android.widget.Toast.makeText(context, if (next) "Shuffle on" else "Shuffle off", android.widget.Toast.LENGTH_SHORT).show()
    }

    fun cycleRepeat() {
        val next = when (repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        player?.repeatMode = next
        repeatMode = next
        val label = when (next) { Player.REPEAT_MODE_ALL -> "Repeat all"; Player.REPEAT_MODE_ONE -> "Repeat one"; else -> "Repeat off" }
        android.widget.Toast.makeText(context, label, android.widget.Toast.LENGTH_SHORT).show()
    }

    LaunchedEffect(backPressedOnce) {
        if (backPressedOnce) {
            delay(2000L)
            backPressedOnce = false
        }
    }

    BackHandler(enabled = true) {
        when {
            showCrossfadeControls -> showCrossfadeControls = false
            showCreatePlaylist -> { showCreatePlaylist = false; newPlaylistName = "" }
            menuTrack != null -> menuTrack = null
            playlistPickerTarget != null -> playlistPickerTarget = null
            isPlayerExpanded -> { isPlayerExpanded = false; showLyrics = false }
            selectedTab != "Home" -> { selectedTab = "Home"; libraryView = null }
            else -> {
                if (backPressedOnce) {
                    (context as? Activity)?.finish()
                } else {
                    backPressedOnce = true
                    android.widget.Toast.makeText(context, "Press back again to exit the app", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Ink) {
        Column(
            modifier = Modifier.fillMaxSize()
                .drawBehind {
                    if (isPlayerExpanded && selectedTrack != null) {
                        drawRect(Brush.verticalGradient(listOf(tintState.value.copy(alpha = 0.75f), Ink), endY = size.height * 0.85f))
                    } else if (selectedTab == "Home" && !isPlayerExpanded) {
                        drawRect(Brush.verticalGradient(listOf(tintState.value.copy(alpha = 0.55f), Color.Transparent), endY = size.height * 0.5f))
                    }
                }
                .statusBarsPadding()
        ) {
            if (!isPlayerExpanded) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(painter = painterResource(R.drawable.hexarhythm_logo), contentDescription = "Hexarhythm app logo", modifier = Modifier.size(46.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("HEXARHYTHM", fontSize = 16.sp, fontWeight = FontWeight.Black, letterSpacing = 1.25.sp, maxLines = 1, softWrap = false)
                        Text("YOUR SOUND. YOUR SPACE.", color = Color(0xFFC9B7E8), fontSize = 8.sp, letterSpacing = 1.sp, maxLines = 1, softWrap = false)
                    }
                    ProfileAvatarButton(onClick = { selectedTab = "Profile" })
                }
            }
            if (!(selectedTrack != null && isPlayerExpanded)) {
            Crossfade(
                targetState = selectedTab,
                modifier = Modifier.weight(1f),
                animationSpec = if (reducedMotion) snap() else tween(MotionTokens.STANDARD),
                label = "pageTransition"
            ) { tab ->
            when (tab) {
                "Search" -> {
                    Column(Modifier.weight(1f)) {
                        Text("Search", fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp))
                        SelectAllTextField(
                            value = query,
                            onValueChange = { query = it },
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                            placeholder = "What do you want to listen to?",
                            shape = RoundedCornerShape(22.dp)
                        )
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Trending", "Hip-Hop", "Electronic", "Rock", "Pop", "Lo-fi", "R&B", "Dance").forEach { suggestion ->
                                AssistChip(onClick = { query = if (suggestion == "Trending") "" else suggestion }, label = { Text(suggestion) })
                            }
                        }
                        Text("PEOPLE", color = Violet, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp, modifier = Modifier.padding(start = 22.dp, top = 4.dp, bottom = 4.dp))
                        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                            SelectAllTextField(
                                value = profileQuery,
                                onValueChange = { profileQuery = it },
                                modifier = Modifier.weight(1f),
                                placeholder = "Find people by username or ID",
                                shape = RoundedCornerShape(20.dp)
                            )
                            TextButton(enabled = profileQuery.trim().length >= 2 && !profileSearchLoading, onClick = {
                                profileSearchScope.launch {
                                    profileSearchLoading = true
                                    runCatching { CommunityUploadRepository.searchPublicProfiles(context, profileQuery) }
                                        .onSuccess { publicProfileResults = it }
                                        .onFailure { searchError = it.message ?: "Could not search profiles." }
                                    profileSearchLoading = false
                                }
                            }) { Text(if (profileSearchLoading) "..." else "SEARCH", color = Violet) }
                        }
                        if (publicProfileResults.isNotEmpty()) {
                            LazyRow(contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                items(publicProfileResults, key = { it.authUserId }) { person ->
                                    Column(
                                        Modifier.width(82.dp).clickable {
                                            profileSearchScope.launch {
                                                profileSearchLoading = true
                                                runCatching { CommunityUploadRepository.loadProfileUploads(context, person.authUserId) }
                                                    .onSuccess { previewProfileTracks = it; selectedPublicProfile = person }
                                                    .onFailure { searchError = it.message ?: "Could not load this profile." }
                                                profileSearchLoading = false
                                            }
                                        },
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Box(Modifier.size(58.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Violet, VioletDeep))), contentAlignment = Alignment.Center) {
                                            if (!person.avatarUrl.isNullOrBlank()) AsyncImage(model = person.avatarUrl, contentDescription = "Open @${person.username} profile", modifier = Modifier.fillMaxSize().clip(CircleShape))
                                            else Text(person.username.firstOrNull()?.uppercaseChar()?.toString() ?: "?", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Text(person.username, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                        Text("ID ${person.publicId}", color = Muted, fontSize = 9.sp, maxLines = 1)
                                    }
                                }
                            }
                        } else if (profileQuery.trim().length >= 2 && !profileSearchLoading) {
                            Text("Search for a username or public ID to find people.", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 22.dp, vertical = 4.dp))
                        }
                        selectedPublicProfile?.let { person ->
                            PublicProfilePreviewDialog(person, previewProfileTracks, onDismiss = { selectedPublicProfile = null })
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
                                    TrackRow(track, favorites.any { it.identityKey == track.identityKey }, { playTrack(track) }, { toggleFavorite(track) }, { addToQueue(track) }, { haptics.performHapticFeedback(HapticFeedbackType.LongPress); menuTrack = track })
                                }
                            }
                        } else {
                            when {
                                isSearching -> Text("Finding tracks...", color = Muted, modifier = Modifier.padding(22.dp))
                                searchError != null -> Text("Search unavailable: $searchError", color = Color(0xFFFF8A8A), modifier = Modifier.padding(22.dp))
                                displayedSearchTracks.isEmpty() && unavailableResults.isEmpty() -> Text(if (query.trim().length < 2) "Type at least two characters to search online, or try a local track title." else "No matching tracks. Try another search.", color = Muted, modifier = Modifier.padding(22.dp))
                                else -> {
                                    searchWarning?.let { warning ->
                                        Text(
                                            "Some providers could not be searched: $warning",
                                            color = Muted,
                                            fontSize = 11.sp,
                                            modifier = Modifier.padding(horizontal = 22.dp, vertical = 6.dp)
                                        )
                                    }
                                    LazyColumn(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)) {
                                    if (displayedSearchTracks.isEmpty()) {
                                        item { Text("No playable full-length source was found for this search.", color = Muted, modifier = Modifier.padding(vertical = 10.dp)) }
                                    }
                                    items(displayedSearchTracks, key = { it.id }) { track ->
                                        TrackRow(track, favorites.any { it.identityKey == track.identityKey }, { playTrack(track) }, { toggleFavorite(track) }, { addToQueue(track) }, { haptics.performHapticFeedback(HapticFeedbackType.LongPress); menuTrack = track })
                                    }
                                    if (unavailableResults.isNotEmpty()) {
                                        item(key = "unavailable_header") {
                                            Text("NOT PLAYABLE IN HEXARHYTHM", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp, modifier = Modifier.padding(top = 18.dp, bottom = 2.dp))
                                            Text("Listed for reference only. No ad-free full-length in-app source exists for these.", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(bottom = 6.dp))
                                        }
                                        items(unavailableResults, key = { "na_${it.track.providerKey}_${it.track.id}" }) { entry ->
                                            Column(Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
                                                Text(entry.track.title, color = Muted, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
                                                Text("${entry.track.artist} · ${entry.detail}", color = Muted, fontSize = 12.sp, maxLines = 1)
                                            }
                                        }
                                    }
                                    }
                                }
                            }
                        }
                    }
                }

                "Queue" -> {
                    val activePlayer = player
                    val currentKey = selectedTrack?.id // re-read the queue when the playing track changes
                    val version = queueVersion
                    val queueCount = activePlayer?.mediaItemCount ?: 0
                    val currentIndex = activePlayer?.currentMediaItemIndex ?: 0
                    val upcomingStart = currentIndex + 1
                    val upcomingCount = (queueCount - upcomingStart).coerceAtLeast(0)
                    val rowHeight = 68.dp
                    val rowHeightPx = with(LocalDensity.current) { rowHeight.toPx() }
                    var dragFrom by remember { mutableStateOf(-1) }
                    var dragOffset by remember { mutableStateOf(0f) }
                    var dropSettling by remember { mutableStateOf(false) }
                    LaunchedEffect(dropSettling) {
                        if (dropSettling) { delay(150); dropSettling = false }
                    }
                    val queueKeys = run {
                        val seen = HashMap<String, Int>()
                        List(upcomingCount) { i ->
                            val id = activePlayer?.getMediaItemAt(upcomingStart + i)?.mediaId.orEmpty()
                            val n = (seen[id] ?: 0) + 1
                            seen[id] = n
                            "q_${id}_$n"
                        }
                    }
                    val dragTo = if (dragFrom >= 0 && upcomingCount > 0) {
                        (dragFrom + (dragOffset / rowHeightPx).roundToInt()).coerceIn(0, upcomingCount - 1)
                    } else -1
                    Column(Modifier.weight(1f)) {
                        Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 8.dp, top = 14.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text("Queue", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                                Text("$upcomingCount up next", color = Muted, fontSize = 12.sp)
                            }
                            Spacer(Modifier.weight(1f))
                            IconBtn(Icons.Rounded.Shuffle, "Shuffle", tint = if (shuffleEnabled) Violet else Muted, boxSize = 42.dp) { toggleShuffle() }
                            IconBtn(
                                if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                "Repeat",
                                tint = if (repeatMode == Player.REPEAT_MODE_OFF) Muted else Violet,
                                boxSize = 42.dp
                            ) { cycleRepeat() }
                            Text("CLEAR", color = Violet, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(enabled = upcomingCount > 0) {
                                // Only clears what is up next; the current song keeps playing.
                                activePlayer?.removeMediaItems(upcomingStart, queueCount)
                                queueVersion++
                            }.padding(12.dp))
                        }
                        if (queueCount == 0) {
                            Text("Your queue is empty. Long-press any track and choose Add to queue.", color = Muted, modifier = Modifier.padding(22.dp))
                        } else {
                            LazyColumn(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)) {
                                item {
                                    Text("NOW PLAYING", color = Violet, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp, modifier = Modifier.padding(vertical = 8.dp))
                                    val current = activePlayer?.getMediaItemAt(currentIndex)
                                    val meta = current?.mediaMetadata
                                    Row(Modifier.fillMaxWidth().height(rowHeight), verticalAlignment = Alignment.CenterVertically) {
                                        val art = meta?.artworkUri?.toString()
                                        if (art != null) {
                                            AsyncImage(model = art, contentDescription = "Track artwork", modifier = Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(Panel))
                                        } else {
                                            Box(Modifier.size(48.dp).background(Panel, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.MusicNote, null, tint = Violet) }
                                        }
                                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                            Text(meta?.title?.toString().orEmpty().ifBlank { "Unknown track" }, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Violet, maxLines = 1)
                                            Text(meta?.artist?.toString().orEmpty().ifBlank { "Unknown artist" }, color = Muted, fontSize = 11.sp, maxLines = 1)
                                        }
                                        Icon(if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.Pause, null, tint = Violet)
                                    }
                                    Text("NEXT UP", color = Violet, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp, modifier = Modifier.padding(top = 14.dp, bottom = 2.dp))
                                    Text(
                                        if (shuffleEnabled) "Shuffle is on, so tracks play in random order. Turn it off to play in this order."
                                        else "Hold a track and drag to reorder. The top track plays next.",
                                        color = Muted, fontSize = 11.sp, modifier = Modifier.padding(bottom = 6.dp)
                                    )
                                    if (upcomingCount == 0) {
                                        Text("Nothing queued after this song.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 8.dp))
                                    }
                                }
                                items(upcomingCount, key = { i -> queueKeys.getOrElse(i) { "q_$i" } }) { i ->
                                    val item = activePlayer?.getMediaItemAt(upcomingStart + i)
                                    val metadata = item?.mediaMetadata
                                    val title = metadata?.title?.toString().orEmpty().ifBlank { "Unknown track" }
                                    val artist = metadata?.artist?.toString().orEmpty().ifBlank { "Unknown artist" }
                                    val artwork = metadata?.artworkUri?.toString()
                                    val isDragged = dragFrom == i
                                    val shift = when {
                                        dragFrom < 0 || isDragged -> 0f
                                        dragFrom < dragTo && i in (dragFrom + 1)..dragTo -> -rowHeightPx
                                        dragFrom > dragTo && i in dragTo until dragFrom -> rowHeightPx
                                        else -> 0f
                                    }
                                    val animatedShift by animateFloatAsState(shift, animationSpec = if (dragFrom >= 0) spring<Float>() else snap<Float>(), label = "queueShift")
                                    Row(
                                        Modifier.fillMaxWidth().height(rowHeight)
                                            .animateItem(
                                                placementSpec = if (dragFrom >= 0 || dropSettling) null
                                                else spring<IntOffset>(stiffness = Spring.StiffnessMediumLow)
                                            )
                                            .zIndex(if (isDragged) 1f else 0f)
                                            .graphicsLayer {
                                                translationY = if (isDragged) dragOffset else animatedShift
                                                val scale = if (isDragged) 1.03f else 1f
                                                scaleX = scale
                                                scaleY = scale
                                            }
                                            .background(if (isDragged) Color(0xFF1C1C22) else Color.Transparent, RoundedCornerShape(12.dp))
                                            .pointerInput(i, upcomingCount) {
                                                detectDragGesturesAfterLongPress(
                                                    onDragStart = {
                                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        dragFrom = i
                                                        dragOffset = 0f
                                                    },
                                                    onDrag = { change, amount ->
                                                        change.consume()
                                                        dragOffset += amount.y
                                                    },
                                                    onDragEnd = {
                                                        dropSettling = true
                                                        val from = dragFrom
                                                        val to = (from + (dragOffset / rowHeightPx).roundToInt()).coerceIn(0, (upcomingCount - 1).coerceAtLeast(0))
                                                        dragFrom = -1
                                                        dragOffset = 0f
                                                        if (from >= 0 && to != from) {
                                                            // One move on drop: the playing song is untouched.
                                                            activePlayer?.moveMediaItem(upcomingStart + from, upcomingStart + to)
                                                            queueVersion++
                                                        }
                                                    },
                                                    onDragCancel = {
                                                        dragFrom = -1
                                                        dragOffset = 0f
                                                    }
                                                )
                                            },
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (artwork != null) {
                                            AsyncImage(model = artwork, contentDescription = "Track artwork", modifier = Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(Panel))
                                        } else {
                                            Box(Modifier.size(48.dp).background(Panel, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.MusicNote, null, tint = Violet) }
                                        }
                                        Column(Modifier.weight(1f).padding(start = 12.dp, end = 6.dp).clickable {
                                            activePlayer?.seekToDefaultPosition(upcomingStart + i)
                                            activePlayer?.play()
                                        }) {
                                            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
                                            Text(artist, color = Muted, fontSize = 11.sp, maxLines = 1)
                                        }
                                        IconBtn(Icons.Rounded.Close, "Remove from queue", tint = Muted, iconSize = 20.dp, boxSize = 40.dp) {
                                            activePlayer?.removeMediaItem(upcomingStart + i)
                                            queueVersion++
                                        }
                                        Icon(Icons.Rounded.DragHandle, contentDescription = "Hold to reorder", tint = Muted, modifier = Modifier.padding(horizontal = 6.dp))
                                    }
                                }
                            }
                        }
                    }
                }
                "Upload" -> {
                    Column(Modifier.weight(1f)) {
                        CommunityUploadScreen(
                            onPlay = { track -> playTrack(track) },
                            onFavorite = { track -> toggleFavorite(track) },
                            isFavorite = { track -> favorites.any { it.identityKey == track.identityKey } }
                        )
                    }
                }
                "Profile" -> {
                    Column(Modifier.weight(1f)) {
                        ProfileSettingsScreen(onBack = { selectedTab = "Home" })
                    }
                }
                "Library" -> {
                    val view = libraryView
                    val playlist = view?.takeIf { it.startsWith("playlist:") }?.let { v -> playlists.firstOrNull { it.id == v.removePrefix("playlist:") } }
                    val showingDetail = view == "recent" || view == "favorites" || view == "imported" || playlist != null
                    Column(Modifier.weight(1f)) {
                        if (!showingDetail) {
                            Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 16.dp, top = 18.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("Your library", fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                Row(
                                    Modifier.clip(RoundedCornerShape(20.dp)).background(Violet).clickable { showCreatePlaylist = true }.padding(horizontal = 14.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Add, null, tint = Ink, modifier = Modifier.size(18.dp))
                                    Text("Create playlist", color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 6.dp), maxLines = 1)
                                }
                            }
                            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)) {
                                item {
                                    LibraryRow(Icons.Rounded.History, "Recently played", "${recentlyPlayed.size} tracks") { libraryView = "recent" }
                                    LibraryRow(Icons.Rounded.LibraryMusic, "Imported music", "${importedTracks.size} tracks · ${formatStorageSize(importedTracks.sumOf { LocalMusicStore.fileSize(it) })}") { libraryView = "imported" }
                                    LibraryRow(Icons.Rounded.Favorite, "Favorite tracks", "${favorites.size} tracks") { libraryView = "favorites" }
                                    Text("PLAYLISTS", color = Violet, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp, modifier = Modifier.padding(start = 2.dp, top = 22.dp, bottom = 6.dp))
                                    if (playlists.isEmpty()) {
                                        Text("No playlists yet. Tap Create playlist, then long-press any track and choose Add to playlist.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(vertical = 6.dp))
                                    }
                                }
                                items(playlists, key = { "playlist_${it.id}" }) { pl ->
                                    LibraryRow(Icons.Rounded.QueueMusic, pl.name, "${pl.tracks.size} tracks") { libraryView = "playlist:${pl.id}" }
                                }
                            }
                        } else {
                            val detailTracks: List<Track> = (when {
                                view == "recent" -> recentlyPlayed
                                view == "favorites" -> favorites
                                view == "imported" -> importedTracks
                                else -> playlist?.tracks ?: emptyList()
                            }).distinctBy { it.id }
                            val detailTitle = when {
                                view == "recent" -> "Recently played"
                                view == "favorites" -> "Favorite tracks"
                                view == "imported" -> "Imported music"
                                else -> playlist?.name ?: ""
                            }
                            Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                IconBtn(Icons.AutoMirrored.Rounded.ArrowBack, "Back", boxSize = 48.dp) { libraryView = null }
                                Column(Modifier.weight(1f).padding(start = 4.dp)) {
                                    Text(detailTitle, fontSize = 24.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                    Text("${detailTracks.size} tracks", color = Muted, fontSize = 12.sp)
                                }
                                if (view == "imported") {
                                    TextButton(onClick = { importLauncher.launch(arrayOf("audio/*")) }) {
                                        Text("+ IMPORT", color = Violet, fontWeight = FontWeight.Bold)
                                    }
                                }
                                if (playlist != null) {
                                    IconBtn(Icons.Rounded.Delete, "Delete playlist", tint = Muted) { deletePlaylistId = playlist.id }
                                }
                            }
                            if (importError != null && view == "imported") {
                                Text(importError ?: "", color = Color(0xFFFF8A8A), fontSize = 12.sp, modifier = Modifier.padding(horizontal = 22.dp))
                            }
                            if (detailTracks.isNotEmpty()) {
                                Row(
                                    Modifier.padding(horizontal = 22.dp, vertical = 10.dp).clip(RoundedCornerShape(22.dp)).background(Violet)
                                        .clickable { playTrack(detailTracks.first(), detailTracks) }.padding(horizontal = 18.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, null, tint = Ink, modifier = Modifier.size(20.dp))
                                    Text("PLAY ALL", color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.padding(start = 6.dp))
                                }
                            }
                            if (view == "imported" && detailTracks.isEmpty()) {
                                Text("Import audio files to keep a private copy inside Hexarhythm. You can delete the original files afterward.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(22.dp))
                            } else if (detailTracks.isEmpty()) {
                                Text(
                                    when (view) {
                                        "recent" -> "Songs you play will show up here."
                                        "favorites" -> "Tap the heart on any track and it will be saved here."
                                        else -> "This playlist is empty. Long-press a track and choose Add to playlist."
                                    },
                                    color = Muted, modifier = Modifier.padding(22.dp)
                                )
                            }
                            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp)) {
                                items(detailTracks, key = { t -> "detail_${t.id}" }) { track ->
                                    Box(Modifier.animateItem()) {
                                    when {
                                        view == "imported" -> Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Box(Modifier.size(48.dp).background(Panel, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                                                Icon(Icons.Rounded.MusicNote, null, tint = Violet)
                                            }
                                            Column(Modifier.weight(1f).padding(start = 12.dp).clickable { playTrack(track) }) {
                                                Text(track.title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
                                                Text(track.artist + " · On this device", color = Muted, fontSize = 11.sp, maxLines = 1)
                                                Text(formatStorageSize(LocalMusicStore.fileSize(track)), color = Muted, fontSize = 10.sp)
                                            }
                                            IconBtn(if (favorites.any { it.identityKey == track.identityKey }) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Favorite", tint = if (favorites.any { it.identityKey == track.identityKey }) Violet else Muted, iconSize = 22.dp, boxSize = 40.dp) { toggleFavorite(track) }
                                            IconBtn(Icons.Rounded.PlaylistAdd, "Add to queue", tint = Muted, iconSize = 24.dp, boxSize = 40.dp) { addToQueue(track) }
                                            IconBtn(Icons.Rounded.Close, "Delete import", tint = Muted, iconSize = 20.dp, boxSize = 40.dp) {
                                                LocalMusicStore.delete(context, track)
                                                importedTracks = LocalMusicStore.load(context)
                                                if (selectedTrack?.id == track.id) {
                                                    player?.stop()
                                                    selectedTrack = null
                                                }
                                            }
                                        }
                                        playlist != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(Modifier.weight(1f)) {
                                                TrackRow(track, favorites.any { it.identityKey == track.identityKey }, { playTrack(track, detailTracks) }, { toggleFavorite(track) }, { addToQueue(track) }, { haptics.performHapticFeedback(HapticFeedbackType.LongPress); menuTrack = track })
                                            }
                                            IconBtn(Icons.Rounded.Close, "Remove from playlist", tint = Muted, iconSize = 20.dp, boxSize = 36.dp) {
                                                savePlaylists(playlists.map { pl -> if (pl.id == playlist.id) pl.copy(tracks = pl.tracks.filterNot { it.id == track.id }) else pl })
                                            }
                                        }
                                        else -> TrackRow(track, favorites.any { it.identityKey == track.identityKey }, { playTrack(track) }, { toggleFavorite(track) }, { addToQueue(track) }, { haptics.performHapticFeedback(HapticFeedbackType.LongPress); menuTrack = track })
                                    }
                                    }
                                }
                            }
                        }
                    }
                }
                "Extensions" -> {
                    val extensionList = remember(extensionRevision) { ExtensionManager.ordered(context) }
                    val enabledExtensions = ExtensionManager.enabledIds(context)
                    LazyColumn(
                        Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp)
                    ) {
                        item {
                            Text("Extensions", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                            Text(
                                "Connect music services and add independent catalogue, audio and lyrics providers.",
                                color = Muted,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(top = 5.dp, bottom = 16.dp)
                            )
                            TextButton(
                                onClick = { extensionImportLauncher.launch(arrayOf("application/json", "text/*")) },
                                modifier = Modifier.padding(bottom = 8.dp)
                            ) {
                                Icon(Icons.Rounded.Add, null, tint = Violet)
                                Text("Install provider manifest", color = Violet)
                            }
                            Text(
                                "Third-party packages are declarative only. They cannot run downloaded code or access service passwords.",
                                color = Muted,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(bottom = 10.dp)
                            )
                            Text("DISCOVER PROVIDERS", color = Violet, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, modifier = Modifier.padding(top = 8.dp, bottom = 8.dp))
                            Text("Free listening options that do not require a listener account. Availability and stream formats are controlled by each provider.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
                        }
                        items(ExtensionDirectory.featured, key = { "directory_${it.manifest.id}" }) { listing ->
                            val isInstalled = installedPackages.any { it.manifest.id == listing.manifest.id }
                            Column(Modifier.fillMaxWidth().padding(vertical = 6.dp).background(Panel, RoundedCornerShape(16.dp)).padding(15.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(listing.manifest.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                        Text(listing.category, color = Muted, fontSize = 11.sp)
                                    }
                                    Text(if (isInstalled) "INSTALLED" else "FEATURED", color = Violet, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                                Text(listing.manifest.description, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 9.dp)) {
                                    Text(if (listing.manifest.adFree) "COMMERCIAL-FREE" else "ADS VARY", color = if (listing.manifest.adFree) Violet else Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.background(Color(0xFF292432), RoundedCornerShape(20.dp)).padding(horizontal = 9.dp, vertical = 6.dp))
                                    Text(if (listing.manifest.accountRequired) "ACCOUNT NEEDED" else "NO ACCOUNT", color = Violet, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.background(Color(0xFF292432), RoundedCornerShape(20.dp)).padding(horizontal = 9.dp, vertical = 6.dp))
                                    Text(if (listing.category.contains("radio", true)) "RADIO" else "MUSIC", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.background(Color(0xFF292432), RoundedCornerShape(20.dp)).padding(horizontal = 9.dp, vertical = 6.dp))
                                }
                                Text(listing.termsNote, color = Muted, fontSize = 10.sp, modifier = Modifier.padding(top = 5.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = {
                                        context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(listing.infoUrl)))
                                    }) { Text("PROVIDER INFO", color = Muted, fontSize = 10.sp) }
                                    Spacer(Modifier.weight(1f))
                                    if (!isInstalled) TextButton(onClick = { extensionCandidate = listing.manifest }) { Text("INSTALL", color = Violet, fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
                        item {
                            Text("INSTALLED BUILT-IN PROVIDERS", color = Violet, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
                        }
                        items(extensionList, key = { it.id }) { extension ->
                            Column(
                                Modifier.fillMaxWidth()
                                    .padding(vertical = 6.dp)
                                    .background(Panel, RoundedCornerShape(16.dp))
                                    .padding(15.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(extension.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                        Text(
                                            when (extension.integrationState) {
                                                ExtensionIntegrationState.READY -> "Available"
                                                ExtensionIntegrationState.PARTIAL -> "Partially integrated"
                                                ExtensionIntegrationState.REQUIRES_OFFICIAL_API -> "Official integration required"
                                                ExtensionIntegrationState.PROVIDER_INSTALLATION_REQUIRED -> "Provider installation required"
                                            },
                                            color = if (extension.integrationState == ExtensionIntegrationState.READY) Violet else Muted,
                                            fontSize = 11.sp
                                        )
                                    }
                                    androidx.compose.material3.Switch(
                                        checked = extension.id in enabledExtensions,
                                        onCheckedChange = { checked ->
                                            ExtensionManager.setEnabled(context, extension.id, checked)
                                            extensionRevision++
                                        }
                                    )
                                }
                                Text(extension.description, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                                when (extension.id) {
                                    "audius", "internet_archive" -> Text("NO LISTENER ACCOUNT REQUIRED", color = Violet, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
                                    "community_uploads" -> Text("PUBLIC STREAMS NEED NO SIGN-IN · UPLOADS REQUIRE AN ACCOUNT", color = Violet, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
                                    "apple_music" -> Text("CATALOGUE ONLY · NOT A DIRECT AUDIO STREAM", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
                                }
                                extension.limitation?.let {
                                    Text(it, color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
                                }
                                extension.riskNotice?.let {
                                    Text(it, color = Color(0xFFFFC477), fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
                                }
                            }
                        }
                        items(installedPackages, key = { "installed_${it.manifest.id}" }) { installed ->
                            Column(
                                Modifier.fillMaxWidth().padding(vertical = 6.dp)
                                    .background(Panel, RoundedCornerShape(16.dp)).padding(15.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(installed.manifest.name, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                        Text("${installed.manifest.publisher} · v${installed.manifest.version}", color = Muted, fontSize = 11.sp)
                                    }
                                    androidx.compose.material3.Switch(
                                        checked = installed.enabled,
                                        onCheckedChange = { enabled ->
                                            ThirdPartyExtensionStore.setEnabled(context, installed.manifest.id, enabled)
                                            installedPackages = ThirdPartyExtensionStore.installed(context)
                                        }
                                    )
                                }
                                Text(installed.manifest.description, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 7.dp))
                                Text("Permissions: ${installed.grantedPermissions.joinToString { it.name }}", color = Muted, fontSize = 10.sp, modifier = Modifier.padding(top = 5.dp))
                                TextButton(onClick = {
                                    ThirdPartyExtensionStore.uninstall(context, installed.manifest.id)
                                    installedPackages = ThirdPartyExtensionStore.installed(context)
                                }) { Text("Uninstall", color = Color(0xFFFF8A8A)) }
                            }
                        }
                    }
                    extensionCandidate?.let { candidate ->
                        AlertDialog(
                            onDismissRequest = { extensionCandidate = null },
                            containerColor = Panel,
                            title = { Text("Install ${candidate.name}?") },
                            text = {
                                Column {
                                    Text(candidate.description, color = Muted)
                                    Text("Publisher: ${candidate.publisher}", modifier = Modifier.padding(top = 8.dp))
                                    Text("Version: ${candidate.version}", color = Muted, fontSize = 12.sp)
                                    Text("Requested permissions: ${candidate.permissions.joinToString { it.name }}", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                                    Text("This package only declares provider metadata. Downloaded code is never executed.", color = Color(0xFFFFC477), fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp))
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = {
                                    runCatching {
                                        ThirdPartyExtensionStore.install(context, candidate.toJson().toString(), candidate.permissions)
                                    }.onSuccess {
                                        installedPackages = ThirdPartyExtensionStore.installed(context)
                                        extensionCandidate = null
                                        extensionError = null
                                    }.onFailure {
                                        extensionError = it.message ?: "Could not install provider."
                                        extensionCandidate = null
                                    }
                                }) { Text("Approve and install", color = Violet) }
                            },
                            dismissButton = {
                                TextButton(onClick = { extensionCandidate = null }) { Text("Cancel", color = Muted) }
                            }
                        )
                    }
                    extensionError?.let { message ->
                        AlertDialog(
                            onDismissRequest = { extensionError = null },
                            containerColor = Panel,
                            title = { Text("Provider not installed") },
                            text = { Text(message, color = Muted) },
                            confirmButton = { TextButton(onClick = { extensionError = null }) { Text("OK", color = Violet) } }
                        )
                    }
                }
                else -> {
                    LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 22.dp)) {
                        item {
                            Text("GOOD MUSIC, ON REPEAT.", color = Violet, fontSize = 10.sp, letterSpacing = 1.8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 22.dp, top = 8.dp))
                            Text(if (recentlyPlayed.isEmpty()) "Find your\nown rhythm." else homeGreeting, fontSize = 34.sp, lineHeight = 39.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 22.dp, vertical = 8.dp))
                            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp).background(Panel, RoundedCornerShape(28.dp)).clickable { selectedTab = "Search" }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Search, contentDescription = null, tint = Muted, modifier = Modifier.size(22.dp))
                                Text("Search songs, artists, albums...", color = Muted, fontSize = 14.sp, modifier = Modifier.padding(start = 10.dp))
                            }
                        }
                        item {
                            Row(
                                Modifier.fillMaxWidth().padding(start = 22.dp, end = 18.dp, top = 20.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("Popular & trending", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                    Text("Discover what listeners are playing", color = Muted, fontSize = 11.sp)
                                }
                                TextButton(onClick = { trendingRetry++ }, enabled = !trendingLoading) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh trending music", tint = Violet, modifier = Modifier.size(18.dp))
                                    Text("Refresh", color = Violet, fontSize = 12.sp)
                                }
                            }
                            if (trendingTracks.isNotEmpty()) {
                                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    items(trendingTracks.take(20), key = { "trend_${it.id}" }) { track ->
                                        DiscoveryTrackCard(track, { playTrack(track) }, { haptics.performHapticFeedback(HapticFeedbackType.LongPress); menuTrack = track })
                                    }
                                }
                            }
                            when {
                                trendingLoading && trendingTracks.isEmpty() -> Text("Loading popular music...", color = Muted, modifier = Modifier.padding(22.dp))
                                trendingError && trendingTracks.isEmpty() -> Text("Could not load trending music. Tap refresh to try again.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp).clickable { trendingRetry++ })
                                trendingTracks.isEmpty() -> Text("No trending tracks are available right now.", color = Muted, modifier = Modifier.padding(22.dp))
                            }
                            Text("Explore more music in Search.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 22.dp, vertical = 16.dp).clickable { selectedTab = "Search" })
                        }
                        item {
                            val tiles = buildList {
                                if (favorites.isNotEmpty()) add(QuickTile("Favorites", favorites.first().artworkUrl, Icons.Rounded.Favorite) { selectedTab = "Library"; libraryView = "favorites" })
                                playlists.take(3).forEach { pl ->
                                    add(QuickTile(pl.name, pl.tracks.firstOrNull()?.artworkUrl, Icons.Rounded.QueueMusic) {
                                        if (pl.tracks.isNotEmpty()) playTrack(pl.tracks.first(), pl.tracks) else { selectedTab = "Library"; libraryView = "playlist:${pl.id}" }
                                    })
                                }
                                recentlyPlayed.take(6 - size).forEach { t -> add(QuickTile(t.title, t.artworkUrl, Icons.Rounded.MusicNote) { playTrack(t) }) }
                            }
                            if (tiles.isNotEmpty()) {
                                Column(Modifier.padding(horizontal = 20.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    tiles.chunked(2).forEach { pair ->
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            pair.forEach { tile -> QuickTileView(tile, Modifier.weight(1f)) }
                                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                        if (playlists.isNotEmpty()) {
                            item {
                                Text("Your playlists", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 22.dp, top = 16.dp, bottom = 10.dp))
                                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    items(playlists, key = { "home_playlist_${it.id}" }) { playlist ->
                                        Column(
                                            Modifier.width(154.dp).clip(RoundedCornerShape(18.dp))
                                                .background(Brush.linearGradient(listOf(Color(0xFF382064), Color(0xFF17131F), Panel)))
                                                .clickable {
                                                    if (playlist.tracks.isNotEmpty()) playTrack(playlist.tracks.first(), playlist.tracks)
                                                    else { selectedTab = "Library"; libraryView = "playlist:${playlist.id}" }
                                                }.padding(14.dp)
                                        ) {
                                            Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(Color(0xFF56348B)), contentAlignment = Alignment.Center) {
                                                Icon(Icons.Rounded.QueueMusic, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                                            }
                                            Text(playlist.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, modifier = Modifier.padding(top = 12.dp))
                                            Text("${playlist.tracks.size} tracks · PLAY", color = Color(0xFFC9B7E8), fontSize = 10.sp, modifier = Modifier.padding(top = 3.dp))
                                        }
                                    }
                                }
                            }
                        }
                        if (recentlyPlayed.isNotEmpty()) {
                            item {
                                Text("Jump back in", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 22.dp, top = 16.dp, bottom = 10.dp))
                                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    items(recentlyPlayed.take(10), key = { "recent_${it.id}" }) { track ->
                                        DiscoveryTrackCard(track, { playTrack(track) }, { haptics.performHapticFeedback(HapticFeedbackType.LongPress); menuTrack = track })
                                    }
                                }
                            }
                        }
                        if (communityTrending.isNotEmpty()) {
                            item {
                                Text("Community favorites", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 22.dp, top = 22.dp, bottom = 4.dp))
                                Text("Uploads with at least 10 stars and 25 unique listeners", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(start = 22.dp, bottom = 10.dp))
                                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    items(communityTrending, key = { "community_trend_${it.id}" }) { community ->
                                        val track = Track(id = "community:${community.id}", title = community.title, artist = community.artist, genre = "Community upload", artworkUrl = null, durationSeconds = community.durationSeconds, streamUrl = community.streamUrl, source = "Hexarhythm Community")
                                        Column(Modifier.width(154.dp).clip(RoundedCornerShape(18.dp)).background(Brush.linearGradient(listOf(Color(0xFF382064), Color(0xFF17131F), Panel))).clickable {
                                            importScope.launch { runCatching { CommunityUploadRepository.recordPlay(context, community.id) } }
                                            playTrack(track)
                                        }.padding(14.dp)) {
                                            Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(Color(0xFF56348B)), contentAlignment = Alignment.Center) {
                                                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color.White)
                                            }
                                            Text(community.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, modifier = Modifier.padding(top = 12.dp))
                                            Text(community.artist, color = Color(0xFFC9B7E8), fontSize = 10.sp, maxLines = 1)
                                            Text("★ ${community.starCount} · ${community.playsCount} listeners", color = Muted, fontSize = 9.sp, modifier = Modifier.padding(top = 4.dp))
                                        }
                                    }
                                }
                            }
                        }
                        if (personalizedTracks.isNotEmpty() && preferredGenre != null) {
                            item {
                                Text("Made for your rotation", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 22.dp, top = 22.dp, bottom = 4.dp))
                                Text("More ${preferredGenre} based on your listening", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(start = 22.dp, bottom = 10.dp))
                                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    items(personalizedTracks, key = { "personal_${it.id}" }) { track ->
                                        DiscoveryTrackCard(track, { playTrack(track) }, { haptics.performHapticFeedback(HapticFeedbackType.LongPress); menuTrack = track })
                                    }
                                }
                            }
                        }

                    }
                }

            }
            }

            }
            if (selectedTrack != null && isPlayerExpanded) {
                val track = selectedTrack!!
                val artworkScale by animateFloatAsState(
                    targetValue = if (isPlaying) 1.025f else 1f,
                    animationSpec = MotionTokens.artwork,
                    label = "immersiveArtworkScale"
                )
                val enter = remember { Animatable(if (reducedMotion) 1f else 0f) }
                LaunchedEffect(Unit) { if (enter.value < 1f) enter.animateTo(1f, tween(MotionTokens.EMPHASIZED)) }
                Column(
                    Modifier.weight(1f).fillMaxWidth()
                        .graphicsLayer { alpha = enter.value; translationY = (1f - enter.value) * size.height * 0.06f }
                        .navigationBarsPadding()
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)
                            .pointerInput(Unit) {
                                var total = 0f
                                detectVerticalDragGestures(
                                    onDragStart = { total = 0f },
                                    onVerticalDrag = { _, dy -> total += dy },
                                    onDragEnd = { if (total > 80.dp.toPx()) { isPlayerExpanded = false; showLyrics = false } }
                                )
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(48.dp)
                                .semantics { contentDescription = "Minimize player" }
                                .clickable { isPlayerExpanded = false; showLyrics = false },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = Color.White, modifier = Modifier.size(34.dp))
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
                                            val activeWordIndex = if (active) {
                                                LyricsRepository.findActiveWordIndex(line.wordTimestamps, clock.position)
                                            } else -1
                                            val lyricText = if (line.wordTimestamps.isNotEmpty()) {
                                                buildAnnotatedString {
                                                    line.wordTimestamps.forEachIndexed { wordIndex, word ->
                                                        if (wordIndex == activeWordIndex) {
                                                            withStyle(SpanStyle(color = Violet, background = Violet.copy(alpha = 0.18f), fontWeight = FontWeight.Bold)) {
                                                                append(word.text)
                                                            }
                                                        } else {
                                                            append(word.text)
                                                        }
                                                    }
                                                }
                                            } else buildAnnotatedString { append(line.text) }
                                            Text(
                                                lyricText,
                                                color = if (active) Color.White else Muted,
                                                fontSize = if (active) 23.sp else 18.sp,
                                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                                lineHeight = if (active) 31.sp else 27.sp,
                                                modifier = Modifier.fillMaxWidth().clickable {
                                                    if (lyrics!!.isSynced) {
                                                        player?.seekTo(line.timestampMs)
                                                        clock.position = line.timestampMs
                                                    }
                                                }.padding(vertical = 10.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                                IconBtn(Icons.Rounded.SkipPrevious, "Previous", iconSize = 30.dp, boxSize = 52.dp) { player?.seekToPreviousMediaItem() }
                                IconBtn(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (isPlaying) "Pause" else "Play", tint = Violet, iconSize = 36.dp, boxSize = 56.dp) {
                                    if (isPlaying) player?.pause() else player?.play()
                                    isPlaying = !isPlaying
                                }
                                IconBtn(Icons.Rounded.SkipNext, "Next", iconSize = 30.dp, boxSize = 52.dp) { player?.seekToNextMediaItem() }
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            if (track.artworkUrl != null) {
                                Box(
                                    Modifier.pointerInput(Unit) {
                                        var total = 0f
                                        detectHorizontalDragGestures(
                                            onDragStart = { total = 0f },
                                            onHorizontalDrag = { _, dx -> total += dx },
                                            onDragEnd = {
                                                if (total < -80.dp.toPx()) player?.seekToNextMediaItem()
                                                else if (total > 80.dp.toPx()) player?.seekToPreviousMediaItem()
                                            }
                                        )
                                    }
                                ) {
                                Crossfade(targetState = track.artworkUrl, animationSpec = tween(MotionTokens.EMPHASIZED), label = "artworkCrossfade") { url ->
                                    AsyncImage(
                                        model = url,
                                        contentDescription = "Album artwork",
                                        modifier = Modifier.size(artworkWidth)
                                            .graphicsLayer { scaleX = artworkScale; scaleY = artworkScale }
                                            .clip(RoundedCornerShape(24.dp))
                                            .background(Panel)
                                    )
                                }
                                }
                            } else {
                                Box(
                                    Modifier.size(artworkWidth)
                                        .graphicsLayer { scaleX = artworkScale; scaleY = artworkScale }
                                        .background(
                                            Brush.linearGradient(listOf(Color(0xFF3A1F7A), Color(0xFF12081F))),
                                            RoundedCornerShape(24.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) { Text("♫", fontSize = 82.sp, color = Color.White) }
                            }
                            Spacer(Modifier.height(20.dp))
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(track.title, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                    Text(track.artist, color = Muted, fontSize = 15.sp, maxLines = 1)
                                    audioInfo?.let { info ->
                                        Text(info, color = Color(0xFFC5A5FF), fontSize = 10.sp, letterSpacing = 0.6.sp, maxLines = 1, modifier = Modifier.padding(top = 3.dp))
                                    }
                                }
                                FavoriteGlowButton(favorites.any { it.identityKey == track.identityKey }) {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    toggleFavorite(track)
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            SeekBar(clock) { ms -> player?.seekTo(ms); clock.position = ms }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconBtn(Icons.Rounded.Shuffle, "Shuffle", tint = if (shuffleEnabled) Violet else Muted, iconSize = 24.dp) {
                                    toggleShuffle()
                                }
                                IconBtn(Icons.Rounded.SkipPrevious, "Previous", iconSize = 38.dp, boxSize = 56.dp) { player?.seekToPreviousMediaItem() }
                                Box(
                                    Modifier.size(70.dp).clip(CircleShape).background(Violet).clickable {
                                        if (isPlaying) player?.pause() else player?.play()
                                        isPlaying = !isPlaying
                                    },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = if (isPlaying) "Pause" else "Play", tint = Ink, modifier = Modifier.size(42.dp))
                                }
                                IconBtn(Icons.Rounded.SkipNext, "Next", iconSize = 38.dp, boxSize = 56.dp) { player?.seekToNextMediaItem() }
                                IconBtn(
                                    if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                    "Repeat",
                                    tint = if (repeatMode == Player.REPEAT_MODE_OFF) Muted else Violet,
                                    iconSize = 24.dp
                                ) {
                                    cycleRepeat()
                                }
                            }
                            Row(
                                Modifier.padding(top = 6.dp).clip(RoundedCornerShape(18.dp)).clickable { showCrossfadeControls = true }.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Tune, contentDescription = null, tint = if (crossfadeEnabled) Violet else Muted, modifier = Modifier.size(20.dp))
                                Text(if (crossfadeEnabled) "CROSSFADE · ${crossfadeSeconds.toInt()}s" else "CROSSFADE OFF", color = Muted, fontSize = 10.sp, letterSpacing = 1.sp, modifier = Modifier.padding(start = 8.dp))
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

            if (showCreatePlaylist) {
                AlertDialog(
                    onDismissRequest = { showCreatePlaylist = false; newPlaylistName = "" },
                    title = { Text("Create playlist") },
                    text = {
                        SelectAllTextField(
                            value = newPlaylistName,
                            onValueChange = { newPlaylistName = it.take(40) },
                            placeholder = "Playlist name",
                            shape = RoundedCornerShape(14.dp),
                            containerColor = Ink
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            val name = newPlaylistName.trim()
                            if (name.isNotEmpty()) {
                                val created = Playlist(System.currentTimeMillis().toString(), name, listOfNotNull(playlistPickerTarget))
                                savePlaylists(playlists + created)
                                android.widget.Toast.makeText(context, "Created $name", android.widget.Toast.LENGTH_SHORT).show()
                                playlistPickerTarget = null
                            }
                            showCreatePlaylist = false
                            newPlaylistName = ""
                        }) { Text("Create", color = Violet) }
                    },
                    dismissButton = { TextButton(onClick = { showCreatePlaylist = false; newPlaylistName = "" }) { Text("Cancel", color = Muted) } },
                    containerColor = Panel
                )
            }

            deletePlaylistId?.let { id ->
                val target = playlists.firstOrNull { it.id == id }
                AlertDialog(
                    onDismissRequest = { deletePlaylistId = null },
                    title = { Text("Delete playlist?") },
                    text = { Text("\"${target?.name.orEmpty()}\" will be removed. Your tracks are not deleted.", color = Muted) },
                    confirmButton = {
                        TextButton(onClick = {
                            savePlaylists(playlists.filterNot { it.id == id })
                            deletePlaylistId = null
                            libraryView = null
                        }) { Text("Delete", color = Violet) }
                    },
                    dismissButton = { TextButton(onClick = { deletePlaylistId = null }) { Text("Cancel", color = Muted) } },
                    containerColor = Panel
                )
            }

            playlistPickerTarget?.let { target ->
                if (!showCreatePlaylist) {
                    ModalBottomSheet(
                        onDismissRequest = { playlistPickerTarget = null },
                        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                        containerColor = Panel
                    ) {
                        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 12.dp)) {
                            Text("Add to playlist", fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp))
                            Row(
                                Modifier.fillMaxWidth().clickable { showCreatePlaylist = true }.padding(horizontal = 20.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Add, null, tint = Violet)
                                Text("New playlist", color = Violet, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 14.dp))
                            }
                            playlists.forEach { pl ->
                                Row(
                                    Modifier.fillMaxWidth().clickable { addToPlaylist(pl, target); playlistPickerTarget = null }.padding(horizontal = 20.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.QueueMusic, null, tint = Muted)
                                    Column(Modifier.padding(start = 14.dp)) {
                                        Text(pl.name, maxLines = 1)
                                        Text("${pl.tracks.size} tracks", color = Muted, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }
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
                        val isFav = favorites.any { it.identityKey == track.identityKey }
                        (buildList<Pair<String, () -> Unit>> {
                            if (track.streamUrl.isNotBlank()) {
                                add("Add to queue" to { addToQueue(track) })
                                add("Play next" to { playNext(track) })
                                add("Add to playlist" to { playlistPickerTarget = track })
                            }
                            add((if (isFav) "Remove from favorites" else "Add to favorites") to { toggleFavorite(track) })
                        }).forEach { (label, action) ->
                            Text(
                                label,
                                fontSize = 16.sp,
                                modifier = Modifier.fillMaxWidth().clickable { action(); menuTrack = null }.padding(horizontal = 20.dp, vertical = 16.dp)
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = selectedTrack != null && !isPlayerExpanded,
                enter = fadeIn(animationSpec = tween(MotionTokens.STANDARD)) +
                    slideInVertically(
                        initialOffsetY = { it / 3 },
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy)
                    ),
                exit = fadeOut(animationSpec = tween(MotionTokens.QUICK)) +
                    slideOutVertically(targetOffsetY = { it / 4 }, animationSpec = tween(MotionTokens.QUICK))
            ) {
                selectedTrack?.let { track ->
                    Column(Modifier.fillMaxWidth().animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy)).padding(horizontal = 8.dp, vertical = 4.dp).clip(RoundedCornerShape(14.dp)).background(Panel)) {
                        MiniProgress(clock)
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .pointerInput(Unit) {
                                    var total = 0f
                                    detectVerticalDragGestures(
                                        onDragStart = { total = 0f },
                                        onVerticalDrag = { _, dy -> total += dy },
                                        onDragEnd = { if (total < -40.dp.toPx()) isPlayerExpanded = true }
                                    )
                                }
                                .clickable { isPlayerExpanded = true }.padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (track.artworkUrl != null) {
                                AsyncImage(
                                    model = track.artworkUrl,
                                    contentDescription = "Now playing artwork",
                                    modifier = Modifier.size(44.dp).background(Panel, RoundedCornerShape(8.dp))
                                )
                            } else {
                                Box(
                                    Modifier.size(44.dp).background(
                                        Brush.linearGradient(listOf(Violet, VioletDeep)),
                                        RoundedCornerShape(8.dp)
                                    ),
                                    contentAlignment = Alignment.Center
                                ) { Text("♫", color = Ink, fontSize = 22.sp) }
                            }
                            Column(Modifier.weight(1f).padding(start = 10.dp, end = 4.dp)) {
                                Text(track.title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
                                Text(track.artist, color = Muted, fontSize = 11.sp, maxLines = 1)
                            }
                            IconBtn(Icons.Rounded.SkipPrevious, "Previous", iconSize = 26.dp, boxSize = 40.dp) { player?.seekToPreviousMediaItem() }
                            IconBtn(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (isPlaying) "Pause" else "Play", tint = Violet, iconSize = 32.dp, boxSize = 44.dp) {
                                if (isPlaying) player?.pause() else player?.play()
                                isPlaying = !isPlaying
                            }
                            IconBtn(Icons.Rounded.SkipNext, "Next", iconSize = 26.dp, boxSize = 40.dp) { player?.seekToNextMediaItem() }
                        }
                    }
                }
            }

            if (!isPlayerExpanded) NavigationBar(
                containerColor = Ink,
                contentColor = Violet,
                tonalElevation = 0.dp
            ) {
                listOf("Home", "Search", "Queue", "Upload", "Library", "Extensions").forEach { tab ->
                    val selected = selectedTab == tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { selectedTab = tab },
                        icon = {
                            Icon(
                                when (tab) {
                                    "Home" -> Icons.Rounded.Home
                                    "Search" -> Icons.Rounded.Search
                                    "Queue" -> Icons.Rounded.QueueMusic
                                    "Library" -> Icons.Rounded.LibraryMusic
                                    "Upload" -> Icons.Rounded.CloudUpload
                                    "Extensions" -> Icons.Rounded.Extension
                                    else -> Icons.Rounded.Settings
                                },
                                contentDescription = tab,
                                modifier = Modifier.size(24.dp)
                            )
                        },
                        label = { Text(tab, fontSize = 10.sp) },
                        alwaysShowLabel = true,
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Violet,
                            selectedTextColor = Color.White,
                            indicatorColor = Color(0xFF2A1A52),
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



@Composable
private fun SelectAllTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String,
    shape: RoundedCornerShape = RoundedCornerShape(20.dp),
    containerColor: Color = Panel
) {
    var fieldValue by remember { mutableStateOf(TextFieldValue(value)) }
    LaunchedEffect(value) {
        if (fieldValue.text != value) fieldValue = TextFieldValue(value, selection = TextRange(value.length))
    }
    TextField(
        value = fieldValue,
        onValueChange = {
            fieldValue = it
            onValueChange(it.text)
        },
        modifier = modifier.pointerInput(Unit) {
            detectTapGestures(onDoubleTap = {
                fieldValue = fieldValue.copy(selection = TextRange(0, fieldValue.text.length))
            })
        },
        placeholder = { Text(placeholder, color = Muted) },
        singleLine = true,
        shape = shape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = containerColor,
            unfocusedContainerColor = containerColor,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent
        )
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DiscoveryTrackCard(track: Track, onClick: () -> Unit, onLongClick: () -> Unit) {
    Column(Modifier.width((LocalConfiguration.current.screenWidthDp.dp * 0.39f).coerceIn(132.dp, 176.dp)).combinedClickable(onClick = onClick, onLongClick = onLongClick)) {
        if (track.artworkUrl != null) {
            AsyncImage(model = track.artworkUrl, contentDescription = "Album artwork for ${track.title}", modifier = Modifier.fillMaxWidth().aspectRatio(1f).background(Panel, RoundedCornerShape(12.dp)))
        } else {
            Box(Modifier.fillMaxWidth().aspectRatio(1f).background(Brush.linearGradient(listOf(Color(0xFF3A1F7A), Color(0xFF12081F))), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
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
    val uriHandler = LocalUriHandler.current
    val licenseUrl = track.licenseUrl?.takeIf { it.startsWith("https://creativecommons.org/") }
    val licenseLabel = licenseUrl?.let { url ->
        when {
            url.contains("/publicdomain/zero/") -> "CC0 1.0 · Public Domain Dedication"
            url.contains("/publicdomain/mark/") -> "Public Domain Mark 1.0"
            url.contains("/licenses/by-sa/") -> "CC BY-SA · Attribution-ShareAlike"
            url.contains("/licenses/by/") -> "CC BY · Attribution"
            else -> "Creative Commons license"
        }
    }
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
                    Brush.linearGradient(listOf(Color(0xFF3A1F7A), Color(0xFF12081F))),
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
                when {
                    track.isPreview -> "PREVIEW LISTING · SEARCHING FOR FULL-TRACK MATCH"
                    track.streamUrl.isBlank() -> "${track.artist} · CATALOGUE MATCH · WILL CHECK OTHER PROVIDERS"
                    track.genre.isBlank() -> "${track.artist} · ${track.source}"
                    else -> "${track.artist} · ${track.genre} · ${track.source}"
                },
                color = Muted,
                fontSize = 12.sp,
                maxLines = 1
            )
            if (licenseUrl != null && licenseLabel != null) {
                Text(
                    "LICENSE · $licenseLabel",
                    color = Violet,
                    fontSize = 9.sp,
                    maxLines = 1,
                    modifier = Modifier.clickable { runCatching { uriHandler.openUri(licenseUrl) } }
                )
            }
        }
        IconBtn(if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Favorite", tint = if (isFavorite) Violet else Muted, iconSize = 22.dp, boxSize = 40.dp, onClick = onFavorite)
        IconBtn(Icons.Rounded.PlaylistAdd, "Find a playable source and add to queue", tint = Muted, iconSize = 24.dp, boxSize = 40.dp, onClick = onQueue)
    }
}


@Composable
private fun IconBtn(
    icon: ImageVector,
    description: String?,
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
    iconSize: Dp = 24.dp,
    boxSize: Dp = 44.dp,
    onClick: () -> Unit
) {
    Box(modifier.size(boxSize).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(iconSize))
    }
}


@Composable
private fun LibraryRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(16.dp)).background(Panel).clickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(46.dp).background(Brush.linearGradient(listOf(Color(0xFF3A1F7A), Color(0xFF12081F))), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(24.dp)) }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, maxLines = 1)
            Text(subtitle, color = Muted, fontSize = 12.sp, maxLines = 1)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = Muted)
    }
}

@Composable
private fun FavoriteGlowButton(active: Boolean, onClick: () -> Unit) {
    val glow by animateFloatAsState(if (active) 1f else 0f, tween(400), label = "heartGlow")
    val scale by animateFloatAsState(if (active) 1.15f else 1f, spring(dampingRatio = Spring.DampingRatioHighBouncy), label = "heartScale")
    Box(
        Modifier.size(56.dp)
            .drawBehind {
                if (glow > 0f) {
                    drawCircle(
                        Brush.radialGradient(listOf(Violet.copy(alpha = 0.6f * glow), Color.Transparent)),
                        radius = size.minDimension * 0.95f
                    )
                }
            }
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            if (active) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            contentDescription = if (active) "Remove from favorites" else "Add to favorites",
            tint = if (active) Violet else Color.White,
            modifier = Modifier.size(30.dp).graphicsLayer { scaleX = scale; scaleY = scale }
        )
    }
}


/** Playback position/duration live here so ticking only recomposes the small widgets that read them. */
private class PlaybackClock {
    var position by mutableLongStateOf(0L)
    var duration by mutableLongStateOf(0L)
}

@Composable
private fun MiniProgress(clock: PlaybackClock) {
    Box(
        Modifier.fillMaxWidth().height(2.dp).background(Color(0xFF2A2A32)).drawBehind {
            val fraction = if (clock.duration > 0L) (clock.position.toFloat() / clock.duration).coerceIn(0f, 1f) else 0f
            drawRect(Violet, size = Size(size.width * fraction, size.height))
        }
    )
}

@Composable
private fun SeekBar(clock: PlaybackClock, onSeek: (Long) -> Unit) {
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableStateOf(0f) }
    val duration = clock.duration
    val shown = if (dragging) dragValue.toLong() else clock.position
    Slider(
        value = if (duration > 0L) (if (dragging) dragValue else clock.position.coerceAtMost(duration).toFloat()) else 0f,
        onValueChange = { dragging = true; dragValue = it },
        onValueChangeFinished = { dragging = false; onSeek(dragValue.toLong()) },
        valueRange = 0f..(duration.coerceAtLeast(1L).toFloat())
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(formatPlaybackTime(shown), color = Muted, fontSize = 11.sp)
        Text(formatPlaybackTime(duration), color = Muted, fontSize = 11.sp)
    }
}

/** Picks a rich, readable accent from a tiny artwork bitmap: favors saturated pixels, caps brightness. */
private fun dominantTint(bitmap: android.graphics.Bitmap): Color {
    var r = 0f; var g = 0f; var b = 0f; var weight = 0f
    val hsv = FloatArray(3)
    for (y in 0 until bitmap.height) for (x in 0 until bitmap.width) {
        val px = bitmap.getPixel(x, y)
        android.graphics.Color.colorToHSV(px, hsv)
        val w = 0.05f + hsv[1] * hsv[2]
        r += android.graphics.Color.red(px) * w; g += android.graphics.Color.green(px) * w; b += android.graphics.Color.blue(px) * w
        weight += w
    }
    if (weight <= 0f) return VioletDeep
    android.graphics.Color.RGBToHSV((r / weight).toInt(), (g / weight).toInt(), (b / weight).toInt(), hsv)
    hsv[1] = hsv[1].coerceIn(0.35f, 0.9f)
    hsv[2] = hsv[2].coerceIn(0.28f, 0.55f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}


private class QuickTile(val title: String, val artworkUrl: String?, val icon: ImageVector, val onClick: () -> Unit)

@Composable
private fun QuickTileView(tile: QuickTile, modifier: Modifier) {
    Row(
        modifier.height(56.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF1A1A20)).clickable(onClick = tile.onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (tile.artworkUrl != null) {
            AsyncImage(model = tile.artworkUrl, contentDescription = null, modifier = Modifier.size(56.dp).background(Panel))
        } else {
            Box(
                Modifier.size(56.dp).background(Brush.linearGradient(listOf(Color(0xFF3A1F7A), Color(0xFF12081F)))),
                contentAlignment = Alignment.Center
            ) { Icon(tile.icon, null, tint = Color.White, modifier = Modifier.size(24.dp)) }
        }
        Text(tile.title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, modifier = Modifier.padding(horizontal = 10.dp))
    }
}

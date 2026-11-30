package com.hexarhythm

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.AudioAttributes
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import kotlin.math.max

class PlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null
    private lateinit var activePlayer: ExoPlayer
    private lateinit var standbyPlayer: ExoPlayer
    private val handler = Handler(Looper.getMainLooper())
    private var currentFadeDurationMs = 4_000L
    private var preloadedIndex = -1
    private var fading = false
    private var fadeElapsedMs = 0L
    private var lastTickRealtimeMs = 0L
    private lateinit var musicAudioAttributes: AudioAttributes

    private val playerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (fading && reason != Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                cancelCrossfade()
                return
            }
            if (!fading) {
                preloadedIndex = -1
                prepareNextTrack()
            }
        }

        override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
            if (!fading) prepareNextTrack()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            if (!fading) prepareNextTrack()
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            if (!fading) prepareNextTrack()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (fading) {
                if (isPlaying) standbyPlayer.play() else standbyPlayer.pause()
            }
        }

        override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
            if (fading) cancelCrossfade()
        }
    }

    private val monitor = object : Runnable {
        override fun run() {
            if (!::activePlayer.isInitialized || !::standbyPlayer.isInitialized) return
            maybeStartCrossfade()
            handler.postDelayed(this, 200L)
        }
    }

    private val fadeTicker = object : Runnable {
        override fun run() {
            if (!fading) return
            // Wall-clock progress: the old player's position resets if it auto-advances
            // near the end of the track, which used to freeze the fade at 0.
            val now = SystemClock.elapsedRealtime()
            if (activePlayer.isPlaying) fadeElapsedMs += max(0L, now - lastTickRealtimeMs)
            lastTickRealtimeMs = now
            val progress = (fadeElapsedMs.toFloat() / currentFadeDurationMs).coerceIn(0f, 1f)
            activePlayer.volume = AudioEngine.equalPowerFadeGain(progress, false)
            standbyPlayer.volume = AudioEngine.equalPowerFadeGain(progress, true)

            if (progress >= 1f) {
                finishCrossfade()
            } else {
                handler.postDelayed(this, 50L)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        musicAudioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        activePlayer = buildPlayer().apply {
            setAudioAttributes(musicAudioAttributes, true)
        }
        // Only one player may own audio focus; otherwise starting the standby player
        // makes the active one pause or duck and the crossfade never blends.
        standbyPlayer = buildPlayer().apply {
            setAudioAttributes(musicAudioAttributes, false)
        }
        activePlayer.addListener(playerListener)
        mediaSession = MediaSession.Builder(this, activePlayer).build()
        handler.post(monitor)
    }

    // Float PCM output keeps full resolution through volume/crossfade processing,
    // and a larger buffer avoids stutter on weak connections.
    @OptIn(UnstableApi::class)
    private fun buildPlayer(): ExoPlayer {
        val renderers = DefaultRenderersFactory(this)
            .setEnableAudioFloatOutput(true)
            .setEnableDecoderFallback(true)
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(20_000, 60_000, 1_500, 3_000)
            .build()
        return ExoPlayer.Builder(this, renderers)
            .setLoadControl(loadControl)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    private fun maybeStartCrossfade() {
        if (fading || !activePlayer.isPlaying || !activePlayer.isCommandAvailable(Player.COMMAND_GET_TIMELINE)) return
        if (!activePlayer.hasNextMediaItem()) return

        val nextIndex = activePlayer.nextMediaItemIndex
        if (nextIndex < 0 || preloadedIndex != nextIndex || standbyPlayer.playbackState != Player.STATE_READY) return

        val preferences = getSharedPreferences("playback_settings", MODE_PRIVATE)
        if (!preferences.getBoolean("crossfade_enabled", true)) return
        currentFadeDurationMs = preferences.getInt("crossfade_seconds", 4).coerceIn(2, 12) * 1_000L
        val duration = activePlayer.duration
        if (duration <= currentFadeDurationMs) return
        if (activePlayer.currentPosition >= duration - currentFadeDurationMs) {
            fading = true
            fadeElapsedMs = 0L
            lastTickRealtimeMs = SystemClock.elapsedRealtime()
            standbyPlayer.volume = 0f
            standbyPlayer.play()
            handler.post(fadeTicker)
        }
    }

    private fun prepareNextTrack() {
        if (!::activePlayer.isInitialized || !::standbyPlayer.isInitialized || fading) return
        val nextIndex = if (activePlayer.hasNextMediaItem()) activePlayer.nextMediaItemIndex else -1
        if (nextIndex < 0 || nextIndex >= activePlayer.mediaItemCount) {
            standbyPlayer.pause()
            standbyPlayer.stop()
            standbyPlayer.clearMediaItems()
            standbyPlayer.volume = 0f
            preloadedIndex = -1
            return
        }

        val items = (0 until activePlayer.mediaItemCount).map { activePlayer.getMediaItemAt(it) }
        standbyPlayer.pause()
        standbyPlayer.stop()
        standbyPlayer.clearMediaItems()
        standbyPlayer.shuffleModeEnabled = activePlayer.shuffleModeEnabled
        standbyPlayer.repeatMode = activePlayer.repeatMode
        standbyPlayer.setMediaItems(items, nextIndex, C.TIME_UNSET)
        standbyPlayer.volume = 0f
        preloadedIndex = nextIndex
        standbyPlayer.prepare()
    }

    private fun cancelCrossfade() {
        handler.removeCallbacks(fadeTicker)
        fading = false
        activePlayer.volume = 1f
        standbyPlayer.pause()
        standbyPlayer.volume = 0f
        preloadedIndex = -1
        prepareNextTrack()
    }

    private fun finishCrossfade() {
        handler.removeCallbacks(fadeTicker)
        val previousPlayer = activePlayer
        val nextPlayer = standbyPlayer
        nextPlayer.volume = 1f
        nextPlayer.play()
        previousPlayer.removeListener(playerListener)
        nextPlayer.setAudioAttributes(musicAudioAttributes, true)
        previousPlayer.setAudioAttributes(musicAudioAttributes, false)
        mediaSession?.setPlayer(nextPlayer)

        activePlayer = nextPlayer
        standbyPlayer = previousPlayer
        activePlayer.addListener(playerListener)
        fading = false
        preloadedIndex = -1

        standbyPlayer.pause()
        standbyPlayer.volume = 0f
        standbyPlayer.stop()
        standbyPlayer.clearMediaItems()
        prepareNextTrack()
    }

    override fun onTaskRemoved(rootIntent: android.content.Intent?) {
        if (::activePlayer.isInitialized) {
            activePlayer.pause()
            activePlayer.stop()
            activePlayer.clearMediaItems()
        }
        if (::standbyPlayer.isInitialized) {
            standbyPlayer.pause()
            standbyPlayer.stop()
            standbyPlayer.clearMediaItems()
        }
        handler.removeCallbacks(monitor)
        handler.removeCallbacks(fadeTicker)
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        handler.removeCallbacks(monitor)
        handler.removeCallbacks(fadeTicker)
        mediaSession?.release()
        mediaSession = null
        if (::activePlayer.isInitialized) {
            activePlayer.removeListener(playerListener)
            activePlayer.release()
        }
        if (::standbyPlayer.isInitialized) {
            standbyPlayer.removeListener(playerListener)
            standbyPlayer.release()
        }
        super.onDestroy()
    }
}
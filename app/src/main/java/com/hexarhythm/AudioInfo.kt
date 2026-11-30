package com.hexarhythm

import androidx.media3.common.C
import androidx.media3.common.Player

/** Human-readable description of the audio that is actually playing. */
object AudioInfo {
    fun codecName(mimeType: String?): String? {
        val mime = mimeType?.lowercase() ?: return null
        return when {
            mime == "audio/mpeg" || mime == "audio/mpeg-l2" -> "MP3"
            mime == "audio/mp4a-latm" -> "AAC"
            mime == "audio/flac" -> "FLAC"
            mime == "audio/opus" -> "Opus"
            mime == "audio/vorbis" -> "Vorbis"
            mime == "audio/alac" -> "ALAC"
            mime == "audio/raw" -> "PCM"
            mime.startsWith("audio/") -> mime.removePrefix("audio/").removePrefix("x-").uppercase()
            else -> null
        }
    }

    /** Negative or zero values mean "unknown" and are left out. */
    fun describe(mimeType: String?, bitrate: Int, sampleRate: Int, channels: Int): String? {
        val parts = ArrayList<String>()
        codecName(mimeType)?.let { parts += it }
        if (bitrate > 0) parts += "${(bitrate + 500) / 1000} kbps"
        if (sampleRate > 0) {
            val khz = sampleRate / 1000.0
            parts += (if (sampleRate % 1000 == 0) "${sampleRate / 1000}" else String.format(java.util.Locale.US, "%.1f", khz)) + " kHz"
        }
        when (channels) {
            1 -> parts += "Mono"
            2 -> parts += "Stereo"
            in 3..Int.MAX_VALUE -> parts += "$channels ch"
        }
        return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
    }
}

fun describePlayerAudio(player: Player): String? {
    val group = player.currentTracks.groups.firstOrNull { it.type == C.TRACK_TYPE_AUDIO && it.isSelected } ?: return null
    val index = (0 until group.length).firstOrNull { group.isTrackSelected(it) } ?: return null
    val format = group.getTrackFormat(index)
    return AudioInfo.describe(format.sampleMimeType, format.bitrate, format.sampleRate, format.channelCount)
}

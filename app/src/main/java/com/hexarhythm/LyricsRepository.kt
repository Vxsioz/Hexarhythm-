package com.hexarhythm

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL
import org.json.JSONObject

data class LyricLine(
    val timestampMs: Long,
    val text: String
)

data class TrackLyrics(
    val lines: List<LyricLine>,
    val isSynced: Boolean
)

object LyricsRepository {
    private const val BASE_URL = "https://lrclib.net/api/get"

    suspend fun findLyrics(track: Track): TrackLyrics? = withContext(Dispatchers.IO) {
        val trackName = URLEncoder.encode(track.title, "UTF-8")
        val artistName = URLEncoder.encode(track.artist, "UTF-8")
        val duration = track.durationSeconds.coerceAtLeast(0)
        val url = "$BASE_URL?track_name=$trackName&artist_name=$artistName&duration=$duration"
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10000
            readTimeout = 15000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "Hexarhythm/0.1.0 (Android)")
        }

        try {
            if (connection.responseCode !in 200..299) return@withContext null
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val synced = json.optString("syncedLyrics").takeIf { it.isNotBlank() && it != "null" }
            if (synced != null) {
                val parsed = parseLrc(synced)
                if (parsed.isNotEmpty()) return@withContext TrackLyrics(parsed, true)
            }

            val plain = json.optString("plainLyrics").takeIf { it.isNotBlank() && it != "null" }
                ?: return@withContext null
            val plainLines = plain.lines().filter { it.isNotBlank() }.mapIndexed { index, line ->
                LyricLine(index * 4000L, line.trim())
            }
            TrackLyrics(plainLines, false)
        } finally {
            connection.disconnect()
        }
    }

    private fun parseLrc(source: String): List<LyricLine> {
        val pattern = Regex("\\[(\\d{1,2}):(\\d{2})(?:\\.(\\d{1,3}))?\\]")
        return source.lines().flatMap { line ->
            val matches = pattern.findAll(line).toList()
            if (matches.isEmpty()) emptyList()
            else {
                val text = line.replace(pattern, "").trim()
                if (text.isBlank()) emptyList()
                else matches.map { match ->
                    val minutes = match.groupValues[1].toLong()
                    val seconds = match.groupValues[2].toLong()
                    val fraction = match.groupValues[3].padEnd(3, '0').take(3).ifBlank { "000" }.toLong()
                    LyricLine((minutes * 60 + seconds) * 1000 + fraction, text)
                }
            }
        }.sortedBy { it.timestampMs }
    }
}

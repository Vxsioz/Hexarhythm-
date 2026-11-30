package com.hexarhythm

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.Normalizer
import org.json.JSONArray
import org.json.JSONObject

data class LyricWord(
    val timestampMs: Long,
    val text: String
)

data class LyricLine(
    val timestampMs: Long,
    val text: String,
    val wordTimestamps: List<LyricWord> = emptyList()
)

data class TrackLyrics(
    val lines: List<LyricLine>,
    val isSynced: Boolean
)

object LyricsRepository {
    private const val BASE_URL = "https://lrclib.net/api"
    private const val POSITIVE_CACHE_MS = 10 * 60 * 1000L
    private const val NEGATIVE_CACHE_MS = 2 * 60 * 1000L

    private data class CacheEntry(val lyrics: TrackLyrics?, val savedAt: Long)
    private val cache = mutableMapOf<String, CacheEntry>()

    suspend fun findLyrics(track: Track): TrackLyrics? {
        val key = listOf(track.title, track.artist, track.durationSeconds)
            .joinToString("|") { it.toString().trim().lowercase() }
        synchronized(cache) {
            cache[key]?.let { entry ->
                val ttl = if (entry.lyrics == null) NEGATIVE_CACHE_MS else POSITIVE_CACHE_MS
                if (System.currentTimeMillis() - entry.savedAt < ttl) return entry.lyrics
                cache.remove(key)
            }
        }

        val result = fetchLyrics(track) ?: providerLyrics(track)
        synchronized(cache) {
            cache[key] = CacheEntry(result, System.currentTimeMillis())
            if (cache.size > 100) {
                val oldestKey = cache.minByOrNull { it.value.savedAt }?.key
                if (oldestKey != null) cache.remove(oldestKey)
            }
        }
        return result
    }

    private suspend fun providerLyrics(track: Track): TrackLyrics? {
        val raw = ProviderRuntime.lyrics(track.title, track.artist) ?: return null
        val synced = parseLrc(raw)
        if (synced.isNotEmpty()) return TrackLyrics(synced, true)
        val lines = raw.lines().map { it.trim() }.filter { it.isNotEmpty() }.map { LyricLine(0L, it) }
        return if (lines.isEmpty()) null else TrackLyrics(lines, false)
    }

    private suspend fun fetchLyrics(track: Track): TrackLyrics? = withContext(Dispatchers.IO) {
        val trackName = encode(track.title)
        val artistName = encode(track.artist)
        val duration = track.durationSeconds.coerceAtLeast(0)

        val exactUrl = "$BASE_URL/get?track_name=$trackName&artist_name=$artistName&duration=$duration"
        val exactLyrics = requestObject(exactUrl)?.let(::toTrackLyrics)
        if (exactLyrics != null) return@withContext exactLyrics

        val searchUrl = "$BASE_URL/search?track_name=$trackName&artist_name=$artistName"
        val matches = requestArray(searchUrl) ?: return@withContext null
        val targetTitle = normalize(track.title)
        val targetArtist = normalize(track.artist)

        val candidates = (0 until matches.length()).mapNotNull { matches.optJSONObject(it) }
        val bestMatch = candidates
            .filter { candidate ->
                isCompatibleSearchResult(
                    track.title,
                    track.artist,
                    candidate.optString("trackName"),
                    candidate.optString("artistName")
                ) && isCompatibleDuration(
                    duration.toDouble(),
                    candidate.optDouble("duration", -1.0)
                )
            }
            .maxByOrNull { candidate ->
                val candidateArtist = normalize(candidate.optString("artistName"))
                val titleScore = if (normalize(candidate.optString("trackName")) == targetTitle) 4 else 2
                val artistScore = if (candidateArtist == targetArtist) 4
                    else if (candidateArtist.contains(targetArtist) || targetArtist.contains(candidateArtist)) 2 else 0
                val candidateDuration = candidate.optDouble("duration", -1.0)
                val durationScore = if (duration > 0 && candidateDuration > 0) {
                    (3.0 - kotlin.math.abs(candidateDuration - duration) / 10.0).coerceAtLeast(0.0)
                } else 0.0
                titleScore + artistScore + durationScore
            }

        bestMatch?.let(::toTrackLyrics)
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun normalize(value: String): String = Normalizer.normalize(value, Normalizer.Form.NFKC)
        .lowercase()
        .replace(Regex("[^\\p{L}\\p{M}\\p{N}]+"), " ")
        .trim()
        .replace(Regex("\\s+"), " ")


    internal fun findActiveLyricIndex(lines: List<LyricLine>, positionMs: Long): Int {
        var low = 0
        var high = lines.lastIndex
        var result = -1
        while (low <= high) {
            val mid = low + (high - low) / 2
            if (lines[mid].timestampMs <= positionMs) {
                result = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return result
    }

    internal fun findActiveWordIndex(words: List<LyricWord>, positionMs: Long): Int {
        var low = 0
        var high = words.lastIndex
        var result = -1
        while (low <= high) {
            val mid = low + (high - low) / 2
            if (words[mid].timestampMs <= positionMs) {
                result = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return result
    }

    internal fun isCompatibleSearchResult(
        trackTitle: String,
        trackArtist: String,
        candidateTitle: String,
        candidateArtist: String
    ): Boolean {
        val targetTitle = normalize(trackTitle)
        val matchedTitle = normalize(candidateTitle)
        val targetArtist = normalize(trackArtist)
        val matchedArtist = normalize(candidateArtist)

        val titleMatches = targetTitle.isNotBlank() && matchedTitle.isNotBlank() &&
            (matchedTitle == targetTitle ||
                matchedTitle.contains(targetTitle) || targetTitle.contains(matchedTitle))
        val artistMatches = targetArtist.isBlank() || matchedArtist.isBlank() ||
            matchedArtist == targetArtist ||
            matchedArtist.contains(targetArtist) || targetArtist.contains(matchedArtist)

        return titleMatches && artistMatches
    }


    internal fun isCompatibleDuration(
        targetDurationSeconds: Double,
        candidateDurationSeconds: Double
    ): Boolean {
        if (targetDurationSeconds <= 0.0 || candidateDurationSeconds <= 0.0) return true
        val allowedDifference = maxOf(15.0, targetDurationSeconds * 0.05)
        return kotlin.math.abs(targetDurationSeconds - candidateDurationSeconds) <= allowedDifference
    }

    private fun requestObject(url: String): JSONObject? {
        val connection = openConnection(url)
        return try {
            if (connection.responseCode !in 200..299) return null
            JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        } catch (_: Exception) {
            null
        } finally {
            connection.disconnect()
        }
    }

    private fun requestArray(url: String): JSONArray? {
        val connection = openConnection(url)
        return try {
            if (connection.responseCode !in 200..299) return null
            JSONArray(connection.inputStream.bufferedReader().use { it.readText() })
        } catch (_: Exception) {
            null
        } finally {
            connection.disconnect()
        }
    }

    private fun openConnection(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10000
            readTimeout = 15000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "Hexarhythm/0.1.0 (Android)")
        }

    private fun toTrackLyrics(json: JSONObject): TrackLyrics? {
        val synced = json.optString("syncedLyrics").takeIf { it.isNotBlank() && it != "null" }
        if (synced != null) {
            val parsed = parseLrc(synced)
            if (parsed.isNotEmpty()) return TrackLyrics(parsed, true)
        }

        val plain = json.optString("plainLyrics").takeIf { it.isNotBlank() && it != "null" }
            ?: return null
        val plainLines = plain.lines().filter { it.isNotBlank() }.mapIndexed { index, line ->
            LyricLine(index * 4000L, line.trim())
        }
        return plainLines.takeIf { it.isNotEmpty() }?.let { TrackLyrics(it, false) }
    }

    internal fun parseLrc(source: String): List<LyricLine> {
        val linePattern = Regex("\\[(\\d{1,4}):(\\d{2})(?:\\.(\\d{1,3}))?\\]")
        val wordPattern = Regex("<(\\d{1,4}):(\\d{2})(?:\\.(\\d{1,3}))?>")
        val offset = Regex("(?im)^\\s*\\[offset:([+-]?\\d+)\\]\\s*$")
            .find(source)?.groupValues?.get(1)?.toLongOrNull() ?: 0L

        fun timestamp(match: MatchResult): Long? {
            val minutes = match.groupValues[1].toLongOrNull() ?: return null
            val seconds = match.groupValues[2].toLongOrNull() ?: return null
            if (seconds !in 0L..59L) return null
            val fraction = match.groupValues[3].padEnd(3, '0').take(3)
                .ifBlank { "000" }.toLongOrNull() ?: return null
            return ((minutes * 60L + seconds) * 1000L + fraction + offset).coerceAtLeast(0L)
        }

        return source.lineSequence().flatMap { rawLine ->
            val lineMatches = linePattern.findAll(rawLine).toList()
            if (lineMatches.isEmpty()) return@flatMap emptySequence()

            val firstLineMatch = lineMatches.first()
            val lastLineMatch = lineMatches.last()
            val body = rawLine.removeRange(firstLineMatch.range.first, lastLineMatch.range.last + 1)
            val wordMatches = wordPattern.findAll(body).toList()
            val words = mutableListOf<LyricWord>()

            if (wordMatches.isNotEmpty()) {
                val prefix = body.substring(0, wordMatches.first().range.first)
                val lineStart = timestamp(firstLineMatch) ?: 0L
                if (prefix.isNotBlank()) words += LyricWord(lineStart, prefix)

                wordMatches.forEachIndexed { index, match ->
                    val start = timestamp(match)
                    val nextStart = wordMatches.getOrNull(index + 1)?.range?.first ?: body.length
                    val segment = body.substring(match.range.last + 1, nextStart)
                    if (segment.isNotBlank()) {
                        if (start != null) {
                            words += LyricWord(start, segment)
                        } else if (words.isNotEmpty()) {
                            val previous = words.removeAt(words.lastIndex)
                            words += previous.copy(text = previous.text + segment)
                        } else {
                            words += LyricWord(timestamp(firstLineMatch) ?: 0L, segment)
                        }
                    }
                }
            }

            val displayText = body.replace(wordPattern, "").trim()
            if (displayText.isBlank()) return@flatMap emptySequence()

            val normalizedWords = words
                .sortedBy { it.timestampMs }
                .groupBy { it.timestampMs }
                .map { (time, sameTimeWords) ->
                    LyricWord(time, sameTimeWords.joinToString("") { it.text })
                }

            lineMatches.asSequence().mapNotNull { match ->
                timestamp(match)?.let { time ->
                    LyricLine(time, displayText, normalizedWords)
                }
            }
        }.sortedBy { it.timestampMs }.toList()
    }
}

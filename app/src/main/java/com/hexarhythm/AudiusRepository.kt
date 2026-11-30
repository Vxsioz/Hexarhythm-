package com.hexarhythm

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL

data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val genre: String,
    val artworkUrl: String?,
    val durationSeconds: Int,
    val streamUrl: String,
    val source: String = "Audius",
    val externalUrl: String? = null,
    val isPreview: Boolean = false,
    val album: String = "",
    val isrc: String? = null,
    /** Original license declaration supplied by the playback provider, when available. */
    val licenseUrl: String? = null,
    /** True only when a community uploader explicitly attested to distribution rights. */
    val rightsConfirmed: Boolean = false
) {
    /** Stable identity across catalogue providers; never depends on a temporary stream URL. */
    val identityKey: String
        get() {
            val code = isrc?.uppercase(java.util.Locale.ROOT)
                ?.filter { it.isLetterOrDigit() }
                ?.takeIf { it.matches(Regex("[A-Z0-9]{12}")) }
            if (code != null) return "isrc:$code"
            val titleKey = TrackMatcher.normalize(title)
            val artistKey = TrackMatcher.normalize(artist)
            val version = TrackMatcher.versionTags(title).joinToString("+")
            return if (titleKey.isNotBlank() && artistKey.isNotBlank()) {
                if (version.isEmpty()) "track:$titleKey|$artistKey" else "track:$titleKey|$artistKey|$version"
            } else {
                "provider:${source.trim().lowercase(java.util.Locale.ROOT)}:$id"
            }
        }
}

object AudiusRepository {
    private const val BASE_URL = "https://api.audius.co/v1"
    private const val APP_NAME = "Hexarhythm"

    suspend fun searchTracks(query: String): List<Track> = withContext(Dispatchers.IO) {
        val encodedQuery = URLEncoder.encode(query.trim(), "UTF-8")
        val connection = (URL("$BASE_URL/tracks/search?query=$encodedQuery&limit=25&app_name=$APP_NAME").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12000
            readTimeout = 20000
            setRequestProperty("Accept", "application/json")
        }

        try {
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = stream.bufferedReader().use { it.readText() }
            if (status !in 200..299) {
                throw IllegalStateException("Audius request failed ($status)")
            }

            val data = JSONObject(body).optJSONArray("data") ?: return@withContext emptyList()
            buildList {
                for (index in 0 until data.length()) {
                    val item = data.optJSONObject(index) ?: continue
                    val id = item.opt("id")?.toString()?.takeIf { it.isNotBlank() } ?: continue
                    val title = item.optString("title").takeIf { it.isNotBlank() } ?: "Untitled track"
                    val user = item.optJSONObject("user")
                    val artist = user?.optString("name")?.takeIf { it.isNotBlank() }
                        ?: item.optString("artist_name").ifBlank { "Unknown artist" }
                    val artwork = item.optJSONObject("artwork")?.let { a -> a.optString("480x480").ifBlank { a.optString("150x150") } }
                        ?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
                    add(
                        Track(
                            id = id,
                            title = title,
                            artist = artist,
                            genre = item.optString("genre"),
                            artworkUrl = artwork,
                            durationSeconds = item.optInt("duration", 0),
                            streamUrl = "$BASE_URL/tracks/$id/stream?app_name=$APP_NAME",
                            album = item.optString("album"),
                            isrc = item.optString("isrc").takeIf { it.isNotBlank() }
                        )
                    )
                }
            }
        } finally {
            connection.disconnect()
        }
    }
    suspend fun trendingTracks(): List<Track> = withContext(Dispatchers.IO) {
        val connection = (URL("$BASE_URL/tracks/trending?time=week&limit=25&app_name=$APP_NAME").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10000
            readTimeout = 15000
            setRequestProperty("Accept", "application/json")
        }
        try {
            val status = connection.responseCode
            val body = (if (status in 200..299) connection.inputStream else connection.errorStream).bufferedReader().use { it.readText() }
            if (status !in 200..299) throw IllegalStateException("Audius trending request failed ($status)")
            val data = JSONObject(body).optJSONArray("data") ?: return@withContext emptyList()
            buildList {
                for (index in 0 until data.length()) {
                    val item = data.optJSONObject(index) ?: continue
                    val id = item.opt("id")?.toString()?.takeIf { it.isNotBlank() } ?: continue
                    val user = item.optJSONObject("user")
                    val artwork = item.optJSONObject("artwork")?.let { a -> a.optString("480x480").ifBlank { a.optString("150x150") } }
                        ?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
                        ?: item.optJSONObject("artwork")?.let { a -> a.optString("480x480").ifBlank { a.optString("150x150") } }
                            ?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
                    add(Track(
                        id = id,
                        title = item.optString("title").ifBlank { "Untitled track" },
                        artist = user?.optString("name")?.takeIf { it.isNotBlank() }
                            ?: item.optString("artist_name").ifBlank { "Unknown artist" },
                        genre = item.optString("genre"),
                        artworkUrl = artwork,
                        durationSeconds = item.optInt("duration", 0),
                        streamUrl = "$BASE_URL/tracks/$id/stream?app_name=$APP_NAME",
                        album = item.optString("album"),
                        isrc = item.optString("isrc").takeIf { it.isNotBlank() }
                    ))
                }
            }
        } finally {
            connection.disconnect()
        }
    }

}


/**
 * Mainstream song discovery through Apple's public iTunes Search API.
 * Apple catalog entries are discovery metadata and open the official store
 * for playback; they are never passed to Hexarhythm's audio player.
 */
object AppleMusicRepository {
    suspend fun searchSongs(query: String): List<Track> = withContext(Dispatchers.IO) {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val url = URL("https://itunes.apple.com/search?term=$encoded&entity=song&limit=25&country=ph")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10000
            readTimeout = 15000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "Hexarhythm/1.0 Android")
        }
        try {
            val status = connection.responseCode
            val body = (if (status in 200..299) connection.inputStream else connection.errorStream)
                .bufferedReader().use { it.readText() }
            if (status !in 200..299) throw IllegalStateException("Apple Music search failed ($status)")
            val results = JSONObject(body).optJSONArray("results") ?: return@withContext emptyList()
            buildList {
                for (index in 0 until results.length()) {
                    val item = results.optJSONObject(index) ?: continue
                    val storeUrl = item.optString("trackViewUrl").takeIf { it.startsWith("https://") } ?: continue
                    val trackId = item.optLong("trackId", -1L)
                    if (trackId <= 0L) continue
                    val artwork = item.optString("artworkUrl100")
                        .takeIf { it.startsWith("https://") }
                        ?.replace("100x100bb", "600x600bb")
                    add(Track(
                        id = "apple-$trackId",
                        title = item.optString("trackName").ifBlank { "Unknown track" },
                        artist = item.optString("artistName").ifBlank { "Unknown artist" },
                        genre = item.optString("primaryGenreName"),
                        artworkUrl = artwork,
                        durationSeconds = (item.optLong("trackTimeMillis", 0L) / 1000L).toInt(),
                        streamUrl = "",
                        source = "Apple Music",
                        externalUrl = storeUrl,
                        isPreview = false,
                        album = item.optString("collectionName"),
                        isrc = item.optString("isrc").takeIf { it.isNotBlank() }
                    ))
                }
            }
        } finally {
            connection.disconnect()
        }
    }
}

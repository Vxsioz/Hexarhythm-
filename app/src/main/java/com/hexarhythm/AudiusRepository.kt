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
    val streamUrl: String
)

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
                            streamUrl = "$BASE_URL/tracks/$id/stream?app_name=$APP_NAME"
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
                        streamUrl = "$BASE_URL/tracks/$id/stream?app_name=$APP_NAME"
                    ))
                }
            }
        } finally {
            connection.disconnect()
        }
    }

}

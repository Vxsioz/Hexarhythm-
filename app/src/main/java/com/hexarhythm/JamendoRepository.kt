package com.hexarhythm

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

object JamendoRepository {
    private val clientId: String get() = BuildConfig.JAMENDO_CLIENT_ID.trim()

    suspend fun searchTracks(query: String): List<Track> = withContext(Dispatchers.IO) {
        val safeQuery = query.trim().take(120)
        if (safeQuery.isBlank() || clientId.isBlank()) return@withContext emptyList()
        val address = "https://api.jamendo.com/v3.0/tracks/?client_id=" +
            URLEncoder.encode(clientId, "UTF-8") + "&format=json&limit=25&search=" +
            URLEncoder.encode(safeQuery, "UTF-8") + "&include=licenses&audioformat=mp32"
        val connection = (URL(address).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10000
            readTimeout = 15000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "Hexarhythm/1.0 Android")
            instanceFollowRedirects = false
        }
        try {
            val status = connection.responseCode
            val body = (if (status in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (status !in 200..299) throw IllegalStateException("Jamendo request failed ($status)")
            val results = JSONObject(body).optJSONArray("results") ?: return@withContext emptyList()
            buildList {
                for (i in 0 until results.length()) {
                    val item = results.optJSONObject(i) ?: continue
                    parseTrack(item)?.let(::add)
                }
            }.distinctBy { it.id }
        } finally { connection.disconnect() }
    }

    /** Jamendo's official chart endpoint, filtered through the same rights and duration checks. */
    suspend fun trendingTracks(): List<Track> = withContext(Dispatchers.IO) {
        if (clientId.isBlank()) return@withContext emptyList()
        val address = "https://api.jamendo.com/v3.0/charts/track/?client_id=" +
            URLEncoder.encode(clientId, "UTF-8") + "&format=json&limit=25&include=licenses&audioformat=mp32"
        val connection = (URL(address).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10000
            readTimeout = 15000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "Hexarhythm/1.0 Android")
            instanceFollowRedirects = false
        }
        try {
            val status = connection.responseCode
            val body = (if (status in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (status !in 200..299) throw IllegalStateException("Jamendo charts request failed ($status)")
            val results = JSONObject(body).optJSONArray("results") ?: return@withContext emptyList()
            buildList {
                for (i in 0 until results.length()) {
                    val item = results.optJSONObject(i) ?: continue
                    parseTrack(item)?.let(::add)
                }
            }.distinctBy { it.id }
        } finally { connection.disconnect() }
    }

    internal fun parseTrack(item: JSONObject): Track? {
        val id = item.opt("id")?.toString()?.takeIf { it.matches(Regex("[0-9]{1,20}")) } ?: return null
        val title = item.optString("name").trim().takeIf { it.isNotBlank() } ?: return null
        val artist = item.optString("artist_name").trim().takeIf { it.isNotBlank() } ?: return null
        val stream = item.optString("audio").takeIf { isPublicHttpsUrl(it) } ?: return null
        if (!isPermittedLicense(item.optString("license_ccurl"))) return null
        val duration = item.optInt("duration", 0).coerceAtLeast(0)
        if (duration < 60) return null
        val artwork = item.optString("album_image").ifBlank { item.optString("image") }.takeIf { isPublicHttpsUrl(it) }
        val external = item.optString("shareurl").takeIf { isPublicHttpsUrl(it) }
        return Track("jamendo:$id", title, artist, item.optString("musicinfo"), artwork,
            duration, stream, "Jamendo", external, false, item.optString("album_name"),
            item.optString("isrc").takeIf { it.isNotBlank() },
            item.optString("license_ccurl").takeIf { it.isNotBlank() })
    }

    internal fun isPermittedLicense(value: String): Boolean {
        val license = value.trim().lowercase(Locale.ROOT).trimEnd('/')
        return license.matches(Regex("https?://creativecommons\\.org/licenses/by/[0-9.]+")) ||
            license.matches(Regex("https?://creativecommons\\.org/licenses/by-sa/[0-9.]+")) ||
            license.matches(Regex("https?://creativecommons\\.org/publicdomain/(zero|mark)/1\\.0"))
    }
}

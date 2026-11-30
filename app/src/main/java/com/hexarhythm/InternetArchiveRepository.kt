package com.hexarhythm

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

object InternetArchiveRepository {
    suspend fun searchTracks(query: String): List<Track> = withContext(Dispatchers.IO) {
        val safeQuery = query.trim().replace("\"", " ").take(100)
        if (safeQuery.isBlank()) return@withContext emptyList()
        val archiveQuery = "mediatype:audio AND (title:\"$safeQuery\" OR creator:\"$safeQuery\")"
        val encoded = URLEncoder.encode(archiveQuery, "UTF-8")
        val searchUrl = "https://archive.org/advancedsearch.php?q=$encoded&fl[]=identifier&rows=15&page=1&output=json"
        val docs = JSONObject(readHttps(searchUrl)).optJSONObject("response")?.optJSONArray("docs")
            ?: return@withContext emptyList()
        buildList {
            for (index in 0 until docs.length()) {
                val doc = docs.optJSONObject(index) ?: continue
                val identifier = doc.optString("identifier")
                if (!identifier.matches(Regex("[A-Za-z0-9._-]{1,120}"))) continue
                runCatching { parseTrack(identifier, JSONObject(readHttps("https://archive.org/metadata/$identifier"))) }
                    .getOrNull()?.let(::add)
            }
        }.distinctBy { it.id }
    }

    internal fun parseTrack(identifier: String, item: JSONObject): Track? {
        val metadata = item.optJSONObject("metadata") ?: return null
        if (!isPermittedLicense(metadata.optString("licenseurl"))) return null
        val files = item.optJSONArray("files") ?: return null
        val audio = (0 until files.length()).mapNotNull { files.optJSONObject(it) }
            .filter { file ->
                val name = file.optString("name")
                val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                file.optString("private") != "true" && ext in setOf("mp3", "ogg", "oga", "flac", "wav", "aac", "m4a")
            }
            .mapNotNull { file ->
                val duration = file.optString("length").toDoubleOrNull()
                    ?.takeIf { it.isFinite() && it >= 60.0 }?.toInt() ?: return@mapNotNull null
                file to duration
            }
            .sortedBy { if (it.first.optString("name").endsWith(".mp3", true)) 0 else 1 }
            .firstOrNull() ?: return null
        val audioFile = audio.first
        val filename = audioFile.optString("name").takeIf { it.isNotBlank() } ?: return null
        val encodedPath = filename.split("/").joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
        val artist = when (val creator = metadata.opt("creator")) {
            is JSONArray -> (0 until creator.length()).map { creator.optString(it) }.filter { it.isNotBlank() }.joinToString(", ")
            null -> ""
            else -> creator.toString()
        }.ifBlank { "Internet Archive contributor" }
        val duration = audio.second
        return Track(
            id = "ia:$identifier:$filename",
            title = metadata.optString("title").ifBlank { filename.substringAfterLast('/').substringBeforeLast('.') },
            artist = artist,
            genre = metadata.optString("subject"),
            artworkUrl = "https://archive.org/services/img/$identifier",
            durationSeconds = duration,
            streamUrl = "https://archive.org/download/$identifier/$encodedPath",
            source = "Internet Archive",
            externalUrl = "https://archive.org/details/$identifier",
            album = metadata.optString("album"),
            licenseUrl = metadata.optString("licenseurl").takeIf { it.isNotBlank() }
        )
    }

    internal fun isPermittedLicense(licenseUrl: String): Boolean {
        val value = licenseUrl.trim().lowercase(Locale.ROOT).trimEnd('/')
        val publicDomain = Regex("^https?://creativecommons\\.org/publicdomain/(zero|mark)/1\\.0$").matches(value)
        val attribution = Regex("^https?://creativecommons\\.org/licenses/by(-sa)?/[0-9.]+$").matches(value)
        return publicDomain || attribution
    }

    private fun readHttps(address: String): String {
        require(address.startsWith("https://archive.org/"))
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
            if (status !in 200..299) throw IllegalStateException("Internet Archive request failed ($status)")
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}
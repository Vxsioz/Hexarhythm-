package com.hexarhythm

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object TrackStore {
    private const val PREFS = "hexarhythm_library"
    private const val FAVORITES = "favorite_tracks"

    fun loadFavorites(context: Context): List<Track> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(FAVORITES, "[]") ?: "[]"
        val array = runCatching { JSONArray(raw) }.getOrElse { JSONArray() }
        return buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                add(Track(
                    id = item.optString("id"),
                    title = item.optString("title"),
                    artist = item.optString("artist"),
                    genre = item.optString("genre"),
                    artworkUrl = item.optString("artworkUrl").takeIf { it.isNotBlank() },
                    durationSeconds = item.optInt("durationSeconds"),
                    streamUrl = item.optString("streamUrl")
                ))
            }
        }
    }


    private const val RECENT = "recently_played"
    private const val SEARCHES = "recent_searches"

    fun loadRecentTracks(context: Context): List<Track> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(RECENT, "[]") ?: "[]"
        val array = runCatching { JSONArray(raw) }.getOrElse { JSONArray() }
        return buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                add(Track(item.optString("id"), item.optString("title"), item.optString("artist"), item.optString("genre"), item.optString("artworkUrl").takeIf { it.isNotBlank() }, item.optInt("durationSeconds"), item.optString("streamUrl")))
            }
        }
    }

    fun addRecent(context: Context, track: Track) {
        val tracks = (listOf(track) + loadRecentTracks(context).filterNot { it.id == track.id }).take(20)
        val array = JSONArray()
        tracks.forEach { item ->
            array.put(JSONObject().apply {
                put("id", item.id); put("title", item.title); put("artist", item.artist)
                put("genre", item.genre); put("artworkUrl", item.artworkUrl ?: "")
                put("durationSeconds", item.durationSeconds); put("streamUrl", item.streamUrl)
            })
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(RECENT, array.toString()).apply()
    }

    fun loadSearches(context: Context): List<String> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(SEARCHES, "[]") ?: "[]"
        val array = runCatching { JSONArray(raw) }.getOrElse { JSONArray() }
        return (0 until array.length()).mapNotNull { array.optString(it).takeIf { it.isNotBlank() } }
    }

    fun addSearch(context: Context, query: String) {
        val clean = query.trim().take(60)
        if (clean.isBlank()) return
        val values = (listOf(clean) + loadSearches(context).filterNot { it.equals(clean, true) }).take(8)
        val array = JSONArray()
        values.forEach { array.put(it) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(SEARCHES, array.toString()).apply()
    }

    fun saveFavorites(context: Context, tracks: List<Track>) {
        val array = JSONArray()
        tracks.forEach { track ->
            array.put(JSONObject().apply {
                put("id", track.id)
                put("title", track.title)
                put("artist", track.artist)
                put("genre", track.genre)
                put("artworkUrl", track.artworkUrl ?: "")
                put("durationSeconds", track.durationSeconds)
                put("streamUrl", track.streamUrl)
            })
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(FAVORITES, array.toString()).apply()
    }
}

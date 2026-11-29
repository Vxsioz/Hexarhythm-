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

package com.hexarhythm

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

object LocalMusicStore {
    private const val PREFS = "hexarhythm_library"
    private const val KEY = "imported_local_tracks"

    fun load(context: Context): List<Track> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "[]") ?: "[]"
        val array = runCatching { JSONArray(raw) }.getOrElse { JSONArray() }
        return buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val path = item.optString("path")
                if (path.isBlank() || !File(path).exists()) continue
                add(Track(
                    id = item.optString("id"),
                    title = item.optString("title").ifBlank { "Unknown track" },
                    artist = item.optString("artist").ifBlank { "Local file" },
                    genre = "Local music",
                    artworkUrl = null,
                    durationSeconds = item.optInt("durationSeconds"),
                    streamUrl = Uri.fromFile(File(path)).toString(),
                    source = "On device"
                ))
            }
        }
    }

    fun fileSize(track: Track): Long {
        val path = Uri.parse(track.streamUrl).path ?: return 0L
        return File(path).takeIf { it.exists() }?.length() ?: 0L
    }

    fun totalSize(context: Context): Long = load(context).sumOf(::fileSize)

    fun import(context: Context, uri: Uri): Track {
        val directory = File(context.filesDir, "imported_music").apply { mkdirs() }
        val id = "local_" + UUID.randomUUID().toString()
        val extension = context.contentResolver.getType(uri)?.substringAfter("/")?.lowercase()
            ?.takeIf { it.matches(Regex("[a-z0-9]{2,5}")) } ?: "audio"
        val destination = File(directory, "$id.$extension")
        try {
            context.contentResolver.openInputStream(uri).use { input ->
                requireNotNull(input) { "Unable to open the selected audio file." }.use { source ->
                    destination.outputStream().use { output -> source.copyTo(output) }
                }
            }
            require(destination.length() > 0L) { "The selected audio file is empty." }
        } catch (error: Exception) {
            destination.delete()
            throw error
        }

        val retriever = MediaMetadataRetriever()
        var title = destination.nameWithoutExtension
        var artist = "Local file"
        var durationSeconds = 0
        try {
            retriever.setDataSource(destination.absolutePath)
            title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() } ?: title
            artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() } ?: artist
            durationSeconds = (retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L).div(1000L).toInt()
        } catch (_: Exception) {
        } finally {
            runCatching { retriever.release() }
        }

        val track = Track(id, title, artist, "Local music", null, durationSeconds, Uri.fromFile(destination).toString(), source = "On device")
        val existing = load(context).filterNot { it.id == id }
        save(context, existing + track)
        return track
    }

    fun delete(context: Context, track: Track) {
        val file = Uri.parse(track.streamUrl).path?.let(::File)
        file?.delete()
        save(context, load(context).filterNot { it.id == track.id })
    }

    private fun save(context: Context, tracks: List<Track>) {
        val array = JSONArray()
        tracks.forEach { track ->
            val path = Uri.parse(track.streamUrl).path ?: return@forEach
            array.put(JSONObject().apply {
                put("id", track.id)
                put("title", track.title)
                put("artist", track.artist)
                put("path", path)
                put("durationSeconds", track.durationSeconds)
            })
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, array.toString()).apply()
    }
}

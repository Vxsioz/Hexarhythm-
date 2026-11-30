package com.hexarhythm

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

data class CommunityProfile(val publicId: String, val username: String, val email: String = "", val avatarUrl: String? = null, val description: String = "", val pronouns: String = "")
data class CommunityPublicProfile(val authUserId: String, val publicId: String, val username: String, val avatarUrl: String? = null, val description: String = "", val pronouns: String = "")

data class CommunityTrack(
    val id: String,
    val title: String,
    val artist: String,
    val storagePath: String,
    val durationSeconds: Int,
    val starCount: Int,
    val uploaderId: String,
    val createdAt: String,
    val profileVisible: Boolean = true,
    val playsCount: Int = 0,
    val rightsConfirmed: Boolean = false
) {
    val streamUrl: String
        get() = "${CommunityUploadRepository.baseUrl}/storage/v1/object/public/community-audio/$storagePath"
}

object CommunityUploadRepository {
    private const val PREFS = "community_upload_auth"
    private const val ACCESS_TOKEN = "access_token"
    private const val USER_ID = "user_id"
    internal val baseUrl: String
        get() {
            val configured = Uri.parse(BuildConfig.SUPABASE_URL.trim())
            val scheme = configured.scheme ?: ""
            val authority = configured.encodedAuthority ?: ""
            return if (scheme.isNotBlank() && authority.isNotBlank()) "$scheme://$authority" else ""
        }
    private val apiKey: String get() = BuildConfig.SUPABASE_ANON_KEY
    private const val AUTH_REDIRECT = "hexarhythm://auth/callback"
    val isConfigured: Boolean get() = baseUrl.startsWith("https://") && apiKey.isNotBlank()
    fun currentUserId(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(USER_ID, null)
    private fun token(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(ACCESS_TOKEN, null)

    private fun request(
        context: Context,
        path: String,
        method: String = "GET",
        body: ByteArray? = null,
        contentType: String = "application/json",
        authenticated: Boolean = false,
        extraHeaders: Map<String, String> = emptyMap()
    ): String {
        check(isConfigured) { "Supabase is not configured yet." }
        val connection = (URL("$baseUrl$path").openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15000
            readTimeout = 30000
            setRequestProperty("apikey", apiKey)
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Authorization", supabaseBearer(if (authenticated) token(context) else null, apiKey))
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", contentType)
            }
            extraHeaders.forEach { (key, value) -> setRequestProperty(key, value) }
        }
        try {
            if (body != null) connection.outputStream.use { it.write(body) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                val message = runCatching {
                    val json = JSONObject(response)
                    listOf("message", "msg", "error_description", "error", "hint")
                        .firstNotNullOfOrNull { key -> json.optString(key).takeIf { it.isNotBlank() && it != "null" } }
                }.getOrNull()
                throw IllegalStateException(message ?: "Server request failed ($status). Check the Supabase project URL and API key.")
            }
            return response
        } finally {
            connection.disconnect()
        }
    }

    suspend fun signIn(context: Context, email: String, password: String, createAccount: Boolean, username: String = "", age: Int = 0, termsAccepted: Boolean = false): String =
        withContext(Dispatchers.IO) {
            val path = if (createAccount) "/auth/v1/signup?redirect_to=" + URLEncoder.encode(AUTH_REDIRECT, "UTF-8") else "/auth/v1/token?grant_type=password"
            val payload = JSONObject().put("email", email.trim()).put("password", password)
            if (createAccount) payload.put("data", JSONObject().put("username", username.trim()).put("age", age).put("terms_accepted", termsAccepted).put("terms_accepted_at", java.time.Instant.now().toString()))
            val body = payload.toString().toByteArray()
            val response = JSONObject(request(context, path, "POST", body))
            val accessToken = response.optString("access_token")
            val user = response.optJSONObject("user") ?: response
            val userId = user.optString("id")
            if (userId.isBlank()) throw IllegalStateException("Authentication did not return an account.")
            if (accessToken.isBlank()) {
                if (createAccount) return@withContext userId
                throw IllegalStateException("Sign-in did not return a session.")
            }
            if (user.optString("email_confirmed_at").isBlank()) throw IllegalStateException("Verify the link sent to your Gmail before signing in.")
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(ACCESS_TOKEN, accessToken).putString(USER_ID, userId).apply()
            userId
        }

    suspend fun resendSignupVerification(context: Context, email: String) = withContext(Dispatchers.IO) {
        require(email.trim().endsWith("@gmail.com", ignoreCase = true)) { "Enter the Gmail address used to create your account." }
        val payload = JSONObject().put("type", "signup").put("email", email.trim()).put("options", JSONObject().put("emailRedirectTo", AUTH_REDIRECT)).toString().toByteArray()
        request(context, "/auth/v1/resend", "POST", payload)
    }

    suspend fun loadProfile(context: Context): CommunityProfile = withContext(Dispatchers.IO) {
        val userId = currentUserId(context) ?: error("Sign in first.")
        val encoded = URLEncoder.encode(userId, "UTF-8")
        val rows = JSONArray(request(context, "/rest/v1/hexarhythm_profiles?select=public_user_id,username,avatar_url,description,pronouns&auth_user_id=eq.$encoded", authenticated = true))
        val row = rows.optJSONObject(0) ?: error("Your account profile is not ready yet. Verify your email and sign in again.")
        val authUser = JSONObject(request(context, "/auth/v1/user", authenticated = true))
        CommunityProfile(row.optString("public_user_id").trim(), row.optString("username"), authUser.optString("email"), row.optString("avatar_url").takeIf { it.isNotBlank() }, row.optString("description"), row.optString("pronouns"))
    }

    suspend fun saveProfileDetails(context: Context, username: String, description: String, pronouns: String) = withContext(Dispatchers.IO) {
        val userId = currentUserId(context) ?: error("Sign in first.")
        require(username.trim().length in 3..24 && username.trim().matches(Regex("[A-Za-z0-9_.-]+"))) { "Username must be 3–24 characters and use letters, numbers, dots, underscores, or hyphens." }
        require(description.length <= 300 && pronouns.length <= 40) { "Your description or pronouns are too long." }
        val owner = URLEncoder.encode(userId, "UTF-8")
        val payload = JSONObject().put("username", username.trim()).put("description", description.trim()).put("pronouns", pronouns.trim()).toString().toByteArray()
        request(context, "/rest/v1/hexarhythm_profiles?auth_user_id=eq.$owner", "PATCH", payload, authenticated = true, extraHeaders = mapOf("Prefer" to "return=minimal"))
    }

    suspend fun changeAccountEmail(context: Context, email: String) = withContext(Dispatchers.IO) {
        require(email.trim().matches(Regex("^[A-Za-z0-9._%+-]+@gmail\\.com$"))) { "Enter a valid Gmail address." }
        request(context, "/auth/v1/user", "PUT", JSONObject().put("email", email.trim()).toString().toByteArray(), authenticated = true)
    }

    suspend fun changeAccountPassword(context: Context, password: String) = withContext(Dispatchers.IO) {
        require(password.length >= 8) { "Use a password with at least 8 characters." }
        request(context, "/auth/v1/user", "PUT", JSONObject().put("password", password).toString().toByteArray(), authenticated = true)
    }

    suspend fun uploadProfileAvatar(context: Context, uri: Uri, mimeType: String) = withContext(Dispatchers.IO) {
        val userId = currentUserId(context) ?: error("Sign in first.")
        val extension = when (mimeType.lowercase()) { "image/png" -> "png"; "image/webp" -> "webp"; else -> "jpg" }
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error("Could not read the image.")
        require(bytes.size in 1..(5 * 1024 * 1024)) { "Profile pictures must be 5 MB or smaller." }
        val path = "$userId/avatar.$extension"
        val encodedPath = path.split("/").joinToString("/") { URLEncoder.encode(it, "UTF-8") }
        val connection = (URL("$baseUrl/storage/v1/object/profile-avatars/$encodedPath").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; connectTimeout = 15000; readTimeout = 30000; doOutput = true
            setRequestProperty("apikey", apiKey)
            setRequestProperty("Authorization", supabaseBearer(token(context), apiKey))
            setRequestProperty("Content-Type", mimeType.ifBlank { "image/jpeg" })
            setRequestProperty("x-upsert", "true")
        }
        try {
            connection.outputStream.use { it.write(bytes) }
            val status = connection.responseCode
            if (status !in 200..299) throw IllegalStateException("Profile picture upload failed ($status).")
        } finally { connection.disconnect() }
        val publicUrl = "$baseUrl/storage/v1/object/public/profile-avatars/$encodedPath"
        val owner = URLEncoder.encode(userId, "UTF-8")
        request(context, "/rest/v1/hexarhythm_profiles?auth_user_id=eq.$owner", "PATCH", JSONObject().put("avatar_url", publicUrl).toString().toByteArray(), authenticated = true, extraHeaders = mapOf("Prefer" to "return=minimal"))
    }

    fun signOut(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }

    suspend fun searchPublicProfiles(context: Context, query: String): List<CommunityPublicProfile> = withContext(Dispatchers.IO) {
        val safeQuery = query.trim().filter { it.isLetterOrDigit() || it in "_.-" }.take(24)
        require(safeQuery.length >= 2) { "Enter at least two letters or digits." }
        val q = URLEncoder.encode(safeQuery, "UTF-8")
        val rows = JSONArray(request(context, "/rest/v1/hexarhythm_public_profiles?select=auth_user_id,public_user_id,username,avatar_url,description,pronouns&or=(username.ilike.*$q*,public_user_id.eq.$q)&order=username.asc&limit=20", authenticated = false))
        buildList {
            for (i in 0 until rows.length()) {
                val row = rows.optJSONObject(i) ?: continue
                add(CommunityPublicProfile(row.optString("auth_user_id"), row.optString("public_user_id").trim(), row.optString("username"), row.optString("avatar_url").takeIf { it.isNotBlank() }, row.optString("description"), row.optString("pronouns")))
            }
        }
    }

    suspend fun loadProfileUploads(context: Context, ownerId: String): List<CommunityTrack> = withContext(Dispatchers.IO) {
        val owner = URLEncoder.encode(ownerId, "UTF-8")
        val raw = request(context, "/rest/v1/community_tracks?select=*&uploader_id=eq.$owner&profile_visible=eq.true&order=created_at.desc&limit=100", authenticated = false)
        val array = JSONArray(raw)
        buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                add(CommunityTrack(item.optString("id"), item.optString("title"), item.optString("artist"), item.optString("storage_path"), item.optInt("duration_seconds"), item.optInt("star_count"), item.optString("uploader_id"), item.optString("created_at"), item.optBoolean("profile_visible", true), item.optInt("plays_count"), item.optBoolean("rights_confirmed", false)))
            }
        }
    }

    suspend fun loadOwnProfileUploads(context: Context): List<CommunityTrack> = withContext(Dispatchers.IO) {
        val userId = currentUserId(context) ?: error("Sign in first.")
        val owner = URLEncoder.encode(userId, "UTF-8")
        val raw = request(context, "/rest/v1/community_tracks?select=*&uploader_id=eq.$owner&order=created_at.desc&limit=100", authenticated = true)
        val array = JSONArray(raw)
        buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                add(CommunityTrack(item.optString("id"), item.optString("title"), item.optString("artist"), item.optString("storage_path"), item.optInt("duration_seconds"), item.optInt("star_count"), item.optString("uploader_id"), item.optString("created_at"), item.optBoolean("profile_visible", true), item.optInt("plays_count")))
            }
        }
    }
    suspend fun setProfileVisibility(context: Context, trackId: String, visible: Boolean) = withContext(Dispatchers.IO) {
        val id = URLEncoder.encode(trackId, "UTF-8")
        request(context, "/rest/v1/community_tracks?id=eq.$id", "PATCH", JSONObject().put("profile_visible", visible).toString().toByteArray(), authenticated = true, extraHeaders = mapOf("Prefer" to "return=minimal"))
    }

    suspend fun recordPlay(context: Context, trackId: String) = withContext(Dispatchers.IO) {
        val userId = currentUserId(context) ?: return@withContext
        val payload = JSONObject().put("track_id", trackId).put("user_id", userId).toString().toByteArray()
        request(context, "/rest/v1/community_track_plays", "POST", payload, authenticated = true, extraHeaders = mapOf("Prefer" to "resolution=ignore-duplicates,return=minimal"))
    }

    suspend fun loadTrendingCommunityUploads(context: Context): List<CommunityTrack> = withContext(Dispatchers.IO) {
        val raw = request(context, "/rest/v1/community_tracks?select=*&star_count=gte.10&plays_count=gte.25&order=star_count.desc,plays_count.desc&limit=10")
        val array = JSONArray(raw)
        buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                add(CommunityTrack(item.optString("id"), item.optString("title"), item.optString("artist"), item.optString("storage_path"), item.optInt("duration_seconds"), item.optInt("star_count"), item.optString("uploader_id"), item.optString("created_at"), item.optBoolean("profile_visible", true), item.optInt("plays_count")))
            }
        }
    }

    suspend fun loadFeed(context: Context): List<CommunityTrack> = withContext(Dispatchers.IO) {
        val raw = request(context, "/rest/v1/community_tracks?select=*&order=created_at.desc&limit=100")
        val array = JSONArray(raw)
        buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                add(CommunityTrack(
                    id = item.optString("id"),
                    title = item.optString("title"),
                    artist = item.optString("artist"),
                    storagePath = item.optString("storage_path"),
                    durationSeconds = item.optInt("duration_seconds"),
                    starCount = item.optInt("star_count"),
                    uploaderId = item.optString("uploader_id"),
                    createdAt = item.optString("created_at"),
                    profileVisible = item.optBoolean("profile_visible", true),
                    playsCount = item.optInt("plays_count"),
                    rightsConfirmed = item.optBoolean("rights_confirmed", false)
                ))
            }
        }
    }

    suspend fun upload(
        context: Context,
        uri: Uri,
        title: String,
        artist: String,
        durationSeconds: Int,
        fileSize: Long,
        mimeType: String,
        rightsConfirmed: Boolean,
        onProgress: (Long) -> Unit = {}
    ): CommunityTrack = withContext(Dispatchers.IO) {
        val userId = currentUserId(context) ?: error("Sign in before uploading.")
        require(rightsConfirmed) { "Confirm that you own this music or have permission to share it." }
        require(durationSeconds in 1..600) { "Uploads must be 10 minutes or shorter." }
        require(fileSize in 1..(45L * 1024L * 1024L)) { "File must be smaller than 45 MB." }
        val extension = when (mimeType.lowercase()) {
            "audio/mpeg", "audio/mp3" -> "mp3"
            "audio/mp4", "audio/x-m4a" -> "m4a"
            "audio/aac" -> "aac"
            "audio/wav", "audio/x-wav" -> "wav"
            "audio/ogg" -> "ogg"
            "audio/flac", "audio/x-flac" -> "flac"
            "audio/webm" -> "webm"
            else -> "bin"
        }
        val safeName = UUID.randomUUID().toString() + ".$extension"
        val path = "$userId/$safeName"
        val encodedPath = path.split("/").joinToString("/") { URLEncoder.encode(it, "UTF-8") }
        val connection = (URL("$baseUrl/storage/v1/object/community-audio/$encodedPath").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20000
            readTimeout = 60000
            doOutput = true
            setFixedLengthStreamingMode(fileSize)
            setRequestProperty("apikey", apiKey)
            setRequestProperty("Authorization", supabaseBearer(token(context), apiKey))
            setRequestProperty("Content-Type", mimeType.ifBlank { "application/octet-stream" })
            setRequestProperty("x-upsert", "false")
        }
        try {
            val input = context.contentResolver.openInputStream(uri) ?: error("Could not read selected audio.")
            input.use { source ->
                connection.outputStream.use { target ->
                    val buffer = ByteArray(64 * 1024)
                    var uploaded = 0L
                    while (true) {
                        val count = source.read(buffer)
                        if (count < 0) break
                        target.write(buffer, 0, count)
                        uploaded += count
                        onProgress(uploaded)
                    }
                    target.flush()
                }
            }
            val status = connection.responseCode
            if (status !in 200..299) {
                val message = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                throw IllegalStateException("Audio upload failed ($status): ${message.take(180)}")
            }
        } finally {
            connection.disconnect()
        }
        val payload = JSONObject()
            .put("uploader_id", userId)
            .put("title", title.trim().take(100))
            .put("artist", artist.trim().take(100))
            .put("storage_path", path)
            .put("duration_seconds", durationSeconds)
            .put("rights_confirmed", true)
        try {
            val createdRows = JSONArray(request(
                context,
                "/rest/v1/community_tracks?select=*",
                "POST",
                payload.toString().toByteArray(),
                extraHeaders = mapOf("Prefer" to "return=representation"),
                authenticated = true
            ))
            val row = createdRows.optJSONObject(0)
                ?: error("Upload completed but the public track record could not be loaded.")
            CommunityTrack(row.optString("id"), row.optString("title"), row.optString("artist"), row.optString("storage_path"), row.optInt("duration_seconds"), row.optInt("star_count"), row.optString("uploader_id"), row.optString("created_at"), rightsConfirmed = row.optBoolean("rights_confirmed", false))
        } catch (failure: Exception) {
            runCatching {
                val cleanup = JSONObject().put("prefixes", JSONArray().put(path)).toString().toByteArray()
                request(context, "/storage/v1/object/community-audio", "DELETE", cleanup, authenticated = true)
            }
            throw failure
        }
    }


    suspend fun setOwnProfileVisibility(context: Context, trackId: String, visible: Boolean) = withContext(Dispatchers.IO) {
        val userId = currentUserId(context) ?: error("Sign in first.")
        val id = URLEncoder.encode(trackId, "UTF-8")
        val owner = URLEncoder.encode(userId, "UTF-8")
        request(context, "/rest/v1/community_tracks?id=eq.$id&uploader_id=eq.$owner", "PATCH", JSONObject().put("profile_visible", visible).toString().toByteArray(), authenticated = true, extraHeaders = mapOf("Prefer" to "return=minimal"))
    }

    suspend fun deleteOwnTrack(context: Context, track: CommunityTrack) = withContext(Dispatchers.IO) {
        val userId = currentUserId(context) ?: error("Sign in to delete your upload.")
        require(track.uploaderId == userId) { "You can only delete your own uploads." }
        val cleanup = JSONObject().put("prefixes", JSONArray().put(track.storagePath)).toString().toByteArray()
        request(context, "/storage/v1/object/community-audio", "DELETE", cleanup, authenticated = true)
        val id = URLEncoder.encode(track.id, "UTF-8")
        val owner = URLEncoder.encode(userId, "UTF-8")
        request(context, "/rest/v1/community_tracks?id=eq.$id&uploader_id=eq.$owner", "DELETE", authenticated = true)
    }

    suspend fun reportTrack(context: Context, trackId: String, reason: String) = withContext(Dispatchers.IO) {
        val userId = currentUserId(context) ?: error("Sign in to report an upload.")
        require(reason.trim().length in 5..300) { "Please provide a report reason (5–300 characters)." }
        val payload = JSONObject()
            .put("track_id", trackId)
            .put("reporter_id", userId)
            .put("reason", reason.trim().take(300))
            .toString().toByteArray()
        request(
            context,
            "/rest/v1/community_track_reports",
            "POST",
            payload,
            authenticated = true,
            extraHeaders = mapOf("Prefer" to "resolution=ignore-duplicates,return=minimal")
        )
    }

    suspend fun loadStarredIds(context: Context): Set<String> = withContext(Dispatchers.IO) {
        val userId = currentUserId(context) ?: return@withContext emptySet()
        val raw = request(context, "/rest/v1/community_track_stars?select=track_id&user_id=eq.${URLEncoder.encode(userId, "UTF-8")}", authenticated = true)
        val array = JSONArray(raw)
        buildSet { for (i in 0 until array.length()) array.optJSONObject(i)?.optString("track_id")?.takeIf { it.isNotBlank() }?.let(::add) }
    }

    suspend fun setStar(context: Context, trackId: String, starred: Boolean) = withContext(Dispatchers.IO) {
        val userId = currentUserId(context) ?: error("Sign in to rate uploads.")
        if (starred) {
            val payload = JSONObject().put("track_id", trackId).put("user_id", userId).toString().toByteArray()
            request(context, "/rest/v1/community_track_stars", "POST", payload, extraHeaders = mapOf("Prefer" to "resolution=ignore-duplicates,return=minimal"), authenticated = true)
        } else {
            request(context, "/rest/v1/community_track_stars?track_id=eq.${URLEncoder.encode(trackId, "UTF-8")}&user_id=eq.${URLEncoder.encode(userId, "UTF-8")}", "DELETE", authenticated = true)
        }
    }

    fun fileSize(context: Context, uri: Uri): Long {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) return cursor.getLong(0).coerceAtLeast(0L)
        }
        return -1L
    }
}

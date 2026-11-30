package com.hexarhythm

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI

/**
 * A declarative provider package. Packages describe API endpoints and requested
 * capabilities; they never contain executable code or dynamically loaded classes.
 */
data class ThirdPartyExtensionPackage(
    val id: String,
    val name: String,
    val version: String,
    val description: String,
    val publisher: String,
    val baseUrl: String,
    val searchPath: String?,
    val searchQueryParameter: String?,
    val capabilities: Set<ExtensionCapability>,
    val permissions: Set<ExtensionPermission>,
    /** Optional relative endpoint returning trending tracks. Requires the TRENDING capability. */
    val trendingPath: String? = null,
    /** Optional relative endpoint; called with `title` and `artist` query parameters. Requires LYRICS. */
    val lyricsPath: String? = null,
    /** Dotted path to the results array in the response (empty means the root is the array). */
    val resultsPath: String = "",
    val fields: ProviderFieldMap = ProviderFieldMap(),
    /** Provider API version this package was written for. */
    val apiVersion: Int = 1,
    val adFree: Boolean = false,
    val accountRequired: Boolean = true,
    val staticTracks: List<ProviderStaticTrack> = emptyList(),
    val searchLimit: Int = 40,
    val searchLimitParameter: String? = null
) {
    private fun badRelativePath(path: String): Boolean {
        if (path.isBlank() || path.length > 160 || path.startsWith("/") || path.contains("://") ||
            path.contains('?') || path.contains('#') || path.contains(92.toChar())
        ) return true
        return path.split('/').any { it.isBlank() || it == "." || it == ".." } ||
            !path.matches(Regex("[A-Za-z0-9._~/-]+"))
    }

    private fun validFieldName(value: String): Boolean =
        value.length in 1..64 && value.matches(Regex("[A-Za-z0-9_-]+"))

    fun validate(): String? {
        if (!id.matches(Regex("[a-z0-9][a-z0-9_.-]{2,63}"))) return "Invalid extension ID."
        if (name.isBlank() || name.length > 80) return "Extension name must be 1–80 characters."
        if (!version.matches(Regex("[0-9]+\\.[0-9]+\\.[0-9]+"))) return "Version must use MAJOR.MINOR.PATCH."
        if (description.length > 500 || publisher.isBlank() || publisher.length > 100) {
            return "Invalid description or publisher."
        }

        val uri = runCatching { URI(baseUrl) }.getOrNull()
            ?: return "The provider URL is invalid."
        val host = uri.host?.lowercase() ?: return "The provider URL must include a host."
        if (uri.scheme != "https" || uri.userInfo != null || uri.query != null || uri.fragment != null) {
            return "Provider endpoints must use HTTPS without credentials, query strings, or fragments."
        }
        if (!NetworkSecurity.hostIsAcceptable(host)) {
            return "Private and local network hosts are not allowed."
        }

        if (searchPath != null) {
            if (badRelativePath(searchPath) || searchQueryParameter.isNullOrBlank() ||
                !searchQueryParameter.matches(Regex("[A-Za-z0-9_.-]{1,64}"))) {
                return "Search must use a safe relative endpoint and a valid query parameter."
            }
        } else if (searchQueryParameter != null) {
            return "A search query parameter requires a search endpoint."
        }

        if (trendingPath != null && badRelativePath(trendingPath)) return "Trending must use a safe relative endpoint."
        if (lyricsPath != null && badRelativePath(lyricsPath)) return "Lyrics must use a safe relative endpoint."
        if (resultsPath.length > 64 || !resultsPath.matches(Regex("[A-Za-z0-9_.]*"))) return "Invalid results path."
        val fieldNames = listOf(fields.id, fields.title, fields.artist, fields.artwork, fields.stream,
            fields.duration, fields.genre, fields.lyrics, fields.album, fields.isrc)
        if (fieldNames.any { !validFieldName(it) }) return "Provider response field names must be simple JSON keys."
        if (apiVersion < 1) return "Invalid provider API version."
        if (apiVersion > ProviderRuntime.API_VERSION) return "This provider needs a newer version of Hexarhythm."
        if (searchLimit !in 1..100) return "Search result limit must be between 1 and 100."
        if (searchLimitParameter != null && (searchPath == null || !searchLimitParameter.matches(Regex("[A-Za-z0-9_.-]{1,64}")))) return "Invalid search limit parameter."
        if (staticTracks.size > 40) return "A provider can declare at most 40 static streams."
        if (staticTracks.isNotEmpty() && ExtensionCapability.AUDIO_STREAM !in capabilities) return "Static streams require the audio-stream capability."
        if (staticTracks.any { track ->
                !track.id.matches(Regex("[A-Za-z0-9_-]{1,64}")) || track.title.isBlank() || track.title.length > 200 ||
                    track.artist.isBlank() || track.artist.length > 200 || track.genre.length > 80 ||
                    !isPublicHttpsUrl(track.streamUrl) ||
                    (track.artworkUrl != null && !isPublicHttpsUrl(track.artworkUrl))
            }) return "Static streams must have valid labels and public HTTPS URLs."

        val allowedCapabilities = setOf(
            ExtensionCapability.CATALOG_SEARCH,
            ExtensionCapability.TRENDING,
            ExtensionCapability.LYRICS,
            ExtensionCapability.AUDIO_STREAM,
            ExtensionCapability.PRIVACY_FILTERING
        )
        if (!allowedCapabilities.containsAll(capabilities)) return "This package requests an unsupported capability."
        if (ExtensionPermission.ACCOUNT_ACCESS in permissions ||
            ExtensionPermission.PLAYBACK_CONTROL in permissions) {
            return "Third-party packages cannot request account or playback-control access."
        }
        if (permissions.isEmpty() || ExtensionPermission.NETWORK !in permissions) {
            return "Provider packages must request network permission."
        }
        return null
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("version", version)
        put("description", description)
        put("publisher", publisher)
        put("baseUrl", baseUrl)
        put("searchPath", searchPath)
        put("searchQueryParameter", searchQueryParameter)
        put("trendingPath", trendingPath)
        put("lyricsPath", lyricsPath)
        put("resultsPath", resultsPath)
        put("apiVersion", apiVersion)
        put("adFree", adFree)
        put("accountRequired", accountRequired)
        put("searchLimit", searchLimit)
        put("searchLimitParameter", searchLimitParameter)
        put("staticTracks", JSONArray().apply { staticTracks.forEach { track -> put(JSONObject().apply {
            put("id", track.id); put("title", track.title); put("artist", track.artist)
            put("genre", track.genre); put("streamUrl", track.streamUrl); put("artworkUrl", track.artworkUrl)
        }) } })
        put("fields", JSONObject().apply {
            put("id", fields.id); put("title", fields.title); put("artist", fields.artist)
            put("artwork", fields.artwork); put("stream", fields.stream); put("duration", fields.duration)
            put("genre", fields.genre); put("lyrics", fields.lyrics); put("album", fields.album); put("isrc", fields.isrc)
        })
        put("capabilities", JSONArray().apply { capabilities.forEach { put(it.name) } })
        put("permissions", JSONArray().apply { permissions.forEach { put(it.name) } })
    }

    companion object {
        fun parse(raw: String): ThirdPartyExtensionPackage {
            require(raw.length <= 32_000) { "Extension manifest is too large." }
            val json = JSONObject(raw)
            fun enumSet(key: String, values: Array<out Enum<*>>): Set<String> {
                val array = json.optJSONArray(key) ?: JSONArray()
                val allowed = values.map { it.name }.toSet()
                return (0 until array.length()).map { array.optString(it) }.onEach {
                    require(it in allowed) { "Unknown $key entry: $it" }
                }.toSet()
            }
            val capabilities = enumSet("capabilities", ExtensionCapability.values())
                .map { ExtensionCapability.valueOf(it) }.toSet()
            val permissions = enumSet("permissions", ExtensionPermission.values())
                .map { ExtensionPermission.valueOf(it) }.toSet()
            return ThirdPartyExtensionPackage(
                id = json.getString("id"),
                name = json.getString("name"),
                version = json.getString("version"),
                description = json.optString("description"),
                publisher = json.getString("publisher"),
                baseUrl = json.getString("baseUrl"),
                searchPath = json.optString("searchPath").takeIf { it.isNotBlank() && it != "null" },
                searchQueryParameter = json.optString("searchQueryParameter").takeIf { it.isNotBlank() && it != "null" },
                capabilities = capabilities,
                permissions = permissions,
                trendingPath = json.optString("trendingPath").takeIf { it.isNotBlank() && it != "null" },
                lyricsPath = json.optString("lyricsPath").takeIf { it.isNotBlank() && it != "null" },
                resultsPath = json.optString("resultsPath").takeIf { it != "null" } ?: "",
                apiVersion = if (json.has("apiVersion")) json.optInt("apiVersion", 1) else 1,
                adFree = json.optBoolean("adFree", false),
                accountRequired = json.optBoolean("accountRequired", true),
                searchLimit = json.optInt("searchLimit", 40).coerceIn(1, 100),
                searchLimitParameter = json.optString("searchLimitParameter").takeIf { it.isNotBlank() && it != "null" },
                staticTracks = json.optJSONArray("staticTracks")?.let { array -> (0 until array.length()).mapNotNull { index ->
                    array.optJSONObject(index)?.let { item -> ProviderStaticTrack(
                        id = item.optString("id"), title = item.optString("title"), artist = item.optString("artist"),
                        genre = item.optString("genre"), streamUrl = item.optString("streamUrl"),
                        artworkUrl = item.optString("artworkUrl").takeIf { it.isNotBlank() && it != "null" }
                    ) }
                } } ?: emptyList(),
                fields = json.optJSONObject("fields")?.let { f ->
                    fun name(key: String, default: String) = f.optString(key).takeIf { it.isNotBlank() && it != "null" } ?: default
                    ProviderFieldMap(
                        id = name("id", "id"), title = name("title", "title"), artist = name("artist", "artist"),
                        artwork = name("artwork", "artwork"), stream = name("stream", "stream"),
                        duration = name("duration", "duration"), genre = name("genre", "genre"), lyrics = name("lyrics", "lyrics"), album = name("album", "album"), isrc = name("isrc", "isrc")
                    )
                } ?: ProviderFieldMap()
            )
        }
    }
}

data class ProviderStaticTrack(
    val id: String,
    val title: String,
    val artist: String,
    val genre: String,
    val streamUrl: String,
    val artworkUrl: String? = null
)

/** Names of the JSON keys a provider uses for each track field. */
data class ProviderFieldMap(
    val id: String = "id",
    val title: String = "title",
    val artist: String = "artist",
    val artwork: String = "artwork",
    val stream: String = "stream",
    val duration: String = "duration",
    val genre: String = "genre",
    val lyrics: String = "lyrics",
    val album: String = "album",
    val isrc: String = "isrc"
)

data class InstalledExtensionPackage(
    val manifest: ThirdPartyExtensionPackage,
    val grantedPermissions: Set<ExtensionPermission>,
    val enabled: Boolean
)

object ThirdPartyExtensionStore {
    private const val PREFS = "hexarhythm_third_party_extensions"
    private const val PACKAGES_KEY = "installed_packages"

    fun installed(context: Context): List<InstalledExtensionPackage> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(PACKAGES_KEY, null) ?: return emptyList()
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            runCatching {
                val item = array.getJSONObject(index)
                val manifest = ThirdPartyExtensionPackage.parse(item.getJSONObject("manifest").toString())
                val grantedArray = item.optJSONArray("grantedPermissions") ?: JSONArray()
                val grants = (0 until grantedArray.length()).mapNotNull { position ->
                    runCatching { ExtensionPermission.valueOf(grantedArray.getString(position)) }.getOrNull()
                }.toSet()
                InstalledExtensionPackage(
                    manifest = manifest,
                    grantedPermissions = grants,
                    enabled = item.optBoolean("enabled", false)
                ).takeIf { manifest.validate() == null && grants.containsAll(manifest.permissions) }
            }.getOrNull()
        }
    }

    fun install(
        context: Context,
        rawManifest: String,
        grantedPermissions: Set<ExtensionPermission>
    ): InstalledExtensionPackage {
        val manifest = ThirdPartyExtensionPackage.parse(rawManifest)
        require(manifest.validate() == null) { manifest.validate() ?: "Invalid extension." }
        require(grantedPermissions.containsAll(manifest.permissions)) {
            "Review and grant every requested permission before installing."
        }
        require(manifest.id !in ExtensionManager.all().map { it.id }) {
            "A built-in extension already uses this ID."
        }
        val current = installed(context).filterNot { it.manifest.id == manifest.id }
        val installed = InstalledExtensionPackage(manifest, grantedPermissions, enabled = true)
        save(context, current + installed)
        return installed
    }

    fun setEnabled(context: Context, id: String, enabled: Boolean) {
        val packages = installed(context)
        require(packages.any { it.manifest.id == id }) { "Unknown installed extension." }
        save(context, packages.map {
            if (it.manifest.id == id) it.copy(enabled = enabled) else it
        })
    }

    fun uninstall(context: Context, id: String) {
        save(context, installed(context).filterNot { it.manifest.id == id })
    }

    private fun save(context: Context, packages: List<InstalledExtensionPackage>) {
        val array = JSONArray().apply {
            packages.forEach { item ->
                put(JSONObject().apply {
                    put("manifest", item.manifest.toJson())
                    put("grantedPermissions", JSONArray().apply {
                        item.grantedPermissions.forEach { put(it.name) }
                    })
                    put("enabled", item.enabled)
                })
            }
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(PACKAGES_KEY, array.toString()).apply()
    }
}

package com.hexarhythm

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder

/** Result of querying every enabled provider: tracks in priority order plus per-provider failures. */
data class ProviderResult(
    val tracks: List<Track>,
    val failures: Map<String, String> = emptyMap()
)

/**
 * Executes installed third-party providers. Providers are declarative: they describe HTTPS JSON
 * endpoints and field names, and this runtime performs the requests itself. No downloaded code is
 * ever run, every request is timed out and size-limited, and a provider can only use a capability
 * that it declared and that the user approved.
 */
object ProviderRuntime {
    const val API_VERSION = 1
    const val TIMEOUT_MS = 6_000L
    internal const val MAX_BYTES = 1_000_000
    private const val MAX_RESULTS = 40

    interface Fetcher {
        suspend fun get(url: String): String
    }

    @Volatile private var active: List<InstalledExtensionPackage> = emptyList()
    @Volatile internal var fetcher: Fetcher = NetworkFetcher
    @Volatile internal var timeoutMs: Long = TIMEOUT_MS

    /** Installed packages in priority order (earlier = higher priority). Disabled ones are ignored. */
    fun refresh(installed: List<InstalledExtensionPackage>) {
        active = installed.filter { it.enabled }
    }

    internal fun reset() {
        active = emptyList()
        fetcher = NetworkFetcher
        timeoutMs = TIMEOUT_MS
    }

    fun canUse(provider: InstalledExtensionPackage, capability: ExtensionCapability): Boolean =
        provider.enabled &&
            capability in provider.manifest.capabilities &&
            ExtensionPermission.NETWORK in provider.grantedPermissions &&
            provider.grantedPermissions.containsAll(provider.manifest.permissions) &&
            provider.manifest.validate() == null

    suspend fun search(query: String): ProviderResult {
        val text = query.trim().take(120)
        if (text.isEmpty()) return ProviderResult(emptyList())
        return gather(ExtensionCapability.CATALOG_SEARCH) { p ->
            val path = p.searchPath
            val param = p.searchQueryParameter
            if (path == null || param == null) null else endpoint(p, path, listOf(param to text))
        }
    }

    suspend fun trending(): ProviderResult =
        gather(ExtensionCapability.TRENDING) { p -> p.trendingPath?.let { endpoint(p, it, emptyList()) } }

    /** Asks providers in priority order for lyrics; the first non-empty answer wins. */
    suspend fun lyrics(title: String, artist: String): String? {
        for (provider in active.filter { canUse(it, ExtensionCapability.LYRICS) }) {
            val path = provider.manifest.lyricsPath ?: continue
            val text = try {
                val url = endpoint(provider.manifest, path, listOf("title" to title.take(120), "artist" to artist.take(120)))
                parseLyrics(withTimeout(timeoutMs) { fetcher.get(url) }, provider.manifest)
            } catch (e: TimeoutCancellationException) {
                null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            if (text != null) return text
        }
        return null
    }

    /** The provider that owns [track] and may stream it, or null if disabled, missing or not permitted. */
    fun ownerOf(track: Track): InstalledExtensionPackage? {
        if (!track.id.startsWith("ext:")) return null
        val packageId = track.id.removePrefix("ext:").substringBefore(':')
        return active.firstOrNull { it.manifest.id == packageId && canUse(it, ExtensionCapability.AUDIO_STREAM) }
    }

    fun resolveAudioUrl(track: Track): String? =
        if (ownerOf(track) != null && isPublicHttpsUrl(track.streamUrl)) track.streamUrl else null

    // ---------- internals (internal for tests)

    private suspend fun gather(
        capability: ExtensionCapability,
        urlFor: (ThirdPartyExtensionPackage) -> String?
    ): ProviderResult = coroutineScope {
        val providers = active.filter { canUse(it, capability) }
        val outcomes = providers.map { provider ->
            async { query(provider, urlFor) }
        }.map { it.await() }

        val seen = HashSet<String>()
        val merged = ArrayList<Track>()
        outcomes.forEach { outcome ->
            outcome.tracks.forEach { track ->
                if (seen.add(track.title.lowercase() + "|" + track.artist.lowercase())) merged += track
            }
        }
        ProviderResult(
            tracks = merged,
            failures = outcomes.filter { it.error != null }.associate { it.name to (it.error ?: "") }
        )
    }

    private class Outcome(val name: String, val tracks: List<Track>, val error: String?)

    private suspend fun query(
        provider: InstalledExtensionPackage,
        urlFor: (ThirdPartyExtensionPackage) -> String?
    ): Outcome {
        val manifest = provider.manifest
        return try {
            val url = urlFor(manifest) ?: return Outcome(manifest.name, emptyList(), null)
            val raw = withTimeout(timeoutMs) { fetcher.get(url) }
            val allowStream = canUse(provider, ExtensionCapability.AUDIO_STREAM)
            Outcome(manifest.name, parseTracks(raw, manifest, allowStream), null)
        } catch (e: TimeoutCancellationException) {
            Outcome(manifest.name, emptyList(), "Timed out")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Outcome(manifest.name, emptyList(), e.message ?: e.javaClass.simpleName)
        }
    }

    internal fun endpoint(pkg: ThirdPartyExtensionPackage, path: String, params: List<Pair<String, String>>): String {
        val base = pkg.baseUrl.trimEnd('/')
        val query = params.joinToString("&") { (key, value) ->
            URLEncoder.encode(key, "UTF-8") + "=" + URLEncoder.encode(value, "UTF-8")
        }
        val url = if (query.isEmpty()) "$base/$path" else "$base/$path?$query"
        require(URI(url).host == URI(base).host) { "Provider endpoint left its declared host." }
        return url
    }

    internal fun parseTracks(raw: String, pkg: ThirdPartyExtensionPackage, allowStream: Boolean): List<Track> {
        val array = locateArray(raw, pkg.resultsPath) ?: return emptyList()
        val fields = pkg.fields
        val tracks = ArrayList<Track>()
        val ids = HashSet<String>()
        for (index in 0 until minOf(array.length(), MAX_RESULTS * 2)) {
            val item = array.optJSONObject(index) ?: continue
            val id = text(item, fields.id)
            val title = text(item, fields.title)
            val artist = text(item, fields.artist)
            if (id.isEmpty() || id.length > 128 || title.isEmpty() || artist.isEmpty()) continue
            if (!ids.add(id)) continue
            val stream = text(item, fields.stream).takeIf { allowStream && isPublicHttpsUrl(it) } ?: ""
            val artwork = text(item, fields.artwork).takeIf { isPublicHttpsUrl(it) }
            tracks += Track(
                id = "ext:${pkg.id}:$id",
                title = title.take(200),
                artist = artist.take(200),
                genre = text(item, fields.genre).take(60).ifBlank { pkg.name },
                artworkUrl = artwork,
                durationSeconds = item.optInt(fields.duration, 0).coerceIn(0, 86_400),
                streamUrl = stream,
                source = pkg.name
            )
            if (tracks.size >= MAX_RESULTS) break
        }
        return tracks
    }

    internal fun parseLyrics(raw: String, pkg: ThirdPartyExtensionPackage): String? {
        if (raw.length > MAX_BYTES) return null
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        return text(json, pkg.fields.lyrics).takeIf { it.isNotBlank() }?.take(60_000)
    }

    private fun text(item: JSONObject, key: String): String =
        if (!item.has(key) || item.isNull(key)) "" else item.optString(key).trim()

    private fun locateArray(raw: String, path: String): JSONArray? {
        if (raw.length > MAX_BYTES) return null
        var node: Any = runCatching {
            if (raw.trimStart().startsWith("[")) JSONArray(raw) else JSONObject(raw)
        }.getOrNull() ?: return null
        if (path.isNotBlank()) {
            for (key in path.split('.')) {
                node = (node as? JSONObject)?.opt(key) ?: return null
            }
        }
        return node as? JSONArray
    }
}

/** Stream and artwork URLs from providers must be HTTPS to a public host. */
internal fun isPublicHttpsUrl(value: String): Boolean {
    if (value.isBlank() || value.length > 2048) return false
    val uri = runCatching { URI(value) }.getOrNull() ?: return false
    val host = uri.host?.lowercase() ?: return false
    if (uri.scheme != "https" || uri.userInfo != null) return false
    return !(host == "localhost" || host.endsWith(".localhost") || host.endsWith(".local") ||
        host.startsWith("127.") || host == "0.0.0.0" || host.startsWith("10.") ||
        host.startsWith("192.168.") || host.startsWith("169.254.") ||
        host.matches(Regex("172\\.(1[6-9]|2[0-9]|3[01])\\..*")))
}

private object NetworkFetcher : ProviderRuntime.Fetcher {
    override suspend fun get(url: String): String = withContext(Dispatchers.IO) {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 5_000
            connection.readTimeout = 5_000
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("User-Agent", "Hexarhythm")
            val code = connection.responseCode
            if (code != 200) throw IOException("Provider responded with HTTP $code")
            connection.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val chunk = ByteArray(8192)
                while (true) {
                    val read = input.read(chunk)
                    if (read < 0) break
                    out.write(chunk, 0, read)
                    if (out.size() > ProviderRuntime.MAX_BYTES) throw IOException("Provider response is too large")
                }
                out.toString("UTF-8")
            }
        } finally {
            connection.disconnect()
        }
    }
}

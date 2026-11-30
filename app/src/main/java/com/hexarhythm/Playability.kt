package com.hexarhythm

import kotlinx.coroutines.withTimeout
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * What a source can honestly deliver. Only [VERIFIED_AD_FREE_FULL_TRACK] may appear as playable
 * in the main catalogue; every other class is metadata the user can see but cannot play.
 */
enum class SourceClass(val eligible: Boolean, val label: String) {
    VERIFIED_AD_FREE_FULL_TRACK(true, "Ad-free full track"),
    FULL_TRACK_ACCOUNT_REQUIRED(false, "Needs an account"),
    FULL_TRACK_ADS_POSSIBLE(false, "Ads may play"),
    PREVIEW_ONLY(false, "Preview only"),
    METADATA_ONLY(false, "Catalogue listing only"),
    EXTERNAL_HANDOFF_ONLY(false, "Only plays in another app"),
    UNSUPPORTED(false, "No supported in-app source")
}

/**
 * Static classification of a track's source. It never says a URL actually works: that is
 * [SourceVerifier]'s job. Ad-free status comes from the provider's own free, ad-free delivery
 * (built-in providers) or from a curated manifest declaration (extensions); metadata matching
 * never grants playback rights.
 */
object PlaybackPolicy {
    fun classify(
        track: Track,
        extensionOf: (Track) -> ThirdPartyExtensionPackage? = { ProviderRuntime.ownerOf(it)?.manifest }
    ): SourceClass {
        if (track.isPreview) return SourceClass.PREVIEW_ONLY
        val key = track.providerKey
        val stream = track.streamUrl
        val https = isPublicHttpsUrl(stream)
        return when {
            key == "local_files" ->
                if (stream.startsWith("file:", ignoreCase = true)) SourceClass.VERIFIED_AD_FREE_FULL_TRACK else SourceClass.UNSUPPORTED
            key.startsWith("extension:") -> {
                val manifest = extensionOf(track) ?: return SourceClass.UNSUPPORTED
                val trustedAdFree = ExtensionDirectory.featured.any { listing ->
                    listing.manifest == manifest && manifest.adFree && !manifest.accountRequired
                }
                when {
                    !https -> if (stream.isBlank()) SourceClass.METADATA_ONLY else SourceClass.UNSUPPORTED
                    manifest.accountRequired -> SourceClass.FULL_TRACK_ACCOUNT_REQUIRED
                    !trustedAdFree -> SourceClass.FULL_TRACK_ADS_POSSIBLE
                    else -> SourceClass.VERIFIED_AD_FREE_FULL_TRACK
                }
            }
            key == "community_uploads" || track.source.equals("Hexarhythm Community", ignoreCase = true) ->
                if (!track.rightsConfirmed) SourceClass.UNSUPPORTED
                else if (https) SourceClass.VERIFIED_AD_FREE_FULL_TRACK
                else if (stream.isBlank()) SourceClass.METADATA_ONLY else SourceClass.UNSUPPORTED
            key == "audius" || track.source.equals("Internet Archive", ignoreCase = true) || track.source.equals("Jamendo", ignoreCase = true) ->
                if (https) SourceClass.VERIFIED_AD_FREE_FULL_TRACK
                else if (stream.isBlank()) SourceClass.METADATA_ONLY else SourceClass.UNSUPPORTED
            stream.isBlank() ->
                if (!track.externalUrl.isNullOrBlank()) SourceClass.EXTERNAL_HANDOFF_ONLY else SourceClass.METADATA_ONLY
            else -> SourceClass.UNSUPPORTED
        }
    }

    fun isEligible(track: Track): Boolean = classify(track).eligible
}

data class ProbeResult(val status: Int, val contentType: String?, val totalBytes: Long?)
data class SourceVerdict(val ok: Boolean, val reason: String)

interface SourceProbe {
    suspend fun probe(url: String): ProbeResult
}

private object NetworkSourceProbe : SourceProbe {
    override suspend fun probe(url: String): ProbeResult {
        val request = okhttp3.Request.Builder().url(url)
            .header("Range", "bytes=0-1023")
            .header("Accept", "audio/*,*/*;q=0.5")
            .header("User-Agent", "Hexarhythm")
            .build()
        return SecureHttp.default.probe(request)
    }
}

/**
 * Confirms that a source really serves audio of the expected length before it is shown as
 * playable. A valid-looking URL is not enough: dead links, HTML error pages and short preview
 * clips are rejected. Results are cached briefly so repeated searches stay fast.
 */
object SourceVerifier {
    internal const val TIMEOUT_MS = 6_000L
    private const val OK_TTL_MS = 10 * 60_000L
    private const val FAIL_TTL_MS = 90_000L
    private const val MIN_AUDIO_BYTES = 64_000L
    /** Even very low-bitrate speech runs at roughly 4 KB/s, so a full track cannot be smaller. */
    private const val MIN_BYTES_PER_SECOND = 4_000L

    @Volatile internal var probe: SourceProbe = NetworkSourceProbe
    private data class Cached(val verdict: SourceVerdict, val at: Long)
    private val cache = ConcurrentHashMap<String, Cached>()

    internal fun reset() { probe = NetworkSourceProbe; cache.clear() }
    fun invalidate(url: String?) {
        if (!url.isNullOrBlank()) cache.keys.filter { it.startsWith("$url|") }.forEach(cache::remove)
    }

    suspend fun verify(track: Track): SourceVerdict {
        val url = track.streamUrl
        if (url.startsWith("file:", ignoreCase = true)) {
            // Existence is checked by AudioSourceRegistry; there is nothing remote to probe.
            return SourceVerdict(true, "On device")
        }
        if (!isPublicHttpsUrl(url)) return SourceVerdict(false, "Not a public HTTPS source")
        val now = System.currentTimeMillis()
        val cacheKey = url + "|" + track.durationSeconds
        cache[cacheKey]?.let { c ->
            val ttl = if (c.verdict.ok) OK_TTL_MS else FAIL_TTL_MS
            if (now - c.at < ttl) return c.verdict
        }
        val verdict = try {
            withTimeout(TIMEOUT_MS) { judge(track, probe.probe(url)) }
        } catch (e: kotlinx.coroutines.CancellationException) {
            if (e is kotlinx.coroutines.TimeoutCancellationException) SourceVerdict(false, "Timed out") else throw e
        } catch (e: Exception) {
            SourceVerdict(false, e.message?.take(80) ?: "Unreachable")
        }
        cache[cacheKey] = Cached(verdict, now)
        if (cache.size > 400) cache.keys.take(100).forEach { cache.remove(it) }
        return verdict
    }

    internal fun judge(track: Track, result: ProbeResult): SourceVerdict {
        if (result.status !in 200..299) return SourceVerdict(false, "HTTP ${result.status}")
        val type = result.contentType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT).orEmpty()
        val audioType = type.startsWith("audio/") || type == "application/ogg" || type == "video/ogg"
        val genericBinary = type == "application/octet-stream" || type == "binary/octet-stream"
        val extensionAudio = track.streamUrl.substringBefore('?').substringAfterLast('.', "").lowercase(Locale.ROOT) in
            setOf("mp3", "ogg", "oga", "flac", "wav", "aac", "m4a", "opus")
        if (!audioType && !(genericBinary && extensionAudio)) {
            return SourceVerdict(false, "Not audio (${type.ifBlank { "unknown type" }})")
        }
        val total = result.totalBytes
        if (total == null && track.durationSeconds >= 60) {
            return SourceVerdict(false, "Audio length could not be verified")
        }
        if (total != null) {
            if (total < MIN_AUDIO_BYTES) return SourceVerdict(false, "Audio is too short to be a full track")
            if (track.durationSeconds >= 60 && total < track.durationSeconds * MIN_BYTES_PER_SECOND) {
                return SourceVerdict(false, "Audio is far smaller than a full-length track")
            }
        }
        return SourceVerdict(true, "Verified audio response; duration remains provider-reported")
    }
}

/** A queue entry keeps the catalogue identity separate from the resolved, verified source. */
data class QueueEntry(val identityKey: String, val source: Track) {
    companion object {
        /** Returns null for anything that is not an eligible full-length source (previews, metadata). */
        fun of(track: Track, resolved: Track): QueueEntry? =
            if (PlaybackPolicy.isEligible(resolved)) QueueEntry(track.identityKey, resolved) else null
    }
}

/** The Authorization value for Supabase REST calls. Signed-out callers use the public anon key. */
internal fun supabaseBearer(userToken: String?, anonKey: String): String =
    "Bearer " + (userToken?.takeIf { it.isNotBlank() } ?: anonKey)

package com.hexarhythm

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.atomic.AtomicInteger

interface CatalogProvider {
    val id: String
    suspend fun search(query: String): List<Track>
    suspend fun trending(): List<Track> = emptyList()
}

private object AudiusCatalogProvider : CatalogProvider {
    override val id = "audius"
    override suspend fun search(query: String) = AudiusRepository.searchTracks(query)
    override suspend fun trending() = AudiusRepository.trendingTracks()
}
private object JamendoCatalogProvider : CatalogProvider {
    override val id = "jamendo"
    override suspend fun search(query: String) = JamendoRepository.searchTracks(query)
}
private object InternetArchiveCatalogProvider : CatalogProvider {
    override val id = "internet_archive"
    override suspend fun search(query: String) = InternetArchiveRepository.searchTracks(query)
}
private object AppleCatalogProvider : CatalogProvider {
    override val id = "apple"
    override suspend fun search(query: String) = AppleMusicRepository.searchSongs(query)
}

/** A catalogue song that Hexarhythm cannot play in full, in-app and ad-free, with the honest reason. */
data class UnavailableEntry(val track: Track, val reason: SourceClass, val detail: String)

data class CatalogPartition(val playable: List<Track>, val unavailable: List<UnavailableEntry>)

internal class NamedSearch(val label: String, val run: suspend (String) -> List<Track>)
internal data class Gathered(val tracks: List<Track>, val failures: Map<String, String>)

data class CatalogSearchResult(
    val audiusTracks: List<Track>,
    val appleTracks: List<Track>,
    val audiusError: Throwable? = null,
    val appleError: Throwable? = null,
    val providerTracks: List<Track> = emptyList(),
    val providerFailures: Map<String, String> = emptyMap(),
    /** Songs with a verified, eligible, full-length in-app source. Only these may show Play. */
    val playable: List<Track> = emptyList(),
    /** Everything else, kept separate so it is never mixed with playable music. */
    val unavailable: List<UnavailableEntry> = emptyList()
) {
    /** Every provider representation is retained; only the display list is grouped. */
    val allTracks: List<Track> get() = audiusTracks + providerTracks + appleTracks
    val entries: List<CatalogEntry> get() = CatalogEntry.group(allTracks)
    val displayTracks: List<Track> get() = entries.map { it.track }
    val failureSummary: String?
        get() = (listOf("Audius" to audiusError, "Apple Music" to appleError) +
            providerFailures.map { it.key to IllegalStateException(it.value) })
            .filter { it.second != null }
            .take(4)
            .joinToString(" · ") { (provider, error) ->
                "${provider}: ${error?.message?.take(100)?.ifBlank { "Unavailable" } ?: "Unavailable"}"
            }
            .takeIf { it.isNotBlank() }
}

/** One canonical catalogue result plus every known provider representation of that song. */
data class CatalogEntry(
    val track: Track,
    val sources: List<Track>
) {
    companion object {
        fun group(tracks: Iterable<Track>): List<CatalogEntry> {
            val groups = mutableListOf<MutableList<Track>>()
            tracks.forEach { candidate ->
                val candidateIsrc = normalizedIsrc(candidate)
                val matchingGroup = groups.firstOrNull { group ->
                    val conflicts = candidateIsrc != null && group.any { normalizedIsrc(it)?.let { code -> code != candidateIsrc } == true }
                    !conflicts && group.any { TrackMatcher.score(it, candidate) != null }
                }
                if (matchingGroup == null) groups += mutableListOf(candidate) else matchingGroup += candidate
            }
            return groups.map { variants ->
                val uniqueSources = variants.distinctBy { it.providerKey + "|" + it.id }
                CatalogEntry(
                    track = uniqueSources.maxWithOrNull(
                        compareBy<Track> { if (it.isPreview) 0 else 1 }
                            .thenBy { if (it.streamUrl.isNotBlank() || it.id.startsWith("ext:") || it.source.equals("On device", true)) 1 else 0 }
                            .thenBy { metadataCompleteness(it) }
                            .thenBy { if (it.artworkUrl.isNullOrBlank()) 0 else 1 }
                    ) ?: variants.first(),
                    sources = uniqueSources
                )
            }
        }

        private fun normalizedIsrc(track: Track): String? =
            track.isrc?.uppercase(java.util.Locale.ROOT)?.filter { it.isLetterOrDigit() }
                ?.takeIf { it.matches(Regex("[A-Z0-9]{12}")) }

        private fun metadataCompleteness(track: Track): Int =
            (if (track.isrc.isNullOrBlank()) 0 else 4) +
                (if (track.album.isBlank()) 0 else 2) +
                (if (track.durationSeconds > 0) 1 else 0) +
                (if (track.genre.isBlank()) 0 else 1)
    }
}

object CatalogRepository {
    private data class CacheEntry<T>(val value: T, val savedAt: Long)
    private const val SEARCH_CACHE_MS = 2 * 60 * 1000L
    private const val TRENDING_CACHE_MS = 5 * 60 * 1000L
    private val searchProviders = listOf(AudiusCatalogProvider, AppleCatalogProvider)
    private val searchCache = mutableMapOf<String, CacheEntry<CatalogSearchResult>>()
    private val sourceIndex = mutableMapOf<String, List<Track>>()
    private var trendingCache: CacheEntry<List<Track>>? = null

    suspend fun searchTracks(query: String): CatalogSearchResult {
        val normalized = query.trim()
        if (normalized.isEmpty()) return CatalogSearchResult(emptyList(), emptyList())
        val cacheKey = normalized.lowercase()
        val cached = synchronized(searchCache) {
            searchCache[cacheKey]?.takeIf { System.currentTimeMillis() - it.savedAt < SEARCH_CACHE_MS }?.value
        }
        if (cached != null) {
            indexSources(cached)
            return cached
        }
        val raw = coroutineScope {
            val audius = async { runCatching { if (ExtensionManager.isEnabled("audius")) searchProviders[0].search(normalized) else emptyList() } }
            val apple = async { runCatching { if (ExtensionManager.isEnabled("apple_music")) searchProviders[1].search(normalized) else emptyList() } }
            val extensions = async { runCatching { ProviderRuntime.search(normalized) } }
            val archive = async { runCatching { if (ExtensionManager.isEnabled("internet_archive")) InternetArchiveCatalogProvider.search(normalized) else emptyList() } }
            val jamendo = async { runCatching { if (ExtensionManager.isEnabled("jamendo")) JamendoCatalogProvider.search(normalized) else emptyList() } }
            val audiusResult = audius.await()
            val appleResult = apple.await()
            val extensionResult = extensions.await().getOrDefault(ProviderResult(emptyList()))
            val archiveResult = archive.await()
            val jamendoResult = jamendo.await()
            CatalogSearchResult(
                audiusTracks = audiusResult.getOrDefault(emptyList()),
                appleTracks = appleResult.getOrDefault(emptyList()),
                audiusError = audiusResult.exceptionOrNull(),
                appleError = appleResult.exceptionOrNull(),
                providerTracks = extensionResult.tracks + archiveResult.getOrDefault(emptyList()) + jamendoResult.getOrDefault(emptyList()),
                providerFailures = extensionResult.failures +
                    (archiveResult.exceptionOrNull()?.let { mapOf("Internet Archive" to (it.message ?: "Unavailable")) } ?: emptyMap()) +
                    (jamendoResult.exceptionOrNull()?.let { mapOf("Jamendo" to (it.message ?: "Unavailable")) } ?: emptyMap())
            )
        }
        val partition = partition(raw.allTracks, resolveElsewhere = { findPlayableMatch(it) })
        val result = raw.copy(playable = partition.playable, unavailable = partition.unavailable)
        if (result.allTracks.isNotEmpty()) {
            synchronized(searchCache) {
                searchCache[cacheKey] = CacheEntry(result, System.currentTimeMillis())
                if (searchCache.size > 40) searchCache.minByOrNull { it.value.savedAt }?.key?.let(searchCache::remove)
            }
        }
        indexSources(result)
        return result
    }

    private fun indexSources(result: CatalogSearchResult) {
        synchronized(sourceIndex) {
            result.entries.forEach { entry ->
                val keys = (entry.sources.map { it.identityKey } + entry.track.identityKey).distinct()
                keys.forEach { key ->
                    sourceIndex[key] = (sourceIndex[key].orEmpty() + entry.sources).distinctBy { it.providerKey + "|" + it.id }
                }
            }
            if (sourceIndex.size > 500) sourceIndex.keys.take(sourceIndex.size - 500).forEach(sourceIndex::remove)
        }
    }

    private suspend fun isUsable(track: Track): Boolean =
        PlaybackPolicy.isEligible(track) && AudioSourceRegistry.canPlay(track) && SourceVerifier.verify(track).ok

    private fun defaultSources(): List<NamedSearch> = listOf(
        NamedSearch("Audius") { q -> if (ExtensionManager.isEnabled("audius")) AudiusRepository.searchTracks(q) else emptyList() },
        NamedSearch("Extensions") { q -> ProviderRuntime.search(q).tracks },
        NamedSearch("Internet Archive") { q -> if (ExtensionManager.isEnabled("internet_archive")) InternetArchiveRepository.searchTracks(q) else emptyList() },
        NamedSearch("Jamendo") { q -> if (ExtensionManager.isEnabled("jamendo")) JamendoRepository.searchTracks(q) else emptyList() }
    )

    /** Queries every source concurrently; one failing or slow provider never blocks the others. */
    internal suspend fun gatherFrom(query: String, sources: List<NamedSearch>): Gathered = coroutineScope {
        val pending = sources.map { source -> source to async { runCatching { source.run(query) } } }
        val done = pending.map { (source, job) -> source to job.await() }
        Gathered(
            tracks = done.flatMap { it.second.getOrDefault(emptyList()) },
            failures = done.mapNotNull { (source, result) ->
                result.exceptionOrNull()?.let { source.label to (it.message ?: "Unavailable") }
            }.toMap()
        )
    }

    /**
     * Splits results into songs that have a verified, eligible, full-length source and songs that
     * do not. Metadata-only entries first get a chance to resolve through another provider.
     * Relevance never overrides playability: the two lists are kept apart.
     */
    internal suspend fun partition(
        tracks: List<Track>,
        classify: (Track) -> SourceClass = { PlaybackPolicy.classify(it) },
        canPlay: (Track) -> Boolean = { AudioSourceRegistry.canPlay(it) },
        verify: suspend (Track) -> Boolean = { SourceVerifier.verify(it).ok },
        resolveElsewhere: suspend (Track) -> Track? = { null },
        maxEntries: Int = 30,
        maxCrossProviderLookups: Int = 6
    ): CatalogPartition = coroutineScope {
        val gate = Semaphore(6)
        val lookups = AtomicInteger(0)
        val outcomes = CatalogEntry.group(tracks).take(maxEntries).map { entry ->
            async {
                gate.withPermit {
                    val eligible = entry.sources
                        .sortedWith(compareByDescending<Track> { TrackMatcher.sourcePreference(it) }.thenBy { it.providerKey }.thenBy { it.id })
                        .filter { classify(it).eligible && canPlay(it) }
                    val verified = eligible.firstOrNull { verify(it) }
                    // Eligibility alone is insufficient: an eligible URL may be expired or invalid.
                    // Search elsewhere whenever no candidate has passed verification.
                    val resolved = verified
                        ?: if (lookups.incrementAndGet() <= maxCrossProviderLookups) {
                            resolveElsewhere(entry.track)?.takeIf {
                                classify(it).eligible && canPlay(it) && verify(it)
                            }
                        } else null
                    if (resolved != null) {
                        Triple(entry, resolved.withMetadataFrom(entry.track), null)
                    } else {
                        val best = entry.sources.map(classify).minByOrNull { unavailableRank(it) } ?: SourceClass.UNSUPPORTED
                        val detail = if (eligible.isNotEmpty()) "Source could not be verified right now" else best.label
                        Triple(entry, null, UnavailableEntry(entry.track, if (eligible.isNotEmpty()) SourceClass.UNSUPPORTED else best, detail))
                    }
                }
            }
        }.awaitAll()
        CatalogPartition(
            playable = outcomes.mapNotNull { it.second }.distinctBy { it.identityKey },
            unavailable = outcomes.mapNotNull { it.third }
        )
    }

    private fun unavailableRank(value: SourceClass) = when (value) {
        SourceClass.FULL_TRACK_ACCOUNT_REQUIRED -> 0
        SourceClass.FULL_TRACK_ADS_POSSIBLE -> 1
        SourceClass.EXTERNAL_HANDOFF_ONLY -> 2
        SourceClass.PREVIEW_ONLY -> 3
        SourceClass.METADATA_ONLY -> 4
        else -> 5
    }

    private fun Track.withMetadataFrom(meta: Track) = copy(
        artworkUrl = artworkUrl ?: meta.artworkUrl,
        album = album.ifBlank { meta.album },
        genre = genre.ifBlank { meta.genre },
        isrc = isrc ?: meta.isrc
    )

    /**
     * Finds a source that is eligible (ad-free, full length, in-app) and verified to serve audio.
     * Previews, metadata-only entries and unreachable URLs are never returned.
     */
    suspend fun findPlayableMatch(target: Track, excludedSources: Set<String> = emptySet()): Track? {
        val excluded = excludedSources.map { it.trim().lowercase() }.toSet()
        if (target.providerKey !in excluded &&
            target.source.trim().lowercase() !in excluded &&
            isUsable(target)
        ) return target
        val indexedSources = synchronized(sourceIndex) { sourceIndex[target.identityKey].orEmpty() }
        TrackMatcher.rankAlternatives(target, indexedSources, excludedSources)
            .firstOrNull { isUsable(it.track) }?.let { return it.track }

        val query = listOf(target.title, target.artist).filter { it.isNotBlank() }.joinToString(" ")
        if (query.isBlank()) return null
        val candidates = gatherFrom(query, defaultSources()).tracks
        return TrackMatcher.rankAlternatives(target, candidates, excludedSources)
            .firstOrNull { isUsable(it.track) }?.track
    }

    /**
     * Recovers from a failed or expired stream. The failed URL's cached verdict is dropped, the
     * same provider is asked for a fresh source (expired links are re-issued), and only then are
     * other providers tried.
     */
    suspend fun reResolve(
        target: Track,
        failedSources: Set<String>,
        failedUrl: String?,
        refreshSameProvider: Boolean
    ): Track? {
        SourceVerifier.invalidate(failedUrl)
        if (refreshSameProvider) {
            val failedKeys = failedSources.map { it.trim().lowercase() }.toSet()
            val query = listOf(target.title, target.artist).filter { it.isNotBlank() }.joinToString(" ")
            if (query.isNotBlank()) {
                val fresh = gatherFrom(query, defaultSources()).tracks
                TrackMatcher.rank(target, fresh)
                    .firstOrNull { it.track.providerKey in failedKeys && isUsable(it.track) }
                    ?.let { return it.track }
            }
        }
        return findPlayableMatch(target, failedSources)
    }

    suspend fun trendingTracks(): List<Track> {
        synchronized(searchCache) {
            trendingCache?.takeIf { System.currentTimeMillis() - it.savedAt < TRENDING_CACHE_MS }?.let { return it.value }
        }
        val audius = runCatching { if (ExtensionManager.isEnabled("audius")) AudiusCatalogProvider.trending() else emptyList() }.getOrDefault(emptyList())
        val jamendo = runCatching { if (ExtensionManager.isEnabled("jamendo")) JamendoRepository.trendingTracks() else emptyList() }.getOrDefault(emptyList())
        val extensions = runCatching { ProviderRuntime.trending().tracks.take(10) }.getOrDefault(emptyList())
        val candidates = audius + jamendo + extensions
        // Home only advertises songs that can actually be played in full.
        val tracks = partition(candidates).playable
        if (tracks.isNotEmpty()) synchronized(searchCache) {
            trendingCache = CacheEntry(tracks.distinctBy { it.identityKey }, System.currentTimeMillis())
        }
        return tracks
    }
}

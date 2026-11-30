package com.hexarhythm

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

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
private object InternetArchiveCatalogProvider : CatalogProvider {
    override val id = "internet_archive"
    override suspend fun search(query: String) = InternetArchiveRepository.searchTracks(query)
}
private object AppleCatalogProvider : CatalogProvider {
    override val id = "apple"
    override suspend fun search(query: String) = AppleMusicRepository.searchSongs(query)
}

data class CatalogSearchResult(
    val audiusTracks: List<Track>,
    val appleTracks: List<Track>,
    val audiusError: Throwable? = null,
    val appleError: Throwable? = null,
    val providerTracks: List<Track> = emptyList(),
    val providerFailures: Map<String, String> = emptyMap()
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
        val result = coroutineScope {
            val audius = async { runCatching { if (ExtensionManager.isEnabled("audius")) searchProviders[0].search(normalized) else emptyList() } }
            val apple = async { runCatching { if (ExtensionManager.isEnabled("apple_music")) searchProviders[1].search(normalized) else emptyList() } }
            val extensions = async { runCatching { ProviderRuntime.search(normalized) } }
            val archive = async { runCatching { if (ExtensionManager.isEnabled("internet_archive")) InternetArchiveCatalogProvider.search(normalized) else emptyList() } }
            val audiusResult = audius.await()
            val appleResult = apple.await()
            val extensionResult = extensions.await().getOrDefault(ProviderResult(emptyList()))
            val archiveResult = archive.await()
            CatalogSearchResult(
                audiusTracks = audiusResult.getOrDefault(emptyList()),
                appleTracks = appleResult.getOrDefault(emptyList()),
                audiusError = audiusResult.exceptionOrNull(),
                appleError = appleResult.exceptionOrNull(),
                providerTracks = extensionResult.tracks + archiveResult.getOrDefault(emptyList()),
                providerFailures = extensionResult.failures +
                    (archiveResult.exceptionOrNull()?.let { mapOf("Internet Archive" to (it.message ?: "Unavailable")) } ?: emptyMap())
            )
        }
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

    /** Search enabled audio providers and accept only a high-confidence, currently playable match. */
    suspend fun findPlayableMatch(target: Track, excludedSources: Set<String> = emptySet()): Track? {
        val excluded = excludedSources.map { it.trim().lowercase() }.toSet()
        if (target.providerKey !in excluded &&
            target.source.trim().lowercase() !in excluded &&
            AudioSourceRegistry.canPlay(target)
        ) return target
        val indexedSources = synchronized(sourceIndex) { sourceIndex[target.identityKey].orEmpty() }
        val indexedMatch = TrackMatcher.rankAlternatives(target, indexedSources, excludedSources)
            .firstOrNull { AudioSourceRegistry.canPlay(it.track) }?.track
        if (indexedMatch != null) return indexedMatch

        val query = listOf(target.title, target.artist).filter { it.isNotBlank() }.joinToString(" ")
        if (query.isBlank()) return null
        val candidates = coroutineScope {
            val audius = async {
                runCatching { if (ExtensionManager.isEnabled("audius")) AudiusRepository.searchTracks(query) else emptyList() }
                    .getOrDefault(emptyList())
            }
            val extensions = async { runCatching { ProviderRuntime.search(query).tracks }.getOrDefault(emptyList()) }
            val archive = async { runCatching { if (ExtensionManager.isEnabled("internet_archive")) InternetArchiveRepository.searchTracks(query) else emptyList() }.getOrDefault(emptyList()) }
            audius.await() + extensions.await() + archive.await()
        }
        return TrackMatcher.rankAlternatives(target, candidates, excludedSources)
            .firstOrNull { AudioSourceRegistry.canPlay(it.track) }?.track
    }

    suspend fun trendingTracks(): List<Track> {
        synchronized(searchCache) {
            trendingCache?.takeIf { System.currentTimeMillis() - it.savedAt < TRENDING_CACHE_MS }?.let { return it.value }
        }
        val tracks = (if (ExtensionManager.isEnabled("audius")) AudiusCatalogProvider.trending() else emptyList()) +
            ProviderRuntime.trending().tracks.take(10)
        if (tracks.isNotEmpty()) synchronized(searchCache) {
            trendingCache = CacheEntry(tracks.distinctBy { it.identityKey }, System.currentTimeMillis())
        }
        return tracks
    }
}

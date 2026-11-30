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
    val allTracks: List<Track> get() = (audiusTracks + providerTracks + appleTracks).distinctBy { it.identityKey }
}

object CatalogRepository {
    private data class CacheEntry<T>(val value: T, val savedAt: Long)
    private const val SEARCH_CACHE_MS = 2 * 60 * 1000L
    private const val TRENDING_CACHE_MS = 5 * 60 * 1000L
    private val searchProviders = listOf(AudiusCatalogProvider, AppleCatalogProvider)
    private val searchCache = mutableMapOf<String, CacheEntry<CatalogSearchResult>>()
    private var trendingCache: CacheEntry<List<Track>>? = null

    suspend fun searchTracks(query: String): CatalogSearchResult {
        val normalized = query.trim()
        if (normalized.isEmpty()) return CatalogSearchResult(emptyList(), emptyList())
        val cacheKey = normalized.lowercase()
        synchronized(searchCache) {
            searchCache[cacheKey]?.takeIf { System.currentTimeMillis() - it.savedAt < SEARCH_CACHE_MS }?.let { return it.value }
        }
        val result = coroutineScope {
            val audius = async { runCatching { if (ExtensionManager.isEnabled("audius")) searchProviders[0].search(normalized) else emptyList() } }
            val apple = async { runCatching { if (ExtensionManager.isEnabled("apple_music")) searchProviders[1].search(normalized) else emptyList() } }
            val extensions = async { runCatching { ProviderRuntime.search(normalized) } }
            val audiusResult = audius.await()
            val appleResult = apple.await()
            val extensionResult = extensions.await().getOrDefault(ProviderResult(emptyList()))
            CatalogSearchResult(
                audiusTracks = audiusResult.getOrDefault(emptyList()),
                appleTracks = appleResult.getOrDefault(emptyList()),
                audiusError = audiusResult.exceptionOrNull(),
                appleError = appleResult.exceptionOrNull(),
                providerTracks = extensionResult.tracks,
                providerFailures = extensionResult.failures
            )
        }
        if (result.allTracks.isNotEmpty()) synchronized(searchCache) {
            searchCache[cacheKey] = CacheEntry(result, System.currentTimeMillis())
            if (searchCache.size > 40) searchCache.minByOrNull { it.value.savedAt }?.key?.let(searchCache::remove)
        }
        return result
    }

    /** Search enabled audio providers and accept only a high-confidence, currently playable match. */
    suspend fun findPlayableMatch(target: Track, excludedSources: Set<String> = emptySet()): Track? {
        val excluded = excludedSources.map { it.trim().lowercase() }.toSet()
        if (target.providerKey !in excluded &&
            target.source.trim().lowercase() !in excluded &&
            AudioSourceRegistry.canPlay(target)
        ) return target
        val query = listOf(target.title, target.artist).filter { it.isNotBlank() }.joinToString(" ")
        if (query.isBlank()) return null
        val candidates = coroutineScope {
            val audius = async {
                runCatching { if (ExtensionManager.isEnabled("audius")) AudiusRepository.searchTracks(query) else emptyList() }
                    .getOrDefault(emptyList())
            }
            val extensions = async { runCatching { ProviderRuntime.search(query).tracks }.getOrDefault(emptyList()) }
            audius.await() + extensions.await()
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

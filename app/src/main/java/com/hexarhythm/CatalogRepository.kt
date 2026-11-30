package com.hexarhythm

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * Keeps catalogue discovery independent from the UI and playback providers.
 * Providers return metadata; only sources with a valid audio provider can play
 * inside Hexarhythm.
 */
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
)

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
            searchCache[cacheKey]?.takeIf { System.currentTimeMillis() - it.savedAt < SEARCH_CACHE_MS }
                ?.let { return it.value }
        }

        val result = coroutineScope {
            val audius = async { runCatching { if (ExtensionManager.isEnabled("audius")) searchProviders[0].search(normalized) else emptyList() } }
            val apple = async { runCatching { if (ExtensionManager.isEnabled("apple_music")) searchProviders[1].search(normalized) else emptyList() } }
            val extensions = async { ProviderRuntime.search(normalized) }
            val audiusResult = audius.await()
            val appleResult = apple.await()
            CatalogSearchResult(
                audiusTracks = audiusResult.getOrDefault(emptyList()),
                appleTracks = appleResult.getOrDefault(emptyList()),
                audiusError = audiusResult.exceptionOrNull(),
                appleError = appleResult.exceptionOrNull(),
                providerTracks = extensions.await().tracks,
                providerFailures = extensions.await().failures
            )
        }

        if (result.audiusTracks.isNotEmpty() || result.appleTracks.isNotEmpty() || result.providerTracks.isNotEmpty()) {
            synchronized(searchCache) {
                searchCache[cacheKey] = CacheEntry(result, System.currentTimeMillis())
                if (searchCache.size > 40) {
                    val oldestKey = searchCache.minByOrNull { it.value.savedAt }?.key
                    if (oldestKey != null) searchCache.remove(oldestKey)
                }
            }
        }
        return result
    }

    suspend fun trendingTracks(): List<Track> {
        synchronized(searchCache) {
            trendingCache?.takeIf { System.currentTimeMillis() - it.savedAt < TRENDING_CACHE_MS }
                ?.let { return it.value }
        }
        val tracks = (if (ExtensionManager.isEnabled("audius")) AudiusCatalogProvider.trending() else emptyList()) +
            ProviderRuntime.trending().tracks.take(10)
        if (tracks.isNotEmpty()) {
            synchronized(searchCache) {
                trendingCache = CacheEntry(tracks, System.currentTimeMillis())
            }
        }
        return tracks
    }
}

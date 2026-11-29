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
    val appleError: Throwable? = null
)

object CatalogRepository {
    private val searchProviders = listOf(AudiusCatalogProvider, AppleCatalogProvider)

    suspend fun searchTracks(query: String): CatalogSearchResult = coroutineScope {
        val audius = async { runCatching { searchProviders[0].search(query) } }
        val apple = async { runCatching { searchProviders[1].search(query) } }
        val audiusResult = audius.await()
        val appleResult = apple.await()
        CatalogSearchResult(
            audiusTracks = audiusResult.getOrDefault(emptyList()),
            appleTracks = appleResult.getOrDefault(emptyList()),
            audiusError = audiusResult.exceptionOrNull(),
            appleError = appleResult.exceptionOrNull()
        )
    }

    suspend fun trendingTracks(): List<Track> = AudiusCatalogProvider.trending()
}

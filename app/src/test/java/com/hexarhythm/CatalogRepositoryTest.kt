package com.hexarhythm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogRepositoryTest {
    private fun track(
        id: String,
        source: String,
        title: String = "Midnight City",
        artist: String = "M83",
        isrc: String? = "USUG11100001",
        streamUrl: String = "",
        album: String = ""
    ) = Track(
        id = id,
        title = title,
        artist = artist,
        genre = "Electronic",
        artworkUrl = null,
        durationSeconds = 240,
        streamUrl = streamUrl,
        source = source,
        album = album,
        isrc = isrc
    )

    @Test
    fun groupsSameRecordingButRetainsEveryProviderSource() {
        val apple = track("apple-1", "Apple Music", album = "Hurry Up, We're Dreaming")
        val audius = track("audius-1", "Audius", streamUrl = "https://audio.example/a.mp3")
        val extension = track("ext:provider:1", "Extension", streamUrl = "https://audio.example/b.mp3")

        val entry = CatalogEntry.group(listOf(apple, audius, extension)).single()

        assertEquals(3, entry.sources.size)
        assertTrue(entry.sources.any { it.providerKey == "audius" })
        assertTrue(entry.sources.any { it.providerKey == "extension:provider" })
        assertEquals(audius.id, entry.track.id)
    }

    @Test
    fun playableSourceIsChosenOverRicherMetadataOnlyEntry() {
        val apple = track("apple-1", "Apple Music", album = "Hurry Up, We're Dreaming")
        val audius = track("audius-1", "Audius", streamUrl = "https://audio.example/a.mp3")
        val entry = CatalogEntry.group(listOf(apple, audius)).single()
        assertEquals("audius-1", entry.track.id)
    }

    @Test
    fun previewDoesNotWinOverFullTrackCandidate() {
        val preview = track("preview", "Preview", streamUrl = "https://audio.example/preview.mp3").copy(isPreview = true)
        val full = track("full", "Audius", streamUrl = "https://audio.example/full.mp3")
        val entry = CatalogEntry.group(listOf(preview, full)).single()
        assertEquals("full", entry.track.id)
    }

    @Test
    fun differentKnownIsrcsRemainSeparateEvenWhenMetadataMatches() {
        val original = track("one", "Apple Music", isrc = "USUG11100001")
        val alternateRecording = track("two", "Audius", isrc = "USUG11100002")

        assertEquals(2, CatalogEntry.group(listOf(original, alternateRecording)).size)
    }

    @Test
    fun metadataFallbackGroupsEquivalentProviderResults() {
        val apple = track("apple-1", "Apple Music", title = "Midnight City (Radio Edit)", isrc = null)
        val provider = track("provider-1", "Provider", title = "midnight city", isrc = null)

        val entry = CatalogEntry.group(listOf(apple, provider)).single()

        assertEquals(2, entry.sources.size)
    }

    @Test
    fun sameProviderTrackIdIsNotDuplicated() {
        val first = track("same", "Audius")
        val duplicate = first.copy(artworkUrl = "https://image.example/art.jpg")

        assertEquals(1, CatalogEntry.group(listOf(first, duplicate)).single().sources.size)
    }
    @Test
    fun groupsMetadataWithoutIsrcWithMatchingIsrcSource() {
        val metadataOnly = track("apple-1", "Apple Music", isrc = null)
        val identified = track("audius-1", "Audius", isrc = "USUG11100001", streamUrl = "https://audio.example/a.mp3")
        val entry = CatalogEntry.group(listOf(metadataOnly, identified)).single()
        assertEquals(2, entry.sources.size)
    }

    @Test
    fun missingIsrcDoesNotBridgeTwoConflictingKnownRecordings() {
        val first = track("first", "Apple Music", isrc = "USUG11100001")
        val unknown = track("unknown", "Metadata", isrc = null)
        val second = track("second", "Audius", isrc = "USUG11100002")
        val entries = CatalogEntry.group(listOf(first, unknown, second))
        assertEquals(2, entries.size)
        assertTrue(entries.all { it.sources.isNotEmpty() })
    }

    @Test
    fun sameSongFromDifferentExtensionsIsRetained() {
        val first = track("ext:first:one", "Provider One")
        val second = track("ext:second:two", "Provider Two")
        val entry = CatalogEntry.group(listOf(first, second)).single()
        assertEquals(2, entry.sources.size)
    }

}

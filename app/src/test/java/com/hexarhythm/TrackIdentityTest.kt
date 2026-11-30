package com.hexarhythm

import org.junit.Assert.assertEquals
import org.junit.Test

class TrackIdentityTest {
    private fun track(
        id: String,
        title: String = "Midnight City",
        artist: String = "M83",
        source: String = "Apple Music",
        isrc: String? = null
    ) = Track(
        id = id,
        title = title,
        artist = artist,
        genre = "Electronic",
        artworkUrl = null,
        durationSeconds = 240,
        streamUrl = "",
        source = source,
        isrc = isrc
    )

    @Test
    fun sameIsrcHasSameIdentityAcrossProviders() {
        val apple = track("apple-123", source = "Apple Music", isrc = "USUG11100001")
        val other = track("ext:provider:abc", source = "Third Party", isrc = "usug11100001")
        assertEquals(apple.identityKey, other.identityKey)
    }

    @Test
    fun punctuatedIsrcHasSameIdentityAcrossProviders() {
        val apple = track("apple-123", source = "Apple Music", isrc = "US-UG1-11-00001")
        val other = track("ext:provider:abc", source = "Third Party", isrc = "usug11100001")
        assertEquals(apple.identityKey, other.identityKey)
    }

    @Test
    fun titleAndArtistFallbackUsesSharedMetadataNormalization() {
        val apple = track("apple-123", title = "Midnight City (Radio Edit)!", artist = "M83")
        val provider = track("ext:provider:abc", title = "midnight city", artist = "m83", source = "Provider")
        assertEquals(apple.identityKey, provider.identityKey)
    }

    @Test
    fun malformedIsrcFallsBackToMetadataIdentity() {
        val apple = track("apple-123", title = "Midnight City", artist = "M83", isrc = "not-an-isrc")
        val provider = track("ext:provider:abc", title = "midnight city", artist = "m83", source = "Provider")
        assertEquals(apple.identityKey, provider.identityKey)
    }

    @Test
    fun incompleteMetadataFallsBackToProviderScopedId() {
        val first = track("track-1", title = "", artist = "", source = "Provider A")
        val second = track("track-1", title = "", artist = "", source = "Provider B")
        assertEquals(false, first.identityKey == second.identityKey)
    }
}

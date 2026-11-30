package com.hexarhythm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test

class TrackMatcherTest {
    private fun track(title: String = "Midnight City", artist: String = "M83", duration: Int = 240,
        album: String = "Hurry Up, We're Dreaming", isrc: String? = null, source: String = "Catalogue") =
        Track("$source-$title", title, artist, "Electronic", null, duration,
            "https://audio.example.org/song.mp3", source, album = album, isrc = isrc)

    @Test fun exactIsrcIsTheStrongestMatch() {
        assertEquals(100, TrackMatcher.score(track(isrc = "USUG11100001"),
            track(title = "Alternate spelling", artist = "Other artist", isrc = "usug-111-00001")))
    }
    @Test fun conflictingKnownIsrcRejectsCandidateEvenWhenTitleMatches() {
        assertNull(TrackMatcher.score(track(isrc = "USUG11100001"), track(isrc = "USUG11100002")))
    }
    @Test fun normalizedTitleAndArtistCanMatchAcrossProviders() {
        assertTrue((TrackMatcher.score(track(), track(title = "MIDNIGHT-CITY", artist = "m83", source = "Provider")) ?: 0) >= 90)
    }
    @Test fun differentRecordingDurationIsRejected() {
        assertNull(TrackMatcher.score(track(duration = 240), track(duration = 190)))
    }
    @Test fun unrelatedArtistIsRejected() {
        assertNull(TrackMatcher.score(track(), track(artist = "Someone Else")))
    }
    @Test fun rankingPrefersIsrcOverMetadataFallback() {
        val target = track(isrc = "USUG11100001")
        val ranked = TrackMatcher.rank(target, listOf(track(source = "Weak"),
            track(title = "Alternate title", artist = "Alternate artist", isrc = "USUG11100001", source = "Exact")))
        assertEquals("Exact", ranked.first().track.source)
        assertEquals(100, ranked.first().score)
    }
    @Test fun closerDurationRanksAheadOfLessAccurateRecording() {
        val target = track(duration = 240)
        val farther = track(source = "Farther", duration = 250)
        val closer = track(source = "Closer", duration = 241)

        assertEquals("Closer", TrackMatcher.rank(target, listOf(farther, closer)).first().track.source)
    }

    @Test fun matchingAlbumImprovesAnOtherwiseEqualProviderMatch() {
        val target = track(album = "Target Album")
        val otherAlbum = track(source = "Other album", album = "Different Album")
        val sameAlbum = track(source = "Same album", album = "Target Album")

        assertEquals("Same album", TrackMatcher.rank(target, listOf(otherAlbum, sameAlbum)).first().track.source)
    }

    @Test fun playableFullLengthSourceRanksAheadOfMetadataOnlyMatch() {
        val target = track(isrc = "USUG11100001")
        val metadataOnly = track(source = "Apple Music", isrc = "USUG11100001").copy(streamUrl = "")
        val playable = track(source = "Audius", isrc = "USUG11100001")
        val ranked = TrackMatcher.rank(target, listOf(metadataOnly, playable))
        assertEquals("Audius", ranked.first().track.source)
    }

    @Test fun knownDirectSourcesArePreferredForEqualRecordingMatches() {
        val target = track(isrc = "USUG11100001")
        val catalogue = track(source = "Apple Music", isrc = "USUG11100001").copy(streamUrl = "")
        val audius = track(source = "Audius", isrc = "USUG11100001")
        val community = track(source = "Community", isrc = "USUG11100001").copy(
            streamUrl = "https://example.org/storage/v1/object/public/community-audio/song.mp3"
        )
        val ranked = TrackMatcher.rank(target, listOf(catalogue, audius, community))
        assertEquals("Community", ranked.first().track.source)
        assertEquals("Audius", ranked[1].track.source)
    }

    @Test fun fullLengthSourceRanksAheadOfPreviewForSameRecording() {
        val target = track(isrc = "USUG11100001")
        val preview = track(source = "Preview", isrc = "USUG11100001").copy(isPreview = true)
        val fullLength = track(source = "Full", isrc = "USUG11100001")
        val ranked = TrackMatcher.rank(target, listOf(preview, fullLength))
        assertEquals("Full", ranked.first().track.source)
    }

    @Test fun rankingUsesStableProviderIdentityForTies() {
        val target = track()
        val second = track(source = "Provider").copy(id = "ext:z_provider:track")
        val first = track(source = "Provider").copy(id = "ext:a_provider:track")

        assertEquals("ext:a_provider:track", TrackMatcher.rank(target, listOf(second, first)).first().track.id)
    }

    @Test fun alternateProviderRankingExcludesFailedSource() {
        val target = track()
        val ranked = TrackMatcher.rankAlternatives(target,
            listOf(track(source = "Audius"), track(source = "Community")), setOf("audius"))
        assertEquals(listOf("Community"), ranked.map { it.track.source })
    }

    @Test fun alternateProviderExclusionIsCaseInsensitive() {
        val target = track()
        val ranked = TrackMatcher.rankAlternatives(target,
            listOf(track(source = "Audius"), track(source = "Other")), setOf("AUDIUS"))
        assertEquals(listOf("Other"), ranked.map { it.track.source })
    }

    @Test fun alternateProviderExclusionUsesStableExtensionIdWhenNamesCollide() {
        val target = track()
        val first = track(source = "Same Display Name").copy(id = "ext:first_provider:track-1")
        val second = track(source = "Same Display Name").copy(id = "ext:second_provider:track-2")
        val ranked = TrackMatcher.rankAlternatives(target, listOf(first, second), setOf("extension:first_provider"))
        assertEquals(listOf("ext:second_provider:track-2"), ranked.map { it.track.id })
    }

    @Test fun providerKeyFallsBackToNormalizedDisplayNameForLegacyTracks() {
        assertEquals("source:community upload", track(source = "Community Upload").providerKey)
    }

    @Test fun communityUploadUsesStableBuiltInProviderKey() {
        val community = track(source = "Community Upload").copy(
            streamUrl = "https://example.org/storage/v1/object/public/community-audio/song.mp3"
        )
        assertEquals("community_uploads", community.providerKey)
    }

    @Test
    fun searchRankingPrefersExactTitleAndFindsTypos() {
        val exact = track(title = "Blinding Lights", artist = "The Weeknd", source = "Exact")
        val typo = track(title = "Blinding Light", artist = "The Weeknd", source = "Typo")
        val unrelated = track(title = "Shape of You", artist = "Ed Sheeran", source = "Unrelated")
        val ranked = TrackMatcher.rankSearch("Blinding Lgihts", listOf(unrelated, typo, exact))
        assertEquals("Exact", ranked.first().track.source)
        assertTrue(ranked.any { it.track.source == "Typo" })
        assertFalse(ranked.any { it.track.source == "Unrelated" })
    }
}

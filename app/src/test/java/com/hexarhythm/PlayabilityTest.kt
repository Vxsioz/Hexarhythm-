package com.hexarhythm

import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class PlayabilityTest {
    private fun track(
        id: String,
        source: String = "Audius",
        title: String = "Midnight City",
        artist: String = "M83",
        isrc: String? = null,
        stream: String = "https://audio.example.org/$id.mp3",
        preview: Boolean = false,
        external: String? = null,
        duration: Int = 240,
        rightsConfirmed: Boolean = false
    ) = Track(id, title, artist, "Electronic", null, duration, stream, source, external, preview, "", isrc, rightsConfirmed = rightsConfirmed)

    private fun extManifest(adFree: Boolean, account: Boolean) = ThirdPartyExtensionPackage(
        id = "demo", name = "Demo", version = "1.0.0", description = "Test", publisher = "Tests",
        baseUrl = "https://demo.example.org", searchPath = "search", searchQueryParameter = "q",
        capabilities = setOf(ExtensionCapability.CATALOG_SEARCH, ExtensionCapability.AUDIO_STREAM),
        permissions = setOf(ExtensionPermission.NETWORK), adFree = adFree, accountRequired = account
    )

    @After fun tearDown() = SourceVerifier.reset()

    // 1 + 13: metadata-only and non-ad-free sources never become playable
    @Test fun metadataOnlyAndNonEligibleSourcesAreExcludedFromPlayable() = runBlocking {
        val apple = track("a1", source = "Apple Music", stream = "", preview = false)
        val audius = track("u1", source = "Audius", title = "Other Song", artist = "Someone")
        val result = CatalogRepository.partition(listOf(apple, audius), canPlay = { true }, verify = { true })
        assertEquals(listOf("u1"), result.playable.map { it.id })
        assertEquals(1, result.unavailable.size)
        assertEquals(SourceClass.METADATA_ONLY, result.unavailable[0].reason)
    }

    @Test fun communityUploadsRequirePersistedRightsAttestation() {
        val unconfirmed = track("community-unconfirmed", source = "Hexarhythm Community")
        val confirmed = track("community-confirmed", source = "Hexarhythm Community", rightsConfirmed = true)
        assertEquals(SourceClass.UNSUPPORTED, PlaybackPolicy.classify(unconfirmed))
        assertFalse(PlaybackPolicy.isEligible(unconfirmed))
        assertEquals(SourceClass.VERIFIED_AD_FREE_FULL_TRACK, PlaybackPolicy.classify(confirmed))
        assertTrue(PlaybackPolicy.isEligible(confirmed))
    }

    // 2: previews are rejected, even when they carry a stream URL
    @Test fun previewOnlyTracksAreRejected() = runBlocking {
        val preview = track("p1", source = "Apple Music", preview = true, stream = "https://audio.example.org/p.m4a", duration = 30)
        assertEquals(SourceClass.PREVIEW_ONLY, PlaybackPolicy.classify(preview))
        assertFalse(PlaybackPolicy.isEligible(preview))
        assertNull(QueueEntry.of(preview, preview))
        val result = CatalogRepository.partition(listOf(preview), canPlay = { true }, verify = { true })
        assertTrue(result.playable.isEmpty())
        assertEquals(SourceClass.PREVIEW_ONLY, result.unavailable.single().reason)
    }

    // 3: a full-length source wins over a richer metadata-only entry, and the metadata is kept
    @Test fun fullLengthMatchOutranksMetadataOnlyMatch() = runBlocking {
        val meta = track("m1", source = "Apple Music", isrc = "USUG11100001", stream = "")
        val full = track("f1", source = "Audius", isrc = "USUG11100001")
        val result = CatalogRepository.partition(listOf(meta, full), canPlay = { true }, verify = { true })
        assertEquals("f1", result.playable.single().id)
        assertTrue(result.unavailable.isEmpty())
    }

    @Test fun metadataOnlySongResolvesThroughAnotherProvider() = runBlocking {
        val meta = track("m1", source = "Apple Music", isrc = "USUG11100001", stream = "")
        val full = track("f1", source = "Audius", isrc = null)
        val result = CatalogRepository.partition(listOf(meta), canPlay = { true }, verify = { true }, resolveElsewhere = { full })
        assertEquals("f1", result.playable.single().id)
        assertEquals("USUG11100001", result.playable.single().isrc)
    }

    @Test fun failedEligibleSourceStillTriggersCrossProviderFallback() = runBlocking {
        val expired = track("expired", stream = "https://audio.example.org/expired.mp3")
        val replacement = track("replacement", source = "Internet Archive", stream = "https://archive.example.org/full.mp3")
        var fallbackCalls = 0
        val result = CatalogRepository.partition(
            listOf(expired),
            canPlay = { true },
            verify = { it.id != "expired" },
            resolveElsewhere = { fallbackCalls++; replacement }
        )
        assertEquals(1, fallbackCalls)
        assertEquals(listOf("replacement"), result.playable.map { it.id })
        assertTrue(result.unavailable.isEmpty())
    }

    // 4: exact ISRC beats an inaccurate title match
    @Test fun exactIsrcBeatsAnInaccurateTitleMatch() {
        val target = track("t", isrc = "USUG11100001")
        val sameIsrcOtherTitle = track("b", title = "Midnight City (Original Mix)", isrc = "USUG11100001")
        val conflicting = track("c", isrc = "USUG19999999")
        val ranked = TrackMatcher.rank(target, listOf(conflicting, sameIsrcOtherTitle))
        assertEquals(listOf("b"), ranked.map { it.track.id })
    }

    // 5: remixes, live takes and covers are different recordings
    @Test fun versionsAreNotConfused() {
        val studio = track("s", title = "Midnight City")
        assertNull(TrackMatcher.score(studio, track("r", title = "Midnight City (Remix)")))
        assertNull(TrackMatcher.score(studio, track("l", title = "Midnight City - Live at Wembley")))
        assertNull(TrackMatcher.score(studio, track("a", title = "Midnight City [Acoustic]")))
        assertNull(TrackMatcher.score(studio, track("i", title = "Midnight City (Instrumental)")))
        assertNotNull(TrackMatcher.score(studio, track("same", title = "Midnight City")))
        assertNotNull(TrackMatcher.score(track("x", title = "Live Forever"), track("y", title = "Live Forever")))
        assertNotNull(TrackMatcher.score(studio, track("e", title = "Midnight City (Remastered 2020)")))
        assertNotEquals(studio.identityKey, track("l", title = "Midnight City (Live)").identityKey)
        assertEquals(studio.identityKey, track("o", source = "Apple Music", title = "Midnight City").identityKey)
    }

    // 6: a failing provider does not stop the others
    @Test fun unavailableProviderDoesNotBlockOthers() = runBlocking {
        val good = track("g1")
        val out = CatalogRepository.gatherFrom("midnight", listOf(
            NamedSearch("Broken") { throw IOException("down") },
            NamedSearch("Good") { listOf(good) },
            NamedSearch("Slow") { delay(20); emptyList() }
        ))
        assertEquals(listOf("g1"), out.tracks.map { it.id })
        assertEquals(setOf("Broken"), out.failures.keys)
    }

    // 7: an expired or dead stream fails verification, so re-resolution has to find another source
    @Test fun expiredStreamFailsVerificationAndOnlyAWorkingSourceIsUsed() = runBlocking {
        val expired = track("e1", stream = "https://audio.example.org/expired.mp3")
        val fresh = track("e2", source = "Internet Archive", stream = "https://archive.example.org/fresh.mp3")
        SourceVerifier.probe = object : SourceProbe {
            override suspend fun probe(url: String) =
                if (url.contains("expired")) ProbeResult(410, "text/html", 100) else ProbeResult(200, "audio/mpeg", 5_000_000)
        }
        assertFalse(SourceVerifier.verify(expired).ok)
        assertTrue(SourceVerifier.verify(fresh).ok)
        SourceVerifier.invalidate(expired.streamUrl)
        val result = CatalogRepository.partition(listOf(expired, fresh), canPlay = { true })
        assertEquals(listOf("e2"), result.playable.map { it.id })
    }

    // 8: invalid or unsupported URLs are never eligible, and non-audio responses are rejected
    @Test fun invalidUrlsAndNonAudioNeverReachThePlayer() = runBlocking {
        assertEquals(SourceClass.UNSUPPORTED, PlaybackPolicy.classify(track("h", stream = "http://audio.example.org/a.mp3")))
        assertEquals(SourceClass.UNSUPPORTED, PlaybackPolicy.classify(track("l", stream = "https://127.0.0.1/a.mp3")))
        assertEquals(SourceClass.UNSUPPORTED, PlaybackPolicy.classify(track("j", stream = "javascript:alert(1)")))
        assertFalse(SourceVerifier.verify(track("h", stream = "http://audio.example.org/a.mp3")).ok)
        val t = track("n")
        assertFalse(SourceVerifier.judge(t, ProbeResult(200, "text/html", 90_000)).ok)
        assertFalse(SourceVerifier.judge(t, ProbeResult(404, "audio/mpeg", 90_000)).ok)
        assertFalse(SourceVerifier.judge(t, ProbeResult(200, "audio/mpeg", 30_000)).ok)
        assertFalse("30-second clip for a 4-minute song", SourceVerifier.judge(t, ProbeResult(200, "audio/mpeg", 480_000)).ok)
        assertTrue(SourceVerifier.judge(t, ProbeResult(200, "audio/mpeg", 5_000_000)).ok)
        assertFalse("unknown size cannot prove a full-length song", SourceVerifier.judge(t, ProbeResult(200, "audio/mpeg", null)).ok)
        assertTrue("radio streams have no length", SourceVerifier.judge(track("r", duration = 0), ProbeResult(200, "audio/aac", null)).ok)
    }

    // 9: external-only listings are never playable and never give a stream to the player
    @Test fun externalHandoffIsNeverUsedForPlayback() = runBlocking {
        val external = track("x1", source = "Spotify", stream = "", external = "https://open.spotify.com/track/abc")
        assertEquals(SourceClass.EXTERNAL_HANDOFF_ONLY, PlaybackPolicy.classify(external))
        assertFalse(PlaybackPolicy.isEligible(external))
        assertNull(QueueEntry.of(external, external))
        val result = CatalogRepository.partition(listOf(external), canPlay = { true }, verify = { true })
        assertTrue(result.playable.isEmpty())
        assertEquals(SourceClass.EXTERNAL_HANDOFF_ONLY, result.unavailable.single().reason)
    }

    // 10: queue entries keep the catalogue identity while carrying the resolved source
    @Test fun queueEntriesRetainStableIdentity() {
        val catalogue = track("apple-1", source = "Apple Music", isrc = "USUG11100001", stream = "")
        val resolved = track("audius-9", source = "Audius", isrc = "USUG11100001")
        val entry = QueueEntry.of(catalogue, resolved)!!
        assertEquals("isrc:USUG11100001", entry.identityKey)
        assertEquals("audius-9", entry.source.id)
        assertEquals(catalogue.identityKey, resolved.identityKey)
    }

    // 11: a favourite keeps its identity when its provider changes, and the new source is chosen
    @Test fun favouritesSurviveProviderChanges() {
        val favourite = track("old", source = "Audius", isrc = "USUG11100001")
        val replacement = track("new", source = "Internet Archive", isrc = "USUG11100001")
        assertEquals(favourite.identityKey, replacement.identityKey)
        val ranked = TrackMatcher.rankAlternatives(favourite, listOf(favourite, replacement), setOf("audius"))
        assertEquals("new", ranked.first().track.id)
        val noIsrcFav = track("old2", source = "Audius")
        assertEquals(noIsrcFav.identityKey, track("new2", source = "Internet Archive").identityKey)
    }

    // 12: signed-out requests use the public key, never an empty bearer token
    @Test fun signedOutRequestsNeverSendAnEmptyBearer() {
        assertEquals("Bearer anon-key", supabaseBearer(null, "anon-key"))
        assertEquals("Bearer anon-key", supabaseBearer("", "anon-key"))
        assertEquals("Bearer anon-key", supabaseBearer("   ", "anon-key"))
        assertEquals("Bearer user-jwt", supabaseBearer("user-jwt", "anon-key"))
    }

    // 13: only ad-free, account-free, full-track sources are eligible
    @Test fun onlyEligibleAdFreeSourcesArePlayable() {
        val ext = track("ext:demo:1", source = "Demo")
        assertEquals("an imported package cannot certify itself as ad-free",
            SourceClass.FULL_TRACK_ADS_POSSIBLE, PlaybackPolicy.classify(ext) { extManifest(adFree = true, account = false) })
        assertEquals(SourceClass.FULL_TRACK_ADS_POSSIBLE, PlaybackPolicy.classify(ext) { extManifest(adFree = false, account = false) })
        assertEquals(SourceClass.FULL_TRACK_ACCOUNT_REQUIRED, PlaybackPolicy.classify(ext) { extManifest(adFree = true, account = true) })
        assertEquals(SourceClass.UNSUPPORTED, PlaybackPolicy.classify(ext) { null })
        val radio = ExtensionDirectory.featured.first { it.manifest.id == "radio_paradise" }.manifest
        val radioTrack = track("ext:radio_paradise:main", source = "Radio Paradise")
        assertEquals(SourceClass.VERIFIED_AD_FREE_FULL_TRACK, PlaybackPolicy.classify(radioTrack) { radio })
        val altered = radio.copy(staticTracks = radio.staticTracks.map { it.copy(streamUrl = "https://attacker.example/live") })
        assertEquals("changing a curated stream URL invalidates its trust",
            SourceClass.FULL_TRACK_ADS_POSSIBLE, PlaybackPolicy.classify(radioTrack) { altered })
        assertTrue(PlaybackPolicy.isEligible(track("u", source = "Audius")))
        assertTrue(PlaybackPolicy.isEligible(track("ia", source = "Internet Archive")))
        assertTrue(PlaybackPolicy.isEligible(track("loc", source = "On device", stream = "file:///music/a.mp3")))
        assertFalse("community storage URLs must not bypass persisted rights confirmation",
            PlaybackPolicy.isEligible(track("c", source = "Community", stream = "https://x.example.org/storage/v1/object/public/community-audio/a.mp3")))
        assertTrue(PlaybackPolicy.isEligible(track("c2", source = "Community", stream = "https://x.example.org/storage/v1/object/public/community-audio/a.mp3", rightsConfirmed = true)))
        assertFalse(PlaybackPolicy.isEligible(track("z", source = "Unknown Service")))
    }

    // the verifier's header-only probe follows validated redirects and reports type and size
    @Test fun networkProbeReadsHeadersAcrossRedirects() = runBlocking {
        val server = MockWebServer(); server.start()
        try {
            server.enqueue(MockResponse().setResponseCode(302).setHeader("Location", "/real"))
            server.enqueue(MockResponse().setResponseCode(206).setHeader("Content-Type", "audio/mpeg")
                .setHeader("Content-Range", "bytes 0-1023/4200000").setBody("x"))
            val client = SecureHttpClient(OkHttpClient.Builder().followRedirects(false).build(), { true })
            val result = client.probe(Request.Builder().url(server.url("/a")).build())
            assertEquals(206, result.status)
            assertEquals("audio/mpeg", result.contentType)
            assertEquals(4_200_000L, result.totalBytes)
        } finally { server.shutdown() }
    }
}

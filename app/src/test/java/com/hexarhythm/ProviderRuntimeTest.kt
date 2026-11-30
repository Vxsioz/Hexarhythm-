package com.hexarhythm

import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class ProviderRuntimeTest {
    private fun pkg(
        id: String,
        capabilities: Set<ExtensionCapability> = setOf(ExtensionCapability.CATALOG_SEARCH, ExtensionCapability.AUDIO_STREAM),
        resultsPath: String = "results"
    ) = ThirdPartyExtensionPackage(
        id = id,
        name = "Provider $id",
        version = "1.0.0",
        description = "Test provider",
        publisher = "Tests",
        baseUrl = "https://$id.example.org/api",
        searchPath = "search",
        searchQueryParameter = "q",
        capabilities = capabilities,
        permissions = setOf(ExtensionPermission.NETWORK),
        trendingPath = "trending",
        lyricsPath = "lyrics",
        resultsPath = resultsPath
    )

    private fun installed(
        manifest: ThirdPartyExtensionPackage,
        enabled: Boolean = true,
        granted: Set<ExtensionPermission> = manifest.permissions
    ) = InstalledExtensionPackage(manifest, granted, enabled)

    private val goodJson = """{"results":[
        {"id":"1","title":"Song One","artist":"Artist","artwork":"https://cdn.example.org/a.jpg","stream":"https://cdn.example.org/a.mp3","duration":200,"album":"Album One","isrc":"USUG11100001"},
        {"id":"2","title":"Song Two","artist":"Artist","stream":"http://insecure.example.org/b.mp3"},
        {"id":"3","artist":"No title"},
        {"title":"No id","artist":"Artist"}
    ]}"""

    private class FakeFetcher(val responses: Map<String, () -> String>) : ProviderRuntime.Fetcher {
        val requests = mutableListOf<String>()
        override suspend fun get(url: String): String {
            requests += url
            val key = responses.keys.firstOrNull { url.contains(it) } ?: throw IOException("Unavailable")
            return responses.getValue(key)()
        }
    }

    @After
    fun tearDown() = ProviderRuntime.reset()

    @Test
    fun parsesTracksAndDropsInvalidEntries() {
        val tracks = ProviderRuntime.parseTracks(goodJson, pkg("demo"), allowStream = true)
        assertEquals(2, tracks.size)
        assertEquals("ext:demo:1", tracks[0].id)
        assertEquals("https://cdn.example.org/a.mp3", tracks[0].streamUrl)
        assertEquals(200, tracks[0].durationSeconds)
        assertEquals("Album One", tracks[0].album)
        assertEquals("USUG11100001", tracks[0].isrc)
        // Insecure stream URLs are never accepted.
        assertEquals("", tracks[1].streamUrl)
    }

    @Test
    fun streamUrlsAreDroppedWithoutAudioPermission() {
        val tracks = ProviderRuntime.parseTracks(goodJson, pkg("demo"), allowStream = false)
        assertTrue(tracks.all { it.streamUrl.isEmpty() })
    }

    @Test
    fun malformedResponsesProduceNoTracksInsteadOfCrashing() {
        val manifest = pkg("demo")
        assertTrue(ProviderRuntime.parseTracks("not json", manifest, true).isEmpty())
        assertTrue(ProviderRuntime.parseTracks("""{"results":"oops"}""", manifest, true).isEmpty())
        assertTrue(ProviderRuntime.parseTracks("""{"other":[]}""", manifest, true).isEmpty())
        assertTrue(ProviderRuntime.parseTracks("""{"results":[1,2,null,"x"]}""", manifest, true).isEmpty())
        assertTrue(ProviderRuntime.parseTracks("x".repeat(ProviderRuntime.MAX_BYTES + 1), manifest, true).isEmpty())
        assertNull(ProviderRuntime.parseLyrics("<html>", manifest))
    }

    @Test
    fun parsesRootArraysAndNestedResultPaths() {
        val root = ProviderRuntime.parseTracks("""[{"id":"9","title":"T","artist":"A"}]""", pkg("demo", resultsPath = ""), true)
        assertEquals(1, root.size)
        val nested = ProviderRuntime.parseTracks("""{"data":{"items":[{"id":"9","title":"T","artist":"A"}]}}""", pkg("demo", resultsPath = "data.items"), true)
        assertEquals(1, nested.size)
    }

    @Test
    fun searchUsesEnabledProvidersInPriorityOrderAndDeduplicates() = runBlocking {
        val first = pkg("first"); val second = pkg("second")
        val json = """{"results":[{"id":"1","title":"Same","artist":"Same"}]}"""
        ProviderRuntime.fetcher = FakeFetcher(mapOf("first.example" to { json }, "second.example" to { json }))
        ProviderRuntime.refresh(listOf(installed(first), installed(second)))
        val result = ProviderRuntime.search("hello world")
        assertEquals(2, result.tracks.size)
        assertEquals("ext:first:1", result.tracks[0].id)
        assertEquals("ext:second:1", result.tracks[1].id)
        assertTrue(result.tracks.map { it.providerKey }.distinct().size == 2)
        assertTrue(result.failures.isEmpty())
    }

    @Test
    fun unavailableProviderFallsBackToTheNextOne() = runBlocking {
        val broken = pkg("broken"); val working = pkg("working")
        ProviderRuntime.fetcher = FakeFetcher(mapOf("working.example" to { goodJson }))
        ProviderRuntime.refresh(listOf(installed(broken), installed(working)))
        val result = ProviderRuntime.search("x1")
        assertEquals(2, result.tracks.size)
        assertTrue(result.failures.containsKey("Provider broken"))
    }

    @Test
    fun slowProvidersTimeOutWithoutBlockingOthers() = runBlocking {
        val slow = pkg("slow"); val fast = pkg("fast")
        ProviderRuntime.timeoutMs = 100
        ProviderRuntime.fetcher = object : ProviderRuntime.Fetcher {
            override suspend fun get(url: String): String {
                if (url.contains("slow.example")) delay(5_000)
                return goodJson
            }
        }
        ProviderRuntime.refresh(listOf(installed(slow), installed(fast)))
        val result = ProviderRuntime.search("x1")
        assertEquals(2, result.tracks.size)
        assertEquals("Timed out", result.failures["Provider slow"])
    }

    @Test
    fun disabledProvidersAreNeverQueried() = runBlocking {
        val fetcher = FakeFetcher(mapOf("demo.example" to { goodJson }))
        ProviderRuntime.fetcher = fetcher
        ProviderRuntime.refresh(listOf(installed(pkg("demo"), enabled = false)))
        assertTrue(ProviderRuntime.search("x1").tracks.isEmpty())
        assertTrue(fetcher.requests.isEmpty())
    }

    @Test
    fun capabilitiesAndPermissionsAreEnforced() = runBlocking {
        val fetcher = FakeFetcher(mapOf("demo.example" to { goodJson }))
        ProviderRuntime.fetcher = fetcher
        // No network grant: nothing may run.
        ProviderRuntime.refresh(listOf(installed(pkg("demo"), granted = emptySet())))
        assertTrue(ProviderRuntime.search("x1").tracks.isEmpty())
        // Search not declared: search must not run even though a path exists.
        ProviderRuntime.refresh(listOf(installed(pkg("demo", capabilities = setOf(ExtensionCapability.TRENDING)))))
        assertTrue(ProviderRuntime.search("x1").tracks.isEmpty())
        assertTrue(fetcher.requests.isEmpty())
    }

    @Test
    fun audioIsOnlyResolvedForEnabledProvidersWithStreamCapability() {
        val manifest = pkg("demo")
        val track = ProviderRuntime.parseTracks(goodJson, manifest, true).first()
        ProviderRuntime.refresh(listOf(installed(manifest)))
        assertNotNull(ProviderRuntime.ownerOf(track))
        assertEquals("https://cdn.example.org/a.mp3", ProviderRuntime.resolveAudioUrl(track))

        // Disabling the provider stops playback resolution.
        ProviderRuntime.refresh(listOf(installed(manifest, enabled = false)))
        assertNull(ProviderRuntime.resolveAudioUrl(track))

        // Without the AUDIO_STREAM capability the provider can never stream.
        ProviderRuntime.refresh(listOf(installed(pkg("demo", capabilities = setOf(ExtensionCapability.CATALOG_SEARCH)))))
        assertNull(ProviderRuntime.ownerOf(track))
    }

    @Test
    fun lyricsComeFromTheFirstProviderThatHasThem() = runBlocking {
        val a = pkg("aaa", setOf(ExtensionCapability.LYRICS)); val b = pkg("bbb", setOf(ExtensionCapability.LYRICS))
        ProviderRuntime.fetcher = FakeFetcher(mapOf("bbb.example" to { """{"lyrics":"[00:01.00]Hello"}""" }))
        ProviderRuntime.refresh(listOf(installed(a), installed(b)))
        assertEquals("[00:01.00]Hello", ProviderRuntime.lyrics("Title", "Artist"))
    }

    @Test
    fun endpointsStayOnTheDeclaredHostAndEncodeQueries() {
        val url = ProviderRuntime.endpoint(pkg("demo"), "search", listOf("q" to "a b&c=d"))
        assertEquals("https://demo.example.org/api/search?q=a+b%26c%3Dd", url)
    }

    @Test
    fun incompatibleOrUnsafeManifestsAreRejected() {
        assertNotNull(pkg("demo").copy(apiVersion = ProviderRuntime.API_VERSION + 1).validate())
        assertNotNull(pkg("demo").copy(trendingPath = "../x").validate())
        assertNotNull(pkg("demo").copy(lyricsPath = "https://evil.example/x").validate())
        assertNotNull(pkg("demo").copy(resultsPath = "a b").validate())
        assertNull(pkg("demo").validate())
    }

    @Test
    fun staticRadioStreamsAppearInSearchAndTrendingWithoutApiCalls() = runBlocking {
        val radio = pkg("radio", capabilities = setOf(ExtensionCapability.AUDIO_STREAM, ExtensionCapability.CATALOG_SEARCH, ExtensionCapability.TRENDING)).copy(
            searchPath = null,
            searchQueryParameter = null,
            trendingPath = null,
            staticTracks = listOf(ProviderStaticTrack("main", "Radio Paradise Main Mix", "Radio Paradise", "Eclectic", "https://stream.radioparadise.com/aac-128"))
        )
        ProviderRuntime.fetcher = FakeFetcher(emptyMap())
        ProviderRuntime.refresh(listOf(installed(radio)))
        val search = ProviderRuntime.search("paradise")
        assertEquals(1, search.tracks.size)
        assertEquals("ext:radio:main", search.tracks.single().id)
        assertEquals("https://stream.radioparadise.com/aac-128", ProviderRuntime.resolveAudioUrl(search.tracks.single()))
        assertEquals(1, ProviderRuntime.trending().tracks.size)
    }

    @Test
    fun staticRadioStreamsAreNotReturnedForUnrelatedSearches() = runBlocking {
        val radio = pkg("radio", capabilities = setOf(ExtensionCapability.AUDIO_STREAM, ExtensionCapability.CATALOG_SEARCH)).copy(
            searchPath = null, searchQueryParameter = null,
            staticTracks = listOf(ProviderStaticTrack("main", "Radio Paradise Main Mix", "Radio Paradise", "Eclectic", "https://stream.radioparadise.com/aac-128"))
        )
        ProviderRuntime.refresh(listOf(installed(radio)))
        assertTrue(ProviderRuntime.search("heavy metal").tracks.isEmpty())
    }

    @Test
    fun publicHttpsUrlRulesRejectLocalTargets() {
        assertTrue(isPublicHttpsUrl("https://cdn.example.org/a.mp3"))
        assertTrue(!isPublicHttpsUrl("http://cdn.example.org/a.mp3"))
        assertTrue(!isPublicHttpsUrl("https://localhost/a.mp3"))
        assertTrue(!isPublicHttpsUrl("https://192.168.1.5/a.mp3"))
        assertTrue(!isPublicHttpsUrl("https://172.20.0.1/a.mp3"))
        assertTrue(!isPublicHttpsUrl("https://user:pw@cdn.example.org/a.mp3"))
    }
}

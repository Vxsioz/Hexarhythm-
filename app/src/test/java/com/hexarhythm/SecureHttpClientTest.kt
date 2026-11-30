package com.hexarhythm

import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.net.UnknownHostException

class SecureHttpClientTest {
    private lateinit var server: MockWebServer
    private val plain = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false).build()

    @Before fun start() { server = MockWebServer(); server.start() }
    @After fun stop() { server.shutdown() }

    private fun client(allowed: (okhttp3.HttpUrl) -> Boolean = { true }, redirects: Int = 3) =
        SecureHttpClient(plain, allowed, redirects)

    private fun get(path: String) = Request.Builder().url(server.url(path)).build()

    @Test
    fun returnsTheBodyOfASuccessfulResponse() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"ok":true}"""))
        assertEquals("""{"ok":true}""", client().execute(get("/a")))
    }

    @Test
    fun followsValidatedRedirects() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(302).setHeader("Location", "/b"))
        server.enqueue(MockResponse().setBody("done"))
        assertEquals("done", client().execute(get("/a")))
        assertEquals(2, server.requestCount)
    }

    @Test
    fun blocksRedirectsToDisallowedTargets() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(302).setHeader("Location", "/private"))
        server.enqueue(MockResponse().setBody("secret"))
        try {
            client(allowed = { it.encodedPath != "/private" }).execute(get("/a"))
            fail("redirect should have been blocked")
        } catch (e: IOException) {
            assertTrue(e.message!!.contains("blocked", ignoreCase = true))
        }
        assertEquals(1, server.requestCount)
    }

    @Test
    fun blocksTheInitialRequestWhenTheUrlIsNotAllowed() = runBlocking {
        try {
            client(allowed = { false }).execute(get("/a"))
            fail()
        } catch (e: IOException) {
            assertEquals(0, server.requestCount)
        }
    }

    @Test
    fun stopsAfterTooManyRedirects() = runBlocking {
        repeat(5) { server.enqueue(MockResponse().setResponseCode(302).setHeader("Location", "/loop")) }
        try {
            client(redirects = 3).execute(get("/loop"))
            fail()
        } catch (e: IOException) {
            assertTrue(e.message!!.contains("redirect", ignoreCase = true))
        }
    }

    @Test
    fun rejectsOversizedResponses() = runBlocking {
        server.enqueue(MockResponse().setBody("x".repeat(5_000)))
        try {
            client().execute(get("/big"), maxBytes = 1_000)
            fail()
        } catch (e: IOException) {
            assertTrue(e.message!!.contains("too large"))
        }
    }

    @Test
    fun mapsHttpErrorsToFailuresWithTheStatusCode() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(429))
        try {
            client().execute(get("/a"))
            fail()
        } catch (e: HttpFailure) {
            assertEquals(429, e.code)
        }
    }

    @Test
    fun redirectsToAnotherHostDropCredentials() {
        val previous = Request.Builder().url("https://a.example.org/x")
            .header("X-Api-Key", "secret").header("Accept", "application/json").build()
        val next = SecureHttpClient.redirectRequest(previous, "https://b.example.org/y".toHttpUrl(), 302)
        assertNull(next.header("X-Api-Key"))
        assertEquals("application/json", next.header("Accept"))

        val same = SecureHttpClient.redirectRequest(previous, "https://a.example.org/z".toHttpUrl(), 302)
        assertEquals("secret", same.header("X-Api-Key"))
    }

    @Test
    fun postRedirectsBecomeGetsAndNeverReplayBodiesAcrossHosts() {
        val body = """{"q":"x"}""".toRequestBody("application/json".toMediaType())
        val post = Request.Builder().url("https://a.example.org/x").post(body).build()
        assertEquals("GET", SecureHttpClient.redirectRequest(post, "https://a.example.org/y".toHttpUrl(), 302).method)
        assertEquals("POST", SecureHttpClient.redirectRequest(post, "https://a.example.org/y".toHttpUrl(), 307).method)
        try {
            SecureHttpClient.redirectRequest(post, "https://evil.example.org/y".toHttpUrl(), 307)
            fail()
        } catch (e: IOException) {
            // expected
        }
    }

    @Test
    fun dnsRefusesPrivateAndMixedResolutions() {
        val privateDns = PublicOnlyDns(object : okhttp3.Dns {
            override fun lookup(hostname: String) = listOf(java.net.InetAddress.getByName("10.0.0.5"))
        })
        val mixedDns = PublicOnlyDns(object : okhttp3.Dns {
            override fun lookup(hostname: String) = listOf(java.net.InetAddress.getByName("8.8.8.8"), java.net.InetAddress.getByName("127.0.0.1"))
        })
        val publicDns = PublicOnlyDns(object : okhttp3.Dns {
            override fun lookup(hostname: String) = listOf(java.net.InetAddress.getByName("8.8.8.8"))
        })
        try { privateDns.lookup("rebind.example.org"); fail() } catch (e: UnknownHostException) { }
        try { mixedDns.lookup("rebind.example.org"); fail() } catch (e: UnknownHostException) { }
        try { publicDns.lookup("2130706433"); fail() } catch (e: UnknownHostException) { }
        assertEquals(1, publicDns.lookup("api.example.org").size)
    }
}

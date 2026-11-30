package com.hexarhythm

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Dns
import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

/**
 * DNS that refuses to hand out non-public addresses. Because OkHttp connects to exactly the
 * addresses returned here, a hostname cannot resolve to a public address for validation and then
 * to a private one for the connection (DNS rebinding).
 */
class PublicOnlyDns(private val delegate: Dns = Dns.SYSTEM) : Dns {
    override fun lookup(hostname: String): List<InetAddress> {
        val literal = try {
            NetworkSecurity.literalHostAddress(hostname)
        } catch (e: IllegalArgumentException) {
            throw UnknownHostException("Blocked host $hostname")
        }
        val addresses = if (literal != null) listOf(literal) else delegate.lookup(hostname)
        if (addresses.isEmpty() || !addresses.all { NetworkSecurity.isPublicAddress(it) }) {
            throw UnknownHostException("Blocked non-public address for $hostname")
        }
        return addresses
    }
}

class HttpFailure(val code: Int, message: String) : IOException(message)

/** Executes a request, validating the target and every redirect hop, with a hard response-size cap. */
class SecureHttpClient(
    private val client: OkHttpClient,
    private val urlAllowed: (HttpUrl) -> Boolean = { isPublicHttpsUrl(it.toString()) },
    private val maxRedirects: Int = 3
) {
    suspend fun execute(request: Request, maxBytes: Int = ProviderRuntime.MAX_BYTES): String =
        withContext(Dispatchers.IO) { executeBlocking(request, maxBytes) }

    internal fun executeBlocking(initial: Request, maxBytes: Int): String {
        var request = initial
        var redirects = 0
        if (!urlAllowed(request.url)) throw IOException("Blocked request to a non-public or non-HTTPS address")
        while (true) {
            client.newCall(request).execute().use { response ->
                val code = response.code
                if (code in REDIRECT_CODES) {
                    val location = response.header("Location") ?: throw IOException("Redirect without a target")
                    if (++redirects > maxRedirects) throw IOException("Too many redirects")
                    val target = response.request.url.resolve(location) ?: throw IOException("Invalid redirect target")
                    if (!urlAllowed(target)) throw IOException("Redirect to a blocked address")
                    request = redirectRequest(response.request, target, code)
                } else {
                    if (code !in 200..299) throw HttpFailure(code, "Provider responded with HTTP $code")
                    return readLimited(response, maxBytes)
                }
            }
        }
    }

    /**
     * Headers-only reachability check for an audio URL. Redirect hops are validated exactly like
     * [execute]; the body is never read, so a large track is not downloaded.
     */
    suspend fun probe(request: Request): ProbeResult = withContext(Dispatchers.IO) { probeBlocking(request) }

    internal fun probeBlocking(initial: Request): ProbeResult {
        var request = initial
        var redirects = 0
        if (!urlAllowed(request.url)) throw IOException("Blocked request to a non-public or non-HTTPS address")
        while (true) {
            client.newCall(request).execute().use { response ->
                val code = response.code
                if (code in REDIRECT_CODES) {
                    val location = response.header("Location") ?: throw IOException("Redirect without a target")
                    if (++redirects > maxRedirects) throw IOException("Too many redirects")
                    val target = response.request.url.resolve(location) ?: throw IOException("Invalid redirect target")
                    if (!urlAllowed(target)) throw IOException("Redirect to a blocked address")
                    request = redirectRequest(response.request, target, code)
                } else {
                    val rangeTotal = response.header("Content-Range")?.substringAfterLast('/')?.toLongOrNull()
                    val length = rangeTotal ?: if (code == 206) null else response.header("Content-Length")?.toLongOrNull()
                    return ProbeResult(code, response.header("Content-Type"), length)
                }
            }
        }
    }

    private fun readLimited(response: Response, maxBytes: Int): String {
        val body = response.body ?: return ""
        if (body.contentLength() > maxBytes) throw IOException("Provider response is too large")
        val out = ByteArrayOutputStream()
        val chunk = ByteArray(8192)
        body.byteStream().use { input ->
            while (true) {
                val read = input.read(chunk)
                if (read < 0) break
                out.write(chunk, 0, read)
                if (out.size() > maxBytes) throw IOException("Provider response is too large")
            }
        }
        return out.toString("UTF-8")
    }

    companion object {
        private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)

        /** Builds the follow-up request: never leaks credentials to another host. */
        internal fun redirectRequest(previous: Request, target: HttpUrl, code: Int): Request {
            val builder = previous.newBuilder().url(target)
            val sameOrigin = previous.url.host == target.host && previous.url.port == target.port
            val becomesGet = code == 303 || ((code == 301 || code == 302) && previous.method == "POST")
            if (!sameOrigin) {
                if (previous.body != null && !becomesGet) throw IOException("Cross-host redirect of a request with a body")
                builder.headers(
                    Headers.headersOf(
                        "Accept", previous.header("Accept") ?: "application/json",
                        "User-Agent", previous.header("User-Agent") ?: "Hexarhythm"
                    )
                )
            }
            if (becomesGet) builder.method("GET", null).removeHeader("Content-Type")
            return builder.build()
        }
    }
}

object SecureHttp {
    val default: SecureHttpClient by lazy {
        SecureHttpClient(
            OkHttpClient.Builder()
                .dns(PublicOnlyDns())
                .followRedirects(false)
                .followSslRedirects(false)
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(5, TimeUnit.SECONDS)
                .callTimeout(12, TimeUnit.SECONDS)
                .build()
        )
    }

    fun getRequest(url: String, headers: Map<String, String> = emptyMap()): Request {
        val builder = Request.Builder().url(url).header("Accept", "application/json").header("User-Agent", "Hexarhythm")
        headers.forEach { (name, value) -> builder.header(name, value) }
        return builder.build()
    }
}

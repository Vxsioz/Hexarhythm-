package com.hexarhythm

import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress

/** Address and host rules shared by manifest validation and the runtime HTTP client. */
object NetworkSecurity {
    private val dottedQuad = Regex("^(25[0-5]|2[0-4][0-9]|1[0-9]{2}|[1-9]?[0-9])(\\.(25[0-5]|2[0-4][0-9]|1[0-9]{2}|[1-9]?[0-9])){3}$")

    /**
     * Parses an IP literal without ever touching DNS. Returns null if [host] is not a literal.
     * Throws IllegalArgumentException for ambiguous numeric forms (decimal, octal, hex, short
     * dotted) that some stacks interpret as an IPv4 address.
     */
    fun literalHostAddress(host: String): InetAddress? {
        val clean = host.trim().removePrefix("[").removeSuffix("]")
        if (clean.isEmpty()) return null
        if (clean.contains(':')) {
            return try {
                InetAddress.getByName(clean)
            } catch (e: Exception) {
                throw IllegalArgumentException("Invalid IPv6 literal")
            }
        }
        if (clean.matches(Regex("^0[xX][0-9a-fA-F.]+$")) || clean.matches(Regex("^[0-9.]+$"))) {
            if (!dottedQuad.matches(clean)) throw IllegalArgumentException("Ambiguous numeric host")
            return InetAddress.getByName(clean)
        }
        return null
    }

    /** True only for globally routable unicast addresses. */
    fun isPublicAddress(address: InetAddress): Boolean {
        if (address.isAnyLocalAddress || address.isLoopbackAddress || address.isLinkLocalAddress ||
            address.isSiteLocalAddress || address.isMulticastAddress
        ) return false
        val b = address.address.map { it.toInt() and 0xff }
        return when (address) {
            is Inet4Address -> isPublicV4(b[0], b[1], b[2])
            is Inet6Address -> isPublicV6(b)
            else -> false
        }
    }

    private fun isPublicV4(a: Int, b: Int, c: Int): Boolean = when {
        a == 0 -> false                              // "this" network
        a == 10 || a == 127 -> false                 // private and loopback (needed for embedded IPv4)
        a == 172 && b in 16..31 -> false
        a == 192 && b == 168 -> false
        a == 169 && b == 254 -> false
        a == 100 && b in 64..127 -> false            // carrier-grade NAT
        a == 192 && b == 0 && c == 0 -> false        // IETF protocol assignments
        a == 192 && b == 0 && c == 2 -> false        // TEST-NET-1
        a == 198 && b in 18..19 -> false             // benchmarking
        a == 198 && b == 51 && c == 100 -> false     // TEST-NET-2
        a == 203 && b == 0 && c == 113 -> false      // TEST-NET-3
        a >= 224 -> false                            // multicast and reserved (incl. broadcast)
        else -> true
    }

    private fun isPublicV6(b: List<Int>): Boolean {
        if (b.all { it == 0 }) return false
        // IPv4-mapped / compatible forms: judge the embedded IPv4 address.
        if (b.take(10).all { it == 0 } && b[10] == 0xff && b[11] == 0xff) return isPublicV4(b[12], b[13], b[14])
        if (b.take(12).all { it == 0 }) return false                                   // ::a.b.c.d (deprecated)
        if (b[0] == 0 && b[1] == 0x64 && b[2] == 0xff && b[3] == 0x9b && b.subList(4, 12).all { it == 0 }) {
            return isPublicV4(b[12], b[13], b[14])                                     // NAT64
        }
        if (b[0] == 0x20 && b[1] == 0x02) return isPublicV4(b[2], b[3], b[4])         // 6to4
        if ((b[0] and 0xfe) == 0xfc) return false                                      // unique local fc00::/7
        if (b[0] == 0xfe && (b[1] and 0xc0) == 0x80) return false                      // link-local
        if (b[0] == 0xfe && (b[1] and 0xc0) == 0xc0) return false                      // site-local (deprecated)
        if (b[0] == 0x20 && b[1] == 0x01 && b[2] == 0x0d && b[3] == 0xb8) return false // documentation
        if (b[0] == 0x20 && b[1] == 0x01 && b[2] == 0x00 && b[3] == 0x00) return false // Teredo
        if (b[0] == 0x01 && b.subList(1, 8).all { it == 0 }) return false              // discard-only 100::/64
        return true
    }

    /** Host-level policy: names that are obviously local and non-public literals are refused. */
    fun hostIsAcceptable(host: String?): Boolean {
        val name = host?.lowercase()?.trimEnd('.') ?: return false
        if (name.isEmpty()) return false
        if (name == "localhost" || name.endsWith(".localhost") || name.endsWith(".local") ||
            name.endsWith(".internal") || name.endsWith(".lan") || name.endsWith(".home.arpa")
        ) return false
        val literal = try {
            literalHostAddress(name)
        } catch (e: IllegalArgumentException) {
            return false
        }
        return literal == null || isPublicAddress(literal)
    }
}

package com.hexarhythm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress

class NetworkSecurityTest {
    private fun v4(text: String) = InetAddress.getByAddress(text.split('.').map { it.toInt().toByte() }.toByteArray())
    private fun v6(vararg groups: Int): InetAddress {
        val bytes = ByteArray(16)
        groups.forEachIndexed { i, g -> bytes[i * 2] = (g shr 8).toByte(); bytes[i * 2 + 1] = g.toByte() }
        return InetAddress.getByAddress(bytes)
    }

    @Test
    fun publicIpv4AddressesAreAllowed() {
        listOf("8.8.8.8", "1.1.1.1", "93.184.216.34", "172.32.0.1", "172.15.255.255", "100.63.255.255", "100.128.0.1").forEach {
            assertTrue(it, NetworkSecurity.isPublicAddress(v4(it)))
        }
    }

    @Test
    fun nonPublicIpv4RangesAreBlocked() {
        listOf(
            "0.0.0.0", "0.1.2.3", "10.0.0.1", "127.0.0.1", "127.255.255.254", "169.254.169.254",
            "172.16.0.1", "172.31.255.255", "192.168.0.1", "100.64.0.1", "100.127.255.255",
            "192.0.0.5", "192.0.2.10", "198.18.0.1", "198.19.255.255", "198.51.100.7", "203.0.113.9",
            "192.88.99.1", "224.0.0.1", "239.255.255.255", "240.0.0.1", "255.255.255.255"
        ).forEach { assertFalse(it, NetworkSecurity.isPublicAddress(v4(it))) }
    }

    @Test
    fun nonPublicIpv6RangesAreBlocked() {
        assertFalse(NetworkSecurity.isPublicAddress(v6(0, 0, 0, 0, 0, 0, 0, 0)))          // ::
        assertFalse(NetworkSecurity.isPublicAddress(v6(0, 0, 0, 0, 0, 0, 0, 1)))          // ::1
        assertFalse(NetworkSecurity.isPublicAddress(v6(0xfe80, 0, 0, 0, 0, 0, 0, 1)))     // link-local
        assertFalse(NetworkSecurity.isPublicAddress(v6(0xfc00, 0, 0, 0, 0, 0, 0, 1)))     // unique local
        assertFalse(NetworkSecurity.isPublicAddress(v6(0xfd12, 0x3456, 0, 0, 0, 0, 0, 1)))
        assertFalse(NetworkSecurity.isPublicAddress(v6(0xfec0, 0, 0, 0, 0, 0, 0, 1)))     // site-local
        assertFalse(NetworkSecurity.isPublicAddress(v6(0xff02, 0, 0, 0, 0, 0, 0, 1)))     // multicast
        assertFalse(NetworkSecurity.isPublicAddress(v6(0x2001, 0x0db8, 0, 0, 0, 0, 0, 1))) // documentation
        assertFalse(NetworkSecurity.isPublicAddress(v6(0x2001, 0x0000, 0, 0, 0, 0, 0, 1))) // Teredo
        assertFalse(NetworkSecurity.isPublicAddress(v6(0x2001, 0x0020, 0, 0, 0, 0, 0, 1))) // ORCHID v2
        assertFalse(NetworkSecurity.isPublicAddress(v6(0x4000, 0, 0, 0, 0, 0, 0, 1))) // outside global unicast
    }

    @Test
    fun embeddedIpv4InIpv6IsJudgedByTheV4Rules() {
        // ::ffff:127.0.0.1 and ::ffff:10.0.0.1
        assertFalse(NetworkSecurity.isPublicAddress(v6(0, 0, 0, 0, 0, 0xffff, 0x7f00, 0x0001)))
        assertFalse(NetworkSecurity.isPublicAddress(v6(0, 0, 0, 0, 0, 0xffff, 0x0a00, 0x0001)))
        // NAT64 64:ff9b::7f00:1 (127.0.0.1) is blocked, 64:ff9b::808:808 (8.8.8.8) is public
        assertFalse(NetworkSecurity.isPublicAddress(v6(0x64, 0xff9b, 0, 0, 0, 0, 0x7f00, 0x0001)))
        assertTrue(NetworkSecurity.isPublicAddress(v6(0x64, 0xff9b, 0, 0, 0, 0, 0x0808, 0x0808)))
        // 6to4 2002:7f00:0001:: embeds 127.0.0.1
        assertFalse(NetworkSecurity.isPublicAddress(v6(0x2002, 0x7f00, 0x0001, 0, 0, 0, 0, 0)))
    }

    @Test
    fun publicIpv6AddressesAreAllowed() {
        assertTrue(NetworkSecurity.isPublicAddress(v6(0x2606, 0x4700, 0x4700, 0, 0, 0, 0, 0x1111)))
        assertTrue(NetworkSecurity.isPublicAddress(v6(0x2001, 0x4860, 0x4860, 0, 0, 0, 0, 0x8888)))
    }

    @Test
    fun literalsAreParsedWithoutDnsAndRegularNamesAreNotLiterals() {
        assertNotNull(NetworkSecurity.literalHostAddress("8.8.8.8"))
        assertNotNull(NetworkSecurity.literalHostAddress("[::1]"))
        assertNull(NetworkSecurity.literalHostAddress("api.example.org"))
        assertNull(NetworkSecurity.literalHostAddress("abc.def"))
    }

    @Test
    fun ambiguousNumericHostFormsAreRejected() {
        listOf("2130706433", "0x7f.0.0.1", "0x7f000001", "127.1", "0177.0.0.1", "1.2.3", "256.1.1.1").forEach {
            assertFalse(it, NetworkSecurity.hostIsAcceptable(it))
        }
    }

    @Test
    fun hostPolicyBlocksLocalNamesAndPrivateLiterals() {
        listOf(
            "localhost", "LOCALHOST", "app.localhost", "printer.local", "db.internal", "router.lan",
            "127.0.0.1", "10.1.2.3", "192.168.1.1", "[::1]", "[fd00::1]", "[::ffff:127.0.0.1]", "169.254.169.254", ""
        ).forEach { assertFalse(it, NetworkSecurity.hostIsAcceptable(it)) }
        assertFalse(NetworkSecurity.hostIsAcceptable(null))
        listOf("api.example.org", "8.8.8.8", "[2606:4700:4700::1111]", "example.org.").forEach {
            assertTrue(it, NetworkSecurity.hostIsAcceptable(it))
        }
    }

    @Test
    fun urlPolicyRequiresHttpsAndRejectsCredentials() {
        assertTrue(isPublicHttpsUrl("https://cdn.example.org/a.mp3"))
        assertFalse(isPublicHttpsUrl("http://cdn.example.org/a.mp3"))
        assertFalse(isPublicHttpsUrl("https://user:pw@cdn.example.org/a.mp3"))
        assertFalse(isPublicHttpsUrl("https://[::1]/a.mp3"))
        assertFalse(isPublicHttpsUrl("https://2130706433/a.mp3"))
        assertEquals(false, isPublicHttpsUrl("ftp://cdn.example.org/a.mp3"))
    }

    @Test
    fun manifestsWithPrivateIpv6HostsAreRejected() {
        val manifest = ThirdPartyExtensionPackage(
            id = "demo.provider", name = "Demo", version = "1.0.0", description = "", publisher = "Me",
            baseUrl = "https://[fd00::1]/api", searchPath = "search", searchQueryParameter = "q",
            capabilities = setOf(ExtensionCapability.CATALOG_SEARCH), permissions = setOf(ExtensionPermission.NETWORK)
        )
        assertTrue(manifest.validate() != null)
        assertTrue(manifest.copy(baseUrl = "https://2130706433/api").validate() != null)
        assertNull(manifest.copy(baseUrl = "https://[2606:4700:4700::1111]/api").validate())
    }
}

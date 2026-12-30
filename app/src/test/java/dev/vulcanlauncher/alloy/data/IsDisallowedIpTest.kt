package dev.vulcanlauncher.alloy.data

import java.net.InetAddress
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IsDisallowedIpTest {

    private fun ip(address: String): InetAddress = InetAddress.getByName(address)

    // ===== IPv4 blocked ranges =====

    @Test
    fun blocksIpv4ZeroNetwork() {
        assertTrue(isDisallowedIp(ip("0.0.0.0")))
        assertTrue(isDisallowedIp(ip("0.1.2.3")))
        assertTrue(isDisallowedIp(ip("0.255.255.255")))
    }

    @Test
    fun blocksIpv4Private10() {
        assertTrue(isDisallowedIp(ip("10.0.0.0")))
        assertTrue(isDisallowedIp(ip("10.0.0.1")))
        assertTrue(isDisallowedIp(ip("10.255.255.255")))
    }

    @Test
    fun blocksIpv4Cgnat() {
        assertTrue(isDisallowedIp(ip("100.64.0.0")))
        assertTrue(isDisallowedIp(ip("100.64.0.1")))
        assertTrue(isDisallowedIp(ip("100.127.255.255")))
        // Just outside CGNAT range should be allowed
        assertFalse(isDisallowedIp(ip("100.63.255.255")))
        assertFalse(isDisallowedIp(ip("100.128.0.0")))
    }

    @Test
    fun blocksIpv4Loopback() {
        assertTrue(isDisallowedIp(ip("127.0.0.0")))
        assertTrue(isDisallowedIp(ip("127.0.0.1")))
        assertTrue(isDisallowedIp(ip("127.1.2.3")))
        assertTrue(isDisallowedIp(ip("127.255.255.255")))
    }

    @Test
    fun blocksIpv4LinkLocal() {
        assertTrue(isDisallowedIp(ip("169.254.0.0")))
        assertTrue(isDisallowedIp(ip("169.254.169.254"))) // cloud metadata
        assertTrue(isDisallowedIp(ip("169.254.255.255")))
        // Just outside link-local
        assertFalse(isDisallowedIp(ip("169.253.0.1")))
        assertFalse(isDisallowedIp(ip("169.255.0.1")))
    }

    @Test
    fun blocksIpv4Private172() {
        assertTrue(isDisallowedIp(ip("172.16.0.0")))
        assertTrue(isDisallowedIp(ip("172.16.0.1")))
        assertTrue(isDisallowedIp(ip("172.31.255.255")))
        // Just outside 172.16/12
        assertFalse(isDisallowedIp(ip("172.15.255.255")))
        assertFalse(isDisallowedIp(ip("172.32.0.0")))
    }

    @Test
    fun blocksIpv4IetfProtocolAssignments() {
        assertTrue(isDisallowedIp(ip("192.0.0.0")))
        assertTrue(isDisallowedIp(ip("192.0.0.1")))
        assertTrue(isDisallowedIp(ip("192.0.0.255")))
        // 192.0.1.x and 192.0.2.x are NOT in 192.0.0.0/24
        assertFalse(isDisallowedIp(ip("192.0.1.1")))
        assertFalse(isDisallowedIp(ip("192.0.2.1")))
    }

    @Test
    fun blocksIpv4Private192168() {
        assertTrue(isDisallowedIp(ip("192.168.0.0")))
        assertTrue(isDisallowedIp(ip("192.168.1.1")))
        assertTrue(isDisallowedIp(ip("192.168.255.255")))
        // Just outside
        assertFalse(isDisallowedIp(ip("192.167.255.255")))
        assertFalse(isDisallowedIp(ip("192.169.0.0")))
    }

    @Test
    fun blocksIpv4Benchmark() {
        assertTrue(isDisallowedIp(ip("198.18.0.0")))
        assertTrue(isDisallowedIp(ip("198.18.0.1")))
        assertTrue(isDisallowedIp(ip("198.19.255.255")))
        // Just outside 198.18/15
        assertFalse(isDisallowedIp(ip("198.17.255.255")))
        assertFalse(isDisallowedIp(ip("198.20.0.0")))
    }

    @Test
    fun blocksIpv4Multicast() {
        assertTrue(isDisallowedIp(ip("224.0.0.0")))
        assertTrue(isDisallowedIp(ip("224.0.0.1")))
        assertTrue(isDisallowedIp(ip("239.255.255.255")))
        // Just outside multicast
        assertFalse(isDisallowedIp(ip("223.255.255.255")))
    }

    @Test
    fun blocksIpv4Reserved() {
        assertTrue(isDisallowedIp(ip("240.0.0.0")))
        assertTrue(isDisallowedIp(ip("250.1.2.3")))
        assertTrue(isDisallowedIp(ip("255.255.255.255")))
    }

    @Test
    fun allowsPublicIpv4() {
        assertFalse(isDisallowedIp(ip("8.8.8.8")))
        assertFalse(isDisallowedIp(ip("1.1.1.1")))
        assertFalse(isDisallowedIp(ip("142.250.80.46"))) // Google
        assertFalse(isDisallowedIp(ip("13.107.42.14"))) // Microsoft
        assertFalse(isDisallowedIp(ip("104.16.0.1"))) // Cloudflare
    }

    // ===== IPv6 blocked ranges =====

    @Test
    fun blocksIpv6Loopback() {
        assertTrue(isDisallowedIp(ip("::1")))
    }

    @Test
    fun blocksIpv6Unspecified() {
        assertTrue(isDisallowedIp(ip("::")))
    }

    @Test
    fun blocksIpv6Multicast() {
        assertTrue(isDisallowedIp(ip("ff00::")))
        assertTrue(isDisallowedIp(ip("ff02::1")))
        assertTrue(isDisallowedIp(ip("ff05::1:3")))
        assertTrue(isDisallowedIp(ip("ffff:ffff:ffff:ffff:ffff:ffff:ffff:ffff")))
    }

    @Test
    fun blocksIpv6LinkLocal() {
        assertTrue(isDisallowedIp(ip("fe80::")))
        assertTrue(isDisallowedIp(ip("fe80::1")))
        assertTrue(isDisallowedIp(ip("fe80::ffff:ffff:ffff:ffff")))
        assertTrue(isDisallowedIp(ip("febf:ffff:ffff:ffff:ffff:ffff:ffff:ffff")))
    }

    @Test
    fun blocksIpv6Ula() {
        assertTrue(isDisallowedIp(ip("fc00::")))
        assertTrue(isDisallowedIp(ip("fc00::1")))
        assertTrue(isDisallowedIp(ip("fd00::")))
        assertTrue(isDisallowedIp(ip("fdff:ffff:ffff:ffff:ffff:ffff:ffff:ffff")))
        // Just outside fc00::/7
        assertFalse(isDisallowedIp(ip("fbff:ffff:ffff:ffff:ffff:ffff:ffff:ffff")))
        assertFalse(isDisallowedIp(ip("fe00::")))
    }

    @Test
    fun blocksIpv6DeprecatedSiteLocal() {
        assertTrue(isDisallowedIp(ip("fec0::")))
        assertTrue(isDisallowedIp(ip("fec0::1")))
        assertTrue(isDisallowedIp(ip("feff:ffff:ffff:ffff:ffff:ffff:ffff:ffff")))
    }

    @Test
    fun blocksIpv4MappedIpv6WithPrivateEmbedded() {
        // ::ffff:10.0.0.1 — embedded private IPv4
        assertTrue(isDisallowedIp(ip("::ffff:10.0.0.1")))
        // ::ffff:192.168.1.1 — embedded private IPv4
        assertTrue(isDisallowedIp(ip("::ffff:192.168.1.1")))
        // ::ffff:127.0.0.1 — embedded loopback
        assertTrue(isDisallowedIp(ip("::ffff:127.0.0.1")))
        // ::ffff:169.254.169.254 — embedded link-local (cloud metadata)
        assertTrue(isDisallowedIp(ip("::ffff:169.254.169.254")))
        // ::ffff:0.0.0.0 — embedded zero network
        assertTrue(isDisallowedIp(ip("::ffff:0.0.0.0")))
    }

    @Test
    fun allowsIpv4MappedIpv6WithPublicEmbedded() {
        // ::ffff:8.8.8.8 — embedded public IPv4 should be allowed
        assertFalse(isDisallowedIp(ip("::ffff:8.8.8.8")))
        assertFalse(isDisallowedIp(ip("::ffff:1.1.1.1")))
    }

    @Test
    fun blocksIpv4CompatibleNat64SixToFourAndTeredo() {
        // IPv4-compatible IPv6 (deprecated ::/96)
        assertTrue(isDisallowedIp(ip("::127.0.0.1")))
        assertTrue(isDisallowedIp(ip("::10.0.0.1")))
        assertTrue(isDisallowedIp(ip("::169.254.169.254")))
        assertFalse(isDisallowedIp(ip("::8.8.8.8")))
        // NAT64 well-known prefix 64:ff9b::/96
        assertTrue(isDisallowedIp(ip("64:ff9b::127.0.0.1")))
        assertTrue(isDisallowedIp(ip("64:ff9b::10.0.0.5")))
        assertTrue(isDisallowedIp(ip("64:ff9b::169.254.169.254")))
        assertFalse(isDisallowedIp(ip("64:ff9b::8.8.8.8")))
        // NAT64 local-use prefix 64:ff9b:1::/48 (always private)
        assertTrue(isDisallowedIp(ip("64:ff9b:1::1")))
        assertTrue(isDisallowedIp(ip("64:ff9b:1::8.8.8.8")))
        // 6to4 2002::/16
        assertTrue(isDisallowedIp(ip("2002:7f00:0001::"))) // 127.0.0.1
        assertTrue(isDisallowedIp(ip("2002:c0a8:0101::"))) // 192.168.1.1
        assertTrue(isDisallowedIp(ip("2002:a9fe:a9fe::"))) // 169.254.169.254
        assertFalse(isDisallowedIp(ip("2002:0808:0808::"))) // 8.8.8.8
        // Teredo 2001:0000::/32
        assertTrue(isDisallowedIp(ip("2001:0000::1")))
    }

    @Test
    fun lanGuardAllowsPrivateButBlocksLoopbackLinkLocalAndEmbedded() {
        assertFalse(isDisallowedLanIp(ip("192.168.1.50")))
        assertFalse(isDisallowedLanIp(ip("10.0.0.5")))
        assertFalse(isDisallowedLanIp(ip("172.16.0.10")))
        assertFalse(isDisallowedLanIp(ip("fd00::1")))
        assertTrue(isDisallowedLanIp(ip("127.0.0.1")))
        assertTrue(isDisallowedLanIp(ip("127.0.0.2")))
        assertTrue(isDisallowedLanIp(ip("169.254.169.254")))
        assertTrue(isDisallowedLanIp(ip("0.0.0.0")))
        assertTrue(isDisallowedLanIp(ip("224.0.0.1")))
        assertTrue(isDisallowedLanIp(ip("::1")))
        assertTrue(isDisallowedLanIp(ip("::")))
        assertTrue(isDisallowedLanIp(ip("fe80::1")))
        assertTrue(isDisallowedLanIp(ip("ff02::1")))
        assertTrue(isDisallowedLanIp(ip("::ffff:127.0.0.1")))
        assertTrue(isDisallowedLanIp(ip("::ffff:169.254.169.254")))
        assertTrue(isDisallowedLanIp(ip("::127.0.0.1")))
        assertTrue(isDisallowedLanIp(ip("64:ff9b::169.254.169.254")))
        assertTrue(isDisallowedLanIp(ip("2002:7f00:0001::")))
        assertTrue(isDisallowedLanIp(ip("2001:0000::1")))
    }

    @Test
    fun allowsPublicIpv6() {
        assertFalse(isDisallowedIp(ip("2001:4860:4860::8888"))) // Google DNS
        assertFalse(isDisallowedIp(ip("2606:4700:4700::1111"))) // Cloudflare DNS
        assertFalse(isDisallowedIp(ip("2001:db8::1"))) // Documentation prefix (technically public range)
    }

    // ===== Edge cases =====

    @Test
    fun blocksIpv4Broadcast() {
        assertTrue(isDisallowedIp(ip("255.255.255.255")))
    }

    @Test
    fun allowsIpv4JustOutsidePrivateRanges() {
        // Edge of 10/8
        assertFalse(isDisallowedIp(ip("9.255.255.255")))
        assertFalse(isDisallowedIp(ip("11.0.0.0")))
        // Edge of 172.16/12
        assertFalse(isDisallowedIp(ip("172.15.0.1")))
        assertFalse(isDisallowedIp(ip("172.32.0.1")))
        // Edge of 192.168/16
        assertFalse(isDisallowedIp(ip("192.167.0.1")))
        assertFalse(isDisallowedIp(ip("192.169.0.1")))
    }

    // ===== Plain HTTP for Local LAN connections =====

    @Test
    fun privateLanIpAcceptsHomeNetworkAddresses() {
        assertTrue(isPrivateLanIp(ip("192.168.1.50")))
        assertTrue(isPrivateLanIp(ip("10.0.0.5")))
        assertTrue(isPrivateLanIp(ip("172.16.0.10")))
        assertTrue(isPrivateLanIp(ip("100.101.102.103"))) // CGNAT / Tailscale
        assertTrue(isPrivateLanIp(ip("fd00::1")))
    }

    @Test
    fun privateLanIpRejectsPublicLoopbackAndLinkLocal() {
        assertFalse(isPrivateLanIp(ip("8.8.8.8")))
        assertFalse(isPrivateLanIp(ip("2606:4700:4700::1111")))
        assertFalse(isPrivateLanIp(ip("127.0.0.1")))
        assertFalse(isPrivateLanIp(ip("::1")))
        assertFalse(isPrivateLanIp(ip("169.254.169.254")))
        assertFalse(isPrivateLanIp(ip("0.0.0.0")))
        assertFalse(isPrivateLanIp(ip("224.0.0.1")))
    }
}

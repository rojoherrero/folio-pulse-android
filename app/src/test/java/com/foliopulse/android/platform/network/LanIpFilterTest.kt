package com.foliopulse.android.platform.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress

class LanIpFilterTest {

    @Test
    fun allowsPrivateRfc1918LinkLocalAndIpv6UlaAddresses() {
        val allowed = listOf(
            "10.0.0.1",
            "10.255.255.254",
            "172.16.0.1",
            "172.31.255.254",
            "192.168.0.1",
            "192.168.1.42",
            "169.254.10.20",
            "fd12:3456:789a::1",
            "fc00::42",
            "fe80::1",
            "fe80::1%wlan0",
        )
        for (ip in allowed) {
            assertTrue("Expected LAN IP to be allowed: $ip", LanIpFilter.isAllowedLanIpLiteral(ip))
        }
    }

    @Test
    fun rejectsPublicLoopbackMulticastAndHostnames() {
        val rejected = listOf(
            "",
            "example.com",
            "localhost",
            "127.0.0.1",
            "::1",
            "0.0.0.0",
            "::",
            "8.8.8.8",
            "1.1.1.1",
            "172.15.255.255",
            "172.32.0.1",
            "192.0.2.10", // RFC 5737 TEST-NET-1 (non-RFC1918)
            "224.0.0.251",
            "2001:4860:4860::8888",
            "ff02::fb",
            "999.168.1.1",
        )
        for (ip in rejected) {
            assertFalse("Expected IP/host to be rejected: $ip", LanIpFilter.isAllowedLanIpLiteral(ip))
        }
    }

    @Test
    fun selectsPreferredLanIpsInDeterministicPriorityOrder() {
        val candidates = listOf(
            InetAddress.getByName("8.8.8.8"),
            InetAddress.getByName("127.0.0.1"),
            InetAddress.getByName("fe80::1"),
            InetAddress.getByName("fd00::10"),
            InetAddress.getByName("169.254.1.5"),
            InetAddress.getByName("192.168.1.42"),
            InetAddress.getByName("10.0.0.5"),
        )
        val selected = LanIpFilter.selectPreferredLanIps(candidates)
        assertEquals(
            listOf("10.0.0.5", "192.168.1.42", "169.254.1.5", "fd00:0:0:0:0:0:0:10", "fe80:0:0:0:0:0:0:1"),
            selected,
        )
    }
}

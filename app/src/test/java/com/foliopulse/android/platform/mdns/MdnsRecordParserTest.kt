package com.foliopulse.android.platform.mdns

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.net.InetAddress
import java.nio.charset.StandardCharsets

class MdnsRecordParserTest {

    @Test
    fun buildsDevicePrefixAndTxtAttributesMatchingDesktopProtocol() {
        val deviceId = "550E8400-e29b-41d4-a716-446655440000"
        assertEquals("550e8400e29b", MdnsRecordParser.deviceIdPrefix(deviceId))
        assertEquals("foliopulse-550e8400e29b", MdnsRecordParser.buildServiceInstanceName(deviceId))

        val attrs = MdnsRecordParser.buildTxtAttributes(deviceId, "  My\nLinux\tDesktop 123456789012345678901234567890  ")
        assertEquals("1", attrs["v"])
        assertEquals("550e8400e29b", attrs["id"])
        assertEquals(32, attrs["name"]!!.length)
        assertEquals("Folio Pulse", MdnsRecordParser.sanitizeMdnsName("   \n\t "))
    }

    @Test
    fun parsesValidDesktopPeerAndFiltersSelfNonLanAndBadVersion() {
        val validAttrs = mapOf(
            "v" to "1".toByteArray(StandardCharsets.UTF_8),
            "id" to "aabbccddeeff".toByteArray(StandardCharsets.UTF_8),
            "name" to "Workstation".toByteArray(StandardCharsets.UTF_8),
        )
        val addresses = listOf(
            InetAddress.getByName("8.8.8.8"),
            InetAddress.getByName("192.168.1.50"),
        )

        val peer = MdnsRecordParser.parseResolvedService(
            serviceName = "foliopulse-aabbccddeeff",
            rawAttributes = validAttrs,
            addresses = addresses,
            port = 47832,
            ownDeviceIdPrefix = "112233445566",
        )
        assertNotNull(peer)
        assertEquals("aabbccddeeff", peer!!.idPrefix)
        assertEquals("Workstation", peer.deviceName)
        assertEquals("192.168.1.50", peer.ip)
        assertEquals(47832, peer.port)

        // Self-advertisement must be ignored.
        assertNull(
            MdnsRecordParser.parseResolvedService(
                serviceName = "foliopulse-aabbccddeeff",
                rawAttributes = validAttrs,
                addresses = addresses,
                port = 47832,
                ownDeviceIdPrefix = "aabbccddeeff",
            ),
        )

        // Non-LAN addresses only must be rejected.
        assertNull(
            MdnsRecordParser.parseResolvedService(
                serviceName = "foliopulse-aabbccddeeff",
                rawAttributes = validAttrs,
                addresses = listOf(InetAddress.getByName("8.8.8.8")),
                port = 47832,
                ownDeviceIdPrefix = "112233445566",
            ),
        )

        // Wrong protocol version or port 0 must be rejected.
        val wrongVersion = validAttrs + ("v" to "2".toByteArray(StandardCharsets.UTF_8))
        assertNull(
            MdnsRecordParser.parseResolvedService(
                serviceName = "foliopulse-aabbccddeeff",
                rawAttributes = wrongVersion,
                addresses = addresses,
                port = 47832,
                ownDeviceIdPrefix = "112233445566",
            ),
        )
        assertNull(
            MdnsRecordParser.parseResolvedService(
                serviceName = "foliopulse-aabbccddeeff",
                rawAttributes = validAttrs,
                addresses = addresses,
                port = 0,
                ownDeviceIdPrefix = "112233445566",
            ),
        )
    }
}

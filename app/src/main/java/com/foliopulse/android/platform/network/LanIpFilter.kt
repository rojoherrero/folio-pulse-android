package com.foliopulse.android.platform.network

import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress

/**
 * Pure private-LAN IP filter mirroring `folio-pulse-core/src/sync/lan_guard.rs`
 * (`LanPolicy::StrictLanOnly`):
 * - Allows IPv4 RFC 1918 (`10/8`, `172.16/12`, `192.168/16`) & link-local (`169.254/16`)
 * - Allows IPv6 ULA (`fc00::/7`) & link-local (`fe80::/10`)
 * - Rejects loopback, multicast, unspecified, documentation, and all public/WAN IPs.
 */
object LanIpFilter {

    fun isAllowedLanAddress(address: InetAddress): Boolean {
        if (address.isLoopbackAddress || address.isAnyLocalAddress || address.isMulticastAddress) {
            return false
        }
        return when (address) {
            is Inet4Address -> isAllowedIpv4(address.address)
            is Inet6Address -> isAllowedIpv6(address.address)
            else -> false
        }
    }

    fun isAllowedLanIpLiteral(raw: String): Boolean {
        val cleaned = stripIpv6Zone(raw.trim())
        if (cleaned.isEmpty() || !looksLikeIpLiteral(cleaned)) {
            return false
        }
        return try {
            isAllowedLanAddress(InetAddress.getByName(cleaned))
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Returns allowed private LAN IP literals sorted by preference:
     * 1) RFC 1918 IPv4, 2) IPv4 link-local, 3) IPv6 ULA, 4) IPv6 link-local.
     */
    fun selectPreferredLanIps(addresses: Iterable<InetAddress>): List<String> =
        addresses
            .filter(::isAllowedLanAddress)
            .sortedWith(compareBy(::addressPriority, { normalizeLiteral(it) }))
            .map(::normalizeLiteral)
            .distinct()

    fun normalizeLiteral(address: InetAddress): String =
        stripIpv6Zone(address.hostAddress.orEmpty())

    private fun stripIpv6Zone(ip: String): String = ip.substringBefore('%')

    private fun addressPriority(address: InetAddress): Int = when (address) {
        is Inet4Address -> if (isRfc1918Ipv4(address.address)) 0 else 1
        is Inet6Address -> if (isIpv6Ula(address.address)) 2 else 3
        else -> 4
    }

    private fun isAllowedIpv4(octets: ByteArray): Boolean =
        octets.size == 4 && (isRfc1918Ipv4(octets) || isIpv4LinkLocal(octets))

    private fun isRfc1918Ipv4(octets: ByteArray): Boolean {
        val b0 = octets[0].toInt() and 0xFF
        val b1 = octets[1].toInt() and 0xFF
        return b0 == 10 || (b0 == 172 && b1 in 16..31) || (b0 == 192 && b1 == 168)
    }

    private fun isIpv4LinkLocal(octets: ByteArray): Boolean {
        val b0 = octets[0].toInt() and 0xFF
        val b1 = octets[1].toInt() and 0xFF
        return b0 == 169 && b1 == 254
    }

    private fun isAllowedIpv6(bytes: ByteArray): Boolean =
        bytes.size == 16 && (isIpv6Ula(bytes) || isIpv6LinkLocal(bytes))

    private fun isIpv6Ula(bytes: ByteArray): Boolean =
        (bytes[0].toInt() and 0xFE) == 0xFC

    private fun isIpv6LinkLocal(bytes: ByteArray): Boolean =
        (bytes[0].toInt() and 0xFF) == 0xFE && (bytes[1].toInt() and 0xC0) == 0x80

    private fun looksLikeIpLiteral(candidate: String): Boolean {
        // Prevent accidental DNS resolution inside InetAddress.getByName().
        if (candidate.contains(':')) {
            return candidate.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' || it == ':' || it == '.' }
        }
        val parts = candidate.split('.')
        if (parts.size != 4) return false
        return parts.all { part ->
            part.isNotEmpty() && part.length <= 3 && part.all(Char::isDigit) && (part.toIntOrNull() ?: 256) in 0..255
        }
    }
}

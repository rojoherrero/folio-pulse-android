package com.foliopulse.android.platform.mdns

import com.foliopulse.android.platform.network.LanIpFilter
import java.net.InetAddress
import java.nio.charset.StandardCharsets

data class DiscoveredLanPeer(
    val serviceName: String,
    val idPrefix: String,
    val deviceName: String,
    val ip: String,
    val port: Int,
)

/**
 * Pure mDNS TXT & service parser matching `folio-pulse-desktop/src/sync_runtime/mdns.rs`.
 */
object MdnsRecordParser {
    const val SERVICE_TYPE: String = "_foliopulse._tcp."
    const val PROTOCOL_VERSION: String = "1"
    const val MAX_DEVICE_NAME_LEN: Int = 32

    fun deviceIdPrefix(deviceId: String): String =
        deviceId
            .filter { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
            .take(12)
            .lowercase()

    fun sanitizeMdnsName(name: String): String {
        val cleaned = name
            .filter { !it.isISOControl() }
            .trim()
            .take(MAX_DEVICE_NAME_LEN)
        return cleaned.ifEmpty { "Folio Pulse" }
    }

    fun buildServiceInstanceName(deviceId: String): String =
        "foliopulse-${deviceIdPrefix(deviceId)}"

    fun buildTxtAttributes(deviceId: String, deviceName: String): Map<String, String> = mapOf(
        "v" to PROTOCOL_VERSION,
        "id" to deviceIdPrefix(deviceId),
        "name" to sanitizeMdnsName(deviceName),
    )

    fun parseResolvedService(
        serviceName: String,
        rawAttributes: Map<String, ByteArray?>,
        addresses: Iterable<InetAddress>,
        port: Int,
        ownDeviceIdPrefix: String,
    ): DiscoveredLanPeer? {
        if (port !in 1..65535) return null

        val attrs = rawAttributes.mapValues { (_, bytes) ->
            bytes?.toString(StandardCharsets.UTF_8)?.trim().orEmpty()
        }
        if (attrs["v"] != PROTOCOL_VERSION) return null

        val idPrefix = attrs["id"].orEmpty().lowercase()
        if (idPrefix.isEmpty() || idPrefix == ownDeviceIdPrefix.lowercase()) {
            return null
        }

        val lanIp = LanIpFilter.selectPreferredLanIps(addresses).firstOrNull() ?: return null
        val deviceName = attrs["name"]
            .orEmpty()
            .filter { !it.isISOControl() }
            .trim()
            .ifEmpty { "Folio Pulse Peer" }

        return DiscoveredLanPeer(
            serviceName = serviceName,
            idPrefix = idPrefix,
            deviceName = deviceName,
            ip = lanIp,
            port = port,
        )
    }
}

package com.foliopulse.android.platform.qr

import com.foliopulse.android.platform.network.LanIpFilter
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

data class ParsedPairingPreview(
    val rawUri: String,
    val deviceId: String,
    val deviceName: String,
    val port: Int,
    val lanIps: List<String>,
)

sealed interface QrPairingParseResult {
    data class Valid(val preview: ParsedPairingPreview) : QrPairingParseResult
    data class Invalid(val reason: String) : QrPairingParseResult
}

/**
 * Pure pre-filter for `foliopulse://pair?...` QR payloads mirroring
 * `folio-pulse-core/src/sync/pairing.rs`. Gives immediate user feedback in the
 * scanner UI before delegating cryptographic & LAN handshake verification to Rust.
 */
object QrPairingParser {
    private const val PREFIX = "foliopulse://pair?"
    private const val SUPPORTED_VERSION = 1
    private const val FINGERPRINT_HEX_LEN = 64
    private const val MIN_TOKEN_LEN = 32

    fun parse(rawContent: String): QrPairingParseResult {
        val trimmed = rawContent.trim()
        if (!trimmed.startsWith(PREFIX)) {
            return QrPairingParseResult.Invalid("Not a Folio Pulse pairing QR code")
        }
        val query = trimmed.removePrefix(PREFIX)
        val params = parseQueryParams(query)
            ?: return QrPairingParseResult.Invalid("Malformed percent-encoding in pairing QR")

        val version = params["v"]?.toIntOrNull()
            ?: return QrPairingParseResult.Invalid("Missing protocol version")
        if (version != SUPPORTED_VERSION) {
            return QrPairingParseResult.Invalid("Unsupported pairing protocol v$version")
        }

        val deviceId = params["id"]?.takeIf { it.isNotBlank() }
            ?: return QrPairingParseResult.Invalid("Missing desktop device ID")

        val fingerprint = params["fp"]?.lowercase()
        if (fingerprint == null ||
            fingerprint.length != FINGERPRINT_HEX_LEN ||
            !fingerprint.all { it in '0'..'9' || it in 'a'..'f' }
        ) {
            return QrPairingParseResult.Invalid("Invalid desktop certificate fingerprint")
        }

        val token = params["tok"]
        if (token == null || token.length < MIN_TOKEN_LEN) {
            return QrPairingParseResult.Invalid("Invalid or missing pairing token")
        }

        val port = params["port"]?.toIntOrNull()
        if (port == null || port !in 1..65535) {
            return QrPairingParseResult.Invalid("Invalid LAN sync port")
        }

        val rawIps = params["ips"]
            ?.split(',')
            ?.map(String::trim)
            ?.filter(String::isNotEmpty)
            .orEmpty()
        if (rawIps.isEmpty()) {
            return QrPairingParseResult.Invalid("Pairing QR contains no LAN IP addresses")
        }
        if (rawIps.any { !LanIpFilter.isAllowedLanIpLiteral(it) }) {
            return QrPairingParseResult.Invalid("Pairing QR contains a non-LAN IP address")
        }

        val deviceName = params["name"]?.trim()?.ifEmpty { "Desktop" } ?: "Desktop"
        return QrPairingParseResult.Valid(
            ParsedPairingPreview(
                rawUri = trimmed,
                deviceId = deviceId,
                deviceName = deviceName,
                port = port,
                lanIps = rawIps,
            ),
        )
    }

    private fun parseQueryParams(query: String): Map<String, String>? {
        val result = LinkedHashMap<String, String>()
        for (segment in query.split('&')) {
            val eqIdx = segment.indexOf('=')
            if (eqIdx <= 0) continue
            val key = segment.substring(0, eqIdx)
            val rawValue = segment.substring(eqIdx + 1)
            val decoded = try {
                // Preserve '+' literally (Rust percent_encode encodes spaces as %20).
                URLDecoder.decode(rawValue.replace("+", "%2B"), StandardCharsets.UTF_8.name())
            } catch (_: IllegalArgumentException) {
                return null
            }
            result[key] = decoded
        }
        return result
    }
}

package com.foliopulse.android.data.core

import uniffi.folio_pulse_uniffi.FolioPulseException

/**
 * Domain-level exception hierarchy decoupled from generated UniFFI types so
 * ViewModels and repositories never catch raw JNI/FFI exceptions directly.
 */
sealed class FolioCoreException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause) {
    class Storage(detail: String, cause: Throwable? = null) :
        FolioCoreException("Storage error: $detail", cause)

    class Validation(detail: String, cause: Throwable? = null) :
        FolioCoreException(detail, cause)

    class NotFound(detail: String, cause: Throwable? = null) :
        FolioCoreException(detail, cause)

    class MarketData(detail: String, cause: Throwable? = null) :
        FolioCoreException("Market data error: $detail", cause)

    class LanPolicy(val ip: String, val reason: String, cause: Throwable? = null) :
        FolioCoreException("LAN-only policy rejected $ip: $reason", cause)

    class Pairing(detail: String, cause: Throwable? = null) :
        FolioCoreException("Pairing error: $detail", cause)

    class UnauthorizedPeer(detail: String, cause: Throwable? = null) :
        FolioCoreException("Unauthorized peer: $detail", cause)

    class Sync(detail: String, cause: Throwable? = null) :
        FolioCoreException("Sync error: $detail", cause)

    class Internal(detail: String, cause: Throwable? = null) :
        FolioCoreException("Internal error: $detail", cause)
}

fun FolioPulseException.toCoreException(): FolioCoreException = when (this) {
    is FolioPulseException.Storage -> FolioCoreException.Storage(detail, this)
    is FolioPulseException.Validation -> FolioCoreException.Validation(detail, this)
    is FolioPulseException.NotFound -> FolioCoreException.NotFound(detail, this)
    is FolioPulseException.MarketData -> FolioCoreException.MarketData(detail, this)
    is FolioPulseException.LanPolicy -> FolioCoreException.LanPolicy(ip, reason, this)
    is FolioPulseException.Pairing -> FolioCoreException.Pairing(detail, this)
    is FolioPulseException.UnauthorizedPeer -> FolioCoreException.UnauthorizedPeer(detail, this)
    is FolioPulseException.Sync -> FolioCoreException.Sync(detail, this)
    is FolioPulseException.Internal -> FolioCoreException.Internal(detail, this)
}

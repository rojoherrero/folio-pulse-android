package com.foliopulse.android.platform.network

import kotlinx.coroutines.flow.Flow

enum class WifiUnavailableReason {
    NO_WIFI_TRANSPORT,
    NO_PRIVATE_LAN_IP,
}

sealed interface WifiLanState {
    data class Available(
        val primaryLanIp: String,
        val allLanIps: List<String>,
    ) : WifiLanState

    data class Unavailable(
        val reason: WifiUnavailableReason,
    ) : WifiLanState
}

class WifiGuardException(
    val reason: WifiUnavailableReason,
    message: String,
) : Exception(message)

/**
 * OS-level Wi-Fi transport guard ensuring LAN discovery, pairing, and sync
 * never attempt to run over cellular or public WAN networks.
 */
interface WifiLanGuard {
    fun currentWifiState(): WifiLanState

    fun observeWifiState(): Flow<WifiLanState>

    /**
     * Returns the preferred private LAN IP on active Wi-Fi, or throws [WifiGuardException].
     */
    fun requireWifiLanIp(): String = when (val state = currentWifiState()) {
        is WifiLanState.Available -> state.primaryLanIp
        is WifiLanState.Unavailable -> throw WifiGuardException(
            reason = state.reason,
            message = when (state.reason) {
                WifiUnavailableReason.NO_WIFI_TRANSPORT ->
                    "Home Wi-Fi connection required for LAN sync (cellular sync is blocked)"
                WifiUnavailableReason.NO_PRIVATE_LAN_IP ->
                    "Connected Wi-Fi network has no private LAN IP address"
            },
        )
    }
}

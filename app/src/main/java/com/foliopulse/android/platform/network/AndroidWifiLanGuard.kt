package com.foliopulse.android.platform.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Android [ConnectivityManager] implementation of [WifiLanGuard].
 *
 * Requires [NetworkCapabilities.TRANSPORT_WIFI] and extracts a private LAN IP from
 * the Wi-Fi network's [LinkProperties]. Supports split-tunnel VPN setups by checking
 * underlying Wi-Fi networks when a VPN is active while Rust's `LanGuard` independently
 * enforces RFC 1918 / ULA / link-local addresses.
 */
class AndroidWifiLanGuard(
    context: Context,
) : WifiLanGuard {

    private val connectivityManager: ConnectivityManager =
        context.applicationContext.getSystemService(ConnectivityManager::class.java)

    override fun currentWifiState(): WifiLanState {
        val activeNetwork = connectivityManager.activeNetwork
        val activeCaps = activeNetwork?.let(connectivityManager::getNetworkCapabilities)

        // Fast path: active default network is direct Wi-Fi (no VPN wrapper).
        if (activeNetwork != null && activeCaps != null &&
            activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
            !activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        ) {
            return extractLanState(activeNetwork)
        }

        // Split-tunnel VPN path: inspect active network's LinkProperties or fall back to
        // a direct Wi-Fi network if available on the device.
        if (activeNetwork != null && activeCaps != null &&
            activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        ) {
            val fromActive = extractLanState(activeNetwork)
            if (fromActive is WifiLanState.Available) {
                return fromActive
            }
        }

        @Suppress("DEPRECATION")
        val wifiNetworks = connectivityManager.allNetworks.filter { network ->
            val caps = connectivityManager.getNetworkCapabilities(network)
            caps != null &&
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
                !caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        }

        if (wifiNetworks.isEmpty()) {
            return if (activeCaps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) {
                WifiLanState.Unavailable(WifiUnavailableReason.NO_PRIVATE_LAN_IP)
            } else {
                WifiLanState.Unavailable(WifiUnavailableReason.NO_WIFI_TRANSPORT)
            }
        }

        for (network in wifiNetworks) {
            val state = extractLanState(network)
            if (state is WifiLanState.Available) {
                return state
            }
        }
        return WifiLanState.Unavailable(WifiUnavailableReason.NO_PRIVATE_LAN_IP)
    }

    override fun observeWifiState(): Flow<WifiLanState> = callbackFlow {
        trySend(currentWifiState())

        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(currentWifiState())
            }

            override fun onLost(network: Network) {
                trySend(currentWifiState())
            }

            override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
                trySend(currentWifiState())
            }

            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                trySend(currentWifiState())
            }
        }

        connectivityManager.registerNetworkCallback(request, callback)
        awaitClose {
            runCatching { connectivityManager.unregisterNetworkCallback(callback) }
        }
    }.distinctUntilChanged()

    private fun extractLanState(network: Network): WifiLanState {
        val linkProperties = connectivityManager.getLinkProperties(network)
            ?: return WifiLanState.Unavailable(WifiUnavailableReason.NO_PRIVATE_LAN_IP)
        val lanIps = LanIpFilter.selectPreferredLanIps(
            linkProperties.linkAddresses.map { it.address },
        )
        return if (lanIps.isNotEmpty()) {
            WifiLanState.Available(primaryLanIp = lanIps.first(), allLanIps = lanIps)
        } else {
            WifiLanState.Unavailable(WifiUnavailableReason.NO_PRIVATE_LAN_IP)
        }
    }
}

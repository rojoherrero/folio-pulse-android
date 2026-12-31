package com.foliopulse.android.platform.mdns

import kotlinx.coroutines.flow.Flow

sealed interface LanDiscoveryEvent {
    data class PeerResolved(val peer: DiscoveredLanPeer) : LanDiscoveryEvent
    data class PeerLost(val serviceName: String) : LanDiscoveryEvent
    data class Error(val message: String) : LanDiscoveryEvent
}

/**
 * Foreground home Wi-Fi mDNS service discovery & optional advertisement port.
 */
interface LanDiscoveryService {
    /**
     * Browses `_foliopulse._tcp.` while collected. Callers must collect only while
     * foregrounded; cancellation immediately stops discovery and releases `MulticastLock`.
     */
    fun discoverPeers(localDeviceId: String): Flow<LanDiscoveryEvent>

    /**
     * Advertises this Android device on `_foliopulse._tcp.` while foregrounded on Wi-Fi.
     * Closing the returned handle unregisters the service immediately.
     */
    fun startAdvertising(deviceId: String, deviceName: String, port: Int): AutoCloseable
}

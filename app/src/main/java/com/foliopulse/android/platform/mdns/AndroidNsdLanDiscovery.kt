package com.foliopulse.android.platform.mdns

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import androidx.annotation.RequiresApi
import com.foliopulse.android.platform.network.WifiGuardException
import com.foliopulse.android.platform.network.WifiLanGuard
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.net.InetAddress
import java.util.ArrayDeque
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Android [NsdManager] + [WifiManager.MulticastLock] implementation of [LanDiscoveryService].
 *
 * Enforces [WifiLanGuard] before starting discovery or advertisement, acquires a
 * non-reference-counted `MulticastLock` strictly while discovery is active, and
 * uses `registerServiceInfoCallback` on API 34+ with a serialized resolve queue
 * on API 28–33 to avoid `FAILURE_ALREADY_ACTIVE`.
 */
class AndroidNsdLanDiscovery(
    context: Context,
    private val wifiLanGuard: WifiLanGuard,
) : LanDiscoveryService {

    private val appContext = context.applicationContext
    private val nsdManager: NsdManager = appContext.getSystemService(NsdManager::class.java)
    private val wifiManager: WifiManager = appContext.getSystemService(WifiManager::class.java)

    override fun discoverPeers(localDeviceId: String): Flow<LanDiscoveryEvent> = callbackFlow {
        try {
            wifiLanGuard.requireWifiLanIp()
        } catch (err: WifiGuardException) {
            trySend(LanDiscoveryEvent.Error(err.message ?: "Home Wi-Fi required for mDNS"))
            close()
            return@callbackFlow
        }

        val ownPrefix = MdnsRecordParser.deviceIdPrefix(localDeviceId)
        val multicastLock = wifiManager.createMulticastLock("folio-pulse-mdns-browse").apply {
            setReferenceCounted(false)
            runCatching { acquire() }
        }

        val resolveExecutor = Executors.newSingleThreadExecutor()
        val api34Callbacks = ConcurrentHashMap<String, Any>()
        val legacyResolver = LegacySerialResolver(
            nsdManager = nsdManager,
            ownPrefix = ownPrefix,
            onResolved = { peer -> trySend(LanDiscoveryEvent.PeerResolved(peer)) },
            onError = { msg -> trySend(LanDiscoveryEvent.Error(msg)) },
        )

        val discoveryListener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) = Unit

            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                if (!serviceInfo.serviceType.startsWith("_foliopulse._tcp")) return
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    registerApi34InfoCallback(
                        serviceInfo = serviceInfo,
                        ownPrefix = ownPrefix,
                        executor = resolveExecutor,
                        callbacks = api34Callbacks,
                        onResolved = { peer -> trySend(LanDiscoveryEvent.PeerResolved(peer)) },
                        onLost = { name -> trySend(LanDiscoveryEvent.PeerLost(name)) },
                    )
                } else {
                    legacyResolver.enqueue(serviceInfo)
                }
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                val name = serviceInfo.serviceName
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    unregisterApi34InfoCallback(name, api34Callbacks)
                }
                trySend(LanDiscoveryEvent.PeerLost(name))
            }

            override fun onDiscoveryStopped(serviceType: String) = Unit

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                trySend(LanDiscoveryEvent.Error("mDNS discovery start failed (code=$errorCode)"))
                close()
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
        }

        runCatching {
            nsdManager.discoverServices(
                MdnsRecordParser.SERVICE_TYPE,
                NsdManager.PROTOCOL_DNS_SD,
                discoveryListener,
            )
        }.onFailure { err ->
            trySend(LanDiscoveryEvent.Error("mDNS discovery error: ${err.message}"))
            close()
        }

        awaitClose {
            runCatching { nsdManager.stopServiceDiscovery(discoveryListener) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                api34Callbacks.keys.toList().forEach { name ->
                    unregisterApi34InfoCallback(name, api34Callbacks)
                }
            }
            legacyResolver.cancel()
            resolveExecutor.shutdownNow()
            if (multicastLock.isHeld) {
                runCatching { multicastLock.release() }
            }
        }
    }

    override fun startAdvertising(
        deviceId: String,
        deviceName: String,
        port: Int,
    ): AutoCloseable {
        require(port in 1..65535) { "mDNS advertise port must be in 1..65535" }
        wifiLanGuard.requireWifiLanIp()

        val serviceInfo = NsdServiceInfo().apply {
            serviceName = MdnsRecordParser.buildServiceInstanceName(deviceId)
            serviceType = MdnsRecordParser.SERVICE_TYPE
            setPort(port)
            MdnsRecordParser.buildTxtAttributes(deviceId, deviceName).forEach { (k, v) ->
                setAttribute(k, v)
            }
        }

        val registered = AtomicBoolean(true)
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) = Unit
            override fun onRegistrationFailed(info: NsdServiceInfo, errorCode: Int) {
                registered.set(false)
            }
            override fun onServiceUnregistered(info: NsdServiceInfo) = Unit
            override fun onUnregistrationFailed(info: NsdServiceInfo, errorCode: Int) = Unit
        }

        nsdManager.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, listener)
        return AutoCloseable {
            if (registered.getAndSet(false)) {
                runCatching { nsdManager.unregisterService(listener) }
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun registerApi34InfoCallback(
        serviceInfo: NsdServiceInfo,
        ownPrefix: String,
        executor: ExecutorService,
        callbacks: ConcurrentHashMap<String, Any>,
        onResolved: (DiscoveredLanPeer) -> Unit,
        onLost: (String) -> Unit,
    ) {
        val name = serviceInfo.serviceName
        unregisterApi34InfoCallback(name, callbacks)
        val cb = object : NsdManager.ServiceInfoCallback {
            override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) = Unit

            override fun onServiceUpdated(updated: NsdServiceInfo) {
                val peer = MdnsRecordParser.parseResolvedService(
                    serviceName = updated.serviceName,
                    rawAttributes = updated.attributes,
                    addresses = updated.hostAddresses,
                    port = updated.port,
                    ownDeviceIdPrefix = ownPrefix,
                ) ?: return
                onResolved(peer)
            }

            override fun onServiceLost() {
                onLost(name)
            }

            override fun onServiceInfoCallbackUnregistered() = Unit
        }
        callbacks[name] = cb
        runCatching {
            nsdManager.registerServiceInfoCallback(serviceInfo, executor, cb)
        }.onFailure {
            callbacks.remove(name)
        }
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun unregisterApi34InfoCallback(
        serviceName: String,
        callbacks: ConcurrentHashMap<String, Any>,
    ) {
        val existing = callbacks.remove(serviceName) as? NsdManager.ServiceInfoCallback ?: return
        runCatching { nsdManager.unregisterServiceInfoCallback(existing) }
    }
}

private class LegacySerialResolver(
    private val nsdManager: NsdManager,
    private val ownPrefix: String,
    private val onResolved: (DiscoveredLanPeer) -> Unit,
    private val onError: (String) -> Unit,
) {
    private val lock = Any()
    private val queue = ArrayDeque<NsdServiceInfo>()
    private var active = false
    private var cancelled = false

    fun enqueue(info: NsdServiceInfo) {
        synchronized(lock) {
            if (cancelled) return
            queue.addLast(info)
            if (!active) {
                active = true
                resolveNextLocked()
            }
        }
    }

    fun cancel() {
        synchronized(lock) {
            cancelled = true
            queue.clear()
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveNextLocked() {
        val next = queue.pollFirst()
        if (next == null || cancelled) {
            active = false
            return
        }
        nsdManager.resolveService(
            next,
            object : NsdManager.ResolveListener {
                override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                    onError("mDNS resolve failed for ${serviceInfo.serviceName} (code=$errorCode)")
                    advance()
                }

                override fun onServiceResolved(resolved: NsdServiceInfo) {
                    val addresses: List<InetAddress> = listOfNotNull(resolved.host)
                    MdnsRecordParser.parseResolvedService(
                        serviceName = resolved.serviceName,
                        rawAttributes = resolved.attributes,
                        addresses = addresses,
                        port = resolved.port,
                        ownDeviceIdPrefix = ownPrefix,
                    )?.let(onResolved)
                    advance()
                }
            },
        )
    }

    private fun advance() {
        synchronized(lock) {
            resolveNextLocked()
        }
    }
}

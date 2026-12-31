package com.foliopulse.android.data.core

import com.foliopulse.android.platform.security.SecretVault
import com.foliopulse.android.platform.security.SecretVaultException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uniffi.folio_pulse_uniffi.FfiAllocationMode
import uniffi.folio_pulse_uniffi.FfiAppSettings
import uniffi.folio_pulse_uniffi.FfiDashboardSnapshot
import uniffi.folio_pulse_uniffi.FfiLanListenerInfo
import uniffi.folio_pulse_uniffi.FfiPairOutcome
import uniffi.folio_pulse_uniffi.FfiPricePoint
import uniffi.folio_pulse_uniffi.FfiRecordPurchaseInput
import uniffi.folio_pulse_uniffi.FfiRefreshReport
import uniffi.folio_pulse_uniffi.FfiSyncEventListener
import uniffi.folio_pulse_uniffi.FfiSyncReport
import uniffi.folio_pulse_uniffi.FfiSyncStatus
import uniffi.folio_pulse_uniffi.FfiTimeframe
import uniffi.folio_pulse_uniffi.FfiTransaction
import uniffi.folio_pulse_uniffi.FolioPulseCore
import uniffi.folio_pulse_uniffi.FolioPulseCoreInterface
import uniffi.folio_pulse_uniffi.FolioPulseException

/**
 * Thread-safe UniFFI gateway over [FolioPulseCoreInterface].
 *
 * Lazily opens the Rust SQLite/sync runtime on [ioDispatcher] on first use so
 * `Application.onCreate()` never performs disk or JNI I/O on the main thread.
 */
class UniFFIFolioCoreGateway(
    private val coreFactory: () -> FolioPulseCoreInterface,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : FolioCoreGateway {

    private val instanceLock = Any()

    @Volatile
    private var coreInstance: FolioPulseCoreInterface? = null

    @Volatile
    private var closed: Boolean = false

    private fun requireCore(): FolioPulseCoreInterface {
        if (closed) {
            throw FolioCoreException.Internal("FolioPulseCore gateway has been closed")
        }
        coreInstance?.let { return it }
        return synchronized(instanceLock) {
            if (closed) {
                throw FolioCoreException.Internal("FolioPulseCore gateway has been closed")
            }
            coreInstance ?: coreFactory().also { coreInstance = it }
        }
    }

    private suspend inline fun <T> executeOnIo(
        crossinline block: (FolioPulseCoreInterface) -> T,
    ): T = withContext(ioDispatcher) {
        try {
            block(requireCore())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (ffiError: FolioPulseException) {
            throw ffiError.toCoreException()
        } catch (vaultError: SecretVaultException) {
            throw FolioCoreException.Storage(
                detail = vaultError.message ?: "AndroidKeyStore secret vault error",
                cause = vaultError,
            )
        } catch (coreError: FolioCoreException) {
            throw coreError
        }
    }

    override suspend fun getDashboardSnapshot(
        timeframe: FfiTimeframe,
        allocationMode: FfiAllocationMode,
    ): FfiDashboardSnapshot = executeOnIo { core ->
        core.getDashboardSnapshot(timeframe, allocationMode)
    }

    override suspend fun listTransactions(assetIdFilter: String?): List<FfiTransaction> =
        executeOnIo { core ->
            core.listTransactions(assetIdFilter)
        }

    override suspend fun lookupPriceOnDate(assetId: String, dateIso: String): FfiPricePoint =
        executeOnIo { core ->
            core.lookupPriceOnDate(assetId, dateIso)
        }

    override suspend fun recordPurchase(
        input: FfiRecordPurchaseInput,
        timeframe: FfiTimeframe,
        allocationMode: FfiAllocationMode,
    ): FfiDashboardSnapshot = executeOnIo { core ->
        core.recordPurchase(input, timeframe, allocationMode)
    }

    override suspend fun logDcaOccurrence(
        assetId: String,
        effectiveDateIso: String,
        amountEur: Double,
        timeframe: FfiTimeframe,
        allocationMode: FfiAllocationMode,
    ): FfiDashboardSnapshot = executeOnIo { core ->
        core.logDcaOccurrence(assetId, effectiveDateIso, amountEur, timeframe, allocationMode)
    }

    override suspend fun refreshMarketData(
        force: Boolean,
        timeframe: FfiTimeframe,
        allocationMode: FfiAllocationMode,
    ): FfiRefreshReport = executeOnIo { core ->
        core.refreshMarketData(force, timeframe, allocationMode)
    }

    override suspend fun saveSettings(settings: FfiAppSettings): FfiAppSettings =
        executeOnIo { core ->
            core.saveSettings(settings)
        }

    override suspend fun getSyncStatus(): FfiSyncStatus = executeOnIo { core ->
        core.getSyncStatus()
    }

    override suspend fun setDeviceName(name: String): FfiSyncStatus = executeOnIo { core ->
        core.setDeviceName(name)
    }

    override suspend fun pairWithQrPayload(
        qrUri: String,
        localDeviceName: String,
    ): FfiPairOutcome = executeOnIo { core ->
        core.pairWithQrPayload(qrUri, localDeviceName)
    }

    override suspend fun syncWithPeer(
        peerId: String,
        lanHost: String,
        port: UShort,
    ): FfiSyncReport = executeOnIo { core ->
        core.syncWithPeer(peerId, lanHost, port)
    }

    override suspend fun startLanListener(
        bindLanIp: String,
        port: UShort,
        listener: FfiSyncEventListener?,
    ): FfiLanListenerInfo = executeOnIo { core ->
        core.startLanListener(bindLanIp, port, listener)
    }

    override suspend fun stopLanListener() = executeOnIo { core ->
        core.stopLanListener()
    }

    override suspend fun revokePeer(peerId: String): FfiSyncStatus = executeOnIo { core ->
        core.revokePeer(peerId)
    }

    override suspend fun deletePeer(peerId: String): FfiSyncStatus = executeOnIo { core ->
        core.deletePeer(peerId)
    }

    override fun close() {
        val toClose = synchronized(instanceLock) {
            closed = true
            val existing = coreInstance
            coreInstance = null
            existing
        }
        (toClose as? AutoCloseable)?.close()
    }

    companion object {
        fun open(
            dbPath: String,
            keyStorageDir: String,
            ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
        ): UniFFIFolioCoreGateway = UniFFIFolioCoreGateway(
            coreFactory = { FolioPulseCore.open(dbPath, keyStorageDir) },
            ioDispatcher = ioDispatcher,
        )

        /**
         * Opens the Rust core with a hardware-backed 32-byte envelope key from [secretVault],
         * sealing the Ed25519 private key and optional API keys at rest in SQLite.
         * Zeroes the transient JVM copy of the DEK immediately after FFI initialization.
         */
        fun openSealed(
            dbPath: String,
            keyStorageDir: String,
            secretVault: SecretVault,
            ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
        ): UniFFIFolioCoreGateway = UniFFIFolioCoreGateway(
            coreFactory = {
                val dek = secretVault.getOrCreateDatabaseKey()
                try {
                    FolioPulseCore.openWithSecretKey(dbPath, keyStorageDir, dek)
                } finally {
                    dek.fill(0)
                }
            },
            ioDispatcher = ioDispatcher,
        )
    }
}

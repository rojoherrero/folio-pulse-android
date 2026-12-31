package com.foliopulse.android.data.core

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

/**
 * Segregated portfolio data-source port (ISP / DIP).
 * All implementations must execute I/O off the main thread and map FFI errors
 * to [FolioCoreException].
 */
interface PortfolioDataSource {
    suspend fun getDashboardSnapshot(
        timeframe: FfiTimeframe,
        allocationMode: FfiAllocationMode,
    ): FfiDashboardSnapshot

    suspend fun listTransactions(assetIdFilter: String? = null): List<FfiTransaction>

    suspend fun lookupPriceOnDate(assetId: String, dateIso: String): FfiPricePoint

    suspend fun recordPurchase(
        input: FfiRecordPurchaseInput,
        timeframe: FfiTimeframe,
        allocationMode: FfiAllocationMode,
    ): FfiDashboardSnapshot

    suspend fun logDcaOccurrence(
        assetId: String,
        effectiveDateIso: String,
        amountEur: Double,
        timeframe: FfiTimeframe,
        allocationMode: FfiAllocationMode,
    ): FfiDashboardSnapshot

    suspend fun refreshMarketData(
        force: Boolean,
        timeframe: FfiTimeframe,
        allocationMode: FfiAllocationMode,
    ): FfiRefreshReport

    suspend fun saveSettings(settings: FfiAppSettings): FfiAppSettings
}

/**
 * Segregated LAN-only sync data-source port (ISP / DIP).
 * All implementations must execute I/O off the main thread and map FFI errors
 * to [FolioCoreException].
 */
interface SyncDataSource {
    suspend fun getSyncStatus(): FfiSyncStatus

    suspend fun setDeviceName(name: String): FfiSyncStatus

    suspend fun pairWithQrPayload(qrUri: String, localDeviceName: String): FfiPairOutcome

    suspend fun syncWithPeer(peerId: String, lanHost: String, port: UShort): FfiSyncReport

    suspend fun startLanListener(
        bindLanIp: String,
        port: UShort,
        listener: FfiSyncEventListener? = null,
    ): FfiLanListenerInfo

    suspend fun stopLanListener()

    suspend fun revokePeer(peerId: String): FfiSyncStatus

    suspend fun deletePeer(peerId: String): FfiSyncStatus
}

interface FolioCoreGateway : PortfolioDataSource, SyncDataSource, AutoCloseable

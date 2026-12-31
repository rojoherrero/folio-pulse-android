package com.foliopulse.android.data.core

import uniffi.folio_pulse_uniffi.FfiAllocationMode
import uniffi.folio_pulse_uniffi.FfiAppSettings
import uniffi.folio_pulse_uniffi.FfiApplyCounts
import uniffi.folio_pulse_uniffi.FfiDashboardSnapshot
import uniffi.folio_pulse_uniffi.FfiLanListenerInfo
import uniffi.folio_pulse_uniffi.FfiPairOutcome
import uniffi.folio_pulse_uniffi.FfiPeerInfo
import uniffi.folio_pulse_uniffi.FfiPricePoint
import uniffi.folio_pulse_uniffi.FfiRecordPurchaseInput
import uniffi.folio_pulse_uniffi.FfiRefreshReport
import uniffi.folio_pulse_uniffi.FfiSyncEventListener
import uniffi.folio_pulse_uniffi.FfiSyncReport
import uniffi.folio_pulse_uniffi.FfiSyncStatus
import uniffi.folio_pulse_uniffi.FfiTimeframe
import uniffi.folio_pulse_uniffi.FfiTransaction
import uniffi.folio_pulse_uniffi.FolioPulseCoreInterface

class FakeFolioCore(
    var dashboardSnapshot: FfiDashboardSnapshot = sampleDashboardSnapshot(),
    var currentSyncStatus: FfiSyncStatus = sampleSyncStatus(),
) : FolioPulseCoreInterface, AutoCloseable {

    var nextError: Throwable? = null
    var closed: Boolean = false
    var lastThreadName: String? = null
    val recordedPurchases: MutableList<FfiRecordPurchaseInput> = mutableListOf()

    private fun checkState() {
        lastThreadName = Thread.currentThread().name
        nextError?.let { err ->
            nextError = null
            throw err
        }
    }

    override fun getDashboardSnapshot(
        timeframe: FfiTimeframe,
        allocationMode: FfiAllocationMode,
    ): FfiDashboardSnapshot {
        checkState()
        return dashboardSnapshot.copy(timeframe = timeframe, allocationMode = allocationMode)
    }

    override fun listTransactions(assetIdFilter: String?): List<FfiTransaction> {
        checkState()
        return emptyList()
    }

    override fun lookupPriceOnDate(assetId: String, dateIso: String): FfiPricePoint {
        checkState()
        return FfiPricePoint(dateIso = dateIso, priceEur = 100.0)
    }

    override fun recordPurchase(
        input: FfiRecordPurchaseInput,
        timeframe: FfiTimeframe,
        allocationMode: FfiAllocationMode,
    ): FfiDashboardSnapshot {
        checkState()
        recordedPurchases += input
        dashboardSnapshot = dashboardSnapshot.copy(
            totalInvestedEur = dashboardSnapshot.totalInvestedEur + input.amountOrQuantity,
            totalValueEur = dashboardSnapshot.totalValueEur + input.amountOrQuantity,
        )
        return dashboardSnapshot
    }

    override fun logDcaOccurrence(
        assetId: String,
        effectiveDateIso: String,
        amountEur: Double,
        timeframe: FfiTimeframe,
        allocationMode: FfiAllocationMode,
    ): FfiDashboardSnapshot {
        checkState()
        dashboardSnapshot = dashboardSnapshot.copy(
            totalInvestedEur = dashboardSnapshot.totalInvestedEur + amountEur,
            totalValueEur = dashboardSnapshot.totalValueEur + amountEur,
        )
        return dashboardSnapshot
    }

    override fun refreshMarketData(
        force: Boolean,
        timeframe: FfiTimeframe,
        allocationMode: FfiAllocationMode,
    ): FfiRefreshReport {
        checkState()
        return FfiRefreshReport(
            snapshot = dashboardSnapshot,
            refreshedCount = 2uL,
            skippedCachedCount = 0uL,
            warnings = emptyList(),
        )
    }

    override fun saveSettings(settings: FfiAppSettings): FfiAppSettings {
        checkState()
        dashboardSnapshot = dashboardSnapshot.copy(settings = settings)
        return settings
    }

    override fun getSyncStatus(): FfiSyncStatus {
        checkState()
        return currentSyncStatus
    }

    override fun setDeviceName(name: String): FfiSyncStatus {
        checkState()
        currentSyncStatus = currentSyncStatus.copy(localDeviceName = name)
        return currentSyncStatus
    }

    override fun pairWithQrPayload(qrUri: String, localDeviceName: String): FfiPairOutcome {
        checkState()
        val peer = FfiPeerInfo(
            peerDeviceId = "desktop-peer-01",
            peerName = "Linux Desktop",
            certSha256 = "a".repeat(64),
            pairedAtRfc3339 = "2026-12-31T10:00:00Z",
            lastSyncAtRfc3339 = null,
            lastKnownIp = "192.0.2.10",
            lastKnownPort = 47832u,
            revoked = false,
            pendingPushCount = 0uL,
        )
        currentSyncStatus = currentSyncStatus.copy(peers = currentSyncStatus.peers + peer)
        return FfiPairOutcome(
            peerDeviceId = peer.peerDeviceId,
            peerName = peer.peerName,
            importedApiKeys = false,
        )
    }

    override fun syncWithPeer(peerId: String, lanHost: String, port: UShort): FfiSyncReport {
        checkState()
        currentSyncStatus = currentSyncStatus.copy(totalPendingLocalChanges = 0uL)
        val zero = FfiApplyCounts(0uL, 0uL, 0uL, 0uL, 0uL, 0uL, 0uL, 0uL)
        return FfiSyncReport(
            peerDeviceId = peerId,
            peerName = "Linux Desktop",
            pushed = zero.copy(inserted = 1uL, totalApplied = 1uL),
            pulled = zero,
        )
    }

    override fun startLanListener(
        bindLanIp: String,
        port: UShort,
        listener: FfiSyncEventListener?,
    ): FfiLanListenerInfo {
        checkState()
        val info = FfiLanListenerInfo(bindIp = bindLanIp, port = port)
        currentSyncStatus = currentSyncStatus.copy(listener = info)
        return info
    }

    override fun stopLanListener() {
        checkState()
        currentSyncStatus = currentSyncStatus.copy(listener = null)
    }

    override fun revokePeer(peerId: String): FfiSyncStatus {
        checkState()
        currentSyncStatus = currentSyncStatus.copy(
            peers = currentSyncStatus.peers.map {
                if (it.peerDeviceId == peerId) it.copy(revoked = true) else it
            },
        )
        return currentSyncStatus
    }

    override fun deletePeer(peerId: String): FfiSyncStatus {
        checkState()
        currentSyncStatus = currentSyncStatus.copy(
            peers = currentSyncStatus.peers.filterNot { it.peerDeviceId == peerId },
        )
        return currentSyncStatus
    }

    override fun close() {
        closed = true
    }

    companion object {
        fun sampleSettings(): FfiAppSettings = FfiAppSettings(
            eulerpoolApiKey = "",
            coingeckoApiKey = "",
            hasEulerpoolApiKey = false,
            hasCoingeckoApiKey = false,
            cacheTtlMinutes = 15uL,
            lanSyncEnabled = true,
            lanSyncPort = 47832u,
            lanSyncBindIp = "",
        )

        fun sampleDashboardSnapshot(
            totalValueEur: Double = 12_500.0,
            totalInvestedEur: Double = 10_000.0,
        ): FfiDashboardSnapshot = FfiDashboardSnapshot(
            totalValueEur = totalValueEur,
            totalInvestedEur = totalInvestedEur,
            totalPnlEur = totalValueEur - totalInvestedEur,
            totalPnlPct = 25.0,
            dailyChangeEur = 120.5,
            dailyChangePct = 0.97,
            lastUpdatedRfc3339 = "2026-12-31T10:00:00Z",
            timeframe = FfiTimeframe.ALL,
            allocationMode = FfiAllocationMode.ASSET,
            holdings = emptyList(),
            trackedAssets = emptyList(),
            allocationSlices = emptyList(),
            history = emptyList(),
            buyMarkers = emptyList(),
            dcaSchedule = emptyList(),
            settings = sampleSettings(),
        )

        fun sampleSyncStatus(
            pendingLocalChanges: ULong = 2uL,
        ): FfiSyncStatus = FfiSyncStatus(
            localDeviceId = "550e8400-e29b-41d4-a716-446655440000",
            localDeviceName = "Android Companion",
            localCertSha256 = "f".repeat(64),
            listener = null,
            peers = emptyList(),
            totalPendingLocalChanges = pendingLocalChanges,
        )
    }
}

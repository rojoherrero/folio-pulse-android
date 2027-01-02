package com.foliopulse.android.data.core

import uniffi.folio_pulse_uniffi.FfiAllocationMode
import uniffi.folio_pulse_uniffi.FfiAllocationSlice
import uniffi.folio_pulse_uniffi.FfiAppSettings
import uniffi.folio_pulse_uniffi.FfiApplyCounts
import uniffi.folio_pulse_uniffi.FfiAsset
import uniffi.folio_pulse_uniffi.FfiAssetType
import uniffi.folio_pulse_uniffi.FfiBuyMarker
import uniffi.folio_pulse_uniffi.FfiDashboardSnapshot
import uniffi.folio_pulse_uniffi.FfiDcaFrequency
import uniffi.folio_pulse_uniffi.FfiDcaScheduleItem
import uniffi.folio_pulse_uniffi.FfiDcaStatus
import uniffi.folio_pulse_uniffi.FfiHistoryPoint
import uniffi.folio_pulse_uniffi.FfiHoldingSnapshot
import uniffi.folio_pulse_uniffi.FfiLanListenerInfo
import uniffi.folio_pulse_uniffi.FfiPairOutcome
import uniffi.folio_pulse_uniffi.FfiPeerInfo
import uniffi.folio_pulse_uniffi.FfiPricePoint
import uniffi.folio_pulse_uniffi.FfiPurchaseInputMode
import uniffi.folio_pulse_uniffi.FfiRecordPurchaseInput
import uniffi.folio_pulse_uniffi.FfiRefreshReport
import uniffi.folio_pulse_uniffi.FfiSyncEventListener
import uniffi.folio_pulse_uniffi.FfiSyncReport
import uniffi.folio_pulse_uniffi.FfiSyncStatus
import uniffi.folio_pulse_uniffi.FfiTimeframe
import uniffi.folio_pulse_uniffi.FfiTransaction
import uniffi.folio_pulse_uniffi.FfiTransactionKind
import uniffi.folio_pulse_uniffi.FolioPulseCoreInterface

class FakeFolioCore(
    var dashboardSnapshot: FfiDashboardSnapshot = sampleDashboardSnapshot(),
    var currentSyncStatus: FfiSyncStatus = sampleSyncStatus(),
    initialTransactions: List<FfiTransaction> = emptyList(),
) : FolioPulseCoreInterface, AutoCloseable {

    var nextError: Throwable? = null
    var priceLookupError: Throwable? = null
    var closed: Boolean = false
    var lastThreadName: String? = null
    var lastRefreshForce: Boolean? = null
    var refreshReportOverride: ((FfiDashboardSnapshot) -> FfiRefreshReport)? = null
    var priceLookupHandler: ((assetId: String, dateIso: String) -> FfiPricePoint)? = null

    val transactions: MutableList<FfiTransaction> = initialTransactions.toMutableList()
    val recordedPurchases: MutableList<FfiRecordPurchaseInput> = mutableListOf()
    val loggedDcaOccurrences: MutableList<Triple<String, String, Double>> = mutableListOf()
    val listTransactionFilters: MutableList<String?> = mutableListOf()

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
        listTransactionFilters += assetIdFilter
        val normalized = assetIdFilter?.takeIf { it.isNotBlank() }
        return if (normalized == null) {
            transactions.toList()
        } else {
            transactions.filter { it.assetId == normalized }
        }
    }

    override fun lookupPriceOnDate(assetId: String, dateIso: String): FfiPricePoint {
        checkState()
        priceLookupError?.let { err ->
            priceLookupError = null
            throw err
        }
        return priceLookupHandler?.invoke(assetId, dateIso)
            ?: FfiPricePoint(dateIso = dateIso, priceEur = 100.0)
    }

    override fun recordPurchase(
        input: FfiRecordPurchaseInput,
        timeframe: FfiTimeframe,
        allocationMode: FfiAllocationMode,
    ): FfiDashboardSnapshot {
        checkState()
        recordedPurchases += input
        val unitPrice = input.manualUnitPriceEur ?: 100.0
        val qty = when (input.inputMode) {
            FfiPurchaseInputMode.BY_EUR_AMOUNT -> input.amountOrQuantity / unitPrice
            FfiPurchaseInputMode.BY_QUANTITY -> input.amountOrQuantity
        }
        val gross = qty * unitPrice
        val asset = dashboardSnapshot.trackedAssets.firstOrNull { it.id == input.assetId }
        val nextId = (transactions.maxOfOrNull { it.id } ?: 0L) + 1L
        transactions.add(
            0,
            FfiTransaction(
                id = nextId,
                assetId = input.assetId,
                assetDisplayCode = asset?.displayCode ?: input.assetId,
                assetName = asset?.name ?: input.assetId,
                kind = FfiTransactionKind.BUY,
                dateIso = input.dateIso,
                quantity = qty,
                unitPriceEur = unitPrice,
                feeEur = input.feeEur,
                grossEur = gross,
                netCashFlowEur = gross + input.feeEur,
                notes = input.notes,
            ),
        )
        dashboardSnapshot = dashboardSnapshot.copy(
            timeframe = timeframe,
            allocationMode = allocationMode,
            totalInvestedEur = dashboardSnapshot.totalInvestedEur + input.amountOrQuantity,
            totalValueEur = dashboardSnapshot.totalValueEur + input.amountOrQuantity,
        )
        currentSyncStatus = currentSyncStatus.copy(
            totalPendingLocalChanges = currentSyncStatus.totalPendingLocalChanges + 1uL,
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
        loggedDcaOccurrences += Triple(assetId, effectiveDateIso, amountEur)
        val asset = dashboardSnapshot.trackedAssets.firstOrNull { it.id == assetId }
        val nextId = (transactions.maxOfOrNull { it.id } ?: 0L) + 1L
        transactions.add(
            0,
            FfiTransaction(
                id = nextId,
                assetId = assetId,
                assetDisplayCode = asset?.displayCode ?: assetId,
                assetName = asset?.name ?: assetId,
                kind = FfiTransactionKind.BUY,
                dateIso = effectiveDateIso,
                quantity = amountEur / 100.0,
                unitPriceEur = 100.0,
                feeEur = 0.0,
                grossEur = amountEur,
                netCashFlowEur = amountEur,
                notes = "Scheduled DCA",
            ),
        )
        dashboardSnapshot = dashboardSnapshot.copy(
            timeframe = timeframe,
            allocationMode = allocationMode,
            totalInvestedEur = dashboardSnapshot.totalInvestedEur + amountEur,
            totalValueEur = dashboardSnapshot.totalValueEur + amountEur,
        )
        currentSyncStatus = currentSyncStatus.copy(
            totalPendingLocalChanges = currentSyncStatus.totalPendingLocalChanges + 1uL,
        )
        return dashboardSnapshot
    }

    override fun refreshMarketData(
        force: Boolean,
        timeframe: FfiTimeframe,
        allocationMode: FfiAllocationMode,
    ): FfiRefreshReport {
        checkState()
        lastRefreshForce = force
        val snapshot = dashboardSnapshot.copy(timeframe = timeframe, allocationMode = allocationMode)
        return refreshReportOverride?.invoke(snapshot) ?: FfiRefreshReport(
            snapshot = snapshot,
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
        val sampleEtfAsset = FfiAsset(
            id = "IE00B4L5Y983",
            name = "iShares Core MSCI World UCITS ETF",
            isin = "IE00B4L5Y983",
            ticker = "IWDA",
            displayCode = "IWDA",
            exchange = "XETRA",
            coingeckoId = null,
            assetType = FfiAssetType.ETF,
            category = "Global Equity",
            terPct = 0.20,
        )

        val sampleGoldAsset = FfiAsset(
            id = "IE00B4ND3602",
            name = "iShares Physical Gold ETC",
            isin = "IE00B4ND3602",
            ticker = "SGLD",
            displayCode = "SGLD",
            exchange = "XETRA",
            coingeckoId = null,
            assetType = FfiAssetType.ETC,
            category = "Commodities",
            terPct = 0.12,
        )

        val sampleBtcAsset = FfiAsset(
            id = "BTC",
            name = "Bitcoin",
            isin = null,
            ticker = "BTC",
            displayCode = "BTC",
            exchange = "CoinGecko",
            coingeckoId = "bitcoin",
            assetType = FfiAssetType.BITCOIN,
            category = "Crypto",
            terPct = null,
        )

        fun sampleHoldings(): List<FfiHoldingSnapshot> = listOf(
            FfiHoldingSnapshot(
                asset = sampleEtfAsset,
                quantity = 80.0,
                avgCostEur = 87.5,
                costBasisEur = 7_000.0,
                currentPriceEur = 100.0,
                marketValueEur = 8_000.0,
                unrealizedPnlEur = 1_000.0,
                unrealizedPnlPct = 14.29,
                dailyChangeEur = 80.0,
                dailyChangePct = 1.01,
                weightPct = 64.0,
                hasLiveQuote = true,
                dcaShortLabel = "Monthly · 5th",
            ),
            FfiHoldingSnapshot(
                asset = sampleBtcAsset,
                quantity = 0.05,
                avgCostEur = 60_000.0,
                costBasisEur = 3_000.0,
                currentPriceEur = 90_000.0,
                marketValueEur = 4_500.0,
                unrealizedPnlEur = 1_500.0,
                unrealizedPnlPct = 50.0,
                dailyChangeEur = 40.5,
                dailyChangePct = 0.91,
                weightPct = 36.0,
                hasLiveQuote = true,
                dcaShortLabel = "Weekly · Mon",
            ),
        )

        fun sampleDcaSchedule(): List<FfiDcaScheduleItem> = listOf(
            FfiDcaScheduleItem(
                asset = sampleEtfAsset,
                frequency = FfiDcaFrequency.MONTHLY,
                shortLabel = "Monthly · 5th",
                defaultAmountEur = 500.0,
                nominalDateIso = "2026-12-27",
                scheduledDateIso = "2026-12-28",
                wasRolled = true,
                isDueOrOverdue = true,
                status = FfiDcaStatus.DueToday,
            ),
            FfiDcaScheduleItem(
                asset = sampleBtcAsset,
                frequency = FfiDcaFrequency.WEEKLY,
                shortLabel = "Weekly · Mon",
                defaultAmountEur = null,
                nominalDateIso = "2026-12-28",
                scheduledDateIso = "2026-12-28",
                wasRolled = false,
                isDueOrOverdue = true,
                status = FfiDcaStatus.Overdue(days = 2L),
            ),
        )

        fun sampleTransactions(): List<FfiTransaction> = listOf(
            FfiTransaction(
                id = 2L,
                assetId = sampleBtcAsset.id,
                assetDisplayCode = "BTC",
                assetName = "Bitcoin",
                kind = FfiTransactionKind.BUY,
                dateIso = "2026-12-20",
                quantity = 0.05,
                unitPriceEur = 60_000.0,
                feeEur = 5.0,
                grossEur = 3_000.0,
                netCashFlowEur = 3_005.0,
                notes = "Scheduled DCA",
            ),
            FfiTransaction(
                id = 1L,
                assetId = sampleEtfAsset.id,
                assetDisplayCode = "IWDA",
                assetName = "iShares Core MSCI World UCITS ETF",
                kind = FfiTransactionKind.BUY,
                dateIso = "2026-12-05",
                quantity = 80.0,
                unitPriceEur = 87.5,
                feeEur = 0.0,
                grossEur = 7_000.0,
                netCashFlowEur = 7_000.0,
                notes = "Core allocation",
            ),
        )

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
            trackedAssets: List<FfiAsset> = listOf(sampleEtfAsset, sampleGoldAsset, sampleBtcAsset),
            holdings: List<FfiHoldingSnapshot> = sampleHoldings(),
            dcaSchedule: List<FfiDcaScheduleItem> = sampleDcaSchedule(),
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
            holdings = holdings,
            trackedAssets = trackedAssets,
            allocationSlices = listOf(
                FfiAllocationSlice(label = "IWDA", valueEur = 8_000.0, weightPct = 64.0),
                FfiAllocationSlice(label = "BTC", valueEur = 4_500.0, weightPct = 36.0),
            ),
            history = listOf(
                FfiHistoryPoint(dateIso = "2026-12-05", marketValueEur = 7_000.0, costBasisEur = 7_000.0),
                FfiHistoryPoint(dateIso = "2026-12-20", marketValueEur = 11_200.0, costBasisEur = 10_000.0),
                FfiHistoryPoint(dateIso = "2026-12-31", marketValueEur = 12_500.0, costBasisEur = 10_000.0),
            ),
            buyMarkers = listOf(
                FfiBuyMarker(
                    dateIso = "2026-12-20",
                    portfolioValueEur = 11_200.0,
                    totalBoughtEur = 3_000.0,
                    summaryLabel = "DCA / Buy: BTC €3,000.00",
                ),
            ),
            dcaSchedule = dcaSchedule,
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

package com.foliopulse.android.data.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import uniffi.folio_pulse_uniffi.FfiAllocationMode
import uniffi.folio_pulse_uniffi.FfiAppSettings
import uniffi.folio_pulse_uniffi.FfiDashboardSnapshot
import uniffi.folio_pulse_uniffi.FfiPricePoint
import uniffi.folio_pulse_uniffi.FfiRecordPurchaseInput
import uniffi.folio_pulse_uniffi.FfiRefreshReport
import uniffi.folio_pulse_uniffi.FfiTimeframe
import uniffi.folio_pulse_uniffi.FfiTransaction

/**
 * Coroutine repository managing EUR portfolio state and quick-buy mutations.
 */
class PortfolioRepository(
    private val dataSource: PortfolioDataSource,
) {
    private val _dashboard = MutableStateFlow<FfiDashboardSnapshot?>(null)
    val dashboard: StateFlow<FfiDashboardSnapshot?> = _dashboard.asStateFlow()

    suspend fun loadDashboard(
        timeframe: FfiTimeframe = FfiTimeframe.ALL,
        allocationMode: FfiAllocationMode = FfiAllocationMode.ASSET,
    ): FfiDashboardSnapshot {
        val snapshot = dataSource.getDashboardSnapshot(timeframe, allocationMode)
        _dashboard.value = snapshot
        return snapshot
    }

    suspend fun listTransactions(assetIdFilter: String? = null): List<FfiTransaction> =
        dataSource.listTransactions(assetIdFilter)

    suspend fun lookupPriceOnDate(assetId: String, dateIso: String): FfiPricePoint =
        dataSource.lookupPriceOnDate(assetId, dateIso)

    suspend fun recordPurchase(
        input: FfiRecordPurchaseInput,
        timeframe: FfiTimeframe = FfiTimeframe.ALL,
        allocationMode: FfiAllocationMode = FfiAllocationMode.ASSET,
    ): FfiDashboardSnapshot {
        val updated = dataSource.recordPurchase(input, timeframe, allocationMode)
        _dashboard.value = updated
        return updated
    }

    suspend fun logDcaOccurrence(
        assetId: String,
        effectiveDateIso: String,
        amountEur: Double,
        timeframe: FfiTimeframe = FfiTimeframe.ALL,
        allocationMode: FfiAllocationMode = FfiAllocationMode.ASSET,
    ): FfiDashboardSnapshot {
        val updated = dataSource.logDcaOccurrence(
            assetId = assetId,
            effectiveDateIso = effectiveDateIso,
            amountEur = amountEur,
            timeframe = timeframe,
            allocationMode = allocationMode,
        )
        _dashboard.value = updated
        return updated
    }

    suspend fun refreshMarketData(
        force: Boolean = false,
        timeframe: FfiTimeframe = FfiTimeframe.ALL,
        allocationMode: FfiAllocationMode = FfiAllocationMode.ASSET,
    ): FfiRefreshReport {
        val report = dataSource.refreshMarketData(force, timeframe, allocationMode)
        _dashboard.value = report.snapshot
        return report
    }

    suspend fun saveSettings(settings: FfiAppSettings): FfiAppSettings =
        dataSource.saveSettings(settings)
}

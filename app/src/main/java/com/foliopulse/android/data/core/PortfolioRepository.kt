package com.foliopulse.android.data.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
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
 *
 * Tracks the currently active [timeframe] and [allocationMode] so writes from any tab
 * (Holdings, Transactions, Quick Purchase) refresh the Dashboard snapshot in place without
 * resetting the user's selected chart window or allocation grouping, and increments
 * [mutationsVersion] so the Transactions ledger reloads automatically after any buy/DCA log.
 */
class PortfolioRepository(
    private val dataSource: PortfolioDataSource,
) {
    private val _dashboard = MutableStateFlow<FfiDashboardSnapshot?>(null)
    val dashboard: StateFlow<FfiDashboardSnapshot?> = _dashboard.asStateFlow()

    private val _timeframe = MutableStateFlow(FfiTimeframe.ALL)
    val timeframe: StateFlow<FfiTimeframe> = _timeframe.asStateFlow()

    private val _allocationMode = MutableStateFlow(FfiAllocationMode.ASSET)
    val allocationMode: StateFlow<FfiAllocationMode> = _allocationMode.asStateFlow()

    private val _mutationsVersion = MutableStateFlow(0L)
    val mutationsVersion: StateFlow<Long> = _mutationsVersion.asStateFlow()

    suspend fun loadDashboard(
        timeframe: FfiTimeframe = _timeframe.value,
        allocationMode: FfiAllocationMode = _allocationMode.value,
    ): FfiDashboardSnapshot {
        val snapshot = dataSource.getDashboardSnapshot(timeframe, allocationMode)
        _timeframe.value = timeframe
        _allocationMode.value = allocationMode
        _dashboard.value = snapshot
        return snapshot
    }

    suspend fun listTransactions(assetIdFilter: String? = null): List<FfiTransaction> =
        dataSource.listTransactions(assetIdFilter)

    suspend fun lookupPriceOnDate(assetId: String, dateIso: String): FfiPricePoint =
        dataSource.lookupPriceOnDate(assetId, dateIso)

    suspend fun recordPurchase(
        input: FfiRecordPurchaseInput,
        timeframe: FfiTimeframe = _timeframe.value,
        allocationMode: FfiAllocationMode = _allocationMode.value,
    ): FfiDashboardSnapshot {
        val updated = dataSource.recordPurchase(input, timeframe, allocationMode)
        _timeframe.value = timeframe
        _allocationMode.value = allocationMode
        _dashboard.value = updated
        _mutationsVersion.update { it + 1L }
        return updated
    }

    suspend fun logDcaOccurrence(
        assetId: String,
        effectiveDateIso: String,
        amountEur: Double,
        timeframe: FfiTimeframe = _timeframe.value,
        allocationMode: FfiAllocationMode = _allocationMode.value,
    ): FfiDashboardSnapshot {
        val updated = dataSource.logDcaOccurrence(
            assetId = assetId,
            effectiveDateIso = effectiveDateIso,
            amountEur = amountEur,
            timeframe = timeframe,
            allocationMode = allocationMode,
        )
        _timeframe.value = timeframe
        _allocationMode.value = allocationMode
        _dashboard.value = updated
        _mutationsVersion.update { it + 1L }
        return updated
    }

    suspend fun refreshMarketData(
        force: Boolean = false,
        timeframe: FfiTimeframe = _timeframe.value,
        allocationMode: FfiAllocationMode = _allocationMode.value,
    ): FfiRefreshReport {
        val report = dataSource.refreshMarketData(force, timeframe, allocationMode)
        _timeframe.value = timeframe
        _allocationMode.value = allocationMode
        _dashboard.value = report.snapshot
        return report
    }

    suspend fun saveSettings(settings: FfiAppSettings): FfiAppSettings =
        dataSource.saveSettings(settings)
}

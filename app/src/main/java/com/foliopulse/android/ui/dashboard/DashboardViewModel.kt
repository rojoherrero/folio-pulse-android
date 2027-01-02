package com.foliopulse.android.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.foliopulse.android.data.core.FolioCoreException
import com.foliopulse.android.data.core.PortfolioRepository
import com.foliopulse.android.data.core.SyncRepository
import com.foliopulse.android.ui.common.FolioFormatters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uniffi.folio_pulse_uniffi.FfiAllocationMode
import uniffi.folio_pulse_uniffi.FfiDcaScheduleItem
import uniffi.folio_pulse_uniffi.FfiRefreshReport
import uniffi.folio_pulse_uniffi.FfiTimeframe

class DashboardViewModel(
    private val portfolioRepository: PortfolioRepository,
    private val syncRepository: SyncRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        DashboardUiState(
            snapshot = portfolioRepository.dashboard.value,
            selectedTimeframe = portfolioRepository.timeframe.value,
            selectedAllocationMode = portfolioRepository.allocationMode.value,
        ),
    )
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<DashboardEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<DashboardEvent> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            combine(
                portfolioRepository.dashboard,
                portfolioRepository.timeframe,
                portfolioRepository.allocationMode,
            ) { snapshot, timeframe, allocationMode ->
                Triple(snapshot, timeframe, allocationMode)
            }.collect { (snapshot, timeframe, allocationMode) ->
                _uiState.update { current ->
                    current.copy(
                        snapshot = snapshot,
                        selectedTimeframe = timeframe,
                        selectedAllocationMode = allocationMode,
                    )
                }
            }
        }
    }

    fun selectTimeframe(timeframe: FfiTimeframe) {
        val current = _uiState.value
        if (current.selectedTimeframe == timeframe && current.snapshot != null) return
        viewModelScope.launch {
            _uiState.update { it.copy(selectedTimeframe = timeframe, isSwitchingControl = true) }
            try {
                portfolioRepository.loadDashboard(
                    timeframe = timeframe,
                    allocationMode = _uiState.value.selectedAllocationMode,
                )
            } catch (err: FolioCoreException) {
                _uiState.update { it.copy(selectedTimeframe = portfolioRepository.timeframe.value) }
                _events.tryEmit(
                    DashboardEvent.ShowMessage(err.message ?: "Unable to switch chart timeframe"),
                )
            } finally {
                _uiState.update { it.copy(isSwitchingControl = false) }
            }
        }
    }

    fun selectAllocationMode(mode: FfiAllocationMode) {
        val current = _uiState.value
        if (current.selectedAllocationMode == mode && current.snapshot != null) return
        viewModelScope.launch {
            _uiState.update { it.copy(selectedAllocationMode = mode, isSwitchingControl = true) }
            try {
                portfolioRepository.loadDashboard(
                    timeframe = _uiState.value.selectedTimeframe,
                    allocationMode = mode,
                )
            } catch (err: FolioCoreException) {
                _uiState.update {
                    it.copy(selectedAllocationMode = portfolioRepository.allocationMode.value)
                }
                _events.tryEmit(
                    DashboardEvent.ShowMessage(err.message ?: "Unable to switch allocation mode"),
                )
            } finally {
                _uiState.update { it.copy(isSwitchingControl = false) }
            }
        }
    }

    fun toggleBuyMarkers() {
        _uiState.update { it.copy(showBuyMarkers = !it.showBuyMarkers) }
    }

    fun refreshMarketData(force: Boolean = false) {
        if (_uiState.value.isRefreshing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            try {
                val report = portfolioRepository.refreshMarketData(
                    force = force,
                    timeframe = _uiState.value.selectedTimeframe,
                    allocationMode = _uiState.value.selectedAllocationMode,
                )
                _uiState.update { it.copy(refreshWarnings = report.warnings) }
                _events.tryEmit(DashboardEvent.ShowMessage(buildRefreshSummary(report)))
            } catch (_: FolioCoreException) {
                _events.tryEmit(
                    DashboardEvent.ShowMessage("Offline — showing cached EUR prices"),
                )
            } finally {
                _uiState.update { it.copy(isRefreshing = false) }
            }
        }
    }

    fun dismissWarnings() {
        _uiState.update { it.copy(refreshWarnings = emptyList()) }
    }

    fun onDcaActionClick(item: FfiDcaScheduleItem) {
        val amountEur = item.defaultAmountEur
        if (amountEur == null || amountEur <= 0.0) {
            _events.tryEmit(DashboardEvent.OpenQuickPurchaseForDca(item))
            return
        }
        val assetId = item.asset.id
        if (assetId in _uiState.value.loggingDcaAssetIds) return

        viewModelScope.launch {
            _uiState.update { it.copy(loggingDcaAssetIds = it.loggingDcaAssetIds + assetId) }
            try {
                portfolioRepository.logDcaOccurrence(
                    assetId = assetId,
                    effectiveDateIso = item.scheduledDateIso,
                    amountEur = amountEur,
                    timeframe = _uiState.value.selectedTimeframe,
                    allocationMode = _uiState.value.selectedAllocationMode,
                )
                runCatching { syncRepository.refreshSyncStatus() }
                    .onFailure { if (it is CancellationException) throw it }
                _events.tryEmit(
                    DashboardEvent.ShowMessage(
                        "Logged ${FolioFormatters.formatEur(amountEur)} DCA for ${item.asset.displayCode}",
                    ),
                )
            } catch (_: FolioCoreException.MarketData) {
                _events.tryEmit(
                    DashboardEvent.OpenQuickPurchaseForDca(
                        item = item,
                        fallbackNotice = "Live EUR price unavailable offline — enter unit price manually",
                    ),
                )
            } catch (err: FolioCoreException) {
                _events.tryEmit(
                    DashboardEvent.ShowMessage(err.message ?: "Unable to log DCA"),
                )
            } finally {
                _uiState.update { it.copy(loggingDcaAssetIds = it.loggingDcaAssetIds - assetId) }
            }
        }
    }

    private fun buildRefreshSummary(report: FfiRefreshReport): String {
        val refreshed = report.refreshedCount.toLong()
        val cached = report.skippedCachedCount.toLong()
        val warningsCount = report.warnings.size
        return when {
            warningsCount > 0 && refreshed > 0L ->
                "Refreshed $refreshed asset(s) with $warningsCount warning(s)"
            warningsCount > 0 ->
                "Offline or partial data — showing cached EUR prices"
            refreshed > 0L ->
                if (refreshed == 1L) "Refreshed 1 asset price" else "Refreshed $refreshed asset prices"
            cached > 0L ->
                "EUR prices up to date ($cached cached)"
            else ->
                "No tracked assets to refresh"
        }
    }

    companion object {
        fun factory(
            portfolioRepository: PortfolioRepository,
            syncRepository: SyncRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                require(modelClass.isAssignableFrom(DashboardViewModel::class.java)) {
                    "Unsupported ViewModel class: ${modelClass.name}"
                }
                return DashboardViewModel(portfolioRepository, syncRepository) as T
            }
        }
    }
}

package com.foliopulse.android.ui.holdings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.foliopulse.android.data.core.FolioCoreException
import com.foliopulse.android.data.core.PortfolioRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uniffi.folio_pulse_uniffi.FfiHoldingSnapshot
import uniffi.folio_pulse_uniffi.FfiRefreshReport

/**
 * ViewModel for the Holdings tab managing reactive search, multi-column sorting,
 * and pull-to-refresh market quote updates without discarding cached holdings on failure.
 */
class HoldingsViewModel(
    private val portfolioRepository: PortfolioRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        HoldingsUiState().withAppliedFilterSort(
            allHoldings = portfolioRepository.dashboard.value?.holdings.orEmpty(),
        ),
    )
    val uiState: StateFlow<HoldingsUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            portfolioRepository.dashboard.collect { snapshot ->
                val holdings = snapshot?.holdings.orEmpty()
                _uiState.update { state ->
                    state.withAppliedFilterSort(allHoldings = holdings)
                }
            }
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { state ->
            state.withAppliedFilterSort(searchQuery = query)
        }
    }

    fun clearSearch() {
        if (_uiState.value.searchQuery.isEmpty()) return
        _uiState.update { state ->
            state.withAppliedFilterSort(searchQuery = "")
        }
    }

    fun selectSort(option: HoldingSortOption) {
        _uiState.update { state ->
            val nextAscending = if (option == state.sortOption) {
                !state.sortAscending
            } else {
                option.defaultAscending
            }
            state.withAppliedFilterSort(
                sortOption = option,
                sortAscending = nextAscending,
            )
        }
    }

    fun refreshMarketData() {
        if (_uiState.value.isRefreshing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            try {
                val report = portfolioRepository.refreshMarketData(force = false)
                _events.tryEmit(formatRefreshStatus(report))
            } catch (err: FolioCoreException) {
                _events.tryEmit(err.message ?: "Unable to refresh market data")
            } finally {
                _uiState.update { it.copy(isRefreshing = false) }
            }
        }
    }

    private fun HoldingsUiState.withAppliedFilterSort(
        allHoldings: List<FfiHoldingSnapshot> = this.allHoldings,
        searchQuery: String = this.searchQuery,
        sortOption: HoldingSortOption = this.sortOption,
        sortAscending: Boolean = this.sortAscending,
    ): HoldingsUiState = copy(
        allHoldings = allHoldings,
        filteredHoldings = filterAndSortHoldings(
            holdings = allHoldings,
            query = searchQuery,
            sortOption = sortOption,
            ascending = sortAscending,
        ),
        searchQuery = searchQuery,
        sortOption = sortOption,
        sortAscending = sortAscending,
    )

    private fun formatRefreshStatus(report: FfiRefreshReport): String = when {
        report.warnings.isNotEmpty() -> {
            val warningSuffix = if (report.warnings.size == 1) "warning" else "warnings"
            "Updated ${report.refreshedCount} quotes (${report.warnings.size} $warningSuffix)"
        }

        report.refreshedCount > 0uL -> {
            val quoteSuffix = if (report.refreshedCount == 1uL) "quote" else "quotes"
            "Updated ${report.refreshedCount} $quoteSuffix"
        }

        report.skippedCachedCount > 0uL -> "Market quotes are already up to date"
        else -> "Market data refreshed"
    }

    companion object {
        fun factory(
            portfolioRepository: PortfolioRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                require(modelClass.isAssignableFrom(HoldingsViewModel::class.java)) {
                    "Unsupported ViewModel class: ${modelClass.name}"
                }
                return HoldingsViewModel(portfolioRepository) as T
            }
        }
    }
}

package com.foliopulse.android.ui.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.foliopulse.android.data.core.FolioCoreException
import com.foliopulse.android.data.core.PortfolioRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel for the Transactions ledger that observes tracked assets and
 * repository mutation versions to reload transactions automatically.
 */
class TransactionsViewModel(
    private val portfolioRepository: PortfolioRepository,
) : ViewModel() {

    private val selectedAssetIdFlow = MutableStateFlow<String?>(null)
    private val refreshTriggerFlow = MutableStateFlow(0L)

    private val _uiState = MutableStateFlow(
        TransactionsUiState(
            trackedAssets = portfolioRepository.dashboard.value?.trackedAssets.orEmpty(),
        ),
    )
    val uiState: StateFlow<TransactionsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            portfolioRepository.dashboard.collect { snapshot ->
                val trackedAssets = snapshot?.trackedAssets.orEmpty()
                val currentFilter = selectedAssetIdFlow.value
                val validFilter = if (
                    snapshot != null &&
                    currentFilter != null &&
                    trackedAssets.none { it.id == currentFilter }
                ) {
                    null
                } else {
                    currentFilter
                }

                _uiState.update { state ->
                    state.copy(
                        trackedAssets = trackedAssets,
                        selectedAssetId = validFilter,
                    )
                }
                if (validFilter != currentFilter) {
                    selectedAssetIdFlow.value = null
                }
            }
        }

        viewModelScope.launch {
            combine(
                selectedAssetIdFlow,
                portfolioRepository.mutationsVersion,
                refreshTriggerFlow,
            ) { assetId, _, _ -> assetId }
                .collectLatest { assetId ->
                    loadTransactions(assetId)
                }
        }
    }

    fun selectAssetFilter(assetId: String?) {
        _uiState.update { it.copy(selectedAssetId = assetId) }
        selectedAssetIdFlow.value = assetId
    }

    fun refresh() {
        refreshTriggerFlow.update { it + 1L }
    }

    private suspend fun loadTransactions(assetId: String?) {
        _uiState.update {
            it.copy(
                selectedAssetId = assetId,
                isLoading = true,
                errorMessage = null,
            )
        }
        try {
            val transactions = portfolioRepository.listTransactions(assetIdFilter = assetId)
            _uiState.update {
                it.copy(
                    transactions = transactions,
                    isLoading = false,
                    errorMessage = null,
                )
            }
        } catch (err: FolioCoreException) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = err.message ?: "Unable to load transactions",
                )
            }
        }
    }

    companion object {
        fun factory(
            portfolioRepository: PortfolioRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                require(modelClass.isAssignableFrom(TransactionsViewModel::class.java)) {
                    "Unsupported ViewModel class: ${modelClass.name}"
                }
                return TransactionsViewModel(portfolioRepository) as T
            }
        }
    }
}

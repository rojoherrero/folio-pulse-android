package com.foliopulse.android.ui.shell

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.foliopulse.android.data.core.FolioCoreException
import com.foliopulse.android.data.core.PortfolioRepository
import com.foliopulse.android.data.core.SyncRepository
import com.foliopulse.android.ui.navigation.AppDestination
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Root shell ViewModel hydrating initial portfolio and LAN sync state from the
 * shared Rust core off the main thread and observing subsequent updates reactively.
 */
class AppShellViewModel(
    private val portfolioRepository: PortfolioRepository,
    private val syncRepository: SyncRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AppShellUiState())
    val uiState: StateFlow<AppShellUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            portfolioRepository.dashboard.collect { snapshot ->
                if (snapshot != null) {
                    _uiState.update { it.copy(dashboard = snapshot) }
                }
            }
        }
        viewModelScope.launch {
            syncRepository.syncStatus.collect { status ->
                if (status != null) {
                    _uiState.update { it.copy(syncStatus = status) }
                }
            }
        }
        refreshCoreState()
    }

    fun selectDestination(destination: AppDestination) {
        _uiState.update { it.copy(selectedDestination = destination) }
    }

    fun refreshCoreState() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val snapshot = portfolioRepository.loadDashboard()
                val syncStatus = syncRepository.refreshSyncStatus()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        dashboard = snapshot,
                        syncStatus = syncStatus,
                        errorMessage = null,
                    )
                }
            } catch (err: FolioCoreException) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = err.message ?: "Unable to initialize Folio Pulse core",
                    )
                }
            }
        }
    }

    companion object {
        fun factory(
            portfolioRepository: PortfolioRepository,
            syncRepository: SyncRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                require(modelClass.isAssignableFrom(AppShellViewModel::class.java)) {
                    "Unsupported ViewModel class: ${modelClass.name}"
                }
                return AppShellViewModel(portfolioRepository, syncRepository) as T
            }
        }
    }
}

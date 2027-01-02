package com.foliopulse.android.ui.holdings

import uniffi.folio_pulse_uniffi.FfiHoldingSnapshot

data class HoldingsUiState(
    val allHoldings: List<FfiHoldingSnapshot> = emptyList(),
    val filteredHoldings: List<FfiHoldingSnapshot> = emptyList(),
    val searchQuery: String = "",
    val sortOption: HoldingSortOption = HoldingSortOption.VALUE,
    val sortAscending: Boolean = false,
    val isRefreshing: Boolean = false,
)

package com.foliopulse.android.ui.dashboard

import uniffi.folio_pulse_uniffi.FfiAllocationMode
import uniffi.folio_pulse_uniffi.FfiDashboardSnapshot
import uniffi.folio_pulse_uniffi.FfiDcaScheduleItem
import uniffi.folio_pulse_uniffi.FfiTimeframe

data class DashboardUiState(
    val snapshot: FfiDashboardSnapshot? = null,
    val selectedTimeframe: FfiTimeframe = FfiTimeframe.ALL,
    val selectedAllocationMode: FfiAllocationMode = FfiAllocationMode.ASSET,
    val showBuyMarkers: Boolean = true,
    val isRefreshing: Boolean = false,
    val isSwitchingControl: Boolean = false,
    val loggingDcaAssetIds: Set<String> = emptySet(),
    val refreshWarnings: List<String> = emptyList(),
)

sealed interface DashboardEvent {
    data class ShowMessage(val message: String) : DashboardEvent

    data class OpenQuickPurchaseForDca(
        val item: FfiDcaScheduleItem,
        val fallbackNotice: String? = null,
    ) : DashboardEvent
}

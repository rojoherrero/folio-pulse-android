package com.foliopulse.android.ui.shell

import com.foliopulse.android.ui.navigation.AppDestination
import uniffi.folio_pulse_uniffi.FfiDashboardSnapshot
import uniffi.folio_pulse_uniffi.FfiSyncStatus
import java.util.Locale

data class AppShellUiState(
    val isLoading: Boolean = true,
    val selectedDestination: AppDestination = AppDestination.DASHBOARD,
    val dashboard: FfiDashboardSnapshot? = null,
    val syncStatus: FfiSyncStatus? = null,
    val errorMessage: String? = null,
) {
    val activePeerCount: Int
        get() = syncStatus?.peers?.count { !it.revoked } ?: 0

    val pendingLocalChanges: ULong
        get() = syncStatus?.totalPendingLocalChanges ?: 0uL

    val shortDeviceId: String
        get() = syncStatus?.localDeviceId?.take(12).orEmpty()
}

fun formatEur(amount: Double): String = String.format(Locale.GERMANY, "€%,.2f", amount)

package com.foliopulse.android.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Top-level 4-destination navigation map matching `folio-pulse-docs/android-app.md`.
 */
enum class AppDestination(
    val label: String,
    val icon: ImageVector,
) {
    DASHBOARD("Dashboard", Icons.Outlined.Dashboard),
    HOLDINGS("Holdings", Icons.Outlined.AccountBalanceWallet),
    TRANSACTIONS("Transactions", Icons.AutoMirrored.Outlined.ReceiptLong),
    SYNC_SETTINGS("Sync", Icons.Outlined.Sync),
}

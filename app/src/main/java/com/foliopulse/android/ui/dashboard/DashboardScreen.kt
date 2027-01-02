package com.foliopulse.android.ui.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.foliopulse.android.ui.common.EmptyStateCard
import com.foliopulse.android.ui.common.FolioCard
import com.foliopulse.android.ui.common.FolioFormatters
import com.foliopulse.android.ui.theme.FolioColors
import com.foliopulse.android.ui.theme.LocalFolioColors
import uniffi.folio_pulse_uniffi.FfiAllocationMode
import uniffi.folio_pulse_uniffi.FfiDcaScheduleItem
import uniffi.folio_pulse_uniffi.FfiTimeframe

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    onRefresh: () -> Unit,
    onSelectTimeframe: (FfiTimeframe) -> Unit,
    onSelectAllocationMode: (FfiAllocationMode) -> Unit,
    onToggleBuyMarkers: () -> Unit,
    onDcaActionClick: (FfiDcaScheduleItem) -> Unit,
    onDismissWarnings: () -> Unit,
) {
    val folioColors = LocalFolioColors.current
    val snapshot = uiState.snapshot

    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        if (snapshot == null) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(
                        color = FolioColors.AccentBlue,
                        strokeWidth = 2.5.dp,
                    )
                    Text(
                        text = "Loading EUR portfolio…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = folioColors.textSecondary,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "metadata") {
                    DashboardMetadataRow(
                        lastUpdatedRfc3339 = snapshot.lastUpdatedRfc3339,
                        isRefreshing = uiState.isRefreshing,
                    )
                }

                if (uiState.refreshWarnings.isNotEmpty()) {
                    item(key = "warnings") {
                        RefreshWarningsBanner(
                            warnings = uiState.refreshWarnings,
                            onDismiss = onDismissWarnings,
                        )
                    }
                }

                if (snapshot.holdings.isEmpty() && snapshot.trackedAssets.isEmpty()) {
                    item(key = "empty_portfolio") {
                        EmptyStateCard(
                            title = "No EUR portfolio synced yet",
                            message = "Open Sync on your home Wi-Fi and scan the QR code from Folio Pulse Desktop to bring over your holdings, DCA schedule, and EUR price history.",
                        )
                    }
                }

                item(key = "kpis") {
                    KpiCardsSection(snapshot = snapshot)
                }

                if (snapshot.dcaSchedule.isNotEmpty()) {
                    item(key = "dca_schedule") {
                        DcaScheduleBanner(
                            items = snapshot.dcaSchedule,
                            loggingDcaAssetIds = uiState.loggingDcaAssetIds,
                            onDcaActionClick = onDcaActionClick,
                        )
                    }
                }

                item(key = "performance_chart") {
                    PerformanceChartCard(
                        history = snapshot.history,
                        buyMarkers = snapshot.buyMarkers,
                        selectedTimeframe = uiState.selectedTimeframe,
                        showBuyMarkers = uiState.showBuyMarkers,
                        isSwitching = uiState.isSwitchingControl,
                        onSelectTimeframe = onSelectTimeframe,
                        onToggleBuyMarkers = onToggleBuyMarkers,
                    )
                }

                item(key = "allocation_donut") {
                    AllocationDonutCard(
                        slices = snapshot.allocationSlices,
                        totalValueEur = snapshot.totalValueEur,
                        selectedMode = uiState.selectedAllocationMode,
                        onSelectMode = onSelectAllocationMode,
                    )
                }

                item(key = "bottom_spacer") {
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
private fun DashboardMetadataRow(
    lastUpdatedRfc3339: String?,
    isRefreshing: Boolean,
) {
    val folioColors = LocalFolioColors.current
    val updatedLabel = FolioFormatters.formatLastUpdated(lastUpdatedRfc3339) ?: "Cached EUR snapshot"

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = updatedLabel,
            style = MaterialTheme.typography.bodySmall,
            color = folioColors.textMuted,
        )
        Text(
            text = if (isRefreshing) "Refreshing…" else "Pull to refresh",
            style = MaterialTheme.typography.bodySmall,
            color = folioColors.textMuted,
        )
    }
}

@Composable
private fun RefreshWarningsBanner(
    warnings: List<String>,
    onDismiss: () -> Unit,
) {
    val visibleWarnings = warnings.take(3)
    val extraCount = (warnings.size - visibleWarnings.size).coerceAtLeast(0)

    FolioCard(
        containerColor = FolioColors.BadgeDueBg,
        borderColor = FolioColors.WarningAmber,
        contentPadding = PaddingValues(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = "Market data warnings",
                tint = FolioColors.WarningAmber,
                modifier = Modifier.size(18.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "Market data notices",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = FolioColors.WarningAmber,
                )
                visibleWarnings.forEach { warning ->
                    Text(
                        text = "• $warning",
                        style = MaterialTheme.typography.bodySmall,
                        color = FolioColors.TextPrimary,
                    )
                }
                if (extraCount > 0) {
                    Text(
                        text = "+$extraCount more notice(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = FolioColors.TextSecondary,
                    )
                }
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(28.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss warnings",
                    tint = FolioColors.TextSecondary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

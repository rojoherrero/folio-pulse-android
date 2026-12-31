package com.foliopulse.android.ui.shell

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.foliopulse.android.ui.navigation.AppDestination
import com.foliopulse.android.ui.theme.FolioColors
import com.foliopulse.android.ui.theme.LocalFolioColors

@Composable
fun FolioPulseApp(
    viewModel: AppShellViewModel,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    FolioPulseShell(
        uiState = uiState,
        onSelectDestination = viewModel::selectDestination,
        onRetry = viewModel::refreshCoreState,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolioPulseShell(
    uiState: AppShellUiState,
    onSelectDestination: (AppDestination) -> Unit,
    onRetry: () -> Unit,
) {
    val folioColors = LocalFolioColors.current

    Scaffold(
        containerColor = folioColors.bgCanvas,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = folioColors.bgPanel,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                ),
                title = {
                    Text(
                        text = "Folio Pulse",
                        style = MaterialTheme.typography.titleMedium,
                    )
                },
                actions = {
                    SyncStatusPill(
                        uiState = uiState,
                        onClick = { onSelectDestination(AppDestination.SYNC_SETTINGS) },
                    )
                },
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = folioColors.bgPanel,
                tonalElevation = 0.dp,
            ) {
                AppDestination.entries.forEach { destination ->
                    val selected = destination == uiState.selectedDestination
                    NavigationBarItem(
                        selected = selected,
                        onClick = { onSelectDestination(destination) },
                        icon = {
                            Icon(
                                imageVector = destination.icon,
                                contentDescription = destination.label,
                            )
                        },
                        label = {
                            Text(
                                text = destination.label,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = FolioColors.AccentBlue,
                            selectedTextColor = FolioColors.AccentBlue,
                            unselectedIconColor = folioColors.textSecondary,
                            unselectedTextColor = folioColors.textSecondary,
                            indicatorColor = folioColors.bgElevated,
                        ),
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
        ) {
            when {
                uiState.isLoading -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = FolioColors.AccentBlue,
                    )
                }

                uiState.errorMessage != null -> {
                    ErrorCard(
                        message = uiState.errorMessage,
                        onRetry = onRetry,
                    )
                }

                else -> {
                    CoreBootstrapOverviewCard(uiState = uiState)
                }
            }
        }
    }
}

@Composable
private fun SyncStatusPill(
    uiState: AppShellUiState,
    onClick: () -> Unit,
) {
    val folioColors = LocalFolioColors.current
    val (dotColor, label) = when {
        uiState.isLoading -> folioColors.textMuted to "Loading…"
        uiState.errorMessage != null -> folioColors.negative to "Core Error"
        uiState.pendingLocalChanges > 0uL ->
            folioColors.warning to "${uiState.pendingLocalChanges} pending"
        uiState.activePeerCount > 0 ->
            folioColors.positive to "${uiState.activePeerCount} paired"
        else -> folioColors.accentCyan to "LAN Ready"
    }

    Surface(
        onClick = onClick,
        modifier = Modifier.padding(end = 12.dp),
        shape = RoundedCornerShape(999.dp),
        color = folioColors.bgCard,
        border = BorderStroke(1.dp, folioColors.borderSubtle),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(
                modifier = Modifier.size(8.dp),
                shape = CircleShape,
                color = dotColor,
            ) {}
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun CoreBootstrapOverviewCard(uiState: AppShellUiState) {
    val folioColors = LocalFolioColors.current
    val snapshot = uiState.dashboard

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = folioColors.bgCard,
        border = BorderStroke(1.dp, folioColors.borderSubtle),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = uiState.selectedDestination.label,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "UniFFI Rust Core connected (StrictLanOnly).",
                style = MaterialTheme.typography.bodyMedium,
                color = folioColors.textSecondary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            MetricRow("Net Worth", formatEur(snapshot?.totalValueEur ?: 0.0))
            MetricRow("Tracked Assets", (snapshot?.trackedAssets?.size ?: 0).toString())
            MetricRow("Device ID", uiState.shortDeviceId.ifBlank { "—" })
            MetricRow("Paired Peers", uiState.activePeerCount.toString())
            MetricRow("Pending LAN Changes", uiState.pendingLocalChanges.toString())
        }
    }
}

@Composable
private fun MetricRow(label: String, value: String) {
    val folioColors = LocalFolioColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = folioColors.textSecondary,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun ErrorCard(
    message: String,
    onRetry: () -> Unit,
) {
    val folioColors = LocalFolioColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = folioColors.bgCard,
        border = BorderStroke(1.dp, folioColors.negative),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Unable to open Folio Pulse Core",
                style = MaterialTheme.typography.titleMedium,
                color = folioColors.negative,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = folioColors.textSecondary,
            )
            Button(onClick = onRetry) {
                Text("Retry")
            }
        }
    }
}

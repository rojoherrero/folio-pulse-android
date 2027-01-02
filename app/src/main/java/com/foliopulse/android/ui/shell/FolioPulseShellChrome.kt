package com.foliopulse.android.ui.shell

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.foliopulse.android.ui.navigation.AppDestination
import com.foliopulse.android.ui.theme.FolioColors
import com.foliopulse.android.ui.theme.LocalFolioColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FolioPulseTopBar(
    uiState: AppShellUiState,
    onSyncPillClick: () -> Unit,
) {
    val folioColors = LocalFolioColors.current
    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = folioColors.bgPanel,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
        ),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Folio Pulse",
                    style = MaterialTheme.typography.titleMedium,
                )
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = folioColors.bgElevated,
                ) {
                    Text(
                        text = "EUR",
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = FolioColors.AccentCyan,
                    )
                }
            }
        },
        actions = {
            SyncStatusPill(
                uiState = uiState,
                onClick = onSyncPillClick,
            )
        },
    )
}

@Composable
internal fun FolioPulseBottomBar(
    selectedDestination: AppDestination,
    onSelectDestination: (AppDestination) -> Unit,
) {
    val folioColors = LocalFolioColors.current
    NavigationBar(
        containerColor = folioColors.bgPanel,
        tonalElevation = 0.dp,
    ) {
        AppDestination.entries.forEach { destination ->
            NavigationBarItem(
                selected = destination == selectedDestination,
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
}

@Composable
internal fun SyncStatusPill(
    uiState: AppShellUiState,
    onClick: () -> Unit,
) {
    val folioColors = LocalFolioColors.current
    val (dotColor, label) = when {
        uiState.isLoading && uiState.syncStatus == null -> folioColors.textMuted to "Loading…"
        uiState.errorMessage != null && uiState.syncStatus == null -> folioColors.negative to "Core Error"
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
internal fun CoreErrorCard(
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

package com.foliopulse.android.ui.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.foliopulse.android.ui.dashboard.DashboardEvent
import com.foliopulse.android.ui.dashboard.DashboardScreen
import com.foliopulse.android.ui.dashboard.DashboardViewModel
import com.foliopulse.android.ui.holdings.HoldingsScreen
import com.foliopulse.android.ui.holdings.HoldingsViewModel
import com.foliopulse.android.ui.navigation.AppDestination
import com.foliopulse.android.ui.purchase.QuickPurchaseSheet
import com.foliopulse.android.ui.purchase.QuickPurchaseViewModel
import com.foliopulse.android.ui.sync.SyncOverviewScreen
import com.foliopulse.android.ui.theme.FolioColors
import com.foliopulse.android.ui.theme.LocalFolioColors
import com.foliopulse.android.ui.transactions.TransactionsScreen
import com.foliopulse.android.ui.transactions.TransactionsViewModel
import kotlinx.coroutines.launch

@Composable
fun FolioPulseApp(
    shellViewModel: AppShellViewModel,
    dashboardViewModel: DashboardViewModel,
    holdingsViewModel: HoldingsViewModel,
    transactionsViewModel: TransactionsViewModel,
    quickPurchaseViewModel: QuickPurchaseViewModel,
) {
    val shellState by shellViewModel.uiState.collectAsStateWithLifecycle()
    val dashboardState by dashboardViewModel.uiState.collectAsStateWithLifecycle()
    val holdingsState by holdingsViewModel.uiState.collectAsStateWithLifecycle()
    val transactionsState by transactionsViewModel.uiState.collectAsStateWithLifecycle()
    val purchaseState by quickPurchaseViewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(dashboardViewModel, holdingsViewModel, quickPurchaseViewModel) {
        launch {
            dashboardViewModel.events.collect { event ->
                when (event) {
                    is DashboardEvent.ShowMessage -> snackbarHostState.showSnackbar(
                        message = event.message,
                        duration = SnackbarDuration.Short,
                    )

                    is DashboardEvent.OpenQuickPurchaseForDca -> {
                        quickPurchaseViewModel.open(
                            preselectedAssetId = event.item.asset.id,
                            prefillDateIso = event.item.scheduledDateIso,
                            prefillAmountEur = event.item.defaultAmountEur,
                            prefillNotes = "Scheduled DCA",
                            bannerNotice = event.fallbackNotice,
                        )
                    }
                }
            }
        }
        launch {
            holdingsViewModel.events.collect { message ->
                snackbarHostState.showSnackbar(message = message, duration = SnackbarDuration.Short)
            }
        }
        launch {
            quickPurchaseViewModel.events.collect { message ->
                snackbarHostState.showSnackbar(message = message, duration = SnackbarDuration.Short)
            }
        }
    }

    FolioPulseShell(
        uiState = shellState,
        snackbarHostState = snackbarHostState,
        onSelectDestination = shellViewModel::selectDestination,
        onRetry = shellViewModel::refreshCoreState,
    ) { destination ->
        when (destination) {
            AppDestination.DASHBOARD -> DashboardScreen(
                uiState = dashboardState,
                onRefresh = { dashboardViewModel.refreshMarketData(force = false) },
                onSelectTimeframe = dashboardViewModel::selectTimeframe,
                onSelectAllocationMode = dashboardViewModel::selectAllocationMode,
                onToggleBuyMarkers = dashboardViewModel::toggleBuyMarkers,
                onDcaActionClick = dashboardViewModel::onDcaActionClick,
                onDismissWarnings = dashboardViewModel::dismissWarnings,
            )

            AppDestination.HOLDINGS -> HoldingsScreen(
                uiState = holdingsState,
                onSearchQueryChange = holdingsViewModel::onSearchQueryChange,
                onClearSearch = holdingsViewModel::clearSearch,
                onSelectSort = holdingsViewModel::selectSort,
                onRefresh = holdingsViewModel::refreshMarketData,
                onQuickBuyClick = { asset ->
                    quickPurchaseViewModel.open(preselectedAssetId = asset.id)
                },
            )

            AppDestination.TRANSACTIONS -> TransactionsScreen(
                uiState = transactionsState,
                onSelectAssetFilter = transactionsViewModel::selectAssetFilter,
                onRetry = transactionsViewModel::refresh,
                onAddBuyClick = { preselectedAssetId ->
                    quickPurchaseViewModel.open(preselectedAssetId = preselectedAssetId)
                },
            )

            AppDestination.SYNC_SETTINGS -> SyncOverviewScreen(
                syncStatus = shellState.syncStatus,
                trackedAssetCount = shellState.dashboard?.trackedAssets?.size ?: 0,
                totalValueEur = shellState.dashboard?.totalValueEur ?: 0.0,
                onRefreshCoreState = shellViewModel::refreshCoreState,
            )
        }
    }

    QuickPurchaseSheet(
        uiState = purchaseState,
        onDismiss = quickPurchaseViewModel::dismiss,
        onSelectAsset = quickPurchaseViewModel::selectAsset,
        onDateIsoChange = quickPurchaseViewModel::setDateIso,
        onSelectToday = quickPurchaseViewModel::selectToday,
        onStepMinusOneMonth = quickPurchaseViewModel::stepDateMinusOneMonth,
        onSelectInputMode = quickPurchaseViewModel::selectInputMode,
        onAmountChange = quickPurchaseViewModel::onAmountChange,
        onUnitPriceChange = quickPurchaseViewModel::onUnitPriceChange,
        onFetchPrice = quickPurchaseViewModel::fetchPrice,
        onFeeChange = quickPurchaseViewModel::onFeeChange,
        onNotesChange = quickPurchaseViewModel::onNotesChange,
        onSubmit = quickPurchaseViewModel::submit,
    )
}

@Composable
fun FolioPulseShell(
    uiState: AppShellUiState,
    snackbarHostState: SnackbarHostState,
    onSelectDestination: (AppDestination) -> Unit,
    onRetry: () -> Unit,
    content: @Composable (AppDestination) -> Unit,
) {
    val folioColors = LocalFolioColors.current

    Scaffold(
        containerColor = folioColors.bgCanvas,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = folioColors.bgElevated,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    actionColor = FolioColors.AccentCyan,
                )
            }
        },
        topBar = {
            FolioPulseTopBar(
                uiState = uiState,
                onSyncPillClick = { onSelectDestination(AppDestination.SYNC_SETTINGS) },
            )
        },
        bottomBar = {
            FolioPulseBottomBar(
                selectedDestination = uiState.selectedDestination,
                onSelectDestination = onSelectDestination,
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when {
                uiState.isLoading && uiState.dashboard == null -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = FolioColors.AccentBlue,
                    )
                }

                uiState.errorMessage != null && uiState.dashboard == null -> {
                    Box(modifier = Modifier.padding(16.dp)) {
                        CoreErrorCard(
                            message = uiState.errorMessage,
                            onRetry = onRetry,
                        )
                    }
                }

                else -> content(uiState.selectedDestination)
            }
        }
    }
}

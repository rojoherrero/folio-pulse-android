package com.foliopulse.android

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.foliopulse.android.ui.dashboard.DashboardViewModel
import com.foliopulse.android.ui.holdings.HoldingsViewModel
import com.foliopulse.android.ui.purchase.QuickPurchaseViewModel
import com.foliopulse.android.ui.shell.AppShellViewModel
import com.foliopulse.android.ui.shell.FolioPulseApp
import com.foliopulse.android.ui.theme.FolioPulseTheme
import com.foliopulse.android.ui.transactions.TransactionsViewModel

class MainActivity : ComponentActivity() {

    private val appContainer
        get() = (application as FolioPulseApplication).container

    private val shellViewModel: AppShellViewModel by viewModels {
        AppShellViewModel.factory(
            portfolioRepository = appContainer.portfolioRepository,
            syncRepository = appContainer.syncRepository,
        )
    }

    private val dashboardViewModel: DashboardViewModel by viewModels {
        DashboardViewModel.factory(
            portfolioRepository = appContainer.portfolioRepository,
            syncRepository = appContainer.syncRepository,
        )
    }

    private val holdingsViewModel: HoldingsViewModel by viewModels {
        HoldingsViewModel.factory(
            portfolioRepository = appContainer.portfolioRepository,
        )
    }

    private val transactionsViewModel: TransactionsViewModel by viewModels {
        TransactionsViewModel.factory(
            portfolioRepository = appContainer.portfolioRepository,
        )
    }

    private val quickPurchaseViewModel: QuickPurchaseViewModel by viewModels {
        QuickPurchaseViewModel.factory(
            portfolioRepository = appContainer.portfolioRepository,
            syncRepository = appContainer.syncRepository,
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            FolioPulseTheme {
                FolioPulseApp(
                    shellViewModel = shellViewModel,
                    dashboardViewModel = dashboardViewModel,
                    holdingsViewModel = holdingsViewModel,
                    transactionsViewModel = transactionsViewModel,
                    quickPurchaseViewModel = quickPurchaseViewModel,
                )
            }
        }
    }
}

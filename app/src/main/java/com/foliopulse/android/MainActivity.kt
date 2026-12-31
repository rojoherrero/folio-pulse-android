package com.foliopulse.android

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.foliopulse.android.ui.shell.AppShellViewModel
import com.foliopulse.android.ui.shell.FolioPulseApp
import com.foliopulse.android.ui.theme.FolioPulseTheme

class MainActivity : ComponentActivity() {

    private val shellViewModel: AppShellViewModel by viewModels {
        val container = (application as FolioPulseApplication).container
        AppShellViewModel.factory(
            portfolioRepository = container.portfolioRepository,
            syncRepository = container.syncRepository,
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
                FolioPulseApp(viewModel = shellViewModel)
            }
        }
    }
}

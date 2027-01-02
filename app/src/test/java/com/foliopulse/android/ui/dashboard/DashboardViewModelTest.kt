package com.foliopulse.android.ui.dashboard

import com.foliopulse.android.data.core.FakeFolioCore
import com.foliopulse.android.data.core.PortfolioRepository
import com.foliopulse.android.data.core.SyncRepository
import com.foliopulse.android.data.core.UniFFIFolioCoreGateway
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.folio_pulse_uniffi.FfiAllocationMode
import uniffi.folio_pulse_uniffi.FfiRefreshReport
import uniffi.folio_pulse_uniffi.FfiTimeframe
import uniffi.folio_pulse_uniffi.FolioPulseException

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModelTest {

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun switchesTimeframeAllocationAndTogglesBuyMarkers() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)

        val fake = FakeFolioCore()
        val gateway = UniFFIFolioCoreGateway(coreFactory = { fake }, ioDispatcher = dispatcher)
        val portfolioRepo = PortfolioRepository(gateway)
        val syncRepo = SyncRepository(gateway)
        portfolioRepo.loadDashboard()

        val viewModel = DashboardViewModel(portfolioRepo, syncRepo)
        advanceUntilIdle()

        assertEquals(FfiTimeframe.ALL, viewModel.uiState.value.selectedTimeframe)
        assertEquals(FfiAllocationMode.ASSET, viewModel.uiState.value.selectedAllocationMode)
        assertTrue(viewModel.uiState.value.showBuyMarkers)

        viewModel.selectTimeframe(FfiTimeframe.Y1)
        advanceUntilIdle()
        assertEquals(FfiTimeframe.Y1, viewModel.uiState.value.selectedTimeframe)
        assertEquals(FfiTimeframe.Y1, viewModel.uiState.value.snapshot?.timeframe)

        viewModel.selectAllocationMode(FfiAllocationMode.CATEGORY)
        advanceUntilIdle()
        assertEquals(FfiAllocationMode.CATEGORY, viewModel.uiState.value.selectedAllocationMode)
        assertEquals(FfiAllocationMode.CATEGORY, viewModel.uiState.value.snapshot?.allocationMode)

        viewModel.toggleBuyMarkers()
        assertFalse(viewModel.uiState.value.showBuyMarkers)
    }

    @Test
    fun pullToRefreshRespectsTtlHandlesWarningsAndGracefulOfflineFallback() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)

        val fake = FakeFolioCore()
        val gateway = UniFFIFolioCoreGateway(coreFactory = { fake }, ioDispatcher = dispatcher)
        val portfolioRepo = PortfolioRepository(gateway)
        val syncRepo = SyncRepository(gateway)
        portfolioRepo.loadDashboard()

        val viewModel = DashboardViewModel(portfolioRepo, syncRepo)
        val events = mutableListOf<DashboardEvent>()
        val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.events.collect { events += it }
        }
        advanceUntilIdle()

        fake.refreshReportOverride = { snapshot ->
            FfiRefreshReport(
                snapshot = snapshot,
                refreshedCount = 1uL,
                skippedCachedCount = 1uL,
                warnings = listOf("SGLD quote timed out"),
            )
        }
        viewModel.refreshMarketData(force = false)
        advanceUntilIdle()

        assertEquals(false, fake.lastRefreshForce)
        assertEquals(listOf("SGLD quote timed out"), viewModel.uiState.value.refreshWarnings)
        assertTrue(events.any { it is DashboardEvent.ShowMessage })

        viewModel.dismissWarnings()
        assertTrue(viewModel.uiState.value.refreshWarnings.isEmpty())

        fake.nextError = FolioPulseException.MarketData("network unreachable")
        viewModel.refreshMarketData(force = false)
        advanceUntilIdle()

        assertNotNull(viewModel.uiState.value.snapshot)
        assertFalse(viewModel.uiState.value.isRefreshing)
        assertTrue(
            events.filterIsInstance<DashboardEvent.ShowMessage>()
                .any { it.message.contains("cached", ignoreCase = true) },
        )
        collector.cancel()
    }

    @Test
    fun dcaActionsLogOneClickOrOpenQuickPurchaseWhenAmountMissingOrOffline() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)

        val fake = FakeFolioCore()
        val gateway = UniFFIFolioCoreGateway(coreFactory = { fake }, ioDispatcher = dispatcher)
        val portfolioRepo = PortfolioRepository(gateway)
        val syncRepo = SyncRepository(gateway)
        portfolioRepo.loadDashboard()
        syncRepo.refreshSyncStatus()

        val viewModel = DashboardViewModel(portfolioRepo, syncRepo)
        val events = mutableListOf<DashboardEvent>()
        val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.events.collect { events += it }
        }
        advanceUntilIdle()

        val items = fake.dashboardSnapshot.dcaSchedule
        val fixedAmountItem = items[0] // IWDA €500
        val openAmountItem = items[1] // BTC null amount

        viewModel.onDcaActionClick(fixedAmountItem)
        advanceUntilIdle()
        assertEquals(1, fake.loggedDcaOccurrences.size)
        assertEquals(3uL, syncRepo.syncStatus.value?.totalPendingLocalChanges)
        assertTrue(viewModel.uiState.value.loggingDcaAssetIds.isEmpty())

        viewModel.onDcaActionClick(openAmountItem)
        advanceUntilIdle()
        val openEvent = events.filterIsInstance<DashboardEvent.OpenQuickPurchaseForDca>().last()
        assertEquals(openAmountItem.asset.id, openEvent.item.asset.id)
        assertEquals(null, openEvent.fallbackNotice)

        fake.nextError = FolioPulseException.MarketData("offline")
        viewModel.onDcaActionClick(fixedAmountItem)
        advanceUntilIdle()
        val fallbackEvent = events.filterIsInstance<DashboardEvent.OpenQuickPurchaseForDca>().last()
        assertEquals(fixedAmountItem.asset.id, fallbackEvent.item.asset.id)
        assertNotNull(fallbackEvent.fallbackNotice)
        collector.cancel()
    }
}

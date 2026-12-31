package com.foliopulse.android.ui.shell

import com.foliopulse.android.data.core.FakeFolioCore
import com.foliopulse.android.data.core.PortfolioRepository
import com.foliopulse.android.data.core.SyncRepository
import com.foliopulse.android.data.core.UniFFIFolioCoreGateway
import com.foliopulse.android.ui.navigation.AppDestination
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.folio_pulse_uniffi.FfiPurchaseInputMode
import uniffi.folio_pulse_uniffi.FfiRecordPurchaseInput
import uniffi.folio_pulse_uniffi.FolioPulseException

@OptIn(ExperimentalCoroutinesApi::class)
class RepositoriesAndShellViewModelTest {

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun repositoriesUpdateStateFlowsOnPortfolioAndSyncOperations() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val fake = FakeFolioCore()
        val gateway = UniFFIFolioCoreGateway(coreFactory = { fake }, ioDispatcher = dispatcher)
        val portfolioRepo = PortfolioRepository(gateway)
        val syncRepo = SyncRepository(gateway)

        portfolioRepo.loadDashboard()
        assertEquals(12_500.0, portfolioRepo.dashboard.value?.totalValueEur ?: 0.0, 1e-6)

        portfolioRepo.recordPurchase(
            FfiRecordPurchaseInput(
                assetId = "BTC",
                dateIso = "2026-12-31",
                inputMode = FfiPurchaseInputMode.BY_EUR_AMOUNT,
                amountOrQuantity = 250.0,
                manualUnitPriceEur = 85_000.0,
                feeEur = 1.0,
                notes = "DCA test",
            ),
        )
        assertEquals(12_750.0, portfolioRepo.dashboard.value?.totalValueEur ?: 0.0, 1e-6)

        syncRepo.pairWithQrPayload("foliopulse://pair?v=1", "Pixel Test")
        assertEquals(1, syncRepo.syncStatus.value?.peers?.size)

        syncRepo.syncWithPeer("desktop-peer-01", "192.0.2.10", 47832u)
        assertEquals(0uL, syncRepo.syncStatus.value?.totalPendingLocalChanges)

        syncRepo.revokePeer("desktop-peer-01")
        assertTrue(syncRepo.syncStatus.value?.peers?.first()?.revoked == true)
    }

    @Test
    fun shellViewModelHydratesOnInitSwitchesTabsAndRecoversFromError() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)

        val fake = FakeFolioCore().apply {
            nextError = FolioPulseException.Storage("temporary lock")
        }
        val gateway = UniFFIFolioCoreGateway(coreFactory = { fake }, ioDispatcher = dispatcher)
        val viewModel = AppShellViewModel(
            portfolioRepository = PortfolioRepository(gateway),
            syncRepository = SyncRepository(gateway),
        )

        advanceUntilIdle()
        val failedState = viewModel.uiState.value
        assertFalse(failedState.isLoading)
        assertNotNull(failedState.errorMessage)
        assertNull(failedState.dashboard)

        viewModel.refreshCoreState()
        advanceUntilIdle()
        val hydrated = viewModel.uiState.value
        assertFalse(hydrated.isLoading)
        assertNull(hydrated.errorMessage)
        assertEquals(12_500.0, hydrated.dashboard?.totalValueEur ?: 0.0, 1e-6)
        assertEquals("550e8400-e29", hydrated.shortDeviceId)
        assertEquals(2uL, hydrated.pendingLocalChanges)

        viewModel.selectDestination(AppDestination.HOLDINGS)
        assertEquals(AppDestination.HOLDINGS, viewModel.uiState.value.selectedDestination)
    }
}

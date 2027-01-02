package com.foliopulse.android.ui.transactions

import com.foliopulse.android.data.core.FakeFolioCore
import com.foliopulse.android.data.core.PortfolioRepository
import com.foliopulse.android.data.core.UniFFIFolioCoreGateway
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import uniffi.folio_pulse_uniffi.FfiPurchaseInputMode
import uniffi.folio_pulse_uniffi.FfiRecordPurchaseInput
import uniffi.folio_pulse_uniffi.FolioPulseException

@OptIn(ExperimentalCoroutinesApi::class)
class TransactionsViewModelTest {

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun loadsTransactionsFiltersByAssetAndReloadsOnMutations() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)

        val fake = FakeFolioCore(initialTransactions = FakeFolioCore.sampleTransactions())
        val gateway = UniFFIFolioCoreGateway(coreFactory = { fake }, ioDispatcher = dispatcher)
        val portfolioRepo = PortfolioRepository(gateway)
        portfolioRepo.loadDashboard()

        val viewModel = TransactionsViewModel(portfolioRepo)
        advanceUntilIdle()

        assertEquals(2, viewModel.uiState.value.transactions.size)
        assertEquals(3, viewModel.uiState.value.trackedAssets.size)
        assertNull(viewModel.uiState.value.selectedAssetId)

        viewModel.selectAssetFilter("BTC")
        advanceUntilIdle()
        assertEquals("BTC", viewModel.uiState.value.selectedAssetId)
        assertEquals(1, viewModel.uiState.value.transactions.size)
        assertEquals("BTC", viewModel.uiState.value.transactions.single().assetId)

        portfolioRepo.recordPurchase(
            FfiRecordPurchaseInput(
                assetId = "BTC",
                dateIso = "2026-12-31",
                inputMode = FfiPurchaseInputMode.BY_EUR_AMOUNT,
                amountOrQuantity = 250.0,
                manualUnitPriceEur = 90_000.0,
                feeEur = 1.0,
                notes = "Top-up",
            ),
        )
        advanceUntilIdle()
        assertEquals(2, viewModel.uiState.value.transactions.size)

        viewModel.selectAssetFilter(null)
        advanceUntilIdle()
        assertEquals(3, viewModel.uiState.value.transactions.size)
    }

    @Test
    fun handlesErrorAndRecoversOnRetry() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)

        val fake = FakeFolioCore(initialTransactions = FakeFolioCore.sampleTransactions()).apply {
            nextError = FolioPulseException.Storage("database busy")
        }
        val gateway = UniFFIFolioCoreGateway(coreFactory = { fake }, ioDispatcher = dispatcher)
        val portfolioRepo = PortfolioRepository(gateway)

        val viewModel = TransactionsViewModel(portfolioRepo)
        advanceUntilIdle()
        assertNotNull(viewModel.uiState.value.errorMessage)

        viewModel.refresh()
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.errorMessage)
        assertEquals(2, viewModel.uiState.value.transactions.size)
    }
}

package com.foliopulse.android.ui.holdings

import com.foliopulse.android.data.core.FakeFolioCore
import com.foliopulse.android.data.core.PortfolioRepository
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
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.folio_pulse_uniffi.FolioPulseException

@OptIn(ExperimentalCoroutinesApi::class)
class HoldingsFilterSortAndViewModelTest {

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun filtersAcrossCodeNameIsinCategoryAndSortsAllOptions() {
        val holdings = FakeFolioCore.sampleHoldings()

        assertEquals(
            listOf("IE00B4L5Y983"),
            filterAndSortHoldings(holdings, "ie00b4l5", HoldingSortOption.VALUE, false).map { it.asset.id },
        )
        assertEquals(
            listOf("BTC"),
            filterAndSortHoldings(holdings, "crypto", HoldingSortOption.VALUE, false).map { it.asset.id },
        )
        assertEquals(
            listOf("BTC", "IE00B4L5Y983"),
            filterAndSortHoldings(holdings, "", HoldingSortOption.PNL_EUR, false).map { it.asset.id },
        )
        assertEquals(
            listOf("BTC", "IE00B4L5Y983"),
            filterAndSortHoldings(holdings, "", HoldingSortOption.PNL_PCT, false).map { it.asset.id },
        )
        assertEquals(
            listOf("IE00B4L5Y983", "BTC"),
            filterAndSortHoldings(holdings, "", HoldingSortOption.DAILY_PCT, false).map { it.asset.id },
        )
        assertEquals(
            listOf("IE00B4L5Y983", "BTC"),
            filterAndSortHoldings(holdings, "", HoldingSortOption.ALLOCATION, false).map { it.asset.id },
        )
        assertEquals(
            listOf("BTC", "IE00B4L5Y983"),
            filterAndSortHoldings(holdings, "", HoldingSortOption.NAME, true).map { it.asset.id },
        )
    }

    @Test
    fun holdingsViewModelSearchesSortsAndRecoversGracefullyWhenOffline() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)

        val fake = FakeFolioCore()
        val gateway = UniFFIFolioCoreGateway(coreFactory = { fake }, ioDispatcher = dispatcher)
        val portfolioRepo = PortfolioRepository(gateway)
        portfolioRepo.loadDashboard()

        val viewModel = HoldingsViewModel(portfolioRepo)
        val messages = mutableListOf<String>()
        val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.events.collect { messages += it }
        }
        advanceUntilIdle()

        assertEquals(2, viewModel.uiState.value.filteredHoldings.size)
        assertEquals("IWDA", viewModel.uiState.value.filteredHoldings.first().asset.displayCode)

        viewModel.selectSort(HoldingSortOption.VALUE) // toggles ascending
        assertTrue(viewModel.uiState.value.sortAscending)
        assertEquals("BTC", viewModel.uiState.value.filteredHoldings.first().asset.displayCode)

        viewModel.onSearchQueryChange("MSCI")
        assertEquals(1, viewModel.uiState.value.filteredHoldings.size)
        assertEquals("IWDA", viewModel.uiState.value.filteredHoldings.single().asset.displayCode)

        viewModel.clearSearch()
        assertEquals(2, viewModel.uiState.value.filteredHoldings.size)

        fake.nextError = FolioPulseException.MarketData("offline")
        viewModel.refreshMarketData()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isRefreshing)
        assertEquals(2, viewModel.uiState.value.allHoldings.size)
        assertTrue(messages.any { it.contains("cached", ignoreCase = true) || it.contains("offline", ignoreCase = true) })
        collector.cancel()
    }
}

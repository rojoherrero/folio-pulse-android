package com.foliopulse.android.ui.purchase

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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.folio_pulse_uniffi.FfiPricePoint
import uniffi.folio_pulse_uniffi.FfiPurchaseInputMode
import uniffi.folio_pulse_uniffi.FolioPulseException
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class QuickPurchaseValidatorAndViewModelTest {

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun validatorParsesEuropeanDecimalsClampsMonthStepsAndComputesPreviews() {
        assertEquals(123.45, QuickPurchaseValidator.parseDecimal(" 123,45 ") ?: 0.0, 1e-6)
        assertNull(QuickPurchaseValidator.parseDecimal("abc"))

        val today = LocalDate.of(2026, 3, 31)
        assertEquals("2026-02-28", QuickPurchaseValidator.stepMonths("2026-03-31", -1L, today))
        assertEquals("2024-02-29", QuickPurchaseValidator.stepMonths("2024-03-31", -1L, today))

        val invalidAmount = QuickPurchaseValidator.validate(
            assetId = "BTC",
            dateIso = "2026-12-31",
            inputMode = FfiPurchaseInputMode.BY_EUR_AMOUNT,
            amountText = "0",
            unitPriceText = "90000",
            feeText = "0",
            notesText = "",
        )
        assertTrue(invalidAmount is PurchaseValidationResult.Invalid)

        val valid = QuickPurchaseValidator.validate(
            assetId = "BTC",
            dateIso = "2026-12-31",
            inputMode = FfiPurchaseInputMode.BY_EUR_AMOUNT,
            amountText = "500,00",
            unitPriceText = "85000.5",
            feeText = "1,50",
            notesText = "  DCA buy  ",
        )
        assertTrue(valid is PurchaseValidationResult.Valid)
        val input = (valid as PurchaseValidationResult.Valid).input
        assertEquals(500.0, input.amountOrQuantity, 1e-6)
        assertEquals(85_000.5, input.manualUnitPriceEur ?: 0.0, 1e-6)
        assertEquals(1.5, input.feeEur, 1e-6)
        assertEquals("DCA buy", input.notes)

        val previewByEur = QuickPurchaseValidator.computeLivePreview(
            inputMode = FfiPurchaseInputMode.BY_EUR_AMOUNT,
            amountText = "500",
            unitPriceText = "100",
            feeText = "2",
        )
        assertEquals("Est. quantity: 5 units @ €100.00 (+ €2.00 fee)", previewByEur)

        val previewByQty = QuickPurchaseValidator.computeLivePreview(
            inputMode = FfiPurchaseInputMode.BY_QUANTITY,
            amountText = "2.5",
            unitPriceText = "100",
            feeText = "0",
        )
        assertEquals("Gross total: €250.00 @ €100.00", previewByQty)
    }

    @Test
    fun viewModelAutoFetchesPriceSupportsOfflineManualOverrideAndSubmits() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)

        val fake = FakeFolioCore().apply {
            priceLookupHandler = { assetId, dateIso ->
                if (assetId == "BTC") {
                    FfiPricePoint(dateIso = "2026-12-30", priceEur = 90_000.0)
                } else {
                    FfiPricePoint(dateIso = dateIso, priceEur = 101.25)
                }
            }
        }
        val gateway = UniFFIFolioCoreGateway(coreFactory = { fake }, ioDispatcher = dispatcher)
        val portfolioRepo = PortfolioRepository(gateway)
        val syncRepo = SyncRepository(gateway)
        portfolioRepo.loadDashboard()
        syncRepo.refreshSyncStatus()

        val fixedToday = LocalDate.of(2026, 12, 31)
        val viewModel = QuickPurchaseViewModel(
            portfolioRepository = portfolioRepo,
            syncRepository = syncRepo,
            todayProvider = { fixedToday },
        )
        val events = mutableListOf<String>()
        val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.events.collect { events += it }
        }
        advanceUntilIdle()

        viewModel.open(preselectedAssetId = "BTC")
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isOpen)
        assertEquals("BTC", viewModel.uiState.value.selectedAssetId)
        assertEquals("2026-12-31", viewModel.uiState.value.dateIso)
        assertEquals("90000.0000", viewModel.uiState.value.unitPriceText)
        val matched = viewModel.uiState.value.priceLookupStatus as PriceLookupStatus.Matched
        assertFalse(matched.isExactDate)
        assertEquals("2026-12-30", matched.dateIso)

        // Date shortcut -1m & offline fallback to manual override
        fake.priceLookupError = FolioPulseException.MarketData("offline")
        viewModel.stepDateMinusOneMonth()
        advanceUntilIdle()
        assertEquals("2026-11-30", viewModel.uiState.value.dateIso)
        assertTrue(viewModel.uiState.value.priceLookupStatus is PriceLookupStatus.Unavailable)

        viewModel.onUnitPriceChange("88500")
        assertTrue(viewModel.uiState.value.isUnitPriceManuallyEdited)
        viewModel.onAmountChange("500")
        viewModel.onFeeChange("1.50")
        viewModel.onNotesChange("Offline buy")
        viewModel.submit()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isOpen)
        assertEquals(1, fake.recordedPurchases.size)
        assertEquals(88_500.0, fake.recordedPurchases.single().manualUnitPriceEur ?: 0.0, 1e-6)
        assertEquals(3uL, syncRepo.syncStatus.value?.totalPendingLocalChanges)
        assertTrue(events.any { it.contains("BTC") })
        collector.cancel()
    }

    @Test
    fun viewModelRetainsFormAndShowsErrorWhenSubmitFails() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)

        val fake = FakeFolioCore()
        val gateway = UniFFIFolioCoreGateway(coreFactory = { fake }, ioDispatcher = dispatcher)
        val portfolioRepo = PortfolioRepository(gateway)
        val syncRepo = SyncRepository(gateway)
        portfolioRepo.loadDashboard()

        val viewModel = QuickPurchaseViewModel(
            portfolioRepository = portfolioRepo,
            syncRepository = syncRepo,
            todayProvider = { LocalDate.of(2026, 12, 31) },
        )
        advanceUntilIdle()

        viewModel.open(preselectedAssetId = "IE00B4L5Y983")
        advanceUntilIdle()
        viewModel.onAmountChange("250")

        fake.nextError = FolioPulseException.Validation("Invalid date")
        viewModel.submit()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isOpen)
        assertNotNull(viewModel.uiState.value.validationError)
        assertEquals("250", viewModel.uiState.value.amountOrQuantityText)
    }
}

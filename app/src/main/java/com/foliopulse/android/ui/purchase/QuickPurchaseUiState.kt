package com.foliopulse.android.ui.purchase

import uniffi.folio_pulse_uniffi.FfiAsset
import uniffi.folio_pulse_uniffi.FfiPurchaseInputMode

sealed interface PriceLookupStatus {
    data object Idle : PriceLookupStatus
    data object Loading : PriceLookupStatus
    data class Matched(
        val dateIso: String,
        val priceEur: Double,
        val isExactDate: Boolean,
    ) : PriceLookupStatus

    data class Unavailable(val reason: String) : PriceLookupStatus
}

data class QuickPurchaseUiState(
    val isOpen: Boolean = false,
    val trackedAssets: List<FfiAsset> = emptyList(),
    val selectedAssetId: String? = null,
    val dateIso: String = "",
    val inputMode: FfiPurchaseInputMode = FfiPurchaseInputMode.BY_EUR_AMOUNT,
    val amountOrQuantityText: String = "",
    val unitPriceText: String = "",
    val isUnitPriceManuallyEdited: Boolean = false,
    val feeText: String = "0",
    val notesText: String = "",
    val priceLookupStatus: PriceLookupStatus = PriceLookupStatus.Idle,
    val bannerNotice: String? = null,
    val validationError: String? = null,
    val isSubmitting: Boolean = false,
) {
    val selectedAsset: FfiAsset?
        get() = trackedAssets.firstOrNull { it.id == selectedAssetId }

    val livePreviewText: String?
        get() = QuickPurchaseValidator.computeLivePreview(
            inputMode = inputMode,
            amountText = amountOrQuantityText,
            unitPriceText = unitPriceText,
            feeText = feeText,
        )
}

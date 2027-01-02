package com.foliopulse.android.ui.purchase

import com.foliopulse.android.ui.common.FolioFormatters
import uniffi.folio_pulse_uniffi.FfiPurchaseInputMode
import uniffi.folio_pulse_uniffi.FfiRecordPurchaseInput
import java.time.LocalDate

sealed interface PurchaseValidationResult {
    data class Valid(val input: FfiRecordPurchaseInput) : PurchaseValidationResult
    data class Invalid(val message: String) : PurchaseValidationResult
}

/**
 * Pure validation, decimal parsing, date stepping, and live preview helpers
 * for the Quick Purchase sheet.
 */
object QuickPurchaseValidator {

    private const val FEE_PREVIEW_THRESHOLD = 0.004

    fun parseDecimal(raw: String): Double? {
        val normalized = raw.trim().replace(',', '.')
        if (normalized.isEmpty()) return null
        val parsed = normalized.toDoubleOrNull() ?: return null
        return parsed.takeIf { it.isFinite() }
    }

    fun stepMonths(dateIso: String, deltaMonths: Long, today: LocalDate): String {
        val baseDate = FolioFormatters.parseIsoDate(dateIso) ?: today
        return baseDate.plusMonths(deltaMonths).toString()
    }

    fun validate(
        assetId: String?,
        dateIso: String,
        inputMode: FfiPurchaseInputMode,
        amountText: String,
        unitPriceText: String,
        feeText: String,
        notesText: String,
    ): PurchaseValidationResult {
        val resolvedAssetId = assetId?.trim()?.takeIf { it.isNotEmpty() }
            ?: return PurchaseValidationResult.Invalid("Select a tracked asset first.")

        val trimmedDate = dateIso.trim()
        if (FolioFormatters.parseIsoDate(trimmedDate) == null) {
            return PurchaseValidationResult.Invalid("Enter a valid date (YYYY-MM-DD).")
        }

        val amount = parseDecimal(amountText)
        if (amount == null || amount <= 0.0) {
            val message = when (inputMode) {
                FfiPurchaseInputMode.BY_EUR_AMOUNT -> "Enter a EUR amount greater than 0."
                FfiPurchaseInputMode.BY_QUANTITY -> "Enter a quantity greater than 0."
            }
            return PurchaseValidationResult.Invalid(message)
        }

        val trimmedPrice = unitPriceText.trim()
        val manualUnitPriceEur = if (trimmedPrice.isEmpty()) {
            null
        } else {
            parseDecimal(trimmedPrice)?.takeIf { it > 0.0 }
                ?: return PurchaseValidationResult.Invalid(
                    "Unit price must be a positive EUR number or left blank.",
                )
        }

        val trimmedFee = feeText.trim()
        val feeEur = if (trimmedFee.isEmpty()) {
            0.0
        } else {
            parseDecimal(trimmedFee)?.takeIf { it >= 0.0 }
                ?: return PurchaseValidationResult.Invalid("Fee must be 0 or greater.")
        }

        return PurchaseValidationResult.Valid(
            FfiRecordPurchaseInput(
                assetId = resolvedAssetId,
                dateIso = trimmedDate,
                inputMode = inputMode,
                amountOrQuantity = amount,
                manualUnitPriceEur = manualUnitPriceEur,
                feeEur = feeEur,
                notes = notesText.trim(),
            ),
        )
    }

    fun computeLivePreview(
        inputMode: FfiPurchaseInputMode,
        amountText: String,
        unitPriceText: String,
        feeText: String,
    ): String? {
        val amount = parseDecimal(amountText)?.takeIf { it > 0.0 } ?: return null
        val price = parseDecimal(unitPriceText)?.takeIf { it > 0.0 } ?: return null
        val fee = parseDecimal(feeText)?.takeIf { it > FEE_PREVIEW_THRESHOLD } ?: 0.0
        val feeSuffix = if (fee > FEE_PREVIEW_THRESHOLD) {
            " (+ ${FolioFormatters.formatEur(fee)} fee)"
        } else {
            ""
        }

        return when (inputMode) {
            FfiPurchaseInputMode.BY_EUR_AMOUNT -> {
                val qty = FolioFormatters.formatQuantity(amount / price)
                "Est. quantity: $qty units @ ${FolioFormatters.formatEur(price)}$feeSuffix"
            }

            FfiPurchaseInputMode.BY_QUANTITY -> {
                val gross = FolioFormatters.formatEur(amount * price)
                "Gross total: $gross @ ${FolioFormatters.formatEur(price)}$feeSuffix"
            }
        }
    }
}

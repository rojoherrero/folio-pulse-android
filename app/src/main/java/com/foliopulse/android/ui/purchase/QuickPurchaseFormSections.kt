package com.foliopulse.android.ui.purchase

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.foliopulse.android.ui.common.AssetTypeBadge
import com.foliopulse.android.ui.common.FolioFormatters
import com.foliopulse.android.ui.common.SelectablePill
import com.foliopulse.android.ui.theme.FolioColors
import uniffi.folio_pulse_uniffi.FfiAsset
import uniffi.folio_pulse_uniffi.FfiPurchaseInputMode

@Composable
internal fun folioPurchaseTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = FolioColors.BgInput,
    unfocusedContainerColor = FolioColors.BgInput,
    disabledContainerColor = FolioColors.BgInput,
    focusedBorderColor = FolioColors.AccentBlue,
    unfocusedBorderColor = FolioColors.BorderSubtle,
    errorBorderColor = FolioColors.NegativeRed,
    focusedTextColor = FolioColors.TextPrimary,
    unfocusedTextColor = FolioColors.TextPrimary,
    focusedLabelColor = FolioColors.AccentBlue,
    unfocusedLabelColor = FolioColors.TextSecondary,
    focusedPlaceholderColor = FolioColors.TextMuted,
    unfocusedPlaceholderColor = FolioColors.TextMuted,
    cursorColor = FolioColors.AccentBlue,
)

@Composable
internal fun AssetSelectorSection(
    trackedAssets: List<FfiAsset>,
    selectedAsset: FfiAsset?,
    onSelectAsset: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Asset",
            style = MaterialTheme.typography.labelLarge,
            color = FolioColors.TextSecondary,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(trackedAssets, key = { it.id }) { asset ->
                SelectablePill(
                    label = asset.displayCode.ifBlank { asset.ticker },
                    selected = asset.id == selectedAsset?.id,
                    onClick = { onSelectAsset(asset.id) },
                )
            }
        }
        if (selectedAsset != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AssetTypeBadge(assetType = selectedAsset.assetType)
                Text(
                    text = selectedAsset.name,
                    style = MaterialTheme.typography.bodySmall,
                    color = FolioColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun PurchaseModeAndAmountSection(
    inputMode: FfiPurchaseInputMode,
    amountText: String,
    onSelectInputMode: (FfiPurchaseInputMode) -> Unit,
    onAmountChange: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SelectablePill(
                label = "By EUR Amount",
                selected = inputMode == FfiPurchaseInputMode.BY_EUR_AMOUNT,
                onClick = { onSelectInputMode(FfiPurchaseInputMode.BY_EUR_AMOUNT) },
                modifier = Modifier.weight(1f),
            )
            SelectablePill(
                label = "By Quantity",
                selected = inputMode == FfiPurchaseInputMode.BY_QUANTITY,
                onClick = { onSelectInputMode(FfiPurchaseInputMode.BY_QUANTITY) },
                modifier = Modifier.weight(1f),
            )
        }

        val amountLabel = when (inputMode) {
            FfiPurchaseInputMode.BY_EUR_AMOUNT -> "EUR Amount (€)"
            FfiPurchaseInputMode.BY_QUANTITY -> "Quantity (Units)"
        }
        OutlinedTextField(
            value = amountText,
            onValueChange = onAmountChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(amountLabel) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            colors = folioPurchaseTextFieldColors(),
        )
    }
}

@Composable
internal fun UnitPriceLookupSection(
    unitPriceText: String,
    lookupStatus: PriceLookupStatus,
    livePreviewText: String?,
    onUnitPriceChange: (String) -> Unit,
    onFetchPrice: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = unitPriceText,
                onValueChange = onUnitPriceChange,
                modifier = Modifier.weight(1f),
                label = { Text("Unit Price (EUR)") },
                placeholder = { Text("Auto or manual EUR price") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = folioPurchaseTextFieldColors(),
            )
            OutlinedButton(
                onClick = onFetchPrice,
                enabled = lookupStatus !is PriceLookupStatus.Loading,
                modifier = Modifier.height(54.dp),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, FolioColors.BorderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = FolioColors.BgElevated,
                    contentColor = FolioColors.TextPrimary,
                ),
                contentPadding = PaddingValues(horizontal = 14.dp),
            ) {
                if (lookupStatus is PriceLookupStatus.Loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = FolioColors.AccentCyan,
                    )
                } else {
                    Text("Fetch", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        PriceLookupStatusText(lookupStatus = lookupStatus)

        if (livePreviewText != null) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                color = FolioColors.BgElevated,
                border = BorderStroke(1.dp, FolioColors.BorderSubtle),
            ) {
                Text(
                    text = livePreviewText,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = FolioColors.AccentCyan,
                )
            }
        }
    }
}

@Composable
private fun PriceLookupStatusText(lookupStatus: PriceLookupStatus) {
    when (lookupStatus) {
        PriceLookupStatus.Idle, PriceLookupStatus.Loading -> Unit
        is PriceLookupStatus.Matched -> {
            val (text, color) = if (lookupStatus.isExactDate) {
                "Historical EUR price on ${lookupStatus.dateIso}: ${FolioFormatters.formatEur(lookupStatus.priceEur)}" to
                    FolioColors.PositiveGreen
            } else {
                "Nearest trading day ${lookupStatus.dateIso}: ${FolioFormatters.formatEur(lookupStatus.priceEur)}" to
                    FolioColors.AccentCyan
            }
            Text(text = text, style = MaterialTheme.typography.bodySmall, color = color)
        }

        is PriceLookupStatus.Unavailable -> {
            Text(
                text = "Offline / unavailable — enter EUR unit price manually",
                style = MaterialTheme.typography.bodySmall,
                color = FolioColors.WarningAmber,
            )
        }
    }
}

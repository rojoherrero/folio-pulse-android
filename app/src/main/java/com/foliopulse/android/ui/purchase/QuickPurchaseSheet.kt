package com.foliopulse.android.ui.purchase

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.foliopulse.android.ui.common.EmptyStateCard
import com.foliopulse.android.ui.theme.FolioColors
import uniffi.folio_pulse_uniffi.FfiPurchaseInputMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickPurchaseSheet(
    uiState: QuickPurchaseUiState,
    onDismiss: () -> Unit,
    onSelectAsset: (String) -> Unit,
    onDateIsoChange: (String) -> Unit,
    onSelectToday: () -> Unit,
    onStepMinusOneMonth: () -> Unit,
    onSelectInputMode: (FfiPurchaseInputMode) -> Unit,
    onAmountChange: (String) -> Unit,
    onUnitPriceChange: (String) -> Unit,
    onFetchPrice: () -> Unit,
    onFeeChange: (String) -> Unit,
    onNotesChange: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    if (!uiState.isOpen) return

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showDatePicker by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = FolioColors.BgPanel,
        contentColor = FolioColors.TextPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SheetHeader(onDismiss = onDismiss)

            uiState.bannerNotice?.let { notice ->
                NoticeBannerCard(message = notice)
            }

            if (uiState.trackedAssets.isEmpty()) {
                EmptyStateCard(
                    title = "No tracked assets yet",
                    message = "Tracked ETFs, ETCs, and Bitcoin are managed on Folio Pulse Linux Desktop and synced to Android over your home Wi-Fi.",
                )
            } else {
                AssetSelectorSection(
                    trackedAssets = uiState.trackedAssets,
                    selectedAsset = uiState.selectedAsset,
                    onSelectAsset = onSelectAsset,
                )

                PurchaseDateSection(
                    dateIso = uiState.dateIso,
                    onDateIsoChange = onDateIsoChange,
                    onOpenDatePicker = { showDatePicker = true },
                    onStepMinusOneMonth = onStepMinusOneMonth,
                    onSelectToday = onSelectToday,
                )

                PurchaseModeAndAmountSection(
                    inputMode = uiState.inputMode,
                    amountText = uiState.amountOrQuantityText,
                    onSelectInputMode = onSelectInputMode,
                    onAmountChange = onAmountChange,
                )

                UnitPriceLookupSection(
                    unitPriceText = uiState.unitPriceText,
                    lookupStatus = uiState.priceLookupStatus,
                    livePreviewText = uiState.livePreviewText,
                    onUnitPriceChange = onUnitPriceChange,
                    onFetchPrice = onFetchPrice,
                )

                OutlinedTextField(
                    value = uiState.feeText,
                    onValueChange = onFeeChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Fee (EUR, optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = folioPurchaseTextFieldColors(),
                )

                OutlinedTextField(
                    value = uiState.notesText,
                    onValueChange = onNotesChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Notes (optional)") },
                    singleLine = false,
                    maxLines = 2,
                    colors = folioPurchaseTextFieldColors(),
                )
            }

            uiState.validationError?.let { error ->
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = FolioColors.NegativeRed,
                )
            }

            Button(
                onClick = onSubmit,
                enabled = !uiState.isSubmitting && uiState.trackedAssets.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = FolioColors.AccentBlue,
                    contentColor = FolioColors.TextPrimary,
                    disabledContainerColor = FolioColors.BgElevated,
                    disabledContentColor = FolioColors.TextMuted,
                ),
            ) {
                if (uiState.isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = FolioColors.TextPrimary,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = if (uiState.isSubmitting) "Saving…" else "Save Purchase",
                    style = MaterialTheme.typography.titleSmall,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showDatePicker) {
        PurchaseDatePickerDialog(
            initialDateIso = uiState.dateIso,
            onDismiss = { showDatePicker = false },
            onConfirmDate = onDateIsoChange,
        )
    }
}

@Composable
private fun SheetHeader(onDismiss: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = "Quick Purchase",
            style = MaterialTheme.typography.headlineSmall,
            color = FolioColors.TextPrimary,
        )
        IconButton(onClick = onDismiss) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Close quick purchase",
                tint = FolioColors.TextSecondary,
            )
        }
    }
}

@Composable
private fun NoticeBannerCard(message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = FolioColors.BadgeDueBg,
        border = BorderStroke(1.dp, FolioColors.WarningAmber),
    ) {
        Text(
            text = message,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            style = MaterialTheme.typography.bodySmall,
            color = FolioColors.WarningAmber,
        )
    }
}

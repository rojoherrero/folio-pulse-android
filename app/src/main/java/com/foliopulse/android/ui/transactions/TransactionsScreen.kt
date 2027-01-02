package com.foliopulse.android.ui.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.foliopulse.android.ui.common.EmptyStateCard
import com.foliopulse.android.ui.common.FolioCard
import com.foliopulse.android.ui.common.FolioFormatters
import com.foliopulse.android.ui.common.SelectablePill
import com.foliopulse.android.ui.common.TransactionKindBadge
import com.foliopulse.android.ui.theme.FolioColors
import com.foliopulse.android.ui.theme.LocalFolioColors
import uniffi.folio_pulse_uniffi.FfiTransaction

private const val FEE_DISPLAY_THRESHOLD = 0.004

@Composable
fun TransactionsScreen(
    uiState: TransactionsUiState,
    onSelectAssetFilter: (String?) -> Unit,
    onRetry: () -> Unit,
    onAddBuyClick: (preselectedAssetId: String?) -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "filter_all") {
                    SelectablePill(
                        label = "All",
                        selected = uiState.selectedAssetId == null,
                        onClick = { onSelectAssetFilter(null) },
                    )
                }
                items(
                    items = uiState.trackedAssets,
                    key = { it.id },
                ) { asset ->
                    SelectablePill(
                        label = asset.displayCode,
                        selected = uiState.selectedAssetId == asset.id,
                        onClick = { onSelectAssetFilter(asset.id) },
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                when {
                    uiState.isLoading -> {
                        CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.Center),
                            color = FolioColors.AccentBlue,
                        )
                    }

                    uiState.errorMessage != null -> {
                        TransactionsErrorCard(
                            message = uiState.errorMessage,
                            onRetry = onRetry,
                            modifier = Modifier.padding(16.dp),
                        )
                    }

                    uiState.transactions.isEmpty() -> {
                        val (title, message) = if (uiState.selectedAssetId == null) {
                            "No transactions yet" to
                                "Tap + Buy to record a purchase or sync your ledger from desktop."
                        } else {
                            "No transactions for this asset" to
                                "No recorded purchases or sales for the selected asset yet."
                        }
                        EmptyStateCard(
                            title = title,
                            message = message,
                            modifier = Modifier.padding(16.dp),
                        )
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                top = 8.dp,
                                end = 16.dp,
                                bottom = 88.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(
                                items = uiState.transactions,
                                key = { it.id },
                            ) { transaction ->
                                TransactionCard(transaction = transaction)
                            }
                        }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = { onAddBuyClick(uiState.selectedAssetId) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
            containerColor = FolioColors.AccentBlue,
            contentColor = Color.White,
            icon = {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = "Record purchase",
                )
            },
            text = { Text(text = "+ Buy") },
        )
    }
}

@Composable
private fun TransactionCard(
    transaction: FfiTransaction,
    modifier: Modifier = Modifier,
) {
    val folioColors = LocalFolioColors.current
    val hasFee = transaction.feeEur > FEE_DISPLAY_THRESHOLD
    val hasNotes = transaction.notes.isNotBlank()

    FolioCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TransactionKindBadge(kind = transaction.kind)
                    Text(
                        text = transaction.assetDisplayCode,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = transaction.dateIso,
                    style = MaterialTheme.typography.bodySmall,
                    color = folioColors.textSecondary,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }

            Text(
                text = transaction.assetName,
                style = MaterialTheme.typography.bodySmall,
                color = folioColors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${FolioFormatters.formatQuantity(transaction.quantity)} @ " +
                        FolioFormatters.formatEur(transaction.unitPriceEur),
                    style = MaterialTheme.typography.bodyMedium,
                    color = folioColors.textSecondary,
                )
                Text(
                    text = FolioFormatters.formatEur(transaction.netCashFlowEur),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            if (hasFee || hasNotes) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (hasFee) {
                        Text(
                            text = "Fee ${FolioFormatters.formatEur(transaction.feeEur)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = folioColors.textSecondary,
                        )
                    }
                    if (hasNotes) {
                        Text(
                            text = transaction.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = folioColors.textMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TransactionsErrorCard(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val folioColors = LocalFolioColors.current
    FolioCard(
        modifier = modifier,
        borderColor = folioColors.negative,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Unable to load transactions",
                style = MaterialTheme.typography.titleMedium,
                color = folioColors.negative,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = folioColors.textSecondary,
            )
            Button(onClick = onRetry) {
                Text(text = "Retry")
            }
        }
    }
}

package com.foliopulse.android.ui.holdings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.foliopulse.android.ui.common.EmptyStateCard
import com.foliopulse.android.ui.common.SelectablePill
import com.foliopulse.android.ui.theme.FolioColors
import com.foliopulse.android.ui.theme.LocalFolioColors
import uniffi.folio_pulse_uniffi.FfiAsset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HoldingsScreen(
    uiState: HoldingsUiState,
    onSearchQueryChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    onSelectSort: (HoldingSortOption) -> Unit,
    onRefresh: () -> Unit,
    onQuickBuyClick: (FfiAsset) -> Unit,
) {
    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            HoldingsSearchBar(
                query = uiState.searchQuery,
                onQueryChange = onSearchQueryChange,
                onClear = onClearSearch,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )

            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(
                    items = HoldingSortOption.entries,
                    key = { it.name },
                ) { option ->
                    val selected = option == uiState.sortOption
                    val label = if (selected) {
                        val arrow = if (uiState.sortAscending) "↑" else "↓"
                        "${option.label} $arrow"
                    } else {
                        option.label
                    }
                    SelectablePill(
                        label = label,
                        selected = selected,
                        onClick = { onSelectSort(option) },
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    top = 8.dp,
                    end = 16.dp,
                    bottom = 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when {
                    uiState.allHoldings.isEmpty() -> {
                        item(key = "empty_holdings") {
                            EmptyStateCard(
                                title = "No active holdings",
                                message = "Record a purchase or sync with your desktop to view your EUR portfolio holdings.",
                            )
                        }
                    }

                    uiState.filteredHoldings.isEmpty() -> {
                        item(key = "empty_search") {
                            EmptyStateCard(
                                title = "No matching holdings",
                                message = "No holdings match \"${uiState.searchQuery.trim()}\".",
                                action = {
                                    OutlinedButton(
                                        onClick = onClearSearch,
                                        border = BorderStroke(1.dp, FolioColors.AccentBlue),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            contentColor = FolioColors.AccentBlue,
                                        ),
                                    ) {
                                        Text(text = "Clear Search")
                                    }
                                },
                            )
                        }
                    }

                    else -> {
                        items(
                            items = uiState.filteredHoldings,
                            key = { it.asset.id },
                        ) { holding ->
                            HoldingCard(
                                holding = holding,
                                onQuickBuyClick = onQuickBuyClick,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HoldingsSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val folioColors = LocalFolioColors.current
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier,
        singleLine = true,
        shape = RoundedCornerShape(8.dp),
        textStyle = MaterialTheme.typography.bodyMedium,
        placeholder = {
            Text(
                text = "Search code, name, ISIN, category…",
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = "Search holdings",
            )
        },
        trailingIcon = if (query.isNotEmpty()) {
            {
                IconButton(onClick = onClear) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Clear search",
                    )
                }
            }
        } else {
            null
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = FolioColors.BgInput,
            unfocusedContainerColor = FolioColors.BgInput,
            focusedBorderColor = FolioColors.AccentBlue,
            unfocusedBorderColor = folioColors.borderSubtle,
            focusedTextColor = MaterialTheme.colorScheme.onSurface,
            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
            cursorColor = FolioColors.AccentBlue,
            focusedLeadingIconColor = FolioColors.AccentBlue,
            unfocusedLeadingIconColor = folioColors.textMuted,
            focusedTrailingIconColor = folioColors.textSecondary,
            unfocusedTrailingIconColor = folioColors.textSecondary,
            focusedPlaceholderColor = folioColors.textMuted,
            unfocusedPlaceholderColor = folioColors.textMuted,
        ),
    )
}

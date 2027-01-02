package com.foliopulse.android.ui.holdings

import uniffi.folio_pulse_uniffi.FfiHoldingSnapshot
import java.util.Locale

enum class HoldingSortOption(
    val label: String,
    val defaultAscending: Boolean,
) {
    VALUE("Value", false),
    PNL_EUR("P&L €", false),
    PNL_PCT("P&L %", false),
    DAILY_PCT("Daily %", false),
    ALLOCATION("Weight", false),
    NAME("Name", true),
}

fun filterAndSortHoldings(
    holdings: List<FfiHoldingSnapshot>,
    query: String,
    sortOption: HoldingSortOption,
    ascending: Boolean,
): List<FfiHoldingSnapshot> {
    val normalizedQuery = query.trim().lowercase(Locale.ROOT)
    val filtered = if (normalizedQuery.isEmpty()) {
        holdings
    } else {
        holdings.filter { it.matchesQuery(normalizedQuery) }
    }

    return filtered.sortedWith { left, right ->
        val primary = compareBySortOption(left, right, sortOption)
        val directed = if (ascending) primary else -primary.coerceIn(-1, 1)
        if (directed != 0) directed else left.asset.id.compareTo(right.asset.id)
    }
}

private fun FfiHoldingSnapshot.matchesQuery(normalizedQuery: String): Boolean {
    val currentAsset = asset
    return currentAsset.displayCode.lowercase(Locale.ROOT).contains(normalizedQuery) ||
        currentAsset.name.lowercase(Locale.ROOT).contains(normalizedQuery) ||
        currentAsset.ticker.lowercase(Locale.ROOT).contains(normalizedQuery) ||
        currentAsset.isin.orEmpty().lowercase(Locale.ROOT).contains(normalizedQuery) ||
        currentAsset.category.lowercase(Locale.ROOT).contains(normalizedQuery)
}

private fun compareBySortOption(
    left: FfiHoldingSnapshot,
    right: FfiHoldingSnapshot,
    sortOption: HoldingSortOption,
): Int = when (sortOption) {
    HoldingSortOption.VALUE -> left.marketValueEur.compareTo(right.marketValueEur)
    HoldingSortOption.PNL_EUR -> left.unrealizedPnlEur.compareTo(right.unrealizedPnlEur)
    HoldingSortOption.PNL_PCT -> left.unrealizedPnlPct.compareTo(right.unrealizedPnlPct)
    HoldingSortOption.DAILY_PCT -> left.dailyChangePct.compareTo(right.dailyChangePct)
    HoldingSortOption.ALLOCATION -> left.weightPct.compareTo(right.weightPct)
    HoldingSortOption.NAME -> left.asset.name.lowercase(Locale.ROOT)
        .compareTo(right.asset.name.lowercase(Locale.ROOT))
}

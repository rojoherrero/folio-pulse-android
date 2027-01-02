package com.foliopulse.android.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.foliopulse.android.ui.common.FolioCard
import com.foliopulse.android.ui.common.FolioFormatters
import com.foliopulse.android.ui.common.SelectablePill
import com.foliopulse.android.ui.theme.FolioColors
import com.foliopulse.android.ui.theme.LocalFolioColors
import uniffi.folio_pulse_uniffi.FfiBuyMarker
import uniffi.folio_pulse_uniffi.FfiHistoryPoint
import uniffi.folio_pulse_uniffi.FfiTimeframe
import java.time.temporal.ChronoUnit

@Composable
fun PerformanceChartCard(
    history: List<FfiHistoryPoint>,
    buyMarkers: List<FfiBuyMarker>,
    selectedTimeframe: FfiTimeframe,
    showBuyMarkers: Boolean,
    isSwitching: Boolean,
    onSelectTimeframe: (FfiTimeframe) -> Unit,
    onToggleBuyMarkers: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val folioColors = LocalFolioColors.current
    var selectedIndex by remember(history, selectedTimeframe) { mutableStateOf<Int?>(null) }
    val markersByDate = remember(buyMarkers) { buyMarkers.associateBy { it.dateIso } }

    FolioCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Portfolio Performance (EUR)",
                    style = MaterialTheme.typography.titleMedium,
                    color = FolioColors.TextPrimary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(8.dp))
                BuyMarkersToggleChip(
                    selected = showBuyMarkers,
                    onClick = onToggleBuyMarkers,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FfiTimeframe.entries.forEach { timeframe ->
                    SelectablePill(
                        label = FolioFormatters.formatTimeframeLabel(timeframe),
                        selected = timeframe == selectedTimeframe,
                        onClick = { onSelectTimeframe(timeframe) },
                    )
                }
            }

            if (history.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (isSwitching) {
                            "Updating performance history…"
                        } else {
                            "No EUR performance history for this timeframe yet."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = folioColors.textMuted,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                val activeIndex = selectedIndex?.coerceIn(0, history.lastIndex) ?: history.lastIndex
                val activePoint = history[activeIndex]
                val activeMarker = if (showBuyMarkers) markersByDate[activePoint.dateIso] else null

                InspectionStrip(
                    point = activePoint,
                    marker = activeMarker,
                    isPinned = selectedIndex != null,
                )

                val bounds = remember(history) { computeChartYBounds(history) }
                PerformanceChartPlot(
                    history = history,
                    markersByDate = markersByDate,
                    showBuyMarkers = showBuyMarkers,
                    bounds = bounds,
                    selectedIndex = selectedIndex,
                    onToggleIndex = { idx ->
                        selectedIndex = if (selectedIndex == idx) null else idx
                    },
                    onScrubIndex = { idx -> selectedIndex = idx },
                )

                XAxisLabels(history = history)
                PerformanceLegend(showBuyMarkers = showBuyMarkers)
            }
        }
    }
}

@Composable
private fun BuyMarkersToggleChip(
    selected: Boolean,
    onClick: () -> Unit,
) {
    val folioColors = LocalFolioColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(6.dp),
        color = if (selected) FolioColors.AccentCyan.copy(alpha = 0.16f) else folioColors.bgElevated,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) FolioColors.AccentCyan else folioColors.borderSubtle,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (selected) FolioColors.AccentCyan else folioColors.textMuted),
            )
            Text(
                text = "Buy Markers",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) FolioColors.TextPrimary else folioColors.textSecondary,
            )
        }
    }
}

@Composable
private fun InspectionStrip(
    point: FfiHistoryPoint,
    marker: FfiBuyMarker?,
    isPinned: Boolean,
) {
    val folioColors = LocalFolioColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = folioColors.bgElevated,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isPinned) point.dateIso else "${point.dateIso} · Latest",
                    style = MaterialTheme.typography.labelMedium,
                    color = folioColors.textMuted,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = FolioFormatters.formatEur(point.marketValueEur),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = FolioColors.AccentBlue,
                    )
                    Text(
                        text = "Cost ${FolioFormatters.formatEur(point.costBasisEur)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = folioColors.textSecondary,
                    )
                }
            }
            if (marker != null) {
                Text(
                    text = marker.summaryLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = FolioColors.AccentCyan,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun XAxisLabels(history: List<FfiHistoryPoint>) {
    val folioColors = LocalFolioColors.current
    val useMonthYear = remember(history) {
        val start = FolioFormatters.parseIsoDate(history.first().dateIso)
        val end = FolioFormatters.parseIsoDate(history.last().dateIso)
        start != null && end != null && ChronoUnit.DAYS.between(start, end) > 365L
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 58.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = FolioFormatters.formatChartAxisDate(history.first().dateIso, useMonthYear),
            style = MaterialTheme.typography.labelMedium,
            color = folioColors.textMuted,
        )
        if (history.size > 1) {
            Text(
                text = FolioFormatters.formatChartAxisDate(history.last().dateIso, useMonthYear),
                style = MaterialTheme.typography.labelMedium,
                color = folioColors.textMuted,
            )
        }
    }
}

@Composable
private fun PerformanceLegend(showBuyMarkers: Boolean) {
    val folioColors = LocalFolioColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LegendSwatch(color = FolioColors.AccentBlue, label = "Portfolio Value", isCircle = false)
        LegendSwatch(color = FolioColors.TextSecondary, label = "Cost Basis", isCircle = false)
        LegendSwatch(
            color = if (showBuyMarkers) FolioColors.AccentCyan else folioColors.textMuted,
            label = "Buy / DCA",
            isCircle = true,
        )
    }
}

@Composable
private fun LegendSwatch(
    color: Color,
    label: String,
    isCircle: Boolean,
) {
    val folioColors = LocalFolioColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (isCircle) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(color),
            )
        } else {
            Box(
                modifier = Modifier
                    .width(12.dp)
                    .height(2.5.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(color),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = folioColors.textSecondary,
        )
    }
}

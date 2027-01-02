package com.foliopulse.android.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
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
import uniffi.folio_pulse_uniffi.FfiAllocationMode
import uniffi.folio_pulse_uniffi.FfiAllocationSlice

@Composable
fun AllocationDonutCard(
    slices: List<FfiAllocationSlice>,
    totalValueEur: Double,
    selectedMode: FfiAllocationMode,
    onSelectMode: (FfiAllocationMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val folioColors = LocalFolioColors.current
    var selectedIndex by remember(selectedMode, slices) { mutableStateOf<Int?>(null) }
    val segments = remember(slices) { buildDonutSegments(slices) }

    FolioCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Allocation",
                    style = MaterialTheme.typography.titleMedium,
                    color = FolioColors.TextPrimary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FfiAllocationMode.entries.forEach { mode ->
                        SelectablePill(
                            label = FolioFormatters.formatAllocationModeLabel(mode),
                            selected = mode == selectedMode,
                            onClick = { onSelectMode(mode) },
                        )
                    }
                }
            }

            if (slices.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No active EUR holdings to allocate yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = folioColors.textMuted,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                val activeSlice = selectedIndex?.let { slices.getOrNull(it) }
                DonutChartWithCenterLabel(
                    segments = segments,
                    selectedIndex = selectedIndex,
                    activeSlice = activeSlice,
                    totalValueEur = totalValueEur,
                    onToggleSelect = { hit ->
                        selectedIndex = if (selectedIndex == hit) null else hit
                    },
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    slices.forEachIndexed { index, slice ->
                        val color = FolioColors.ChartPalette[index % FolioColors.ChartPalette.size]
                        AllocationLegendRow(
                            slice = slice,
                            color = color,
                            selected = selectedIndex == index,
                            onClick = {
                                selectedIndex = if (selectedIndex == index) null else index
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AllocationLegendRow(
    slice: FfiAllocationSlice,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val folioColors = LocalFolioColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(6.dp),
        color = if (selected) FolioColors.SelectionFill else Color.Transparent,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(color),
            )
            Text(
                text = slice.label,
                style = MaterialTheme.typography.bodyMedium,
                color = FolioColors.TextPrimary,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = FolioFormatters.formatEur(slice.valueEur),
                style = MaterialTheme.typography.bodySmall,
                color = folioColors.textMuted,
            )
            Text(
                text = FolioFormatters.formatWeightPct(slice.weightPct),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = FolioColors.TextPrimary,
                modifier = Modifier.widthIn(min = 48.dp),
                textAlign = TextAlign.End,
            )
        }
    }
}

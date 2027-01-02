package com.foliopulse.android.ui.holdings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.foliopulse.android.ui.common.AssetTypeBadge
import com.foliopulse.android.ui.common.FolioCard
import com.foliopulse.android.ui.common.FolioFormatters
import com.foliopulse.android.ui.common.FolioPillBadge
import com.foliopulse.android.ui.theme.FolioColors
import com.foliopulse.android.ui.theme.LocalFolioColors
import uniffi.folio_pulse_uniffi.FfiAsset
import uniffi.folio_pulse_uniffi.FfiHoldingSnapshot

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HoldingCard(
    holding: FfiHoldingSnapshot,
    onQuickBuyClick: (FfiAsset) -> Unit,
    modifier: Modifier = Modifier,
) {
    val folioColors = LocalFolioColors.current
    val asset = holding.asset

    FolioCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = asset.displayCode,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.align(Alignment.CenterVertically),
                    )
                    AssetTypeBadge(
                        assetType = asset.assetType,
                        modifier = Modifier.align(Alignment.CenterVertically),
                    )
                    val dcaLabel = holding.dcaShortLabel
                    if (!dcaLabel.isNullOrBlank()) {
                        FolioPillBadge(
                            text = dcaLabel,
                            backgroundColor = FolioColors.BadgeBuyBg,
                            textColor = FolioColors.PositiveGreen,
                            modifier = Modifier.align(Alignment.CenterVertically),
                        )
                    }
                }
                QuickBuyButton(
                    onClick = { onQuickBuyClick(asset) },
                    modifier = Modifier.padding(start = 8.dp),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val subtitle = buildString {
                    append(asset.name)
                    val isin = asset.isin
                    if (!isin.isNullOrBlank()) {
                        append(" · ")
                        append(isin)
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = folioColors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (asset.category.isNotBlank()) {
                    Text(
                        text = asset.category,
                        style = MaterialTheme.typography.labelMedium,
                        color = folioColors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            HorizontalDivider(color = folioColors.borderSubtle)

            HoldingMetricsRow(
                leftLabel = "Market Value",
                leftValue = FolioFormatters.formatEur(holding.marketValueEur),
                leftColor = MaterialTheme.colorScheme.onSurface,
                leftBold = true,
                rightLabel = "Quantity",
                rightValue = "${FolioFormatters.formatQuantity(holding.quantity)} units",
                rightColor = folioColors.textSecondary,
            )

            HoldingMetricsRow(
                leftLabel = "Price",
                leftValue = FolioFormatters.formatEur(holding.currentPriceEur),
                leftColor = if (holding.hasLiveQuote) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    folioColors.textMuted
                },
                rightLabel = "Avg Cost",
                rightValue = "Avg ${FolioFormatters.formatEur(holding.avgCostEur)}",
                rightColor = folioColors.textSecondary,
            )

            HoldingMetricsRow(
                leftLabel = "Unrealized P&L",
                leftValue = "${FolioFormatters.formatSignedEur(holding.unrealizedPnlEur)} " +
                    "(${FolioFormatters.formatSignedPct(holding.unrealizedPnlPct)})",
                leftColor = FolioColors.deltaColor(holding.unrealizedPnlEur),
                leftBold = true,
                rightLabel = "Daily",
                rightValue = FolioFormatters.formatSignedPct(holding.dailyChangePct),
                rightColor = FolioColors.deltaColor(holding.dailyChangePct),
                rightBold = true,
            )

            AllocationFooter(weightPct = holding.weightPct)
        }
    }
}

@Composable
private fun QuickBuyButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = FolioColors.AccentCyan.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, FolioColors.AccentCyan),
    ) {
        Text(
            text = "+ Buy",
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = FolioColors.AccentCyan,
        )
    }
}

@Composable
private fun HoldingMetricsRow(
    leftLabel: String,
    leftValue: String,
    leftColor: Color,
    rightLabel: String,
    rightValue: String,
    rightColor: Color,
    leftBold: Boolean = false,
    rightBold: Boolean = false,
) {
    val folioColors = LocalFolioColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = leftLabel,
                style = MaterialTheme.typography.labelMedium,
                color = folioColors.textMuted,
            )
            Text(
                text = leftValue,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (leftBold) FontWeight.Bold else FontWeight.Medium,
                color = leftColor,
            )
        }
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = rightLabel,
                style = MaterialTheme.typography.labelMedium,
                color = folioColors.textMuted,
            )
            Text(
                text = rightValue,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (rightBold) FontWeight.SemiBold else FontWeight.Normal,
                color = rightColor,
            )
        }
    }
}

@Composable
private fun AllocationFooter(weightPct: Double) {
    val folioColors = LocalFolioColors.current
    val fraction = if (weightPct.isFinite()) {
        (weightPct / 100.0).toFloat().coerceIn(0f, 1f)
    } else {
        0f
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Allocation",
                style = MaterialTheme.typography.labelMedium,
                color = folioColors.textMuted,
            )
            Text(
                text = FolioFormatters.formatWeightPct(weightPct),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = folioColors.textSecondary,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(folioColors.bgElevated),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction = fraction)
                    .clip(RoundedCornerShape(999.dp))
                    .background(FolioColors.AccentBlue),
            )
        }
    }
}

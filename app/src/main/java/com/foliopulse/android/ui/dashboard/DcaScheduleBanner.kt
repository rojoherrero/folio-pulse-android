package com.foliopulse.android.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import uniffi.folio_pulse_uniffi.FfiDcaScheduleItem
import uniffi.folio_pulse_uniffi.FfiDcaStatus
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

@Composable
fun DcaScheduleBanner(
    items: List<FfiDcaScheduleItem>,
    loggingDcaAssetIds: Set<String>,
    onDcaActionClick: (FfiDcaScheduleItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return

    val folioColors = LocalFolioColors.current
    val dueCount = items.count { it.isDueOrOverdue }

    FolioCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "DCA Schedule",
                        style = MaterialTheme.typography.titleMedium,
                        color = FolioColors.TextPrimary,
                    )
                    if (dueCount > 0) {
                        FolioPillBadge(
                            text = "$dueCount due",
                            backgroundColor = FolioColors.BadgeDueBg,
                            textColor = FolioColors.WarningAmber,
                        )
                    }
                }
                Text(
                    text = "Weekends & European holidays roll to next labour day",
                    style = MaterialTheme.typography.bodySmall,
                    color = folioColors.textMuted,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items.forEach { item ->
                    DcaScheduleRow(
                        item = item,
                        isLogging = item.asset.id in loggingDcaAssetIds,
                        onActionClick = { onDcaActionClick(item) },
                    )
                }
            }
        }
    }
}

@Composable
private fun DcaScheduleRow(
    item: FfiDcaScheduleItem,
    isLogging: Boolean,
    onActionClick: () -> Unit,
) {
    val folioColors = LocalFolioColors.current
    val borderColor = when (item.status) {
        is FfiDcaStatus.DueToday -> FolioColors.PositiveGreen
        is FfiDcaStatus.Overdue -> FolioColors.WarningAmber
        is FfiDcaStatus.Upcoming -> folioColors.borderSubtle
    }
    val (statusBg, statusFg) = statusBadgeColors(item.status)
    val defaultAmount = item.defaultAmountEur?.takeIf { it > 0.0 }
    val dateLabel = FolioFormatters.formatDcaDate(
        scheduledDateIso = item.scheduledDateIso,
        nominalDateIso = item.nominalDateIso,
        wasRolled = item.wasRolled,
    )
    val trailingLabel = defaultAmount?.let { FolioFormatters.formatEur(it) } ?: item.shortLabel

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = folioColors.bgElevated,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = item.asset.displayCode,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = FolioColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    AssetTypeBadge(assetType = item.asset.assetType)
                    FolioPillBadge(
                        text = FolioFormatters.formatDcaStatusBadge(item.status),
                        backgroundColor = statusBg,
                        textColor = statusFg,
                    )
                }
                Text(
                    text = "$dateLabel · $trailingLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = folioColors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (item.isDueOrOverdue) {
                DcaActionButton(
                    defaultAmountEur = defaultAmount,
                    isLogging = isLogging,
                    onClick = onActionClick,
                )
            }
        }
    }
}

@Composable
private fun DcaActionButton(
    defaultAmountEur: Double?,
    isLogging: Boolean,
    onClick: () -> Unit,
) {
    val hasDefault = defaultAmountEur != null && defaultAmountEur > 0.0
    val containerColor = if (hasDefault) FolioColors.PositiveGreen else FolioColors.AccentCyan

    Button(
        onClick = onClick,
        enabled = !isLogging,
        shape = RoundedCornerShape(6.dp),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        modifier = Modifier.heightIn(min = 34.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = FolioColors.BgCanvas,
            disabledContainerColor = containerColor.copy(alpha = 0.6f),
            disabledContentColor = FolioColors.BgCanvas,
        ),
    ) {
        if (isLogging) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = FolioColors.BgCanvas,
            )
        } else {
            val label = if (defaultAmountEur != null && defaultAmountEur > 0.0) {
                "Log ${formatCompactButtonEur(defaultAmountEur)}"
            } else {
                "Log DCA…"
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

private fun statusBadgeColors(status: FfiDcaStatus): Pair<Color, Color> = when (status) {
    is FfiDcaStatus.DueToday -> FolioColors.BadgeBuyBg to FolioColors.PositiveGreen
    is FfiDcaStatus.Overdue -> FolioColors.BadgeDueBg to FolioColors.WarningAmber
    is FfiDcaStatus.Upcoming -> FolioColors.BgCard to FolioColors.TextSecondary
}

private fun formatCompactButtonEur(amount: Double): String {
    val rounded = amount.roundToLong()
    return if (abs(amount - rounded.toDouble()) < 1e-6) {
        "€${String.format(Locale.US, "%,d", rounded)}"
    } else {
        FolioFormatters.formatEur(amount)
    }
}

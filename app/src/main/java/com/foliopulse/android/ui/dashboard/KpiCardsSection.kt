package com.foliopulse.android.ui.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.foliopulse.android.ui.common.FolioCard
import com.foliopulse.android.ui.common.FolioFormatters
import com.foliopulse.android.ui.theme.FolioColors
import com.foliopulse.android.ui.theme.LocalFolioColors
import uniffi.folio_pulse_uniffi.FfiDashboardSnapshot

@Composable
fun KpiCardsSection(
    snapshot: FfiDashboardSnapshot,
    modifier: Modifier = Modifier,
) {
    val folioColors = LocalFolioColors.current
    val holdingCount = snapshot.holdings.size
    val holdingSubtitle = if (holdingCount == 1) "1 active holding" else "$holdingCount active holdings"
    val pnlColor = FolioColors.deltaColor(snapshot.totalPnlEur)
    val dailyColor = FolioColors.deltaColor(snapshot.dailyChangeEur)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            KpiMetricCard(
                label = "NET WORTH",
                value = FolioFormatters.formatEur(snapshot.totalValueEur),
                subtitle = holdingSubtitle,
                valueColor = FolioColors.TextPrimary,
                subtitleColor = folioColors.textSecondary,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            KpiMetricCard(
                label = "TOTAL INVESTED",
                value = FolioFormatters.formatEur(snapshot.totalInvestedEur),
                subtitle = "Net EUR cost basis",
                valueColor = FolioColors.TextPrimary,
                subtitleColor = folioColors.textSecondary,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            KpiMetricCard(
                label = "UNREALIZED P&L",
                value = FolioFormatters.formatSignedEur(snapshot.totalPnlEur),
                subtitle = "${FolioFormatters.formatSignedPct(snapshot.totalPnlPct)} all-time",
                valueColor = pnlColor,
                subtitleColor = pnlColor,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            KpiMetricCard(
                label = "DAILY CHANGE",
                value = FolioFormatters.formatSignedEur(snapshot.dailyChangeEur),
                subtitle = "${FolioFormatters.formatSignedPct(snapshot.dailyChangePct)} vs prior close",
                valueColor = dailyColor,
                subtitleColor = dailyColor,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun KpiMetricCard(
    label: String,
    value: String,
    subtitle: String,
    valueColor: Color,
    subtitleColor: Color,
    modifier: Modifier = Modifier,
) {
    val folioColors = LocalFolioColors.current
    FolioCard(
        modifier = modifier,
        contentPadding = PaddingValues(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                letterSpacing = 0.6.sp,
                fontWeight = FontWeight.SemiBold,
                color = folioColors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = subtitleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

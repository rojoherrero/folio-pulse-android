package com.foliopulse.android.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.foliopulse.android.ui.theme.FolioColors
import com.foliopulse.android.ui.theme.LocalFolioColors
import uniffi.folio_pulse_uniffi.FfiAssetType
import uniffi.folio_pulse_uniffi.FfiTransactionKind

/**
 * Standard dark-theme card container mirroring Linux Desktop `theme::card_frame`
 * (`BG_CARD`, `1dp` `BORDER_SUBTLE` stroke, `10dp` corners, `16dp` padding).
 */
@Composable
fun FolioCard(
    modifier: Modifier = Modifier,
    containerColor: Color = LocalFolioColors.current.bgCard,
    borderColor: Color = LocalFolioColors.current.borderSubtle,
    cornerRadius: Dp = 10.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content,
        )
    }
}

@Composable
fun FolioPillBadge(
    text: String,
    backgroundColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(4.dp),
        color = backgroundColor,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
        )
    }
}

@Composable
fun AssetTypeBadge(
    assetType: FfiAssetType,
    modifier: Modifier = Modifier,
) {
    val bg = when (assetType) {
        FfiAssetType.ETF -> FolioColors.BadgeEtfBg
        FfiAssetType.ETC -> FolioColors.BadgeEtcBg
        FfiAssetType.BITCOIN -> FolioColors.BadgeBtcBg
    }
    val fg = when (assetType) {
        FfiAssetType.BITCOIN -> FolioColors.BitcoinOrange
        else -> FolioColors.TextPrimary
    }
    FolioPillBadge(
        text = FolioFormatters.formatAssetType(assetType),
        backgroundColor = bg,
        textColor = fg,
        modifier = modifier,
    )
}

@Composable
fun TransactionKindBadge(
    kind: FfiTransactionKind,
    modifier: Modifier = Modifier,
) {
    val (label, bg, fg) = when (kind) {
        FfiTransactionKind.BUY -> Triple("Buy", FolioColors.BadgeBuyBg, FolioColors.PositiveGreen)
        FfiTransactionKind.SELL -> Triple("Sell", FolioColors.BadgeSellBg, FolioColors.NegativeRed)
    }
    FolioPillBadge(
        text = label,
        backgroundColor = bg,
        textColor = fg,
        modifier = modifier,
    )
}

@Composable
fun SelectablePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val folioColors = LocalFolioColors.current
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = if (selected) FolioColors.SelectionFill else folioColors.bgElevated,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) FolioColors.AccentBlue else folioColors.borderSubtle,
        ),
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.onSurface else folioColors.textSecondary,
        )
    }
}

@Composable
fun EmptyStateCard(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    val folioColors = LocalFolioColors.current
    FolioCard(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = folioColors.textSecondary,
            )
            if (action != null) {
                Row(modifier = Modifier.padding(top = 4.dp)) {
                    action()
                }
            }
        }
    }
}

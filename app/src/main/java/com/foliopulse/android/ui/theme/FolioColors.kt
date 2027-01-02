package com.foliopulse.android.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Dark-first financial color palette mirroring Linux Desktop
 * (`folio-pulse/crates/folio-pulse-desktop/src/ui/theme.rs`).
 */
object FolioColors {
    val BgCanvas = Color(0xFF0D1117)
    val BgPanel = Color(0xFF121821)
    val BgCard = Color(0xFF161D28)
    val BgElevated = Color(0xFF1E2736)
    val BgInput = Color(0xFF0B0F14)
    val BorderSubtle = Color(0xFF2C3748)

    val TextPrimary = Color(0xFFEBF0F7)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)

    val AccentBlue = Color(0xFF3B82F6)
    val AccentCyan = Color(0xFF22D3EE)
    val PositiveGreen = Color(0xFF22C55E)
    val NegativeRed = Color(0xFFEF4444)
    val WarningAmber = Color(0xFFF59E0B)
    val BitcoinOrange = Color(0xFFF7931A)

    // Translucent desktop badge fills (matching holdings_table.rs, transactions.rs, dca_banner.rs)
    val BadgeEtfBg = Color(0x2D3B82F6)
    val BadgeEtcBg = Color(0x2DF59E0B)
    val BadgeBtcBg = Color(0x37F7931A)
    val BadgeBuyBg = Color(0x2822C55E)
    val BadgeSellBg = Color(0x28EF4444)
    val BadgeDueBg = Color(0x2DF59E0B)
    val SelectionFill = Color(0x413B82F6)

    val ChartPalette: List<Color> = listOf(
        Color(0xFF3B82F6), // Blue
        Color(0xFF10B981), // Emerald
        Color(0xFFF59E0B), // Amber / Gold
        Color(0xFF8B5CF6), // Violet
        Color(0xFF06B6D4), // Cyan
        Color(0xFFEC4899), // Pink
        Color(0xFFF97316), // Orange
        Color(0xFF84CC16), // Lime
    )

    fun deltaColor(value: Double): Color = when {
        value > 0.004 -> PositiveGreen
        value < -0.004 -> NegativeRed
        else -> TextSecondary
    }
}

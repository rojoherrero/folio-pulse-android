package com.foliopulse.android.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class FolioExtendedColors(
    val bgCanvas: Color = FolioColors.BgCanvas,
    val bgPanel: Color = FolioColors.BgPanel,
    val bgCard: Color = FolioColors.BgCard,
    val bgElevated: Color = FolioColors.BgElevated,
    val borderSubtle: Color = FolioColors.BorderSubtle,
    val textSecondary: Color = FolioColors.TextSecondary,
    val textMuted: Color = FolioColors.TextMuted,
    val positive: Color = FolioColors.PositiveGreen,
    val negative: Color = FolioColors.NegativeRed,
    val warning: Color = FolioColors.WarningAmber,
    val accentCyan: Color = FolioColors.AccentCyan,
)

val LocalFolioColors = staticCompositionLocalOf { FolioExtendedColors() }

private val FolioDarkColorScheme = darkColorScheme(
    primary = FolioColors.AccentBlue,
    onPrimary = Color.White,
    primaryContainer = FolioColors.BgElevated,
    onPrimaryContainer = FolioColors.TextPrimary,
    secondary = FolioColors.AccentCyan,
    onSecondary = FolioColors.BgCanvas,
    secondaryContainer = FolioColors.BgElevated,
    onSecondaryContainer = FolioColors.TextPrimary,
    tertiary = FolioColors.PositiveGreen,
    onTertiary = FolioColors.BgCanvas,
    background = FolioColors.BgCanvas,
    onBackground = FolioColors.TextPrimary,
    surface = FolioColors.BgPanel,
    onSurface = FolioColors.TextPrimary,
    surfaceVariant = FolioColors.BgCard,
    onSurfaceVariant = FolioColors.TextSecondary,
    surfaceContainerLowest = FolioColors.BgCanvas,
    surfaceContainerLow = FolioColors.BgPanel,
    surfaceContainer = FolioColors.BgCard,
    surfaceContainerHigh = FolioColors.BgElevated,
    surfaceContainerHighest = FolioColors.BgElevated,
    outline = FolioColors.BorderSubtle,
    outlineVariant = FolioColors.BorderSubtle,
    error = FolioColors.NegativeRed,
    onError = Color.White,
)

@Composable
fun FolioPulseTheme(
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalFolioColors provides FolioExtendedColors()) {
        MaterialTheme(
            colorScheme = FolioDarkColorScheme,
            typography = FolioTypography,
            content = content,
        )
    }
}

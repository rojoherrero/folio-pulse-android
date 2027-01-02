package com.foliopulse.android.ui.common

import uniffi.folio_pulse_uniffi.FfiAllocationMode
import uniffi.folio_pulse_uniffi.FfiAssetType
import uniffi.folio_pulse_uniffi.FfiDcaStatus
import uniffi.folio_pulse_uniffi.FfiTimeframe
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * EUR-only financial formatting helpers matching `folio-pulse-core/src/domain/money.rs`
 * and Linux Desktop's `theme.rs` deadband (`±0.004`).
 */
object FolioFormatters {

    private const val DEADBAND = 0.004

    private val shortDateFormatter = DateTimeFormatter.ofPattern("MMM dd", Locale.US)
    private val weekdayDateFormatter = DateTimeFormatter.ofPattern("EEE MMM dd", Locale.US)
    private val monthYearFormatter = DateTimeFormatter.ofPattern("MMM yy", Locale.US)
    private val timestampFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.US)

    /** Formats a EUR amount with thousands separators and two decimals (e.g. `€12,450.75`, `-€45.10`). */
    fun formatEur(amount: Double): String {
        if (!amount.isFinite()) return "€0.00"
        val negative = amount < -DEADBAND
        val absVal = if (abs(amount) <= DEADBAND) 0.0 else abs(amount)
        val formatted = String.format(Locale.US, "%,.2f", absVal)
        return if (negative) "-€$formatted" else "€$formatted"
    }

    /** Formats a EUR delta with explicit `+` or `-` sign (e.g. `+€320.50`, `-€45.10`, `€0.00`). */
    fun formatSignedEur(amount: Double): String {
        if (!amount.isFinite()) return "€0.00"
        return when {
            amount > DEADBAND -> "+€${String.format(Locale.US, "%,.2f", amount)}"
            amount < -DEADBAND -> "-€${String.format(Locale.US, "%,.2f", abs(amount))}"
            else -> "€0.00"
        }
    }

    /** Formats a percentage with explicit `+` or `-` sign (e.g. `+8.42%`, `-1.15%`, `0.00%`). */
    fun formatSignedPct(pct: Double): String {
        if (!pct.isFinite()) return "0.00%"
        return when {
            pct > DEADBAND -> String.format(Locale.US, "+%.2f%%", pct)
            pct < -DEADBAND -> String.format(Locale.US, "%.2f%%", pct)
            else -> "0.00%"
        }
    }

    /** Formats an allocation weight percentage to 1 decimal place (e.g. `42.5%`). */
    fun formatWeightPct(pct: Double): String {
        if (!pct.isFinite()) return "0.0%"
        return String.format(Locale.US, "%.1f%%", pct)
    }

    /** Formats a compact EUR axis label for charts (e.g. `€12.5k`, `€1.2M`, `€850`). */
    fun formatCompactEur(amount: Double): String {
        if (!amount.isFinite()) return "€0"
        val sign = if (amount < -DEADBAND) "-" else ""
        val absVal = abs(amount)
        return when {
            absVal >= 1_000_000.0 -> "${sign}€${String.format(Locale.US, "%.1fM", absVal / 1_000_000.0)}"
            absVal >= 10_000.0 -> "${sign}€${String.format(Locale.US, "%.1fk", absVal / 1_000.0)}"
            absVal >= 1_000.0 -> "${sign}€${String.format(Locale.US, "%.2fk", absVal / 1_000.0)}"
            else -> "${sign}€${String.format(Locale.US, "%.0f", absVal)}"
        }
    }

    /**
     * Formats asset quantity cleanly: integer when whole, up to 6 decimals for `< 1.0`
     * (Bitcoin/fractional shares), up to 4 decimals otherwise, stripping trailing zeros.
     */
    fun formatQuantity(qty: Double): String {
        if (!qty.isFinite()) return "0"
        val rounded = qty.roundToLong()
        if (abs(qty - rounded.toDouble()) < 1e-6) {
            return rounded.toString()
        }
        val raw = if (abs(qty) < 1.0) {
            String.format(Locale.US, "%.6f", qty)
        } else {
            String.format(Locale.US, "%.4f", qty)
        }
        return raw.trimEnd('0').trimEnd('.')
    }

    /** Formats a unit price input string to 4 decimals (matching desktop `purchase_modal`). */
    fun formatPriceInput(priceEur: Double): String =
        if (priceEur.isFinite() && priceEur > 0.0) String.format(Locale.US, "%.4f", priceEur) else ""

    fun formatAssetType(type: FfiAssetType): String = when (type) {
        FfiAssetType.ETF -> "ETF"
        FfiAssetType.ETC -> "ETC"
        FfiAssetType.BITCOIN -> "Bitcoin"
    }

    fun formatTimeframeLabel(timeframe: FfiTimeframe): String = when (timeframe) {
        FfiTimeframe.M1 -> "1M"
        FfiTimeframe.M3 -> "3M"
        FfiTimeframe.M6 -> "6M"
        FfiTimeframe.YTD -> "YTD"
        FfiTimeframe.Y1 -> "1Y"
        FfiTimeframe.ALL -> "ALL"
    }

    fun formatAllocationModeLabel(mode: FfiAllocationMode): String = when (mode) {
        FfiAllocationMode.ASSET -> "Asset"
        FfiAllocationMode.ASSET_TYPE -> "Type"
        FfiAllocationMode.CATEGORY -> "Category"
    }

    fun formatDcaStatusBadge(status: FfiDcaStatus): String = when (status) {
        is FfiDcaStatus.DueToday -> "Due today"
        is FfiDcaStatus.Overdue -> if (status.days == 1L) "Overdue 1 day" else "Overdue ${status.days} days"
        is FfiDcaStatus.Upcoming -> if (status.days == 1L) "Tomorrow" else "In ${status.days} days"
    }

    /** Formats DCA scheduled date, appending `(from MMM dd)` when rolled from weekend/holiday. */
    fun formatDcaDate(scheduledDateIso: String, nominalDateIso: String, wasRolled: Boolean): String {
        val scheduled = parseIsoDate(scheduledDateIso)?.format(weekdayDateFormatter) ?: scheduledDateIso
        if (!wasRolled) return scheduled
        val nominal = parseIsoDate(nominalDateIso)?.format(shortDateFormatter) ?: nominalDateIso
        return "$scheduled (from $nominal)"
    }

    /** Formats chart axis dates compactly (`MMM dd` or `MMM yy` for multi-year spans). */
    fun formatChartAxisDate(dateIso: String, useMonthYear: Boolean = false): String {
        val parsed = parseIsoDate(dateIso) ?: return dateIso
        return parsed.format(if (useMonthYear) monthYearFormatter else shortDateFormatter)
    }

    /** Formats an RFC3339 timestamp as local `HH:mm` for subtle last-updated display. */
    fun formatLastUpdated(rfc3339: String?, zoneId: ZoneId = ZoneId.systemDefault()): String? {
        if (rfc3339.isNullOrBlank()) return null
        return try {
            val instant = Instant.parse(rfc3339)
            "Updated ${instant.atZone(zoneId).format(timestampFormatter)}"
        } catch (_: DateTimeParseException) {
            null
        }
    }

    fun parseIsoDate(dateIso: String): LocalDate? = try {
        LocalDate.parse(dateIso.trim())
    } catch (_: DateTimeParseException) {
        null
    }
}

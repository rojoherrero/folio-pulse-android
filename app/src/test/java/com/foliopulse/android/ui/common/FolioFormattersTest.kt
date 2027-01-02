package com.foliopulse.android.ui.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import uniffi.folio_pulse_uniffi.FfiAllocationMode
import uniffi.folio_pulse_uniffi.FfiAssetType
import uniffi.folio_pulse_uniffi.FfiDcaStatus
import uniffi.folio_pulse_uniffi.FfiTimeframe
import java.time.ZoneOffset

class FolioFormattersTest {

    @Test
    fun formatsEurAndSignedDeltasWithRustDeadbandParity() {
        assertEquals("€12,450.75", FolioFormatters.formatEur(12_450.75))
        assertEquals("-€45.10", FolioFormatters.formatEur(-45.10))
        assertEquals("€0.00", FolioFormatters.formatEur(-0.003))
        assertEquals("€0.00", FolioFormatters.formatEur(Double.NaN))

        assertEquals("+€320.50", FolioFormatters.formatSignedEur(320.5))
        assertEquals("-€45.10", FolioFormatters.formatSignedEur(-45.1))
        assertEquals("€0.00", FolioFormatters.formatSignedEur(0.004))
        assertEquals("€0.00", FolioFormatters.formatSignedEur(-0.004))

        assertEquals("+8.42%", FolioFormatters.formatSignedPct(8.42))
        assertEquals("-1.15%", FolioFormatters.formatSignedPct(-1.15))
        assertEquals("0.00%", FolioFormatters.formatSignedPct(0.002))
        assertEquals("0.00%", FolioFormatters.formatSignedPct(Double.POSITIVE_INFINITY))
    }

    @Test
    fun formatsCompactEurWeightAndQuantitiesCleanly() {
        assertEquals("€1.2M", FolioFormatters.formatCompactEur(1_240_000.0))
        assertEquals("€12.5k", FolioFormatters.formatCompactEur(12_500.0))
        assertEquals("€2.50k", FolioFormatters.formatCompactEur(2_500.0))
        assertEquals("€850", FolioFormatters.formatCompactEur(850.0))
        assertEquals("42.5%", FolioFormatters.formatWeightPct(42.54))

        assertEquals("5", FolioFormatters.formatQuantity(5.0))
        assertEquals("0.0125", FolioFormatters.formatQuantity(0.0125))
        assertEquals("12.345", FolioFormatters.formatQuantity(12.3450))
        assertEquals("92.3456", FolioFormatters.formatPriceInput(92.3456))
        assertEquals("", FolioFormatters.formatPriceInput(0.0))
    }

    @Test
    fun formatsEnumsDcaStatusesDatesAndTimestamps() {
        assertEquals("ETF", FolioFormatters.formatAssetType(FfiAssetType.ETF))
        assertEquals("ETC", FolioFormatters.formatAssetType(FfiAssetType.ETC))
        assertEquals("Bitcoin", FolioFormatters.formatAssetType(FfiAssetType.BITCOIN))

        assertEquals("1M", FolioFormatters.formatTimeframeLabel(FfiTimeframe.M1))
        assertEquals("YTD", FolioFormatters.formatTimeframeLabel(FfiTimeframe.YTD))
        assertEquals("ALL", FolioFormatters.formatTimeframeLabel(FfiTimeframe.ALL))

        assertEquals("Asset", FolioFormatters.formatAllocationModeLabel(FfiAllocationMode.ASSET))
        assertEquals("Type", FolioFormatters.formatAllocationModeLabel(FfiAllocationMode.ASSET_TYPE))
        assertEquals("Category", FolioFormatters.formatAllocationModeLabel(FfiAllocationMode.CATEGORY))

        assertEquals("Due today", FolioFormatters.formatDcaStatusBadge(FfiDcaStatus.DueToday))
        assertEquals("Overdue 1 day", FolioFormatters.formatDcaStatusBadge(FfiDcaStatus.Overdue(1)))
        assertEquals("Overdue 3 days", FolioFormatters.formatDcaStatusBadge(FfiDcaStatus.Overdue(3)))
        assertEquals("Tomorrow", FolioFormatters.formatDcaStatusBadge(FfiDcaStatus.Upcoming(1)))
        assertEquals("In 5 days", FolioFormatters.formatDcaStatusBadge(FfiDcaStatus.Upcoming(5)))

        assertEquals(
            "Mon Dec 28 (from Dec 27)",
            FolioFormatters.formatDcaDate("2026-12-28", "2026-12-27", wasRolled = true),
        )
        assertEquals(
            "Mon Dec 28",
            FolioFormatters.formatDcaDate("2026-12-28", "2026-12-28", wasRolled = false),
        )
        assertEquals("Updated 10:00", FolioFormatters.formatLastUpdated("2026-12-31T10:00:00Z", ZoneOffset.UTC))
        assertNull(FolioFormatters.formatLastUpdated("not-a-timestamp", ZoneOffset.UTC))
    }
}

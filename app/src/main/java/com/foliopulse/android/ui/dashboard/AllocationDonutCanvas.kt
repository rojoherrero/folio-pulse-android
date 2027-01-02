package com.foliopulse.android.ui.dashboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.foliopulse.android.ui.common.FolioFormatters
import com.foliopulse.android.ui.theme.FolioColors
import com.foliopulse.android.ui.theme.LocalFolioColors
import uniffi.folio_pulse_uniffi.FfiAllocationSlice
import kotlin.math.atan2
import kotlin.math.hypot

internal data class DonutSegment(
    val index: Int,
    val startFromTopDeg: Float,
    val startAngleDeg: Float,
    val rawSweepDeg: Float,
    val drawSweepDeg: Float,
    val color: Color,
)

internal fun buildDonutSegments(slices: List<FfiAllocationSlice>): List<DonutSegment> {
    if (slices.isEmpty()) return emptyList()
    val totalWeight = slices.sumOf { it.weightPct.coerceAtLeast(0.0) }
    val denom = if (totalWeight > 1e-6) totalWeight else slices.size.toDouble()
    val gapDeg = if (slices.size > 1) 1.6f else 0f

    var cursor = 0f
    return slices.mapIndexed { index, slice ->
        val weight = if (totalWeight > 1e-6) slice.weightPct.coerceAtLeast(0.0) else 1.0
        val rawSweep = ((weight / denom) * 360.0).toFloat().coerceAtLeast(0f)
        val drawSweep = if (gapDeg > 0f && rawSweep > gapDeg * 2f) {
            rawSweep - gapDeg
        } else {
            rawSweep.coerceAtLeast(0.8f)
        }
        val segment = DonutSegment(
            index = index,
            startFromTopDeg = cursor,
            startAngleDeg = -90f + cursor + gapDeg / 2f,
            rawSweepDeg = rawSweep,
            drawSweepDeg = drawSweep,
            color = FolioColors.ChartPalette[index % FolioColors.ChartPalette.size],
        )
        cursor += rawSweep
        segment
    }
}

@Composable
internal fun DonutChartWithCenterLabel(
    segments: List<DonutSegment>,
    selectedIndex: Int?,
    activeSlice: FfiAllocationSlice?,
    totalValueEur: Double,
    onToggleSelect: (Int?) -> Unit,
) {
    val folioColors = LocalFolioColors.current
    val latestOnToggleSelect by rememberUpdatedState(onToggleSelect)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(216.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .size(204.dp)
                .pointerInput(segments) {
                    detectTapGestures { offset ->
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val dx = offset.x - cx
                        val dy = offset.y - cy
                        val dist = hypot(dx, dy)
                        val baseOuterR = minOf(size.width, size.height) / 2f - 6.dp.toPx()
                        val innerR = baseOuterR * 0.62f

                        if (dist < innerR * 0.85f) {
                            latestOnToggleSelect(null)
                            return@detectTapGestures
                        }
                        if (dist <= baseOuterR + 10.dp.toPx()) {
                            val angleRad = atan2(dy.toDouble(), dx.toDouble())
                            val fromTopDeg = ((Math.toDegrees(angleRad).toFloat() + 90f) + 360f) % 360f
                            val hit = segments.firstOrNull { seg ->
                                fromTopDeg >= seg.startFromTopDeg &&
                                    fromTopDeg < seg.startFromTopDeg + seg.rawSweepDeg
                            }
                            latestOnToggleSelect(hit?.index)
                        }
                    }
                },
        ) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseOuterR = minOf(size.width, size.height) / 2f - 6.dp.toPx()
            val innerR = baseOuterR * 0.62f
            val expandPx = 4.dp.toPx()

            segments.forEach { seg ->
                val isSelected = selectedIndex == seg.index
                val outerR = if (isSelected) baseOuterR + expandPx else baseOuterR
                val strokeWidth = (outerR - innerR).coerceAtLeast(1f)
                val midR = innerR + strokeWidth / 2f
                val drawColor = if (selectedIndex == null || isSelected) {
                    seg.color
                } else {
                    seg.color.copy(alpha = 0.45f)
                }

                drawArc(
                    color = drawColor,
                    startAngle = seg.startAngleDeg,
                    sweepAngle = seg.drawSweepDeg,
                    useCenter = false,
                    topLeft = Offset(center.x - midR, center.y - midR),
                    size = Size(midR * 2f, midR * 2f),
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
                )
            }
        }

        Column(
            modifier = Modifier.width(108.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (activeSlice != null) {
                Text(
                    text = activeSlice.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = folioColors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = FolioFormatters.formatWeightPct(activeSlice.weightPct),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = FolioColors.TextPrimary,
                    maxLines = 1,
                )
                Text(
                    text = FolioFormatters.formatEur(activeSlice.valueEur),
                    style = MaterialTheme.typography.bodySmall,
                    color = folioColors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Text(
                    text = "Total EUR",
                    style = MaterialTheme.typography.labelMedium,
                    color = folioColors.textMuted,
                )
                Text(
                    text = FolioFormatters.formatEur(totalValueEur),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = FolioColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

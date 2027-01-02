package com.foliopulse.android.ui.dashboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.foliopulse.android.ui.common.FolioFormatters
import com.foliopulse.android.ui.theme.FolioColors
import com.foliopulse.android.ui.theme.LocalFolioColors
import uniffi.folio_pulse_uniffi.FfiBuyMarker
import uniffi.folio_pulse_uniffi.FfiHistoryPoint
import kotlin.math.abs
import kotlin.math.roundToInt

internal data class ChartYBounds(
    val min: Double,
    val mid: Double,
    val max: Double,
)

internal fun computeChartYBounds(history: List<FfiHistoryPoint>): ChartYBounds {
    var rawMin = Double.POSITIVE_INFINITY
    var rawMax = Double.NEGATIVE_INFINITY
    history.forEach { pt ->
        if (pt.marketValueEur.isFinite()) {
            rawMin = minOf(rawMin, pt.marketValueEur)
            rawMax = maxOf(rawMax, pt.marketValueEur)
        }
        if (pt.costBasisEur.isFinite()) {
            rawMin = minOf(rawMin, pt.costBasisEur)
            rawMax = maxOf(rawMax, pt.costBasisEur)
        }
    }
    if (!rawMin.isFinite() || !rawMax.isFinite()) return ChartYBounds(0.0, 50.0, 100.0)

    val span = rawMax - rawMin
    val pad = if (span < 1e-6) maxOf(abs(rawMax) * 0.08, 10.0) else span * 0.06
    val min = if (rawMin >= 0.0) (rawMin - pad).coerceAtLeast(0.0) else rawMin - pad
    val max = rawMax + pad
    return ChartYBounds(min = min, mid = (min + max) / 2.0, max = max)
}

@Composable
internal fun PerformanceChartPlot(
    history: List<FfiHistoryPoint>,
    markersByDate: Map<String, FfiBuyMarker>,
    showBuyMarkers: Boolean,
    bounds: ChartYBounds,
    selectedIndex: Int?,
    onToggleIndex: (Int) -> Unit,
    onScrubIndex: (Int) -> Unit,
) {
    val folioColors = LocalFolioColors.current
    val gridColor = FolioColors.BorderSubtle.copy(alpha = 0.45f)
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f) }
    val latestOnToggle by rememberUpdatedState(onToggleIndex)
    val latestOnScrub by rememberUpdatedState(onScrubIndex)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Column(
            modifier = Modifier
                .width(52.dp)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.End,
        ) {
            listOf(bounds.max, bounds.mid, bounds.min).forEach { value ->
                Text(
                    text = FolioFormatters.formatCompactEur(value),
                    style = MaterialTheme.typography.labelMedium,
                    color = folioColors.textMuted,
                    maxLines = 1,
                )
            }
        }

        Canvas(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .pointerInput(history) {
                    val hPadPx = 6.dp.toPx()
                    detectTapGestures { offset ->
                        latestOnToggle(xToIndex(offset.x, size.width.toFloat(), hPadPx, history.size))
                    }
                }
                .pointerInput(history) {
                    val hPadPx = 6.dp.toPx()
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            latestOnScrub(xToIndex(offset.x, size.width.toFloat(), hPadPx, history.size))
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            latestOnScrub(
                                xToIndex(change.position.x, size.width.toFloat(), hPadPx, history.size),
                            )
                        },
                    )
                },
        ) {
            val vPad = 8.dp.toPx()
            val hPad = 6.dp.toPx()
            val plotWidth = (size.width - hPad * 2f).coerceAtLeast(1f)
            val plotHeight = (size.height - vPad * 2f).coerceAtLeast(1f)
            val span = (bounds.max - bounds.min).coerceAtLeast(1e-6)

            fun xFor(index: Int): Float = if (history.size == 1) {
                size.width / 2f
            } else {
                hPad + (index.toFloat() / (history.size - 1)) * plotWidth
            }

            fun yFor(value: Double): Float {
                val ratio = ((bounds.max - value) / span).toFloat().coerceIn(0f, 1f)
                return vPad + ratio * plotHeight
            }

            listOf(vPad, vPad + plotHeight / 2f, vPad + plotHeight).forEach { y ->
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx(),
                )
            }

            if (history.size == 1) {
                val pt = history.first()
                val cx = xFor(0)
                val vy = yFor(pt.marketValueEur)
                val cy = yFor(pt.costBasisEur)
                drawCircle(color = FolioColors.TextSecondary, radius = 4.dp.toPx(), center = Offset(cx, cy))
                drawCircle(color = FolioColors.AccentBlue.copy(alpha = 0.25f), radius = 9.dp.toPx(), center = Offset(cx, vy))
                drawCircle(color = FolioColors.AccentBlue, radius = 4.5.dp.toPx(), center = Offset(cx, vy))
            } else {
                val valuePath = Path()
                val fillPath = Path()
                val costPath = Path()
                history.forEachIndexed { i, pt ->
                    val x = xFor(i)
                    val vy = yFor(pt.marketValueEur)
                    val cy = yFor(pt.costBasisEur)
                    if (i == 0) {
                        valuePath.moveTo(x, vy)
                        fillPath.moveTo(x, vPad + plotHeight)
                        fillPath.lineTo(x, vy)
                        costPath.moveTo(x, cy)
                    } else {
                        valuePath.lineTo(x, vy)
                        fillPath.lineTo(x, vy)
                        costPath.lineTo(x, cy)
                    }
                }
                fillPath.lineTo(xFor(history.lastIndex), vPad + plotHeight)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(FolioColors.AccentBlue.copy(alpha = 0.24f), Color.Transparent),
                        startY = vPad,
                        endY = vPad + plotHeight,
                    ),
                )
                drawPath(
                    path = costPath,
                    color = FolioColors.TextSecondary.copy(alpha = 0.85f),
                    style = Stroke(width = 1.5.dp.toPx(), pathEffect = dashEffect),
                )
                drawPath(
                    path = valuePath,
                    color = FolioColors.AccentBlue,
                    style = Stroke(
                        width = 2.2.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
            }

            if (showBuyMarkers) {
                history.forEachIndexed { i, pt ->
                    if (markersByDate.containsKey(pt.dateIso)) {
                        val center = Offset(xFor(i), yFor(pt.marketValueEur))
                        drawCircle(color = FolioColors.BgCard, radius = 5.2.dp.toPx(), center = center)
                        drawCircle(color = FolioColors.AccentCyan, radius = 3.5.dp.toPx(), center = center)
                    }
                }
            }

            selectedIndex?.coerceIn(0, history.lastIndex)?.let { idx ->
                val sx = xFor(idx)
                val sy = yFor(history[idx].marketValueEur)
                drawLine(
                    color = FolioColors.AccentBlue.copy(alpha = 0.6f),
                    start = Offset(sx, vPad),
                    end = Offset(sx, vPad + plotHeight),
                    strokeWidth = 1.dp.toPx(),
                )
                drawCircle(color = FolioColors.BgCard, radius = 6.dp.toPx(), center = Offset(sx, sy))
                drawCircle(color = FolioColors.AccentBlue, radius = 4.dp.toPx(), center = Offset(sx, sy))
            }
        }
    }
}

private fun xToIndex(x: Float, width: Float, hPad: Float, count: Int): Int {
    if (count <= 1) return 0
    val plotWidth = (width - hPad * 2f).coerceAtLeast(1f)
    val fraction = ((x - hPad) / plotWidth).coerceIn(0f, 1f)
    return (fraction * (count - 1)).roundToInt().coerceIn(0, count - 1)
}

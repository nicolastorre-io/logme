package com.nicolastorreio.logme.ui.dashboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.nicolastorreio.logme.domain.toDisplayString
import java.time.Instant

private const val MAX_POINTS_WITH_DOTS = 60

/**
 * Values over time between [start] and [end], drawn like a printed chart: an ink line, a hollow dot on
 * each point when there are few enough, a solid one on the latest, and the lowest and highest values on
 * the left of two dashed rules.
 */
@Composable
fun LineChart(points: List<ChartPoint>, start: Instant, end: Instant, modifier: Modifier = Modifier) {
    if (points.isEmpty()) return
    val ink = MaterialTheme.colorScheme.onSurface
    val paper = MaterialTheme.colorScheme.surface
    val lowest = points.minOf { it.value }
    val highest = points.maxOf { it.value }
    // A flat series is drawn in the middle rather than on the bottom line.
    val low = if (lowest == highest) lowest - 1 else lowest
    val high = if (lowest == highest) highest + 1 else highest

    Row(modifier = modifier.fillMaxWidth().height(140.dp)) {
        Column(
            modifier = Modifier.fillMaxHeight().padding(end = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.End,
        ) {
            val style = MaterialTheme.typography.labelSmall
            Text(highest.toDisplayString(), style = style)
            Text(if (lowest == highest) "" else lowest.toDisplayString(), style = style)
        }
        Canvas(modifier = Modifier.weight(1f).fillMaxHeight()) {
            val pad = 6.dp.toPx()
            val startMs = start.toEpochMilli()
            val span = (end.toEpochMilli() - startMs).coerceAtLeast(1L).toDouble()
            fun x(point: ChartPoint): Float {
                val fraction = ((point.time.toEpochMilli() - startMs) / span).coerceIn(0.0, 1.0)
                return pad + (size.width - 2 * pad) * fraction.toFloat()
            }
            fun y(point: ChartPoint): Float {
                val fraction = (point.value - low) / (high - low)
                return pad + (size.height - 2 * pad) * (1f - fraction.toFloat())
            }

            val dashes = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 4.dp.toPx()))
            for (ruleY in listOf(pad, size.height - pad)) {
                drawLine(ink, Offset(0f, ruleY), Offset(size.width, ruleY), strokeWidth = 1.dp.toPx(), pathEffect = dashes)
            }

            val path = Path()
            points.forEachIndexed { index, point ->
                if (index == 0) path.moveTo(x(point), y(point)) else path.lineTo(x(point), y(point))
            }
            drawPath(path, ink, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            if (points.size <= MAX_POINTS_WITH_DOTS) {
                for (point in points.dropLast(1)) {
                    val center = Offset(x(point), y(point))
                    drawCircle(paper, radius = 3.5.dp.toPx(), center = center)
                    drawCircle(ink, radius = 3.5.dp.toPx(), center = center, style = Stroke(width = 1.5.dp.toPx()))
                }
            }
            val latest = points.last()
            drawCircle(ink, radius = 4.5.dp.toPx(), center = Offset(x(latest), y(latest)))
        }
    }
}

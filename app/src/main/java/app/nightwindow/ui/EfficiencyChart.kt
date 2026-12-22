package app.nightwindow.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import app.nightwindow.domain.LENGTHEN_FROM_EFFICIENCY
import app.nightwindow.domain.Night
import app.nightwindow.domain.stats
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs

private const val DAYS_SHOWN = 28

/** Sleep efficiency per night over four weeks. The list below it holds the same numbers. */
@Composable
fun EfficiencyChart(nights: List<Night>, today: LocalDate) {
    val start = today.minusDays(DAYS_SHOWN - 1L)
    val shown = nights.filter { it.date in start..today }.sortedBy { it.date }
    if (shown.size < 2) return

    var selected by remember { mutableStateOf<LocalDate?>(null) }
    val current = shown.find { it.date == selected } ?: shown.last()

    val textMeasurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val line = MaterialTheme.colorScheme.primary
    val surface = MaterialTheme.colorScheme.surfaceContainerHighest
    val grid = MaterialTheme.colorScheme.outlineVariant
    val goal = MaterialTheme.colorScheme.onSurfaceVariant

    // Starts at 50 %, or lower if a night was worse.
    val lowest = minOf(50, shown.minOf { it.stats().efficiency } / 10 * 10)

    InfoCard {
        Text("Sleep efficiency, last 4 weeks", style = MaterialTheme.typography.titleLarge)
        Text(
            "${current.date.display()}: ${current.stats().efficiency}%, " +
                "${formatDuration(current.stats().asleep)} asleep",
        )
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(160.dp)
                .semantics { contentDescription = "Chart of sleep efficiency per night" }
                .pointerInput(shown) {
                    detectTapGestures { selected = nearest(shown, start, it.x, plotWidth(size.width.toFloat(), density)) }
                }
                .pointerInput(shown) {
                    detectHorizontalDragGestures { change, _ ->
                        selected = nearest(shown, start, change.position.x, plotWidth(size.width.toFloat(), density))
                    }
                },
        ) {
            val inset = 8.dp.toPx()
            val plotWidth = plotWidth(size.width, density)
            fun x(date: LocalDate) = xOf(date, start, plotWidth)
            fun y(percent: Int) = size.height - inset - (percent - lowest) / (100f - lowest) * (size.height - 2 * inset)
            fun label(percent: Int, text: String) {
                val layout = textMeasurer.measure(text, labelStyle)
                drawText(layout, topLeft = Offset(size.width - layout.size.width, y(percent) - layout.size.height / 2))
            }

            listOf(lowest, 100).forEach {
                drawLine(grid, Offset(0f, y(it)), Offset(plotWidth, y(it)), 1.dp.toPx())
                label(it, "$it%")
            }
            drawLine(
                color = goal,
                start = Offset(0f, y(LENGTHEN_FROM_EFFICIENCY)),
                end = Offset(plotWidth, y(LENGTHEN_FROM_EFFICIENCY)),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
            )
            label(LENGTHEN_FROM_EFFICIENCY, "Goal $LENGTHEN_FROM_EFFICIENCY%")

            // Nights without an entry leave a gap.
            shown.zipWithNext().filter { (a, b) -> a.date.plusDays(1) == b.date }.forEach { (a, b) ->
                drawLine(
                    color = line,
                    start = Offset(x(a.date), y(a.stats().efficiency)),
                    end = Offset(x(b.date), y(b.stats().efficiency)),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
            shown.forEach {
                val center = Offset(x(it.date), y(it.stats().efficiency))
                if (it == current) {
                    drawCircle(surface, 8.dp.toPx(), center)
                    drawCircle(line, 6.dp.toPx(), center)
                } else {
                    drawCircle(line, 3.dp.toPx(), center)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(start.display(), style = labelStyle)
            Text("Tap a night for its values", style = labelStyle)
            Text(today.display(), style = labelStyle)
        }
    }
}

/** Leaves room for the labels on the right. */
private fun plotWidth(width: Float, density: Float) = width - 64 * density

private fun xOf(date: LocalDate, start: LocalDate, plotWidth: Float): Float {
    val day = ChronoUnit.DAYS.between(start, date)
    return plotWidth * (day + 0.5f) / DAYS_SHOWN
}

private fun nearest(nights: List<Night>, start: LocalDate, x: Float, plotWidth: Float): LocalDate =
    nights.minBy { abs(xOf(it.date, start, plotWidth) - x) }.date

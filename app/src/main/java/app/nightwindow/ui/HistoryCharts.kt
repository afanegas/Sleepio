package app.nightwindow.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.nightwindow.domain.HistoryPoint
import app.nightwindow.domain.LENGTHEN_FROM_EFFICIENCY
import kotlin.math.roundToInt

/** The widest label on the right of a chart. All charts leave room for it, so that they line up. */
private const val GOAL_LABEL = "Goal $LENGTHEN_FROM_EFFICIENCY%"

/** Room for the dates below a chart. */
private val dateHeight = 24.dp

@Composable
fun EfficiencyChart(points: List<HistoryPoint>, selected: Int, onSelect: (Int) -> Unit) {
    val line = MaterialTheme.colorScheme.primary
    val surface = MaterialTheme.colorScheme.surfaceContainerHighest
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    // Starts at 50 %, or lower if a night was worse.
    val lowest = minOf(50, points.mapNotNull { it.averages?.stats?.efficiency }.min() / 10 * 10)

    HistoryChart("Chart of sleep efficiency", 170.dp, points, selected, onSelect) { plot ->
        fun y(percent: Int) = plot.y((100f - percent) / (100 - lowest))
        listOf(lowest, 100).forEach { plot.gridLine(y(it), "$it%") }
        plot.dashedLine(muted, listOf(Offset(0f, y(LENGTHEN_FROM_EFFICIENCY)), Offset(plot.width, y(LENGTHEN_FROM_EFFICIENCY))))
        plot.label(y(LENGTHEN_FROM_EFFICIENCY), GOAL_LABEL)

        val centers = points.mapIndexed { index, point ->
            point.averages?.let { Offset(plot.center(index), y(it.stats.efficiency)) }
        }
        // Nights without an entry leave a gap.
        centers.zipWithNext { a, b ->
            if (a != null && b != null) drawLine(line, a, b, 2.dp.toPx(), StrokeCap.Round)
        }
        centers.forEachIndexed { index, center ->
            if (center == null) return@forEachIndexed
            if (index == selected) {
                drawCircle(surface, 8.dp.toPx(), center)
                drawCircle(line, 6.dp.toPx(), center)
            } else {
                drawCircle(line, 3.dp.toPx(), center)
            }
        }
    }
}

/** Every night as a bar from going to bed to getting up, with the sleep window that applied. */
@Composable
fun NightsChart(points: List<HistoryPoint>, selected: Int, onSelect: (Int) -> Unit) {
    val asleep = MaterialTheme.colorScheme.primary
    val awake = MaterialTheme.colorScheme.tertiary
    val surface = MaterialTheme.colorScheme.surfaceContainerHighest
    val window = MaterialTheme.colorScheme.onSurface
    val starts = points.mapNotNull { it.averages?.bed } + points.mapNotNull { it.window?.bed?.toDouble() }
    val ends = points.mapNotNull { it.averages?.up } + points.mapNotNull { it.window?.up?.toDouble() }
    val top = (starts.min() / 60).toInt() * 60
    val bottom = (ends.max() / 60).toInt() * 60 + 60
    val gridStep = if (bottom - top <= 12 * 60) 120 else 240

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        HistoryChart("Chart of bedtimes, sleep and getting up", 220.dp, points, selected, onSelect) { plot ->
            fun y(minutes: Double) = plot.y(((minutes - top) / (bottom - top)).toFloat())
            ((top + gridStep - 1) / gridStep * gridStep..bottom step gridStep).forEach {
                plot.gridLine(y(it.toDouble()), noonTime(it.toDouble()).display())
            }
            val barWidth = minOf(22.dp.toPx(), plot.column - 2.dp.toPx())
            points.forEachIndexed { index, point ->
                val night = point.averages ?: return@forEachIndexed
                val left = plot.center(index) - barWidth / 2
                fun bar(color: Color, from: Double, to: Double, corner: Dp) = drawRoundRect(
                    color, Offset(left, y(from)), Size(barWidth, y(to) - y(from)), CornerRadius(corner.toPx()),
                )
                bar(awake, night.bed, night.up, 4.dp)
                if (night.stats.asleep > 0) {
                    val start = night.bed + night.untilAsleep
                    val half = night.stats.asleep / 2
                    bar(asleep, start, start + half, 1.dp)
                    bar(asleep, start + half + night.awake, start + 2 * half + night.awake, 1.dp)
                }
            }
            listOf<(HistoryPoint) -> Int?>({ it.window?.bed }, { it.window?.up }).forEach { edge ->
                var steps = emptyList<Offset>()
                points.forEachIndexed { index, point ->
                    val minutes = edge(point)
                    if (minutes == null) {
                        plot.dashedLine(window, steps, halo = surface)
                        steps = emptyList()
                    } else {
                        steps = steps + Offset(index * plot.column, y(minutes.toDouble())) +
                            Offset((index + 1) * plot.column, y(minutes.toDouble()))
                    }
                }
                plot.dashedLine(window, steps, halo = surface)
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            LegendEntry("Asleep") { Box(Modifier.size(12.dp).background(asleep, RoundedCornerShape(3.dp))) }
            LegendEntry("Awake in bed") { Box(Modifier.size(12.dp).background(awake, RoundedCornerShape(3.dp))) }
            if (points.any { it.window != null }) {
                LegendEntry("Your window") {
                    Canvas(Modifier.size(18.dp, 12.dp)) {
                        drawLine(window, Offset(0f, center.y), Offset(size.width, center.y), 1.5.dp.toPx(), pathEffect = dashes())
                    }
                }
            }
        }
        Text(
            "The diary doesn't ask when you were awake at night, so it is always drawn in the middle.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LegendEntry(text: String, symbol: @Composable () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        symbol()
        Text(text, style = MaterialTheme.typography.labelMedium)
    }
}

/** One column per point, with dates below, labels on the right and the selected column marked. */
@Composable
private fun HistoryChart(
    description: String,
    height: Dp,
    points: List<HistoryPoint>,
    selected: Int,
    onSelect: (Int) -> Unit,
    draw: DrawScope.(Plot) -> Unit,
) {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val labelWidth = measurer.measure(GOAL_LABEL, style).size.width + with(LocalDensity.current) { 10.dp.toPx() }
    val grid = MaterialTheme.colorScheme.outlineVariant
    val marked = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    val currentPoints by rememberUpdatedState(points)
    val select by rememberUpdatedState(onSelect)

    fun selectAt(x: Float, plotWidth: Float) {
        val index = (x / plotWidth * currentPoints.size).toInt().coerceIn(currentPoints.indices)
        if (currentPoints[index].averages != null) select(index)
    }

    Canvas(
        Modifier
            .fillMaxWidth()
            .height(height)
            .semantics { contentDescription = description }
            .pointerInput(labelWidth) { detectTapGestures { selectAt(it.x, size.width - labelWidth) } }
            .pointerInput(labelWidth) {
                detectHorizontalDragGestures { change, _ -> selectAt(change.position.x, size.width - labelWidth) }
            },
    ) {
        val plot = Plot(this, points.size, size.width - labelWidth, grid, measurer, style)
        drawRoundRect(
            marked, Offset(selected * plot.column, 0f), Size(plot.column, plot.height), CornerRadius(6.dp.toPx()),
        )
        draw(plot)
        plot.dates(points)
    }
}

/** Positions and shared parts of a chart. */
private class Plot(
    private val scope: DrawScope,
    private val columns: Int,
    val width: Float,
    private val grid: Color,
    private val measurer: TextMeasurer,
    private val style: TextStyle,
) {
    val height = with(scope) { size.height - dateHeight.toPx() }
    val column = width / columns

    fun center(index: Int) = (index + 0.5f) * column

    /** From 0 at the top to 1 at the bottom. */
    fun y(share: Float) = with(scope) { 8.dp.toPx() + share * (this@Plot.height - 16.dp.toPx()) }

    fun gridLine(y: Float, text: String) {
        scope.drawLine(grid, Offset(0f, y), Offset(width, y), with(scope) { 1.dp.toPx() })
        label(y, text)
    }

    fun label(y: Float, text: String) {
        val layout = measurer.measure(text, style, maxLines = 1)
        scope.drawText(layout, topLeft = Offset(scope.size.width - layout.size.width, y - layout.size.height / 2))
    }

    /** The [halo] keeps the line readable on top of the bars. */
    fun dashedLine(color: Color, line: List<Offset>, halo: Color? = null) {
        if (line.isEmpty()) return
        val path = Path().apply {
            moveTo(line.first().x, line.first().y)
            line.drop(1).forEach { lineTo(it.x, it.y) }
        }
        with(scope) {
            if (halo != null) drawPath(path, halo, style = Stroke(3.5.dp.toPx()))
            drawPath(path, color, style = Stroke(1.5.dp.toPx(), pathEffect = dashes()))
        }
    }

    /** Every date if they are few, otherwise four that are spread evenly. */
    fun dates(points: List<HistoryPoint>) {
        val every = columns <= 7
        val shown = if (every) points.indices.toList() else (0..3).map { (it * (columns - 1) / 3f).roundToInt() }
        var free = 0f
        shown.forEach { index ->
            val day = points[index].days.first
            val layout = measurer.measure(if (every) day.displayWeekday() else day.displayShort(), style, maxLines = 1)
            val left = (center(index) - layout.size.width / 2).coerceIn(0f, scope.size.width - layout.size.width)
            // With large text there may not be room for every date.
            if (left < free) return@forEach
            scope.drawText(layout, topLeft = Offset(left, scope.size.height - layout.size.height))
            free = left + layout.size.width + with(scope) { 4.dp.toPx() }
        }
    }
}

private fun DrawScope.dashes() = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 3.dp.toPx()))

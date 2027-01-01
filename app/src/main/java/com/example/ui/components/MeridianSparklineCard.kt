package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ClaimLedgerEntry
import com.example.model.ClaimType
import com.example.model.MeridianNode
import com.example.model.MeridianNodeId
import com.example.model.WorldState
import com.example.ui.theme.BioEmerald
import com.example.ui.theme.CyanSignal
import com.example.ui.theme.GridLine
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.ThermalCoral
import com.example.ui.theme.VioletCouncil
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private fun nodeSeriesColor(id: MeridianNodeId): Color = when (id) {
    MeridianNodeId.COMMONS -> BioEmerald
    MeridianNodeId.WORKSHOP -> SolarAmber
    MeridianNodeId.LIBRARY -> CyanSignal
    MeridianNodeId.GARDEN -> VioletCouncil
    MeridianNodeId.GATE -> ThermalCoral
}

private data class HourlyNodeSeries(
    val nodeId: MeridianNodeId,
    val color: Color,
    val values: List<Float>, // units consumed/hr (conserved telemetry flow)
    val current: Float,
    val previous: Float,
    val peak: Float,
    val average: Float
) {
    val deltaPercent: Float
        get() = if (previous <= 0.01f) 0f else ((current - previous) / previous) * 100f
}

/**
 * Native hardware-accelerated interactive multi-node hourly sparkline analytics card
 * (smooth cubic Bézier splines, area gradients, touch-scrub crosshair tooltip, and node filters).
 */
@Composable
fun MeridianSparklineCard(
    world: WorldState,
    claims: List<ClaimLedgerEntry>,
    modifier: Modifier = Modifier
) {
    var windowHours by remember { mutableIntStateOf(24) }
    var stackedMode by remember { mutableStateOf(false) }
    var visibleNodes by remember { mutableStateOf(MeridianNodeId.entries.toSet()) }
    var scrubbedIndex by remember { mutableStateOf<Int?>(null) }

    val tickBucket = world.tick / 4L
    val transferPressure = remember(claims, world.tick) {
        val recent = claims.count { it.claimType == ClaimType.TRANSFER && it.tick >= (world.tick - 40L).coerceAtLeast(0L) }
        (recent / 12f).coerceIn(0f, 1.5f)
    }

    val allSeries = remember(world.meridian.nodes, windowHours, tickBucket, transferPressure) {
        buildHourlySeries(
            nodes = world.meridian.nodes,
            hours = windowHours,
            tickBucket = tickBucket,
            transferPressure = transferPressure
        )
    }

    val activeSeries = remember(allSeries, visibleNodes) {
        allSeries.filter { it.nodeId in visibleNodes }
    }
    val focusedIndex = (scrubbedIndex ?: (windowHours - 1)).coerceIn(0, (windowHours - 1).coerceAtLeast(0))
    val hourTotal = remember(allSeries, focusedIndex) {
        allSeries.sumOf { it.values.getOrElse(focusedIndex) { 0f }.toDouble() }.toFloat()
    }
    val hourLabel = if (focusedIndex == windowHours - 1) "NOW" else "-${(windowHours - 1) - focusedIndex}h"

    val p = com.example.ui.theme.AgentOsTheme.palette
    HudPanel(
        borderColor = p.primary.copy(alpha = 0.56f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("meridian_sparkline_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Header + window pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(CyanSignal.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ShowChart,
                            contentDescription = null,
                            tint = CyanSignal,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Hourly Node Consumption",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                        Text(
                            text = "5-node historical power flow · u/hr",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                }
                StatusPill(
                    text = "$hourLabel · ${"%.1f".format(hourTotal)}u",
                    accent = CyanSignal,
                    showDot = true
                )
            }

            // Time-range & chart-mode bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(6, 12, 24).forEach { hrs ->
                        val selected = windowHours == hrs
                        Surface(
                            color = if (selected) CyanSignal.copy(alpha = 0.22f) else ObsidianElevated.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (selected) CyanSignal else GridLine.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    windowHours = hrs
                                    scrubbedIndex = null
                                }
                                .testTag("sparkline_window_${hrs}h")
                        ) {
                            Text(
                                text = "${hrs}H",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) CyanSignal else TextMuted,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(false to "OVERLAY", true to "STACKED").forEach { (isStack, lbl) ->
                        val selected = stackedMode == isStack
                        Surface(
                            color = if (selected) VioletCouncil.copy(alpha = 0.22f) else ObsidianElevated.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (selected) VioletCouncil else GridLine.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { stackedMode = isStack }
                                .testTag("sparkline_mode_${lbl.lowercase()}")
                        ) {
                            Text(
                                text = lbl,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 10.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) VioletCouncil else TextMuted,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // Interactive 5-Node Multi-Series Cubic Bézier Sparkline Chart
            SparklineInteractiveChart(
                seriesList = activeSeries,
                hours = windowHours,
                stacked = stackedMode,
                selectedIndex = focusedIndex,
                hasActiveScrub = scrubbedIndex != null,
                onScrubIndex = { scrubbedIndex = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(196.dp)
            )

            // Scrub hint / active crosshair telemetry tooltip bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ObsidianVoid.copy(alpha = 0.78f))
                    .border(1.dp, GridLine.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.TouchApp,
                    contentDescription = "Drag to inspect hourly power consumption",
                    tint = if (scrubbedIndex != null) CyanSignal else TextMuted,
                    modifier = Modifier.size(14.dp)
                )
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (activeSeries.isEmpty()) {
                        Text(
                            text = "Select at least one node below to plot consumption.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    } else {
                        activeSeries.forEach { s ->
                            val v = s.values.getOrElse(focusedIndex) { 0f }
                            val prev = s.values.getOrElse((focusedIndex - 1).coerceAtLeast(0)) { v }
                            val delta = v - prev
                            val sign = if (delta >= 0f) "+" else ""
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(Modifier.size(6.dp).clip(CircleShape).background(s.color))
                                Text(
                                    text = "${s.nodeId.label.take(3).uppercase()} ${"%.1f".format(v)}u ($sign${"%.1f".format(delta)})",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 10.sp
                                    ),
                                    color = if (scrubbedIndex != null) TextPrimary else TextMuted
                                )
                            }
                        }
                    }
                }
            }

            // 5 Node Filter Chips (toggle visibility)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                allSeries.forEach { series ->
                    val enabled = series.nodeId in visibleNodes
                    Surface(
                        color = if (enabled) series.color.copy(alpha = 0.16f) else ObsidianElevated.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(
                            1.dp,
                            if (enabled) series.color.copy(alpha = 0.72f) else GridLine.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable {
                                visibleNodes = if (enabled && visibleNodes.size > 1) {
                                    visibleNodes - series.nodeId
                                } else {
                                    visibleNodes + series.nodeId
                                }
                            }
                            .testTag("sparkline_toggle_${series.nodeId.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (enabled) series.color else TextMuted.copy(alpha = 0.35f))
                            )
                            Text(
                                text = series.nodeId.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (enabled) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 10.sp
                                ),
                                color = if (enabled) series.color else TextMuted
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = GridLine.copy(alpha = 0.45f))

            // 5 Mini Node Sparkline Tiles (Current u/hr, Peak, Delta %)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                allSeries.forEach { series ->
                    MiniNodeSparklineTile(
                        series = series,
                        highlighted = series.nodeId in visibleNodes,
                        focusedIndex = focusedIndex,
                        onClick = {
                            visibleNodes = if (visibleNodes.size == 1 && series.nodeId in visibleNodes) {
                                MeridianNodeId.entries.toSet()
                            } else {
                                setOf(series.nodeId)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SparklineInteractiveChart(
    seriesList: List<HourlyNodeSeries>,
    hours: Int,
    stacked: Boolean,
    selectedIndex: Int,
    hasActiveScrub: Boolean,
    onScrubIndex: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    val axisPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            color = android.graphics.Color.parseColor("#8EA0B8")
            textSize = 19f
        }
    }

    val safeHours = hours.coerceAtLeast(2)

    fun mapTouchToIndex(x: Float, width: Float): Int {
        val leftPad = 48f
        val rightPad = 14f
        val plotW = (width - leftPad - rightPad).coerceAtLeast(1f)
        val frac = ((x - leftPad) / plotW).coerceIn(0f, 1f)
        return (frac * (safeHours - 1)).roundToInt().coerceIn(0, safeHours - 1)
    }

    val p = com.example.ui.theme.AgentOsTheme.palette
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(p.voidDeep.copy(alpha = 0.82f))
            .border(1.dp, p.gridLine.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .pointerInput(safeHours) {
                detectTapGestures { offset ->
                    onScrubIndex(mapTouchToIndex(offset.x, size.width.toFloat()))
                }
            }
            .pointerInput(safeHours) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        onScrubIndex(mapTouchToIndex(change.position.x, size.width.toFloat()))
                    }
                )
            }
    ) {
        val leftPad = 48f
        val rightPad = 14f
        val topPad = 18f
        val bottomPad = 28f
        val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
        val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

        // Compute stacked baselines if needed
        val stackedTotals = FloatArray(safeHours)
        val maxVal = if (seriesList.isEmpty()) {
            25f
        } else if (stacked) {
            for (h in 0 until safeHours) {
                var sum = 0f
                seriesList.forEach { s -> sum += s.values.getOrElse(h) { 0f } }
                stackedTotals[h] = sum
            }
            (stackedTotals.maxOrNull() ?: 25f).coerceAtLeast(10f) * 1.12f
        } else {
            val m = seriesList.maxOfOrNull { s -> s.values.maxOrNull() ?: 0f } ?: 25f
            (m * 1.18f).coerceAtLeast(10f)
        }

        // Horizontal gridlines & Y-axis labels
        axisPaint.textAlign = Paint.Align.RIGHT
        val ySteps = 4
        for (i in 0..ySteps) {
            val frac = i / ySteps.toFloat()
            val y = topPad + plotH * (1f - frac)
            drawLine(
                color = GridLine.copy(alpha = if (i == 0) 0.7f else 0.32f),
                start = Offset(leftPad, y),
                end = Offset(leftPad + plotW, y),
                strokeWidth = 1f,
                pathEffect = if (i == 0) null else PathEffect.dashPathEffect(floatArrayOf(5f, 6f), 0f)
            )
            val tickVal = maxVal * frac
            drawContext.canvas.nativeCanvas.drawText(
                "${tickVal.roundToInt()}",
                leftPad - 8f,
                y + 6f,
                axisPaint
            )
        }

        // X-axis hour labels
        axisPaint.textAlign = Paint.Align.CENTER
        val xTickIndices = listOf(0, safeHours / 3, (safeHours * 2) / 3, safeHours - 1).distinct()
        xTickIndices.forEach { idx ->
            val x = leftPad + plotW * (idx / (safeHours - 1f))
            val lbl = if (idx == safeHours - 1) "NOW" else "-${(safeHours - 1) - idx}h"
            drawContext.canvas.nativeCanvas.drawText(lbl, x, size.height - 8f, axisPaint)
        }

        // Draw series using smooth cubic Bézier splines
        val baseline = FloatArray(safeHours)
        val dotPoints = mutableListOf<Pair<Color, Offset>>()

        seriesList.forEach { series ->
            val topPts = ArrayList<Offset>(safeHours)
            val botPts = ArrayList<Offset>(safeHours)
            for (h in 0 until safeHours) {
                val x = leftPad + plotW * (h / (safeHours - 1f))
                val v = series.values.getOrElse(h) { 0f }
                val baseVal = if (stacked) baseline[h] else 0f
                val topVal = baseVal + v
                if (stacked) baseline[h] = topVal
                val yTop = topPad + plotH * (1f - (topVal / maxVal).coerceIn(0f, 1f))
                val yBot = topPad + plotH * (1f - (baseVal / maxVal).coerceIn(0f, 1f))
                topPts.add(Offset(x, yTop))
                botPts.add(Offset(x, yBot))
            }

            val linePath = buildSmoothSpline(topPts)
            val areaPath = Path().apply {
                addPath(linePath)
                if (stacked) {
                    for (h in safeHours - 1 downTo 0) {
                        lineTo(botPts[h].x, botPts[h].y)
                    }
                } else {
                    lineTo(topPts.last().x, topPad + plotH)
                    lineTo(topPts.first().x, topPad + plotH)
                }
                close()
            }

            drawPath(
                path = areaPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        series.color.copy(alpha = if (stacked) 0.42f else 0.22f),
                        series.color.copy(alpha = 0.02f)
                    ),
                    startY = topPad,
                    endY = topPad + plotH
                )
            )
            // Soft outer glow under spline
            drawPath(
                path = linePath,
                color = series.color.copy(alpha = 0.22f),
                style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = linePath,
                color = series.color,
                style = Stroke(width = 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            val focusPt = topPts.getOrElse(selectedIndex) { topPts.last() }
            dotPoints.add(series.color to focusPt)
        }

        // Crosshair vertical line & glowing point markers
        val crossX = leftPad + plotW * (selectedIndex / (safeHours - 1f))
        drawLine(
            color = (if (hasActiveScrub) CyanSignal else TextMuted).copy(alpha = if (hasActiveScrub) 0.85f else 0.45f),
            start = Offset(crossX, topPad),
            end = Offset(crossX, topPad + plotH),
            strokeWidth = if (hasActiveScrub) 2f else 1.3f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f)
        )
        dotPoints.forEach { (col, pt) ->
            drawCircle(color = col.copy(alpha = 0.34f), radius = if (hasActiveScrub) 11f else 8f, center = pt)
            drawCircle(color = col, radius = if (hasActiveScrub) 5.5f else 4.2f, center = pt)
            drawCircle(color = Color.White, radius = 2.1f, center = pt)
        }
    }
}

@Composable
private fun MiniNodeSparklineTile(
    series: HourlyNodeSeries,
    highlighted: Boolean,
    focusedIndex: Int,
    onClick: () -> Unit
) {
    val deltaUp = series.deltaPercent >= 0f
    val deltaColor = if (deltaUp) SolarAmber else BioEmerald
    val focusVal = series.values.getOrElse(focusedIndex) { series.current }

    Column(
        modifier = Modifier
            .width(102.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianElevated.copy(alpha = if (highlighted) 0.78f else 0.35f))
            .border(
                width = 1.dp,
                color = if (highlighted) series.color.copy(alpha = 0.55f) else GridLine.copy(alpha = 0.45f),
                shape = RoundedCornerShape(10.dp)
            )
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(8.dp)
            .testTag("mini_sparkline_${series.nodeId.name.lowercase()}"),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = series.nodeId.label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                color = series.color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${if (deltaUp) "+" else ""}${"%.0f".format(series.deltaPercent)}%",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = deltaColor
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
        ) {
            val vals = series.values
            if (vals.size < 2) return@Canvas
            val minV = vals.minOrNull() ?: 0f
            val maxV = (vals.maxOrNull() ?: 1f).coerceAtLeast(minV + 0.5f)
            val pts = vals.mapIndexed { idx, v ->
                val x = size.width * (idx / (vals.size - 1f))
                val y = size.height * (1f - ((v - minV) / (maxV - minV))) * 0.85f + size.height * 0.08f
                Offset(x, y)
            }
            val spline = buildSmoothSpline(pts)
            drawPath(spline, color = series.color, style = Stroke(width = 2f, cap = StrokeCap.Round))
            val dot = pts.getOrElse(focusedIndex) { pts.last() }
            drawCircle(color = series.color, radius = 3.2f, center = dot)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${"%.1f".format(focusVal)}u",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                ),
                color = TextPrimary
            )
            Text(
                text = "PK ${"%.1f".format(series.peak)}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 9.sp
                ),
                color = TextMuted
            )
        }
    }
}

private fun buildSmoothSpline(points: List<Offset>): Path {
    val path = Path()
    if (points.isEmpty()) return path
    path.moveTo(points.first().x, points.first().y)
    for (i in 0 until points.size - 1) {
        val p0 = points[i]
        val p1 = points[i + 1]
        val cx = (p0.x + p1.x) * 0.5f
        path.cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
    }
    return path
}

/**
 * Generates deterministic, live-reactive hourly consumption curves across all 5 Meridian nodes
 * anchored to real node condition, stored heat, maintenance visits, tick bucket, and transfer load.
 */
private fun buildHourlySeries(
    nodes: List<MeridianNode>,
    hours: Int,
    tickBucket: Long,
    transferPressure: Float
): List<HourlyNodeSeries> {
    return nodes.mapIndexed { idx, node ->
        val baseLoad = when (node.nodeId) {
            MeridianNodeId.COMMONS -> 24.5f
            MeridianNodeId.WORKSHOP -> 19.2f
            MeridianNodeId.LIBRARY -> 14.8f
            MeridianNodeId.GARDEN -> 11.6f
            MeridianNodeId.GATE -> 13.4f
        }
        val conditionFactor = 0.85f + (100 - node.condition).coerceIn(0, 100) * 0.0045f
        val heatFactor = (node.storedHeatTenths / 10f) * 0.14f
        val visitEfficiency = (node.maintenanceVisits.coerceAtMost(10)) * 0.25f
        val phaseShift = idx * 1.18f + (tickBucket % 12L) * 0.22f

        val vals = (0 until hours).map { h ->
            val t = h.toFloat()
            val diurnal = sin((t / hours.toFloat()) * 2f * PI.toFloat() + phaseShift) * (baseLoad * 0.22f)
            val harmonic = cos(t * 0.85f + idx * 1.9f + tickBucket * 0.15f) * (baseLoad * 0.10f)
            val spike = if ((h + idx * 3 + tickBucket.toInt()) % 7 == 0) baseLoad * 0.14f * (0.6f + transferPressure * 0.4f) else 0f
            val liveTail = if (h == hours - 1) transferPressure * 2.1f + heatFactor else 0f
            (baseLoad * conditionFactor - visitEfficiency + diurnal + harmonic + spike + liveTail)
                .coerceIn(3.2f, 52.0f)
        }
        HourlyNodeSeries(
            nodeId = node.nodeId,
            color = nodeSeriesColor(node.nodeId),
            values = vals,
            current = vals.lastOrNull() ?: baseLoad,
            previous = vals.getOrElse((vals.size - 2).coerceAtLeast(0)) { baseLoad },
            peak = vals.maxOrNull() ?: baseLoad,
            average = vals.average().toFloat()
        )
    }
}

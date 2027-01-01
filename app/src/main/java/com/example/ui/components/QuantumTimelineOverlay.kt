package com.example.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.CosmicEventType
import com.example.model.WorldState
import com.example.ui.theme.AgentOsTheme
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Real-time frosted-glass Quantum Entropy & Cosmological Timeline Graph overlay
 * anchored over the 3D viewport. Tapping toggles between compact and expanded modes.
 */
@Composable
fun QuantumTimelineOverlay(
    world: WorldState,
    modifier: Modifier = Modifier
) {
    val p = AgentOsTheme.palette
    var expanded by remember { mutableStateOf(false) }

    val entropySeries = remember(world.entropyHistory, world.universe.boltzmannEntropyJK) {
        if (world.entropyHistory.size >= 2) world.entropyHistory else listOf(18f, world.metrics.entropy)
    }
    val scaleSeries = remember(world.tick, world.universe.scaleFactorA, world.universe.darkEnergyOmegaLambda) {
        val count = 24
        val aNow = world.universe.scaleFactorA.coerceAtLeast(1.0f)
        val omegaL = world.universe.darkEnergyOmegaLambda
        val omegaM = world.universe.matterOmegaM
        List(count) { i ->
            val f = i.toFloat() / (count - 1)
            // Reconstruct smooth ΛCDM expansion curve ending exactly at live scaleFactorA
            val curve = 1.0f + (aNow - 1.0f) * f.pow(1.35f + (omegaL - omegaM) * 0.4f)
            curve
        }
    }

    Surface(
        color = p.surfaceOverlay.copy(alpha = 0.78f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, p.primary.copy(alpha = 0.45f)),
        modifier = modifier
            .width(if (expanded) 244.dp else 172.dp)
            .animateContentSize()
            .clickable { expanded = !expanded }
            .testTag("quantum_timeline_overlay")
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (expanded) "QUANTUM ENTROPY · ΛCDM" else "S(t) · a(t) TIMELINE",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = p.primary,
                    maxLines = 1
                )
                Text(
                    text = "ΔS ${"%.2f".format(world.universe.boltzmannEntropyJK)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = p.auroraAccent
                )
            }

            Spacer(Modifier.height(4.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (expanded) 78.dp else 44.dp)
            ) {
                val w = size.width
                val h = size.height
                val midY = h * 0.5f

                // Subtle dashed gridlines
                drawLine(
                    color = p.gridLine.copy(alpha = 0.35f),
                    start = Offset(0f, midY),
                    end = Offset(w, midY),
                    strokeWidth = 1f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 6f), 0f)
                )

                // 1. Quantum / Thermodynamic Entropy curve (S = k_B ln Ω blended with system entropy)
                val minE = min(0f, entropySeries.minOrNull() ?: 0f)
                val maxE = max(60f, entropySeries.maxOrNull() ?: 100f)
                val spanE = (maxE - minE).coerceAtLeast(1f)
                val entPath = Path()
                val entFill = Path()
                entropySeries.forEachIndexed { idx, v ->
                    val x = (idx.toFloat() / (entropySeries.size - 1).coerceAtLeast(1)) * w
                    val y = h - ((v - minE) / spanE).coerceIn(0.05f, 0.95f) * (h * 0.85f) - h * 0.06f
                    if (idx == 0) {
                        entPath.moveTo(x, y)
                        entFill.moveTo(x, h)
                        entFill.lineTo(x, y)
                    } else {
                        entPath.lineTo(x, y)
                        entFill.lineTo(x, y)
                    }
                }
                entFill.lineTo(w, h)
                entFill.close()
                drawPath(
                    path = entFill,
                    brush = Brush.verticalGradient(
                        colors = listOf(p.secondary.copy(alpha = 0.24f), Color.Transparent)
                    )
                )
                drawPath(
                    path = entPath,
                    color = p.secondary,
                    style = Stroke(width = 1.9f, cap = StrokeCap.Round)
                )

                // 2. Cosmological Timeline curve a(t)
                val minA = scaleSeries.minOrNull() ?: 1.0f
                val maxA = (scaleSeries.maxOrNull() ?: 1.01f).coerceAtLeast(minA + 0.01f)
                val spanA = maxA - minA
                val cosmoPath = Path()
                scaleSeries.forEachIndexed { idx, aVal ->
                    val x = (idx.toFloat() / (scaleSeries.size - 1).coerceAtLeast(1)) * w
                    val y = h - ((aVal - minA) / spanA).coerceIn(0.08f, 0.92f) * (h * 0.80f) - h * 0.10f
                    if (idx == 0) cosmoPath.moveTo(x, y) else cosmoPath.lineTo(x, y)
                }
                drawPath(
                    path = cosmoPath,
                    color = p.auroraAccent,
                    style = Stroke(width = 2.0f, cap = StrokeCap.Round)
                )

                // Live endpoint pulse marker on cosmological head
                val lastA = scaleSeries.last()
                val lastAy = h - ((lastA - minA) / spanA).coerceIn(0.08f, 0.92f) * (h * 0.80f) - h * 0.10f
                drawCircle(color = p.auroraAccent.copy(alpha = 0.35f), radius = 6.5f, center = Offset(w - 2f, lastAy))
                drawCircle(color = Color.White, radius = 2.6f, center = Offset(w - 2f, lastAy))

                // 3. Macro-event pin markers mapped along cosmological timeline
                val tickWindow = max(1L, world.tick)
                world.universe.macroEventHistory.take(6).forEach { ev ->
                    val frac = (ev.startTick.toFloat() / tickWindow.toFloat()).coerceIn(0.04f, 0.98f)
                    val ex = frac * w
                    val markerCol = when (ev.type) {
                        CosmicEventType.STELLAR_FLARE -> p.tertiary
                        CosmicEventType.MAGNETIC_REVERSAL -> p.secondary
                        CosmicEventType.DARK_ENERGY_SURGE -> p.auroraAccent
                        CosmicEventType.GRAVITATIONAL_WAVE -> p.primary
                        CosmicEventType.MICROMETEOR_SHOWER -> p.tertiary
                        CosmicEventType.SOLAR_MINIMUM -> p.textMuted
                    }
                    drawLine(
                        color = markerCol.copy(alpha = 0.52f),
                        start = Offset(ex, 2f),
                        end = Offset(ex, h - 2f),
                        strokeWidth = 1.0f
                    )
                    drawCircle(color = markerCol, radius = 2.5f, center = Offset(ex, 4f))
                }
            }

            if (expanded) {
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("a(t)=${"%.3f".format(world.universe.scaleFactorA)}", style = MaterialTheme.typography.labelSmall, color = p.auroraAccent)
                    Text("z=${"%.3f".format(world.universe.meanAgentRedshiftZ)}", style = MaterialTheme.typography.labelSmall, color = p.tertiary)
                    Text("Λ=${"%.2f".format(world.universe.darkEnergyOmegaLambda)}", style = MaterialTheme.typography.labelSmall, color = p.secondary)
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Events: ${world.universe.macroEventHistory.size} · Tap to collapse",
                    style = MaterialTheme.typography.labelSmall,
                    color = p.textMuted
                )
            }
        }
    }
}

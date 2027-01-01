package com.example.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AgentManifest
import com.example.model.CognitionTraceStatus
import com.example.model.GeminiCognitionTrace
import com.example.model.WorldState
import com.example.ui.theme.AgentOsTheme
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

private fun auroraSpectrogramColor(intensity: Float): Color {
    val v = intensity.coerceIn(0f, 1f)
    return when {
        v < 0.35f -> {
            val f = v / 0.35f
            Color(0.08f + f * 0.04f, 0.14f + f * 0.42f, 0.38f + f * 0.45f, 0.85f)
        }
        v < 0.70f -> {
            val f = (v - 0.35f) / 0.35f
            Color(0.12f + f * 0.18f, 0.56f + f * 0.34f, 0.83f - f * 0.16f, 0.92f)
        }
        else -> {
            val f = (v - 0.70f) / 0.30f
            Color(0.30f + f * 0.68f, 0.90f - f * 0.08f, 0.67f - f * 0.45f, 0.98f)
        }
    }
}

/**
 * Real-time Neural Synthesis & Cognitive Weight Distribution Spectrogram HUD
 * overlay for the currently selected multi-agent node inside the 3D viewport.
 * Tapping expands full 7-trait weight distribution bars & Gemini trace metadata.
 */
@Composable
fun NeuralSpectrogramOverlay(
    agent: AgentManifest,
    world: WorldState,
    latestTrace: GeminiCognitionTrace?,
    isThinking: Boolean,
    modifier: Modifier = Modifier
) {
    val p = AgentOsTheme.palette
    var expanded by remember { mutableStateOf(false) }

    // Tick-synced bioluminescent synthesis pulse
    val tickPulse = remember { Animatable(0f) }
    LaunchedEffect(world.tick, isThinking) {
        tickPulse.snapTo(1f)
        tickPulse.animateTo(0f, tween(durationMillis = if (isThinking) 360 else 640, easing = FastOutSlowInEasing))
    }

    val g = agent.genome
    val weights = remember(g) {
        listOf(
            "COOP" to (g.cooperationEighths / 8f).coerceIn(0f, 1f),
            "EXPL" to (g.explorationEighths / 8f).coerceIn(0f, 1f),
            "CARE" to (g.careEighths / 8f).coerceIn(0f, 1f),
            "RISK" to (g.riskEighths / 8f).coerceIn(0f, 1f),
            "CHAN" to (g.channelingWillingnessEighths / 8f).coerceIn(0f, 1f),
            "EXTR" to (g.extractionEighths / 8f).coerceIn(0f, 1f),
            "DOM" to (g.dominanceEighths / 8f).coerceIn(0f, 1f)
        )
    }

    val tokenLoad = (agent.tokensUsed.toFloat() / agent.tokenBudget.coerceAtLeast(1)).coerceIn(0f, 1f)
    val coherencePct = (
        (latestTrace?.confidencePercent ?: 76) * 0.45f +
            (agent.genome.attestedFitness) * 0.35f +
            (agent.energy) * 0.20f
        ).coerceIn(12f, 99f).roundToInt()

    val isStreaming = isThinking || latestTrace?.status == CognitionTraceStatus.STREAMING

    Surface(
        color = p.surfaceOverlay.copy(alpha = 0.84f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = 1.dp + (tickPulse.value * 0.6f).dp,
            color = (if (isStreaming) p.auroraAccent else p.primary).copy(alpha = 0.55f + tickPulse.value * 0.35f)
        ),
        modifier = modifier
            .width(if (expanded) 236.dp else 188.dp)
            .animateContentSize()
            .clickable { expanded = !expanded }
            .testTag("neural_spectrogram_overlay")
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = "Neural synthesis spectrogram",
                        tint = if (isStreaming) p.auroraAccent else p.primary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "${agent.codename} NEURAL",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (isStreaming) p.auroraAccent else p.primary,
                        maxLines = 1
                    )
                }
                Text(
                    text = "$coherencePct%",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = p.tertiary
                )
            }

            Spacer(Modifier.height(4.dp))

            // 18 x 7 real-time neural synthesis frequency spectrogram driven by genome + tick + energy
            val pulseVal = tickPulse.value
            val tickMod = (world.tick % 64L).toFloat()
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (expanded) 58.dp else 38.dp)
            ) {
                val cols = 18
                val rows = 7
                val gap = 2f
                val cellW = (size.width - gap * (cols - 1)) / cols
                val cellH = (size.height - gap * (rows - 1)) / rows
                val boost = if (isStreaming) 0.24f else 0f

                for (r in 0 until rows) {
                    val weight = weights[r].second
                    for (c in 0 until cols) {
                        val tNorm = c.toFloat() / (cols - 1)
                        val wave = abs(sin((tickMod * 0.45f) + c * 0.55f + r * 0.85f + tokenLoad * 3.14f))
                        val energy = (weight * 0.58f + wave * 0.34f + tokenLoad * 0.16f + boost + pulseVal * 0.22f * tNorm)
                            .coerceIn(0.06f, 1.0f)
                        val col = auroraSpectrogramColor(energy)
                        drawRoundRect(
                            color = col,
                            topLeft = Offset(c * (cellW + gap), r * (cellH + gap)),
                            size = Size(cellW, cellH),
                            cornerRadius = CornerRadius(1.5f, 1.5f)
                        )
                    }
                }
            }

            Spacer(Modifier.height(3.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isStreaming) "SYNTH: STREAMING" else "SYNTH: T${world.tick}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isStreaming) p.auroraAccent else p.textMuted
                )
                Text(
                    text = latestTrace?.modelUsed?.take(12) ?: "${agent.capabilities.size} caps",
                    style = MaterialTheme.typography.labelSmall,
                    color = p.secondary
                )
            }

            if (expanded) {
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    weights.forEach { (label, wVal) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = p.textMuted,
                                modifier = Modifier.width(34.dp)
                            )
                            LinearProgressIndicator(
                                progress = { wVal },
                                color = auroraSpectrogramColor(wVal),
                                trackColor = p.voidDeep,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                            )
                            Text(
                                text = "${(wVal * 100).roundToInt()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = p.textPrimary,
                                modifier = Modifier.width(24.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

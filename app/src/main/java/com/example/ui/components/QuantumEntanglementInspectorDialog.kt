package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.AgentOsTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Interactive frosted-glass Quantum Entanglement Node Link Inspector visualizing
 * non-local Einstein-Rosen wormhole bridges between distant multi-agent clusters.
 */
@Composable
fun QuantumEntanglementInspectorDialog(
    links: List<QuantumWormholeLink>,
    selectedLinkId: String?,
    onSelectLink: (String?) -> Unit,
    onMeasureOrReEntangle: (QuantumWormholeLink) -> Unit,
    onInjectNonLocalPulse: (QuantumWormholeLink) -> Unit,
    onFocusAgent: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val p = AgentOsTheme.palette
    var localFocusId by remember(selectedLinkId, links) {
        mutableStateOf(selectedLinkId ?: links.firstOrNull()?.linkId)
    }
    val activeLink = links.firstOrNull { it.linkId == localFocusId } ?: links.firstOrNull()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        HudPanel(
            backgroundColor = p.surfaceOverlay.copy(alpha = 0.96f),
            borderColor = p.auroraAccent.copy(alpha = 0.78f),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .heightIn(max = 680.dp)
                .testTag("quantum_entanglement_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(p.auroraAccent.copy(alpha = 0.18f))
                                .border(1.dp, p.auroraAccent.copy(alpha = 0.72f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Hub,
                                contentDescription = null,
                                tint = p.auroraAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Quantum Wormhole Inspector",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = p.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${links.size} Non-Local ER=EPR Links · Bell Bound S ≤ 2.83",
                                style = MaterialTheme.typography.labelSmall,
                                color = p.auroraAccent
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_wormhole_inspector")
                    ) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Close wormhole inspector",
                            tint = p.textMuted
                        )
                    }
                }

                if (links.isEmpty()) {
                    HudInnerWell(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.Radar, contentDescription = null, tint = p.textMuted, modifier = Modifier.size(28.dp))
                            Text(
                                text = "Need at least 2 multi-agent nodes to form a non-local entanglement wormhole.",
                                style = MaterialTheme.typography.bodySmall,
                                color = p.textSecondary
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Active Wormhole Live Phase & Bell Violation Visualizer
                        if (activeLink != null) {
                            val stateAccent = when (activeLink.state) {
                                EntanglementState.BELL_LOCKED -> p.auroraAccent
                                EntanglementState.SUPERPOSED -> p.primary
                                EntanglementState.COHERENT_DRIFT -> p.tertiary
                                EntanglementState.COLLAPSED -> p.error
                            }

                            HudInnerWell(
                                borderColor = stateAccent.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${activeLink.anchorAgentA.codename} ⟷ ${activeLink.anchorAgentB.codename}",
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = p.textPrimary
                                        )
                                        StatusPill(
                                            text = activeLink.state.shortCode,
                                            accent = stateAccent,
                                            showDot = activeLink.state != EntanglementState.COLLAPSED
                                        )
                                    }
                                    Text(
                                        text = "${activeLink.fromClusterLabel}  ⇄  ${activeLink.toClusterLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = p.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    WormholePhaseVisualizerCanvas(
                                        link = activeLink,
                                        accentA = stateAccent,
                                        accentB = p.secondary,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(106.dp)
                                    )

                                    // 4 Telemetry readout chips
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        WormholeStatCell("FIDELITY", "${(activeLink.bellFidelity * 100f).roundToInt()}%", stateAccent, Modifier.weight(1f))
                                        WormholeStatCell("CHSH S", "%.2f".format(activeLink.chshS), if (activeLink.chshS > 2f) p.auroraAccent else p.tertiary, Modifier.weight(1f))
                                        WormholeStatCell("INFO", "${"%.1f".format(activeLink.mutualInfoBits)}b", p.primary, Modifier.weight(1f))
                                        WormholeStatCell("GAP", "${"%.1f".format(activeLink.spatialDistance)}u", p.secondary, Modifier.weight(1f))
                                    }

                                    // Decoherence & Entropy coupling bar
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Decoherence ${(activeLink.decoherenceRate * 100f).roundToInt()}% · Throat r=${"%.2f".format(activeLink.throatRadiusWorld)}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = p.textMuted
                                        )
                                        Text(
                                            text = if (activeLink.chshS > 2f) "BELL VIOLATED" else "CLASSICAL LIMIT",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = if (activeLink.chshS > 2f) p.auroraAccent else p.tertiary
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { activeLink.bellFidelity.coerceIn(0f, 1f) },
                                        color = stateAccent,
                                        trackColor = p.surfaceElevated,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                    )

                                    // Primary interactive wormhole actions
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = { onInjectNonLocalPulse(activeLink) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = p.auroraAccent,
                                                contentColor = p.voidDeep
                                            ),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(1.1f)
                                                .testTag("wormhole_inject_pulse_button")
                                        ) {
                                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(5.dp))
                                            Text("Sync Pulse", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                                        }
                                        OutlinedButton(
                                            onClick = { onMeasureOrReEntangle(activeLink) },
                                            border = BorderStroke(1.dp, stateAccent.copy(alpha = 0.8f)),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("wormhole_collapse_button")
                                        ) {
                                            Icon(Icons.Rounded.Sync, contentDescription = null, tint = stateAccent, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = if (activeLink.state == EntanglementState.COLLAPSED) "Re-Entangle" else "Measure",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = stateAccent
                                            )
                                        }
                                    }

                                    // Quick jump focus buttons for both endpoint agents
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                onFocusAgent(activeLink.anchorAgentA.agentId)
                                                onDismiss()
                                            },
                                            border = BorderStroke(1.dp, p.gridLine),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("Focus ${activeLink.anchorAgentA.codename}", style = MaterialTheme.typography.labelSmall, color = p.textPrimary, maxLines = 1)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                onFocusAgent(activeLink.anchorAgentB.agentId)
                                                onDismiss()
                                            },
                                            border = BorderStroke(1.dp, p.gridLine),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("Focus ${activeLink.anchorAgentB.codename}", style = MaterialTheme.typography.labelSmall, color = p.textPrimary, maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }

                        // Selectable Wormhole Link List
                        Text(
                            text = "ALL DETECTED WORMHOLE BRIDGES",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = p.textMuted
                        )
                        links.forEach { link ->
                            val isSelected = link.linkId == activeLink?.linkId
                            val accent = when (link.state) {
                                EntanglementState.BELL_LOCKED -> p.auroraAccent
                                EntanglementState.SUPERPOSED -> p.primary
                                EntanglementState.COHERENT_DRIFT -> p.tertiary
                                EntanglementState.COLLAPSED -> p.error
                            }
                            Surface(
                                color = if (isSelected) accent.copy(alpha = 0.16f) else p.surfaceElevated.copy(alpha = 0.50f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (isSelected) accent else p.gridLine.copy(alpha = 0.48f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        localFocusId = link.linkId
                                        onSelectLink(link.linkId)
                                    }
                                    .testTag("wormhole_link_row_${link.linkId}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${link.anchorAgentA.codename} ⟷ ${link.anchorAgentB.codename}",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = p.textPrimary
                                        )
                                        Text(
                                            text = "S=${"%.2f".format(link.chshS)} · Fid ${(link.bellFidelity * 100f).roundToInt()}% · ${link.sharedProtocolCount} binds · ${link.crossMessageCount} msgs",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = p.textMuted
                                        )
                                    }
                                    StatusPill(text = link.state.shortCode, accent = accent)
                                }
                            }
                        }

                        // Highlight Toggle
                        if (selectedLinkId != null) {
                            OutlinedButton(
                                onClick = { onSelectLink(null) },
                                border = BorderStroke(1.dp, p.gridLine),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Show All Wormholes at Full Brightness", style = MaterialTheme.typography.labelSmall, color = p.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WormholeStatCell(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val p = AgentOsTheme.palette
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(p.voidDeep.copy(alpha = 0.72f))
            .border(1.dp, p.gridLine.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
            color = p.textMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = accent
        )
    }
}

@Composable
private fun WormholePhaseVisualizerCanvas(
    link: QuantumWormholeLink,
    accentA: Color,
    accentB: Color,
    modifier: Modifier = Modifier
) {
    val p = AgentOsTheme.palette
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(p.voidDeep.copy(alpha = 0.88f))
            .border(1.dp, p.gridLine.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
    ) {
        val w = size.width
        val h = size.height
        val cy = h * 0.5f
        val leftX = 36f
        val rightX = w - 36f
        val span = (rightX - leftX).coerceAtLeast(10f)

        // Subtle horizon reference grid
        drawLine(
            color = p.gridLineSubtle.copy(alpha = 0.45f),
            start = Offset(leftX, cy),
            end = Offset(rightX, cy),
            strokeWidth = 1f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 6f), 0f)
        )

        // Throat pinch silhouette representing curved ER=EPR spacetime bridge
        val bridgeTop = Path()
        val bridgeBot = Path()
        val waveA = Path()
        val waveB = Path()
        val steps = 36
        for (i in 0..steps) {
            val t = i / steps.toFloat()
            val x = leftX + t * span
            val pinch = 0.30f + 0.70f * ((t - 0.5f) * 2f).let { it * it }
            val env = sin(t * PI.toFloat())
            val yTop = cy - (26f * pinch + 6f)
            val yBot = cy + (26f * pinch + 6f)
            val off = sin(t * 5f * PI.toFloat() + link.phaseRad) * (20f * link.bellFidelity) * env
            if (i == 0) {
                bridgeTop.moveTo(x, yTop)
                bridgeBot.moveTo(x, yBot)
                waveA.moveTo(x, cy + off)
                waveB.moveTo(x, cy - off)
            } else {
                bridgeTop.lineTo(x, yTop)
                bridgeBot.lineTo(x, yBot)
                waveA.lineTo(x, cy + off)
                waveB.lineTo(x, cy - off)
            }
        }
        drawPath(bridgeTop, color = accentA.copy(alpha = 0.35f), style = Stroke(width = 1.4f))
        drawPath(bridgeBot, color = accentB.copy(alpha = 0.35f), style = Stroke(width = 1.4f))
        drawPath(
            waveA,
            color = accentA.copy(alpha = if (link.state == EntanglementState.COLLAPSED) 0.30f else 0.90f),
            style = Stroke(width = 2.1f, cap = StrokeCap.Round)
        )
        drawPath(
            waveB,
            color = accentB.copy(alpha = if (link.state == EntanglementState.COLLAPSED) 0.25f else 0.78f),
            style = Stroke(width = 1.8f, cap = StrokeCap.Round)
        )

        // Endpoint portal rings
        listOf(leftX to accentA, rightX to accentB).forEachIndexed { idx, (px, col) ->
            val center = Offset(px, cy)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.65f), col.copy(alpha = 0.38f), Color.Transparent),
                    center = center,
                    radius = 24f
                ),
                radius = 24f,
                center = center
            )
            drawCircle(color = col, radius = 12f, center = center, style = Stroke(width = 2f))
            drawCircle(color = Color.White, radius = 3.5f, center = center)
            // Phase arrow tick
            val ang = link.phaseRad + if (idx == 0) 0f else PI.toFloat()
            drawLine(
                color = Color.White.copy(alpha = 0.9f),
                start = center,
                end = Offset(px + cos(ang) * 10f, cy + sin(ang) * 10f),
                strokeWidth = 1.6f,
                cap = StrokeCap.Round
            )
        }
    }
}

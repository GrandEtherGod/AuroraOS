package com.example.ui.components

import android.graphics.Paint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.example.model.AgentManifest
import com.example.model.ProtocolBinding
import com.example.model.WorldState
import com.example.ui.theme.AgentOsPalette
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

enum class EntanglementState(val label: String, val shortCode: String) {
    BELL_LOCKED("Bell-Locked", "LOCKED"),
    SUPERPOSED("Superposed", "SUPER"),
    COHERENT_DRIFT("Coherent Drift", "DRIFT"),
    COLLAPSED("Collapsed", "MEASURED")
}

data class QuantumWormholeLink(
    val linkId: String,
    val fromClusterId: String,
    val toClusterId: String,
    val fromClusterLabel: String,
    val toClusterLabel: String,
    val anchorAgentA: AgentManifest,
    val anchorAgentB: AgentManifest,
    val spatialDistance: Float,
    val bellFidelity: Float,        // 0..1
    val chshS: Float,               // Classical limit 2.0, Tsirelson bound 2.828
    val mutualInfoBits: Float,      // Non-local correlation bandwidth
    val decoherenceRate: Float,     // 0..1 per epoch
    val throatRadiusWorld: Float,   // Aperture scale in world units
    val phaseRad: Float,
    val sharedProtocolCount: Int,
    val crossMessageCount: Int,
    val entropyCouple: Float,
    val state: EntanglementState,
    val isInterCluster: Boolean
)

/**
 * Derives non-local quantum entanglement wormhole links bridging distant multi-agent
 * clusters and cross-cluster agent pairs using live genomes, IPC messages, protocol
 * bindings, and cosmological expansion metrics.
 */
fun computeQuantumWormholeLinks(
    world: WorldState,
    topology: HierarchicalTopology,
    bindings: List<ProtocolBinding>,
    collapsedOverrides: Set<String> = emptySet(),
    fidelityBoosts: Map<String, Float> = emptyMap()
): List<QuantumWormholeLink> {
    val agentsById = world.agents.associateBy { it.agentId }
    val clusters = topology.subnetworks
    if (world.agents.size < 2) return emptyList()

    val links = mutableListOf<QuantumWormholeLink>()
    val entropyNorm = (world.metrics.entropy / 100f).coerceIn(0f, 1f)
    val scaleBoost = (world.universe.scaleFactorA - 1f).coerceIn(0f, 2f)

    fun buildLink(
        clusterA: SubnetworkCluster?,
        clusterB: SubnetworkCluster?,
        agentA: AgentManifest,
        agentB: AgentManifest,
        isInterCluster: Boolean
    ): QuantumWormholeLink {
        val orderedIds = listOf(agentA.agentId, agentB.agentId).sorted()
        val linkId = "wh-${orderedIds[0]}-${orderedIds[1]}"
        val dx = agentA.position.x - agentB.position.x
        val dz = agentA.position.z - agentB.position.z
        val dist = hypot(dx, dz)

        val sharedBindings = bindings.count { b ->
            b.enabled && (
                (b.sourceNodeId == agentA.agentId && b.targetNodeId == agentB.agentId) ||
                    (b.sourceNodeId == agentB.agentId && b.targetNodeId == agentA.agentId)
                )
        }
        val crossMsgs = world.recentMessages.count { m ->
            (m.senderId == agentA.agentId && m.recipientId == agentB.agentId) ||
                (m.senderId == agentB.agentId && m.recipientId == agentA.agentId)
        }

        // Genome resonance: cosine-like trait harmony across the 7-trait vector
        val ga = agentA.genome
        val gb = agentB.genome
        val diffs = listOf(
            abs(ga.cooperation - gb.cooperation),
            abs(ga.exploration - gb.exploration),
            abs(ga.care - gb.care),
            abs(ga.risk - gb.risk),
            abs(ga.channelingWillingness - gb.channelingWillingness),
            abs(ga.extraction - gb.extraction),
            abs(ga.dominance - gb.dominance)
        )
        val harmony = (1f - diffs.average().toFloat()).coerceIn(0.15f, 1f)

        val boost = fidelityBoosts[linkId] ?: 0f
        val baseFidelity = (
            harmony * 0.56f +
                (sharedBindings.coerceAtMost(3) * 0.08f) +
                (crossMsgs.coerceAtMost(4) * 0.05f) +
                (1f - entropyNorm * 0.28f) * 0.24f +
                boost
            ).coerceIn(0.18f, 0.995f)

        val isCollapsed = linkId in collapsedOverrides
        val fidelity = if (isCollapsed) (baseFidelity * 0.34f).coerceAtLeast(0.12f) else baseFidelity
        // CHSH parameter S: classical <= 2.0, quantum Tsirelson bound = 2 * sqrt(2) ~= 2.828
        val chshS = (1.32f + fidelity * 1.508f).coerceIn(1.32f, 2.828f)
        val decoherence = (entropyNorm * 0.35f + scaleBoost * 0.14f + (1f - harmony) * 0.25f)
            .coerceIn(0.03f, 0.92f)
        val mutualInfo = (0.4f + fidelity * 3.8f + sharedBindings * 0.55f + crossMsgs * 0.25f)
            .coerceIn(0.3f, 6.4f)
        val phaseRad = (
            (world.tick * 0.11f) +
                (agentA.codename.hashCode() * 0.03f) +
                (agentB.codename.hashCode() * 0.05f)
            ) % (2f * PI.toFloat())
        val throatR = (0.28f + fidelity * 0.36f + (if (isInterCluster) 0.10f else 0f)).coerceIn(0.24f, 0.78f)

        val state = when {
            isCollapsed -> EntanglementState.COLLAPSED
            chshS >= 2.42f -> EntanglementState.BELL_LOCKED
            chshS >= 2.02f -> EntanglementState.SUPERPOSED
            else -> EntanglementState.COHERENT_DRIFT
        }

        return QuantumWormholeLink(
            linkId = linkId,
            fromClusterId = clusterA?.clusterId ?: "solo-a",
            toClusterId = clusterB?.clusterId ?: "solo-b",
            fromClusterLabel = clusterA?.label ?: agentA.codename,
            toClusterLabel = clusterB?.label ?: agentB.codename,
            anchorAgentA = agentA,
            anchorAgentB = agentB,
            spatialDistance = dist,
            bellFidelity = fidelity,
            chshS = chshS,
            mutualInfoBits = mutualInfo,
            decoherenceRate = decoherence,
            throatRadiusWorld = throatR,
            phaseRad = phaseRad,
            sharedProtocolCount = sharedBindings,
            crossMessageCount = crossMsgs,
            entropyCouple = ((entropyNorm + (1f - fidelity)) * 0.5f).coerceIn(0.05f, 0.99f),
            state = state,
            isInterCluster = isInterCluster
        )
    }

    // 1. Inter-cluster wormholes connecting the farthest / highest-resonance pair across each cluster pair
    if (clusters.size >= 2) {
        for (i in 0 until clusters.size) {
            for (j in i + 1 until clusters.size) {
                val cA = clusters[i]
                val cB = clusters[j]
                val membersA = cA.memberIds.mapNotNull { agentsById[it] }
                val membersB = cB.memberIds.mapNotNull { agentsById[it] }
                if (membersA.isEmpty() || membersB.isEmpty()) continue
                var bestPair = membersA.first() to membersB.first()
                var bestDist = -1f
                for (a in membersA) {
                    for (b in membersB) {
                        val d = hypot(a.position.x - b.position.x, a.position.z - b.position.z)
                        if (d > bestDist) {
                            bestDist = d
                            bestPair = a to b
                        }
                    }
                }
                links += buildLink(cA, cB, bestPair.first, bestPair.second, isInterCluster = true)
            }
        }
    }

    // 2. Fallback / supplemental non-local antipodal agent pair when fewer than 2 links exist
    if (links.size < 2 && world.agents.size >= 2) {
        val sortedByDist = mutableListOf<Pair<AgentManifest, AgentManifest>>()
        for (i in world.agents.indices) {
            for (j in i + 1 until world.agents.size) {
                sortedByDist += world.agents[i] to world.agents[j]
            }
        }
        sortedByDist
            .sortedByDescending { (a, b) -> hypot(a.position.x - b.position.x, a.position.z - b.position.z) }
            .forEach { (a, b) ->
                val orderedIds = listOf(a.agentId, b.agentId).sorted()
                val id = "wh-${orderedIds[0]}-${orderedIds[1]}"
                if (links.size < 3 && links.none { it.linkId == id }) {
                    val cA = clusters.firstOrNull { a.agentId in it.memberIds }
                    val cB = clusters.firstOrNull { b.agentId in it.memberIds }
                    links += buildLink(cA, cB, a, b, isInterCluster = cA?.clusterId != cB?.clusterId)
                }
            }
    }

    return links.sortedByDescending { it.bellFidelity }
}

/**
 * Draws luminous Einstein-Rosen non-local wormhole apertures and twisted
 * phase-locked helical tunnels between distant multi-agent clusters.
 */
fun DrawScope.drawQuantumWormholeLinks(
    links: List<QuantumWormholeLink>,
    selectedLinkId: String?,
    project: (Float, Float, Float) -> Offset,
    scale: Float,
    pulse: Float,
    slowPhase: Float,
    enableHoloGlow: Boolean,
    palette: AgentOsPalette,
    badgePaint: Paint
) {
    if (links.isEmpty()) return

    links.forEachIndexed { idx, link ->
        val isHighlighted = selectedLinkId == null || selectedLinkId == link.linkId
        val isFocused = selectedLinkId == link.linkId
        val alphaScale = if (isHighlighted) 1f else 0.24f

        val a = link.anchorAgentA
        val b = link.anchorAgentB
        val lift = 1.18f + (idx % 2) * 0.26f
        val pA = project(a.position.x, a.position.y + lift, a.position.z)
        val pB = project(b.position.x, b.position.y + lift, b.position.z)
        val baseA = project(a.position.x, a.position.y + 0.14f, a.position.z)
        val baseB = project(b.position.x, b.position.y + 0.14f, b.position.z)

        val primaryCol = when (link.state) {
            EntanglementState.BELL_LOCKED -> palette.auroraAccent
            EntanglementState.SUPERPOSED -> palette.primary
            EntanglementState.COHERENT_DRIFT -> palette.tertiary
            EntanglementState.COLLAPSED -> palette.error
        }
        val twinCol = when (link.state) {
            EntanglementState.BELL_LOCKED -> palette.primary
            EntanglementState.SUPERPOSED -> palette.secondary
            EntanglementState.COHERENT_DRIFT -> palette.secondary
            EntanglementState.COLLAPSED -> palette.textMuted
        }

        // Aperture vertical tether beams down to entangled anchor agents
        drawLine(
            color = primaryCol.copy(alpha = 0.36f * alphaScale),
            start = baseA,
            end = pA,
            strokeWidth = 1.4f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f), -pulse * 24f)
        )
        drawLine(
            color = twinCol.copy(alpha = 0.36f * alphaScale),
            start = baseB,
            end = pB,
            strokeWidth = 1.4f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f), pulse * 24f)
        )

        // Elevated Einstein-Rosen bridge arc control point
        val arcLift = (scale * (1.8f + link.spatialDistance * 0.14f)).coerceIn(60f, 195f)
        val mid = Offset((pA.x + pB.x) * 0.5f, minOf(pA.y, pB.y) - arcLift)
        val corePath = Path().apply {
            moveTo(pA.x, pA.y)
            quadraticTo(mid.x, mid.y, pB.x, pB.y)
        }

        // Volumetric outer tunnel glow
        if (enableHoloGlow || isFocused) {
            drawPath(
                path = corePath,
                color = primaryCol.copy(alpha = (if (isFocused) 0.28f else 0.16f) * alphaScale),
                style = Stroke(width = if (isFocused) 18f else 12f, cap = StrokeCap.Round)
            )
            drawPath(
                path = corePath,
                color = twinCol.copy(alpha = (if (isFocused) 0.22f else 0.12f) * alphaScale),
                style = Stroke(width = if (isFocused) 10f else 6.5f, cap = StrokeCap.Round)
            )
        }

        // Counter-twisted double-helix phase wave threads along the wormhole bridge
        val segments = 22
        val strand1 = Path()
        val strand2 = Path()
        val perpLen = hypot(pB.x - pA.x, pB.y - pA.y).coerceAtLeast(1f)
        val nx = -(pB.y - pA.y) / perpLen
        val ny = (pB.x - pA.x) / perpLen
        val waveAmp = (scale * 0.18f * (0.5f + link.bellFidelity * 0.6f)).coerceIn(4f, 16f)

        for (s in 0..segments) {
            val t = s / segments.toFloat()
            val inv = 1f - t
            val bx = inv * inv * pA.x + 2f * inv * t * mid.x + t * t * pB.x
            val by = inv * inv * pA.y + 2f * inv * t * mid.y + t * t * pB.y
            val envelope = sin(t * PI.toFloat()) // pinches neatly into both wormhole throats
            val phase = t * 4f * PI.toFloat() + slowPhase * 6f * PI.toFloat() * (if (idx % 2 == 0) 1f else -1f) + link.phaseRad
            val off = sin(phase) * waveAmp * envelope

            val p1 = Offset(bx + nx * off, by + ny * off)
            val p2 = Offset(bx - nx * off, by - ny * off)
            if (s == 0) {
                strand1.moveTo(p1.x, p1.y)
                strand2.moveTo(p2.x, p2.y)
            } else {
                strand1.lineTo(p1.x, p1.y)
                strand2.lineTo(p2.x, p2.y)
            }
        }
        drawPath(
            path = strand1,
            color = primaryCol.copy(alpha = (if (link.state == EntanglementState.COLLAPSED) 0.35f else 0.78f) * alphaScale),
            style = Stroke(width = if (isFocused) 2.2f else 1.5f, cap = StrokeCap.Round)
        )
        drawPath(
            path = strand2,
            color = twinCol.copy(alpha = (if (link.state == EntanglementState.COLLAPSED) 0.25f else 0.62f) * alphaScale),
            style = Stroke(
                width = if (isFocused) 1.9f else 1.2f,
                cap = StrokeCap.Round,
                pathEffect = if (link.state == EntanglementState.COLLAPSED) {
                    PathEffect.dashPathEffect(floatArrayOf(5f, 7f), 0f)
                } else null
            )
        )

        // Non-local throat rings along tunnel midpoint
        if (link.state != EntanglementState.COLLAPSED) {
            val midPt = Offset(
                0.25f * pA.x + 0.5f * mid.x + 0.25f * pB.x,
                0.25f * pA.y + 0.5f * mid.y + 0.25f * pB.y
            )
            // Synchronized twin Bell-pair photons flashing simultaneously on opposite sides
            val syncT = (pulse * 1.4f + idx * 0.27f) % 1f
            val invA = 1f - syncT * 0.5f
            val tA = syncT * 0.5f
            val photonA = Offset(
                invA * invA * pA.x + 2f * invA * tA * mid.x + tA * tA * pB.x,
                invA * invA * pA.y + 2f * invA * tA * mid.y + tA * tA * pB.y
            )
            val tB = 1f - tA
            val invB = 1f - tB
            val photonB = Offset(
                invB * invB * pA.x + 2f * invB * tB * mid.x + tB * tB * pB.x,
                invB * invB * pA.y + 2f * invB * tB * mid.y + tB * tB * pB.y
            )
            listOf(photonA to primaryCol, photonB to twinCol).forEach { (pt, col) ->
                drawCircle(color = col.copy(alpha = 0.58f * alphaScale), radius = 6.5f, center = pt)
                drawCircle(color = Color.White.copy(alpha = 0.95f * alphaScale), radius = 2.6f, center = pt)
            }

            // Compact non-local CHSH badge at apex
            val tagText = "ER ${link.state.shortCode} · S=${"%.2f".format(link.chshS)}"
            val tw = badgePaint.measureText(tagText)
            val bw = tw + 14f
            val bh = badgePaint.textSize + 8f
            val bx = midPt.x - bw * 0.5f
            val by = midPt.y - bh * 0.5f - 10f
            drawRoundRect(
                color = palette.surfaceOverlay.copy(alpha = 0.88f * alphaScale),
                topLeft = Offset(bx, by),
                size = Size(bw, bh),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(99f, 99f)
            )
            drawRoundRect(
                color = primaryCol.copy(alpha = 0.82f * alphaScale),
                topLeft = Offset(bx, by),
                size = Size(bw, bh),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(99f, 99f),
                style = Stroke(width = 1.1f)
            )
            badgePaint.color = primaryCol.copy(alpha = alphaScale).toArgb()
            drawContext.canvas.nativeCanvas.drawText(
                tagText,
                midPt.x,
                by + bh * 0.5f + badgePaint.textSize * 0.34f,
                badgePaint
            )
        }

        // Draw swirling wormhole throat portals at both endpoints
        val portalR = (scale * link.throatRadiusWorld * 0.58f).coerceIn(14f, 34f)
        listOf(pA to primaryCol, pB to twinCol).forEachIndexed { endIdx, (center, col) ->
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.65f * alphaScale),
                        col.copy(alpha = 0.55f * alphaScale),
                        col.copy(alpha = 0.14f * alphaScale),
                        Color.Transparent
                    ),
                    center = center,
                    radius = portalR * (1.28f + 0.12f * sin(pulse * 2f * PI.toFloat() + endIdx))
                ),
                radius = portalR * 1.35f,
                center = center
            )
            // Outer rotating event horizon ring
            val rx = portalR * 0.92f
            val ry = portalR * 0.52f
            drawOval(
                color = col.copy(alpha = 0.88f * alphaScale),
                topLeft = Offset(center.x - rx, center.y - ry),
                size = Size(rx * 2f, ry * 2f),
                style = Stroke(
                    width = if (isFocused) 2.4f else 1.7f,
                    pathEffect = PathEffect.dashPathEffect(
                        floatArrayOf(7f, 5f),
                        slowPhase * 92f * if (endIdx == 0) 1f else -1f
                    )
                )
            )
            // Dark singularity aperture core
            drawOval(
                color = palette.voidDeep.copy(alpha = 0.90f * alphaScale),
                topLeft = Offset(center.x - rx * 0.55f, center.y - ry * 0.55f),
                size = Size(rx * 1.1f, ry * 1.1f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.92f * alphaScale),
                radius = if (isFocused) 3.2f else 2.2f,
                center = center
            )
        }
    }
}

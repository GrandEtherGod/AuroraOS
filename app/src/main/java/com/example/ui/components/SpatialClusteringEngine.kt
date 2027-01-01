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
import com.example.model.AgentLifecycleState
import com.example.model.AgentManifest
import com.example.model.AgentRole
import com.example.model.ProtocolBinding
import com.example.model.SpatialMessage
import com.example.model.WorldState
import com.example.ui.theme.AgentOsPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

data class SubnetworkCluster(
    val clusterId: String,
    val label: String,
    val memberIds: List<String>,
    val centroidX: Float,
    val centroidY: Float,
    val centroidZ: Float,
    val radiusWorld: Float,
    val cohesionPercent: Int,
    val dominantRole: AgentRole,
    val aggregateEnergy: Float,
    val activeLinkCount: Int
)

data class InterClusterBridge(
    val fromClusterId: String,
    val toClusterId: String,
    val weight: Int,
    val isMacroLink: Boolean
)

data class HierarchicalTopology(
    val subnetworks: List<SubnetworkCluster>,
    val bridges: List<InterClusterBridge>,
    val macroCentroidX: Float,
    val macroCentroidY: Float,
    val macroCentroidZ: Float
)

/**
 * Automated hierarchical agglomerative clustering over live multi-agent nodes.
 * Combines 3D spatial proximity, shared enabled protocol bindings, active IPC
 * message exchanges, and role synergy to group agents into subnetworks and a
 * Level-2 macro-domain backbone.
 */
fun computeHierarchicalClusters(
    world: WorldState,
    bindings: List<ProtocolBinding>,
    mergeThreshold: Float = 0.34f
): HierarchicalTopology {
    val agents = world.agents
    if (agents.isEmpty()) {
        return HierarchicalTopology(emptyList(), emptyList(), 4.5f, 0.5f, 4.5f)
    }

    val agentIndex = agents.withIndex().associate { it.value.agentId to it.index }
    val n = agents.size

    // Build symmetric pairwise affinity matrix (0..1+)
    val affinity = Array(n) { FloatArray(n) }
    val linkCount = Array(n) { IntArray(n) }

    for (i in 0 until n) {
        for (j in i + 1 until n) {
            val a = agents[i]
            val b = agents[j]
            val dist = hypot(a.position.x - b.position.x, a.position.z - b.position.z)
            val spatial = 1f / (1f + dist * 0.42f)
            val roleBonus = when {
                a.role == b.role -> 0.16f
                (a.role == AgentRole.ARCHITECT && b.role == AgentRole.ECOLOGIST) ||
                    (a.role == AgentRole.ECOLOGIST && b.role == AgentRole.ARCHITECT) -> 0.12f
                (a.role == AgentRole.BROKER && b.role == AgentRole.SENTINEL) ||
                    (a.role == AgentRole.SENTINEL && b.role == AgentRole.BROKER) -> 0.12f
                else -> 0.04f
            }
            val score = (spatial * 0.72f + roleBonus).coerceIn(0f, 1.5f)
            affinity[i][j] = score
            affinity[j][i] = score
        }
    }

    bindings.forEach { b ->
        if (!b.enabled) return@forEach
        val i = agentIndex[b.sourceNodeId]
        val j = agentIndex[b.targetNodeId]
        if (i != null && j != null && i != j) {
            affinity[i][j] += 0.36f
            affinity[j][i] += 0.36f
            linkCount[i][j]++
            linkCount[j][i]++
        }
    }

    world.recentMessages.forEach { msg: SpatialMessage ->
        if (msg.ttlTicks <= 0) return@forEach
        val i = agentIndex[msg.senderId]
        val j = msg.recipientId?.let { agentIndex[it] }
        if (i != null && j != null && i != j) {
            affinity[i][j] += 0.22f
            affinity[j][i] += 0.22f
            linkCount[i][j]++
            linkCount[j][i]++
        }
    }

    // Initialize singleton clusters and iteratively merge highest-affinity pair (average linkage)
    val groups = agents.indices.map { mutableListOf(it) }.toMutableList()
    while (groups.size > 1) {
        var bestI = -1
        var bestJ = -1
        var bestScore = mergeThreshold
        for (gi in 0 until groups.size) {
            for (gj in gi + 1 until groups.size) {
                var sum = 0f
                var pairs = 0
                for (a in groups[gi]) {
                    for (b in groups[gj]) {
                        sum += affinity[a][b]
                        pairs++
                    }
                }
                val avg = if (pairs > 0) sum / pairs else 0f
                if (avg > bestScore) {
                    bestScore = avg
                    bestI = gi
                    bestJ = gj
                }
            }
        }
        if (bestI < 0 || bestJ < 0) break
        // Keep clusters balanced so a 4-6 agent world reliably forms 2-3 readable subnetworks
        if (groups[bestI].size + groups[bestJ].size > ((n + 1) / 2).coerceAtLeast(2) && groups.size <= 3) {
            break
        }
        groups[bestI].addAll(groups[bestJ])
        groups.removeAt(bestJ)
    }

    val tierNames = listOf("ALPHA", "BETA", "GAMMA", "DELTA", "EPSILON", "ZETA")
    val subnetworks = groups.mapIndexed { idx, memberIndices ->
        val members: List<AgentManifest> = memberIndices.map { agents[it] }
        val cx = members.map { it.position.x }.average().toFloat()
        val cy = members.map { it.position.y }.average().toFloat()
        val cz = members.map { it.position.z }.average().toFloat()

        val maxMemberDist = members.maxOfOrNull {
            hypot(it.position.x - cx, it.position.z - cz)
        } ?: 0f
        val radiusWorld = (maxMemberDist + 0.95f).coerceIn(1.15f, 3.8f)

        var internalAffinity = 0f
        var internalPairs = 0
        var internalLinks = 0
        for (aIdx in memberIndices.indices) {
            for (bIdx in aIdx + 1 until memberIndices.size) {
                val ai = memberIndices[aIdx]
                val bi = memberIndices[bIdx]
                internalAffinity += affinity[ai][bi]
                internalLinks += linkCount[ai][bi]
                internalPairs++
            }
        }
        val cohesion = if (internalPairs == 0) {
            if (members.first().lifecycle == AgentLifecycleState.RUNNING) 86 else 42
        } else {
            ((internalAffinity / internalPairs) * 82f).coerceIn(28f, 99f).roundToInt()
        }

        val domRole = members.groupingBy { it.role }.eachCount().maxByOrNull { it.value }?.key
            ?: AgentRole.ARCHITECT
        val avgEnergy = members.map { it.energy }.average().toFloat()
        val suffix = when (domRole) {
            AgentRole.ARCHITECT -> "FORGE"
            AgentRole.ECOLOGIST -> "CANOPY"
            AgentRole.BROKER -> "RELAY"
            AgentRole.SENTINEL -> "AEGIS"
        }

        SubnetworkCluster(
            clusterId = "net-$idx",
            label = "SN-${tierNames[idx % tierNames.size]} · $suffix",
            memberIds = members.map { it.agentId },
            centroidX = cx,
            centroidY = cy,
            centroidZ = cz,
            radiusWorld = radiusWorld,
            cohesionPercent = cohesion,
            dominantRole = domRole,
            aggregateEnergy = avgEnergy,
            activeLinkCount = internalLinks
        )
    }

    // Build Level-2 inter-cluster trunk bridges
    val bridges = mutableListOf<InterClusterBridge>()
    for (ci in 0 until groups.size) {
        for (cj in ci + 1 until groups.size) {
            var crossLinks = 0
            for (a in groups[ci]) {
                for (b in groups[cj]) {
                    crossLinks += linkCount[a][b]
                }
            }
            val dist = hypot(
                subnetworks[ci].centroidX - subnetworks[cj].centroidX,
                subnetworks[ci].centroidZ - subnetworks[cj].centroidZ
            )
            if (crossLinks > 0 || dist <= 6.2f) {
                bridges += InterClusterBridge(
                    fromClusterId = subnetworks[ci].clusterId,
                    toClusterId = subnetworks[cj].clusterId,
                    weight = crossLinks.coerceAtLeast(1),
                    isMacroLink = crossLinks >= 2 || dist <= 4.6f
                )
            }
        }
    }

    val macroX = subnetworks.map { it.centroidX }.average().toFloat()
    val macroY = subnetworks.map { it.centroidY }.average().toFloat()
    val macroZ = subnetworks.map { it.centroidZ }.average().toFloat()

    return HierarchicalTopology(
        subnetworks = subnetworks,
        bridges = bridges,
        macroCentroidX = macroX,
        macroCentroidY = macroY,
        macroCentroidZ = macroZ
    )
}

/**
 * Draws luminous hierarchical subnetwork containment hulls, inter-cluster trunk
 * bridges, macro-domain centroid beacon, and member tether links inside the 3D viewport.
 */
fun DrawScope.drawHierarchicalClusters(
    topology: HierarchicalTopology,
    agentsById: Map<String, AgentManifest>,
    project: (Float, Float, Float) -> Offset,
    scale: Float,
    pulse: Float,
    slowPhase: Float,
    enableHoloGlow: Boolean,
    palette: AgentOsPalette,
    badgePaint: Paint
) {
    if (topology.subnetworks.isEmpty()) return
    val byId = topology.subnetworks.associateBy { it.clusterId }

    // 1. Inter-cluster Level-2 backbone bridges
    topology.bridges.forEachIndexed { idx, bridge ->
        val a = byId[bridge.fromClusterId] ?: return@forEachIndexed
        val b = byId[bridge.toClusterId] ?: return@forEachIndexed
        val pA = project(a.centroidX, a.centroidY + 0.14f, a.centroidZ)
        val pB = project(b.centroidX, b.centroidY + 0.14f, b.centroidZ)
        val mid = Offset((pA.x + pB.x) * 0.5f, minOf(pA.y, pB.y) - scale * 1.15f)
        val bridgePath = Path().apply {
            moveTo(pA.x, pA.y)
            quadraticTo(mid.x, mid.y, pB.x, pB.y)
        }
        val bridgeColor = if (bridge.isMacroLink) palette.auroraAccent else palette.primary

        if (enableHoloGlow) {
            drawPath(
                path = bridgePath,
                color = bridgeColor.copy(alpha = 0.22f),
                style = Stroke(width = 8.5f, cap = StrokeCap.Round)
            )
        }
        drawPath(
            path = bridgePath,
            color = bridgeColor.copy(alpha = if (bridge.isMacroLink) 0.72f else 0.42f),
            style = Stroke(
                width = if (bridge.isMacroLink) 2.2f else 1.4f,
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), -slowPhase * 84f + idx * 12f)
            )
        )
        // Traveling macro synchronization packet
        val t = (pulse + idx * 0.31f) % 1f
        val inv = 1f - t
        val pkt = Offset(
            inv * inv * pA.x + 2f * inv * t * mid.x + t * t * pB.x,
            inv * inv * pA.y + 2f * inv * t * mid.y + t * t * pB.y
        )
        drawCircle(color = bridgeColor.copy(alpha = 0.55f), radius = 6.5f, center = pkt)
        drawCircle(color = Color.White, radius = 2.6f, center = pkt)
    }

    // 2. Macro-domain apex spine beacon connecting centroids when multiple subnetworks exist
    if (topology.subnetworks.size >= 2) {
        val apex = project(topology.macroCentroidX, topology.macroCentroidY + 1.85f, topology.macroCentroidZ)
        topology.subnetworks.forEach { cluster ->
            val cp = project(cluster.centroidX, cluster.centroidY + 0.14f, cluster.centroidZ)
            drawLine(
                color = palette.tertiary.copy(alpha = 0.22f),
                start = apex,
                end = cp,
                strokeWidth = 1.1f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 7f), slowPhase * 40f)
            )
        }
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(palette.tertiary.copy(alpha = 0.45f), Color.Transparent),
                center = apex,
                radius = scale * 0.42f
            ),
            radius = scale * 0.42f,
            center = apex
        )
        drawCircle(color = palette.tertiary.copy(alpha = 0.9f), radius = 4.5f, center = apex)
        drawCircle(color = Color.White, radius = 2.0f, center = apex)
    }

    // 3. Level-1 Subnetwork containment hulls, member tethers & floating labels
    topology.subnetworks.forEachIndexed { idx, cluster ->
        val accent = when (idx % 3) {
            0 -> palette.primary
            1 -> palette.auroraAccent
            else -> palette.secondary
        }
        val center = project(cluster.centroidX, cluster.centroidY + 0.04f, cluster.centroidZ)
        val rx = (scale * cluster.radiusWorld * 1.15f).coerceAtLeast(38f)
        val ry = (rx * 0.46f).coerceAtLeast(18f)

        // Soft holographic containment pool gradient
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    accent.copy(alpha = 0.16f + (if (enableHoloGlow) 0.06f else 0f)),
                    accent.copy(alpha = 0.04f),
                    Color.Transparent
                ),
                center = center,
                radius = rx
            ),
            topLeft = Offset(center.x - rx, center.y - ry),
            size = Size(rx * 2f, ry * 2f)
        )

        // Outer dashed rotating containment perimeter
        if (enableHoloGlow) {
            drawOval(
                color = accent.copy(alpha = 0.24f),
                topLeft = Offset(center.x - rx, center.y - ry),
                size = Size(rx * 2f, ry * 2f),
                style = Stroke(width = 5.0f)
            )
        }
        drawOval(
            color = accent.copy(alpha = 0.68f),
            topLeft = Offset(center.x - rx, center.y - ry),
            size = Size(rx * 2f, ry * 2f),
            style = Stroke(
                width = 1.6f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), slowPhase * 70f * if (idx % 2 == 0) 1f else -1f)
            )
        )

        // Member anchor tethers back to subnetwork centroid
        cluster.memberIds.forEach { memberId ->
            val agt = agentsById[memberId] ?: return@forEach
            val mp = project(agt.position.x, agt.position.y + 0.08f, agt.position.z)
            drawLine(
                color = accent.copy(alpha = 0.50f),
                start = center,
                end = mp,
                strokeWidth = 1.3f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 5f), -pulse * 22f)
            )
        }

        // Centroid micro-node
        val spin = (slowPhase * 2f * PI.toFloat()) + idx
        val diamondR = 7f
        val dx = cos(spin) * diamondR * 0.7f
        val dy = sin(spin) * diamondR * 0.2f
        val dPath = Path().apply {
            moveTo(center.x, center.y - diamondR)
            lineTo(center.x + diamondR + dx * 0.2f, center.y + dy)
            lineTo(center.x, center.y + diamondR)
            lineTo(center.x - diamondR - dx * 0.2f, center.y - dy)
            close()
        }
        drawPath(dPath, color = accent.copy(alpha = 0.40f))
        drawPath(dPath, color = accent, style = Stroke(width = 1.4f))

        // Compact frosted subnetwork badge along the lower hull rim
        val badgeText = "${cluster.label} · ${cluster.memberIds.size}N · ${cluster.cohesionPercent}%"
        val tw = badgePaint.measureText(badgeText)
        val bw = tw + 16f
        val bh = badgePaint.textSize + 9f
        val bx = center.x - bw * 0.5f
        val by = center.y + ry - bh * 0.5f + 4f
        drawRoundRect(
            color = palette.surfaceOverlay.copy(alpha = 0.86f),
            topLeft = Offset(bx, by),
            size = Size(bw, bh),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(99f, 99f)
        )
        drawRoundRect(
            color = accent.copy(alpha = 0.72f),
            topLeft = Offset(bx, by),
            size = Size(bw, bh),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(99f, 99f),
            style = Stroke(width = 1.1f)
        )
        badgePaint.color = accent.toArgb()
        drawContext.canvas.nativeCanvas.drawText(
            badgeText,
            center.x,
            by + bh * 0.5f + badgePaint.textSize * 0.34f,
            badgePaint
        )
    }
}

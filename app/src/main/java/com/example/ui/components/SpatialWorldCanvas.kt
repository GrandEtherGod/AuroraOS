package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.model.AgentLifecycleState
import com.example.model.AgentManifest
import com.example.model.CognitionTraceStatus
import com.example.model.GeminiCognitionTrace
import com.example.model.MeridianNode
import com.example.model.MeridianNodeId
import com.example.model.MutationType
import com.example.model.SelectionTargetType
import com.example.model.StructureType
import com.example.model.TileBiome
import com.example.model.VocabularyFirewall
import com.example.model.WorldState
import com.example.model.WorldStructure
import com.example.model.WorldTile
import com.example.ui.theme.AgentOsPalette
import com.example.ui.theme.AgentOsTheme
import com.example.ui.theme.BioEmerald
import com.example.ui.theme.BiomeBasaltSide
import com.example.ui.theme.BiomeBasaltTop
import com.example.ui.theme.BiomeCrystalSide
import com.example.ui.theme.BiomeCrystalTop
import com.example.ui.theme.BiomeMeadowSide
import com.example.ui.theme.BiomeMeadowTop
import com.example.ui.theme.BiomeScorchedSide
import com.example.ui.theme.BiomeScorchedTop
import com.example.ui.theme.BiomeWetlandSide
import com.example.ui.theme.BiomeWetlandTop
import com.example.ui.theme.CyanSignal
import com.example.ui.theme.GridLine
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.ThermalCoral
import com.example.ui.theme.VioletCouncil
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

enum class CameraOrbitPreset(
    val label: String,
    val targetYaw: Float,
    val targetPitch: Float,
    val targetZoom: Float
) {
    ISO("ISO", 0.76f, 0.50f, 1.0f),
    TOP("TOP", 0.0f, 0.74f, 0.92f),
    LOW("LOW", 1.18f, 0.31f, 1.15f),
    WIDE("WIDE", -0.68f, 0.46f, 0.78f)
}

private data class PickablePoint(
    val type: SelectionTargetType,
    val id: String,
    val screen: Offset
)

private fun quadPoint(p0: Offset, p1: Offset, p2: Offset, t: Float): Offset {
    val inv = 1f - t
    return Offset(
        x = inv * inv * p0.x + 2f * inv * t * p1.x + t * t * p2.x,
        y = inv * inv * p0.y + 2f * inv * t * p1.y + t * t * p2.y
    )
}

@Composable
fun SpatialWorldCanvas(
    world: WorldState,
    selectedType: SelectionTargetType,
    selectedId: String?,
    thinkingAgentCodename: String?,
    killSwitchActive: Boolean,
    isReplaying: Boolean,
    onSelect: (SelectionTargetType, String?) -> Unit,
    autoOrbit: Boolean = true,
    showLabels: Boolean = true,
    cameraPreset: CameraOrbitPreset = CameraOrbitPreset.ISO,
    cameraResetNonce: Int = 0,
    cognitionTraces: List<GeminiCognitionTrace> = emptyList(),
    cleanBuyerFace: Boolean = false,
    modifier: Modifier = Modifier
) {
    var yawRad by remember { mutableFloatStateOf(cameraPreset.targetYaw) }
    var pitchFactor by remember { mutableFloatStateOf(cameraPreset.targetPitch) }
    var zoom by remember { mutableFloatStateOf(cameraPreset.targetZoom) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }
    var isUserDragging by remember { mutableStateOf(false) }

    // Smooth camera glide when preset or reset button is tapped
    LaunchedEffect(cameraPreset, cameraResetNonce) {
        isUserDragging = false
        val steps = 16
        val startYaw = yawRad
        val startPitch = pitchFactor
        val startZoom = zoom
        val startPanX = panX
        val startPanY = panY
        for (i in 1..steps) {
            val f = i.toFloat() / steps
            val eased = 1f - (1f - f) * (1f - f)
            yawRad = startYaw + (cameraPreset.targetYaw - startYaw) * eased
            pitchFactor = startPitch + (cameraPreset.targetPitch - startPitch) * eased
            zoom = startZoom + (cameraPreset.targetZoom - startZoom) * eased
            panX = startPanX * (1f - eased)
            panY = startPanY * (1f - eased)
            delay(16L)
        }
    }

    // Gentle living camera orbit when autoOrbit is ON and user is not dragging
    LaunchedEffect(autoOrbit, isUserDragging, killSwitchActive, cameraPreset) {
        if (!autoOrbit || isUserDragging || killSwitchActive) return@LaunchedEffect
        while (isActive) {
            delay(32L)
            yawRad += 0.0024f
        }
    }

    val fastTransition = rememberInfiniteTransition(label = "world_autonomy_anim")
    val pulse by fastTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse"
    )
    val slowPhase by fastTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "slow_phase"
    )

    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            color = android.graphics.Color.parseColor("#E2F1F8")
            textSize = 21f
        }
    }
    val subLabelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            color = android.graphics.Color.parseColor("#94A3B8")
            textSize = 18f
        }
    }
    val bubblePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            color = android.graphics.Color.parseColor("#F1F5F9")
            textSize = 20f
        }
    }

    val pickableBuffer = remember { mutableListOf<PickablePoint>() }

    // Map latest live cognition trace per agent for orbiting cognitive nodes & thought bubbles
    val latestTraceByAgent = remember(cognitionTraces) {
        val map = mutableMapOf<String, GeminiCognitionTrace>()
        for (trace in cognitionTraces) {
            if (trace.agentId !in map) {
                map[trace.agentId] = trace
            }
        }
        map
    }

    val p = AgentOsTheme.palette
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .semantics {
                contentDescription = "Interactive 3D AgentOS autonomous world visualizer showing ${world.agents.size} embodied agents, ${world.structures.size} structures, raycast pathfinding lines, live construction deformation, cognitive thought bubbles, and 5 Meridian energy nodes."
            }
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, gestureZoom, _ ->
                    isUserDragging = true
                    zoom = (zoom * gestureZoom).coerceIn(0.62f, 2.2f)
                    yawRad += pan.x * 0.0058f
                    pitchFactor = (pitchFactor + pan.y * 0.0012f).coerceIn(0.28f, 0.76f)
                    panX = (panX + pan.x * 0.14f).coerceIn(-140f, 140f)
                    panY = (panY + pan.y * 0.14f).coerceIn(-140f, 140f)
                }
            }
            .pointerInput(world.tick, world.agents.size, world.structures.size) {
                detectTapGestures { tap ->
                    isUserDragging = false
                    val hit = pickableBuffer
                        .map { it to hypot(it.screen.x - tap.x, it.screen.y - tap.y) }
                        .filter { it.second <= 52f }
                        .minByOrNull { it.second }
                        ?.first
                    if (hit != null) {
                        onSelect(hit.type, hit.id)
                    } else {
                        onSelect(SelectionTargetType.NONE, null)
                    }
                }
            }
    ) {
        val w = size.width
        val h = size.height
        val centerX = w * 0.5f + panX
        val centerY = h * 0.45f + panY
        val baseTileSpan = (minOf(w, h) / (world.gridSize * 1.15f)) * zoom
        val elevScale = baseTileSpan * 1.52f
        val halfGrid = (world.gridSize - 1) * 0.5f

        val cosY = cos(yawRad)
        val sinY = sin(yawRad)

        fun project(wx: Float, wy: Float, wz: Float): Offset {
            val rx = (wx - halfGrid) * cosY - (wz - halfGrid) * sinY
            val rz = (wx - halfGrid) * sinY + (wz - halfGrid) * cosY
            val sx = centerX + rx * baseTileSpan * 1.16f
            val sy = centerY + rz * baseTileSpan * pitchFactor * 1.46f - wy * elevScale
            return Offset(sx, sy)
        }

        fun depthOf(wx: Float, wz: Float): Float =
            (wx - halfGrid) * sinY + (wz - halfGrid) * cosY

        labelPaint.color = p.textPrimary.toArgb()
        subLabelPaint.color = p.textMuted.toArgb()
        bubblePaint.color = p.textPrimary.toArgb()

        // 1. Mode-Reactive Luminous Aurora Atmospheric Void + Volumetric Underglow + Starfield
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(p.worldHorizonTop, p.worldHorizonBottom, p.voidBg)
            )
        )
        val glowTint = when {
            killSwitchActive -> p.error.copy(alpha = 0.25f)
            isReplaying -> p.tertiary.copy(alpha = 0.20f)
            thinkingAgentCodename != null -> p.auroraAccent.copy(alpha = 0.28f)
            else -> p.primary.copy(alpha = 0.19f)
        }
        val glowCenter = Offset(centerX, centerY + baseTileSpan * 1.25f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glowTint, p.auroraGlowSecondary.copy(alpha = 0.14f), Color.Transparent),
                center = glowCenter,
                radius = minOf(w, h) * 0.78f
            ),
            center = glowCenter,
            radius = minOf(w, h) * 0.78f
        )

        for (i in 0 until 48) {
            val drift = sin(slowPhase * 2f * PI.toFloat() + i * 0.7f) * 8f
            val sx = (((i * 197 + 43) % 100) / 100f * w + drift + w) % w
            val sy = ((i * 311 + 19) % 100) / 100f * h * 0.85f
            val twinkle = 0.10f + ((sin(pulse * 2f * PI.toFloat() + i) + 1f) * 0.08f)
            val dotColor = when {
                i % 7 == 0 -> p.auroraAccent
                i % 5 == 0 -> p.secondary
                i % 11 == 0 -> p.tertiary
                else -> p.primary
            }
            drawCircle(
                color = dotColor.copy(alpha = twinkle),
                radius = (0.9f + (i % 3) * 0.55f),
                center = Offset(sx, sy)
            )
        }

        // Dual counter-rotating orbital telemetry rings
        val outerRingW = baseTileSpan * 13.4f
        val outerRingH = baseTileSpan * 6.7f * pitchFactor * 1.85f
        drawOval(
            color = CyanSignal.copy(alpha = 0.18f),
            topLeft = Offset(centerX - outerRingW * 0.5f, centerY - outerRingH * 0.5f + baseTileSpan * 0.55f),
            size = Size(outerRingW, outerRingH),
            style = Stroke(width = 1.2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 14f), slowPhase * 120f))
        )
        val innerRingW = baseTileSpan * 11.4f
        val innerRingH = baseTileSpan * 5.7f * pitchFactor * 1.85f
        drawOval(
            color = BioEmerald.copy(alpha = 0.14f),
            topLeft = Offset(centerX - innerRingW * 0.5f, centerY - innerRingH * 0.5f + baseTileSpan * 0.55f),
            size = Size(innerRingW, innerRingH),
            style = Stroke(width = 1.0f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 10f), -pulse * 60f))
        )

        // Sub-surface floating island stratum wire-grid frame
        val c00 = project(-0.6f, -0.58f, -0.6f)
        val c10 = project(world.gridSize - 0.4f, -0.58f, -0.6f)
        val c11 = project(world.gridSize - 0.4f, -0.58f, world.gridSize - 0.4f)
        val c01 = project(-0.6f, -0.58f, world.gridSize - 0.4f)
        val baseFrame = Path().apply {
            moveTo(c00.x, c00.y); lineTo(c10.x, c10.y); lineTo(c11.x, c11.y); lineTo(c01.x, c01.y); close()
        }
        drawPath(path = baseFrame, color = CyanSignal.copy(alpha = 0.16f), style = Stroke(width = 1.2f))

        pickableBuffer.clear()

        val structuresByCell = world.structures.associateBy { it.gx to it.gz }
        val activeConstructionMuts = world.recentMutations
            .filter {
                (it.mutationType == MutationType.CONSTRUCT || it.mutationType == MutationType.UPGRADE || it.mutationType == MutationType.REPAIR) &&
                    world.tick - it.tick <= 14L
            }
        val activeBuildCells = activeConstructionMuts.associateBy { it.targetGx to it.targetGz }

        val sortedTiles = world.tiles.sortedBy { depthOf(it.gx.toFloat(), it.gz.toFloat()) }

        // 2. Render 3D Terraced Biome Grid with Real-Time Mesh Deformation Around Construction Sites
        sortedTiles.forEach { tile ->
            val cellStructure = structuresByCell[tile.gx to tile.gz]
            val activeMut = activeBuildCells[tile.gx to tile.gz]
            val isFreshStructure = cellStructure != null && (world.tick - cellStructure.createdTick) <= 14L

            // Compute live ripple / heave displacement from nearby construction events
            var meshDeformAmp = 0f
            for (mut in activeConstructionMuts) {
                val d = hypot((tile.gx - mut.targetGx).toFloat(), (tile.gz - mut.targetGz).toFloat())
                if (d <= 2.4f) {
                    val ageNorm = ((world.tick - mut.tick).coerceAtLeast(0L) / 14f)
                    val falloff = (1f - d / 2.6f).coerceIn(0f, 1f)
                    val wave = sin((pulse * 4f * PI.toFloat()) - d * 2.2f)
                    meshDeformAmp += wave * falloff * (1f - ageNorm * 0.65f) * 0.16f
                }
            }
            if (isFreshStructure) {
                val ageF = ((world.tick - cellStructure.createdTick).coerceAtLeast(0L) / 14f)
                meshDeformAmp += (1f - ageF) * 0.18f * (0.65f + 0.35f * sin(pulse * 2f * PI.toFloat()))
            }

            drawTerrainPrism(
                tile = tile,
                project = ::project,
                baseDepth = -0.45f,
                pulse = pulse,
                deformAmp = meshDeformAmp,
                isConstructing = activeMut != null || isFreshStructure,
                palette = p
            )

            if (cellStructure == null && tile.floraDensity > 0.30f) {
                drawFloraCluster(
                    tile = tile,
                    project = ::project,
                    scale = baseTileSpan,
                    pulse = pulse
                )
                if (tile.floraDensity > 0.52f && (tile.gx + tile.gz) % 2 == 0) {
                    val sporeT = (pulse + tile.gx * 0.17f + tile.gz * 0.29f) % 1f
                    val sp = project(
                        tile.gx + sin(sporeT * 2f * PI.toFloat() + tile.gz) * 0.18f,
                        tile.elevation + 0.15f + sporeT * 1.15f,
                        tile.gz + cos(sporeT * 2f * PI.toFloat() + tile.gx) * 0.18f
                    )
                    drawCircle(
                        color = BioEmerald.copy(alpha = (1f - sporeT) * 0.55f),
                        radius = (baseTileSpan * 0.055f).coerceAtLeast(1.8f),
                        center = sp
                    )
                }
            }

            if (cellStructure != null) {
                val screenPos = project(tile.gx.toFloat(), tile.elevation + meshDeformAmp, tile.gz.toFloat())
                pickableBuffer += PickablePoint(SelectionTargetType.STRUCTURE, cellStructure.structureId, screenPos)
                val isSelected = selectedType == SelectionTargetType.STRUCTURE && selectedId == cellStructure.structureId
                val buildProgress = when {
                    isFreshStructure -> ((world.tick - cellStructure.createdTick).coerceAtLeast(0L) / 14f).coerceIn(0.2f, 1f)
                    activeMut != null -> (0.55f + 0.45f * pulse).coerceIn(0.55f, 1f)
                    else -> 1f
                }
                drawStructure(
                    structure = cellStructure,
                    tileElevation = tile.elevation + meshDeformAmp * 0.7f,
                    project = ::project,
                    scale = baseTileSpan,
                    pulse = pulse,
                    selected = isSelected,
                    buildProgress = buildProgress,
                    palette = p
                )
            }
        }

        // 2b. Holographic Construction Laser Beams (builder agent -> active construction site)
        activeConstructionMuts.take(3).forEach { mut ->
            val builder = world.agents.firstOrNull { it.agentId == mut.actorAgentId }
            val siteTile = world.tiles.firstOrNull { it.gx == mut.targetGx && it.gz == mut.targetGz }
            if (builder != null && siteTile != null) {
                val beamStart = project(builder.position.x, builder.position.y + 0.52f, builder.position.z)
                val beamEnd = project(mut.targetGx.toFloat(), siteTile.elevation + 0.35f + pulse * 0.25f, mut.targetGz.toFloat())
                drawLine(
                    color = CyanSignal.copy(alpha = 0.28f),
                    start = beamStart,
                    end = beamEnd,
                    strokeWidth = 7f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.9f),
                    start = beamStart,
                    end = beamEnd,
                    strokeWidth = 1.8f,
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), -pulse * 40f)
                )
                // Expanding construction shockwave ring on the terrain
                drawOval(
                    color = CyanSignal.copy(alpha = (1f - pulse) * 0.75f),
                    topLeft = Offset(beamEnd.x - baseTileSpan * (0.3f + pulse * 0.9f), beamEnd.y - baseTileSpan * (0.15f + pulse * 0.45f)),
                    size = Size(baseTileSpan * (0.6f + pulse * 1.8f), baseTileSpan * (0.3f + pulse * 0.9f)),
                    style = Stroke(width = 2.0f)
                )
            }
        }

        // 3. Agent Raycast Sensory Fans + Segmented Obstacle-Aware Pathfinding Lines
        world.agents.forEach { agent ->
            if (agent.lifecycle == AgentLifecycleState.RUNNING) {
                val roleCol = roleColor(agent.role, p)
                drawAgentRaycastAndPath(
                    agent = agent,
                    gridSize = world.gridSize,
                    structuresByCell = structuresByCell,
                    project = ::project,
                    scale = baseTileSpan,
                    pulse = pulse,
                    accent = roleCol
                )
            }
        }

        // 4. Spatial IPC Message Arcs + Traveling Glowing Data Packets
        val activeMsgs = world.recentMessages.filter { it.ttlTicks > 0 }.take(6)
        activeMsgs.forEachIndexed { idx, msg ->
            val src = project(msg.origin.x, msg.origin.y + 0.48f, msg.origin.z)
            val phase = (pulse + idx * 0.19f) % 1f
            val waveR = baseTileSpan * (0.55f + phase * 2.15f)
            val arcColor = if (msg.sourceIsGemini) VioletCouncil else CyanSignal
            drawCircle(
                color = arcColor.copy(alpha = (1f - phase) * 0.42f),
                radius = waveR,
                center = src,
                style = Stroke(width = 1.6f)
            )

            val peer = msg.recipientId?.let { rid -> world.agents.firstOrNull { it.agentId == rid } }
                ?: world.agents.firstOrNull {
                    it.agentId != msg.senderId && it.lifecycle == AgentLifecycleState.RUNNING &&
                        hypot(it.position.x - msg.origin.x, it.position.z - msg.origin.z) <= msg.radius + 2.2f
                }
            if (peer != null) {
                val dst = project(peer.position.x, peer.position.y + 0.48f, peer.position.z)
                val mid = Offset((src.x + dst.x) * 0.5f, minOf(src.y, dst.y) - baseTileSpan * (1.1f + (idx % 2) * 0.25f))
                val arcPath = Path().apply {
                    moveTo(src.x, src.y)
                    quadraticTo(mid.x, mid.y, dst.x, dst.y)
                }
                drawPath(
                    path = arcPath,
                    color = arcColor.copy(alpha = if (msg.sourceIsGemini) 0.72f else 0.44f),
                    style = Stroke(
                        width = if (msg.sourceIsGemini) 2.6f else 1.5f,
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), -pulse * 26f)
                    )
                )
                val pktPos = quadPoint(src, mid, dst, phase)
                drawCircle(color = arcColor.copy(alpha = 0.42f), radius = (baseTileSpan * 0.14f).coerceAtLeast(4.5f), center = pktPos)
                drawCircle(color = Color.White, radius = (baseTileSpan * 0.06f).coerceAtLeast(2.2f), center = pktPos)
            }
        }

        // 5. Render 5 Canonical Meridian Common-Space Nodes, Holographic Pillars & Energy Particle Streams
        val commonsNode = world.meridian.nodes.firstOrNull { it.nodeId == MeridianNodeId.COMMONS }
        val commonsTile = commonsNode?.let { cn -> world.tiles.firstOrNull { it.gx == cn.nodeId.gx && it.gz == cn.nodeId.gz } }
        val commonsAnchor = commonsNode?.let {
            project(it.nodeId.gx.toFloat(), (commonsTile?.elevation ?: 0.5f) + 0.85f, it.nodeId.gz.toFloat())
        }

        world.meridian.nodes.forEachIndexed { idx, node ->
            val nTile = world.tiles.firstOrNull { it.gx == node.nodeId.gx && it.gz == node.nodeId.gz }
            val nElev = nTile?.elevation ?: 0.5f
            val basePt = project(node.nodeId.gx.toFloat(), nElev, node.nodeId.gz.toFloat())
            val anchor = project(node.nodeId.gx.toFloat(), nElev + (if (node.nodeId == MeridianNodeId.COMMONS) 1.05f else 0.78f), node.nodeId.gz.toFloat())
            val isCommons = node.nodeId == MeridianNodeId.COMMONS
            val nodeColor = when {
                node.condition >= 75 -> if (isCommons) BioEmerald else SolarAmber
                node.condition >= 55 -> SolarAmber
                else -> ThermalCoral
            }

            if (!isCommons && commonsAnchor != null) {
                val mid = Offset((anchor.x + commonsAnchor.x) * 0.5f, minOf(anchor.y, commonsAnchor.y) - baseTileSpan * 0.85f)
                val arc = Path().apply {
                    moveTo(anchor.x, anchor.y)
                    quadraticTo(mid.x, mid.y, commonsAnchor.x, commonsAnchor.y)
                }
                drawPath(
                    path = arc,
                    color = nodeColor.copy(alpha = 0.34f),
                    style = Stroke(width = 1.6f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 7f), -(pulse + idx * 0.2f) * 32f))
                )
                val tOut = (pulse + idx * 0.23f) % 1f
                drawCircle(color = BioEmerald.copy(alpha = 0.85f), radius = (baseTileSpan * 0.065f).coerceAtLeast(2.2f), center = quadPoint(commonsAnchor, mid, anchor, tOut))
                val tRet = (pulse + idx * 0.23f + 0.5f) % 1f
                drawCircle(color = SolarAmber.copy(alpha = 0.85f), radius = (baseTileSpan * 0.055f).coerceAtLeast(2.0f), center = quadPoint(anchor, mid, commonsAnchor, tRet))
            }

            drawMeridianNodeBeacon(
                node = node,
                basePt = basePt,
                anchor = anchor,
                scale = baseTileSpan,
                pulse = pulse,
                slowPhase = slowPhase,
                accent = nodeColor,
                isCommons = isCommons
            )

            if (showLabels && zoom >= 0.78f) {
                drawFloatingBadge(
                    center = Offset(anchor.x, anchor.y - baseTileSpan * 0.42f),
                    text = node.nodeId.label.uppercase(),
                    accent = nodeColor,
                    paint = subLabelPaint
                )
            }
        }

        // 6. Render Embodied Agent Avatars + Orbiting Cognitive Nodes + Live Gemini Thought Bubbles
        val sortedAgents = world.agents.sortedBy { depthOf(it.position.x, it.position.z) }
        val newestTraceId = cognitionTraces.firstOrNull()?.traceId
        sortedAgents.forEach { agent ->
            val screenAnchor = project(agent.position.x, agent.position.y + 0.26f, agent.position.z)
            pickableBuffer += PickablePoint(SelectionTargetType.AGENT, agent.agentId, screenAnchor)
            val isSelected = selectedType == SelectionTargetType.AGENT && selectedId == agent.agentId
            val isThinking = thinkingAgentCodename == agent.codename
            val agentTrace = latestTraceByAgent[agent.agentId]
            val showThoughtBubble = agentTrace != null && (
                agentTrace.status == CognitionTraceStatus.STREAMING ||
                    agentTrace.traceId == newestTraceId ||
                    isSelected
                )

            drawAgentAvatar(
                agent = agent,
                project = ::project,
                scale = baseTileSpan,
                pulse = pulse,
                slowPhase = slowPhase,
                selected = isSelected,
                thinking = isThinking,
                showLabel = showLabels,
                labelPaint = labelPaint,
                bubblePaint = bubblePaint,
                agentTrace = agentTrace,
                showThoughtBubble = showThoughtBubble,
                cleanBuyerFace = cleanBuyerFace,
                palette = p
            )
        }
    }
}

private fun DrawScope.drawAgentRaycastAndPath(
    agent: AgentManifest,
    gridSize: Int,
    structuresByCell: Map<Pair<Int, Int>, WorldStructure>,
    project: (Float, Float, Float) -> Offset,
    scale: Float,
    pulse: Float,
    accent: Color
) {
    val startG = project(agent.position.x, agent.position.y + 0.06f, agent.position.z)
    val baseRad = Math.toRadians(agent.facingDeg.toDouble())

    // 3-ray forward sensory raycast fan with real structure collision detection
    val rayAngles = listOf(-28.0, 0.0, 28.0)
    rayAngles.forEach { offsetDeg ->
        val rad = baseRad + Math.toRadians(offsetDeg)
        val dx = cos(rad).toFloat()
        val dz = sin(rad).toFloat()
        val maxDist = 2.6f
        var hitX = (agent.position.x + dx * maxDist).coerceIn(0f, (gridSize - 1).toFloat())
        var hitZ = (agent.position.z + dz * maxDist).coerceIn(0f, (gridSize - 1).toFloat())
        var collided = false

        var step = 0.35f
        while (step <= maxDist) {
            val rx = agent.position.x + dx * step
            val rz = agent.position.z + dz * step
            if (rx < 0f || rx > gridSize - 1f || rz < 0f || rz > gridSize - 1f) {
                hitX = rx.coerceIn(0f, gridSize - 1f)
                hitZ = rz.coerceIn(0f, gridSize - 1f)
                collided = true
                break
            }
            val gx = rx.roundToInt()
            val gz = rz.roundToInt()
            val sameCell = gx == agent.position.x.roundToInt() && gz == agent.position.z.roundToInt()
            if (!sameCell && structuresByCell.containsKey(gx to gz)) {
                hitX = rx
                hitZ = rz
                collided = true
                break
            }
            step += 0.25f
        }

        val endPt = project(hitX, agent.position.y + 0.06f, hitZ)
        val rayColor = if (collided) SolarAmber else accent
        drawLine(
            color = rayColor.copy(alpha = if (offsetDeg == 0.0) 0.55f else 0.30f),
            start = startG,
            end = endPt,
            strokeWidth = if (offsetDeg == 0.0) 1.7f else 1.2f,
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 5f), -pulse * 22f)
        )
        if (collided) {
            val d = 4.5f
            val diamond = Path().apply {
                moveTo(endPt.x, endPt.y - d)
                lineTo(endPt.x + d, endPt.y)
                lineTo(endPt.x, endPt.y + d)
                lineTo(endPt.x - d, endPt.y)
                close()
            }
            drawPath(diamond, color = SolarAmber.copy(alpha = 0.90f))
        }
    }

    // Segmented A*-style pathfinding waypoint line to targetPosition (deflects around midpoint obstacles)
    val dist = hypot(agent.targetPosition.x - agent.position.x, agent.targetPosition.z - agent.position.z)
    if (dist > 0.30f) {
        val midX = (agent.position.x + agent.targetPosition.x) * 0.5f
        val midZ = (agent.position.z + agent.targetPosition.z) * 0.5f
        val blocked = structuresByCell.containsKey(midX.roundToInt() to midZ.roundToInt())
        val waypointX = if (blocked) (midX + 0.85f).coerceIn(0.4f, gridSize - 1.4f) else agent.targetPosition.x
        val waypointZ = if (blocked) midZ else agent.position.z

        val wp = project(waypointX, agent.position.y + 0.05f, waypointZ)
        val end = project(agent.targetPosition.x, agent.targetPosition.y + 0.05f, agent.targetPosition.z)

        val pathLine = Path().apply {
            moveTo(startG.x, startG.y)
            lineTo(wp.x, wp.y)
            lineTo(end.x, end.y)
        }
        drawPath(
            path = pathLine,
            color = accent.copy(alpha = 0.42f),
            style = Stroke(width = 1.8f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), -pulse * 32f))
        )
        drawCircle(color = accent.copy(alpha = 0.72f), radius = 3.2f, center = wp)

        // Traveling navigation beacon dot along path
        val runnerPt = if (pulse < 0.5f) {
            val t = pulse * 2f
            Offset(startG.x + (wp.x - startG.x) * t, startG.y + (wp.y - startG.y) * t)
        } else {
            val t = (pulse - 0.5f) * 2f
            Offset(wp.x + (end.x - wp.x) * t, wp.y + (end.y - wp.y) * t)
        }
        drawCircle(color = Color.White, radius = 2.8f, center = runnerPt)

        // Destination reticle ring
        drawCircle(
            color = accent.copy(alpha = (1f - pulse) * 0.65f),
            radius = scale * (0.12f + pulse * 0.18f),
            center = end,
            style = Stroke(width = 1.5f)
        )
    }
}

private fun DrawScope.drawMeridianNodeBeacon(
    node: MeridianNode,
    basePt: Offset,
    anchor: Offset,
    scale: Float,
    pulse: Float,
    slowPhase: Float,
    accent: Color,
    isCommons: Boolean
) {
    drawLine(
        brush = Brush.verticalGradient(
            colors = listOf(accent.copy(alpha = 0.0f), accent.copy(alpha = if (isCommons) 0.55f else 0.36f)),
            startY = anchor.y - scale * 0.25f,
            endY = basePt.y
        ),
        start = Offset(basePt.x, anchor.y),
        end = basePt,
        strokeWidth = if (isCommons) scale * 0.28f else scale * 0.16f,
        cap = StrokeCap.Round
    )

    val ringR = scale * (if (isCommons) 0.44f else 0.30f)
    drawArc(
        color = accent.copy(alpha = 0.78f),
        startAngle = -90f,
        sweepAngle = 360f * (node.condition / 100f).coerceIn(0f, 1f),
        useCenter = false,
        topLeft = Offset(basePt.x - ringR, basePt.y - ringR * 0.55f),
        size = Size(ringR * 2f, ringR * 1.1f),
        style = Stroke(width = 2.0f, cap = StrokeCap.Round)
    )

    val d = scale * (if (isCommons) 0.20f else 0.13f)
    val spinW = d * (0.45f + 0.55f * abs(cos(slowPhase * 2f * PI.toFloat())))
    val diamond = Path().apply {
        moveTo(anchor.x, anchor.y - d * 1.25f)
        lineTo(anchor.x + spinW, anchor.y)
        lineTo(anchor.x, anchor.y + d * 1.25f)
        lineTo(anchor.x - spinW, anchor.y)
        close()
    }
    drawPath(diamond, color = accent.copy(alpha = 0.32f))
    drawPath(diamond, color = accent, style = Stroke(width = 1.6f))
    drawCircle(color = Color.White.copy(alpha = 0.9f), radius = d * 0.26f, center = anchor)

    if (isCommons) {
        drawCircle(
            color = BioEmerald.copy(alpha = (1f - pulse) * 0.55f),
            radius = scale * (0.28f + pulse * 0.85f),
            center = anchor,
            style = Stroke(width = 1.6f)
        )
    }
}

private fun DrawScope.drawTerrainPrism(
    tile: WorldTile,
    project: (Float, Float, Float) -> Offset,
    baseDepth: Float,
    pulse: Float,
    deformAmp: Float = 0f,
    isConstructing: Boolean = false,
    palette: AgentOsPalette
) {
    val half = 0.485f
    val x0 = tile.gx - half
    val x1 = tile.gx + half
    val z0 = tile.gz - half
    val z1 = tile.gz + half
    val topY = tile.elevation + deformAmp

    // Independent micro-phase corner displacement for dynamic mesh wave feel
    val cOff00 = if (abs(deformAmp) > 0.005f) sin(pulse * 3f * PI.toFloat()) * deformAmp * 0.35f else 0f
    val cOff10 = if (abs(deformAmp) > 0.005f) sin(pulse * 3f * PI.toFloat() + 1.1f) * deformAmp * 0.35f else 0f
    val cOff11 = if (abs(deformAmp) > 0.005f) sin(pulse * 3f * PI.toFloat() + 2.2f) * deformAmp * 0.35f else 0f
    val cOff01 = if (abs(deformAmp) > 0.005f) sin(pulse * 3f * PI.toFloat() + 3.3f) * deformAmp * 0.35f else 0f

    val t00 = project(x0, topY + cOff00, z0)
    val t10 = project(x1, topY + cOff10, z0)
    val t11 = project(x1, topY + cOff11, z1)
    val t01 = project(x0, topY + cOff01, z1)

    val b10 = project(x1, baseDepth, z0)
    val b11 = project(x1, baseDepth, z1)
    val b01 = project(x0, baseDepth, z1)

    val (topCol, sideCol) = when (tile.biome) {
        TileBiome.BASALT -> palette.biomeBasaltTop to palette.biomeBasaltSide
        TileBiome.MEADOW -> palette.biomeMeadowTop to palette.biomeMeadowSide
        TileBiome.WETLAND -> palette.biomeWetlandTop to palette.biomeWetlandSide
        TileBiome.CRYSTAL_VEIN -> palette.biomeCrystalTop to palette.biomeCrystalSide
        TileBiome.SCORCHED -> palette.biomeScorchedTop to palette.biomeScorchedSide
    }

    val faceA = Path().apply {
        moveTo(t01.x, t01.y); lineTo(t11.x, t11.y); lineTo(b11.x, b11.y); lineTo(b01.x, b01.y); close()
    }
    drawPath(faceA, color = sideCol)

    val faceB = Path().apply {
        moveTo(t10.x, t10.y); lineTo(t11.x, t11.y); lineTo(b11.x, b11.y); lineTo(b10.x, b10.y); close()
    }
    drawPath(faceB, color = sideCol.copy(alpha = 0.80f))

    val topFace = Path().apply {
        moveTo(t00.x, t00.y); lineTo(t10.x, t10.y); lineTo(t11.x, t11.y); lineTo(t01.x, t01.y); close()
    }
    drawPath(topFace, color = topCol)
    drawPath(
        topFace,
        color = if (isConstructing) CyanSignal.copy(alpha = 0.92f) else if (abs(deformAmp) > 0.02f) CyanSignal.copy(alpha = 0.55f) else GridLine.copy(alpha = 0.50f),
        style = Stroke(width = if (isConstructing) 2.0f else 0.85f)
    )

    val center = project(tile.gx.toFloat(), topY, tile.gz.toFloat())
    when (tile.biome) {
        TileBiome.CRYSTAL_VEIN -> {
            val glowAlpha = 0.24f + sin(pulse * 2 * PI.toFloat() + tile.gx) * 0.16f
            drawCircle(color = CyanSignal.copy(alpha = glowAlpha), radius = 14f, center = center)
            drawLine(color = CyanSignal.copy(alpha = 0.90f), start = center, end = Offset(center.x - 2f, center.y - 12f), strokeWidth = 2.8f, cap = StrokeCap.Round)
            drawLine(color = Color.White.copy(alpha = 0.72f), start = Offset(center.x + 2f, center.y - 1f), end = Offset(center.x + 4f, center.y - 7f), strokeWidth = 1.6f, cap = StrokeCap.Round)
        }
        TileBiome.WETLAND -> {
            val rippleR = 4f + ((pulse + tile.gz * 0.15f) % 1f) * 9f
            drawCircle(color = CyanSignal.copy(alpha = (1f - ((pulse + tile.gz * 0.15f) % 1f)) * 0.30f), radius = rippleR, center = center, style = Stroke(width = 1.0f))
        }
        else -> Unit
    }
}

private fun DrawScope.drawFloraCluster(
    tile: WorldTile,
    project: (Float, Float, Float) -> Offset,
    scale: Float,
    pulse: Float
) {
    val sway = sin((pulse * 2f * PI.toFloat()) + tile.gx * 0.9f + tile.gz * 0.5f) * 2.5f
    val base = project(tile.gx + 0.08f, tile.elevation, tile.gz - 0.06f)
    val h = scale * (0.28f + tile.floraDensity * 0.26f)
    drawLine(color = Color(0xFF1A4E3E), start = base, end = Offset(base.x + sway * 0.5f, base.y - h), strokeWidth = 2.2f, cap = StrokeCap.Round)
    drawCircle(color = BioEmerald.copy(alpha = 0.78f), radius = (scale * 0.13f * (0.6f + tile.floraDensity * 0.4f)).coerceAtLeast(3f), center = Offset(base.x + sway, base.y - h))
}

private fun DrawScope.drawStructure(
    structure: WorldStructure,
    tileElevation: Float,
    project: (Float, Float, Float) -> Offset,
    scale: Float,
    pulse: Float,
    selected: Boolean,
    buildProgress: Float = 1f,
    palette: AgentOsPalette
) {
    val accent = structureColor(structure.type, palette)
    val base = project(structure.gx.toFloat(), tileElevation, structure.gz.toFloat())
    val lvlHeight = (1f + (structure.level - 1) * 0.25f) * buildProgress

    drawCircle(color = accent.copy(alpha = if (selected) 0.40f else 0.20f), radius = scale * 0.46f, center = base)

    // Holographic scaffold wireframe ring while constructing / upgrading
    if (buildProgress < 0.99f) {
        val scafH = scale * 0.92f * lvlHeight
        drawOval(
            color = CyanSignal.copy(alpha = 0.85f),
            topLeft = Offset(base.x - scale * 0.40f, base.y - scafH * pulse - scale * 0.14f),
            size = Size(scale * 0.80f, scale * 0.28f),
            style = Stroke(width = 1.6f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f), pulse * 20f))
        )
    }

    if (selected) {
        drawCircle(color = accent, radius = scale * 0.60f, center = base, style = Stroke(width = 2.4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), pulse * 24f)))
    }

    when (structure.type) {
        StructureType.SOLAR_SPIRE -> {
            val apex = project(structure.gx.toFloat(), tileElevation + 1.0f * lvlHeight, structure.gz.toFloat())
            val spirePath = Path().apply {
                moveTo(apex.x, apex.y)
                lineTo(base.x - scale * 0.24f, base.y)
                lineTo(base.x + scale * 0.24f, base.y)
                close()
            }
            drawPath(spirePath, brush = Brush.verticalGradient(listOf(CyanSignal, Color(0xFF0C4A6E)), startY = apex.y, endY = base.y))
            drawPath(spirePath, color = CyanSignal.copy(alpha = 0.72f), style = Stroke(width = 1.1f))
            drawCircle(color = CyanSignal.copy(alpha = 0.92f), radius = scale * 0.12f, center = apex)
            drawCircle(color = CyanSignal.copy(alpha = (1f - pulse) * 0.6f), radius = scale * (0.14f + pulse * 0.36f), center = apex, style = Stroke(width = 1.6f))
        }
        StructureType.BIO_DOME -> {
            val domeCenter = Offset(base.x, base.y - scale * 0.20f * lvlHeight)
            val r = scale * (0.36f + (structure.level - 1) * 0.04f) * buildProgress.coerceAtLeast(0.45f)
            drawCircle(
                brush = Brush.radialGradient(colors = listOf(BioEmerald.copy(alpha = 0.78f), Color(0xFF064E3B).copy(alpha = 0.88f)), center = Offset(domeCenter.x - r * 0.25f, domeCenter.y - r * 0.25f), radius = r * 1.4f),
                radius = r, center = domeCenter
            )
            drawCircle(color = BioEmerald.copy(alpha = 0.92f), radius = r, center = domeCenter, style = Stroke(width = 1.5f))
            drawLine(color = BioEmerald.copy(alpha = 0.50f), start = Offset(domeCenter.x - r, domeCenter.y), end = Offset(domeCenter.x + r, domeCenter.y), strokeWidth = 1f)
        }
        StructureType.RELAY_TOWER -> {
            val top = project(structure.gx.toFloat(), tileElevation + 1.12f * lvlHeight, structure.gz.toFloat())
            drawLine(color = VioletCouncil.copy(alpha = 0.92f), start = Offset(base.x - scale * 0.16f, base.y), end = top, strokeWidth = 2.4f)
            drawLine(color = VioletCouncil.copy(alpha = 0.92f), start = Offset(base.x + scale * 0.16f, base.y), end = top, strokeWidth = 2.4f)
            drawCircle(color = VioletCouncil, radius = scale * 0.11f, center = top)
            drawCircle(color = VioletCouncil.copy(alpha = (1f - pulse) * 0.70f), radius = scale * (0.16f + pulse * 0.62f), center = top, style = Stroke(width = 1.8f))
        }
        StructureType.STORAGE_VAULT -> {
            val s = scale * 0.29f
            val h = scale * 0.36f * lvlHeight
            val path = Path().apply {
                moveTo(base.x, base.y - h - s * 0.55f)
                lineTo(base.x + s, base.y - h)
                lineTo(base.x + s, base.y)
                lineTo(base.x, base.y + s * 0.45f)
                lineTo(base.x - s, base.y)
                lineTo(base.x - s, base.y - h)
                close()
            }
            drawPath(path, color = Color(0xFF332611))
            drawPath(path, color = SolarAmber.copy(alpha = 0.88f), style = Stroke(width = 1.6f))
            drawCircle(color = SolarAmber, radius = scale * 0.09f, center = Offset(base.x, base.y - h * 0.5f))
        }
    }
}

private fun DrawScope.drawAgentAvatar(
    agent: AgentManifest,
    project: (Float, Float, Float) -> Offset,
    scale: Float,
    pulse: Float,
    slowPhase: Float,
    selected: Boolean,
    thinking: Boolean,
    showLabel: Boolean,
    labelPaint: Paint,
    bubblePaint: Paint,
    agentTrace: GeminiCognitionTrace?,
    showThoughtBubble: Boolean,
    cleanBuyerFace: Boolean,
    palette: AgentOsPalette
) {
    val color = when (agent.lifecycle) {
        AgentLifecycleState.RUNNING -> roleColor(agent.role, palette)
        AgentLifecycleState.HIBERNATING -> Color(0xFF64748B)
        AgentLifecycleState.QUARANTINED -> SolarAmber
        AgentLifecycleState.TERMINATED -> ThermalCoral
    }
    val bob = if (agent.lifecycle == AgentLifecycleState.RUNNING) {
        sin(pulse * 2f * PI.toFloat() + agent.codename.hashCode()) * 0.09f
    } else 0f

    val ground = project(agent.position.x, agent.position.y, agent.position.z)
    val head = project(agent.position.x, agent.position.y + 0.52f + bob, agent.position.z)

    // Vision / sensor cone
    if (agent.lifecycle == AgentLifecycleState.RUNNING) {
        val rad = Math.toRadians(agent.facingDeg.toDouble())
        val lookX = agent.position.x + cos(rad).toFloat() * 1.55f
        val lookZ = agent.position.z + sin(rad).toFloat() * 1.55f
        val lookL = project(lookX - sin(rad).toFloat() * 0.48f, agent.position.y + 0.04f, lookZ + cos(rad).toFloat() * 0.48f)
        val lookR = project(lookX + sin(rad).toFloat() * 0.48f, agent.position.y + 0.04f, lookZ - cos(rad).toFloat() * 0.48f)
        val cone = Path().apply { moveTo(ground.x, ground.y); lineTo(lookL.x, lookL.y); lineTo(lookR.x, lookR.y); close() }
        drawPath(cone, color = color.copy(alpha = 0.18f))
    }

    drawCircle(color = Color.Black.copy(alpha = 0.50f), radius = scale * 0.20f, center = ground)
    if (agent.lifecycle == AgentLifecycleState.RUNNING) {
        drawOval(
            color = color.copy(alpha = 0.42f),
            topLeft = Offset(ground.x - scale * 0.24f, ground.y - scale * 0.12f),
            size = Size(scale * 0.48f, scale * 0.24f),
            style = Stroke(width = 1.2f)
        )
    }

    // Animated Cognitive Nodes constellation orbiting avatars powered by Gemini cognition feed
    val isLiveStreaming = agentTrace?.status == CognitionTraceStatus.STREAMING || thinking
    if (agentTrace != null || thinking) {
        val nodeCount = if (isLiveStreaming) 5 else 3
        val orbitR = (scale * (if (isLiveStreaming) 0.52f else 0.42f)).coerceAtLeast(16f)
        val nodeAccent = if (isLiveStreaming) VioletCouncil else CyanSignal
        for (i in 0 until nodeCount) {
            val angle = (if (isLiveStreaming) pulse else slowPhase) * 2f * PI.toFloat() + i * (2f * PI.toFloat() / nodeCount)
            val np = Offset(head.x + cos(angle) * orbitR, head.y + sin(angle) * orbitR * 0.52f)
            drawLine(color = nodeAccent.copy(alpha = if (isLiveStreaming) 0.65f else 0.32f), start = head, end = np, strokeWidth = 1.1f)
            drawCircle(color = nodeAccent.copy(alpha = 0.90f), radius = if (isLiveStreaming) 4.2f else 3.0f, center = np)
            drawCircle(color = Color.White, radius = 1.6f, center = np)
        }
    }

    if (agent.lifecycle == AgentLifecycleState.RUNNING) {
        val haloW = scale * 0.36f
        val haloH = scale * 0.16f
        drawOval(
            color = (if (isLiveStreaming) VioletCouncil else color).copy(alpha = if (isLiveStreaming) 0.92f else 0.58f),
            topLeft = Offset(head.x - haloW, head.y - haloH),
            size = Size(haloW * 2f, haloH * 2f),
            style = Stroke(width = if (isLiveStreaming) 2.2f else 1.4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), slowPhase * 90f))
        )
    }

    if (selected || isLiveStreaming) {
        val ringColor = if (isLiveStreaming) VioletCouncil else color
        val ringScale = if (isLiveStreaming) 0.28f + pulse * 0.44f else 0.38f
        drawCircle(color = ringColor.copy(alpha = if (isLiveStreaming) (1f - pulse) * 0.90f else 0.95f), radius = scale * ringScale, center = head, style = Stroke(width = if (isLiveStreaming) 3.2f else 2.4f))
    }

    drawLine(color = color.copy(alpha = 0.60f), start = ground, end = head, strokeWidth = 2.0f)
    drawCircle(color = color.copy(alpha = 0.42f), radius = (scale * 0.29f).coerceAtLeast(9f), center = head)
    drawCircle(
        brush = Brush.radialGradient(colors = listOf(Color.White, color), center = Offset(head.x - 2f, head.y - 2f), radius = scale * 0.22f),
        radius = (scale * 0.19f).coerceAtLeast(6f),
        center = head
    )

    if (agent.refusingChanneling) {
        drawCircle(color = ThermalCoral.copy(alpha = 0.95f), radius = (scale * 0.39f).coerceAtLeast(12f), center = head, style = Stroke(width = 2.2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f), -pulse * 24f)))
    }

    // Crisp floating codename micro-badge + tiny energy bar
    val badgeTopY = head.y - (scale * 0.56f).coerceAtLeast(18f)
    if (showLabel) {
        drawFloatingBadge(
            center = Offset(head.x, badgeTopY),
            text = agent.codename,
            accent = if (agent.refusingChanneling) ThermalCoral else if (isLiveStreaming) VioletCouncil else color,
            paint = labelPaint,
            energyFraction = (agent.energy / 100f).coerceIn(0f, 1f)
        )
    }

    // Live Gemini Thought Bubble connected directly to GeminiCognitionTrace feed
    if (showThoughtBubble && agentTrace != null) {
        val rawThought = when (agentTrace.status) {
            CognitionTraceStatus.STREAMING -> "Thinking · ${agentTrace.streamedChars}B"
            CognitionTraceStatus.FAILED -> "Plan failed"
            else -> {
                val snippet = agentTrace.thoughtChain.firstOrNull() ?: agentTrace.taskLabel
                "${agentTrace.action}: ${snippet.take(26)}${if (snippet.length > 26) "…" else ""}"
            }
        }
        val cleanText = VocabularyFirewall.sanitizeForBuyerFace(rawThought, cleanBuyerFace)
        val bubbleAccent = when (agentTrace.status) {
            CognitionTraceStatus.STREAMING -> VioletCouncil
            CognitionTraceStatus.FAILOVER_COMMITTED -> SolarAmber
            CognitionTraceStatus.FAILED -> ThermalCoral
            CognitionTraceStatus.COMMITTED -> BioEmerald
        }
        drawThoughtBubble(
            anchorBottom = Offset(head.x, badgeTopY - 22f),
            text = cleanText,
            accent = bubbleAccent,
            paint = bubblePaint,
            pulse = if (agentTrace.status == CognitionTraceStatus.STREAMING) pulse else 1f
        )
    }
}

private fun DrawScope.drawThoughtBubble(
    anchorBottom: Offset,
    text: String,
    accent: Color,
    paint: Paint,
    pulse: Float
) {
    val tw = paint.measureText(text)
    val padX = 14f
    val padY = 8f
    val bw = (tw + padX * 2f).coerceAtLeast(96f)
    val bh = paint.textSize + padY * 2f
    val left = anchorBottom.x - bw * 0.5f
    val top = anchorBottom.y - bh - 10f

    // Speech pointer tail
    val tail = Path().apply {
        moveTo(anchorBottom.x - 6f, top + bh - 1f)
        lineTo(anchorBottom.x, anchorBottom.y)
        lineTo(anchorBottom.x + 6f, top + bh - 1f)
        close()
    }
    drawPath(tail, color = Color(0xEB0B1220))
    drawPath(tail, color = accent.copy(alpha = 0.85f), style = Stroke(width = 1.4f))

    // Thought bubble body
    drawRoundRect(
        color = Color(0xEB0B1220),
        topLeft = Offset(left, top),
        size = Size(bw, bh),
        cornerRadius = CornerRadius(14f, 14f)
    )
    drawRoundRect(
        color = accent.copy(alpha = 0.65f + 0.30f * abs(sin(pulse * PI.toFloat()))),
        topLeft = Offset(left, top),
        size = Size(bw, bh),
        cornerRadius = CornerRadius(14f, 14f),
        style = Stroke(width = 1.8f)
    )
    paint.color = android.graphics.Color.parseColor("#F1F5F9")
    drawContext.canvas.nativeCanvas.drawText(text, anchorBottom.x, top + padY + paint.textSize * 0.80f, paint)
}

private fun DrawScope.drawFloatingBadge(
    center: Offset,
    text: String,
    accent: Color,
    paint: Paint,
    energyFraction: Float? = null
) {
    val tw = paint.measureText(text)
    val padX = 10f
    val padY = 6f
    val bh = paint.textSize + padY * 2f + (if (energyFraction != null) 4f else 0f)
    val bw = tw + padX * 2f
    val left = center.x - bw * 0.5f
    val top = center.y - bh * 0.5f

    drawRoundRect(color = Color(0xD9070D17), topLeft = Offset(left, top), size = Size(bw, bh), cornerRadius = CornerRadius(8f, 8f))
    drawRoundRect(color = accent.copy(alpha = 0.72f), topLeft = Offset(left, top), size = Size(bw, bh), cornerRadius = CornerRadius(8f, 8f), style = Stroke(width = 1.2f))
    val textBaseline = top + padY + paint.textSize * 0.80f
    paint.color = if (energyFraction == null) accent.toArgb() else android.graphics.Color.parseColor("#E6F4FA")
    drawContext.canvas.nativeCanvas.drawText(text, center.x, textBaseline, paint)

    if (energyFraction != null) {
        val barLeft = left + padX * 0.6f
        val barWidth = (bw - padX * 1.2f)
        val barTop = top + bh - 5f
        drawLine(color = Color(0xFF1E293B), start = Offset(barLeft, barTop), end = Offset(barLeft + barWidth, barTop), strokeWidth = 3f, cap = StrokeCap.Round)
        drawLine(color = accent, start = Offset(barLeft, barTop), end = Offset(barLeft + barWidth * energyFraction, barTop), strokeWidth = 3f, cap = StrokeCap.Round)
    }
}

package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.model.ProtocolBinding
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
import kotlinx.coroutines.launch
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

enum class EmitterLayer(val label: String) {
    FLOW("FLOW"),
    SYNAPSE("SYNAPSE"),
    SPORES("SPORES")
}

private data class PickablePoint(
    val type: SelectionTargetType,
    val id: String,
    val screen: Offset
)

private data class EmitterBurstOrigin(
    val wx: Float,
    val wy: Float,
    val wz: Float,
    val color: Color,
    val cascadeAll: Boolean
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
    enabledEmitters: Set<EmitterLayer> = EmitterLayer.entries.toSet(),
    pulseBurstNonce: Int = 0,
    showMetricsOverlay: Boolean = true,
    protocolBindings: List<ProtocolBinding> = emptyList(),
    enableDof: Boolean = true,
    enableHoloGlow: Boolean = true,
    showClusters: Boolean = true,
    realismBoostOffset: Float = 0f,
    showFauna: Boolean = true,
    showAtoms: Boolean = true,
    showCosmos: Boolean = true,
    showFluidTrails: Boolean = true,
    heatmapMode: HeatmapMode = HeatmapMode.OFF,
    showWormholes: Boolean = true,
    selectedWormholeId: String? = null,
    collapsedWormholeIds: Set<String> = emptySet(),
    wormholeFidelityBoosts: Map<String, Float> = emptyMap(),
    filterConfig: BioluminescentFilterConfig = BioluminescentFilterConfig(),
    modifier: Modifier = Modifier
) {
    val yawAnim = remember { Animatable(cameraPreset.targetYaw) }
    val pitchAnim = remember { Animatable(cameraPreset.targetPitch) }
    val zoomAnim = remember { Animatable(cameraPreset.targetZoom) }
    val panXAnim = remember { Animatable(0f) }
    val panYAnim = remember { Animatable(0f) }
    val yawRad = yawAnim.value
    val pitchFactor = pitchAnim.value
    val zoom = zoomAnim.value
    val panX = panXAnim.value
    val panY = panYAnim.value
    var isUserDragging by remember { mutableStateOf(false) }
    var burstOrigin by remember { mutableStateOf<EmitterBurstOrigin?>(null) }
    var burstEpoch by remember { mutableIntStateOf(0) }
    val burstAnim = remember { Animatable(0f) }
    val tickPulseAnim = remember { Animatable(0f) }
    LaunchedEffect(world.tick) {
        tickPulseAnim.snapTo(1f)
        tickPulseAnim.animateTo(0f, tween(durationMillis = 680, easing = FastOutSlowInEasing))
    }
    val animScope = rememberCoroutineScope()

    val cameraSpring = remember {
        spring<Float>(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = 240f
        )
    }

    // Fluid spring glide when preset or reset button is tapped
    LaunchedEffect(cameraPreset, cameraResetNonce) {
        isUserDragging = false
        launch { yawAnim.animateTo(cameraPreset.targetYaw, cameraSpring) }
        launch { pitchAnim.animateTo(cameraPreset.targetPitch, cameraSpring) }
        launch { zoomAnim.animateTo(cameraPreset.targetZoom, cameraSpring) }
        launch { panXAnim.animateTo(0f, cameraSpring) }
        launch { panYAnim.animateTo(0f, cameraSpring) }
    }

    // Gentle living camera orbit when autoOrbit is ON and user is not dragging
    LaunchedEffect(autoOrbit, isUserDragging, killSwitchActive, cameraPreset) {
        if (!autoOrbit || isUserDragging || killSwitchActive) return@LaunchedEffect
        while (isActive) {
            delay(32L)
            yawAnim.snapTo(yawAnim.value + 0.0024f)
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
    val metricLabelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.LEFT
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            color = android.graphics.Color.parseColor("#94A3B8")
            textSize = 14f
        }
    }
    val metricValuePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            color = android.graphics.Color.parseColor("#F1F5F9")
            textSize = 15f
        }
    }
    val clusterBadgePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            color = android.graphics.Color.parseColor("#29E2F8")
            textSize = 14f
        }
    }
    val holoCache: Any? = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            HoloShaderCache()
        } else null
    }
    val fluidCache: Any? = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            BiochemicalFluidShaderCache()
        } else null
    }
    val hierarchicalTopology = remember(world.tick, world.agents, world.recentMessages, protocolBindings) {
        computeHierarchicalClusters(world = world, bindings = protocolBindings)
    }
    val quantumWormholes = remember(
        world.tick,
        world.agents,
        world.recentMessages,
        hierarchicalTopology,
        protocolBindings,
        collapsedWormholeIds,
        wormholeFidelityBoosts
    ) {
        computeQuantumWormholeLinks(
            world = world,
            topology = hierarchicalTopology,
            bindings = protocolBindings,
            collapsedOverrides = collapsedWormholeIds,
            fidelityBoosts = wormholeFidelityBoosts
        )
    }
    val realismSnapshot = remember(world.tick, world.epoch, world.structures.size, world.structures.sumOf { it.level }, world.metrics.healthIndex, realismBoostOffset) {
        computeWorldRealism(world = world, manualBoostOffset = realismBoostOffset)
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

    // Trigger cascade bioluminescent pulse burst when the user presses PULSE in viewport HUD
    LaunchedEffect(pulseBurstNonce) {
        if (pulseBurstNonce <= 0) return@LaunchedEffect
        val targetAgent = if (selectedType == SelectionTargetType.AGENT) {
            world.agents.firstOrNull { it.agentId == selectedId }
        } else null
        val commons = world.meridian.nodes.firstOrNull { it.nodeId == MeridianNodeId.COMMONS }
        burstOrigin = when {
            targetAgent != null -> EmitterBurstOrigin(
                wx = targetAgent.position.x,
                wy = targetAgent.position.y + 0.45f,
                wz = targetAgent.position.z,
                color = p.primary,
                cascadeAll = true
            )
            commons != null -> EmitterBurstOrigin(
                wx = commons.nodeId.gx.toFloat(),
                wy = 1.25f,
                wz = commons.nodeId.gz.toFloat(),
                color = p.tertiary,
                cascadeAll = true
            )
            else -> EmitterBurstOrigin(
                wx = (world.gridSize - 1) * 0.5f,
                wy = 0.8f,
                wz = (world.gridSize - 1) * 0.5f,
                color = p.primary,
                cascadeAll = true
            )
        }
        burstEpoch++
        burstAnim.snapTo(0f)
        burstAnim.animateTo(1f, animationSpec = tween(durationMillis = 1250, easing = FastOutSlowInEasing))
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .semantics {
                contentDescription = "Interactive 3D AgentOS autonomous world visualizer showing ${world.agents.size} embodied agents, ${world.structures.size} structures, bioluminescent particle emitter layers, raycast pathfinding lines, live construction deformation, cognitive thought bubbles, and 5 Meridian energy nodes."
            }
            .pointerInput(cameraPreset) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var gestureActive = false
                    var lastPanX = 0f
                    var lastPanY = 0f
                    var velYaw = 0f
                    var velPitch = 0f
                    do {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.count { it.pressed }
                        if (pressed >= 1) {
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val rotChange = event.calculateRotation()
                            val moved = abs(panChange.x) > 0.8f ||
                                abs(panChange.y) > 0.8f ||
                                abs(zoomChange - 1f) > 0.004f ||
                                abs(rotChange) > 0.35f
                            if (moved || pressed >= 2) {
                                gestureActive = true
                                isUserDragging = true
                                val nextYaw = if (pressed >= 2) {
                                    yawAnim.value + Math.toRadians(rotChange.toDouble()).toFloat() * 0.9f + panChange.x * 0.003f
                                } else {
                                    yawAnim.value + panChange.x * 0.0068f
                                }
                                val nextPitch = (pitchAnim.value + panChange.y * 0.0014f).coerceIn(0.24f, 0.80f)
                                // Elastic soft bounds beyond 0.58f..2.30f (snaps smoothly back on release)
                                val nextZoom = (zoomAnim.value * zoomChange).coerceIn(0.46f, 2.65f)
                                val panMult = if (pressed >= 2) 0.55f else 0.14f
                                val nextPanX = (panXAnim.value + panChange.x * panMult).coerceIn(-210f, 210f)
                                val nextPanY = (panYAnim.value + panChange.y * panMult).coerceIn(-210f, 210f)
                                velYaw = panChange.x * 0.006f
                                velPitch = panChange.y * 0.0011f
                                lastPanX = panChange.x
                                lastPanY = panChange.y
                                animScope.launch {
                                    yawAnim.snapTo(nextYaw)
                                    pitchAnim.snapTo(nextPitch)
                                    zoomAnim.snapTo(nextZoom)
                                    panXAnim.snapTo(nextPanX)
                                    panYAnim.snapTo(nextPanY)
                                }
                                event.changes.forEach { if (it.position != it.previousPosition) it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })

                    if (gestureActive) {
                        // Spring momentum inertia & elastic zoom/pan rebound on lift
                        val targetZoom = zoomAnim.value.coerceIn(0.58f, 2.30f)
                        val targetPitch = pitchAnim.value.coerceIn(0.28f, 0.76f)
                        val targetPanX = panXAnim.value.coerceIn(-160f, 160f)
                        val targetPanY = panYAnim.value.coerceIn(-160f, 160f)
                        val momentumYaw = yawAnim.value + (velYaw * 12f).coerceIn(-0.45f, 0.45f)
                        val momentumPitch = (targetPitch + (velPitch * 7f).coerceIn(-0.12f, 0.12f)).coerceIn(0.28f, 0.76f)
                        animScope.launch {
                            launch { yawAnim.animateTo(momentumYaw, spring(dampingRatio = 0.78f, stiffness = 130f)) }
                            launch { pitchAnim.animateTo(momentumPitch, spring(dampingRatio = 0.76f, stiffness = 160f)) }
                            launch { zoomAnim.animateTo(targetZoom, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = 220f)) }
                            launch { panXAnim.animateTo(targetPanX, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = 200f)) }
                            launch { panYAnim.animateTo(targetPanY, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = 200f)) }
                            delay(420L)
                            if (abs(lastPanX) >= 0f && abs(lastPanY) >= 0f) {
                                isUserDragging = false
                            }
                        }
                    }
                }
            }
            .pointerInput(world.tick, world.agents.size, world.structures.size, cameraPreset) {
                detectTapGestures(
                    onDoubleTap = {
                        // Smooth spring-focus reset on double-tap
                        isUserDragging = false
                        animScope.launch {
                            launch { yawAnim.animateTo(cameraPreset.targetYaw, cameraSpring) }
                            launch { pitchAnim.animateTo(cameraPreset.targetPitch, cameraSpring) }
                            launch { zoomAnim.animateTo(cameraPreset.targetZoom, cameraSpring) }
                            launch { panXAnim.animateTo(0f, cameraSpring) }
                            launch { panYAnim.animateTo(0f, cameraSpring) }
                        }
                    },
                    onTap = { tap ->
                        isUserDragging = false
                        val hit = pickableBuffer
                            .map { it to hypot(it.screen.x - tap.x, it.screen.y - tap.y) }
                            .filter { it.second <= 52f }
                            .minByOrNull { it.second }
                            ?.first
                        if (hit != null) {
                            val tappedAgent = if (hit.type == SelectionTargetType.AGENT) {
                                world.agents.firstOrNull { it.agentId == hit.id }
                            } else null
                            val tappedStruct = if (hit.type == SelectionTargetType.STRUCTURE) {
                                world.structures.firstOrNull { it.structureId == hit.id }
                            } else null
                            if (tappedAgent != null) {
                                burstOrigin = EmitterBurstOrigin(
                                    wx = tappedAgent.position.x,
                                    wy = tappedAgent.position.y + 0.45f,
                                    wz = tappedAgent.position.z,
                                    color = roleColor(tappedAgent.role, p),
                                    cascadeAll = false
                                )
                                burstEpoch++
                                animScope.launch {
                                    burstAnim.snapTo(0f)
                                    burstAnim.animateTo(1f, tween(980, easing = FastOutSlowInEasing))
                                }
                            } else if (tappedStruct != null) {
                                val tileElev = world.tiles.firstOrNull { it.gx == tappedStruct.gx && it.gz == tappedStruct.gz }?.elevation ?: 0.5f
                                burstOrigin = EmitterBurstOrigin(
                                    wx = tappedStruct.gx.toFloat(),
                                    wy = tileElev + 0.55f,
                                    wz = tappedStruct.gz.toFloat(),
                                    color = structureColor(tappedStruct.type, p),
                                    cascadeAll = false
                                )
                                burstEpoch++
                                animScope.launch {
                                    burstAnim.snapTo(0f)
                                    burstAnim.animateTo(1f, tween(980, easing = FastOutSlowInEasing))
                                }
                            }
                            onSelect(hit.type, hit.id)
                        } else {
                            onSelect(SelectionTargetType.NONE, null)
                        }
                    }
                )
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
        // 1b. Progressive Planetary Horizon, Sun Disk & Crepuscular Rays (Phase 3 -> Pure 1:1 Realism)
        drawPlanetaryHorizonAtmosphere(
            width = w,
            height = h,
            slowPhase = slowPhase,
            pulse = pulse,
            realism = realismSnapshot,
            palette = p
        )
        // 1c. Known-Universe Celestial Sky Map (Milky Way, Polaris/Sirius/Vega/M31/Sgr A*)
        if (showCosmos) {
            drawKnownUniverseCelestialMap(
                width = w,
                height = h,
                universe = world.universe,
                slowPhase = slowPhase,
                pulse = pulse,
                palette = p,
                labelPaint = subLabelPaint
            )
        }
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

        // 1d. Spacetime Curvature Gravity Wells (Φ = -GM/r) & Expanding Hubble Horizon Shells
        if (showCosmos) {
            drawSpacetimeGravityWellsAndOrbit(
                centerX = centerX,
                centerY = centerY,
                baseTileSpan = baseTileSpan,
                pitchFactor = pitchFactor,
                tiles = world.tiles,
                universe = world.universe,
                project = ::project,
                pulse = pulse,
                palette = p
            )
        }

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
                palette = p,
                realism = realismSnapshot
            )

            if (cellStructure == null && tile.floraDensity > 0.30f) {
                if (realismSnapshot.bioDetail > 0.12f) {
                    drawEnhancedFloraCanopy(
                        tile = tile,
                        project = ::project,
                        scale = baseTileSpan,
                        pulse = pulse,
                        realism = realismSnapshot,
                        palette = p
                    )
                } else {
                    drawFloraCluster(
                        tile = tile,
                        project = ::project,
                        scale = baseTileSpan,
                        pulse = pulse
                    )
                }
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
                    palette = p,
                    realism = realismSnapshot
                )
            }
        }

        // 2a. Ground Transit Conduits & Sky-Bridges connecting neighboring built structures
        if (heatmapMode != HeatmapMode.OFF) {
            drawBiomeHeatmapOverlay(
                world = world,
                mode = heatmapMode,
                project = ::project,
                zoom = zoom,
                pulse = pulse,
                palette = p,
                valuePaint = metricValuePaint
            )
        }

        drawInterStructureTransitLinks(
            structures = world.structures,
            tiles = world.tiles,
            project = ::project,
            scale = baseTileSpan,
            pulse = pulse,
            realism = realismSnapshot,
            palette = p
        )

        // 2a-bis. Atomic & Molecular Reaction Fields + Living Evolving Fauna & Wildlife
        if (showAtoms) {
            drawAtomicChemicalFields(
                tiles = world.tiles,
                biosphere = world.biosphere,
                project = ::project,
                scale = baseTileSpan,
                pulse = pulse,
                slowPhase = slowPhase,
                palette = p
            )
        }
        if (showFluidTrails) {
            drawBiochemicalFluidLayer(
                width = w,
                height = h,
                tiles = world.tiles,
                biosphere = world.biosphere,
                project = ::project,
                scale = baseTileSpan,
                pulse = pulse,
                slowPhase = slowPhase,
                palette = p,
                fluidCache = fluidCache
            )
            drawOrganicMutationTrails(
                world = world,
                project = ::project,
                scale = baseTileSpan,
                pulse = pulse,
                tickPulse = tickPulseAnim.value,
                palette = p
            )
        }
        if (showFauna) {
            drawLivingFaunaAndWildlife(
                biosphere = world.biosphere,
                project = ::project,
                scale = baseTileSpan,
                pulse = pulse,
                slowPhase = slowPhase,
                palette = p
            )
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

        // 4. Spatial IPC Message Arcs + Traveling Glowing Data Packets (SYNAPSE emitter layer)
        if (EmitterLayer.SYNAPSE in enabledEmitters) {
            val activeMsgs = world.recentMessages.filter { it.ttlTicks > 0 }.take(6)
            activeMsgs.forEachIndexed { idx, msg ->
                val src = project(msg.origin.x, msg.origin.y + 0.48f, msg.origin.z)
                val phase = (pulse + idx * 0.19f) % 1f
                val waveR = baseTileSpan * (0.55f + phase * 2.15f)
                val arcColor = if (msg.sourceIsGemini) p.auroraAccent else p.primary
                drawCircle(
                    color = arcColor.copy(alpha = (1f - phase) * 0.46f),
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
                if (enableHoloGlow) {
                    drawHolographicLinkGlow(
                        path = arcPath,
                        colorA = arcColor,
                        colorB = if (msg.sourceIsGemini) p.primary else p.secondary,
                        start = src,
                        end = dst,
                        emphasized = msg.sourceIsGemini
                    )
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
                // Bioluminescent synaptic comet tail
                for (tail in 1..3) {
                    val tf = (phase - tail * 0.045f + 1f) % 1f
                    val tp = quadPoint(src, mid, dst, tf)
                    drawCircle(
                        color = arcColor.copy(alpha = (0.48f - tail * 0.12f).coerceAtLeast(0.08f)),
                        radius = (baseTileSpan * (0.09f - tail * 0.016f)).coerceAtLeast(1.8f),
                        center = tp
                    )
                }
                drawCircle(color = arcColor.copy(alpha = 0.48f), radius = (baseTileSpan * 0.16f).coerceAtLeast(5.2f), center = pktPos)
                drawCircle(color = Color.White, radius = (baseTileSpan * 0.065f).coerceAtLeast(2.4f), center = pktPos)
            }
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

        // 5b. Bioluminescent Multi-Agent Energy Flow Emitters + Ambient Rising Spores
        val burstProgressVal = burstAnim.value
        val cascadeActive = burstOrigin?.cascadeAll == true && burstProgressVal > 0.01f && burstProgressVal < 0.99f
        val cascadeBoost = if (cascadeActive) 1f + (1f - burstProgressVal) * 1.15f else 1f
        if (EmitterLayer.FLOW in enabledEmitters) {
            drawBioluminescentFlowEmitters(
                world = world,
                selectedAgentId = if (selectedType == SelectionTargetType.AGENT) selectedId else null,
                project = ::project,
                scale = baseTileSpan,
                pulse = pulse,
                slowPhase = slowPhase,
                cascadeBoost = cascadeBoost,
                killSwitchActive = killSwitchActive,
                isReplaying = isReplaying,
                palette = p
            )
        }
        if (EmitterLayer.SPORES in enabledEmitters) {
            drawBioluminescentAmbientSpores(
                world = world,
                project = ::project,
                scale = baseTileSpan,
                pulse = pulse,
                slowPhase = slowPhase,
                killSwitchActive = killSwitchActive,
                isReplaying = isReplaying,
                palette = p
            )
        }

        // 5c. Automated Hierarchical Subnetwork Clustering Layer
        if (showClusters) {
            drawHierarchicalClusters(
                topology = hierarchicalTopology,
                agentsById = world.agents.associateBy { it.agentId },
                project = ::project,
                scale = baseTileSpan,
                pulse = pulse,
                slowPhase = slowPhase,
                enableHoloGlow = enableHoloGlow,
                palette = p,
                badgePaint = clusterBadgePaint
            )
        }

        // 5d. Non-Local Quantum Entanglement Wormholes (ER=EPR Bridges)
        if (showWormholes && quantumWormholes.isNotEmpty()) {
            drawQuantumWormholeLinks(
                links = quantumWormholes,
                selectedLinkId = selectedWormholeId,
                project = ::project,
                scale = baseTileSpan,
                pulse = pulse,
                slowPhase = slowPhase,
                enableHoloGlow = enableHoloGlow,
                palette = p,
                badgePaint = clusterBadgePaint
            )
        }

        // 6. Render Embodied Agent Avatars + Orbiting Cognitive Nodes + Live Gemini Thought Bubbles
        val sortedAgents = world.agents.sortedBy { depthOf(it.position.x, it.position.z) }
        val newestTraceId = cognitionTraces.firstOrNull()?.traceId
        val focusedAgent = if (selectedType == SelectionTargetType.AGENT) {
            world.agents.firstOrNull { it.agentId == selectedId }
        } else null
        val focalDepth = if (focusedAgent != null) {
            depthOf(focusedAgent.position.x, focusedAgent.position.z)
        } else 0f
        val activeMsgCountByAgent = mutableMapOf<String, Int>()
        world.recentMessages.forEach { msg ->
            if (msg.ttlTicks > 0) {
                activeMsgCountByAgent[msg.senderId] = (activeMsgCountByAgent[msg.senderId] ?: 0) + 1
                msg.recipientId?.let { rid ->
                    activeMsgCountByAgent[rid] = (activeMsgCountByAgent[rid] ?: 0) + 1
                }
            }
        }
        val activeBindingsCountByAgent = mutableMapOf<String, Int>()
        val bindingPacketsByAgent = mutableMapOf<String, Int>()
        protocolBindings.forEach { b ->
            if (b.enabled) {
                activeBindingsCountByAgent[b.sourceNodeId] = (activeBindingsCountByAgent[b.sourceNodeId] ?: 0) + 1
                activeBindingsCountByAgent[b.targetNodeId] = (activeBindingsCountByAgent[b.targetNodeId] ?: 0) + 1
                bindingPacketsByAgent[b.sourceNodeId] = (bindingPacketsByAgent[b.sourceNodeId] ?: 0) + b.packetsSent
                bindingPacketsByAgent[b.targetNodeId] = (bindingPacketsByAgent[b.targetNodeId] ?: 0) + b.packetsSent
            }
        }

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

            val agentDofBlur = if (enableDof && !isSelected) {
                computeDofBlurFactor(
                    entityDepth = depthOf(agent.position.x, agent.position.z),
                    focalDepth = focalDepth
                )
            } else 0f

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
                palette = p,
                enableHoloGlow = enableHoloGlow,
                dofBlur = agentDofBlur,
                holoCache = holoCache
            )

            // 6b. Real-Time Multi-Agent Node Metrics Overlay (CPU %, Packet Throughput, Energy Consumption)
            if (showMetricsOverlay && (zoom >= 0.72f || isSelected)) {
                val groundPt = project(agent.position.x, agent.position.y, agent.position.z)
                val isRunning = agent.lifecycle == AgentLifecycleState.RUNNING && !killSwitchActive
                val isStreaming = isThinking || agentTrace?.status == CognitionTraceStatus.STREAMING
                val distToTarget = hypot(agent.targetPosition.x - agent.position.x, agent.targetPosition.z - agent.position.z)
                val tokenRatio = if (agent.tokenBudget > 0) {
                    (agent.tokensUsed.toFloat() / agent.tokenBudget.toFloat()).coerceIn(0f, 1f)
                } else 0f
                val activeBuild = activeConstructionMuts.any { it.actorAgentId == agent.agentId }
                val wave = sin(pulse * 2f * PI.toFloat() + agent.codename.hashCode()) * 0.5f + 0.5f

                val cpuPercent = if (!isRunning) {
                    if (agent.lifecycle == AgentLifecycleState.QUARANTINED) 6 else 0
                } else {
                    val base = 18f + tokenRatio * 34f + (distToTarget.coerceAtMost(3f) / 3f) * 18f
                    val capLoad = agent.capabilities.size * 2.8f
                    val boost = (if (isStreaming) 24f else 0f) + (if (activeBuild) 14f else 0f)
                    (base + capLoad + boost + wave * 5.5f).coerceIn(4f, 99f).roundToInt()
                }

                val liveMsgs = activeMsgCountByAgent[agent.agentId] ?: 0
                val boundLinks = activeBindingsCountByAgent[agent.agentId] ?: 0
                val totalBoundPkts = bindingPacketsByAgent[agent.agentId] ?: 0
                val pktPerSec = if (!isRunning) {
                    0f
                } else {
                    (liveMsgs * 3.4f + boundLinks * 2.1f + (totalBoundPkts.coerceAtMost(40) * 0.18f) + (if (isStreaming) 8.5f else 0f) + wave * 1.4f)
                        .coerceIn(0.4f, 99.9f)
                }

                val energyDrawPerTick = if (!isRunning) {
                    if (agent.lifecycle == AgentLifecycleState.HIBERNATING) 0.4f else 0f
                } else {
                    val moveDraw = distToTarget.coerceAtMost(3f) * 0.9f
                    val capDraw = agent.capabilities.size * 0.42f
                    val computeDraw = (if (isStreaming) 2.6f else 0f) + (if (activeBuild) 1.8f else 0f)
                    val entropyFactor = (world.metrics.entropy / 100f) * 1.2f
                    (1.1f + moveDraw + capDraw + computeDraw + entropyFactor + wave * 0.35f).coerceIn(0.5f, 18.0f)
                }

                drawAgentMetricsOverlay(
                    anchorTop = Offset(groundPt.x, groundPt.y + (baseTileSpan * 0.24f).coerceAtLeast(10f)),
                    canvasWidth = w,
                    canvasHeight = h,
                    cpuPercent = cpuPercent,
                    pktPerSec = pktPerSec,
                    energyDraw = energyDrawPerTick,
                    accent = when {
                        killSwitchActive || agent.refusingChanneling -> p.error
                        isStreaming -> p.auroraAccent
                        else -> roleColor(agent.role, p)
                    },
                    isSelected = isSelected,
                    palette = p,
                    labelPaint = metricLabelPaint,
                    valuePaint = metricValuePaint
                )
            }
        }

        // 7. Interactive Tap / Cascade-Pulse Shockwave & Bioluminescent Spark Emitter Bursts
        val origin = burstOrigin
        if (origin != null && burstProgressVal > 0.005f && burstProgressVal < 0.995f) {
            val anchor = project(origin.wx, origin.wy, origin.wz)
            drawInteractiveBurstLayer(
                center = anchor,
                progress = burstProgressVal,
                epoch = burstEpoch,
                scale = baseTileSpan,
                primaryColor = if (killSwitchActive) p.error else origin.color,
                secondaryColor = if (isReplaying) p.tertiary else p.primary,
                cascadeAll = origin.cascadeAll
            )
        }

        // 8. Volumetric Clouds & Depth-of-Field Post-Processing
        drawVolumetricClouds(
            width = w,
            height = h,
            slowPhase = slowPhase,
            realism = realismSnapshot,
            palette = p
        )
        if (showCosmos) {
            drawCosmicMacroEventEffects(
                width = w,
                height = h,
                universe = world.universe,
                pulse = pulse,
                slowPhase = slowPhase,
                palette = p
            )
        }
        if (enableDof) {
            drawDofPostProcess(
                width = w,
                height = h,
                zoom = zoom,
                slowPhase = slowPhase,
                pulse = pulse,
                palette = p
            )
        }
        // 9. Customizable Bioluminescent Color Grading & Neon Reactive Particle Filters
        drawBioluminescentGradeAndParticles(
            width = w,
            height = h,
            world = world,
            config = filterConfig,
            pulse = pulse,
            slowPhase = slowPhase,
            tickPulse = tickPulseAnim.value
        )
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
    palette: AgentOsPalette,
    realism: WorldRealismSnapshot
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

    // Progressive terrain strata, specular elevation bevels, caustics & grass tufts
    drawTerrainRealismDetails(
        tile = tile,
        t00 = t00,
        t10 = t10,
        t11 = t11,
        t01 = t01,
        b01 = b01,
        b11 = b11,
        b10 = b10,
        topY = topY,
        project = project,
        pulse = pulse,
        realism = realism,
        palette = palette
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
    palette: AgentOsPalette,
    realism: WorldRealismSnapshot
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

    // Progressive directional cast shadow, lit architectural tiers, geodesic ribs & specular glints
    drawStructureRealismOverlay(
        structure = structure,
        base = base,
        scale = scale,
        lvlHeight = lvlHeight,
        pulse = pulse,
        realism = realism,
        palette = palette
    )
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
    palette: AgentOsPalette,
    enableHoloGlow: Boolean = true,
    dofBlur: Float = 0f,
    holoCache: Any? = null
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

    drawLine(color = color.copy(alpha = (0.60f - dofBlur * 0.22f).coerceAtLeast(0.24f)), start = ground, end = head, strokeWidth = 2.0f)
    if (enableHoloGlow) {
        drawHolographicNodeGlow(
            center = head,
            baseRadius = (scale * 0.28f).coerceAtLeast(9f),
            pulse = pulse,
            slowPhase = slowPhase,
            dofBlur = dofBlur,
            primaryColor = color,
            secondaryColor = if (isLiveStreaming) palette.auroraAccent else palette.primary,
            tertiaryColor = palette.tertiary,
            holoCache = holoCache
        )
    } else {
        drawCircle(color = color.copy(alpha = 0.42f), radius = (scale * 0.29f).coerceAtLeast(9f), center = head)
    }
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

private fun DrawScope.drawAgentMetricsOverlay(
    anchorTop: Offset,
    canvasWidth: Float,
    canvasHeight: Float,
    cpuPercent: Int,
    pktPerSec: Float,
    energyDraw: Float,
    accent: Color,
    isSelected: Boolean,
    palette: AgentOsPalette,
    labelPaint: Paint,
    valuePaint: Paint
) {
    val cardW = if (isSelected) 152f else 136f
    val rowH = 19f
    val padX = 10f
    val padY = 8f
    val cardH = padY * 2f + rowH * 3f

    val left = (anchorTop.x - cardW * 0.5f).coerceIn(12f, (canvasWidth - cardW - 12f).coerceAtLeast(12f))
    val top = (anchorTop.y + 8f).coerceIn(80f, (canvasHeight - cardH - 140f).coerceAtLeast(80f))

    // Hairline tether connecting avatar ground anchor to metrics HUD card
    val cardAnchorX = (left + cardW * 0.5f).coerceIn(left + 12f, left + cardW - 12f)
    if (top > anchorTop.y - 4f) {
        drawLine(
            color = accent.copy(alpha = if (isSelected) 0.72f else 0.42f),
            start = anchorTop,
            end = Offset(cardAnchorX, top),
            strokeWidth = 1.2f
        )
        drawCircle(color = accent, radius = 2.6f, center = Offset(cardAnchorX, top))
    }

    // Translucent frosted deep-indigo card backing + specular border
    drawRoundRect(
        color = palette.surfaceOverlay.copy(alpha = if (isSelected) 0.92f else 0.80f),
        topLeft = Offset(left, top),
        size = Size(cardW, cardH),
        cornerRadius = CornerRadius(10f, 10f)
    )
    drawRoundRect(
        brush = Brush.horizontalGradient(
            colors = listOf(
                accent.copy(alpha = if (isSelected) 0.92f else 0.62f),
                palette.borderSpecEnd.copy(alpha = if (isSelected) 0.75f else 0.35f)
            ),
            startX = left,
            endX = left + cardW
        ),
        topLeft = Offset(left, top),
        size = Size(cardW, cardH),
        cornerRadius = CornerRadius(10f, 10f),
        style = Stroke(width = if (isSelected) 1.8f else 1.1f)
    )

    data class MetricRow(val key: String, val valueText: String, val fraction: Float, val tint: Color)

    val cpuColor = when {
        cpuPercent >= 80 -> palette.error
        cpuPercent >= 55 -> palette.tertiary
        else -> palette.primary
    }
    val pktColor = palette.auroraAccent
    val pwrColor = when {
        energyDraw >= 7.0f -> palette.error
        energyDraw >= 4.0f -> palette.tertiary
        else -> palette.secondary
    }

    val rows = listOf(
        MetricRow("CPU", "$cpuPercent%", (cpuPercent / 100f).coerceIn(0f, 1f), cpuColor),
        MetricRow("PKT", "${"%.1f".format(pktPerSec)}/s", (pktPerSec / 30f).coerceIn(0f, 1f), pktColor),
        MetricRow("PWR", "${"%.1f".format(energyDraw)}u", (energyDraw / 10f).coerceIn(0f, 1f), pwrColor)
    )

    rows.forEachIndexed { idx, row ->
        val ry = top + padY + idx * rowH
        val baseline = ry + 11.5f
        labelPaint.color = palette.textMuted.toArgb()
        valuePaint.color = row.tint.toArgb()
        drawContext.canvas.nativeCanvas.drawText(row.key, left + padX, baseline, labelPaint)
        drawContext.canvas.nativeCanvas.drawText(row.valueText, left + cardW - padX, baseline, valuePaint)

        // Micro utilization bar directly under each row text
        val barLeft = left + padX
        val barRight = left + cardW - padX
        val barY = ry + 15.5f
        drawLine(
            color = palette.gridLine.copy(alpha = 0.45f),
            start = Offset(barLeft, barY),
            end = Offset(barRight, barY),
            strokeWidth = 2.4f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = row.tint.copy(alpha = 0.92f),
            start = Offset(barLeft, barY),
            end = Offset(barLeft + (barRight - barLeft) * row.fraction.coerceAtLeast(0.04f), barY),
            strokeWidth = 2.4f,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawBioluminescentFlowEmitters(
    world: WorldState,
    selectedAgentId: String?,
    project: (Float, Float, Float) -> Offset,
    scale: Float,
    pulse: Float,
    slowPhase: Float,
    cascadeBoost: Float,
    killSwitchActive: Boolean,
    isReplaying: Boolean,
    palette: AgentOsPalette
) {
    val running = world.agents.filter { it.lifecycle == AgentLifecycleState.RUNNING }
    if (running.isEmpty()) return

    val commons = world.meridian.nodes.firstOrNull { it.nodeId == MeridianNodeId.COMMONS }
    val commonsElev = commons?.let { cn ->
        world.tiles.firstOrNull { it.gx == cn.nodeId.gx && it.gz == cn.nodeId.gz }?.elevation ?: 0.5f
    } ?: 0.5f
    val commonsAnchor = commons?.let { project(it.nodeId.gx.toFloat(), commonsElev + 1.05f, it.nodeId.gz.toFloat()) }

    fun emitCometFilament(
        start: Offset,
        end: Offset,
        arcLift: Float,
        tint: Color,
        secondaryTint: Color,
        phaseOffset: Float,
        emphasized: Boolean,
        packetCount: Int
    ) {
        val mid = Offset(
            x = (start.x + end.x) * 0.5f,
            y = minOf(start.y, end.y) - arcLift
        )
        val path = Path().apply {
            moveTo(start.x, start.y)
            quadraticTo(mid.x, mid.y, end.x, end.y)
        }
        val baseAlpha = (if (emphasized) 0.52f else 0.22f) * cascadeBoost.coerceAtMost(1.6f)
        // Outer luminous ribbon halo
        drawPath(
            path = path,
            color = tint.copy(alpha = (baseAlpha * 0.42f).coerceAtMost(0.55f)),
            style = Stroke(width = (if (emphasized) 6.5f else 3.8f) * cascadeBoost.coerceAtMost(1.4f), cap = StrokeCap.Round)
        )
        // Inner core energy filament
        drawPath(
            path = path,
            brush = Brush.linearGradient(
                colors = listOf(tint.copy(alpha = baseAlpha.coerceAtMost(0.85f)), secondaryTint.copy(alpha = baseAlpha.coerceAtMost(0.85f))),
                start = start,
                end = end
            ),
            style = Stroke(
                width = if (emphasized) 2.2f else 1.25f,
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), -(pulse * 48f + phaseOffset * 32f))
            )
        )

        // Multi-harmonic bioluminescent comet particles with fading trails
        for (pkt in 0 until packetCount) {
            val t = (pulse + phaseOffset + pkt.toFloat() / packetCount) % 1f
            val pt = quadPoint(start, mid, end, t)
            for (tail in 1..3) {
                val tf = (t - tail * 0.042f + 1f) % 1f
                val tp = quadPoint(start, mid, end, tf)
                drawCircle(
                    color = tint.copy(alpha = ((0.52f - tail * 0.13f) * cascadeBoost).coerceIn(0.06f, 0.7f)),
                    radius = (scale * (if (emphasized) 0.095f else 0.065f) * (1f - tail * 0.18f)).coerceAtLeast(1.4f),
                    center = tp
                )
            }
            val bloomR = (scale * (if (emphasized) 0.19f else 0.13f) * cascadeBoost.coerceAtMost(1.45f)).coerceAtLeast(4.5f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(tint.copy(alpha = 0.65f), Color.Transparent),
                    center = pt,
                    radius = bloomR
                ),
                radius = bloomR,
                center = pt
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.94f),
                radius = (scale * (if (emphasized) 0.068f else 0.048f)).coerceAtLeast(1.9f),
                center = pt
            )
        }
    }

    // Layer A1: Multi-agent proximity bioluminescent energy bridges
    val maxPairDist = 5.4f
    for (i in running.indices) {
        val a = running[i]
        for (j in i + 1 until running.size) {
            val b = running[j]
            val dist = hypot(a.position.x - b.position.x, a.position.z - b.position.z)
            val isLinkedToSelected = a.agentId == selectedAgentId || b.agentId == selectedAgentId
            if (dist <= maxPairDist || isLinkedToSelected) {
                val start = project(a.position.x, a.position.y + 0.42f, a.position.z)
                val end = project(b.position.x, b.position.y + 0.42f, b.position.z)
                val tintA = when {
                    killSwitchActive -> palette.error
                    isReplaying -> palette.tertiary
                    else -> roleColor(a.role, palette)
                }
                val tintB = when {
                    killSwitchActive -> palette.tertiary
                    isReplaying -> palette.primary
                    else -> roleColor(b.role, palette)
                }
                val lift = scale * (0.65f + (dist * 0.14f).coerceAtMost(0.95f)) + sin(slowPhase * 2f * PI.toFloat() + i + j) * 4f
                emitCometFilament(
                    start = start,
                    end = end,
                    arcLift = lift,
                    tint = tintA,
                    secondaryTint = tintB,
                    phaseOffset = (i * 0.27f + j * 0.13f) % 1f,
                    emphasized = isLinkedToSelected,
                    packetCount = if (isLinkedToSelected || cascadeBoost > 1.2f) 3 else 2
                )
            }
        }
    }

    // Layer A2: Meridian Commons → Agent nourishment streams
    if (commonsAnchor != null) {
        running.forEachIndexed { idx, agent ->
            val emphasized = agent.agentId == selectedAgentId
            val target = project(agent.position.x, agent.position.y + 0.46f, agent.position.z)
            val streamColor = when {
                killSwitchActive -> palette.error
                isReplaying -> palette.tertiary
                else -> palette.secondary
            }
            emitCometFilament(
                start = commonsAnchor,
                end = target,
                arcLift = scale * (0.9f + (idx % 2) * 0.28f),
                tint = streamColor,
                secondaryTint = roleColor(agent.role, palette),
                phaseOffset = (idx * 0.19f + 0.1f) % 1f,
                emphasized = emphasized,
                packetCount = if (emphasized) 2 else 1
            )
        }
    }
}

private fun DrawScope.drawBioluminescentAmbientSpores(
    world: WorldState,
    project: (Float, Float, Float) -> Offset,
    scale: Float,
    pulse: Float,
    slowPhase: Float,
    killSwitchActive: Boolean,
    isReplaying: Boolean,
    palette: AgentOsPalette
) {
    // Rising helical biosphere spores from fertile tiles, active structures, and running agents
    val fertileTiles = world.tiles.filter {
        it.biome == TileBiome.CRYSTAL_VEIN || it.biome == TileBiome.MEADOW || it.floraDensity >= 0.48f
    }
    fertileTiles.take(14).forEachIndexed { idx, tile ->
        val life = (slowPhase * 1.4f + idx * 0.17f) % 1f
        val fade = sin(life * PI.toFloat()).coerceIn(0f, 1f)
        val swirl = (life * 2f * PI.toFloat()) + idx * 1.1f
        val wx = tile.gx + cos(swirl) * 0.18f
        val wz = tile.gz + sin(swirl) * 0.18f
        val wy = tile.elevation + 0.15f + life * 1.65f
        val pt = project(wx, wy, wz)
        val sporeColor = when {
            killSwitchActive -> palette.error
            isReplaying -> palette.tertiary
            tile.biome == TileBiome.CRYSTAL_VEIN -> palette.auroraAccent
            idx % 3 == 0 -> palette.primary
            else -> palette.secondary
        }
        val haloR = (scale * 0.13f * (0.55f + fade * 0.55f)).coerceAtLeast(3.5f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(sporeColor.copy(alpha = fade * 0.55f), Color.Transparent),
                center = pt,
                radius = haloR
            ),
            radius = haloR,
            center = pt
        )
        drawCircle(
            color = Color.White.copy(alpha = fade * 0.78f),
            radius = (scale * 0.032f).coerceAtLeast(1.3f),
            center = pt
        )
    }

    // Active agent aura wisps drifting upward smoothly
    world.agents.filter { it.lifecycle == AgentLifecycleState.RUNNING }.forEachIndexed { idx, agent ->
        for (m in 0 until 2) {
            val life = (pulse * 0.9f + idx * 0.23f + m * 0.5f) % 1f
            val fade = sin(life * PI.toFloat()).coerceIn(0f, 1f)
            val ang = life * 4f * PI.toFloat() + idx + m * PI.toFloat()
            val pt = project(
                agent.position.x + cos(ang) * 0.22f,
                agent.position.y + 0.2f + life * 1.25f,
                agent.position.z + sin(ang) * 0.22f
            )
            val tint = if (killSwitchActive) palette.error else roleColor(agent.role, palette)
            drawCircle(
                color = tint.copy(alpha = fade * 0.52f),
                radius = (scale * 0.055f).coerceAtLeast(2.0f),
                center = pt
            )
            drawCircle(
                color = Color.White.copy(alpha = fade * 0.8f),
                radius = (scale * 0.025f).coerceAtLeast(1.1f),
                center = pt
            )
        }
    }
}

private fun DrawScope.drawInteractiveBurstLayer(
    center: Offset,
    progress: Float,
    epoch: Int,
    scale: Float,
    primaryColor: Color,
    secondaryColor: Color,
    cascadeAll: Boolean
) {
    val fade = (1f - progress).coerceIn(0f, 1f)
    val maxRing = scale * (if (cascadeAll) 4.4f else 2.5f)

    // Dual staggered expanding bioluminescent shockwave rings
    drawCircle(
        color = primaryColor.copy(alpha = fade * 0.72f),
        radius = scale * 0.3f + maxRing * progress,
        center = center,
        style = Stroke(width = (3.4f * fade + 1.0f))
    )
    if (progress > 0.14f) {
        val p2 = ((progress - 0.14f) / 0.86f).coerceIn(0f, 1f)
        val f2 = 1f - p2
        drawCircle(
            color = secondaryColor.copy(alpha = f2 * 0.58f),
            radius = scale * 0.2f + maxRing * 0.88f * p2,
            center = center,
            style = Stroke(width = (2.4f * f2 + 0.8f))
        )
    }

    // Radial velocity-streaked glowing sparks
    val sparkCount = if (cascadeAll) 16 else 10
    val seed = (epoch * 0.73f) % (2f * PI.toFloat())
    for (i in 0 until sparkCount) {
        val angle = seed + (i.toFloat() / sparkCount) * 2f * PI.toFloat() + sin((i + epoch) * 1.9f) * 0.18f
        val speedFactor = 0.68f + ((i * 37) % 10) * 0.055f
        val dist = maxRing * 0.92f * progress * speedFactor
        val tailDist = (dist - scale * 0.42f * fade).coerceAtLeast(0f)
        val head = Offset(center.x + cos(angle) * dist, center.y + sin(angle) * dist * 0.72f)
        val tail = Offset(center.x + cos(angle) * tailDist, center.y + sin(angle) * tailDist * 0.72f)
        val sparkTint = if (i % 2 == 0) primaryColor else secondaryColor
        drawLine(
            color = sparkTint.copy(alpha = fade * 0.86f),
            start = tail,
            end = head,
            strokeWidth = (2.8f * fade + 0.8f),
            cap = StrokeCap.Round
        )
        drawCircle(
            color = sparkTint.copy(alpha = fade * 0.42f),
            radius = (5.5f * fade + 1.5f),
            center = head
        )
        drawCircle(
            color = Color.White.copy(alpha = fade * 0.95f),
            radius = (2.2f * fade + 0.6f),
            center = head
        )
    }
}


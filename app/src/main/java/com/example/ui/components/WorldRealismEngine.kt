package com.example.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.model.StructureType
import com.example.model.TileBiome
import com.example.model.WorldState
import com.example.model.WorldStructure
import com.example.model.WorldTile
import com.example.ui.theme.AgentOsPalette
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

enum class RealismPhase(
    val index: Int,
    val shortCode: String,
    val label: String,
    val minRatio: Float
) {
    PROTO_GRID(0, "P0", "Proto-Grid", 0.00f),
    TECTONIC_RELIEF(1, "P1", "Tectonic Relief", 0.20f),
    LIVING_BIOSPHERE(2, "P2", "Living Biosphere", 0.40f),
    ARCHITECTURAL_DEPTH(3, "P3", "Architectural Depth", 0.60f),
    ATMOSPHERIC_OPTICS(4, "P4", "Atmospheric Optics", 0.80f),
    PURE_ONE_TO_ONE(5, "P5", "Pure 1:1 Realism", 0.95f)
}

data class WorldRealismSnapshot(
    val realismRatio: Float, // 0f..1f
    val phase: RealismPhase,
    val terrainDetail: Float,
    val bioDetail: Float,
    val archDetail: Float,
    val atmosphereDetail: Float,
    val specularDetail: Float,
    val percent: Int
)

/**
 * Computes the world's continuous evolutionary realism score (0.0 -> 1.0 = Pure 1:1 World Realism)
 * from real simulation progress: elapsed ticks, structure count/levels, flora density,
 * ecosystem health, and evolution epochs.
 */
fun computeWorldRealism(
    world: WorldState,
    manualBoostOffset: Float = 0f
): WorldRealismSnapshot {
    val tickFactor = (world.tick / 90f).coerceIn(0f, 1f)
    val buildCountFactor = ((world.structures.size - 4).coerceAtLeast(0) / 28f).coerceIn(0f, 1f)
    val totalLevels = world.structures.sumOf { it.level }
    val levelFactor = ((totalLevels - 6).coerceAtLeast(0) / 48f).coerceIn(0f, 1f)
    val avgFlora = if (world.tiles.isNotEmpty()) {
        world.tiles.map { it.floraDensity }.average().toFloat()
    } else 0f
    val floraFactor = ((avgFlora - 0.25f) / 0.65f).coerceIn(0f, 1f)
    val healthFactor = (world.metrics.healthIndex / 100f).coerceIn(0f, 1f)
    val epochFactor = ((world.epoch - 1).coerceAtLeast(0) / 6f).coerceIn(0f, 1f)

    // Smooth monotonic-feeling growth blend starting around ~14% so initial frame already has form
    val natural = (0.14f +
        tickFactor * 0.38f +
        buildCountFactor * 0.22f +
        levelFactor * 0.14f +
        floraFactor * 0.08f +
        healthFactor * 0.05f +
        epochFactor * 0.07f
        ).coerceIn(0f, 1f)

    val ratio = (natural + manualBoostOffset).coerceIn(0f, 1f)
    val phase = RealismPhase.entries.lastOrNull { ratio >= it.minRatio } ?: RealismPhase.PROTO_GRID

    fun ramp(start: Float, end: Float): Float = ((ratio - start) / (end - start)).coerceIn(0f, 1f)

    return WorldRealismSnapshot(
        realismRatio = ratio,
        phase = phase,
        terrainDetail = ramp(0.05f, 0.45f),
        bioDetail = ramp(0.25f, 0.70f),
        archDetail = ramp(0.45f, 0.85f),
        atmosphereDetail = ramp(0.65f, 0.96f),
        specularDetail = ramp(0.80f, 1.00f),
        percent = (ratio * 100f).roundToInt()
    )
}

/**
 * Renders planetary horizon arc, volumetric sun disk, crepuscular god-rays, and warm
 * atmospheric scattering that progressively emerge from Phase 3 -> Pure 1:1 Realism.
 */
fun DrawScope.drawPlanetaryHorizonAtmosphere(
    width: Float,
    height: Float,
    slowPhase: Float,
    pulse: Float,
    realism: WorldRealismSnapshot,
    palette: AgentOsPalette
) {
    val atmo = realism.atmosphereDetail
    if (atmo <= 0.02f) return

    // Directional solar zenith source (top-right horizon angle)
    val sunX = width * (0.76f + sin(slowPhase * 2f * PI.toFloat()) * 0.04f)
    val sunY = height * (0.16f + cos(slowPhase * 2f * PI.toFloat()) * 0.015f)

    // Wide atmospheric scattering wash
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                palette.tertiary.copy(alpha = 0.24f * atmo),
                palette.primary.copy(alpha = 0.14f * atmo),
                palette.auroraGlowPrimary.copy(alpha = 0.08f * atmo),
                Color.Transparent
            ),
            center = Offset(sunX, sunY),
            radius = maxOf(width, height) * 0.72f
        ),
        radius = maxOf(width, height) * 0.72f,
        center = Offset(sunX, sunY)
    )

    // Volumetric crepuscular sun god-rays sweeping softly across the living island
    val rayCount = 6
    for (i in 0 until rayCount) {
        val baseAngle = 1.95f + i * 0.18f + sin(slowPhase * 2f * PI.toFloat() + i * 0.7f) * 0.04f
        val spread = 0.055f + (i % 2) * 0.02f
        val len = maxOf(width, height) * 1.15f
        val p1 = Offset(sunX + cos(baseAngle - spread) * len, sunY + sin(baseAngle - spread) * len)
        val p2 = Offset(sunX + cos(baseAngle + spread) * len, sunY + sin(baseAngle + spread) * len)
        val rayPath = Path().apply {
            moveTo(sunX, sunY)
            lineTo(p1.x, p1.y)
            lineTo(p2.x, p2.y)
            close()
        }
        val shimmer = 0.65f + 0.35f * sin(pulse * 2f * PI.toFloat() + i * 1.3f)
        drawPath(
            path = rayPath,
            brush = Brush.linearGradient(
                colors = listOf(
                    palette.tertiary.copy(alpha = 0.075f * atmo * shimmer),
                    palette.primary.copy(alpha = 0.03f * atmo),
                    Color.Transparent
                ),
                start = Offset(sunX, sunY),
                end = Offset((p1.x + p2.x) * 0.5f, (p1.y + p2.y) * 0.5f)
            )
        )
    }

    // Crisp sun core & lens flare halo at high realism
    if (realism.specularDetail > 0.05f) {
        val s = realism.specularDetail
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.85f * s), palette.tertiary.copy(alpha = 0.35f * s), Color.Transparent),
                center = Offset(sunX, sunY),
                radius = 52f * s + 16f
            ),
            radius = 52f * s + 16f,
            center = Offset(sunX, sunY)
        )
        drawCircle(color = Color.White.copy(alpha = 0.92f * s), radius = 10f * s + 3f, center = Offset(sunX, sunY))

        // Curved planetary atmosphere limb across upper horizon
        val limbW = width * 1.65f
        val limbH = height * 0.62f
        drawOval(
            color = palette.primary.copy(alpha = 0.24f * s),
            topLeft = Offset(width * 0.5f - limbW * 0.5f, height * 0.20f),
            size = Size(limbW, limbH),
            style = Stroke(width = 6.5f)
        )
        drawOval(
            color = Color.White.copy(alpha = 0.18f * s),
            topLeft = Offset(width * 0.5f - limbW * 0.5f, height * 0.20f),
            size = Size(limbW, limbH),
            style = Stroke(width = 1.6f)
        )
    }
}

/**
 * Adds sedimentary cliff strata, specular elevation edge bevels, glistening wetland
 * water caustics, and faceted crystal refraction highlights proportional to realism phase.
 */
fun DrawScope.drawTerrainRealismDetails(
    tile: WorldTile,
    t00: Offset,
    t10: Offset,
    t11: Offset,
    t01: Offset,
    b01: Offset,
    b11: Offset,
    b10: Offset,
    topY: Float,
    project: (Float, Float, Float) -> Offset,
    pulse: Float,
    realism: WorldRealismSnapshot,
    palette: AgentOsPalette
) {
    val td = realism.terrainDetail
    if (td <= 0.05f) return

    // Stratified sedimentary cliff rock bands along front faces (Phase 1+)
    val strataCount = if (realism.specularDetail > 0.3f) 3 else 2
    for (s in 1..strataCount) {
        val f = s.toFloat() / (strataCount + 1)
        val ly01 = Offset(t01.x + (b01.x - t01.x) * f, t01.y + (b01.y - t01.y) * f)
        val ly11 = Offset(t11.x + (b11.x - t11.x) * f, t11.y + (b11.y - t11.y) * f)
        val ly10 = Offset(t10.x + (b10.x - t10.x) * f, t10.y + (b10.y - t10.y) * f)
        val strataColor = Color.Black.copy(alpha = 0.18f * td)
        drawLine(strataColor, ly01, ly11, strokeWidth = 1.2f)
        drawLine(strataColor, ly11, ly10, strokeWidth = 1.0f)
    }

    // Directional sun-lit top bevel rim highlight (top-right edge facing sun)
    val bevelAlpha = (0.28f + realism.specularDetail * 0.34f) * td
    drawLine(
        color = Color.White.copy(alpha = bevelAlpha * 0.65f),
        start = t00,
        end = t10,
        strokeWidth = 1.15f
    )
    drawLine(
        color = palette.tertiary.copy(alpha = bevelAlpha * 0.42f),
        start = t10,
        end = t11,
        strokeWidth = 1.0f
    )

    // Biome-specific micro-surface realism (water sun-glint caustics, crystal refraction)
    val center = project(tile.gx.toFloat(), topY, tile.gz.toFloat())
    if (tile.biome == TileBiome.WETLAND && realism.bioDetail > 0.15f) {
        val glint = (0.35f + 0.65f * abs(sin(pulse * 2f * PI.toFloat() + tile.gx * 1.4f + tile.gz * 0.9f))) * realism.bioDetail
        drawLine(
            color = Color.White.copy(alpha = 0.45f * glint),
            start = Offset(center.x - 8f, center.y - 2f),
            end = Offset(center.x + 8f, center.y - 2f),
            strokeWidth = 1.2f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = palette.primary.copy(alpha = 0.35f * glint),
            start = Offset(center.x - 4f, center.y + 3f),
            end = Offset(center.x + 5f, center.y + 3f),
            strokeWidth = 1.0f,
            cap = StrokeCap.Round
        )
    }
    if (tile.biome == TileBiome.MEADOW && realism.bioDetail > 0.45f && tile.floraDensity > 0.55f) {
        // Fine grass/shrub micro-tufts enriching ground texture
        val tuftTint = palette.secondary.copy(alpha = 0.55f * realism.bioDetail)
        drawLine(tuftTint, Offset(center.x - 5f, center.y), Offset(center.x - 6.5f, center.y - 5f), strokeWidth = 1.1f)
        drawLine(tuftTint, Offset(center.x + 4f, center.y + 1f), Offset(center.x + 5.5f, center.y - 4f), strokeWidth = 1.1f)
    }
}

/**
 * Draws lush multi-layered botanical tree canopies & sunlit leaf crowns once the world
 * enters Phase 2 (Living Biosphere) -> Pure 1:1 Realism.
 */
fun DrawScope.drawEnhancedFloraCanopy(
    tile: WorldTile,
    project: (Float, Float, Float) -> Offset,
    scale: Float,
    pulse: Float,
    realism: WorldRealismSnapshot,
    palette: AgentOsPalette
) {
    val bd = realism.bioDetail
    if (bd <= 0.1f) return

    val sway = sin((pulse * 2f * PI.toFloat()) + tile.gx * 0.9f + tile.gz * 0.5f) * (2.5f + bd * 1.6f)
    val base = project(tile.gx + 0.08f, tile.elevation, tile.gz - 0.06f)
    val h = scale * (0.28f + tile.floraDensity * 0.30f) * (0.85f + bd * 0.32f)
    val crownCenter = Offset(base.x + sway, base.y - h)
    val r = (scale * 0.14f * (0.65f + tile.floraDensity * 0.42f)).coerceAtLeast(3.5f)

    // Cast ground foliage shadow opposite sun vector (bottom-left)
    if (realism.archDetail > 0.1f) {
        drawOval(
            color = Color.Black.copy(alpha = 0.28f * realism.archDetail),
            topLeft = Offset(base.x - r * 1.55f, base.y - r * 0.28f),
            size = Size(r * 1.75f, r * 0.62f)
        )
    }
    // Layered shadowed underside + sunlit top canopy puff
    drawCircle(color = Color(0xFF0A332A).copy(alpha = 0.72f * bd), radius = r * 0.92f, center = Offset(crownCenter.x - 1.5f, crownCenter.y + 2.2f))
    drawCircle(color = palette.secondary.copy(alpha = 0.85f), radius = r * 0.76f, center = Offset(crownCenter.x + r * 0.28f, crownCenter.y - r * 0.18f))
    // Golden solar rim highlight on leaf tips at high realism
    if (realism.specularDetail > 0.15f) {
        drawCircle(
            color = palette.tertiary.copy(alpha = 0.52f * realism.specularDetail),
            radius = r * 0.36f,
            center = Offset(crownCenter.x + r * 0.38f, crownCenter.y - r * 0.32f)
        )
    }
}

/**
 * Draws luminous ground transit conduits & elevated sky-bridges linking nearby structures
 * into a cohesive living civilization as architectural realism grows.
 */
fun DrawScope.drawInterStructureTransitLinks(
    structures: List<WorldStructure>,
    tiles: List<WorldTile>,
    project: (Float, Float, Float) -> Offset,
    scale: Float,
    pulse: Float,
    realism: WorldRealismSnapshot,
    palette: AgentOsPalette
) {
    val ad = realism.archDetail
    if (ad <= 0.12f || structures.size < 2) return
    val tileElevMap = tiles.associate { (it.gx to it.gz) to it.elevation }

    for (i in structures.indices) {
        val a = structures[i]
        val elevA = tileElevMap[a.gx to a.gz] ?: 0.5f
        for (j in i + 1 until structures.size) {
            val b = structures[j]
            val dist = hypot((a.gx - b.gx).toFloat(), (a.gz - b.gz).toFloat())
            if (dist <= 3.1f) {
                val elevB = tileElevMap[b.gx to b.gz] ?: 0.5f
                val pA = project(a.gx.toFloat(), elevA + 0.08f, a.gz.toFloat())
                val pB = project(b.gx.toFloat(), elevB + 0.08f, b.gz.toFloat())

                // Ground road / conduit ribbon
                drawLine(
                    color = palette.voidDeep.copy(alpha = 0.55f * ad),
                    start = pA,
                    end = pB,
                    strokeWidth = (scale * 0.12f).coerceAtLeast(3.2f),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = palette.primary.copy(alpha = 0.42f * ad),
                    start = pA,
                    end = pB,
                    strokeWidth = 1.4f,
                    cap = StrokeCap.Round
                )
                // Elevated luminous sky-bridge transit shimmer at high realism
                if (realism.specularDetail > 0.2f && dist <= 2.3f) {
                    val sA = project(a.gx.toFloat(), elevA + 0.42f, a.gz.toFloat())
                    val sB = project(b.gx.toFloat(), elevB + 0.42f, b.gz.toFloat())
                    val mid = Offset((sA.x + sB.x) * 0.5f, minOf(sA.y, sB.y) - scale * 0.18f)
                    val bridge = Path().apply {
                        moveTo(sA.x, sA.y)
                        quadraticTo(mid.x, mid.y, sB.x, sB.y)
                    }
                    drawPath(bridge, color = palette.tertiary.copy(alpha = 0.34f * realism.specularDetail), style = Stroke(width = 1.6f))
                    val t = (pulse + i * 0.21f + j * 0.13f) % 1f
                    val inv = 1f - t
                    val pod = Offset(
                        inv * inv * sA.x + 2f * inv * t * mid.x + t * t * sB.x,
                        inv * inv * sA.y + 2f * inv * t * mid.y + t * t * sB.y
                    )
                    drawCircle(color = Color.White.copy(alpha = 0.9f), radius = 2.0f, center = pod)
                }
            }
        }
    }
}

/**
 * Adds directional cast shadows, multi-tier architectural lit windows, geodesic dome rib
 * lattices, and solar glint highlights on structures from Phase 3 -> Pure 1:1 Realism.
 */
fun DrawScope.drawStructureRealismOverlay(
    structure: WorldStructure,
    base: Offset,
    scale: Float,
    lvlHeight: Float,
    pulse: Float,
    realism: WorldRealismSnapshot,
    palette: AgentOsPalette
) {
    val ad = realism.archDetail
    if (ad <= 0.08f) return

    // Directional sun-cast ground shadow (extending bottom-left opposite sun)
    val shadowW = scale * (0.58f + lvlHeight * 0.18f)
    val shadowH = scale * 0.22f
    drawOval(
        color = Color.Black.copy(alpha = 0.34f * ad),
        topLeft = Offset(base.x - shadowW * 0.85f, base.y - shadowH * 0.35f),
        size = Size(shadowW, shadowH)
    )

    // Multi-tier architectural glowing windows / structural rib detail
    val tiers = structure.level.coerceIn(1, 5)
    when (structure.type) {
        StructureType.STORAGE_VAULT -> {
            for (t in 0 until tiers) {
                val wy = base.y - scale * (0.14f + t * 0.12f)
                val wxL = base.x - scale * 0.16f
                val wxR = base.x + scale * 0.16f
                val litAlpha = (0.55f + 0.35f * sin(pulse * 2f * PI.toFloat() + t + structure.gx)) * ad
                drawLine(palette.tertiary.copy(alpha = litAlpha), Offset(wxL, wy), Offset(wxL + 4f, wy), strokeWidth = 2.0f)
                drawLine(palette.primary.copy(alpha = litAlpha), Offset(wxR - 4f, wy), Offset(wxR, wy), strokeWidth = 2.0f)
            }
        }
        StructureType.BIO_DOME -> {
            val r = scale * (0.36f + (structure.level - 1) * 0.04f)
            val domeCenter = Offset(base.x, base.y - scale * 0.20f * lvlHeight)
            // Geodesic rib arcs + specular glass glint
            drawOval(
                color = Color.White.copy(alpha = 0.26f * ad),
                topLeft = Offset(domeCenter.x - r * 0.45f, domeCenter.y - r),
                size = Size(r * 0.9f, r * 2f),
                style = Stroke(width = 1.0f)
            )
            if (realism.specularDetail > 0.1f) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.68f * realism.specularDetail),
                    radius = r * 0.18f,
                    center = Offset(domeCenter.x + r * 0.32f, domeCenter.y - r * 0.35f)
                )
            }
        }
        StructureType.SOLAR_SPIRE -> {
            // Tiered photovoltaic collector rings scaling with upgrade level
            for (t in 1..tiers) {
                val f = t.toFloat() / (tiers + 1)
                val ry = base.y - scale * lvlHeight * f * 0.85f
                val rw = scale * (0.28f * (1f - f * 0.55f))
                drawLine(
                    color = Color.White.copy(alpha = (0.35f + realism.specularDetail * 0.45f) * ad),
                    start = Offset(base.x - rw, ry),
                    end = Offset(base.x + rw, ry),
                    strokeWidth = 1.3f,
                    cap = StrokeCap.Round
                )
            }
        }
        StructureType.RELAY_TOWER -> {
            // Rotating holographic telemetry dish rings for upgraded towers
            for (t in 1..tiers.coerceAtMost(3)) {
                val ry = base.y - scale * (0.35f + t * 0.24f) * (lvlHeight / (1f + (structure.level - 1) * 0.25f))
                val rw = scale * (0.24f - t * 0.04f)
                drawOval(
                    color = palette.auroraAccent.copy(alpha = 0.52f * ad),
                    topLeft = Offset(base.x - rw, ry - rw * 0.32f),
                    size = Size(rw * 2f, rw * 0.64f),
                    style = Stroke(width = 1.2f)
                )
            }
        }
    }
}

/**
 * Renders soft drifting volumetric cloud wisps & translucent upper-atmosphere mist
 * gliding across the scene from Phase 4 (Atmospheric Optics) -> Pure 1:1 Realism.
 */
fun DrawScope.drawVolumetricClouds(
    width: Float,
    height: Float,
    slowPhase: Float,
    realism: WorldRealismSnapshot,
    palette: AgentOsPalette
) {
    val atmo = realism.atmosphereDetail
    if (atmo <= 0.25f) return

    val cloudAlpha = ((atmo - 0.25f) / 0.75f) * 0.14f
    for (i in 0 until 5) {
        val cx = (((i * 251 + slowPhase * 420f) % (width + 260f)) - 130f)
        val cy = height * (0.14f + (i % 3) * 0.11f)
        val cw = 150f + (i % 2) * 75f
        val ch = 36f + (i % 3) * 14f
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = cloudAlpha * 1.1f),
                    palette.primary.copy(alpha = cloudAlpha * 0.55f),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = cw * 0.62f
            ),
            topLeft = Offset(cx - cw * 0.5f, cy - ch * 0.5f),
            size = Size(cw, ch)
        )
    }
}

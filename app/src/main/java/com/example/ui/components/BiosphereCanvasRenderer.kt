package com.example.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.model.BiosphereState
import com.example.model.BodyPlan
import com.example.model.FaunaEntity
import com.example.model.TileBiome
import com.example.model.TrophicTier
import com.example.model.WorldTile
import com.example.ui.theme.AgentOsPalette
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private fun hslColor(hueDeg: Float, sat: Float = 0.85f, light: Float = 0.62f, alpha: Float = 1f): Color {
    return Color.hsl(
        hue = ((hueDeg % 360f) + 360f) % 360f,
        saturation = sat.coerceIn(0f, 1f),
        lightness = light.coerceIn(0f, 1f),
        alpha = alpha.coerceIn(0f, 1f)
    )
}

/**
 * Draws floating molecular & atomic reorganization fields over reactive biomes:
 * - Amino Acid (AA) golden wisps over Wetlands
 * - Crystal Silicon (Si) UV polymerization sparks over Crystal Veins
 * - Hydrothermal Fe/S embers over Scorched vents
 * - Photosynthetic O2 bubbles rising from lush Meadows
 */
fun DrawScope.drawAtomicChemicalFields(
    tiles: List<WorldTile>,
    biosphere: BiosphereState,
    project: (Float, Float, Float) -> Offset,
    scale: Float,
    pulse: Float,
    slowPhase: Float,
    palette: AgentOsPalette
) {
    val chemIntensity = (0.35f + biosphere.chemistry.complexityIndex / 120f).coerceIn(0.35f, 1.0f)
    tiles.forEach { tile ->
        val show = when (tile.biome) {
            TileBiome.CRYSTAL_VEIN -> true
            TileBiome.SCORCHED -> (tile.gx + tile.gz) % 2 == 0
            TileBiome.WETLAND -> (tile.gx + tile.gz) % 2 == 0
            TileBiome.MEADOW -> tile.floraDensity > 0.68f && (tile.gx + tile.gz) % 3 == 0
            else -> false
        }
        if (!show) return@forEach

        val phase = (pulse + tile.gx * 0.19f + tile.gz * 0.27f) % 1f
        val driftX = sin(slowPhase * 2f * PI.toFloat() + tile.gx * 1.1f) * 0.16f
        val driftZ = cos(slowPhase * 2f * PI.toFloat() + tile.gz * 0.9f) * 0.16f
        val pt = project(tile.gx + driftX, tile.elevation + 0.18f + phase * 0.95f, tile.gz + driftZ)

        when (tile.biome) {
            TileBiome.CRYSTAL_VEIN -> {
                // Orbiting electron / RNA polymerization micro-ring
                val r = (scale * 0.16f).coerceAtLeast(4.5f)
                drawCircle(
                    color = palette.auroraAccent.copy(alpha = 0.28f * chemIntensity * (1f - phase * 0.5f)),
                    radius = r,
                    center = pt,
                    style = Stroke(width = 1.0f)
                )
                val eAng = slowPhase * 4f * PI.toFloat() + tile.gx
                val ex = pt.x + cos(eAng) * r
                val ey = pt.y + sin(eAng) * r * 0.5f
                drawCircle(color = Color.White.copy(alpha = 0.9f * chemIntensity), radius = 1.8f, center = Offset(ex, ey))
            }
            TileBiome.SCORCHED -> {
                // Fe/S chemosynthesis hydrothermal ember
                val emberCol = palette.error.copy(alpha = (1f - phase) * 0.62f * chemIntensity)
                drawCircle(color = emberCol, radius = (scale * 0.06f).coerceAtLeast(2.2f), center = pt)
                drawCircle(color = palette.tertiary.copy(alpha = (1f - phase) * 0.72f), radius = 1.2f, center = pt)
            }
            TileBiome.WETLAND -> {
                // Prebiotic Amino Acid / H2O shimmer bubble
                drawCircle(
                    color = palette.tertiary.copy(alpha = (1f - phase) * 0.42f * chemIntensity),
                    radius = (scale * 0.085f).coerceAtLeast(2.8f),
                    center = pt,
                    style = Stroke(width = 1.1f)
                )
            }
            else -> {
                // O2 photosynthetic bubble
                drawCircle(
                    color = palette.primary.copy(alpha = (1f - phase) * 0.46f * chemIntensity),
                    radius = (scale * 0.062f).coerceAtLeast(2.0f),
                    center = pt
                )
            }
        }
    }
}

/**
 * Renders living, evolving, procedurally articulated fauna & wildlife across all
 * trophic tiers and body plans, plus live symbiosis & predation interaction tethers.
 */
fun DrawScope.drawLivingFaunaAndWildlife(
    biosphere: BiosphereState,
    project: (Float, Float, Float) -> Offset,
    scale: Float,
    pulse: Float,
    slowPhase: Float,
    palette: AgentOsPalette
) {
    if (biosphere.fauna.isEmpty()) return
    val byId = biosphere.fauna.associateBy { it.entityId }

    // 1. Draw active interaction links (predation coral flash / symbiosis aqua tether)
    biosphere.activeLinks.forEach { link ->
        val a = byId[link.fromId] ?: return@forEach
        val b = byId[link.toId] ?: return@forEach
        val pA = project(a.x, a.y + 0.08f, a.z)
        val pB = project(b.x, b.y + 0.08f, b.z)
        val col = if (link.isPredation) palette.error else palette.secondary
        drawLine(
            color = col.copy(alpha = 0.58f),
            start = pA,
            end = pB,
            strokeWidth = if (link.isPredation) 2.2f else 1.2f,
            cap = StrokeCap.Round
        )
    }

    // 2. Depth-naive sorted draw of creatures (aerial on top)
    val sorted = biosphere.fauna.sortedBy { it.tier.rank }
    sorted.forEachIndexed { idx, creature ->
        drawSingleCreature(
            creature = creature,
            idx = idx,
            project = project,
            scale = scale,
            pulse = pulse,
            slowPhase = slowPhase
        )
    }
}

private fun DrawScope.drawSingleCreature(
    creature: FaunaEntity,
    idx: Int,
    project: (Float, Float, Float) -> Offset,
    scale: Float,
    pulse: Float,
    slowPhase: Float
) {
    val pos = project(creature.x, creature.y, creature.z)
    val ground = project(creature.x, (creature.y - (if (creature.bodyPlan == BodyPlan.WINGED) 0.85f else 0.08f)).coerceAtLeast(0.12f), creature.z)
    val bodyCol = hslColor(creature.dominantHueDeg, sat = 0.86f, light = 0.62f, alpha = 0.94f)
    val glowCol = hslColor(creature.dominantHueDeg, sat = 0.95f, light = 0.72f, alpha = 0.34f * creature.genome.bioluminescence)
    val unit = (scale * (0.09f + creature.tier.rank * 0.022f)).coerceIn(3.2f, 13.5f)
    val phase = pulse * 2f * PI.toFloat() + idx * 1.15f

    // Cast ground shadow beneath elevated/aerial wildlife
    drawOval(
        color = Color.Black.copy(alpha = if (creature.bodyPlan == BodyPlan.WINGED) 0.24f else 0.32f),
        topLeft = Offset(ground.x - unit * 0.8f, ground.y - unit * 0.32f),
        size = Size(unit * 1.6f, unit * 0.64f)
    )

    // Bioluminescent aura scaled by genome bioluminescence trait
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(glowCol, Color.Transparent),
            center = pos,
            radius = unit * 2.15f
        ),
        radius = unit * 2.15f,
        center = pos
    )

    // Mutated lineage evolution ring (generation >= 2)
    if (creature.generation >= 2) {
        drawCircle(
            color = Color.White.copy(alpha = 0.26f),
            radius = unit * 1.25f,
            center = pos,
            style = Stroke(width = 0.9f)
        )
    }

    val dirLen = kotlin.math.hypot(creature.vx, creature.vz).coerceAtLeast(0.001f)
    val dx = creature.vx / dirLen
    val dz = creature.vz / dirLen

    when (creature.bodyPlan) {
        BodyPlan.FLAGELLATE -> {
            // Microbe cell body + whipping sinusoidal flagellum tail
            drawCircle(color = bodyCol, radius = unit * 0.62f, center = pos)
            drawCircle(color = Color.White.copy(alpha = 0.75f), radius = unit * 0.25f, center = Offset(pos.x, pos.y - unit * 0.1f))
            val whip = Path().apply {
                moveTo(pos.x, pos.y)
                val t1 = Offset(pos.x - dx * unit * 1.2f + sin(phase * 2f) * unit * 0.45f, pos.y - dz * unit * 0.8f)
                val t2 = Offset(pos.x - dx * unit * 2.2f - sin(phase * 2f) * unit * 0.55f, pos.y - dz * unit * 1.5f)
                quadraticTo(t1.x, t1.y, t2.x, t2.y)
            }
            drawPath(whip, color = bodyCol.copy(alpha = 0.7f), style = Stroke(width = 1.2f, cap = StrokeCap.Round))
        }
        BodyPlan.CLUSTER -> {
            // Pulsing multicellular algae colony spheres
            for (k in 0..3) {
                val a = slowPhase * 2f * PI.toFloat() + k * (PI.toFloat() * 0.5f) + idx
                val r = unit * (0.48f + 0.12f * sin(phase + k))
                val cPos = Offset(pos.x + cos(a) * unit * 0.55f, pos.y + sin(a) * unit * 0.36f)
                drawCircle(color = bodyCol.copy(alpha = 0.82f), radius = r, center = cPos)
                drawCircle(color = Color.White.copy(alpha = 0.45f), radius = r * 0.34f, center = cPos)
            }
        }
        BodyPlan.HEXAPOD -> {
            // Segmented carapace + 6 animated walking legs
            val legSwing = sin(phase * 2.2f) * unit * 0.28f
            for (s in -1..1) {
                val lx = pos.x + s * unit * 0.38f
                drawLine(bodyCol.copy(alpha = 0.8f), Offset(lx, pos.y), Offset(lx - legSwing, pos.y + unit * 0.75f), strokeWidth = 1.2f)
                drawLine(bodyCol.copy(alpha = 0.8f), Offset(lx, pos.y), Offset(lx + legSwing, pos.y - unit * 0.55f), strokeWidth = 1.2f)
            }
            drawOval(color = bodyCol, topLeft = Offset(pos.x - unit * 0.85f, pos.y - unit * 0.48f), size = Size(unit * 1.7f, unit * 0.96f))
            drawCircle(color = Color.White.copy(alpha = 0.85f), radius = unit * 0.22f, center = Offset(pos.x + dx * unit * 0.62f, pos.y))
        }
        BodyPlan.QUADRUPED -> {
            // Articulated grazing/predator fauna with head + stride legs
            val stride = sin(phase * 1.8f) * unit * 0.35f
            drawLine(bodyCol.copy(alpha = 0.85f), Offset(pos.x - unit * 0.5f, pos.y), Offset(pos.x - unit * 0.5f + stride, pos.y + unit * 0.85f), strokeWidth = 1.6f, cap = StrokeCap.Round)
            drawLine(bodyCol.copy(alpha = 0.85f), Offset(pos.x + unit * 0.5f, pos.y), Offset(pos.x + unit * 0.5f - stride, pos.y + unit * 0.85f), strokeWidth = 1.6f, cap = StrokeCap.Round)
            drawOval(color = bodyCol, topLeft = Offset(pos.x - unit * 0.95f, pos.y - unit * 0.52f), size = Size(unit * 1.9f, unit * 1.0f))
            val head = Offset(pos.x + dx * unit * 0.92f, pos.y - unit * 0.38f)
            drawCircle(color = bodyCol, radius = unit * 0.48f, center = head)
            drawCircle(color = Color.White, radius = unit * 0.14f, center = Offset(head.x + dx * unit * 0.18f, head.y - unit * 0.08f))
        }
        BodyPlan.SERPENTINE -> {
            // Sinuous undulating ribbon swimmer / apex serpent
            val path = Path()
            for (seg in 0..4) {
                val f = seg / 4f
                val sx = pos.x - dx * f * unit * 2.5f + sin(phase * 1.7f - f * 4.2f) * unit * 0.48f
                val sy = pos.y - dz * f * unit * 1.2f + cos(phase * 1.7f - f * 4.2f) * unit * 0.25f
                if (seg == 0) path.moveTo(sx, sy) else path.lineTo(sx, sy)
            }
            drawPath(path, color = bodyCol, style = Stroke(width = (unit * 0.62f).coerceAtLeast(2.2f), cap = StrokeCap.Round))
            drawCircle(color = Color.White.copy(alpha = 0.9f), radius = unit * 0.22f, center = pos)
        }
        BodyPlan.WINGED -> {
            // Flapping luminous aero-fauna gliding gracefully over the island
            val flap = sin(phase * 2.8f) * unit * 0.95f
            val wingL = Path().apply {
                moveTo(pos.x, pos.y)
                lineTo(pos.x - unit * 1.6f, pos.y - flap - unit * 0.25f)
                lineTo(pos.x - unit * 0.7f, pos.y + unit * 0.45f)
                close()
            }
            val wingR = Path().apply {
                moveTo(pos.x, pos.y)
                lineTo(pos.x + unit * 1.6f, pos.y - flap - unit * 0.25f)
                lineTo(pos.x + unit * 0.7f, pos.y + unit * 0.45f)
                close()
            }
            drawPath(wingL, color = bodyCol.copy(alpha = 0.85f))
            drawPath(wingR, color = bodyCol.copy(alpha = 0.85f))
            drawCircle(color = Color.White, radius = unit * 0.28f, center = pos)
        }
    }

    // Subtle predator apex crown marker
    if (creature.tier == TrophicTier.PREDATOR) {
        drawCircle(
            color = Color(0xFFFF6B6B).copy(alpha = 0.7f + 0.3f * abs(sin(phase))),
            radius = unit * 0.22f,
            center = Offset(pos.x, pos.y - unit * 1.05f)
        )
    }
}

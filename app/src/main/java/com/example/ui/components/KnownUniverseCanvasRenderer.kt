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
import com.example.model.KnownUniverseState
import com.example.model.WorldTile
import com.example.ui.theme.AgentOsPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders the known universe mapped directly over the simulated world:
 * - Curved galactic plane (Milky Way nebula ribbon)
 * - Catalog stars & galaxies (Polaris, Sirius, Vega, Betelgeuse, Rigel, Alpha Cen, M31, Sgr A*)
 * - Tilted 23.44° Keplerian ecliptic orbital ring with orbiting Sol-III marker
 * - Right Ascension / Declination celestial coordinate arcs
 */
fun DrawScope.drawKnownUniverseCelestialMap(
    width: Float,
    height: Float,
    universe: KnownUniverseState,
    slowPhase: Float,
    pulse: Float,
    palette: AgentOsPalette,
    labelPaint: Paint
) {
    if (!universe.mirrorPhysicsActive) return

    // 1. Diagonal Milky Way galactic band washing softly across the upper sky dome
    val mwStart = Offset(-width * 0.08f, height * 0.36f)
    val mwEnd = Offset(width * 1.08f, height * 0.08f)
    drawLine(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.Transparent,
                palette.auroraAccent.copy(alpha = 0.085f),
                palette.primary.copy(alpha = 0.11f),
                palette.tertiary.copy(alpha = 0.07f),
                Color.Transparent
            ),
            start = mwStart,
            end = mwEnd
        ),
        start = mwStart,
        end = mwEnd,
        strokeWidth = height * 0.16f,
        cap = StrokeCap.Round
    )

    // 2. Celestial RA/Dec coordinate grid arcs
    val arcW = width * 1.38f
    val arcH = height * 0.56f
    drawOval(
        color = palette.primary.copy(alpha = 0.11f),
        topLeft = Offset(width * 0.5f - arcW * 0.5f, -height * 0.06f),
        size = Size(arcW, arcH),
        style = Stroke(width = 0.9f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 10f), 0f))
    )

    // 3. Constellation catalog anchors + subtle geometric filament lines
    val anchors = universe.constellations
    if (anchors.isNotEmpty()) {
        val pts = anchors.map { a ->
            val sx = a.raNorm * width
            val sy = a.decNorm * height + sin(slowPhase * 2f * PI.toFloat() + a.raNorm * 6f) * 3f
            Offset(sx, sy)
        }
        // Connect neighboring anchors into a subtle astrometry wireframe
        val links = listOf(0 to 6, 6 to 2, 2 to 5, 0 to 4, 4 to 3, 4 to 1, 7 to 0, 7 to 2)
        links.forEach { (i, j) ->
            if (i < pts.size && j < pts.size) {
                drawLine(
                    color = palette.primary.copy(alpha = 0.18f),
                    start = pts[i],
                    end = pts[j],
                    strokeWidth = 0.9f
                )
            }
        }
        anchors.forEachIndexed { idx, a ->
            val pt = pts[idx]
            val starCol = Color(a.spectralHex)
            val twinkle = 0.72f + 0.28f * sin(pulse * 2f * PI.toFloat() + idx * 1.3f)
            when (a.kind) {
                "GALAXY" -> {
                    drawOval(
                        brush = Brush.radialGradient(
                            colors = listOf(starCol.copy(alpha = 0.55f), Color.Transparent),
                            center = pt,
                            radius = 18f
                        ),
                        topLeft = Offset(pt.x - 16f, pt.y - 7f),
                        size = Size(32f, 14f)
                    )
                }
                "BH" -> {
                    // Sagittarius A* accretion halo
                    drawCircle(color = starCol.copy(alpha = 0.42f * twinkle), radius = 10f, center = pt, style = Stroke(width = 2.0f))
                    drawCircle(color = Color.Black, radius = 4.5f, center = pt)
                }
                else -> {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(starCol.copy(alpha = 0.65f * twinkle), Color.Transparent),
                            center = pt,
                            radius = 10f * a.magnitude + 3f
                        ),
                        radius = 10f * a.magnitude + 3f,
                        center = pt
                    )
                    drawCircle(color = Color.White.copy(alpha = 0.95f * twinkle), radius = 2.0f * a.magnitude + 0.8f, center = pt)
                }
            }
            drawContext.canvas.nativeCanvas.drawText(a.catalogId, pt.x, pt.y - 10f, labelPaint)
        }
    }
}

/**
 * Renders spacetime curvature gravity wells (Φ = -GM/r concentric warped geodesic rings)
 * anchored beneath the world's most massive structures, plus the tilted Keplerian orbit.
 */
fun DrawScope.drawSpacetimeGravityWellsAndOrbit(
    centerX: Float,
    centerY: Float,
    baseTileSpan: Float,
    pitchFactor: Float,
    tiles: List<WorldTile>,
    universe: KnownUniverseState,
    project: (Float, Float, Float) -> Offset,
    pulse: Float,
    palette: AgentOsPalette
) {
    if (!universe.mirrorPhysicsActive) return

    // 1. Concentric Φ = -GM/r potential contour funnels
    universe.gravityWells.forEachIndexed { idx, well ->
        val tileElev = tiles.firstOrNull {
            it.gx == well.gx.toInt().coerceIn(0, 9) && it.gz == well.gz.toInt().coerceIn(0, 9)
        }?.elevation ?: 0.5f
        for (ring in 1..3) {
            val f = ring / 3f
            val rWorld = 0.35f + f * (0.65f + well.massNormalized * 0.48f)
            val depthDrop = -0.22f * well.potentialDepth * (1f - f)
            val c = project(well.gx, tileElev + depthDrop, well.gz)
            val rx = baseTileSpan * rWorld * 1.15f
            val ry = rx * pitchFactor * 0.72f
            val alpha = (0.36f - ring * 0.08f) * (0.75f + 0.25f * sin(pulse * 2f * PI.toFloat() + idx + ring))
            drawOval(
                color = palette.auroraAccent.copy(alpha = alpha.coerceAtLeast(0.08f)),
                topLeft = Offset(c.x - rx, c.y - ry),
                size = Size(rx * 2f, ry * 2f),
                style = Stroke(width = if (ring == 1) 1.4f else 0.9f)
            )
        }
    }

    // 2. Tilted 23.44° Keplerian ecliptic orbit ring around the simulated planetoid
    val orbitW = baseTileSpan * 12.6f
    val orbitH = baseTileSpan * 6.3f * pitchFactor * 1.72f
    val orbitCy = centerY + baseTileSpan * 0.45f
    drawOval(
        color = palette.tertiary.copy(alpha = 0.16f),
        topLeft = Offset(centerX - orbitW * 0.5f, orbitCy - orbitH * 0.5f),
        size = Size(orbitW, orbitH),
        style = Stroke(width = 1.1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f))
    )

    // 3. Infinite FLRW ΛCDM Expanding Hubble Horizon Wavefronts (a(t) unbounded drift)
    if (universe.infiniteExpansionActive) {
        val logScale = (universe.scaleFactorA - 1.0f).coerceAtLeast(0f)
        for (shell in 0..2) {
            val wavePhase = (logScale * 1.8f + pulse * 0.35f + shell * 0.33f) % 1f
            val rMult = 0.92f + wavePhase * 0.62f
            val hw = orbitW * rMult
            val hh = orbitH * rMult
            val alpha = (1f - wavePhase) * 0.22f
            drawOval(
                color = palette.primary.copy(alpha = alpha),
                topLeft = Offset(centerX - hw * 0.5f, orbitCy - hh * 0.5f),
                size = Size(hw, hh),
                style = Stroke(width = 1.1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 12f), 0f))
            )
        }
    }

    // Live orbiting solar/planetary body driven directly by universe.orbitalAngleRad
    val ox = centerX + cos(universe.orbitalAngleRad) * orbitW * 0.5f
    val oy = orbitCy + sin(universe.orbitalAngleRad) * orbitH * 0.5f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(palette.tertiary.copy(alpha = 0.78f), Color.Transparent),
            center = Offset(ox, oy),
            radius = 16f
        ),
        radius = 16f,
        center = Offset(ox, oy)
    )
    drawCircle(color = Color.White, radius = 3.8f, center = Offset(ox, oy))
}

/**
 * Renders live cosmological macro-event effects over the 3D scene:
 * - Stellar Flare: warm golden solar plasma corona sweep
 * - Magnetic Reversal: shimmering polar aurora dipole curtains
 * - Dark Energy Surge: expanding violet-aqua vacuum shockwaves
 * - Gravitational Wave: rippling quadrupole spacetime strain rings
 * - Micrometeor Shower: streaking incandescent meteor trails
 * - Solar Minimum: crisp indigo dimming veil
 */
fun DrawScope.drawCosmicMacroEventEffects(
    width: Float,
    height: Float,
    universe: KnownUniverseState,
    pulse: Float,
    slowPhase: Float,
    palette: AgentOsPalette
) {
    val ev = universe.activeMacroEvent ?: return
    val intensity = ev.intensity.coerceIn(0.3f, 1.0f)
    val cx = width * 0.5f
    val cy = height * 0.46f

    when (ev.type) {
        com.example.model.CosmicEventType.STELLAR_FLARE -> {
            val flareR = maxOf(width, height) * (0.45f + pulse * 0.55f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.tertiary.copy(alpha = 0.28f * intensity * (1f - pulse * 0.4f)),
                        palette.error.copy(alpha = 0.14f * intensity),
                        Color.Transparent
                    ),
                    center = Offset(width * 0.82f, height * 0.12f),
                    radius = flareR
                ),
                radius = flareR,
                center = Offset(width * 0.82f, height * 0.12f)
            )
        }
        com.example.model.CosmicEventType.MAGNETIC_REVERSAL -> {
            val curtainColor = if (universe.magneticDipolePolarity >= 0) palette.secondary else palette.auroraAccent
            for (band in 0..3) {
                val yBase = height * (0.12f + band * 0.06f)
                val path = Path().apply {
                    moveTo(0f, yBase)
                    for (seg in 1..6) {
                        val x = width * (seg / 6f)
                        val wave = sin(slowPhase * 4f * PI.toFloat() + seg * 1.1f + band) * 26f
                        lineTo(x, yBase + wave)
                    }
                }
                drawPath(
                    path = path,
                    color = curtainColor.copy(alpha = 0.26f * intensity),
                    style = Stroke(width = 14f, cap = StrokeCap.Round)
                )
            }
        }
        com.example.model.CosmicEventType.DARK_ENERGY_SURGE -> {
            for (rIdx in 0..2) {
                val t = (pulse + rIdx * 0.33f) % 1f
                val rad = minOf(width, height) * (0.2f + t * 0.78f)
                drawCircle(
                    color = palette.auroraAccent.copy(alpha = (1f - t) * 0.32f * intensity),
                    radius = rad,
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.6f)
                )
            }
        }
        com.example.model.CosmicEventType.GRAVITATIONAL_WAVE -> {
            for (i in 0..3) {
                val t = (pulse + i * 0.25f) % 1f
                val rx = width * (0.18f + t * 0.72f)
                val ry = rx * (0.58f + 0.14f * sin(pulse * 4f * PI.toFloat()))
                drawOval(
                    color = palette.primary.copy(alpha = (1f - t) * 0.28f * intensity),
                    topLeft = Offset(cx - rx * 0.5f, cy - ry * 0.5f),
                    size = Size(rx, ry),
                    style = Stroke(width = 1.8f)
                )
            }
        }
        com.example.model.CosmicEventType.MICROMETEOR_SHOWER -> {
            for (m in 0..5) {
                val t = (pulse * 1.3f + m * 0.17f) % 1f
                val sx = (width * (0.15f + (m * 0.19f) % 0.85f)) - t * 140f
                val sy = (height * 0.05f) + t * height * 0.65f
                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.White.copy(alpha = 0.85f * intensity), palette.tertiary.copy(alpha = 0.38f), Color.Transparent),
                        start = Offset(sx, sy),
                        end = Offset(sx + 48f, sy - 64f)
                    ),
                    start = Offset(sx, sy),
                    end = Offset(sx + 48f, sy - 64f),
                    strokeWidth = 2.2f,
                    cap = StrokeCap.Round
                )
            }
        }
        com.example.model.CosmicEventType.SOLAR_MINIMUM -> {
            drawRect(color = Color(0xFF060B1E).copy(alpha = 0.22f * intensity))
        }
    }
}

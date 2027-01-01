package com.example.ui.components

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import com.example.model.AgentLifecycleState
import com.example.model.BiosphereState
import com.example.model.TileBiome
import com.example.model.WorldState
import com.example.model.WorldTile
import com.example.ui.theme.AgentOsPalette
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private const val BIOCHEMICAL_FLUID_AGSL = """
    uniform float2 uResolution;
    uniform float uTime;
    uniform float uComplexity;
    uniform float uUvFlux;
    layout(color) uniform half4 uColorA;
    layout(color) uniform half4 uColorB;
    layout(color) uniform half4 uColorC;

    half4 main(float2 fragCoord) {
        float2 uv = fragCoord / max(uResolution, float2(1.0));
        float2 p = uv * 4.2 - 2.1;
        float t = uTime * 6.28318;
        float w1 = sin(p.x * 1.9 + t * 0.7 + sin(p.y * 2.1 - t * 0.5));
        float w2 = cos(p.y * 2.2 - t * 0.6 + cos(p.x * 1.7 + t * 0.4));
        float flow = (w1 + w2) * 0.25 + 0.5;
        float ribbon = smoothstep(0.32, 0.78, flow);
        float glint = smoothstep(0.76, 0.98, flow) * (0.4 + uUvFlux * 0.6);
        half3 col = mix(uColorA.rgb, uColorB.rgb, ribbon);
        col = mix(col, uColorC.rgb, glint);
        float edgeFade = smoothstep(0.0, 0.30, uv.x) * smoothstep(1.0, 0.70, uv.x) *
                         smoothstep(0.08, 0.34, uv.y) * smoothstep(0.96, 0.68, uv.y);
        float alpha = (0.07 + uComplexity * 0.08) * edgeFade * (0.45 + 0.55 * flow);
        return half4(col * alpha, alpha);
    }
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
class BiochemicalFluidShaderCache {
    val shader = RuntimeShader(BIOCHEMICAL_FLUID_AGSL)
    val brush = ShaderBrush(shader)
}

/**
 * Renders flowing biochemical fluid currents across the living spatial ecosystem.
 * Uses an AGSL RuntimeShader on API 33+ with swirling organic nutrient ribbons
 * and iridescent cell pools across all API levels.
 */
fun DrawScope.drawBiochemicalFluidLayer(
    width: Float,
    height: Float,
    tiles: List<WorldTile>,
    biosphere: BiosphereState,
    project: (Float, Float, Float) -> Offset,
    scale: Float,
    pulse: Float,
    slowPhase: Float,
    palette: AgentOsPalette,
    fluidCache: Any?
) {
    val complexityNorm = (biosphere.chemistry.complexityIndex / 100f).coerceIn(0.1f, 1.0f)

    // 1. Ambient AGSL biochemical advection shader wash on API 33+
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && fluidCache is BiochemicalFluidShaderCache) {
        fluidCache.shader.apply {
            setFloatUniform("uResolution", width.coerceAtLeast(1f), height.coerceAtLeast(1f))
            setFloatUniform("uTime", slowPhase)
            setFloatUniform("uComplexity", complexityNorm)
            setFloatUniform("uUvFlux", biosphere.chemistry.uvFlux.coerceIn(0f, 1f))
            setColorUniform("uColorA", palette.secondary.toArgb())
            setColorUniform("uColorB", palette.primary.toArgb())
            setColorUniform("uColorC", palette.auroraAccent.toArgb())
        }
        drawRect(brush = fluidCache.brush)
    }

    // 2. Surface-projected biochemical nutrient stream ribbons across Wetlands, Meadows & Crystal Veins
    val reactiveTiles = tiles.filter {
        it.biome == TileBiome.WETLAND || it.biome == TileBiome.CRYSTAL_VEIN || (it.biome == TileBiome.MEADOW && it.floraDensity > 0.62f)
    }
    if (reactiveTiles.isEmpty()) return

    reactiveTiles.forEachIndexed { idx, tile ->
        val phase = (slowPhase * 2f * PI.toFloat() + tile.gx * 0.85f + tile.gz * 0.65f)
        val center = project(tile.gx.toFloat(), tile.elevation + 0.04f, tile.gz.toFloat())
        val baseR = (scale * (0.28f + 0.14f * sin(phase))).coerceAtLeast(6f)
        val fluidCol = when (tile.biome) {
            TileBiome.CRYSTAL_VEIN -> palette.auroraAccent
            TileBiome.WETLAND -> palette.secondary
            else -> palette.primary
        }
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    fluidCol.copy(alpha = (0.18f + complexityNorm * 0.14f)),
                    Color.Transparent
                ),
                center = center,
                radius = baseR
            ),
            topLeft = Offset(center.x - baseR, center.y - baseR * 0.56f),
            size = Size(baseR * 2f, baseR * 1.12f)
        )

        // Flowing organic ribbon linking adjacent nutrient pools
        if (idx + 1 < reactiveTiles.size && idx % 2 == 0) {
            val next = reactiveTiles[(idx + 1).coerceAtMost(reactiveTiles.lastIndex)]
            val dist = hypot((next.gx - tile.gx).toFloat(), (next.gz - tile.gz).toFloat())
            if (dist <= 2.9f) {
                val p2 = project(next.gx.toFloat(), next.elevation + 0.05f, next.gz.toFloat())
                val sway = sin(pulse * 2f * PI.toFloat() + idx) * scale * 0.22f
                val ctrl = Offset((center.x + p2.x) * 0.5f + sway, (center.y + p2.y) * 0.5f - abs(sway) * 0.4f)
                val stream = Path().apply {
                    moveTo(center.x, center.y)
                    quadraticTo(ctrl.x, ctrl.y, p2.x, p2.y)
                }
                drawPath(
                    path = stream,
                    color = fluidCol.copy(alpha = 0.22f * complexityNorm + 0.06f),
                    style = Stroke(width = (scale * 0.09f).coerceAtLeast(2.2f), cap = StrokeCap.Round)
                )
                val t = (pulse + idx * 0.17f) % 1f
                val inv = 1f - t
                val bead = Offset(
                    inv * inv * center.x + 2f * inv * t * ctrl.x + t * t * p2.x,
                    inv * inv * center.y + 2f * inv * t * ctrl.y + t * t * p2.y
                )
                drawCircle(color = fluidCol.copy(alpha = 0.65f), radius = 2.0f, center = bead)
            }
        }
    }
}

/**
 * Computes a smooth, divergence-free 2-octave curl-like turbulence vector (vx, vz)
 * from an analytic sinusoidal stream function ψ(x, z, t) so particle trails swirl
 * organically without compressing or clumping artificially.
 */
private fun curlTurbulence(x: Float, z: Float, t: Float, amp: Float): Pair<Float, Float> {
    // Octave 1 (large eddy) + Octave 2 (fine filament)
    val k1 = 1.65f
    val k2 = 3.25f
    val vx1 = cos(z * k1 + t * 1.15f) * k1
    val vz1 = -cos(x * k1 - t * 0.95f) * k1
    val vx2 = cos(z * k2 - t * 1.85f + x * 0.9f) * (k2 * 0.32f)
    val vz2 = -cos(x * k2 + t * 1.65f - z * 0.8f) * (k2 * 0.32f)
    return ((vx1 + vx2) * amp * 0.085f) to ((vz1 + vz2) * amp * 0.085f)
}

/**
 * Draws luminous organic mutation particle trails behind evolving fauna lineages
 * and autonomous agents with curl-noise fluid-dynamics turbulence and bioluminescent
 * reactive pulsing synchronized to the ecosystem tick rate.
 */
fun DrawScope.drawOrganicMutationTrails(
    world: WorldState,
    project: (Float, Float, Float) -> Offset,
    scale: Float,
    pulse: Float,
    tickPulse: Float,
    palette: AgentOsPalette
) {
    val fluidEnergy = (0.55f +
        world.biosphere.chemistry.uvFlux * 0.55f +
        world.universe.gravitationalStrain * 0.85f +
        (world.metrics.entropy / 100f) * 0.45f
        ).coerceIn(0.45f, 1.85f)
    val tPhase = (world.tick % 1000L) * 0.22f + pulse * 2f * PI.toFloat()
    val bioFlash = 1f + tickPulse * 0.72f

    // 1. Evolving Fauna Organic Mutation Particle Trails with Curl-Noise Eddies
    world.biosphere.fauna.forEachIndexed { idx, creature ->
        val trailIntensity = (0.38f + creature.mutations * 0.16f + (creature.generation - 1) * 0.12f)
            .coerceIn(0.30f, 1.0f)
        val hueCol = Color.hsl(((creature.dominantHueDeg % 360f) + 360f) % 360f, 0.92f, (0.60f + tickPulse * 0.14f).coerceAtMost(0.88f))
        val speedMag = hypot(creature.vx, creature.vz).coerceAtLeast(0.03f)
        val backX = -creature.vx / speedMag
        val backZ = -creature.vz / speedMag
        val beads = if (creature.tier.rank >= 2 || creature.mutations > 0) 8 else 5

        val ribbon = Path()
        var advX = creature.x
        var advZ = creature.z
        for (b in 0 until beads) {
            val f = b / beads.toFloat()
            val (curlX, curlZ) = curlTurbulence(advX, advZ, tPhase + idx * 0.7f, fluidEnergy)
            advX += backX * 0.13f + curlX * (0.45f + f * 1.15f)
            advZ += backZ * 0.13f + curlZ * (0.45f + f * 1.15f)
            val wy = creature.y + sin(f * PI.toFloat() + tickPulse * 1.2f) * 0.09f
            val pt = project(advX, wy, advZ)
            if (b == 0) ribbon.moveTo(pt.x, pt.y) else ribbon.lineTo(pt.x, pt.y)

            val fade = ((1f - f) * trailIntensity * (0.82f + tickPulse * 0.35f)).coerceIn(0f, 1f)
            val waveScale = 0.85f + 0.35f * sin(pulse * 4f * PI.toFloat() - f * 5.0f + idx)
            val r = ((scale * 0.052f) * (1f - f * 0.56f) * waveScale * (1f + tickPulse * 0.30f)).coerceAtLeast(1.4f)
            drawCircle(color = hueCol.copy(alpha = (fade * 0.52f).coerceAtMost(0.95f)), radius = r * 1.55f, center = pt)
            drawCircle(color = Color.White.copy(alpha = (fade * 0.72f * bioFlash * 0.65f).coerceAtMost(1f)), radius = r * 0.52f, center = pt)

            // Secondary vortex eddy ring on mutated / higher-tier organisms synced to tick pulse
            if ((b == 2 || b == 5) && (creature.tier.rank >= 2 || creature.mutations >= 2)) {
                drawCircle(
                    color = hueCol.copy(alpha = (0.16f + tickPulse * 0.28f) * (1f - f * 0.5f)),
                    radius = r * (2.2f + tickPulse * 0.9f),
                    center = pt,
                    style = Stroke(width = 1.0f)
                )
            }
        }
        drawPath(
            path = ribbon,
            color = hueCol.copy(alpha = (0.30f * trailIntensity + tickPulse * 0.22f).coerceAtMost(0.85f)),
            style = Stroke(width = 1.5f + tickPulse * 1.1f, cap = StrokeCap.Round)
        )
    }

    // 2. Autonomous Agent Turbulent Double-Helix Mutation & Tick-Synced Energy Wake
    world.agents.forEachIndexed { idx, agent ->
        if (agent.lifecycle != AgentLifecycleState.RUNNING) return@forEachIndexed
        val dx = agent.targetPosition.x - agent.position.x
        val dz = agent.targetPosition.z - agent.position.z
        val dist = hypot(dx, dz)
        if (dist < 0.22f) return@forEachIndexed

        val backX = -dx / dist
        val backZ = -dz / dist
        val perpX = -backZ
        val perpZ = backX
        val accent = if (agent.aiDrivenCount > 0) palette.auroraAccent else palette.primary
        val genBoost = (0.45f + agent.genome.mutationCount * 0.18f).coerceIn(0.45f, 1.0f)

        var wx = agent.position.x
        var wz = agent.position.z
        for (step in 1..6) {
            val f = step / 6f
            val (curlX, curlZ) = curlTurbulence(wx, wz, tPhase * 1.1f + idx, fluidEnergy * 0.9f)
            wx += backX * 0.16f + curlX * (0.4f + f)
            wz += backZ * 0.16f + curlZ * (0.4f + f)
            val helixAngle = pulse * 4f * PI.toFloat() - f * 4.8f + idx + tickPulse * 1.4f
            val spread = (0.14f + tickPulse * 0.06f) * (1f - f * 0.35f)
            val aPt = project(
                wx + perpX * sin(helixAngle) * spread,
                agent.position.y + 0.26f + cos(helixAngle) * 0.07f,
                wz + perpZ * sin(helixAngle) * spread
            )
            val bPt = project(
                wx - perpX * sin(helixAngle) * spread,
                agent.position.y + 0.26f - cos(helixAngle) * 0.07f,
                wz - perpZ * sin(helixAngle) * spread
            )
            val alpha = ((1f - f) * (0.50f + tickPulse * 0.35f) * genBoost).coerceIn(0f, 1f)
            val radBoost = 1f + tickPulse * 0.42f
            drawCircle(color = accent.copy(alpha = alpha), radius = (2.8f * radBoost * (1f - f * 0.45f)).coerceAtLeast(1.2f), center = aPt)
            drawCircle(color = palette.secondary.copy(alpha = (alpha * 0.88f).coerceAtMost(1f)), radius = (2.4f * radBoost * (1f - f * 0.45f)).coerceAtLeast(1.0f), center = bPt)
            if (tickPulse > 0.25f) {
                drawLine(
                    color = Color.White.copy(alpha = alpha * tickPulse * 0.55f),
                    start = aPt,
                    end = bPt,
                    strokeWidth = 0.9f
                )
            }
        }
    }
}

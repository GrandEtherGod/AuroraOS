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
 * Draws luminous organic mutation particle trails behind evolving fauna lineages
 * and autonomous agents, visualizing adaptation, velocity, and genetic drift in 3D space.
 */
fun DrawScope.drawOrganicMutationTrails(
    world: WorldState,
    project: (Float, Float, Float) -> Offset,
    scale: Float,
    pulse: Float,
    palette: AgentOsPalette
) {
    // 1. Evolving Fauna Organic Mutation Particle Trails
    world.biosphere.fauna.forEachIndexed { idx, creature ->
        val trailIntensity = (0.35f + creature.mutations * 0.18f + (creature.generation - 1) * 0.14f)
            .coerceIn(0.28f, 1.0f)
        val hueCol = Color.hsl(((creature.dominantHueDeg % 360f) + 360f) % 360f, 0.9f, 0.65f)
        val speedMag = hypot(creature.vx, creature.vz).coerceAtLeast(0.03f)
        val backX = -creature.vx / speedMag
        val backZ = -creature.vz / speedMag
        val perpX = -backZ
        val perpZ = backX
        val beads = if (creature.tier.rank >= 2 || creature.mutations > 0) 6 else 4

        val ribbon = Path()
        for (b in 0 until beads) {
            val f = b / beads.toFloat()
            val wobble = sin(pulse * 4f * PI.toFloat() - f * 5.2f + idx * 0.8f) * 0.14f * (0.5f + f)
            val wx = creature.x + backX * f * 0.72f + perpX * wobble
            val wz = creature.z + backZ * f * 0.72f + perpZ * wobble
            val wy = creature.y + sin(f * PI.toFloat()) * 0.08f
            val pt = project(wx, wy, wz)
            if (b == 0) ribbon.moveTo(pt.x, pt.y) else ribbon.lineTo(pt.x, pt.y)

            val fade = (1f - f) * trailIntensity
            val r = ((scale * 0.055f) * (1f - f * 0.62f)).coerceAtLeast(1.4f)
            drawCircle(color = hueCol.copy(alpha = fade * 0.55f), radius = r * 1.45f, center = pt)
            drawCircle(color = Color.White.copy(alpha = fade * 0.68f), radius = r * 0.55f, center = pt)
        }
        drawPath(
            path = ribbon,
            color = hueCol.copy(alpha = 0.28f * trailIntensity),
            style = Stroke(width = 1.6f, cap = StrokeCap.Round)
        )
    }

    // 2. Autonomous Agent Double-Helix Mutation & Energy Wake Trails
    world.agents.forEachIndexed { idx, agent ->
        if (agent.lifecycle != AgentLifecycleState.RUNNING) return@forEachIndexed
        val dx = agent.targetPosition.x - agent.position.x
        val dz = agent.targetPosition.z - agent.position.z
        val dist = hypot(dx, dz)
        if (dist < 0.25f) return@forEachIndexed

        val backX = -dx / dist
        val backZ = -dz / dist
        val perpX = -backZ
        val perpZ = backX
        val accent = if (agent.aiDrivenCount > 0) palette.auroraAccent else palette.primary
        val genBoost = (0.4f + agent.genome.mutationCount * 0.2f).coerceIn(0.4f, 1.0f)

        for (step in 1..5) {
            val f = step / 5f
            val helixAngle = pulse * 2f * PI.toFloat() * 2f - f * 4.5f + idx
            val spread = 0.14f * (1f - f * 0.4f)
            val aPt = project(
                agent.position.x + backX * f * 0.85f + perpX * sin(helixAngle) * spread,
                agent.position.y + 0.26f + cos(helixAngle) * 0.06f,
                agent.position.z + backZ * f * 0.85f + perpZ * sin(helixAngle) * spread
            )
            val bPt = project(
                agent.position.x + backX * f * 0.85f - perpX * sin(helixAngle) * spread,
                agent.position.y + 0.26f - cos(helixAngle) * 0.06f,
                agent.position.z + backZ * f * 0.85f - perpZ * sin(helixAngle) * spread
            )
            val alpha = (1f - f) * 0.52f * genBoost
            drawCircle(color = accent.copy(alpha = alpha), radius = (2.8f * (1f - f * 0.5f)).coerceAtLeast(1.2f), center = aPt)
            drawCircle(color = palette.secondary.copy(alpha = alpha * 0.85f), radius = (2.4f * (1f - f * 0.5f)).coerceAtLeast(1.0f), center = bPt)
        }
    }
}

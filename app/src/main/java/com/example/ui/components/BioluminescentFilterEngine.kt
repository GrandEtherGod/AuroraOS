package com.example.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.example.model.WorldState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class BioluminescentGradePreset(
    val label: String,
    val shortCode: String,
    val primaryTint: Color,
    val secondaryTint: Color,
    val shadowVignette: Color,
    val highlightPeak: Color
) {
    AURORA(
        label = "Aurora Native",
        shortCode = "AURORA",
        primaryTint = Color(0xFF29E2F8),
        secondaryTint = Color(0xFF34F5B8),
        shadowVignette = Color(0xFF040D1A),
        highlightPeak = Color(0xFF9DF6FF)
    ),
    ABYSSAL_CYAN(
        label = "Abyssal Biolume",
        shortCode = "ABYSS",
        primaryTint = Color(0xFF00E5FF),
        secondaryTint = Color(0xFF1D4ED8),
        shadowVignette = Color(0xFF020816),
        highlightPeak = Color(0xFF7CF4FF)
    ),
    SOLAR_PLASMA(
        label = "Solar Plasma",
        shortCode = "PLASMA",
        primaryTint = Color(0xFFFFB020),
        secondaryTint = Color(0xFFFF4D6D),
        shadowVignette = Color(0xFF1B070C),
        highlightPeak = Color(0xFFFFE598)
    ),
    CHLOROPHYLL(
        label = "Canopy Emerald",
        shortCode = "FLORA",
        primaryTint = Color(0xFF22F59B),
        secondaryTint = Color(0xFFA3E635),
        shadowVignette = Color(0xFF03140E),
        highlightPeak = Color(0xFFD9FFE5)
    ),
    ULTRAVIOLET(
        label = "Ultraviolet Pulse",
        shortCode = "UV-X",
        primaryTint = Color(0xFFB56CFF),
        secondaryTint = Color(0xFF38BDF8),
        shadowVignette = Color(0xFF0D041E),
        highlightPeak = Color(0xFFF0C6FF)
    ),
    INFRARED(
        label = "Thermal Infrared",
        shortCode = "IR-THERM",
        primaryTint = Color(0xFFFF5C40),
        secondaryTint = Color(0xFFFACC15),
        shadowVignette = Color(0xFF190606),
        highlightPeak = Color(0xFFFFD6A5)
    )
}

enum class NeonParticleFilter(
    val label: String,
    val shortCode: String,
    val description: String
) {
    ALL_SPECTRUM("Full Spectrum", "ALL", "Balanced multi-band bioluminescent motes"),
    HIGH_ENERGY("High-Energy Flare", "FLARE", "Intensifies hot plasma sparks & tick flashes"),
    BIO_PULSE("Bio-Pulse Spores", "BIO", "Soft floating chlorophyll & organic orbs"),
    ENTANGLED("Entangled Prism", "PRISM", "Paired shimmering twin quantum nodes"),
    MONOCHROME("Monochrome HUD", "MONO", "Crisp single-hue spectral luminance pass")
}

data class BioluminescentFilterConfig(
    val preset: BioluminescentGradePreset = BioluminescentGradePreset.AURORA,
    val particleFilter: NeonParticleFilter = NeonParticleFilter.ALL_SPECTRUM,
    val gradeStrength: Float = 0.42f,      // 0..1 wash & vignette strength
    val neonGlowBoost: Float = 0.65f,      // 0..1 particle halo intensity
    val tickReactivity: Float = 0.72f,     // 0..1 sync pulse multiplier
    val particleDensity: Float = 1.0f,     // 0.25..2.25 particle count multiplier
    val particleTurbulence: Float = 0.65f  // 0.0..2.0 curl/swirl displacement intensity
)

/**
 * Renders the customizable bioluminescent color grading wash, chromatic
 * edge vignette, and neon reactive particle filter overlay on the 3D canvas.
 */
fun DrawScope.drawBioluminescentGradeAndParticles(
    width: Float,
    height: Float,
    world: WorldState,
    config: BioluminescentFilterConfig,
    pulse: Float,
    slowPhase: Float,
    tickPulse: Float
) {
    val preset = config.preset
    val reactiveBoost = (1f + tickPulse * 0.95f * config.tickReactivity)
    val entropyNorm = (world.metrics.entropy / 100f).coerceIn(0f, 1f)
    val washAlpha = (config.gradeStrength * (if (preset == BioluminescentGradePreset.AURORA) 0.24f else 0.42f))
        .coerceIn(0f, 0.48f)

    // 1. Atmospheric bioluminescent color grade wash (screen-safe soft diagonal tint)
    if (washAlpha > 0.01f) {
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    preset.primaryTint.copy(alpha = washAlpha * 0.68f),
                    Color.Transparent,
                    preset.secondaryTint.copy(alpha = washAlpha * 0.56f)
                ),
                start = Offset(0f, 0f),
                end = Offset(width, height)
            ),
            blendMode = BlendMode.Screen
        )

        // Subtle chromatic corner vignette framing the spatial HUD
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.Transparent,
                    preset.shadowVignette.copy(alpha = (config.gradeStrength * 0.46f).coerceIn(0f, 0.45f))
                ),
                center = Offset(width * 0.5f, height * 0.46f),
                radius = maxOf(width, height) * 0.72f
            )
        )
    }

    // 2. Neon reactive particle filter overlay synced to ecosystem tick pulse & entropy
    if (config.neonGlowBoost <= 0.04f) return
    val baseCount = when (config.particleFilter) {
        NeonParticleFilter.ALL_SPECTRUM -> 22
        NeonParticleFilter.HIGH_ENERGY -> 28
        NeonParticleFilter.BIO_PULSE -> 24
        NeonParticleFilter.ENTANGLED -> 16
        NeonParticleFilter.MONOCHROME -> 18
    }
    val scaledCount = (baseCount * config.particleDensity.coerceIn(0.25f, 2.25f)).toInt().coerceIn(4, 64)
    val turb = config.particleTurbulence.coerceIn(0.0f, 2.0f)
    val glowAlpha = (config.neonGlowBoost * (0.28f + 0.16f * reactiveBoost + 0.10f * entropyNorm))
        .coerceIn(0.08f, 0.85f)

    for (i in 0 until scaledCount) {
        val seed = i * 1.6180339f
        val baseX = ((i * 173 + 29) % 100) / 100f * width
        val baseY = ((i * 257 + 41) % 100) / 100f * height
        val driftSpeed = (if (config.particleFilter == NeonParticleFilter.HIGH_ENERGY) 2.2f else 1.0f) * (0.65f + turb * 0.65f)
        val eddyX = sin(slowPhase * 2f * PI.toFloat() * driftSpeed + seed * 3.1f) * (12f + 22f * entropyNorm + 28f * turb)
        val eddyY = cos(slowPhase * 2f * PI.toFloat() * driftSpeed + seed * 2.3f) * (10f + 16f * tickPulse + 22f * turb)
        val curlX = cos(pulse * 2f * PI.toFloat() + baseY * 0.012f + seed) * (18f * turb)
        val curlY = -sin(pulse * 2f * PI.toFloat() + baseX * 0.012f + seed) * (14f * turb)
        val pos = Offset((baseX + eddyX + curlX + width * 2f) % width, (baseY + eddyY + curlY + height * 2f) % height)

        val shimmer = 0.55f + 0.45f * sin(pulse * 2f * PI.toFloat() * 1.5f + seed * 5.2f)
        val col = when (config.particleFilter) {
            NeonParticleFilter.ALL_SPECTRUM -> if (i % 3 == 0) preset.highlightPeak else if (i % 2 == 0) preset.primaryTint else preset.secondaryTint
            NeonParticleFilter.HIGH_ENERGY -> if (i % 2 == 0) preset.highlightPeak else preset.primaryTint
            NeonParticleFilter.BIO_PULSE -> if (i % 2 == 0) preset.secondaryTint else preset.primaryTint
            NeonParticleFilter.ENTANGLED -> if (i % 2 == 0) preset.primaryTint else preset.secondaryTint
            NeonParticleFilter.MONOCHROME -> preset.primaryTint
        }

        val coreR = when (config.particleFilter) {
            NeonParticleFilter.HIGH_ENERGY -> (1.6f + (i % 3) * 0.7f) * reactiveBoost
            NeonParticleFilter.BIO_PULSE -> (2.4f + (i % 3) * 1.1f) * (0.9f + tickPulse * 0.35f)
            else -> (1.8f + (i % 2) * 0.8f) * (0.95f + tickPulse * 0.4f)
        }
        val haloR = coreR * (3.8f + config.neonGlowBoost * 2.4f)

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    col.copy(alpha = glowAlpha * shimmer),
                    col.copy(alpha = glowAlpha * shimmer * 0.25f),
                    Color.Transparent
                ),
                center = pos,
                radius = haloR
            ),
            radius = haloR,
            center = pos,
            blendMode = BlendMode.Plus
        )
        drawCircle(
            color = preset.highlightPeak.copy(alpha = (0.72f * shimmer + tickPulse * 0.25f).coerceIn(0f, 1f)),
            radius = coreR * 0.65f,
            center = pos
        )

        // Paired entangled twin filament & mirror mote
        if (config.particleFilter == NeonParticleFilter.ENTANGLED && i % 2 == 0) {
            val twin = Offset(width - pos.x, (height * 0.88f - pos.y).coerceIn(20f, height - 20f))
            drawLine(
                color = preset.primaryTint.copy(alpha = 0.14f * shimmer * reactiveBoost),
                start = pos,
                end = twin,
                strokeWidth = 1.0f
            )
            drawCircle(
                color = preset.secondaryTint.copy(alpha = glowAlpha * 0.8f * shimmer),
                radius = coreR * 0.9f,
                center = twin
            )
        }
    }
}

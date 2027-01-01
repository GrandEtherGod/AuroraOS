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
import com.example.ui.theme.AgentOsPalette
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private const val HOLO_NODE_AGSL = """
    uniform float2 uCenter;
    uniform float uRadius;
    uniform float uTime;
    uniform float uDofBlur;
    layout(color) uniform half4 uColorA;
    layout(color) uniform half4 uColorB;

    half4 main(float2 fragCoord) {
        float2 d = fragCoord - uCenter;
        float dist = length(d) / max(uRadius, 1.0);
        if (dist > 1.0) return half4(0.0);

        float fresnel = pow(smoothstep(0.15, 0.96, dist), 1.8);
        float scan = 0.5 + 0.5 * sin(d.y * 0.42 - uTime * 6.28318 * 2.0);
        float chroma = 0.5 + 0.5 * cos(atan(d.y, d.x) * 3.0 + uTime * 6.28318);
        half3 tint = mix(uColorA.rgb, uColorB.rgb, chroma * 0.68 + scan * 0.32);

        float coreFalloff = pow(1.0 - dist, mix(1.9, 0.85, uDofBlur));
        float rimSharpness = (1.0 - uDofBlur * 0.65);
        float alpha = clamp((coreFalloff * 0.42 + fresnel * 0.34 * scan * rimSharpness) * (1.0 - smoothstep(0.84, 1.0, dist)), 0.0, 0.82);
        return half4(tint * alpha, alpha);
    }
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
class HoloShaderCache {
    private val runtimeShader: RuntimeShader? = runCatching { RuntimeShader(HOLO_NODE_AGSL) }.getOrNull()

    fun brushFor(
        center: Offset,
        radius: Float,
        timePhase: Float,
        dofBlur: Float,
        colorA: Color,
        colorB: Color
    ): Brush? {
        val shader = runtimeShader ?: return null
        return runCatching {
            shader.setFloatUniform("uCenter", center.x, center.y)
            shader.setFloatUniform("uRadius", radius.coerceAtLeast(1f))
            shader.setFloatUniform("uTime", timePhase)
            shader.setFloatUniform("uDofBlur", dofBlur.coerceIn(0f, 1f))
            shader.setColorUniform("uColorA", colorA.toArgb())
            shader.setColorUniform("uColorB", colorB.toArgb())
            ShaderBrush(shader)
        }.getOrNull()
    }
}

/**
 * Computes normalized depth-of-field defocus factor [0f = crisp focal plane, 1f = full bokeh].
 */
fun computeDofBlurFactor(
    entityDepth: Float,
    focalDepth: Float,
    focalRange: Float = 2.6f
): Float {
    val distance = abs(entityDepth - focalDepth)
    return ((distance - 0.65f) / focalRange).coerceIn(0f, 1f)
}

/**
 * Renders a volumetric holographic glow shell around an agent avatar, using a true GPU
 * AGSL RuntimeShader on Android 13+ (API 33+) with an iridescent multi-stop fallback on API 24-32.
 * Defocus (dofBlur) smoothly softens the shell into an optical bokeh bloom.
 */
fun DrawScope.drawHolographicNodeGlow(
    center: Offset,
    baseRadius: Float,
    pulse: Float,
    slowPhase: Float,
    dofBlur: Float,
    primaryColor: Color,
    secondaryColor: Color,
    tertiaryColor: Color,
    holoCache: Any? = null
) {
    val bloomRadius = baseRadius * (1.75f + dofBlur * 1.15f)
    val usedAgsl = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && holoCache is HoloShaderCache) {
        val brush = holoCache.brushFor(
            center = center,
            radius = bloomRadius,
            timePhase = slowPhase,
            dofBlur = dofBlur,
            colorA = primaryColor,
            colorB = secondaryColor
        )
        if (brush != null) {
            drawCircle(brush = brush, radius = bloomRadius, center = center)
            true
        } else false
    } else false

    if (!usedAgsl) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primaryColor.copy(alpha = (0.36f - dofBlur * 0.10f).coerceAtLeast(0.14f)),
                    secondaryColor.copy(alpha = 0.22f),
                    tertiaryColor.copy(alpha = 0.08f),
                    Color.Transparent
                ),
                center = center,
                radius = bloomRadius
            ),
            radius = bloomRadius,
            center = center
        )
    }

    // Subtle chromatic dispersion split fringes (cyan left / aurora right) scaled by focus
    val splitPx = 2.2f + dofBlur * 4.5f
    val fringeAlpha = (0.38f * (1f - dofBlur * 0.45f)).coerceAtLeast(0.10f)
    drawCircle(
        color = primaryColor.copy(alpha = fringeAlpha),
        radius = baseRadius * (1.16f + dofBlur * 0.25f),
        center = Offset(center.x - splitPx, center.y),
        style = Stroke(width = 1.4f + dofBlur * 1.8f)
    )
    drawCircle(
        color = secondaryColor.copy(alpha = fringeAlpha),
        radius = baseRadius * (1.16f + dofBlur * 0.25f),
        center = Offset(center.x + splitPx, center.y),
        style = Stroke(width = 1.4f + dofBlur * 1.8f)
    )

    // Animated vertical holographic scanline shimmer sweeping across crisp in-focus nodes
    if (dofBlur < 0.72f) {
        val scanY = center.y - baseRadius + (pulse * baseRadius * 2f)
        val halfChord = kotlin.math.sqrt(
            (baseRadius * baseRadius - (scanY - center.y) * (scanY - center.y)).coerceAtLeast(0f)
        )
        if (halfChord > 2f) {
            drawLine(
                color = Color.White.copy(alpha = (1f - dofBlur) * 0.55f),
                start = Offset(center.x - halfChord, scanY),
                end = Offset(center.x + halfChord, scanY),
                strokeWidth = 1.6f,
                cap = StrokeCap.Round
            )
        }
    }
}

/**
 * Draws a multi-pass volumetric holographic energy glow beneath curved IPC or Meridian link paths.
 */
fun DrawScope.drawHolographicLinkGlow(
    path: Path,
    colorA: Color,
    colorB: Color,
    start: Offset,
    end: Offset,
    emphasized: Boolean = false
) {
    val outerW = if (emphasized) 13.5f else 9.0f
    val innerW = if (emphasized) 6.2f else 4.2f
    drawPath(
        path = path,
        brush = Brush.linearGradient(
            colors = listOf(colorA.copy(alpha = 0.14f), colorB.copy(alpha = 0.18f), colorA.copy(alpha = 0.14f)),
            start = start,
            end = end
        ),
        style = Stroke(width = outerW, cap = StrokeCap.Round)
    )
    drawPath(
        path = path,
        brush = Brush.linearGradient(
            colors = listOf(colorA.copy(alpha = 0.34f), colorB.copy(alpha = 0.40f)),
            start = start,
            end = end
        ),
        style = Stroke(width = innerW, cap = StrokeCap.Round)
    )
}

/**
 * Post-processing Depth-of-Field layer: renders atmospheric perspective haze bands,
 * soft hexagonal/circular foreground & background bokeh orbs, and an optical lens vignette.
 */
fun DrawScope.drawDofPostProcess(
    width: Float,
    height: Float,
    zoom: Float,
    slowPhase: Float,
    pulse: Float,
    palette: AgentOsPalette
) {
    // 1. Far-horizon atmospheric depth haze (upper band)
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                palette.voidDeep.copy(alpha = 0.52f),
                palette.worldHorizonTop.copy(alpha = 0.18f),
                Color.Transparent
            ),
            startY = 0f,
            endY = height * 0.34f
        ),
        size = Size(width, height * 0.34f)
    )

    // 2. Near-foreground optical blur haze (bottom band)
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.Transparent,
                palette.voidDeep.copy(alpha = 0.22f),
                palette.voidDeep.copy(alpha = 0.48f)
            ),
            startY = height * 0.72f,
            endY = height
        ),
        topLeft = Offset(0f, height * 0.72f),
        size = Size(width, height * 0.28f)
    )

    // 3. Soft out-of-focus bokeh aperture discs orbiting the extreme depth bands
    val bokehCount = 12
    for (i in 0 until bokehCount) {
        val isForeground = i % 2 == 0
        val baseX = ((i * 173 + 61) % 100) / 100f * width
        val baseY = if (isForeground) {
            height * (0.76f + ((i * 19) % 18) / 100f)
        } else {
            height * (0.06f + ((i * 23) % 20) / 100f)
        }
        val driftX = sin(slowPhase * 2f * PI.toFloat() + i * 1.1f) * 18f
        val driftY = cos(slowPhase * 2f * PI.toFloat() + i * 0.8f) * 9f
        val radius = (if (isForeground) 28f else 18f) + (i % 3) * 11f
        val pulseAlpha = 0.045f + ((sin(pulse * 2f * PI.toFloat() + i * 0.9f) + 1f) * 0.025f)
        val tint = when (i % 3) {
            0 -> palette.primary
            1 -> palette.auroraAccent
            else -> palette.tertiary
        }
        val c = Offset((baseX + driftX + width) % width, baseY + driftY)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(tint.copy(alpha = pulseAlpha * 0.55f), tint.copy(alpha = pulseAlpha * 1.25f), Color.Transparent),
                center = c,
                radius = radius
            ),
            radius = radius,
            center = c
        )
        drawCircle(
            color = tint.copy(alpha = pulseAlpha * 1.1f),
            radius = radius * 0.72f,
            center = c,
            style = Stroke(width = 1.2f)
        )
    }

    // 4. Radial optical aperture vignette intensifying subtly on closer zoom
    val vignetteAlpha = (0.34f + (zoom - 0.8f).coerceAtLeast(0f) * 0.14f).coerceIn(0.28f, 0.54f)
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.Transparent,
                Color.Transparent,
                palette.voidDeep.copy(alpha = vignetteAlpha)
            ),
            center = Offset(width * 0.5f, height * 0.46f),
            radius = maxOf(width, height) * 0.78f
        ),
        size = Size(width, height)
    )
}

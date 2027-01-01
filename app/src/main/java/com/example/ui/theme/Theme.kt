package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val LocalAgentOsPalette = staticCompositionLocalOf { AuroraDawnPalette }
val LocalEnterpriseFace = staticCompositionLocalOf { false }

private const val PaletteTransitionMs = 420

@Composable
private fun animatedColor(target: Color, label: String): Color =
    animateColorAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = PaletteTransitionMs, easing = FastOutSlowInEasing),
        label = label
    ).value

@Composable
private fun rememberAnimatedPalette(isCleanBuyerFace: Boolean): AgentOsPalette {
    val target = if (isCleanBuyerFace) EnterpriseBuyerPalette else AuroraDawnPalette
    return AgentOsPalette(
        voidBg = animatedColor(target.voidBg, "voidBg"),
        voidDeep = animatedColor(target.voidDeep, "voidDeep"),
        surfaceGlass = animatedColor(target.surfaceGlass, "surfaceGlass"),
        surfaceElevated = animatedColor(target.surfaceElevated, "surfaceElevated"),
        surfaceOverlay = animatedColor(target.surfaceOverlay, "surfaceOverlay"),
        surfaceChrome = animatedColor(target.surfaceChrome, "surfaceChrome"),
        surfaceSubtle = animatedColor(target.surfaceSubtle, "surfaceSubtle"),

        gridLine = animatedColor(target.gridLine, "gridLine"),
        gridLineSubtle = animatedColor(target.gridLineSubtle, "gridLineSubtle"),
        borderSpecStart = animatedColor(target.borderSpecStart, "borderSpecStart"),
        borderSpecEnd = animatedColor(target.borderSpecEnd, "borderSpecEnd"),
        borderInnerSheen = animatedColor(target.borderInnerSheen, "borderInnerSheen"),

        auroraGlowPrimary = animatedColor(target.auroraGlowPrimary, "auroraGlowPrimary"),
        auroraGlowSecondary = animatedColor(target.auroraGlowSecondary, "auroraGlowSecondary"),
        auroraGlowTertiary = animatedColor(target.auroraGlowTertiary, "auroraGlowTertiary"),

        primary = animatedColor(target.primary, "primary"),
        primaryContainer = animatedColor(target.primaryContainer, "primaryContainer"),
        secondary = animatedColor(target.secondary, "secondary"),
        secondaryContainer = animatedColor(target.secondaryContainer, "secondaryContainer"),
        tertiary = animatedColor(target.tertiary, "tertiary"),
        tertiaryContainer = animatedColor(target.tertiaryContainer, "tertiaryContainer"),
        error = animatedColor(target.error, "error"),
        errorContainer = animatedColor(target.errorContainer, "errorContainer"),
        auroraAccent = animatedColor(target.auroraAccent, "auroraAccent"),
        auroraContainer = animatedColor(target.auroraContainer, "auroraContainer"),

        textPrimary = animatedColor(target.textPrimary, "textPrimary"),
        textSecondary = animatedColor(target.textSecondary, "textSecondary"),
        textMuted = animatedColor(target.textMuted, "textMuted"),
        textDim = animatedColor(target.textDim, "textDim"),

        biomeBasaltTop = animatedColor(target.biomeBasaltTop, "biomeBasaltTop"),
        biomeBasaltSide = animatedColor(target.biomeBasaltSide, "biomeBasaltSide"),
        biomeMeadowTop = animatedColor(target.biomeMeadowTop, "biomeMeadowTop"),
        biomeMeadowSide = animatedColor(target.biomeMeadowSide, "biomeMeadowSide"),
        biomeWetlandTop = animatedColor(target.biomeWetlandTop, "biomeWetlandTop"),
        biomeWetlandSide = animatedColor(target.biomeWetlandSide, "biomeWetlandSide"),
        biomeCrystalTop = animatedColor(target.biomeCrystalTop, "biomeCrystalTop"),
        biomeCrystalSide = animatedColor(target.biomeCrystalSide, "biomeCrystalSide"),
        biomeScorchedTop = animatedColor(target.biomeScorchedTop, "biomeScorchedTop"),
        biomeScorchedSide = animatedColor(target.biomeScorchedSide, "biomeScorchedSide"),

        worldHorizonTop = animatedColor(target.worldHorizonTop, "worldHorizonTop"),
        worldHorizonBottom = animatedColor(target.worldHorizonBottom, "worldHorizonBottom")
    )
}

private fun AgentOsPalette.toMaterialColorScheme(): ColorScheme = darkColorScheme(
    primary = primary,
    onPrimary = voidBg,
    primaryContainer = primaryContainer,
    onPrimaryContainer = primary,
    secondary = secondary,
    onSecondary = voidBg,
    secondaryContainer = secondaryContainer,
    onSecondaryContainer = secondary,
    tertiary = tertiary,
    onTertiary = voidBg,
    tertiaryContainer = tertiaryContainer,
    onTertiaryContainer = tertiary,
    error = error,
    onError = voidBg,
    errorContainer = errorContainer,
    onErrorContainer = error,
    background = voidBg,
    onBackground = textPrimary,
    surface = surfaceGlass,
    onSurface = textPrimary,
    surfaceVariant = surfaceElevated,
    onSurfaceVariant = textMuted,
    outline = gridLine,
    outlineVariant = gridLineSubtle
)

val AgentOsShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

object AgentOsTheme {
    val palette: AgentOsPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalAgentOsPalette.current

    val isEnterpriseFace: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalEnterpriseFace.current
}

@Composable
fun AgentOsTheme(
    isCleanBuyerFace: Boolean = false,
    content: @Composable () -> Unit
) {
    val palette = rememberAnimatedPalette(isCleanBuyerFace)
    CompositionLocalProvider(
        LocalAgentOsPalette provides palette,
        LocalEnterpriseFace provides isCleanBuyerFace
    ) {
        MaterialTheme(
            colorScheme = palette.toMaterialColorScheme(),
            typography = Typography,
            shapes = AgentOsShapes,
            content = content
        )
    }
}

package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AgentOsDarkColorScheme = darkColorScheme(
    primary = CyanSignal,
    onPrimary = ObsidianVoid,
    primaryContainer = CyanContainer,
    onPrimaryContainer = CyanSignal,
    secondary = BioEmerald,
    onSecondary = ObsidianVoid,
    secondaryContainer = EmeraldContainer,
    onSecondaryContainer = BioEmerald,
    tertiary = SolarAmber,
    onTertiary = ObsidianVoid,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = SolarAmber,
    error = ThermalCoral,
    onError = ObsidianVoid,
    errorContainer = CoralContainer,
    onErrorContainer = ThermalCoral,
    background = ObsidianVoid,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = TextMuted,
    outline = GridLine,
    outlineVariant = GridLineSubtle
)

val AgentOsShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun AgentOsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AgentOsDarkColorScheme,
        typography = Typography,
        shapes = AgentOsShapes,
        content = content
    )
}

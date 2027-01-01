package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Semantic dual-mode color palette for AgentOS.
 * Smoothly interpolated between [AuroraDawnPalette] (Internal Mode)
 * and [EnterpriseBuyerPalette] (Clean Enterprise Buyer Face).
 */
@Immutable
data class AgentOsPalette(
    // Abyss & Frosted Glass Surfaces
    val voidBg: Color,
    val voidDeep: Color,
    val surfaceGlass: Color,
    val surfaceElevated: Color,
    val surfaceOverlay: Color,
    val surfaceChrome: Color,
    val surfaceSubtle: Color,

    // Hairline Rules & Diagonal Specular Rim Borders
    val gridLine: Color,
    val gridLineSubtle: Color,
    val borderSpecStart: Color,
    val borderSpecEnd: Color,
    val borderInnerSheen: Color,

    // Atmospheric Radial Aurora Orbs
    val auroraGlowPrimary: Color,
    val auroraGlowSecondary: Color,
    val auroraGlowTertiary: Color,

    // Semantic Telemetry Accents
    val primary: Color,
    val primaryContainer: Color,
    val secondary: Color,
    val secondaryContainer: Color,
    val tertiary: Color,
    val tertiaryContainer: Color,
    val error: Color,
    val errorContainer: Color,
    val auroraAccent: Color,
    val auroraContainer: Color,

    // High-Contrast Typography Ramp
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val textDim: Color,

    // 3D Terrain & Biome Tones
    val biomeBasaltTop: Color,
    val biomeBasaltSide: Color,
    val biomeMeadowTop: Color,
    val biomeMeadowSide: Color,
    val biomeWetlandTop: Color,
    val biomeWetlandSide: Color,
    val biomeCrystalTop: Color,
    val biomeCrystalSide: Color,
    val biomeScorchedTop: Color,
    val biomeScorchedSide: Color,

    // Sky / Horizon Atmospheric Tint for 3D World Canvas
    val worldHorizonTop: Color,
    val worldHorizonBottom: Color
)

/**
 * Luminous Aquarius Aurora — Aurora Dawn Internal Mode
 * Deep indigo-abyss harmonizing with the #070E14 Aquarius app icon,
 * electric aqua luminosity, celestial violet depth, and solar gold accents.
 */
val AuroraDawnPalette = AgentOsPalette(
    voidBg = Color(0xFF060914),
    voidDeep = Color(0xFF040710),
    surfaceGlass = Color(0x9E101A33),      // ~62% translucent indigo glass
    surfaceElevated = Color(0xC2182647),   // ~76% elevated glass
    surfaceOverlay = Color(0xD90A1021),
    surfaceChrome = Color(0xD1080E1E),     // frosted top bar & nav bar
    surfaceSubtle = Color(0x52162340),

    gridLine = Color(0xFF283B60),
    gridLineSubtle = Color(0xFF182542),
    borderSpecStart = Color(0x662CE6F5),   // electric aqua specular glint
    borderSpecEnd = Color(0x38A78BFA),     // celestial violet fade
    borderInnerSheen = Color(0x26EDF4FF),

    auroraGlowPrimary = Color(0x2E2CE6F5),   // soft electric aqua orb
    auroraGlowSecondary = Color(0x2AA78BFA), // celestial violet nebula
    auroraGlowTertiary = Color(0x1FF5C451),  // distant solar gold wash

    primary = Color(0xFF2CE6F5),           // Electric Aqua
    primaryContainer = Color(0xFF0B3A4D),
    secondary = Color(0xFF3CF2B5),         // Aurora Mint
    secondaryContainer = Color(0xFF0C3B31),
    tertiary = Color(0xFFF5C451),          // Solar Gold
    tertiaryContainer = Color(0xFF42310B),
    error = Color(0xFFFF6B81),             // Luminous Coral
    errorContainer = Color(0xFF4A1826),
    auroraAccent = Color(0xFFA78BFA),      // Celestial Violet
    auroraContainer = Color(0xFF2C2054),

    textPrimary = Color(0xFFEDF4FF),
    textSecondary = Color(0xFFBDD0EA),
    textMuted = Color(0xFF93A8C8),
    textDim = Color(0xFF637A9C),

    biomeBasaltTop = Color(0xFF1C2740),
    biomeBasaltSide = Color(0xFF10182B),
    biomeMeadowTop = Color(0xFF153833),
    biomeMeadowSide = Color(0xFF0D2421),
    biomeWetlandTop = Color(0xFF0E2F47),
    biomeWetlandSide = Color(0xFF081D2E),
    biomeCrystalTop = Color(0xFF243056),
    biomeCrystalSide = Color(0xFF151E38),
    biomeScorchedTop = Color(0xFF36242E),
    biomeScorchedSide = Color(0xFF21141C),

    worldHorizonTop = Color(0xFF050814),
    worldHorizonBottom = Color(0xFF0C1832)
)

/**
 * Clean Enterprise Buyer Face
 * Executive slate-indigo abyss, crisp cerulean-teal signals,
 * verified emerald, champagne gold governance accents, and cool titanium borders.
 */
val EnterpriseBuyerPalette = AgentOsPalette(
    voidBg = Color(0xFF070D17),
    voidDeep = Color(0xFF050912),
    surfaceGlass = Color(0xA8111E30),      // ~66% executive slate glass
    surfaceElevated = Color(0xCC192A42),   // ~80% elevated slate
    surfaceOverlay = Color(0xE00B1424),
    surfaceChrome = Color(0xD6091220),     // executive frosted chrome
    surfaceSubtle = Color(0x5A162438),

    gridLine = Color(0xFF2A3C54),
    gridLineSubtle = Color(0xFF1B283A),
    borderSpecStart = Color(0x5738BDF8),   // precision cerulean glint
    borderSpecEnd = Color(0x3394A3B8),     // titanium platinum fade
    borderInnerSheen = Color(0x1FF0F5FA),

    auroraGlowPrimary = Color(0x2238BDF8),   // restrained cerulean haze
    auroraGlowSecondary = Color(0x1A64748B), // cool titanium depth
    auroraGlowTertiary = Color(0x14E5C17B),  // faint champagne warmth

    primary = Color(0xFF38BDF8),           // Precision Cerulean
    primaryContainer = Color(0xFF0F364F),
    secondary = Color(0xFF34D399),         // Verified Emerald
    secondaryContainer = Color(0xFF0C382A),
    tertiary = Color(0xFFE5C17B),          // Champagne Gold
    tertiaryContainer = Color(0xFF3B2F16),
    error = Color(0xFFF06464),             // Crisp Crimson
    errorContainer = Color(0xFF45191C),
    auroraAccent = Color(0xFF7B95B8),      // Titanium Blue
    auroraContainer = Color(0xFF223044),

    textPrimary = Color(0xFFF0F5FA),
    textSecondary = Color(0xFFC2D1E2),
    textMuted = Color(0xFF8FA6BE),
    textDim = Color(0xFF5F758C),

    biomeBasaltTop = Color(0xFF1E2938),
    biomeBasaltSide = Color(0xFF121A26),
    biomeMeadowTop = Color(0xFF16332D),
    biomeMeadowSide = Color(0xFF0E221E),
    biomeWetlandTop = Color(0xFF112C3E),
    biomeWetlandSide = Color(0xFF0A1D2A),
    biomeCrystalTop = Color(0xFF1F3047),
    biomeCrystalSide = Color(0xFF131F30),
    biomeScorchedTop = Color(0xFF302422),
    biomeScorchedSide = Color(0xFF1E1615),

    worldHorizonTop = Color(0xFF060B15),
    worldHorizonBottom = Color(0xFF0D1B2D)
)

// Backwards-compatible Luminous Aquarius Aurora static aliases
// (Prefer AgentOsTheme.palette inside @Composable scopes for live mode auto-shifting)
val ObsidianVoid = AuroraDawnPalette.voidBg
val ObsidianSurface = Color(0xFF101A33)
val ObsidianElevated = Color(0xFF182647)
val ObsidianOverlay = AuroraDawnPalette.surfaceOverlay
val GridLine = AuroraDawnPalette.gridLine
val GridLineSubtle = AuroraDawnPalette.gridLineSubtle

val CyanSignal = AuroraDawnPalette.primary
val CyanContainer = AuroraDawnPalette.primaryContainer
val BioEmerald = AuroraDawnPalette.secondary
val EmeraldContainer = AuroraDawnPalette.secondaryContainer
val SolarAmber = AuroraDawnPalette.tertiary
val AmberContainer = AuroraDawnPalette.tertiaryContainer
val ThermalCoral = AuroraDawnPalette.error
val CoralContainer = AuroraDawnPalette.errorContainer
val VioletCouncil = AuroraDawnPalette.auroraAccent
val VioletContainer = AuroraDawnPalette.auroraContainer

val TextPrimary = AuroraDawnPalette.textPrimary
val TextSecondary = AuroraDawnPalette.textSecondary
val TextMuted = AuroraDawnPalette.textMuted
val TextDim = AuroraDawnPalette.textDim

val BiomeBasaltTop = AuroraDawnPalette.biomeBasaltTop
val BiomeBasaltSide = AuroraDawnPalette.biomeBasaltSide
val BiomeMeadowTop = AuroraDawnPalette.biomeMeadowTop
val BiomeMeadowSide = AuroraDawnPalette.biomeMeadowSide
val BiomeWetlandTop = AuroraDawnPalette.biomeWetlandTop
val BiomeWetlandSide = AuroraDawnPalette.biomeWetlandSide
val BiomeCrystalTop = AuroraDawnPalette.biomeCrystalTop
val BiomeCrystalSide = AuroraDawnPalette.biomeCrystalSide
val BiomeScorchedTop = AuroraDawnPalette.biomeScorchedTop
val BiomeScorchedSide = AuroraDawnPalette.biomeScorchedSide

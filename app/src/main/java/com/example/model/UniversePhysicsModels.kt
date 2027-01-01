package com.example.model

/**
 * Real SI physical constants of the known universe mirrored into simulation units.
 */
object KnownUniverseConstants {
    const val SPEED_OF_LIGHT_MS = 299_792_458.0            // c (m/s)
    const val GRAVITATIONAL_G = 6.67430e-11                // G (N·m²/kg²)
    const val PLANCK_H = 6.62607015e-34                    // h (J·s)
    const val BOLTZMANN_KB = 1.380649e-23                  // k_B (J/K)
    const val STEFAN_BOLTZMANN = 5.670374419e-8            // σ (W·m⁻²·K⁻⁴)
    const val WIEN_B_NM_K = 2_897_771.955                  // b (nm·K)
    const val FINE_STRUCTURE_INV = 137.035999              // 1/α
    const val HUBBLE_H0 = 67.4                             // km/s/Mpc
    const val CMB_TEMP_K = 2.7255                          // T_CMB (K)
    const val SOLAR_CONSTANT_WM2 = 1361.0                  // S₀ (W/m²)
    const val EARTH_GRAVITY_MS2 = 9.80665                  // g (m/s²)
    const val AXIAL_TILT_DEG = 23.44f                      // ε (degrees)
    const val AVOGADRO = 6.02214076e23                     // N_A (mol⁻¹)
}

data class GravityWell(
    val id: String,
    val label: String,
    val gx: Float,
    val gz: Float,
    val massNormalized: Float, // relative mass driving Φ = -GM/r contour depth
    val potentialDepth: Float  // 0.1..1.0
)

data class ConstellationAnchor(
    val catalogId: String,
    val name: String,
    val kind: String,        // "STAR", "GALAXY", "BH"
    val raNorm: Float,       // 0..1 right ascension mapped across sky dome
    val decNorm: Float,      // 0..1 declination mapped across upper hemisphere
    val magnitude: Float,    // apparent brightness scaling
    val spectralHex: Long    // blackbody spectral tint (O/B blue, G gold, M red)
)

data class ForceBalance(
    val strongNuclear: Float = 1.0f,       // Relative 1.0
    val electromagnetic: Float = 0.0073f,  // α ≈ 1/137
    val weakNuclear: Float = 0.00018f,     // Scaled for real-time mutation visibility
    val gravityNorm: Float = 0.98f         // Mirrored g / 9.80665
)

data class KnownUniverseState(
    val cosmicAddress: String = "Laniakea › Virgo › Milky Way › Orion › Sol-III",
    val scaleFactorA: Float = 1.0000f,
    val hubbleFlowKms: Float = 67.4f,
    val orbitalAngleRad: Float = 0.65f,
    val axialTiltDeg: Float = KnownUniverseConstants.AXIAL_TILT_DEG,
    val solarIrradianceWm2: Float = 1361.0f,
    val surfaceGravityMs2: Float = 9.807f,
    val escapeVelocityKms: Float = 11.19f,
    val ambientCmbK: Float = 2.7255f,
    val planckPeakNm: Float = 9940f,
    val stefanBoltzmannWm2: Float = 408.8f,
    val boltzmannEntropyJK: Float = 1.38f,
    val speedOfLightRatio: Float = 1.0f,
    val massConservationPct: Float = 100.0f,
    val forces: ForceBalance = ForceBalance(),
    val gravityWells: List<GravityWell> = emptyList(),
    val constellations: List<ConstellationAnchor> = emptyList(),
    val mirrorPhysicsActive: Boolean = true,
    val lastPhysicsEvent: String = "Synced to Sol-III SI constants & FLRW metric.",
    // Planck ΛCDM Infinite Expanding Universe dynamics
    val darkEnergyOmegaLambda: Float = 0.685f,
    val matterOmegaM: Float = 0.315f,
    val decelerationQ0: Float = -0.527f,
    val cosmicAgeGyr: Float = 13.787f,
    val hubbleParameterNow: Float = 67.4f,
    val observableHorizonUnits: Float = 10.0f,
    val meanAgentRecession: Float = 0.0f,
    val meanAgentRedshiftZ: Float = 0.0f,
    val infiniteExpansionActive: Boolean = true,
    // Cosmic Macro-Event Engine state
    val magneticDipolePolarity: Int = 1,      // +1 Normal, -1 Reversed
    val geomagneticShieldPct: Float = 96.0f,
    val gravitationalStrain: Float = 0.0f,
    val activeMacroEvent: CosmicMacroEvent? = null,
    val macroEventHistory: List<CosmicMacroEvent> = emptyList(),
    // Real-time Quantum Field Tuning multipliers
    val expansionRateMultiplier: Float = 1.0f,
    val gravitationalConstantScale: Float = 1.0f,
    val quantumCouplingAlphaScale: Float = 1.0f
)

enum class CosmicEventType(val shortCode: String, val label: String) {
    STELLAR_FLARE("FLARE", "Stellar Flare"),
    MAGNETIC_REVERSAL("POLE", "Magnetic Reversal"),
    DARK_ENERGY_SURGE("Λ-SURGE", "Dark Energy Surge"),
    GRAVITATIONAL_WAVE("GWAVE", "Gravitational Wave"),
    SOLAR_MINIMUM("SOL-MIN", "Solar Minimum"),
    MICROMETEOR_SHOWER("METEOR", "Micrometeor Shower")
}

data class CosmicMacroEvent(
    val eventId: String,
    val type: CosmicEventType,
    val startTick: Long,
    val durationTicks: Int,
    val ticksRemaining: Int,
    val intensity: Float,
    val headline: String,
    val physicsImpact: String
)

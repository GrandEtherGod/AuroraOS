package com.example.sim

import com.example.model.AtomicChemistryState
import com.example.model.BiosphereState
import com.example.model.CosmicEventType
import com.example.model.CosmicMacroEvent
import com.example.model.ElementSymbol
import com.example.model.KnownUniverseState
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/**
 * Stochastic cosmological macro-event engine introducing real astrophysical
 * phenomena (stellar flares, geomagnetic pole reversals, dark energy surges,
 * gravitational waves, solar minima, and prebiotic micrometeor showers) into
 * the infinite ΛCDM universe simulation.
 */
object CosmicMacroEventEngine {

    private var eventSeq = 1
    private const val MAX_HISTORY = 16

    data class MacroStepOutcome(
        val universe: KnownUniverseState,
        val chemistry: AtomicChemistryState,
        val firedNewEvent: CosmicMacroEvent? = null
    )

    fun stepMacroEvents(
        universe: KnownUniverseState,
        biosphere: BiosphereState,
        nextTick: Long,
        rng: Random
    ): MacroStepOutcome {
        val currentActive = universe.activeMacroEvent
        var active = currentActive
        var history = universe.macroEventHistory
        var dipole = universe.magneticDipolePolarity
        var shield = universe.geomagneticShieldPct
        var strain = universe.gravitationalStrain
        var darkEnergyBoost = 0f
        var fired: CosmicMacroEvent? = null

        var atoms = biosphere.chemistry.atoms
        var tempK = biosphere.chemistry.ambientTempK
        var uvFlux = biosphere.chemistry.uvFlux

        // 1. Decay active macro-event or roll stochastic arrival
        if (active != null) {
            val remaining = active.ticksRemaining - 1
            active = if (remaining > 0) active.copy(ticksRemaining = remaining) else null
        } else {
            // ~5.5% chance per tick once calm so events feel lively and organic
            val chance = if (nextTick <= 6L) 0.14f else 0.055f
            if (rng.nextFloat() < chance) {
                fired = generateEvent(nextTick, dipole, rng)
                active = fired
                history = (listOf(fired) + history).take(MAX_HISTORY)
                if (fired.type == CosmicEventType.MAGNETIC_REVERSAL) {
                    dipole = -dipole
                }
                if (fired.type == CosmicEventType.MICROMETEOR_SHOWER) {
                    val m = atoms.toMutableMap()
                    m[ElementSymbol.C] = (m[ElementSymbol.C] ?: 0) + 12
                    m[ElementSymbol.P] = (m[ElementSymbol.P] ?: 0) + 6
                    m[ElementSymbol.Fe] = (m[ElementSymbol.Fe] ?: 0) + 8
                    m[ElementSymbol.Si] = (m[ElementSymbol.Si] ?: 0) + 10
                    atoms = m
                }
            }
        }

        // 2. Apply continuous physical field perturbations from the active event
        val intensity = active?.intensity ?: 0f
        when (active?.type) {
            CosmicEventType.STELLAR_FLARE -> {
                uvFlux = (uvFlux + 0.24f * intensity).coerceIn(0.15f, 1.0f)
                tempK = (tempK + 5.8f * intensity).coerceIn(260f, 360f)
                shield = (shield - 9f * intensity).coerceIn(32f, 100f)
                strain = 0f
            }
            CosmicEventType.MAGNETIC_REVERSAL -> {
                // Shield collapses temporarily during dipole flip, accelerating cosmic-ray mutations
                shield = (42f + 22f * abs(sin(nextTick * 0.45f))).coerceIn(28f, 100f)
                uvFlux = (uvFlux + 0.12f * intensity).coerceIn(0.15f, 1.0f)
                strain = 0f
            }
            CosmicEventType.DARK_ENERGY_SURGE -> {
                darkEnergyBoost = 0.22f * intensity
                shield = (shield + 1.5f).coerceAtMost(100f)
                strain = 0.35f * intensity
            }
            CosmicEventType.GRAVITATIONAL_WAVE -> {
                strain = (0.75f * intensity * (0.6f + 0.4f * abs(sin(nextTick * 0.9f)))).coerceIn(0f, 1f)
                shield = (shield + 1.2f).coerceAtMost(100f)
            }
            CosmicEventType.SOLAR_MINIMUM -> {
                uvFlux = (uvFlux - 0.18f * intensity).coerceIn(0.12f, 1.0f)
                tempK = (tempK - 4.2f * intensity).coerceIn(258f, 345f)
                shield = (shield + 2.5f).coerceAtMost(100f)
                strain = 0f
            }
            CosmicEventType.MICROMETEOR_SHOWER -> {
                tempK = (tempK + 1.2f * intensity).coerceIn(260f, 350f)
                shield = (shield - 2.0f * intensity).coerceIn(45f, 100f)
                strain = 0.15f * intensity
            }
            null -> {
                shield = (shield + 2.4f).coerceAtMost(98f)
                strain = (strain * 0.6f).coerceAtLeast(0f)
            }
        }

        val updatedUniverse = universe.copy(
            activeMacroEvent = active,
            macroEventHistory = history,
            magneticDipolePolarity = dipole,
            geomagneticShieldPct = shield,
            gravitationalStrain = strain,
            darkEnergyOmegaLambda = if (darkEnergyBoost > 0f) {
                (0.685f + darkEnergyBoost).coerceAtMost(0.95f)
            } else {
                // Smoothly relax Λ back toward Planck 2018 baseline 0.685
                universe.darkEnergyOmegaLambda + (0.685f - universe.darkEnergyOmegaLambda) * 0.18f
            },
            solarIrradianceWm2 = when (active?.type) {
                CosmicEventType.STELLAR_FLARE -> (universe.solarIrradianceWm2 * (1f + 0.28f * intensity)).coerceAtMost(2150f)
                CosmicEventType.SOLAR_MINIMUM -> (universe.solarIrradianceWm2 * (1f - 0.22f * intensity)).coerceAtLeast(780f)
                else -> universe.solarIrradianceWm2
            },
            lastPhysicsEvent = active?.let { "${it.type.shortCode}: ${it.headline}" } ?: universe.lastPhysicsEvent
        )

        val updatedChem = biosphere.chemistry.copy(
            atoms = atoms,
            ambientTempK = tempK,
            uvFlux = uvFlux
        )

        return MacroStepOutcome(
            universe = updatedUniverse,
            chemistry = updatedChem,
            firedNewEvent = fired
        )
    }

    fun triggerManualEvent(
        universe: KnownUniverseState,
        biosphere: BiosphereState,
        tick: Long,
        preferredType: CosmicEventType? = null,
        rng: Random = Random(System.currentTimeMillis())
    ): MacroStepOutcome {
        val type = preferredType ?: CosmicEventType.entries.random(rng)
        val ev = generateEvent(tick, universe.magneticDipolePolarity, rng, forcedType = type)
        val dipole = if (ev.type == CosmicEventType.MAGNETIC_REVERSAL) {
            -universe.magneticDipolePolarity
        } else universe.magneticDipolePolarity
        var atoms = biosphere.chemistry.atoms
        if (ev.type == CosmicEventType.MICROMETEOR_SHOWER) {
            val m = atoms.toMutableMap()
            m[ElementSymbol.C] = (m[ElementSymbol.C] ?: 0) + 12
            m[ElementSymbol.P] = (m[ElementSymbol.P] ?: 0) + 6
            m[ElementSymbol.Fe] = (m[ElementSymbol.Fe] ?: 0) + 8
            m[ElementSymbol.Si] = (m[ElementSymbol.Si] ?: 0) + 10
            atoms = m
        }
        return MacroStepOutcome(
            universe = universe.copy(
                activeMacroEvent = ev,
                macroEventHistory = (listOf(ev) + universe.macroEventHistory).take(MAX_HISTORY),
                magneticDipolePolarity = dipole,
                geomagneticShieldPct = if (ev.type == CosmicEventType.MAGNETIC_REVERSAL) 44f else universe.geomagneticShieldPct,
                gravitationalStrain = if (ev.type == CosmicEventType.GRAVITATIONAL_WAVE) 0.85f else universe.gravitationalStrain,
                darkEnergyOmegaLambda = if (ev.type == CosmicEventType.DARK_ENERGY_SURGE) 0.86f else universe.darkEnergyOmegaLambda,
                lastPhysicsEvent = "${ev.type.shortCode}: ${ev.headline}"
            ),
            chemistry = biosphere.chemistry.copy(
                atoms = atoms,
                uvFlux = if (ev.type == CosmicEventType.STELLAR_FLARE) 0.96f else biosphere.chemistry.uvFlux
            ),
            firedNewEvent = ev
        )
    }

    private fun generateEvent(
        tick: Long,
        currentDipole: Int,
        rng: Random,
        forcedType: CosmicEventType? = null
    ): CosmicMacroEvent {
        eventSeq++
        val type = forcedType ?: CosmicEventType.entries.random(rng)
        val intensity = (0.55f + rng.nextFloat() * 0.45f).coerceIn(0.4f, 1.0f)
        val duration = when (type) {
            CosmicEventType.STELLAR_FLARE -> 7 + rng.nextInt(5)
            CosmicEventType.MAGNETIC_REVERSAL -> 12 + rng.nextInt(6)
            CosmicEventType.DARK_ENERGY_SURGE -> 10 + rng.nextInt(6)
            CosmicEventType.GRAVITATIONAL_WAVE -> 8 + rng.nextInt(5)
            CosmicEventType.SOLAR_MINIMUM -> 11 + rng.nextInt(5)
            CosmicEventType.MICROMETEOR_SHOWER -> 6 + rng.nextInt(4)
        }
        val (headline, impact) = when (type) {
            CosmicEventType.STELLAR_FLARE ->
                "X-Class Coronal Mass Ejection" to "+UV flux, +${(5.8f * intensity).toInt()}K temp, raised mutations"
            CosmicEventType.MAGNETIC_REVERSAL -> {
                val target = if (currentDipole >= 0) "S→N" else "N→S"
                "Geomagnetic Dipole Inversion ($target)" to "Shield weakened · aurora storm · cosmic ray flux"
            }
            CosmicEventType.DARK_ENERGY_SURGE ->
                "Vacuum Energy Λ Surge" to "Accelerated a(t) expansion & Hubble flow H(a)"
            CosmicEventType.GRAVITATIONAL_WAVE ->
                "Binary Merger Quadrupole Ripple" to "Spacetime strain h=${"%.2f".format(intensity * 0.85f)} sweeping grid"
            CosmicEventType.SOLAR_MINIMUM ->
                "Grand Solar Minimum" to "Lower irradiance, cooler climate, redward Wien peak"
            CosmicEventType.MICROMETEOR_SHOWER ->
                "Carbonaceous Chondrite Shower" to "+12C +6P +8Fe +10Si delivered to conserved pool"
        }
        return CosmicMacroEvent(
            eventId = "cos-$eventSeq",
            type = type,
            startTick = tick,
            durationTicks = duration,
            ticksRemaining = duration,
            intensity = intensity,
            headline = headline,
            physicsImpact = impact
        )
    }
}

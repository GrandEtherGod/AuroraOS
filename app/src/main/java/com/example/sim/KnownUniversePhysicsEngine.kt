package com.example.sim

import com.example.model.AgentManifest
import com.example.model.BiosphereState
import com.example.model.ConstellationAnchor
import com.example.model.ForceBalance
import com.example.model.GravityWell
import com.example.model.KnownUniverseConstants
import com.example.model.KnownUniverseState
import com.example.model.WorldStructure
import com.example.model.WorldTile
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Mirrors real known-universe astrophysics, thermodynamics, electromagnetism, and
 * gravitation directly onto the simulated multi-agent world each tick.
 */
object KnownUniversePhysicsEngine {

    private val knownSkyCatalog = listOf(
        ConstellationAnchor("α UMi", "Polaris", "STAR", 0.48f, 0.14f, 0.92f, 0xFFFFF0C8),
        ConstellationAnchor("α CMa", "Sirius", "STAR", 0.24f, 0.34f, 1.00f, 0xFFBAE8FF),
        ConstellationAnchor("α Lyr", "Vega", "STAR", 0.72f, 0.22f, 0.95f, 0xFFC5F2FF),
        ConstellationAnchor("α Ori", "Betelgeuse", "STAR", 0.16f, 0.26f, 0.88f, 0xFFFF9B73),
        ConstellationAnchor("β Ori", "Rigel", "STAR", 0.32f, 0.20f, 0.90f, 0xFF8BE4FF),
        ConstellationAnchor("α Cen", "Alpha Cen", "STAR", 0.84f, 0.36f, 0.92f, 0xFFFFE49E),
        ConstellationAnchor("M31", "Andromeda", "GALAXY", 0.62f, 0.12f, 0.84f, 0xFFD9C7FF),
        ConstellationAnchor("Sgr A*", "Galactic Core", "BH", 0.56f, 0.30f, 0.96f, 0xFFFFC857)
    )

    fun createInitialUniverse(
        tiles: List<WorldTile>,
        structures: List<WorldStructure>
    ): KnownUniverseState {
        val wells = computeGravityWells(tiles, structures)
        return KnownUniverseState(
            gravityWells = wells,
            constellations = knownSkyCatalog,
            lastPhysicsEvent = "Mapped Sol-III orbit, 8 sky anchors & ${wells.size} spacetime wells."
        )
    }

    fun stepUniverse(
        current: KnownUniverseState,
        nextTick: Long,
        biosphere: BiosphereState,
        tiles: List<WorldTile>,
        structures: List<WorldStructure>,
        agents: List<AgentManifest>
    ): KnownUniverseState {
        val base = if (current.constellations.isEmpty()) {
            createInitialUniverse(tiles, structures)
        } else current

        // 1. Keplerian orbital sweep & axial tilt seasonal solar irradiance (1361 W/m² base)
        val orbitalRad = ((base.orbitalAngleRad + 0.036f) % (2f * PI.toFloat()))
        val tiltRad = Math.toRadians(KnownUniverseConstants.AXIAL_TILT_DEG.toDouble()).toFloat()
        val incidenceCos = (0.76f + 0.24f * cos(orbitalRad) * cos(tiltRad)).coerceIn(0.45f, 1.0f)
        val solarIrradiance = (KnownUniverseConstants.SOLAR_CONSTANT_WM2.toFloat() * incidenceCos)

        // 2. Thermal blackbody laws: Wien's displacement law (λ = b/T) & Stefan-Boltzmann (σT⁴)
        val tempK = biosphere.chemistry.ambientTempK.coerceIn(220f, 380f)
        val wienPeakNm = (KnownUniverseConstants.WIEN_B_NM_K / tempK.toDouble()).toFloat()
        val stefanBoltzmann = (KnownUniverseConstants.STEFAN_BOLTZMANN * tempK.toDouble().pow(4.0)).toFloat()

        // 3. Gravitational coupling: real world mass density scaled by tuned G multiplier
        val gScale = base.gravitationalConstantScale.coerceIn(0.2f, 3.5f)
        val avgElev = if (tiles.isNotEmpty()) tiles.map { it.elevation }.average().toFloat() else 0.5f
        val massRatio = ((0.94f + avgElev * 0.06f + structures.size * 0.0024f) * gScale).coerceIn(0.18f, 3.8f)
        val surfaceG = KnownUniverseConstants.EARTH_GRAVITY_MS2.toFloat() * massRatio
        val escapeVelKms = 11.186f * sqrt(massRatio)

        // 4. Friedmann-Lemaître-Robertson-Walker (FLRW) ΛCDM Infinite Accelerating Expansion
        val omegaLambda = base.darkEnergyOmegaLambda.coerceIn(0.05f, 1.50f)
        val omegaM = base.matterOmegaM
        val expMult = base.expansionRateMultiplier.coerceIn(0.0f, 4.0f)
        val aPrev = base.scaleFactorA.coerceAtLeast(1.0f)
        val eFactorPrev = sqrt((omegaM / aPrev.toDouble().pow(3.0) + omegaLambda).coerceAtLeast(0.01)).toFloat()
        // Accelerating scale growth a(t) unboundedly (never clamped!) when infiniteExpansionActive is ON
        val da = if (base.infiniteExpansionActive && expMult > 0f) {
            aPrev * eFactorPrev * 0.0042f * expMult
        } else 0f
        val scaleA = aPrev + da
        val eSq = (omegaM / scaleA.toDouble().pow(3.0) + omegaLambda).toFloat().coerceAtLeast(0.01f)
        val qNow = (0.5f * (omegaM / scaleA.toDouble().pow(3.0)).toFloat() - omegaLambda) / eSq
        val hubbleLocal = KnownUniverseConstants.HUBBLE_H0.toFloat() * sqrt(eSq) * (if (expMult > 0f) expMult else 0f)
        val horizonUnits = 10.0f * scaleA
        val cosmicAge = base.cosmicAgeGyr + if (base.infiniteExpansionActive) 0.00012f * scaleA * expMult else 0f

        // Real cosmological redshift z = a(t)/a₀ - 1 & Hubble recession v = H(a) * r
        val redshiftZ = (scaleA - 1.0f).coerceAtLeast(0f)
        val halfGrid = 4.5f
        val meanRecession = if (agents.isNotEmpty() && base.infiniteExpansionActive) {
            agents.map { a ->
                val d = sqrt((a.position.x - halfGrid).pow(2) + (a.position.z - halfGrid).pow(2))
                d * (hubbleLocal / 100f) * 0.015f
            }.average().toFloat()
        } else 0f

        // 5. Boltzmann microstate entropy S = k_B · ln(Ω) scaled to display J/K (dimensionless x10⁻²³)
        val molStates = biosphere.chemistry.molecules.values.sum().coerceAtLeast(1)
        val bioStates = (biosphere.fauna.size + agents.size + structures.size).coerceAtLeast(1)
        val entropyMicro = ln((molStates * bioStates + 1).toDouble()).toFloat()

        // 6. Spacetime curvature gravity wells Φ = -GM/r from densest structures
        val wells = computeGravityWells(tiles, structures, gScale)

        // 7. Weak/EM force balance coupled to live solar UV + molecular counts + tuned α scale
        val alphaScale = base.quantumCouplingAlphaScale.coerceIn(0.5f, 2.0f)
        val weakScale = (0.00014f + (solarIrradiance / 1361f) * 0.00009f + biosphere.chemistry.uvFlux * 0.00008f) * alphaScale

        val eventNote = when {
            nextTick % 10L == 0L -> "ΛCDM a(t)=${"%.3f".format(scaleA)} · z=${"%.3f".format(redshiftZ)} · R_H=${"%.1f".format(horizonUnits)}"
            nextTick % 7L == 0L -> "Solar ${solarIrradiance.toInt()} W/m² · g=${"%.2f".format(surfaceG)} m/s² · q=${"%.2f".format(qNow)}"
            else -> "H(a)=${"%.1f".format(hubbleLocal)} km/s/Mpc · ${wells.size} wells · G=${"%.2f".format(gScale)}×"
        }

        return base.copy(
            scaleFactorA = scaleA,
            hubbleFlowKms = hubbleLocal,
            orbitalAngleRad = orbitalRad,
            solarIrradianceWm2 = solarIrradiance,
            surfaceGravityMs2 = surfaceG,
            escapeVelocityKms = escapeVelKms,
            planckPeakNm = wienPeakNm,
            stefanBoltzmannWm2 = stefanBoltzmann,
            boltzmannEntropyJK = entropyMicro,
            massConservationPct = 100.0f,
            forces = ForceBalance(
                strongNuclear = 1.0f,
                electromagnetic = (1.0 / KnownUniverseConstants.FINE_STRUCTURE_INV).toFloat() * alphaScale,
                weakNuclear = weakScale,
                gravityNorm = massRatio
            ),
            gravityWells = wells,
            lastPhysicsEvent = eventNote,
            decelerationQ0 = qNow,
            cosmicAgeGyr = cosmicAge,
            hubbleParameterNow = hubbleLocal,
            observableHorizonUnits = horizonUnits,
            meanAgentRecession = meanRecession,
            meanAgentRedshiftZ = redshiftZ
        )
    }

    /**
     * Applies real Hubble-law metric expansion (v_rec = H(a) · d_comoving) to autonomous
     * agents while preserving safe comoving viewport framing so agents remain observable
     * even as cosmic proper distance and redshift z grow without bound.
     */
    fun applyHubbleDriftToPosition(
        x: Float,
        z: Float,
        gridSize: Int,
        universe: KnownUniverseState
    ): Pair<Float, Float> {
        if (!universe.infiniteExpansionActive) return x to z
        val cx = (gridSize - 1) * 0.5f
        val cz = (gridSize - 1) * 0.5f
        val dx = x - cx
        val dz = z - cz
        val driftFrac = ((universe.hubbleParameterNow / 67.4f) * 0.0045f).coerceAtMost(0.032f)
        val nx = (x + dx * driftFrac).coerceIn(0.3f, gridSize - 0.7f)
        val nz = (z + dz * driftFrac).coerceIn(0.3f, gridSize - 0.7f)
        return nx to nz
    }

    private fun computeGravityWells(
        tiles: List<WorldTile>,
        structures: List<WorldStructure>,
        gScale: Float = 1.0f
    ): List<GravityWell> {
        val sortedByMass = structures.sortedByDescending { it.level * 10 + it.integrity.toInt() }.take(5)
        if (sortedByMass.isNotEmpty()) {
            return sortedByMass.map { s ->
                val mass = ((0.45f + s.level * 0.16f) * gScale).coerceIn(0.2f, 3.2f)
                GravityWell(
                    id = s.structureId,
                    label = s.type.label.take(8).uppercase(),
                    gx = s.gx.toFloat(),
                    gz = s.gz.toFloat(),
                    massNormalized = mass,
                    potentialDepth = (mass / 1.8f).coerceIn(0.15f, 1.0f)
                )
            }
        }
        val peak = tiles.maxByOrNull { it.elevation } ?: return emptyList()
        return listOf(
            GravityWell("well-core", "CORE", peak.gx.toFloat(), peak.gz.toFloat(), 0.7f * gScale, (0.6f * gScale).coerceIn(0.15f, 1.0f))
        )
    }
}

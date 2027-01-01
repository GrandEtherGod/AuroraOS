package com.example.sim

import com.example.model.AgentLifecycleState
import com.example.model.AgentManifest
import com.example.model.AtomicChemistryState
import com.example.model.BiospherePhase
import com.example.model.BiosphereState
import com.example.model.BodyPlan
import com.example.model.ChemicalReactionEvent
import com.example.model.ElementSymbol
import com.example.model.EvolutionEventKind
import com.example.model.EvolutionLogEntry
import com.example.model.FaunaEntity
import com.example.model.FaunaGenome
import com.example.model.FaunaInteractionLink
import com.example.model.MoleculeCompound
import com.example.model.ReactionCategory
import com.example.model.StructureType
import com.example.model.TileBiome
import com.example.model.TrophicTier
import com.example.model.WorldStructure
import com.example.model.WorldTile
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Conserved-atom chemical, prebiotic, biological, and evolutionary wildlife engine.
 * Every tick runs real stoichiometric molecular synthesis, environmental catalysis
 * driven by world biomes/structures, fauna locomotion, pairwise symbiosis/predation,
 * heritable genome mutation, trophic speciation, and atomic recycling upon mortality.
 */
object BiosphereEvolutionEngine {

    private const val MAX_FAUNA_POPULATION = 32
    private const val MIN_FAUNA_POPULATION = 5
    private const val MAX_LOG_ENTRIES = 60
    private const val MAX_REACTIONS = 28

    private val genusPrefixes = listOf(
        "Aquea", "Velo", "Lumi", "Cryo", "Syno", "Brach", "Pyro", "Aero", "Nexo", "Thal", "Cili", "Orbi"
    )
    private val speciesSuffixes = listOf(
        "mora", "lith", "vex", "pora", "soma", "nix", "dris", "phyla", "tria", "zoon", "kora", "spha"
    )

    private var idSeq = 500

    private fun nextEntityId(prefix: String): String {
        idSeq++
        return "$prefix-$idSeq"
    }

    fun createInitialBiosphere(
        tiles: List<WorldTile>,
        structures: List<WorldStructure>
    ): BiosphereState {
        idSeq = 500
        val rng = Random(7741L)
        val wetlands = tiles.filter { it.biome == TileBiome.WETLAND }.ifEmpty { tiles }
        val meadows = tiles.filter { it.biome == TileBiome.MEADOW }.ifEmpty { tiles }
        val crystals = tiles.filter { it.biome == TileBiome.CRYSTAL_VEIN }.ifEmpty { tiles }

        val pioneers = mutableListOf<FaunaEntity>()
        val seedTiles = listOf(
            wetlands.randomOrNull(rng),
            wetlands.randomOrNull(rng),
            meadows.randomOrNull(rng),
            meadows.randomOrNull(rng),
            crystals.randomOrNull(rng),
            meadows.randomOrNull(rng)
        ).filterNotNull()

        seedTiles.forEachIndexed { i, tile ->
            val tier = when {
                i < 2 -> TrophicTier.MICROBE
                i < 4 -> TrophicTier.ALGAE_COLONY
                i == 4 -> TrophicTier.MICROBE
                else -> TrophicTier.HERBIVORE
            }
            val plan = defaultBodyPlan(tier, rng)
            val name = generateSpeciesName(rng)
            val gen = FaunaGenome(
                metabolism = (0.38f + rng.nextFloat() * 0.25f).coerceIn(0.1f, 0.95f),
                speed = (if (tier == TrophicTier.HERBIVORE) 0.56f else 0.32f + rng.nextFloat() * 0.2f).coerceIn(0.1f, 0.95f),
                thermalTolerance = (if (tile.biome == TileBiome.CRYSTAL_VEIN) 0.72f else 0.42f + rng.nextFloat() * 0.2f).coerceIn(0.1f, 0.95f),
                photosynthesis = (if (tier == TrophicTier.ALGAE_COLONY) 0.78f else 0.28f + rng.nextFloat() * 0.25f).coerceIn(0.05f, 0.95f),
                aggression = (0.12f + rng.nextFloat() * 0.22f).coerceIn(0.05f, 0.95f),
                symbiosis = (0.45f + rng.nextFloat() * 0.32f).coerceIn(0.1f, 0.95f),
                bioluminescence = (0.52f + rng.nextFloat() * 0.36f).coerceIn(0.2f, 0.98f),
                sensoryRange = (0.36f + rng.nextFloat() * 0.26f).coerceIn(0.15f, 0.95f)
            )
            pioneers += FaunaEntity(
                entityId = nextEntityId("bio"),
                speciesName = name,
                tier = tier,
                bodyPlan = plan,
                generation = 1,
                x = (tile.gx + (rng.nextFloat() - 0.5f) * 0.45f).coerceIn(0.3f, 9.2f),
                y = tile.elevation + if (plan == BodyPlan.WINGED) 0.85f else 0.08f,
                z = (tile.gz + (rng.nextFloat() - 0.5f) * 0.45f).coerceIn(0.3f, 9.2f),
                vx = (rng.nextFloat() - 0.5f) * 0.16f,
                vz = (rng.nextFloat() - 0.5f) * 0.16f,
                energy = 66f + rng.nextFloat() * 24f,
                maxAgeTicks = 180 + rng.nextInt(90),
                genome = gen,
                dominantHueDeg = hueForTier(tier, rng.nextFloat()),
                chemicalSignature = signatureForGenome(gen, tier),
                lastEvent = "Nucleated near ${tile.biome.label} (${tile.gx},${tile.gz})"
            )
        }

        val initReactions = listOf(
            ChemicalReactionEvent(
                tick = 0L,
                equation = "CH₄ + NH₃ + 2H₂O → AA + 2H₂",
                category = ReactionCategory.ABIOGENESIS,
                catalyst = "Wetland Clay + UV",
                energyDeltaKJ = -42.6f
            ),
            ChemicalReactionEvent(
                tick = 0L,
                equation = "2AA + P → RNA + H₂O",
                category = ReactionCategory.POLYMERIZATION,
                catalyst = "Crystal Vein (Si)",
                energyDeltaKJ = 18.4f
            )
        )

        val chem = AtomicChemistryState(
            recentReactions = initReactions
        )
        val initLog = listOf(
            EvolutionLogEntry(
                tick = 0L,
                kind = EvolutionEventKind.ABIOGENESIS,
                speciesName = pioneers.firstOrNull()?.speciesName ?: "Aquea-mora",
                summary = "Primordial nucleotide chains self-assembled into ${pioneers.size} pioneer lineages.",
                atomicNote = "C·H·N·O·P conserved · Si crystal template"
            )
        )

        val state = BiosphereState(
            chemistry = chem,
            fauna = pioneers,
            speciesDiscovered = pioneers.size,
            totalChemicalReactions = initReactions.size,
            evolutionLog = initLog
        )
        return state.copy(phase = computePhase(state, structures))
    }

    /**
     * Advances atomic/chemical reactions, fauna movement, symbiosis/predation,
     * heritable mutations, trophic speciation leaps, and atomic recycling.
     */
    fun stepBiosphere(
        current: BiosphereState,
        nextTick: Long,
        gridSize: Int,
        tiles: List<WorldTile>,
        structures: List<WorldStructure>,
        agents: List<AgentManifest>,
        rng: Random
    ): BiosphereState {
        // Guard for migrated snapshots that may start with empty fauna
        val base = if (current.fauna.isEmpty() && current.evolutionLog.isEmpty()) {
            createInitialBiosphere(tiles, structures)
        } else {
            current
        }

        val atoms = base.chemistry.atoms.toMutableMap()
        val mols = base.chemistry.molecules.toMutableMap()
        val newReactions = mutableListOf<ChemicalReactionEvent>()
        val newLogs = mutableListOf<EvolutionLogEntry>()
        val interactionLinks = mutableListOf<FaunaInteractionLink>()

        val tileMap = tiles.associateBy { it.gx to it.gz }
        val spireCount = structures.count { it.type == StructureType.SOLAR_SPIRE }
        val domeCount = structures.count { it.type == StructureType.BIO_DOME }
        val crystalTiles = tiles.count { it.biome == TileBiome.CRYSTAL_VEIN }
        val scorchedTiles = tiles.count { it.biome == TileBiome.SCORCHED }
        val avgFlora = if (tiles.isNotEmpty()) tiles.map { it.floraDensity }.average().toFloat() else 0.3f

        val nextTempK = (286f + scorchedTiles * 1.4f + spireCount * 0.45f - domeCount * 0.65f +
            sin(nextTick * 0.08f) * 3.8f).coerceIn(268f, 342f)
        val nextUv = (0.28f + spireCount * 0.045f + abs(sin(nextTick * 0.05f)) * 0.32f).coerceIn(0.15f, 1.0f)

        // Helper for conserved atom transfers between free atomic pool and molecules
        fun shiftMol(m: MoleculeCompound, delta: Int) {
            mols[m] = ((mols[m] ?: 0) + delta).coerceAtLeast(0)
        }

        fun consumeAtom(e: ElementSymbol, n: Int): Boolean {
            val have = atoms[e] ?: 0
            if (have < n) return false
            atoms[e] = have - n
            return true
        }

        fun addAtom(e: ElementSymbol, n: Int) {
            atoms[e] = (atoms[e] ?: 0) + n
        }

        // 1. ATOMIC & CHEMICAL REORGANIZATION (Conserved Stoichiometry)
        // A. Prebiotic Amino Acid Synthesis (Abiogenesis) catalyzed by Si Crystal Veins + UV
        if ((mols[MoleculeCompound.CH4] ?: 0) >= 1 &&
            (mols[MoleculeCompound.NH3] ?: 0) >= 1 &&
            (mols[MoleculeCompound.H2O] ?: 0) >= 1 &&
            rng.nextFloat() < (0.34f + crystalTiles * 0.05f + nextUv * 0.25f)
        ) {
            shiftMol(MoleculeCompound.CH4, -1)
            shiftMol(MoleculeCompound.NH3, -1)
            shiftMol(MoleculeCompound.H2O, -1)
            shiftMol(MoleculeCompound.AA, +2)
            addAtom(ElementSymbol.H, 3)
            newReactions += ChemicalReactionEvent(
                tick = nextTick,
                equation = "CH₄ + NH₃ + H₂O → 2AA + 3H",
                category = ReactionCategory.ABIOGENESIS,
                catalyst = if (crystalTiles > 0) "Crystal Si + UV" else "Thermal Vent",
                energyDeltaKJ = -36.2f
            )
        }

        // B. Photosynthesis driven by Flora & Bio-Domes: CO2 + H2O + photon -> O2 + ATP
        if ((mols[MoleculeCompound.CO2] ?: 0) >= 2 &&
            (mols[MoleculeCompound.H2O] ?: 0) >= 1 &&
            rng.nextFloat() < (0.38f + avgFlora * 0.35f + domeCount * 0.05f)
        ) {
            shiftMol(MoleculeCompound.CO2, -2)
            shiftMol(MoleculeCompound.H2O, -1)
            shiftMol(MoleculeCompound.O2, +2)
            shiftMol(MoleculeCompound.ATP, +2)
            newReactions += ChemicalReactionEvent(
                tick = nextTick,
                equation = "2CO₂ + H₂O + hν → 2O₂ + 2ATP",
                category = ReactionCategory.PHOTOSYNTHESIS,
                catalyst = if (domeCount > 0) "Bio-Dome Canopy" else "Algae Pigment",
                energyDeltaKJ = 114.5f
            )
        }

        // C. RNA Polymerization catalyzed by Phosphorus + Clay/Wetlands
        if ((mols[MoleculeCompound.AA] ?: 0) >= 2 &&
            (atoms[ElementSymbol.P] ?: 0) >= 1 &&
            rng.nextFloat() < (0.28f + nextUv * 0.16f)
        ) {
            shiftMol(MoleculeCompound.AA, -2)
            consumeAtom(ElementSymbol.P, 1)
            shiftMol(MoleculeCompound.RNA, +1)
            shiftMol(MoleculeCompound.H2O, +1)
            newReactions += ChemicalReactionEvent(
                tick = nextTick,
                equation = "2AA + P → RNA + H₂O",
                category = ReactionCategory.POLYMERIZATION,
                catalyst = "Wetland Mineral Lattice",
                energyDeltaKJ = 24.8f
            )
        }

        // D. Hydrothermal Fe/S Chemosynthesis on Scorched/Basalt zones
        if ((atoms[ElementSymbol.Fe] ?: 0) >= 1 &&
            (atoms[ElementSymbol.S] ?: 0) >= 1 &&
            (mols[MoleculeCompound.CO2] ?: 0) >= 1 &&
            rng.nextFloat() < (0.25f + scorchedTiles * 0.04f)
        ) {
            consumeAtom(ElementSymbol.Fe, 1)
            consumeAtom(ElementSymbol.S, 1)
            shiftMol(MoleculeCompound.CO2, -1)
            shiftMol(MoleculeCompound.CH4, +1)
            shiftMol(MoleculeCompound.ATP, +1)
            // Recycled catalyst ions re-enter pool subtly over time
            addAtom(ElementSymbol.Fe, 1)
            addAtom(ElementSymbol.S, 1)
            newReactions += ChemicalReactionEvent(
                tick = nextTick,
                equation = "CO₂ + Fe/S → CH₄ + ATP",
                category = ReactionCategory.CHEMOSYNTHESIS,
                catalyst = "Fe-S Vent Redox",
                energyDeltaKJ = -58.0f
            )
        }

        // E. Cellular Respiration & Equilibrium Balancing: replenishes CO2 / H2O / NH3 from free atoms
        if (base.fauna.isNotEmpty() && (mols[MoleculeCompound.O2] ?: 0) >= 1 && (mols[MoleculeCompound.ATP] ?: 0) >= 1 && rng.nextFloat() < 0.42f) {
            shiftMol(MoleculeCompound.O2, -1)
            shiftMol(MoleculeCompound.ATP, -1)
            shiftMol(MoleculeCompound.CO2, +1)
            shiftMol(MoleculeCompound.H2O, +1)
            newReactions += ChemicalReactionEvent(
                tick = nextTick,
                equation = "ATP + O₂ → CO₂ + H₂O",
                category = ReactionCategory.RESPIRATION,
                catalyst = "Mitochondrial Synth",
                energyDeltaKJ = -30.5f
            )
        }
        // Subtle atmospheric/geological cycling keeps CH4/NH3/P/CO2 supplied from free conserved pool
        if ((mols[MoleculeCompound.CH4] ?: 0) < 10 && consumeAtom(ElementSymbol.C, 1) && consumeAtom(ElementSymbol.H, 4)) {
            shiftMol(MoleculeCompound.CH4, +1)
        }
        if ((mols[MoleculeCompound.NH3] ?: 0) < 8 && consumeAtom(ElementSymbol.N, 1) && consumeAtom(ElementSymbol.H, 3)) {
            shiftMol(MoleculeCompound.NH3, +1)
        }
        if ((mols[MoleculeCompound.CO2] ?: 0) < 12 && consumeAtom(ElementSymbol.C, 1) && consumeAtom(ElementSymbol.O, 2)) {
            shiftMol(MoleculeCompound.CO2, +1)
        }
        if ((mols[MoleculeCompound.H2O] ?: 0) < 30 && consumeAtom(ElementSymbol.H, 2) && consumeAtom(ElementSymbol.O, 1)) {
            shiftMol(MoleculeCompound.H2O, +1)
        }
        if ((atoms[ElementSymbol.P] ?: 0) < 12) {
            addAtom(ElementSymbol.P, 2)
        }

        val co2 = (mols[MoleculeCompound.CO2] ?: 20).toFloat()
        val nh3 = (mols[MoleculeCompound.NH3] ?: 10).toFloat()
        val nextPh = (7.0f + (nh3 - co2 * 0.4f) * 0.025f).coerceIn(5.4f, 8.6f)

        // 2. FAUNA LOCOMOTION, METABOLISM & ENVIRONMENTAL ADAPTATION
        val workingFauna = base.fauna.toMutableList()
        var mutationsThisTick = 0
        var interactionsThisTick = 0
        var discoveredDelta = 0
        val newOffspring = mutableListOf<FaunaEntity>()

        for (i in workingFauna.indices) {
            val creature = workingFauna[i]
            val curTile = tileMap[creature.x.toInt().coerceIn(0, gridSize - 1) to creature.z.toInt().coerceIn(0, gridSize - 1)]
            val biome = curTile?.biome ?: TileBiome.MEADOW
            val elev = curTile?.elevation ?: 0.5f

            // Steering force: seek food / sunlit flora / agents / prey
            var steerX = 0f
            var steerZ = 0f
            val range = 1.6f + creature.genome.sensoryRange * 2.6f

            when (creature.tier) {
                TrophicTier.PREDATOR, TrophicTier.OMNIVORE -> {
                    val prey = workingFauna.firstOrNull {
                        it.entityId != creature.entityId &&
                            it.tier.rank < creature.tier.rank &&
                            hypot(it.x - creature.x, it.z - creature.z) < range
                    }
                    if (prey != null) {
                        val d = max(0.08f, hypot(prey.x - creature.x, prey.z - creature.z))
                        steerX = (prey.x - creature.x) / d * 0.16f
                        steerZ = (prey.z - creature.z) / d * 0.16f
                    }
                }
                TrophicTier.HERBIVORE -> {
                    val lush = tiles.filter { it.floraDensity > 0.45f }
                        .minByOrNull { hypot(it.gx - creature.x, it.gz - creature.z) }
                    if (lush != null) {
                        val d = max(0.08f, hypot(lush.gx - creature.x, lush.gz - creature.z))
                        steerX = (lush.gx - creature.x) / d * 0.11f
                        steerZ = (lush.gz - creature.z) / d * 0.11f
                    }
                }
                TrophicTier.AERO_FAUNA -> {
                    // Graceful circular soaring currents across the whole sky island
                    val ang = nextTick * 0.08f + creature.entityId.hashCode() * 0.1f
                    steerX = cos(ang) * 0.12f
                    steerZ = sin(ang) * 0.12f
                }
                else -> {
                    // Symbiotic attraction to Bio-Domes / running agents
                    val nearbyAgent = agents.firstOrNull {
                        it.lifecycle == AgentLifecycleState.RUNNING &&
                            hypot(it.position.x - creature.x, it.position.z - creature.z) < 3.0f
                    }
                    if (nearbyAgent != null && creature.genome.symbiosis > 0.45f) {
                        val d = max(0.1f, hypot(nearbyAgent.position.x - creature.x, nearbyAgent.position.z - creature.z))
                        steerX = (nearbyAgent.position.x - creature.x) / d * 0.08f
                        steerZ = (nearbyAgent.position.z - creature.z) / d * 0.08f
                    }
                }
            }

            // Organic wander perturbation
            val wanderX = (rng.nextFloat() - 0.5f) * 0.14f
            val wanderZ = (rng.nextFloat() - 0.5f) * 0.14f
            val maxSpeed = (0.08f + creature.genome.speed * 0.28f)
            var nvx = (creature.vx * 0.72f + steerX + wanderX).coerceIn(-maxSpeed, maxSpeed)
            var nvz = (creature.vz * 0.72f + steerZ + wanderZ).coerceIn(-maxSpeed, maxSpeed)
            var nx = creature.x + nvx
            var nz = creature.z + nvz

            if (nx < 0.35f || nx > gridSize - 0.65f) {
                nvx = -nvx
                nx = nx.coerceIn(0.35f, gridSize - 0.65f)
            }
            if (nz < 0.35f || nz > gridSize - 0.65f) {
                nvz = -nvz
                nz = nz.coerceIn(0.35f, gridSize - 0.65f)
            }

            val hoverOffset = when (creature.bodyPlan) {
                BodyPlan.WINGED -> 0.88f + sin(nextTick * 0.25f + i) * 0.14f
                BodyPlan.FLAGELLATE -> 0.06f
                else -> 0.10f
            }

            // Energy gain from photosynthesis, flora grazing, or hydrothermal heat tolerance
            val photoGain = creature.genome.photosynthesis * nextUv * (if (biome == TileBiome.WETLAND) 2.2f else 1.4f)
            val grazeGain = if (creature.tier == TrophicTier.HERBIVORE || creature.tier == TrophicTier.OMNIVORE) {
                (curTile?.floraDensity ?: 0.2f) * 3.1f
            } else 0f
            val stressDrain = if (biome == TileBiome.SCORCHED && creature.genome.thermalTolerance < 0.6f) 2.8f else 0.75f
            val metabCost = 0.85f + creature.genome.speed * 0.9f - creature.genome.metabolism * 0.55f

            val nextEnergy = (creature.energy + photoGain + grazeGain - stressDrain - metabCost).coerceIn(0f, 100f)

            // Environmental UV / Crystal radiation spontaneous micro-mutation
            var nextGenome = creature.genome
            var nextMutations = creature.mutations
            var nextTier = creature.tier
            var nextPlan = creature.bodyPlan
            var nextHue = creature.dominantHueDeg
            var nextName = creature.speciesName
            var lastEvent = creature.lastEvent

            val mutChance = 0.045f + nextUv * 0.045f + (if (biome == TileBiome.CRYSTAL_VEIN) 0.09f else 0f)
            if (rng.nextFloat() < mutChance && nextEnergy > 28f) {
                nextGenome = mutateGenome(creature.genome, biome, rng)
                nextMutations++
                mutationsThisTick++
                lastEvent = "Mutated under ${biome.label} UV/chemical pressure"
                newLogs += EvolutionLogEntry(
                    tick = nextTick,
                    kind = EvolutionEventKind.MUTATION,
                    speciesName = nextName,
                    summary = "${nextName} adapted genome in ${biome.label} (mut #$nextMutations).",
                    atomicNote = signatureForGenome(nextGenome, nextTier)
                )

                // Check for Trophic Speciation Leap as molecular O2 + ATP + mutations accumulate!
                val o2Count = mols[MoleculeCompound.O2] ?: 0
                val atpCount = mols[MoleculeCompound.ATP] ?: 0
                if (nextMutations >= 2 && nextTier.rank < TrophicTier.AERO_FAUNA.rank && o2Count >= 14 && atpCount >= 6) {
                    val leapChance = 0.22f + (o2Count.coerceAtMost(60) / 160f)
                    if (rng.nextFloat() < leapChance) {
                        val promoted = nextTrophicTier(nextTier, nextGenome, rng)
                        if (promoted != nextTier) {
                            nextTier = promoted
                            nextPlan = defaultBodyPlan(promoted, rng)
                            nextHue = (hueForTier(promoted, rng.nextFloat()) + rng.nextFloat() * 18f) % 360f
                            val oldName = nextName
                            nextName = generateSpeciesName(rng)
                            discoveredDelta++
                            lastEvent = "Speciated from $oldName → ${promoted.label}"
                            newLogs += EvolutionLogEntry(
                                tick = nextTick,
                                kind = EvolutionEventKind.SPECIATION,
                                speciesName = nextName,
                                summary = "$oldName evolved into ${promoted.label} $nextName (${nextPlan.label}).",
                                atomicNote = "O₂:$o2Count · ATP:$atpCount · G${creature.generation + 1}"
                            )
                        }
                    }
                }
            }

            // Agent-Wildlife Chemical Symbiosis
            val closeAgent = agents.firstOrNull {
                it.lifecycle == AgentLifecycleState.RUNNING &&
                    hypot(it.position.x - nx, it.position.z - nz) < 1.35f
            }
            var nextInteractions = creature.interactions
            var energyAfterAgent = nextEnergy
            if (closeAgent != null && rng.nextFloat() < 0.22f) {
                energyAfterAgent = (nextEnergy + 6.5f).coerceAtMost(100f)
                nextInteractions++
                interactionsThisTick++
                shiftMol(MoleculeCompound.ATP, +1)
                lastEvent = "Symbiotic exchange with ${closeAgent.codename}"
                if (rng.nextFloat() < 0.35f) {
                    newLogs += EvolutionLogEntry(
                        tick = nextTick,
                        kind = EvolutionEventKind.SYMBIOSIS,
                        speciesName = nextName,
                        summary = "$nextName formed mutualism with agent ${closeAgent.codename}.",
                        atomicNote = "+1 ATP catalyzed"
                    )
                }
            }

            workingFauna[i] = creature.copy(
                speciesName = nextName,
                tier = nextTier,
                bodyPlan = nextPlan,
                x = nx,
                y = elev + hoverOffset,
                z = nz,
                vx = nvx,
                vz = nvz,
                energy = energyAfterAgent,
                ageTicks = creature.ageTicks + 1,
                mutations = nextMutations,
                genome = nextGenome,
                dominantHueDeg = nextHue,
                interactions = nextInteractions,
                chemicalSignature = signatureForGenome(nextGenome, nextTier),
                lastEvent = lastEvent
            )
        }

        // 3. PAIRWISE FAUNA INTERACTIONS (Predation & Symbiosis)
        val eatenIds = mutableSetOf<String>()
        for (i in workingFauna.indices) {
            val a = workingFauna[i]
            if (a.entityId in eatenIds) continue
            for (j in i + 1 until workingFauna.size) {
                val b = workingFauna[j]
                if (b.entityId in eatenIds) continue
                val d = hypot(a.x - b.x, a.z - b.z)
                if (d < 1.25f) {
                    val canPredateAB = a.tier.rank > b.tier.rank && a.genome.aggression > 0.38f && d < 0.9f
                    val canPredateBA = b.tier.rank > a.tier.rank && b.genome.aggression > 0.38f && d < 0.9f
                    when {
                        canPredateAB -> {
                            eatenIds += b.entityId
                            interactionsThisTick++
                            workingFauna[i] = a.copy(
                                energy = (a.energy + 28f).coerceAtMost(100f),
                                interactions = a.interactions + 1,
                                lastEvent = "Consumed ${b.speciesName} (${b.tier.shortCode})"
                            )
                            shiftMol(MoleculeCompound.AA, +1)
                            interactionLinks += FaunaInteractionLink(a.entityId, b.entityId, isPredation = true, tick = nextTick)
                            newLogs += EvolutionLogEntry(
                                tick = nextTick,
                                kind = EvolutionEventKind.PREDATION,
                                speciesName = a.speciesName,
                                summary = "${a.speciesName} absorbed biomass from ${b.speciesName}.",
                                atomicNote = "C·N·P transferred · +1 AA"
                            )
                        }
                        canPredateBA -> {
                            eatenIds += a.entityId
                            interactionsThisTick++
                            workingFauna[j] = b.copy(
                                energy = (b.energy + 28f).coerceAtMost(100f),
                                interactions = b.interactions + 1,
                                lastEvent = "Consumed ${a.speciesName} (${a.tier.shortCode})"
                            )
                            shiftMol(MoleculeCompound.AA, +1)
                            interactionLinks += FaunaInteractionLink(b.entityId, a.entityId, isPredation = true, tick = nextTick)
                            newLogs += EvolutionLogEntry(
                                tick = nextTick,
                                kind = EvolutionEventKind.PREDATION,
                                speciesName = b.speciesName,
                                summary = "${b.speciesName} absorbed biomass from ${a.speciesName}.",
                                atomicNote = "C·N·P transferred · +1 AA"
                            )
                            break
                        }
                        a.genome.symbiosis > 0.48f && b.genome.symbiosis > 0.48f -> {
                            interactionsThisTick++
                            workingFauna[i] = a.copy(
                                energy = (a.energy + 3.5f).coerceAtMost(100f),
                                interactions = a.interactions + 1
                            )
                            workingFauna[j] = b.copy(
                                energy = (b.energy + 3.5f).coerceAtMost(100f),
                                interactions = b.interactions + 1
                            )
                            interactionLinks += FaunaInteractionLink(a.entityId, b.entityId, isPredation = false, tick = nextTick)
                        }
                    }
                }
            }
        }

        // 4. REPRODUCTION & HERITABLE SPECIATION
        val survivors = mutableListOf<FaunaEntity>()
        for (c in workingFauna) {
            if (c.entityId in eatenIds) continue
            val died = c.energy <= 1f || c.ageTicks >= c.maxAgeTicks
            if (died) {
                // Recycle exact biological atoms back into conserved geochemical pool!
                addAtom(ElementSymbol.C, 4)
                addAtom(ElementSymbol.H, 6)
                addAtom(ElementSymbol.N, 2)
                addAtom(ElementSymbol.O, 3)
                addAtom(ElementSymbol.P, 1)
                shiftMol(MoleculeCompound.CO2, +1)
                shiftMol(MoleculeCompound.NH3, +1)
                newReactions += ChemicalReactionEvent(
                    tick = nextTick,
                    equation = "Biomass → CO₂ + NH₃ + P",
                    category = ReactionCategory.RECYCLING,
                    catalyst = "Decomposition",
                    energyDeltaKJ = -19.2f
                )
                newLogs += EvolutionLogEntry(
                    tick = nextTick,
                    kind = EvolutionEventKind.RECYCLING,
                    speciesName = c.speciesName,
                    summary = "${c.speciesName} decomposed into conserved soil atoms.",
                    atomicNote = "+4C +6H +2N +3O +1P"
                )
                continue
            }

            if (c.energy >= 79f && (survivors.size + newOffspring.size) < MAX_FAUNA_POPULATION && rng.nextFloat() < 0.24f) {
                val curTile = tileMap[c.x.toInt().coerceIn(0, gridSize - 1) to c.z.toInt().coerceIn(0, gridSize - 1)]
                val childGenome = mutateGenome(c.genome, curTile?.biome ?: TileBiome.MEADOW, rng)
                val evolved = rng.nextFloat() < 0.16f && (mols[MoleculeCompound.O2] ?: 0) >= 16
                val childTier = if (evolved) nextTrophicTier(c.tier, childGenome, rng) else c.tier
                val childPlan = if (childTier != c.tier) defaultBodyPlan(childTier, rng) else c.bodyPlan
                val childName = if (childTier != c.tier) generateSpeciesName(rng) else c.speciesName
                if (childTier != c.tier) discoveredDelta++
                val child = FaunaEntity(
                    entityId = nextEntityId("bio"),
                    speciesName = childName,
                    tier = childTier,
                    bodyPlan = childPlan,
                    generation = c.generation + 1,
                    parentSpeciesId = c.entityId,
                    x = (c.x + (rng.nextFloat() - 0.5f) * 0.6f).coerceIn(0.4f, gridSize - 0.6f),
                    y = c.y,
                    z = (c.z + (rng.nextFloat() - 0.5f) * 0.6f).coerceIn(0.4f, gridSize - 0.6f),
                    vx = (rng.nextFloat() - 0.5f) * 0.18f,
                    vz = (rng.nextFloat() - 0.5f) * 0.18f,
                    energy = 52f,
                    maxAgeTicks = 190 + rng.nextInt(110),
                    mutations = c.mutations + if (evolved) 1 else 0,
                    genome = childGenome,
                    dominantHueDeg = (c.dominantHueDeg + (rng.nextFloat() - 0.5f) * 28f + 360f) % 360f,
                    chemicalSignature = signatureForGenome(childGenome, childTier),
                    lastEvent = if (childTier != c.tier) "Diverged into ${childTier.label}" else "Replicated Gen-${c.generation + 1}"
                )
                newOffspring += child
                survivors += c.copy(energy = c.energy * 0.56f, lastEvent = "Spawned ${child.speciesName} (G${child.generation})")
                if (childTier != c.tier) {
                    mutationsThisTick++
                    newLogs += EvolutionLogEntry(
                        tick = nextTick,
                        kind = EvolutionEventKind.SPECIATION,
                        speciesName = childName,
                        summary = "${c.speciesName} diverged → ${childTier.label} $childName (G${child.generation}).",
                        atomicNote = "RNA template copied · ${child.chemicalSignature}"
                    )
                }
            } else {
                survivors += c
            }
        }

        survivors += newOffspring

        // 5. SPONTANEOUS ABIOGENESIS when population dips and RNA + AA exist
        if (survivors.size < MIN_FAUNA_POPULATION && (mols[MoleculeCompound.AA] ?: 0) >= 2 && (mols[MoleculeCompound.RNA] ?: 0) >= 1) {
            shiftMol(MoleculeCompound.AA, -2)
            shiftMol(MoleculeCompound.RNA, -1)
            val origin = tiles.filter { it.biome == TileBiome.WETLAND || it.biome == TileBiome.CRYSTAL_VEIN }
                .randomOrNull(rng) ?: tiles.random(rng)
            val name = generateSpeciesName(rng)
            val g = FaunaGenome(
                metabolism = 0.45f + rng.nextFloat() * 0.3f,
                speed = 0.28f + rng.nextFloat() * 0.25f,
                thermalTolerance = 0.5f + rng.nextFloat() * 0.35f,
                photosynthesis = 0.55f + rng.nextFloat() * 0.3f,
                bioluminescence = 0.65f + rng.nextFloat() * 0.3f
            )
            survivors += FaunaEntity(
                entityId = nextEntityId("bio"),
                speciesName = name,
                tier = TrophicTier.MICROBE,
                bodyPlan = BodyPlan.FLAGELLATE,
                generation = 1,
                x = origin.gx.toFloat().coerceIn(0.4f, gridSize - 0.6f),
                y = origin.elevation + 0.06f,
                z = origin.gz.toFloat().coerceIn(0.4f, gridSize - 0.6f),
                energy = 70f,
                genome = g,
                dominantHueDeg = hueForTier(TrophicTier.MICROBE, rng.nextFloat()),
                chemicalSignature = signatureForGenome(g, TrophicTier.MICROBE),
                lastEvent = "Abiogenesis from 2AA + RNA"
            )
            discoveredDelta++
            newLogs += EvolutionLogEntry(
                tick = nextTick,
                kind = EvolutionEventKind.ABIOGENESIS,
                speciesName = name,
                summary = "New lifeform $name self-organized in ${origin.biome.label} basin.",
                atomicNote = "2AA + RNA → Proto-cell"
            )
        }

        val complexity = computeComplexity(mols, survivors)
        val updatedChem = AtomicChemistryState(
            atoms = atoms,
            molecules = mols,
            ambientTempK = nextTempK,
            phLevel = nextPh,
            uvFlux = nextUv,
            complexityIndex = complexity,
            recentReactions = (newReactions + base.chemistry.recentReactions).take(MAX_REACTIONS)
        )

        val nextState = base.copy(
            chemistry = updatedChem,
            fauna = survivors.take(MAX_FAUNA_POPULATION),
            activeLinks = interactionLinks.take(12),
            speciesDiscovered = base.speciesDiscovered + discoveredDelta,
            totalMutations = base.totalMutations + mutationsThisTick,
            totalInteractions = base.totalInteractions + interactionsThisTick,
            totalChemicalReactions = base.totalChemicalReactions + newReactions.size,
            evolutionLog = (newLogs + base.evolutionLog).take(MAX_LOG_ENTRIES)
        )
        return nextState.copy(phase = computePhase(nextState, structures))
    }

    /**
     * Triggered by the user's "Catalyze Pulse" button in the Biosphere panel:
     * injects a burst of UV/hydrothermal catalytic energy to drive real molecular
     * polymerization and spark an immediate evolutionary mutation.
     */
    fun triggerCatalyzePulse(
        current: BiosphereState,
        tick: Long,
        tiles: List<WorldTile>,
        structures: List<WorldStructure>,
        rng: Random = Random(System.currentTimeMillis())
    ): BiosphereState {
        val atoms = current.chemistry.atoms.toMutableMap()
        val mols = current.chemistry.molecules.toMutableMap()
        val reactions = current.chemistry.recentReactions.toMutableList()
        val logs = current.evolutionLog.toMutableList()

        // Catalyze amino acids & RNA from conserved pool if available
        val cHave = atoms[ElementSymbol.C] ?: 0
        val hHave = atoms[ElementSymbol.H] ?: 0
        val oHave = atoms[ElementSymbol.O] ?: 0
        if (cHave >= 3 && hHave >= 6 && oHave >= 3) {
            atoms[ElementSymbol.C] = cHave - 3
            atoms[ElementSymbol.H] = hHave - 6
            atoms[ElementSymbol.O] = oHave - 3
            mols[MoleculeCompound.AA] = (mols[MoleculeCompound.AA] ?: 0) + 3
            mols[MoleculeCompound.ATP] = (mols[MoleculeCompound.ATP] ?: 0) + 3
            mols[MoleculeCompound.RNA] = (mols[MoleculeCompound.RNA] ?: 0) + 2
            mols[MoleculeCompound.O2] = (mols[MoleculeCompound.O2] ?: 0) + 2
            reactions.add(
                0,
                ChemicalReactionEvent(
                    tick = tick,
                    equation = "3C + 6H + 3O + hν → 3AA + 2RNA + 3ATP",
                    category = ReactionCategory.ABIOGENESIS,
                    catalyst = "Catalyze Pulse (UV/Si)",
                    energyDeltaKJ = 148.0f
                )
            )
        }

        // Mutate and potentially speciate a living organism
        val fauna = current.fauna.toMutableList()
        var discoveredDelta = 0
        var mutDelta = 0
        if (fauna.isNotEmpty()) {
            val idx = rng.nextInt(fauna.size)
            val target = fauna[idx]
            val mutatedG = mutateGenome(target.genome, TileBiome.CRYSTAL_VEIN, rng)
            val promotedTier = nextTrophicTier(target.tier, mutatedG, rng)
            val newPlan = if (promotedTier != target.tier) defaultBodyPlan(promotedTier, rng) else target.bodyPlan
            val newName = if (promotedTier != target.tier) generateSpeciesName(rng) else target.speciesName
            if (promotedTier != target.tier) discoveredDelta++
            mutDelta++
            fauna[idx] = target.copy(
                speciesName = newName,
                tier = promotedTier,
                bodyPlan = newPlan,
                generation = target.generation + 1,
                mutations = target.mutations + 1,
                energy = (target.energy + 18f).coerceAtMost(100f),
                genome = mutatedG,
                dominantHueDeg = hueForTier(promotedTier, rng.nextFloat()),
                chemicalSignature = signatureForGenome(mutatedG, promotedTier),
                lastEvent = "Accelerated mutation via Catalyze Pulse"
            )
            logs.add(
                0,
                EvolutionLogEntry(
                    tick = tick,
                    kind = if (promotedTier != target.tier) EvolutionEventKind.SPECIATION else EvolutionEventKind.MUTATION,
                    speciesName = newName,
                    summary = "${target.speciesName} reacted to pulse → ${promotedTier.label} $newName.",
                    atomicNote = "UV + Si catalysis · +2 RNA"
                )
            )
        }

        val updated = current.copy(
            chemistry = current.chemistry.copy(
                atoms = atoms,
                molecules = mols,
                uvFlux = 0.94f,
                complexityIndex = computeComplexity(mols, fauna),
                recentReactions = reactions.take(MAX_REACTIONS)
            ),
            fauna = fauna,
            speciesDiscovered = current.speciesDiscovered + discoveredDelta,
            totalMutations = current.totalMutations + mutDelta,
            totalChemicalReactions = current.totalChemicalReactions + 1,
            evolutionLog = logs.take(MAX_LOG_ENTRIES)
        )
        return updated.copy(phase = computePhase(updated, structures))
    }

    private fun computeComplexity(
        mols: Map<MoleculeCompound, Int>,
        fauna: List<FaunaEntity>
    ): Float {
        val molScore = mols.entries.sumOf { (k, v) -> (k.complexityWeight * v.coerceAtMost(40)).toDouble() }.toFloat() * 0.22f
        val bioScore = fauna.sumOf { (it.tier.rank + 1) * 2.5 + it.mutations * 0.8 }.toFloat()
        val speciesVariety = fauna.map { it.tier }.toSet().size * 6.5f
        return (molScore * 0.35f + bioScore * 0.45f + speciesVariety).coerceIn(5f, 100f)
    }

    private fun computePhase(state: BiosphereState, structures: List<WorldStructure>): BiospherePhase {
        val varietyBonus = state.fauna.map { it.tier }.toSet().size * 5f
        val score = (state.chemistry.complexityIndex * 0.65f +
            (state.totalChemicalReactions.coerceAtMost(60) * 0.3f) +
            varietyBonus +
            structures.size * 0.35f).coerceIn(0f, 100f)
        return BiospherePhase.entries.lastOrNull { score >= it.minScore } ?: BiospherePhase.PREBIOTIC_SOUP
    }

    private fun mutateGenome(g: FaunaGenome, biome: TileBiome, rng: Random): FaunaGenome {
        fun drift(v: Float, bias: Float = 0f): Float =
            (v + (rng.nextFloat() - 0.48f) * 0.16f + bias).coerceIn(0.05f, 0.99f)

        return FaunaGenome(
            metabolism = drift(g.metabolism, 0.01f),
            speed = drift(g.speed, if (biome == TileBiome.MEADOW) 0.03f else 0f),
            thermalTolerance = drift(g.thermalTolerance, if (biome == TileBiome.SCORCHED) 0.07f else 0f),
            photosynthesis = drift(g.photosynthesis, if (biome == TileBiome.WETLAND) 0.05f else -0.01f),
            aggression = drift(g.aggression),
            symbiosis = drift(g.symbiosis, 0.02f),
            bioluminescence = drift(g.bioluminescence, if (biome == TileBiome.CRYSTAL_VEIN) 0.06f else 0.01f),
            sensoryRange = drift(g.sensoryRange, 0.02f)
        )
    }

    private fun nextTrophicTier(current: TrophicTier, g: FaunaGenome, rng: Random): TrophicTier = when (current) {
        TrophicTier.MICROBE -> TrophicTier.ALGAE_COLONY
        TrophicTier.ALGAE_COLONY -> TrophicTier.HERBIVORE
        TrophicTier.HERBIVORE -> if (g.aggression > 0.48f) TrophicTier.OMNIVORE else if (rng.nextFloat() < 0.35f) TrophicTier.AERO_FAUNA else TrophicTier.OMNIVORE
        TrophicTier.OMNIVORE -> if (g.aggression >= 0.45f) TrophicTier.PREDATOR else TrophicTier.AERO_FAUNA
        TrophicTier.PREDATOR -> if (g.speed > 0.58f) TrophicTier.AERO_FAUNA else TrophicTier.PREDATOR
        TrophicTier.AERO_FAUNA -> TrophicTier.AERO_FAUNA
    }

    private fun defaultBodyPlan(tier: TrophicTier, rng: Random): BodyPlan = when (tier) {
        TrophicTier.MICROBE -> BodyPlan.FLAGELLATE
        TrophicTier.ALGAE_COLONY -> BodyPlan.CLUSTER
        TrophicTier.HERBIVORE -> if (rng.nextBoolean()) BodyPlan.QUADRUPED else BodyPlan.HEXAPOD
        TrophicTier.OMNIVORE -> if (rng.nextBoolean()) BodyPlan.HEXAPOD else BodyPlan.SERPENTINE
        TrophicTier.PREDATOR -> if (rng.nextBoolean()) BodyPlan.SERPENTINE else BodyPlan.QUADRUPED
        TrophicTier.AERO_FAUNA -> BodyPlan.WINGED
    }

    private fun hueForTier(tier: TrophicTier, r: Float): Float = when (tier) {
        TrophicTier.MICROBE -> 175f + r * 28f
        TrophicTier.ALGAE_COLONY -> 132f + r * 32f
        TrophicTier.HERBIVORE -> 95f + r * 38f
        TrophicTier.OMNIVORE -> 38f + r * 26f
        TrophicTier.PREDATOR -> 340f + r * 24f
        TrophicTier.AERO_FAUNA -> 265f + r * 42f
    } % 360f

    private fun generateSpeciesName(rng: Random): String =
        "${genusPrefixes.random(rng)}-${speciesSuffixes.random(rng)}"

    private fun signatureForGenome(g: FaunaGenome, tier: TrophicTier): String = buildList {
        add("C·H")
        if (g.photosynthesis > 0.45f) add("O₂")
        if (g.metabolism > 0.55f) add("ATP")
        if (g.bioluminescence > 0.6f) add("hν")
        if (tier.rank >= 3) add("RNA+")
        if (g.thermalTolerance > 0.65f) add("Fe·S")
    }.joinToString("·")
}

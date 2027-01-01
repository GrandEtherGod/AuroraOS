package com.example.model

enum class ElementSymbol(
    val symbol: String,
    val label: String,
    val atomicNumber: Int
) {
    H("H", "Hydrogen", 1),
    C("C", "Carbon", 6),
    N("N", "Nitrogen", 7),
    O("O", "Oxygen", 8),
    P("P", "Phosphorus", 15),
    S("S", "Sulfur", 16),
    Fe("Fe", "Iron", 26),
    Si("Si", "Silicon", 14)
}

enum class MoleculeCompound(
    val formula: String,
    val label: String,
    val complexityWeight: Float
) {
    H2O("H₂O", "Water", 0.5f),
    CO2("CO₂", "Carbon Dioxide", 0.8f),
    O2("O₂", "Dioxygen", 0.9f),
    CH4("CH₄", "Methane", 1.1f),
    NH3("NH₃", "Ammonia", 1.2f),
    AA("AA", "Amino Acids", 3.5f),
    ATP("ATP", "Bio-Energy ATP", 5.0f),
    RNA("RNA", "RNA Polymers", 7.5f)
}

enum class ReactionCategory(val label: String) {
    ABIOGENESIS("ABIOGENESIS"),
    PHOTOSYNTHESIS("PHOTOSYNTH"),
    CHEMOSYNTHESIS("CHEMOSYNTH"),
    POLYMERIZATION("POLYMERIZE"),
    RESPIRATION("RESPIRATION"),
    RECYCLING("RECYCLE")
}

data class ChemicalReactionEvent(
    val tick: Long,
    val equation: String,
    val category: ReactionCategory,
    val catalyst: String,
    val energyDeltaKJ: Float
)

data class AtomicChemistryState(
    val atoms: Map<ElementSymbol, Int> = mapOf(
        ElementSymbol.H to 1200,
        ElementSymbol.C to 480,
        ElementSymbol.N to 300,
        ElementSymbol.O to 640,
        ElementSymbol.P to 120,
        ElementSymbol.S to 100,
        ElementSymbol.Fe to 90,
        ElementSymbol.Si to 140
    ),
    val molecules: Map<MoleculeCompound, Int> = mapOf(
        MoleculeCompound.H2O to 180,
        MoleculeCompound.CO2 to 48,
        MoleculeCompound.O2 to 18,
        MoleculeCompound.CH4 to 36,
        MoleculeCompound.NH3 to 28,
        MoleculeCompound.AA to 8,
        MoleculeCompound.ATP to 10,
        MoleculeCompound.RNA to 3
    ),
    val ambientTempK: Float = 291.5f,
    val phLevel: Float = 7.1f,
    val uvFlux: Float = 0.42f,
    val complexityIndex: Float = 18f,
    val recentReactions: List<ChemicalReactionEvent> = emptyList()
) {
    val totalAtoms: Int
        get() = atoms.values.sum()
}

enum class TrophicTier(
    val label: String,
    val shortCode: String,
    val rank: Int
) {
    MICROBE("Microbe", "MIC", 0),
    ALGAE_COLONY("Algae Colony", "ALG", 1),
    HERBIVORE("Herbivore", "HRB", 2),
    OMNIVORE("Omnivore", "OMN", 3),
    PREDATOR("Apex Fauna", "APX", 4),
    AERO_FAUNA("Aero-Fauna", "AER", 5)
}

enum class BodyPlan(val label: String) {
    FLAGELLATE("Flagellate"),
    CLUSTER("Colony"),
    HEXAPOD("Hexapod"),
    QUADRUPED("Quadruped"),
    SERPENTINE("Serpentine"),
    WINGED("Winged")
}

data class FaunaGenome(
    val metabolism: Float = 0.45f,
    val speed: Float = 0.42f,
    val thermalTolerance: Float = 0.48f,
    val photosynthesis: Float = 0.30f,
    val aggression: Float = 0.22f,
    val symbiosis: Float = 0.50f,
    val bioluminescence: Float = 0.45f,
    val sensoryRange: Float = 0.40f
)

data class FaunaEntity(
    val entityId: String,
    val speciesName: String,
    val tier: TrophicTier,
    val bodyPlan: BodyPlan,
    val generation: Int = 1,
    val parentSpeciesId: String? = null,
    val x: Float,
    val y: Float,
    val z: Float,
    val vx: Float = 0f,
    val vz: Float = 0f,
    val energy: Float = 68f,
    val ageTicks: Int = 0,
    val maxAgeTicks: Int = 220,
    val mutations: Int = 0,
    val genome: FaunaGenome = FaunaGenome(),
    val dominantHueDeg: Float = 180f,
    val interactions: Int = 0,
    val chemicalSignature: String = "C·H·O·ATP",
    val lastEvent: String = "Emerged in primordial basin",
    val alive: Boolean = true
)

enum class EvolutionEventKind(val label: String) {
    ABIOGENESIS("ABIO"),
    MUTATION("MUT"),
    SPECIATION("SPEC"),
    PREDATION("PRED"),
    SYMBIOSIS("SYMB"),
    RECYCLING("RECYC"),
    CHEMISTRY("CHEM")
}

data class EvolutionLogEntry(
    val tick: Long,
    val kind: EvolutionEventKind,
    val speciesName: String,
    val summary: String,
    val atomicNote: String
)

data class FaunaInteractionLink(
    val fromId: String,
    val toId: String,
    val isPredation: Boolean,
    val tick: Long
)

enum class BiospherePhase(
    val shortCode: String,
    val label: String,
    val minScore: Float
) {
    PREBIOTIC_SOUP("B0", "Prebiotic Soup", 0f),
    PROKARYOTIC_DAWN("B1", "Prokaryotic Dawn", 18f),
    PHOTOSYNTHETIC_BLOOM("B2", "Oxygen Bloom", 36f),
    CAMBRIAN_DIVERSITY("B3", "Cambrian Burst", 54f),
    SYMBIOTIC_ECOSPHERE("B4", "Symbiotic Web", 72f),
    APEX_HARMONY("B5", "Living Biosphere", 88f)
}

data class BiosphereState(
    val chemistry: AtomicChemistryState = AtomicChemistryState(),
    val fauna: List<FaunaEntity> = emptyList(),
    val activeLinks: List<FaunaInteractionLink> = emptyList(),
    val speciesDiscovered: Int = 0,
    val totalMutations: Int = 0,
    val totalInteractions: Int = 0,
    val totalChemicalReactions: Int = 0,
    val phase: BiospherePhase = BiospherePhase.PREBIOTIC_SOUP,
    val evolutionLog: List<EvolutionLogEntry> = emptyList()
)

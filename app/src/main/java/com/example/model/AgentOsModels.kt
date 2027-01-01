package com.example.model

enum class AgentRole(val label: String, val shortCode: String) {
    ARCHITECT("Architect", "ARC"),
    ECOLOGIST("Ecologist", "ECO"),
    BROKER("Broker", "BRK"),
    SENTINEL("Sentinel", "SEN")
}

enum class AgentLifecycleState(val label: String) {
    RUNNING("Running"),
    HIBERNATING("Hibernating"),
    QUARANTINED("Quarantined"),
    TERMINATED("Terminated")
}

enum class AgentCapability(val scope: String) {
    WORLD_BUILD("world.build"),
    IPC_BROADCAST("ipc.broadcast"),
    ECO_HARVEST("eco.harvest"),
    CODE_SANDBOX("code.sandbox"),
    POLICY_AUDIT("policy.audit")
}

enum class TileBiome(val label: String) {
    BASALT("Basalt"),
    MEADOW("Meadow"),
    WETLAND("Wetland"),
    CRYSTAL_VEIN("Crystal Vein"),
    SCORCHED("Scorched")
}

enum class StructureType(val label: String, val energyDelta: Float, val biomassDelta: Float, val ipcBoost: Float) {
    SOLAR_SPIRE("Solar Spire", energyDelta = 6.5f, biomassDelta = -0.35f, ipcBoost = 0.0f),
    BIO_DOME("Bio-Dome", energyDelta = -1.2f, biomassDelta = 5.4f, ipcBoost = 0.0f),
    RELAY_TOWER("Relay Tower", energyDelta = -1.6f, biomassDelta = -0.2f, ipcBoost = 1.8f),
    STORAGE_VAULT("Storage Vault", energyDelta = 0.4f, biomassDelta = -0.4f, ipcBoost = 0.5f)
}

enum class MessageChannel(val label: String) {
    PROXIMITY("PROXIMITY"),
    BROADCAST("BROADCAST"),
    COUNCIL("COUNCIL"),
    DIRECT("DIRECT")
}

enum class MessageIntent(val label: String) {
    PROPOSE_BUILD("PROPOSE_BUILD"),
    NEGOTIATE("NEGOTIATE"),
    WARN_DECAY("WARN_DECAY"),
    HEARTBEAT("HEARTBEAT"),
    DELEGATE("DELEGATE"),
    GEMINI_PLAN("GEMINI_PLAN")
}

enum class MutationType(val label: String) {
    CONSTRUCT("CONSTRUCT"),
    UPGRADE("UPGRADE"),
    HARVEST("HARVEST"),
    REPAIR("REPAIR"),
    PLANT_FLORA("PLANT_FLORA"),
    POLICY_BLOCK("POLICY_BLOCK")
}

enum class MutationStatus(val label: String) {
    COMMITTED("COMMITTED"),
    CONFLICT_RESOLVED("CONFLICT_RESOLVED"),
    DENIED_POLICY("DENIED_POLICY")
}

enum class LoopPolarity(val label: String) {
    STABILIZING("Stabilizing"),
    AMPLIFYING("Amplifying")
}

data class Vec3(
    val x: Float,
    val y: Float,
    val z: Float
)

data class AgentManifest(
    val agentId: String,
    val codename: String,
    val role: AgentRole,
    val lifecycle: AgentLifecycleState,
    val position: Vec3,
    val targetPosition: Vec3,
    val facingDeg: Float,
    val energy: Float, // 0..100
    val tokenBudget: Int,
    val tokensUsed: Int,
    val latencyBudgetMs: Int,
    val capabilities: List<AgentCapability>,
    val workingMemory: String,
    val currentTask: String,
    val version: Int = 1,
    val aiDrivenCount: Int = 0,
    val meridianTenths: Int = 1000, // 100.0 conserved energy units inside sovereignty ledger
    val refusingChanneling: Boolean = false, // Auto true when < 25.0; lifts at >= 40.0
    val genome: AgentGenome = AgentGenome()
)

data class WorldTile(
    val gx: Int,
    val gz: Int,
    val elevation: Float, // 0.1..1.4
    val biome: TileBiome,
    val fertility: Float, // 0..1
    val energyDeposit: Float, // 0..1
    val floraDensity: Float, // 0..1
    val version: Int = 1
)

data class WorldStructure(
    val structureId: String,
    val type: StructureType,
    val gx: Int,
    val gz: Int,
    val ownerAgentId: String,
    val level: Int = 1,
    val integrity: Float = 100f, // 0..100
    val version: Int = 1,
    val createdTick: Long = 0L
)

data class SpatialMessage(
    val messageId: String,
    val tick: Long,
    val senderId: String,
    val senderCodename: String,
    val recipientId: String?,
    val channel: MessageChannel,
    val origin: Vec3,
    val radius: Float,
    val intent: MessageIntent,
    val payload: String,
    val ttlTicks: Int = 12,
    val sourceIsGemini: Boolean = false
)

data class ProtocolBinding(
    val bindingId: String,
    val sourceNodeId: String,
    val targetNodeId: String,
    val channel: MessageChannel,
    val intent: MessageIntent,
    val label: String,
    val enabled: Boolean = true,
    val priority: Int = 2,
    val packetsSent: Int = 0
)

data class WorldMutationEvent(
    val eventId: String,
    val tick: Long,
    val actorAgentId: String,
    val expectedVersion: Int,
    val mutationType: MutationType,
    val targetGx: Int,
    val targetGz: Int,
    val structureType: StructureType?,
    val ecologicalDelta: String,
    val status: MutationStatus,
    val note: String
)

data class EcosystemRule(
    val ruleId: String,
    val name: String,
    val description: String,
    val triggerMetric: String,
    val threshold: Float,
    val coefficient: Float, // Adjustable slider value
    val minCoeff: Float,
    val maxCoeff: Float,
    val enabled: Boolean,
    val polarity: LoopPolarity,
    val formula: String,
    val lastEvaluatedOutput: Float = 0f
)

data class EcosystemMetrics(
    val healthIndex: Float, // 0..100
    val solarEnergy: Float, // 0..100
    val biomass: Float, // 0..100
    val climateStability: Float, // 0..100
    val entropy: Float, // 0..100
    val activeIpcRate: Float
)

data class WorldState(
    val worldId: String = "agentos-sector-01",
    val gridSize: Int = 10,
    val tick: Long = 0L,
    val tiles: List<WorldTile>,
    val structures: List<WorldStructure>,
    val agents: List<AgentManifest>,
    val rules: List<EcosystemRule>,
    val metrics: EcosystemMetrics,
    val recentMessages: List<SpatialMessage>,
    val recentMutations: List<WorldMutationEvent>,
    val energyHistory: List<Float>,
    val biomassHistory: List<Float>,
    val healthHistory: List<Float>,
    val entropyHistory: List<Float>,
    val anomalies: List<String> = emptyList(),
    val meridian: MeridianState = MeridianState(),
    val epoch: Int = 1,
    val bindingRules: BindingRuleSet = BindingRuleSet(),
    val amendments: List<AmendmentProposal> = emptyList(),
    val lineageBirths: List<LineageBirthEvent> = emptyList(),
    val epochHistory: List<EvolutionEpochRecord> = emptyList(),
    val lastLedgerHeadHash: String = "0000000000000000",
    val biosphere: BiosphereState = BiosphereState(),
    val universe: KnownUniverseState = KnownUniverseState()
)

data class SafetyState(
    val killSwitchActive: Boolean = false,
    val autoThrottleEnabled: Boolean = true,
    val collapseGuardThreshold: Float = 28f,
    val throttledNow: Boolean = false,
    val totalPolicyDenials: Int = 0,
    val totalConflictsResolved: Int = 0
)

sealed interface GeminiCognitionState {
    data object Idle : GeminiCognitionState
    data class Thinking(
        val agentCodename: String,
        val startedAtMs: Long = System.currentTimeMillis(),
        val phaseLabel: String = "Assembling world context…",
        val activeModel: String = "gemini-4-hydrogen",
        val streamedChars: Int = 0,
        val partialPreview: String = ""
    ) : GeminiCognitionState
    data class LastSuccess(
        val agentCodename: String,
        val summary: String,
        val modelUsed: String,
        val timestampMs: Long
    ) : GeminiCognitionState
    data class Error(val message: String) : GeminiCognitionState
}

enum class CognitionTraceStatus(val label: String) {
    STREAMING("STREAMING"),
    COMMITTED("COMMITTED"),
    FAILOVER_COMMITTED("FAILOVER"),
    FAILED("FAILED")
}

data class GeminiCognitionTrace(
    val traceId: String,
    val tick: Long,
    val timestampMs: Long,
    val agentId: String,
    val agentCodename: String,
    val agentRole: AgentRole,
    val status: CognitionTraceStatus,
    val modelUsed: String,
    val didFailover: Boolean = false,
    val latencyMs: Long = 0L,
    val streamedChars: Int = 0,
    val phaseLabel: String = "Completed",
    val action: String = "PENDING",
    val taskLabel: String = "Evaluating ecosystem state…",
    val targetGx: Int? = null,
    val targetGz: Int? = null,
    val structureType: String? = null,
    val ipcChannel: String? = null,
    val ipcIntent: String? = null,
    val ipcMessage: String? = null,
    val workingMemoryUpdate: String? = null,
    val confidencePercent: Int? = null,
    val thoughtChain: List<String> = emptyList(),
    val actionPlan: List<String> = emptyList(),
    val rawStreamPreview: String = "",
    val errorMessage: String? = null
)

data class GeminiAgentDecision(
    val agentId: String,
    val action: String, // CONSTRUCT, HARVEST, REPAIR, PLANT_FLORA, MOVE, NEGOTIATE
    val targetGx: Int,
    val targetGz: Int,
    val structureType: String?,
    val ipcChannel: String,
    val ipcIntent: String,
    val ipcMessage: String,
    val workingMemoryUpdate: String,
    val taskLabel: String,
    val modelUsed: String,
    val thoughtChain: List<String> = emptyList(),
    val actionPlan: List<String> = emptyList(),
    val confidencePercent: Int = 80,
    val latencyMs: Long = 0L,
    val streamedChars: Int = 0,
    val didFailover: Boolean = false,
    val rawStreamPreview: String = ""
)

enum class AppDestination(val label: String) {
    WORLD("World"),
    LEDGER("Ledger"),
    EVOLUTION("Evolution"),
    ECONOMY("Economy"),
    BLUEPRINT("Blueprint")
}

enum class SelectionTargetType {
    AGENT,
    STRUCTURE,
    NONE
}

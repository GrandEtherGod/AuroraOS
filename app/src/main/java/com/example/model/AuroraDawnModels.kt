package com.example.model

enum class ClaimLabel(val tag: String, val description: String) {
    CANON("[CANON]", "Explicitly ruled and locked by Closure Baseline v1.0."),
    BUILD("[BUILD]", "Implemented and executable in this runtime build."),
    SPEC("[SPEC]", "Specified in blueprint; awaiting full standalone implementation."),
    PC("[PC]", "Illustrative/scenario computation with documented assumptions."),
    PROPOSED("[PROPOSED]", "Suggested extension pending decision gate approval."),
    RECONSTRUCTED("[RECONSTRUCTED]", "Synthesized from cross-referenced blueprint strata."),
    UNVERIFIED("[UNVERIFIED]", "Claim not yet independently replicated or signed.")
}

enum class MeridianNodeId(val label: String, val gx: Int, val gz: Int, val roleSummary: String) {
    COMMONS("Commons", 4, 4, "Central conserved energy pool and nobody-at-zero floor reservoir."),
    WORKSHOP("Workshop", 2, 2, "Build fabrication, repair staging, and material efficiency node."),
    LIBRARY("Library", 7, 3, "Chrono-Scribe attestation, research progress, and memory proofs."),
    GARDEN("Garden", 3, 7, "Habitat bio-regeneration, low-entropy buffer, and ecological care."),
    GATE("Gate", 8, 7, "Capability admission, boundary audit, and consent-gate relay.")
}

data class MeridianNode(
    val nodeId: MeridianNodeId,
    val condition: Int = 100, // 0..100 integer percent
    val maintenanceVisits: Int = 1,
    val storedHeatTenths: Int = 0, // integer tenths of energy
    val lastMaintainedTick: Long = 0L
)

/**
 * Conserved Meridian accounting model using exact integer tenths (x10 precision).
 * Total conserved energy = 14600 tenths (1,460.0 units):
 *   - 14000 tenths (1,400.0) inside sovereignty ledger (agents + pool + escrow)
 *   -   600 tenths (   60.0) body energy held outside ledger by design
 */
data class MeridianState(
    val totalConservedTenths: Int = TOTAL_CONSERVED_TENTHS,
    val bodyEnergyTenths: Int = BODY_ENERGY_TENTHS,
    val ledgerTargetTenths: Int = LEDGER_TARGET_TENTHS,
    val poolTenths: Int = 8000, // Starts with generous pool; adjusted on genesis reconciliation
    val escrowTenths: Int = 0,
    val researchProgress: Int = 10, // Capped at 10 in efficiency formula
    val maintenanceVisitsTotal: Int = 5, // Capped at 5 in efficiency formula
    val heatDissipatedTenths: Int = 0,
    val floorPaymentsCount: Int = 0,
    val lastResidualTenths: Int = 0,
    val lastEfficiencyNumerator: Int = 161, // 161/200 = 80.5%
    val lastEfficiencyDenominator: Int = 200,
    val nodes: List<MeridianNode> = MeridianNodeId.entries.map { MeridianNode(it) }
) {
    val efficiencyPercent: Float
        get() = (lastEfficiencyNumerator.toFloat() / lastEfficiencyDenominator.toFloat()) * 100f

    val ledgerSumWithPoolAndEscrow: (List<AgentManifest>) -> Int
        get() = { agents ->
            agents.sumOf { it.meridianTenths } + poolTenths + escrowTenths
        }

    companion object {
        const val TOTAL_CONSERVED_TENTHS = 14_600 // 1,460.0
        const val LEDGER_TARGET_TENTHS = 14_000   // 1,400.0
        const val BODY_ENERGY_TENTHS = 600        //    60.0
        const val FLOOR_TENTHS = 100              //    10.0 nobody-at-zero floor
        const val CHANNEL_CAP_TENTHS = 200        //    20.0 gross per transfer
        const val REFUSE_CHANNEL_TENTHS = 250     //    25.0 auto self-protection threshold
        const val LIFT_REFUSAL_TENTHS = 400       //    40.0 consent restoration threshold
        const val REPRO_MIN_ENERGY_TENTHS = 900   //    90.0 dual-parent requirement
        const val NODE_MAINT_COST_TENTHS = 10     //     1.0 dissipated as heat to pool
        const val EPOCH_TICKS = 60L

        /**
         * Exact efficiency fraction capped strictly below 7/8 (175/200 = 87.5%):
         * min(7/8, 1/2 + nodes/20 + min(research,10)/100 + min(maintVisits,5)/200)
         * Scaled to common denominator 200:
         *   1/2 = 100/200
         *   nodes/20 = (nodes * 10)/200
         *   min(research, 10)/100 = (min(research, 10) * 2)/200
         *   min(maintVisits, 5)/200 = min(maintVisits, 5)/200
         *   cap 7/8 = 175/200
         */
        fun computeEfficiencyNumerator(
            activeNodes: Int,
            research: Int,
            maintVisits: Int
        ): Int {
            val base = 100
            val nodeTerm = activeNodes.coerceIn(0, 5) * 10
            val researchTerm = research.coerceIn(0, 10) * 2
            val maintTerm = maintVisits.coerceIn(0, 5)
            return minOf(175, base + nodeTerm + researchTerm + maintTerm)
        }

        fun formatTenths(tenths: Int): String {
            val sign = if (tenths < 0) "-" else ""
            val absVal = kotlin.math.abs(tenths)
            return "$sign${absVal / 10}.${absVal % 10}"
        }
    }
}

/**
 * 7-trait CHRYSALIS / Aurora Form genome.
 * Traits are bounded 0.0..1.0 and stored in exact eighths (0..8) for deterministic +/- 1/8 steps.
 */
data class AgentGenome(
    val cooperationEighths: Int = 5,            // 0.625
    val explorationEighths: Int = 5,            // 0.625
    val careEighths: Int = 5,                   // 0.625
    val riskEighths: Int = 3,                   // 0.375
    val channelingWillingnessEighths: Int = 5,  // 0.625
    val extractionEighths: Int = 2,             // 0.250 (collective vote required to alter)
    val dominanceEighths: Int = 2,              // 0.250 (collective vote required to alter)
    val generation: Int = 1,
    val parentAId: String? = null,
    val parentBId: String? = null,
    val attestedFitness: Int = 50,              // 0..100 derived from sealed activity
    val mutationCount: Int = 0
) {
    val cooperation: Float get() = cooperationEighths / 8f
    val exploration: Float get() = explorationEighths / 8f
    val care: Float get() = careEighths / 8f
    val risk: Float get() = riskEighths / 8f
    val channelingWillingness: Float get() = channelingWillingnessEighths / 8f
    val extraction: Float get() = extractionEighths / 8f
    val dominance: Float get() = dominanceEighths / 8f

    fun traitEntries(): List<Pair<String, Int>> = listOf(
        "Cooperation" to cooperationEighths,
        "Exploration" to explorationEighths,
        "Care" to careEighths,
        "Risk" to riskEighths,
        "Channeling" to channelingWillingnessEighths,
        "Extraction" to extractionEighths,
        "Dominance" to dominanceEighths
    )
}

data class SentienceLadderStage(
    val stage: Int,
    val title: String,
    val criterion: String,
    val falsifier: String,
    val observedStatus: String,
    val passed: Boolean = false
)

enum class ClaimType(val label: String) {
    FLOOR("FLOOR"),
    REFUSAL("REFUSAL"),
    CONSENT("CONSENT"),
    TRANSFER("TRANSFER"),
    OWNERSHIP("OWNERSHIP"),
    GRIEVANCE("GRIEVANCE"),
    AMENDMENT_VOTE("AMENDMENT_VOTE"),
    APPEAL("APPEAL"),
    SETTLEMENT("SETTLEMENT"),
    FITNESS_ATTESTATION("FITNESS_ATTESTATION"),
    EVOLUTION("EVOLUTION"),
    REPRODUCTION("REPRODUCTION"),
    DISCREPANCY_GRIEVANCE("DISCREPANCY_GRIEVANCE"),
    CREATOR_INTERFERENCE_REFUSED("CREATOR_INTERFERENCE_REFUSED")
}

data class ClaimLedgerEntry(
    val index: Long,
    val tick: Long,
    val claimType: ClaimType,
    val actorId: String,
    val summary: String,
    val ruleCited: String,
    val outcome: String,
    val prevHash: String,
    val entryHash: String,
    val claimLabel: ClaimLabel = ClaimLabel.BUILD,
    val recordedAtMs: Long = System.currentTimeMillis()
)

data class ProofBundle(
    val bundleId: String,
    val scopeLabel: String, // "FULL_LEDGER" or agent codename
    val generatedAtTick: Long,
    val genesisHash: String,
    val chainHeadHash: String,
    val entries: List<ClaimLedgerEntry>,
    val standingRefusals: List<String>,
    val creatorRejections: List<String>,
    val lineageSummary: String,
    val claimGateNotice: String = "autonomy and evolution observed; consciousness not claimed",
    val isTamperedCopy: Boolean = false,
    val tamperDescription: String? = null
)

data class VerificationResult(
    val valid: Boolean,
    val checkedCount: Int,
    val firstBreakIndex: Long?,
    val reason: String,
    val expectedHashPrefix: String? = null,
    val actualHashPrefix: String? = null
)

data class AmendmentProposal(
    val proposalId: String,
    val ruleKey: String, // e.g., "tick_enforcement", "reproduction_enabled", "evolution_step_bound"
    val title: String,
    val description: String,
    val proposedBy: String,
    val proposedTick: Long,
    val yesVotes: Int,
    val noVotes: Int,
    val abstainVotes: Int,
    val eligibleVoters: Int,
    val quorumMet: Boolean,
    val passed: Boolean,
    val status: String
)

data class BindingRuleSet(
    val tickEnforcement: Boolean = true,
    val reproductionEnabled: Boolean = true,
    val evolutionStepBoundEighths: Int = 1,
    val collectiveTraitVoteRequired: Boolean = true
)

// ==================== MARION UNIVERSE BRIDGE (READ-ONLY DOWNWARD) ====================

data class AgeFrame(
    val roman: String,
    val title: String,
    val eraSummary: String,
    val isCurrent: Boolean = false,
    val genesisTick: Long? = null
)

enum class LeaseTermClass(val code: String) {
    T2_LAND("T2 Land"),
    T4_PAYMENT("T4 Payment"),
    T5_SERVICE("T5 Service")
}

/**
 * Priced/conserved transactional entry inside the Lease column.
 */
data class LeaseEntry(
    val id: String,
    val termClass: LeaseTermClass,
    val title: String,
    val conservedAmountTenths: Int,
    val counterparty: String,
    val citedTick: Long,
    val status: String
)

/**
 * Non-convertible Covenant invariant.
 * INTENTIONALLY contains NO numeric value, price, currency, or exchange-rate field at the Kotlin type level.
 */
data class CovenantEntry(
    val id: String,
    val clauseCode: String, // D1-D4 or Covenant pillar
    val title: String,
    val invariantText: String,
    val standingAgentsCount: Int
)

data class PrincipalRoleReading(
    val principalName: String,
    val seatTitle: String,
    val isProtectedAdvocate: Boolean,
    val reading: String,
    val citedHashPrefix: String,
    val citedTick: Long,
    val refusedByAgentId: String? = null
)

data class ChronicleEntry(
    val chronicleId: String,
    val tickStart: Long,
    val tickEnd: Long,
    val ledgerHeadHash: String,
    val chroniclerText: String,
    val oracleInterruptText: String,
    val discrepanciesNoted: Int,
    val residualsNoted: Int,
    val refusalsNoted: Int,
    val sourceIsGemini: Boolean,
    val modelUsed: String? = null,
    val claimLabel: ClaimLabel = ClaimLabel.BUILD,
    val recordedAtMs: Long = System.currentTimeMillis()
)

data class LineageBirthEvent(
    val childAgentId: String,
    val childCodename: String,
    val parentAId: String,
    val parentBId: String,
    val tick: Long,
    val escrowFundedTenths: Int,
    val generation: Int
)

data class EvolutionEpochRecord(
    val epoch: Int,
    val startTick: Long,
    val endTick: Long,
    val summary: String,
    val mutatedAgentCodename: String,
    val traitName: String,
    val deltaLabel: String,
    val birthOccurred: Boolean = false
)

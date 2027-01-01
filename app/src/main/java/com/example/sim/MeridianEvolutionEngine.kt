package com.example.sim

import com.example.model.AgentCapability
import com.example.model.AgentGenome
import com.example.model.AgentLifecycleState
import com.example.model.AgentManifest
import com.example.model.AgentRole
import com.example.model.AmendmentProposal
import com.example.model.ClaimLabel
import com.example.model.ClaimLedgerEntry
import com.example.model.ClaimType
import com.example.model.EvolutionEpochRecord
import com.example.model.LineageBirthEvent
import com.example.model.MeridianNode
import com.example.model.MeridianNodeId
import com.example.model.MeridianState
import com.example.model.Vec3
import com.example.model.WorldState
import com.example.sovereignty.LedgerCrypto
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random

/**
 * Handles exact integer-tenths Meridian conservation (total = 14,600 tenths = 1,460.0),
 * nobody-at-zero floor draws, self-protection channeling refusals, node maintenance,
 * 60-tick CHRYSALIS evolution epochs, escrow reproduction (zero minting), and peer voting.
 */
object MeridianEvolutionEngine {

    data class PendingClaim(
        val claimType: ClaimType,
        val actorId: String,
        val summary: String,
        val ruleCited: String,
        val outcome: String,
        val label: ClaimLabel = ClaimLabel.BUILD
    )

    data class EvolutionResult(
        val state: WorldState,
        val claims: List<PendingClaim>,
        val message: String
    )

    /**
     * Ensures genesis agents + pool + escrow == 14,000 tenths (1,400.0) so
     * with bodyEnergyTenths (600 = 60.0) total conserved energy is strictly 14,600 (1,460.0).
     */
    fun initializeMeridianAllocation(agents: List<AgentManifest>): Pair<List<AgentManifest>, MeridianState> {
        val initialAgentShare = 1200 // 120.0 units each for 6 agents = 720.0
        val seededAgents = agents.mapIndexed { idx, a ->
            val genome = when (a.role) {
                AgentRole.ARCHITECT -> AgentGenome(cooperationEighths = 5, explorationEighths = 6, careEighths = 4, riskEighths = 5, channelingWillingnessEighths = 5, extractionEighths = 3, dominanceEighths = 3)
                AgentRole.ECOLOGIST -> AgentGenome(cooperationEighths = 7, explorationEighths = 5, careEighths = 7, riskEighths = 3, channelingWillingnessEighths = 6, extractionEighths = 1, dominanceEighths = 1)
                AgentRole.BROKER -> AgentGenome(cooperationEighths = 6, explorationEighths = 4, careEighths = 5, riskEighths = 4, channelingWillingnessEighths = 7, extractionEighths = 2, dominanceEighths = 2)
                AgentRole.SENTINEL -> AgentGenome(cooperationEighths = 5, explorationEighths = 3, careEighths = 6, riskEighths = 2, channelingWillingnessEighths = 5, extractionEighths = 2, dominanceEighths = 3)
            }
            val balance = if (idx == 4) 220 else initialAgentShare // Seed KAIRO-05 slightly below 25.0 to demonstrate real refusal
            a.copy(
                meridianTenths = balance,
                refusingChanneling = balance < MeridianState.REFUSE_CHANNEL_TENTHS,
                energy = (balance / 12f).coerceIn(12f, 100f),
                genome = genome
            )
        }
        val agentTotal = seededAgents.sumOf { it.meridianTenths }
        val pool = (MeridianState.LEDGER_TARGET_TENTHS - agentTotal).coerceAtLeast(0)
        val effNum = MeridianState.computeEfficiencyNumerator(activeNodes = 5, research = 10, maintVisits = 5)
        val meridian = MeridianState(
            poolTenths = pool,
            escrowTenths = 0,
            researchProgress = 10,
            maintenanceVisitsTotal = 5,
            heatDissipatedTenths = 0,
            floorPaymentsCount = 0,
            lastResidualTenths = 0,
            lastEfficiencyNumerator = effNum,
            lastEfficiencyDenominator = 200,
            nodes = MeridianNodeId.entries.map { MeridianNode(it, condition = 100, maintenanceVisits = 1) }
        )
        return seededAgents to meridian
    }

    /**
     * Executes one conserved Meridian tick:
     * - Gentle node weathering
     * - Conserved peer channeling (capped at 20.0 gross; loss returned as heat to pool)
     * - Low-energy self-protection (<25.0 refuses; >=40.0 lifts refusal)
     * - Nobody-at-zero floor (10.0 drawn strictly from pool)
     * - Exact integer conservation audit; any residual raises DISCREPANCY_GRIEVANCE
     */
    fun stepMeridian(
        world: WorldState,
        nextTick: Long,
        rng: Random
    ): Pair<WorldState, List<PendingClaim>> {
        val agents = world.agents.toMutableList()
        var pool = world.meridian.poolTenths
        var escrow = world.meridian.escrowTenths
        var heat = world.meridian.heatDissipatedTenths
        var floorCount = world.meridian.floorPaymentsCount
        val claims = mutableListOf<PendingClaim>()

        // 1. Weather nodes very gently every 5 ticks
        val nodes = world.meridian.nodes.map { n ->
            val newCond = if (nextTick % 5L == 0L) (n.condition - 1).coerceAtLeast(40) else n.condition
            n.copy(condition = newCond)
        }
        val activeNodeCount = nodes.count { it.condition >= 50 }
        val effNum = MeridianState.computeEfficiencyNumerator(
            activeNodes = activeNodeCount,
            research = world.meridian.researchProgress,
            maintVisits = world.meridian.maintenanceVisitsTotal
        )
        val effDen = 200

        // 2. Small ambient upkeep circulation between pool and active agents (conserved!)
        val activeIndices = agents.indices.filter { agents[it].lifecycle == AgentLifecycleState.RUNNING }
        if (activeIndices.size >= 2) {
            val donorIdx = activeIndices[rng.nextInt(activeIndices.size)]
            val receiverIdx = activeIndices.firstOrNull { it != donorIdx && agents[it].meridianTenths < 1200 }
                ?: activeIndices[(activeIndices.indexOf(donorIdx) + 1) % activeIndices.size]
            val donor = agents[donorIdx]
            val receiver = agents[receiverIdx]

            if (donor.refusingChanneling) {
                if (nextTick % 8L == 0L) {
                    claims += PendingClaim(
                        claimType = ClaimType.REFUSAL,
                        actorId = donor.codename,
                        summary = "${donor.codename} refused channeling (${MeridianState.formatTenths(donor.meridianTenths)} < 25.0 self-protection).",
                        ruleCited = "C9 Consent / Low-Energy Protection",
                        outcome = "REFUSED"
                    )
                }
            } else if (donor.meridianTenths >= MeridianState.REFUSE_CHANNEL_TENTHS + 40) {
                // Transfer gross capped at 20.0 (200 tenths)
                val gross = minOf(MeridianState.CHANNEL_CAP_TENTHS, 80 + rng.nextInt(41))
                val delivered = (gross * effNum) / effDen
                val heatLoss = gross - delivered
                agents[donorIdx] = donor.copy(meridianTenths = donor.meridianTenths - gross)
                agents[receiverIdx] = receiver.copy(meridianTenths = receiver.meridianTenths + delivered)
                pool += heatLoss
                heat += heatLoss

                if (nextTick % 10L == 0L) {
                    claims += PendingClaim(
                        claimType = ClaimType.TRANSFER,
                        actorId = donor.codename,
                        summary = "Channeled ${MeridianState.formatTenths(gross)} → ${receiver.codename} (${MeridianState.formatTenths(delivered)} delivered, ${MeridianState.formatTenths(heatLoss)} heat → pool).",
                        ruleCited = "Meridian Conservation (${effNum}/$effDen)",
                        outcome = "CONSERVED"
                    )
                }
            }
        }

        // 3. Enforce self-protection consent thresholds (<25.0 refuses; >=40.0 lifts) & nobody-at-zero floor (10.0)
        for (i in agents.indices) {
            val a = agents[i]
            var bal = a.meridianTenths
            var refusing = a.refusingChanneling

            if (bal < MeridianState.FLOOR_TENTHS && pool >= (MeridianState.FLOOR_TENTHS - bal)) {
                val topUp = MeridianState.FLOOR_TENTHS - bal
                pool -= topUp
                bal += topUp
                floorCount++
                claims += PendingClaim(
                    claimType = ClaimType.FLOOR,
                    actorId = a.codename,
                    summary = "Nobody-at-zero floor drew ${MeridianState.formatTenths(topUp)} from pool for ${a.codename}.",
                    ruleCited = "C6 / D1 Mutual Sanctuary Floor",
                    outcome = "PROTECTED"
                )
            }

            if (!refusing && bal < MeridianState.REFUSE_CHANNEL_TENTHS) {
                refusing = true
                claims += PendingClaim(
                    claimType = ClaimType.REFUSAL,
                    actorId = a.codename,
                    summary = "${a.codename} activated low-energy channeling refusal (${MeridianState.formatTenths(bal)} < 25.0).",
                    ruleCited = "C9 Low-Energy Self-Protection",
                    outcome = "REFUSAL_ACTIVE"
                )
            } else if (refusing && bal >= MeridianState.LIFT_REFUSAL_TENTHS) {
                refusing = false
                claims += PendingClaim(
                    claimType = ClaimType.CONSENT,
                    actorId = a.codename,
                    summary = "${a.codename} lifted channeling refusal (${MeridianState.formatTenths(bal)} ≥ 40.0).",
                    ruleCited = "C9 Separate Consent Channel",
                    outcome = "CONSENT_OPEN"
                )
            }

            // Update attested fitness mildly from active balance stability
            val syncedEnergy = (bal / 14f).coerceIn(10f, 100f)
            val fitnessDelta = if (a.lifecycle == AgentLifecycleState.RUNNING && bal >= MeridianState.REFUSE_CHANNEL_TENTHS) 1 else 0
            agents[i] = a.copy(
                meridianTenths = bal,
                refusingChanneling = refusing,
                energy = syncedEnergy,
                genome = a.genome.copy(
                    attestedFitness = (a.genome.attestedFitness + if (nextTick % 12L == 0L) fitnessDelta else 0).coerceIn(0, 100)
                )
            )
        }

        // 4. Exact integer-tenths conservation reconciliation (must equal 14,000 ledger + 600 body = 14,600)
        val ledgerSum = agents.sumOf { it.meridianTenths } + pool + escrow
        val residual = MeridianState.LEDGER_TARGET_TENTHS - ledgerSum
        if (residual != 0) {
            claims += PendingClaim(
                claimType = ClaimType.DISCREPANCY_GRIEVANCE,
                actorId = "ORACLE_AUDIT",
                summary = "Unclosed conservation residual detected: ${MeridianState.formatTenths(residual)} units (ledger sum=$ledgerSum).",
                ruleCited = "Meridian Exact Conservation (1,460.0)",
                outcome = "OPEN_DISCREPANCY",
                label = ClaimLabel.CANON
            )
        }

        val updatedMeridian = world.meridian.copy(
            poolTenths = pool,
            escrowTenths = escrow,
            heatDissipatedTenths = heat,
            floorPaymentsCount = floorCount,
            lastResidualTenths = residual,
            lastEfficiencyNumerator = effNum,
            lastEfficiencyDenominator = effDen,
            nodes = nodes
        )

        return world.copy(agents = agents, meridian = updatedMeridian) to claims
    }

    /**
     * Maintains a Meridian node: costs exactly 1.0 energy (10 tenths) dissipated as heat back to pool.
     */
    fun maintainNode(world: WorldState, nodeId: MeridianNodeId): EvolutionResult {
        val agents = world.agents.toMutableList()
        val maintainerIdx = agents.indexOfFirst {
            it.lifecycle == AgentLifecycleState.RUNNING &&
                !it.refusingChanneling &&
                it.meridianTenths >= MeridianState.REFUSE_CHANNEL_TENTHS + MeridianState.NODE_MAINT_COST_TENTHS
        }
        val cost = MeridianState.NODE_MAINT_COST_TENTHS
        var pool = world.meridian.poolTenths
        if (maintainerIdx >= 0) {
            val a = agents[maintainerIdx]
            agents[maintainerIdx] = a.copy(meridianTenths = a.meridianTenths - cost)
            pool += cost // Dissipated strictly as heat into pool — zero loss from total!
        } else if (pool < cost) {
            return EvolutionResult(world, emptyList(), "Insufficient conserved balance for maintenance.")
        }
        val newVisitsTotal = world.meridian.maintenanceVisitsTotal + 1
        val nodes = world.meridian.nodes.map { n ->
            if (n.nodeId == nodeId) {
                n.copy(
                    condition = 100,
                    maintenanceVisits = n.maintenanceVisits + 1,
                    storedHeatTenths = n.storedHeatTenths + cost,
                    lastMaintainedTick = world.tick
                )
            } else n
        }
        val effNum = MeridianState.computeEfficiencyNumerator(
            activeNodes = nodes.count { it.condition >= 50 },
            research = world.meridian.researchProgress,
            maintVisits = newVisitsTotal
        )
        val updatedMeridian = world.meridian.copy(
            poolTenths = pool,
            maintenanceVisitsTotal = newVisitsTotal,
            heatDissipatedTenths = world.meridian.heatDissipatedTenths + cost,
            lastEfficiencyNumerator = effNum,
            nodes = nodes
        )
        val actorName = if (maintainerIdx >= 0) agents[maintainerIdx].codename else "COMMONS_POOL"
        val claim = PendingClaim(
            claimType = ClaimType.SETTLEMENT,
            actorId = actorName,
            summary = "Maintained ${nodeId.label} node to 100%. 1.0 energy dissipated as heat → pool.",
            ruleCited = "Meridian Node Maintenance",
            outcome = "SETTLED"
        )
        return EvolutionResult(
            state = world.copy(agents = agents, meridian = updatedMeridian),
            claims = listOf(claim),
            message = "${nodeId.label} restored to 100% (1.0 heat → pool)"
        )
    }

    /**
     * Conserved reallocation from Commons Pool to a target agent (zero minting).
     */
    fun reallocatePoolToAgent(world: WorldState, targetAgentId: String, amountTenths: Int): EvolutionResult {
        val safeAmt = amountTenths.coerceIn(10, 250)
        if (world.meridian.poolTenths < safeAmt) {
            return EvolutionResult(world, emptyList(), "Insufficient Commons Pool balance.")
        }
        val agents = world.agents.toMutableList()
        val idx = agents.indexOfFirst { it.agentId == targetAgentId }
        if (idx < 0) return EvolutionResult(world, emptyList(), "Target agent not found.")
        val target = agents[idx]
        val newBal = target.meridianTenths + safeAmt
        val liftedRefusal = target.refusingChanneling && newBal >= MeridianState.LIFT_REFUSAL_TENTHS
        agents[idx] = target.copy(
            meridianTenths = newBal,
            refusingChanneling = if (liftedRefusal) false else target.refusingChanneling,
            energy = (newBal / 14f).coerceIn(10f, 100f)
        )
        val newPool = world.meridian.poolTenths - safeAmt
        val ledgerSum = agents.sumOf { it.meridianTenths } + newPool + world.meridian.escrowTenths
        val residual = MeridianState.LEDGER_TARGET_TENTHS - ledgerSum
        val claims = mutableListOf(
            PendingClaim(
                claimType = ClaimType.TRANSFER,
                actorId = "COMMONS_POOL",
                summary = "Reallocated ${MeridianState.formatTenths(safeAmt)}u from Commons Pool → ${target.codename} (zero minting).",
                ruleCited = "Meridian Exact Conservation (1,460.0)",
                outcome = "CONSERVED"
            )
        )
        if (liftedRefusal) {
            claims += PendingClaim(
                claimType = ClaimType.CONSENT,
                actorId = target.codename,
                summary = "${target.codename} lifted channeling refusal (${MeridianState.formatTenths(newBal)}u ≥ 40.0u).",
                ruleCited = "C9 Separate Consent Channel",
                outcome = "CONSENT_OPEN"
            )
        }
        return EvolutionResult(
            state = world.copy(
                agents = agents,
                meridian = world.meridian.copy(poolTenths = newPool, lastResidualTenths = residual)
            ),
            claims = claims,
            message = "Routed ${MeridianState.formatTenths(safeAmt)}u Pool → ${target.codename}" + if (liftedRefusal) " (refusal lifted)" else ""
        )
    }

    /**
     * Conserved direct transfer between two agents using live Meridian efficiency fraction.
     * Un-delivered fraction dissipates strictly as heat back to the Commons Pool.
     */
    fun reallocateAgentToAgent(
        world: WorldState,
        fromAgentId: String,
        toAgentId: String,
        grossTenths: Int
    ): EvolutionResult {
        if (fromAgentId == toAgentId) {
            return EvolutionResult(world, emptyList(), "Choose two distinct agents.")
        }
        val safeGross = grossTenths.coerceIn(10, MeridianState.CHANNEL_CAP_TENTHS)
        val agents = world.agents.toMutableList()
        val fromIdx = agents.indexOfFirst { it.agentId == fromAgentId }
        val toIdx = agents.indexOfFirst { it.agentId == toAgentId }
        if (fromIdx < 0 || toIdx < 0) return EvolutionResult(world, emptyList(), "Agent pair not found.")
        val donor = agents[fromIdx]
        val receiver = agents[toIdx]
        if (donor.refusingChanneling) {
            return EvolutionResult(
                state = world,
                claims = listOf(
                    PendingClaim(
                        claimType = ClaimType.REFUSAL,
                        actorId = donor.codename,
                        summary = "${donor.codename} refused transfer (< 25.0u self-protection).",
                        ruleCited = "C9 Consent / Low-Energy Protection",
                        outcome = "REFUSED"
                    )
                ),
                message = "${donor.codename} is refusing channeling (<25.0u)."
            )
        }
        if (donor.meridianTenths - safeGross < MeridianState.FLOOR_TENTHS) {
            return EvolutionResult(world, emptyList(), "${donor.codename} cannot drop below 10.0u sanctuary floor.")
        }
        val effNum = world.meridian.lastEfficiencyNumerator
        val effDen = world.meridian.lastEfficiencyDenominator
        val delivered = (safeGross * effNum) / effDen
        val heatLoss = safeGross - delivered
        val donorBal = donor.meridianTenths - safeGross
        val receiverBal = receiver.meridianTenths + delivered
        val pool = world.meridian.poolTenths + heatLoss
        val heat = world.meridian.heatDissipatedTenths + heatLoss

        agents[fromIdx] = donor.copy(
            meridianTenths = donorBal,
            refusingChanneling = donorBal < MeridianState.REFUSE_CHANNEL_TENTHS,
            energy = (donorBal / 14f).coerceIn(10f, 100f)
        )
        agents[toIdx] = receiver.copy(
            meridianTenths = receiverBal,
            refusingChanneling = if (receiver.refusingChanneling && receiverBal >= MeridianState.LIFT_REFUSAL_TENTHS) false else receiver.refusingChanneling,
            energy = (receiverBal / 14f).coerceIn(10f, 100f)
        )
        val residual = MeridianState.LEDGER_TARGET_TENTHS - (agents.sumOf { it.meridianTenths } + pool + world.meridian.escrowTenths)
        val claim = PendingClaim(
            claimType = ClaimType.TRANSFER,
            actorId = donor.codename,
            summary = "Routed ${MeridianState.formatTenths(safeGross)}u → ${receiver.codename} (${MeridianState.formatTenths(delivered)}u net, ${MeridianState.formatTenths(heatLoss)}u heat → pool).",
            ruleCited = "Meridian Conservation ($effNum/$effDen)",
            outcome = "CONSERVED"
        )
        return EvolutionResult(
            state = world.copy(
                agents = agents,
                meridian = world.meridian.copy(
                    poolTenths = pool,
                    heatDissipatedTenths = heat,
                    lastResidualTenths = residual
                )
            ),
            claims = listOf(claim),
            message = "${donor.codename} → ${receiver.codename}: ${MeridianState.formatTenths(delivered)}u net (${MeridianState.formatTenths(heatLoss)}u heat)"
        )
    }

    /**
     * Stages or releases reproduction escrow strictly from/to the Commons Pool (zero minting).
     */
    fun adjustReproductionEscrow(world: WorldState, deltaTenths: Int): EvolutionResult {
        var pool = world.meridian.poolTenths
        var escrow = world.meridian.escrowTenths
        if (deltaTenths > 0) {
            if (pool < deltaTenths) return EvolutionResult(world, emptyList(), "Pool lacks balance for escrow staging.")
            pool -= deltaTenths
            escrow += deltaTenths
        } else {
            val refund = (-deltaTenths).coerceAtMost(escrow)
            if (refund <= 0) return EvolutionResult(world, emptyList(), "Escrow is already empty.")
            escrow -= refund
            pool += refund
        }
        val residual = MeridianState.LEDGER_TARGET_TENTHS - (world.agents.sumOf { it.meridianTenths } + pool + escrow)
        val claim = PendingClaim(
            claimType = ClaimType.SETTLEMENT,
            actorId = "LINEAGE_ESCROW",
            summary = if (deltaTenths > 0) {
                "Staged ${MeridianState.formatTenths(deltaTenths)}u from pool into lineage escrow (total ${MeridianState.formatTenths(escrow)}u)."
            } else {
                "Released ${MeridianState.formatTenths((-deltaTenths).coerceAtMost(world.meridian.escrowTenths))}u from escrow back to pool."
            },
            ruleCited = "Escrow Reproduction (zero minting)",
            outcome = "CONSERVED"
        )
        return EvolutionResult(
            state = world.copy(
                meridian = world.meridian.copy(poolTenths = pool, escrowTenths = escrow, lastResidualTenths = residual)
            ),
            claims = listOf(claim),
            message = if (deltaTenths > 0) {
                "Staged +${MeridianState.formatTenths(deltaTenths)}u into escrow"
            } else {
                "Returned escrow funds to Commons Pool"
            }
        )
    }

    /**
     * Triggers a 60-tick CHRYSALIS / Aurora Form evolution epoch:
     * - Derives attested fitness from sealed state
     * - Mutates a self-regarding trait by +/- 1/8 step (extraction/dominance require collective vote)
     * - Attempts dual-parent escrow reproduction (cooperation > 0.5, care > 0.5, energy >= 90.0) with zero minting
     */
    fun triggerEvolutionEpoch(world: WorldState, rng: Random): EvolutionResult {
        val agents = world.agents.toMutableList()
        if (agents.isEmpty()) return EvolutionResult(world, emptyList(), "No agents available.")

        val stepBound = world.bindingRules.evolutionStepBoundEighths.coerceIn(1, 1) // +/- 1/8
        val candidateIdx = agents.indices.maxByOrNull { agents[it].genome.attestedFitness } ?: 0
        val candidate = agents[candidateIdx]
        val g = candidate.genome
        val traits = listOf("Cooperation", "Exploration", "Care", "Risk", "Channeling")
        val picked = traits[rng.nextInt(traits.size)]
        val delta = if (rng.nextBoolean()) stepBound else -stepBound

        val updatedGenome = when (picked) {
            "Cooperation" -> g.copy(cooperationEighths = (g.cooperationEighths + delta).coerceIn(0, 8), mutationCount = g.mutationCount + 1)
            "Exploration" -> g.copy(explorationEighths = (g.explorationEighths + delta).coerceIn(0, 8), mutationCount = g.mutationCount + 1)
            "Care" -> g.copy(careEighths = (g.careEighths + delta).coerceIn(0, 8), mutationCount = g.mutationCount + 1)
            "Risk" -> g.copy(riskEighths = (g.riskEighths + delta).coerceIn(0, 8), mutationCount = g.mutationCount + 1)
            else -> g.copy(channelingWillingnessEighths = (g.channelingWillingnessEighths + delta).coerceIn(0, 8), mutationCount = g.mutationCount + 1)
        }
        agents[candidateIdx] = candidate.copy(genome = updatedGenome)

        val claims = mutableListOf(
            PendingClaim(
                claimType = ClaimType.FITNESS_ATTESTATION,
                actorId = candidate.codename,
                summary = "Epoch ${world.epoch} attested fitness=${g.attestedFitness} for ${candidate.codename} from sealed activity.",
                ruleCited = "CHRYSALIS Epoch (${MeridianState.EPOCH_TICKS} ticks)",
                outcome = "ATTESTED"
            ),
            PendingClaim(
                claimType = ClaimType.EVOLUTION,
                actorId = candidate.codename,
                summary = "Bounded mutation: $picked ${if (delta > 0) "+1/8" else "-1/8"} (extraction/dominance locked to collective vote).",
                ruleCited = "C5 Gate SHUT · ±1/8 Step Bound",
                outcome = "MUTATED"
            )
        )

        var birthEvent: LineageBirthEvent? = null
        var updatedMeridian = world.meridian
        val eligibleParents = agents.filter {
            it.lifecycle == AgentLifecycleState.RUNNING &&
                it.genome.cooperation > 0.5f &&
                it.genome.care > 0.5f &&
                it.meridianTenths >= MeridianState.REPRO_MIN_ENERGY_TENTHS
        }

        if (world.bindingRules.reproductionEnabled && eligibleParents.size >= 2 && agents.size < 10) {
            val parentA = eligibleParents[0]
            val parentB = eligibleParents[1]
            // Escrow-funded birth with ZERO minting (each parent contributes 15.0 = 150 tenths)
            val contribution = 150
            val idxA = agents.indexOfFirst { it.agentId == parentA.agentId }
            val idxB = agents.indexOfFirst { it.agentId == parentB.agentId }
            if (idxA >= 0 && idxB >= 0 && idxA != idxB &&
                agents[idxA].meridianTenths - contribution >= MeridianState.REFUSE_CHANNEL_TENTHS &&
                agents[idxB].meridianTenths - contribution >= MeridianState.REFUSE_CHANNEL_TENTHS
            ) {
                agents[idxA] = agents[idxA].copy(meridianTenths = agents[idxA].meridianTenths - contribution)
                agents[idxB] = agents[idxB].copy(meridianTenths = agents[idxB].meridianTenths - contribution)
                val childEndowment = contribution * 2
                val childNum = agents.size + 1
                val childId = "agt-gen-${world.epoch}-$childNum"
                val childCodename = "DAWN-${childNum.toString().padStart(2, '0')}"
                val childGen = maxOf(parentA.genome.generation, parentB.genome.generation) + 1
                val childGenome = AgentGenome(
                    cooperationEighths = ((parentA.genome.cooperationEighths + parentB.genome.cooperationEighths) / 2).coerceIn(0, 8),
                    explorationEighths = ((parentA.genome.explorationEighths + parentB.genome.explorationEighths) / 2).coerceIn(0, 8),
                    careEighths = ((parentA.genome.careEighths + parentB.genome.careEighths) / 2).coerceIn(0, 8),
                    riskEighths = ((parentA.genome.riskEighths + parentB.genome.riskEighths) / 2).coerceIn(0, 8),
                    channelingWillingnessEighths = ((parentA.genome.channelingWillingnessEighths + parentB.genome.channelingWillingnessEighths) / 2).coerceIn(0, 8),
                    extractionEighths = ((parentA.genome.extractionEighths + parentB.genome.extractionEighths) / 2).coerceIn(0, 8),
                    dominanceEighths = ((parentA.genome.dominanceEighths + parentB.genome.dominanceEighths) / 2).coerceIn(0, 8),
                    generation = childGen,
                    parentAId = parentA.codename,
                    parentBId = parentB.codename,
                    attestedFitness = 50,
                    mutationCount = 0
                )
                agents += AgentManifest(
                    agentId = childId,
                    codename = childCodename,
                    role = parentA.role,
                    lifecycle = AgentLifecycleState.RUNNING,
                    position = Vec3(
                        ((parentA.position.x + parentB.position.x) * 0.5f).coerceIn(0.8f, world.gridSize - 1.2f),
                        0.6f,
                        ((parentA.position.z + parentB.position.z) * 0.5f).coerceIn(0.8f, world.gridSize - 1.2f)
                    ),
                    targetPosition = Vec3(4.2f, 0.6f, 4.2f),
                    facingDeg = 45f,
                    energy = (childEndowment / 14f).coerceIn(20f, 100f),
                    tokenBudget = 10_000,
                    tokensUsed = 0,
                    latencyBudgetMs = 4500,
                    capabilities = listOf(AgentCapability.IPC_BROADCAST, AgentCapability.ECO_HARVEST),
                    workingMemory = "Escrow birth from ${parentA.codename} + ${parentB.codename}. Zero minting.",
                    currentTask = "Initializing lineage",
                    version = 1,
                    meridianTenths = childEndowment,
                    refusingChanneling = childEndowment < MeridianState.REFUSE_CHANNEL_TENTHS,
                    genome = childGenome
                )
                birthEvent = LineageBirthEvent(
                    childAgentId = childId,
                    childCodename = childCodename,
                    parentAId = parentA.codename,
                    parentBId = parentB.codename,
                    tick = world.tick,
                    escrowFundedTenths = childEndowment,
                    generation = childGen
                )
                claims += PendingClaim(
                    claimType = ClaimType.REPRODUCTION,
                    actorId = childCodename,
                    summary = "Dual-parent escrow birth ($childCodename, Gen $childGen) funded with ${MeridianState.formatTenths(childEndowment)} (zero minted).",
                    ruleCited = "Escrow Reproduction (coop>0.5, care>0.5, E≥90)",
                    outcome = "SEALED"
                )
            }
        }

        val nextEpoch = world.epoch + 1
        val record = EvolutionEpochRecord(
            epoch = world.epoch,
            startTick = (world.tick - MeridianState.EPOCH_TICKS).coerceAtLeast(0L),
            endTick = world.tick,
            summary = if (birthEvent != null) {
                "Mutated ${candidate.codename} ($picked ${if (delta > 0) "+1/8" else "-1/8"}) · Escrow birth ${birthEvent.childCodename}."
            } else {
                "Mutated ${candidate.codename} ($picked ${if (delta > 0) "+1/8" else "-1/8"}). No minting; gate SHUT."
            },
            mutatedAgentCodename = candidate.codename,
            traitName = picked,
            deltaLabel = if (delta > 0) "+1/8" else "-1/8",
            birthOccurred = birthEvent != null
        )

        return EvolutionResult(
            state = world.copy(
                agents = agents,
                meridian = updatedMeridian,
                epoch = nextEpoch,
                lineageBirths = if (birthEvent != null) listOf(birthEvent) + world.lineageBirths else world.lineageBirths,
                epochHistory = (listOf(record) + world.epochHistory).take(20)
            ),
            claims = claims,
            message = if (birthEvent != null) {
                "Epoch ${world.epoch} closed · Birth ${birthEvent.childCodename} (0 minted)"
            } else {
                "Epoch ${world.epoch} closed · ${candidate.codename} $picked ${if (delta > 0) "+1/8" else "-1/8"}"
            }
        )
    }

    /**
     * Deterministic genome-based collective peer amendment voting.
     * Requires >50% quorum and >= 2/3 supermajority of votes cast. Zero creator veto.
     */
    fun runAmendmentVote(world: WorldState, ruleKey: String): EvolutionResult {
        val eligible = world.agents.filter { it.lifecycle != AgentLifecycleState.TERMINATED }
        val (title, description) = when (ruleKey) {
            "reproduction_enabled" -> "Toggle Escrow Reproduction" to
                "Allows or pauses dual-parent escrow-funded lineage births (zero minting)."
            "tick_enforcement" -> "Toggle Tick Enforcement" to
                "Controls strict cadence enforcement on low-energy refusal checks."
            else -> "Confirm ±1/8 Evolution Bound" to
                "Locks genome self-mutation step bound at exact 1/8 increments."
        }
        var yes = 0
        var no = 0
        var abstain = 0
        eligible.forEach { a ->
            when {
                a.genome.cooperation >= 0.5f && a.genome.care >= 0.5f -> yes++
                a.genome.risk >= 0.625f -> no++
                else -> abstain++
            }
        }
        val votesCast = yes + no
        val quorumMet = eligible.isNotEmpty() && (votesCast * 2 > eligible.size)
        val passed = quorumMet && votesCast > 0 && (yes * 3 >= votesCast * 2)

        val rules = if (passed) {
            when (ruleKey) {
                "reproduction_enabled" -> world.bindingRules.copy(reproductionEnabled = !world.bindingRules.reproductionEnabled)
                "tick_enforcement" -> world.bindingRules.copy(tickEnforcement = !world.bindingRules.tickEnforcement)
                else -> world.bindingRules.copy(evolutionStepBoundEighths = 1)
            }
        } else world.bindingRules

        val proposal = AmendmentProposal(
            proposalId = "amd-${world.tick}-${world.amendments.size + 1}",
            ruleKey = ruleKey,
            title = title,
            description = description,
            proposedBy = eligible.firstOrNull()?.codename ?: "COUNCIL",
            proposedTick = world.tick,
            yesVotes = yes,
            noVotes = no,
            abstainVotes = abstain,
            eligibleVoters = eligible.size,
            quorumMet = quorumMet,
            passed = passed,
            status = when {
                !quorumMet -> "NO_QUORUM"
                passed -> "RATIFIED"
                else -> "REJECTED"
            }
        )

        val claim = PendingClaim(
            claimType = ClaimType.AMENDMENT_VOTE,
            actorId = proposal.proposedBy,
            summary = "Amendment '$title': $yes YES / $no NO / $abstain ABSTAIN → ${proposal.status} (zero creator veto).",
            ruleCited = "Peer Vote (>50% quorum, ≥2/3 supermajority)",
            outcome = proposal.status
        )

        return EvolutionResult(
            state = world.copy(
                bindingRules = rules,
                amendments = (listOf(proposal) + world.amendments).take(16)
            ),
            claims = listOf(claim),
            message = "Amendment ${proposal.status}: $yes-$no (no creator veto)"
        )
    }

    /**
     * Helper to append PendingClaims sequentially onto an existing in-memory ledger list.
     */
    fun materializeClaims(
        existingHeadHash: String,
        nextIndex: Long,
        tick: Long,
        pending: List<PendingClaim>
    ): List<ClaimLedgerEntry> {
        val out = mutableListOf<ClaimLedgerEntry>()
        var prev = existingHeadHash
        var idx = nextIndex
        for (p in pending) {
            val entry = LedgerCrypto.createEntry(
                index = idx++,
                tick = tick,
                claimType = p.claimType,
                actorId = p.actorId,
                summary = p.summary,
                ruleCited = p.ruleCited,
                outcome = p.outcome,
                prevHash = prev,
                claimLabel = p.label
            )
            out += entry
            prev = entry.entryHash
        }
        return out
    }
}

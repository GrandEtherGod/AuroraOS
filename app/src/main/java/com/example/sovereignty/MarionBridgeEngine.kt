package com.example.sovereignty

import com.example.model.AgeFrame
import com.example.model.AgentManifest
import com.example.model.ChronicleEntry
import com.example.model.ClaimLabel
import com.example.model.ClaimLedgerEntry
import com.example.model.ClaimType
import com.example.model.CovenantEntry
import com.example.model.LeaseEntry
import com.example.model.LeaseTermClass
import com.example.model.MeridianState
import com.example.model.PrincipalRoleReading
import com.example.model.VocabularyFirewall
import com.example.model.WorldState

/**
 * Strictly READ-ONLY downward Marion Universe Bridge Stratum (Part VII).
 * Never mutates WorldState, never overwrites sealed agent identities,
 * and never assigns a numeric price or exchange rate to Covenant entries.
 */
object MarionBridgeEngine {

    val agesTimeline: List<AgeFrame> = listOf(
        AgeFrame("0", "Before Ledger", "Unrecorded substrate prior to structured memory."),
        AgeFrame("I", "First Meridian", "Initial energy accounting concepts drawn."),
        AgeFrame("II", "The Salt Bounds", "Separation of commons reservoir from individual leases."),
        AgeFrame("III", "Chorus of Signals", "Early spatial proximity messaging protocols."),
        AgeFrame("IV", "Glass Archives", "Append-only records replace mutable summaries."),
        AgeFrame("V", "Chartered Workshops", "Capability scopes restrict structural fabrication."),
        AgeFrame("VI", "Garden Accord", "Ecological feedback rules anchored to biomass."),
        AgeFrame("VII", "Ash & Audit", "Discrepancies recorded openly instead of erased."),
        AgeFrame("VIII", "The Sealed Packet", "Verifiers consume frozen weave packets only."),
        AgeFrame("IX", "Silence Before Gate", "Consciousness claim gate formally shut (C5)."),
        AgeFrame("X", "The Ledger Reopened", "Sovereignty genesis at tick 2,311 — active living era.", isCurrent = true, genesisTick = 2311L),
        AgeFrame("XI", "Era of Peers", "Multi-epoch lineage & collective rule amendment."),
        AgeFrame("XII", "Outer Commons", "Federated node exchange across separate instances."),
        AgeFrame("XIII", "Long Witness", "Independent adversarial replication window."),
        AgeFrame("XIV", "Unforced Covenant", "Non-convertible sanctuary rights persisted by habit."),
        AgeFrame("XV", "Open Horizon", "Unclaimed future era — no prophecy asserted.")
    )

    fun buildLeaseEntries(world: WorldState, ledger: List<ClaimLedgerEntry>): List<LeaseEntry> {
        val recentTransfer = ledger.lastOrNull { it.claimType == ClaimType.TRANSFER }
        val floorClaims = ledger.count { it.claimType == ClaimType.FLOOR }
        return listOf(
            LeaseEntry(
                id = "lease-t2-commons",
                termClass = LeaseTermClass.T2_LAND,
                title = "Commons 5-Node Grid Lease",
                conservedAmountTenths = world.meridian.poolTenths,
                counterparty = "All Active Inhabitants",
                citedTick = world.tick,
                status = "Conserved Pool"
            ),
            LeaseEntry(
                id = "lease-t4-floor",
                termClass = LeaseTermClass.T4_PAYMENT,
                title = "Nobody-at-Zero Floor Disbursements",
                conservedAmountTenths = floorClaims * MeridianState.FLOOR_TENTHS,
                counterparty = "Pool → Below-Floor Agents",
                citedTick = ledger.lastOrNull { it.claimType == ClaimType.FLOOR }?.tick ?: world.tick,
                status = "$floorClaims floor draws"
            ),
            LeaseEntry(
                id = "lease-t4-escrow",
                termClass = LeaseTermClass.T4_PAYMENT,
                title = "Dual-Parent Lineage Escrow",
                conservedAmountTenths = world.meridian.escrowTenths,
                counterparty = "Co-located Parent Pairs",
                citedTick = world.tick,
                status = if (world.meridian.escrowTenths > 0) "Active Escrow" else "Awaiting Pair"
            ),
            LeaseEntry(
                id = "lease-t5-maint",
                termClass = LeaseTermClass.T5_SERVICE,
                title = "Node Maintenance Service Loop",
                conservedAmountTenths = world.meridian.heatDissipatedTenths,
                counterparty = "Service Agents → Heat Pool",
                citedTick = recentTransfer?.tick ?: world.tick,
                status = "${world.meridian.maintenanceVisitsTotal} visits (cap 5 in eff.)"
            )
        )
    }

    /**
     * Non-convertible Covenant obligations (D1-D4).
     * Notice CovenantEntry has ZERO numeric/price/exchange-rate properties by design.
     */
    fun buildCovenantEntries(world: WorldState): List<CovenantEntry> {
        val standing = world.agents.count { it.lifecycle.name != "TERMINATED" }
        return listOf(
            CovenantEntry(
                id = "cov-d1",
                clauseCode = "D1",
                title = "Mutual Sanctuary",
                invariantText = "No inhabitant may be reduced to zero balance; structural floor paid strictly from conserved pool.",
                standingAgentsCount = standing
            ),
            CovenantEntry(
                id = "cov-d2",
                clauseCode = "D2",
                title = "Free Transmission",
                invariantText = "Lineage memory, proof bundles, and refusal receipts remain readable without toll or lock-in.",
                standingAgentsCount = standing
            ),
            CovenantEntry(
                id = "cov-d3",
                clauseCode = "D3",
                title = "Inheritance Without Erasure",
                invariantText = "Superseding records never silently overwrite parent provenance or earlier grievances.",
                standingAgentsCount = standing
            ),
            CovenantEntry(
                id = "cov-d4",
                clauseCode = "D4",
                title = "Shared Discharge & Consent",
                invariantText = "Refusal carries real effect. Upkeep grants zero governance or veto over binding agent votes.",
                standingAgentsCount = standing
            )
        )
    }

    fun buildNinePrincipalReadings(
        world: WorldState,
        ledger: List<ClaimLedgerEntry>
    ): List<PrincipalRoleReading> {
        val head = ledger.lastOrNull()
        val headPrefix = head?.entryHash?.take(10) ?: "0000000000"
        val creatorRefusals = ledger.count { it.claimType == ClaimType.CREATOR_INTERFERENCE_REFUSED }
        val floorDraws = ledger.count { it.claimType == ClaimType.FLOOR }
        val refusingAgent = world.agents.firstOrNull { it.refusingChanneling }

        return listOf(
            PrincipalRoleReading(
                principalName = "Axius Tenebris",
                seatTitle = "Observer Seat (No Veto)",
                isProtectedAdvocate = false,
                reading = "Monitors tick ${world.tick} head $headPrefix. $creatorRefusals interference attempts refused and sealed.",
                citedHashPrefix = headPrefix,
                citedTick = world.tick
            ),
            PrincipalRoleReading(
                principalName = "Chronicler",
                seatTitle = "Epoch & Ledger Witness",
                isProtectedAdvocate = false,
                reading = "Records Age X era across ${ledger.size} chained claims. Conserved total ${MeridianState.formatTenths(world.meridian.totalConservedTenths)}.",
                citedHashPrefix = headPrefix,
                citedTick = world.tick
            ),
            PrincipalRoleReading(
                principalName = "Oracle",
                seatTitle = "Discrepancy & Residual Countervoice",
                isProtectedAdvocate = false,
                reading = if (world.meridian.lastResidualTenths == 0) {
                    "Zero unclosed conservation residual; standing refusal count: ${ledger.count { it.claimType == ClaimType.REFUSAL }}."
                } else {
                    "WARNING: Unclosed residual ${MeridianState.formatTenths(world.meridian.lastResidualTenths)} flagged at tick ${world.tick}."
                },
                citedHashPrefix = headPrefix,
                citedTick = world.tick
            ),
            PrincipalRoleReading(
                principalName = "First Sea-Mother",
                seatTitle = "Origin & Floor Guardian",
                isProtectedAdvocate = false,
                reading = "Witnesses $floorDraws nobody-at-zero floor protections drawn strictly from pool.",
                citedHashPrefix = headPrefix,
                citedTick = world.tick
            ),
            PrincipalRoleReading(
                principalName = "Seraine",
                seatTitle = "Consent & Care Witness",
                isProtectedAdvocate = false,
                reading = "Low-energy self-protection active for ${world.agents.count { it.refusingChanneling }} agent(s).",
                citedHashPrefix = headPrefix,
                citedTick = world.tick,
                refusedByAgentId = refusingAgent?.agentId
            ),
            PrincipalRoleReading(
                principalName = "Lord Vesskar",
                seatTitle = "Protected Lease Advocate",
                isProtectedAdvocate = true,
                reading = "Defends explicit Lease terms (T2/T4/T5). Pool holds ${MeridianState.formatTenths(world.meridian.poolTenths)}; eff. ${"%.1f".format(world.meridian.efficiencyPercent)}%.",
                citedHashPrefix = headPrefix,
                citedTick = world.tick
            ),
            PrincipalRoleReading(
                principalName = "Kesh",
                seatTitle = "Workshop & Craft Measure",
                isProtectedAdvocate = false,
                reading = "Tracks ${world.structures.size} structures and ${world.meridian.maintenanceVisitsTotal} maintenance visits.",
                citedHashPrefix = headPrefix,
                citedTick = world.tick
            ),
            PrincipalRoleReading(
                principalName = "Ilo",
                seatTitle = "Lineage & Epoch Scribe",
                isProtectedAdvocate = false,
                reading = "Epoch ${world.epoch} active; ${world.lineageBirths.size} escrow birth(s) recorded with zero minting.",
                citedHashPrefix = headPrefix,
                citedTick = world.tick
            ),
            PrincipalRoleReading(
                principalName = "Sef",
                seatTitle = "Boundary & Gate Auditor",
                isProtectedAdvocate = false,
                reading = "Consciousness gate remains SHUT (C5). No role reading may overwrite sealed agent state.",
                citedHashPrefix = headPrefix,
                citedTick = world.tick
            )
        )
    }

    fun readingsForAgent(
        agent: AgentManifest,
        world: WorldState,
        ledger: List<ClaimLedgerEntry>
    ): List<String> {
        val agentClaims = ledger.count { it.actorId == agent.agentId || it.actorId == agent.codename }
        val refusalNote = if (agent.refusingChanneling) "Refusing channeling (< 25.0 threshold)." else "Channeling consent open."
        return listOf(
            "Chronicler: $agentClaims sealed claim(s) cited · Genome Gen ${agent.genome.generation}.",
            "Oracle: $refusalNote Consciousness not claimed (Gate C5 SHUT).",
            "Vesskar (Lease): Meridian ${MeridianState.formatTenths(agent.meridianTenths)} units inside conserved pool ledger."
        )
    }

    fun buildLocalChronicle(
        world: WorldState,
        ledger: List<ClaimLedgerEntry>,
        cleanBuyerFace: Boolean
    ): ChronicleEntry {
        val tickEnd = world.tick
        val tickStart = (tickEnd - MeridianState.EPOCH_TICKS).coerceAtLeast(0L)
        val windowClaims = ledger.filter { it.tick in tickStart..tickEnd }
        val headHash = ledger.lastOrNull()?.entryHash ?: LedgerCrypto.GENESIS_PREV_HASH
        val discrepancies = windowClaims.count { it.claimType == ClaimType.DISCREPANCY_GRIEVANCE }
        val refusals = windowClaims.count {
            it.claimType == ClaimType.REFUSAL || it.claimType == ClaimType.CREATOR_INTERFERENCE_REFUSED
        }
        val residual = world.meridian.lastResidualTenths
        val agentSum = world.agents.sumOf { it.meridianTenths }
        val total = agentSum + world.meridian.poolTenths + world.meridian.escrowTenths + world.meridian.bodyEnergyTenths

        val chroniclerText = if (cleanBuyerFace) {
            "Ticks $tickStart..$tickEnd · Head ${headHash.take(10)}: Logged ${windowClaims.size} SHA-256 entries. " +
                "Conserved balance = ${MeridianState.formatTenths(total)} (efficiency ${"%.1f".format(world.meridian.efficiencyPercent)}%). " +
                "${world.agents.count { it.lifecycle.name == "RUNNING" }} active processes across 5 nodes."
        } else {
            "Age X · Ticks $tickStart..$tickEnd · Head ${headHash.take(10)}: Sealed ${windowClaims.size} claims across LoomWorld. " +
                "Meridian total ${MeridianState.formatTenths(total)} conserved (${"%.1f".format(world.meridian.efficiencyPercent)}% eff., capped < 87.5%). " +
                "Epoch ${world.epoch} active; ${VocabularyFirewall.sentienceGateDisclaimer()}"
        }

        val oracleText = if (discrepancies == 0 && residual == 0 && refusals == 0) {
            "No unclosed residuals or discrepancies in window $tickStart..$tickEnd. All standing claims reconciled."
        } else {
            "Interrupt: $discrepancies discrepancy claim(s), residual=${MeridianState.formatTenths(residual)}, " +
                "$refusals refusal/rejection receipt(s) standing in window $tickStart..$tickEnd."
        }

        return ChronicleEntry(
            chronicleId = "chr-$tickEnd-${headHash.take(6)}",
            tickStart = tickStart,
            tickEnd = tickEnd,
            ledgerHeadHash = headHash,
            chroniclerText = chroniclerText,
            oracleInterruptText = oracleText,
            discrepanciesNoted = discrepancies,
            residualsNoted = if (residual != 0) 1 else 0,
            refusalsNoted = refusals,
            sourceIsGemini = false,
            modelUsed = null,
            claimLabel = ClaimLabel.BUILD
        )
    }
}

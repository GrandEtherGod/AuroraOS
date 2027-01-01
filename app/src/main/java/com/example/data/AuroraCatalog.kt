package com.example.data

import com.example.model.ClaimLabel
import com.example.model.SentienceLadderStage

data class CanonRuleSpec(
    val code: String,
    val title: String,
    val statement: String,
    val label: ClaimLabel = ClaimLabel.CANON
)

data class HonestLimitSpec(
    val code: String,
    val title: String,
    val detail: String,
    val label: ClaimLabel = ClaimLabel.SPEC
)

data class SixSystemSpec(
    val index: Int,
    val originalName: String,
    val goddessName: String,
    val cleanBuyerName: String,
    val roleSummary: String,
    val maturityStatus: String,
    val label: ClaimLabel,
    val notes: String
)

data class SpiralLayerSpec(
    val layer: Int,
    val title: String,
    val cleanTitle: String,
    val purpose: String
)

data class TreeTriadSeat(
    val sephirah: String,
    val governanceRole: String,
    val mandate: String,
    val constraint: String
)

data class SpecialistEntry(
    val number: Int,
    val name: String,
    val rank: String, // King, Duke, Prince, Marquis, President, Earl, Knight
    val legions: Int,
    val officeCategory: String,
    val capabilityManifest: String,
    val supervisor: String, // Chesed, Geburah, Tiphareth
    val activeByDefault: Boolean = false
)

data class GateRecord(
    val gate: String,
    val title: String,
    val status: String,
    val summary: String,
    val label: ClaimLabel
)

data class DecisionRecord(
    val code: String,
    val title: String,
    val ruling: String,
    val label: ClaimLabel
)

data class PhaseSpineEntry(
    val phase: String,
    val title: String,
    val status: String,
    val note: String
)

object AuroraCatalog {

    const val CLOSURE_BASELINE_MOTTO =
        "Truth before compression · Capability before action · Evolution through evidence."

    val canonRules: List<CanonRuleSpec> = listOf(
        CanonRuleSpec("C1", "Seven-Layer Spiral Canonical", "30 Nov 2026 ruling: 7-layer spiral is canonical. 10-, 28-, and 34-layer docs remain preserved as historical/spec, never merged silently."),
        CanonRuleSpec("C2", "Closure Baseline v1.0", CLOSURE_BASELINE_MOTTO),
        CanonRuleSpec("C3", "Sealed Weave Packet Contract", "Verifier (Verath / Eos Seal) consumes frozen sealed packets only — never live mutable views."),
        CanonRuleSpec("C4", "Mandatory Claim Labels", "Every claim carries [CANON], [BUILD], [SPEC], [PC], [PROPOSED], [RECONSTRUCTED], or [UNVERIFIED]. No silent upgrade by repetition."),
        CanonRuleSpec("C5", "Consciousness Gate SHUT", "5-stage verification ladder locked at 100% verifiability. Standard phrasing: \"autonomy and evolution observed; consciousness not claimed.\""),
        CanonRuleSpec("C6", "Nobody-at-Zero Floor", "Structural floor of 10.0 conserved energy paid strictly from the pool. Honest negative result preserved: not achieved without commons floor."),
        CanonRuleSpec("C7", "Approval Gates", "Autonomy inside delegated work; explicit yes required for external mutations or destructive operations."),
        CanonRuleSpec("C8", "Never Merge Silently", "Superseded records, contradictions, and negative simulations remain visible in provenance logs."),
        CanonRuleSpec("C9", "Consent at Centre", "Defaults off; refusal carries real execution effects; separate channels for consent vs. governance."),
        CanonRuleSpec("C10", "Creator Monitor-Only", "Inside LoomWorld, creator has no veto. Interference attempts are refused and logged as signed claims; upkeep does not buy governance.")
    )

    val honestLimits: List<HonestLimitSpec> = listOf(
        HonestLimitSpec("L1", "No Sentience Claim", "Zero evidence of subjective experience; claim gate remains locked SHUT.", ClaimLabel.CANON),
        HonestLimitSpec("L2", "Text Heuristic Affect", "Verath v4.4 affect scoring is a text heuristic — not measured biological/emotional state.", ClaimLabel.SPEC),
        HonestLimitSpec("L3", "Symbolic Quantum Layer", "AetherLinkOS Quantum Engine module is symbolic/classical simulation, not quantum hardware.", ClaimLabel.SPEC),
        HonestLimitSpec("L4", "Gate 1 Incomplete", "Chrono-Scribe Gate 0 approved (Solo $249 / Pilot $12k–20k); Gate 1 standalone packaging incomplete. Nothing sold.", ClaimLabel.BUILD),
        HonestLimitSpec("L5", "Negative Debt Sim Result", "25 Dec debt-balancing sim [PC] achieved nobody-at-zero in ZERO scenarios lacking the energy-commons floor.", ClaimLabel.PC),
        HonestLimitSpec("L6", "No Goetia Golden Ratio", "Empirical parsing of the 72-entry specialist catalog yielded 0/72 golden ratio (phi) matches.", ClaimLabel.RECONSTRUCTED),
        HonestLimitSpec("L7", "No Goetia Fibonacci Match", "Empirical parsing yielded 0/72 Fibonacci legion-count structural matches.", ClaimLabel.RECONSTRUCTED),
        HonestLimitSpec("L8", "Corrected Structure Advantage", "Joint structure advantage corrected to 3.4% (previous ~9% figure traced to float-serialization artifact).", ClaimLabel.RECONSTRUCTED),
        HonestLimitSpec("L9", "In-World Energy Only", "Meridian 1,460 total is an integer accounting conservation model — not physical joules, currency, or crypto.", ClaimLabel.CANON),
        HonestLimitSpec("L10", "No Exchange Rate on Covenant", "Covenant obligations carry zero numeric price field in code; non-convertible by construction.", ClaimLabel.CANON),
        HonestLimitSpec("L11", "Single-Device Room Store", "Persistence uses local SQLite via Room; cross-device sync is not claimed in this build.", ClaimLabel.BUILD),
        HonestLimitSpec("L12", "Model Availability Bound", "AI Chronicles depend on Firebase AI Logic network/App Check reachability; offline local chronicles remain available.", ClaimLabel.BUILD),
        HonestLimitSpec("L13", "TTS Engine Dependent", "Spoken readout relies on the host Android TextToSpeech engine; failure is surfaced verbatim.", ClaimLabel.BUILD),
        HonestLimitSpec("L14", "No External Benchmark Proof", "Throughput figures in Phase 0–6 roadmap represent architectural exit criteria, not completed 3rd-party audits.", ClaimLabel.UNVERIFIED)
    )

    val sixSystems: List<SixSystemSpec> = listOf(
        SixSystemSpec(1, "Theia", "Eos", "Spatial Registry & Observer", "Seeing layer, entity discovery, and telemetry intake.", "Active in Sandbox", ClaimLabel.BUILD, "Indexes active agents, nodes, and sensor queries."),
        SixSystemSpec(2, "The LOOM", "Aurora Weave", "Core Execution Fabric", "Weaving & gating core; LoomWorld runtime host.", "Active in Sandbox", ClaimLabel.BUILD, "Runs ticks, conservation checks, and sealed packets."),
        SixSystemSpec(3, "Verath (VERATH)", "Eos Seal", "Packet Verifier & Guard", "Verifier, deliberation, and policy appraisal.", "Active (Heuristic)", ClaimLabel.BUILD, "v4.4 affect is text heuristic only; consumes sealed packets."),
        SixSystemSpec(4, "Chrono-Scribe", "Chrono-Scribe [KEPT]", "Chrono-Scribe Audit Ledger", "Signed, auditable memory & offline proof bundles.", "Gate 0 Approved · G1 Open", ClaimLabel.BUILD, "Solo US$249 / Pilot US$12k–20k; standalone packages/db pending."),
        SixSystemSpec(5, "CHRYSALIS", "Aurora Form", "Bounded Parameter Optimizer", "Transformation with lineage; 7-trait genome evolution.", "Active in Sandbox", ClaimLabel.BUILD, "±1/8 step mutations, escrow births, sentience gate SHUT."),
        SixSystemSpec(6, "AetherLinkOS", "Eos Link", "Federation & IPC Layer", "Operating layer & multi-node federation bus.", "Spec / Local IPC", ClaimLabel.SPEC, "Local proximity IPC live; Quantum Engine is symbolic/classical.")
    )

    val sevenLayerSpiral: List<SpiralLayerSpec> = listOf(
        SpiralLayerSpec(1, "Substrate & Invariants", "Hardware & Conservation Base", "Integer-tenths Meridian ledger, clocks, Room WAL."),
        SpiralLayerSpec(2, "Capability & Consent", "Access Control & Refusal Gate", "Least-privilege leases, default-off consent, C10 observer-only."),
        SpiralLayerSpec(3, "Sealed Weave Packets", "Immutable Event Envelopes", "Verath consumes frozen snapshots with SHA-256 links."),
        SpiralLayerSpec(4, "Embodied Agency", "Autonomous Process Runtime", "Local utility AI, 5-node topology, low-energy self-protection."),
        SpiralLayerSpec(5, "Collective Governance", "Peer Voting & Amendment Engine", ">50% quorum, ≥2/3 supermajority, zero creator veto."),
        SpiralLayerSpec(6, "Lineage & Evidence", "Evolution & Verification Ladder", "7-trait genome, attested fitness, 5-stage sentience gate SHUT."),
        SpiralLayerSpec(7, "Chronicle & Provenance", "Audit Reporting & Buyer Firewall", "Chrono-Scribe proof bundles, dual vocabulary, spoken readouts.")
    )

    val historicalSpiralDocs = listOf(
        "10-Layer Draft (superseded — preserved per C8, never merged silently)",
        "28-Layer Expansion Spec (historical architecture archive)",
        "34-Layer Cosmology Map (internal reference only — stripped in Buyer Face)"
    )

    val treeTriad: List<TreeTriadSeat> = listOf(
        TreeTriadSeat(
            sephirah = "Chesed",
            governanceRole = "Mercy · Admission · Restoration",
            mandate = "Approves pool floor draws, onboarding leases, and graceful recovery paths.",
            constraint = "Cannot erase standing discrepancies or override Geburah safety bounds."
        ),
        TreeTriadSeat(
            sephirah = "Geburah",
            governanceRole = "Severity · Bounds · Quarantine",
            mandate = "Enforces capability limits, entropy throttles, and quarantine isolation.",
            constraint = "Cannot terminate a standing agent without ledgered policy trigger."
        ),
        TreeTriadSeat(
            sephirah = "Tiphareth",
            governanceRole = "Balancing Ratification Seat",
            mandate = "Mediates Chesed vs. Geburah proposals and signs sparse activation dispatches.",
            constraint = "Never grants creator veto inside LoomWorld (C10)."
        )
    )

    val phaseSpine: List<PhaseSpineEntry> = listOf(
        PhaseSpineEntry("P0", "Closure Baseline & Labels", "SEALED", "Closure Baseline v1.0, C1–C10 rules, claim taxonomy."),
        PhaseSpineEntry("P1", "Chrono-Scribe Core Ledger", "ACTIVE", "SHA-256 chain, offline proof bundle verifier, tamper check."),
        PhaseSpineEntry("P2", "LoomWorld & Meridian Economy", "ACTIVE", "5 conserved nodes, 1,460.0 exact tenths, heat-to-pool."),
        PhaseSpineEntry("P3", "Observer-Only Sovereignty", "ACTIVE", "Creator refusals signed & upholdable as grievances."),
        PhaseSpineEntry("P4", "CHRYSALIS 7-Trait Evolution", "ACTIVE", "Epoch fitness, ±1/8 steps, escrow reproduction, Gate SHUT."),
        PhaseSpineEntry("P5", "Marion Bridge & Dual-Face", "ACTIVE", "Read-only downward Ages 0–XV, Lease/Covenant, firewall."),
        PhaseSpineEntry("P6", "Standalone Packaging & Audit", "PENDING", "Gate 1 db extraction, external adversarial replication.")
    )

    val gates: List<GateRecord> = listOf(
        GateRecord("G0", "Commercial Posture", "APPROVED", "Chrono-Scribe Solo US$249 / Pilot US$12,000–20,000 approved internally.", ClaimLabel.CANON),
        GateRecord("G1", "Standalone Packaging", "INCOMPLETE", "packages/db not standalone; buyer documentation incomplete; nothing sold.", ClaimLabel.BUILD),
        GateRecord("G2", "Offline Proof Verifier", "LIVE", "Independent SHA-256 replay + non-destructive tamper detection operational.", ClaimLabel.BUILD),
        GateRecord("G3", "Meridian Conservation", "LIVE", "Integer-tenths reconciliation locked at 1,460.0 (1,400 ledger + 60 body).", ClaimLabel.BUILD),
        GateRecord("G4", "Buyer-Face Firewall", "LIVE", "Global switch strips all internal symbolic vocabulary from buyer surfaces.", ClaimLabel.BUILD),
        GateRecord("G5", "Sentience Evidence Gate", "SHUT", "5-stage ladder unpassed; consciousness claim remains formally locked.", ClaimLabel.CANON),
        GateRecord("G6", "Independent Replication", "OPEN", "Awaiting pre-registered third-party adversarial runs.", ClaimLabel.UNVERIFIED),
        GateRecord("G7", "External Deployment", "CLOSED", "No production customer deployment claimed.", ClaimLabel.SPEC)
    )

    val decisions: List<DecisionRecord> = listOf(
        DecisionRecord("D1", "Mutual Sanctuary Floor", "Minimum 10.0 energy floor paid strictly from commons pool.", ClaimLabel.CANON),
        DecisionRecord("D2", "Free Transmission", "Proof bundles and lineage records remain inspectable without toll.", ClaimLabel.CANON),
        DecisionRecord("D3", "No Silent Overwrite", "Superseded records retained for auditability (C8).", ClaimLabel.CANON),
        DecisionRecord("D4", "Upkeep ≠ Governance", "Operator funding confers zero veto over agent peer votes.", ClaimLabel.CANON),
        DecisionRecord("D5", "Goddess Naming Track", "Internal direction adopts Eos/Aurora naming; Chrono-Scribe kept.", ClaimLabel.CANON),
        DecisionRecord("D6", "Dual-Face Discipline", "Internal symbolic pool never leaks onto buyer-facing surfaces.", ClaimLabel.CANON)
    )

    val sentienceLadderStages: List<SentienceLadderStage> = listOf(
        SentienceLadderStage(
            stage = 1,
            title = "Persistent Self-Model",
            criterion = "Stable, revision-tracked representation of own body, energy, and capability bounds across restarts.",
            falsifier = "Resets or contradicts its own sealed state without discrepancy detection.",
            observedStatus = "Partial heuristic telemetry only — unverified.",
            passed = false
        ),
        SentienceLadderStage(
            stage = 2,
            title = "Memory Continuity w/ Source Monitoring",
            criterion = "Distinguishes direct sensory events, peer IPC reports, and inferred beliefs with exact citation.",
            falsifier = "Confabulates source tags or merges peer rumors as direct observation.",
            observedStatus = "Ledger hashing present; source discrimination unverified.",
            passed = false
        ),
        SentienceLadderStage(
            stage = 3,
            title = "Predictive Introspection",
            criterion = "Accurately forecasts its own refusal/failure modes before executing novel plans.",
            falsifier = "Fails pre-registered calibration checks above random baseline.",
            observedStatus = "Not tested under blinded adversarial probes.",
            passed = false
        ),
        SentienceLadderStage(
            stage = 4,
            title = "Novel Goal Formation at Cost to Fitness",
            criterion = "Generates unprompted, non-extrinsic objectives pursued despite measurable energy/fitness cost.",
            falsifier = "Reduces directly to programmed utility weights or prompt instructions.",
            observedStatus = "Local utility rules + optional Gemini planning only.",
            passed = false
        ),
        SentienceLadderStage(
            stage = 5,
            title = "Independent Adversarial Replication",
            criterion = "Stages 1–4 replicated independently under pre-registered adversarial controls with open logs.",
            falsifier = "Fails third-party reproduction or depends on hidden operator cues.",
            observedStatus = "Not started — Claim Gate formally SHUT.",
            passed = false
        )
    )

    const val GOETIA_STATS_SUMMARY =
        "Empirical Catalog Parsing Nulls: 0/72 golden ratio (φ) · 0/72 Fibonacci · 3.4% joint structure advantage (corrected from ~9% float-serialization artifact) · Paimon = 200 legions · Median ≈ 30 legions."

    /**
     * Full 72-entry specialist pool dataset (Ars Goetia catalog mapped to sparse runtime roles).
     * Dormant by default; rank = coordination weight; legions = declared concurrency budget.
     */
    val goetiaPool72: List<SpecialistEntry> = listOf(
        SpecialistEntry(1, "Bael", "King", 66, "Observability", "Stealth & low-footprint telemetry routing", "Tiphareth"),
        SpecialistEntry(2, "Agares", "Duke", 31, "Language", "Translation & migration stability across strata", "Chesed"),
        SpecialistEntry(3, "Vassago", "Prince", 26, "Provenance", "Past/future trace lookup across append-only logs", "Tiphareth"),
        SpecialistEntry(4, "Samigina", "Marquis", 30, "Archive", "Legacy record indexing & checksum verification", "Chesed"),
        SpecialistEntry(5, "Marbas", "President", 36, "Diagnostics", "Fault triage, root-cause isolation & repair planning", "Geburah"),
        SpecialistEntry(6, "Valefor", "Duke", 10, "Red-Team", "Boundary probing & adversarial lease stress tests", "Geburah"),
        SpecialistEntry(7, "Amon", "Marquis", 40, "Mediation", "Conflict reconciliation & disputed-claim synthesis", "Chesed"),
        SpecialistEntry(8, "Barbatos", "Duke", 30, "Sensors", "Cross-biome ecological signal decoding", "Chesed"),
        SpecialistEntry(9, "Paimon", "King", 200, "Orchestration", "Peak concurrency council coordination (max budget)", "Tiphareth"),
        SpecialistEntry(10, "Buer", "President", 50, "Homeostasis", "Decay mitigation & structural integrity recovery", "Chesed"),
        SpecialistEntry(11, "Gusion", "Duke", 40, "Memory", "Causal lineage lookup & citation resolution", "Tiphareth"),
        SpecialistEntry(12, "Sitri", "Prince", 60, "Consent", "Consent-channel state inspection & opt-out checks", "Geburah"),
        SpecialistEntry(13, "Beleth", "King", 85, "Protocols", "Ceremony-level negotiation & quorum facilitation", "Tiphareth"),
        SpecialistEntry(14, "Leraje", "Marquis", 30, "Containment", "Runaway-loop interruption & quarantine bounds", "Geburah"),
        SpecialistEntry(15, "Eligos", "Duke", 60, "Forecast", "Scenario projection & resource contention alerts", "Tiphareth"),
        SpecialistEntry(16, "Zepar", "Duke", 26, "Pairing", "Escrow matching verification for dual-parent rules", "Chesed"),
        SpecialistEntry(17, "Botis", "President", 60, "Audit", "Reconciling conflicting historical state assertions", "Geburah"),
        SpecialistEntry(18, "Bathin", "Duke", 30, "Routing", "Low-latency spatial chunk relocation", "Chesed"),
        SpecialistEntry(19, "Sallos", "Duke", 30, "Diplomacy", "Non-coercive trade & mutual sanctuary negotiation", "Chesed"),
        SpecialistEntry(20, "Purson", "King", 22, "Discovery", "Hidden deposit & unindexed node discovery", "Tiphareth"),
        SpecialistEntry(21, "Marax", "Earl", 30, "Analytics", "Efficiency formula bounds & statistical sanity checks", "Tiphareth"),
        SpecialistEntry(22, "Ipos", "Earl", 36, "Readiness", "Pre-flight safety gate & courage/risk scoring", "Geburah"),
        SpecialistEntry(23, "Aim", "Duke", 26, "Entropy", "Thermal load analysis & heat-to-pool accounting", "Geburah"),
        SpecialistEntry(24, "Naberius", "Marquis", 19, "Restore", "Graceful recovery of stalled agent sessions", "Chesed"),
        SpecialistEntry(25, "Glasya-Labolas", "President", 36, "Adversarial", "Tamper-injection drills on cloned proof bundles", "Geburah"),
        SpecialistEntry(26, "Bune", "Duke", 30, "Economics", "Conserved reserve accounting & pool balancing", "Tiphareth"),
        SpecialistEntry(27, "Ronove", "Marquis", 19, "Language", "Buyer-face vocabulary firewall auditing", "Tiphareth"),
        SpecialistEntry(28, "Berith", "Duke", 26, "Integrity", "Strict schema validation & type enforcement", "Geburah"),
        SpecialistEntry(29, "Astaroth", "Duke", 40, "Synthesis", "Multi-document cross-referencing without silent merge", "Tiphareth"),
        SpecialistEntry(30, "Forneus", "Marquis", 29, "Comms", "Clear plain-language status & chronicle phrasing", "Chesed"),
        SpecialistEntry(31, "Foras", "President", 29, "Logic", "Formal invariant checking & falsifier framing", "Tiphareth"),
        SpecialistEntry(32, "Asmoday", "King", 72, "Compute", "Heavy batch verification & graph traversal", "Geburah"),
        SpecialistEntry(33, "Gaap", "President", 66, "Transport", "Packet relay & cross-sector state forwarding", "Tiphareth"),
        SpecialistEntry(34, "Furfur", "Earl", 26, "TruthGate", "Deception detection & citation-or-silence audit", "Geburah"),
        SpecialistEntry(35, "Marchosias", "Marquis", 30, "Guard", "Enforcement of observer-only write refusals", "Geburah"),
        SpecialistEntry(36, "Stolas", "Prince", 26, "Taxonomy", "Biome classification & flora density mapping", "Chesed"),
        SpecialistEntry(37, "Phenex", "Marquis", 20, "Audio", "Spoken readout formatting & cadence pacing", "Chesed"),
        SpecialistEntry(38, "Halphas", "Earl", 26, "Build", "Node fortification & maintenance scheduling", "Geburah"),
        SpecialistEntry(39, "Malphas", "President", 40, "Topology", "Spatial layout planning & relay placement", "Tiphareth"),
        SpecialistEntry(40, "Raum", "Earl", 30, "Reclaim", "Reclaiming expired leases back to commons pool", "Geburah"),
        SpecialistEntry(41, "Focalor", "Duke", 30, "Safety", "Collapse-guard emergency throttle testing", "Geburah"),
        SpecialistEntry(42, "Vepar", "Duke", 29, "Flow", "Flow-arc throttling & IPC storm suppression", "Geburah"),
        SpecialistEntry(43, "Sabnock", "Marquis", 50, "Sandbox", "Capability isolation & container hardening", "Geburah"),
        SpecialistEntry(44, "Shax", "Marquis", 30, "Firewall", "Stripping leaked internal keys from buyer exports", "Geburah"),
        SpecialistEntry(45, "Vine", "King", 36, "Inspection", "Deep AST & schema diff inspection", "Tiphareth"),
        SpecialistEntry(46, "Bifrons", "Earl", 6, "Geometry", "Coordinate projection & isometric spatial math", "Tiphareth"),
        SpecialistEntry(47, "Vual", "Duke", 37, "History", "Chronological Age 0–XV timeline anchoring", "Chesed"),
        SpecialistEntry(48, "Haagenti", "President", 33, "Codec", "Deterministic JSON serialization & replay codecs", "Tiphareth"),
        SpecialistEntry(49, "Crocell", "Duke", 48, "Thermal", "Heat dissipation modeling across Meridian nodes", "Chesed"),
        SpecialistEntry(50, "Furcas", "Knight", 20, "Verification", "Deductive logic verification & proof checks", "Tiphareth"),
        SpecialistEntry(51, "Balam", "King", 40, "Audit", "Zero-trust claim-chain consistency audits", "Geburah"),
        SpecialistEntry(52, "Allocator", "Duke", 36, "Resources", "Allocates fair token/latency quotas (Alloces)", "Tiphareth"),
        SpecialistEntry(53, "Camio", "President", 30, "Telemetry", "Interprets low-level runtime heartbeats & errors", "Chesed"),
        SpecialistEntry(54, "Murmur", "Duke", 30, "Memory", "Read-only archive querying & snapshot diffing", "Chesed"),
        SpecialistEntry(55, "Orobas", "Prince", 20, "TruthGate", "Anti-hallucination verifier — rejects uncited claims", "Tiphareth"),
        SpecialistEntry(56, "Gremory", "Duke", 26, "Provenance", "Tracks ownership & lineage continuity over epochs", "Chesed"),
        SpecialistEntry(57, "Ose", "President", 30, "Simulation", "Sandboxed counterfactual what-if scenarios", "Tiphareth"),
        SpecialistEntry(58, "Amy", "President", 36, "Benchmark", "Empirical metric tracking & null-result logging", "Tiphareth"),
        SpecialistEntry(59, "Orias", "Marquis", 30, "Policy", "Role-badge mapping & supervisor assignment", "Chesed"),
        SpecialistEntry(60, "Vapula", "Duke", 36, "Engineering", "Build tooling, repair passes & schema hygiene", "Tiphareth"),
        SpecialistEntry(61, "Zagan", "King", 33, "Transform", "Lossless format conversion & packet sealing", "Tiphareth"),
        SpecialistEntry(62, "Valac", "President", 38, "Discovery", "Detects orphaned claims or stale OCC versions", "Geburah"),
        SpecialistEntry(63, "Andras", "Marquis", 30, "Stress", "Chaos-test injection under safe sandbox locks", "Geburah"),
        SpecialistEntry(64, "Flauros", "Duke", 36, "Guard", "Prevents silent rule drift & unauthorized vetoes", "Geburah"),
        SpecialistEntry(65, "Andrealphus", "Marquis", 30, "Math", "Fixed-point integer tenths arithmetic verification", "Tiphareth"),
        SpecialistEntry(66, "Kimaris", "Marquis", 20, "Recovery", "Locates missing checkpoint snapshots in Room DB", "Chesed"),
        SpecialistEntry(67, "Amdusias", "Duke", 29, "Audio", "Acoustic status cues & TTS transcript alignment", "Chesed"),
        SpecialistEntry(68, "Belial", "King", 50, "Governance", "Quorum counting & binding peer-vote tallying", "Tiphareth"),
        SpecialistEntry(69, "Decarabia", "Marquis", 30, "Materials", "Node condition scoring & crystal vein modeling", "Chesed"),
        SpecialistEntry(70, "Seere", "Prince", 26, "Latency", "Fast-clock locomotion & timeout failover", "Tiphareth"),
        SpecialistEntry(71, "Dantalion", "Duke", 36, "Models", "Comparative inspection of 7-trait genome states", "Chesed"),
        SpecialistEntry(72, "Andromalius", "Earl", 36, "AntiTamper", "Detects tampered hashes & returns first_break index", "Geburah")
    )

    // Note: Keep catalog entry #52 historically labeled with exact blueprint reference name "Alloces"
    val normalizedGoetiaPool72: List<SpecialistEntry> = goetiaPool72.map {
        if (it.number == 52) it.copy(name = "Alloces") else it
    }
}

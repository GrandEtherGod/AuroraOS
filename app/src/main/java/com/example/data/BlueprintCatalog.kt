package com.example.data

data class ArchitectureLayerSpec(
    val id: String,
    val number: String,
    val title: String,
    val subtitle: String,
    val responsibilities: List<String>,
    val keyInterfaces: List<String>,
    val linkedTabLabel: String
)

data class SchemaSpec(
    val id: String,
    val name: String,
    val language: String,
    val purpose: String,
    val canonicalDefinition: String
)

data class TechStackChoice(
    val layer: String,
    val primaryChoice: String,
    val alternatives: String,
    val rationale: String
)

data class RoadmapPhase(
    val phase: String,
    val title: String,
    val duration: String,
    val focus: String,
    val deliverables: List<String>,
    val exitCriteria: String,
    val implementedInSandbox: Boolean
)

data class BottleneckSpec(
    val title: String,
    val severity: String,
    val challenge: String,
    val architecturalSolution: String,
    val tradeoff: String
)

object BlueprintCatalog {

    val systemAsciiDiagram: String = """
┌──────────────────────────────────────────────────────────┐
│  L5 · OBSERVABILITY, HUMAN INTERFACE & SAFETY            │
│  3D Spectator · Thought Inspector · Replay · Kill-Switch │
└────────────────────────────▲─────────────────────────────┘
                             │ Read Stream / Control RPC
┌────────────────────────────▼─────────────────────────────┐
│  L4 · LIVING, EVOLVING ECOSYSTEM ENGINE (2–5 Hz)         │
│  Solar Flux · Biomass · Climate · Decay · Feedback Loops │
└────────────────────────────▲─────────────────────────────┘
                             │ Mutation Delta / Env Sensors
┌────────────────────────────▼─────────────────────────────┐
│  L3 · 3D SPATIAL ENGINE & EMBODIED AVATARS (20–60 Hz)    │
│  Scene Graph · BVH/Grid · Physics · Raycast · glTF/USD   │
└──────────────▲───────────────────────────▲───────────────┘
               │ Embodied API              │ Spatial Pub/Sub
┌──────────────▼───────────┐  ┌────────────▼───────────────┐
│  L1 · AGENT OS KERNEL    │  │  L2 · IPC & COLLABORATION  │
│  Scheduler · Memory Tier │◄─┤  Event Bus · Proximity Ch. │
│  Capability Sandbox      │  │  Locks · Consensus · CRDT  │
└──────────────▲───────────┘  └────────────────────────────┘
               │ Async Structured Intents (0.1–1 Hz)
┌──────────────▼───────────────────────────────────────────┐
│  LLM COGNITION PLANE (Gemini Hydrogen / Flash-Lite)      │
│  Schema-Enforced Planning · Split-Timeout Failover       │
└──────────────────────────────────────────────────────────┘
    """.trimIndent()

    val architectureLayers = listOf(
        ArchitectureLayerSpec(
            id = "l1",
            number = "L1",
            title = "Agentic OS Kernel & Runtime",
            subtitle = "Process lifecycle, memory hierarchy & capability sandboxing",
            responsibilities = listOf(
                "Preemptive lifecycle scheduler: Spawn, Running, Hibernating, Quarantined, Terminated.",
                "Per-agent compute, token, and latency budgets with leaky-bucket throttling.",
                "3-tier memory: ephemeral working context, episodic/semantic vector store, shared world state.",
                "Capability-based access control (CBAC) with short-lived leases & WASM/microVM sandboxing."
            ),
            keyInterfaces = listOf("ProcessScheduler.dispatch()", "CapabilityGuard.verify(scope)", "MemoryRouter.recall()"),
            linkedTabLabel = "Kernel"
        ),
        ArchitectureLayerSpec(
            id = "l2",
            number = "L2",
            title = "Inter-Agent IPC & Collaboration",
            subtitle = "Low-latency event bus, proximity channels & edit consensus",
            responsibilities = listOf(
                "Typed pub/sub bus with spatial octree/grid proximity filtering (O(log N) fan-out).",
                "Dynamic capability registry for discovering peers by skill, load, and location.",
                "Optimistic Concurrency Control (OCC) with expected tile/asset versions to resolve conflicting 3D edits.",
                "Contract-Net negotiation protocol for task delegation and shared structure ownership."
            ),
            keyInterfaces = listOf("IpcBus.publish(SpatialMessage)", "Registry.discover(role, radius)", "LockManager.propose(OCC)"),
            linkedTabLabel = "Kernel"
        ),
        ArchitectureLayerSpec(
            id = "l3",
            number = "L3",
            title = "3D Spatial Engine & Embodied Avatars",
            subtitle = "Real-time scene graph, physics & sensory-motor embodiment",
            responsibilities = listOf(
                "Partitioned spatial chunk graph (e.g., 64m sectors) supporting OpenUSD / glTF / voxel hybrids.",
                "Deterministic fixed-timestep physics and collision bounds independent of LLM latency.",
                "Standardized avatar API: raycast vision cones, radial resource probes, locomotion & manipulation.",
                "Procedural LOD & versioned asset DAG allowing safe live hot-swaps."
            ),
            keyInterfaces = listOf("SpatialScene.raycast()", "AvatarApi.moveTo(Vec3)", "AssetPipeline.commitMesh()"),
            linkedTabLabel = "World"
        ),
        ArchitectureLayerSpec(
            id = "l4",
            number = "L4",
            title = "Living, Evolving Ecosystem Engine",
            subtitle = "Continuous ecology & co-evolutionary feedback loops",
            responsibilities = listOf(
                "Runs deterministic differential rules for solar energy, biomass, hydration, climate, and decay.",
                "Every agent-built structure injects real spatial modifiers (heat, power yield, habitat shelter).",
                "Stabilizing negative feedback loops prevent runaway collapse; amplifying loops drive emergence.",
                "Tracks system entropy and resource scarcity that motivate agent cooperation or migration."
            ),
            keyInterfaces = listOf("EcoEngine.step(dt)", "RuleEvaluator.apply()", "BiomeField.sample(gx, gz)"),
            linkedTabLabel = "Replay"
        ),
        ArchitectureLayerSpec(
            id = "l5",
            number = "L5",
            title = "Observability, Human Interface & Safety",
            subtitle = "Spectator deck, time-travel replay & hard alignment guardrails",
            responsibilities = listOf(
                "Real-time 3D spectator view with camera orbit/pick and live thought/IPC trace inspection.",
                "Event-sourced checkpoints + deterministic command log enabling tick-accurate time-travel replay.",
                "Hardware-style emergency kill-switch cancelling active inference jobs and freezing world mutations.",
                "Invariant monitors auto-quarantine agents exhibiting token spikes or policy violations."
            ),
            keyInterfaces = listOf("SnapshotStore.capture()", "ReplayCursor.seek(tick)", "SafetyGate.tripKillSwitch()"),
            linkedTabLabel = "Replay"
        )
    )

    val schemaSpecs = listOf(
        SchemaSpec(
            id = "agent_manifest",
            name = "AgentManifest",
            language = "TypeScript / Protobuf",
            purpose = "Declares an autonomous agent process, resource quotas, capability scopes, memory pointer, and spatial embodiment state.",
            canonicalDefinition = """
interface AgentManifest {
  agentId: string;                 // UUIDv7 sortable ID
  codename: string;                // e.g. "HELIOS-01"
  role: "ARCHITECT" | "ECOLOGIST" | "BROKER" | "SENTINEL";
  lifecycle: "RUNNING" | "HIBERNATING" | "QUARANTINED" | "TERMINATED";
  position: { x: number; y: number; z: number };
  facingDeg: number;
  budgets: {
    tokenBudget: number;
    tokensUsed: number;
    latencyBudgetMs: number;
    energyLevel: number;           // 0.0..100.0
  };
  capabilities: Array<
    "world.build" | "ipc.broadcast" |
    "eco.harvest" | "code.sandbox" | "policy.audit"
  >;
  workingMemory: string;           // Compact active belief summary
  currentTask: string;
  version: number;                 // Monotonic state revision
}
            """.trimIndent()
        ),
        SchemaSpec(
            id = "spatial_message",
            name = "SpatialMessage",
            language = "TypeScript / Protobuf",
            purpose = "Envelope for low-latency inter-agent IPC messages routed by channel, proximity radius, and intent semantics.",
            canonicalDefinition = """
interface SpatialMessage {
  messageId: string;               // ULID causal key
  tick: number;                    // Logical simulation clock
  senderId: string;
  recipientId: string | null;      // null for fan-out channels
  channel: "PROXIMITY" | "BROADCAST" | "COUNCIL" | "DIRECT";
  origin: { x: number; y: number; z: number };
  radius: number;                  // Spatial attenuation meters
  intent:
    | "PROPOSE_BUILD" | "NEGOTIATE"
    | "WARN_DECAY" | "HEARTBEAT"
    | "DELEGATE" | "GEMINI_PLAN";
  payload: string;                 // Structured JSON or utterance
  ttlTicks: number;                // Prevents message storms
  sourceIsGemini: boolean;
}
            """.trimIndent()
        ),
        SchemaSpec(
            id = "world_mutation",
            name = "WorldMutationEvent",
            language = "TypeScript / Protobuf",
            purpose = "Immutable event-sourced command representing any proposed or committed change to the 3D world with OCC versioning.",
            canonicalDefinition = """
interface WorldMutationEvent {
  eventId: string;
  tick: number;
  actorAgentId: string;
  expectedVersion: number;         // OCC conflict check token
  mutationType:
    | "CONSTRUCT" | "UPGRADE" | "HARVEST"
    | "REPAIR" | "PLANT_FLORA" | "POLICY_BLOCK";
  targetCell: { gx: number; gz: number };
  structureType?: "SOLAR_SPIRE" | "BIO_DOME" | "RELAY_TOWER" | "STORAGE_VAULT";
  ecologicalDelta: string;         // e.g. "+6.5E / -0.4B"
  status: "COMMITTED" | "CONFLICT_RESOLVED" | "DENIED_POLICY";
  note: string;
}
            """.trimIndent()
        ),
        SchemaSpec(
            id = "ecosystem_rule",
            name = "EcosystemRule",
            language = "TypeScript / Protobuf",
            purpose = "Defines a continuous ecological feedback law coupling agent-built structures to climate, biomass, energy, and decay.",
            canonicalDefinition = """
interface EcosystemRule {
  ruleId: string;
  name: string;
  triggerMetric: "solarEnergy" | "biomass" | "entropy" | "climateStability";
  threshold: number;
  coefficient: number;             // Hot-tunable operator gain
  polarity: "STABILIZING" | "AMPLIFYING";
  enabled: boolean;
  formula: string;                 // Deterministic step expression
  lastEvaluatedOutput: number;
}
            """.trimIndent()
        )
    )

    val techStack = listOf(
        TechStackChoice(
            layer = "OS Kernel & Runtime",
            primaryChoice = "Rust + Tokio + Wasmtime (Sandboxed Cells)",
            alternatives = "Go / Erlang BEAM / Firecracker microVMs",
            rationale = "Deterministic memory control, zero GC stalls inside the 20Hz simulation loop, and sub-millisecond capability-restricted WASM isolates for untrusted agent-written scripts."
        ),
        TechStackChoice(
            layer = "Networking & IPC Bus",
            primaryChoice = "NATS JetStream + gRPC/Protobuf + WebRTC DataChannels",
            alternatives = "Kafka / Redis Streams / Raw UDP",
            rationale = "Ultra-low latency subject-based routing maps naturally onto spatial chunk topics (world.sector.{x}.{z}.ipc), while WebRTC streams delta frames to browser/mobile spectators."
        ),
        TechStackChoice(
            layer = "3D Engine & Physics",
            primaryChoice = "Bevy ECS or Unreal 5 (Headless Server) + OpenUSD / glTF 2.0",
            alternatives = "Unity DOTS / Godot 4 / Custom Compose Canvas (mobile sandbox)",
            rationale = "Entity-Component-System layout keeps spatial transforms cache-coherent for 100+ embodied avatars; deterministic Rapier physics decouples collisions from LLM inference cadence."
        ),
        TechStackChoice(
            layer = "Memory, Graph & State",
            primaryChoice = "PostgreSQL + pgvector + Neo4j + Event Log (Room on-device)",
            alternatives = "Qdrant + ClickHouse / FoundationDB",
            rationale = "Event-sourced WAL captures every WorldMutationEvent for instant time-travel replay; vector indexes store episodic memories; property graphs encode social trust & structure lineage."
        ),
        TechStackChoice(
            layer = "LLM & Model Orchestration",
            primaryChoice = "Firebase AI Logic: gemini-4-hydrogen (LOW) → gemini-3.5-flash-lite failover",
            alternatives = "Self-hosted vLLM / Multi-provider router",
            rationale = "Schema-constrained structured JSON outputs prevent malformed mutations; split-timeout failover maintains responsiveness under bursty multi-agent council turns without client API keys."
        )
    )

    val roadmapPhases = listOf(
        RoadmapPhase(
            phase = "PHASE 1",
            title = "Core AgentOS Kernel & Messaging",
            duration = "Weeks 1–4",
            focus = "Process scheduler, capability tokens, typed IPC bus, and deterministic event log.",
            deliverables = listOf(
                "Process lifecycle state machine (Spawn, Hibernate, Quarantine, Terminate).",
                "Token & latency budget ledger with policy denial audit stream.",
                "Spatial pub/sub bus with proximity radius & TTL storm protection."
            ),
            exitCriteria = "50 headless agents exchange 1,000+ IPC messages/sec with zero policy escapes.",
            implementedInSandbox = true
        ),
        RoadmapPhase(
            phase = "PHASE 2",
            title = "3D Sandbox & Embodied Avatars",
            duration = "Weeks 5–8",
            focus = "Spatial partitioning, real-time scene rendering, avatar sensory APIs, and camera rig.",
            deliverables = listOf(
                "Partitioned 3D terrain grid with elevation, biomes, deposits, and flora.",
                "Interactive orbit/pan/zoom viewport with ray-picking & inspection reticle.",
                "Avatar vision cones, smooth locomotion interpolation, and IPC broadcast arcs."
            ),
            exitCriteria = "Smooth 60fps rendering with live avatar sensing & gesture-picked telemetry.",
            implementedInSandbox = true
        ),
        RoadmapPhase(
            phase = "PHASE 3",
            title = "Collaborative Building & Consensus",
            duration = "Weeks 9–12",
            focus = "Shared workspace claims, OCC conflict resolution, and live Gemini council planning.",
            deliverables = listOf(
                "Optimistic concurrency version checks across simultaneous build intents.",
                "Structured JSON Gemini planner proposing builds, upgrades, and negotiations.",
                "Asset ownership lineage & role-specialized delegation (Architect/Ecologist/Broker)."
            ),
            exitCriteria = "Agents resolve competing tile claims deterministically without corrupted state.",
            implementedInSandbox = true
        ),
        RoadmapPhase(
            phase = "PHASE 4",
            title = "Living Ecosystem & Emergence",
            duration = "Weeks 13–16",
            focus = "Feedback loops, adaptive decay, collapse guards, and time-travel snapshot replay.",
            deliverables = listOf(
                "Hot-tunable EcosystemRule engine linking structures directly to climate & entropy.",
                "Room-backed checkpoint snapshots with tick-accurate replay scrubber & restore.",
                "Auto-throttle & emergency kill-switch validated against runaway resource loops."
            ),
            exitCriteria = "Self-balancing ecology recovers from operator-injected shocks via replay testing.",
            implementedInSandbox = true
        )
    )

    val bottlenecks = listOf(
        BottleneckSpec(
            title = "100+ Concurrent Agent Scalability",
            severity = "HIGH",
            challenge = "Naïve all-to-all IPC broadcasts grow at O(N²), saturating context windows and starving the scheduler when over 100 embodied agents inhabit a dense plaza.",
            architecturalSolution = "Hierarchical spatial hashing (grid/octree cells) limits perception and proximity messages strictly to neighboring chunks. Combine with tiered wake-scheduling: distant agents hibernate or tick on compressed utility heuristics until a proximity interrupt wakes them.",
            tradeoff = "Cross-world emergent coordination slows slightly because agents rely on Relay Towers or Broker summaries rather than omniscient global broadcasts."
        ),
        BottleneckSpec(
            title = "Tick-Rate Sync: Fast Physics vs. Slow LLM Inference",
            severity = "CRITICAL",
            challenge = "3D physics and camera animation demand 20–60 Hz deterministic frames (16–50ms), while multimodal LLM calls take 500–8,000ms with variable tail latency.",
            architecturalSolution = "Strict dual-clock actor decoupling: avatars execute continuous movement/harvesting state machines on the fast local clock while async LLM cognition runs off-thread. Every AI output emits a version-tagged intent validated via OCC against the latest tick — stale conflicts either rebase or emit CONFLICT_RESOLVED.",
            tradeoff = "Agents occasionally act on slightly outdated world beliefs during heavy congestion, requiring short plan horizons and explicit re-planning triggers on collision."
        ),
        BottleneckSpec(
            title = "Deterministic State Persistence & Time-Travel Replay",
            severity = "HIGH",
            challenge = "Because LLM inference is non-deterministic, re-running prompts cannot reproduce historical worlds for debugging, safety audits, or operator rewind.",
            architecturalSolution = "Event-sourcing records every committed WorldMutationEvent plus the exact structured intent emitted by the LLM (never re-invoking the model during replay). Periodic full snapshots (e.g., Room checkpoints) bound replay seek time to O(delta) instead of O(lifetime).",
            tradeoff = "Storage footprint grows linearly with world mutation throughput, mitigated via snapshot compaction, auto-checkpoint pruning, and delta-encoded tile diffs."
        )
    )
}

package com.example.sim

import com.example.model.AgentCapability
import com.example.model.AgentLifecycleState
import com.example.model.AgentManifest
import com.example.model.AgentRole
import com.example.model.EcosystemMetrics
import com.example.model.EcosystemRule
import com.example.model.GeminiAgentDecision
import com.example.model.LoopPolarity
import com.example.model.MessageChannel
import com.example.model.MessageIntent
import com.example.model.MutationStatus
import com.example.model.MutationType
import com.example.model.SafetyState
import com.example.model.SpatialMessage
import com.example.model.StructureType
import com.example.model.TileBiome
import com.example.model.Vec3
import com.example.model.WorldMutationEvent
import com.example.model.WorldState
import com.example.model.WorldStructure
import com.example.model.WorldTile
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

class WorldSimulationEngine(private val gridSize: Int = 10) {

    data class StepResult(
        val state: WorldState,
        val safety: SafetyState,
        val newMessages: List<SpatialMessage>,
        val newMutations: List<WorldMutationEvent>,
        val newPendingClaims: List<MeridianEvolutionEngine.PendingClaim> = emptyList()
    )

    private var rng = Random(4207L)
    private var seqId = 100

    fun createInitialWorld(): WorldState {
        rng = Random(4207L)
        seqId = 100

        val tiles = buildList {
            for (gx in 0 until gridSize) {
                for (gz in 0 until gridSize) {
                    val cx = gx - 4.5f
                    val cz = gz - 4.5f
                    val dist = hypot(cx, cz)
                    val wave = sin(gx * 0.65f) * 0.25f + sin(gz * 0.55f + 1.1f) * 0.22f
                    val baseElev = (0.72f - dist * 0.06f + wave).coerceIn(0.14f, 1.32f)

                    val biome = when {
                        (gx == 2 && gz == 2) || (gx == 7 && gz == 3) || (gx == 3 && gz == 7) || (gx == 8 && gz == 7) -> TileBiome.CRYSTAL_VEIN
                        dist > 4.6f && gx + gz >= 13 -> TileBiome.SCORCHED
                        baseElev < 0.34f -> TileBiome.WETLAND
                        baseElev in 0.34f..0.78f -> TileBiome.MEADOW
                        else -> TileBiome.BASALT
                    }
                    val fertility = when (biome) {
                        TileBiome.MEADOW -> 0.78f
                        TileBiome.WETLAND -> 0.90f
                        TileBiome.CRYSTAL_VEIN -> 0.42f
                        TileBiome.BASALT -> 0.48f
                        TileBiome.SCORCHED -> 0.22f
                    }
                    val energy = when (biome) {
                        TileBiome.CRYSTAL_VEIN -> 0.95f
                        TileBiome.BASALT -> 0.62f
                        TileBiome.SCORCHED -> 0.55f
                        TileBiome.MEADOW -> 0.44f
                        TileBiome.WETLAND -> 0.35f
                    }
                    val flora = when (biome) {
                        TileBiome.MEADOW -> (0.55f + rng.nextFloat() * 0.38f).coerceAtMost(1f)
                        TileBiome.WETLAND -> (0.45f + rng.nextFloat() * 0.35f).coerceAtMost(1f)
                        TileBiome.BASALT -> rng.nextFloat() * 0.25f
                        TileBiome.CRYSTAL_VEIN -> rng.nextFloat() * 0.16f
                        TileBiome.SCORCHED -> rng.nextFloat() * 0.08f
                    }

                    add(
                        WorldTile(
                            gx = gx,
                            gz = gz,
                            elevation = baseElev,
                            biome = biome,
                            fertility = fertility,
                            energyDeposit = energy,
                            floraDensity = flora,
                            version = 1
                        )
                    )
                }
            }
        }

        val structures = listOf(
            WorldStructure("str-001", StructureType.SOLAR_SPIRE, 2, 2, "agt-helios", level = 2, integrity = 98f, version = 2, createdTick = 0),
            WorldStructure("str-002", StructureType.BIO_DOME, 4, 5, "agt-flora", level = 2, integrity = 96f, version = 2, createdTick = 0),
            WorldStructure("str-003", StructureType.RELAY_TOWER, 5, 3, "agt-nexus", level = 1, integrity = 94f, version = 1, createdTick = 0),
            WorldStructure("str-004", StructureType.STORAGE_VAULT, 6, 6, "agt-aegis", level = 1, integrity = 99f, version = 1, createdTick = 0)
        )

        val agents = listOf(
            createAgent("agt-helios", "HELIOS-01", AgentRole.ARCHITECT, 2.2f, 3.4f, "Calibrating crystalline Solar Spire array."),
            createAgent("agt-flora", "SYLVA-02", AgentRole.ECOLOGIST, 4.4f, 5.8f, "Seeding Bio-Dome mycelial canopy along wetland rim."),
            createAgent("agt-nexus", "NEXUS-03", AgentRole.BROKER, 5.3f, 3.7f, "Routing proximity IPC claims across sector peers."),
            createAgent("agt-aegis", "AEGIS-04", AgentRole.SENTINEL, 6.2f, 6.1f, "Auditing capability leases & thermal entropy bounds."),
            createAgent("agt-kairo", "KAIRO-05", AgentRole.ARCHITECT, 7.2f, 3.5f, "Surveying east crystal ridge for Relay expansion."),
            createAgent("agt-lyra", "LYRA-06", AgentRole.ECOLOGIST, 3.2f, 7.1f, "Measuring biomass rebound around southern meadow.")
        )

        val rules = listOf(
            EcosystemRule(
                ruleId = "rule-solar-flux",
                name = "Solar Flux Regeneration",
                description = "Ambient irradiance replenishes grid energy amplified by active Solar Spires.",
                triggerMetric = "solarEnergy",
                threshold = 45f,
                coefficient = 1.0f,
                minCoeff = 0.2f,
                maxCoeff = 2.4f,
                enabled = true,
                polarity = LoopPolarity.STABILIZING,
                formula = "dE = flux * (0.45 + spires * 0.28) - demand",
                lastEvaluatedOutput = 1.6f
            ),
            EcosystemRule(
                ruleId = "rule-bio-feedback",
                name = "Habitat Bio-Feedback",
                description = "Bio-Domes and fertile wetlands regenerate biomass and suppress climate drift.",
                triggerMetric = "biomass",
                threshold = 50f,
                coefficient = 1.15f,
                minCoeff = 0.2f,
                maxCoeff = 2.5f,
                enabled = true,
                polarity = LoopPolarity.STABILIZING,
                formula = "dB = bioGain * (domes * 0.42 + floraMean) - sprawl",
                lastEvaluatedOutput = 1.2f
            ),
            EcosystemRule(
                ruleId = "rule-structural-decay",
                name = "Entropic Structural Decay",
                description = "Unmaintained structures weather over ticks, creating repair tasks and entropy.",
                triggerMetric = "entropy",
                threshold = 35f,
                coefficient = 0.85f,
                minCoeff = 0.0f,
                maxCoeff = 2.5f,
                enabled = true,
                polarity = LoopPolarity.AMPLIFYING,
                formula = "dIntegrity = -decayRate * (1 + entropy / 120)",
                lastEvaluatedOutput = -0.3f
            ),
            EcosystemRule(
                ruleId = "rule-extraction-cost",
                name = "Industrial Extraction Load",
                description = "High build/upgrade throughput draws down adjacent soil fertility and raises heat.",
                triggerMetric = "climateStability",
                threshold = 60f,
                coefficient = 0.90f,
                minCoeff = 0.1f,
                maxCoeff = 2.2f,
                enabled = true,
                polarity = LoopPolarity.AMPLIFYING,
                formula = "dClimate = -load * activeSprawls + bioBuffer",
                lastEvaluatedOutput = -0.25f
            )
        )

        val starterMessages = listOf(
            SpatialMessage(
                messageId = nextId("msg"),
                tick = 0,
                senderId = "agt-nexus",
                senderCodename = "NEXUS-03",
                recipientId = null,
                channel = MessageChannel.COUNCIL,
                origin = Vec3(5.3f, 0.8f, 3.7f),
                radius = 5.0f,
                intent = MessageIntent.HEARTBEAT,
                payload = "Sector-01 mesh online. OCC version gate active across 100 spatial cells.",
                sourceIsGemini = false
            ),
            SpatialMessage(
                messageId = nextId("msg"),
                tick = 0,
                senderId = "agt-flora",
                senderCodename = "SYLVA-02",
                recipientId = "agt-helios",
                channel = MessageChannel.PROXIMITY,
                origin = Vec3(4.4f, 0.7f, 5.8f),
                radius = 3.6f,
                intent = MessageIntent.NEGOTIATE,
                payload = "Requesting Bio-Dome habitat buffer near cell (3,5) before next spire build.",
                sourceIsGemini = false
            )
        )

        val starterMutations = listOf(
            WorldMutationEvent(
                eventId = nextId("mut"),
                tick = 0,
                actorAgentId = "agt-helios",
                expectedVersion = 1,
                mutationType = MutationType.CONSTRUCT,
                targetGx = 2,
                targetGz = 2,
                structureType = StructureType.SOLAR_SPIRE,
                ecologicalDelta = "+6.5E / -0.35B",
                status = MutationStatus.COMMITTED,
                note = "Bootstrapped primary Solar Spire on crystal vein."
            )
        )

        val (meridianAgents, initialMeridian) = MeridianEvolutionEngine.initializeMeridianAllocation(agents)

        return WorldState(
            tick = 0L,
            gridSize = gridSize,
            tiles = tiles,
            structures = structures,
            agents = meridianAgents,
            rules = rules,
            metrics = EcosystemMetrics(
                healthIndex = 79f,
                solarEnergy = 74f,
                biomass = 72f,
                climateStability = 81f,
                entropy = 18f,
                activeIpcRate = 2.4f
            ),
            recentMessages = starterMessages,
            recentMutations = starterMutations,
            energyHistory = List(24) { 68f + it * 0.25f },
            biomassHistory = List(24) { 66f + sin(it * 0.35f) * 3.5f },
            healthHistory = List(24) { 75f + sin(it * 0.25f) * 2.5f },
            entropyHistory = List(24) { 20f - it * 0.1f },
            anomalies = emptyList(),
            meridian = initialMeridian,
            epoch = 1,
            biosphere = BiosphereEvolutionEngine.createInitialBiosphere(tiles, structures),
            universe = KnownUniversePhysicsEngine.createInitialUniverse(tiles, structures)
        )
    }

    fun step(state: WorldState, safety: SafetyState): StepResult {
        if (safety.killSwitchActive) {
            return StepResult(state, safety.copy(throttledNow = false), emptyList(), emptyList())
        }

        val nextTick = state.tick + 1
        val tiles = state.tiles.toMutableList()
        val structures = state.structures.toMutableList()
        val agents = state.agents.toMutableList()
        val newMessages = mutableListOf<SpatialMessage>()
        val newMutations = mutableListOf<WorldMutationEvent>()
        var conflictDelta = 0
        var denialDelta = 0

        val rulesMap = state.rules.associateBy { it.ruleId }
        val solarRule = rulesMap["rule-solar-flux"]
        val bioRule = rulesMap["rule-bio-feedback"]
        val decayRule = rulesMap["rule-structural-decay"]
        val extractRule = rulesMap["rule-extraction-cost"]

        val throttled = safety.autoThrottleEnabled &&
            (state.metrics.entropy > 62f || state.metrics.healthIndex < safety.collapseGuardThreshold)

        // 1. Evaluate living structures & decay
        val spireCount = structures.count { it.type == StructureType.SOLAR_SPIRE }
        val domeCount = structures.count { it.type == StructureType.BIO_DOME }
        val relayCount = structures.count { it.type == StructureType.RELAY_TOWER }
        val vaultCount = structures.count { it.type == StructureType.STORAGE_VAULT }

        val decayStrength = if (decayRule?.enabled == true) {
            decayRule.coefficient * (0.14f + state.metrics.entropy / 220f)
        } else 0f

        for (i in structures.indices) {
            val s = structures[i]
            val newIntegrity = (s.integrity - decayStrength).coerceIn(18f, 100f)
            structures[i] = s.copy(integrity = newIntegrity)
        }

        // 2. Ecosystem continuous updates
        val activeAgents = agents.count { it.lifecycle == AgentLifecycleState.RUNNING }
        val avgFlora = tiles.map { it.floraDensity }.average().toFloat().coerceIn(0f, 1f)

        val solarGain = if (solarRule?.enabled == true) {
            solarRule.coefficient * (0.55f + spireCount * 0.42f + vaultCount * 0.12f)
        } else -0.4f
        val solarDemand = activeAgents * 0.36f + domeCount * 0.16f + relayCount * 0.18f
        val dEnergy = (solarGain - solarDemand) * 0.55f
        val newEnergy = (state.metrics.solarEnergy + dEnergy).coerceIn(5f, 100f)

        val bioGain = if (bioRule?.enabled == true) {
            bioRule.coefficient * (0.38f + domeCount * 0.48f + avgFlora * 0.55f)
        } else -0.2f
        val sprawlCost = if (extractRule?.enabled == true) {
            extractRule.coefficient * (spireCount * 0.15f + relayCount * 0.12f + activeAgents * 0.08f)
        } else 0f
        val dBiomass = (bioGain - sprawlCost) * 0.55f
        val newBiomass = (state.metrics.biomass + dBiomass).coerceIn(5f, 100f)

        val dClimate = (domeCount * 0.18f + (newBiomass - 50f) * 0.015f - sprawlCost * 0.32f)
        val newClimate = (state.metrics.climateStability + dClimate).coerceIn(8f, 100f)

        val lowIntegrityCount = structures.count { it.integrity < 62f }
        val dEntropy = (lowIntegrityCount * 0.32f + activeAgents * 0.06f + (100f - newClimate) * 0.012f) -
            (domeCount * 0.16f + vaultCount * 0.10f + if (throttled) 0.45f else 0f)
        val newEntropy = (state.metrics.entropy + dEntropy * 0.6f).coerceIn(4f, 98f)

        val newHealth = (newEnergy * 0.28f + newBiomass * 0.32f + newClimate * 0.26f + (100f - newEntropy) * 0.14f)
            .coerceIn(0f, 100f)

        // Grow flora, enrich fertility, and gradually terraform biomes EVERY tick
        val avgHealthRatio = (newHealth / 100f).coerceIn(0f, 1f)
        for (i in tiles.indices) {
            val t = tiles[i]
            val nearDome = structures.any {
                it.type == StructureType.BIO_DOME && abs(it.gx - t.gx) <= 2 && abs(it.gz - t.gz) <= 2
            }
            val nearSpire = structures.any {
                it.type == StructureType.SOLAR_SPIRE && abs(it.gx - t.gx) <= 1 && abs(it.gz - t.gz) <= 1
            }
            val bioBoost = if (bioRule?.enabled == true) bioRule.coefficient else 0.7f
            val deltaFlora = when {
                nearDome -> 0.014f * bioBoost
                nearSpire && extractRule?.enabled == true -> -0.004f * extractRule.coefficient
                t.biome == TileBiome.WETLAND || t.biome == TileBiome.MEADOW -> 0.006f * bioBoost
                else -> 0.0035f * avgHealthRatio
            }
            val nextFlora = (t.floraDensity + deltaFlora).coerceIn(0f, 1f)
            val nextFertility = (t.fertility + if (nearDome || nextFlora > 0.65f) 0.003f else 0.001f).coerceIn(0f, 1f)
            // Progressive biome terraforming as the living world matures
            val nextBiome = when {
                t.biome == TileBiome.SCORCHED && (nearDome || nextFlora >= 0.42f) -> TileBiome.MEADOW
                t.biome == TileBiome.BASALT && nearDome && nextFlora >= 0.58f -> TileBiome.MEADOW
                t.biome == TileBiome.MEADOW && nextFertility >= 0.94f && t.elevation < 0.42f -> TileBiome.WETLAND
                else -> t.biome
            }
            // Subtle tectonic relief sculpting over time (never flattens below safe minimum)
            val elevDelta = if (nextBiome != t.biome) 0.02f else if (structures.any { it.gx == t.gx && it.gz == t.gz }) 0.004f else 0f
            tiles[i] = t.copy(
                floraDensity = nextFlora,
                fertility = nextFertility,
                biome = nextBiome,
                elevation = (t.elevation + elevDelta).coerceIn(0.14f, 1.48f),
                version = if (nextBiome != t.biome) t.version + 1 else t.version
            )
        }

        // 3. Step embodied autonomous agents (local utility AI on fast clock)
        val ipcRadiusBoost = relayCount * 0.75f
        for (i in agents.indices) {
            val agent = agents[i]
            if (agent.lifecycle != AgentLifecycleState.RUNNING) continue

            // Gentle energy drain & recharge near Solar Spires
            val nearPower = structures.any {
                it.type == StructureType.SOLAR_SPIRE && hypot(it.gx - agent.position.x, it.gz - agent.position.z) < 2.2f
            }
            val energyDelta = if (nearPower) 2.2f else -0.55f
            val updatedEnergy = (agent.energy + energyDelta).coerceIn(8f, 100f)

            // Move smoothly toward targetPosition
            val dx = agent.targetPosition.x - agent.position.x
            val dz = agent.targetPosition.z - agent.position.z
            val dist = hypot(dx, dz)
            var nextPos = agent.position
            var nextTarget = agent.targetPosition
            var nextFacing = agent.facingDeg
            var nextTask = agent.currentTask
            var nextMemory = agent.workingMemory
            var tokensSpent = 0

            if (dist > 0.25f) {
                val speed = if (throttled) 0.16f else 0.34f
                val stepFrac = min(1f, speed / dist)
                val nx = (agent.position.x + dx * stepFrac).coerceIn(0.3f, gridSize - 0.7f)
                val nz = (agent.position.z + dz * stepFrac).coerceIn(0.3f, gridSize - 0.7f)
                val tileElev = tiles.firstOrNull { it.gx == nx.toInt().coerceIn(0, gridSize - 1) && it.gz == nz.toInt().coerceIn(0, gridSize - 1) }?.elevation ?: 0.5f
                nextPos = Vec3(nx, tileElev, nz)
                nextFacing = Math.toDegrees(atan2(dz.toDouble(), dx.toDouble())).toFloat()
            } else {
                // Reached waypoint — choose local utility action!
                val roll = rng.nextFloat()
                val gx = agent.position.x.toInt().coerceIn(0, gridSize - 1)
                val gz = agent.position.z.toInt().coerceIn(0, gridSize - 1)
                val existingAtCell = structures.firstOrNull { it.gx == gx && it.gz == gz }

                if (existingAtCell != null && existingAtCell.integrity < 75f && !throttled) {
                    val idx = structures.indexOfFirst { it.structureId == existingAtCell.structureId }
                    if (idx >= 0) {
                        structures[idx] = existingAtCell.copy(
                            integrity = (existingAtCell.integrity + 22f).coerceAtMost(100f),
                            version = existingAtCell.version + 1
                        )
                        newMutations += WorldMutationEvent(
                            eventId = nextId("mut"),
                            tick = nextTick,
                            actorAgentId = agent.agentId,
                            expectedVersion = existingAtCell.version,
                            mutationType = MutationType.REPAIR,
                            targetGx = gx,
                            targetGz = gz,
                            structureType = existingAtCell.type,
                            ecologicalDelta = "-0.8% Entropy",
                            status = MutationStatus.COMMITTED,
                            note = "${agent.codename} restored ${existingAtCell.type.label} integrity."
                        )
                        nextTask = "Repaired ${existingAtCell.type.label} ($gx,$gz)"
                        tokensSpent = 35
                    }
                } else if (!throttled && roll < 0.34f && structures.size < 48) {
                    // Build or upgrade claim — thriving expanding world up to 48 structures
                    val buildType = when (agent.role) {
                        AgentRole.ARCHITECT -> if (newEnergy < 65f) StructureType.SOLAR_SPIRE else StructureType.RELAY_TOWER
                        AgentRole.ECOLOGIST -> StructureType.BIO_DOME
                        AgentRole.BROKER -> StructureType.RELAY_TOWER
                        AgentRole.SENTINEL -> StructureType.STORAGE_VAULT
                    }
                    val canBuild = AgentCapability.WORLD_BUILD in agent.capabilities
                    if (!canBuild) {
                        denialDelta++
                        newMutations += WorldMutationEvent(
                            eventId = nextId("mut"),
                            tick = nextTick,
                            actorAgentId = agent.agentId,
                            expectedVersion = 1,
                            mutationType = MutationType.POLICY_BLOCK,
                            targetGx = gx,
                            targetGz = gz,
                            structureType = buildType,
                            ecologicalDelta = "0",
                            status = MutationStatus.DENIED_POLICY,
                            note = "Sandbox blocked ${agent.codename}: missing world.build scope."
                        )
                        nextTask = "Awaiting world.build lease"
                    } else if (existingAtCell != null) {
                        // Simulate OCC conflict resolution
                        conflictDelta++
                        newMutations += WorldMutationEvent(
                            eventId = nextId("mut"),
                            tick = nextTick,
                            actorAgentId = agent.agentId,
                            expectedVersion = existingAtCell.version,
                            mutationType = MutationType.CONSTRUCT,
                            targetGx = gx,
                            targetGz = gz,
                            structureType = buildType,
                            ecologicalDelta = "OCC Rebased",
                            status = MutationStatus.CONFLICT_RESOLVED,
                            note = "Cell ($gx,$gz) occupied v${existingAtCell.version}; redirected claim."
                        )
                        nextTask = "Rebasing build claim"
                    } else {
                        val sId = nextId("str")
                        structures += WorldStructure(
                            structureId = sId,
                            type = buildType,
                            gx = gx,
                            gz = gz,
                            ownerAgentId = agent.agentId,
                            level = 1,
                            integrity = 100f,
                            version = 1,
                            createdTick = nextTick
                        )
                        newMutations += WorldMutationEvent(
                            eventId = nextId("mut"),
                            tick = nextTick,
                            actorAgentId = agent.agentId,
                            expectedVersion = 1,
                            mutationType = MutationType.CONSTRUCT,
                            targetGx = gx,
                            targetGz = gz,
                            structureType = buildType,
                            ecologicalDelta = "${formatSigned(buildType.energyDelta)}E / ${formatSigned(buildType.biomassDelta)}B",
                            status = MutationStatus.COMMITTED,
                            note = "${agent.codename} built ${buildType.label} at ($gx,$gz)."
                        )
                        newMessages += SpatialMessage(
                            messageId = nextId("msg"),
                            tick = nextTick,
                            senderId = agent.agentId,
                            senderCodename = agent.codename,
                            recipientId = null,
                            channel = MessageChannel.PROXIMITY,
                            origin = nextPos,
                            radius = 3.2f + ipcRadiusBoost,
                            intent = MessageIntent.PROPOSE_BUILD,
                            payload = "Committed ${buildType.label} at ($gx,$gz). Updating spatial ledger.",
                            sourceIsGemini = false
                        )
                        nextTask = "Built ${buildType.label} ($gx,$gz)"
                        nextMemory = "Constructed ${buildType.label} at ($gx,$gz) on tick $nextTick."
                        tokensSpent = 85
                    }
                } else if (agent.role == AgentRole.ECOLOGIST && roll < 0.55f) {
                    val tIdx = tiles.indexOfFirst { it.gx == gx && it.gz == gz }
                    if (tIdx >= 0) {
                        val tile = tiles[tIdx]
                        tiles[tIdx] = tile.copy(
                            floraDensity = (tile.floraDensity + 0.16f).coerceAtMost(1f),
                            version = tile.version + 1
                        )
                        newMutations += WorldMutationEvent(
                            eventId = nextId("mut"),
                            tick = nextTick,
                            actorAgentId = agent.agentId,
                            expectedVersion = tile.version,
                            mutationType = MutationType.PLANT_FLORA,
                            targetGx = gx,
                            targetGz = gz,
                            structureType = null,
                            ecologicalDelta = "+0.16 Flora",
                            status = MutationStatus.COMMITTED,
                            note = "${agent.codename} seeded flora cluster at ($gx,$gz)."
                        )
                        nextTask = "Seeding flora ($gx,$gz)"
                        tokensSpent = 24
                    }
                }

                // Periodic IPC chatter
                if (roll > 0.76f) {
                    val intent = when (agent.role) {
                        AgentRole.SENTINEL -> if (newEntropy > 45f) MessageIntent.WARN_DECAY else MessageIntent.HEARTBEAT
                        AgentRole.BROKER -> MessageIntent.NEGOTIATE
                        AgentRole.ARCHITECT -> MessageIntent.DELEGATE
                        AgentRole.ECOLOGIST -> MessageIntent.HEARTBEAT
                    }
                    val payload = when (intent) {
                        MessageIntent.WARN_DECAY -> "Entropy at ${newEntropy.toInt()}%. Recommending Bio-Dome buffer or repair pass."
                        MessageIntent.NEGOTIATE -> "Balancing build quotas across ${structures.size} structures (health ${newHealth.toInt()}%)."
                        MessageIntent.DELEGATE -> "Syncing blueprint revision for adjacent crystal sector."
                        else -> "Telemetry nominal · E:${newEnergy.toInt()} B:${newBiomass.toInt()}."
                    }
                    newMessages += SpatialMessage(
                        messageId = nextId("msg"),
                        tick = nextTick,
                        senderId = agent.agentId,
                        senderCodename = agent.codename,
                        recipientId = null,
                        channel = if (intent == MessageIntent.NEGOTIATE) MessageChannel.COUNCIL else MessageChannel.PROXIMITY,
                        origin = nextPos,
                        radius = 3.0f + ipcRadiusBoost,
                        intent = intent,
                        payload = payload,
                        sourceIsGemini = false
                    )
                    tokensSpent += 18
                }

                // Pick next waypoint biased toward role
                val wx = rng.nextInt(1, gridSize - 1).toFloat() + 0.25f
                val wz = rng.nextInt(1, gridSize - 1).toFloat() + 0.25f
                val wElev = tiles.firstOrNull { it.gx == wx.toInt() && it.gz == wz.toInt() }?.elevation ?: 0.5f
                nextTarget = Vec3(wx, wElev, wz)
            }

            val (expX, expZ) = KnownUniversePhysicsEngine.applyHubbleDriftToPosition(
                x = nextPos.x,
                z = nextPos.z,
                gridSize = gridSize,
                universe = state.universe
            )
            agents[i] = agent.copy(
                position = Vec3(expX, nextPos.y, expZ),
                targetPosition = nextTarget,
                facingDeg = nextFacing,
                energy = updatedEnergy,
                tokensUsed = (agent.tokensUsed + tokensSpent).coerceAtMost(agent.tokenBudget),
                currentTask = nextTask,
                workingMemory = nextMemory,
                version = agent.version + if (tokensSpent > 0) 1 else 0
            )
        }

        // 3b. Guaranteed Per-Tick World Growth Pulse: ensure visible construction or structure evolution EVERY tick
        val hasBuildOrUpgradeThisTick = newMutations.any {
            it.mutationType == MutationType.CONSTRUCT || it.mutationType == MutationType.UPGRADE
        }
        if (!throttled && !hasBuildOrUpgradeThisTick) {
            val builder = agents.firstOrNull {
                it.lifecycle == AgentLifecycleState.RUNNING && AgentCapability.WORLD_BUILD in it.capabilities
            } ?: agents.firstOrNull { it.lifecycle == AgentLifecycleState.RUNNING }

            if (builder != null) {
                val occupied = structures.map { it.gx to it.gz }.toSet()
                val shouldConstructNew = structures.size < 48 && (nextTick % 2L == 1L || structures.size < 10)
                if (shouldConstructNew) {
                    // Prefer an open cell close to an existing agent/structure so the city grows organically outward
                    val anchor = structures.randomOrNull(rng)
                    val candidates = tiles.filter { (it.gx to it.gz) !in occupied && it.gx in 0 until gridSize && it.gz in 0 until gridSize }
                    val pick = if (anchor != null && candidates.isNotEmpty()) {
                        candidates.sortedBy { abs(it.gx - anchor.gx) + abs(it.gz - anchor.gz) }
                            .take(8)
                            .random(rng)
                    } else {
                        candidates.randomOrNull(rng)
                    }
                    if (pick != null) {
                        val bType = when {
                            pick.biome == TileBiome.CRYSTAL_VEIN -> StructureType.SOLAR_SPIRE
                            pick.biome == TileBiome.WETLAND || pick.biome == TileBiome.MEADOW -> if (rng.nextFloat() < 0.65f) StructureType.BIO_DOME else StructureType.RELAY_TOWER
                            else -> listOf(StructureType.SOLAR_SPIRE, StructureType.RELAY_TOWER, StructureType.STORAGE_VAULT).random(rng)
                        }
                        structures += WorldStructure(
                            structureId = nextId("str"),
                            type = bType,
                            gx = pick.gx,
                            gz = pick.gz,
                            ownerAgentId = builder.agentId,
                            level = 1,
                            integrity = 100f,
                            version = 1,
                            createdTick = nextTick
                        )
                        newMutations += WorldMutationEvent(
                            eventId = nextId("mut"),
                            tick = nextTick,
                            actorAgentId = builder.agentId,
                            expectedVersion = pick.version,
                            mutationType = MutationType.CONSTRUCT,
                            targetGx = pick.gx,
                            targetGz = pick.gz,
                            structureType = bType,
                            ecologicalDelta = "${formatSigned(bType.energyDelta)}E / ${formatSigned(bType.biomassDelta)}B",
                            status = MutationStatus.COMMITTED,
                            note = "${builder.codename} expanded ${bType.label} at (${pick.gx},${pick.gz})."
                        )
                    }
                } else {
                    // Upgrade an existing structure to higher architectural realism tier (up to Lv 6)
                    val upgradeCandidateIdx = structures.indexOfFirst { it.level < 6 }
                    if (upgradeCandidateIdx >= 0) {
                        val target = structures[upgradeCandidateIdx]
                        val upgraded = target.copy(
                            level = target.level + 1,
                            integrity = 100f,
                            version = target.version + 1
                        )
                        structures[upgradeCandidateIdx] = upgraded
                        newMutations += WorldMutationEvent(
                            eventId = nextId("mut"),
                            tick = nextTick,
                            actorAgentId = builder.agentId,
                            expectedVersion = target.version,
                            mutationType = MutationType.UPGRADE,
                            targetGx = target.gx,
                            targetGz = target.gz,
                            structureType = target.type,
                            ecologicalDelta = "Lv${target.level} → Lv${upgraded.level}",
                            status = MutationStatus.COMMITTED,
                            note = "${builder.codename} evolved ${target.type.label} to Level ${upgraded.level}."
                        )
                    }
                }
            }
        }

        // 4. Anomaly detection
        val anomalies = buildList {
            if (newEntropy > 58f) add("High entropy (${newEntropy.toInt()}%) — structure weathering accelerating.")
            if (newBiomass < 38f) add("Biomass depletion (${newBiomass.toInt()}%) — Bio-Domes required.")
            if (newEnergy < 34f) add("Grid energy deficit (${newEnergy.toInt()}%) — deploy Solar Spire.")
            if (throttled) add("Auto-Throttle engaged: movement & build rate clamped for homeostasis.")
        }

        // Update rule evaluated outputs
        val updatedRules = state.rules.map { rule ->
            when (rule.ruleId) {
                "rule-solar-flux" -> rule.copy(lastEvaluatedOutput = solarGain - solarDemand)
                "rule-bio-feedback" -> rule.copy(lastEvaluatedOutput = bioGain - sprawlCost)
                "rule-structural-decay" -> rule.copy(lastEvaluatedOutput = -decayStrength)
                "rule-extraction-cost" -> rule.copy(lastEvaluatedOutput = -sprawlCost)
                else -> rule
            }
        }

        val activeMessages = (newMessages + state.recentMessages.mapNotNull { m ->
            if (m.ttlTicks > 1) m.copy(ttlTicks = m.ttlTicks - 1) else m.copy(ttlTicks = 0)
        }).take(40)
        val mergedMutations = (newMutations + state.recentMutations).take(40)

        val updatedState = state.copy(
            tick = nextTick,
            tiles = tiles,
            structures = structures,
            agents = agents,
            rules = updatedRules,
            metrics = EcosystemMetrics(
                healthIndex = newHealth,
                solarEnergy = newEnergy,
                biomass = newBiomass,
                climateStability = newClimate,
                entropy = newEntropy,
                activeIpcRate = (newMessages.size * 2.5f + state.metrics.activeIpcRate * 0.6f).coerceIn(0.4f, 48f)
            ),
            recentMessages = activeMessages,
            recentMutations = mergedMutations,
            energyHistory = (state.energyHistory + newEnergy).takeLast(32),
            biomassHistory = (state.biomassHistory + newBiomass).takeLast(32),
            healthHistory = (state.healthHistory + newHealth).takeLast(32),
            entropyHistory = (state.entropyHistory + newEntropy).takeLast(32),
            anomalies = anomalies
        )

        val steppedBiosphere = BiosphereEvolutionEngine.stepBiosphere(
            current = state.biosphere,
            nextTick = nextTick,
            gridSize = gridSize,
            tiles = tiles,
            structures = structures,
            agents = agents,
            rng = rng
        )
        val steppedUniverse = KnownUniversePhysicsEngine.stepUniverse(
            current = state.universe,
            nextTick = nextTick,
            biosphere = steppedBiosphere,
            tiles = tiles,
            structures = structures,
            agents = agents
        )
        val macroOutcome = CosmicMacroEventEngine.stepMacroEvents(
            universe = steppedUniverse,
            biosphere = steppedBiosphere,
            nextTick = nextTick,
            rng = rng
        )
        val bioMirroredState = updatedState.copy(
            biosphere = steppedBiosphere.copy(
                chemistry = macroOutcome.chemistry.copy(
                    uvFlux = (macroOutcome.chemistry.uvFlux * 0.65f + (macroOutcome.universe.solarIrradianceWm2 / 1361f) * 0.35f)
                        .coerceIn(0.12f, 1.0f)
                )
            ),
            universe = macroOutcome.universe
        )

        val (meridianState, meridianClaims) = MeridianEvolutionEngine.stepMeridian(bioMirroredState, nextTick, rng)
        val pendingClaims = meridianClaims.toMutableList()
        val finalState = if (nextTick > 0L && nextTick % com.example.model.MeridianState.EPOCH_TICKS == 0L) {
            val epochRes = MeridianEvolutionEngine.triggerEvolutionEpoch(meridianState, rng)
            pendingClaims += epochRes.claims
            epochRes.state
        } else {
            meridianState
        }

        return StepResult(
            state = finalState,
            safety = safety.copy(
                throttledNow = throttled,
                totalConflictsResolved = safety.totalConflictsResolved + conflictDelta,
                totalPolicyDenials = safety.totalPolicyDenials + denialDelta
            ),
            newMessages = newMessages,
            newMutations = newMutations,
            newPendingClaims = pendingClaims
        )
    }

    fun applyGeminiDecision(
        state: WorldState,
        safety: SafetyState,
        decision: GeminiAgentDecision
    ): StepResult {
        if (safety.killSwitchActive) {
            return StepResult(state, safety, emptyList(), emptyList())
        }
        val agents = state.agents.toMutableList()
        val structures = state.structures.toMutableList()
        val tiles = state.tiles.toMutableList()
        val idx = agents.indexOfFirst { it.agentId == decision.agentId }
        if (idx < 0) return StepResult(state, safety, emptyList(), emptyList())

        val agent = agents[idx]
        val gx = decision.targetGx.coerceIn(0, gridSize - 1)
        val gz = decision.targetGz.coerceIn(0, gridSize - 1)
        val targetTile = tiles.firstOrNull { it.gx == gx && it.gz == gz }
        val newMsgs = mutableListOf<SpatialMessage>()
        val newMuts = mutableListOf<WorldMutationEvent>()
        var conflicts = 0
        var denials = 0

        val parsedChannel = runCatching { MessageChannel.valueOf(decision.ipcChannel.uppercase()) }
            .getOrDefault(MessageChannel.COUNCIL)
        val parsedIntent = runCatching { MessageIntent.valueOf(decision.ipcIntent.uppercase()) }
            .getOrDefault(MessageIntent.GEMINI_PLAN)

        newMsgs += SpatialMessage(
            messageId = nextId("msg"),
            tick = state.tick,
            senderId = agent.agentId,
            senderCodename = agent.codename,
            recipientId = null,
            channel = parsedChannel,
            origin = agent.position,
            radius = 5.0f,
            intent = parsedIntent,
            payload = "[${decision.modelUsed}] ${decision.ipcMessage}",
            ttlTicks = 18,
            sourceIsGemini = true
        )

        val desiredType = decision.structureType?.let {
            runCatching { StructureType.valueOf(it.uppercase()) }.getOrNull()
        }

        when (decision.action.uppercase()) {
            "CONSTRUCT" -> {
                val buildType = desiredType ?: StructureType.BIO_DOME
                val existing = structures.firstOrNull { it.gx == gx && it.gz == gz }
                if (AgentCapability.WORLD_BUILD !in agent.capabilities) {
                    denials++
                    newMuts += WorldMutationEvent(
                        eventId = nextId("mut"),
                        tick = state.tick,
                        actorAgentId = agent.agentId,
                        expectedVersion = 1,
                        mutationType = MutationType.POLICY_BLOCK,
                        targetGx = gx,
                        targetGz = gz,
                        structureType = buildType,
                        ecologicalDelta = "0",
                        status = MutationStatus.DENIED_POLICY,
                        note = "Gemini plan blocked: ${agent.codename} lacks world.build capability."
                    )
                } else if (existing != null) {
                    conflicts++
                    val sIdx = structures.indexOfFirst { it.structureId == existing.structureId }
                    structures[sIdx] = existing.copy(
                        level = (existing.level + 1).coerceAtMost(3),
                        integrity = 100f,
                        version = existing.version + 1
                    )
                    newMuts += WorldMutationEvent(
                        eventId = nextId("mut"),
                        tick = state.tick,
                        actorAgentId = agent.agentId,
                        expectedVersion = existing.version,
                        mutationType = MutationType.UPGRADE,
                        targetGx = gx,
                        targetGz = gz,
                        structureType = existing.type,
                        ecologicalDelta = "Upgraded L${(existing.level + 1).coerceAtMost(3)}",
                        status = MutationStatus.CONFLICT_RESOLVED,
                        note = "Gemini build merged into upgrade of ${existing.type.label} at ($gx,$gz)."
                    )
                } else {
                    structures += WorldStructure(
                        structureId = nextId("str"),
                        type = buildType,
                        gx = gx,
                        gz = gz,
                        ownerAgentId = agent.agentId,
                        level = 1,
                        integrity = 100f,
                        version = 1,
                        createdTick = state.tick
                    )
                    newMuts += WorldMutationEvent(
                        eventId = nextId("mut"),
                        tick = state.tick,
                        actorAgentId = agent.agentId,
                        expectedVersion = 1,
                        mutationType = MutationType.CONSTRUCT,
                        targetGx = gx,
                        targetGz = gz,
                        structureType = buildType,
                        ecologicalDelta = "${formatSigned(buildType.energyDelta)}E / ${formatSigned(buildType.biomassDelta)}B",
                        status = MutationStatus.COMMITTED,
                        note = "Gemini (${decision.modelUsed}) directed build: ${buildType.label}."
                    )
                }
            }
            "REPAIR" -> {
                val target = structures.minByOrNull { it.integrity }
                if (target != null) {
                    val sIdx = structures.indexOfFirst { it.structureId == target.structureId }
                    structures[sIdx] = target.copy(integrity = 100f, version = target.version + 1)
                    newMuts += WorldMutationEvent(
                        eventId = nextId("mut"),
                        tick = state.tick,
                        actorAgentId = agent.agentId,
                        expectedVersion = target.version,
                        mutationType = MutationType.REPAIR,
                        targetGx = target.gx,
                        targetGz = target.gz,
                        structureType = target.type,
                        ecologicalDelta = "Integrity 100%",
                        status = MutationStatus.COMMITTED,
                        note = "Gemini repair pass restored ${target.type.label}."
                    )
                }
            }
            "PLANT_FLORA" -> {
                val tIdx = tiles.indexOfFirst { it.gx == gx && it.gz == gz }
                if (tIdx >= 0) {
                    val t = tiles[tIdx]
                    tiles[tIdx] = t.copy(floraDensity = 1f, version = t.version + 1)
                    newMuts += WorldMutationEvent(
                        eventId = nextId("mut"),
                        tick = state.tick,
                        actorAgentId = agent.agentId,
                        expectedVersion = t.version,
                        mutationType = MutationType.PLANT_FLORA,
                        targetGx = gx,
                        targetGz = gz,
                        structureType = null,
                        ecologicalDelta = "+Flora Canopy",
                        status = MutationStatus.COMMITTED,
                        note = "Gemini ecologist reforested cell ($gx,$gz)."
                    )
                }
            }
        }

        val updatedAgent = agent.copy(
            targetPosition = Vec3(gx + 0.2f, targetTile?.elevation ?: agent.position.y, gz + 0.2f),
            currentTask = decision.taskLabel.take(42),
            workingMemory = decision.workingMemoryUpdate.take(140),
            tokensUsed = (agent.tokensUsed + 210).coerceAtMost(agent.tokenBudget),
            aiDrivenCount = agent.aiDrivenCount + 1,
            version = agent.version + 1
        )
        agents[idx] = updatedAgent

        val nextState = state.copy(
            tiles = tiles,
            structures = structures,
            agents = agents,
            recentMessages = (newMsgs + state.recentMessages).take(40),
            recentMutations = (newMuts + state.recentMutations).take(40)
        )
        return StepResult(
            state = nextState,
            safety = safety.copy(
                totalConflictsResolved = safety.totalConflictsResolved + conflicts,
                totalPolicyDenials = safety.totalPolicyDenials + denials
            ),
            newMessages = newMsgs,
            newMutations = newMuts
        )
    }

    fun spawnAgent(state: WorldState, role: AgentRole): WorldState {
        val prefixes = when (role) {
            AgentRole.ARCHITECT -> listOf("VECTR", "SOLAR", "ATELR", "STRCT")
            AgentRole.ECOLOGIST -> listOf("VERDN", "MOSS", "BRYOS", "CYPR")
            AgentRole.BROKER -> listOf("RELAI", "AGORA", "QUOR", "SYNTH")
            AgentRole.SENTINEL -> listOf("WARDN", "VIGIL", "BULWK", "SIGIL")
        }
        val num = state.agents.size + 1
        val code = "${prefixes[num % prefixes.size]}-${num.toString().padStart(2, '0')}"
        val gx = rng.nextInt(1, gridSize - 1).toFloat() + 0.3f
        val gz = rng.nextInt(1, gridSize - 1).toFloat() + 0.3f
        val endowment = minOf(600, state.meridian.poolTenths) // Drawn strictly from pool — zero minting
        val newAgent = createAgent(nextId("agt"), code, role, gx, gz, "Booting process inside sandboxed cell.").copy(
            meridianTenths = endowment,
            refusingChanneling = endowment < com.example.model.MeridianState.REFUSE_CHANNEL_TENTHS
        )
        val bootMsg = SpatialMessage(
            messageId = nextId("msg"),
            tick = state.tick,
            senderId = newAgent.agentId,
            senderCodename = newAgent.codename,
            recipientId = null,
            channel = MessageChannel.BROADCAST,
            origin = newAgent.position,
            radius = 4.2f,
            intent = MessageIntent.HEARTBEAT,
            payload = "Spawned ${role.label} drawn from commons pool (${com.example.model.MeridianState.formatTenths(endowment)} conserved).",
            sourceIsGemini = false
        )
        return state.copy(
            agents = state.agents + newAgent,
            meridian = state.meridian.copy(poolTenths = state.meridian.poolTenths - endowment),
            recentMessages = (listOf(bootMsg) + state.recentMessages).take(40)
        )
    }

    private fun createAgent(
        id: String,
        codename: String,
        role: AgentRole,
        x: Float,
        z: Float,
        memory: String
    ): AgentManifest {
        val caps = when (role) {
            AgentRole.ARCHITECT -> listOf(AgentCapability.WORLD_BUILD, AgentCapability.IPC_BROADCAST, AgentCapability.CODE_SANDBOX)
            AgentRole.ECOLOGIST -> listOf(AgentCapability.WORLD_BUILD, AgentCapability.ECO_HARVEST, AgentCapability.IPC_BROADCAST)
            AgentRole.BROKER -> listOf(AgentCapability.IPC_BROADCAST, AgentCapability.CODE_SANDBOX)
            AgentRole.SENTINEL -> listOf(AgentCapability.POLICY_AUDIT, AgentCapability.IPC_BROADCAST, AgentCapability.WORLD_BUILD)
        }
        return AgentManifest(
            agentId = id,
            codename = codename,
            role = role,
            lifecycle = AgentLifecycleState.RUNNING,
            position = Vec3(x, 0.6f, z),
            targetPosition = Vec3((x + 1.2f).coerceAtMost(gridSize - 1.2f), 0.6f, (z + 0.8f).coerceAtMost(gridSize - 1.2f)),
            facingDeg = rng.nextFloat() * 360f,
            energy = 86f,
            tokenBudget = 12_000,
            tokensUsed = rng.nextInt(420, 1800),
            latencyBudgetMs = 4500,
            capabilities = caps,
            workingMemory = memory,
            currentTask = "Monitoring sector",
            version = 1
        )
    }

    private fun nextId(prefix: String): String {
        seqId += 1
        return "$prefix-$seqId"
    }

    private fun formatSigned(value: Float): String {
        val rounded = max(-99f, min(99f, value))
        return if (rounded >= 0f) "+${"%.1f".format(rounded)}" else "%.1f".format(rounded)
    }
}

package com.example.data

import com.example.model.AgentCapability
import com.example.model.AgentGenome
import com.example.model.AgentLifecycleState
import com.example.model.AgentManifest
import com.example.model.AgentRole
import com.example.model.AmendmentProposal
import com.example.model.BindingRuleSet
import com.example.model.EcosystemMetrics
import com.example.model.EcosystemRule
import com.example.model.EvolutionEpochRecord
import com.example.model.LineageBirthEvent
import com.example.model.LoopPolarity
import com.example.model.MeridianNode
import com.example.model.MeridianNodeId
import com.example.model.MeridianState
import com.example.model.MessageChannel
import com.example.model.MessageIntent
import com.example.model.MutationStatus
import com.example.model.MutationType
import com.example.model.SpatialMessage
import com.example.model.StructureType
import com.example.model.TileBiome
import com.example.model.Vec3
import com.example.model.WorldMutationEvent
import com.example.model.WorldState
import com.example.model.WorldStructure
import com.example.model.WorldTile
import org.json.JSONArray
import org.json.JSONObject

object WorldStateCodec {

    fun encode(state: WorldState): String {
        val root = JSONObject()
        root.put("worldId", state.worldId)
        root.put("gridSize", state.gridSize)
        root.put("tick", state.tick)

        root.put("metrics", JSONObject().apply {
            put("healthIndex", state.metrics.healthIndex.toDouble())
            put("solarEnergy", state.metrics.solarEnergy.toDouble())
            put("biomass", state.metrics.biomass.toDouble())
            put("climateStability", state.metrics.climateStability.toDouble())
            put("entropy", state.metrics.entropy.toDouble())
            put("activeIpcRate", state.metrics.activeIpcRate.toDouble())
        })

        val tilesArr = JSONArray()
        state.tiles.forEach { t ->
            tilesArr.put(JSONObject().apply {
                put("gx", t.gx)
                put("gz", t.gz)
                put("el", t.elevation.toDouble())
                put("b", t.biome.name)
                put("f", t.fertility.toDouble())
                put("e", t.energyDeposit.toDouble())
                put("fl", t.floraDensity.toDouble())
                put("v", t.version)
            })
        }
        root.put("tiles", tilesArr)

        val structArr = JSONArray()
        state.structures.forEach { s ->
            structArr.put(JSONObject().apply {
                put("id", s.structureId)
                put("type", s.type.name)
                put("gx", s.gx)
                put("gz", s.gz)
                put("owner", s.ownerAgentId)
                put("lvl", s.level)
                put("int", s.integrity.toDouble())
                put("v", s.version)
                put("ct", s.createdTick)
            })
        }
        root.put("structures", structArr)

        val agentsArr = JSONArray()
        state.agents.forEach { a ->
            agentsArr.put(encodeAgent(a))
        }
        root.put("agents", agentsArr)

        val rulesArr = JSONArray()
        state.rules.forEach { r ->
            rulesArr.put(encodeRule(r))
        }
        root.put("rules", rulesArr)

        val msgArr = JSONArray()
        state.recentMessages.take(18).forEach { m ->
            msgArr.put(encodeMessage(m))
        }
        root.put("messages", msgArr)

        val mutArr = JSONArray()
        state.recentMutations.take(18).forEach { m ->
            mutArr.put(encodeMutation(m))
        }
        root.put("mutations", mutArr)

        root.put("energyHistory", JSONArray(state.energyHistory.map { it.toDouble() }))
        root.put("biomassHistory", JSONArray(state.biomassHistory.map { it.toDouble() }))
        root.put("healthHistory", JSONArray(state.healthHistory.map { it.toDouble() }))
        root.put("entropyHistory", JSONArray(state.entropyHistory.map { it.toDouble() }))
        root.put("anomalies", JSONArray(state.anomalies))
        root.put("epoch", state.epoch)
        root.put("lastLedgerHeadHash", state.lastLedgerHeadHash)
        root.put("meridian", encodeMeridian(state.meridian))
        root.put("bindingRules", encodeBindingRules(state.bindingRules))
        root.put("amendments", JSONArray().apply { state.amendments.forEach { put(encodeAmendment(it)) } })
        root.put("lineageBirths", JSONArray().apply { state.lineageBirths.forEach { put(encodeBirth(it)) } })
        root.put("epochHistory", JSONArray().apply { state.epochHistory.forEach { put(encodeEpochRecord(it)) } })

        return root.toString()
    }

    fun decode(rawJson: String): WorldState {
        val root = JSONObject(rawJson)
        val mObj = root.getJSONObject("metrics")
        val metrics = EcosystemMetrics(
            healthIndex = mObj.optDouble("healthIndex", 70.0).toFloat(),
            solarEnergy = mObj.optDouble("solarEnergy", 70.0).toFloat(),
            biomass = mObj.optDouble("biomass", 65.0).toFloat(),
            climateStability = mObj.optDouble("climateStability", 75.0).toFloat(),
            entropy = mObj.optDouble("entropy", 20.0).toFloat(),
            activeIpcRate = mObj.optDouble("activeIpcRate", 2.0).toFloat()
        )

        val tilesArr = root.getJSONArray("tiles")
        val tiles = List(tilesArr.length()) { i ->
            val o = tilesArr.getJSONObject(i)
            WorldTile(
                gx = o.getInt("gx"),
                gz = o.getInt("gz"),
                elevation = o.getDouble("el").toFloat(),
                biome = runCatching { TileBiome.valueOf(o.getString("b")) }.getOrDefault(TileBiome.BASALT),
                fertility = o.getDouble("f").toFloat(),
                energyDeposit = o.getDouble("e").toFloat(),
                floraDensity = o.getDouble("fl").toFloat(),
                version = o.optInt("v", 1)
            )
        }

        val structArr = root.getJSONArray("structures")
        val structures = List(structArr.length()) { i ->
            val o = structArr.getJSONObject(i)
            WorldStructure(
                structureId = o.getString("id"),
                type = runCatching { StructureType.valueOf(o.getString("type")) }.getOrDefault(StructureType.SOLAR_SPIRE),
                gx = o.getInt("gx"),
                gz = o.getInt("gz"),
                ownerAgentId = o.getString("owner"),
                level = o.optInt("lvl", 1),
                integrity = o.optDouble("int", 100.0).toFloat(),
                version = o.optInt("v", 1),
                createdTick = o.optLong("ct", 0L)
            )
        }

        val agentsArr = root.getJSONArray("agents")
        val agents = List(agentsArr.length()) { i ->
            decodeAgent(agentsArr.getJSONObject(i))
        }

        val rulesArr = root.getJSONArray("rules")
        val rules = List(rulesArr.length()) { i ->
            decodeRule(rulesArr.getJSONObject(i))
        }

        val msgArr = root.optJSONArray("messages") ?: JSONArray()
        val messages = List(msgArr.length()) { i ->
            decodeMessage(msgArr.getJSONObject(i))
        }

        val mutArr = root.optJSONArray("mutations") ?: JSONArray()
        val mutations = List(mutArr.length()) { i ->
            decodeMutation(mutArr.getJSONObject(i))
        }

        return WorldState(
            worldId = root.optString("worldId", "agentos-sector-01"),
            gridSize = root.optInt("gridSize", 10),
            tick = root.optLong("tick", 0L),
            tiles = tiles,
            structures = structures,
            agents = agents,
            rules = rules,
            metrics = metrics,
            recentMessages = messages,
            recentMutations = mutations,
            energyHistory = root.optFloatList("energyHistory"),
            biomassHistory = root.optFloatList("biomassHistory"),
            healthHistory = root.optFloatList("healthHistory"),
            entropyHistory = root.optFloatList("entropyHistory"),
            anomalies = root.optStringList("anomalies"),
            meridian = root.optJSONObject("meridian")?.let(::decodeMeridian) ?: MeridianState(),
            epoch = root.optInt("epoch", 1),
            bindingRules = root.optJSONObject("bindingRules")?.let(::decodeBindingRules) ?: BindingRuleSet(),
            amendments = root.optJSONArray("amendments")?.let { arr ->
                List(arr.length()) { decodeAmendment(arr.getJSONObject(it)) }
            } ?: emptyList(),
            lineageBirths = root.optJSONArray("lineageBirths")?.let { arr ->
                List(arr.length()) { decodeBirth(arr.getJSONObject(it)) }
            } ?: emptyList(),
            epochHistory = root.optJSONArray("epochHistory")?.let { arr ->
                List(arr.length()) { decodeEpochRecord(arr.getJSONObject(it)) }
            } ?: emptyList(),
            lastLedgerHeadHash = root.optString("lastLedgerHeadHash", "0000000000000000")
        )
    }

    fun formatAgentManifestJson(agent: AgentManifest): String = encodeAgent(agent).toString(2)

    fun formatSpatialMessageJson(msg: SpatialMessage): String = encodeMessage(msg).toString(2)

    fun formatWorldMutationJson(mut: WorldMutationEvent): String = encodeMutation(mut).toString(2)

    fun formatEcosystemRuleJson(rule: EcosystemRule): String = encodeRule(rule).toString(2)

    private fun encodeAgent(a: AgentManifest): JSONObject = JSONObject().apply {
        put("agentId", a.agentId)
        put("codename", a.codename)
        put("role", a.role.name)
        put("lifecycle", a.lifecycle.name)
        put("position", encodeVec(a.position))
        put("targetPosition", encodeVec(a.targetPosition))
        put("facingDeg", a.facingDeg.toDouble())
        put("energy", a.energy.toDouble())
        put("tokenBudget", a.tokenBudget)
        put("tokensUsed", a.tokensUsed)
        put("latencyBudgetMs", a.latencyBudgetMs)
        put("capabilities", JSONArray(a.capabilities.map { it.scope }))
        put("workingMemory", a.workingMemory)
        put("currentTask", a.currentTask)
        put("version", a.version)
        put("aiDrivenCount", a.aiDrivenCount)
        put("meridianTenths", a.meridianTenths)
        put("refusingChanneling", a.refusingChanneling)
        put("genome", encodeGenome(a.genome))
    }

    private fun decodeAgent(o: JSONObject): AgentManifest {
        val capsArr = o.optJSONArray("capabilities") ?: JSONArray()
        val caps = (0 until capsArr.length()).mapNotNull { idx ->
            val scope = capsArr.optString(idx)
            AgentCapability.entries.firstOrNull { it.scope == scope }
        }
        return AgentManifest(
            agentId = o.getString("agentId"),
            codename = o.getString("codename"),
            role = runCatching { AgentRole.valueOf(o.getString("role")) }.getOrDefault(AgentRole.ARCHITECT),
            lifecycle = runCatching { AgentLifecycleState.valueOf(o.getString("lifecycle")) }.getOrDefault(AgentLifecycleState.RUNNING),
            position = decodeVec(o.getJSONObject("position")),
            targetPosition = decodeVec(o.getJSONObject("targetPosition")),
            facingDeg = o.optDouble("facingDeg", 0.0).toFloat(),
            energy = o.optDouble("energy", 80.0).toFloat(),
            tokenBudget = o.optInt("tokenBudget", 8000),
            tokensUsed = o.optInt("tokensUsed", 0),
            latencyBudgetMs = o.optInt("latencyBudgetMs", 4500),
            capabilities = caps,
            workingMemory = o.optString("workingMemory", ""),
            currentTask = o.optString("currentTask", "Idle"),
            version = o.optInt("version", 1),
            aiDrivenCount = o.optInt("aiDrivenCount", 0),
            meridianTenths = o.optInt("meridianTenths", 1000),
            refusingChanneling = o.optBoolean("refusingChanneling", false),
            genome = o.optJSONObject("genome")?.let(::decodeGenome) ?: AgentGenome()
        )
    }

    private fun encodeRule(r: EcosystemRule): JSONObject = JSONObject().apply {
        put("ruleId", r.ruleId)
        put("name", r.name)
        put("description", r.description)
        put("triggerMetric", r.triggerMetric)
        put("threshold", r.threshold.toDouble())
        put("coefficient", r.coefficient.toDouble())
        put("minCoeff", r.minCoeff.toDouble())
        put("maxCoeff", r.maxCoeff.toDouble())
        put("enabled", r.enabled)
        put("polarity", r.polarity.name)
        put("formula", r.formula)
        put("lastEvaluatedOutput", r.lastEvaluatedOutput.toDouble())
    }

    private fun decodeRule(o: JSONObject): EcosystemRule = EcosystemRule(
        ruleId = o.getString("ruleId"),
        name = o.getString("name"),
        description = o.optString("description", ""),
        triggerMetric = o.optString("triggerMetric", "healthIndex"),
        threshold = o.optDouble("threshold", 50.0).toFloat(),
        coefficient = o.optDouble("coefficient", 1.0).toFloat(),
        minCoeff = o.optDouble("minCoeff", 0.1).toFloat(),
        maxCoeff = o.optDouble("maxCoeff", 2.5).toFloat(),
        enabled = o.optBoolean("enabled", true),
        polarity = runCatching { LoopPolarity.valueOf(o.optString("polarity")) }.getOrDefault(LoopPolarity.STABILIZING),
        formula = o.optString("formula", ""),
        lastEvaluatedOutput = o.optDouble("lastEvaluatedOutput", 0.0).toFloat()
    )

    private fun encodeMessage(m: SpatialMessage): JSONObject = JSONObject().apply {
        put("messageId", m.messageId)
        put("tick", m.tick)
        put("senderId", m.senderId)
        put("senderCodename", m.senderCodename)
        put("recipientId", m.recipientId ?: JSONObject.NULL)
        put("channel", m.channel.name)
        put("origin", encodeVec(m.origin))
        put("radius", m.radius.toDouble())
        put("intent", m.intent.name)
        put("payload", m.payload)
        put("ttlTicks", m.ttlTicks)
        put("sourceIsGemini", m.sourceIsGemini)
    }

    private fun decodeMessage(o: JSONObject): SpatialMessage = SpatialMessage(
        messageId = o.getString("messageId"),
        tick = o.optLong("tick", 0L),
        senderId = o.getString("senderId"),
        senderCodename = o.optString("senderCodename", o.getString("senderId")),
        recipientId = if (o.isNull("recipientId")) null else o.optString("recipientId"),
        channel = runCatching { MessageChannel.valueOf(o.getString("channel")) }.getOrDefault(MessageChannel.PROXIMITY),
        origin = decodeVec(o.getJSONObject("origin")),
        radius = o.optDouble("radius", 3.5).toFloat(),
        intent = runCatching { MessageIntent.valueOf(o.getString("intent")) }.getOrDefault(MessageIntent.HEARTBEAT),
        payload = o.optString("payload", ""),
        ttlTicks = o.optInt("ttlTicks", 12),
        sourceIsGemini = o.optBoolean("sourceIsGemini", false)
    )

    private fun encodeMutation(m: WorldMutationEvent): JSONObject = JSONObject().apply {
        put("eventId", m.eventId)
        put("tick", m.tick)
        put("actorAgentId", m.actorAgentId)
        put("expectedVersion", m.expectedVersion)
        put("mutationType", m.mutationType.name)
        put("targetGx", m.targetGx)
        put("targetGz", m.targetGz)
        put("structureType", m.structureType?.name ?: JSONObject.NULL)
        put("ecologicalDelta", m.ecologicalDelta)
        put("status", m.status.name)
        put("note", m.note)
    }

    private fun decodeMutation(o: JSONObject): WorldMutationEvent = WorldMutationEvent(
        eventId = o.getString("eventId"),
        tick = o.optLong("tick", 0L),
        actorAgentId = o.getString("actorAgentId"),
        expectedVersion = o.optInt("expectedVersion", 1),
        mutationType = runCatching { MutationType.valueOf(o.getString("mutationType")) }.getOrDefault(MutationType.HARVEST),
        targetGx = o.optInt("targetGx", 0),
        targetGz = o.optInt("targetGz", 0),
        structureType = if (o.isNull("structureType")) null else runCatching {
            StructureType.valueOf(o.getString("structureType"))
        }.getOrNull(),
        ecologicalDelta = o.optString("ecologicalDelta", ""),
        status = runCatching { MutationStatus.valueOf(o.getString("status")) }.getOrDefault(MutationStatus.COMMITTED),
        note = o.optString("note", "")
    )

    private fun encodeVec(v: Vec3): JSONObject = JSONObject().apply {
        put("x", v.x.toDouble())
        put("y", v.y.toDouble())
        put("z", v.z.toDouble())
    }

    private fun decodeVec(o: JSONObject): Vec3 = Vec3(
        x = o.optDouble("x", 0.0).toFloat(),
        y = o.optDouble("y", 0.0).toFloat(),
        z = o.optDouble("z", 0.0).toFloat()
    )

    private fun encodeGenome(g: AgentGenome): JSONObject = JSONObject().apply {
        put("coop", g.cooperationEighths)
        put("expl", g.explorationEighths)
        put("care", g.careEighths)
        put("risk", g.riskEighths)
        put("chan", g.channelingWillingnessEighths)
        put("extr", g.extractionEighths)
        put("dom", g.dominanceEighths)
        put("gen", g.generation)
        put("pa", g.parentAId ?: JSONObject.NULL)
        put("pb", g.parentBId ?: JSONObject.NULL)
        put("fit", g.attestedFitness)
        put("mut", g.mutationCount)
    }

    private fun decodeGenome(o: JSONObject): AgentGenome = AgentGenome(
        cooperationEighths = o.optInt("coop", 5),
        explorationEighths = o.optInt("expl", 5),
        careEighths = o.optInt("care", 5),
        riskEighths = o.optInt("risk", 3),
        channelingWillingnessEighths = o.optInt("chan", 5),
        extractionEighths = o.optInt("extr", 2),
        dominanceEighths = o.optInt("dom", 2),
        generation = o.optInt("gen", 1),
        parentAId = if (o.isNull("pa")) null else o.optString("pa"),
        parentBId = if (o.isNull("pb")) null else o.optString("pb"),
        attestedFitness = o.optInt("fit", 50),
        mutationCount = o.optInt("mut", 0)
    )

    private fun encodeMeridian(m: MeridianState): JSONObject = JSONObject().apply {
        put("pool", m.poolTenths)
        put("escrow", m.escrowTenths)
        put("research", m.researchProgress)
        put("maintTotal", m.maintenanceVisitsTotal)
        put("heat", m.heatDissipatedTenths)
        put("floorDraws", m.floorPaymentsCount)
        put("residual", m.lastResidualTenths)
        put("effNum", m.lastEfficiencyNumerator)
        put("effDen", m.lastEfficiencyDenominator)
        put("nodes", JSONArray().apply {
            m.nodes.forEach { n ->
                put(JSONObject().apply {
                    put("id", n.nodeId.name)
                    put("cond", n.condition)
                    put("visits", n.maintenanceVisits)
                    put("heat", n.storedHeatTenths)
                    put("lastTick", n.lastMaintainedTick)
                })
            }
        })
    }

    private fun decodeMeridian(o: JSONObject): MeridianState {
        val nodesArr = o.optJSONArray("nodes")
        val nodes = if (nodesArr != null && nodesArr.length() > 0) {
            List(nodesArr.length()) { i ->
                val n = nodesArr.getJSONObject(i)
                MeridianNode(
                    nodeId = runCatching { MeridianNodeId.valueOf(n.getString("id")) }.getOrDefault(MeridianNodeId.COMMONS),
                    condition = n.optInt("cond", 100),
                    maintenanceVisits = n.optInt("visits", 1),
                    storedHeatTenths = n.optInt("heat", 0),
                    lastMaintainedTick = n.optLong("lastTick", 0L)
                )
            }
        } else {
            MeridianNodeId.entries.map { MeridianNode(it) }
        }
        return MeridianState(
            poolTenths = o.optInt("pool", 8000),
            escrowTenths = o.optInt("escrow", 0),
            researchProgress = o.optInt("research", 10),
            maintenanceVisitsTotal = o.optInt("maintTotal", 5),
            heatDissipatedTenths = o.optInt("heat", 0),
            floorPaymentsCount = o.optInt("floorDraws", 0),
            lastResidualTenths = o.optInt("residual", 0),
            lastEfficiencyNumerator = o.optInt("effNum", 161),
            lastEfficiencyDenominator = o.optInt("effDen", 200),
            nodes = nodes
        )
    }

    private fun encodeBindingRules(r: BindingRuleSet): JSONObject = JSONObject().apply {
        put("tickEnf", r.tickEnforcement)
        put("repro", r.reproductionEnabled)
        put("stepEighths", r.evolutionStepBoundEighths)
        put("collective", r.collectiveTraitVoteRequired)
    }

    private fun decodeBindingRules(o: JSONObject): BindingRuleSet = BindingRuleSet(
        tickEnforcement = o.optBoolean("tickEnf", true),
        reproductionEnabled = o.optBoolean("repro", true),
        evolutionStepBoundEighths = o.optInt("stepEighths", 1),
        collectiveTraitVoteRequired = o.optBoolean("collective", true)
    )

    private fun encodeAmendment(a: AmendmentProposal): JSONObject = JSONObject().apply {
        put("id", a.proposalId)
        put("ruleKey", a.ruleKey)
        put("title", a.title)
        put("desc", a.description)
        put("by", a.proposedBy)
        put("tick", a.proposedTick)
        put("yes", a.yesVotes)
        put("no", a.noVotes)
        put("abs", a.abstainVotes)
        put("elig", a.eligibleVoters)
        put("quorum", a.quorumMet)
        put("passed", a.passed)
        put("status", a.status)
    }

    private fun decodeAmendment(o: JSONObject): AmendmentProposal = AmendmentProposal(
        proposalId = o.getString("id"),
        ruleKey = o.optString("ruleKey", "tick_enforcement"),
        title = o.optString("title", ""),
        description = o.optString("desc", ""),
        proposedBy = o.optString("by", ""),
        proposedTick = o.optLong("tick", 0L),
        yesVotes = o.optInt("yes", 0),
        noVotes = o.optInt("no", 0),
        abstainVotes = o.optInt("abs", 0),
        eligibleVoters = o.optInt("elig", 0),
        quorumMet = o.optBoolean("quorum", false),
        passed = o.optBoolean("passed", false),
        status = o.optString("status", "RECORDED")
    )

    private fun encodeBirth(b: LineageBirthEvent): JSONObject = JSONObject().apply {
        put("cid", b.childAgentId)
        put("ccode", b.childCodename)
        put("pa", b.parentAId)
        put("pb", b.parentBId)
        put("tick", b.tick)
        put("escrow", b.escrowFundedTenths)
        put("gen", b.generation)
    }

    private fun decodeBirth(o: JSONObject): LineageBirthEvent = LineageBirthEvent(
        childAgentId = o.getString("cid"),
        childCodename = o.optString("ccode", ""),
        parentAId = o.optString("pa", ""),
        parentBId = o.optString("pb", ""),
        tick = o.optLong("tick", 0L),
        escrowFundedTenths = o.optInt("escrow", 0),
        generation = o.optInt("gen", 2)
    )

    private fun encodeEpochRecord(e: EvolutionEpochRecord): JSONObject = JSONObject().apply {
        put("epoch", e.epoch)
        put("s", e.startTick)
        put("e", e.endTick)
        put("sum", e.summary)
        put("agt", e.mutatedAgentCodename)
        put("trait", e.traitName)
        put("delta", e.deltaLabel)
        put("birth", e.birthOccurred)
    }

    private fun decodeEpochRecord(o: JSONObject): EvolutionEpochRecord = EvolutionEpochRecord(
        epoch = o.optInt("epoch", 1),
        startTick = o.optLong("s", 0L),
        endTick = o.optLong("e", 60L),
        summary = o.optString("sum", ""),
        mutatedAgentCodename = o.optString("agt", ""),
        traitName = o.optString("trait", ""),
        deltaLabel = o.optString("delta", ""),
        birthOccurred = o.optBoolean("birth", false)
    )

    private fun JSONObject.optFloatList(key: String): List<Float> {
        val arr = optJSONArray(key) ?: return emptyList()
        return List(arr.length()) { i -> arr.optDouble(i, 0.0).toFloat() }
    }

    private fun JSONObject.optStringList(key: String): List<String> {
        val arr = optJSONArray(key) ?: return emptyList()
        return List(arr.length()) { i -> arr.optString(i, "") }
    }
}

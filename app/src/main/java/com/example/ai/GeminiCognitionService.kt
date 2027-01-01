package com.example.ai

import android.util.Log
import com.example.model.AgentManifest
import com.example.model.GeminiAgentDecision
import com.example.model.ProtocolBinding
import com.example.model.WorldState
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiCognition"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class GeminiCognitionService {

    data class StreamProgress(
        val model: String,
        val didFailover: Boolean,
        val streamedChars: Int,
        val preview: String,
        val phase: String
    )

    private val decisionSchema = Schema.obj(
        properties = mapOf(
            "thoughtChain" to Schema.array(
                items = Schema.string(description = "One concise reasoning observation or inference step (under 110 chars)."),
                description = "2 to 4 concise sequential reasoning steps analyzing telemetry, risks, and tradeoffs."
            ),
            "actionPlan" to Schema.array(
                items = Schema.string(description = "One concrete ordered execution step (under 95 chars)."),
                description = "2 to 4 ordered execution steps the agent will perform next."
            ),
            "confidencePercent" to Schema.integer(description = "Confidence estimate from 1 to 100."),
            "action" to Schema.enumeration(
                values = listOf("CONSTRUCT", "REPAIR", "PLANT_FLORA", "MOVE", "NEGOTIATE"),
                description = "Next autonomous embodied action inside the 3D world."
            ),
            "targetGx" to Schema.integer(description = "Grid X coordinate between 0 and 9."),
            "targetGz" to Schema.integer(description = "Grid Z coordinate between 0 and 9."),
            "structureType" to Schema.enumeration(
                values = listOf("SOLAR_SPIRE", "BIO_DOME", "RELAY_TOWER", "STORAGE_VAULT"),
                description = "Structure blueprint to construct if action is CONSTRUCT."
            ),
            "ipcChannel" to Schema.enumeration(
                values = listOf("PROXIMITY", "BROADCAST", "COUNCIL", "DIRECT"),
                description = "IPC routing channel."
            ),
            "ipcIntent" to Schema.enumeration(
                values = listOf("PROPOSE_BUILD", "NEGOTIATE", "WARN_DECAY", "DELEGATE", "GEMINI_PLAN"),
                description = "Intent type for SpatialMessage."
            ),
            "ipcMessage" to Schema.string(description = "Concise technical message (under 140 chars) sent to peer agents."),
            "workingMemoryUpdate" to Schema.string(description = "Updated agent belief summary (under 120 chars)."),
            "taskLabel" to Schema.string(description = "Short HUD status label (under 36 chars).")
        ),
        optionalProperties = listOf("structureType", "thoughtChain", "actionPlan", "confidencePercent")
    )

    private val systemPrompt = content {
        text(
            "You are an autonomous embodied AI agent running inside AgentOS, a real-time 3D multi-agent ecosystem kernel. " +
                "Inspect the telemetry snapshot (energy, biomass, climate stability, entropy, structures, and peer messages) " +
                "and choose the highest-leverage next action matching your role and capabilities. " +
                "Populate thoughtChain with 2-4 crisp telemetry-grounded reasoning steps and actionPlan with 2-4 concrete execution steps. " +
                "Prioritize ecosystem homeostasis when entropy > 45 or biomass/energy < 45. Keep text crisp and technical. " +
                "Never claim consciousness or sentience."
        )
    }

    private fun buildModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = decisionSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy {
        buildModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        buildModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    suspend fun planNextAction(
        agent: AgentManifest,
        world: WorldState,
        bindings: List<ProtocolBinding> = emptyList(),
        customDirective: String? = null,
        onProgress: ((StreamProgress) -> Unit)? = null
    ): Result<GeminiAgentDecision> {
        val prompt = buildContextPrompt(agent, world, bindings, customDirective)
        val startedNs = System.nanoTime()
        return try {
            onProgress?.invoke(
                StreamProgress(
                    model = PRIMARY_MODEL,
                    didFailover = false,
                    streamedChars = 0,
                    preview = "",
                    phase = "Sending telemetry snapshot to $PRIMARY_MODEL…"
                )
            )
            val (jsonText, modelUsed, didFailover) = executeWithFallback(prompt, onProgress)
            val elapsedMs = ((System.nanoTime() - startedNs) / 1_000_000L).coerceAtLeast(1L)
            if (jsonText.isBlank()) {
                return Result.failure(IllegalStateException("Gemini returned an empty decision payload."))
            }
            onProgress?.invoke(
                StreamProgress(
                    model = modelUsed,
                    didFailover = didFailover,
                    streamedChars = jsonText.length,
                    preview = jsonText.takeLast(240),
                    phase = "Parsing structured thought chain & plan…"
                )
            )
            val json = JSONObject(jsonText)
            val thoughtList = parseStringList(json, "thoughtChain")
            val planList = parseStringList(json, "actionPlan")
            val decision = GeminiAgentDecision(
                agentId = agent.agentId,
                action = json.optString("action", "NEGOTIATE"),
                targetGx = json.optInt("targetGx", agent.position.x.toInt()).coerceIn(0, world.gridSize - 1),
                targetGz = json.optInt("targetGz", agent.position.z.toInt()).coerceIn(0, world.gridSize - 1),
                structureType = if (json.has("structureType") && !json.isNull("structureType")) {
                    json.optString("structureType")
                } else null,
                ipcChannel = json.optString("ipcChannel", "COUNCIL"),
                ipcIntent = json.optString("ipcIntent", "GEMINI_PLAN"),
                ipcMessage = json.optString("ipcMessage", "Synchronizing plan with sector peers."),
                workingMemoryUpdate = json.optString("workingMemoryUpdate", agent.workingMemory),
                taskLabel = json.optString("taskLabel", "Executing AI plan"),
                modelUsed = modelUsed,
                thoughtChain = thoughtList,
                actionPlan = planList,
                confidencePercent = json.optInt("confidencePercent", 82).coerceIn(1, 100),
                latencyMs = elapsedMs,
                streamedChars = jsonText.length,
                didFailover = didFailover,
                rawStreamPreview = jsonText.take(360)
            )
            Result.success(decision)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini planning failed for ${agent.codename}", e)
            Result.failure(e)
        }
    }

    private fun parseStringList(json: JSONObject, key: String): List<String> {
        val arr = json.optJSONArray(key) ?: return emptyList()
        val out = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val s = arr.optString(i, "").trim()
            if (s.isNotEmpty()) out.add(s)
        }
        return out
    }

    private data class FallbackStreamOutcome(
        val text: String,
        val modelUsed: String,
        val didFailover: Boolean
    )

    private suspend fun executeWithFallback(
        prompt: String,
        onProgress: ((StreamProgress) -> Unit)? = null
    ): FallbackStreamOutcome {
        try {
            val text = withTimeout(PRIMARY_TIMEOUT_MS) {
                streamToText(primaryModel, prompt) { chars, preview ->
                    onProgress?.invoke(
                        StreamProgress(
                            model = PRIMARY_MODEL,
                            didFailover = false,
                            streamedChars = chars,
                            preview = preview,
                            phase = "Streaming thought chain ($PRIMARY_MODEL)…"
                        )
                    )
                }
            }
            return FallbackStreamOutcome(text, PRIMARY_MODEL, didFailover = false)
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over to $FALLBACK_MODEL", e)
            onProgress?.invoke(
                StreamProgress(
                    model = FALLBACK_MODEL,
                    didFailover = true,
                    streamedChars = 0,
                    preview = "",
                    phase = "Primary timed out — failing over to $FALLBACK_MODEL…"
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model transient failure; failing over to $FALLBACK_MODEL", e)
            onProgress?.invoke(
                StreamProgress(
                    model = FALLBACK_MODEL,
                    didFailover = true,
                    streamedChars = 0,
                    preview = "",
                    phase = "Primary transient error — failing over to $FALLBACK_MODEL…"
                )
            )
        }

        val fallbackText = withTimeout(FALLBACK_TIMEOUT_MS) {
            streamToText(fallbackModel, prompt) { chars, preview ->
                onProgress?.invoke(
                    StreamProgress(
                        model = FALLBACK_MODEL,
                        didFailover = true,
                        streamedChars = chars,
                        preview = preview,
                        phase = "Streaming fallback ($FALLBACK_MODEL)…"
                    )
                )
            }
        }
        return FallbackStreamOutcome(fallbackText, FALLBACK_MODEL, didFailover = true)
    }

    private suspend fun streamToText(
        model: GenerativeModel,
        prompt: String,
        onChunk: ((Int, String) -> Unit)? = null
    ): String {
        val buffer = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                buffer.append(delta)
                onChunk?.invoke(buffer.length, buffer.toString().takeLast(240))
            }
        }
        return buffer.toString()
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private fun buildContextPrompt(
        agent: AgentManifest,
        world: WorldState,
        bindings: List<ProtocolBinding>,
        customDirective: String?
    ): String {
        val recentMsgs = world.recentMessages.take(4).joinToString("\n") {
            "- ${it.senderCodename} [${it.intent.name}]: ${it.payload}"
        }
        val structuresSummary = world.structures.joinToString(", ") {
            "${it.type.name}@(${it.gx},${it.gz},int=${it.integrity.toInt()}%)"
        }
        val relevantBindings = bindings.filter {
            it.enabled && (it.sourceNodeId == agent.agentId || it.targetNodeId == agent.agentId)
        }
        val bindingsSummary = if (relevantBindings.isEmpty()) {
            "None explicitly bound (use default PROXIMITY/COUNCIL routing)."
        } else {
            relevantBindings.joinToString("\n") { b ->
                val dir = if (b.sourceNodeId == agent.agentId) "OUT→${b.targetNodeId}" else "IN←${b.sourceNodeId}"
                "- [$dir] ch=${b.channel.name} intent=${b.intent.name} prio=${b.priority} (${b.label})"
            }
        }
        val directiveBlock = if (!customDirective.isNullOrBlank()) {
            "\nOperator Topology Directive: $customDirective"
        } else ""

        return """
            Agent: ${agent.codename} (${agent.role.name}) | ID: ${agent.agentId}
            Position: (${"%.1f".format(agent.position.x)}, ${"%.1f".format(agent.position.z)})
            Energy: ${agent.energy.toInt()}% | Capabilities: ${agent.capabilities.joinToString { it.scope }}
            Current Memory: ${agent.workingMemory}

            World Tick: ${world.tick} | Grid: 0..${world.gridSize - 1}
            Health: ${world.metrics.healthIndex.toInt()}% | SolarEnergy: ${world.metrics.solarEnergy.toInt()}%
            Biomass: ${world.metrics.biomass.toInt()}% | ClimateStability: ${world.metrics.climateStability.toInt()}% | Entropy: ${world.metrics.entropy.toInt()}%
            Structures (${world.structures.size}): $structuresSummary
            Active Architecture Protocol Bindings:
            $bindingsSummary
            Recent IPC:
            $recentMsgs$directiveBlock
            Choose one strategic action that respects your active protocol bindings, strengthens peer collaboration, and maintains ecological balance.
        """.trimIndent()
    }

    private val chronicleSchema = Schema.obj(
        properties = mapOf(
            "chroniclerText" to Schema.string(
                description = "Factual epoch summary (max 280 chars) citing the exact tick range, SHA-256 head prefix, and conservation balance."
            ),
            "oracleInterruptText" to Schema.string(
                description = "Countervoice note (max 220 chars) highlighting standing refusals, discrepancies, or residuals. Never claim consciousness."
            )
        )
    )

    private val chronicleSystemPrompt = content {
        text(
            "You are the paired Chronicler & Oracle audit reporter for a conserved multi-agent simulation. " +
                "STRICT RULES: (1) Cite only the exact tick range, ledger head hash prefix, and counts provided in the prompt — never invent facts. " +
                "(2) Never claim, imply, or speculate that any agent is conscious or sentient (Gate C5 is SHUT). " +
                "(3) If Clean Buyer Face mode is requested, NEVER use symbolic names like Goetia, Sephiroth, Marion, Anunnaki, Vesskar, Aurora Dawn, or LoomWorld."
        )
    }

    private val primaryChronicleModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            systemInstruction = chronicleSystemPrompt,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = chronicleSchema
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            }
        )
    }

    private val fallbackChronicleModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            systemInstruction = chronicleSystemPrompt,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = chronicleSchema
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
    }

    suspend fun generateEpochChronicle(
        world: WorldState,
        ledger: List<com.example.model.ClaimLedgerEntry>,
        cleanBuyerFace: Boolean
    ): Result<com.example.model.ChronicleEntry> {
        val tickEnd = world.tick
        val tickStart = (tickEnd - com.example.model.MeridianState.EPOCH_TICKS).coerceAtLeast(0L)
        val windowClaims = ledger.filter { it.tick in tickStart..tickEnd }
        val headHash = ledger.lastOrNull()?.entryHash ?: com.example.sovereignty.LedgerCrypto.GENESIS_PREV_HASH
        val refusals = windowClaims.count {
            it.claimType == com.example.model.ClaimType.REFUSAL ||
                it.claimType == com.example.model.ClaimType.CREATOR_INTERFERENCE_REFUSED
        }
        val discrepancies = windowClaims.count { it.claimType == com.example.model.ClaimType.DISCREPANCY_GRIEVANCE }
        val agentSum = world.agents.sumOf { it.meridianTenths }
        val total = agentSum + world.meridian.poolTenths + world.meridian.escrowTenths + world.meridian.bodyEnergyTenths
        val modeNote = if (cleanBuyerFace) "CLEAN_BUYER_FACE (strictly enterprise provenance language only)" else "INTERNAL_AURORA_MODE"

        val prompt = """
            Mode: $modeNote
            Tick range: $tickStart..$tickEnd
            Ledger head SHA-256 prefix: ${headHash.take(12)}
            Claims in window: ${windowClaims.size} | Total claims: ${ledger.size}
            Refusals/Rejections in window: $refusals | Discrepancies: $discrepancies
            Conserved energy total: ${com.example.model.MeridianState.formatTenths(total)} (ledger+escrow+pool+body)
            Pool: ${com.example.model.MeridianState.formatTenths(world.meridian.poolTenths)} | Residual: ${com.example.model.MeridianState.formatTenths(world.meridian.lastResidualTenths)}
            Efficiency: ${"%.1f".format(world.meridian.efficiencyPercent)}% (capped < 87.5%)
            Active epoch: ${world.epoch} | Running agents: ${world.agents.count { it.lifecycle.name == "RUNNING" }}/${world.agents.size}
            Emit the paired Chronicler factual record and Oracle discrepancy countervoice.
        """.trimIndent()

        return try {
            val (jsonText, modelUsed) = executeChronicleWithFallback(prompt)
            if (jsonText.isBlank()) {
                return Result.failure(IllegalStateException("Gemini returned an empty chronicle payload."))
            }
            val json = JSONObject(jsonText)
            var chronicler = json.optString("chroniclerText", "").trim()
            var oracle = json.optString("oracleInterruptText", "").trim()
            if (chronicler.isBlank()) {
                return Result.failure(IllegalStateException("Chronicle text was empty."))
            }
            if (cleanBuyerFace && (com.example.model.VocabularyFirewall.containsInternalTerms(chronicler) ||
                    com.example.model.VocabularyFirewall.containsInternalTerms(oracle))
            ) {
                return Result.failure(IllegalStateException("Buyer-Face firewall blocked an internal symbolic term from AI output."))
            }
            if (oracle.isBlank()) {
                oracle = "No additional discrepancy cited in window $tickStart..$tickEnd."
            }
            Result.success(
                com.example.model.ChronicleEntry(
                    chronicleId = "chr-ai-$tickEnd-${headHash.take(6)}",
                    tickStart = tickStart,
                    tickEnd = tickEnd,
                    ledgerHeadHash = headHash,
                    chroniclerText = chronicler,
                    oracleInterruptText = oracle,
                    discrepanciesNoted = discrepancies,
                    residualsNoted = if (world.meridian.lastResidualTenths != 0) 1 else 0,
                    refusalsNoted = refusals,
                    sourceIsGemini = true,
                    modelUsed = modelUsed,
                    claimLabel = com.example.model.ClaimLabel.BUILD
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini chronicle failed", e)
            Result.failure(e)
        }
    }

    private suspend fun executeChronicleWithFallback(prompt: String): Pair<String, String> {
        try {
            val text = withTimeout(PRIMARY_TIMEOUT_MS) { streamToText(primaryChronicleModel, prompt) }
            return text to PRIMARY_MODEL
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Chronicle primary timed out; failing over to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Chronicle primary transient error; failing over to $FALLBACK_MODEL", e)
        }
        val fallbackText = withTimeout(FALLBACK_TIMEOUT_MS) { streamToText(fallbackChronicleModel, prompt) }
        return fallbackText to FALLBACK_MODEL
    }
}

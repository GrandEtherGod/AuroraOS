package com.example.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.GeminiCognitionService
import com.example.audio.VoiceReadoutController
import com.example.audio.VoiceReadoutState
import com.example.cloud.CloudSyncRepository
import com.example.cloud.CloudSyncState
import com.example.cloud.CloudSyncStatus
import com.example.cloud.CloudWorldSnapshot
import com.example.data.AgentOsDatabase
import com.example.data.SnapshotRepository
import com.example.data.WorldSnapshotEntity
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import com.example.model.AgentCapability
import com.example.model.AgentLifecycleState
import com.example.model.AgentManifest
import com.example.model.AgentRole
import com.example.model.AppDestination
import com.example.model.ChronicleEntry
import com.example.model.ClaimLabel
import com.example.model.ClaimLedgerEntry
import com.example.model.ClaimType
import com.example.model.CognitionTraceStatus
import com.example.model.GeminiCognitionState
import com.example.model.GeminiCognitionTrace
import com.example.model.MeridianNodeId
import com.example.model.MessageChannel
import com.example.model.MessageIntent
import com.example.model.ProofBundle
import com.example.model.ProtocolBinding
import com.example.model.SafetyState
import com.example.model.SelectionTargetType
import com.example.model.SpatialMessage
import com.example.model.Vec3
import com.example.model.VerificationResult
import com.example.model.VocabularyFirewall
import com.example.model.WorldState
import com.example.sim.MeridianEvolutionEngine
import com.example.sim.WorldSimulationEngine
import com.example.sovereignty.LedgerCrypto
import com.example.sovereignty.MarionBridgeEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.random.Random

data class AgentOsUiState(
    val liveWorld: WorldState,
    val replayWorld: WorldState? = null,
    val replaySnapshotLabel: String? = null,
    val isReplaying: Boolean = false,
    val isPaused: Boolean = false,
    val speedMultiplier: Float = 1f,
    val autoCheckpointEnabled: Boolean = true,
    val autoCouncilEnabled: Boolean = false,
    val selectedDestination: AppDestination = AppDestination.WORLD,
    val selectionType: SelectionTargetType = SelectionTargetType.AGENT,
    val selectedId: String? = "agt-helios",
    val safety: SafetyState = SafetyState(),
    val geminiState: GeminiCognitionState = GeminiCognitionState.Idle,
    val statusBanner: String? = null,
    val activeBlueprintSection: Int = 0,
    // Phase 2 Aurora Dawn Global Modes
    val isCleanBuyerFace: Boolean = false,
    val observerOnlyMode: Boolean = true, // Ruling C10 default ON
    val lastRefusalAlert: String? = null,
    // Proof Bundle Verifier state
    val activeProofBundle: ProofBundle? = null,
    val proofVerification: VerificationResult? = null,
    val lastVerificationDurationMs: Long? = null,
    val tamperTestExecuted: Boolean = false,
    val isGeneratingChronicle: Boolean = false,
    val chronicleError: String? = null,
    // Sparse 72-specialist pool demo
    val activeSpecialistNumber: Int? = null,
    // Live Gemini cognition telemetry feed
    val cognitionTraces: List<GeminiCognitionTrace> = emptyList(),
    val selectedCognitionAgentFilter: String? = null,
    // Interactive architecture blueprint topology & autonomous AI loop
    val protocolBindings: List<ProtocolBinding> = emptyList(),
    val aiAutonomyEnabled: Boolean = false,
    // Firebase Auth + Cloud Firestore sync state
    val cloudSync: CloudSyncState = CloudSyncState(),
    // Quantum entanglement wormhole state overrides
    val collapsedWormholeIds: Set<String> = emptySet(),
    val wormholeFidelityBoosts: Map<String, Float> = emptyMap()
) {
    val displayedWorld: WorldState
        get() = replayWorld ?: liveWorld
}

class AgentOsViewModel(
    application: Application,
    private val currentUserId: String,
    private val userEmail: String?,
    private val userDisplayName: String?,
    private val cloudRepository: CloudSyncRepository
) : ViewModel() {

    private val engine = WorldSimulationEngine(gridSize = 10)
    private val database = AgentOsDatabase.getInstance(application)
    private val repository = SnapshotRepository(database.agentOsDao())
    private val geminiService = GeminiCognitionService()
    private val voiceController = VoiceReadoutController(application)
    private val epochRng = Random(7711L)

    private val initialWorld = engine.createInitialWorld()

    private val _uiState = MutableStateFlow(
        AgentOsUiState(
            liveWorld = initialWorld,
            protocolBindings = defaultProtocolBindings(initialWorld.agents),
            cloudSync = CloudSyncState(
                userId = currentUserId,
                userEmail = userEmail,
                userDisplayName = userDisplayName,
                status = CloudSyncStatus.CONNECTING
            )
        )
    )
    val uiState: StateFlow<AgentOsUiState> = _uiState.asStateFlow()

    val savedSnapshots: StateFlow<List<WorldSnapshotEntity>> = repository.snapshots
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val claimsLedger: StateFlow<List<ClaimLedgerEntry>> = repository.claimsLedger
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val bridgeChronicles: StateFlow<List<ChronicleEntry>> = repository.bridgeChronicles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val voiceState: StateFlow<VoiceReadoutState> = voiceController.state

    private var cachedLedger: MutableList<ClaimLedgerEntry> = mutableListOf()
    private var latestCloudSnapshots: List<CloudWorldSnapshot> = emptyList()
    private var simulationJob: Job? = null
    private var geminiJob: Job? = null
    private var aiAutonomyJob: Job? = null
    private var aiRoundRobinIndex = 0
    private var chronicleJob: Job? = null
    private var cloudSyncJobs: MutableList<Job> = mutableListOf()
    private var lastAutoCouncilTick = 0L

    init {
        if (currentUserId.isNotBlank()) {
            startCloudObservers()
        }
        viewModelScope.launch {
            val existing = repository.getAllClaims()
            if (existing.isEmpty()) {
                val genesis = LedgerCrypto.buildGenesisEntry(tick = 0L)
                cachedLedger = mutableListOf(genesis)
                repository.appendClaim(genesis)
                _uiState.update {
                    it.copy(liveWorld = it.liveWorld.copy(lastLedgerHeadHash = genesis.entryHash))
                }
                val initialChronicle = MarionBridgeEngine.buildLocalChronicle(
                    world = _uiState.value.liveWorld,
                    ledger = cachedLedger,
                    cleanBuyerFace = _uiState.value.isCleanBuyerFace
                )
                repository.saveChronicle(initialChronicle)
            } else {
                cachedLedger = existing.toMutableList()
                val head = cachedLedger.last().entryHash
                _uiState.update {
                    it.copy(liveWorld = it.liveWorld.copy(lastLedgerHeadHash = head))
                }
            }
            val bundle = LedgerCrypto.generateProofBundle(cachedLedger, _uiState.value.liveWorld.tick, null)
            _uiState.update {
                it.copy(
                    activeProofBundle = bundle,
                    proofVerification = LedgerCrypto.verifyProofBundle(bundle)
                )
            }
            repository.saveSnapshot(
                state = _uiState.value.liveWorld,
                label = "Genesis State (Tick 0)",
                isAutoCheckpoint = true
            )
            startLoop()
        }
    }

    private fun startLoop() {
        simulationJob?.cancel()
        simulationJob = viewModelScope.launch {
            while (isActive) {
                val snap = _uiState.value
                val delayMs = (780f / snap.speedMultiplier.coerceIn(0.5f, 4f)).toLong()
                delay(delayMs)

                val current = _uiState.value
                if (!current.isPaused && !current.safety.killSwitchActive && !current.isReplaying) {
                    val result = engine.step(current.liveWorld, current.safety)
                    val newEntries = appendPendingClaims(result.state.tick, result.newPendingClaims)
                    val headHash = cachedLedger.lastOrNull()?.entryHash ?: result.state.lastLedgerHeadHash

                    _uiState.update {
                        it.copy(
                            liveWorld = result.state.copy(lastLedgerHeadHash = headHash),
                            safety = result.safety
                        )
                    }

                    if (newEntries.isNotEmpty()) {
                        repository.appendClaims(newEntries)
                    }
                    if (result.newMessages.isNotEmpty() || result.newMutations.isNotEmpty()) {
                        repository.recordMessages(result.newMessages)
                        repository.recordMutations(result.newMutations)
                    }

                    if (current.autoCheckpointEnabled && result.state.tick % 12L == 0L) {
                        repository.saveSnapshot(
                            state = result.state.copy(lastLedgerHeadHash = headHash),
                            label = "Auto · Tick ${result.state.tick}",
                            isAutoCheckpoint = true
                        )
                    }

                    if (current.autoCouncilEnabled &&
                        result.state.tick - lastAutoCouncilTick >= 14L &&
                        current.geminiState !is GeminiCognitionState.Thinking
                    ) {
                        lastAutoCouncilTick = result.state.tick
                        triggerGeminiThink(targetAgentId = null)
                    }
                }
            }
        }
    }

    private fun appendPendingClaims(
        tick: Long,
        pending: List<MeridianEvolutionEngine.PendingClaim>
    ): List<ClaimLedgerEntry> {
        if (pending.isEmpty()) return emptyList()
        val prevHash = cachedLedger.lastOrNull()?.entryHash ?: LedgerCrypto.GENESIS_PREV_HASH
        val nextIdx = (cachedLedger.lastOrNull()?.index ?: -1L) + 1L
        val entries = MeridianEvolutionEngine.materializeClaims(prevHash, nextIdx, tick, pending)
        cachedLedger.addAll(entries)
        return entries
    }

    /**
     * Ruling C10 Observer-Only Guard:
     * When observerOnlyMode is ON, refuses creator interference attempts, appends a signed
     * CREATOR_INTERFERENCE_REFUSED entry + upheld GRIEVANCE claim to Room ledger, and surfaces
     * a crisp amber refusal alert.
     */
    private fun refuseIfObserverOnly(attemptedAction: String): Boolean {
        val current = _uiState.value
        if (!current.observerOnlyMode) return false
        val tick = current.liveWorld.tick
        val prefix = VocabularyFirewall.refusalBannerPrefix(current.isCleanBuyerFace)
        val pending = listOf(
            MeridianEvolutionEngine.PendingClaim(
                claimType = ClaimType.CREATOR_INTERFERENCE_REFUSED,
                actorId = "CREATOR_SEAT",
                summary = "Refused creator interference: $attemptedAction.",
                ruleCited = "C10 Observer-Only / No Veto",
                outcome = "REFUSED",
                label = ClaimLabel.CANON
            ),
            MeridianEvolutionEngine.PendingClaim(
                claimType = ClaimType.GRIEVANCE,
                actorId = "COUNCIL_WATCH",
                summary = "Auto-upheld grievance against blocked action: $attemptedAction.",
                ruleCited = "C10 / D4 Upkeep ≠ Governance",
                outcome = "UPHELD",
                label = ClaimLabel.CANON
            )
        )
        val entries = appendPendingClaims(tick, pending)
        val headHash = cachedLedger.lastOrNull()?.entryHash ?: current.liveWorld.lastLedgerHeadHash
        viewModelScope.launch {
            repository.appendClaims(entries)
            pushClaimsToCloud(entries)
        }
        val msg = "$prefix: Refused \"$attemptedAction\" and signed rejection #${entries.firstOrNull()?.index ?: 0} to ledger."
        _uiState.update {
            it.copy(
                liveWorld = it.liveWorld.copy(lastLedgerHeadHash = headHash),
                lastRefusalAlert = msg,
                statusBanner = msg
            )
        }
        return true
    }

    fun dismissRefusalAlert() {
        _uiState.update { it.copy(lastRefusalAlert = null) }
    }

    fun setCleanBuyerFace(enabled: Boolean) {
        if (_uiState.value.isCleanBuyerFace == enabled) return
        _uiState.update {
            it.copy(
                isCleanBuyerFace = enabled,
                activeBlueprintSection = 0,
                statusBanner = if (enabled) {
                    "Clean Enterprise Buyer Face active — internal symbolic terms firewalled."
                } else {
                    "Aurora Dawn Internal Mode active — full symbolic & 72-pool strata visible."
                }
            )
        }
        pushProfileToCloud()
    }

    fun toggleCleanBuyerFace() {
        setCleanBuyerFace(!_uiState.value.isCleanBuyerFace)
    }

    fun toggleObserverOnlyMode() {
        val next = !_uiState.value.observerOnlyMode
        _uiState.update {
            it.copy(
                observerOnlyMode = next,
                lastRefusalAlert = null,
                statusBanner = if (next) {
                    "Observer-Only Sovereignty ON (C10) — creator overrides refused & logged."
                } else {
                    "Sandbox Operator Mode ON — direct overrides unlocked for testing."
                }
            )
        }
        pushProfileToCloud()
    }

    fun selectDestination(dest: AppDestination) {
        _uiState.update { it.copy(selectedDestination = dest) }
    }

    fun setBlueprintSection(index: Int) {
        _uiState.update { it.copy(activeBlueprintSection = index) }
    }

    fun togglePause() {
        _uiState.update { it.copy(isPaused = !it.isPaused) }
    }

    fun cycleSpeed() {
        val next = when (_uiState.value.speedMultiplier) {
            0.5f -> 1f
            1f -> 2f
            2f -> 4f
            else -> 0.5f
        }
        _uiState.update { it.copy(speedMultiplier = next) }
    }

    fun selectEntity(type: SelectionTargetType, id: String?) {
        _uiState.update { it.copy(selectionType = type, selectedId = id) }
    }

    fun toggleAutoCheckpoint(enabled: Boolean) {
        _uiState.update { it.copy(autoCheckpointEnabled = enabled) }
    }

    fun toggleAutoCouncil(enabled: Boolean) {
        if (enabled && refuseIfObserverOnly("Enable Auto-Council Overrides")) return
        _uiState.update { it.copy(autoCouncilEnabled = enabled) }
    }

    fun toggleAutoThrottle(enabled: Boolean) {
        if (refuseIfObserverOnly("Modify Auto-Throttle Policy")) return
        _uiState.update { it.copy(safety = it.safety.copy(autoThrottleEnabled = enabled)) }
    }

    fun toggleKillSwitch() {
        val willActivate = !_uiState.value.safety.killSwitchActive
        if (willActivate && refuseIfObserverOnly("Engage Emergency Kill-Switch Veto")) return
        if (willActivate) {
            geminiJob?.cancel()
            aiAutonomyJob?.cancel()
            _uiState.update {
                it.copy(
                    safety = it.safety.copy(killSwitchActive = true, throttledNow = false),
                    autoCouncilEnabled = false,
                    aiAutonomyEnabled = false,
                    geminiState = GeminiCognitionState.Idle,
                    statusBanner = "Emergency Kill-Switch ENGAGED — all agents frozen."
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    safety = it.safety.copy(killSwitchActive = false),
                    statusBanner = "Safety lockdown cleared. Resuming kernel scheduler."
                )
            }
        }
    }

    fun setAgentLifecycle(agentId: String, lifecycle: AgentLifecycleState) {
        if (refuseIfObserverOnly("Override $agentId lifecycle → ${lifecycle.label}")) return
        _uiState.update { current ->
            val updatedAgents = current.liveWorld.agents.map { a ->
                if (a.agentId == agentId) a.copy(lifecycle = lifecycle, version = a.version + 1) else a
            }
            current.copy(
                liveWorld = current.liveWorld.copy(agents = updatedAgents),
                statusBanner = "Updated $agentId → ${lifecycle.label}"
            )
        }
    }

    fun toggleAgentCapability(agentId: String, cap: AgentCapability) {
        if (refuseIfObserverOnly("Modify $agentId capability ${cap.scope}")) return
        _uiState.update { current ->
            val updatedAgents = current.liveWorld.agents.map { a ->
                if (a.agentId == agentId) {
                    val caps = if (cap in a.capabilities) a.capabilities - cap else a.capabilities + cap
                    a.copy(capabilities = caps, version = a.version + 1)
                } else a
            }
            current.copy(liveWorld = current.liveWorld.copy(agents = updatedAgents))
        }
    }

    fun setAgentRole(agentId: String, role: AgentRole) {
        if (refuseIfObserverOnly("Reassign $agentId role → ${role.label}")) return
        _uiState.update { current ->
            val updatedAgents = current.liveWorld.agents.map { a ->
                if (a.agentId == agentId) a.copy(role = role, version = a.version + 1) else a
            }
            current.copy(
                liveWorld = current.liveWorld.copy(agents = updatedAgents),
                statusBanner = "Reassigned $agentId role → ${role.label}"
            )
        }
    }

    fun spawnAgent(role: AgentRole) {
        if (refuseIfObserverOnly("Force spawn ${role.label} inhabitant")) return
        if (_uiState.value.safety.killSwitchActive) {
            _uiState.update { it.copy(statusBanner = "Release Kill-Switch before spawning processes.") }
            return
        }
        _uiState.update { current ->
            val updated = engine.spawnAgent(current.liveWorld, role)
            val spawned = updated.agents.lastOrNull()
            val addedBindings = if (spawned != null) {
                listOf(
                    ProtocolBinding(
                        bindingId = "bnd-${spawned.agentId}-ai",
                        sourceNodeId = "sys-ai",
                        targetNodeId = spawned.agentId,
                        channel = MessageChannel.DIRECT,
                        intent = MessageIntent.GEMINI_PLAN,
                        label = "AI Logic → ${spawned.codename}",
                        enabled = true,
                        priority = 1
                    ),
                    ProtocolBinding(
                        bindingId = "bnd-${spawned.agentId}-ipc",
                        sourceNodeId = spawned.agentId,
                        targetNodeId = "sys-ipc",
                        channel = MessageChannel.BROADCAST,
                        intent = MessageIntent.HEARTBEAT,
                        label = "${spawned.codename} → IPC Bus",
                        enabled = true,
                        priority = 2
                    )
                )
            } else emptyList()
            current.copy(
                liveWorld = updated,
                protocolBindings = current.protocolBindings + addedBindings,
                selectionType = SelectionTargetType.AGENT,
                selectedId = spawned?.agentId,
                statusBanner = "Spawned ${spawned?.codename ?: role.label} (conserved pool draw)"
            )
        }
    }

    // ==================== ARCHITECTURE TOPOLOGY & PROTOCOL BINDINGS ====================

    fun addProtocolBinding(
        sourceId: String,
        targetId: String,
        channel: MessageChannel,
        intent: MessageIntent,
        label: String
    ) {
        if (sourceId == targetId) return
        val newBinding = ProtocolBinding(
            bindingId = "bnd-${System.currentTimeMillis()}-${Random.nextInt(100, 999)}",
            sourceNodeId = sourceId,
            targetNodeId = targetId,
            channel = channel,
            intent = intent,
            label = label.ifBlank { "$sourceId → $targetId" },
            enabled = true,
            priority = 2
        )
        _uiState.update { current ->
            current.copy(
                protocolBindings = listOf(newBinding) + current.protocolBindings,
                statusBanner = "Bound ${channel.label} (${intent.label}): $sourceId → $targetId"
            )
        }
    }

    fun updateProtocolBinding(updated: ProtocolBinding) {
        _uiState.update { current ->
            current.copy(
                protocolBindings = current.protocolBindings.map { b ->
                    if (b.bindingId == updated.bindingId) updated else b
                }
            )
        }
    }

    fun deleteProtocolBinding(bindingId: String) {
        _uiState.update { current ->
            current.copy(
                protocolBindings = current.protocolBindings.filterNot { it.bindingId == bindingId },
                statusBanner = "Removed protocol binding."
            )
        }
    }

    fun fireProtocolBinding(bindingId: String) {
        val current = _uiState.value
        if (current.safety.killSwitchActive) {
            _uiState.update { it.copy(statusBanner = "Kill-Switch active — IPC packet blocked.") }
            return
        }
        val binding = current.protocolBindings.firstOrNull { it.bindingId == bindingId } ?: return
        val sourceAgent = current.liveWorld.agents.firstOrNull { it.agentId == binding.sourceNodeId }
        val targetAgent = current.liveWorld.agents.firstOrNull { it.agentId == binding.targetNodeId }
        val fallbackSender = sourceAgent
            ?: current.liveWorld.agents.firstOrNull { it.lifecycle == AgentLifecycleState.RUNNING }
            ?: return

        val msg = SpatialMessage(
            messageId = "msg-bnd-${System.currentTimeMillis()}-${Random.nextInt(100, 999)}",
            tick = current.liveWorld.tick,
            senderId = binding.sourceNodeId,
            senderCodename = sourceAgent?.codename ?: binding.sourceNodeId.removePrefix("sys-").uppercase(),
            recipientId = targetAgent?.agentId ?: binding.targetNodeId,
            channel = binding.channel,
            origin = sourceAgent?.position ?: Vec3(4.5f, 0.5f, 4.5f),
            radius = if (binding.channel == MessageChannel.BROADCAST) 10f else 5.5f,
            intent = binding.intent,
            payload = "[${binding.label}] ${binding.channel.label}/${binding.intent.label} packet dispatched (P${binding.priority})",
            ttlTicks = 14,
            sourceIsGemini = binding.sourceNodeId == "sys-ai" || binding.targetNodeId == "sys-ai"
        )

        _uiState.update { state ->
            val updatedBindings = state.protocolBindings.map { b ->
                if (b.bindingId == bindingId) b.copy(packetsSent = b.packetsSent + 1) else b
            }
            val updatedMsgs = (listOf(msg) + state.liveWorld.recentMessages).take(40)
            state.copy(
                liveWorld = state.liveWorld.copy(recentMessages = updatedMsgs),
                protocolBindings = updatedBindings,
                statusBanner = "Dispatched ${binding.channel.label} packet: ${binding.label}"
            )
        }
        viewModelScope.launch {
            repository.recordMessages(listOf(msg))
        }
    }

    fun toggleAiAutonomy(enabled: Boolean) {
        if (enabled && _uiState.value.safety.killSwitchActive) {
            _uiState.update { it.copy(statusBanner = "Release Kill-Switch before enabling AI Autonomy.") }
            return
        }
        aiAutonomyJob?.cancel()
        aiAutonomyJob = null
        _uiState.update {
            it.copy(
                aiAutonomyEnabled = enabled,
                statusBanner = if (enabled) {
                    "Autonomous Gemini AI Logic loop ACTIVE — streaming adaptive agent plans."
                } else {
                    "Autonomous Gemini AI Logic loop paused."
                }
            )
        }
        if (enabled) {
            aiAutonomyJob = viewModelScope.launch {
                while (isActive) {
                    val state = _uiState.value
                    if (!state.aiAutonomyEnabled || state.safety.killSwitchActive) break
                    if (!state.isPaused && !state.isReplaying && state.geminiState !is GeminiCognitionState.Thinking) {
                        val running = state.liveWorld.agents.filter { it.lifecycle == AgentLifecycleState.RUNNING }
                        if (running.isNotEmpty()) {
                            val chosen = running[aiRoundRobinIndex % running.size]
                            aiRoundRobinIndex++
                            triggerGeminiThink(
                                targetAgentId = chosen.agentId,
                                customDirective = "Autonomous ecosystem cycle: emit adaptive behavior, telemetry log, and peer message aligned with active protocol bindings."
                            )
                        }
                    }
                    delay(14_000L)
                }
            }
        }
    }

    private fun defaultProtocolBindings(agents: List<AgentManifest>): List<ProtocolBinding> {
        val list = mutableListOf<ProtocolBinding>()
        agents.forEachIndexed { idx, agt ->
            list += ProtocolBinding(
                bindingId = "bnd-ai-${agt.agentId}",
                sourceNodeId = "sys-ai",
                targetNodeId = agt.agentId,
                channel = MessageChannel.DIRECT,
                intent = MessageIntent.GEMINI_PLAN,
                label = "AI Core → ${agt.codename}",
                enabled = true,
                priority = 1
            )
            list += ProtocolBinding(
                bindingId = "bnd-${agt.agentId}-ipc",
                sourceNodeId = agt.agentId,
                targetNodeId = "sys-ipc",
                channel = if (idx % 2 == 0) MessageChannel.BROADCAST else MessageChannel.PROXIMITY,
                intent = if (idx % 2 == 0) MessageIntent.PROPOSE_BUILD else MessageIntent.HEARTBEAT,
                label = "${agt.codename} → IPC Bus",
                enabled = true,
                priority = 2
            )
            if (idx == 0) {
                list += ProtocolBinding(
                    bindingId = "bnd-${agt.agentId}-meridian",
                    sourceNodeId = agt.agentId,
                    targetNodeId = "sys-meridian",
                    channel = MessageChannel.COUNCIL,
                    intent = MessageIntent.NEGOTIATE,
                    label = "${agt.codename} ↔ Meridian Floor",
                    enabled = true,
                    priority = 1
                )
            }
            if (idx == agents.lastIndex) {
                list += ProtocolBinding(
                    bindingId = "bnd-${agt.agentId}-ledger",
                    sourceNodeId = agt.agentId,
                    targetNodeId = "sys-ledger",
                    channel = MessageChannel.DIRECT,
                    intent = MessageIntent.WARN_DECAY,
                    label = "${agt.codename} → SHA Ledger",
                    enabled = true,
                    priority = 2
                )
            }
        }
        if (agents.size >= 2) {
            list += ProtocolBinding(
                bindingId = "bnd-peer-0-1",
                sourceNodeId = agents[0].agentId,
                targetNodeId = agents[1].agentId,
                channel = MessageChannel.COUNCIL,
                intent = MessageIntent.DELEGATE,
                label = "${agents[0].codename} → ${agents[1].codename}",
                enabled = true,
                priority = 1
            )
        }
        if (agents.size >= 3) {
            list += ProtocolBinding(
                bindingId = "bnd-peer-1-2",
                sourceNodeId = agents[1].agentId,
                targetNodeId = agents[2].agentId,
                channel = MessageChannel.PROXIMITY,
                intent = MessageIntent.NEGOTIATE,
                label = "${agents[1].codename} → ${agents[2].codename}",
                enabled = true,
                priority = 2
            )
        }
        return list
    }

    fun updateRuleCoefficient(ruleId: String, coefficient: Float) {
        if (refuseIfObserverOnly("Mutate ecosystem rule $ruleId")) return
        _uiState.update { current ->
            val rules = current.liveWorld.rules.map { r ->
                if (r.ruleId == ruleId) r.copy(coefficient = coefficient.coerceIn(r.minCoeff, r.maxCoeff)) else r
            }
            current.copy(liveWorld = current.liveWorld.copy(rules = rules))
        }
    }

    fun toggleRuleEnabled(ruleId: String) {
        if (refuseIfObserverOnly("Toggle ecosystem rule $ruleId")) return
        _uiState.update { current ->
            val rules = current.liveWorld.rules.map { r ->
                if (r.ruleId == ruleId) r.copy(enabled = !r.enabled) else r
            }
            current.copy(liveWorld = current.liveWorld.copy(rules = rules))
        }
    }

    // ==================== PHASE 2 MERIDIAN / LEDGER / EVOLUTION / BRIDGE ====================

    fun maintainNode(nodeId: MeridianNodeId) {
        val current = _uiState.value
        val result = MeridianEvolutionEngine.maintainNode(current.liveWorld, nodeId)
        val newEntries = appendPendingClaims(result.state.tick, result.claims)
        val headHash = cachedLedger.lastOrNull()?.entryHash ?: result.state.lastLedgerHeadHash
        viewModelScope.launch { repository.appendClaims(newEntries) }
        _uiState.update {
            it.copy(
                liveWorld = result.state.copy(lastLedgerHeadHash = headHash),
                statusBanner = result.message
            )
        }
    }

    fun reallocatePoolToAgent(targetAgentId: String, amountTenths: Int) {
        if (refuseIfObserverOnly("Reallocate ${amountTenths / 10}.${amountTenths % 10}u Pool → $targetAgentId")) return
        val current = _uiState.value
        val result = MeridianEvolutionEngine.reallocatePoolToAgent(current.liveWorld, targetAgentId, amountTenths)
        val newEntries = appendPendingClaims(result.state.tick, result.claims)
        val headHash = cachedLedger.lastOrNull()?.entryHash ?: result.state.lastLedgerHeadHash
        if (newEntries.isNotEmpty()) {
            viewModelScope.launch { repository.appendClaims(newEntries) }
        }
        _uiState.update {
            it.copy(
                liveWorld = result.state.copy(lastLedgerHeadHash = headHash),
                statusBanner = result.message
            )
        }
    }

    fun reallocateAgentToAgent(fromAgentId: String, toAgentId: String, grossTenths: Int) {
        if (refuseIfObserverOnly("Route ${grossTenths / 10}.${grossTenths % 10}u $fromAgentId → $toAgentId")) return
        val current = _uiState.value
        val result = MeridianEvolutionEngine.reallocateAgentToAgent(current.liveWorld, fromAgentId, toAgentId, grossTenths)
        val newEntries = appendPendingClaims(result.state.tick, result.claims)
        val headHash = cachedLedger.lastOrNull()?.entryHash ?: result.state.lastLedgerHeadHash
        if (newEntries.isNotEmpty()) {
            viewModelScope.launch { repository.appendClaims(newEntries) }
        }
        _uiState.update {
            it.copy(
                liveWorld = result.state.copy(lastLedgerHeadHash = headHash),
                statusBanner = result.message
            )
        }
    }

    fun adjustReproductionEscrow(deltaTenths: Int) {
        val actionLabel = if (deltaTenths > 0) "Stage +${deltaTenths / 10}.${deltaTenths % 10}u into Escrow" else "Release Escrow → Pool"
        if (refuseIfObserverOnly(actionLabel)) return
        val current = _uiState.value
        val result = MeridianEvolutionEngine.adjustReproductionEscrow(current.liveWorld, deltaTenths)
        val newEntries = appendPendingClaims(result.state.tick, result.claims)
        val headHash = cachedLedger.lastOrNull()?.entryHash ?: result.state.lastLedgerHeadHash
        if (newEntries.isNotEmpty()) {
            viewModelScope.launch { repository.appendClaims(newEntries) }
        }
        _uiState.update {
            it.copy(
                liveWorld = result.state.copy(lastLedgerHeadHash = headHash),
                statusBanner = result.message
            )
        }
    }

    fun triggerEvolutionEpoch() {
        val current = _uiState.value
        val result = MeridianEvolutionEngine.triggerEvolutionEpoch(current.liveWorld, epochRng)
        val newEntries = appendPendingClaims(result.state.tick, result.claims)
        val headHash = cachedLedger.lastOrNull()?.entryHash ?: result.state.lastLedgerHeadHash
        viewModelScope.launch { repository.appendClaims(newEntries) }
        _uiState.update {
            it.copy(
                liveWorld = result.state.copy(lastLedgerHeadHash = headHash),
                statusBanner = result.message
            )
        }
    }

    fun proposeAmendmentVote(ruleKey: String) {
        val current = _uiState.value
        val result = MeridianEvolutionEngine.runAmendmentVote(current.liveWorld, ruleKey)
        val newEntries = appendPendingClaims(result.state.tick, result.claims)
        val headHash = cachedLedger.lastOrNull()?.entryHash ?: result.state.lastLedgerHeadHash
        viewModelScope.launch { repository.appendClaims(newEntries) }
        _uiState.update {
            it.copy(
                liveWorld = result.state.copy(lastLedgerHeadHash = headHash),
                statusBanner = result.message
            )
        }
    }

    fun generateProofBundle(targetAgentId: String?) {
        val current = _uiState.value
        val agent = targetAgentId?.let { id -> current.liveWorld.agents.firstOrNull { it.agentId == id } }
        val bundle = LedgerCrypto.generateProofBundle(cachedLedger, current.liveWorld.tick, agent)
        val t0 = System.nanoTime()
        val result = LedgerCrypto.verifyProofBundle(bundle)
        val elapsedMs = ((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(1L)
        _uiState.update {
            it.copy(
                activeProofBundle = bundle,
                proofVerification = result,
                lastVerificationDurationMs = elapsedMs,
                tamperTestExecuted = false,
                statusBanner = "Generated proof bundle for ${bundle.scopeLabel} (${bundle.entries.size} claims)."
            )
        }
    }

    /**
     * Atomic one-click offline tamper test:
     * 1) Clones an isolated proof bundle from the persisted Room ledger (never mutates DB)
     * 2) Injects a 1-character payload flip in a target entry
     * 3) Replays full SHA-256 verification offline and reports the exact break index & hash diff
     */
    fun runOneClickTamperTest() {
        val cleanClone = LedgerCrypto.generateProofBundle(cachedLedger, _uiState.value.liveWorld.tick, null)
        val tampered = LedgerCrypto.simulateTamper(cleanClone)
        val t0 = System.nanoTime()
        val verification = LedgerCrypto.verifyProofBundle(tampered)
        val elapsedMs = ((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(1L)
        _uiState.update {
            it.copy(
                activeProofBundle = tampered,
                proofVerification = verification,
                lastVerificationDurationMs = elapsedMs,
                tamperTestExecuted = true,
                statusBanner = if (!verification.valid) {
                    "PASS: Offline SHA-256 test caught tamper at claim #${verification.firstBreakIndex ?: "?"} in ${elapsedMs}ms (Room DB untouched)."
                } else {
                    "Tamper test completed in ${elapsedMs}ms."
                }
            )
        }
    }

    fun simulateTamperOnBundle() {
        val base = _uiState.value.activeProofBundle
        if (base?.isTamperedCopy == true) {
            generateProofBundle(null)
            verifyActiveProofBundle()
        } else {
            runOneClickTamperTest()
        }
    }

    fun verifyActiveProofBundle() {
        val bundle = _uiState.value.activeProofBundle
            ?: LedgerCrypto.generateProofBundle(cachedLedger, _uiState.value.liveWorld.tick, null)
        val t0 = System.nanoTime()
        val verification = LedgerCrypto.verifyProofBundle(bundle)
        val elapsedMs = ((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(1L)
        _uiState.update {
            it.copy(
                activeProofBundle = bundle,
                proofVerification = verification,
                lastVerificationDurationMs = elapsedMs,
                statusBanner = if (verification.valid) {
                    "VERIFIED: All ${verification.checkedCount} SHA-256 links intact (${elapsedMs}ms offline)."
                } else {
                    "INVALID: ${verification.reason}"
                }
            )
        }
    }

    fun generateLocalChronicle() {
        val current = _uiState.value
        val entry = MarionBridgeEngine.buildLocalChronicle(
            world = current.liveWorld,
            ledger = cachedLedger,
            cleanBuyerFace = current.isCleanBuyerFace
        )
        viewModelScope.launch {
            repository.saveChronicle(entry)
            cloudRepository.saveChronicle(entry)
        }
        _uiState.update {
            it.copy(
                chronicleError = null,
                statusBanner = "Recorded local ${VocabularyFirewall.chronicleActorLabel(current.isCleanBuyerFace)} entry."
            )
        }
    }

    fun generateAiChronicle() {
        val current = _uiState.value
        if (current.isGeneratingChronicle) return
        chronicleJob?.cancel()
        chronicleJob = viewModelScope.launch {
            _uiState.update { it.copy(isGeneratingChronicle = true, chronicleError = null) }
            val result = geminiService.generateEpochChronicle(
                world = current.liveWorld,
                ledger = cachedLedger.toList(),
                cleanBuyerFace = current.isCleanBuyerFace
            )
            result.fold(
                onSuccess = { entry ->
                    repository.saveChronicle(entry)
                    cloudRepository.saveChronicle(entry)
                    _uiState.update {
                        it.copy(
                            isGeneratingChronicle = false,
                            chronicleError = null,
                            statusBanner = "AI Chronicle sealed (${entry.modelUsed ?: "Gemini"})."
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isGeneratingChronicle = false,
                            chronicleError = err.localizedMessage ?: "AI chronicle failed. Local chronicle remains available."
                        )
                    }
                }
            )
        }
    }

    fun toggleSpecialistActivation(number: Int) {
        _uiState.update {
            val next = if (it.activeSpecialistNumber == number) null else number
            it.copy(activeSpecialistNumber = next)
        }
    }

    // ==================== ON-DEVICE TTS AUDIO READOUT ====================

    fun speakText(text: String) {
        val ok = voiceController.speak(text)
        if (!ok) {
            val reason = (voiceController.state.value as? VoiceReadoutState.Unavailable)?.reason
                ?: "Device TTS engine unavailable — transcript shown verbatim."
            _uiState.update { it.copy(statusBanner = reason) }
        }
    }

    fun stopSpeaking() {
        voiceController.stop()
    }

    fun toggleHeaderAudioReadout() {
        val currentVoice = voiceController.state.value
        if (currentVoice is VoiceReadoutState.Speaking) {
            voiceController.stop()
            return
        }
        val state = _uiState.value
        val latestChronicle = bridgeChronicles.value.firstOrNull()
        val speechText = if (latestChronicle != null) {
            "${VocabularyFirewall.chronicleActorLabel(state.isCleanBuyerFace)}. ${latestChronicle.chroniclerText} " +
                "${VocabularyFirewall.interruptActorLabel(state.isCleanBuyerFace)}. ${latestChronicle.oracleInterruptText}"
        } else {
            "${VocabularyFirewall.appBrandTitle(state.isCleanBuyerFace)} tick ${state.liveWorld.tick}. " +
                "Conserved balance 1,460.0 units. ${VocabularyFirewall.sentienceGateDisclaimer()}"
        }
        speakText(speechText)
    }

    // ==================== SNAPSHOTS & REPLAY ====================

    fun saveManualSnapshot(customLabel: String? = null) {
        val current = _uiState.value.liveWorld
        val label = customLabel?.takeIf { it.isNotBlank() } ?: "Checkpoint · Tick ${current.tick}"
        viewModelScope.launch {
            repository.saveSnapshot(current, label, isAutoCheckpoint = false)
            val cloudResult = cloudRepository.saveWorldSnapshot(current, label, autoCheckpoint = false)
            cloudResult.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            cloudSync = it.cloudSync.copy(
                                status = CloudSyncStatus.SYNCED,
                                lastSyncedAtMs = System.currentTimeMillis(),
                                lastError = null
                            ),
                            statusBanner = "Saved \"$label\" locally & synced to Firestore."
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            cloudSync = it.cloudSync.copy(
                                status = CloudSyncStatus.ERROR,
                                lastError = err.localizedMessage ?: "Cloud snapshot sync failed."
                            ),
                            statusBanner = "Saved locally. Cloud sync failed: ${err.localizedMessage ?: "error"}"
                        )
                    }
                }
            )
        }
    }

    fun previewSnapshot(snapshot: WorldSnapshotEntity) {
        viewModelScope.launch {
            val decoded = repository.loadWorldState(snapshot)
            _uiState.update {
                it.copy(
                    replayWorld = decoded,
                    replaySnapshotLabel = snapshot.label,
                    isReplaying = true
                )
            }
        }
    }

    fun exitReplay() {
        _uiState.update {
            it.copy(replayWorld = null, replaySnapshotLabel = null, isReplaying = false)
        }
    }

    fun restoreFromReplay() {
        if (refuseIfObserverOnly("Restore world state from historical snapshot")) return
        val target = _uiState.value.replayWorld ?: return
        val label = _uiState.value.replaySnapshotLabel ?: "Checkpoint"
        _uiState.update {
            it.copy(
                liveWorld = target,
                replayWorld = null,
                replaySnapshotLabel = null,
                isReplaying = false,
                statusBanner = "Restored world state from \"$label\"."
            )
        }
    }

    fun deleteSnapshot(id: Long) {
        viewModelScope.launch { repository.deleteSnapshot(id) }
    }

    fun resetWorld() {
        if (refuseIfObserverOnly("Reset world to Genesis")) return
        geminiJob?.cancel()
        chronicleJob?.cancel()
        val fresh = engine.createInitialWorld()
        val genesis = LedgerCrypto.buildGenesisEntry(tick = 0L)
        cachedLedger = mutableListOf(genesis)
        val bundle = LedgerCrypto.generateProofBundle(cachedLedger, 0L, null)
        viewModelScope.launch {
            repository.resetClaimsToGenesis(genesis)
            repository.clearChronicles()
            repository.saveChronicle(
                MarionBridgeEngine.buildLocalChronicle(fresh, cachedLedger, _uiState.value.isCleanBuyerFace)
            )
        }
        _uiState.update {
            it.copy(
                liveWorld = fresh.copy(lastLedgerHeadHash = genesis.entryHash),
                replayWorld = null,
                replaySnapshotLabel = null,
                isReplaying = false,
                safety = SafetyState(),
                geminiState = GeminiCognitionState.Idle,
                selectionType = SelectionTargetType.AGENT,
                selectedId = fresh.agents.firstOrNull()?.agentId,
                activeProofBundle = bundle,
                proofVerification = LedgerCrypto.verifyProofBundle(bundle),
                lastRefusalAlert = null,
                cognitionTraces = emptyList(),
                selectedCognitionAgentFilter = null,
                protocolBindings = defaultProtocolBindings(fresh.agents),
                aiAutonomyEnabled = false,
                statusBanner = "World & claims ledger reset to Genesis state."
            )
        }
    }

    fun setCognitionAgentFilter(agentId: String?) {
        _uiState.update { it.copy(selectedCognitionAgentFilter = agentId) }
    }

    fun clearCognitionTraces() {
        _uiState.update {
            it.copy(
                cognitionTraces = it.cognitionTraces.filter { trace -> trace.status == CognitionTraceStatus.STREAMING },
                selectedCognitionAgentFilter = null
            )
        }
    }

    fun triggerGeminiThink(targetAgentId: String?, customDirective: String? = null) {
        val current = _uiState.value
        if (current.safety.killSwitchActive) {
            _uiState.update { it.copy(statusBanner = "Kill-Switch active — Gemini inference blocked.") }
            return
        }
        val activeAgent = current.liveWorld.agents.firstOrNull {
            it.agentId == targetAgentId && it.lifecycle == AgentLifecycleState.RUNNING
        } ?: current.liveWorld.agents.firstOrNull { it.lifecycle == AgentLifecycleState.RUNNING }

        if (activeAgent == null) {
            _uiState.update { it.copy(geminiState = GeminiCognitionState.Error("No active agents running.")) }
            return
        }

        val traceId = "tr-${activeAgent.agentId}-${System.currentTimeMillis()}"
        val startedMs = System.currentTimeMillis()
        val initialTrace = GeminiCognitionTrace(
            traceId = traceId,
            tick = current.liveWorld.tick,
            timestampMs = startedMs,
            agentId = activeAgent.agentId,
            agentCodename = activeAgent.codename,
            agentRole = activeAgent.role,
            status = CognitionTraceStatus.STREAMING,
            modelUsed = "gemini-4-hydrogen",
            phaseLabel = "Assembling telemetry snapshot…"
        )

        geminiJob?.cancel()
        geminiJob = viewModelScope.launch {
            _uiState.update { state ->
                val updatedTraces = (listOf(initialTrace) + state.cognitionTraces).take(30)
                state.copy(
                    geminiState = GeminiCognitionState.Thinking(
                        agentCodename = activeAgent.codename,
                        startedAtMs = startedMs,
                        phaseLabel = initialTrace.phaseLabel
                    ),
                    cognitionTraces = updatedTraces
                )
            }
            val result = geminiService.planNextAction(
                agent = activeAgent,
                world = current.liveWorld,
                bindings = current.protocolBindings,
                customDirective = customDirective,
                onProgress = { progress ->
                    _uiState.update { state ->
                        val updatedTraces = state.cognitionTraces.map { t ->
                            if (t.traceId == traceId) {
                                t.copy(
                                    modelUsed = progress.model,
                                    didFailover = progress.didFailover,
                                    streamedChars = progress.streamedChars,
                                    rawStreamPreview = progress.preview,
                                    phaseLabel = progress.phase,
                                    latencyMs = (System.currentTimeMillis() - startedMs).coerceAtLeast(1L)
                                )
                            } else t
                        }
                        state.copy(
                            geminiState = GeminiCognitionState.Thinking(
                                agentCodename = activeAgent.codename,
                                startedAtMs = startedMs,
                                phaseLabel = progress.phase,
                                activeModel = progress.model,
                                streamedChars = progress.streamedChars,
                                partialPreview = progress.preview
                            ),
                            cognitionTraces = updatedTraces
                        )
                    }
                }
            )
            result.fold(
                onSuccess = { decision ->
                    val latest = _uiState.value
                    val applied = engine.applyGeminiDecision(latest.liveWorld, latest.safety, decision)
                    _uiState.update { state ->
                        val updatedTraces = state.cognitionTraces.map { t ->
                            if (t.traceId == traceId) {
                                t.copy(
                                    status = if (decision.didFailover) {
                                        CognitionTraceStatus.FAILOVER_COMMITTED
                                    } else {
                                        CognitionTraceStatus.COMMITTED
                                    },
                                    modelUsed = decision.modelUsed,
                                    didFailover = decision.didFailover,
                                    latencyMs = decision.latencyMs,
                                    streamedChars = decision.streamedChars,
                                    phaseLabel = "Plan committed to world kernel",
                                    action = decision.action,
                                    taskLabel = decision.taskLabel,
                                    targetGx = decision.targetGx,
                                    targetGz = decision.targetGz,
                                    structureType = decision.structureType,
                                    ipcChannel = decision.ipcChannel,
                                    ipcIntent = decision.ipcIntent,
                                    ipcMessage = decision.ipcMessage,
                                    workingMemoryUpdate = decision.workingMemoryUpdate,
                                    confidencePercent = decision.confidencePercent,
                                    thoughtChain = decision.thoughtChain,
                                    actionPlan = decision.actionPlan,
                                    rawStreamPreview = decision.rawStreamPreview
                                )
                            } else t
                        }
                        val updatedBindings = state.protocolBindings.map { b ->
                            val matchesAgent = b.enabled && (b.sourceNodeId == activeAgent.agentId || b.targetNodeId == activeAgent.agentId)
                            if (matchesAgent) b.copy(packetsSent = b.packetsSent + 1) else b
                        }
                        state.copy(
                            liveWorld = applied.state,
                            safety = applied.safety,
                            protocolBindings = updatedBindings,
                            geminiState = GeminiCognitionState.LastSuccess(
                                agentCodename = activeAgent.codename,
                                summary = "${decision.action}: ${decision.taskLabel}",
                                modelUsed = decision.modelUsed,
                                timestampMs = System.currentTimeMillis()
                            ),
                            cognitionTraces = updatedTraces,
                            statusBanner = "${activeAgent.codename} planned ${decision.action} via ${decision.modelUsed} (${decision.latencyMs}ms)"
                        )
                    }
                    repository.recordMessages(applied.newMessages)
                    repository.recordMutations(applied.newMutations)
                },
                onFailure = { err ->
                    val elapsedMs = (System.currentTimeMillis() - startedMs).coerceAtLeast(1L)
                    val message = err.localizedMessage ?: "Gemini AI Logic request failed. Verify network or App Check."
                    val nonTransient = Regex("\\b(?:400|401|403)\\b").containsMatchIn(message) ||
                        message.contains("app check", ignoreCase = true)
                    if (nonTransient) {
                        aiAutonomyJob?.cancel()
                        aiAutonomyJob = null
                    }
                    _uiState.update { state ->
                        val updatedTraces = state.cognitionTraces.map { t ->
                            if (t.traceId == traceId) {
                                t.copy(
                                    status = CognitionTraceStatus.FAILED,
                                    latencyMs = elapsedMs,
                                    phaseLabel = "Inference failed",
                                    errorMessage = message
                                )
                            } else t
                        }
                        state.copy(
                            aiAutonomyEnabled = if (nonTransient) false else state.aiAutonomyEnabled,
                            geminiState = GeminiCognitionState.Error(message),
                            cognitionTraces = updatedTraces,
                            statusBanner = if (nonTransient) "AI Autonomy paused: $message" else state.statusBanner
                        )
                    }
                }
            )
        }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun showMessage(msg: String) {
        _uiState.update { it.copy(statusBanner = msg) }
    }

    // ==================== FIREBASE CLOUD SYNC ====================

    private fun startCloudObservers() {
        cloudSyncJobs.forEach { it.cancel() }
        cloudSyncJobs.clear()

        cloudSyncJobs += viewModelScope.launch {
            cloudRepository.observeSnapshots(currentUserId)
                .catch { error ->
                    val root = unwrapFirestoreError(error) ?: return@catch
                    Log.w("AgentOsVM", "Error observing cloud snapshots", root)
                    _uiState.update {
                        it.copy(
                            cloudSync = it.cloudSync.copy(
                                status = CloudSyncStatus.ERROR,
                                lastError = root.message ?: "Failed to observe cloud snapshots."
                            )
                        )
                    }
                }
                .collect { snaps ->
                    latestCloudSnapshots = snaps
                    _uiState.update {
                        it.copy(
                            cloudSync = it.cloudSync.copy(
                                status = CloudSyncStatus.SYNCED,
                                cloudSnapshotCount = snaps.size,
                                lastSyncedAtMs = System.currentTimeMillis(),
                                lastError = null
                            )
                        )
                    }
                }
        }

        cloudSyncJobs += viewModelScope.launch {
            cloudRepository.observeClaims(currentUserId)
                .catch { error ->
                    val root = unwrapFirestoreError(error) ?: return@catch
                    Log.w("AgentOsVM", "Error observing cloud claims", root)
                    _uiState.update {
                        it.copy(
                            cloudSync = it.cloudSync.copy(
                                status = CloudSyncStatus.ERROR,
                                lastError = root.message ?: "Failed to observe cloud claims."
                            )
                        )
                    }
                }
                .collect { cloudClaims ->
                    _uiState.update {
                        it.copy(
                            cloudSync = it.cloudSync.copy(cloudClaimCount = cloudClaims.size)
                        )
                    }
                }
        }

        cloudSyncJobs += viewModelScope.launch {
            cloudRepository.observeChronicles(currentUserId)
                .catch { error ->
                    val root = unwrapFirestoreError(error) ?: return@catch
                    Log.w("AgentOsVM", "Error observing cloud chronicles", root)
                    _uiState.update {
                        it.copy(
                            cloudSync = it.cloudSync.copy(
                                status = CloudSyncStatus.ERROR,
                                lastError = root.message ?: "Failed to observe cloud chronicles."
                            )
                        )
                    }
                }
                .collect { cloudChronicles ->
                    _uiState.update {
                        it.copy(
                            cloudSync = it.cloudSync.copy(cloudChronicleCount = cloudChronicles.size)
                        )
                    }
                }
        }
    }

    private fun unwrapFirestoreError(error: Throwable): Throwable? {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) {
            throw error
        }
        return firestoreError ?: error
    }

    private fun pushProfileToCloud() {
        if (currentUserId.isBlank()) return
        val s = _uiState.value
        viewModelScope.launch {
            cloudRepository.upsertUserProfile(
                displayName = userDisplayName ?: "Operator",
                cleanBuyerFace = s.isCleanBuyerFace,
                observerOnlyMode = s.observerOnlyMode,
                lastSyncedTick = s.liveWorld.tick
            )
        }
    }

    private fun pushClaimsToCloud(entries: List<ClaimLedgerEntry>) {
        if (currentUserId.isBlank() || entries.isEmpty()) return
        viewModelScope.launch {
            cloudRepository.appendClaims(entries)
        }
    }

    fun syncNowToCloud() {
        if (currentUserId.isBlank()) return
        val s = _uiState.value
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    cloudSync = it.cloudSync.copy(
                        status = CloudSyncStatus.SYNCING,
                        lastError = null
                    )
                )
            }
            val profileRes = cloudRepository.upsertUserProfile(
                displayName = userDisplayName ?: "Operator",
                cleanBuyerFace = s.isCleanBuyerFace,
                observerOnlyMode = s.observerOnlyMode,
                lastSyncedTick = s.liveWorld.tick
            )
            val snapRes = cloudRepository.saveWorldSnapshot(
                state = s.liveWorld,
                label = "Cloud Sync · Tick ${s.liveWorld.tick}",
                autoCheckpoint = false
            )
            val claimsToSync = cachedLedger.takeLast(120)
            val claimsRes = cloudRepository.appendClaims(claimsToSync)
            val latestChronicle = bridgeChronicles.value.firstOrNull()
            val chrRes = latestChronicle?.let { cloudRepository.saveChronicle(it) } ?: Result.success(Unit)

            val firstFailure = profileRes.exceptionOrNull()
                ?: snapRes.exceptionOrNull()
                ?: claimsRes.exceptionOrNull()
                ?: chrRes.exceptionOrNull()

            if (firstFailure != null) {
                _uiState.update {
                    it.copy(
                        cloudSync = it.cloudSync.copy(
                            status = CloudSyncStatus.ERROR,
                            lastError = firstFailure.localizedMessage ?: "Firestore sync failed."
                        ),
                        statusBanner = "Cloud sync error: ${firstFailure.localizedMessage ?: "check connection"}"
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        cloudSync = it.cloudSync.copy(
                            status = CloudSyncStatus.SYNCED,
                            lastSyncedAtMs = System.currentTimeMillis(),
                            lastError = null
                        ),
                        statusBanner = "Synced profile, snapshot & ${claimsToSync.size} claims to Firestore."
                    )
                }
            }
        }
    }

    fun restoreLatestCloudSnapshot() {
        val latest = latestCloudSnapshots.firstOrNull() ?: run {
            _uiState.update { it.copy(statusBanner = "No cloud snapshots found yet. Tap Sync Now first.") }
            return
        }
        viewModelScope.launch {
            val decoded = cloudRepository.decodeSnapshot(latest)
            _uiState.update {
                it.copy(
                    replayWorld = decoded,
                    replaySnapshotLabel = "Cloud · ${latest.label}",
                    isReplaying = true,
                    selectedDestination = AppDestination.WORLD,
                    statusBanner = "Loaded cloud preview \"${latest.label}\" (Tick ${latest.tick})."
                )
            }
        }
    }

    fun triggerBiospherePulse() {
        _uiState.update { state ->
            val pulsed = com.example.sim.BiosphereEvolutionEngine.triggerCatalyzePulse(
                current = state.liveWorld.biosphere,
                tick = state.liveWorld.tick,
                tiles = state.liveWorld.tiles,
                structures = state.liveWorld.structures
            )
            state.copy(
                liveWorld = state.liveWorld.copy(biosphere = pulsed),
                statusBanner = "UV+Si Catalyze Pulse triggered · ${pulsed.fauna.size} organisms, ${pulsed.totalMutations} mutations."
            )
        }
    }

    fun toggleCosmicMirror() {
        _uiState.update { state ->
            val next = !state.liveWorld.universe.mirrorPhysicsActive
            state.copy(
                liveWorld = state.liveWorld.copy(
                    universe = state.liveWorld.universe.copy(mirrorPhysicsActive = next)
                )
            )
        }
    }

    fun toggleInfiniteExpansion() {
        _uiState.update { state ->
            val next = !state.liveWorld.universe.infiniteExpansionActive
            state.copy(
                liveWorld = state.liveWorld.copy(
                    universe = state.liveWorld.universe.copy(infiniteExpansionActive = next)
                ),
                statusBanner = if (next) {
                    "FLRW ΛCDM infinite expansion resumed (ΩΛ=0.685, accelerating)."
                } else {
                    "Metric expansion paused at a(t)=${"%.4f".format(state.liveWorld.universe.scaleFactorA)}."
                }
            )
        }
    }

    fun triggerCosmicMacroEvent() {
        _uiState.update { state ->
            val outcome = com.example.sim.CosmicMacroEventEngine.triggerManualEvent(
                universe = state.liveWorld.universe,
                biosphere = state.liveWorld.biosphere,
                tick = state.liveWorld.tick
            )
            val ev = outcome.firedNewEvent
            state.copy(
                liveWorld = state.liveWorld.copy(
                    universe = outcome.universe,
                    biosphere = state.liveWorld.biosphere.copy(chemistry = outcome.chemistry)
                ),
                statusBanner = ev?.let { "Cosmic Event: ${it.type.label} — ${it.headline}" }
                    ?: "Cosmic event fired."
            )
        }
    }

    fun updateQuantumFieldTuning(
        expansionRateMultiplier: Float,
        darkEnergyOmegaLambda: Float,
        gravitationalConstantScale: Float,
        quantumCouplingAlphaScale: Float
    ) {
        _uiState.update { state ->
            val u = state.liveWorld.universe
            val nextExp = expansionRateMultiplier.coerceIn(0.0f, 4.0f)
            val nextLambda = darkEnergyOmegaLambda.coerceIn(0.10f, 1.40f)
            val nextG = gravitationalConstantScale.coerceIn(0.25f, 3.00f)
            val nextAlpha = quantumCouplingAlphaScale.coerceIn(0.50f, 2.00f)
            val updatedUniverse = u.copy(
                expansionRateMultiplier = nextExp,
                darkEnergyOmegaLambda = nextLambda,
                gravitationalConstantScale = nextG,
                quantumCouplingAlphaScale = nextAlpha,
                surfaceGravityMs2 = (com.example.model.KnownUniverseConstants.EARTH_GRAVITY_MS2.toFloat() * nextG),
                escapeVelocityKms = 11.186f * kotlin.math.sqrt(nextG),
                hubbleParameterNow = com.example.model.KnownUniverseConstants.HUBBLE_H0.toFloat() * nextExp,
                lastPhysicsEvent = "Tuned: H₀=${"%.2f".format(nextExp)}× · ΩΛ=${"%.2f".format(nextLambda)} · G=${"%.2f".format(nextG)}× · α=${"%.2f".format(nextAlpha)}×"
            )
            state.copy(liveWorld = state.liveWorld.copy(universe = updatedUniverse))
        }
    }

    fun resetQuantumFieldDefaults() {
        updateQuantumFieldTuning(
            expansionRateMultiplier = 1.0f,
            darkEnergyOmegaLambda = 0.685f,
            gravitationalConstantScale = 1.0f,
            quantumCouplingAlphaScale = 1.0f
        )
        _uiState.update { it.copy(statusBanner = "Quantum field constants restored to Planck SI defaults (1.0×).") }
    }

    fun toggleWormholeMeasurement(linkId: String, pairLabel: String) {
        _uiState.update { state ->
            val wasCollapsed = linkId in state.collapsedWormholeIds
            val nextCollapsed = if (wasCollapsed) {
                state.collapsedWormholeIds - linkId
            } else {
                state.collapsedWormholeIds + linkId
            }
            val nextBoosts = if (wasCollapsed) {
                state.wormholeFidelityBoosts + (linkId to ((state.wormholeFidelityBoosts[linkId] ?: 0f) + 0.05f).coerceAtMost(0.32f))
            } else {
                state.wormholeFidelityBoosts
            }
            state.copy(
                collapsedWormholeIds = nextCollapsed,
                wormholeFidelityBoosts = nextBoosts,
                statusBanner = if (wasCollapsed) {
                    "Re-entangled wormhole $pairLabel — non-local coherence restored."
                } else {
                    "Measured wormhole $pairLabel — Bell pair collapsed to classical limit."
                }
            )
        }
    }

    fun injectNonLocalWormholePulse(
        linkId: String,
        senderId: String,
        senderCodename: String,
        recipientId: String,
        recipientCodename: String
    ) {
        val current = _uiState.value
        if (current.safety.killSwitchActive) {
            _uiState.update { it.copy(statusBanner = "Kill-Switch active — non-local sync pulse blocked.") }
            return
        }
        val sender = current.liveWorld.agents.firstOrNull { it.agentId == senderId } ?: return
        val msg = SpatialMessage(
            messageId = "msg-er-${System.currentTimeMillis()}-${Random.nextInt(100, 999)}",
            tick = current.liveWorld.tick,
            senderId = senderId,
            senderCodename = senderCodename,
            recipientId = recipientId,
            channel = MessageChannel.COUNCIL,
            origin = sender.position,
            radius = 12f,
            intent = MessageIntent.GEMINI_PLAN,
            payload = "[ER=EPR SYNC] Phase-locked twin packet teleported $senderCodename ⟷ $recipientCodename.",
            ttlTicks = 14,
            sourceIsGemini = true
        )
        _uiState.update { state ->
            val boost = ((state.wormholeFidelityBoosts[linkId] ?: 0f) + 0.08f).coerceAtMost(0.35f)
            state.copy(
                liveWorld = state.liveWorld.copy(
                    recentMessages = (listOf(msg) + state.liveWorld.recentMessages).take(40)
                ),
                collapsedWormholeIds = state.collapsedWormholeIds - linkId,
                wormholeFidelityBoosts = state.wormholeFidelityBoosts + (linkId to boost),
                statusBanner = "ER=EPR sync pulse injected between $senderCodename & $recipientCodename."
            )
        }
        viewModelScope.launch { repository.recordMessages(listOf(msg)) }
    }

    fun reinjectCausalityLoop(spec: com.example.ui.components.CausalityReinjectionSpec) {
        if (refuseIfObserverOnly("Re-inject temporal causality loop from T${spec.snapshot.tick}")) return
        viewModelScope.launch {
            val baseWorld = repository.loadWorldState(spec.snapshot)
            val div = spec.divergenceScale.coerceIn(0.25f, 2.0f)

            // Mutate targeted agents' genomes in exact eighths; leave extraction & dominance locked
            val mutatedAgents = baseWorld.agents.map { agt ->
                if (spec.targetAgentId != null && agt.agentId != spec.targetAgentId) {
                    agt
                } else {
                    val g = agt.genome
                    val nextGenome = g.copy(
                        cooperationEighths = (g.cooperationEighths + spec.cooperationDeltaEighths).coerceIn(0, 8),
                        explorationEighths = (g.explorationEighths + spec.explorationDeltaEighths).coerceIn(0, 8),
                        careEighths = (g.careEighths + spec.careDeltaEighths).coerceIn(0, 8),
                        riskEighths = (g.riskEighths + spec.riskDeltaEighths).coerceIn(0, 8),
                        mutationCount = g.mutationCount + 1
                    )
                    val scopeTag = if (spec.targetAgentId == null) "ALL" else agt.codename
                    agt.copy(
                        genome = nextGenome,
                        workingMemory = "Causality loop T${spec.snapshot.tick} [$scopeTag/${spec.mutationBias.label} ${"%.1f".format(div)}x] injected.",
                        version = agt.version + 1
                    )
                }
            }

            // Apply lightweight tile / ecological shift matching the injected mutation bias
            val biasTiles = baseWorld.tiles.mapIndexed { idx, tile ->
                when (spec.mutationBias) {
                    com.example.model.MutationType.PLANT_FLORA -> if (idx % 3 == 0) {
                        tile.copy(floraDensity = (tile.floraDensity + 0.14f * div).coerceIn(0f, 1f))
                    } else tile
                    com.example.model.MutationType.HARVEST -> if (idx % 4 == 0) {
                        tile.copy(floraDensity = (tile.floraDensity - 0.08f * div).coerceIn(0.05f, 1f))
                    } else tile
                    else -> tile
                }
            }
            val biasStructures = baseWorld.structures.mapIndexed { idx, s ->
                when (spec.mutationBias) {
                    com.example.model.MutationType.REPAIR -> s.copy(integrity = (s.integrity + 14f * div).coerceIn(0f, 100f))
                    com.example.model.MutationType.UPGRADE -> if (idx % 2 == 0) s.copy(level = (s.level + 1).coerceAtMost(6)) else s
                    else -> s
                }
            }

            val biasHealthDelta = when (spec.mutationBias) {
                com.example.model.MutationType.PLANT_FLORA -> 5.0f
                com.example.model.MutationType.REPAIR -> 4.0f
                com.example.model.MutationType.UPGRADE -> 3.0f
                com.example.model.MutationType.CONSTRUCT -> 2.0f
                com.example.model.MutationType.HARVEST -> -2.0f
                com.example.model.MutationType.POLICY_BLOCK -> 0f
            }
            val netHealthShift = (
                (spec.cooperationDeltaEighths + spec.careDeltaEighths) * 1.9f +
                    spec.explorationDeltaEighths * 0.7f -
                    spec.riskDeltaEighths * 1.3f +
                    biasHealthDelta
                ) * div

            val nextHealth = (baseWorld.metrics.healthIndex + netHealthShift).coerceIn(18f, 100f)
            val nextEntropy = (baseWorld.metrics.entropy + spec.riskDeltaEighths * 2.4f * div - spec.careDeltaEighths * 1.6f * div).coerceIn(6f, 95f)
            val nextMetrics = baseWorld.metrics.copy(healthIndex = nextHealth, entropy = nextEntropy)

            val nextBiosphere = if (spec.triggerBioMutationWave) {
                com.example.sim.BiosphereEvolutionEngine.triggerCatalyzePulse(
                    current = baseWorld.biosphere,
                    tick = baseWorld.tick,
                    tiles = biasTiles,
                    structures = biasStructures
                )
            } else baseWorld.biosphere

            val actor = mutatedAgents.firstOrNull { spec.targetAgentId == null || it.agentId == spec.targetAgentId }
                ?: mutatedAgents.firstOrNull()
            val mutEvent = com.example.model.WorldMutationEvent(
                eventId = "mut-loop-${System.currentTimeMillis()}",
                tick = baseWorld.tick,
                actorAgentId = actor?.agentId ?: "SYSTEM",
                expectedVersion = actor?.version ?: 1,
                mutationType = spec.mutationBias,
                targetGx = actor?.position?.x?.toInt()?.coerceIn(0, baseWorld.gridSize - 1) ?: 4,
                targetGz = actor?.position?.z?.toInt()?.coerceIn(0, baseWorld.gridSize - 1) ?: 4,
                structureType = null,
                ecologicalDelta = "ΔH=${if (netHealthShift >= 0f) "+" else ""}${"%.1f".format(netHealthShift)}%",
                status = com.example.model.MutationStatus.COMMITTED,
                note = "Causality branch from T${spec.snapshot.tick} (C:${spec.cooperationDeltaEighths} E:${spec.explorationDeltaEighths} K:${spec.careDeltaEighths} R:${spec.riskDeltaEighths})"
            )
            val loopMsg = SpatialMessage(
                messageId = "msg-loop-${System.currentTimeMillis()}",
                tick = baseWorld.tick,
                senderId = actor?.agentId ?: "SYSTEM",
                senderCodename = actor?.codename ?: "TIMELINE",
                recipientId = null,
                channel = MessageChannel.BROADCAST,
                origin = actor?.position ?: Vec3(4.5f, 0.5f, 4.5f),
                radius = 12f,
                intent = MessageIntent.WARN_DECAY,
                payload = "[LOOP BRANCH T${spec.snapshot.tick}] Re-injected ${spec.mutationBias.label} vector at ${"%.2f".format(div)}× divergence.",
                ttlTicks = 16,
                sourceIsGemini = true
            )

            val branchedWorld = baseWorld.copy(
                agents = mutatedAgents,
                tiles = biasTiles,
                structures = biasStructures,
                metrics = nextMetrics,
                biosphere = nextBiosphere,
                healthHistory = (baseWorld.healthHistory + nextHealth).takeLast(48),
                entropyHistory = (baseWorld.entropyHistory + nextEntropy).takeLast(48),
                recentMutations = (listOf(mutEvent) + baseWorld.recentMutations).take(40),
                recentMessages = (listOf(loopMsg) + baseWorld.recentMessages).take(40)
            )
            val branchLabel = "Loop Branch · T${baseWorld.tick} (${spec.mutationBias.label})"
            repository.saveSnapshot(branchedWorld, branchLabel, isAutoCheckpoint = false)
            repository.recordMessages(listOf(loopMsg))
            repository.recordMutations(listOf(mutEvent))

            _uiState.update { state ->
                state.copy(
                    liveWorld = branchedWorld,
                    replayWorld = null,
                    replaySnapshotLabel = null,
                    isReplaying = false,
                    statusBanner = "Causality loop branched from T${spec.snapshot.tick} · Saved \"$branchLabel\"."
                )
            }
        }
    }

    fun prepareForSignOut() {
        cloudSyncJobs.forEach { it.cancel() }
        cloudSyncJobs.clear()
        simulationJob?.cancel()
        geminiJob?.cancel()
        aiAutonomyJob?.cancel()
        aiAutonomyJob = null
        chronicleJob?.cancel()
    }

    override fun onCleared() {
        prepareForSignOut()
        voiceController.shutdown()
        super.onCleared()
    }
}

package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.AgentLifecycleState
import com.example.model.AgentManifest
import com.example.model.ClaimLedgerEntry
import com.example.model.CognitionTraceStatus
import com.example.model.GeminiCognitionTrace
import com.example.model.MeridianState
import com.example.model.MutationStatus
import com.example.model.ProtocolBinding
import com.example.model.VocabularyFirewall
import com.example.model.WorldState
import com.example.ui.theme.AgentOsTheme
import com.example.ui.theme.JetBrainsMonoFontFamily

private enum class ProfilerTab(val label: String) {
    TRACES("Traces"),
    TRANSITIONS("Transitions"),
    LOGS("Logs")
}

private enum class LogCategory(val tag: String) {
    ALL("ALL"),
    AI("AI"),
    IPC("IPC"),
    MUT("MUT"),
    CLM("CLM")
}

private data class ProfilerLogRow(
    val id: String,
    val tick: Long,
    val category: LogCategory,
    val badge: String,
    val message: String,
    val detail: String? = null
)

private data class StateTransitionRow(
    val id: String,
    val tick: Long,
    val fromLabel: String,
    val toLabel: String,
    val outcome: String,
    val accentKey: String,
    val detail: String
)

/**
 * Detailed Agent Behavior Profiler Dialog visualizing real-time Gemini reasoning traces,
 * chronological state transitions, active subnetwork context, and unified log histories
 * for any selected multi-agent node inside the 3D viewport.
 */
@Composable
fun AgentBehaviorProfilerDialog(
    agent: AgentManifest,
    world: WorldState,
    traces: List<GeminiCognitionTrace>,
    claims: List<ClaimLedgerEntry>,
    protocolBindings: List<ProtocolBinding>,
    isThinking: Boolean,
    killSwitchActive: Boolean,
    isReplaying: Boolean,
    cleanBuyerFace: Boolean,
    onRunGemini: (String) -> Unit,
    onSpeakText: (String) -> Unit,
    onCopied: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val p = AgentOsTheme.palette
    val context = LocalContext.current
    val roleAccent = roleColor(agent.role, p)

    var activeTab by remember { mutableStateOf(ProfilerTab.TRACES) }
    var logFilter by remember { mutableStateOf(LogCategory.ALL) }
    var expandedTraceId by remember(agent.agentId) { mutableStateOf<String?>(null) }
    var copyNonce by remember { mutableIntStateOf(0) }

    val agentTraces = remember(traces, agent.agentId) {
        traces.filter { it.agentId == agent.agentId }
    }
    val agentMessages = remember(world.recentMessages, agent.agentId) {
        world.recentMessages.filter { it.senderId == agent.agentId || it.recipientId == agent.agentId }
    }
    val agentMutations = remember(world.recentMutations, agent.agentId) {
        world.recentMutations.filter { it.actorAgentId == agent.agentId }
    }
    val agentClaims = remember(claims, agent.agentId) {
        claims.filter { it.actorId == agent.agentId || it.summary.contains(agent.codename, ignoreCase = true) }
            .sortedByDescending { it.index }
            .take(30)
    }
    val agentBindings = remember(protocolBindings, agent.agentId) {
        protocolBindings.filter { it.sourceNodeId == agent.agentId || it.targetNodeId == agent.agentId }
    }
    val subnetwork = remember(world.tick, world.agents, protocolBindings, agent.agentId) {
        computeHierarchicalClusters(world, protocolBindings)
            .subnetworks
            .firstOrNull { agent.agentId in it.memberIds }
    }

    val transitions = remember(agentTraces, agentMutations, agent.lifecycle) {
        val list = mutableListOf<StateTransitionRow>()
        agentTraces.forEach { t ->
            val outcome = when (t.status) {
                CognitionTraceStatus.STREAMING -> "STREAMING"
                CognitionTraceStatus.FAILOVER_COMMITTED -> "FAILOVER"
                CognitionTraceStatus.FAILED -> "FAILED"
                CognitionTraceStatus.COMMITTED -> "COMMITTED"
            }
            list += StateTransitionRow(
                id = "tr-${t.traceId}",
                tick = t.tick,
                fromLabel = "IDLE",
                toLabel = t.action,
                outcome = outcome,
                accentKey = if (t.status == CognitionTraceStatus.FAILED) "error" else "aurora",
                detail = "${t.modelUsed} · ${t.latencyMs}ms · ${VocabularyFirewall.sanitizeForBuyerFace(t.taskLabel, cleanBuyerFace)}"
            )
        }
        agentMutations.forEach { m ->
            list += StateTransitionRow(
                id = "mu-${m.eventId}",
                tick = m.tick,
                fromLabel = agent.lifecycle.name.take(4),
                toLabel = m.mutationType.label,
                outcome = m.status.label,
                accentKey = when (m.status) {
                    MutationStatus.COMMITTED -> "secondary"
                    MutationStatus.CONFLICT_RESOLVED -> "tertiary"
                    MutationStatus.DENIED_POLICY -> "error"
                },
                detail = "@(${m.targetGx},${m.targetGz}) ${m.ecologicalDelta} · ${m.note}"
            )
        }
        list.sortedByDescending { it.tick }
    }

    val allLogs = remember(agentTraces, agentMessages, agentMutations, agentClaims, cleanBuyerFace) {
        val rows = mutableListOf<ProfilerLogRow>()
        agentTraces.forEach { t ->
            val summary = t.errorMessage
                ?: t.thoughtChain.firstOrNull()
                ?: t.taskLabel
            rows += ProfilerLogRow(
                id = "log-ai-${t.traceId}",
                tick = t.tick,
                category = LogCategory.AI,
                badge = t.status.label,
                message = VocabularyFirewall.sanitizeForBuyerFace("[${t.action}] $summary", cleanBuyerFace),
                detail = "${t.modelUsed} · ${t.latencyMs}ms · ${t.streamedChars}B${t.confidencePercent?.let { " · $it% conf" } ?: ""}"
            )
        }
        agentMessages.forEach { msg ->
            val dir = if (msg.senderId == agent.agentId) "TX" else "RX"
            rows += ProfilerLogRow(
                id = "log-ipc-${msg.messageId}",
                tick = msg.tick,
                category = LogCategory.IPC,
                badge = "$dir/${msg.channel.label}",
                message = VocabularyFirewall.sanitizeForBuyerFace(msg.payload, cleanBuyerFace),
                detail = "Intent: ${msg.intent.label}${if (msg.sourceIsGemini) " · Gemini-authored" else ""}"
            )
        }
        agentMutations.forEach { m ->
            rows += ProfilerLogRow(
                id = "log-mut-${m.eventId}",
                tick = m.tick,
                category = LogCategory.MUT,
                badge = m.mutationType.label,
                message = "@(${m.targetGx},${m.targetGz}) ${m.note}",
                detail = "${m.status.label} · ${m.ecologicalDelta}"
            )
        }
        agentClaims.forEach { c ->
            rows += ProfilerLogRow(
                id = "log-clm-${c.index}",
                tick = c.tick,
                category = LogCategory.CLM,
                badge = c.outcome,
                message = VocabularyFirewall.sanitizeForBuyerFace("#${c.index} ${c.summary}", cleanBuyerFace),
                detail = "Rule: ${c.ruleCited} · SHA ${c.entryHash.take(10)}…"
            )
        }
        rows.sortedByDescending { it.tick }
    }

    val filteredLogs = remember(allLogs, logFilter) {
        if (logFilter == LogCategory.ALL) allLogs else allLogs.filter { it.category == logFilter }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        HudPanel(
            borderColor = if (isThinking) p.auroraAccent else roleAccent.copy(alpha = 0.78f),
            backgroundColor = p.surfaceOverlay,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .padding(horizontal = 14.dp, vertical = 18.dp)
                .testTag("agent_behavior_profiler_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(roleAccent.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Psychology,
                                contentDescription = null,
                                tint = if (isThinking) p.auroraAccent else roleAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = agent.codename,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = p.textPrimary
                                )
                                StatusPill(agent.role.shortCode, roleAccent)
                                StatusPill(agent.lifecycle.label.uppercase(), lifecycleColor(agent.lifecycle, p), showDot = true)
                            }
                            Text(
                                text = "Behavior Profiler · v${agent.version}${subnetwork?.let { " · ${it.label}" } ?: ""}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = p.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("profiler_close_button")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close behavior profiler", tint = p.textMuted)
                        }
                    }

                    // Compact Live Vitals Strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusPill("ENRG ${agent.energy.toInt()}%", p.primary)
                        StatusPill("BAL ${MeridianState.formatTenths(agent.meridianTenths)}u", p.tertiary)
                        StatusPill("AI ${agentTraces.size}", p.auroraAccent)
                        StatusPill("LINKS ${agentBindings.count { it.enabled }}/${agentBindings.size}", p.secondary)
                        StatusPill("FIT ${agent.genome.attestedFitness}", p.primary)
                    }

                    // Action bar: Run Gemini Thought + Speak Summary + Copy Logs
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { onRunGemini(agent.agentId) },
                            enabled = !isThinking && !killSwitchActive && !isReplaying && agent.lifecycle == AgentLifecycleState.RUNNING,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = p.auroraAccent,
                                contentColor = p.voidDeep
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("profiler_run_gemini_button")
                        ) {
                            if (isThinking) {
                                CircularProgressIndicator(color = p.voidDeep, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Streaming…", style = MaterialTheme.typography.labelMedium)
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Run Gemini Trace", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                            }
                        }

                        IconButton(
                            onClick = {
                                val latest = agentTraces.firstOrNull()
                                val speech = if (latest != null) {
                                    "${agent.codename} latest plan: ${latest.action}. ${latest.thoughtChain.firstOrNull() ?: latest.taskLabel}"
                                } else {
                                    "${agent.codename} is ${agent.lifecycle.label}. Current task: ${agent.currentTask}"
                                }
                                onSpeakText(speech)
                            },
                            modifier = Modifier.testTag("profiler_speak_button")
                        ) {
                            Icon(Icons.Rounded.VolumeUp, contentDescription = "Speak agent profile summary", tint = p.primary)
                        }

                        IconButton(
                            onClick = {
                                val text = buildString {
                                    appendLine("=== AgentOS Behavior Profile: ${agent.codename} (${agent.agentId}) ===")
                                    appendLine("Role: ${agent.role.label} | Lifecycle: ${agent.lifecycle.label} | Energy: ${agent.energy.toInt()}%")
                                    appendLine("Working Memory: ${agent.workingMemory}")
                                    appendLine("\n--- Logs (${allLogs.size}) ---")
                                    allLogs.forEach { row ->
                                        appendLine("[T${row.tick}] [${row.category.tag}/${row.badge}] ${row.message}")
                                    }
                                }
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("${agent.codename} Profile", text))
                                copyNonce++
                                onCopied("Copied ${agent.codename} behavior profile & ${allLogs.size} log entries.")
                            },
                            modifier = Modifier.testTag("profiler_copy_button")
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy agent profile logs", tint = p.secondary)
                        }
                    }

                    // Section Tabs
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ProfilerTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            val count = when (tab) {
                                ProfilerTab.TRACES -> agentTraces.size
                                ProfilerTab.TRANSITIONS -> transitions.size
                                ProfilerTab.LOGS -> allLogs.size
                            }
                            FilterChip(
                                selected = selected,
                                onClick = { activeTab = tab },
                                label = {
                                    Text(
                                        text = "${tab.label} ($count)",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = roleAccent.copy(alpha = 0.22f),
                                    selectedLabelColor = roleAccent
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("profiler_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                HorizontalDivider(color = p.gridLine.copy(alpha = 0.45f))

                // Body
                when (activeTab) {
                    ProfilerTab.TRACES -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentPadding = PaddingValues(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Live Working Memory & Active Task Card
                            item {
                                HudInnerWell(borderColor = roleAccent.copy(alpha = 0.45f), cornerRadius = 12.dp) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = "CURRENT WORKING MEMORY",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontFamily = JetBrainsMonoFontFamily),
                                            color = roleAccent
                                        )
                                        Text(
                                            text = VocabularyFirewall.sanitizeForBuyerFace(agent.workingMemory, cleanBuyerFace),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = p.textPrimary
                                        )
                                        Text(
                                            text = "Task: ${VocabularyFirewall.sanitizeForBuyerFace(agent.currentTask, cleanBuyerFace)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = p.textMuted
                                        )
                                    }
                                }
                            }

                            // Confidence & Latency Trend Sparkline across traces
                            val scoredTraces = agentTraces.filter { it.confidencePercent != null }.reversed()
                            if (scoredTraces.size >= 2) {
                                item {
                                    ProfilerSparklineCard(
                                        confidences = scoredTraces.map { (it.confidencePercent ?: 0).toFloat() },
                                        latencies = scoredTraces.map { it.latencyMs.toFloat() }
                                    )
                                }
                            }

                            if (agentTraces.isEmpty()) {
                                item {
                                    HudInnerWell(borderColor = p.gridLine.copy(alpha = 0.5f), cornerRadius = 12.dp) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(20.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(Icons.Rounded.Psychology, contentDescription = null, tint = p.textMuted, modifier = Modifier.size(28.dp))
                                            Text(
                                                text = "No Gemini traces yet for ${agent.codename}.",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = p.textPrimary
                                            )
                                            Text(
                                                text = "Tap \"Run Gemini Trace\" above or enable AUTO AI to stream live reasoning steps.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = p.textMuted
                                            )
                                        }
                                    }
                                }
                            } else {
                                items(agentTraces, key = { it.traceId }) { trace ->
                                    val expanded = expandedTraceId == trace.traceId || trace.status == CognitionTraceStatus.STREAMING || trace == agentTraces.first()
                                    TraceProfilerCard(
                                        trace = trace,
                                        expanded = expanded,
                                        cleanBuyerFace = cleanBuyerFace,
                                        onToggleExpand = {
                                            expandedTraceId = if (expandedTraceId == trace.traceId) null else trace.traceId
                                        }
                                    )
                                }
                            }
                        }
                    }

                    ProfilerTab.TRANSITIONS -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentPadding = PaddingValues(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // 7-Trait Genome Profile Bars
                            item {
                                HudInnerWell(borderColor = p.primary.copy(alpha = 0.45f), cornerRadius = 12.dp) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "GENOME & SUBNETWORK STATE",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontFamily = JetBrainsMonoFontFamily),
                                                color = p.primary
                                            )
                                            StatusPill("G${agent.genome.generation}", p.tertiary)
                                        }
                                        val traits = listOf(
                                            Triple("Cooperation", agent.genome.cooperationEighths / 8f, p.secondary),
                                            Triple("Exploration", agent.genome.explorationEighths / 8f, p.primary),
                                            Triple("Care", agent.genome.careEighths / 8f, p.auroraAccent),
                                            Triple("Risk Tolerance", agent.genome.riskEighths / 8f, p.tertiary),
                                            Triple("Channeling", agent.genome.channelingWillingnessEighths / 8f, p.secondary),
                                            Triple("Extraction", agent.genome.extractionEighths / 8f, p.error),
                                            Triple("Dominance", agent.genome.dominanceEighths / 8f, p.error)
                                        )
                                        traits.forEach { (label, frac, tint) ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = p.textMuted,
                                                    modifier = Modifier.width(96.dp)
                                                )
                                                LinearProgressIndicator(
                                                    progress = { frac.coerceIn(0f, 1f) },
                                                    color = tint,
                                                    trackColor = p.voidDeep,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(5.dp)
                                                        .clip(RoundedCornerShape(3.dp))
                                                )
                                                Text(
                                                    text = "${(frac * 100).toInt()}%",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                                    color = tint,
                                                    modifier = Modifier.width(34.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (transitions.isEmpty()) {
                                item {
                                    Text(
                                        text = "No state transitions recorded yet for ${agent.codename}.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = p.textMuted,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            } else {
                                items(transitions, key = { it.id }) { row ->
                                    val accent = when (row.accentKey) {
                                        "error" -> p.error
                                        "tertiary" -> p.tertiary
                                        "aurora" -> p.auroraAccent
                                        else -> p.secondary
                                    }
                                    HudInnerWell(borderColor = accent.copy(alpha = 0.45f), cornerRadius = 10.dp) {
                                        Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                StatusPill("T${row.tick}", p.primary)
                                                Text(
                                                    text = "${row.fromLabel} → ${row.toLabel}",
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontWeight = FontWeight.Bold,
                                                        fontFamily = JetBrainsMonoFontFamily
                                                    ),
                                                    color = p.textPrimary,
                                                    modifier = Modifier.weight(1f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                StatusPill(row.outcome, accent)
                                            }
                                            Text(
                                                text = row.detail,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = p.textMuted
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    ProfilerTab.LOGS -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                LogCategory.entries.forEach { cat ->
                                    FilterChip(
                                        selected = logFilter == cat,
                                        onClick = { logFilter = cat },
                                        label = { Text(cat.tag, style = MaterialTheme.typography.labelSmall) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = p.primary.copy(alpha = 0.22f),
                                            selectedLabelColor = p.primary
                                        ),
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    )
                                }
                            }

                            LazyColumn(
                                modifier = Modifier.fillMaxWidth().weight(1f),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (filteredLogs.isEmpty()) {
                                    item {
                                        Row(
                                            modifier = Modifier.padding(16.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(Icons.Rounded.Terminal, contentDescription = null, tint = p.textMuted, modifier = Modifier.size(18.dp))
                                            Text("No ${logFilter.tag} logs captured yet.", style = MaterialTheme.typography.bodySmall, color = p.textMuted)
                                        }
                                    }
                                } else {
                                    items(filteredLogs, key = { it.id }) { row ->
                                        val tint = when (row.category) {
                                            LogCategory.AI -> p.auroraAccent
                                            LogCategory.IPC -> p.primary
                                            LogCategory.MUT -> p.secondary
                                            LogCategory.CLM -> p.tertiary
                                            LogCategory.ALL -> p.primary
                                        }
                                        Surface(
                                            color = p.voidDeep.copy(alpha = 0.72f),
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, tint.copy(alpha = 0.30f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = "T${row.tick.toString().padStart(3, '0')}",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                                        color = p.textMuted
                                                    )
                                                    StatusPill("${row.category.tag} · ${row.badge}", tint)
                                                }
                                                Text(
                                                    text = row.message,
                                                    style = MaterialTheme.typography.bodySmall.copy(
                                                        fontFamily = JetBrainsMonoFontFamily,
                                                        fontSize = 11.sp
                                                    ),
                                                    color = p.textPrimary.copy(alpha = 0.94f)
                                                )
                                                if (!row.detail.isNullOrBlank()) {
                                                    Text(
                                                        text = row.detail,
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontFamily = JetBrainsMonoFontFamily,
                                                            fontSize = 10.sp
                                                        ),
                                                        color = p.textMuted
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TraceProfilerCard(
    trace: GeminiCognitionTrace,
    expanded: Boolean,
    cleanBuyerFace: Boolean,
    onToggleExpand: () -> Unit
) {
    val p = AgentOsTheme.palette
    val statusColor = when (trace.status) {
        CognitionTraceStatus.STREAMING -> p.auroraAccent
        CognitionTraceStatus.COMMITTED -> p.secondary
        CognitionTraceStatus.FAILOVER_COMMITTED -> p.tertiary
        CognitionTraceStatus.FAILED -> p.error
    }

    HudInnerWell(
        borderColor = statusColor.copy(alpha = if (trace.status == CognitionTraceStatus.STREAMING) 0.85f else 0.45f),
        cornerRadius = 12.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggleExpand)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatusPill(trace.status.label, statusColor, showDot = trace.status == CognitionTraceStatus.STREAMING)
                StatusPill(trace.modelUsed, p.primary)
                if (trace.didFailover) {
                    StatusPill("FAILOVER", p.tertiary)
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = "${trace.latencyMs}ms",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = p.textMuted
                )
            }

            Text(
                text = "${trace.action}: ${VocabularyFirewall.sanitizeForBuyerFace(trace.taskLabel, cleanBuyerFace)}",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = p.textPrimary
            )

            trace.confidencePercent?.let { conf ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "CONF $conf%",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = statusColor
                    )
                    LinearProgressIndicator(
                        progress = { (conf / 100f).coerceIn(0f, 1f) },
                        color = statusColor,
                        trackColor = p.voidDeep,
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                    )
                    Text(
                        text = "${trace.streamedChars}B",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = p.textMuted
                    )
                }
            }

            if (expanded) {
                if (trace.thoughtChain.isNotEmpty()) {
                    Text(
                        text = "REASONING CHAIN",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontFamily = JetBrainsMonoFontFamily),
                        color = p.auroraAccent
                    )
                    trace.thoughtChain.forEachIndexed { idx, step ->
                        Text(
                            text = "${idx + 1}. ${VocabularyFirewall.sanitizeForBuyerFace(step, cleanBuyerFace)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = p.textPrimary.copy(alpha = 0.92f)
                        )
                    }
                }
                if (trace.actionPlan.isNotEmpty()) {
                    Text(
                        text = "ACTION PLAN",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontFamily = JetBrainsMonoFontFamily),
                        color = p.secondary
                    )
                    trace.actionPlan.forEachIndexed { idx, step ->
                        Text(
                            text = "▸ ${VocabularyFirewall.sanitizeForBuyerFace(step, cleanBuyerFace)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = p.textMuted
                        )
                    }
                }
                if (!trace.ipcMessage.isNullOrBlank()) {
                    Surface(
                        color = p.voidDeep.copy(alpha = 0.75f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "IPC [${trace.ipcChannel ?: "DIRECT"}/${trace.ipcIntent ?: "PLAN"}]: ${trace.ipcMessage}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = p.primary,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
                if (!trace.errorMessage.isNullOrBlank()) {
                    Text(
                        text = "ERROR: ${trace.errorMessage}",
                        style = MaterialTheme.typography.bodySmall,
                        color = p.error
                    )
                } else if (trace.rawStreamPreview.isNotBlank() && trace.status == CognitionTraceStatus.STREAMING) {
                    Text(
                        text = trace.rawStreamPreview,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp),
                        color = p.auroraAccent.copy(alpha = 0.85f),
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfilerSparklineCard(
    confidences: List<Float>,
    latencies: List<Float>
) {
    val p = AgentOsTheme.palette
    val maxLat = (latencies.maxOrNull() ?: 1000f).coerceAtLeast(100f)
    HudInnerWell(borderColor = p.auroraAccent.copy(alpha = 0.42f), cornerRadius = 12.dp) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.History, contentDescription = null, tint = p.auroraAccent, modifier = Modifier.size(14.dp))
                    Text(
                        text = "CONFIDENCE vs LATENCY",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontFamily = JetBrainsMonoFontFamily),
                        color = p.textPrimary
                    )
                }
                Text(
                    text = "AVG ${latencies.average().toInt()}ms",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = p.primary
                )
            }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                val w = size.width
                val h = size.height
                val step = if (confidences.size > 1) w / (confidences.size - 1) else w

                val confPath = Path()
                val latPath = Path()
                confidences.forEachIndexed { idx, c ->
                    val x = idx * step
                    val cy = h - ((c / 100f).coerceIn(0f, 1f) * (h - 8f)) - 4f
                    val ly = h - ((latencies.getOrElse(idx) { 0f } / maxLat).coerceIn(0f, 1f) * (h - 8f)) - 4f
                    if (idx == 0) {
                        confPath.moveTo(x, cy)
                        latPath.moveTo(x, ly)
                    } else {
                        confPath.lineTo(x, cy)
                        latPath.lineTo(x, ly)
                    }
                    drawCircle(color = p.auroraAccent, radius = 3.2f, center = Offset(x, cy))
                }
                drawPath(
                    path = confPath,
                    brush = Brush.horizontalGradient(listOf(p.primary, p.auroraAccent)),
                    style = Stroke(width = 2.4f, cap = StrokeCap.Round)
                )
                drawPath(
                    path = latPath,
                    color = p.tertiary.copy(alpha = 0.72f),
                    style = Stroke(width = 1.6f, cap = StrokeCap.Round)
                )
            }
        }
    }
}

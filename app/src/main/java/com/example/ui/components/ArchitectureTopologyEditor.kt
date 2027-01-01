package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AgentCapability
import com.example.model.AgentLifecycleState
import com.example.model.AgentManifest
import com.example.model.AgentRole
import com.example.model.MessageChannel
import com.example.model.MessageIntent
import com.example.model.ProtocolBinding
import com.example.model.WorldState
import com.example.ui.theme.AgentOsPalette
import com.example.ui.theme.AgentOsTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

data class SystemHubNode(
    val id: String,
    val shortLabel: String,
    val title: String,
    val description: String,
    val layerTag: String
)

val CoreSystemHubs = listOf(
    SystemHubNode("sys-scheduler", "L1", "L1 Kernel Scheduler", "Deterministic tick arbiter, lifecycle transitions, and observer C10 guardrails.", "KERNEL"),
    SystemHubNode("sys-ipc", "IPC", "L2 Spatial IPC Bus", "Routes DIRECT, COUNCIL, BROADCAST, and PROXIMITY peer packets across the 3D world.", "PROTOCOL"),
    SystemHubNode("sys-meridian", "1460u", "Meridian Energy Floor", "Conserved 14,600 integer-tenths pool enforcing non-extractive survival floor.", "ECONOMY"),
    SystemHubNode("sys-ledger", "SHA", "SHA-256 Claims Ledger", "Append-only hash-chained proof log recording refusals, builds, and transfers.", "AUDIT"),
    SystemHubNode("sys-ai", "AI", "Firebase AI Logic Core", "Streams Gemini structured thought chains, adaptive plans, and peer messages.", "COGNITION")
)

private fun channelColor(channel: MessageChannel, p: AgentOsPalette): Color = when (channel) {
    MessageChannel.DIRECT -> p.primary
    MessageChannel.COUNCIL -> p.auroraAccent
    MessageChannel.BROADCAST -> p.tertiary
    MessageChannel.PROXIMITY -> p.secondary
}

private fun nextChannel(ch: MessageChannel): MessageChannel {
    val list = MessageChannel.entries
    return list[(list.indexOf(ch) + 1) % list.size]
}

private fun nextIntent(intent: MessageIntent): MessageIntent {
    val list = MessageIntent.entries
    return list[(list.indexOf(intent) + 1) % list.size]
}

private fun hubColor(id: String, p: AgentOsPalette): Color = when (id) {
    "sys-scheduler" -> p.secondary
    "sys-ipc" -> p.primary
    "sys-meridian" -> p.tertiary
    "sys-ledger" -> p.error
    "sys-ai" -> p.auroraAccent
    else -> p.primary
}

private fun nodeDisplayName(nodeId: String, agents: List<AgentManifest>): String {
    agents.firstOrNull { it.agentId == nodeId }?.let { return it.codename }
    CoreSystemHubs.firstOrNull { it.id == nodeId }?.let { return it.shortLabel }
    return nodeId
}

/**
 * Interactive Architecture Blueprint Explorer allowing real-time inspection & editing
 * of multi-agent system nodes, relationships, and protocol bindings, wired directly
 * to Firebase AI Logic (Gemini) autonomy and the live 3D simulation world.
 */
@Composable
fun ArchitectureTopologyEditor(
    world: WorldState,
    bindings: List<ProtocolBinding>,
    aiAutonomyEnabled: Boolean,
    isGeminiThinking: Boolean,
    cleanBuyerFace: Boolean,
    observerOnlyMode: Boolean,
    onToggleAiAutonomy: (Boolean) -> Unit,
    onSpawnAgent: (AgentRole) -> Unit,
    onSetAgentLifecycle: (String, AgentLifecycleState) -> Unit,
    onSetAgentRole: (String, AgentRole) -> Unit,
    onToggleAgentCapability: (String, AgentCapability) -> Unit,
    onAddBinding: (String, String, MessageChannel, MessageIntent, String) -> Unit,
    onUpdateBinding: (ProtocolBinding) -> Unit,
    onDeleteBinding: (String) -> Unit,
    onFireBinding: (String) -> Unit,
    onTriggerGeminiForAgent: (String?, String?) -> Unit,
    onCopied: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = AgentOsTheme.palette
    val context = LocalContext.current

    var selectedNodeId by remember(world.agents.size) {
        mutableStateOf(world.agents.firstOrNull()?.agentId ?: "sys-ai")
    }
    var linkSourceId by remember { mutableStateOf<String?>(null) }
    var showExportDialog by remember { mutableStateOf(false) }

    val selectedAgent = world.agents.firstOrNull { it.agentId == selectedNodeId }
    val selectedHub = CoreSystemHubs.firstOrNull { it.id == selectedNodeId }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1) Header Controls: AI Autonomy Switch + Link Mode + Export JSON
        HudPanel(
            borderColor = if (aiAutonomyEnabled) p.auroraAccent.copy(alpha = 0.78f) else p.primary.copy(alpha = 0.45f),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("architecture_explorer_header")
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StatusPill(
                                text = if (aiAutonomyEnabled) "AI AUTONOMY LIVE" else "MANUAL AI",
                                accent = if (aiAutonomyEnabled) p.auroraAccent else p.primary,
                                showDot = true
                            )
                            StatusPill(
                                text = "${world.agents.size + CoreSystemHubs.size} NODES · ${bindings.count { it.enabled }}/${bindings.size} LINKS",
                                accent = p.secondary
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (cleanBuyerFace) "Live Multi-Agent Topology" else "Interactive Architecture Graph",
                            style = MaterialTheme.typography.titleMedium,
                            color = p.textPrimary
                        )
                        Text(
                            text = "Tap nodes to inspect/edit · Toggle Link Mode to wire live protocol bindings",
                            style = MaterialTheme.typography.bodySmall,
                            color = p.textMuted
                        )
                    }
                    Switch(
                        checked = aiAutonomyEnabled,
                        onCheckedChange = onToggleAiAutonomy,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = p.auroraAccent,
                            checkedThumbColor = p.voidDeep
                        ),
                        modifier = Modifier.testTag("blueprint_ai_autonomy_switch")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val linking = linkSourceId != null
                    OutlinedButton(
                        onClick = {
                            linkSourceId = if (linking) null else selectedNodeId
                        },
                        border = BorderStroke(
                            1.dp,
                            if (linking) p.tertiary else p.primary.copy(alpha = 0.65f)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("blueprint_link_mode_button")
                    ) {
                        Icon(
                            Icons.Rounded.Link,
                            contentDescription = null,
                            tint = if (linking) p.tertiary else p.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (linking) "Cancel Link" else "Wire Link",
                            color = if (linking) p.tertiary else p.primary,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }

                    OutlinedButton(
                        onClick = { showExportDialog = true },
                        border = BorderStroke(1.dp, p.secondary.copy(alpha = 0.72f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("blueprint_export_json_button")
                    ) {
                        Icon(
                            Icons.Rounded.Download,
                            contentDescription = "Export blueprint JSON config file",
                            tint = p.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text("Export JSON", color = p.secondary, style = MaterialTheme.typography.labelMedium)
                    }
                }

                if (linkSourceId != null) {
                    HudInnerWell(borderColor = p.tertiary.copy(alpha = 0.55f), cornerRadius = 10.dp) {
                        Text(
                            text = "LINK MODE: Tap any destination node on the graph to create a live binding from ${nodeDisplayName(linkSourceId!!, world.agents)}.",
                            style = MaterialTheme.typography.labelSmall,
                            color = p.tertiary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }

        if (showExportDialog) {
            TopologyExportDialog(
                world = world,
                bindings = bindings,
                cleanBuyerFace = cleanBuyerFace,
                observerOnlyMode = observerOnlyMode,
                aiAutonomyEnabled = aiAutonomyEnabled,
                onDismiss = { showExportDialog = false },
                onStatusMessage = onCopied
            )
        }

        // 2) Live Interactive 2D Constellation Graph Canvas
        ArchitectureTopologyCanvas(
            agents = world.agents,
            bindings = bindings,
            selectedNodeId = selectedNodeId,
            linkSourceId = linkSourceId,
            onTapNode = { tappedId ->
                val src = linkSourceId
                if (src != null && src != tappedId) {
                    val srcName = nodeDisplayName(src, world.agents)
                    val dstName = nodeDisplayName(tappedId, world.agents)
                    onAddBinding(
                        src,
                        tappedId,
                        MessageChannel.DIRECT,
                        MessageIntent.GEMINI_PLAN,
                        "$srcName → $dstName sync"
                    )
                    linkSourceId = null
                    selectedNodeId = tappedId
                } else {
                    selectedNodeId = tappedId
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
                .testTag("architecture_topology_canvas")
        )

        // Legend Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MessageChannel.entries.forEach { ch ->
                val c = channelColor(ch, p)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(c))
                    Text(ch.label, style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                }
            }
        }

        // 3) Quick Spawn New Agent Nodes Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "SPAWN NODE:",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = p.textMuted
            )
            AgentRole.entries.forEach { role ->
                val rc = roleColor(role, p)
                Surface(
                    color = rc.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, rc.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSpawnAgent(role) }
                        .testTag("blueprint_spawn_${role.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Spawn ${role.label}", tint = rc, modifier = Modifier.size(14.dp))
                        Text(role.shortCode, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = rc)
                    }
                }
            }
        }

        // 4) Selected Node Inspector & Real-Time Editor
        if (selectedAgent != null) {
            AgentNodeEditorCard(
                agent = selectedAgent,
                isThinking = isGeminiThinking,
                observerOnlyMode = observerOnlyMode,
                onSetLifecycle = { onSetAgentLifecycle(selectedAgent.agentId, it) },
                onSetRole = { onSetAgentRole(selectedAgent.agentId, it) },
                onToggleCapability = { onToggleAgentCapability(selectedAgent.agentId, it) },
                onStartLink = { linkSourceId = selectedAgent.agentId },
                onRunAi = {
                    onTriggerGeminiForAgent(
                        selectedAgent.agentId,
                        "Analyze your current live protocol bindings and emit an adaptive behavior plan with peer coordination."
                    )
                }
            )
        } else if (selectedHub != null) {
            val hc = hubColor(selectedHub.id, p)
            val edgeCount = bindings.count { it.sourceNodeId == selectedHub.id || it.targetNodeId == selectedHub.id }
            HudPanel(
                borderColor = hc.copy(alpha = 0.68f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(selectedHub.layerTag, hc, showDot = true)
                        StatusPill("$edgeCount BOUND EDGES", p.primary)
                    }
                    Text(selectedHub.title, style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                    Text(selectedHub.description, style = MaterialTheme.typography.bodySmall, color = p.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { linkSourceId = selectedHub.id },
                            border = BorderStroke(1.dp, hc.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Rounded.Link, contentDescription = null, tint = hc, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Link From ${selectedHub.shortLabel}", color = hc, style = MaterialTheme.typography.labelSmall)
                        }
                        if (selectedHub.id == "sys-ai") {
                            Button(
                                onClick = {
                                    onTriggerGeminiForAgent(
                                        null,
                                        "Autonomous system check triggered from Firebase AI Logic Hub."
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = p.auroraAccent, contentColor = p.voidDeep),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Run Gemini", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                            }
                        }
                    }
                }
            }
        }

        // 5) Real-Time Protocol Bindings Editor List
        SectionHeader(
            title = "Active Protocol Bindings",
            subtitle = "Edit routing channel, intent, priority, or fire live packets into the 3D world"
        )

        val visibleBindings = remember(bindings, selectedNodeId) {
            val linked = bindings.filter { it.sourceNodeId == selectedNodeId || it.targetNodeId == selectedNodeId }
            val others = bindings.filterNot { it.sourceNodeId == selectedNodeId || it.targetNodeId == selectedNodeId }
            linked + others
        }

        visibleBindings.forEach { binding ->
            val highlighted = binding.sourceNodeId == selectedNodeId || binding.targetNodeId == selectedNodeId
            ProtocolBindingCard(
                binding = binding,
                sourceName = nodeDisplayName(binding.sourceNodeId, world.agents),
                targetName = nodeDisplayName(binding.targetNodeId, world.agents),
                highlighted = highlighted,
                onUpdate = onUpdateBinding,
                onFire = { onFireBinding(binding.bindingId) },
                onAiTest = {
                    val agentId = world.agents.firstOrNull {
                        it.agentId == binding.sourceNodeId || it.agentId == binding.targetNodeId
                    }?.agentId
                    onTriggerGeminiForAgent(
                        agentId,
                        "Test protocol binding '${binding.label}' (${binding.channel.name}/${binding.intent.name}) between ${nodeDisplayName(binding.sourceNodeId, world.agents)} and ${nodeDisplayName(binding.targetNodeId, world.agents)}. Emit a matching peer message and adaptive log."
                    )
                },
                onDelete = { onDeleteBinding(binding.bindingId) }
            )
        }
    }
}

@Composable
private fun AgentNodeEditorCard(
    agent: AgentManifest,
    isThinking: Boolean,
    observerOnlyMode: Boolean,
    onSetLifecycle: (AgentLifecycleState) -> Unit,
    onSetRole: (AgentRole) -> Unit,
    onToggleCapability: (AgentCapability) -> Unit,
    onStartLink: () -> Unit,
    onRunAi: () -> Unit
) {
    val p = AgentOsTheme.palette
    val accent = roleColor(agent.role, p)

    HudPanel(
        borderColor = accent.copy(alpha = 0.72f),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("blueprint_node_editor_${agent.agentId}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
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
                        StatusPill(agent.lifecycle.label.uppercase(), lifecycleColor(agent.lifecycle, p), showDot = true)
                    }
                    Text(
                        text = "${agent.agentId} · ENRG ${agent.energy.toInt()}% · AI×${agent.aiDrivenCount}",
                        style = MaterialTheme.typography.labelSmall,
                        color = p.textMuted
                    )
                }
                OutlinedButton(
                    onClick = onStartLink,
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Rounded.Link, contentDescription = "Wire new binding", tint = accent, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Link", color = accent, style = MaterialTheme.typography.labelSmall)
                }
            }

            if (observerOnlyMode) {
                Text(
                    text = "Observer Mode (C10) active — disable in top bar to apply live node mutations.",
                    style = MaterialTheme.typography.labelSmall,
                    color = p.tertiary
                )
            }

            // Lifecycle Selector
            Text("LIFECYCLE", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    AgentLifecycleState.RUNNING,
                    AgentLifecycleState.HIBERNATING,
                    AgentLifecycleState.QUARANTINED
                ).forEach { st ->
                    val c = lifecycleColor(st, p)
                    FilterChip(
                        selected = agent.lifecycle == st,
                        onClick = { onSetLifecycle(st) },
                        label = { Text(st.label, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = c.copy(alpha = 0.22f),
                            selectedLabelColor = c
                        ),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                }
            }

            // Role Selector
            Text("ROLE BINDING", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AgentRole.entries.forEach { role ->
                    val rc = roleColor(role, p)
                    FilterChip(
                        selected = agent.role == role,
                        onClick = { onSetRole(role) },
                        label = { Text(role.label, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = rc.copy(alpha = 0.22f),
                            selectedLabelColor = rc
                        ),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                }
            }

            // Capability Scopes
            Text("CAPABILITY SCOPES", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AgentCapability.entries.forEach { cap ->
                    val active = cap in agent.capabilities
                    FilterChip(
                        selected = active,
                        onClick = { onToggleCapability(cap) },
                        label = { Text(cap.scope, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = p.primary.copy(alpha = 0.2f),
                            selectedLabelColor = p.primary
                        ),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                }
            }

            Button(
                onClick = onRunAi,
                enabled = !isThinking,
                colors = ButtonDefaults.buttonColors(
                    containerColor = p.auroraAccent,
                    contentColor = p.voidDeep
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("blueprint_run_ai_for_node")
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isThinking) "Gemini reasoning…" else "Run Firebase AI Logic Thought (${agent.codename})",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}

@Composable
private fun ProtocolBindingCard(
    binding: ProtocolBinding,
    sourceName: String,
    targetName: String,
    highlighted: Boolean,
    onUpdate: (ProtocolBinding) -> Unit,
    onFire: () -> Unit,
    onAiTest: () -> Unit,
    onDelete: () -> Unit
) {
    val p = AgentOsTheme.palette
    val chColor = channelColor(binding.channel, p)

    HudPanel(
        borderColor = when {
            !binding.enabled -> p.gridLine.copy(alpha = 0.42f)
            highlighted -> chColor.copy(alpha = 0.72f)
            else -> p.gridLine.copy(alpha = 0.6f)
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("binding_card_${binding.bindingId}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$sourceName  →  $targetName",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (binding.enabled) p.textPrimary else p.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${binding.label} · ${binding.packetsSent} pkts",
                        style = MaterialTheme.typography.labelSmall,
                        color = p.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Switch(
                    checked = binding.enabled,
                    onCheckedChange = { onUpdate(binding.copy(enabled = it)) },
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = chColor,
                        checkedThumbColor = p.voidDeep
                    )
                )
            }

            // Inline Channel / Intent / Priority Editors
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = chColor.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, chColor.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { onUpdate(binding.copy(channel = nextChannel(binding.channel))) }
                ) {
                    Text(
                        text = "CH: ${binding.channel.label}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = chColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
                Surface(
                    color = p.surfaceElevated.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, p.borderSpecStart.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { onUpdate(binding.copy(intent = nextIntent(binding.intent))) }
                ) {
                    Text(
                        text = binding.intent.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = p.textPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
                Surface(
                    color = p.tertiary.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, p.tertiary.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(999.dp))
                        .clickable {
                            val nextPrio = if (binding.priority >= 3) 1 else binding.priority + 1
                            onUpdate(binding.copy(priority = nextPrio))
                        }
                ) {
                    Text(
                        text = "P${binding.priority}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = p.tertiary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // Action Row: Fire Packet, AI Test, Delete
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onFire,
                    enabled = binding.enabled,
                    border = BorderStroke(1.dp, chColor.copy(alpha = 0.65f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Send, contentDescription = null, tint = chColor, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Fire Packet", color = chColor, style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = onAiTest,
                    enabled = binding.enabled,
                    border = BorderStroke(1.dp, p.auroraAccent.copy(alpha = 0.65f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = p.auroraAccent, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("AI Test", color = p.auroraAccent, style = MaterialTheme.typography.labelSmall)
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete protocol binding",
                        tint = p.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ArchitectureTopologyCanvas(
    agents: List<AgentManifest>,
    bindings: List<ProtocolBinding>,
    selectedNodeId: String,
    linkSourceId: String?,
    onTapNode: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = AgentOsTheme.palette
    val infinite = rememberInfiniteTransition(label = "topology_pulse")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pkt_phase"
    )

    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = 21f
        }
    }

    var cachedPositions by remember { mutableStateOf<Map<String, Offset>>(emptyMap()) }

    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.radialGradient(
                    colors = listOf(p.surfaceElevated.copy(alpha = 0.55f), p.voidDeep.copy(alpha = 0.92f))
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(colors = listOf(p.borderSpecStart, p.borderSpecEnd)),
                shape = RoundedCornerShape(16.dp)
            )
            .pointerInput(agents.size, bindings.size, linkSourceId) {
                detectTapGestures { tap ->
                    val hit = cachedPositions.entries
                        .map { it.key to hypot(it.value.x - tap.x, it.value.y - tap.y) }
                        .filter { it.second <= 58f }
                        .minByOrNull { it.second }
                        ?.first
                    if (hit != null) {
                        onTapNode(hit)
                    }
                }
            }
    ) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val innerR = minOf(size.width, size.height) * 0.21f
        val outerR = minOf(size.width, size.height) * 0.40f

        // Orbital guide rings
        drawCircle(
            color = p.gridLine.copy(alpha = 0.45f),
            radius = innerR,
            center = Offset(cx, cy),
            style = Stroke(width = 1.2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 7f)))
        )
        drawCircle(
            color = p.gridLine.copy(alpha = 0.35f),
            radius = outerR,
            center = Offset(cx, cy),
            style = Stroke(width = 1.2f)
        )

        val positions = LinkedHashMap<String, Offset>()
        CoreSystemHubs.forEachIndexed { idx, hub ->
            val ang = (-PI / 2.0 + idx * (2.0 * PI / CoreSystemHubs.size)).toFloat()
            positions[hub.id] = Offset(cx + cos(ang) * innerR, cy + sin(ang) * innerR)
        }
        agents.forEachIndexed { idx, agt ->
            val ang = (-PI / 2.0 + idx * (2.0 * PI / agents.size.coerceAtLeast(1)) + 0.35).toFloat()
            positions[agt.agentId] = Offset(cx + cos(ang) * outerR, cy + sin(ang) * outerR)
        }
        cachedPositions = positions

        // Directed relationship edges & glowing packets
        bindings.forEachIndexed { idx, binding ->
            val s = positions[binding.sourceNodeId] ?: return@forEachIndexed
            val d = positions[binding.targetNodeId] ?: return@forEachIndexed
            val active = binding.enabled
            val focused = binding.sourceNodeId == selectedNodeId || binding.targetNodeId == selectedNodeId
            val edgeColor = channelColor(binding.channel, p)

            val mid = Offset(
                x = (s.x + d.x) * 0.5f + (d.y - s.y) * 0.14f,
                y = (s.y + d.y) * 0.5f - (d.x - s.x) * 0.14f
            )
            val path = Path().apply {
                moveTo(s.x, s.y)
                quadraticTo(mid.x, mid.y, d.x, d.y)
            }
            if (active && focused) {
                drawPath(
                    path = path,
                    color = edgeColor.copy(alpha = 0.24f),
                    style = Stroke(width = 7f, cap = StrokeCap.Round)
                )
            }
            drawPath(
                path = path,
                color = edgeColor.copy(
                    alpha = when {
                        !active -> 0.18f
                        focused -> 0.85f
                        else -> 0.42f
                    }
                ),
                style = Stroke(
                    width = if (focused && active) 2.5f else 1.4f,
                    cap = StrokeCap.Round,
                    pathEffect = if (!active) PathEffect.dashPathEffect(floatArrayOf(4f, 6f)) else null
                )
            )
            if (active) {
                val t = (phase + idx * 0.17f) % 1f
                val inv = 1f - t
                val pt = Offset(
                    inv * inv * s.x + 2f * inv * t * mid.x + t * t * d.x,
                    inv * inv * s.y + 2f * inv * t * mid.y + t * t * d.y
                )
                drawCircle(color = edgeColor.copy(alpha = 0.55f), radius = if (focused) 7f else 5f, center = pt)
                drawCircle(color = Color.White, radius = if (focused) 2.8f else 2.0f, center = pt)
            }
        }

        // Render Core System Hub Nodes (inner ring)
        CoreSystemHubs.forEach { hub ->
            val pos = positions[hub.id] ?: return@forEach
            val c = hubColor(hub.id, p)
            val isSel = hub.id == selectedNodeId
            val isLinkSrc = hub.id == linkSourceId
            val r = if (isSel || isLinkSrc) 24f else 20f
            drawCircle(
                brush = Brush.radialGradient(colors = listOf(c.copy(alpha = 0.34f), Color.Transparent), center = pos, radius = r * 1.9f),
                radius = r * 1.9f,
                center = pos
            )
            drawCircle(color = p.voidDeep, radius = r, center = pos)
            drawCircle(
                color = if (isLinkSrc) p.tertiary else c,
                radius = r,
                center = pos,
                style = Stroke(width = if (isSel || isLinkSrc) 3.2f else 1.8f)
            )
            labelPaint.color = (if (isLinkSrc) p.tertiary else p.textPrimary).toArgb()
            labelPaint.textSize = 18f
            drawContext.canvas.nativeCanvas.drawText(hub.shortLabel, pos.x, pos.y + 6f, labelPaint)
        }

        // Render Embodied Agent Nodes (outer ring)
        agents.forEach { agt ->
            val pos = positions[agt.agentId] ?: return@forEach
            val c = roleColor(agt.role, p)
            val isSel = agt.agentId == selectedNodeId
            val isLinkSrc = agt.agentId == linkSourceId
            val r = if (isSel || isLinkSrc) 26f else 21f
            drawCircle(
                brush = Brush.radialGradient(colors = listOf(c.copy(alpha = 0.38f), Color.Transparent), center = pos, radius = r * 2.0f),
                radius = r * 2.0f,
                center = pos
            )
            drawCircle(color = p.voidDeep, radius = r, center = pos)
            drawCircle(
                color = if (isLinkSrc) p.tertiary else c,
                radius = r,
                center = pos,
                style = Stroke(width = if (isSel || isLinkSrc) 3.4f else 2.0f)
            )
            labelPaint.color = p.textPrimary.toArgb()
            labelPaint.textSize = 17f
            drawContext.canvas.nativeCanvas.drawText(agt.role.shortCode, pos.x, pos.y + 6f, labelPaint)
            labelPaint.color = c.toArgb()
            labelPaint.textSize = 16f
            drawContext.canvas.nativeCanvas.drawText(agt.codename.take(8), pos.x, pos.y + r + 18f, labelPaint)
        }
    }
}

private fun buildTopologyJson(agents: List<AgentManifest>, bindings: List<ProtocolBinding>): String {
    val root = JSONObject()
    val nodesArr = JSONArray()
    CoreSystemHubs.forEach { h ->
        nodesArr.put(JSONObject().put("id", h.id).put("type", "SYSTEM_HUB").put("layer", h.layerTag).put("title", h.title))
    }
    agents.forEach { a ->
        nodesArr.put(
            JSONObject()
                .put("id", a.agentId)
                .put("type", "AGENT")
                .put("codename", a.codename)
                .put("role", a.role.name)
                .put("lifecycle", a.lifecycle.name)
                .put("capabilities", JSONArray(a.capabilities.map { it.scope }))
        )
    }
    val edgesArr = JSONArray()
    bindings.forEach { b ->
        edgesArr.put(
            JSONObject()
                .put("id", b.bindingId)
                .put("source", b.sourceNodeId)
                .put("target", b.targetNodeId)
                .put("channel", b.channel.name)
                .put("intent", b.intent.name)
                .put("priority", b.priority)
                .put("enabled", b.enabled)
                .put("packetsSent", b.packetsSent)
        )
    }
    root.put("nodes", nodesArr)
    root.put("protocolBindings", edgesArr)
    return root.toString(2)
}

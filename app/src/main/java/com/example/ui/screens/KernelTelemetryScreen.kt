package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AgentCapability
import com.example.model.AgentLifecycleState
import com.example.model.AgentManifest
import com.example.model.AgentRole
import com.example.model.MutationStatus
import com.example.model.SpatialMessage
import com.example.model.WorldMutationEvent
import com.example.ui.components.HudPanel
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.lifecycleColor
import com.example.ui.components.roleColor
import com.example.ui.theme.BioEmerald
import com.example.ui.theme.CyanSignal
import com.example.ui.theme.GridLine
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.ThermalCoral
import com.example.ui.theme.VioletCouncil
import com.example.viewmodel.AgentOsUiState

@Composable
fun KernelTelemetryScreen(
    uiState: AgentOsUiState,
    onSpawnAgent: (AgentRole) -> Unit,
    onSetLifecycle: (String, AgentLifecycleState) -> Unit,
    onToggleCapability: (String, AgentCapability) -> Unit,
    onToggleKillSwitch: () -> Unit,
    onToggleAutoThrottle: (Boolean) -> Unit,
    onToggleAutoCouncil: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val world = uiState.displayedWorld
    var feedFilter by remember { mutableIntStateOf(0) } // 0=IPC, 1=Mutations

    val p = com.example.ui.theme.AgentOsTheme.palette
    LazyColumn(
        modifier = modifier
            .fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Kernel & Telemetry",
                    style = MaterialTheme.typography.headlineSmall,
                    color = p.textPrimary
                )
                Text(
                    text = "L1 Scheduler · L2 Spatial IPC · L5 Safety Guardrails",
                    style = MaterialTheme.typography.labelSmall,
                    color = CyanSignal
                )
            }
        }

        // Governance & Safety Gate Card
        item {
            HudPanel(
                borderColor = if (uiState.safety.killSwitchActive) ThermalCoral else GridLine,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = null,
                            tint = if (uiState.safety.killSwitchActive) ThermalCoral else BioEmerald,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Governance & Guardrails",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        StatusPill(
                            text = if (uiState.safety.killSwitchActive) "LOCKED" else if (uiState.safety.throttledNow) "THROTTLED" else "NOMINAL",
                            accent = if (uiState.safety.killSwitchActive) ThermalCoral else if (uiState.safety.throttledNow) SolarAmber else BioEmerald,
                            showDot = true
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        SafetyMetric("OCC CONFLICTS", "${uiState.safety.totalConflictsResolved}", CyanSignal)
                        SafetyMetric("POLICY DENIALS", "${uiState.safety.totalPolicyDenials}", SolarAmber)
                        SafetyMetric("IPC RATE", "${"%.1f".format(world.metrics.activeIpcRate)}/s", VioletCouncil)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Entropy Auto-Throttle", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            Text("Clamps movement & build speed when entropy > 62%", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                        }
                        Switch(
                            checked = uiState.safety.autoThrottleEnabled,
                            onCheckedChange = onToggleAutoThrottle,
                            colors = SwitchDefaults.colors(checkedTrackColor = BioEmerald)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-Council (Gemini)", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            Text("Periodic structured AI plan turn every 14 ticks", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                        }
                        Switch(
                            checked = uiState.autoCouncilEnabled,
                            onCheckedChange = onToggleAutoCouncil,
                            colors = SwitchDefaults.colors(checkedTrackColor = VioletCouncil)
                        )
                    }

                    Button(
                        onClick = onToggleKillSwitch,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (uiState.safety.killSwitchActive) BioEmerald else ThermalCoral,
                            contentColor = ObsidianVoid
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("kernel_kill_switch_button")
                    ) {
                        Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (uiState.safety.killSwitchActive) "Disengage Kill-Switch & Resume" else "Engage Emergency Kill-Switch",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }

        // Spawn process bar
        item {
            SectionHeader(
                title = "Agent Process Table (${world.agents.size})",
                subtitle = "Tap capabilities to test CBAC sandboxing in real time"
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AgentRole.entries.forEach { role ->
                    OutlinedButton(
                        onClick = { onSpawnAgent(role) },
                        border = BorderStroke(1.dp, roleColor(role).copy(alpha = 0.6f)),
                        modifier = Modifier.testTag("spawn_${role.name.lowercase()}_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = roleColor(role), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(role.label, color = roleColor(role), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        items(world.agents, key = { it.agentId }) { agent ->
            AgentProcessCard(
                agent = agent,
                onSetLifecycle = { onSetLifecycle(agent.agentId, it) },
                onToggleCapability = { onToggleCapability(agent.agentId, it) }
            )
        }

        // IPC & Mutation Event Stream
        item {
            Spacer(Modifier.height(4.dp))
            SectionHeader(
                title = "Live Bus Telemetry",
                subtitle = "Low-latency SpatialMessage & OCC WorldMutationEvent log"
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = feedFilter == 0,
                    onClick = { feedFilter = 0 },
                    label = { Text("IPC Messages (${world.recentMessages.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CyanSignal.copy(alpha = 0.2f),
                        selectedLabelColor = CyanSignal
                    ),
                    modifier = Modifier.testTag("filter_ipc_chip")
                )
                FilterChip(
                    selected = feedFilter == 1,
                    onClick = { feedFilter = 1 },
                    label = { Text("Mutations (${world.recentMutations.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = BioEmerald.copy(alpha = 0.2f),
                        selectedLabelColor = BioEmerald
                    ),
                    modifier = Modifier.testTag("filter_mutations_chip")
                )
            }
        }

        if (feedFilter == 0) {
            items(world.recentMessages.take(20), key = { it.messageId }) { msg ->
                SpatialMessageRow(msg)
            }
        } else {
            items(world.recentMutations.take(20), key = { it.eventId }) { mut ->
                MutationEventRow(mut)
            }
        }
    }
}

@Composable
private fun SafetyMetric(label: String, value: String, accent: androidx.compose.ui.graphics.Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
        Text(value, style = MaterialTheme.typography.titleLarge, color = accent)
    }
}

@Composable
private fun AgentProcessCard(
    agent: AgentManifest,
    onSetLifecycle: (AgentLifecycleState) -> Unit,
    onToggleCapability: (AgentCapability) -> Unit
) {
    val accent = roleColor(agent.role)
    val frac = (agent.tokensUsed.toFloat() / agent.tokenBudget.coerceAtLeast(1)).coerceIn(0f, 1f)

    HudPanel(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(agent.codename, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        StatusPill(agent.role.shortCode, accent)
                        if (agent.aiDrivenCount > 0) {
                            StatusPill("AI×${agent.aiDrivenCount}", VioletCouncil)
                        }
                    }
                    Text(
                        text = "${agent.currentTask} · v${agent.version}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
                StatusPill(agent.lifecycle.label.uppercase(), lifecycleColor(agent.lifecycle), showDot = true)
            }

            LinearProgressIndicator(
                progress = { frac },
                color = accent,
                trackColor = ObsidianElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
            )

            // Capability lease chips (interactive CBAC toggles)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AgentCapability.entries.forEach { cap ->
                    val granted = cap in agent.capabilities
                    FilterChip(
                        selected = granted,
                        onClick = { onToggleCapability(cap) },
                        label = {
                            Text(
                                text = cap.scope,
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        leadingIcon = if (granted) {
                            { Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(13.dp)) }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accent.copy(alpha = 0.16f),
                            selectedLabelColor = accent,
                            selectedLeadingIconColor = accent
                        )
                    )
                }
            }

            // Lifecycle actions
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val primaryNext = if (agent.lifecycle == AgentLifecycleState.RUNNING) {
                    AgentLifecycleState.HIBERNATING
                } else AgentLifecycleState.RUNNING

                LifecycleChipButton(
                    label = if (primaryNext == AgentLifecycleState.RUNNING) "Resume" else "Hibernate",
                    accent = BioEmerald,
                    onClick = { onSetLifecycle(primaryNext) }
                )
                LifecycleChipButton(
                    label = "Quarantine",
                    accent = SolarAmber,
                    onClick = { onSetLifecycle(AgentLifecycleState.QUARANTINED) }
                )
                LifecycleChipButton(
                    label = "Terminate",
                    accent = ThermalCoral,
                    onClick = { onSetLifecycle(AgentLifecycleState.TERMINATED) }
                )
            }
        }
    }
}

@Composable
private fun LifecycleChipButton(
    label: String,
    accent: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(accent.copy(alpha = 0.12f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = accent
        )
    }
}

@Composable
private fun SpatialMessageRow(msg: SpatialMessage) {
    val accent = if (msg.sourceIsGemini) VioletCouncil else CyanSignal
    HudPanel(
        borderColor = if (msg.sourceIsGemini) VioletCouncil.copy(alpha = 0.55f) else GridLine,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (msg.sourceIsGemini) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = VioletCouncil, modifier = Modifier.size(14.dp))
                }
                Text(msg.senderCodename, style = MaterialTheme.typography.labelLarge, color = accent)
                StatusPill(msg.channel.label, TextMuted)
                StatusPill(msg.intent.label, accent)
                Spacer(Modifier.weight(1f))
                Text("T${msg.tick}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
            }
            Text(msg.payload, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
        }
    }
}

@Composable
private fun MutationEventRow(mut: WorldMutationEvent) {
    val statusColor = when (mut.status) {
        MutationStatus.COMMITTED -> BioEmerald
        MutationStatus.CONFLICT_RESOLVED -> SolarAmber
        MutationStatus.DENIED_POLICY -> ThermalCoral
    }
    HudPanel(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatusPill(mut.mutationType.label, CyanSignal)
                StatusPill(mut.status.label, statusColor)
                Spacer(Modifier.weight(1f))
                Text("T${mut.tick} · (${mut.targetGx},${mut.targetGz})", style = MaterialTheme.typography.labelSmall, color = TextMuted)
            }
            Text(mut.note, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
            Text(
                text = "OCC v${mut.expectedVersion} · Δ ${mut.ecologicalDelta}",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }
    }
}

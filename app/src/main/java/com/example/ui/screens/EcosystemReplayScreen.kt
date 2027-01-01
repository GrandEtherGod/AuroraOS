package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.WorldSnapshotEntity
import com.example.model.ClaimLedgerEntry
import com.example.model.EcosystemRule
import com.example.model.LoopPolarity
import com.example.ui.components.HudPanel
import com.example.ui.components.MeridianEconomyDashboard
import com.example.ui.components.MetricSparkline
import com.example.ui.components.RadialMetricGauge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.BioEmerald
import com.example.ui.theme.CyanSignal
import com.example.ui.theme.GridLine
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.ThermalCoral
import com.example.viewmodel.AgentOsUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun EcosystemReplayScreen(
    uiState: AgentOsUiState,
    snapshots: List<WorldSnapshotEntity>,
    claims: List<ClaimLedgerEntry>,
    onUpdateRule: (String, Float) -> Unit,
    onToggleRule: (String) -> Unit,
    onSaveSnapshot: () -> Unit,
    onToggleAutoCheckpoint: (Boolean) -> Unit,
    onPreviewSnapshot: (WorldSnapshotEntity) -> Unit,
    onRestoreReplay: () -> Unit,
    onExitReplay: () -> Unit,
    onDeleteSnapshot: (Long) -> Unit,
    onResetWorld: () -> Unit,
    onMaintainNode: (com.example.model.MeridianNodeId) -> Unit,
    onToggleObserverMode: () -> Unit,
    onPoolToAgent: (String, Int) -> Unit,
    onAgentToAgent: (String, String, Int) -> Unit,
    onAdjustEscrow: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val world = uiState.displayedWorld
    val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    val clean = uiState.isCleanBuyerFace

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
                    text = com.example.model.VocabularyFirewall.economyScreenTitle(clean),
                    style = MaterialTheme.typography.headlineSmall,
                    color = p.textPrimary
                )
                Text(
                    text = com.example.model.VocabularyFirewall.economySubtitle(clean),
                    style = MaterialTheme.typography.labelSmall,
                    color = p.secondary
                )
            }
        }

        // Conserved 1,460.0u 5-Node Meridian Energy Economy Dashboard + Reallocation Controls
        item {
            MeridianEconomyDashboard(
                world = world,
                claims = claims,
                observerOnlyMode = uiState.observerOnlyMode,
                onToggleObserverMode = onToggleObserverMode,
                onMaintainNode = onMaintainNode,
                onPoolToAgent = onPoolToAgent,
                onAgentToAgent = onAgentToAgent,
                onAdjustEscrow = onAdjustEscrow
            )
        }

        // Honest Negative Result: Debt-Balancing Reference Card [PC]
        item {
            HudPanel(borderColor = SolarAmber.copy(alpha = 0.55f), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusPill("[PC]", SolarAmber)
                        StatusPill("NEGATIVE RESULT PRESERVED", ThermalCoral)
                    }
                    Text("25 Dec Debt-Balancing Scenario Reference", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text(
                        text = "Combined model reached debt/GDP 0.41 with zero systemic crises. " +
                            "Honest negative result (Rule C6/C8): nobody-at-zero was NOT achieved in ANY scenario without the structural energy-commons floor.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary.copy(alpha = 0.9f)
                    )
                }
            }
        }

        // Vital Gauges Card
        item {
            HudPanel(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        RadialMetricGauge("HEALTH", world.metrics.healthIndex, BioEmerald)
                        RadialMetricGauge("SOLAR", world.metrics.solarEnergy, CyanSignal)
                        RadialMetricGauge("BIOMASS", world.metrics.biomass, BioEmerald)
                        RadialMetricGauge("ENTROPY", world.metrics.entropy, if (world.metrics.entropy > 55f) ThermalCoral else SolarAmber)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("ENERGY TREND", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            Spacer(Modifier.height(4.dp))
                            MetricSparkline(world.energyHistory, CyanSignal, height = 38.dp)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("BIOMASS TREND", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            Spacer(Modifier.height(4.dp))
                            MetricSparkline(world.biomassHistory, BioEmerald, height = 38.dp)
                        }
                    }

                    if (world.anomalies.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            world.anomalies.forEach { alert ->
                                Text(
                                    text = "⚠ $alert",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ThermalCoral
                                )
                            }
                        }
                    }
                }
            }
        }

        // Time-Travel Scrubber & Room Snapshot Studio
        item {
            SectionHeader(
                title = "Time-Travel Snapshot Studio",
                subtitle = "${snapshots.size} deterministic checkpoints persisted in Room"
            )
            Spacer(Modifier.height(8.dp))
            HudPanel(
                borderColor = if (uiState.isReplaying) SolarAmber else GridLine,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onSaveSnapshot,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BioEmerald,
                                contentColor = ObsidianVoid
                            ),
                            modifier = Modifier.weight(1f).testTag("save_snapshot_button")
                        ) {
                            Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save Snapshot", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = onResetWorld,
                            border = BorderStroke(1.dp, GridLine),
                            modifier = Modifier.testTag("reset_world_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Genesis", color = TextPrimary, style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Auto-checkpoint every 12 ticks",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                        Switch(
                            checked = uiState.autoCheckpointEnabled,
                            onCheckedChange = onToggleAutoCheckpoint,
                            colors = SwitchDefaults.colors(checkedTrackColor = CyanSignal)
                        )
                    }

                    if (snapshots.size >= 2) {
                        val ordered = snapshots.sortedBy { it.tick }
                        val activeIdx = if (uiState.isReplaying) {
                            ordered.indexOfFirst { it.label == uiState.replaySnapshotLabel }.coerceAtLeast(0)
                        } else ordered.lastIndex

                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (uiState.isReplaying) "SCRUBBING TICK ${world.tick}" else "LIVE TIMELINE (TICK ${world.tick})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (uiState.isReplaying) SolarAmber else CyanSignal
                                )
                                Text(
                                    text = "T${ordered.first().tick} → T${ordered.last().tick}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            }
                            Slider(
                                value = activeIdx.toFloat(),
                                onValueChange = { idx ->
                                    val target = ordered[idx.toInt().coerceIn(0, ordered.lastIndex)]
                                    onPreviewSnapshot(target)
                                },
                                valueRange = 0f..ordered.lastIndex.toFloat(),
                                steps = (ordered.size - 2).coerceAtLeast(0),
                                colors = SliderDefaults.colors(
                                    thumbColor = if (uiState.isReplaying) SolarAmber else CyanSignal,
                                    activeTrackColor = if (uiState.isReplaying) SolarAmber else CyanSignal
                                ),
                                modifier = Modifier.testTag("time_travel_scrubber")
                            )
                        }
                    }

                    if (uiState.isReplaying) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onRestoreReplay,
                                colors = ButtonDefaults.buttonColors(containerColor = SolarAmber, contentColor = ObsidianVoid),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Restore Checkpoint", style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = onExitReplay,
                                border = BorderStroke(1.dp, GridLine),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Return Live", color = TextPrimary, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }

        // Saved Snapshots list
        if (snapshots.isNotEmpty()) {
            items(snapshots.take(8), key = { it.id }) { snap ->
                val isSelected = uiState.isReplaying && uiState.replaySnapshotLabel == snap.label
                HudPanel(
                    borderColor = if (isSelected) SolarAmber else GridLine,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = if (isSelected) SolarAmber else CyanSignal,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(snap.label, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                if (!snap.isAutoCheckpoint) {
                                    StatusPill("MANUAL", BioEmerald)
                                }
                            }
                            Text(
                                text = "T${snap.tick} · H:${snap.healthIndex.toInt()}% · ${snap.agentCount} AGT · ${snap.structureCount} BLD · ${timeFormat.format(Date(snap.capturedAtMs))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                        OutlinedButton(
                            onClick = { onPreviewSnapshot(snap) },
                            border = BorderStroke(1.dp, GridLine)
                        ) {
                            Text("Seek", style = MaterialTheme.typography.labelSmall, color = CyanSignal)
                        }
                        IconButton(onClick = { onDeleteSnapshot(snap.id) }) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete snapshot",
                                tint = TextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Dynamic Ecosystem Rules
        item {
            Spacer(Modifier.height(4.dp))
            SectionHeader(
                title = "EcosystemRule Feedback Engine",
                subtitle = "Adjust live gains to observe co-evolutionary shifts"
            )
        }

        items(world.rules, key = { it.ruleId }) { rule ->
            EcosystemRuleCard(
                rule = rule,
                onToggle = { onToggleRule(rule.ruleId) },
                onSlide = { onUpdateRule(rule.ruleId, it) }
            )
        }
    }
}

@Composable
private fun EcosystemRuleCard(
    rule: EcosystemRule,
    onToggle: () -> Unit,
    onSlide: (Float) -> Unit
) {
    val polarityColor = if (rule.polarity == LoopPolarity.STABILIZING) BioEmerald else SolarAmber
    HudPanel(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(rule.name, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        StatusPill(rule.polarity.label.uppercase(), polarityColor)
                    }
                    Text(rule.description, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                }
                Switch(
                    checked = rule.enabled,
                    onCheckedChange = { onToggle() },
                    colors = SwitchDefaults.colors(checkedTrackColor = polarityColor)
                )
            }
            Text(
                text = rule.formula,
                style = MaterialTheme.typography.labelSmall,
                color = CyanSignal
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Gain ×${"%.2f".format(rule.coefficient)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary
                )
                Text(
                    text = "Δ ${"%+.2f".format(rule.lastEvaluatedOutput)} / tick",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (rule.lastEvaluatedOutput >= 0f) BioEmerald else ThermalCoral
                )
            }
            Slider(
                value = rule.coefficient,
                onValueChange = onSlide,
                valueRange = rule.minCoeff..rule.maxCoeff,
                enabled = rule.enabled,
                colors = SliderDefaults.colors(
                    thumbColor = polarityColor,
                    activeTrackColor = polarityColor
                )
            )
        }
    }
}

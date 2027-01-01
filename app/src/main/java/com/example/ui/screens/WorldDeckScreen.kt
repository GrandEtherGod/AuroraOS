package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.clickable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AgentLifecycleState
import com.example.model.AgentManifest
import com.example.model.GeminiCognitionState
import com.example.model.SelectionTargetType
import com.example.model.WorldStructure
import com.example.ui.components.AgentBehaviorProfilerDialog
import com.example.ui.components.CameraOrbitPreset
import com.example.ui.components.EmitterLayer
import com.example.ui.components.GeminiTelemetryFeedSheet
import com.example.ui.components.HudPanel
import com.example.ui.components.SpatialWorldCanvas
import com.example.ui.components.StatusPill
import com.example.ui.components.lifecycleColor
import com.example.ui.components.roleColor
import com.example.ui.components.structureColor
import com.example.ui.theme.AgentOsTheme
import com.example.ui.theme.BioEmerald
import com.example.ui.theme.CyanSignal
import com.example.ui.theme.GridLine
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianOverlay
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.ThermalCoral
import com.example.ui.theme.VioletCouncil
import com.example.viewmodel.AgentOsUiState

@Composable
fun WorldDeckScreen(
    uiState: AgentOsUiState,
    onSelect: (SelectionTargetType, String?) -> Unit,
    onTogglePause: () -> Unit,
    onCycleSpeed: () -> Unit,
    onAskGemini: (String?) -> Unit,
    onSaveSnapshot: () -> Unit,
    onToggleLifecycle: (String, AgentLifecycleState) -> Unit,
    onExitReplay: () -> Unit,
    onRestoreReplay: () -> Unit,
    onToggleKillSwitch: () -> Unit,
    onDismissRefusal: () -> Unit,
    onJumpToLedger: () -> Unit,
    onSelectCognitionFilter: (String?) -> Unit,
    onClearCognitionTraces: () -> Unit,
    onSpeakText: (String) -> Unit,
    onToggleAiAutonomy: (Boolean) -> Unit = {},
    onCopied: (String) -> Unit = {},
    onCatalyzePulse: () -> Unit = {},
    onToggleCosmicMirror: () -> Unit = {},
    onToggleInfiniteExpansion: () -> Unit = {},
    onTriggerMacroEvent: () -> Unit = {},
    snapshots: List<com.example.data.WorldSnapshotEntity> = emptyList(),
    onPreviewSnapshot: (com.example.data.WorldSnapshotEntity) -> Unit = {},
    onReinjectCausalityLoop: (com.example.ui.components.CausalityReinjectionSpec) -> Unit = {},
    onMeasureWormhole: (String, String) -> Unit = { _, _ -> },
    onInjectWormholePulse: (String, String, String, String, String) -> Unit = { _, _, _, _, _ -> },
    onUpdateQuantumField: (Float, Float, Float, Float) -> Unit = { _, _, _, _ -> },
    onResetQuantumDefaults: () -> Unit = {},
    claims: List<com.example.model.ClaimLedgerEntry>,
    modifier: Modifier = Modifier
) {
    val world = uiState.displayedWorld
    var showTelemetrySheet by remember { mutableStateOf(false) }
    var profiledAgentId by remember { mutableStateOf<String?>(null) }
    var autoOrbit by remember { mutableStateOf(true) }
    var showLabels by remember { mutableStateOf(true) }
    var cameraPreset by remember { mutableStateOf(CameraOrbitPreset.ISO) }
    var cameraResetNonce by remember { mutableIntStateOf(0) }
    var enabledEmitters by remember { mutableStateOf(EmitterLayer.entries.toSet()) }
    var pulseBurstNonce by remember { mutableIntStateOf(0) }
    var showMetricsOverlay by remember { mutableStateOf(true) }
    var enableDof by remember { mutableStateOf(true) }
    var enableHoloGlow by remember { mutableStateOf(true) }
    var showClusters by remember { mutableStateOf(true) }
    var realismBoostOffset by remember { mutableStateOf(0f) }
    var showBiosphereDialog by remember { mutableStateOf(false) }
    var showFauna by remember { mutableStateOf(true) }
    var showAtoms by remember { mutableStateOf(true) }
    var showCosmos by remember { mutableStateOf(true) }
    var showFluidTrails by remember { mutableStateOf(true) }
    var showQuantumGraph by remember { mutableStateOf(true) }
    var heatmapMode by remember { mutableStateOf(com.example.ui.components.HeatmapMode.OFF) }
    var showDialogueFeed by remember { mutableStateOf(true) }
    var showNeuralSpectrogram by remember { mutableStateOf(true) }
    var showWormholes by remember { mutableStateOf(true) }
    var showWormholeInspector by remember { mutableStateOf(false) }
    var selectedWormholeId by remember { mutableStateOf<String?>(null) }
    var showCausalityDialog by remember { mutableStateOf(false) }
    var filterConfig by remember { mutableStateOf(com.example.ui.components.BioluminescentFilterConfig()) }
    var showTuningDialog by remember { mutableStateOf(false) }
    var tuningInitialTab by remember { mutableIntStateOf(0) }
    val p = AgentOsTheme.palette
    val hierarchicalTopology = remember(world.tick, world.agents, world.recentMessages, uiState.protocolBindings) {
        com.example.ui.components.computeHierarchicalClusters(world, uiState.protocolBindings)
    }
    val subnetCount = hierarchicalTopology.subnetworks.size
    val quantumWormholes = remember(
        world.tick,
        world.agents,
        world.recentMessages,
        hierarchicalTopology,
        uiState.protocolBindings,
        uiState.collapsedWormholeIds,
        uiState.wormholeFidelityBoosts
    ) {
        com.example.ui.components.computeQuantumWormholeLinks(
            world = world,
            topology = hierarchicalTopology,
            bindings = uiState.protocolBindings,
            collapsedOverrides = uiState.collapsedWormholeIds,
            fidelityBoosts = uiState.wormholeFidelityBoosts
        )
    }
    val realismSnapshot = remember(world.tick, world.epoch, world.structures.size, world.structures.sumOf { it.level }, world.metrics.healthIndex, realismBoostOffset) {
        com.example.ui.components.computeWorldRealism(world, realismBoostOffset)
    }
    val selectedAgent = if (uiState.selectionType == SelectionTargetType.AGENT) {
        world.agents.firstOrNull { it.agentId == uiState.selectedId }
    } else null
    val selectedStructure = if (uiState.selectionType == SelectionTargetType.STRUCTURE) {
        world.structures.firstOrNull { it.structureId == uiState.selectedId }
    } else null

    val thinkingCodename = (uiState.geminiState as? GeminiCognitionState.Thinking)?.agentCodename

    Box(modifier = modifier.fillMaxSize()) {
        // Full-bleed real-time 3D autonomous world visualizer
        SpatialWorldCanvas(
            world = world,
            selectedType = uiState.selectionType,
            selectedId = uiState.selectedId,
            thinkingAgentCodename = thinkingCodename,
            killSwitchActive = uiState.safety.killSwitchActive,
            isReplaying = uiState.isReplaying,
            onSelect = onSelect,
            autoOrbit = autoOrbit,
            showLabels = showLabels,
            cameraPreset = cameraPreset,
            cameraResetNonce = cameraResetNonce,
            cognitionTraces = uiState.cognitionTraces,
            cleanBuyerFace = uiState.isCleanBuyerFace,
            enabledEmitters = enabledEmitters,
            pulseBurstNonce = pulseBurstNonce,
            showMetricsOverlay = showMetricsOverlay,
            protocolBindings = uiState.protocolBindings,
            enableDof = enableDof,
            enableHoloGlow = enableHoloGlow,
            showClusters = showClusters,
            realismBoostOffset = realismBoostOffset,
            showFauna = showFauna,
            showAtoms = showAtoms,
            showCosmos = showCosmos,
            showFluidTrails = showFluidTrails,
            heatmapMode = heatmapMode,
            showWormholes = showWormholes,
            selectedWormholeId = selectedWormholeId,
            collapsedWormholeIds = uiState.collapsedWormholeIds,
            wormholeFidelityBoosts = uiState.wormholeFidelityBoosts,
            filterConfig = filterConfig,
            modifier = Modifier.fillMaxSize()
        )

        // Top floating telemetry HUD
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HudPanel(
                backgroundColor = ObsidianOverlay,
                borderColor = when {
                    uiState.safety.killSwitchActive -> ThermalCoral
                    uiState.isReplaying -> SolarAmber
                    else -> GridLine
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = com.example.model.VocabularyFirewall.appBrandTitle(uiState.isCleanBuyerFace),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                            StatusPill(
                                text = when {
                                    uiState.safety.killSwitchActive -> "LOCKDOWN"
                                    uiState.isReplaying -> "REPLAY"
                                    uiState.isPaused -> "PAUSED"
                                    else -> "LIVE"
                                },
                                accent = when {
                                    uiState.safety.killSwitchActive -> ThermalCoral
                                    uiState.isReplaying -> SolarAmber
                                    uiState.isPaused -> TextMuted
                                    else -> BioEmerald
                                },
                                showDot = true
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "TICK ${world.tick.toString().padStart(4, '0')} · ${world.agents.count { it.lifecycle == AgentLifecycleState.RUNNING }}/${world.agents.size} RUN · ${world.structures.size} BLD",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CompactStat("HLTH", "${world.metrics.healthIndex.toInt()}%", BioEmerald)
                        CompactStat("ENRG", "${world.metrics.solarEnergy.toInt()}%", CyanSignal)
                        CompactStat("ENTR", "${world.metrics.entropy.toInt()}%", if (world.metrics.entropy > 55f) ThermalCoral else SolarAmber)
                    }
                }
            }

            // Conserved Meridian Receipt Pill (Exact Integer Tenths)
            val agentTenthsSum = world.agents.sumOf { it.meridianTenths }
            val totalTenths = agentTenthsSum + world.meridian.poolTenths + world.meridian.escrowTenths + world.meridian.bodyEnergyTenths
            val zeroAtFloor = world.agents.count { it.meridianTenths < com.example.model.MeridianState.FLOOR_TENTHS } == 0
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatusPill(
                    text = "TOTAL ${com.example.model.MeridianState.formatTenths(totalTenths)}",
                    accent = if (totalTenths == com.example.model.MeridianState.TOTAL_CONSERVED_TENTHS) BioEmerald else ThermalCoral
                )
                StatusPill(
                    text = "POOL ${com.example.model.MeridianState.formatTenths(world.meridian.poolTenths)}",
                    accent = SolarAmber
                )
                StatusPill(
                    text = "EFF ${"%.1f".format(world.meridian.efficiencyPercent)}%",
                    accent = CyanSignal
                )
                StatusPill(
                    text = if (zeroAtFloor) "FLOOR OK" else "FLOOR BREACH",
                    accent = if (zeroAtFloor) BioEmerald else ThermalCoral
                )
                StatusPill(
                    text = "GATE C5: SHUT",
                    accent = ThermalCoral
                )
                if (showClusters) {
                    StatusPill(
                        text = "$subnetCount SUBNETS",
                        accent = p.auroraAccent,
                        showDot = true
                    )
                }
                if (showWormholes && quantumWormholes.isNotEmpty()) {
                    Surface(
                        color = p.auroraAccent.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, p.auroraAccent.copy(alpha = 0.78f)),
                        modifier = Modifier
                            .clickable { showWormholeInspector = true }
                            .testTag("quantum_wormholes_top_pill")
                    ) {
                        Text(
                            text = "${quantumWormholes.size} ER WORMHOLES",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = p.auroraAccent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                val isOneToOne = realismSnapshot.percent >= 95
                Surface(
                    color = (if (isOneToOne) p.tertiary else p.primary).copy(alpha = 0.22f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, if (isOneToOne) p.tertiary else p.primary.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .clickable {
                            realismBoostOffset = if (realismSnapshot.percent >= 99) 0f else (realismBoostOffset + 0.20f).coerceAtMost(1f)
                        }
                        .testTag("realism_phase_pill")
                ) {
                    Text(
                        text = if (isOneToOne) "1:1 REALISM · 100%" else "${realismSnapshot.phase.shortCode} ${realismSnapshot.phase.label.uppercase()} · ${realismSnapshot.percent}%",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (isOneToOne) p.tertiary else p.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Surface(
                    color = p.secondary.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, p.secondary.copy(alpha = 0.78f)),
                    modifier = Modifier
                        .clickable { showBiosphereDialog = true }
                        .testTag("biosphere_phase_pill")
                ) {
                    Text(
                        text = "${world.biosphere.phase.shortCode} BIO · ${world.biosphere.fauna.size} LIFE",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = p.secondary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Surface(
                    color = p.auroraAccent.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, p.auroraAccent.copy(alpha = 0.78f)),
                    modifier = Modifier
                        .clickable { showBiosphereDialog = true }
                        .testTag("cosmos_expansion_pill")
                ) {
                    Text(
                        text = "a(t)=${"%.3f".format(world.universe.scaleFactorA)} · z=${"%.3f".format(world.universe.meanAgentRedshiftZ)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = p.auroraAccent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                world.universe.activeMacroEvent?.let { ev ->
                    val evAccent = when (ev.type) {
                        com.example.model.CosmicEventType.STELLAR_FLARE -> p.tertiary
                        com.example.model.CosmicEventType.MAGNETIC_REVERSAL -> p.secondary
                        com.example.model.CosmicEventType.DARK_ENERGY_SURGE -> p.auroraAccent
                        com.example.model.CosmicEventType.GRAVITATIONAL_WAVE -> p.primary
                        com.example.model.CosmicEventType.MICROMETEOR_SHOWER -> p.tertiary
                        com.example.model.CosmicEventType.SOLAR_MINIMUM -> p.textMuted
                    }
                    Surface(
                        color = evAccent.copy(alpha = 0.24f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, evAccent),
                        modifier = Modifier
                            .clickable { showBiosphereDialog = true }
                            .testTag("active_cosmic_event_pill")
                    ) {
                        Text(
                            text = "${ev.type.shortCode} · ${ev.ticksRemaining}T",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = evAccent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (showQuantumGraph || showDialogueFeed || heatmapMode != com.example.ui.components.HeatmapMode.OFF) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    if (showDialogueFeed) {
                        com.example.ui.components.AgentDialogueFeedHud(
                            messages = world.recentMessages,
                            agents = world.agents,
                            cleanBuyerFace = uiState.isCleanBuyerFace,
                            onFocusAgent = { agentId ->
                                onSelect(SelectionTargetType.AGENT, agentId)
                            }
                        )
                    } else {
                        Spacer(Modifier.width(1.dp))
                    }
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (showQuantumGraph) {
                            com.example.ui.components.QuantumTimelineOverlay(world = world)
                        }
                        if (heatmapMode != com.example.ui.components.HeatmapMode.OFF) {
                            com.example.ui.components.HeatmapLegendChip(mode = heatmapMode)
                        }
                    }
                }
            }

            if (!uiState.lastRefusalAlert.isNullOrBlank()) {
                Surface(
                    color = SolarAmber.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, SolarAmber.copy(alpha = 0.75f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = SolarAmber, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = uiState.lastRefusalAlert,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismissRefusal) {
                            Icon(Icons.Rounded.Close, contentDescription = "Dismiss refusal", tint = SolarAmber, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Replay / Kill-switch / Gemini Feedback strip
            if (uiState.isReplaying) {
                Surface(
                    color = SolarAmber.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, SolarAmber.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.History, contentDescription = null, tint = SolarAmber, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = uiState.replaySnapshotLabel ?: "Snapshot Replay",
                            style = MaterialTheme.typography.labelMedium,
                            color = SolarAmber,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            onClick = onRestoreReplay,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = SolarAmber,
                                contentColor = ObsidianVoid
                            ),
                            modifier = Modifier.testTag("restore_replay_button")
                        ) {
                            Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Restore", style = MaterialTheme.typography.labelMedium)
                        }
                        IconButton(onClick = onExitReplay) {
                            Icon(Icons.Rounded.Close, contentDescription = "Exit replay", tint = SolarAmber, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            } else if (uiState.safety.killSwitchActive) {
                Surface(
                    color = ThermalCoral.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ThermalCoral.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = ThermalCoral, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Emergency Kill-Switch engaged",
                            style = MaterialTheme.typography.labelMedium,
                            color = ThermalCoral,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = onToggleKillSwitch,
                            border = BorderStroke(1.dp, ThermalCoral),
                            modifier = Modifier.testTag("release_kill_switch_banner")
                        ) {
                            Text("Reset", color = ThermalCoral, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            } else if (uiState.geminiState is GeminiCognitionState.Error) {
                Surface(
                    color = ThermalCoral.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ThermalCoral.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = ThermalCoral, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = uiState.geminiState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = ThermalCoral,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else if (uiState.geminiState is GeminiCognitionState.Thinking) {
                val thinking = uiState.geminiState
                Surface(
                    color = VioletCouncil.copy(alpha = 0.20f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, VioletCouncil.copy(alpha = 0.72f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showTelemetrySheet = true }
                        .testTag("live_gemini_streaming_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            color = VioletCouncil,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(14.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${thinking.agentCodename} · ${thinking.phaseLabel}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${thinking.activeModel} · ${thinking.streamedChars}B streamed · Tap to watch live",
                                style = MaterialTheme.typography.labelSmall,
                                color = VioletCouncil,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            } else if (uiState.geminiState is GeminiCognitionState.LastSuccess) {
                Surface(
                    color = VioletCouncil.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, VioletCouncil.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showTelemetrySheet = true }
                        .testTag("live_gemini_last_success_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = VioletCouncil, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "${uiState.geminiState.agentCodename}: ${uiState.geminiState.summary} (${uiState.geminiState.modelUsed}) · Tap for trace",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Bottom control bar + collapsible entity inspector
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AnimatedVisibility(
                visible = selectedAgent != null || selectedStructure != null,
                enter = slideInVertically { it / 2 } + fadeIn(),
                exit = slideOutVertically { it / 2 } + fadeOut()
            ) {
                if (selectedAgent != null) {
                    val roleReadings = if (!uiState.isCleanBuyerFace) {
                        com.example.sovereignty.MarionBridgeEngine.readingsForAgent(selectedAgent, world, claims)
                    } else emptyList()
                    val latestAgentTrace = uiState.cognitionTraces.firstOrNull { it.agentId == selectedAgent.agentId }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (showNeuralSpectrogram) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                com.example.ui.components.NeuralSpectrogramOverlay(
                                    agent = selectedAgent,
                                    world = world,
                                    latestTrace = latestAgentTrace,
                                    isThinking = thinkingCodename == selectedAgent.codename
                                )
                            }
                        }
                        AgentInspectorCard(
                        agent = selectedAgent,
                        isThinking = thinkingCodename == selectedAgent.codename,
                        cleanBuyerFace = uiState.isCleanBuyerFace,
                        roleReadings = roleReadings,
                        onClose = { onSelect(SelectionTargetType.NONE, null) },
                        onOpenProfiler = { profiledAgentId = selectedAgent.agentId },
                        onAskGemini = { onAskGemini(selectedAgent.agentId) },
                        onVerifyProof = onJumpToLedger,
                        onToggleHibernate = {
                            val next = if (selectedAgent.lifecycle == AgentLifecycleState.RUNNING) {
                                AgentLifecycleState.HIBERNATING
                            } else {
                                AgentLifecycleState.RUNNING
                            }
                            onToggleLifecycle(selectedAgent.agentId, next)
                        }
                    )
                    }
                } else if (selectedStructure != null) {
                    StructureInspectorCard(
                        structure = selectedStructure,
                        ownerName = world.agents.firstOrNull { it.agentId == selectedStructure.ownerAgentId }?.codename
                            ?: selectedStructure.ownerAgentId,
                        onClose = { onSelect(SelectionTargetType.NONE, null) }
                    )
                }
            }

            // Interactive 3D Camera Orbit Preset Selector Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CameraOrbitPreset.entries.forEach { preset ->
                    val active = cameraPreset == preset
                    Surface(
                        color = if (active) CyanSignal.copy(alpha = 0.24f) else ObsidianOverlay,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (active) CyanSignal else GridLine.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable {
                                cameraPreset = preset
                                cameraResetNonce++
                            }
                            .testTag("camera_preset_${preset.name.lowercase()}")
                    ) {
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (active) CyanSignal else TextMuted,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
                Surface(
                    color = p.surfaceOverlay,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, p.gridLine.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable {
                            cameraPreset = CameraOrbitPreset.ISO
                            cameraResetNonce++
                        }
                        .testTag("camera_reset_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(Icons.Rounded.CenterFocusStrong, contentDescription = "Reset 3D camera", tint = p.textPrimary, modifier = Modifier.size(13.dp))
                        Text("RESET", style = MaterialTheme.typography.labelSmall, color = p.textPrimary)
                    }
                }

                // Divider spacer separating camera presets from bioluminescent emitter layers
                Spacer(Modifier.width(4.dp))

                EmitterLayer.entries.forEach { layer ->
                    val on = layer in enabledEmitters
                    val layerAccent = when (layer) {
                        EmitterLayer.FLOW -> p.secondary
                        EmitterLayer.SYNAPSE -> p.auroraAccent
                        EmitterLayer.SPORES -> p.primary
                    }
                    Surface(
                        color = if (on) layerAccent.copy(alpha = 0.22f) else p.surfaceOverlay,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            1.dp,
                            if (on) layerAccent.copy(alpha = 0.78f) else p.gridLine.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable {
                                enabledEmitters = if (on) enabledEmitters - layer else enabledEmitters + layer
                            }
                            .testTag("emitter_toggle_${layer.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(if (on) layerAccent else p.textDim)
                            )
                            Text(
                                text = layer.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (on) layerAccent else p.textMuted
                            )
                        }
                    }
                }

                // Interactive Cascade Energy Pulse Trigger
                Surface(
                    color = p.tertiary.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, p.tertiary.copy(alpha = 0.8f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { pulseBurstNonce++ }
                        .testTag("emitter_pulse_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Emit bioluminescent cascade pulse",
                            tint = p.tertiary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "PULSE",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = p.tertiary
                        )
                    }
                }

                // Autonomous Firebase AI Logic Gemini Loop Toggle
                val aiOn = uiState.aiAutonomyEnabled
                Surface(
                    color = if (aiOn) p.auroraAccent.copy(alpha = 0.26f) else p.surfaceOverlay,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        if (aiOn) p.auroraAccent else p.gridLine.copy(alpha = 0.65f)
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { onToggleAiAutonomy(!aiOn) }
                        .testTag("world_auto_ai_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Psychology,
                            contentDescription = if (aiOn) "Pause autonomous AI agents" else "Enable autonomous AI agents",
                            tint = if (aiOn) p.auroraAccent else p.textMuted,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (aiOn) "AUTO AI · ON" else "AUTO AI",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (aiOn) p.auroraAccent else p.textMuted
                        )
                    }
                }

                // Real-Time 3D Node Metrics Overlay Toggle (CPU / PKT / PWR)
                Surface(
                    color = if (showMetricsOverlay) p.primary.copy(alpha = 0.24f) else p.surfaceOverlay,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        if (showMetricsOverlay) p.primary else p.gridLine.copy(alpha = 0.65f)
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { showMetricsOverlay = !showMetricsOverlay }
                        .testTag("world_metrics_overlay_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Speed,
                            contentDescription = if (showMetricsOverlay) "Hide 3D node metrics overlay" else "Show 3D node metrics overlay",
                            tint = if (showMetricsOverlay) p.primary else p.textMuted,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (showMetricsOverlay) "METRICS · ON" else "METRICS",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (showMetricsOverlay) p.primary else p.textMuted
                        )
                    }
                }

                // Depth-of-Field Post-Processing Toggle
                Surface(
                    color = if (enableDof) p.secondary.copy(alpha = 0.22f) else p.surfaceOverlay,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        if (enableDof) p.secondary else p.gridLine.copy(alpha = 0.65f)
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { enableDof = !enableDof }
                        .testTag("world_dof_toggle")
                ) {
                    Text(
                        text = if (enableDof) "DOF · ON" else "DOF",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (enableDof) p.secondary else p.textMuted,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                // Holographic Glow Shaders Toggle
                Surface(
                    color = if (enableHoloGlow) p.auroraAccent.copy(alpha = 0.22f) else p.surfaceOverlay,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        if (enableHoloGlow) p.auroraAccent else p.gridLine.copy(alpha = 0.65f)
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { enableHoloGlow = !enableHoloGlow }
                        .testTag("world_holo_glow_toggle")
                ) {
                    Text(
                        text = if (enableHoloGlow) "HOLO · ON" else "HOLO",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (enableHoloGlow) p.auroraAccent else p.textMuted,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                // Hierarchical Subnetwork Clustering Toggle
                Surface(
                    color = if (showClusters) p.tertiary.copy(alpha = 0.22f) else p.surfaceOverlay,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        if (showClusters) p.tertiary else p.gridLine.copy(alpha = 0.65f)
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { showClusters = !showClusters }
                        .testTag("world_clusters_toggle")
                ) {
                    Text(
                        text = if (showClusters) "CLUSTERS ($subnetCount)" else "CLUSTERS",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (showClusters) p.tertiary else p.textMuted,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                Surface(
                    color = if (showFauna) p.secondary.copy(alpha = 0.24f) else p.surfaceOverlay,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (showFauna) p.secondary else p.gridLine.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { showFauna = !showFauna }
                        .testTag("world_fauna_toggle")
                ) {
                    Text(
                        text = if (showFauna) "FAUNA · ${world.biosphere.fauna.size}" else "FAUNA",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (showFauna) p.secondary else p.textMuted,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                Surface(
                    color = if (showAtoms) p.tertiary.copy(alpha = 0.22f) else p.surfaceOverlay,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (showAtoms) p.tertiary else p.gridLine.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { showAtoms = !showAtoms }
                        .testTag("world_atoms_toggle")
                ) {
                    Text(
                        text = if (showAtoms) "ATOMS · ON" else "ATOMS",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (showAtoms) p.tertiary else p.textMuted,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                Surface(
                    color = if (showCosmos) p.auroraAccent.copy(alpha = 0.24f) else p.surfaceOverlay,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (showCosmos) p.auroraAccent else p.gridLine.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { showCosmos = !showCosmos }
                        .testTag("world_cosmos_toggle")
                ) {
                    Text(
                        text = if (showCosmos) "COSMOS ∞" else "COSMOS",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (showCosmos) p.auroraAccent else p.textMuted,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                Surface(
                    color = if (showFluidTrails) p.secondary.copy(alpha = 0.24f) else p.surfaceOverlay,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (showFluidTrails) p.secondary else p.gridLine.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { showFluidTrails = !showFluidTrails }
                        .testTag("world_fluid_trails_toggle")
                ) {
                    Text(
                        text = if (showFluidTrails) "FLUID · ON" else "FLUID",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (showFluidTrails) p.secondary else p.textMuted,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                Surface(
                    color = if (showQuantumGraph) p.primary.copy(alpha = 0.24f) else p.surfaceOverlay,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (showQuantumGraph) p.primary else p.gridLine.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { showQuantumGraph = !showQuantumGraph }
                        .testTag("world_quantum_graph_toggle")
                ) {
                    Text(
                        text = if (showQuantumGraph) "Q-GRAPH · ON" else "Q-GRAPH",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (showQuantumGraph) p.primary else p.textMuted,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                val heatActive = heatmapMode != com.example.ui.components.HeatmapMode.OFF
                val heatAccent = when (heatmapMode) {
                    com.example.ui.components.HeatmapMode.TEMP -> p.tertiary
                    com.example.ui.components.HeatmapMode.CHEMICAL -> p.secondary
                    com.example.ui.components.HeatmapMode.OFF -> p.textMuted
                }
                Surface(
                    color = if (heatActive) heatAccent.copy(alpha = 0.24f) else p.surfaceOverlay,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (heatActive) heatAccent else p.gridLine.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { heatmapMode = heatmapMode.next() }
                        .testTag("world_heatmap_toggle")
                ) {
                    Text(
                        text = "HEAT · ${heatmapMode.shortLabel}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (heatActive) heatAccent else p.textMuted,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                Surface(
                    color = if (showDialogueFeed) p.auroraAccent.copy(alpha = 0.24f) else p.surfaceOverlay,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (showDialogueFeed) p.auroraAccent else p.gridLine.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { showDialogueFeed = !showDialogueFeed }
                        .testTag("world_comms_feed_toggle")
                ) {
                    Text(
                        text = if (showDialogueFeed) "COMMS · ON" else "COMMS",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (showDialogueFeed) p.auroraAccent else p.textMuted,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                Surface(
                    color = if (showNeuralSpectrogram) p.primary.copy(alpha = 0.24f) else p.surfaceOverlay,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (showNeuralSpectrogram) p.primary else p.gridLine.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { showNeuralSpectrogram = !showNeuralSpectrogram }
                        .testTag("world_neural_spectrogram_toggle")
                ) {
                    Text(
                        text = if (showNeuralSpectrogram) "NEURAL · ON" else "NEURAL",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (showNeuralSpectrogram) p.primary else p.textMuted,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                Surface(
                    color = if (showWormholes) p.auroraAccent.copy(alpha = 0.24f) else p.surfaceOverlay,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (showWormholes) p.auroraAccent else p.gridLine.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { showWormholes = !showWormholes }
                        .testTag("world_wormholes_toggle")
                ) {
                    Text(
                        text = if (showWormholes) "ER · ${quantumWormholes.size}" else "ER OFF",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (showWormholes) p.auroraAccent else p.textMuted,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                Surface(
                    color = p.auroraAccent.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, p.auroraAccent.copy(alpha = 0.78f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { showWormholeInspector = true }
                        .testTag("open_wormhole_inspector_button")
                ) {
                    Text(
                        text = "WORMHOLES",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = p.auroraAccent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                Surface(
                    color = p.tertiary.copy(alpha = 0.20f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, p.tertiary.copy(alpha = 0.80f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { showCausalityDialog = true }
                        .testTag("open_causality_loop_button")
                ) {
                    Text(
                        text = "CAUSALITY LOOP",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = p.tertiary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                Surface(
                    color = filterConfig.preset.primaryTint.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, filterConfig.preset.primaryTint.copy(alpha = 0.82f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable {
                            tuningInitialTab = 0
                            showTuningDialog = true
                        }
                        .testTag("open_bio_grade_button")
                ) {
                    Text(
                        text = "GRADE · ${filterConfig.preset.shortCode}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = filterConfig.preset.primaryTint,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                Surface(
                    color = p.auroraAccent.copy(alpha = 0.20f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, p.auroraAccent.copy(alpha = 0.82f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable {
                            tuningInitialTab = 1
                            showTuningDialog = true
                        }
                        .testTag("open_qfield_tuning_button")
                ) {
                    Text(
                        text = "Q-TUNE · G${"%.1f".format(world.universe.gravitationalConstantScale)}×",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = p.auroraAccent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // Live Autonomy Interaction Ticker (latest IPC / world mutation)
            val latestMsg = world.recentMessages.firstOrNull()
            val latestMut = world.recentMutations.firstOrNull()
            if (latestMsg != null || latestMut != null) {
                Surface(
                    color = ObsidianOverlay,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, CyanSignal.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth().testTag("live_autonomy_ticker")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusPill(
                            text = if (latestMsg?.sourceIsGemini == true) "AI IPC" else "LIVE",
                            accent = if (latestMsg?.sourceIsGemini == true) VioletCouncil else BioEmerald,
                            showDot = true
                        )
                        val tickerText = if (latestMsg != null) {
                            "${latestMsg.senderCodename} [${latestMsg.intent.label}]: ${latestMsg.payload}"
                        } else {
                            "${latestMut!!.mutationType.label} @(${latestMut.targetGx},${latestMut.targetGz}): ${latestMut.note}"
                        }
                        Text(
                            text = com.example.model.VocabularyFirewall.sanitizeForBuyerFace(tickerText, uiState.isCleanBuyerFace),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary.copy(alpha = 0.90f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Floating compact control dock
            HudPanel(
                backgroundColor = ObsidianOverlay,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = onTogglePause,
                        modifier = Modifier.testTag("toggle_pause_button")
                    ) {
                        Icon(
                            imageVector = if (uiState.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = if (uiState.isPaused) "Resume simulation" else "Pause simulation",
                            tint = CyanSignal
                        )
                    }

                    FilledTonalButton(
                        onClick = onCycleSpeed,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = ObsidianElevated,
                            contentColor = TextPrimary
                        ),
                        modifier = Modifier.testTag("cycle_speed_button")
                    ) {
                        Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("${uiState.speedMultiplier}x", style = MaterialTheme.typography.labelMedium)
                    }

                    Button(
                        onClick = { onAskGemini(selectedAgent?.agentId) },
                        enabled = uiState.geminiState !is GeminiCognitionState.Thinking && !uiState.safety.killSwitchActive && !uiState.isReplaying,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VioletCouncil,
                            contentColor = ObsidianVoid
                        ),
                        modifier = Modifier.testTag("ask_gemini_button")
                    ) {
                        if (uiState.geminiState is GeminiCognitionState.Thinking) {
                            CircularProgressIndicator(
                                color = ObsidianVoid,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Thinking", style = MaterialTheme.typography.labelMedium)
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Gemini Step", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    FilledTonalButton(
                        onClick = { showTelemetrySheet = true },
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = VioletCouncil.copy(alpha = if (uiState.geminiState is GeminiCognitionState.Thinking) 0.30f else 0.16f),
                            contentColor = VioletCouncil
                        ),
                        modifier = Modifier.testTag("open_telemetry_feed_button")
                    ) {
                        Icon(Icons.Rounded.Psychology, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Feed (${uiState.cognitionTraces.size})",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }

                    IconButton(
                        onClick = { autoOrbit = !autoOrbit },
                        modifier = Modifier.testTag("toggle_auto_orbit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Autorenew,
                            contentDescription = if (autoOrbit) "Pause 3D auto-orbit" else "Resume 3D auto-orbit",
                            tint = if (autoOrbit) CyanSignal else TextMuted
                        )
                    }

                    IconButton(
                        onClick = { showLabels = !showLabels },
                        modifier = Modifier.testTag("toggle_3d_labels_button")
                    ) {
                        Icon(
                            imageVector = if (showLabels) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                            contentDescription = if (showLabels) "Hide 3D labels" else "Show 3D labels",
                            tint = if (showLabels) BioEmerald else TextMuted
                        )
                    }

                    IconButton(
                        onClick = onSaveSnapshot,
                        modifier = Modifier.testTag("quick_save_snapshot_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BookmarkAdd,
                            contentDescription = "Save Room snapshot",
                            tint = BioEmerald
                        )
                    }

                    IconButton(
                        onClick = onToggleKillSwitch,
                        modifier = Modifier.testTag("world_kill_switch_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PowerSettingsNew,
                            contentDescription = "Toggle emergency kill-switch",
                            tint = if (uiState.safety.killSwitchActive) ThermalCoral else TextMuted
                        )
                    }
                }
            }
        }

        if (showTelemetrySheet) {
            GeminiTelemetryFeedSheet(
                traces = uiState.cognitionTraces,
                geminiState = uiState.geminiState,
                agents = world.agents,
                selectedAgentFilter = uiState.selectedCognitionAgentFilter,
                cleanBuyerFace = uiState.isCleanBuyerFace,
                killSwitchActive = uiState.safety.killSwitchActive,
                isReplaying = uiState.isReplaying,
                onSelectFilter = onSelectCognitionFilter,
                onClearTraces = onClearCognitionTraces,
                onTriggerGemini = onAskGemini,
                onSpeakText = onSpeakText,
                onDismiss = { showTelemetrySheet = false }
            )
        }

        val profiledAgent = profiledAgentId?.let { id -> world.agents.firstOrNull { it.agentId == id } }
        if (profiledAgent != null) {
            AgentBehaviorProfilerDialog(
                agent = profiledAgent,
                world = world,
                traces = uiState.cognitionTraces,
                claims = claims,
                protocolBindings = uiState.protocolBindings,
                isThinking = thinkingCodename == profiledAgent.codename,
                killSwitchActive = uiState.safety.killSwitchActive,
                isReplaying = uiState.isReplaying,
                cleanBuyerFace = uiState.isCleanBuyerFace,
                onRunGemini = { agentId -> onAskGemini(agentId) },
                onSpeakText = onSpeakText,
                onCopied = onCopied,
                onDismiss = { profiledAgentId = null }
            )
        }

        if (showBiosphereDialog) {
            com.example.ui.components.BiosphereUniverseDialog(
                biosphere = world.biosphere,
                universe = world.universe,
                onCatalyzePulse = onCatalyzePulse,
                onToggleCosmicMirror = onToggleCosmicMirror,
                onToggleInfiniteExpansion = onToggleInfiniteExpansion,
                onTriggerMacroEvent = onTriggerMacroEvent,
                onDismiss = { showBiosphereDialog = false }
            )
        }

        if (showWormholeInspector) {
            com.example.ui.components.QuantumEntanglementInspectorDialog(
                links = quantumWormholes,
                selectedLinkId = selectedWormholeId,
                onSelectLink = { selectedWormholeId = it },
                onMeasureOrReEntangle = { link ->
                    onMeasureWormhole(link.linkId, "${link.anchorAgentA.codename}⟷${link.anchorAgentB.codename}")
                },
                onInjectNonLocalPulse = { link ->
                    onInjectWormholePulse(
                        link.linkId,
                        link.anchorAgentA.agentId,
                        link.anchorAgentA.codename,
                        link.anchorAgentB.agentId,
                        link.anchorAgentB.codename
                    )
                },
                onFocusAgent = { agentId -> onSelect(SelectionTargetType.AGENT, agentId) },
                onDismiss = { showWormholeInspector = false }
            )
        }

        if (showCausalityDialog) {
            com.example.ui.components.TemporalCausalityDialog(
                snapshots = snapshots,
                currentWorld = world,
                agents = world.agents,
                isReplaying = uiState.isReplaying,
                replaySnapshotLabel = uiState.replaySnapshotLabel,
                onPreviewSnapshot = onPreviewSnapshot,
                onExitReplay = onExitReplay,
                onReinjectLoop = onReinjectCausalityLoop,
                onDismiss = { showCausalityDialog = false }
            )
        }

        if (showTuningDialog) {
            com.example.ui.components.QuantumFilterTuningDialog(
                initialTab = tuningInitialTab,
                filterConfig = filterConfig,
                universe = world.universe,
                onUpdateFilter = { filterConfig = it },
                onUpdateQuantumField = onUpdateQuantumField,
                onToggleInfiniteExpansion = onToggleInfiniteExpansion,
                onResetQuantumDefaults = onResetQuantumDefaults,
                onDismiss = { showTuningDialog = false }
            )
        }
    }
}

@Composable
private fun CompactStat(label: String, value: String, accent: Color) {
    Column(horizontalAlignment = Alignment.End) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = accent
        )
    }
}

@Composable
private fun AgentInspectorCard(
    agent: AgentManifest,
    isThinking: Boolean,
    cleanBuyerFace: Boolean,
    roleReadings: List<String>,
    onClose: () -> Unit,
    onOpenProfiler: () -> Unit,
    onAskGemini: () -> Unit,
    onVerifyProof: () -> Unit,
    onToggleHibernate: () -> Unit
) {
    val accent = roleColor(agent.role)
    val budgetFrac = (agent.tokensUsed.toFloat() / agent.tokenBudget.coerceAtLeast(1)).coerceIn(0f, 1f)

    HudPanel(
        backgroundColor = ObsidianOverlay,
        borderColor = if (isThinking) VioletCouncil else accent,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = agent.codename,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        StatusPill(text = agent.role.shortCode, accent = accent)
                        StatusPill(text = "G${agent.genome.generation}", accent = CyanSignal)
                        if (agent.refusingChanneling) {
                            StatusPill(text = "REFUSE <25", accent = ThermalCoral)
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = agent.currentTask,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close inspector", tint = TextMuted, modifier = Modifier.size(18.dp))
                }
            }

            Spacer(Modifier.height(6.dp))
            Text(
                text = agent.workingMemory,
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary.copy(alpha = 0.88f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (roleReadings.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = roleReadings.first(),
                    style = MaterialTheme.typography.labelSmall,
                    color = VioletCouncil,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${com.example.model.VocabularyFirewall.agentBalancePrefix(cleanBuyerFace)} ${com.example.model.MeridianState.formatTenths(agent.meridianTenths)}u · FIT ${agent.genome.attestedFitness} · ${agent.lifecycle.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = SolarAmber
                )
                Text(
                    text = "TOK ${agent.tokensUsed}/${agent.tokenBudget}",
                    style = MaterialTheme.typography.labelSmall,
                    color = CyanSignal
                )
            }
            Spacer(Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { budgetFrac },
                color = accent,
                trackColor = ObsidianElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
            )

            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = onOpenProfiler,
                    border = BorderStroke(1.dp, CyanSignal.copy(alpha = 0.78f)),
                    modifier = Modifier.weight(1.1f).testTag("inspector_profile_button")
                ) {
                    Icon(Icons.Rounded.Psychology, contentDescription = null, tint = CyanSignal, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("Profile", style = MaterialTheme.typography.labelSmall, color = CyanSignal)
                }
                OutlinedButton(
                    onClick = onToggleHibernate,
                    border = BorderStroke(1.dp, GridLine),
                    modifier = Modifier.weight(1f).testTag("inspector_hibernate_button")
                ) {
                    Text(
                        text = if (agent.lifecycle == AgentLifecycleState.RUNNING) "Sleep" else "Wake",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary
                    )
                }
                OutlinedButton(
                    onClick = onVerifyProof,
                    border = BorderStroke(1.dp, BioEmerald.copy(alpha = 0.65f)),
                    modifier = Modifier.weight(0.95f).testTag("inspector_verify_proof_button")
                ) {
                    Text("Proof", style = MaterialTheme.typography.labelSmall, color = BioEmerald)
                }
                FilledTonalButton(
                    onClick = onAskGemini,
                    enabled = !isThinking && agent.lifecycle == AgentLifecycleState.RUNNING,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = VioletCouncil.copy(alpha = 0.2f),
                        contentColor = VioletCouncil
                    ),
                    modifier = Modifier.weight(0.9f).testTag("inspector_gemini_button")
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(2.dp))
                    Text("AI", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun StructureInspectorCard(
    structure: WorldStructure,
    ownerName: String,
    onClose: () -> Unit
) {
    val accent = structureColor(structure.type)
    HudPanel(
        backgroundColor = ObsidianOverlay,
        borderColor = accent,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = structure.type.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        StatusPill(text = "LVL ${structure.level}", accent = accent)
                        StatusPill(text = "v${structure.version}", accent = TextMuted)
                    }
                    Text(
                        text = "Cell (${structure.gx}, ${structure.gz}) · Owner $ownerName",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close structure inspector", tint = TextMuted, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Integrity ${structure.integrity.toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (structure.integrity > 65f) BioEmerald else SolarAmber
                )
                Text(
                    text = "Impact ${structure.type.energyDelta}E / ${structure.type.biomassDelta}B",
                    style = MaterialTheme.typography.labelSmall,
                    color = CyanSignal
                )
            }
            Spacer(Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { (structure.integrity / 100f).coerceIn(0f, 1f) },
                color = accent,
                trackColor = ObsidianElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
            )
        }
    }
}

package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AltRoute
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.WorldSnapshotEntity
import com.example.model.AgentManifest
import com.example.model.MutationType
import com.example.model.WorldState
import com.example.ui.theme.AgentOsTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.sin

data class CausalityReinjectionSpec(
    val snapshot: WorldSnapshotEntity,
    val targetAgentId: String?, // null = all agents in snapshot
    val mutationBias: MutationType,
    val cooperationDeltaEighths: Int,
    val explorationDeltaEighths: Int,
    val careDeltaEighths: Int,
    val riskDeltaEighths: Int,
    val divergenceScale: Float, // 0.25 .. 2.0
    val triggerBioMutationWave: Boolean
)

/**
 * Interactive frosted-glass Temporal Causality Loop Re-Injector allowing operators
 * and agents to replay historical Room snapshots, edit historical genome/mutation
 * vectors, preview counterfactual branch divergence, and re-inject a new branch.
 */
@Composable
fun TemporalCausalityDialog(
    snapshots: List<WorldSnapshotEntity>,
    currentWorld: WorldState,
    agents: List<AgentManifest>,
    isReplaying: Boolean,
    replaySnapshotLabel: String?,
    onPreviewSnapshot: (WorldSnapshotEntity) -> Unit,
    onExitReplay: () -> Unit,
    onReinjectLoop: (CausalityReinjectionSpec) -> Unit,
    onDismiss: () -> Unit
) {
    val p = AgentOsTheme.palette
    val ordered = remember(snapshots) { snapshots.sortedBy { it.tick } }
    val timeFormat = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    var selectedIndex by remember(ordered.size) {
        val found = if (replaySnapshotLabel != null) {
            ordered.indexOfFirst { it.label == replaySnapshotLabel }
        } else -1
        mutableIntStateOf(if (found >= 0) found else (ordered.lastIndex).coerceAtLeast(0))
    }
    var isLoopPlaying by remember { mutableStateOf(false) }
    var targetAgentId by remember { mutableStateOf<String?>(null) }
    var mutationBias by remember { mutableStateOf(MutationType.PLANT_FLORA) }
    var coopDelta by remember { mutableFloatStateOf(1f) }
    var explDelta by remember { mutableFloatStateOf(1f) }
    var careDelta by remember { mutableFloatStateOf(0f) }
    var riskDelta by remember { mutableFloatStateOf(0f) }
    var divergenceScale by remember { mutableFloatStateOf(1.0f) }
    var bioWave by remember { mutableStateOf(true) }

    val activeSnap = ordered.getOrNull(selectedIndex.coerceIn(0, (ordered.size - 1).coerceAtLeast(0)))

    // Chronological snapshot replay loop previewing historical Room states inside the 3D viewport
    LaunchedEffect(isLoopPlaying, ordered.size) {
        if (!isLoopPlaying || ordered.size < 2) {
            isLoopPlaying = false
            return@LaunchedEffect
        }
        var idx = selectedIndex.coerceIn(0, ordered.lastIndex)
        while (isLoopPlaying && ordered.isNotEmpty()) {
            onPreviewSnapshot(ordered[idx])
            selectedIndex = idx
            delay(850L)
            idx = (idx + 1) % ordered.size
        }
    }

    val biasOptions = remember {
        listOf(
            MutationType.PLANT_FLORA,
            MutationType.CONSTRUCT,
            MutationType.UPGRADE,
            MutationType.REPAIR,
            MutationType.HARVEST
        )
    }

    Dialog(
        onDismissRequest = {
            isLoopPlaying = false
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        HudPanel(
            backgroundColor = p.surfaceOverlay.copy(alpha = 0.96f),
            borderColor = p.tertiary.copy(alpha = 0.80f),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 18.dp)
                .heightIn(max = 710.dp)
                .testTag("temporal_causality_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(p.tertiary.copy(alpha = 0.18f))
                                .border(1.dp, p.tertiary.copy(alpha = 0.72f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.AltRoute, contentDescription = null, tint = p.tertiary, modifier = Modifier.size(18.dp))
                        }
                        Column {
                            Text(
                                text = "Temporal Causality Re-Injector",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = p.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Replay Room snapshots & alter historical mutation vectors",
                                style = MaterialTheme.typography.labelSmall,
                                color = p.tertiary
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            isLoopPlaying = false
                            onDismiss()
                        },
                        modifier = Modifier.testTag("close_causality_dialog")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close causality re-injector", tint = p.textMuted)
                    }
                }

                if (ordered.isEmpty()) {
                    HudInnerWell(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.History, contentDescription = null, tint = p.textMuted, modifier = Modifier.size(28.dp))
                            Text(
                                text = "No Room snapshots saved yet. Save a checkpoint first to open a causality loop.",
                                style = MaterialTheme.typography.bodySmall,
                                color = p.textSecondary
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Snapshot Selector + Live Loop Playback Strip
                        HudInnerWell(
                            borderColor = p.tertiary.copy(alpha = 0.52f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "ORIGIN SNAPSHOT · T${activeSnap?.tick ?: 0}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = p.tertiary
                                    )
                                    StatusPill(
                                        text = if (isLoopPlaying) "LOOPING" else if (isReplaying) "PREVIEWING" else "ARMED",
                                        accent = if (isLoopPlaying || isReplaying) p.tertiary else p.primary,
                                        showDot = isLoopPlaying
                                    )
                                }

                                if (activeSnap != null) {
                                    Text(
                                        text = "${activeSnap.label} · HLTH ${activeSnap.healthIndex.toInt()}% · ${activeSnap.agentCount} AGT · ${activeSnap.structureCount} BLD · ${timeFormat.format(Date(activeSnap.capturedAtMs))}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = p.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (ordered.size >= 2) {
                                    Slider(
                                        value = selectedIndex.toFloat().coerceIn(0f, ordered.lastIndex.toFloat()),
                                        onValueChange = { v ->
                                            isLoopPlaying = false
                                            val next = v.roundToInt().coerceIn(0, ordered.lastIndex)
                                            if (next != selectedIndex) {
                                                selectedIndex = next
                                                onPreviewSnapshot(ordered[next])
                                            }
                                        },
                                        valueRange = 0f..ordered.lastIndex.toFloat(),
                                        colors = SliderDefaults.colors(
                                            thumbColor = p.tertiary,
                                            activeTrackColor = p.tertiary,
                                            inactiveTrackColor = p.surfaceElevated
                                        ),
                                        modifier = Modifier.testTag("causality_snapshot_slider")
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = { isLoopPlaying = !isLoopPlaying },
                                        enabled = ordered.size >= 2,
                                        border = BorderStroke(1.dp, p.tertiary.copy(alpha = 0.72f)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("causality_loop_play_button")
                                    ) {
                                        Icon(
                                            imageVector = if (isLoopPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            contentDescription = if (isLoopPlaying) "Pause historical loop" else "Play historical loop",
                                            tint = p.tertiary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = if (isLoopPlaying) "Pause Loop" else "Replay Loop",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = p.tertiary
                                        )
                                    }
                                    if (isReplaying) {
                                        OutlinedButton(
                                            onClick = {
                                                isLoopPlaying = false
                                                onExitReplay()
                                            },
                                            border = BorderStroke(1.dp, p.gridLine),
                                            modifier = Modifier.weight(0.9f)
                                        ) {
                                            Text("Return Live", style = MaterialTheme.typography.labelSmall, color = p.textPrimary)
                                        }
                                    }
                                }
                            }
                        }

                        // Counterfactual Branch Divergence Preview Graph
                        CausalityDivergenceChart(
                            history = currentWorld.healthHistory,
                            entropyHistory = currentWorld.entropyHistory,
                            coopDelta = coopDelta.roundToInt(),
                            explDelta = explDelta.roundToInt(),
                            careDelta = careDelta.roundToInt(),
                            riskDelta = riskDelta.roundToInt(),
                            divergenceScale = divergenceScale,
                            mutationBias = mutationBias,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(98.dp)
                        )

                        // Target Agent Scope Selector
                        Text(
                            text = "TARGET AGENT VECTOR",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = p.textMuted
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ScopeChip(
                                label = "ALL AGENTS",
                                selected = targetAgentId == null,
                                accent = p.auroraAccent,
                                onClick = { targetAgentId = null }
                            )
                            agents.forEach { agt ->
                                ScopeChip(
                                    label = agt.codename,
                                    selected = targetAgentId == agt.agentId,
                                    accent = p.primary,
                                    onClick = { targetAgentId = agt.agentId }
                                )
                            }
                        }

                        // Historical Mutation Bias Selector
                        Text(
                            text = "INJECTED MUTATION VECTOR BIAS",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = p.textMuted
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            biasOptions.forEach { bias ->
                                ScopeChip(
                                    label = bias.label,
                                    selected = mutationBias == bias,
                                    accent = p.secondary,
                                    onClick = { mutationBias = bias }
                                )
                            }
                        }

                        // Exact-Eighths Historical Genome Drift Sliders (Extraction & Dominance stay locked per governance)
                        HudInnerWell(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "HISTORICAL GENOME DRIFT (EXACT 1/8 STEPS)",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = p.primary
                                )
                                DeltaSliderRow("Cooperation Δ", coopDelta, p.secondary) { coopDelta = it }
                                DeltaSliderRow("Exploration Δ", explDelta, p.primary) { explDelta = it }
                                DeltaSliderRow("Care Δ", careDelta, p.auroraAccent) { careDelta = it }
                                DeltaSliderRow("Risk Δ", riskDelta, p.tertiary) { riskDelta = it }

                                Spacer(Modifier.height(2.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Divergence Amplitude",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = p.textSecondary
                                    )
                                    Text(
                                        text = "${"%.2f".format(divergenceScale)}×",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = p.tertiary
                                    )
                                }
                                Slider(
                                    value = divergenceScale,
                                    onValueChange = { divergenceScale = it },
                                    valueRange = 0.25f..2.0f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = p.tertiary,
                                        activeTrackColor = p.tertiary,
                                        inactiveTrackColor = p.surfaceElevated
                                    ),
                                    modifier = Modifier.testTag("causality_divergence_slider")
                                )

                                // Toggle biosphere organic mutation wave
                                Surface(
                                    color = if (bioWave) p.secondary.copy(alpha = 0.20f) else p.surfaceElevated.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, if (bioWave) p.secondary else p.gridLine.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { bioWave = !bioWave }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Catalyze organic fauna mutation wave on branch",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (bioWave) p.secondary else p.textMuted
                                        )
                                        Text(
                                            text = if (bioWave) "ON" else "OFF",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (bioWave) p.secondary else p.textMuted
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = "Note: Extraction & Dominance traits remain locked pending Council vote. Meridian total remains strictly conserved at 1,460.0u.",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                            color = p.textMuted
                        )
                    }

                    // Primary Re-Inject Action
                    Button(
                        onClick = {
                            val snap = activeSnap ?: return@Button
                            isLoopPlaying = false
                            onReinjectLoop(
                                CausalityReinjectionSpec(
                                    snapshot = snap,
                                    targetAgentId = targetAgentId,
                                    mutationBias = mutationBias,
                                    cooperationDeltaEighths = coopDelta.roundToInt(),
                                    explorationDeltaEighths = explDelta.roundToInt(),
                                    careDeltaEighths = careDelta.roundToInt(),
                                    riskDeltaEighths = riskDelta.roundToInt(),
                                    divergenceScale = divergenceScale,
                                    triggerBioMutationWave = bioWave
                                )
                            )
                            onDismiss()
                        },
                        enabled = activeSnap != null,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = p.tertiary,
                            contentColor = p.voidDeep
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reinject_causality_loop_button")
                    ) {
                        Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Re-Inject Altered Timeline from T${activeSnap?.tick ?: 0}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScopeChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val p = AgentOsTheme.palette
    Surface(
        color = if (selected) accent.copy(alpha = 0.24f) else p.surfaceElevated.copy(alpha = 0.55f),
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, if (selected) accent else p.gridLine.copy(alpha = 0.5f)),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = if (selected) accent else p.textMuted,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun DeltaSliderRow(
    label: String,
    value: Float,
    accent: Color,
    onValueChange: (Float) -> Unit
) {
    val p = AgentOsTheme.palette
    val step = value.roundToInt()
    val signedText = if (step > 0) "+$step/8" else "$step/8"
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = p.textSecondary)
            Text(
                text = signedText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = if (step == 0) p.textMuted else accent
            )
        }
        Slider(
            value = value,
            onValueChange = { onValueChange(it.roundToInt().toFloat()) },
            valueRange = -3f..3f,
            steps = 5,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = p.surfaceElevated
            ),
            modifier = Modifier.height(32.dp)
        )
    }
}

@Composable
private fun CausalityDivergenceChart(
    history: List<Float>,
    entropyHistory: List<Float>,
    coopDelta: Int,
    explDelta: Int,
    careDelta: Int,
    riskDelta: Int,
    divergenceScale: Float,
    mutationBias: MutationType,
    modifier: Modifier = Modifier
) {
    val p = AgentOsTheme.palette
    val series = remember(history) {
        if (history.size >= 4) history.takeLast(24) else listOf(72f, 74f, 73f, 76f, 75f, 78f)
    }
    val biasShift = when (mutationBias) {
        MutationType.PLANT_FLORA -> 5.5f
        MutationType.REPAIR -> 4.2f
        MutationType.UPGRADE -> 3.0f
        MutationType.CONSTRUCT -> 1.8f
        MutationType.HARVEST -> -2.2f
        MutationType.POLICY_BLOCK -> -1.0f
    }
    val netShift = ((coopDelta + careDelta) * 2.1f + explDelta * 0.8f - riskDelta * 1.4f + biasShift) * divergenceScale

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(p.voidDeep.copy(alpha = 0.88f))
            .border(1.dp, p.gridLine.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "COUNTERFACTUAL BRANCH · ORIGINAL vs RE-INJECTED",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
                color = p.textMuted
            )
            Text(
                text = "${if (netShift >= 0f) "+" else ""}${"%.1f".format(netShift)}% ΔHLTH",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = if (netShift >= 0f) p.secondary else p.tertiary
            )
        }
        Spacer(Modifier.height(3.dp))
        Canvas(modifier = Modifier.fillMaxWidth().weight(1f)) {
            val w = size.width
            val h = size.height
            val n = series.size.coerceAtLeast(2)
            val splitIdx = (n * 0.48f).roundToInt().coerceIn(1, n - 2)
            val minV = 18f
            val maxV = 100f
            fun mapY(v: Float): Float = h - ((v.coerceIn(minV, maxV) - minV) / (maxV - minV)) * h

            val origPath = Path()
            val branchPath = Path()
            val lastEnt = entropyHistory.lastOrNull() ?: 28f

            for (i in 0 until n) {
                val x = (i.toFloat() / (n - 1)) * w
                val yOrig = mapY(series[i])
                if (i == 0) origPath.moveTo(x, yOrig) else origPath.lineTo(x, yOrig)

                if (i == splitIdx) {
                    branchPath.moveTo(x, yOrig)
                } else if (i > splitIdx) {
                    val frac = (i - splitIdx).toFloat() / (n - 1 - splitIdx).coerceAtLeast(1)
                    val osc = sin(frac * 5f + lastEnt * 0.08f) * 2.8f * divergenceScale
                    val yBranch = mapY(series[i] + netShift * frac + osc)
                    branchPath.lineTo(x, yBranch)
                }
            }

            // Vertical loop injection epoch marker
            val splitX = (splitIdx.toFloat() / (n - 1)) * w
            drawLine(
                color = p.tertiary.copy(alpha = 0.55f),
                start = Offset(splitX, 0f),
                end = Offset(splitX, h),
                strokeWidth = 1.4f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f), 0f)
            )
            drawPath(
                origPath,
                color = p.primary.copy(alpha = 0.55f),
                style = Stroke(width = 1.8f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f), 0f))
            )
            drawPath(
                branchPath,
                color = p.tertiary,
                style = Stroke(width = 2.4f, cap = StrokeCap.Round)
            )
            drawCircle(color = p.tertiary, radius = 4f, center = Offset(splitX, mapY(series[splitIdx])))
        }
    }
}

package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AgentManifest
import com.example.model.CognitionTraceStatus
import com.example.model.GeminiCognitionState
import com.example.model.GeminiCognitionTrace
import com.example.model.VocabularyFirewall
import com.example.ui.theme.BioEmerald
import com.example.ui.theme.CyanSignal
import com.example.ui.theme.GridLine
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.ThermalCoral
import com.example.ui.theme.VioletCouncil

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeminiTelemetryFeedSheet(
    traces: List<GeminiCognitionTrace>,
    geminiState: GeminiCognitionState,
    agents: List<AgentManifest>,
    selectedAgentFilter: String?,
    cleanBuyerFace: Boolean,
    killSwitchActive: Boolean,
    isReplaying: Boolean,
    onSelectFilter: (String?) -> Unit,
    onClearTraces: () -> Unit,
    onTriggerGemini: (String?) -> Unit,
    onSpeakText: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurface,
        contentColor = TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GeminiTelemetryFeedHeader(
                traceCount = traces.size,
                isThinking = geminiState is GeminiCognitionState.Thinking,
                canTrigger = !killSwitchActive && !isReplaying,
                selectedAgentFilter = selectedAgentFilter,
                onTriggerGemini = onTriggerGemini,
                onClearTraces = onClearTraces
            )

            GeminiTelemetryFilterRow(
                agents = agents,
                selectedAgentFilter = selectedAgentFilter,
                onSelectFilter = onSelectFilter
            )

            val filtered = remember(traces, selectedAgentFilter) {
                if (selectedAgentFilter == null) traces else traces.filter { it.agentId == selectedAgentFilter }
            }

            if (filtered.isEmpty()) {
                GeminiTelemetryEmptyState(
                    hasAnyTraces = traces.isNotEmpty(),
                    isThinking = geminiState is GeminiCognitionState.Thinking,
                    canTrigger = !killSwitchActive && !isReplaying,
                    onTriggerGemini = { onTriggerGemini(selectedAgentFilter) }
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(420.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(filtered, key = { _, item -> item.traceId }) { index, trace ->
                        GeminiCognitionTraceCard(
                            trace = trace,
                            cleanBuyerFace = cleanBuyerFace,
                            defaultExpanded = index == 0 || trace.status == CognitionTraceStatus.STREAMING,
                            onSpeakText = onSpeakText
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun GeminiTelemetryInlineSection(
    traces: List<GeminiCognitionTrace>,
    geminiState: GeminiCognitionState,
    agents: List<AgentManifest>,
    selectedAgentFilter: String?,
    cleanBuyerFace: Boolean,
    killSwitchActive: Boolean,
    isReplaying: Boolean,
    onSelectFilter: (String?) -> Unit,
    onClearTraces: () -> Unit,
    onTriggerGemini: (String?) -> Unit,
    onSpeakText: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val filtered = remember(traces, selectedAgentFilter) {
        if (selectedAgentFilter == null) traces else traces.filter { it.agentId == selectedAgentFilter }
    }

    HudPanel(
        borderColor = if (geminiState is GeminiCognitionState.Thinking) VioletCouncil else GridLine,
        modifier = modifier
            .fillMaxWidth()
            .testTag("inline_gemini_telemetry_section")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GeminiTelemetryFeedHeader(
                traceCount = traces.size,
                isThinking = geminiState is GeminiCognitionState.Thinking,
                canTrigger = !killSwitchActive && !isReplaying,
                selectedAgentFilter = selectedAgentFilter,
                onTriggerGemini = onTriggerGemini,
                onClearTraces = onClearTraces
            )

            GeminiTelemetryFilterRow(
                agents = agents,
                selectedAgentFilter = selectedAgentFilter,
                onSelectFilter = onSelectFilter
            )

            if (filtered.isEmpty()) {
                GeminiTelemetryEmptyState(
                    hasAnyTraces = traces.isNotEmpty(),
                    isThinking = geminiState is GeminiCognitionState.Thinking,
                    canTrigger = !killSwitchActive && !isReplaying,
                    onTriggerGemini = { onTriggerGemini(selectedAgentFilter) }
                )
            } else {
                filtered.take(6).forEachIndexed { index, trace ->
                    GeminiCognitionTraceCard(
                        trace = trace,
                        cleanBuyerFace = cleanBuyerFace,
                        defaultExpanded = index == 0 || trace.status == CognitionTraceStatus.STREAMING,
                        onSpeakText = onSpeakText
                    )
                }
            }
        }
    }
}

@Composable
private fun GeminiTelemetryFeedHeader(
    traceCount: Int,
    isThinking: Boolean,
    canTrigger: Boolean,
    selectedAgentFilter: String?,
    onTriggerGemini: (String?) -> Unit,
    onClearTraces: () -> Unit
) {
    val pulseTransition = rememberInfiniteTransition(label = "feed_live_pulse")
    val liveAlpha by pulseTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 680),
            repeatMode = RepeatMode.Reverse
        ),
        label = "feed_live_alpha"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background((if (isThinking) VioletCouncil else BioEmerald).copy(alpha = if (isThinking) liveAlpha else 0.9f))
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Gemini Cognition Feed",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                StatusPill(
                    text = if (isThinking) "STREAMING" else "$traceCount",
                    accent = if (isThinking) VioletCouncil else CyanSignal
                )
            }
            Text(
                text = "Live thought chains, action plans & IPC dispatch",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }
        if (traceCount > 0) {
            IconButton(
                onClick = onClearTraces,
                modifier = Modifier.testTag("feed_clear_traces_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteSweep,
                    contentDescription = "Clear cognition traces",
                    tint = TextMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Button(
            onClick = { onTriggerGemini(selectedAgentFilter) },
            enabled = !isThinking && canTrigger,
            colors = ButtonDefaults.buttonColors(
                containerColor = VioletCouncil,
                contentColor = ObsidianVoid
            ),
            modifier = Modifier.testTag("feed_run_gemini_button")
        ) {
            if (isThinking) {
                CircularProgressIndicator(
                    color = ObsidianVoid,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(14.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = if (isThinking) "Live…" else "Step",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
            )
        }
    }
}

@Composable
private fun GeminiTelemetryFilterRow(
    agents: List<AgentManifest>,
    selectedAgentFilter: String?,
    onSelectFilter: (String?) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        FilterChip(
            selected = selectedAgentFilter == null,
            onClick = { onSelectFilter(null) },
            label = { Text("ALL") },
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = VioletCouncil.copy(alpha = 0.22f),
                selectedLabelColor = VioletCouncil
            ),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("cognition_filter_all")
        )
        agents.take(6).forEach { agent ->
            FilterChip(
                selected = selectedAgentFilter == agent.agentId,
                onClick = { onSelectFilter(agent.agentId) },
                label = { Text(agent.codename) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = roleColor(agent.role).copy(alpha = 0.22f),
                    selectedLabelColor = roleColor(agent.role)
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("cognition_filter_${agent.agentId}")
            )
        }
    }
}

@Composable
private fun GeminiTelemetryEmptyState(
    hasAnyTraces: Boolean,
    isThinking: Boolean,
    canTrigger: Boolean,
    onTriggerGemini: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianVoid.copy(alpha = 0.72f))
            .border(1.dp, GridLine.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Psychology,
            contentDescription = null,
            tint = VioletCouncil.copy(alpha = 0.85f),
            modifier = Modifier.size(32.dp)
        )
        Text(
            text = if (hasAnyTraces) {
                "No traces for this agent yet"
            } else {
                "Ready to capture live Gemini cognition"
            },
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary
        )
        Text(
            text = "Run a Gemini Step to stream real-time reasoning chains, ordered action plans, and IPC dispatch directly from the model.",
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted
        )
        Button(
            onClick = onTriggerGemini,
            enabled = !isThinking && canTrigger,
            colors = ButtonDefaults.buttonColors(
                containerColor = VioletCouncil,
                contentColor = ObsidianVoid
            ),
            modifier = Modifier.testTag("feed_empty_trigger_gemini")
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Trigger Gemini Step", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
        }
    }
}

@Composable
fun GeminiCognitionTraceCard(
    trace: GeminiCognitionTrace,
    cleanBuyerFace: Boolean,
    defaultExpanded: Boolean,
    onSpeakText: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember(trace.traceId, trace.status) { mutableStateOf(defaultExpanded) }
    val statusAccent = when (trace.status) {
        CognitionTraceStatus.STREAMING -> VioletCouncil
        CognitionTraceStatus.COMMITTED -> BioEmerald
        CognitionTraceStatus.FAILOVER_COMMITTED -> SolarAmber
        CognitionTraceStatus.FAILED -> ThermalCoral
    }
    val roleAccent = roleColor(trace.agentRole)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("cognition_trace_${trace.traceId}"),
        shape = RoundedCornerShape(12.dp),
        color = ObsidianVoid.copy(alpha = 0.86f),
        border = BorderStroke(
            width = if (trace.status == CognitionTraceStatus.STREAMING) 1.5.dp else 1.dp,
            color = statusAccent.copy(alpha = if (trace.status == CognitionTraceStatus.STREAMING) 0.85f else 0.45f)
        )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Card Header Row (clickable to expand/collapse)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(roleAccent)
                )
                Text(
                    text = trace.agentCodename,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary
                )
                StatusPill(trace.agentRole.shortCode, roleAccent)
                StatusPill(trace.status.label, statusAccent, showDot = trace.status == CognitionTraceStatus.STREAMING)
                Spacer(Modifier.weight(1f))
                Text(
                    text = "T${trace.tick}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = TextMuted
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse trace" else "Expand trace",
                    tint = TextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }

            // Compact Metadata Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TraceMetricChip("MODEL", trace.modelUsed.removePrefix("gemini-"), if (trace.didFailover) SolarAmber else CyanSignal)
                TraceMetricChip("LAT", "${trace.latencyMs}ms", TextPrimary)
                TraceMetricChip("STREAM", "${trace.streamedChars}B", VioletCouncil)
                if (trace.confidencePercent != null) {
                    TraceMetricChip("CONF", "${trace.confidencePercent}%", BioEmerald)
                }
            }

            // Live Streaming Phase & Raw Token Preview
            if (trace.status == CognitionTraceStatus.STREAMING) {
                LinearProgressIndicator(
                    color = VioletCouncil,
                    trackColor = ObsidianElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                )
                Text(
                    text = trace.phaseLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = VioletCouncil
                )
                if (trace.rawStreamPreview.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(ObsidianElevated.copy(alpha = 0.65f))
                            .border(1.dp, VioletCouncil.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                            .padding(8.dp)
                    ) {
                        Text(
                            text = trace.rawStreamPreview,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp,
                                lineHeight = 14.sp
                            ),
                            color = TextPrimary.copy(alpha = 0.85f),
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else if (trace.status == CognitionTraceStatus.FAILED) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(ThermalCoral.copy(alpha = 0.14f))
                        .border(1.dp, ThermalCoral.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = ThermalCoral, modifier = Modifier.size(16.dp))
                    Text(
                        text = trace.errorMessage ?: "Gemini inference failed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ThermalCoral
                    )
                }
            } else {
                // Action Headline
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusPill(
                        text = buildString {
                            append(trace.action)
                            if (trace.targetGx != null && trace.targetGz != null) {
                                append(" @(${trace.targetGx},${trace.targetGz})")
                            }
                        },
                        accent = CyanSignal
                    )
                    if (!trace.structureType.isNullOrBlank()) {
                        StatusPill(trace.structureType.replace('_', ' '), SolarAmber)
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(
                        onClick = {
                            val spoken = buildString {
                                append("${trace.agentCodename} planned ${trace.action}. ")
                                if (trace.thoughtChain.isNotEmpty()) {
                                    append("Reasoning: ${trace.thoughtChain.joinToString(". ")}. ")
                                }
                                if (trace.actionPlan.isNotEmpty()) {
                                    append("Steps: ${trace.actionPlan.joinToString(". ")}.")
                                }
                            }
                            onSpeakText(VocabularyFirewall.sanitizeForBuyerFace(spoken, cleanBuyerFace))
                        },
                        modifier = Modifier.testTag("speak_trace_${trace.traceId}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VolumeUp,
                            contentDescription = "Read thought chain and plan aloud",
                            tint = CyanSignal,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Text(
                    text = VocabularyFirewall.sanitizeForBuyerFace(trace.taskLabel, cleanBuyerFace),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = TextPrimary
                )

                AnimatedVisibility(visible = expanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HorizontalDivider(color = GridLine.copy(alpha = 0.45f))

                        // Thought Chain Timeline
                        if (trace.thoughtChain.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Psychology,
                                        contentDescription = null,
                                        tint = VioletCouncil,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "THOUGHT CHAIN",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.7.sp
                                        ),
                                        color = VioletCouncil
                                    )
                                }
                                trace.thoughtChain.forEach { step ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .padding(top = 5.dp)
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(VioletCouncil)
                                        )
                                        Text(
                                            text = VocabularyFirewall.sanitizeForBuyerFace(step, cleanBuyerFace),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextPrimary.copy(alpha = 0.90f),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }

                        // Action Plan Steps
                        if (trace.actionPlan.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Route,
                                        contentDescription = null,
                                        tint = BioEmerald,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "ACTION PLAN",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.7.sp
                                        ),
                                        color = BioEmerald
                                    )
                                }
                                trace.actionPlan.forEachIndexed { idx, step ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(ObsidianElevated.copy(alpha = 0.48f))
                                            .padding(horizontal = 8.dp, vertical = 5.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Text(
                                            text = "${idx + 1}.",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = BioEmerald
                                        )
                                        Text(
                                            text = VocabularyFirewall.sanitizeForBuyerFace(step, cleanBuyerFace),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextPrimary.copy(alpha = 0.92f),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }

                        // IPC & Working Memory Footer
                        if (!trace.ipcMessage.isNullOrBlank() || !trace.workingMemoryUpdate.isNullOrBlank()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(ObsidianElevated.copy(alpha = 0.40f))
                                    .border(1.dp, GridLine.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                if (!trace.ipcMessage.isNullOrBlank()) {
                                    Text(
                                        text = "IPC [${trace.ipcChannel ?: "COUNCIL"} · ${trace.ipcIntent ?: "GEMINI_PLAN"}]: " +
                                            VocabularyFirewall.sanitizeForBuyerFace(trace.ipcMessage, cleanBuyerFace),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CyanSignal.copy(alpha = 0.92f)
                                    )
                                }
                                if (!trace.workingMemoryUpdate.isNullOrBlank()) {
                                    Text(
                                        text = "MEMORY: " + VocabularyFirewall.sanitizeForBuyerFace(trace.workingMemoryUpdate, cleanBuyerFace),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted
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

@Composable
private fun TraceMetricChip(label: String, value: String, accent: Color) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(ObsidianElevated.copy(alpha = 0.65f))
            .border(1.dp, GridLine.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.5.sp),
            color = TextMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.sp
            ),
            color = accent,
            maxLines = 1
        )
    }
}

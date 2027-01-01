package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChildFriendly
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AuroraCatalog
import com.example.model.AgentLifecycleState
import com.example.model.AgentManifest
import com.example.model.MeridianState
import com.example.model.SentienceLadderStage
import com.example.model.VocabularyFirewall
import com.example.model.WorldState
import com.example.ui.theme.BioEmerald
import com.example.ui.theme.CyanSignal
import com.example.ui.theme.GridLine
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.ThermalCoral
import com.example.ui.theme.VioletCouncil
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun GenomeEvolutionVisualizer(
    world: WorldState,
    cleanBuyerFace: Boolean,
    onTriggerEpoch: () -> Unit,
    onSpeakText: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val agents = world.agents
    var selectedAgentId by remember(agents.size) { mutableStateOf(agents.firstOrNull()?.agentId) }
    val selectedAgent = remember(agents, selectedAgentId) {
        agents.firstOrNull { it.agentId == selectedAgentId } ?: agents.firstOrNull()
    }

    // Compute population mean across all 7 traits in eighths (0..8)
    val populationMeanEighths = remember(agents) {
        if (agents.isEmpty()) List(7) { 4f }
        else {
            val sums = FloatArray(7)
            agents.forEach { a ->
                a.genome.traitEntries().forEachIndexed { idx, pair -> sums[idx] += pair.second.toFloat() }
            }
            sums.map { it / agents.size.toFloat() }
        }
    }

    val eligibleParents = remember(agents) {
        agents.filter {
            it.lifecycle == AgentLifecycleState.RUNNING &&
                it.genome.cooperation > 0.5f &&
                it.genome.care > 0.5f &&
                it.meridianTenths >= MeridianState.REPRO_MIN_ENERGY_TENTHS
        }
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1) 7-Trait Genome Radar Chart + Epoch Control
        SectionHeader(
            title = "${VocabularyFirewall.evolutionSystemName(cleanBuyerFace)} · Epoch ${world.epoch}",
            subtitle = "7-trait radar vs. population mean · ±1/8 step bound"
        )
        Button(
            onClick = onTriggerEpoch,
            colors = ButtonDefaults.buttonColors(containerColor = VioletCouncil, contentColor = ObsidianVoid),
            modifier = Modifier.fillMaxWidth().testTag("trigger_epoch_button")
        ) {
            Icon(Icons.Rounded.Science, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(VocabularyFirewall.epochButtonLabel(cleanBuyerFace), style = MaterialTheme.typography.labelLarge)
        }

        if (selectedAgent != null) {
            val g = selectedAgent.genome
            val p = com.example.ui.theme.AgentOsTheme.palette
            HudPanel(
                borderColor = p.auroraAccent.copy(alpha = 0.62f),
                modifier = Modifier.fillMaxWidth().testTag("genome_radar_card")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Agent Selector Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        agents.forEach { agt ->
                            FilterChip(
                                selected = agt.agentId == selectedAgent.agentId,
                                onClick = { selectedAgentId = agt.agentId },
                                label = { Text("${agt.codename} G${agt.genome.generation}") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = VioletCouncil.copy(alpha = 0.24f),
                                    selectedLabelColor = VioletCouncil
                                ),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            )
                        }
                    }

                    // 7-Axis Heptagon Radar Canvas
                    GenomeHeptagonRadarChart(
                        agentValuesEighths = g.traitEntries().map { it.second.toFloat() },
                        meanValuesEighths = populationMeanEighths,
                        traitLabels = g.traitEntries().map { it.first },
                        agentAccent = roleColor(selectedAgent.role),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        RadarLegendChip(selectedAgent.codename, roleColor(selectedAgent.role))
                        Spacer(Modifier.width(12.dp))
                        RadarLegendChip("POP MEAN", BioEmerald)
                        Spacer(Modifier.width(12.dp))
                        RadarLegendChip("VOTE-LOCKED", SolarAmber)
                    }

                    HorizontalDivider(color = GridLine.copy(alpha = 0.45f))

                    // Exact Trait Breakdown Rows
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            text = "${selectedAgent.codename} · Gen ${g.generation} · Mutations ${g.mutationCount}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                        Text(
                            text = "FIT ${g.attestedFitness} · ${MeridianState.formatTenths(selectedAgent.meridianTenths)}u",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = BioEmerald
                        )
                    }

                    g.traitEntries().forEach { (traitName, eighths) ->
                        val isLocked = traitName == "Extraction" || traitName == "Dominance"
                        val barColor = if (isLocked) SolarAmber else roleColor(selectedAgent.role)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = traitName,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isLocked) SolarAmber else TextMuted,
                                modifier = Modifier.width(80.dp),
                                maxLines = 1
                            )
                            LinearProgressIndicator(
                                progress = { (eighths / 8f).coerceIn(0f, 1f) },
                                color = barColor,
                                trackColor = ObsidianElevated,
                                modifier = Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp))
                            )
                            Text(
                                text = "$eighths/8 (${"%.2f".format(eighths / 8f)})",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp),
                                color = TextPrimary
                            )
                            if (isLocked) {
                                Icon(Icons.Rounded.Lock, contentDescription = "Requires collective peer vote", tint = SolarAmber, modifier = Modifier.size(12.dp))
                            }
                        }
                    }

                    if (g.parentAId != null || g.parentBId != null) {
                        Text(
                            text = "Lineage: ${g.parentAId ?: "GENESIS"} + ${g.parentBId ?: "GENESIS"} (escrow-funded, 0 minted)",
                            style = MaterialTheme.typography.labelSmall,
                            color = BioEmerald
                        )
                    }
                }
            }
        }

        // 2) Reproduction Escrow Tracker Card
        val escrowPalette = com.example.ui.theme.AgentOsTheme.palette
        HudPanel(
            borderColor = if (eligibleParents.size >= 2) escrowPalette.secondary.copy(alpha = 0.68f) else escrowPalette.gridLine,
            modifier = Modifier.fillMaxWidth().testTag("reproduction_escrow_tracker")
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.ChildFriendly, contentDescription = null, tint = escrowPalette.secondary, modifier = Modifier.size(18.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Reproduction Escrow Tracker",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                        Text(
                            text = "Requires 2 eligible parents (Coop > 0.5, Care > 0.5, ≥90.0u) · 0 minted",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                    StatusPill(
                        text = if (eligibleParents.size >= 2) "PAIR READY (${eligibleParents.size})" else "AWAITING (${eligibleParents.size}/2)",
                        accent = if (eligibleParents.size >= 2) BioEmerald else SolarAmber
                    )
                }

                // Live escrow bar
                val escrowFrac = (world.meridian.escrowTenths / 300f).coerceIn(0f, 1f)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = "Staged Escrow Balance",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                    Text(
                        text = "${MeridianState.formatTenths(world.meridian.escrowTenths)} / 30.0u endowment",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                        color = VioletCouncil
                    )
                }
                LinearProgressIndicator(
                    progress = { escrowFrac },
                    color = VioletCouncil,
                    trackColor = ObsidianElevated,
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(3.5.dp))
                )

                // Compact parent eligibility matrix chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    agents.forEach { agt ->
                        val coopOk = agt.genome.cooperation > 0.5f
                        val careOk = agt.genome.care > 0.5f
                        val energyOk = agt.meridianTenths >= MeridianState.REPRO_MIN_ENERGY_TENTHS
                        val runOk = agt.lifecycle == AgentLifecycleState.RUNNING
                        val ready = coopOk && careOk && energyOk && runOk
                        val accent = if (ready) BioEmerald else SolarAmber
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(ObsidianVoid.copy(alpha = 0.72f))
                                .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 9.dp, vertical = 6.dp)
                        ) {
                            Text(agt.codename, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = accent)
                            Text(
                                text = "C:${if (coopOk) "✓" else "×"} R:${if (careOk) "✓" else "×"} E:${MeridianState.formatTenths(agt.meridianTenths)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontSize = 9.sp),
                                color = TextMuted
                            )
                        }
                    }
                }

                if (world.lineageBirths.isNotEmpty()) {
                    HorizontalDivider(color = GridLine.copy(alpha = 0.45f))
                    Text(VocabularyFirewall.lineageSectionLabel(cleanBuyerFace), style = MaterialTheme.typography.labelMedium, color = BioEmerald)
                    world.lineageBirths.take(5).forEach { birth ->
                        Text(
                            text = "${birth.childCodename} (Gen ${birth.generation}) ← ${birth.parentAId} + ${birth.parentBId} · ${MeridianState.formatTenths(birth.escrowFundedTenths)}u @ T${birth.tick}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = TextPrimary
                        )
                    }
                }
            }
        }

        // 2b) Interactive Trait Mutation Sandbox (Manual Gene Splicing + Sentience Threshold Stress-Test)
        GenomeMutationSandboxCard(
            world = world,
            selectedAgent = selectedAgent,
            onSpeakText = onSpeakText
        )

        // 3) Interactive 5-Stage Sentience Verification Ladder Inspector
        SectionHeader(
            title = "5-Stage Sentience Gate Inspector",
            subtitle = "100% independent verifiability required · Ruling C5: ALL SHUT"
        )
        AuroraCatalog.sentienceLadderStages.forEach { stage ->
            SentienceStageInspectorCard(stage = stage, onSpeakText = onSpeakText)
        }
    }
}

@Composable
private fun SentienceStageInspectorCard(
    stage: SentienceLadderStage,
    onSpeakText: (String) -> Unit
) {
    var expanded by remember(stage.stage) { mutableStateOf(stage.stage == 1) }
    HudPanel(
        borderColor = ThermalCoral.copy(alpha = if (expanded) 0.72f else 0.35f),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sentience_stage_${stage.stage}")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(ThermalCoral.copy(alpha = 0.18f))
                        .border(1.dp, ThermalCoral.copy(alpha = 0.7f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${stage.stage}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                        color = ThermalCoral
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(stage.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text(
                        text = if (expanded) "Tap to collapse gate dossier" else stage.observedStatus,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StatusPill("SHUT", ThermalCoral)
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse stage" else "Expand stage",
                    tint = TextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HorizontalDivider(color = GridLine.copy(alpha = 0.45f))
                    Text("CRITERION: ${stage.criterion}", style = MaterialTheme.typography.bodySmall, color = TextPrimary.copy(alpha = 0.92f))
                    Text("FALSIFIER: ${stage.falsifier}", style = MaterialTheme.typography.labelSmall, color = SolarAmber)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "OBSERVED: ${stage.observedStatus}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = ThermalCoral,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                onSpeakText("Stage ${stage.stage}: ${stage.title}. Status SHUT. Criterion: ${stage.criterion}. Falsifier: ${stage.falsifier}.")
                            },
                            modifier = Modifier.testTag("speak_stage_${stage.stage}")
                        ) {
                            Icon(Icons.Rounded.VolumeUp, contentDescription = "Read stage criteria aloud", tint = CyanSignal, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GenomeHeptagonRadarChart(
    agentValuesEighths: List<Float>,
    meanValuesEighths: List<Float>,
    traitLabels: List<String>,
    agentAccent: Color,
    modifier: Modifier = Modifier
) {
    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            color = android.graphics.Color.parseColor("#CBD5E1")
            textSize = 22f
        }
    }

    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianVoid.copy(alpha = 0.85f))
            .border(1.dp, GridLine.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
    ) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.52f
        val maxR = minOf(size.width, size.height) * 0.34f
        val count = 7

        fun vertex(axis: Int, norm: Float): Offset {
            val angle = -PI / 2.0 + axis * (2.0 * PI / count)
            return Offset(cx + (cos(angle) * maxR * norm).toFloat(), cy + (sin(angle) * maxR * norm).toFloat())
        }

        // Concentric heptagon guide rings (2/8, 4/8, 6/8, 8/8)
        listOf(0.25f, 0.50f, 0.75f, 1.0f).forEach { ring ->
            val path = Path().apply {
                for (i in 0 until count) {
                    val p = vertex(i, ring)
                    if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                }
                close()
            }
            drawPath(path, color = GridLine.copy(alpha = if (ring == 1f) 0.7f else 0.35f), style = Stroke(width = 1f))
        }

        // Radial axes + labels
        for (i in 0 until count) {
            val tip = vertex(i, 1f)
            val labelName = traitLabels.getOrNull(i) ?: "T$i"
            val isLocked = labelName == "Extraction" || labelName == "Dominance"
            drawLine(
                color = if (isLocked) SolarAmber.copy(alpha = 0.55f) else GridLine.copy(alpha = 0.45f),
                start = Offset(cx, cy),
                end = tip,
                strokeWidth = 1.2f
            )
            val lp = vertex(i, 1.24f)
            labelPaint.color = if (isLocked) android.graphics.Color.parseColor("#FBBF24") else android.graphics.Color.parseColor("#CBD5E1")
            drawContext.canvas.nativeCanvas.drawText(labelName.take(8).uppercase(), lp.x, lp.y + 6f, labelPaint)
        }

        // Population mean polygon (dashed emerald)
        val meanPath = Path().apply {
            for (i in 0 until count) {
                val p = vertex(i, (meanValuesEighths.getOrNull(i) ?: 4f) / 8f)
                if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
            }
            close()
        }
        drawPath(meanPath, color = BioEmerald.copy(alpha = 0.12f))
        drawPath(
            meanPath,
            color = BioEmerald.copy(alpha = 0.85f),
            style = Stroke(width = 2.0f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f))
        )

        // Selected agent polygon
        val agentPath = Path().apply {
            for (i in 0 until count) {
                val p = vertex(i, (agentValuesEighths.getOrNull(i) ?: 4f) / 8f)
                if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
            }
            close()
        }
        drawPath(agentPath, color = agentAccent.copy(alpha = 0.24f))
        drawPath(agentPath, color = agentAccent, style = Stroke(width = 2.4f, cap = StrokeCap.Round))

        // Vertex dots
        for (i in 0 until count) {
            val labelName = traitLabels.getOrNull(i) ?: ""
            val isLocked = labelName == "Extraction" || labelName == "Dominance"
            val p = vertex(i, (agentValuesEighths.getOrNull(i) ?: 4f) / 8f)
            drawCircle(color = if (isLocked) SolarAmber else agentAccent, radius = 5f, center = p)
            drawCircle(color = Color.White, radius = 2.2f, center = p)
        }
    }
}

@Composable
private fun RadarLegendChip(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.4.sp), color = TextMuted)
    }
}

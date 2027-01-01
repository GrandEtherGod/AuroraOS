package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.Biotech
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shuffle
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
import androidx.compose.runtime.mutableStateListOf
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
import com.example.model.AgentManifest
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
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private val TRAIT_NAMES = listOf(
    "Cooperation",
    "Exploration",
    "Care",
    "Risk",
    "Channeling",
    "Extraction",
    "Dominance"
)

private val VOTE_LOCKED_INDICES = setOf(5, 6) // Extraction, Dominance

private data class SimulatedStageEvaluation(
    val stage: Int,
    val title: String,
    val heuristicScore: Int, // 0..100 hypothetical score
    val passesStrictness: Boolean,
    val detail: String
)

/**
 * Isolated What-If trait mutation & gene-splicing sandbox with live sentience threshold testing.
 * Strictly sandbox-only: NEVER modifies live Canon genomes or Ruling C5 (all 5 gates stay SHUT).
 */
@Composable
fun GenomeMutationSandboxCard(
    world: WorldState,
    selectedAgent: AgentManifest?,
    onSpeakText: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val agents = world.agents
    val baseAgent = selectedAgent ?: agents.firstOrNull() ?: return
    val baseValues = remember(baseAgent.agentId, baseAgent.genome) {
        baseAgent.genome.traitEntries().map { it.second }
    }

    var parentAId by remember(agents.size) { mutableStateOf(baseAgent.agentId) }
    var parentBId by remember(agents.size) {
        mutableStateOf(agents.firstOrNull { it.agentId != baseAgent.agentId }?.agentId ?: baseAgent.agentId)
    }
    var crossoverCut by remember { mutableIntStateOf(3) } // 1..6 split point
    var strictnessPercent by remember { mutableFloatStateOf(100f) } // Canon default = 100%
    var driftSeed by remember { mutableIntStateOf(1) }

    val splicedEighths = remember {
        mutableStateListOf<Int>().apply { addAll(baseValues) }
    }

    // Re-sync baseline when user switches selected agent above
    LaunchedEffect(baseAgent.agentId) {
        parentAId = baseAgent.agentId
        if (parentBId == baseAgent.agentId) {
            parentBId = agents.firstOrNull { it.agentId != baseAgent.agentId }?.agentId ?: baseAgent.agentId
        }
        val fresh = baseAgent.genome.traitEntries().map { it.second }
        fresh.forEachIndexed { idx, v -> splicedEighths[idx] = v }
    }

    val liveSnapshot = baseAgent.genome.traitEntries().map { it.second }
    val strictnessInt = strictnessPercent.roundToInt()

    // Compute simulated metrics from spliced vector
    val coop = splicedEighths[0] / 8f
    val explore = splicedEighths[1] / 8f
    val care = splicedEighths[2] / 8f
    val risk = splicedEighths[3] / 8f
    val channel = splicedEighths[4] / 8f
    val extract = splicedEighths[5] / 8f
    val dominance = splicedEighths[6] / 8f

    val simFitness = ((coop * 24f + care * 22f + explore * 18f + channel * 16f + (1f - extract) * 10f + (1f - dominance) * 6f + (1f - kotlin.math.abs(risk - 0.5f)) * 8f)
        .coerceIn(0f, 100f)).roundToInt()
    val fitnessDelta = simFitness - baseAgent.genome.attestedFitness
    val reproEligible = coop > 0.5f && care > 0.5f
    val voteLockedAltered = VOTE_LOCKED_INDICES.any { splicedEighths[it] != liveSnapshot[it] }

    // Hypothetical 5-stage sentience threshold evaluations (CANON ALWAYS REMAINS SHUT!)
    val stageEvals = remember(splicedEighths.toList(), strictnessInt) {
        val scores = listOf(
            ((channel * 45f + coop * 35f + (1f - risk) * 20f).roundToInt().coerceIn(8, 92)),
            ((care * 40f + coop * 35f + (1f - dominance) * 25f).roundToInt().coerceIn(6, 88)),
            ((explore * 42f + channel * 34f + (1f - extract) * 24f).roundToInt().coerceIn(5, 84)),
            ((risk * 32f + care * 36f + (1f - extract) * 32f).roundToInt().coerceIn(4, 79)),
            ((coop * 38f + care * 26f + (1f - dominance) * 20f + (1f - extract) * 16f).roundToInt().coerceIn(3, 72))
        )
        val details = listOf(
            "Model cohesion heuristic (never exceeds 92% without restart proofs).",
            "Source attribution proxy (requires blinded ledger audit).",
            "Predictive calibration proxy (requires adversarial probes).",
            "Non-extrinsic sacrifice proxy (requires energy-cost verification).",
            "3rd-party replication proxy (strictly requires external lab runs)."
        )
        AuroraCatalog.sentienceLadderStages.mapIndexed { idx, st ->
            SimulatedStageEvaluation(
                stage = st.stage,
                title = st.title,
                heuristicScore = scores[idx],
                passesStrictness = scores[idx] >= strictnessInt,
                detail = details[idx]
            )
        }
    }
    val simPassedCount = stageEvals.count { it.passesStrictness }

    val p = com.example.ui.theme.AgentOsTheme.palette
    HudPanel(
        borderColor = p.auroraAccent.copy(alpha = 0.68f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("genome_mutation_sandbox_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(p.auroraAccent.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Biotech, contentDescription = null, tint = p.auroraAccent, modifier = Modifier.size(19.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Trait Mutation Sandbox",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                    Text(
                        text = "Manual gene splicing & sentience threshold stress-test",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                StatusPill("C5 SHUT", ThermalCoral)
            }

            // Honest Sandbox Notice
            Surface(
                color = ThermalCoral.copy(alpha = 0.12f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, ThermalCoral.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Isolated simulation only — Canon Ruling C5 locks all 5 sentience gates SHUT. Adjusting strictness or splicing traits tests hypothetical thresholds without claiming sentience.",
                    style = MaterialTheme.typography.labelSmall.copy(lineHeight = 15.sp),
                    color = TextPrimary.copy(alpha = 0.9f),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }

            // Dual-Polygon Live Diff Radar Canvas (Live Dashed vs Spliced Candidate Glowing)
            SandboxOverlayRadar(
                liveEighths = liveSnapshot,
                splicedEighths = splicedEighths.toList(),
                thresholdNorm = strictnessInt / 100f,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                SandboxLegend("LIVE (${baseAgent.codename})", TextMuted)
                Spacer(Modifier.width(10.dp))
                SandboxLegend("SPLICED", CyanSignal)
                Spacer(Modifier.width(10.dp))
                SandboxLegend("STRICTNESS ($strictnessInt%)", SolarAmber)
            }

            // Gene Splicing Parent Crossover Section
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ObsidianElevated.copy(alpha = 0.55f))
                    .border(1.dp, GridLine.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "GENE SPLICING CROSSOVER",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 9.sp,
                        letterSpacing = 0.6.sp
                    ),
                    color = VioletCouncil
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("A:", style = MaterialTheme.typography.labelSmall, color = CyanSignal)
                    agents.forEach { agt ->
                        FilterChip(
                            selected = parentAId == agt.agentId,
                            onClick = { parentAId = agt.agentId },
                            label = { Text(agt.codename, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanSignal.copy(alpha = 0.2f),
                                selectedLabelColor = CyanSignal
                            ),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("B:", style = MaterialTheme.typography.labelSmall, color = BioEmerald)
                    agents.forEach { agt ->
                        FilterChip(
                            selected = parentBId == agt.agentId,
                            onClick = { parentBId = agt.agentId },
                            label = { Text(agt.codename, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BioEmerald.copy(alpha = 0.2f),
                                selectedLabelColor = BioEmerald
                            ),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Crossover Cut: A[0..${crossoverCut - 1}] × B[$crossoverCut..6]",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = TextPrimary
                    )
                    Text(
                        text = "${TRAIT_NAMES.getOrElse(crossoverCut) { "" }} split",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                Slider(
                    value = crossoverCut.toFloat(),
                    onValueChange = { crossoverCut = it.roundToInt().coerceIn(1, 6) },
                    valueRange = 1f..6f,
                    steps = 4,
                    colors = SliderDefaults.colors(thumbColor = VioletCouncil, activeTrackColor = VioletCouncil),
                    modifier = Modifier.testTag("sandbox_crossover_slider")
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        onClick = {
                            val pA = agents.firstOrNull { it.agentId == parentAId } ?: baseAgent
                            val pB = agents.firstOrNull { it.agentId == parentBId } ?: baseAgent
                            val vA = pA.genome.traitEntries().map { it.second }
                            val vB = pB.genome.traitEntries().map { it.second }
                            for (i in 0 until 7) {
                                splicedEighths[i] = if (i < crossoverCut) vA[i] else vB[i]
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = VioletCouncil, contentColor = ObsidianVoid),
                        modifier = Modifier.weight(1f).testTag("sandbox_splice_button")
                    ) {
                        Text("Splice", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                    }
                    OutlinedButton(
                        onClick = {
                            val rng = Random(driftSeed * 997 + world.tick.toInt())
                            driftSeed++
                            for (i in 0 until 7) {
                                val step = if (rng.nextBoolean()) 1 else -1
                                splicedEighths[i] = (splicedEighths[i] + step).coerceIn(0, 8)
                            }
                        },
                        border = BorderStroke(1.dp, CyanSignal.copy(alpha = 0.65f)),
                        modifier = Modifier.weight(1f).testTag("sandbox_drift_button")
                    ) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = CyanSignal, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("±1/8", color = CyanSignal, style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = {
                            liveSnapshot.forEachIndexed { i, v -> splicedEighths[i] = v }
                            strictnessPercent = 100f
                        },
                        border = BorderStroke(1.dp, GridLine),
                        modifier = Modifier.weight(1f).testTag("sandbox_reset_button")
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = TextMuted, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reset", color = TextMuted, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            // Manual 7-Trait Discrete Eighth Sliders
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                TRAIT_NAMES.forEachIndexed { idx, name ->
                    val val8 = splicedEighths[idx]
                    val live8 = liveSnapshot[idx]
                    val delta8 = val8 - live8
                    val isLocked = idx in VOTE_LOCKED_INDICES
                    val accent = if (isLocked) SolarAmber else CyanSignal

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = name,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isLocked) SolarAmber else TextPrimary
                                )
                            )
                            if (isLocked) {
                                Icon(Icons.Rounded.Lock, contentDescription = "Vote-locked in live canon", tint = SolarAmber, modifier = Modifier.size(11.dp))
                            }
                        }
                        val deltaTxt = when {
                            delta8 > 0 -> "+$delta8/8"
                            delta8 < 0 -> "$delta8/8"
                            else -> "="
                        }
                        Text(
                            text = "$val8/8 (${"%.2f".format(val8 / 8f)})  [$deltaTxt]",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp
                            ),
                            color = when {
                                delta8 > 0 -> BioEmerald
                                delta8 < 0 -> ThermalCoral
                                else -> TextMuted
                            }
                        )
                    }
                    Slider(
                        value = val8.toFloat(),
                        onValueChange = { splicedEighths[idx] = it.roundToInt().coerceIn(0, 8) },
                        valueRange = 0f..8f,
                        steps = 7,
                        colors = SliderDefaults.colors(
                            thumbColor = accent,
                            activeTrackColor = accent,
                            inactiveTrackColor = ObsidianElevated
                        ),
                        modifier = Modifier
                            .height(30.dp)
                            .testTag("sandbox_trait_slider_${name.lowercase()}")
                    )
                }
            }

            // Projected Fitness & Eligibility Summary
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ObsidianVoid.copy(alpha = 0.8f))
                    .border(1.dp, GridLine.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "PROJECTED FITNESS",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, letterSpacing = 0.5.sp),
                        color = TextMuted
                    )
                    Text(
                        text = "$simFitness (${if (fitnessDelta >= 0) "+$fitnessDelta" else "$fitnessDelta"} vs live)",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (fitnessDelta >= 0) BioEmerald else ThermalCoral
                    )
                }
                StatusPill(
                    text = if (reproEligible) "REPRO OK" else "REPRO BLOCKED",
                    accent = if (reproEligible) BioEmerald else SolarAmber
                )
                if (voteLockedAltered) {
                    StatusPill("VOTE REQ", SolarAmber)
                }
            }

            HorizontalDivider(color = GridLine.copy(alpha = 0.45f))

            // Live Sentience Threshold Testing Harness
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Live Sentience Threshold Stress-Test",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                    Text(
                        text = "Test gate strictness (Canon locked at 100% independent proof)",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                IconButton(
                    onClick = {
                        onSpeakText(
                            "Sandbox sentience threshold test at $strictnessPercent percent strictness. " +
                                "$simPassedCount of 5 hypothetical heuristic proxies crossed threshold. " +
                                "Canon Ruling C5 remains locked SHUT: consciousness is not claimed."
                        )
                    },
                    modifier = Modifier.testTag("sandbox_speak_verdict_button")
                ) {
                    Icon(Icons.Rounded.VolumeUp, contentDescription = "Read sandbox threshold verdict aloud", tint = CyanSignal, modifier = Modifier.size(18.dp))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Adversarial Strictness: $strictnessInt%",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                    color = if (strictnessInt == 100) BioEmerald else SolarAmber
                )
                Text(
                    text = "$simPassedCount / 5 sim proxies · 0 / 5 canon",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = if (strictnessInt == 100) ThermalCoral else SolarAmber
                )
            }
            Slider(
                value = strictnessPercent,
                onValueChange = { strictnessPercent = it },
                valueRange = 50f..100f,
                steps = 9,
                colors = SliderDefaults.colors(
                    thumbColor = if (strictnessInt == 100) ThermalCoral else SolarAmber,
                    activeTrackColor = if (strictnessInt == 100) ThermalCoral else SolarAmber
                ),
                modifier = Modifier.testTag("sandbox_strictness_slider")
            )

            // 5 Stage Heuristic Proxy Meters
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                stageEvals.forEach { eval ->
                    val barColor = if (eval.passesStrictness) SolarAmber else CyanSignal
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(ObsidianElevated.copy(alpha = 0.45f))
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "S${eval.stage} ${eval.title}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = TextPrimary,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${eval.heuristicScore}%",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = barColor
                            )
                            Spacer(Modifier.width(6.dp))
                            StatusPill(
                                text = if (eval.passesStrictness) "SIM PASS" else "BLOCKED",
                                accent = if (eval.passesStrictness) SolarAmber else ThermalCoral
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (eval.heuristicScore / 100f).coerceIn(0f, 1f) },
                            color = barColor,
                            trackColor = ObsidianVoid,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                        )
                        Text(
                            text = eval.detail,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = TextMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SandboxOverlayRadar(
    liveEighths: List<Int>,
    splicedEighths: List<Int>,
    thresholdNorm: Float,
    modifier: Modifier = Modifier
) {
    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            color = android.graphics.Color.parseColor("#CBD5E1")
            textSize = 19f
        }
    }

    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianVoid.copy(alpha = 0.88f))
            .border(1.dp, GridLine.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
    ) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.52f
        val maxR = minOf(size.width, size.height) * 0.34f
        val count = 7

        fun vertex(axis: Int, norm: Float): Offset {
            val angle = -PI / 2.0 + axis * (2.0 * PI / count)
            return Offset(
                cx + (cos(angle) * maxR * norm).toFloat(),
                cy + (sin(angle) * maxR * norm).toFloat()
            )
        }

        // Background rings
        listOf(0.25f, 0.5f, 0.75f, 1.0f).forEach { ring ->
            val path = Path().apply {
                for (i in 0 until count) {
                    val p = vertex(i, ring)
                    if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                }
                close()
            }
            drawPath(path, color = GridLine.copy(alpha = if (ring == 1f) 0.72f else 0.3f), style = Stroke(width = 1f))
        }

        // Strictness threshold ring (amber dashed)
        val threshPath = Path().apply {
            for (i in 0 until count) {
                val p = vertex(i, thresholdNorm.coerceIn(0.2f, 1f))
                if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
            }
            close()
        }
        drawPath(
            threshPath,
            color = SolarAmber.copy(alpha = 0.72f),
            style = Stroke(width = 1.6f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f))
        )

        // Axes & labels
        for (i in 0 until count) {
            val tip = vertex(i, 1f)
            val isLocked = i in VOTE_LOCKED_INDICES
            drawLine(
                color = if (isLocked) SolarAmber.copy(alpha = 0.48f) else GridLine.copy(alpha = 0.42f),
                start = Offset(cx, cy),
                end = tip,
                strokeWidth = 1f
            )
            val lp = vertex(i, 1.24f)
            labelPaint.color = if (isLocked) android.graphics.Color.parseColor("#FBBF24") else android.graphics.Color.parseColor("#CBD5E1")
            drawContext.canvas.nativeCanvas.drawText(TRAIT_NAMES[i].take(6).uppercase(), lp.x, lp.y + 6f, labelPaint)
        }

        // Live baseline polygon (dashed muted)
        val livePath = Path().apply {
            for (i in 0 until count) {
                val p = vertex(i, (liveEighths.getOrElse(i) { 4 } / 8f))
                if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
            }
            close()
        }
        drawPath(
            livePath,
            color = TextMuted.copy(alpha = 0.7f),
            style = Stroke(width = 1.7f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f), 0f))
        )

        // Spliced candidate polygon (glowing cyan)
        val splicedPath = Path().apply {
            for (i in 0 until count) {
                val p = vertex(i, (splicedEighths.getOrElse(i) { 4 } / 8f))
                if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
            }
            close()
        }
        drawPath(splicedPath, color = CyanSignal.copy(alpha = 0.24f))
        drawPath(splicedPath, color = CyanSignal, style = Stroke(width = 2.6f, cap = StrokeCap.Round))

        for (i in 0 until count) {
            val isLocked = i in VOTE_LOCKED_INDICES
            val p = vertex(i, (splicedEighths.getOrElse(i) { 4 } / 8f))
            drawCircle(color = if (isLocked) SolarAmber else CyanSignal, radius = 4.8f, center = p)
            drawCircle(color = Color.White, radius = 2.0f, center = p)
        }
    }
}

@Composable
private fun SandboxLegend(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = TextMuted)
    }
}

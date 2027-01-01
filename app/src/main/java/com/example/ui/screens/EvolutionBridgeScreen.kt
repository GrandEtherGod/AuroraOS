package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AuroraCatalog
import com.example.model.ChronicleEntry
import com.example.model.ClaimLedgerEntry
import com.example.model.MeridianState
import com.example.model.VocabularyFirewall
import com.example.sovereignty.MarionBridgeEngine
import com.example.ui.components.GeminiTelemetryInlineSection
import com.example.ui.components.GenomeEvolutionVisualizer
import com.example.ui.components.HudPanel
import com.example.ui.components.MarionBridgeExplorer
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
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
import com.example.viewmodel.AgentOsUiState

@Composable
fun EvolutionBridgeScreen(
    uiState: AgentOsUiState,
    claims: List<ClaimLedgerEntry>,
    chronicles: List<ChronicleEntry>,
    onTriggerEpoch: () -> Unit,
    onGenerateLocalChronicle: () -> Unit,
    onGenerateAiChronicle: () -> Unit,
    onSpeakText: (String) -> Unit,
    onSelectCognitionFilter: (String?) -> Unit,
    onClearCognitionTraces: () -> Unit,
    onTriggerGemini: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val clean = uiState.isCleanBuyerFace
    val world = uiState.displayedWorld

    val p = com.example.ui.theme.AgentOsTheme.palette
    LazyColumn(
        modifier = modifier
            .fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = VocabularyFirewall.evolutionScreenTitle(clean),
                    style = MaterialTheme.typography.headlineSmall,
                    color = p.textPrimary
                )
                Text(
                    text = VocabularyFirewall.evolutionScreenSubtitle(clean),
                    style = MaterialTheme.typography.labelSmall,
                    color = p.auroraAccent
                )
            }
        }

        // Consciousness Claim Gate SHUT Banner (Canonical Ruling C5)
        item {
            HudPanel(borderColor = ThermalCoral.copy(alpha = 0.7f), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = "Claim gate shut", tint = ThermalCoral, modifier = Modifier.size(24.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StatusPill("CLAIM GATE: SHUT", ThermalCoral)
                            StatusPill("RULING C5", SolarAmber)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = VocabularyFirewall.sentienceGateDisclaimer(),
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = TextPrimary
                        )
                    }
                }
            }
        }

        // Live Gemini Cognition Telemetry Feed (thought chains & action plans)
        item {
            SectionHeader(
                title = "Live Gemini Cognition Telemetry",
                subtitle = "Streaming reasoning chains, ordered action plans & IPC dispatch"
            )
            Spacer(Modifier.height(8.dp))
            GeminiTelemetryInlineSection(
                traces = uiState.cognitionTraces,
                geminiState = uiState.geminiState,
                agents = world.agents,
                selectedAgentFilter = uiState.selectedCognitionAgentFilter,
                cleanBuyerFace = clean,
                killSwitchActive = uiState.safety.killSwitchActive,
                isReplaying = uiState.isReplaying,
                onSelectFilter = onSelectCognitionFilter,
                onClearTraces = onClearCognitionTraces,
                onTriggerGemini = onTriggerGemini,
                onSpeakText = onSpeakText
            )
        }

        // 7-Trait Genome Evolution Radar, Reproduction Escrow Tracker & Sentience Ladder Inspector
        item {
            GenomeEvolutionVisualizer(
                world = world,
                cleanBuyerFace = clean,
                onTriggerEpoch = onTriggerEpoch,
                onSpeakText = onSpeakText
            )
        }

        // Marion Universe Bridge Stratum Explorer (Ages 0-XV & Covenant vs. Lease) — STRICTLY OMITTED IN CLEAN BUYER FACE
        if (!clean) {
            item {
                MarionBridgeExplorer(
                    world = world,
                    claims = claims
                )
            }

            // Nine Principals as Non-Overwriting Roles
            item {
                SectionHeader(
                    title = "Nine Principals (Role Readings)",
                    subtitle = "Cited evidence only · Protected Vesskar lease advocate"
                )
            }
            val readings = MarionBridgeEngine.buildNinePrincipalReadings(world, claims)
            items(readings, key = { it.principalName }) { role ->
                HudPanel(
                    borderColor = if (role.isProtectedAdvocate) SolarAmber else GridLine,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(role.principalName, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            StatusPill(role.seatTitle, if (role.isProtectedAdvocate) SolarAmber else VioletCouncil)
                        }
                        Text(role.reading, style = MaterialTheme.typography.bodySmall, color = TextPrimary.copy(alpha = 0.9f))
                        Text(
                            text = "Cite: T${role.citedTick} · head ${role.citedHashPrefix}…",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = TextMuted
                        )
                    }
                }
            }
        }

        // Paired Chronicler / Oracle Feed (Adapts seamlessly for Clean Buyer Face)
        item {
            SectionHeader(
                title = VocabularyFirewall.chronicleFeedTitle(clean),
                subtitle = "Strict citation-or-silence · Spoken readout via Android TTS"
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onGenerateLocalChronicle,
                    border = BorderStroke(1.dp, CyanSignal),
                    modifier = Modifier.weight(1f).testTag("generate_local_chronicle_btn")
                ) {
                    Text("Local Record", color = CyanSignal, style = MaterialTheme.typography.labelMedium)
                }
                Button(
                    onClick = onGenerateAiChronicle,
                    enabled = !uiState.isGeneratingChronicle,
                    colors = ButtonDefaults.buttonColors(containerColor = VioletCouncil, contentColor = ObsidianVoid),
                    modifier = Modifier.weight(1f).testTag("generate_ai_chronicle_btn")
                ) {
                    if (uiState.isGeneratingChronicle) {
                        CircularProgressIndicator(color = ObsidianVoid, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Drafting", style = MaterialTheme.typography.labelMedium)
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(VocabularyFirewall.aiChronicleButtonLabel(clean), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            if (!uiState.chronicleError.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = uiState.chronicleError,
                    style = MaterialTheme.typography.labelSmall,
                    color = ThermalCoral
                )
            }
        }

        items(chronicles.take(10), key = { it.chronicleId }) { entry ->
            HudPanel(
                borderColor = if (entry.sourceIsGemini) VioletCouncil.copy(alpha = 0.65f) else GridLine,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusPill("T${entry.tickStart}..${entry.tickEnd}", CyanSignal)
                        if (entry.sourceIsGemini) {
                            StatusPill(entry.modelUsed ?: "GEMINI", VioletCouncil)
                        } else {
                            StatusPill("LOCAL", BioEmerald)
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(
                            onClick = {
                                onSpeakText(
                                    "${VocabularyFirewall.chronicleActorLabel(clean)}. ${entry.chroniclerText} " +
                                        "${VocabularyFirewall.interruptActorLabel(clean)}. ${entry.oracleInterruptText}"
                                )
                            }
                        ) {
                            Icon(Icons.Rounded.VolumeUp, contentDescription = "Speak chronicle", tint = CyanSignal, modifier = Modifier.size(18.dp))
                        }
                    }
                    Text(
                        text = "${VocabularyFirewall.chronicleActorLabel(clean)}: ${VocabularyFirewall.sanitizeForBuyerFace(entry.chroniclerText, clean)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary
                    )
                    Text(
                        text = "${VocabularyFirewall.interruptActorLabel(clean)}: ${VocabularyFirewall.sanitizeForBuyerFace(entry.oracleInterruptText, clean)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (entry.discrepanciesNoted > 0 || entry.refusalsNoted > 0) SolarAmber else TextMuted
                    )
                    Text(
                        text = "Head ${entry.ledgerHeadHash.take(16)}… · ${entry.claimLabel.tag}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = TextMuted
                    )
                }
            }
        }
    }
}

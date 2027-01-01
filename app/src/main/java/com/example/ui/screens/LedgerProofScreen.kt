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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.ClaimLedgerEntry
import com.example.model.ClaimType
import com.example.model.VocabularyFirewall
import com.example.sovereignty.LedgerCrypto
import com.example.ui.components.CodeSchemaCard
import com.example.ui.components.HashChainDiagnosticsCard
import com.example.ui.components.HudPanel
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
fun LedgerProofScreen(
    uiState: AgentOsUiState,
    claims: List<ClaimLedgerEntry>,
    onGenerateBundle: (String?) -> Unit,
    onSimulateTamper: () -> Unit,
    onRunOneClickTamperTest: () -> Unit,
    onVerifyBundle: () -> Unit,
    onProposeAmendment: (String) -> Unit,
    onSpeakText: (String) -> Unit,
    onCopied: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val clean = uiState.isCleanBuyerFace
    val bundle = uiState.activeProofBundle
    val verification = uiState.proofVerification
    var selectedFilter by remember { mutableStateOf<ClaimType?>(null) }

    val filteredClaims = remember(claims, selectedFilter) {
        val sorted = claims.sortedByDescending { it.index }
        if (selectedFilter == null) sorted else sorted.filter { it.claimType == selectedFilter }
    }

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
                    text = VocabularyFirewall.ledgerScreenTitle(clean),
                    style = MaterialTheme.typography.headlineSmall,
                    color = p.textPrimary
                )
                Text(
                    text = VocabularyFirewall.ledgerScreenSubtitle(clean),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (clean) p.primary else p.tertiary
                )
            }
        }

        // Gate 0 / Gate 1 Honest Commercial Status Card
        if (clean) {
            item {
                HudPanel(borderColor = CyanSignal.copy(alpha = 0.6f), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatusPill("GATE 0 APPROVED", BioEmerald)
                            StatusPill("GATE 1 INCOMPLETE", SolarAmber)
                        }
                        Text(
                            text = "Chrono-Scribe Commercial Readiness",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        Text(
                            text = "Approved internal pricing tiers: Solo US$249 · Pilot US$12,000–20,000. " +
                                "Standalone packages/db extraction and external buyer documentation remain incomplete; nothing sold.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    }
                }
            }
        }

        // Visual SHA-256 Hash-Chain Diagnostics & One-Click Offline Tamper Test
        item {
            HashChainDiagnosticsCard(
                bundle = bundle,
                verification = verification,
                lastDurationMs = uiState.lastVerificationDurationMs,
                tamperTestExecuted = uiState.tamperTestExecuted,
                availableAgents = uiState.displayedWorld.agents,
                cleanBuyerFace = clean,
                onRunTamperTest = onRunOneClickTamperTest,
                onVerifyClean = onVerifyBundle,
                onRestoreClean = onSimulateTamper,
                onSelectScope = onGenerateBundle,
                onSpeakVerdict = onSpeakText
            )
        }

        if (bundle != null) {
            item {
                CodeSchemaCard(
                    title = "ProofBundle (${bundle.scopeLabel})",
                    subtitle = if (bundle.isTamperedCopy) "TAMPERED CLONE — Room ledger remains untouched" else "Self-contained SHA-256 export payload",
                    code = LedgerCrypto.formatProofBundleJson(bundle),
                    accent = if (bundle.isTamperedCopy) ThermalCoral else CyanSignal,
                    onCopied = onCopied
                )
            }
        }

        // Agent Amendment & Collective Vote Console (Zero Creator Veto)
        item {
            SectionHeader(
                title = VocabularyFirewall.amendmentConsoleTitle(clean),
                subtitle = ">50% quorum · ≥2/3 supermajority · Zero creator veto"
            )
            Spacer(Modifier.height(8.dp))
            HudPanel(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val rules = uiState.displayedWorld.bindingRules
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusPill("TICK ENF: ${if (rules.tickEnforcement) "ON" else "OFF"}", if (rules.tickEnforcement) BioEmerald else TextMuted)
                        StatusPill("REPRO: ${if (rules.reproductionEnabled) "ON" else "OFF"}", if (rules.reproductionEnabled) BioEmerald else TextMuted)
                        StatusPill("STEP: ±${rules.evolutionStepBoundEighths}/8", SolarAmber)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onProposeAmendment("tick_enforcement") },
                            border = BorderStroke(1.dp, VioletCouncil.copy(alpha = 0.6f)),
                            modifier = Modifier.testTag("vote_tick_enforcement")
                        ) {
                            Icon(Icons.Rounded.Gavel, contentDescription = null, tint = VioletCouncil, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Vote Tick Enforcement", color = TextPrimary, style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = { onProposeAmendment("reproduction_enabled") },
                            border = BorderStroke(1.dp, CyanSignal.copy(alpha = 0.6f)),
                            modifier = Modifier.testTag("vote_reproduction")
                        ) {
                            Text("Vote Reproduction", color = TextPrimary, style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = { onProposeAmendment("evolution_step_bound") },
                            border = BorderStroke(1.dp, SolarAmber.copy(alpha = 0.6f)),
                            modifier = Modifier.testTag("vote_step_bound")
                        ) {
                            Text("Confirm ±1/8 Bound", color = TextPrimary, style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    uiState.displayedWorld.amendments.take(3).forEach { amd ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ObsidianElevated.copy(alpha = 0.55f), MaterialTheme.shapes.small)
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(amd.title, style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                                Text(
                                    text = "T${amd.proposedTick} · ${amd.yesVotes}Y/${amd.noVotes}N/${amd.abstainVotes}A (elig ${amd.eligibleVoters})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            }
                            StatusPill(
                                text = amd.status,
                                accent = if (amd.passed) BioEmerald else SolarAmber
                            )
                        }
                    }
                }
            }
        }

        // Claims Ledger Filter Chips & Append-Only List
        item {
            SectionHeader(
                title = VocabularyFirewall.claimsListTitle(clean, claims.size),
                subtitle = if (clean) {
                    "Append-only local audit log · Tap filter to inspect class"
                } else {
                    "Append-only SQLite ledger via Room · Tap filter to inspect class"
                }
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedFilter == null,
                    onClick = { selectedFilter = null },
                    label = { Text("ALL") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CyanSignal.copy(alpha = 0.2f),
                        selectedLabelColor = CyanSignal
                    ),
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
                ClaimType.entries.forEach { ct ->
                    FilterChip(
                        selected = selectedFilter == ct,
                        onClick = { selectedFilter = ct },
                        label = { Text(ct.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = claimTypeColor(ct).copy(alpha = 0.2f),
                            selectedLabelColor = claimTypeColor(ct)
                        ),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                }
            }
        }

        items(filteredClaims.take(60), key = { it.index }) { entry ->
            val accent = claimTypeColor(entry.claimType)
            HudPanel(borderColor = accent.copy(alpha = 0.45f), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "#${entry.index}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = TextPrimary
                        )
                        StatusPill(entry.claimType.label, accent)
                        StatusPill(entry.claimLabel.tag, SolarAmber)
                        Spacer(Modifier.weight(1f))
                        Text("T${entry.tick}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                    Text(
                        text = VocabularyFirewall.sanitizeForBuyerFace(entry.summary, clean),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary.copy(alpha = 0.92f)
                    )
                    Text(
                        text = "${entry.actorId} · ${VocabularyFirewall.sanitizeForBuyerFace(entry.ruleCited, clean)} → ${entry.outcome}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                    Text(
                        text = "SHA-256 ${entry.entryHash.take(16)}… ← ${entry.prevHash.take(10)}…",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = CyanSignal.copy(alpha = 0.85f)
                    )
                }
            }
        }
    }
}

private fun claimTypeColor(type: ClaimType) = when (type) {
    ClaimType.CREATOR_INTERFERENCE_REFUSED, ClaimType.DISCREPANCY_GRIEVANCE, ClaimType.GRIEVANCE -> ThermalCoral
    ClaimType.FLOOR, ClaimType.CONSENT, ClaimType.SETTLEMENT, ClaimType.REPRODUCTION -> BioEmerald
    ClaimType.AMENDMENT_VOTE, ClaimType.EVOLUTION, ClaimType.FITNESS_ATTESTATION -> VioletCouncil
    ClaimType.REFUSAL, ClaimType.APPEAL -> SolarAmber
    ClaimType.TRANSFER, ClaimType.OWNERSHIP -> CyanSignal
}

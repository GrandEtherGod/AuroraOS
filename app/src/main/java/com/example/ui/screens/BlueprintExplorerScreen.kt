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
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import com.example.data.AuroraCatalog
import com.example.data.BlueprintCatalog
import com.example.data.WorldStateCodec
import com.example.model.AgentCapability
import com.example.model.AgentLifecycleState
import com.example.model.AgentRole
import com.example.model.ClaimLabel
import com.example.model.GeminiCognitionState
import com.example.model.MessageChannel
import com.example.model.MessageIntent
import com.example.model.ProtocolBinding
import com.example.model.VocabularyFirewall
import com.example.ui.components.ArchitectureTopologyEditor
import com.example.ui.components.CodeSchemaCard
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
fun BlueprintExplorerScreen(
    uiState: AgentOsUiState,
    onSelectSection: (Int) -> Unit,
    onToggleSpecialist: (Int) -> Unit,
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
    val clean = uiState.isCleanBuyerFace
    val sections = remember(clean) {
        if (clean) {
            listOf("Live Topology", "Canon & Limits", "Systems & Spiral", "Phase 0–6 & Gates", "Schemas")
        } else {
            listOf("Live Topology", "Canon & Limits", "Systems & Spiral", "72-Pool & Tree", "Phase 0–6 & Gates", "Schemas")
        }
    }
    val activeTab = uiState.activeBlueprintSection.coerceIn(0, sections.lastIndex)
    var showLiveJson by remember { mutableStateOf(false) }
    var poolQuery by remember { mutableStateOf("") }
    var rankFilter by remember { mutableStateOf<String?>(null) }

    val activeSectionKey = sections[activeTab]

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
                    text = VocabularyFirewall.blueprintScreenTitle(clean),
                    style = MaterialTheme.typography.headlineSmall,
                    color = p.textPrimary
                )
                Text(
                    text = VocabularyFirewall.blueprintScreenSubtitle(clean),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (clean) p.primary else p.auroraAccent
                )
            }
        }

        // Section switcher
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                sections.forEachIndexed { idx, label ->
                    FilterChip(
                        selected = activeTab == idx,
                        onClick = { onSelectSection(idx) },
                        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyanSignal.copy(alpha = 0.2f),
                            selectedLabelColor = CyanSignal
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("blueprint_tab_${label.lowercase().replace(" ", "_")}")
                    )
                }
            }
        }

        when (activeSectionKey) {
            "Live Topology" -> {
                item {
                    ArchitectureTopologyEditor(
                        world = uiState.displayedWorld,
                        bindings = uiState.protocolBindings,
                        aiAutonomyEnabled = uiState.aiAutonomyEnabled,
                        isGeminiThinking = uiState.geminiState is GeminiCognitionState.Thinking,
                        cleanBuyerFace = clean,
                        observerOnlyMode = uiState.observerOnlyMode,
                        onToggleAiAutonomy = onToggleAiAutonomy,
                        onSpawnAgent = onSpawnAgent,
                        onSetAgentLifecycle = onSetAgentLifecycle,
                        onSetAgentRole = onSetAgentRole,
                        onToggleAgentCapability = onToggleAgentCapability,
                        onAddBinding = onAddBinding,
                        onUpdateBinding = onUpdateBinding,
                        onDeleteBinding = onDeleteBinding,
                        onFireBinding = onFireBinding,
                        onTriggerGeminiForAgent = onTriggerGeminiForAgent,
                        onCopied = onCopied
                    )
                }
            }

            "Canon & Limits" -> {
                item {
                    HudPanel(borderColor = SolarAmber.copy(alpha = 0.7f), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            StatusPill("CLOSURE BASELINE v1.0 [CANON]", SolarAmber)
                            Text(
                                text = AuroraCatalog.CLOSURE_BASELINE_MOTTO,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                        }
                    }
                }
                item {
                    SectionHeader(
                        title = "Mandatory Claim Labels (Rule C4)",
                        subtitle = "No claim may upgrade silently by repetition or adjacency"
                    )
                    Spacer(Modifier.height(8.dp))
                    HudPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            ClaimLabel.entries.forEach { cl ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    StatusPill(cl.tag, if (cl == ClaimLabel.CANON) SolarAmber else CyanSignal)
                                    Text(cl.description, style = MaterialTheme.typography.labelSmall, color = TextPrimary.copy(alpha = 0.9f))
                                }
                            }
                        }
                    }
                }
                item {
                    SectionHeader(title = "Canon Rules C1–C10", subtitle = "Load-bearing governance and truth invariants")
                }
                items(AuroraCatalog.canonRules, key = { it.code }) { rule ->
                    HudPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(rule.code, SolarAmber)
                                Text(rule.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary, modifier = Modifier.weight(1f))
                                StatusPill(rule.label.tag, BioEmerald)
                            }
                            Text(
                                text = VocabularyFirewall.sanitizeForBuyerFace(rule.statement, clean),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                        }
                    }
                }
                item {
                    SectionHeader(title = "Honest Limits L1–L14", subtitle = "Unresolved constraints, heuristic caveats, and empirical nulls")
                }
                items(AuroraCatalog.honestLimits, key = { it.code }) { lim ->
                    val displayDetail = if (clean && VocabularyFirewall.containsInternalTerms(lim.detail)) {
                        "Empirical check logged in provenance audit (symbolic catalog detail firewalled in Clean Enterprise Buyer Face)."
                    } else VocabularyFirewall.sanitizeForBuyerFace(lim.detail, clean)
                    HudPanel(borderColor = ThermalCoral.copy(alpha = 0.38f), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(lim.code, ThermalCoral)
                                Text(
                                    text = VocabularyFirewall.sanitizeForBuyerFace(lim.title, clean),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                StatusPill(lim.label.tag, SolarAmber)
                            }
                            Text(displayDetail, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                        }
                    }
                }
            }

            "Systems & Spiral" -> {
                item {
                    SectionHeader(
                        title = "Six Systems Maturity Matrix",
                        subtitle = if (clean) "Enterprise provenance subsystems" else "Original Canon → Chosen Goddess Direction (Appendix G)"
                    )
                }
                items(AuroraCatalog.sixSystems, key = { it.index }) { sys ->
                    HudPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill("S${sys.index}", CyanSignal)
                                Text(
                                    text = if (clean) sys.cleanBuyerName else "${sys.originalName} → ${sys.goddessName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                StatusPill(sys.label.tag, SolarAmber)
                            }
                            Text(sys.roleSummary, style = MaterialTheme.typography.bodySmall, color = TextPrimary.copy(alpha = 0.9f))
                            Text("${sys.maturityStatus} · ${sys.notes}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                    }
                }

                item {
                    SectionHeader(
                        title = "Canonical 7-Layer Spiral (Rule C1)",
                        subtitle = "Locked 30 Nov 2026 — historical drafts preserved separately"
                    )
                }
                items(AuroraCatalog.sevenLayerSpiral, key = { it.layer }) { layer ->
                    HudPanel(borderColor = CyanSignal.copy(alpha = 0.4f), modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StatusPill("L${layer.layer}", CyanSignal)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (clean) layer.cleanTitle else layer.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary
                                )
                                Text(layer.purpose, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                            }
                        }
                    }
                }

                if (!clean) {
                    item {
                        HudPanel(borderColor = GridLine, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                StatusPill("PRESERVED SUPERSEDED (C8)", TextMuted)
                                AuroraCatalog.historicalSpiralDocs.forEach { d ->
                                    Text("• $d", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                }
                            }
                        }
                    }
                }
            }

            "72-Pool & Tree" -> {
                // Only ever composed when !clean (Buyer-Face firewall guaranteed)
                item {
                    SectionHeader(
                        title = "Tree of Life Working Triad",
                        subtitle = "Governance seats presiding over sparse specialist activation"
                    )
                }
                items(AuroraCatalog.treeTriad, key = { it.sephirah }) { seat ->
                    val accent = when (seat.sephirah) {
                        "Chesed" -> BioEmerald
                        "Geburah" -> ThermalCoral
                        else -> SolarAmber
                    }
                    HudPanel(borderColor = accent.copy(alpha = 0.55f), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatusPill(seat.sephirah.uppercase(), accent)
                                Text(seat.governanceRole, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            }
                            Text(seat.mandate, style = MaterialTheme.typography.bodySmall, color = TextPrimary.copy(alpha = 0.9f))
                            Text("Bound: ${seat.constraint}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                    }
                }

                item {
                    HudPanel(borderColor = SolarAmber.copy(alpha = 0.55f), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            StatusPill("EMPIRICAL PARSING NULLS", SolarAmber)
                            Text(
                                text = AuroraCatalog.GOETIA_STATS_SUMMARY,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary.copy(alpha = 0.92f)
                            )
                        }
                    }
                }

                item {
                    SectionHeader(
                        title = "72-Specialist Pool (Dormant by Default)",
                        subtitle = "Rank = weight · Legions = concurrency budget · Tap to test sparse wake"
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = poolQuery,
                        onValueChange = { poolQuery = it },
                        placeholder = { Text("Search name, office, or capability…", style = MaterialTheme.typography.bodySmall) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = CyanSignal) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyanSignal,
                            unfocusedBorderColor = GridLine,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("pool_search_input")
                    )
                    Spacer(Modifier.height(8.dp))
                    val ranks = listOf("King", "Duke", "Prince", "Marquis", "President", "Earl", "Knight")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = rankFilter == null,
                            onClick = { rankFilter = null },
                            label = { Text("All (72)") },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyanSignal.copy(alpha = 0.2f), selectedLabelColor = CyanSignal),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                        ranks.forEach { r ->
                            FilterChip(
                                selected = rankFilter == r,
                                onClick = { rankFilter = if (rankFilter == r) null else r },
                                label = { Text(r) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = SolarAmber.copy(alpha = 0.2f), selectedLabelColor = SolarAmber),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            )
                        }
                    }
                }

                val filteredPool = AuroraCatalog.normalizedGoetiaPool72.filter { entry ->
                    val matchesRank = rankFilter == null || entry.rank == rankFilter
                    val q = poolQuery.trim().lowercase()
                    val matchesQuery = q.isEmpty() ||
                        entry.name.lowercase().contains(q) ||
                        entry.officeCategory.lowercase().contains(q) ||
                        entry.capabilityManifest.lowercase().contains(q)
                    matchesRank && matchesQuery
                }

                items(filteredPool, key = { it.number }) { entry ->
                    val isAwake = uiState.activeSpecialistNumber == entry.number
                    HudPanel(
                        borderColor = if (isAwake) BioEmerald else GridLine,
                        backgroundColor = if (isAwake) ObsidianElevated else ObsidianVoid,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("#${entry.number} ${entry.name}", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                    StatusPill(entry.rank.uppercase(), SolarAmber)
                                    StatusPill("${entry.legions}L", CyanSignal)
                                }
                                Text("${entry.officeCategory} · Supervisor: ${entry.supervisor}", style = MaterialTheme.typography.labelSmall, color = VioletCouncil)
                                Text(entry.capabilityManifest, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                            }
                            OutlinedButton(
                                onClick = { onToggleSpecialist(entry.number) },
                                border = BorderStroke(1.dp, if (isAwake) BioEmerald else GridLine),
                                modifier = Modifier.testTag("wake_specialist_${entry.number}")
                            ) {
                                Icon(
                                    Icons.Rounded.Bolt,
                                    contentDescription = null,
                                    tint = if (isAwake) BioEmerald else TextMuted,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = if (isAwake) "ACTIVE" else "DORMANT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isAwake) BioEmerald else TextMuted
                                )
                            }
                        }
                    }
                }
            }

            "Phase 0–6 & Gates" -> {
                item {
                    SectionHeader(title = "Reconstructed Phase 0–6 Spine", subtitle = "Closure Baseline → Standalone Gate 1 packaging")
                }
                items(AuroraCatalog.phaseSpine, key = { it.phase }) { p ->
                    HudPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(p.phase, CyanSignal)
                                Text(
                                    text = VocabularyFirewall.sanitizeForBuyerFace(p.title, clean),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                StatusPill(p.status, if (p.status == "PENDING") SolarAmber else BioEmerald)
                            }
                            Text(
                                text = VocabularyFirewall.sanitizeForBuyerFace(p.note, clean),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                        }
                    }
                }
                item {
                    SectionHeader(title = "Gates 0–7 Register", subtitle = "Honest commercial & evidence gate states")
                }
                items(AuroraCatalog.gates, key = { it.gate }) { g ->
                    val statusColor = when (g.status) {
                        "APPROVED", "LIVE" -> BioEmerald
                        "SHUT", "CLOSED" -> ThermalCoral
                        else -> SolarAmber
                    }
                    HudPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(g.gate, CyanSignal)
                                Text(
                                    text = VocabularyFirewall.sanitizeForBuyerFace(g.title, clean),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                StatusPill(g.status, statusColor)
                            }
                            Text(
                                text = VocabularyFirewall.sanitizeForBuyerFace(g.summary, clean),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                        }
                    }
                }
                item {
                    SectionHeader(title = "Decisions D1–D6", subtitle = "Binding non-convertible and firewall rulings")
                }
                items(AuroraCatalog.decisions, key = { it.code }) { d ->
                    HudPanel(modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusPill(d.code, SolarAmber)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = VocabularyFirewall.sanitizeForBuyerFace(d.title, clean),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary
                                )
                                Text(
                                    text = VocabularyFirewall.sanitizeForBuyerFace(d.ruling, clean),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted
                                )
                            }
                        }
                    }
                }
            }

            "Schemas" -> {
                item {
                    SectionHeader(
                        title = "Core Contracts & Live JSON",
                        subtitle = "Toggle between canonical contract & live runtime snapshot"
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !showLiveJson,
                            onClick = { showLiveJson = false },
                            label = { Text("Canonical Schema") },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyanSignal.copy(alpha = 0.2f), selectedLabelColor = CyanSignal),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                        FilterChip(
                            selected = showLiveJson,
                            onClick = { showLiveJson = true },
                            label = { Text("Live JSON (T${uiState.displayedWorld.tick})") },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = BioEmerald.copy(alpha = 0.2f), selectedLabelColor = BioEmerald),
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("toggle_live_json_chip")
                        )
                    }
                }
                items(BlueprintCatalog.schemaSpecs, key = { it.id }) { spec ->
                    val world = uiState.displayedWorld
                    val renderedCode = if (!showLiveJson) {
                        spec.canonicalDefinition
                    } else {
                        when (spec.id) {
                            "agent_manifest" -> world.agents.firstOrNull()?.let { WorldStateCodec.formatAgentManifestJson(it) } ?: spec.canonicalDefinition
                            "spatial_message" -> world.recentMessages.firstOrNull()?.let { WorldStateCodec.formatSpatialMessageJson(it) } ?: spec.canonicalDefinition
                            "world_mutation" -> world.recentMutations.firstOrNull()?.let { WorldStateCodec.formatWorldMutationJson(it) } ?: spec.canonicalDefinition
                            "ecosystem_rule" -> world.rules.firstOrNull()?.let { WorldStateCodec.formatEcosystemRuleJson(it) } ?: spec.canonicalDefinition
                            else -> spec.canonicalDefinition
                        }
                    }
                    CodeSchemaCard(
                        title = spec.name,
                        subtitle = if (showLiveJson) "Live snapshot · tick ${world.tick}" else spec.purpose,
                        code = renderedCode,
                        accent = if (showLiveJson) BioEmerald else CyanSignal,
                        onCopied = onCopied
                    )
                }
            }
        }
    }
}

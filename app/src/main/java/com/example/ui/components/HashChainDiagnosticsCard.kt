package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AgentManifest
import com.example.model.ClaimLedgerEntry
import com.example.model.ProofBundle
import com.example.model.VerificationResult
import com.example.model.VocabularyFirewall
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

private enum class ChainNodeStatus {
    VALID,
    BREAK,
    CASCADE
}

private data class DiagramNode(
    val entry: ClaimLedgerEntry,
    val status: ChainNodeStatus,
    val isGenesis: Boolean,
    val isHead: Boolean,
    val gapBefore: Int
)

/**
 * Selects up to [maxNodes] representative entries in ascending chain order while
 * always preserving Genesis (#0), the break neighborhood (break-1, break, break+1),
 * and the chain Head.
 */
private fun selectDiagramNodes(
    entries: List<ClaimLedgerEntry>,
    firstBreakIndex: Long?,
    maxNodes: Int = 8
): List<DiagramNode> {
    if (entries.isEmpty()) return emptyList()
    val sorted = entries.sortedBy { it.index }
    val genesisIdx = sorted.first().index
    val headIdx = sorted.last().index

    val selectedIndices = linkedSetOf<Int>()
    if (sorted.size <= maxNodes) {
        sorted.indices.forEach { selectedIndices.add(it) }
    } else {
        selectedIndices.add(0)
        selectedIndices.add(sorted.lastIndex)
        if (firstBreakIndex != null) {
            val bPos = sorted.indexOfFirst { it.index == firstBreakIndex }
            if (bPos >= 0) {
                if (bPos - 1 in sorted.indices) selectedIndices.add(bPos - 1)
                selectedIndices.add(bPos)
                if (bPos + 1 in sorted.indices) selectedIndices.add(bPos + 1)
            }
        }
        // Fill remaining slots evenly across the chain
        var step = 1
        while (selectedIndices.size < maxNodes && step < sorted.size) {
            val ratio = (maxNodes - 1).coerceAtLeast(1)
            for (k in 1 until ratio) {
                if (selectedIndices.size >= maxNodes) break
                val pos = (k * (sorted.lastIndex)) / ratio
                if (pos in sorted.indices) selectedIndices.add(pos)
            }
            if (selectedIndices.size < maxNodes) {
                for (pos in sorted.indices) {
                    if (selectedIndices.size >= maxNodes) break
                    selectedIndices.add(pos)
                }
            }
            step++
        }
    }

    val orderedPositions = selectedIndices.sorted()
    return orderedPositions.mapIndexed { idx, pos ->
        val entry = sorted[pos]
        val prevPos = if (idx == 0) pos else orderedPositions[idx - 1]
        val gap = if (idx == 0) 0 else (pos - prevPos - 1).coerceAtLeast(0)
        val status = when {
            firstBreakIndex == null -> ChainNodeStatus.VALID
            entry.index < firstBreakIndex -> ChainNodeStatus.VALID
            entry.index == firstBreakIndex -> ChainNodeStatus.BREAK
            else -> ChainNodeStatus.CASCADE
        }
        DiagramNode(
            entry = entry,
            status = status,
            isGenesis = entry.index == genesisIdx,
            isHead = entry.index == headIdx,
            gapBefore = gap
        )
    }
}

@Composable
fun HashChainDiagnosticsCard(
    bundle: ProofBundle?,
    verification: VerificationResult?,
    lastDurationMs: Long?,
    tamperTestExecuted: Boolean,
    availableAgents: List<AgentManifest>,
    cleanBuyerFace: Boolean,
    onRunTamperTest: () -> Unit,
    onVerifyClean: () -> Unit,
    onRestoreClean: () -> Unit,
    onSelectScope: (String?) -> Unit,
    onSpeakVerdict: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isTamperedOrInvalid = verification?.valid == false || bundle?.isTamperedCopy == true
    val borderAccent = when {
        verification == null -> GridLine
        isTamperedOrInvalid -> ThermalCoral
        else -> BioEmerald
    }

    val pulseTransition = rememberInfiniteTransition(label = "break_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750),
            repeatMode = RepeatMode.Reverse
        ),
        label = "break_pulse_alpha"
    )

    val diagramNodes = remember(bundle, verification?.firstBreakIndex) {
        selectDiagramNodes(
            entries = bundle?.entries.orEmpty(),
            firstBreakIndex = if (verification?.valid == false) verification.firstBreakIndex else null
        )
    }

    var selectedNodeIndex by remember(bundle?.bundleId, verification?.firstBreakIndex) {
        mutableStateOf(verification?.firstBreakIndex ?: diagramNodes.lastOrNull()?.entry?.index)
    }
    LaunchedEffect(diagramNodes) {
        if (selectedNodeIndex == null || diagramNodes.none { it.entry.index == selectedNodeIndex }) {
            selectedNodeIndex = verification?.firstBreakIndex ?: diagramNodes.lastOrNull()?.entry?.index
        }
    }
    val inspectedNode = remember(diagramNodes, selectedNodeIndex) {
        diagramNodes.find { it.entry.index == selectedNodeIndex } ?: diagramNodes.lastOrNull()
    }

    Column(modifier = modifier.fillMaxWidth()) {
        SectionHeader(
            title = if (cleanBuyerFace) {
                "SHA-256 Audit Chain Diagnostics"
            } else {
                "SHA-256 Hash-Chain Diagnostics"
            },
            subtitle = "Visual link graph & isolated offline tamper verifier",
            trailing = {
                if (verification != null) {
                    IconButton(
                        onClick = { onSpeakVerdict(verification.reason) },
                        modifier = Modifier.testTag("speak_verdict_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VolumeUp,
                            contentDescription = "Read verification verdict aloud",
                            tint = CyanSignal
                        )
                    }
                }
            }
        )
        Spacer(Modifier.height(8.dp))

        HudPanel(
            borderColor = if (isTamperedOrInvalid) borderAccent.copy(alpha = pulseAlpha) else borderAccent.copy(alpha = 0.72f),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("hash_chain_diagnostics_card")
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1) Verdict Header Banner
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(borderAccent.copy(alpha = 0.10f))
                        .border(1.dp, borderAccent.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(borderAccent.copy(alpha = if (isTamperedOrInvalid) 0.22f * pulseAlpha + 0.08f else 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when {
                                verification == null -> Icons.Rounded.Security
                                verification.valid -> Icons.Rounded.Verified
                                else -> Icons.Rounded.WarningAmber
                            },
                            contentDescription = when {
                                verification == null -> "No bundle loaded"
                                verification.valid -> "Hash chain verified"
                                else -> "Tamper detected in hash chain"
                            },
                            tint = borderAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = when {
                                verification == null -> "AWAITING PROOF BUNDLE"
                                verification.valid -> "CHAIN INTEGRITY: VERIFIED"
                                else -> "TAMPER DETECTED · BREAK #${verification.firstBreakIndex ?: "?"}"
                            },
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.4.sp
                            ),
                            color = borderAccent
                        )
                        Text(
                            text = verification?.reason ?: "Generate or run a tamper test to inspect every SHA-256 link.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary.copy(alpha = 0.90f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // 2) Digest Telemetry Strip
                if (bundle != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DigestMetricChip(label = "DEPTH", value = "${bundle.entries.size}", accent = CyanSignal)
                        DigestMetricChip(label = "GENESIS", value = "${bundle.genesisHash.take(8)}…", accent = TextPrimary)
                        DigestMetricChip(label = "HEAD", value = "${bundle.chainHeadHash.take(8)}…", accent = borderAccent)
                        DigestMetricChip(
                            label = "REPLAY",
                            value = "${lastDurationMs ?: 1} ms",
                            accent = BioEmerald
                        )
                        DigestMetricChip(label = "ALGO", value = "SHA-256", accent = SolarAmber)
                    }
                }

                // 3) Interactive Linked Hash-Node Chain Diagram
                if (diagramNodes.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "LINKED CHAIN TOPOLOGY",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    letterSpacing = 0.8.sp
                                ),
                                color = TextMuted
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ChainLegendDot("VALID", BioEmerald)
                                ChainLegendDot("BREAK", ThermalCoral)
                                ChainLegendDot("CASCADE", SolarAmber)
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(ObsidianVoid.copy(alpha = 0.72f))
                                .border(1.dp, GridLine.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 10.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            diagramNodes.forEachIndexed { idx, node ->
                                if (idx > 0) {
                                    ChainLinkConnector(
                                        targetStatus = node.status,
                                        gapCount = node.gapBefore,
                                        pulseAlpha = pulseAlpha
                                    )
                                }
                                ChainNodeTile(
                                    node = node,
                                    isSelected = inspectedNode?.entry?.index == node.entry.index,
                                    pulseAlpha = pulseAlpha,
                                    onClick = { selectedNodeIndex = node.entry.index }
                                )
                            }
                        }

                        // Compact Selected Node Inspector Strip
                        if (inspectedNode != null) {
                            val accent = nodeColor(inspectedNode.status)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(ObsidianElevated.copy(alpha = 0.55f))
                                    .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = if (inspectedNode.status == ChainNodeStatus.BREAK) {
                                        Icons.Rounded.LinkOff
                                    } else {
                                        Icons.Rounded.Link
                                    },
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(16.dp)
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "NODE #${inspectedNode.entry.index} · ${inspectedNode.entry.claimType.label}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = accent
                                        )
                                        Spacer(Modifier.weight(1f))
                                        Text(
                                            text = "T${inspectedNode.entry.tick}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                            color = TextMuted
                                        )
                                    }
                                    Text(
                                        text = VocabularyFirewall.sanitizeForBuyerFace(inspectedNode.entry.summary, cleanBuyerFace),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextPrimary.copy(alpha = 0.90f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "hash ${inspectedNode.entry.entryHash.take(14)}… ← prev ${inspectedNode.entry.prevHash.take(10)}…",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 10.sp
                                        ),
                                        color = TextMuted
                                    )
                                }
                            }
                        }
                    }
                }

                // 4) 3-Step Visual Diagnostic Receipt (visible after tamper test or tampered copy)
                AnimatedVisibility(visible = tamperTestExecuted || bundle?.isTamperedCopy == true) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ObsidianVoid.copy(alpha = 0.80f))
                            .border(1.dp, (if (isTamperedOrInvalid) SolarAmber else BioEmerald).copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = SolarAmber,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "OFFLINE TAMPER TEST RECEIPT",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp
                                ),
                                color = SolarAmber
                            )
                            Spacer(Modifier.weight(1f))
                            StatusPill(
                                text = if (isTamperedOrInvalid) "PASS · CAUGHT" else "INTACT",
                                accent = if (isTamperedOrInvalid) BioEmerald else CyanSignal
                            )
                        }

                        DiagnosticStepRow(
                            stepNum = "1",
                            title = "Isolated Clone Exported",
                            detail = "In-memory copy from ${bundle?.scopeLabel ?: "FULL_LEDGER"} · Persisted Room DB untouched",
                            accent = BioEmerald
                        )
                        DiagnosticStepRow(
                            stepNum = "2",
                            title = "1-Byte Payload Flip Injected",
                            detail = bundle?.tamperDescription ?: "Single character mutated inside cloned entry summary",
                            accent = SolarAmber
                        )
                        DiagnosticStepRow(
                            stepNum = "3",
                            title = "Offline SHA-256 Replay (${lastDurationMs ?: 1} ms)",
                            detail = verification?.reason ?: "Digest recomputed locally with zero network dependency",
                            accent = if (isTamperedOrInvalid) ThermalCoral else BioEmerald
                        )

                        if (verification?.expectedHashPrefix != null && verification.actualHashPrefix != null) {
                            HorizontalDivider(color = GridLine.copy(alpha = 0.55f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HashDiffBox(
                                    label = "EXPECTED",
                                    hashPrefix = "${verification.expectedHashPrefix}…",
                                    accent = BioEmerald,
                                    modifier = Modifier.weight(1f)
                                )
                                HashDiffBox(
                                    label = "ACTUAL",
                                    hashPrefix = "${verification.actualHashPrefix}…",
                                    accent = ThermalCoral,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // 5) Primary One-Click Action Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isTamperedOrInvalid) {
                        Button(
                            onClick = onRestoreClean,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BioEmerald,
                                contentColor = ObsidianVoid
                            ),
                            modifier = Modifier
                                .weight(1.35f)
                                .testTag("restore_clean_bundle_button")
                        ) {
                            Icon(Icons.Rounded.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Restore Clean",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = onRunTamperTest,
                            border = BorderStroke(1.dp, SolarAmber),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("one_click_tamper_test_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = SolarAmber, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Re-Run Test",
                                color = SolarAmber,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Button(
                            onClick = onRunTamperTest,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SolarAmber,
                                contentColor = ObsidianVoid
                            ),
                            modifier = Modifier
                                .weight(1.5f)
                                .testTag("one_click_tamper_test_button")
                        ) {
                            Icon(Icons.Rounded.BugReport, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Run Tamper Test",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = onVerifyClean,
                            border = BorderStroke(1.dp, BioEmerald.copy(alpha = 0.8f)),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("verify_bundle_button")
                        ) {
                            Icon(Icons.Rounded.Security, contentDescription = null, tint = BioEmerald, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Re-Verify",
                                color = BioEmerald,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // 6) Scope Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = bundle?.scopeLabel == "FULL_LEDGER",
                        onClick = { onSelectScope(null) },
                        label = { Text("Full Ledger") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyanSignal.copy(alpha = 0.2f),
                            selectedLabelColor = CyanSignal
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("bundle_scope_full")
                    )
                    availableAgents.take(4).forEach { agt ->
                        FilterChip(
                            selected = bundle?.scopeLabel == agt.codename,
                            onClick = { onSelectScope(agt.agentId) },
                            label = { Text(agt.codename) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanSignal.copy(alpha = 0.2f),
                                selectedLabelColor = CyanSignal
                            ),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }
            }
        }
    }
}

private fun nodeColor(status: ChainNodeStatus): Color = when (status) {
    ChainNodeStatus.VALID -> BioEmerald
    ChainNodeStatus.BREAK -> ThermalCoral
    ChainNodeStatus.CASCADE -> SolarAmber
}

@Composable
private fun DigestMetricChip(label: String, value: String, accent: Color) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(ObsidianElevated.copy(alpha = 0.65f))
            .border(1.dp, GridLine.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.sp,
                letterSpacing = 0.6.sp
            ),
            color = TextMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp
            ),
            color = accent
        )
    }
}

@Composable
private fun ChainLegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = TextMuted
        )
    }
}

@Composable
private fun ChainNodeTile(
    node: DiagramNode,
    isSelected: Boolean,
    pulseAlpha: Float,
    onClick: () -> Unit
) {
    val accent = nodeColor(node.status)
    val borderAlpha = when {
        node.status == ChainNodeStatus.BREAK -> pulseAlpha
        isSelected -> 0.95f
        else -> 0.55f
    }
    val roleLabel = when {
        node.status == ChainNodeStatus.BREAK -> "BREAK"
        node.isGenesis -> "GENESIS"
        node.isHead -> "HEAD"
        node.status == ChainNodeStatus.CASCADE -> "UNTRUSTED"
        else -> "LINK"
    }

    Surface(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .width(84.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("chain_node_${node.entry.index}"),
        shape = RoundedCornerShape(10.dp),
        color = if (isSelected) accent.copy(alpha = 0.16f) else ObsidianElevated.copy(alpha = 0.55f),
        border = BorderStroke(
            width = if (isSelected || node.status == ChainNodeStatus.BREAK) 1.5.dp else 1.dp,
            color = accent.copy(alpha = borderAlpha)
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = if (node.status == ChainNodeStatus.BREAK) pulseAlpha else 1f))
                )
                Text(
                    text = "#${node.entry.index}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = TextPrimary
                )
            }
            Text(
                text = node.entry.entryHash.take(6),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp
                ),
                color = accent,
                maxLines = 1
            )
            Text(
                text = roleLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp
                ),
                color = if (node.status == ChainNodeStatus.VALID) TextMuted else accent,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ChainLinkConnector(
    targetStatus: ChainNodeStatus,
    gapCount: Int,
    pulseAlpha: Float
) {
    val lineColor = nodeColor(targetStatus)
    val connectorWidth = if (gapCount > 0) 38.dp else 26.dp

    Column(
        modifier = Modifier.width(connectorWidth),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (gapCount > 0) {
            Text(
                text = "+$gapCount",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 8.sp
                ),
                color = TextMuted
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
        ) {
            val midY = size.height / 2f
            val arrowTipX = size.width - 2.dp.toPx()
            val dashEffect = when (targetStatus) {
                ChainNodeStatus.VALID -> null
                ChainNodeStatus.BREAK -> PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                ChainNodeStatus.CASCADE -> PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
            }

            if (targetStatus == ChainNodeStatus.BREAK) {
                val gapHalf = 6.dp.toPx()
                val midX = size.width / 2f
                drawLine(
                    color = lineColor.copy(alpha = pulseAlpha),
                    start = Offset(0f, midY),
                    end = Offset(midX - gapHalf, midY),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = dashEffect
                )
                drawLine(
                    color = lineColor.copy(alpha = pulseAlpha),
                    start = Offset(midX + gapHalf, midY),
                    end = Offset(arrowTipX, midY),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = dashEffect
                )
                // Draw broken X marker at midpoint
                val r = 4.5.dp.toPx()
                drawLine(
                    color = lineColor.copy(alpha = pulseAlpha),
                    start = Offset(midX - r, midY - r),
                    end = Offset(midX + r, midY + r),
                    strokeWidth = 2.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = lineColor.copy(alpha = pulseAlpha),
                    start = Offset(midX + r, midY - r),
                    end = Offset(midX - r, midY + r),
                    strokeWidth = 2.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            } else {
                drawLine(
                    color = lineColor.copy(alpha = 0.85f),
                    start = Offset(0f, midY),
                    end = Offset(arrowTipX - 3.dp.toPx(), midY),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = dashEffect
                )
                val arrowPath = Path().apply {
                    moveTo(arrowTipX, midY)
                    lineTo(arrowTipX - 6.dp.toPx(), midY - 4.dp.toPx())
                    lineTo(arrowTipX - 6.dp.toPx(), midY + 4.dp.toPx())
                    close()
                }
                drawPath(arrowPath, color = lineColor.copy(alpha = 0.9f))
            }
        }
    }
}

@Composable
private fun DiagnosticStepRow(
    stepNum: String,
    title: String,
    detail: String,
    accent: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .padding(top = 1.dp)
                .size(20.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.18f))
                .border(1.dp, accent.copy(alpha = 0.6f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stepNum,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp
                ),
                color = accent
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = TextPrimary
                )
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(12.dp)
                )
            }
            Text(
                text = detail,
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }
    }
}

@Composable
private fun HashDiffBox(
    label: String,
    hashPrefix: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(accent.copy(alpha = 0.09f))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp
            ),
            color = accent
        )
        Text(
            text = hashPrefix,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.SemiBold
            ),
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

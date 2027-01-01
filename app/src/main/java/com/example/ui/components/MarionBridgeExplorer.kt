package com.example.ui.components

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ClaimLedgerEntry
import com.example.model.MeridianState
import com.example.model.WorldState
import com.example.sovereignty.MarionBridgeEngine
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

@Composable
fun MarionBridgeExplorer(
    world: WorldState,
    claims: List<ClaimLedgerEntry>,
    modifier: Modifier = Modifier
) {
    val ages = MarionBridgeEngine.agesTimeline
    var selectedAgeRoman by remember { mutableStateOf("X") }
    val activeAge = remember(selectedAgeRoman) {
        ages.firstOrNull { it.roman == selectedAgeRoman } ?: ages.first { it.isCurrent }
    }
    var showComparisonMatrix by remember { mutableStateOf(false) }

    val leases = remember(world, claims.size) { MarionBridgeEngine.buildLeaseEntries(world, claims) }
    val covenants = remember(world.agents.size) { MarionBridgeEngine.buildCovenantEntries(world) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1) Read-Only Ages 0–XV Stratum Explorer
        SectionHeader(
            title = "Marion Universe Bridge (Ages 0–XV)",
            subtitle = "Read-only downward stratum · Never overwrites sealed state",
            trailing = { StatusPill("READ-ONLY", CyanSignal) }
        )

        HudPanel(
            borderColor = SolarAmber.copy(alpha = 0.55f),
            modifier = Modifier.fillMaxWidth().testTag("marion_bridge_explorer")
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Interactive Roman-Numeral Era Selector Rail (0 .. XV)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ages.forEachIndexed { idx, age ->
                        val isSelected = age.roman == selectedAgeRoman
                        val ageAccent = when {
                            age.isCurrent -> BioEmerald
                            idx < 10 -> SolarAmber
                            else -> VioletCouncil
                        }
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    when {
                                        isSelected -> ageAccent.copy(alpha = 0.24f)
                                        age.isCurrent -> BioEmerald.copy(alpha = 0.12f)
                                        else -> ObsidianElevated.copy(alpha = 0.55f)
                                    }
                                )
                                .border(
                                    width = if (isSelected || age.isCurrent) 1.5.dp else 1.dp,
                                    color = if (isSelected) ageAccent else if (age.isCurrent) BioEmerald.copy(alpha = 0.65f) else GridLine.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable { selectedAgeRoman = age.roman }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("marion_age_${age.roman}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = age.roman,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = if (isSelected || age.isCurrent) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isSelected) ageAccent else if (age.isCurrent) BioEmerald else TextMuted
                            )
                        }
                    }
                }

                // Selected Age Dossier Card
                AnimatedContent(targetState = activeAge, label = "age_dossier") { age ->
                    val idx = ages.indexOfFirst { it.roman == age.roman }
                    val stratumClass = when {
                        idx == 0 -> "PRE-LEDGER SUBSTRATE"
                        age.isCurrent -> "LIVING ACTIVE ERA"
                        idx < 10 -> "SEALED HISTORICAL STRATUM"
                        else -> "PROSPECTIVE HORIZON"
                    }
                    val accent = when {
                        age.isCurrent -> BioEmerald
                        idx < 10 -> SolarAmber
                        else -> VioletCouncil
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ObsidianVoid.copy(alpha = 0.85f))
                            .border(1.dp, accent.copy(alpha = 0.50f), RoundedCornerShape(10.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StatusPill("AGE ${age.roman}", accent, showDot = age.isCurrent)
                            StatusPill(stratumClass, accent)
                            Spacer(Modifier.weight(1f))
                            Icon(Icons.Rounded.Lock, contentDescription = "Read-only era record", tint = TextMuted, modifier = Modifier.size(14.dp))
                        }
                        Text(
                            text = age.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                        Text(
                            text = age.eraSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary.copy(alpha = 0.90f)
                        )
                        HorizontalDivider(color = GridLine.copy(alpha = 0.45f))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                text = if (age.genesisTick != null) "GENESIS TICK: ${age.genesisTick}" else "STRATUM INDEX: $idx / 15",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp),
                                color = TextMuted
                            )
                            Text(
                                text = "DOWNWARD READ · 0 WRITES",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp),
                                color = CyanSignal
                            )
                        }
                    }
                }
            }
        }

        // 2) Covenant vs. Lease Comparison View (Split Columns OR Property Matrix)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SectionHeader(
                title = "Covenant vs. Lease Comparison",
                subtitle = "Strict non-convertibility — zero exchange rate",
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .background(ObsidianElevated)
                    .border(1.dp, CyanSignal.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                    .clickable { showComparisonMatrix = !showComparisonMatrix }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("toggle_covenant_matrix_btn"),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = CyanSignal, modifier = Modifier.size(14.dp))
                    Text(
                        text = if (showComparisonMatrix) "Split" else "Matrix",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = CyanSignal
                    )
                }
            }
        }

        if (!showComparisonMatrix) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Priced Conserved Lease Column
                HudPanel(borderColor = SolarAmber.copy(alpha = 0.65f), modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill("LEASE · CONSERVED", SolarAmber)
                        leases.forEach { lease ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(ObsidianVoid.copy(alpha = 0.65f))
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "${lease.termClass.code} · ${lease.title}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${MeridianState.formatTenths(lease.conservedAmountTenths)}u",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = SolarAmber
                                )
                                Text(
                                    text = "${lease.status} · T${lease.citedTick}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    color = TextMuted
                                )
                            }
                        }
                    }
                }
                // Non-Convertible Covenant Column
                HudPanel(borderColor = BioEmerald.copy(alpha = 0.72f), modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill("NO EXCHANGE RATE", BioEmerald)
                        covenants.forEach { cov ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(ObsidianVoid.copy(alpha = 0.65f))
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = BioEmerald, modifier = Modifier.size(12.dp))
                                    Text(
                                        text = "${cov.clauseCode} · ${cov.title}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = BioEmerald,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = cov.invariantText,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = TextPrimary.copy(alpha = 0.85f),
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Standing: ${cov.standingAgentsCount} agents",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    color = TextMuted
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // Side-by-side Property Comparison Matrix
            HudPanel(borderColor = CyanSignal.copy(alpha = 0.55f), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MatrixRow("DIMENSION", "LEASE (T2/T4/T5)", "COVENANT (D1–D4)", isHeader = true)
                    HorizontalDivider(color = GridLine.copy(alpha = 0.5f))
                    MatrixRow("Valuation", "Integer tenths (u)", "Non-numeric invariant")
                    MatrixRow("Exchange Rate", "Conserved eff. fraction", "NONE — Prohibited")
                    MatrixRow("Overwrite?", "Mutable via peer vote", "Append-only / inviolate")
                    MatrixRow("Scope", "Pool, floor, escrow, svc", "Sanctuary, consent, memory")
                    MatrixRow("Advocate", "Lord Vesskar (protected)", "All standing inhabitants")
                    MatrixRow("Live Total", "${MeridianState.formatTenths(world.meridian.poolTenths)}u pool", "${covenants.size} active clauses")
                }
            }
        }
    }
}

@Composable
private fun MatrixRow(
    dim: String,
    leaseCol: String,
    covCol: String,
    isHeader: Boolean = false
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = dim,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = if (isHeader) 9.sp else 10.sp
            ),
            color = if (isHeader) CyanSignal else TextMuted,
            modifier = Modifier.weight(0.95f)
        )
        Text(
            text = leaseCol,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (isHeader) FontWeight.Bold else FontWeight.Normal,
                fontSize = if (isHeader) 9.sp else 10.sp
            ),
            color = if (isHeader) SolarAmber else TextPrimary,
            modifier = Modifier.weight(1.1f)
        )
        Text(
            text = covCol,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (isHeader) FontWeight.Bold else FontWeight.Normal,
                fontSize = if (isHeader) 9.sp else 10.sp
            ),
            color = if (isHeader) BioEmerald else BioEmerald.copy(alpha = 0.92f),
            modifier = Modifier.weight(1.1f)
        )
    }
}

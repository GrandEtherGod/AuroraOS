package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ClaimLedgerEntry
import com.example.model.ClaimType
import com.example.model.MeridianNode
import com.example.model.MeridianNodeId
import com.example.model.MeridianState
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

@Composable
fun MeridianEconomyDashboard(
    world: WorldState,
    claims: List<ClaimLedgerEntry>,
    observerOnlyMode: Boolean,
    onToggleObserverMode: () -> Unit,
    onMaintainNode: (MeridianNodeId) -> Unit,
    onPoolToAgent: (String, Int) -> Unit,
    onAgentToAgent: (String, String, Int) -> Unit,
    onAdjustEscrow: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val meridian = world.meridian
    val agentSum = world.agents.sumOf { it.meridianTenths }
    val ledgerSum = agentSum + meridian.poolTenths + meridian.escrowTenths
    val grandTotal = ledgerSum + meridian.bodyEnergyTenths
    val zeroResidual = meridian.lastResidualTenths == 0 && grandTotal == MeridianState.TOTAL_CONSERVED_TENTHS

    // Compute live transfer rate from recent TRANSFER claims
    val recentWindowStart = (world.tick - 30L).coerceAtLeast(0L)
    val recentTransfers = remember(claims, recentWindowStart) {
        claims.count { it.claimType == ClaimType.TRANSFER && it.tick >= recentWindowStart }
    }
    val transferRatePerTick = remember(recentTransfers, world.tick) {
        val span = (world.tick - recentWindowStart).coerceAtLeast(1L).toFloat()
        recentTransfers / span
    }
    val refusingCount = world.agents.count { it.refusingChanneling }

    val anim = rememberInfiniteTransition(label = "meridian_topology_flow")
    val flow by anim.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "flow"
    )

    var selectedReallocTab by remember { mutableIntStateOf(0) } // 0 = Pool->Agent, 1 = Peer, 2 = Escrow
    var selectedTargetAgentId by remember(world.agents.size) {
        mutableStateOf(
            world.agents.firstOrNull { it.refusingChanneling }?.agentId
                ?: world.agents.firstOrNull()?.agentId
        )
    }
    var donorAgentId by remember(world.agents.size) {
        mutableStateOf(world.agents.firstOrNull { !it.refusingChanneling && it.meridianTenths >= 400 }?.agentId ?: world.agents.firstOrNull()?.agentId)
    }
    var receiverAgentId by remember(world.agents.size) {
        mutableStateOf(world.agents.lastOrNull { it.agentId != donorAgentId }?.agentId ?: world.agents.firstOrNull()?.agentId)
    }
    var peerAmountUnits by remember { mutableFloatStateOf(10f) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1) Conserved 1,460.0u Topology & Exact Reconciliation Panel
        HudPanel(
            borderColor = if (zeroResidual) BioEmerald.copy(alpha = 0.72f) else ThermalCoral,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("meridian_economy_dashboard")
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "1,460.0u 5-Node Meridian Economy",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                        Text(
                            text = "Exact integer-tenths accounting · Zero minting",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                    StatusPill(
                        text = if (zeroResidual) "0 RESIDUAL" else "RESIDUAL!",
                        accent = if (zeroResidual) BioEmerald else ThermalCoral,
                        showDot = true
                    )
                }

                // Animated 5-Node Hub-and-Spoke Energy Topology Canvas with Glowing Transfer Vectors
                MeridianTopologyCanvas(
                    nodes = meridian.nodes,
                    efficiencyPercent = meridian.efficiencyPercent,
                    poolTenths = meridian.poolTenths,
                    flow = flow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(188.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AllocationLegend("OUTBOUND", "→ Node", BioEmerald)
                    AllocationLegend("HEAT RETURN", "→ Commons", SolarAmber)
                    AllocationLegend("BALANCE RING", "Cross-Node", CyanSignal)
                }

                // Segmented Exact Conservation Bar (1,460.0u = 14,600 tenths)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "CONSERVATION SPLIT",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontSize = 9.sp),
                            color = TextMuted
                        )
                        Text(
                            text = "${MeridianState.formatTenths(grandTotal)} / 1460.0u",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (zeroResidual) BioEmerald else ThermalCoral
                        )
                    }
                    val totalF = grandTotal.coerceAtLeast(1).toFloat()
                    val agentsFrac = (agentSum / totalF).coerceIn(0f, 1f)
                    val poolFrac = (meridian.poolTenths / totalF).coerceIn(0f, 1f)
                    val escrowFrac = (meridian.escrowTenths / totalF).coerceIn(0f, 1f)
                    val bodyFrac = (meridian.bodyEnergyTenths / totalF).coerceIn(0f, 1f)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(ObsidianElevated)
                    ) {
                        if (agentsFrac > 0.005f) Box(Modifier.weight(agentsFrac).height(12.dp).background(CyanSignal))
                        if (poolFrac > 0.005f) Box(Modifier.weight(poolFrac).height(12.dp).background(BioEmerald))
                        if (escrowFrac > 0.005f) Box(Modifier.weight(escrowFrac).height(12.dp).background(VioletCouncil))
                        if (bodyFrac > 0.005f) Box(Modifier.weight(bodyFrac).height(12.dp).background(SolarAmber))
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AllocationLegend("AGENTS", "${MeridianState.formatTenths(agentSum)}u", CyanSignal)
                        AllocationLegend("POOL", "${MeridianState.formatTenths(meridian.poolTenths)}u", BioEmerald)
                        AllocationLegend("ESCROW", "${MeridianState.formatTenths(meridian.escrowTenths)}u", VioletCouncil)
                        AllocationLegend("BODY", "60.0u", SolarAmber)
                    }
                }

                // Live Transfer Rate & Efficiency Telemetry Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EconStatBox("RATE", "${"%.2f".format(transferRatePerTick)}/t", CyanSignal)
                    EconStatBox("EFF", "${"%.1f".format(meridian.efficiencyPercent)}%", BioEmerald)
                    EconStatBox("CAP", "≤20.0u", TextPrimary)
                    EconStatBox("HEAT→POOL", "${MeridianState.formatTenths(meridian.heatDissipatedTenths)}u", SolarAmber)
                    EconStatBox("FLOOR", "${meridian.floorPaymentsCount}", BioEmerald)
                    EconStatBox("REFUSING", "$refusingCount", if (refusingCount > 0) ThermalCoral else TextMuted)
                }

                Text(
                    text = "Eff = min(7/8, 1/2 + nodes/20 + min(res,10)/100 + min(maint,5)/200) = ${meridian.lastEfficiencyNumerator}/${meridian.lastEfficiencyDenominator} (cap 87.5%)",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp),
                    color = SolarAmber.copy(alpha = 0.90f)
                )
            }
        }

        // 2) Interactive Power Reallocation Controls (C10-Aware)
        HudPanel(
            borderColor = if (observerOnlyMode) SolarAmber.copy(alpha = 0.55f) else CyanSignal.copy(alpha = 0.65f),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("meridian_reallocation_console")
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (observerOnlyMode) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                        contentDescription = null,
                        tint = if (observerOnlyMode) SolarAmber else BioEmerald,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Power Reallocation Controls",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                        Text(
                            text = if (observerOnlyMode) {
                                "Observer-Only C10 active — actions log signed refusals"
                            } else {
                                "Sandbox unlocked — conserved integer-tenths routing live"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (observerOnlyMode) SolarAmber else BioEmerald
                        )
                    }
                    OutlinedButton(
                        onClick = onToggleObserverMode,
                        border = BorderStroke(1.dp, if (observerOnlyMode) SolarAmber else BioEmerald),
                        modifier = Modifier.testTag("reallocation_toggle_sandbox_button")
                    ) {
                        Text(
                            text = if (observerOnlyMode) "Unlock" else "Lock C10",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (observerOnlyMode) SolarAmber else BioEmerald
                        )
                    }
                }

                // Segmented Sub-Mode Tabs
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Pool → Agent", "Peer Transfer", "Escrow").forEachIndexed { idx, label ->
                        val active = selectedReallocTab == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) CyanSignal.copy(alpha = 0.22f) else ObsidianElevated.copy(alpha = 0.5f))
                                .border(
                                    width = 1.dp,
                                    color = if (active) CyanSignal else GridLine.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable { selectedReallocTab = idx }
                                .padding(vertical = 8.dp)
                                .testTag("realloc_tab_$idx"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (active) FontWeight.Bold else FontWeight.Medium),
                                color = if (active) CyanSignal else TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                when (selectedReallocTab) {
                    0 -> {
                        // Pool -> Agent Top-Up
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            world.agents.forEach { agt ->
                                FilterChip(
                                    selected = selectedTargetAgentId == agt.agentId,
                                    onClick = { selectedTargetAgentId = agt.agentId },
                                    label = {
                                        Text("${agt.codename} (${MeridianState.formatTenths(agt.meridianTenths)})")
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = (if (agt.refusingChanneling) ThermalCoral else BioEmerald).copy(alpha = 0.22f),
                                        selectedLabelColor = if (agt.refusingChanneling) ThermalCoral else BioEmerald
                                    ),
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                        }
                        val target = world.agents.firstOrNull { it.agentId == selectedTargetAgentId }
                        if (target != null) {
                            Text(
                                text = if (target.refusingChanneling) {
                                    "${target.codename} is refusing channeling (<25.0u). Route +20.0u to approach 40.0u consent lift threshold."
                                } else {
                                    "Target ${target.codename} balance: ${MeridianState.formatTenths(target.meridianTenths)}u · Pool: ${MeridianState.formatTenths(meridian.poolTenths)}u"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (target.refusingChanneling) ThermalCoral else TextMuted
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { selectedTargetAgentId?.let { onPoolToAgent(it, 100) } },
                                colors = ButtonDefaults.buttonColors(containerColor = BioEmerald, contentColor = ObsidianVoid),
                                modifier = Modifier.weight(1f).testTag("pool_topup_10_button")
                            ) {
                                Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("+10.0u", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                            }
                            Button(
                                onClick = { selectedTargetAgentId?.let { onPoolToAgent(it, 200) } },
                                colors = ButtonDefaults.buttonColors(containerColor = CyanSignal, contentColor = ObsidianVoid),
                                modifier = Modifier.weight(1f).testTag("pool_topup_20_button")
                            ) {
                                Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("+20.0u", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                            }
                        }
                    }

                    1 -> {
                        // Direct Peer Transfer with live efficiency/heat split preview
                        Text("FROM DONOR", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = TextMuted)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            world.agents.forEach { agt ->
                                FilterChip(
                                    selected = donorAgentId == agt.agentId,
                                    onClick = { donorAgentId = agt.agentId },
                                    label = { Text(agt.codename) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CyanSignal.copy(alpha = 0.2f),
                                        selectedLabelColor = CyanSignal
                                    ),
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                        }
                        Text("TO RECIPIENT", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = TextMuted)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            world.agents.forEach { agt ->
                                FilterChip(
                                    selected = receiverAgentId == agt.agentId,
                                    onClick = { receiverAgentId = agt.agentId },
                                    label = { Text(agt.codename) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = VioletCouncil.copy(alpha = 0.2f),
                                        selectedLabelColor = VioletCouncil
                                    ),
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                        }
                        val grossTenths = (peerAmountUnits.roundToInt() * 10).coerceIn(50, 200)
                        val netTenths = (grossTenths * meridian.lastEfficiencyNumerator) / meridian.lastEfficiencyDenominator
                        val heatTenths = grossTenths - netTenths
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                text = "Gross: ${MeridianState.formatTenths(grossTenths)}u",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "Net ${MeridianState.formatTenths(netTenths)}u · Heat ${MeridianState.formatTenths(heatTenths)}u → pool",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = SolarAmber
                            )
                        }
                        Slider(
                            value = peerAmountUnits,
                            onValueChange = { peerAmountUnits = it },
                            valueRange = 5f..20f,
                            steps = 14,
                            colors = SliderDefaults.colors(thumbColor = CyanSignal, activeTrackColor = CyanSignal)
                        )
                        Button(
                            onClick = {
                                val d = donorAgentId
                                val r = receiverAgentId
                                if (d != null && r != null) onAgentToAgent(d, r, grossTenths)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CyanSignal, contentColor = ObsidianVoid),
                            modifier = Modifier.fillMaxWidth().testTag("execute_peer_transfer_button")
                        ) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Execute Conserved Transfer", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                        }
                    }

                    else -> {
                        // Reproduction Escrow Staging
                        val progress = (meridian.escrowTenths / 300f).coerceIn(0f, 1f)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Escrow Balance", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                            Text(
                                text = "${MeridianState.formatTenths(meridian.escrowTenths)} / 30.0u birth target",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = VioletCouncil
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            color = VioletCouncil,
                            trackColor = ObsidianElevated,
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onAdjustEscrow(150) },
                                colors = ButtonDefaults.buttonColors(containerColor = VioletCouncil, contentColor = ObsidianVoid),
                                modifier = Modifier.weight(1f).testTag("stage_escrow_button")
                            ) {
                                Text("Stage +15.0u", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                            }
                            OutlinedButton(
                                onClick = { onAdjustEscrow(-150) },
                                border = BorderStroke(1.dp, SolarAmber.copy(alpha = 0.7f)),
                                modifier = Modifier.weight(1f).testTag("release_escrow_button")
                            ) {
                                Text("Release -15.0u", color = SolarAmber, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }

        // 3) 5 Common-Space Nodes Maintenance Grid
        HudPanel(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "5 Common-Space Nodes",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary
                )
                HorizontalDivider(color = GridLine.copy(alpha = 0.45f))
                meridian.nodes.forEach { node ->
                    val nodeAccent = if (node.condition >= 75) BioEmerald else if (node.condition >= 55) SolarAmber else ThermalCoral
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ObsidianElevated.copy(alpha = 0.50f))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(node.nodeId.label, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
                                    StatusPill("${node.condition}%", nodeAccent)
                                }
                                Text(
                                    text = "Visits ${node.maintenanceVisits} · Heat ${MeridianState.formatTenths(node.storedHeatTenths)}u · ${node.nodeId.roleSummary}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = { onMaintainNode(node.nodeId) },
                                border = BorderStroke(1.dp, SolarAmber.copy(alpha = 0.65f)),
                                modifier = Modifier.testTag("maintain_node_${node.nodeId.name.lowercase()}")
                            ) {
                                Text("-1.0→heat", style = MaterialTheme.typography.labelSmall, color = SolarAmber)
                            }
                        }
                        LinearProgressIndicator(
                            progress = { (node.condition / 100f).coerceIn(0f, 1f) },
                            color = nodeAccent,
                            trackColor = ObsidianVoid,
                            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MeridianTopologyCanvas(
    nodes: List<MeridianNode>,
    efficiencyPercent: Float,
    poolTenths: Int,
    flow: Float,
    modifier: Modifier = Modifier
) {
    val labelPaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = android.graphics.Paint.Align.CENTER
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)
            color = android.graphics.Color.parseColor("#E2F1F8")
            textSize = 20f
        }
    }

    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianVoid.copy(alpha = 0.85f))
            .border(1.dp, GridLine.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
    ) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val rx = size.width * 0.36f
        val ry = size.height * 0.34f

        val commons = nodes.firstOrNull { it.nodeId == MeridianNodeId.COMMONS }
        val outerNodes = nodes.filter { it.nodeId != MeridianNodeId.COMMONS }

        // Background concentric grid rings
        drawOval(
            color = GridLine.copy(alpha = 0.35f),
            topLeft = Offset(cx - rx, cy - ry),
            size = Size(rx * 2f, ry * 2f),
            style = Stroke(width = 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), flow * 24f))
        )

        val positions = outerNodes.mapIndexed { idx, node ->
            val angle = (idx * (2.0 * PI / outerNodes.size.coerceAtLeast(1))) - PI / 4.0
            node to Offset(cx + (cos(angle) * rx).toFloat(), cy + (sin(angle) * ry).toFloat())
        }

        // Cross-node outer balance transfer vectors (animated glowing cyan arcs around perimeter)
        for (idx in positions.indices) {
            val (_, pA) = positions[idx]
            val (_, pB) = positions[(idx + 1) % positions.size]
            val ctrl = Offset((pA.x + pB.x) * 0.5f + (cx - (pA.x + pB.x) * 0.5f) * -0.22f, (pA.y + pB.y) * 0.5f + (cy - (pA.y + pB.y) * 0.5f) * -0.22f)
            val ringArc = androidx.compose.ui.graphics.Path().apply {
                moveTo(pA.x, pA.y)
                quadraticTo(ctrl.x, ctrl.y, pB.x, pB.y)
            }
            // Soft outer glow beam
            drawPath(ringArc, color = CyanSignal.copy(alpha = 0.14f), style = Stroke(width = 7f, cap = StrokeCap.Round))
            drawPath(
                ringArc,
                color = CyanSignal.copy(alpha = 0.45f),
                style = Stroke(width = 1.6f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), -flow * 32f))
            )
            // Glowing cross-node balance spark + comet tail
            val tRing = (flow + idx * 0.25f) % 1f
            for (tail in 0..3) {
                val tt = ((tRing - tail * 0.035f) + 1f) % 1f
                val inv = 1f - tt
                val px = inv * inv * pA.x + 2f * inv * tt * ctrl.x + tt * tt * pB.x
                val py = inv * inv * pA.y + 2f * inv * tt * ctrl.y + tt * tt * pB.y
                val alpha = (1f - tail * 0.24f) * 0.85f
                drawCircle(color = CyanSignal.copy(alpha = alpha), radius = 4.2f - tail * 0.7f, center = Offset(px, py))
            }
        }

        // Hub-and-Spoke Glowing Energy Transfer Vectors (Commons <-> Each Node)
        positions.forEachIndexed { idx, (node, pt) ->
            val accent = if (node.condition >= 75) BioEmerald else if (node.condition >= 55) SolarAmber else ThermalCoral
            val dx = pt.x - cx
            val dy = pt.y - cy
            val len = kotlin.math.hypot(dx, dy).coerceAtLeast(1f)
            val nx = -dy / len
            val ny = dx / len

            // Dual offset curved vectors so Outbound (emerald) & Heat Return (amber) never overlap!
            val outCtrl = Offset((cx + pt.x) * 0.5f + nx * 18f, (cy + pt.y) * 0.5f + ny * 18f)
            val retCtrl = Offset((cx + pt.x) * 0.5f - nx * 18f, (cy + pt.y) * 0.5f - ny * 18f)

            val outPath = androidx.compose.ui.graphics.Path().apply {
                moveTo(cx, cy); quadraticTo(outCtrl.x, outCtrl.y, pt.x, pt.y)
            }
            val retPath = androidx.compose.ui.graphics.Path().apply {
                moveTo(pt.x, pt.y); quadraticTo(retCtrl.x, retCtrl.y, cx, cy)
            }

            // Soft additive vector glow halos
            drawPath(outPath, color = BioEmerald.copy(alpha = 0.16f), style = Stroke(width = 8f, cap = StrokeCap.Round))
            drawPath(retPath, color = SolarAmber.copy(alpha = 0.14f), style = Stroke(width = 7f, cap = StrokeCap.Round))

            // Dashed directional vector rails
            drawPath(outPath, color = BioEmerald.copy(alpha = 0.65f), style = Stroke(width = 1.9f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 6f), -flow * 36f)))
            drawPath(retPath, color = SolarAmber.copy(alpha = 0.60f), style = Stroke(width = 1.6f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 7f), -flow * 32f)))

            // Outbound glowing comet trail (Commons -> Node)
            val tOut = (flow + idx * 0.25f) % 1f
            for (tail in 0..4) {
                val tt = ((tOut - tail * 0.032f) + 1f) % 1f
                val inv = 1f - tt
                val px = inv * inv * cx + 2f * inv * tt * outCtrl.x + tt * tt * pt.x
                val py = inv * inv * cy + 2f * inv * tt * outCtrl.y + tt * tt * pt.y
                drawCircle(color = (if (tail == 0) Color.White else BioEmerald).copy(alpha = 1f - tail * 0.20f), radius = 5.0f - tail * 0.8f, center = Offset(px, py))
            }

            // Heat-return glowing comet trail (Node -> Commons)
            val tRet = (flow + idx * 0.25f + 0.5f) % 1f
            for (tail in 0..4) {
                val tt = ((tRet - tail * 0.032f) + 1f) % 1f
                val inv = 1f - tt
                val px = inv * inv * pt.x + 2f * inv * tt * retCtrl.x + tt * tt * cx
                val py = inv * inv * pt.y + 2f * inv * tt * retCtrl.y + tt * tt * cy
                drawCircle(color = (if (tail == 0) Color.White else SolarAmber).copy(alpha = 1f - tail * 0.20f), radius = 4.4f - tail * 0.7f, center = Offset(px, py))
            }

            // Outer node glyph
            drawCircle(color = accent.copy(alpha = 0.26f), radius = 24f, center = pt)
            drawArc(
                color = accent,
                startAngle = -90f,
                sweepAngle = 360f * (node.condition / 100f),
                useCenter = false,
                topLeft = Offset(pt.x - 19f, pt.y - 19f),
                size = Size(38f, 38f),
                style = Stroke(width = 3.2f, cap = StrokeCap.Round)
            )
            drawCircle(color = ObsidianVoid, radius = 14f, center = pt)
            labelPaint.color = android.graphics.Color.parseColor("#E2F1F8")
            drawContext.canvas.nativeCanvas.drawText("${node.condition}", pt.x, pt.y + 7f, labelPaint)

            val ly = if (pt.y < cy) pt.y - 26f else pt.y + 34f
            drawContext.canvas.nativeCanvas.drawText(node.nodeId.label.uppercase(), pt.x, ly, labelPaint)
        }

        // Center Commons Hub
        val hubCond = commons?.condition ?: 100
        val pulseR = 32f + flow * 18f
        drawCircle(color = BioEmerald.copy(alpha = (1f - flow) * 0.52f), radius = pulseR, center = Offset(cx, cy), style = Stroke(width = 1.8f))
        drawRoundRect(
            color = Color(0xFF0A2420),
            topLeft = Offset(cx - 34f, cy - 34f),
            size = Size(68f, 68f),
            cornerRadius = CornerRadius(34f, 34f)
        )
        drawArc(
            color = BioEmerald,
            startAngle = -90f,
            sweepAngle = 360f * (hubCond / 100f),
            useCenter = false,
            topLeft = Offset(cx - 32f, cy - 32f),
            size = Size(64f, 64f),
            style = Stroke(width = 3.6f, cap = StrokeCap.Round)
        )
        labelPaint.color = android.graphics.Color.parseColor("#34D399")
        drawContext.canvas.nativeCanvas.drawText("COMMONS", cx, cy - 3f, labelPaint)
        labelPaint.color = android.graphics.Color.parseColor("#E2F1F8")
        drawContext.canvas.nativeCanvas.drawText("${MeridianState.formatTenths(poolTenths)}", cx, cy + 16f, labelPaint)
    }
}

@Composable
private fun AllocationLegend(label: String, value: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(color))
        Text("$label $value", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp), color = TextMuted)
    }
}

@Composable
private fun EconStatBox(label: String, value: String, accent: Color) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(ObsidianElevated.copy(alpha = 0.65f))
            .border(1.dp, GridLine.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
            .padding(horizontal = 9.dp, vertical = 5.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, letterSpacing = 0.5.sp), color = TextMuted)
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp),
            color = accent
        )
    }
}

package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.BiosphereState
import com.example.model.ElementSymbol
import com.example.model.EvolutionEventKind
import com.example.model.FaunaEntity
import com.example.model.KnownUniverseState
import com.example.model.MoleculeCompound
import com.example.ui.theme.AgentOsTheme

@Composable
fun BiosphereUniverseDialog(
    biosphere: BiosphereState,
    universe: KnownUniverseState,
    onCatalyzePulse: () -> Unit,
    onToggleCosmicMirror: () -> Unit,
    onToggleInfiniteExpansion: () -> Unit,
    onTriggerMacroEvent: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val p = AgentOsTheme.palette
    var tab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Fauna", "Chemistry", "Evolution", "Cosmos")

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = p.surfaceOverlay,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.2.dp, p.primary.copy(alpha = 0.52f)),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.86f)
                .testTag("biosphere_universe_dialog")
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (tab == 3) Icons.Rounded.Public else Icons.Rounded.Science,
                        contentDescription = null,
                        tint = if (tab == 3) p.auroraAccent else p.secondary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (tab == 3) "Known Universe Physics Mirror" else "Biosphere & Atomic Evolution",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = p.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${biosphere.phase.shortCode} ${biosphere.phase.label} · ${biosphere.fauna.size} living · a(t)=${"%.3f".format(universe.scaleFactorA)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = p.primary
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_biosphere_dialog_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close Biosphere dialog", tint = p.textMuted)
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Tab bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    tabs.forEachIndexed { idx, title ->
                        val active = tab == idx
                        Surface(
                            color = if (active) p.primary.copy(alpha = 0.24f) else p.surfaceElevated.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (active) p.primary else p.gridLine.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clickable { tab = idx }
                                .testTag("bio_tab_${title.lowercase()}")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (active) p.primary else p.textMuted,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Content area
                Box(modifier = Modifier.weight(1f)) {
                    when (tab) {
                        0 -> FaunaTabContent(biosphere, p)
                        1 -> ChemistryTabContent(biosphere, p)
                        2 -> EvolutionTabContent(biosphere, p)
                        else -> CosmosTabContent(universe, onToggleCosmicMirror, onToggleInfiniteExpansion, onTriggerMacroEvent, p)
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Footer primary action
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onCatalyzePulse,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = p.tertiary,
                            contentColor = p.voidBg
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("biosphere_catalyze_pulse_button")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Catalyze Pulse (UV + Si)", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        border = BorderStroke(1.dp, p.gridLine)
                    ) {
                        Text("Done", color = p.textPrimary, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun FaunaTabContent(
    biosphere: BiosphereState,
    p: com.example.ui.theme.AgentOsPalette
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricTile("SPECIES", "${biosphere.speciesDiscovered}", p.primary, Modifier.weight(1f))
                MetricTile("MUTATIONS", "${biosphere.totalMutations}", p.auroraAccent, Modifier.weight(1f))
                MetricTile("INTERACT", "${biosphere.totalInteractions}", p.secondary, Modifier.weight(1f))
            }
        }
        items(biosphere.fauna, key = { it.entityId }) { f ->
            FaunaCard(f, p)
        }
    }
}

@Composable
private fun FaunaCard(f: FaunaEntity, p: com.example.ui.theme.AgentOsPalette) {
    val hueColor = remember(f.dominantHueDeg) { Color.hsl(f.dominantHueDeg, 0.85f, 0.62f) }
    Surface(
        color = p.surfaceElevated.copy(alpha = 0.62f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, hueColor.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(hueColor)
                )
                Text(
                    text = f.speciesName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = p.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                StatusPill(text = f.tier.shortCode, accent = hueColor)
                StatusPill(text = "G${f.generation}", accent = p.primary)
                StatusPill(text = "M${f.mutations}", accent = p.auroraAccent)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${f.bodyPlan.label} · ${f.chemicalSignature} · ${f.lastEvent}",
                style = MaterialTheme.typography.labelSmall,
                color = p.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { (f.energy / 100f).coerceIn(0f, 1f) },
                color = hueColor,
                trackColor = p.voidDeep,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
            )
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniTrait("MET", f.genome.metabolism, p.secondary, Modifier.weight(1f))
                MiniTrait("SPD", f.genome.speed, p.primary, Modifier.weight(1f))
                MiniTrait("THM", f.genome.thermalTolerance, p.error, Modifier.weight(1f))
                MiniTrait("PHO", f.genome.photosynthesis, p.tertiary, Modifier.weight(1f))
            }
            Spacer(Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniTrait("AGG", f.genome.aggression, p.error, Modifier.weight(1f))
                MiniTrait("SYM", f.genome.symbiosis, p.secondary, Modifier.weight(1f))
                MiniTrait("BIO", f.genome.bioluminescence, p.auroraAccent, Modifier.weight(1f))
                MiniTrait("SNS", f.genome.sensoryRange, p.primary, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ChemistryTabContent(
    biosphere: BiosphereState,
    p: com.example.ui.theme.AgentOsPalette
) {
    val chem = biosphere.chemistry
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MetricTile("TEMP", "${chem.ambientTempK.toInt()}K", p.tertiary, Modifier.weight(1f))
                MetricTile("pH", "%.1f".format(chem.phLevel), p.secondary, Modifier.weight(1f))
                MetricTile("UV", "${(chem.uvFlux * 100).toInt()}%", p.auroraAccent, Modifier.weight(1f))
                MetricTile("CMPLX", "${chem.complexityIndex.toInt()}%", p.primary, Modifier.weight(1f))
            }
        }
        item {
            Text(
                text = "CONSERVED ATOMIC POOL (${chem.totalAtoms} atoms)",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = p.primary
            )
            Spacer(Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                ElementSymbol.entries.take(4).forEach { e ->
                    AtomChip(e.symbol, chem.atoms[e] ?: 0, p.secondary, Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                ElementSymbol.entries.drop(4).forEach { e ->
                    AtomChip(e.symbol, chem.atoms[e] ?: 0, p.auroraAccent, Modifier.weight(1f))
                }
            }
        }
        item {
            Text(
                text = "MOLECULAR CONCENTRATIONS",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = p.tertiary
            )
            Spacer(Modifier.height(4.dp))
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                MoleculeCompound.entries.forEach { m ->
                    val count = chem.molecules[m] ?: 0
                    val maxRef = if (m == MoleculeCompound.H2O) 220f else 80f
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(m.formula, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = p.textPrimary, modifier = Modifier.width(44.dp))
                        LinearProgressIndicator(
                            progress = { (count / maxRef).coerceIn(0f, 1f) },
                            color = if (m in listOf(MoleculeCompound.AA, MoleculeCompound.ATP, MoleculeCompound.RNA)) p.auroraAccent else p.primary,
                            trackColor = p.voidDeep,
                            modifier = Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp))
                        )
                        Text("$count", style = MaterialTheme.typography.labelSmall, color = p.textMuted, modifier = Modifier.width(34.dp))
                    }
                }
            }
        }
        item {
            Text(
                text = "ACTIVE REACTIONS (${biosphere.totalChemicalReactions})",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = p.secondary
            )
        }
        items(chem.recentReactions) { rx ->
            Surface(
                color = p.surfaceElevated.copy(alpha = 0.5f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, p.gridLine.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(rx.equation, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = p.textPrimary, modifier = Modifier.weight(1f))
                        StatusPill(text = rx.category.label, accent = p.primary)
                    }
                    Text("T${rx.tick} · Catalyst: ${rx.catalyst} · ΔH ${"%.1f".format(rx.energyDeltaKJ)} kJ", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                }
            }
        }
    }
}

@Composable
private fun EvolutionTabContent(
    biosphere: BiosphereState,
    p: com.example.ui.theme.AgentOsPalette
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items(biosphere.evolutionLog) { ev ->
            val accent = when (ev.kind) {
                EvolutionEventKind.ABIOGENESIS -> p.tertiary
                EvolutionEventKind.SPECIATION -> p.auroraAccent
                EvolutionEventKind.MUTATION -> p.primary
                EvolutionEventKind.PREDATION -> p.error
                EvolutionEventKind.SYMBIOSIS -> p.secondary
                EvolutionEventKind.RECYCLING -> p.textMuted
                EvolutionEventKind.CHEMISTRY -> p.primary
            }
            Surface(
                color = p.surfaceElevated.copy(alpha = 0.52f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(9.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusPill(text = ev.kind.label, accent = accent)
                        Text(ev.speciesName, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = p.textPrimary, modifier = Modifier.weight(1f))
                        Text("T${ev.tick}", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(ev.summary, style = MaterialTheme.typography.bodySmall, color = p.textPrimary.copy(alpha = 0.9f))
                    Text(ev.atomicNote, style = MaterialTheme.typography.labelSmall, color = accent)
                }
            }
        }
    }
}

@Composable
private fun CosmosTabContent(
    universe: KnownUniverseState,
    onToggleCosmicMirror: () -> Unit,
    onToggleInfiniteExpansion: () -> Unit,
    onTriggerMacroEvent: () -> Unit,
    p: com.example.ui.theme.AgentOsPalette
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Surface(
                color = p.surfaceElevated.copy(alpha = 0.65f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, p.auroraAccent.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(universe.cosmicAddress, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = p.auroraAccent)
                    Spacer(Modifier.height(2.dp))
                    Text(universe.lastPhysicsEvent, style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                }
            }
        }
        universe.activeMacroEvent?.let { ev ->
            item {
                Surface(
                    color = p.tertiary.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.2.dp, p.tertiary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPill(text = ev.type.shortCode, accent = p.tertiary, showDot = true)
                            Text(ev.headline, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = p.textPrimary, modifier = Modifier.weight(1f))
                            Text("${ev.ticksRemaining}T left", style = MaterialTheme.typography.labelSmall, color = p.tertiary)
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(ev.physicsImpact, style = MaterialTheme.typography.labelSmall, color = p.textPrimary.copy(alpha = 0.88f))
                    }
                }
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MetricTile("SCALE a(t)", "%.4f".format(universe.scaleFactorA), p.primary, Modifier.weight(1f))
                MetricTile("REDSHIFT z", "%.4f".format(universe.meanAgentRedshiftZ), p.tertiary, Modifier.weight(1f))
                MetricTile("HORIZON R_H", "%.1f".format(universe.observableHorizonUnits), p.auroraAccent, Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MetricTile("H(a)", "%.1f".format(universe.hubbleParameterNow), p.secondary, Modifier.weight(1f))
                MetricTile("q₀ ACCEL", "%.3f".format(universe.decelerationQ0), p.auroraAccent, Modifier.weight(1f))
                MetricTile("AGE Gyr", "%.4f".format(universe.cosmicAgeGyr), p.primary, Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MetricTile("DIPOLE", if (universe.magneticDipolePolarity >= 0) "N→S (+1)" else "S→N (-1)", p.secondary, Modifier.weight(1f))
                MetricTile("SHIELD", "${universe.geomagneticShieldPct.toInt()}%", p.primary, Modifier.weight(1f))
                MetricTile("GW STRAIN", "%.2f".format(universe.gravitationalStrain), p.auroraAccent, Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MetricTile("SOL W/m²", "${universe.solarIrradianceWm2.toInt()}", p.tertiary, Modifier.weight(1f))
                MetricTile("GRAVITY g", "%.2f".format(universe.surfaceGravityMs2), p.secondary, Modifier.weight(1f))
                MetricTile("WIEN λ nm", "${universe.planckPeakNm.toInt()}", p.primary, Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = onToggleCosmicMirror,
                    border = BorderStroke(1.dp, if (universe.mirrorPhysicsActive) p.primary else p.gridLine),
                    modifier = Modifier.weight(1f).testTag("toggle_cosmic_mirror_btn")
                ) {
                    Text(
                        if (universe.mirrorPhysicsActive) "Sky · ON" else "Sky · OFF",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (universe.mirrorPhysicsActive) p.primary else p.textMuted
                    )
                }
                OutlinedButton(
                    onClick = onToggleInfiniteExpansion,
                    border = BorderStroke(1.dp, if (universe.infiniteExpansionActive) p.auroraAccent else p.gridLine),
                    modifier = Modifier.weight(1f).testTag("toggle_infinite_expansion_btn")
                ) {
                    Text(
                        if (universe.infiniteExpansionActive) "Expand ∞" else "Paused",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (universe.infiniteExpansionActive) p.auroraAccent else p.textMuted
                    )
                }
                Button(
                    onClick = onTriggerMacroEvent,
                    colors = ButtonDefaults.buttonColors(containerColor = p.auroraAccent, contentColor = p.voidBg),
                    modifier = Modifier.weight(1.1f).testTag("trigger_cosmic_event_btn")
                ) {
                    Text("Fire Event", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                }
            }
        }
        item {
            Text("4 FUNDAMENTAL FORCES (Mirrored)", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = p.primary)
            Spacer(Modifier.height(4.dp))
            Text("Strong: 1.000 · EM (α): ${"%.5f".format(universe.forces.electromagnetic)} · Weak: ${"%.5f".format(universe.forces.weakNuclear)} · Gravity: ${"%.3f".format(universe.forces.gravityNorm)}g", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
            Spacer(Modifier.height(4.dp))
            Text("Λ Dark Energy: ${"%.3f".format(universe.darkEnergyOmegaLambda)} · Ωₘ Matter: ${universe.matterOmegaM} · CMB: ${universe.ambientCmbK} K · σT⁴: ${universe.stefanBoltzmannWm2.toInt()} W/m²", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
            Spacer(Modifier.height(4.dp))
            Text("Mean Hubble Agent Recession: ${"%.4f".format(universe.meanAgentRecession)} u/tick · S=kB·lnΩ: ${"%.2f".format(universe.boltzmannEntropyJK)}", style = MaterialTheme.typography.labelSmall, color = p.secondary)
        }
        if (universe.macroEventHistory.isNotEmpty()) {
            item {
                Text("COSMIC MACRO-EVENT LOG (${universe.macroEventHistory.size})", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = p.tertiary)
            }
            items(universe.macroEventHistory) { ev ->
                Surface(
                    color = p.surfaceElevated.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, p.gridLine.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPill(text = ev.type.shortCode, accent = p.auroraAccent)
                            Text(ev.headline, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = p.textPrimary, modifier = Modifier.weight(1f))
                            Text("T${ev.startTick}", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                        }
                        Text(ev.physicsImpact, style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricTile(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    val p = AgentOsTheme.palette
    Surface(
        color = p.surfaceElevated.copy(alpha = 0.58f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.42f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = p.textMuted, maxLines = 1)
            Text(value, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = accent, maxLines = 1)
        }
    }
}

@Composable
private fun AtomChip(symbol: String, count: Int, accent: Color, modifier: Modifier = Modifier) {
    val p = AgentOsTheme.palette
    Surface(
        color = accent.copy(alpha = 0.14f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.48f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(symbol, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = accent)
            Text("$count", style = MaterialTheme.typography.labelSmall, color = p.textPrimary)
        }
    }
}

@Composable
private fun MiniTrait(label: String, value: Float, color: Color, modifier: Modifier = Modifier) {
    val p = AgentOsTheme.palette
    Column(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = p.textMuted)
        LinearProgressIndicator(
            progress = { value.coerceIn(0f, 1f) },
            color = color,
            trackColor = p.voidDeep,
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
        )
    }
}

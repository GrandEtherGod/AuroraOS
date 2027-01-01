package com.example.ui.components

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.KnownUniverseState
import com.example.ui.theme.AgentOsTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Combined frosted-glass studio dialog for:
 *  - Tab 0: Bioluminescent Color Grading Presets & Neon Reactive Particle Filters
 *  - Tab 1: Real-Time Quantum Field Tuning (Expansion Rate, Dark Energy Λ, Gravity G, Coupling α)
 */
@Composable
fun QuantumFilterTuningDialog(
    initialTab: Int = 0,
    filterConfig: BioluminescentFilterConfig,
    universe: KnownUniverseState,
    onUpdateFilter: (BioluminescentFilterConfig) -> Unit,
    onUpdateQuantumField: (
        expansionRateMultiplier: Float,
        darkEnergyOmegaLambda: Float,
        gravitationalConstantScale: Float,
        quantumCouplingAlphaScale: Float
    ) -> Unit,
    onToggleInfiniteExpansion: () -> Unit,
    onResetQuantumDefaults: () -> Unit,
    onDismiss: () -> Unit
) {
    val p = AgentOsTheme.palette
    var tab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
    val activeAccent = if (tab == 0) filterConfig.preset.primaryTint else p.auroraAccent

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        HudPanel(
            backgroundColor = p.surfaceOverlay.copy(alpha = 0.96f),
            borderColor = activeAccent.copy(alpha = 0.80f),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 18.dp)
                .heightIn(max = 700.dp)
                .testTag("quantum_filter_tuning_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(activeAccent.copy(alpha = 0.18f))
                                .border(1.dp, activeAccent.copy(alpha = 0.72f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (tab == 0) Icons.Rounded.Palette else Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = activeAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column {
                            Text(
                                text = if (tab == 0) "Bioluminescent Color Lab" else "Quantum Field Tuning",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = p.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (tab == 0) {
                                    "Live grading presets & neon reactive particle filters"
                                } else {
                                    "Modify spatial expansion & gravitational constants live"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = activeAccent
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_quantum_filter_dialog")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close tuning panel", tint = p.textMuted)
                    }
                }

                // Dual-tab selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TabPillButton(
                        label = "BIO GRADE",
                        selected = tab == 0,
                        accent = filterConfig.preset.primaryTint,
                        onClick = { tab = 0 },
                        modifier = Modifier.weight(1f).testTag("tuning_tab_grade")
                    )
                    TabPillButton(
                        label = "Q-FIELD CONSTANTS",
                        selected = tab == 1,
                        accent = p.auroraAccent,
                        onClick = { tab = 1 },
                        modifier = Modifier.weight(1f).testTag("tuning_tab_qfield")
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (tab == 0) {
                        BioGradeTabContent(
                            config = filterConfig,
                            onUpdate = onUpdateFilter
                        )
                    } else {
                        QuantumFieldTabContent(
                            universe = universe,
                            onUpdateQuantumField = onUpdateQuantumField,
                            onToggleInfiniteExpansion = onToggleInfiniteExpansion,
                            onResetDefaults = onResetQuantumDefaults
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TabPillButton(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = AgentOsTheme.palette
    Surface(
        color = if (selected) accent.copy(alpha = 0.22f) else p.surfaceElevated.copy(alpha = 0.55f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (selected) accent else p.gridLine.copy(alpha = 0.5f)),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (selected) accent else p.textMuted
            )
        }
    }
}

@Composable
private fun BioGradeTabContent(
    config: BioluminescentFilterConfig,
    onUpdate: (BioluminescentFilterConfig) -> Unit
) {
    val p = AgentOsTheme.palette

    // Preset live preview banner
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(
                        config.preset.shadowVignette,
                        config.preset.primaryTint.copy(alpha = 0.45f + config.gradeStrength * 0.3f),
                        config.preset.secondaryTint.copy(alpha = 0.48f),
                        config.preset.highlightPeak.copy(alpha = 0.42f * config.neonGlowBoost + 0.16f)
                    )
                )
            )
            .border(1.dp, config.preset.primaryTint.copy(alpha = 0.72f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = config.preset.label.uppercase(),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color.White
                )
                Text(
                    text = "Filter: ${config.particleFilter.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
            StatusPill(
                text = "${(config.gradeStrength * 100f).roundToInt()}% GRADE",
                accent = config.preset.highlightPeak
            )
        }
    }

    Text(
        text = "COLOR GRADING PRESETS",
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = p.textMuted
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        BioluminescentGradePreset.entries.forEach { preset ->
            val selected = preset == config.preset
            Surface(
                color = if (selected) preset.primaryTint.copy(alpha = 0.22f) else p.surfaceElevated.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) preset.primaryTint else p.gridLine.copy(alpha = 0.48f)),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onUpdate(config.copy(preset = preset)) }
                    .testTag("grade_preset_${preset.name.lowercase()}")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(listOf(preset.primaryTint, preset.secondaryTint))
                            )
                            .border(1.dp, Color.White.copy(alpha = 0.65f), CircleShape)
                    )
                    Text(
                        text = preset.shortCode,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (selected) preset.primaryTint else p.textSecondary
                    )
                }
            }
        }
    }

    Text(
        text = "NEON REACTIVE PARTICLE FILTERS",
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = p.textMuted
    )
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        NeonParticleFilter.entries.forEach { filter ->
            val selected = filter == config.particleFilter
            Surface(
                color = if (selected) config.preset.secondaryTint.copy(alpha = 0.20f) else p.surfaceElevated.copy(alpha = 0.45f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, if (selected) config.preset.secondaryTint else p.gridLine.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onUpdate(config.copy(particleFilter = filter)) }
                    .testTag("particle_filter_${filter.name.lowercase()}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = filter.label,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (selected) config.preset.secondaryTint else p.textPrimary
                        )
                        Text(
                            text = filter.description,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = p.textMuted
                        )
                    }
                    StatusPill(
                        text = filter.shortCode,
                        accent = if (selected) config.preset.secondaryTint else p.textMuted
                    )
                }
            }
        }
    }

    HudInnerWell(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            TuneSliderRow("Color Grade Intensity", config.gradeStrength, 0f..1f, "${(config.gradeStrength * 100f).roundToInt()}%", config.preset.primaryTint) {
                onUpdate(config.copy(gradeStrength = it))
            }
            TuneSliderRow("Neon Particle Glow", config.neonGlowBoost, 0f..1f, "${(config.neonGlowBoost * 100f).roundToInt()}%", config.preset.secondaryTint) {
                onUpdate(config.copy(neonGlowBoost = it))
            }
            TuneSliderRow("Tick Reactivity Gain", config.tickReactivity, 0f..1f, "${(config.tickReactivity * 100f).roundToInt()}%", config.preset.highlightPeak) {
                onUpdate(config.copy(tickReactivity = it))
            }
            TuneSliderRow(
                label = "Particle Density",
                value = config.particleDensity,
                range = 0.25f..2.25f,
                valueLabel = "${"%.2f".format(config.particleDensity)}×",
                accent = config.preset.primaryTint,
                testTag = "particle_density_slider"
            ) {
                onUpdate(config.copy(particleDensity = it))
            }
            TuneSliderRow(
                label = "Particle Turbulence",
                value = config.particleTurbulence,
                range = 0.0f..2.0f,
                valueLabel = "${(config.particleTurbulence * 100f).roundToInt()}%",
                accent = config.preset.secondaryTint,
                testTag = "particle_turbulence_slider"
            ) {
                onUpdate(config.copy(particleTurbulence = it))
            }
        }
    }

    OutlinedButton(
        onClick = { onUpdate(BioluminescentFilterConfig()) },
        border = BorderStroke(1.dp, p.gridLine),
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = p.primary, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text("Reset to Default Aurora Grade", style = MaterialTheme.typography.labelSmall, color = p.primary)
    }
}

@Composable
private fun QuantumFieldTabContent(
    universe: KnownUniverseState,
    onUpdateQuantumField: (Float, Float, Float, Float) -> Unit,
    onToggleInfiniteExpansion: () -> Unit,
    onResetDefaults: () -> Unit
) {
    val p = AgentOsTheme.palette

    // Live SI constants readout grid
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        FieldReadoutBox("H(a)", "${"%.0f".format(universe.hubbleParameterNow)}", "km/s/Mpc", p.auroraAccent, Modifier.weight(1f))
        FieldReadoutBox("g", "${"%.2f".format(universe.surfaceGravityMs2)}", "m/s²", p.primary, Modifier.weight(1f))
        FieldReadoutBox("v_esc", "${"%.1f".format(universe.escapeVelocityKms)}", "km/s", p.secondary, Modifier.weight(1f))
        FieldReadoutBox("q₀", "${"%.2f".format(universe.decelerationQ0)}", "accel", p.tertiary, Modifier.weight(1f))
    }

    // Real-time FLRW Scale Factor a(t) & Gravitational Well Potential Curve Preview
    QuantumMetricPreviewCanvas(
        expansionRate = universe.expansionRateMultiplier,
        omegaLambda = universe.darkEnergyOmegaLambda,
        gScale = universe.gravitationalConstantScale,
        alphaScale = universe.quantumCouplingAlphaScale,
        modifier = Modifier
            .fillMaxWidth()
            .height(94.dp)
    )

    // Infinite Expansion Switch
    HudInnerWell(borderColor = p.auroraAccent.copy(alpha = 0.48f), modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "FLRW Infinite Expansion ∞",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = p.textPrimary
                )
                Text(
                    text = "a(t)=${"%.3f".format(universe.scaleFactorA)} · R_H=${"%.1f".format(universe.observableHorizonUnits)}u · z=${"%.3f".format(universe.meanAgentRedshiftZ)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = p.textMuted
                )
            }
            Switch(
                checked = universe.infiniteExpansionActive,
                onCheckedChange = { onToggleInfiniteExpansion() },
                colors = SwitchDefaults.colors(
                    checkedTrackColor = p.auroraAccent,
                    checkedThumbColor = p.voidDeep
                )
            )
        }
    }

    // Sliders
    HudInnerWell(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            TuneSliderRow(
                label = "Spatial Expansion Rate (H₀×)",
                value = universe.expansionRateMultiplier,
                range = 0.0f..4.0f,
                valueLabel = "${"%.2f".format(universe.expansionRateMultiplier)}×",
                accent = p.auroraAccent
            ) { v ->
                onUpdateQuantumField(v, universe.darkEnergyOmegaLambda, universe.gravitationalConstantScale, universe.quantumCouplingAlphaScale)
            }
            TuneSliderRow(
                label = "Dark Energy Density (ΩΛ)",
                value = universe.darkEnergyOmegaLambda,
                range = 0.10f..1.40f,
                valueLabel = "%.3f".format(universe.darkEnergyOmegaLambda),
                accent = p.tertiary
            ) { v ->
                onUpdateQuantumField(universe.expansionRateMultiplier, v, universe.gravitationalConstantScale, universe.quantumCouplingAlphaScale)
            }
            TuneSliderRow(
                label = "Gravitational Constant (G×)",
                value = universe.gravitationalConstantScale,
                range = 0.25f..3.00f,
                valueLabel = "${"%.2f".format(universe.gravitationalConstantScale)}×",
                accent = p.primary
            ) { v ->
                onUpdateQuantumField(universe.expansionRateMultiplier, universe.darkEnergyOmegaLambda, v, universe.quantumCouplingAlphaScale)
            }
            TuneSliderRow(
                label = "Fine-Structure / Weak (α×)",
                value = universe.quantumCouplingAlphaScale,
                range = 0.50f..2.00f,
                valueLabel = "${"%.2f".format(universe.quantumCouplingAlphaScale)}×",
                accent = p.secondary
            ) { v ->
                onUpdateQuantumField(universe.expansionRateMultiplier, universe.darkEnergyOmegaLambda, universe.gravitationalConstantScale, v)
            }
        }
    }

    Button(
        onClick = onResetDefaults,
        colors = ButtonDefaults.buttonColors(
            containerColor = p.auroraAccent,
            contentColor = p.voidDeep
        ),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("reset_quantum_constants_button")
    ) {
        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text("Restore Planck SI Constants (1.0×)", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
    }
}

@Composable
private fun TuneSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    accent: Color,
    testTag: String? = null,
    onValueChange: (Float) -> Unit
) {
    val p = AgentOsTheme.palette
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = p.textSecondary)
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = accent
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = p.surfaceElevated
            ),
            modifier = Modifier
                .height(32.dp)
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
        )
    }
}

@Composable
private fun FieldReadoutBox(
    label: String,
    value: String,
    unit: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val p = AgentOsTheme.palette
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(p.voidDeep.copy(alpha = 0.78f))
            .border(1.dp, p.gridLine.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
            .padding(vertical = 6.dp, horizontal = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp), color = p.textMuted)
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
            color = accent
        )
        Text(text = unit, style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp), color = p.textDim)
    }
}

@Composable
private fun QuantumMetricPreviewCanvas(
    expansionRate: Float,
    omegaLambda: Float,
    gScale: Float,
    alphaScale: Float,
    modifier: Modifier = Modifier
) {
    val p = AgentOsTheme.palette
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(p.voidDeep.copy(alpha = 0.90f))
            .border(1.dp, p.gridLine.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "FLRW a(t) EXPANSION (AURORA) · GRAVITY WELL Φ(r) (CYAN)",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.2.sp, fontWeight = FontWeight.Bold),
                color = p.textMuted
            )
            Text(
                text = "α=${"%.1f".format(alphaScale)}×",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontFamily = JetBrainsMonoFontFamily),
                color = p.secondary
            )
        }
        Spacer(Modifier.height(3.dp))
        Canvas(modifier = Modifier.fillMaxWidth().weight(1f)) {
            val w = size.width
            val h = size.height
            val expPath = Path()
            val wellPath = Path()
            val steps = 32
            for (i in 0..steps) {
                val t = i / steps.toFloat()
                val x = t * w
                // Projected FLRW accelerating curve a(t)
                val aVal = (1f + t * t * expansionRate * sqrt(omegaLambda.coerceAtLeast(0.1f)) * 0.42f).coerceIn(1f, 3.6f)
                val ey = h - ((aVal - 1f) / 2.6f) * (h * 0.86f) - 4f

                // Spacetime gravity well Φ = -GM/r dip at center
                val r = kotlin.math.abs(t - 0.5f) * 2.0f + 0.22f
                val depth = ((gScale * 0.36f) / r.toDouble().pow(0.85)).toFloat().coerceIn(0f, 1.3f)
                val wy = 10f + (depth / 1.3f) * (h - 16f)

                if (i == 0) {
                    expPath.moveTo(x, ey)
                    wellPath.moveTo(x, wy)
                } else {
                    expPath.lineTo(x, ey)
                    wellPath.lineTo(x, wy)
                }
            }
            drawPath(expPath, color = p.auroraAccent, style = Stroke(width = 2.4f, cap = StrokeCap.Round))
            drawPath(wellPath, color = p.primary.copy(alpha = 0.88f), style = Stroke(width = 2.0f, cap = StrokeCap.Round))
        }
    }
}

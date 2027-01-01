package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Architecture
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.audio.VoiceReadoutState
import com.example.model.AppDestination
import com.example.model.VocabularyFirewall
import com.example.ui.screens.BlueprintExplorerScreen
import com.example.ui.screens.EcosystemReplayScreen
import com.example.ui.screens.EvolutionBridgeScreen
import com.example.ui.screens.LedgerProofScreen
import com.example.ui.screens.WorldDeckScreen
import com.example.ui.theme.AgentOsTheme
import com.example.ui.theme.BioEmerald
import com.example.ui.theme.CyanSignal
import com.example.ui.theme.GridLine
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.VioletCouncil
import com.example.viewmodel.AgentOsViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Step 1: Configure Firebase App Check with launch intent before any UI or ViewModels.
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            AgentOsTheme {
                AgentOsApp()
            }
        }
    }
}

private fun navIcon(dest: AppDestination, selected: Boolean): ImageVector = when (dest) {
    AppDestination.WORLD -> if (selected) Icons.Filled.Public else Icons.Outlined.Public
    AppDestination.LEDGER -> if (selected) Icons.Filled.FactCheck else Icons.Outlined.FactCheck
    AppDestination.EVOLUTION -> if (selected) Icons.Filled.Science else Icons.Outlined.Science
    AppDestination.ECONOMY -> if (selected) Icons.Filled.AccountBalance else Icons.Outlined.AccountBalance
    AppDestination.BLUEPRINT -> if (selected) Icons.Filled.Architecture else Icons.Outlined.Architecture
}

@Composable
fun AgentOsApp(vm: AgentOsViewModel = viewModel()) {
    val uiState by vm.uiState.collectAsStateWithLifecycle()
    val snapshots by vm.savedSnapshots.collectAsStateWithLifecycle()
    val claims by vm.claimsLedger.collectAsStateWithLifecycle()
    val chronicles by vm.bridgeChronicles.collectAsStateWithLifecycle()
    val voiceState by vm.voiceState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.statusBanner) {
        val msg = uiState.statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            vm.dismissBanner()
        }
    }

    if (uiState.selectedDestination != AppDestination.WORLD) {
        BackHandler {
            vm.selectDestination(AppDestination.WORLD)
        }
    }

    val clean = uiState.isCleanBuyerFace

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = ObsidianVoid,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                GlobalModeHeaderBar(
                    cleanBuyerFace = clean,
                    observerOnlyMode = uiState.observerOnlyMode,
                    voiceState = voiceState,
                    onSelectBuyerFace = vm::setCleanBuyerFace,
                    onToggleObserverMode = vm::toggleObserverOnlyMode,
                    onToggleAudio = vm::toggleHeaderAudioReadout
                )
            },
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = ObsidianElevated,
                        contentColor = TextPrimary,
                        actionColor = CyanSignal
                    )
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = ObsidianSurface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        AppDestination.entries.forEach { dest ->
                            val selected = uiState.selectedDestination == dest
                            val lbl = VocabularyFirewall.navLabel(dest, clean)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { vm.selectDestination(dest) },
                                icon = {
                                    Icon(
                                        imageVector = navIcon(dest, selected),
                                        contentDescription = lbl
                                    )
                                },
                                label = {
                                    Text(
                                        text = lbl,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = CyanSignal,
                                    selectedTextColor = CyanSignal,
                                    indicatorColor = CyanSignal.copy(alpha = 0.16f),
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                ),
                                modifier = Modifier.testTag("nav_${dest.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = ObsidianSurface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        AppDestination.entries.forEach { dest ->
                            val selected = uiState.selectedDestination == dest
                            val lbl = VocabularyFirewall.navLabel(dest, clean)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { vm.selectDestination(dest) },
                                icon = {
                                    Icon(
                                        imageVector = navIcon(dest, selected),
                                        contentDescription = lbl
                                    )
                                },
                                label = {
                                    Text(
                                        text = lbl,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = CyanSignal,
                                    selectedTextColor = CyanSignal,
                                    indicatorColor = CyanSignal.copy(alpha = 0.16f),
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                ),
                                modifier = Modifier.testTag("rail_${dest.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (uiState.selectedDestination) {
                        AppDestination.WORLD -> WorldDeckScreen(
                            uiState = uiState,
                            onSelect = vm::selectEntity,
                            onTogglePause = vm::togglePause,
                            onCycleSpeed = vm::cycleSpeed,
                            onAskGemini = vm::triggerGeminiThink,
                            onSaveSnapshot = { vm.saveManualSnapshot() },
                            onToggleLifecycle = vm::setAgentLifecycle,
                            onExitReplay = vm::exitReplay,
                            onRestoreReplay = vm::restoreFromReplay,
                            onToggleKillSwitch = vm::toggleKillSwitch,
                            onDismissRefusal = vm::dismissRefusalAlert,
                            onJumpToLedger = { vm.selectDestination(AppDestination.LEDGER) },
                            onSelectCognitionFilter = vm::setCognitionAgentFilter,
                            onClearCognitionTraces = vm::clearCognitionTraces,
                            onSpeakText = vm::speakText,
                            claims = claims
                        )
                        AppDestination.LEDGER -> LedgerProofScreen(
                            uiState = uiState,
                            claims = claims,
                            onGenerateBundle = vm::generateProofBundle,
                            onSimulateTamper = vm::simulateTamperOnBundle,
                            onRunOneClickTamperTest = vm::runOneClickTamperTest,
                            onVerifyBundle = vm::verifyActiveProofBundle,
                            onProposeAmendment = vm::proposeAmendmentVote,
                            onSpeakText = vm::speakText,
                            onCopied = vm::showMessage
                        )
                        AppDestination.EVOLUTION -> EvolutionBridgeScreen(
                            uiState = uiState,
                            claims = claims,
                            chronicles = chronicles,
                            onTriggerEpoch = vm::triggerEvolutionEpoch,
                            onGenerateLocalChronicle = vm::generateLocalChronicle,
                            onGenerateAiChronicle = vm::generateAiChronicle,
                            onSpeakText = vm::speakText,
                            onSelectCognitionFilter = vm::setCognitionAgentFilter,
                            onClearCognitionTraces = vm::clearCognitionTraces,
                            onTriggerGemini = vm::triggerGeminiThink
                        )
                        AppDestination.ECONOMY -> EcosystemReplayScreen(
                            uiState = uiState,
                            snapshots = snapshots,
                            claims = claims,
                            onUpdateRule = vm::updateRuleCoefficient,
                            onToggleRule = vm::toggleRuleEnabled,
                            onSaveSnapshot = { vm.saveManualSnapshot() },
                            onToggleAutoCheckpoint = vm::toggleAutoCheckpoint,
                            onPreviewSnapshot = vm::previewSnapshot,
                            onRestoreReplay = vm::restoreFromReplay,
                            onExitReplay = vm::exitReplay,
                            onDeleteSnapshot = vm::deleteSnapshot,
                            onResetWorld = vm::resetWorld,
                            onMaintainNode = vm::maintainNode,
                            onToggleObserverMode = vm::toggleObserverOnlyMode,
                            onPoolToAgent = vm::reallocatePoolToAgent,
                            onAgentToAgent = vm::reallocateAgentToAgent,
                            onAdjustEscrow = vm::adjustReproductionEscrow
                        )
                        AppDestination.BLUEPRINT -> BlueprintExplorerScreen(
                            uiState = uiState,
                            onSelectSection = vm::setBlueprintSection,
                            onToggleSpecialist = vm::toggleSpecialistActivation,
                            onCopied = vm::showMessage
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GlobalModeHeaderBar(
    cleanBuyerFace: Boolean,
    observerOnlyMode: Boolean,
    voiceState: VoiceReadoutState,
    onSelectBuyerFace: (Boolean) -> Unit,
    onToggleObserverMode: () -> Unit,
    onToggleAudio: () -> Unit
) {
    val activeAccent by animateColorAsState(
        targetValue = if (cleanBuyerFace) CyanSignal else VioletCouncil,
        animationSpec = tween(220),
        label = "mode_accent"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianSurface)
    ) {
        // Prominent Full-Width Dual-Vocabulary Mode Switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 4.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(ObsidianVoid)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ModeSegmentButton(
                label = "Aurora Dawn Internal Mode",
                icon = Icons.Rounded.AutoAwesome,
                selected = !cleanBuyerFace,
                accent = VioletCouncil,
                onClick = { onSelectBuyerFace(false) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("mode_toggle_aurora_internal")
            )
            ModeSegmentButton(
                label = "Clean Enterprise Buyer Face",
                icon = Icons.Rounded.VerifiedUser,
                selected = cleanBuyerFace,
                accent = CyanSignal,
                onClick = { onSelectBuyerFace(true) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("mode_toggle_clean_buyer_face")
            )
        }

        // Secondary Posture & Audio Utility Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = if (observerOnlyMode) SolarAmber.copy(alpha = 0.16f) else BioEmerald.copy(alpha = 0.14f),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(
                    1.dp,
                    if (observerOnlyMode) SolarAmber.copy(alpha = 0.65f) else BioEmerald.copy(alpha = 0.55f)
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onToggleObserverMode)
                    .testTag("toggle_observer_mode")
            ) {
                Text(
                    text = if (observerOnlyMode) "OBSERVER (C10)" else "SANDBOX",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    ),
                    color = if (observerOnlyMode) SolarAmber else BioEmerald,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = VocabularyFirewall.appBrandTitle(cleanBuyerFace),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = activeAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (cleanBuyerFace) "Firewall active · symbolic terms stripped" else "Full internal strata & 72-pool unlocked",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            val isSpeaking = voiceState is VoiceReadoutState.Speaking
            IconButton(
                onClick = onToggleAudio,
                modifier = Modifier.testTag("header_audio_readout_button")
            ) {
                Icon(
                    imageVector = if (isSpeaking) Icons.Rounded.Stop else Icons.Rounded.VolumeUp,
                    contentDescription = if (isSpeaking) "Stop spoken readout" else "Speak latest status and chronicle",
                    tint = if (isSpeaking) SolarAmber else CyanSignal,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        HorizontalDivider(color = activeAccent.copy(alpha = 0.35f))
    }
}

@Composable
private fun ModeSegmentButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    accent: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) accent.copy(alpha = 0.22f) else androidx.compose.ui.graphics.Color.Transparent,
        animationSpec = tween(200),
        label = "seg_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) accent else TextMuted,
        animationSpec = tween(200),
        label = "seg_fg"
    )
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(9.dp),
        border = if (selected) BorderStroke(1.dp, accent.copy(alpha = 0.72f)) else null,
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(9.dp))
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 11.sp,
                    lineHeight = 13.sp
                ),
                color = contentColor,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

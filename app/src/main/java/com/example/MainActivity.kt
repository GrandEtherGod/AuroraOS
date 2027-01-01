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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.audio.VoiceReadoutState
import com.example.auth.authStateFlow
import com.example.auth.signOutUser
import com.example.cloud.CloudSyncRepository
import com.example.cloud.CloudSyncStatus
import com.example.model.AppDestination
import com.example.model.VocabularyFirewall
import com.example.ui.components.AuroraAtmosphericBackground
import com.example.ui.components.CloudAccountSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BlueprintExplorerScreen
import com.example.ui.screens.EcosystemReplayScreen
import com.example.ui.screens.EvolutionBridgeScreen
import com.example.ui.screens.LedgerProofScreen
import com.example.ui.screens.WorldDeckScreen
import com.example.ui.theme.AgentOsTheme
import com.example.viewmodel.AgentOsViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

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
                AgentOsRootGate()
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
fun AgentOsRootGate() {
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = auth.currentUser)

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { /* AuthStateListener updates currentUser reactively */ })
    } else {
        key(user.uid) {
            val vm: AgentOsViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        AgentOsViewModel(
                            application = app,
                            currentUserId = user.uid,
                            userEmail = user.email,
                            userDisplayName = user.displayName,
                            cloudRepository = CloudSyncRepository(db, auth)
                        )
                    }
                }
            )
            AgentOsApp(vm = vm)
        }
    }
}

@Composable
fun AgentOsApp(vm: AgentOsViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val uiState by vm.uiState.collectAsStateWithLifecycle()
    val snapshots by vm.savedSnapshots.collectAsStateWithLifecycle()
    val claims by vm.claimsLedger.collectAsStateWithLifecycle()
    val chronicles by vm.bridgeChronicles.collectAsStateWithLifecycle()
    val voiceState by vm.voiceState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showCloudSheet by remember { mutableStateOf(false) }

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

    AgentOsTheme(isCleanBuyerFace = clean) {
        val p = AgentOsTheme.palette
        AuroraAtmosphericBackground {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp

                Scaffold(
                    containerColor = ComposeColor.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    topBar = {
                        GlobalModeHeaderBar(
                            cleanBuyerFace = clean,
                            observerOnlyMode = uiState.observerOnlyMode,
                            voiceState = voiceState,
                            cloudSyncStatus = uiState.cloudSync.status,
                            onSelectBuyerFace = vm::setCleanBuyerFace,
                            onToggleObserverMode = vm::toggleObserverOnlyMode,
                            onToggleAudio = vm::toggleHeaderAudioReadout,
                            onOpenCloudAccount = { showCloudSheet = true }
                        )
                    },
                    snackbarHost = {
                        SnackbarHost(hostState = snackbarHostState) { data ->
                            Snackbar(
                                snackbarData = data,
                                containerColor = p.surfaceOverlay,
                                contentColor = p.textPrimary,
                                actionColor = p.primary
                            )
                        }
                    },
                    bottomBar = {
                        if (!useRail) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(p.surfaceChrome)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(
                                                    ComposeColor.Transparent,
                                                    p.borderSpecStart,
                                                    p.borderSpecEnd,
                                                    ComposeColor.Transparent
                                                )
                                            )
                                        )
                                )
                                NavigationBar(
                                    containerColor = ComposeColor.Transparent,
                                    tonalElevation = 0.dp,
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
                                                selectedIconColor = p.primary,
                                                selectedTextColor = p.primary,
                                                indicatorColor = p.primary.copy(alpha = 0.18f),
                                                unselectedIconColor = p.textMuted,
                                                unselectedTextColor = p.textMuted
                                            ),
                                            modifier = Modifier.testTag("nav_${dest.name.lowercase()}")
                                        )
                                    }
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
                            Row(modifier = Modifier.fillMaxHeight()) {
                                NavigationRail(
                                    containerColor = p.surfaceChrome,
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
                                    selectedIconColor = p.primary,
                                    selectedTextColor = p.primary,
                                    indicatorColor = p.primary.copy(alpha = 0.18f),
                                    unselectedIconColor = p.textMuted,
                                    unselectedTextColor = p.textMuted
                                ),
                                modifier = Modifier.testTag("rail_${dest.name.lowercase()}")
                            )
                        }
                    }
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .fillMaxHeight()
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(p.borderSpecStart, p.gridLine.copy(alpha = 0.4f), p.borderSpecEnd)
                                            )
                                        )
                                )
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
                            onToggleAiAutonomy = vm::toggleAiAutonomy,
                            onCopied = vm::showMessage,
                            onCatalyzePulse = vm::triggerBiospherePulse,
                            onToggleCosmicMirror = vm::toggleCosmicMirror,
                            onToggleInfiniteExpansion = vm::toggleInfiniteExpansion,
                            onTriggerMacroEvent = vm::triggerCosmicMacroEvent,
                            snapshots = snapshots,
                            onPreviewSnapshot = vm::previewSnapshot,
                            onReinjectCausalityLoop = vm::reinjectCausalityLoop,
                            onMeasureWormhole = vm::toggleWormholeMeasurement,
                            onInjectWormholePulse = vm::injectNonLocalWormholePulse,
                            onUpdateQuantumField = vm::updateQuantumFieldTuning,
                            onResetQuantumDefaults = vm::resetQuantumFieldDefaults,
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
                            onToggleAiAutonomy = vm::toggleAiAutonomy,
                            onSpawnAgent = vm::spawnAgent,
                            onSetAgentLifecycle = vm::setAgentLifecycle,
                            onSetAgentRole = vm::setAgentRole,
                            onToggleAgentCapability = vm::toggleAgentCapability,
                            onAddBinding = vm::addProtocolBinding,
                            onUpdateBinding = vm::updateProtocolBinding,
                            onDeleteBinding = vm::deleteProtocolBinding,
                            onFireBinding = vm::fireProtocolBinding,
                            onTriggerGeminiForAgent = vm::triggerGeminiThink,
                            onCopied = vm::showMessage
                        )
                    }
                }
            }
        }
        if (showCloudSheet) {
            CloudAccountSheet(
                syncState = uiState.cloudSync,
                onDismiss = { showCloudSheet = false },
                onSyncNow = vm::syncNowToCloud,
                onRestoreLatestCloudSnapshot = {
                    showCloudSheet = false
                    vm.restoreLatestCloudSnapshot()
                },
                onSignOut = {
                    showCloudSheet = false
                    signOutUser(
                        credentialManager = credentialManager,
                        scope = scope,
                        beforeSignOut = { vm.prepareForSignOut() }
                    )
                }
            )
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
    cloudSyncStatus: CloudSyncStatus,
    onSelectBuyerFace: (Boolean) -> Unit,
    onToggleObserverMode: () -> Unit,
    onToggleAudio: () -> Unit,
    onOpenCloudAccount: () -> Unit
) {
    val p = AgentOsTheme.palette
    val activeAccent by animateColorAsState(
        targetValue = if (cleanBuyerFace) p.primary else p.auroraAccent,
        animationSpec = tween(320),
        label = "mode_accent"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(p.surfaceChrome)
    ) {
        // Prominent Full-Width Dual-Vocabulary Mode Switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 4.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(p.voidDeep.copy(alpha = 0.78f))
                .border(
                    width = 1.dp,
                    brush = Brush.horizontalGradient(
                        colors = listOf(p.borderSpecEnd, p.gridLine.copy(alpha = 0.45f), p.borderSpecStart)
                    ),
                    shape = RoundedCornerShape(14.dp)
                )
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ModeSegmentButton(
                label = "Aurora Dawn Internal Mode",
                icon = Icons.Rounded.AutoAwesome,
                selected = !cleanBuyerFace,
                accent = p.auroraAccent,
                secondaryGlow = p.tertiary,
                onClick = { onSelectBuyerFace(false) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("mode_toggle_aurora_internal")
            )
            ModeSegmentButton(
                label = "Clean Enterprise Buyer Face",
                icon = Icons.Rounded.VerifiedUser,
                selected = cleanBuyerFace,
                accent = p.primary,
                secondaryGlow = p.secondary,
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
                color = if (observerOnlyMode) p.tertiary.copy(alpha = 0.16f) else p.secondary.copy(alpha = 0.14f),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(
                    1.dp,
                    if (observerOnlyMode) p.tertiary.copy(alpha = 0.65f) else p.secondary.copy(alpha = 0.55f)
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
                    color = if (observerOnlyMode) p.tertiary else p.secondary,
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
                    color = p.textMuted,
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
                    tint = if (isSpeaking) p.tertiary else p.primary,
                    modifier = Modifier.size(20.dp)
                )
            }

            val cloudIcon = when (cloudSyncStatus) {
                CloudSyncStatus.SYNCED -> Icons.Rounded.CloudDone
                CloudSyncStatus.SYNCING, CloudSyncStatus.CONNECTING -> Icons.Rounded.CloudSync
                CloudSyncStatus.ERROR -> Icons.Rounded.CloudOff
            }
            val cloudTint = when (cloudSyncStatus) {
                CloudSyncStatus.SYNCED -> p.secondary
                CloudSyncStatus.SYNCING, CloudSyncStatus.CONNECTING -> p.primary
                CloudSyncStatus.ERROR -> p.error
            }
            IconButton(
                onClick = onOpenCloudAccount,
                modifier = Modifier.testTag("header_cloud_account_button")
            ) {
                Icon(
                    imageVector = cloudIcon,
                    contentDescription = "Cloud sync & account (${cloudSyncStatus.label})",
                    tint = cloudTint,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            ComposeColor.Transparent,
                            activeAccent.copy(alpha = 0.65f),
                            p.tertiary.copy(alpha = 0.35f),
                            ComposeColor.Transparent
                        )
                    )
                )
        )
    }
}

@Composable
private fun ModeSegmentButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    accent: ComposeColor,
    secondaryGlow: ComposeColor,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = AgentOsTheme.palette
    val contentColor by animateColorAsState(
        targetValue = if (selected) accent else p.textMuted,
        animationSpec = tween(240),
        label = "seg_fg"
    )
    val shape = RoundedCornerShape(10.dp)
    val bgBrush = if (selected) {
        Brush.horizontalGradient(
            colors = listOf(accent.copy(alpha = 0.24f), secondaryGlow.copy(alpha = 0.14f))
        )
    } else {
        Brush.horizontalGradient(colors = listOf(ComposeColor.Transparent, ComposeColor.Transparent))
    }
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(brush = bgBrush, shape = shape)
            .then(
                if (selected) {
                    Modifier.border(
                        width = 1.dp,
                        brush = Brush.horizontalGradient(
                            colors = listOf(accent.copy(alpha = 0.78f), secondaryGlow.copy(alpha = 0.48f))
                        ),
                        shape = shape
                    )
                } else {
                    Modifier
                }
            )
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected },
        contentAlignment = Alignment.Center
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

package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.MeridianState
import com.example.model.ProtocolBinding
import com.example.model.WorldState
import com.example.ui.theme.AgentOsTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private const val EXPORT_TAG = "TopologyExport"

/**
 * Generates a formatted JSON configuration snapshot of the full AgentOS
 * architecture blueprint, system hubs, multi-agent nodes, Meridian ledger state,
 * and directed protocol bindings.
 */
fun buildBlueprintConfigJson(
    world: WorldState,
    bindings: List<ProtocolBinding>,
    cleanBuyerFace: Boolean,
    observerOnlyMode: Boolean,
    aiAutonomyEnabled: Boolean
): String {
    val isoFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    val root = JSONObject()
    root.put("schemaVersion", "agentos.blueprint.v2")
    root.put("exportedAtUtc", isoFmt.format(Date()))
    root.put("worldId", world.worldId)
    root.put("tick", world.tick)
    root.put("epoch", world.epoch)
    root.put("lastLedgerHeadHash", world.lastLedgerHeadHash)

    root.put(
        "modes",
        JSONObject()
            .put("cleanBuyerFace", cleanBuyerFace)
            .put("observerOnlyMode", observerOnlyMode)
            .put("aiAutonomyEnabled", aiAutonomyEnabled)
    )

    val meridianNodesArr = JSONArray()
    world.meridian.nodes.forEach { n ->
        meridianNodesArr.put(
            JSONObject()
                .put("id", n.nodeId.name)
                .put("label", n.nodeId.label)
                .put("gx", n.nodeId.gx)
                .put("gz", n.nodeId.gz)
                .put("condition", n.condition)
                .put("maintenanceVisits", n.maintenanceVisits)
                .put("storedHeatTenths", n.storedHeatTenths)
                .put("lastMaintainedTick", n.lastMaintainedTick)
        )
    }
    root.put(
        "meridian",
        JSONObject()
            .put("totalConservedTenths", MeridianState.TOTAL_CONSERVED_TENTHS)
            .put("poolTenths", world.meridian.poolTenths)
            .put("escrowTenths", world.meridian.escrowTenths)
            .put("bodyEnergyTenths", world.meridian.bodyEnergyTenths)
            .put("efficiencyPercent", world.meridian.efficiencyPercent.toDouble())
            .put("nodes", meridianNodesArr)
    )

    val nodesArr = JSONArray()
    CoreSystemHubs.forEach { hub ->
        nodesArr.put(
            JSONObject()
                .put("id", hub.id)
                .put("type", "SYSTEM_HUB")
                .put("layer", hub.layerTag)
                .put("shortLabel", hub.shortLabel)
                .put("title", hub.title)
                .put("description", hub.description)
        )
    }
    world.agents.forEach { agent ->
        val genomeObj = JSONObject()
            .put("generation", agent.genome.generation)
            .put("cooperationEighths", agent.genome.cooperationEighths)
            .put("explorationEighths", agent.genome.explorationEighths)
            .put("careEighths", agent.genome.careEighths)
            .put("riskEighths", agent.genome.riskEighths)
            .put("channelingWillingnessEighths", agent.genome.channelingWillingnessEighths)
            .put("extractionEighths", agent.genome.extractionEighths)
            .put("dominanceEighths", agent.genome.dominanceEighths)
            .put("attestedFitness", agent.genome.attestedFitness)
            .put("mutationCount", agent.genome.mutationCount)

        nodesArr.put(
            JSONObject()
                .put("id", agent.agentId)
                .put("type", "AGENT")
                .put("codename", agent.codename)
                .put("role", agent.role.name)
                .put("lifecycle", agent.lifecycle.name)
                .put("version", agent.version)
                .put(
                    "position",
                    JSONObject()
                        .put("x", agent.position.x.toDouble())
                        .put("y", agent.position.y.toDouble())
                        .put("z", agent.position.z.toDouble())
                )
                .put("energy", agent.energy.toDouble())
                .put("meridianTenths", agent.meridianTenths)
                .put("refusingChanneling", agent.refusingChanneling)
                .put("tokenBudget", agent.tokenBudget)
                .put("tokensUsed", agent.tokensUsed)
                .put("latencyBudgetMs", agent.latencyBudgetMs)
                .put("aiDrivenCount", agent.aiDrivenCount)
                .put("currentTask", agent.currentTask)
                .put("capabilities", JSONArray(agent.capabilities.map { it.scope }))
                .put("genome", genomeObj)
        )
    }
    root.put("nodes", nodesArr)

    val bindingsArr = JSONArray()
    bindings.forEach { b ->
        bindingsArr.put(
            JSONObject()
                .put("id", b.bindingId)
                .put("source", b.sourceNodeId)
                .put("target", b.targetNodeId)
                .put("channel", b.channel.name)
                .put("intent", b.intent.name)
                .put("label", b.label)
                .put("priority", b.priority)
                .put("enabled", b.enabled)
                .put("packetsSent", b.packetsSent)
        )
    }
    root.put("protocolBindings", bindingsArr)

    val rulesArr = JSONArray()
    world.rules.forEach { r ->
        rulesArr.put(
            JSONObject()
                .put("id", r.ruleId)
                .put("name", r.name)
                .put("enabled", r.enabled)
                .put("coefficient", r.coefficient.toDouble())
                .put("polarity", r.polarity.name)
        )
    }
    root.put("ecosystemRules", rulesArr)

    return root.toString(2)
}

@Composable
fun TopologyExportDialog(
    world: WorldState,
    bindings: List<ProtocolBinding>,
    cleanBuyerFace: Boolean,
    observerOnlyMode: Boolean,
    aiAutonomyEnabled: Boolean,
    onDismiss: () -> Unit,
    onStatusMessage: (String) -> Unit
) {
    val p = AgentOsTheme.palette
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val formattedJson = remember(world.tick, world.agents, bindings, cleanBuyerFace, observerOnlyMode, aiAutonomyEnabled) {
        buildBlueprintConfigJson(
            world = world,
            bindings = bindings,
            cleanBuyerFace = cleanBuyerFace,
            observerOnlyMode = observerOnlyMode,
            aiAutonomyEnabled = aiAutonomyEnabled
        )
    }
    val suggestedFileName = remember(world.tick) {
        "agentos-blueprint-t${world.tick}.json"
    }
    val byteSizeKb = remember(formattedJson) {
        formattedJson.toByteArray(Charsets.UTF_8).size / 1024f
    }

    val saveDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val out = context.contentResolver.openOutputStream(uri)
                        ?: error("Unable to open output stream for selected file.")
                    out.use { stream ->
                        stream.write(formattedJson.toByteArray(Charsets.UTF_8))
                        stream.flush()
                    }
                }
            }
            result.fold(
                onSuccess = {
                    onStatusMessage("Exported $suggestedFileName (${"%.1f".format(byteSizeKb)} KB).")
                    onDismiss()
                },
                onFailure = { err ->
                    Log.e(EXPORT_TAG, "Failed to write blueprint JSON config", err)
                    onStatusMessage("Export failed: ${err.localizedMessage ?: "unable to write file"}")
                }
            )
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        HudPanel(
            borderColor = p.primary.copy(alpha = 0.72f),
            backgroundColor = p.surfaceOverlay,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .testTag("topology_export_dialog")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        Icon(
                            imageVector = Icons.Rounded.DataObject,
                            contentDescription = null,
                            tint = p.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = "Export Blueprint Config",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = p.textPrimary
                            )
                            Text(
                                text = suggestedFileName,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = p.primary
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("export_dialog_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close export dialog",
                            tint = p.textMuted
                        )
                    }
                }

                // Summary chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusPill("${CoreSystemHubs.size + world.agents.size} NODES", p.primary, showDot = true)
                    StatusPill("${bindings.size} BINDINGS", p.auroraAccent)
                    StatusPill("${"%.1f".format(byteSizeKb)} KB", p.secondary)
                    StatusPill("TICK ${world.tick}", p.tertiary)
                }

                // Scrollable formatted JSON preview
                HudInnerWell(
                    borderColor = p.gridLine.copy(alpha = 0.7f),
                    cornerRadius = 12.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 180.dp, max = 340.dp)
                ) {
                    val vScroll = rememberScrollState()
                    val hScroll = rememberScrollState()
                    Text(
                        text = formattedJson,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            lineHeight = 16.sp
                        ),
                        color = p.textPrimary.copy(alpha = 0.94f),
                        softWrap = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(vScroll)
                            .horizontalScroll(hScroll)
                            .padding(12.dp)
                            .testTag("export_json_preview_text")
                    )
                }

                // Primary Save .json File action (Storage Access Framework — zero permissions)
                Button(
                    onClick = { saveDocumentLauncher.launch(suggestedFileName) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = p.primary,
                        contentColor = p.voidDeep
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("export_save_json_file_button")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Save .json File", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                }

                // Secondary actions: Share & Copy
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "application/json"
                                putExtra(Intent.EXTRA_SUBJECT, suggestedFileName)
                                putExtra(Intent.EXTRA_TEXT, formattedJson)
                            }
                            runCatching {
                                context.startActivity(Intent.createChooser(sendIntent, "Share Blueprint JSON"))
                            }.onFailure { err ->
                                Log.e(EXPORT_TAG, "Share sheet failed", err)
                                onStatusMessage("Unable to open share sheet: ${err.localizedMessage ?: "error"}")
                            }
                        },
                        border = BorderStroke(1.dp, p.auroraAccent.copy(alpha = 0.7f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("export_share_json_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, tint = p.auroraAccent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share", color = p.auroraAccent, style = MaterialTheme.typography.labelMedium)
                    }

                    OutlinedButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText(suggestedFileName, formattedJson))
                            onStatusMessage("Copied formatted JSON config (${"%.1f".format(byteSizeKb)} KB).")
                        },
                        border = BorderStroke(1.dp, p.secondary.copy(alpha = 0.7f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("export_copy_json_button")
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = p.secondary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy JSON", color = p.secondary, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

package com.example.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AgentManifest
import com.example.model.SpatialMessage
import com.example.model.VocabularyFirewall
import com.example.ui.theme.AgentOsTheme

/**
 * Real-time floating dialogue & communication transcription feed HUD overlaying
 * the 3D viewport. Tapping the header expands/collapses the transcript; tapping
 * a line focuses the speaking agent node directly in the 3D scene.
 */
@Composable
fun AgentDialogueFeedHud(
    messages: List<SpatialMessage>,
    agents: List<AgentManifest>,
    cleanBuyerFace: Boolean,
    onFocusAgent: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = AgentOsTheme.palette
    var expanded by remember { mutableStateOf(false) }
    val visibleCount = if (expanded) 5 else 2
    val shown = remember(messages, visibleCount) { messages.take(visibleCount) }
    val agentById = remember(agents) { agents.associateBy { it.agentId } }

    Surface(
        color = p.surfaceOverlay.copy(alpha = 0.78f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, p.auroraAccent.copy(alpha = 0.42f)),
        modifier = modifier
            .width(if (expanded) 232.dp else 174.dp)
            .animateContentSize()
            .testTag("agent_dialogue_feed_hud")
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .testTag("dialogue_feed_expand_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Forum,
                        contentDescription = "Toggle dialogue feed size",
                        tint = p.auroraAccent,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (expanded) "COMMS TRANSCRIPT" else "LIVE COMMS",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = p.auroraAccent
                    )
                }
                Text(
                    text = "${messages.size}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = p.primary
                )
            }

            Spacer(Modifier.height(4.dp))

            if (shown.isEmpty()) {
                Text(
                    text = "Listening for IPC utterances…",
                    style = MaterialTheme.typography.labelSmall,
                    color = p.textMuted
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    shown.forEach { msg ->
                        val senderRole = agentById[msg.senderId]?.role
                        val barAccent = when {
                            msg.sourceIsGemini -> p.auroraAccent
                            senderRole != null -> roleColor(senderRole, p)
                            else -> p.primary
                        }
                        val recipientLabel = msg.recipientId?.let { rid ->
                            agentById[rid]?.codename ?: "PEER"
                        } ?: "MESH"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min)
                                .clip(RoundedCornerShape(6.dp))
                                .background(p.surfaceElevated.copy(alpha = 0.45f))
                                .clickable { onFocusAgent(msg.senderId) }
                                .padding(end = 5.dp, top = 3.dp, bottom = 3.dp)
                                .testTag("dialogue_item_${msg.messageId}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .fillMaxHeight()
                                    .background(barAccent)
                            )
                            Spacer(Modifier.width(5.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${msg.senderCodename}→$recipientLabel",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = barAccent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = if (msg.sourceIsGemini) "AI" else "T${msg.tick}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = p.textMuted
                                    )
                                }
                                Text(
                                    text = VocabularyFirewall.sanitizeForBuyerFace(msg.payload, cleanBuyerFace),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = p.textPrimary.copy(alpha = 0.90f),
                                    maxLines = if (expanded) 3 else 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

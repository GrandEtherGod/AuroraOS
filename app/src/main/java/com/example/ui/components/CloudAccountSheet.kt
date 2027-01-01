package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.cloud.CloudSyncState
import com.example.cloud.CloudSyncStatus
import com.example.ui.theme.AgentOsTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloudAccountSheet(
    syncState: CloudSyncState,
    onDismiss: () -> Unit,
    onSyncNow: () -> Unit,
    onRestoreLatestCloudSnapshot: () -> Unit,
    onSignOut: () -> Unit
) {
    val p = AgentOsTheme.palette
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val accent = when (syncState.status) {
        CloudSyncStatus.SYNCED -> p.secondary
        CloudSyncStatus.SYNCING, CloudSyncStatus.CONNECTING -> p.primary
        CloudSyncStatus.ERROR -> p.error
    }
    val statusIcon = when (syncState.status) {
        CloudSyncStatus.SYNCED -> Icons.Rounded.CloudDone
        CloudSyncStatus.SYNCING, CloudSyncStatus.CONNECTING -> Icons.Rounded.CloudSync
        CloudSyncStatus.ERROR -> Icons.Rounded.CloudOff
    }
    val initial = (syncState.userDisplayName?.firstOrNull()
        ?: syncState.userEmail?.firstOrNull()
        ?: 'U').uppercaseChar()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = p.surfaceOverlay,
        contentColor = p.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Identity header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(p.primary.copy(alpha = 0.28f), p.auroraAccent.copy(alpha = 0.22f))
                            )
                        )
                        .border(1.dp, p.borderSpecStart, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initial.toString(),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = p.primary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = syncState.userDisplayName?.ifBlank { "Google Operator" } ?: "Google Operator",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = p.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = syncState.userEmail ?: syncState.userId.take(16),
                        style = MaterialTheme.typography.bodySmall,
                        color = p.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    color = accent.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.56f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = syncState.status.label,
                            tint = accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = syncState.status.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = accent
                        )
                    }
                }
            }

            HorizontalDivider(
                color = p.gridLine.copy(alpha = 0.6f)
            )

            // Synced counts grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SyncMetricChip(
                    label = "Snapshots",
                    value = syncState.cloudSnapshotCount.toString(),
                    accent = p.primary,
                    modifier = Modifier.weight(1f)
                )
                SyncMetricChip(
                    label = "Claims",
                    value = syncState.cloudClaimCount.toString(),
                    accent = p.secondary,
                    modifier = Modifier.weight(1f)
                )
                SyncMetricChip(
                    label = "Chronicles",
                    value = syncState.cloudChronicleCount.toString(),
                    accent = p.auroraAccent,
                    modifier = Modifier.weight(1f)
                )
            }

            syncState.lastSyncedAtMs?.let { ts ->
                val fmt = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(ts))
                Text(
                    text = "Last synced to Firestore at $fmt · Isolated path users/${syncState.userId.take(10)}…",
                    style = MaterialTheme.typography.labelSmall,
                    color = p.textSecondary
                )
            }

            syncState.lastError?.let { err ->
                Surface(
                    color = p.error.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, p.error.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = p.textPrimary,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            // Primary actions
            Button(
                onClick = onSyncNow,
                enabled = syncState.status != CloudSyncStatus.SYNCING,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Transparent,
                    contentColor = p.voidDeep,
                    disabledContainerColor = p.surfaceElevated.copy(alpha = 0.5f),
                    disabledContentColor = p.textMuted
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (syncState.status != CloudSyncStatus.SYNCING) {
                            Brush.horizontalGradient(listOf(p.primary, p.secondary))
                        } else {
                            Brush.horizontalGradient(listOf(p.surfaceElevated, p.surfaceGlass))
                        }
                    )
                    .testTag("cloud_sync_now_button")
            ) {
                if (syncState.status == CloudSyncStatus.SYNCING) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = p.primary,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Syncing to Firestore…", fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Sync Now to Firestore", fontWeight = FontWeight.Bold)
                }
            }

            OutlinedButton(
                onClick = onRestoreLatestCloudSnapshot,
                enabled = syncState.cloudSnapshotCount > 0,
                border = BorderStroke(1.dp, p.secondary.copy(alpha = 0.56f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = p.secondary),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("cloud_restore_latest_button")
            ) {
                Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Preview Latest Cloud Snapshot", fontWeight = FontWeight.SemiBold)
            }

            Spacer(Modifier.height(2.dp))

            OutlinedButton(
                onClick = onSignOut,
                border = BorderStroke(1.dp, p.tertiary.copy(alpha = 0.56f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = p.tertiary),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("cloud_sign_out_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Sign Out", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun SyncMetricChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val p = AgentOsTheme.palette
    HudInnerWell(
        modifier = modifier,
        borderColor = accent.copy(alpha = 0.42f),
        cornerRadius = 12.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = p.textMuted
            )
        }
    }
}

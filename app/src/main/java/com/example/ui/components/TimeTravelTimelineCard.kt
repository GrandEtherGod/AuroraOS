package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.WorldSnapshotEntity
import com.example.ui.theme.AgentOsTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private data class PlaybackSpeed(val label: String, val stepDelayMs: Long)

private val TimelineSpeeds = listOf(
    PlaybackSpeed("0.5×", 1600L),
    PlaybackSpeed("1×", 950L),
    PlaybackSpeed("2×", 500L),
    PlaybackSpeed("4×", 280L)
)

/**
 * Fluid Time-Travel Slider & Timeline Playback Controls for Room snapshot history states.
 * Supports smooth continuous scrubbing across an interactive Health % sparkline track,
 * manual/auto checkpoint markers, play/pause automated stepping, speed cycling, and looping.
 */
@Composable
fun TimeTravelTimelineCard(
    snapshots: List<WorldSnapshotEntity>,
    currentWorldTick: Long,
    isReplaying: Boolean,
    replaySnapshotLabel: String?,
    autoCheckpointEnabled: Boolean,
    onSaveSnapshot: () -> Unit,
    onResetWorld: () -> Unit,
    onToggleAutoCheckpoint: (Boolean) -> Unit,
    onPreviewSnapshot: (WorldSnapshotEntity) -> Unit,
    onRestoreReplay: () -> Unit,
    onExitReplay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = AgentOsTheme.palette
    val timeFormat = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
    val ordered = remember(snapshots) { snapshots.sortedBy { it.tick } }
    val lastIdx = (ordered.size - 1).coerceAtLeast(0)

    var isTimelinePlaying by remember { mutableStateOf(false) }
    var loopPlayback by remember { mutableStateOf(true) }
    var speedIdx by remember { mutableIntStateOf(1) } // default 1×
    var isUserScrubbing by remember { mutableStateOf(false) }
    var scrubPosition by remember { mutableFloatStateOf(lastIdx.toFloat()) }

    val syncedIndex = remember(ordered, isReplaying, replaySnapshotLabel) {
        if (ordered.isEmpty()) 0
        else if (isReplaying) {
            ordered.indexOfFirst { it.label == replaySnapshotLabel }.takeIf { it >= 0 } ?: lastIdx
        } else {
            lastIdx
        }
    }

    // Keep smooth slider position aligned when external snapshot selection/live updates occur
    LaunchedEffect(syncedIndex, ordered.size, isUserScrubbing) {
        if (!isUserScrubbing) {
            scrubPosition = syncedIndex.toFloat().coerceIn(0f, lastIdx.toFloat())
        }
    }

    // Automated timeline playback loop stepping chronologically across Room checkpoints
    LaunchedEffect(isTimelinePlaying, ordered.size, speedIdx, loopPlayback) {
        if (!isTimelinePlaying || ordered.size < 2) {
            isTimelinePlaying = false
            return@LaunchedEffect
        }
        val startIdx = if (!isReplaying || syncedIndex >= ordered.lastIndex) 0 else syncedIndex
        var idx = startIdx
        onPreviewSnapshot(ordered[idx])
        scrubPosition = idx.toFloat()

        while (isTimelinePlaying && ordered.size >= 2) {
            delay(TimelineSpeeds[speedIdx].stepDelayMs)
            val nextIdx = idx + 1
            if (nextIdx <= ordered.lastIndex) {
                idx = nextIdx
                scrubPosition = idx.toFloat()
                onPreviewSnapshot(ordered[idx])
            } else if (loopPlayback) {
                idx = 0
                scrubPosition = 0f
                onPreviewSnapshot(ordered[0])
            } else {
                isTimelinePlaying = false
                onExitReplay()
            }
        }
    }

    val activeAccent = if (isReplaying || isTimelinePlaying) p.tertiary else p.primary
    val animatedPlayhead by animateFloatAsState(
        targetValue = if (lastIdx > 0) (scrubPosition / lastIdx).coerceIn(0f, 1f) else 1f,
        animationSpec = spring(stiffness = 460f, dampingRatio = 0.85f),
        label = "timeline_playhead"
    )
    val focusedSnap = ordered.getOrNull(scrubPosition.roundToInt().coerceIn(0, lastIdx))

    HudPanel(
        borderColor = activeAccent.copy(alpha = if (isReplaying || isTimelinePlaying) 0.72f else 0.45f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("time_travel_timeline_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Primary Snapshot Capture & Genesis Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        isTimelinePlaying = false
                        onSaveSnapshot()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = p.secondary,
                        contentColor = p.voidDeep
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_snapshot_button")
                ) {
                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save Snapshot", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                }
                OutlinedButton(
                    onClick = {
                        isTimelinePlaying = false
                        onResetWorld()
                    },
                    border = BorderStroke(1.dp, p.gridLine),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("reset_world_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = p.textPrimary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Genesis", color = p.textPrimary, style = MaterialTheme.typography.labelMedium)
                }
            }

            // Auto-checkpoint toggle row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Auto-checkpoint every 12 ticks",
                    style = MaterialTheme.typography.bodySmall,
                    color = p.textMuted
                )
                Switch(
                    checked = autoCheckpointEnabled,
                    onCheckedChange = onToggleAutoCheckpoint,
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = p.primary,
                        checkedThumbColor = p.voidDeep
                    )
                )
            }

            if (ordered.size >= 2) {
                // Status + Focused Checkpoint Readout Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusPill(
                            text = when {
                                isTimelinePlaying -> "PLAYING ${TimelineSpeeds[speedIdx].label}"
                                isReplaying -> "TIME-TRAVEL"
                                else -> "LIVE"
                            },
                            accent = activeAccent,
                            showDot = true
                        )
                        Text(
                            text = "T${focusedSnap?.tick ?: currentWorldTick}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = p.textPrimary
                        )
                    }
                    Text(
                        text = "T${ordered.first().tick} → T${ordered.last().tick} · ${ordered.size} pts",
                        style = MaterialTheme.typography.labelSmall,
                        color = p.textMuted
                    )
                }

                // Interactive Sparkline Timeline Track Canvas
                SnapshotSparklineTrack(
                    ordered = ordered,
                    playheadFraction = animatedPlayhead,
                    accent = activeAccent,
                    onScrubFraction = { frac ->
                        isTimelinePlaying = false
                        isUserScrubbing = true
                        val continuous = frac.coerceIn(0f, 1f) * lastIdx
                        scrubPosition = continuous
                        val targetIdx = continuous.roundToInt().coerceIn(0, lastIdx)
                        if (!isReplaying || ordered[targetIdx].label != replaySnapshotLabel) {
                            onPreviewSnapshot(ordered[targetIdx])
                        }
                    },
                    onScrubFinished = { isUserScrubbing = false },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp)
                )

                // Fluid Continuous Time-Travel Slider (smooth thumb, snaps preview seamlessly)
                Slider(
                    value = scrubPosition.coerceIn(0f, lastIdx.toFloat()),
                    onValueChange = { raw ->
                        isTimelinePlaying = false
                        isUserScrubbing = true
                        scrubPosition = raw
                        val targetIdx = raw.roundToInt().coerceIn(0, lastIdx)
                        if (!isReplaying || ordered[targetIdx].label != replaySnapshotLabel) {
                            onPreviewSnapshot(ordered[targetIdx])
                        }
                    },
                    onValueChangeFinished = {
                        isUserScrubbing = false
                        val snapped = scrubPosition.roundToInt().coerceIn(0, lastIdx)
                        scrubPosition = snapped.toFloat()
                    },
                    valueRange = 0f..lastIdx.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = activeAccent,
                        activeTrackColor = activeAccent,
                        inactiveTrackColor = p.surfaceElevated.copy(alpha = 0.7f)
                    ),
                    modifier = Modifier.testTag("time_travel_scrubber")
                )

                // Focused Checkpoint Metrics Pill Strip
                if (focusedSnap != null) {
                    HudInnerWell(
                        borderColor = activeAccent.copy(alpha = 0.36f),
                        cornerRadius = 10.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = focusedSnap.label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = p.textPrimary,
                                    maxLines = 1
                                )
                                Text(
                                    text = "HLTH ${focusedSnap.healthIndex.toInt()}% · ${focusedSnap.agentCount} AGT · ${focusedSnap.structureCount} BLD · ${timeFormat.format(Date(focusedSnap.capturedAtMs))}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                    color = p.textMuted
                                )
                            }
                            StatusPill(
                                text = if (focusedSnap.isAutoCheckpoint) "AUTO" else "MANUAL",
                                accent = if (focusedSnap.isAutoCheckpoint) p.primary else p.tertiary
                            )
                        }
                    }
                }

                // Transport Playback Controls Bar (all >= 48.dp touch targets)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                isTimelinePlaying = false
                                scrubPosition = 0f
                                onPreviewSnapshot(ordered.first())
                            },
                            modifier = Modifier.testTag("timeline_jump_start")
                        ) {
                            Icon(
                                Icons.Rounded.SkipPrevious,
                                contentDescription = "Jump to oldest snapshot",
                                tint = p.textPrimary
                            )
                        }
                        IconButton(
                            onClick = {
                                isTimelinePlaying = false
                                val prev = (syncedIndex - 1).coerceAtLeast(0)
                                scrubPosition = prev.toFloat()
                                onPreviewSnapshot(ordered[prev])
                            },
                            modifier = Modifier.testTag("timeline_step_back")
                        ) {
                            Icon(
                                Icons.Rounded.ChevronLeft,
                                contentDescription = "Step to previous snapshot",
                                tint = p.textPrimary
                            )
                        }
                    }

                    // Glowing Play / Pause Central Transport Button
                    Surface(
                        color = activeAccent.copy(alpha = 0.22f),
                        shape = CircleShape,
                        border = BorderStroke(1.2.dp, activeAccent.copy(alpha = 0.85f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable { isTimelinePlaying = !isTimelinePlaying }
                            .testTag("timeline_play_pause")
                    ) {
                        Box(
                            modifier = Modifier.size(48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isTimelinePlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isTimelinePlaying) "Pause timeline playback" else "Play snapshot timeline",
                                tint = activeAccent,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                isTimelinePlaying = false
                                val next = (syncedIndex + 1).coerceAtMost(lastIdx)
                                scrubPosition = next.toFloat()
                                onPreviewSnapshot(ordered[next])
                            },
                            modifier = Modifier.testTag("timeline_step_forward")
                        ) {
                            Icon(
                                Icons.Rounded.ChevronRight,
                                contentDescription = "Step to next snapshot",
                                tint = p.textPrimary
                            )
                        }
                        IconButton(
                            onClick = {
                                isTimelinePlaying = false
                                scrubPosition = lastIdx.toFloat()
                                onExitReplay()
                            },
                            modifier = Modifier.testTag("timeline_jump_live")
                        ) {
                            Icon(
                                Icons.Rounded.SkipNext,
                                contentDescription = "Jump to live simulation",
                                tint = p.secondary
                            )
                        }
                    }
                }

                // Playback Speed & Loop Controls Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = p.surfaceElevated.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, p.borderSpecStart.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { speedIdx = (speedIdx + 1) % TimelineSpeeds.size }
                            .testTag("timeline_speed_button")
                    ) {
                        Text(
                            text = "SPEED ${TimelineSpeeds[speedIdx].label}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = p.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                    Surface(
                        color = if (loopPlayback) p.auroraAccent.copy(alpha = 0.22f) else p.surfaceElevated.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(
                            1.dp,
                            if (loopPlayback) p.auroraAccent.copy(alpha = 0.72f) else p.gridLine.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { loopPlayback = !loopPlayback }
                            .testTag("timeline_loop_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Repeat,
                                contentDescription = "Toggle loop playback",
                                tint = if (loopPlayback) p.auroraAccent else p.textMuted,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (loopPlayback) "LOOP ON" else "LOOP OFF",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (loopPlayback) p.auroraAccent else p.textMuted
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "${(scrubPosition.roundToInt() + 1).coerceIn(1, ordered.size)}/${ordered.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = p.textMuted
                    )
                }
            } else {
                HudInnerWell(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Rounded.History,
                            contentDescription = null,
                            tint = p.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Capture at least 2 Room snapshots (via Save Snapshot or auto-checkpoint) to unlock the fluid time-travel slider and timeline playback.",
                            style = MaterialTheme.typography.bodySmall,
                            color = p.textSecondary
                        )
                    }
                }
            }

            if (isReplaying) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            isTimelinePlaying = false
                            onRestoreReplay()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = p.tertiary,
                            contentColor = p.voidDeep
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("restore_checkpoint_button")
                    ) {
                        Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Restore Checkpoint", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                    }
                    OutlinedButton(
                        onClick = {
                            isTimelinePlaying = false
                            onExitReplay()
                        },
                        border = BorderStroke(1.dp, p.gridLine),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("return_live_button")
                    ) {
                        Text("Return Live", color = p.textPrimary, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun SnapshotSparklineTrack(
    ordered: List<WorldSnapshotEntity>,
    playheadFraction: Float,
    accent: Color,
    onScrubFraction: (Float) -> Unit,
    onScrubFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = AgentOsTheme.palette
    val padX = 14.dp

    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(p.voidDeep.copy(alpha = 0.84f))
            .border(1.dp, p.gridLine.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
            .pointerInput(ordered.size) {
                detectTapGestures { tap ->
                    val pxPad = padX.toPx()
                    val usable = (size.width - pxPad * 2f).coerceAtLeast(1f)
                    onScrubFraction(((tap.x - pxPad) / usable).coerceIn(0f, 1f))
                    onScrubFinished()
                }
            }
            .pointerInput(ordered.size) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val pxPad = padX.toPx()
                        val usable = (size.width - pxPad * 2f).coerceAtLeast(1f)
                        onScrubFraction(((change.position.x - pxPad) / usable).coerceIn(0f, 1f))
                    },
                    onDragEnd = onScrubFinished,
                    onDragCancel = onScrubFinished
                )
            }
    ) {
        if (ordered.size < 2) return@Canvas
        val pxPad = padX.toPx()
        val topPad = 12.dp.toPx()
        val bottomPad = 16.dp.toPx()
        val plotW = (size.width - pxPad * 2f).coerceAtLeast(1f)
        val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

        // Subtle horizontal reference grid
        for (g in 0..2) {
            val gy = topPad + (g / 2f) * plotH
            drawLine(
                color = p.gridLineSubtle.copy(alpha = 0.5f),
                start = Offset(pxPad, gy),
                end = Offset(size.width - pxPad, gy),
                strokeWidth = 1f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 6f))
            )
        }

        val minH = (ordered.minOf { it.healthIndex } - 8f).coerceAtLeast(0f)
        val maxH = (ordered.maxOf { it.healthIndex } + 8f).coerceAtMost(100f)
        val spanH = (maxH - minH).coerceAtLeast(10f)

        val pts = ordered.mapIndexed { i, snap ->
            val x = pxPad + (i.toFloat() / (ordered.size - 1)) * plotW
            val norm = ((snap.healthIndex - minH) / spanH).coerceIn(0f, 1f)
            val y = topPad + (1f - norm) * plotH
            Offset(x, y)
        }

        // Smooth cubic Bézier health area curve
        val linePath = Path().apply {
            moveTo(pts.first().x, pts.first().y)
            for (i in 1 until pts.size) {
                val prev = pts[i - 1]
                val cur = pts[i]
                val cx = (prev.x + cur.x) * 0.5f
                cubicTo(cx, prev.y, cx, cur.y, cur.x, cur.y)
            }
        }
        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(pts.last().x, topPad + plotH)
            lineTo(pts.first().x, topPad + plotH)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(p.secondary.copy(alpha = 0.30f), Color.Transparent),
                startY = topPad,
                endY = topPad + plotH
            )
        )
        drawPath(
            path = linePath,
            color = p.secondary.copy(alpha = 0.85f),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )

        // Elapsed highlight wash up to playhead
        val playX = pxPad + playheadFraction.coerceIn(0f, 1f) * plotW
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(accent.copy(alpha = 0.04f), accent.copy(alpha = 0.16f)),
                startX = pxPad,
                endX = playX
            ),
            topLeft = Offset(pxPad, topPad - 2.dp.toPx()),
            size = androidx.compose.ui.geometry.Size((playX - pxPad).coerceAtLeast(0f), plotH + 4.dp.toPx())
        )

        // Checkpoint markers along the baseline (Manual = Gold Diamond, Auto = Aqua Dot)
        val baselineY = size.height - 7.dp.toPx()
        ordered.forEachIndexed { i, snap ->
            val x = pts[i].x
            if (!snap.isAutoCheckpoint) {
                val r = 4.dp.toPx()
                val diamond = Path().apply {
                    moveTo(x, baselineY - r)
                    lineTo(x + r, baselineY)
                    lineTo(x, baselineY + r)
                    lineTo(x - r, baselineY)
                    close()
                }
                drawPath(diamond, color = p.tertiary)
            } else {
                drawCircle(
                    color = p.primary.copy(alpha = if (x <= playX) 0.9f else 0.42f),
                    radius = 2.2.dp.toPx(),
                    center = Offset(x, baselineY)
                )
            }
        }

        // Glowing vertical Playhead Needle
        drawLine(
            color = accent.copy(alpha = 0.32f),
            start = Offset(playX, 0f),
            end = Offset(playX, size.height),
            strokeWidth = 6.dp.toPx()
        )
        drawLine(
            color = accent,
            start = Offset(playX, 0f),
            end = Offset(playX, size.height),
            strokeWidth = 2.dp.toPx()
        )
        drawCircle(
            color = accent,
            radius = 4.5.dp.toPx(),
            center = Offset(playX, topPad - 2.dp.toPx())
        )
        drawCircle(
            color = Color.White,
            radius = 2.dp.toPx(),
            center = Offset(playX, topPad - 2.dp.toPx())
        )
    }
}

package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AgentLifecycleState
import com.example.model.AgentRole
import com.example.model.StructureType
import com.example.ui.theme.AgentOsPalette
import com.example.ui.theme.AgentOsTheme
import com.example.ui.theme.AuroraDawnPalette
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.cos
import kotlin.math.sin

fun roleColor(role: AgentRole, palette: AgentOsPalette = AuroraDawnPalette): Color = when (role) {
    AgentRole.ARCHITECT -> palette.primary
    AgentRole.ECOLOGIST -> palette.secondary
    AgentRole.BROKER -> palette.auroraAccent
    AgentRole.SENTINEL -> palette.tertiary
}

fun lifecycleColor(state: AgentLifecycleState, palette: AgentOsPalette = AuroraDawnPalette): Color = when (state) {
    AgentLifecycleState.RUNNING -> palette.secondary
    AgentLifecycleState.HIBERNATING -> palette.textMuted
    AgentLifecycleState.QUARANTINED -> palette.tertiary
    AgentLifecycleState.TERMINATED -> palette.error
}

fun structureColor(type: StructureType, palette: AgentOsPalette = AuroraDawnPalette): Color = when (type) {
    StructureType.SOLAR_SPIRE -> palette.primary
    StructureType.BIO_DOME -> palette.secondary
    StructureType.RELAY_TOWER -> palette.auroraAccent
    StructureType.STORAGE_VAULT -> palette.tertiary
}

/**
 * Full-bleed atmospheric backdrop with deep indigo/slate abyss gradient,
 * gently breathing radial aurora orbs, and subtle celestial horizon grid.
 * Shifts smoothly when toggling between Aurora Dawn Internal Mode and Clean Enterprise Buyer Face.
 */
@Composable
fun AuroraAtmosphericBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val p = AgentOsTheme.palette
    val infiniteTransition = rememberInfiniteTransition(label = "aurora_drift")
    val driftPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aurora_phase"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                val w = size.width
                val h = size.height

                // Deep vertical abyss gradient
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(p.voidDeep, p.voidBg, p.worldHorizonBottom.copy(alpha = 0.55f), p.voidDeep)
                    )
                )

                // Subtle celestial orbital grid lines (very low opacity for depth)
                val gridStep = 56.dp.toPx()
                val gridColor = p.gridLineSubtle.copy(alpha = 0.22f)
                var gx = 0f
                while (gx < w) {
                    drawLine(gridColor, Offset(gx, 0f), Offset(gx, h), strokeWidth = 0.6f)
                    gx += gridStep
                }
                var gy = 0f
                while (gy < h) {
                    drawLine(gridColor, Offset(0f, gy), Offset(w, gy), strokeWidth = 0.6f)
                    gy += gridStep
                }

                // Primary electric aqua / cerulean upper-left aurora orb
                val orb1Center = Offset(
                    x = w * (0.18f + 0.08f * cos(driftPhase)),
                    y = h * (0.14f + 0.04f * sin(driftPhase))
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(p.auroraGlowPrimary, Color.Transparent),
                        center = orb1Center,
                        radius = w * 0.92f
                    ),
                    center = orb1Center,
                    radius = w * 0.92f
                )

                // Secondary celestial violet / titanium mid-right aurora orb
                val orb2Center = Offset(
                    x = w * (0.86f + 0.06f * sin(driftPhase * 0.8f)),
                    y = h * (0.42f + 0.07f * cos(driftPhase * 0.8f))
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(p.auroraGlowSecondary, Color.Transparent),
                        center = orb2Center,
                        radius = w * 0.88f
                    ),
                    center = orb2Center,
                    radius = w * 0.88f
                )

                // Tertiary solar / champagne gold distant lower-left wash
                val orb3Center = Offset(
                    x = w * (0.28f + 0.09f * sin(driftPhase * 0.6f + 1.4f)),
                    y = h * (0.88f + 0.03f * cos(driftPhase * 0.6f))
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(p.auroraGlowTertiary, Color.Transparent),
                        center = orb3Center,
                        radius = w * 0.78f
                    ),
                    center = orb3Center,
                    radius = w * 0.78f
                )
            }
    ) {
        content()
    }
}

/**
 * Luminous frosted-glass card primitive using layered translucent fills,
 * diagonal specular gradient rim border, and a razor-thin top-edge inner sheen.
 * Runs at 60fps across API 24+ without expensive per-card pixel blur passes.
 */
@Composable
fun HudPanel(
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    backgroundColor: Color? = null,
    cornerRadius: Dp = 16.dp,
    content: @Composable () -> Unit
) {
    val p = AgentOsTheme.palette
    val shape = RoundedCornerShape(cornerRadius)

    val fillBrush = if (backgroundColor != null) {
        Brush.linearGradient(
            colors = listOf(
                backgroundColor.copy(alpha = (backgroundColor.alpha * 0.92f).coerceAtMost(0.92f)),
                backgroundColor.copy(alpha = (backgroundColor.alpha * 0.76f).coerceAtMost(0.84f))
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                p.surfaceElevated.copy(alpha = 0.70f),
                p.surfaceGlass.copy(alpha = 0.82f),
                p.voidBg.copy(alpha = 0.72f)
            )
        )
    }

    val rimBrush = if (borderColor != null) {
        Brush.linearGradient(
            colors = listOf(
                borderColor.copy(alpha = 0.72f),
                borderColor.copy(alpha = 0.34f),
                p.borderSpecEnd.copy(alpha = 0.25f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                p.borderSpecStart,
                p.gridLine.copy(alpha = 0.48f),
                p.borderSpecEnd
            )
        )
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(brush = fillBrush, shape = shape)
            .border(width = 1.dp, brush = rimBrush, shape = shape)
            .drawWithContent {
                drawContent()
                // Subtle top-edge inner specular light glint
                val r = cornerRadius.toPx()
                val sheenWidth = size.width - r * 1.4f
                if (sheenWidth > 12f) {
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                (borderColor ?: p.borderInnerSheen).copy(alpha = 0.40f),
                                p.borderInnerSheen.copy(alpha = 0.55f),
                                Color.Transparent
                            )
                        ),
                        start = Offset(r * 0.7f, 1.dp.toPx()),
                        end = Offset(size.width - r * 0.7f, 1.dp.toPx()),
                        strokeWidth = 1.dp.toPx()
                    )
                }
            }
    ) {
        content()
    }
}

/**
 * Nested dark-glass inner well for metrics, charts, and code blocks inside a [HudPanel].
 */
@Composable
fun HudInnerWell(
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    cornerRadius: Dp = 12.dp,
    content: @Composable () -> Unit
) {
    val p = AgentOsTheme.palette
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(p.voidDeep.copy(alpha = 0.72f))
            .border(1.dp, (borderColor ?: p.gridLine).copy(alpha = 0.48f), shape)
    ) {
        content()
    }
}

@Composable
fun StatusPill(
    text: String,
    accent: Color,
    modifier: Modifier = Modifier,
    showDot: Boolean = false
) {
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(accent.copy(alpha = 0.18f), accent.copy(alpha = 0.09f))
                )
            )
            .border(
                width = 0.9.dp,
                brush = Brush.horizontalGradient(
                    colors = listOf(accent.copy(alpha = 0.58f), accent.copy(alpha = 0.28f))
                ),
                shape = shape
            )
            .padding(horizontal = 9.dp, vertical = 3.5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (showDot) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .drawBehind {
                        drawCircle(color = accent.copy(alpha = 0.35f), radius = size.minDimension * 0.75f)
                        drawCircle(color = accent, radius = size.minDimension * 0.42f)
                    }
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.5.sp
            ),
            color = accent
        )
    }
}

@Composable
fun MetricSparkline(
    values: List<Float>,
    accent: Color,
    modifier: Modifier = Modifier,
    height: Dp = 44.dp
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        if (values.size < 2) return@Canvas
        val minVal = 0f
        val maxVal = 100f
        val stepX = size.width / (values.size - 1).coerceAtLeast(1)

        val linePath = Path()
        val fillPath = Path()

        values.forEachIndexed { idx, v ->
            val norm = ((v - minVal) / (maxVal - minVal)).coerceIn(0f, 1f)
            val x = idx * stepX
            val y = size.height - norm * (size.height - 6.dp.toPx()) - 3.dp.toPx()
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(size.width, size.height)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(accent.copy(alpha = 0.34f), accent.copy(alpha = 0.02f))
            )
        )
        drawPath(
            path = linePath,
            color = accent.copy(alpha = 0.28f),
            style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
        )
        drawPath(
            path = linePath,
            color = accent,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
        val lastY = size.height - ((values.last() - minVal) / (maxVal - minVal)).coerceIn(0f, 1f) * (size.height - 6.dp.toPx()) - 3.dp.toPx()
        drawCircle(
            color = accent.copy(alpha = 0.38f),
            radius = 6.dp.toPx(),
            center = Offset(size.width, lastY)
        )
        drawCircle(
            color = accent,
            radius = 3.dp.toPx(),
            center = Offset(size.width, lastY)
        )
    }
}

@Composable
fun RadialMetricGauge(
    label: String,
    value: Float,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val p = AgentOsTheme.palette
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(68.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(68.dp)) {
                val inset = 5.dp.toPx()
                val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                val arcOffset = Offset(inset, inset)
                val stroke = Stroke(width = 5.5.dp.toPx(), cap = StrokeCap.Round)

                drawArc(
                    color = p.surfaceElevated.copy(alpha = 0.85f),
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = arcOffset,
                    size = arcSize,
                    style = stroke
                )
                val sweep = 270f * (value.coerceIn(0f, 100f) / 100f)
                // Soft outer glow arc
                drawArc(
                    color = accent.copy(alpha = 0.24f),
                    startAngle = 135f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = arcOffset,
                    size = arcSize,
                    style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(accent.copy(alpha = 0.72f), accent, p.textPrimary.copy(alpha = 0.9f), accent)
                    ),
                    startAngle = 135f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = arcOffset,
                    size = arcSize,
                    style = stroke
                )
            }
            Text(
                text = "${value.toInt()}",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = p.textPrimary
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = p.textMuted
        )
    }
}

@Composable
fun CodeSchemaCard(
    title: String,
    subtitle: String,
    code: String,
    onCopied: (String) -> Unit,
    modifier: Modifier = Modifier,
    accent: Color? = null
) {
    val context = LocalContext.current
    val p = AgentOsTheme.palette
    val resolvedAccent = accent ?: p.primary
    HudPanel(modifier = modifier.fillMaxWidth()) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                resolvedAccent.copy(alpha = 0.14f),
                                p.surfaceElevated.copy(alpha = 0.55f)
                            )
                        )
                    )
                    .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = resolvedAccent
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = p.textMuted
                    )
                }
                IconButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText(title, code))
                        onCopied("Copied $title schema to clipboard.")
                    },
                    modifier = Modifier.testTag("copy_schema_${title.lowercase()}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Copy $title schema",
                        tint = p.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(p.voidDeep.copy(alpha = 0.82f))
                    .horizontalScroll(rememberScrollState())
                    .padding(14.dp)
            ) {
                Text(
                    text = highlightCode(code, p),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        lineHeight = 17.sp,
                        fontSize = 11.sp
                    )
                )
            }
        }
    }
}

private fun highlightCode(code: String, p: AgentOsPalette): AnnotatedString {
    val keywords = listOf("interface", "number", "string", "boolean", "Array", "null", "true", "false")
    return buildAnnotatedString {
        append(code)
        addStyle(SpanStyle(color = p.textPrimary), 0, code.length)

        // Strings
        Regex("\"[^\"]*\"").findAll(code).forEach { m ->
            addStyle(SpanStyle(color = p.secondary), m.range.first, m.range.last + 1)
        }
        // Comments
        Regex("//[^\\n]*").findAll(code).forEach { m ->
            addStyle(SpanStyle(color = p.textMuted), m.range.first, m.range.last + 1)
        }
        // Keywords
        keywords.forEach { kw ->
            Regex("\\b$kw\\b").findAll(code).forEach { m ->
                addStyle(SpanStyle(color = p.primary, fontWeight = FontWeight.SemiBold), m.range.first, m.range.last + 1)
            }
        }
        // Numbers
        Regex("\\b\\d+(\\.\\d+)?\\b").findAll(code).forEach { m ->
            addStyle(SpanStyle(color = p.tertiary), m.range.first, m.range.last + 1)
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null
) {
    val p = AgentOsTheme.palette
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(3.5.dp)
                .height(22.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(p.primary, p.auroraAccent)
                    )
                )
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = p.textPrimary
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = p.textMuted
                )
            }
        }
        if (trailing != null) {
            trailing()
        }
    }
}

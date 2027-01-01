package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.ui.theme.BioEmerald
import com.example.ui.theme.CyanSignal
import com.example.ui.theme.GridLine
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.ThermalCoral
import com.example.ui.theme.VioletCouncil

fun roleColor(role: AgentRole): Color = when (role) {
    AgentRole.ARCHITECT -> CyanSignal
    AgentRole.ECOLOGIST -> BioEmerald
    AgentRole.BROKER -> VioletCouncil
    AgentRole.SENTINEL -> SolarAmber
}

fun lifecycleColor(state: AgentLifecycleState): Color = when (state) {
    AgentLifecycleState.RUNNING -> BioEmerald
    AgentLifecycleState.HIBERNATING -> TextMuted
    AgentLifecycleState.QUARANTINED -> SolarAmber
    AgentLifecycleState.TERMINATED -> ThermalCoral
}

fun structureColor(type: StructureType): Color = when (type) {
    StructureType.SOLAR_SPIRE -> CyanSignal
    StructureType.BIO_DOME -> BioEmerald
    StructureType.RELAY_TOWER -> VioletCouncil
    StructureType.STORAGE_VAULT -> SolarAmber
}

@Composable
fun HudPanel(
    modifier: Modifier = Modifier,
    borderColor: Color = GridLine,
    backgroundColor: Color = ObsidianSurface,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier,
        color = backgroundColor,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, borderColor.copy(alpha = 0.72f))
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
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(accent.copy(alpha = 0.14f))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (showDot) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(accent)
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
                colors = listOf(accent.copy(alpha = 0.28f), accent.copy(alpha = 0.02f))
            )
        )
        drawPath(
            path = linePath,
            color = accent,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
        val lastY = size.height - ((values.last() - minVal) / (maxVal - minVal)).coerceIn(0f, 1f) * (size.height - 6.dp.toPx()) - 3.dp.toPx()
        drawCircle(
            color = accent,
            radius = 3.5.dp.toPx(),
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
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(66.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(66.dp)) {
                val stroke = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                drawArc(
                    color = ObsidianElevated,
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = Offset(4.dp.toPx(), 4.dp.toPx()),
                    size = Size(size.width - 8.dp.toPx(), size.height - 8.dp.toPx()),
                    style = stroke
                )
                drawArc(
                    color = accent,
                    startAngle = 135f,
                    sweepAngle = 270f * (value.coerceIn(0f, 100f) / 100f),
                    useCenter = false,
                    topLeft = Offset(4.dp.toPx(), 4.dp.toPx()),
                    size = Size(size.width - 8.dp.toPx(), size.height - 8.dp.toPx()),
                    style = stroke
                )
            }
            Text(
                text = "${value.toInt()}",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = TextPrimary
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted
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
    accent: Color = CyanSignal
) {
    val context = LocalContext.current
    HudPanel(modifier = modifier.fillMaxWidth()) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianElevated.copy(alpha = 0.7f))
                    .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = accent
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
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
                        tint = TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianVoid.copy(alpha = 0.85f))
                    .horizontalScroll(rememberScrollState())
                    .padding(14.dp)
            ) {
                Text(
                    text = highlightCode(code),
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

private fun highlightCode(code: String): AnnotatedString {
    val keywords = listOf("interface", "number", "string", "boolean", "Array", "null", "true", "false")
    return buildAnnotatedString {
        append(code)
        addStyle(SpanStyle(color = TextPrimary), 0, code.length)

        // Strings
        Regex("\"[^\"]*\"").findAll(code).forEach { m ->
            addStyle(SpanStyle(color = BioEmerald), m.range.first, m.range.last + 1)
        }
        // Comments
        Regex("//[^\\n]*").findAll(code).forEach { m ->
            addStyle(SpanStyle(color = TextMuted), m.range.first, m.range.last + 1)
        }
        // Keywords
        keywords.forEach { kw ->
            Regex("\\b$kw\\b").findAll(code).forEach { m ->
                addStyle(SpanStyle(color = CyanSignal, fontWeight = FontWeight.SemiBold), m.range.first, m.range.last + 1)
            }
        }
        // Numbers
        Regex("\\b\\d+(\\.\\d+)?\\b").findAll(code).forEach { m ->
            addStyle(SpanStyle(color = SolarAmber), m.range.first, m.range.last + 1)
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
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(18.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(CyanSignal)
        )
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
        }
        if (trailing != null) {
            trailing()
        }
    }
}

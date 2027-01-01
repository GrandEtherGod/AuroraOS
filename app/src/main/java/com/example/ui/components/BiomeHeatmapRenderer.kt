package com.example.ui.components

import android.graphics.Paint
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.StructureType
import com.example.model.TileBiome
import com.example.model.WorldState
import com.example.model.WorldTile
import com.example.ui.theme.AgentOsPalette
import com.example.ui.theme.AgentOsTheme
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

enum class HeatmapMode(val shortLabel: String) {
    OFF("OFF"),
    TEMP("TEMP"),
    CHEMICAL("CHEM");

    fun next(): HeatmapMode = when (this) {
        OFF -> TEMP
        TEMP -> CHEMICAL
        CHEMICAL -> OFF
    }
}

private fun tileTemperatureK(tile: WorldTile, world: WorldState): Float {
    val ambient = world.biosphere.chemistry.ambientTempK
    val biomeOffset = when (tile.biome) {
        TileBiome.SCORCHED -> 28f
        TileBiome.BASALT -> 9f
        TileBiome.CRYSTAL_VEIN -> -4f
        TileBiome.MEADOW -> -3f
        TileBiome.WETLAND -> -11f
    }
    var structOffset = 0f
    for (s in world.structures) {
        val d = hypot((s.gx - tile.gx).toFloat(), (s.gz - tile.gz).toFloat())
        if (d <= 2.4f) {
            val falloff = (1f - d / 2.6f).coerceIn(0f, 1f)
            structOffset += when (s.type) {
                StructureType.SOLAR_SPIRE -> 11f * falloff
                StructureType.BIO_DOME -> -9f * falloff
                StructureType.RELAY_TOWER -> 3.5f * falloff
                StructureType.STORAGE_VAULT -> 1.5f * falloff
            }
        }
    }
    val elevCool = -(tile.elevation - 0.5f) * 6.5f
    return (ambient + biomeOffset + structOffset + elevCool).coerceIn(262f, 352f)
}

private fun dominantChemicalForTile(tile: WorldTile): Pair<String, Color> = when (tile.biome) {
    TileBiome.SCORCHED -> "Fe·S" to Color(0xFFFF6B4A)
    TileBiome.CRYSTAL_VEIN -> "Si·RNA" to Color(0xFFC084FC)
    TileBiome.WETLAND -> "H₂O·AA" to Color(0xFF2DD4BF)
    TileBiome.MEADOW -> if (tile.floraDensity > 0.55f) "O₂·ATP" to Color(0xFF34D399) else "CH₄·N" to Color(0xFFFBBF24)
    TileBiome.BASALT -> "C·CO₂" to Color(0xFF60A5FA)
}

private fun temperatureColor(tempK: Float): Color {
    // Cool deep cyan (265K) -> emerald (288K) -> amber (308K) -> thermal crimson (340K+)
    val norm = ((tempK - 265f) / 78f).coerceIn(0f, 1f)
    return when {
        norm < 0.35f -> {
            val f = norm / 0.35f
            Color(
                red = 0.08f + f * 0.08f,
                green = 0.55f + f * 0.32f,
                blue = 0.96f - f * 0.25f,
                alpha = 0.56f
            )
        }
        norm < 0.68f -> {
            val f = (norm - 0.35f) / 0.33f
            Color(
                red = 0.16f + f * 0.80f,
                green = 0.87f - f * 0.12f,
                blue = 0.71f - f * 0.58f,
                alpha = 0.58f
            )
        }
        else -> {
            val f = (norm - 0.68f) / 0.32f
            Color(
                red = 0.96f + f * 0.04f,
                green = 0.75f - f * 0.52f,
                blue = 0.13f + f * 0.14f,
                alpha = 0.64f
            )
        }
    }
}

/**
 * Draws an interactive isometric biome temperature (Kelvin) or chemical composition
 * heatmap overlay directly across the terrain surface of the 3D viewport.
 */
fun DrawScope.drawBiomeHeatmapOverlay(
    world: WorldState,
    mode: HeatmapMode,
    project: (Float, Float, Float) -> Offset,
    zoom: Float,
    pulse: Float,
    palette: AgentOsPalette,
    valuePaint: Paint
) {
    if (mode == HeatmapMode.OFF) return
    val half = 0.49f
    val shimmer = 0.88f + 0.12f * sin(pulse * 2f * Math.PI.toFloat())

    world.tiles.forEach { tile ->
        val topY = tile.elevation + 0.025f
        val p00 = project(tile.gx - half, topY, tile.gz - half)
        val p10 = project(tile.gx + half, topY, tile.gz - half)
        val p11 = project(tile.gx + half, topY, tile.gz + half)
        val p01 = project(tile.gx - half, topY, tile.gz + half)
        val diamond = Path().apply {
            moveTo(p00.x, p00.y)
            lineTo(p10.x, p10.y)
            lineTo(p11.x, p11.y)
            lineTo(p01.x, p01.y)
            close()
        }

        val (cellColor, labelText) = when (mode) {
            HeatmapMode.TEMP -> {
                val tk = tileTemperatureK(tile, world)
                val col = temperatureColor(tk)
                col to "${tk.roundToInt()}K"
            }
            HeatmapMode.CHEMICAL -> {
                val (formula, baseCol) = dominantChemicalForTile(tile)
                val potency = (0.36f + tile.fertility * 0.25f + tile.energyDeposit * 0.20f).coerceIn(0.32f, 0.72f)
                baseCol.copy(alpha = potency * shimmer) to formula
            }
            HeatmapMode.OFF -> return
        }

        drawPath(path = diamond, color = cellColor)
        drawPath(
            path = diamond,
            color = Color.White.copy(alpha = if (mode == HeatmapMode.TEMP) 0.22f else 0.30f),
            style = Stroke(width = 0.9f)
        )

        // Draw crisp micro-labels on alternating or salient cells when zoomed comfortably
        val showLabel = zoom >= 0.72f && (
            (tile.gx + tile.gz) % 2 == 0 ||
                tile.biome == TileBiome.CRYSTAL_VEIN ||
                tile.biome == TileBiome.SCORCHED
            )
        if (showLabel) {
            val center = project(tile.gx.toFloat(), topY + 0.02f, tile.gz.toFloat())
            drawContext.canvas.nativeCanvas.drawText(
                labelText,
                center.x,
                center.y + 4f,
                valuePaint
            )
        }
    }
}

@Composable
fun HeatmapLegendChip(
    mode: HeatmapMode,
    modifier: Modifier = Modifier
) {
    if (mode == HeatmapMode.OFF) return
    val p = AgentOsTheme.palette
    Surface(
        color = p.surfaceOverlay.copy(alpha = 0.80f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, (if (mode == HeatmapMode.TEMP) p.tertiary else p.secondary).copy(alpha = 0.55f)),
        modifier = modifier.testTag("heatmap_legend_chip")
    ) {
        if (mode == HeatmapMode.TEMP) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("265K", style = MaterialTheme.typography.labelSmall, color = Color(0xFF38BDF8))
                Box(
                    modifier = Modifier
                        .width(68.dp)
                        .height(6.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(0xFF148DF5),
                                    Color(0xFF2DDE9A),
                                    Color(0xFFF5BF21),
                                    Color(0xFFFF3B45)
                                )
                            )
                        )
                )
                Text("345K", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = Color(0xFFFF5C5C))
            }
        } else {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Fe·S", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = Color(0xFFFF6B4A))
                Text("Si·RNA", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = Color(0xFFC084FC))
                Text("H₂O·AA", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = Color(0xFF2DD4BF))
                Text("O₂·ATP", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = Color(0xFF34D399))
            }
        }
    }
}

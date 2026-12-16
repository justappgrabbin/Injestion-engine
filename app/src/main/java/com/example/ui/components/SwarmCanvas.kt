package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.state.HexCellUi
import com.example.ui.state.SwarmFormationUi
import com.example.ui.state.SwarmParticleUi
import com.example.ui.theme.AmberAutomata
import com.example.ui.theme.CyanSwarm
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.IndigoOntology
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val AXIS_LABELS = listOf("Movement", "Evolution", "Being", "Design", "Space")

@Composable
fun SwarmAndHexObservatoryCanvas(
    particles: List<SwarmParticleUi>,
    formations: List<SwarmFormationUi>,
    hexCells: List<HexCellUi>,
    modifier: Modifier = Modifier
) {
    var showHexMesh by remember { mutableStateOf(false) }
    var xAxisIdx by remember { mutableIntStateOf(0) } // Movement
    var yAxisIdx by remember { mutableIntStateOf(4) } // Space

    val surfaceBg = MaterialTheme.colorScheme.surface
    val borderCol = MaterialTheme.colorScheme.outline
    val gridCol = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(surfaceBg)
            .border(1.dp, borderCol, MaterialTheme.shapes.large)
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = if (showHexMesh) "Hexagram Mesh Automata" else "5D Swarm Projection",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (showHexMesh) {
                        "${hexCells.size} active lattice cells"
                    } else {
                        "${AXIS_LABELS[xAxisIdx]} × ${AXIS_LABELS[yAxisIdx]} · ${particles.size} units · ${formations.size} formations"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = labelColor
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !showHexMesh,
                    onClick = { showHexMesh = false },
                    label = { Text("5D Swarm") },
                    modifier = Modifier.testTag("canvas_mode_swarm")
                )
                FilterChip(
                    selected = showHexMesh,
                    onClick = { showHexMesh = true },
                    label = { Text("Hex Mesh") },
                    modifier = Modifier.testTag("canvas_mode_hex")
                )
            }
        }

        if (!showHexMesh) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = xAxisIdx == 0 && yAxisIdx == 4,
                    onClick = { xAxisIdx = 0; yAxisIdx = 4 },
                    label = { Text("M × S") }
                )
                FilterChip(
                    selected = xAxisIdx == 1 && yAxisIdx == 3,
                    onClick = { xAxisIdx = 1; yAxisIdx = 3 },
                    label = { Text("E × D") }
                )
                FilterChip(
                    selected = xAxisIdx == 2 && yAxisIdx == 4,
                    onClick = { xAxisIdx = 2; yAxisIdx = 4 },
                    label = { Text("B × S") }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            IndigoOntology.copy(alpha = 0.14f),
                            MaterialTheme.colorScheme.background
                        )
                    )
                )
        ) {
            if ((!showHexMesh && particles.isEmpty()) || (showHexMesh && hexCells.isEmpty())) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Swarm space awaiting ingestion",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Ingest rulesets, files, or run Live Validation to observe emergence.",
                        style = MaterialTheme.typography.bodySmall,
                        color = labelColor
                    )
                }
            } else {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val pad = 24f

                    // Subtle coordinate grid
                    for (i in 1..3) {
                        val gx = pad + (w - 2 * pad) * (i / 4f)
                        val gy = pad + (h - 2 * pad) * (i / 4f)
                        drawLine(gridCol, Offset(gx, pad), Offset(gx, h - pad), strokeWidth = 1f)
                        drawLine(gridCol, Offset(pad, gy), Offset(w - pad, gy), strokeWidth = 1f)
                    }

                    if (showHexMesh) {
                        val hexRadius = 26f
                        val cx = w / 2f
                        val cy = h / 2f
                        for (cell in hexCells) {
                            val px = cx + hexRadius * 1.732f * (cell.q + cell.r / 2f)
                            val py = cy + hexRadius * 1.5f * cell.r
                            val path = Path()
                            for (corner in 0 until 6) {
                                val angle = (PI / 3.0 * corner) + (PI / 6.0)
                                val vx = px + (hexRadius * 0.9f) * cos(angle).toFloat()
                                val vy = py + (hexRadius * 0.9f) * sin(angle).toFloat()
                                if (corner == 0) path.moveTo(vx, vy) else path.lineTo(vx, vy)
                            }
                            path.close()
                            val fillCol = if (cell.occupantCount > 0) {
                                AmberAutomata.copy(alpha = 0.25f + (cell.resonance * 0.35f).coerceIn(0f, 0.5f))
                            } else {
                                CyanSwarm.copy(alpha = 0.14f)
                            }
                            drawPath(path, color = fillCol)
                            drawPath(path, color = AmberAutomata.copy(alpha = 0.7f), style = Stroke(width = 2f))

                            // Draw 6-bit hexagram state spokes inside active cell
                            for (bit in 0 until 6) {
                                if (((cell.hexState shr bit) and 1) == 1) {
                                    val ang = (PI / 3.0 * bit)
                                    drawLine(
                                        color = CyanSwarm,
                                        start = Offset(px, py),
                                        end = Offset(
                                            px + (hexRadius * 0.52f) * cos(ang).toFloat(),
                                            py + (hexRadius * 0.52f) * sin(ang).toFloat()
                                        ),
                                        strokeWidth = 2.2f
                                    )
                                }
                            }
                        }
                    } else {
                        // Draw formation resonance halos
                        for (form in formations) {
                            val fx = pad + (w - 2 * pad) * form.centroid5D.getOrElse(xAxisIdx) { 0.5f }
                            val fy = h - pad - (h - 2 * pad) * form.centroid5D.getOrElse(yAxisIdx) { 0.5f }
                            drawCircle(
                                color = EmeraldVerified.copy(alpha = 0.16f),
                                radius = 34f + form.coherence * 18f,
                                center = Offset(fx, fy)
                            )
                            drawCircle(
                                color = EmeraldVerified.copy(alpha = 0.65f),
                                radius = 34f + form.coherence * 18f,
                                center = Offset(fx, fy),
                                style = Stroke(width = 1.6f)
                            )
                        }

                        // Draw particles
                        for (p in particles) {
                            val px = pad + (w - 2 * pad) * p.position5D.getOrElse(xAxisIdx) { 0.5f }
                            val py = h - pad - (h - 2 * pad) * p.position5D.getOrElse(yAxisIdx) { 0.5f }
                            val col = when (p.state) {
                                "crystallized" -> EmeraldVerified
                                "bonding" -> AmberAutomata
                                "resonating" -> CyanSwarm
                                "dormant" -> Color.Gray
                                else -> IndigoOntology
                            }
                            val radius = 5f + (p.resonance * 6f)
                            drawCircle(color = col.copy(alpha = 0.25f), radius = radius * 1.9f, center = Offset(px, py))
                            drawCircle(color = col, radius = radius, center = Offset(px, py))
                        }
                    }
                }
            }
        }
    }
}

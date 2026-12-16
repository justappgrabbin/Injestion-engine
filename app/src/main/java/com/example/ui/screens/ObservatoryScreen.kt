package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BubbleChart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.SwarmAndHexObservatoryCanvas
import com.example.ui.state.AutoMindUiState
import com.example.ui.theme.AmberAutomata
import com.example.ui.theme.CyanSwarm
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.IndigoOntology

@Composable
fun ObservatoryScreen(
    state: AutoMindUiState,
    onStepSwarm: () -> Unit,
    onRevisitUnresolved: () -> Unit,
    onRunValidation: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SwarmAndHexObservatoryCanvas(
                particles = state.swarmParticles,
                formations = state.swarmFormations,
                hexCells = state.hexMeshCells
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onStepSwarm,
                    enabled = state.isEngineReady && !state.isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("step_swarm_button")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = "Step Swarm")
                    Spacer(Modifier.width(4.dp))
                    Text("Step Swarm")
                }

                FilledTonalButton(
                    onClick = onRevisitUnresolved,
                    enabled = state.isEngineReady && !state.isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("revisit_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Revisit Unresolved")
                    Spacer(Modifier.width(4.dp))
                    Text("Revisit (${state.stats.ontologyPartial + state.stats.ontologyUnresolved})")
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onRunValidation,
                enabled = state.isEngineReady && !state.isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("validation_button")
            ) {
                Icon(Icons.Filled.Science, contentDescription = "Run Live Validation")
                Spacer(Modifier.width(8.dp))
                Text("Run Unseen-Corpus Learning Validation")
            }
        }

        state.validationResult?.let { valRes ->
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(
                                Icons.Filled.CheckCircle,
                                contentDescription = "Validation status",
                                tint = if (valRes.passed) EmeraldVerified else AmberAutomata
                            )
                            Text(
                                text = if (valRes.passed) "Empirical Learning Verified (Pure JS)" else "Validation Completed",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Text(
                            text = "5D Address: ${valRes.beforeAddress} (${valRes.beforeStatus}) -> ${valRes.afterAddress} (${valRes.afterStatus})",
                            style = MaterialTheme.typography.labelMedium,
                            color = CyanSwarm
                        )
                        Text(
                            text = "Rules: ${valRes.beforeRules} -> ${valRes.afterRules} (+${valRes.inferredRules} inferred) · Capabilities: ${valRes.beforeCaps} -> ${valRes.afterCaps} · HAL Hits: ${valRes.beforeHalHits} -> ${valRes.afterHalHits} · Formations: ${valRes.formationsCreated}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Stats Matrix
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("System Telemetry", style = MaterialTheme.typography.titleMedium)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile(
                        title = "Rules",
                        value = "${state.stats.rulesTotal}",
                        sub = "${state.stats.rulesExplicit} exp · ${state.stats.rulesEmpirical} emp · ${state.stats.rulesInferred} inf",
                        accent = AmberAutomata,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        title = "Capabilities",
                        value = "${state.stats.executableCapsCount}/${state.stats.knownOpsCount}",
                        sub = "${state.stats.automataCount} Automata units",
                        accent = CyanSwarm,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile(
                        title = "HAL & Spacetime",
                        value = "${state.stats.halVocab} terms",
                        sub = "${state.stats.spacetimeNodes} nodes · ${state.stats.spacetimeEdges} edges",
                        accent = IndigoOntology,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        title = "5D Addresses",
                        value = "${state.stats.ontologyResolved} resolved",
                        sub = "${state.stats.ontologyPartial} partial · ${state.stats.ontologyUnresolved} unresolved",
                        accent = EmeraldVerified,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 14-Stage Continuous Development Cycle
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = "Cycle", tint = CyanSwarm)
                        Text(
                            text = "14-Stage Development Cycle (${state.cycleCounter} runs)",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    val activeStages = state.latestCycle?.stages
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        state.cycleStages.forEachIndexed { idx, stageName ->
                            val stageTrace = activeStages?.getOrNull(idx)
                            Column(
                                modifier = Modifier
                                    .width(126.dp)
                                    .clip(MaterialTheme.shapes.small)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(8.dp)
                            ) {
                                Text(
                                    text = "${idx + 1}. $stageName",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (stageTrace != null) EmeraldVerified else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = stageTrace?.detail ?: "Ready",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2
                                )
                            }
                        }
                    }
                }
            }
        }

        // Emerged Swarm Formations
        if (state.swarmFormations.isNotEmpty()) {
            item {
                Text("Emergent Swarm Formations", style = MaterialTheme.typography.titleMedium)
            }
            items(state.swarmFormations.size) { index ->
                val f = state.swarmFormations[index]
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, EmeraldVerified.copy(alpha = 0.45f), MaterialTheme.shapes.medium)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.BubbleChart, contentDescription = "Formation", tint = EmeraldVerified)
                                Text(f.name, style = MaterialTheme.typography.titleSmall)
                            }
                            Text(
                                text = "coherence ${(f.coherence * 100).toInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldVerified
                            )
                        }
                        Text(
                            text = "Members: ${f.memberLabels.joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (f.emergedRuleId != null) {
                            Text(
                                text = "Promoted empirical rule: ${f.emergedRuleId}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberAutomata
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(
    title: String,
    value: String,
    sub: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = accent)
        Text(value, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
        Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

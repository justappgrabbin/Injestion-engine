package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.state.AutoMindUiState
import com.example.ui.theme.AmberAutomata
import com.example.ui.theme.CoralContradiction
import com.example.ui.theme.CyanSwarm
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.IndigoOntology

@Composable
fun AutomataRulesScreen(
    state: AutoMindUiState,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Rulesets, 1 = Automata & Capabilities, 2 = Hypotheses

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                label = { Text("Rules (${state.rulesList.size})") },
                modifier = Modifier.testTag("tab_rules")
            )
            FilterChip(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                label = { Text("Automata (${state.automataList.size})") },
                modifier = Modifier.testTag("tab_automata")
            )
            FilterChip(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                label = { Text("Hypotheses (${state.hypothesesList.size})") },
                modifier = Modifier.testTag("tab_hypotheses")
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (selectedTab) {
                0 -> {
                    if (state.rulesList.isEmpty()) {
                        item {
                            EmptySectionCard(
                                title = "No Acquired Rules Yet",
                                body = "Ingest a ruleset DSL, JSON schema, or recurring corpus in the Ingest tab to populate explicit, empirical, and inferred rules."
                            )
                        }
                    } else {
                        items(state.rulesList.size) { index ->
                            val r = state.rulesList[index]
                            val badgeColor = when (r.epistemicStatus) {
                                "explicit" -> CyanSwarm
                                "empirical" -> AmberAutomata
                                "inferred" -> EmeraldVerified
                                else -> IndigoOntology
                            }
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(r.name, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = "${r.epistemicStatus.uppercase()} · ${r.type}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = badgeColor
                                        )
                                    }
                                    Text(r.sourceText, style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        text = "JS: ${r.executableJS}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Confidence ${(r.confidence * 100).toInt()}% · Evidence ${r.evidenceCount} · Executions ${r.executions}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = badgeColor
                                    )
                                }
                            }
                        }
                    }
                }
                1 -> {
                    item {
                        Text(
                            text = "Knowledge vs. Executable Capabilities (${state.stats.executableCapsCount} executable / ${state.stats.knownOpsCount} known)",
                            style = MaterialTheme.typography.titleSmall,
                            color = CyanSwarm
                        )
                    }
                    items(state.knownOperations.size) { index ->
                        val op = state.knownOperations[index]
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(op.name, style = MaterialTheme.typography.labelMedium)
                                    Text(
                                        op.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = if (op.hasExecutableCapability) "EXECUTABLE" else "KNOWLEDGE ONLY",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (op.hasExecutableCapability) EmeraldVerified else AmberAutomata
                                )
                            }
                        }
                    }
                    item {
                        Text("Hexagram Mesh Automata Units", style = MaterialTheme.typography.titleSmall, color = AmberAutomata)
                    }
                    items(state.automataList.size) { index ->
                        val a = state.automataList[index]
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(a.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = if (a.verified) "VERIFIED" else "CANDIDATE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (a.verified) EmeraldVerified else AmberAutomata
                                    )
                                }
                                Text(
                                    text = "Hex(${a.q}, ${a.r}) · 6-bit state: ${a.hexState.toString(2).padStart(6, '0')} · ${if (a.isComposite) "Composite" else "Primitive"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = IndigoOntology
                                )
                                Text(
                                    text = "Pipeline: ${a.pipeline.joinToString(" -> ")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Runs: ${a.executionCount} (${a.successCount} passed)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyanSwarm
                                )
                            }
                        }
                    }
                }
                else -> {
                    if (state.hypothesesList.isEmpty()) {
                        item {
                            EmptySectionCard(
                                title = "No Hypotheses Generated Yet",
                                body = "Ingest related documents or rulesets so the Reflection engine can detect recurring patterns and test hypotheses."
                            )
                        }
                    } else {
                        items(state.hypothesesList.size) { index ->
                            val h = state.hypothesesList[index]
                            val statusCol = when (h.status) {
                                "promoted" -> EmeraldVerified
                                "refuted" -> CoralContradiction
                                else -> AmberAutomata
                            }
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(h.id, style = MaterialTheme.typography.labelMedium, color = statusCol)
                                        Text(
                                            text = "${h.status.uppercase()} (${(h.confidence * 100).toInt()}%)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = statusCol
                                        )
                                    }
                                    Text(h.statement, style = MaterialTheme.typography.bodyMedium)
                                    h.reasoningTrace.forEach { trace ->
                                        Text(
                                            text = "• $trace",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptySectionCard(title: String, body: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

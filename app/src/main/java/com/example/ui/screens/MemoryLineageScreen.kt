package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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

@Composable
fun MemoryLineageScreen(
    state: AutoMindUiState,
    onExportKb: () -> Unit,
    onImportKb: () -> Unit,
    onResetKb: () -> Unit,
    modifier: Modifier = Modifier
) {
    var confirmReset by remember { mutableStateOf(false) }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset Knowledge Base?") },
            text = { Text("This clears all acquired rules, HAL vectors, Semantic Spacetime links, 5D addresses, and swarm formations.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    onResetKb()
                }) {
                    Text("Reset", color = CoralContradiction)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text("Cancel") }
            }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Persistent Knowledge Base & Recovery", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "State is automatically preserved on device. Export a full JSON snapshot to back up or transfer all rules, HAL matrices, Spacetime graphs, Automata capabilities, and developmental lineage.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onExportKb,
                            enabled = state.isEngineReady && !state.isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_kb_button")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = "Export")
                            Spacer(Modifier.width(6.dp))
                            Text("Export JSON")
                        }
                        OutlinedButton(
                            onClick = onImportKb,
                            enabled = state.isEngineReady && !state.isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("import_kb_button")
                        ) {
                            Icon(Icons.Filled.UploadFile, contentDescription = "Import")
                            Spacer(Modifier.width(6.dp))
                            Text("Restore JSON")
                        }
                    }
                    OutlinedButton(
                        onClick = { confirmReset = true },
                        enabled = state.isEngineReady && !state.isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reset_kb_button")
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Reset KB", tint = CoralContradiction)
                        Spacer(Modifier.width(6.dp))
                        Text("Reset Knowledge Base", color = CoralContradiction)
                    }
                }
            }
        }

        item {
            Text("Ingested Artifacts & Provenance (${state.artifactsList.size})", style = MaterialTheme.typography.titleMedium)
        }
        if (state.artifactsList.isEmpty()) {
            item {
                Text(
                    text = "No artifacts ingested yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(state.artifactsList.size) { index ->
                val a = state.artifactsList[index]
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(a.title, style = MaterialTheme.typography.titleSmall)
                            Text(a.modality.uppercase(), style = MaterialTheme.typography.labelSmall, color = CyanSwarm)
                        }
                        Text(
                            text = "5D: ${a.addressCode} (${a.addressStatus}) · hash:${a.contentHash}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (a.addressStatus == "resolved") EmeraldVerified else AmberAutomata
                        )
                        if (a.topTokens.isNotEmpty()) {
                            Text(
                                text = "Concepts: ${a.topTokens.take(8).joinToString(", ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        a.unsupportedNotes.forEach { note ->
                            Text(
                                text = "Notice: $note",
                                style = MaterialTheme.typography.labelSmall,
                                color = CoralContradiction
                            )
                        }
                    }
                }
            }
        }

        item {
            Text("Developmental Lineage (${state.revisions.size} revisions)", style = MaterialTheme.typography.titleMedium)
        }
        items(state.revisions.size) { index ->
            val rev = state.revisions[index]
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Rev #${rev.revision} · ${rev.title}", style = MaterialTheme.typography.labelMedium)
                    Text(
                        text = "${rev.cycleId} · ${rev.addressCode} · Rules=${rev.rulesCount} · Formations=${rev.formationsCount}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

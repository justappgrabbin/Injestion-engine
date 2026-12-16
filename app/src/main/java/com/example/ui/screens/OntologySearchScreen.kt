package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.state.AutoMindUiState
import com.example.ui.state.OntologyAddressUi
import com.example.ui.theme.AmberAutomata
import com.example.ui.theme.CoralContradiction
import com.example.ui.theme.CyanSwarm
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.IndigoOntology

@Composable
fun OntologySearchScreen(
    state: AutoMindUiState,
    onSearch: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("all") }

    val filteredAddresses = remember(state.addressesList, statusFilter) {
        if (statusFilter == "all") state.addressesList
        else state.addressesList.filter { it.status == statusFilter }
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
                    Text("HAL Vector, Semantic Spacetime & 5D Retrieval", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            label = { Text("Query concepts, relations, or 5D addresses") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("search_input")
                        )
                        Button(
                            onClick = { onSearch(query) },
                            enabled = state.isEngineReady && query.isNotBlank(),
                            modifier = Modifier.testTag("search_button")
                        ) {
                            Icon(Icons.Filled.Search, contentDescription = "Search")
                        }
                    }
                }
            }
        }

        state.searchResult?.let { sr ->
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Search Results for '${sr.query}'", style = MaterialTheme.typography.titleSmall, color = CyanSwarm)

                        Text("HAL Associative Vector Hits (${sr.halHits.size})", style = MaterialTheme.typography.labelMedium, color = AmberAutomata)
                        if (sr.halHits.isEmpty()) {
                            Text("No HAL matches yet.", style = MaterialTheme.typography.bodySmall)
                        } else {
                            sr.halHits.take(6).forEach { hit ->
                                Text(
                                    text = "• ${hit.term} (sim=${hit.similarity}, freq=${hit.frequency}) -> [${hit.associations.joinToString(", ")}]",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }

                        Text("Semantic Spacetime Traversal (${sr.traversalPaths.size} paths)", style = MaterialTheme.typography.labelMedium, color = IndigoOntology)
                        if (sr.traversalPaths.isEmpty()) {
                            Text("No Spacetime graph paths matched.", style = MaterialTheme.typography.bodySmall)
                        } else {
                            sr.traversalPaths.take(6).forEach { p ->
                                Text(
                                    text = "• ${p.from} -[${p.relation}]-> ${p.to} (conf=${p.confidence})",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }
        }

        if (state.behaviorProfiles.isNotEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
                        .testTag("discovered_behaviors_card")
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Discovered Subject Behaviors Shaping 5D Addressing",
                            style = MaterialTheme.typography.titleSmall,
                            color = EmeraldVerified
                        )
                        state.behaviorProfiles.forEach { prof ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(prof.label, style = MaterialTheme.typography.labelMedium, color = CyanSwarm)
                                    Text(
                                        text = "${(prof.strength * 100).toInt()}% · ${prof.observations}x",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AmberAutomata
                                    )
                                }
                                Text(prof.evidenceSummary, style = MaterialTheme.typography.bodySmall)
                                if (prof.sampleFamilies.isNotEmpty()) {
                                    Text(
                                        text = "Root families: ${prof.sampleFamilies.take(3).joinToString(" | ")}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (prof.topAffixes.isNotEmpty()) {
                                    Text(
                                        text = "Recurring affixes: ${prof.topAffixes.take(5).joinToString(", ")}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = IndigoOntology
                                    )
                                }
                                if (prof.sampleChains.isNotEmpty()) {
                                    Text(
                                        text = "Directed flow chains: ${prof.sampleChains.take(3).joinToString(" | ")}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("5D Ontological Addresses (M · E · B · D · S)", style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("all" to "All", "resolved" to "Resolved", "partial" to "Partial", "unresolved" to "Unresolved").forEach { (k, label) ->
                    FilterChip(
                        selected = statusFilter == k,
                        onClick = { statusFilter = k },
                        label = { Text(label) }
                    )
                }
            }
        }

        if (filteredAddresses.isEmpty()) {
            item {
                Text(
                    text = "No ontological addresses match the active filter.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(filteredAddresses.size) { index ->
                OntologyAddressCard(filteredAddresses[index])
            }
        }
    }
}

@Composable
private fun OntologyAddressCard(addr: OntologyAddressUi) {
    val statusColor = when (addr.status) {
        "resolved" -> EmeraldVerified
        "partial" -> AmberAutomata
        else -> CoralContradiction
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(addr.label, style = MaterialTheme.typography.titleSmall)
                Text(addr.status.uppercase(), style = MaterialTheme.typography.labelSmall, color = statusColor)
            }
            Text(
                text = addr.addressCode,
                style = MaterialTheme.typography.labelMedium,
                color = CyanSwarm
            )
            if (addr.behavioralBasis.isNotEmpty()) {
                Text(
                    text = "Behavioral Basis: ${addr.behavioralBasis.joinToString(" · ")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldVerified
                )
            }
            addr.dimensions.forEach { d ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            text = "${d.name}: ${d.descriptor}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (d.resolved) MaterialTheme.colorScheme.onSurface else AmberAutomata
                        )
                        Text(
                            text = if (d.resolved) "${(d.score * 100).toInt()}%" else "UNRESOLVED",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (d.resolved) IndigoOntology else AmberAutomata
                        )
                    }
                    LinearProgressIndicator(
                        progress = { d.score.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                        color = if (d.resolved) IndigoOntology else AmberAutomata
                    )
                    if (d.rationales.isNotEmpty()) {
                        Text(
                            text = d.rationales.take(2).joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

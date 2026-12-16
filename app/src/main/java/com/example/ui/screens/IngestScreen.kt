package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PlayForWork
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import com.example.ui.theme.AmberAutomata
import com.example.ui.theme.CyanSwarm
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.IndigoOntology

@Composable
fun IngestScreen(
    state: AutoMindUiState,
    onPickFile: () -> Unit,
    onPickImage: () -> Unit,
    onIngestText: (title: String, content: String, modality: String, isRuleset: Boolean) -> Unit,
    onUpdateSettings: (bookMode: Boolean, autoDiscover: Boolean, behavioralAddressing: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var selectedModality by remember { mutableStateOf("ruleset") }

    val modalities = listOf(
        "ruleset" to "Ruleset DSL",
        "text" to "Book / Text",
        "json" to "JSON",
        "csv" to "CSV / Table",
        "code" to "Source Code"
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            val settings = state.engineSettings
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = "Book and Behavioral Addressing Settings",
                            tint = CyanSwarm
                        )
                        Text("Book Extraction & Behavioral Addressing", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Configure how books and documents are chunked and whether unnamed subject behaviors (such as root/affix transformations and sequential spacetime topology) shape 5D ontological addressing.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    SettingSwitchRow(
                        title = "Book & Chapter Extraction Mode",
                        subtitle = "Split EPUB, PDF, TXT, Markdown & long texts along chapters/sections with sequential FOLLOWS links",
                        checked = settings.bookModeEnabled,
                        enabled = state.isEngineReady && !state.isBusy,
                        tag = "setting_book_mode",
                        onToggle = { next ->
                            onUpdateSettings(next, settings.autoDiscoverBehaviors, settings.behavioralAddressing)
                        }
                    )

                    SettingSwitchRow(
                        title = "Auto-Discover Unnamed Subject Behaviors",
                        subtitle = "Identify structural root/affix families and directional state/containment topology without topic keywords",
                        checked = settings.autoDiscoverBehaviors,
                        enabled = state.isEngineReady && !state.isBusy,
                        tag = "setting_auto_discover_behaviors",
                        onToggle = { next ->
                            onUpdateSettings(settings.bookModeEnabled, next, settings.behavioralAddressing)
                        }
                    )

                    SettingSwitchRow(
                        title = "Build 5D Addresses from Discovered Behaviors",
                        subtitle = "Promote empirical behavioral profiles into inferred addressing rules driving M·E·B·D·S coordinates",
                        checked = settings.behavioralAddressing,
                        enabled = state.isEngineReady && !state.isBusy,
                        tag = "setting_behavioral_addressing",
                        onToggle = { next ->
                            onUpdateSettings(settings.bookModeEnabled, settings.autoDiscoverBehaviors, next)
                        }
                    )

                    if (state.behaviorProfiles.isNotEmpty()) {
                        Text(
                            text = "Active discovered behaviors: ${state.behaviorProfiles.joinToString(" · ") { "${it.label} (${(it.strength * 100).toInt()}%)" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldVerified
                        )
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.MenuBook,
                            contentDescription = "Books and Multimodal Ingestion",
                            tint = IndigoOntology
                        )
                        Text("Books, Archives & Multimodal Files", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Supports EPUB/PDF/TXT/Markdown books, ZIP/APK archives (recursive), CSV spreadsheets, JSON, code, audio/video telemetry, and images via Photo Picker.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onPickFile,
                            enabled = state.isEngineReady && !state.isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("pick_file_button")
                        ) {
                            Icon(Icons.Filled.AttachFile, contentDescription = "Pick Book or File")
                            Spacer(Modifier.width(6.dp))
                            Text("Pick Book / File")
                        }
                        OutlinedButton(
                            onClick = onPickImage,
                            enabled = state.isEngineReady && !state.isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("pick_image_button")
                        ) {
                            Icon(Icons.Filled.Image, contentDescription = "Pick Image")
                            Spacer(Modifier.width(6.dp))
                            Text("Pick Image")
                        }
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Direct Ruleset & Knowledge Input", style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(
                            onClick = {
                                selectedModality = "ruleset"
                                title = "Ontological Resonance Law"
                                content = listOf(
                                    "PRIMITIVE resonance_node : coherent_oscillator",
                                    "RELATION resonance_node EXPRESSES phase_alignment",
                                    "ADDRESS Movement WHEN resonance_node -> kinetic_oscillation",
                                    "ADDRESS Design WHEN phase_alignment -> harmonic_lattice",
                                    "COMPOSE tokenize_structure + mine_bigrams -> HarmonicMiner",
                                    "EMERGE ResonantCluster WHEN resonance >= 0.5"
                                ).joinToString("\n")
                            },
                            modifier = Modifier.testTag("insert_dsl_template_button")
                        ) {
                            Icon(Icons.Filled.AutoFixHigh, contentDescription = "Insert Ruleset Template")
                            Spacer(Modifier.width(4.dp))
                            Text("DSL Template")
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        modalities.forEach { (key, label) ->
                            FilterChip(
                                selected = selectedModality == key,
                                onClick = { selectedModality = key },
                                label = { Text(label) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Artifact or Ruleset Title") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ingest_title_input")
                    )

                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text("Paste ruleset DSL, JSON, CSV, code, or knowledge text") },
                        minLines = 5,
                        maxLines = 10,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ingest_content_input")
                    )

                    Button(
                        onClick = {
                            val isRuleset = selectedModality == "ruleset"
                            val actualModality = if (isRuleset) "text" else selectedModality
                            onIngestText(title, content, actualModality, isRuleset)
                        },
                        enabled = state.isEngineReady && !state.isBusy && content.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ingest_submit_button")
                    ) {
                        Icon(Icons.Filled.PlayForWork, contentDescription = "Ingest and run cycle")
                        Spacer(Modifier.width(8.dp))
                        Text("Ingest & Execute 14-Stage Cycle")
                    }
                }
            }
        }

        if (state.findingsList.isNotEmpty()) {
            item {
                Text("Recent Reflection Findings", style = MaterialTheme.typography.titleMedium)
            }
            items(state.findingsList.size) { index ->
                val f = state.findingsList[index]
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(f.artifactTitle, style = MaterialTheme.typography.titleSmall, color = CyanSwarm)
                        Text(f.summary, style = MaterialTheme.typography.bodySmall)
                        Text(
                            text = "Similarities: ${f.similaritiesCount} · Contradictions: ${f.contradictionsCount} · Promoted rules: ${f.promotedRulesCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberAutomata
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    tag: String,
    onToggle: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(enabled = enabled) { onToggle(!checked) }
            .padding(vertical = 4.dp)
            .testTag(tag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = if (enabled) onToggle else null,
            enabled = enabled
        )
    }
}

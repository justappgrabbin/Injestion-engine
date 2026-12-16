package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Rule
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.ai.ByoApiFormat
import com.example.ai.ByoModelConfig
import com.example.ai.LlmProviderMode
import com.example.firebase.CloudKbSnapshot
import com.example.firebase.CloudRulesetEntry
import com.example.firebase.FirestoreSyncRepository
import com.example.firebase.GoogleSignInButton
import com.example.firebase.signOutUser
import com.example.ui.state.AutoMindUiState
import com.example.ui.state.CloudStreamState
import com.example.ui.state.CloudSyncViewModel
import com.example.ui.state.LlmUiState
import com.example.ui.state.OptionalLlmViewModel
import com.example.ui.theme.AmberAutomata
import com.example.ui.theme.CoralContradiction
import com.example.ui.theme.CyanSwarm
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.IndigoOntology
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import org.json.JSONObject

@Composable
fun CloudAndAiScreen(
    kbState: AutoMindUiState,
    llmViewModel: OptionalLlmViewModel,
    currentUser: FirebaseUser?,
    onAuthChanged: () -> Unit,
    onIngestTextOrRuleset: (title: String, content: String, modality: String, isRuleset: Boolean) -> Unit,
    onExportKbJson: suspend () -> JSONObject?,
    onRestoreCloudSnapshot: (snapshotData: Map<String, Any?>, title: String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val llmMode by llmViewModel.mode.collectAsStateWithLifecycle()
    val byoConfig by llmViewModel.byoConfig.collectAsStateWithLifecycle()
    val llmUiState by llmViewModel.uiState.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            OptionalLlmSection(
                kbState = kbState,
                mode = llmMode,
                byoConfig = byoConfig,
                llmUiState = llmUiState,
                onSelectMode = { llmViewModel.setMode(it) },
                onSaveByo = {
                    llmViewModel.updateByoConfig(it)
                    onShowMessage("Saved Bring-Your-Own LLM configuration on device")
                },
                onRunLlm = { prompt, draftRuleset ->
                    llmViewModel.synthesizeWithContext(prompt, kbState, draftRuleset)
                },
                onIngestLlmOutput = { title, text, isRuleset ->
                    onIngestTextOrRuleset(title, text, if (isRuleset) "ruleset" else "text", isRuleset)
                },
                onClearLlmOutput = { llmViewModel.clearOutput() }
            )
        }

        item {
            if (currentUser == null) {
                CloudAuthGateCard(
                    onAuthSuccess = onAuthChanged,
                    onAuthError = onShowMessage
                )
            } else {
                val uid = currentUser.uid
                key(uid) {
                    AuthenticatedCloudSyncSection(
                        uid = uid,
                        userDisplayName = currentUser.displayName ?: currentUser.email ?: "Signed-in User",
                        userEmail = currentUser.email,
                        kbState = kbState,
                        llmOutput = (llmUiState as? LlmUiState.Success)?.text,
                        onSignedOut = onAuthChanged,
                        onExportKbJson = onExportKbJson,
                        onRestoreCloudSnapshot = onRestoreCloudSnapshot,
                        onIngestCloudRuleset = { title, ruleText, modality ->
                            onIngestTextOrRuleset(title, ruleText, modality, true)
                        },
                        onShowMessage = onShowMessage
                    )
                }
            }
        }
    }
}

@Composable
private fun OptionalLlmSection(
    kbState: AutoMindUiState,
    mode: LlmProviderMode,
    byoConfig: ByoModelConfig,
    llmUiState: LlmUiState,
    onSelectMode: (LlmProviderMode) -> Unit,
    onSaveByo: (ByoModelConfig) -> Unit,
    onRunLlm: (prompt: String, draftRuleset: Boolean) -> Unit,
    onIngestLlmOutput: (title: String, text: String, isRuleset: Boolean) -> Unit,
    onClearLlmOutput: () -> Unit
) {
    var promptText by remember { mutableStateOf("") }
    var formatState by remember(byoConfig) { mutableStateOf(byoConfig.format) }
    var baseUrlState by remember(byoConfig) { mutableStateOf(byoConfig.baseUrl) }
    var modelNameState by remember(byoConfig) { mutableStateOf(byoConfig.modelName) }
    var apiKeyState by remember(byoConfig) { mutableStateOf(byoConfig.apiKey) }
    var showApiKey by remember { mutableStateOf(false) }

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
                Icon(Icons.Filled.Psychology, contentDescription = null, tint = CyanSwarm)
                Text("Optional Language Model Layer", style = MaterialTheme.typography.titleMedium)
            }
            Text(
                text = "AutoMind acquires rulesets, runs Automata, and organizes its 5D Swarm in Pure JavaScript with no LLM. Optionally enable Gemini via Firebase AI or plug in your own OpenAI/Gemini-compatible endpoint below.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LlmProviderMode.entries.forEach { option ->
                    val selected = mode == option
                    val subtitle = when (option) {
                        LlmProviderMode.OFF -> "Default: 100% Pure-JS Automata, HAL & 5D Swarm (zero cloud LLM calls)"
                        LlmProviderMode.FIREBASE_GEMINI -> "Keyless Firebase AI Logic (gemini-4-hydrogen + gemini-3.5-flash-lite fallback)"
                        LlmProviderMode.BYO_MODEL -> "Connect your own OpenAI-compatible, Ollama, or Gemini REST endpoint & key"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(MaterialTheme.shapes.small)
                            .background(
                                if (selected) MaterialTheme.colorScheme.surfaceVariant
                                else MaterialTheme.colorScheme.surface
                            )
                            .clickable { onSelectMode(option) }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("llm_mode_${option.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = { onSelectMode(option) }
                        )
                        Spacer(Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) CyanSwarm else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = mode == LlmProviderMode.BYO_MODEL) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Bring Your Own Model Configuration",
                        style = MaterialTheme.typography.titleSmall,
                        color = AmberAutomata
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ByoApiFormat.entries.forEach { fmt ->
                            FilterChip(
                                selected = formatState == fmt,
                                onClick = { formatState = fmt },
                                label = { Text(fmt.label) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                formatState = ByoApiFormat.OPENAI_COMPATIBLE
                                baseUrlState = "https://api.openai.com/v1"
                                modelNameState = "gpt-4o-mini"
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("OpenAI") }
                        FilledTonalButton(
                            onClick = {
                                formatState = ByoApiFormat.OPENAI_COMPATIBLE
                                baseUrlState = "http://10.0.2.2:11434/v1"
                                modelNameState = "llama3.2"
                                apiKeyState = ""
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Local Ollama") }
                        FilledTonalButton(
                            onClick = {
                                formatState = ByoApiFormat.OPENAI_COMPATIBLE
                                baseUrlState = "https://openrouter.ai/api/v1"
                                modelNameState = "google/gemini-2.5-flash"
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("OpenRouter") }
                        FilledTonalButton(
                            onClick = {
                                formatState = ByoApiFormat.GEMINI_REST
                                baseUrlState = "https://generativelanguage.googleapis.com/v1beta"
                                modelNameState = "gemini-3.5-flash-lite"
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Gemini REST") }
                    }

                    OutlinedTextField(
                        value = baseUrlState,
                        onValueChange = { baseUrlState = it },
                        label = { Text("Endpoint Base URL") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("byo_base_url_input")
                    )
                    OutlinedTextField(
                        value = modelNameState,
                        onValueChange = { modelNameState = it },
                        label = { Text("Model ID") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("byo_model_input")
                    )
                    OutlinedTextField(
                        value = apiKeyState,
                        onValueChange = { apiKeyState = it },
                        label = { Text("API Key (stored privately on device)") },
                        singleLine = true,
                        visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showApiKey = !showApiKey }) {
                                Icon(
                                    imageVector = if (showApiKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (showApiKey) "Hide API key" else "Show API key"
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("byo_api_key_input")
                    )
                    Button(
                        onClick = {
                            onSaveByo(
                                ByoModelConfig(
                                    format = formatState,
                                    baseUrl = baseUrlState,
                                    modelName = modelNameState,
                                    apiKey = apiKeyState
                                )
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("save_byo_config_button")
                    ) {
                        Text("Save Endpoint Configuration")
                    }
                }
            }

            if (mode != LlmProviderMode.OFF) {
                OutlinedTextField(
                    value = promptText,
                    onValueChange = { promptText = it },
                    label = { Text("Ask optional LLM or describe domain ruleset to draft") },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("optional_llm_prompt_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onRunLlm(promptText, false) },
                        enabled = llmUiState !is LlmUiState.Loading && llmUiState !is LlmUiState.Streaming,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("llm_synthesize_button")
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Synthesize")
                    }
                    FilledTonalButton(
                        onClick = { onRunLlm(promptText, true) },
                        enabled = llmUiState !is LlmUiState.Loading && llmUiState !is LlmUiState.Streaming,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("llm_draft_ruleset_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Rule, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Draft Rules")
                    }
                }

                when (llmUiState) {
                    LlmUiState.Idle -> Unit
                    LlmUiState.Loading -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(vertical = 4.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text("Streaming response via ${mode.label}...", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    is LlmUiState.Streaming -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.small)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Streaming (${mode.label})...",
                                style = MaterialTheme.typography.labelMedium,
                                color = CyanSwarm
                            )
                            Text(llmUiState.text, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    is LlmUiState.Success -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.small)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .border(1.dp, EmeraldVerified.copy(alpha = 0.5f), MaterialTheme.shapes.small)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (llmUiState.isRulesetDraft) "Drafted Ruleset (${mode.label})"
                                    else "Synthesis (${mode.label})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = EmeraldVerified
                                )
                                OutlinedButton(
                                    onClick = onClearLlmOutput,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Clear")
                                }
                            }
                            Text(llmUiState.text, style = MaterialTheme.typography.bodySmall)
                            Button(
                                onClick = {
                                    val label = if (llmUiState.isRulesetDraft) "llm_draft_ruleset" else "llm_synthesis"
                                    onIngestLlmOutput(label, llmUiState.text, llmUiState.isRulesetDraft)
                                },
                                enabled = kbState.isEngineReady && !kbState.isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("ingest_llm_output_button")
                            ) {
                                Text("Ingest into Pure-JS 14-Stage Engine")
                            }
                        }
                    }
                    is LlmUiState.Error -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.small)
                                .background(CoralContradiction.copy(alpha = 0.14f))
                                .border(1.dp, CoralContradiction, MaterialTheme.shapes.small)
                                .padding(12.dp)
                        ) {
                            Text(
                                text = llmUiState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = CoralContradiction
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CloudAuthGateCard(
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.CloudUpload, contentDescription = null, tint = IndigoOntology)
                Text("Firebase Cloud Sync", style = MaterialTheme.typography.titleMedium)
            }
            Text(
                text = "Sign in with Google to sync your Knowledge Base snapshots and reusable rulesets to your private Firestore space. Local Pure-JS operation never requires sign-in.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            GoogleSignInButton(
                onAuthSuccess = onAuthSuccess,
                onAuthError = onAuthError,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun AuthenticatedCloudSyncSection(
    uid: String,
    userDisplayName: String,
    userEmail: String?,
    kbState: AutoMindUiState,
    llmOutput: String?,
    onSignedOut: () -> Unit,
    onExportKbJson: suspend () -> JSONObject?,
    onRestoreCloudSnapshot: (snapshotData: Map<String, Any?>, title: String) -> Unit,
    onIngestCloudRuleset: (title: String, ruleText: String, modality: String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val cloudVm: CloudSyncViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                CloudSyncViewModel(FirestoreSyncRepository(db), uid)
            }
        }
    )

    val snapshotsState by cloudVm.snapshotsState.collectAsStateWithLifecycle()
    val rulesetsState by cloudVm.rulesetsState.collectAsStateWithLifecycle()
    val isMutating by cloudVm.isMutating.collectAsStateWithLifecycle()
    val actionMessage by cloudVm.actionMessage.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var snapshotTitle by remember { mutableStateOf("AutoMind Snapshot") }
    var rulesetTitle by remember { mutableStateOf("") }
    var rulesetBody by remember { mutableStateOf("") }

    LaunchedEffect(actionMessage) {
        val msg = actionMessage
        if (!msg.isNullOrBlank()) {
            onShowMessage(msg)
            cloudVm.clearActionMessage()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Signed-in account & KB snapshot upload card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, EmeraldVerified.copy(alpha = 0.45f), MaterialTheme.shapes.medium)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.CloudDone, contentDescription = null, tint = EmeraldVerified)
                        Column {
                            Text(userDisplayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            if (!userEmail.isNullOrBlank() && userEmail != userDisplayName) {
                                Text(
                                    text = userEmail,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = { signOutUser(credentialManager, scope, onSignedOut) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out")
                        Spacer(Modifier.width(4.dp))
                        Text("Sign Out")
                    }
                }

                OutlinedTextField(
                    value = snapshotTitle,
                    onValueChange = { snapshotTitle = it },
                    label = { Text("Cloud Snapshot Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        scope.launch {
                            val json = onExportKbJson()
                            if (json == null) {
                                onShowMessage("Pure-JS engine has no exportable snapshot yet.")
                                return@launch
                            }
                            val summary = "${kbState.stats.rulesTotal} rules · ${kbState.stats.executableCapsCount} capabilities · ${kbState.stats.swarmFormations} formations · ${kbState.stats.artifacts} artifacts"
                            cloudVm.uploadSnapshot(
                                title = snapshotTitle.ifBlank { "AutoMind Rev ${kbState.revisionCounter}" },
                                summary = summary,
                                cycleCount = kbState.cycleCounter,
                                revisionCount = kbState.revisionCounter,
                                rulesCount = kbState.stats.rulesTotal,
                                automataCount = kbState.stats.automataCount,
                                formationsCount = kbState.stats.swarmFormations,
                                kbJson = json
                            )
                        }
                    },
                    enabled = kbState.isEngineReady && !isMutating,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("sync_snapshot_cloud_button")
                ) {
                    Icon(Icons.Filled.CloudUpload, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Sync Knowledge Base to Firestore")
                }
            }
        }

        // Cloud Snapshots List
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Synced Knowledge Base Snapshots", style = MaterialTheme.typography.titleMedium)
                when (val s = snapshotsState) {
                    CloudStreamState.Loading -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("Loading cloud snapshots...", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    is CloudStreamState.Error -> {
                        Text(s.message, style = MaterialTheme.typography.bodySmall, color = CoralContradiction)
                    }
                    is CloudStreamState.Success -> {
                        if (s.data.isEmpty()) {
                            Text(
                                text = "No cloud snapshots saved yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            s.data.forEach { snap ->
                                CloudSnapshotItemRow(
                                    snap = snap,
                                    enabled = !isMutating && kbState.isEngineReady,
                                    onRestore = { onRestoreCloudSnapshot(snap.snapshotData, snap.title) },
                                    onDelete = { cloudVm.deleteSnapshot(snap.id) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Cloud Rulesets Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Synced Rulesets Library", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = rulesetTitle,
                    onValueChange = { rulesetTitle = it },
                    label = { Text("Ruleset Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = rulesetBody,
                    onValueChange = { rulesetBody = it },
                    label = { Text("Ruleset DSL / Specification") },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            cloudVm.uploadRuleset(
                                title = rulesetTitle,
                                ruleText = rulesetBody,
                                modality = "ruleset",
                                epistemicStatus = "explicit",
                                confidence = 0.9,
                                tags = listOf("synced", "automind")
                            )
                            rulesetTitle = ""
                            rulesetBody = ""
                        },
                        enabled = !isMutating && rulesetTitle.isNotBlank() && rulesetBody.isNotBlank(),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("save_cloud_ruleset_button")
                    ) {
                        Text("Save Ruleset")
                    }
                    if (!llmOutput.isNullOrBlank()) {
                        FilledTonalButton(
                            onClick = {
                                if (rulesetTitle.isBlank()) rulesetTitle = "AI Assisted Ruleset"
                                rulesetBody = llmOutput.take(20_000)
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Use LLM Output")
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                when (val r = rulesetsState) {
                    CloudStreamState.Loading -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("Loading cloud rulesets...", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    is CloudStreamState.Error -> {
                        Text(r.message, style = MaterialTheme.typography.bodySmall, color = CoralContradiction)
                    }
                    is CloudStreamState.Success -> {
                        if (r.data.isEmpty()) {
                            Text(
                                text = "No cloud rulesets saved yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            r.data.forEach { entry ->
                                CloudRulesetItemRow(
                                    entry = entry,
                                    enabled = !isMutating && kbState.isEngineReady,
                                    onIngest = { onIngestCloudRuleset(entry.title, entry.ruleText, entry.modality) },
                                    onDelete = { cloudVm.deleteRuleset(entry.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CloudSnapshotItemRow(
    snap: CloudKbSnapshot,
    enabled: Boolean,
    onRestore: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(snap.title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = snap.summary.ifBlank {
                    "Cycles=${snap.cycleCount} · Rules=${snap.rulesCount} · Formations=${snap.formationsCount}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onRestore, enabled = enabled) {
            Icon(Icons.Filled.Download, contentDescription = "Restore snapshot to engine", tint = CyanSwarm)
        }
        IconButton(onClick = onDelete, enabled = enabled) {
            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete snapshot", tint = CoralContradiction)
        }
    }
}

@Composable
private fun CloudRulesetItemRow(
    entry: CloudRulesetEntry,
    enabled: Boolean,
    onIngest: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(entry.title, style = MaterialTheme.typography.titleSmall)
                Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.extraSmall) {
                    Text(
                        text = entry.epistemicStatus,
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberAutomata,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = entry.ruleText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2
            )
        }
        IconButton(onClick = onIngest, enabled = enabled) {
            Icon(Icons.Filled.AutoAwesome, contentDescription = "Ingest ruleset into Pure JS", tint = EmeraldVerified)
        }
        IconButton(onClick = onDelete, enabled = enabled) {
            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete ruleset", tint = CoralContradiction)
        }
    }
}

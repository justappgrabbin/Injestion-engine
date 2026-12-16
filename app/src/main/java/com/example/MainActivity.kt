package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.BubbleChart
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.BubbleChart
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ai.LlmProviderMode
import com.example.firebase.attemptAutoSignIn
import com.example.firebase.authStateFlow
import com.example.firebase.configureAppCheck
import com.example.ui.screens.AutomataRulesScreen
import com.example.ui.screens.CloudAndAiScreen
import com.example.ui.screens.IngestScreen
import com.example.ui.screens.MemoryLineageScreen
import com.example.ui.screens.ObservatoryScreen
import com.example.ui.screens.OntologySearchScreen
import com.example.ui.state.AutoMindViewModel
import com.example.ui.state.OptionalLlmViewModel
import com.example.ui.theme.AmberAutomata
import com.example.ui.theme.AutoMindTheme
import com.example.ui.theme.CyanSwarm
import com.example.ui.theme.EmeraldVerified
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

const val ROUTE_OBSERVATORY = "observatory"
const val ROUTE_INGEST = "ingest"
const val ROUTE_AUTOMATA = "automata"
const val ROUTE_ONTOLOGY = "ontology"
const val ROUTE_MEMORY = "memory"
const val ROUTE_CLOUD_AI = "cloud_ai"

private data class NavDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val NAV_ITEMS = listOf(
    NavDestination(ROUTE_OBSERVATORY, R.string.nav_observatory, Icons.Filled.BubbleChart, Icons.Outlined.BubbleChart, "nav_observatory"),
    NavDestination(ROUTE_INGEST, R.string.nav_ingest, Icons.Filled.AddCircle, Icons.Outlined.AddCircleOutline, "nav_ingest"),
    NavDestination(ROUTE_AUTOMATA, R.string.nav_automata, Icons.Filled.Hub, Icons.Outlined.Hub, "nav_automata"),
    NavDestination(ROUTE_ONTOLOGY, R.string.nav_ontology, Icons.Filled.Search, Icons.Outlined.Search, "nav_ontology"),
    NavDestination(ROUTE_MEMORY, R.string.nav_memory, Icons.Filled.Memory, Icons.Outlined.Memory, "nav_memory")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure Firebase App Check with launch intent before any UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            AutoMindTheme {
                AutoMindRootApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutoMindRootApp(
    vm: AutoMindViewModel = viewModel(),
    llmVm: OptionalLlmViewModel = viewModel()
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val llmMode by llmVm.mode.collectAsStateWithLifecycle()
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_OBSERVATORY
    val snackbarHostState = remember { SnackbarHostState() }
    var extraNotice by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {},
            onUnauthenticated = {},
            scope = scope
        )
    }

    val openFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) vm.ingestUri(uri)
    }

    val pickImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) vm.ingestUri(uri)
    }

    val exportKbLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) vm.exportKnowledgeBaseToUri(uri)
    }

    val importKbLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) vm.importKnowledgeBaseFromUri(uri)
    }

    LaunchedEffect(state.statusBanner, state.errorMessage, extraNotice) {
        val msg = extraNotice ?: state.errorMessage ?: state.statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            extraNotice = null
            vm.clearNotices()
        }
    }

    val navigateTo: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        if (currentRoute == ROUTE_CLOUD_AI) {
                            IconButton(onClick = { navController.popBackStack() }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back"
                                )
                            }
                        }
                    },
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (currentRoute == ROUTE_CLOUD_AI) stringResource(R.string.nav_cloud_ai)
                                else stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineSmall
                            )
                            if (currentRoute != ROUTE_CLOUD_AI) {
                                Spacer(Modifier.width(8.dp))
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Text(
                                        text = if (state.isEngineReady) "PURE JS" else "BOOTING",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CyanSwarm,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        val chipLabel = when (llmMode) {
                            LlmProviderMode.OFF -> "LLM: OFF"
                            LlmProviderMode.FIREBASE_GEMINI -> "GEMINI"
                            LlmProviderMode.BYO_MODEL -> "BYO LLM"
                        }
                        val chipTint = when (llmMode) {
                            LlmProviderMode.OFF -> CyanSwarm
                            LlmProviderMode.FIREBASE_GEMINI -> EmeraldVerified
                            LlmProviderMode.BYO_MODEL -> AmberAutomata
                        }
                        FilterChip(
                            selected = currentRoute == ROUTE_CLOUD_AI,
                            onClick = { navigateTo(ROUTE_CLOUD_AI) },
                            label = { Text(chipLabel, style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Psychology,
                                    contentDescription = "Optional LLM Settings",
                                    tint = chipTint
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                labelColor = chipTint
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .heightIn(min = 48.dp)
                                .testTag("open_cloud_ai_chip")
                        )
                        IconButton(
                            onClick = { navigateTo(ROUTE_CLOUD_AI) },
                            modifier = Modifier.testTag("open_cloud_sync_button")
                        ) {
                            Icon(
                                imageVector = if (currentUser != null) Icons.Filled.CloudDone else Icons.Filled.CloudQueue,
                                contentDescription = if (currentUser != null) "Cloud Sync Connected" else "Open Cloud Sync",
                                tint = if (currentUser != null) EmeraldVerified else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (!useRail && currentRoute != ROUTE_CLOUD_AI) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        NAV_ITEMS.forEach { item ->
                            val selected = currentRoute == item.route
                            val label = stringResource(item.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            },
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        NAV_ITEMS.forEach { item ->
                            val selected = currentRoute == item.route
                            val label = stringResource(item.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                        NavigationRailItem(
                            selected = currentRoute == ROUTE_CLOUD_AI,
                            onClick = { navigateTo(ROUTE_CLOUD_AI) },
                            icon = {
                                Icon(
                                    imageVector = Icons.Filled.Psychology,
                                    contentDescription = stringResource(R.string.nav_cloud_ai)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_cloud_ai)) },
                            modifier = Modifier.testTag("nav_cloud_ai")
                        )
                    }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    if (state.isBusy) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_OBSERVATORY,
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 840.dp)
                        ) {
                            composable(ROUTE_OBSERVATORY) {
                                ObservatoryScreen(
                                    state = state,
                                    onStepSwarm = { vm.stepSwarm(6) },
                                    onRevisitUnresolved = { vm.revisitUnresolved() },
                                    onRunValidation = { vm.runValidationExperiment() }
                                )
                            }
                            composable(ROUTE_INGEST) {
                                IngestScreen(
                                    state = state,
                                    onPickFile = { openFileLauncher.launch(arrayOf("*/*")) },
                                    onPickImage = {
                                        pickImageLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    onIngestText = { title, content, modality, isRuleset ->
                                        vm.ingestTextOrRuleset(title, content, modality, isRuleset)
                                    },
                                    onUpdateSettings = { bookMode, autoDiscover, behavioralAddressing ->
                                        vm.updateEngineSettings(bookMode, autoDiscover, behavioralAddressing)
                                    }
                                )
                            }
                            composable(ROUTE_AUTOMATA) {
                                AutomataRulesScreen(state = state)
                            }
                            composable(ROUTE_ONTOLOGY) {
                                OntologySearchScreen(
                                    state = state,
                                    onSearch = { q -> vm.searchUnified(q) }
                                )
                            }
                            composable(ROUTE_MEMORY) {
                                MemoryLineageScreen(
                                    state = state,
                                    onExportKb = { exportKbLauncher.launch("automind_kb_snapshot.json") },
                                    onImportKb = { importKbLauncher.launch(arrayOf("application/json", "*/*")) },
                                    onResetKb = { vm.resetKnowledgeBase() }
                                )
                            }
                            composable(ROUTE_CLOUD_AI) {
                                CloudAndAiScreen(
                                    kbState = state,
                                    llmViewModel = llmVm,
                                    currentUser = currentUser,
                                    onAuthChanged = { },
                                    onIngestTextOrRuleset = { title, content, modality, isRuleset ->
                                        vm.ingestTextOrRuleset(title, content, modality, isRuleset)
                                    },
                                    onExportKbJson = { vm.exportKnowledgeBaseJson() },
                                    onRestoreCloudSnapshot = { snapshotData, title ->
                                        vm.importKnowledgeBaseFromCloudMap(snapshotData, title)
                                    },
                                    onShowMessage = { msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

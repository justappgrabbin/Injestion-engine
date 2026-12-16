package com.example.ui.state

/**
 * Typed Compose UI state models hydrated directly from the Pure-JavaScript AutoMindEngine.
 */
data class CycleStageUi(
    val stage: String,
    val status: String,
    val detail: String
)

data class CycleTraceUi(
    val cycleId: String,
    val title: String,
    val modality: String,
    val durationMs: Long,
    val stages: List<CycleStageUi>
)

data class SwarmParticleUi(
    val id: String,
    val label: String,
    val kind: String,
    val state: String,
    val position5D: List<Float>,
    val resonance: Float,
    val energy: Float,
    val clusterId: String?
)

data class SwarmFormationUi(
    val id: String,
    val name: String,
    val memberLabels: List<String>,
    val centroid5D: List<Float>,
    val coherence: Float,
    val reinforcements: Int,
    val emergedRuleId: String?
)

data class HexCellUi(
    val q: Int,
    val r: Int,
    val hexState: Int,
    val resonance: Float,
    val occupantCount: Int
)

data class AutomatonUi(
    val id: String,
    val name: String,
    val kind: String,
    val q: Int,
    val r: Int,
    val hexState: Int,
    val pipeline: List<String>,
    val executionCount: Int,
    val successCount: Int,
    val verified: Boolean,
    val isComposite: Boolean
)

data class OperationStatusUi(
    val name: String,
    val description: String,
    val origin: String,
    val hasExecutableCapability: Boolean
)

data class RuleUi(
    val id: String,
    val name: String,
    val type: String,
    val epistemicStatus: String,
    val sourceText: String,
    val executableJS: String,
    val confidence: Float,
    val evidenceCount: Int,
    val executions: Int
)

data class DimensionScoreUi(
    val name: String,
    val score: Float,
    val tier: Int?,
    val descriptor: String,
    val resolved: Boolean,
    val rationales: List<String>
)

data class OntologyAddressUi(
    val entityId: String,
    val label: String,
    val kind: String,
    val addressCode: String,
    val status: String,
    val lineage: Int,
    val dimensions: List<DimensionScoreUi>,
    val unresolvedDimensions: List<String>,
    val behavioralBasis: List<String> = emptyList()
)

data class EngineSettingsUi(
    val bookModeEnabled: Boolean = true,
    val autoDiscoverBehaviors: Boolean = true,
    val behavioralAddressing: Boolean = true
)

data class BehaviorProfileUi(
    val id: String,
    val kind: String,
    val label: String,
    val strength: Float,
    val observations: Int,
    val evidenceSummary: String,
    val sampleFamilies: List<String> = emptyList(),
    val sampleChains: List<String> = emptyList(),
    val topAffixes: List<String> = emptyList()
)

data class HypothesisUi(
    val id: String,
    val statement: String,
    val status: String,
    val supportCount: Int,
    val confidence: Float,
    val reasoningTrace: List<String>
)

data class FindingUi(
    val id: String,
    val artifactTitle: String,
    val similaritiesCount: Int,
    val contradictionsCount: Int,
    val promotedRulesCount: Int,
    val summary: String
)

data class ArtifactUi(
    val id: String,
    val title: String,
    val modality: String,
    val contentHash: String,
    val addressCode: String,
    val addressStatus: String,
    val topTokens: List<String>,
    val unsupportedNotes: List<String>
)

data class RevisionUi(
    val revision: Int,
    val cycleId: String,
    val title: String,
    val addressCode: String,
    val rulesCount: Int,
    val formationsCount: Int
)

data class EngineStatsUi(
    val artifacts: Int = 0,
    val halVocab: Int = 0,
    val halEdges: Int = 0,
    val spacetimeNodes: Int = 0,
    val spacetimeEdges: Int = 0,
    val rulesTotal: Int = 0,
    val rulesExplicit: Int = 0,
    val rulesEmpirical: Int = 0,
    val rulesInferred: Int = 0,
    val rulesHypothesis: Int = 0,
    val automataCount: Int = 5,
    val knownOpsCount: Int = 5,
    val executableCapsCount: Int = 5,
    val swarmParticles: Int = 0,
    val swarmFormations: Int = 0,
    val swarmTicks: Int = 0,
    val ontologyResolved: Int = 0,
    val ontologyPartial: Int = 0,
    val ontologyUnresolved: Int = 0,
    val hypothesesCount: Int = 0
)

data class HalHitUi(
    val term: String,
    val similarity: Float,
    val frequency: Int,
    val associations: List<String>
)

data class SpacetimeHitUi(
    val id: String,
    val label: String,
    val kind: String,
    val score: Float,
    val observations: Int,
    val provenanceArtifacts: List<String>
)

data class SpacetimePathUi(
    val from: String,
    val relation: String,
    val to: String,
    val confidence: Float
)

data class UnifiedSearchUi(
    val query: String = "",
    val halHits: List<HalHitUi> = emptyList(),
    val spacetimeHits: List<SpacetimeHitUi> = emptyList(),
    val traversalPaths: List<SpacetimePathUi> = emptyList(),
    val ontologyHits: List<OntologyAddressUi> = emptyList(),
    val formationHits: List<SwarmFormationUi> = emptyList()
)

data class ValidationMetricsUi(
    val passed: Boolean,
    val beforeAddress: String,
    val beforeStatus: String,
    val beforeRules: Int,
    val beforeCaps: Int,
    val beforeHalHits: Int,
    val afterAddress: String,
    val afterStatus: String,
    val afterRules: Int,
    val afterCaps: Int,
    val afterHalHits: Int,
    val inferredRules: Int,
    val formationsCreated: Int
)

data class AutoMindUiState(
    val isEngineReady: Boolean = false,
    val isBusy: Boolean = false,
    val statusBanner: String? = null,
    val errorMessage: String? = null,
    val cycleCounter: Int = 0,
    val revisionCounter: Int = 0,
    val cycleStages: List<String> = listOf(
        "Ingest", "Extract", "Observe", "Analyze", "Identify Patterns",
        "Interpret Rules", "Reflect", "Test", "Learn", "Organize",
        "Address", "Index", "Preserve", "Apply"
    ),
    val stats: EngineStatsUi = EngineStatsUi(),
    val latestCycle: CycleTraceUi? = null,
    val swarmParticles: List<SwarmParticleUi> = emptyList(),
    val swarmFormations: List<SwarmFormationUi> = emptyList(),
    val hexMeshCells: List<HexCellUi> = emptyList(),
    val automataList: List<AutomatonUi> = emptyList(),
    val knownOperations: List<OperationStatusUi> = emptyList(),
    val rulesList: List<RuleUi> = emptyList(),
    val addressesList: List<OntologyAddressUi> = emptyList(),
    val hypothesesList: List<HypothesisUi> = emptyList(),
    val findingsList: List<FindingUi> = emptyList(),
    val artifactsList: List<ArtifactUi> = emptyList(),
    val revisions: List<RevisionUi> = emptyList(),
    val engineSettings: EngineSettingsUi = EngineSettingsUi(),
    val behaviorProfiles: List<BehaviorProfileUi> = emptyList(),
    val searchResult: UnifiedSearchUi? = null,
    val validationResult: ValidationMetricsUi? = null
)

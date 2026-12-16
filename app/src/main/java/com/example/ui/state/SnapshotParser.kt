package com.example.ui.state

import org.json.JSONArray
import org.json.JSONObject

object SnapshotParser {

    fun applySnapshot(current: AutoMindUiState, snap: JSONObject): AutoMindUiState {
        val statsObj = snap.optJSONObject("stats") ?: JSONObject()
        val halObj = statsObj.optJSONObject("hal") ?: JSONObject()
        val stObj = statsObj.optJSONObject("spacetime") ?: JSONObject()
        val rulesObj = statsObj.optJSONObject("rules") ?: JSONObject()
        val rulesByStatus = rulesObj.optJSONObject("byStatus") ?: JSONObject()
        val autoObj = statsObj.optJSONObject("automata") ?: JSONObject()
        val swarmObj = statsObj.optJSONObject("swarm") ?: JSONObject()
        val ontObj = statsObj.optJSONObject("ontology") ?: JSONObject()
        val refObj = statsObj.optJSONObject("reflection") ?: JSONObject()

        val stats = EngineStatsUi(
            artifacts = statsObj.optInt("artifacts", 0),
            halVocab = halObj.optInt("vocabularySize", 0),
            halEdges = halObj.optInt("cooccurrenceEdges", 0),
            spacetimeNodes = stObj.optInt("nodeCount", 0),
            spacetimeEdges = stObj.optInt("edgeCount", 0),
            rulesTotal = rulesObj.optInt("total", 0),
            rulesExplicit = rulesByStatus.optInt("explicit", 0),
            rulesEmpirical = rulesByStatus.optInt("empirical", 0),
            rulesInferred = rulesByStatus.optInt("inferred", 0),
            rulesHypothesis = rulesByStatus.optInt("hypothesis", 0),
            automataCount = autoObj.optInt("automataCount", 0),
            knownOpsCount = autoObj.optInt("knownOperationsCount", 0),
            executableCapsCount = autoObj.optInt("executableCapabilitiesCount", 0),
            swarmParticles = swarmObj.optInt("particleCount", 0),
            swarmFormations = swarmObj.optInt("formationCount", 0),
            swarmTicks = swarmObj.optInt("tickCount", 0),
            ontologyResolved = ontObj.optInt("resolved", 0),
            ontologyPartial = ontObj.optInt("partial", 0),
            ontologyUnresolved = ontObj.optInt("unresolved", 0),
            hypothesesCount = refObj.optInt("hypothesisCount", 0)
        )

        return current.copy(
            isEngineReady = true,
            cycleCounter = snap.optInt("cycleCounter", 0),
            revisionCounter = snap.optInt("revisionCounter", 0),
            stats = stats,
            latestCycle = snap.optJSONObject("latestCycle")?.let { parseCycleTrace(it) },
            swarmParticles = parseParticles(snap.optJSONArray("swarmParticles")),
            swarmFormations = parseFormations(snap.optJSONArray("swarmFormations")),
            hexMeshCells = parseHexCells(snap.optJSONArray("hexMeshCells")),
            automataList = parseAutomata(snap.optJSONArray("automataList")),
            knownOperations = parseKnownOperations(snap.optJSONArray("knownOperations")),
            rulesList = parseRules(snap.optJSONArray("rulesList")),
            addressesList = parseAddresses(snap.optJSONArray("addressesList")),
            hypothesesList = parseHypotheses(snap.optJSONArray("hypothesesList")),
            findingsList = parseFindings(snap.optJSONArray("findingsList")),
            artifactsList = parseArtifacts(snap.optJSONArray("artifactsList")),
            revisions = parseRevisions(snap.optJSONArray("revisions")),
            engineSettings = parseEngineSettings(snap.optJSONObject("engineSettings")),
            behaviorProfiles = parseBehaviorProfiles(snap.optJSONArray("behaviorProfiles"))
        )
    }

    fun parseSearchResult(data: JSONObject): UnifiedSearchUi {
        val halArr = data.optJSONArray("halHits") ?: JSONArray()
        val halHits = buildList {
            for (i in 0 until halArr.length()) {
                val o = halArr.optJSONObject(i) ?: continue
                val assocArr = o.optJSONArray("topAssociations") ?: JSONArray()
                val assoc = buildList {
                    for (j in 0 until assocArr.length()) {
                        assocArr.optJSONObject(j)?.optString("token")?.let { add(it) }
                    }
                }
                add(
                    HalHitUi(
                        term = o.optString("term"),
                        similarity = o.optDouble("similarity", 0.0).toFloat(),
                        frequency = o.optInt("frequency", 0),
                        associations = assoc
                    )
                )
            }
        }

        val stArr = data.optJSONArray("spacetimeHits") ?: JSONArray()
        val spacetimeHits = buildList {
            for (i in 0 until stArr.length()) {
                val o = stArr.optJSONObject(i) ?: continue
                add(
                    SpacetimeHitUi(
                        id = o.optString("id"),
                        label = o.optString("label"),
                        kind = o.optString("kind"),
                        score = o.optDouble("score", 0.0).toFloat(),
                        observations = o.optInt("observations", 1),
                        provenanceArtifacts = jsonStrings(o.optJSONArray("provenanceArtifacts"))
                    )
                )
            }
        }

        val travObj = data.optJSONObject("spacetimeTraversal") ?: JSONObject()
        val pathsArr = travObj.optJSONArray("paths") ?: JSONArray()
        val paths = buildList {
            for (i in 0 until pathsArr.length()) {
                val p = pathsArr.optJSONObject(i) ?: continue
                add(
                    SpacetimePathUi(
                        from = p.optString("from"),
                        relation = p.optString("relation"),
                        to = p.optString("to"),
                        confidence = p.optDouble("confidence", 0.5).toFloat()
                    )
                )
            }
        }

        return UnifiedSearchUi(
            query = data.optString("query"),
            halHits = halHits,
            spacetimeHits = spacetimeHits,
            traversalPaths = paths,
            ontologyHits = parseAddresses(data.optJSONArray("ontologyHits")),
            formationHits = parseFormations(data.optJSONArray("formationHits"))
        )
    }

    fun parseValidationResult(data: JSONObject): ValidationMetricsUi {
        val base = data.optJSONObject("baseline") ?: JSONObject()
        val after = data.optJSONObject("afterLearning") ?: JSONObject()
        return ValidationMetricsUi(
            passed = data.optBoolean("passed", false),
            beforeAddress = base.optString("addressCode"),
            beforeStatus = base.optString("addressStatus"),
            beforeRules = base.optInt("rulesCount", 0),
            beforeCaps = base.optInt("executableCapabilities", 0),
            beforeHalHits = base.optInt("halHitsForHarmonic", 0),
            afterAddress = after.optString("addressCode"),
            afterStatus = after.optString("addressStatus"),
            afterRules = after.optInt("rulesCount", 0),
            afterCaps = after.optInt("executableCapabilities", 0),
            afterHalHits = after.optInt("halHitsForHarmonic", 0),
            inferredRules = after.optInt("inferredRules", 0),
            formationsCreated = after.optInt("formationsCreated", 0)
        )
    }

    private fun parseCycleTrace(obj: JSONObject): CycleTraceUi {
        val stagesArr = obj.optJSONArray("stages") ?: JSONArray()
        val stages = buildList {
            for (i in 0 until stagesArr.length()) {
                val s = stagesArr.optJSONObject(i) ?: continue
                add(CycleStageUi(s.optString("stage"), s.optString("status"), s.optString("detail")))
            }
        }
        return CycleTraceUi(
            cycleId = obj.optString("cycleId"),
            title = obj.optString("title"),
            modality = obj.optString("modality"),
            durationMs = obj.optLong("durationMs", 0L),
            stages = stages
        )
    }

    private fun parseParticles(arr: JSONArray?): List<SwarmParticleUi> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val posArr = o.optJSONArray("position5D") ?: JSONArray()
                val pos = (0 until 5).map { idx -> posArr.optDouble(idx, 0.5).toFloat() }
                add(
                    SwarmParticleUi(
                        id = o.optString("id"),
                        label = o.optString("label"),
                        kind = o.optString("kind"),
                        state = o.optString("state"),
                        position5D = pos,
                        resonance = o.optDouble("resonance", 0.4).toFloat(),
                        energy = o.optDouble("energy", 1.0).toFloat(),
                        clusterId = if (o.isNull("clusterId")) null else o.optString("clusterId")
                    )
                )
            }
        }
    }

    private fun parseFormations(arr: JSONArray?): List<SwarmFormationUi> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val cArr = o.optJSONArray("centroid5D") ?: JSONArray()
                val c = (0 until 5).map { idx -> cArr.optDouble(idx, 0.5).toFloat() }
                add(
                    SwarmFormationUi(
                        id = o.optString("id"),
                        name = o.optString("name"),
                        memberLabels = jsonStrings(o.optJSONArray("memberLabels")),
                        centroid5D = c,
                        coherence = o.optDouble("coherence", 0.0).toFloat(),
                        reinforcements = o.optInt("reinforcements", 1),
                        emergedRuleId = if (o.isNull("emergedRuleId")) null else o.optString("emergedRuleId")
                    )
                )
            }
        }
    }

    private fun parseHexCells(arr: JSONArray?): List<HexCellUi> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val occ = o.optJSONArray("occupantIds")
                add(
                    HexCellUi(
                        q = o.optInt("q", 0),
                        r = o.optInt("r", 0),
                        hexState = o.optInt("hexState", 0),
                        resonance = o.optDouble("resonance", 0.5).toFloat(),
                        occupantCount = occ?.length() ?: 0
                    )
                )
            }
        }
    }

    private fun parseAutomata(arr: JSONArray?): List<AutomatonUi> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val pos = o.optJSONObject("meshPos") ?: JSONObject()
                add(
                    AutomatonUi(
                        id = o.optString("id"),
                        name = o.optString("name"),
                        kind = o.optString("kind"),
                        q = pos.optInt("q", 0),
                        r = pos.optInt("r", 0),
                        hexState = o.optInt("hexState", 0),
                        pipeline = jsonStrings(o.optJSONArray("pipeline")),
                        executionCount = o.optInt("executionCount", 0),
                        successCount = o.optInt("successCount", 0),
                        verified = o.optBoolean("verified", false),
                        isComposite = o.optBoolean("isComposite", false)
                    )
                )
            }
        }
    }

    private fun parseKnownOperations(arr: JSONArray?): List<OperationStatusUi> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    OperationStatusUi(
                        name = o.optString("name"),
                        description = o.optString("description"),
                        origin = o.optString("origin"),
                        hasExecutableCapability = o.optBoolean("hasExecutableCapability", false)
                    )
                )
            }
        }
    }

    private fun parseRules(arr: JSONArray?): List<RuleUi> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    RuleUi(
                        id = o.optString("id"),
                        name = o.optString("name"),
                        type = o.optString("type"),
                        epistemicStatus = o.optString("epistemicStatus"),
                        sourceText = o.optString("sourceText"),
                        executableJS = o.optString("executableJS"),
                        confidence = o.optDouble("confidence", 0.5).toFloat(),
                        evidenceCount = o.optInt("evidenceCount", 1),
                        executions = o.optInt("executions", 0)
                    )
                )
            }
        }
    }

    private fun parseAddresses(arr: JSONArray?): List<OntologyAddressUi> {
        if (arr == null) return emptyList()
        val dimKeys = listOf("movement", "evolution", "being", "design", "space")
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val dimsObj = o.optJSONObject("dimensions") ?: JSONObject()
                val dims = dimKeys.map { key ->
                    val d = dimsObj.optJSONObject(key) ?: JSONObject()
                    val evArr = d.optJSONArray("evidence") ?: JSONArray()
                    val rationales = buildList {
                        for (k in 0 until evArr.length()) {
                            evArr.optJSONObject(k)?.optString("rationale")?.let { add(it) }
                        }
                    }
                    DimensionScoreUi(
                        name = key.replaceFirstChar { it.uppercase() },
                        score = d.optDouble("score", 0.0).toFloat(),
                        tier = if (d.isNull("tier")) null else d.optInt("tier"),
                        descriptor = d.optString("descriptor", "unresolved"),
                        resolved = d.optBoolean("resolved", false),
                        rationales = rationales
                    )
                }
                add(
                    OntologyAddressUi(
                        entityId = o.optString("entityId"),
                        label = o.optString("label"),
                        kind = o.optString("kind"),
                        addressCode = o.optString("addressCode"),
                        status = o.optString("status"),
                        lineage = o.optInt("lineage", 1),
                        dimensions = dims,
                        unresolvedDimensions = jsonStrings(o.optJSONArray("unresolvedDimensions")),
                        behavioralBasis = jsonStrings(o.optJSONArray("behavioralBasis"))
                    )
                )
            }
        }
    }

    private fun parseEngineSettings(obj: JSONObject?): EngineSettingsUi {
        if (obj == null) return EngineSettingsUi()
        return EngineSettingsUi(
            bookModeEnabled = obj.optBoolean("bookModeEnabled", true),
            autoDiscoverBehaviors = obj.optBoolean("autoDiscoverBehaviors", true),
            behavioralAddressing = obj.optBoolean("behavioralAddressing", true)
        )
    }

    private fun parseBehaviorProfiles(arr: JSONArray?): List<BehaviorProfileUi> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val famArr = o.optJSONArray("sampleFamilies") ?: JSONArray()
                val families = buildList {
                    for (j in 0 until famArr.length()) {
                        val famObj = famArr.optJSONObject(j)
                        if (famObj != null) {
                            val stem = famObj.optString("stem")
                            val variants = jsonStrings(famObj.optJSONArray("variants"))
                            if (stem.isNotBlank()) add("$stem -> ${variants.joinToString(", ")}")
                        } else {
                            famArr.optString(j)?.takeIf { it.isNotBlank() }?.let { add(it) }
                        }
                    }
                }
                val affArr = o.optJSONArray("topAffixes") ?: JSONArray()
                val affixes = buildList {
                    for (j in 0 until affArr.length()) {
                        val affObj = affArr.optJSONObject(j)
                        if (affObj != null) {
                            val aff = affObj.optString("affix")
                            val cnt = affObj.optInt("count", 0)
                            if (aff.isNotBlank()) add("$aff (${cnt}x)")
                        } else {
                            affArr.optString(j)?.takeIf { it.isNotBlank() }?.let { add(it) }
                        }
                    }
                }
                add(
                    BehaviorProfileUi(
                        id = o.optString("id"),
                        kind = o.optString("kind"),
                        label = o.optString("label"),
                        strength = o.optDouble("strength", 0.0).toFloat(),
                        observations = o.optInt("observations", 1),
                        evidenceSummary = o.optString("evidenceSummary"),
                        sampleFamilies = families,
                        sampleChains = jsonStrings(o.optJSONArray("sampleChains")),
                        topAffixes = affixes
                    )
                )
            }
        }
    }

    private fun parseHypotheses(arr: JSONArray?): List<HypothesisUi> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    HypothesisUi(
                        id = o.optString("id"),
                        statement = o.optString("statement"),
                        status = o.optString("status"),
                        supportCount = o.optInt("supportCount", 0),
                        confidence = o.optDouble("confidence", 0.4).toFloat(),
                        reasoningTrace = jsonStrings(o.optJSONArray("reasoningTrace"))
                    )
                )
            }
        }
    }

    private fun parseFindings(arr: JSONArray?): List<FindingUi> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    FindingUi(
                        id = o.optString("id"),
                        artifactTitle = o.optString("artifactTitle"),
                        similaritiesCount = o.optInt("similaritiesCount", 0),
                        contradictionsCount = o.optInt("contradictionsCount", 0),
                        promotedRulesCount = o.optInt("promotedRulesCount", 0),
                        summary = o.optString("summary")
                    )
                )
            }
        }
    }

    private fun parseArtifacts(arr: JSONArray?): List<ArtifactUi> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    ArtifactUi(
                        id = o.optString("id"),
                        title = o.optString("title"),
                        modality = o.optString("modality"),
                        contentHash = o.optString("contentHash"),
                        addressCode = o.optString("addressCode"),
                        addressStatus = o.optString("addressStatus"),
                        topTokens = jsonStrings(o.optJSONArray("topTokens")),
                        unsupportedNotes = jsonStrings(o.optJSONArray("unsupportedNotes"))
                    )
                )
            }
        }
    }

    private fun parseRevisions(arr: JSONArray?): List<RevisionUi> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    RevisionUi(
                        revision = o.optInt("revision", 0),
                        cycleId = o.optString("cycleId"),
                        title = o.optString("title"),
                        addressCode = o.optString("addressCode"),
                        rulesCount = o.optInt("rulesCount", 0),
                        formationsCount = o.optInt("formationsCount", 0)
                    )
                )
            }
        }
    }

    private fun jsonStrings(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val s = arr.optString(i)
                if (!s.isNullOrBlank()) add(s)
            }
        }
    }
}

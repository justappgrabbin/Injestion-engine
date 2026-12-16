(function (root) {
  'use strict';

  const HAL = typeof module !== 'undefined' && module.exports ? require('./hal_vector.js') : root.HALVectorEngine;
  const Spacetime = typeof module !== 'undefined' && module.exports ? require('./spacetime.js') : root.SemanticSpacetimeGraph;
  const Ruleset = typeof module !== 'undefined' && module.exports ? require('./ruleset_engine.js') : root.RulesetEngine;
  const Ontology5D = typeof module !== 'undefined' && module.exports ? require('./ontology_5d.js') : root.Ontology5DEngine;
  const Automata = typeof module !== 'undefined' && module.exports ? require('./automata.js') : root.AutomataEngine;
  const Swarm = typeof module !== 'undefined' && module.exports ? require('./swarm.js') : root.SwarmEngine;
  const Reflection = typeof module !== 'undefined' && module.exports ? require('./reflection.js') : root.ReflectionEngine;
  const Extractor = typeof module !== 'undefined' && module.exports ? require('./ingestion.js') : root.MultimodalIngestionExtractor;
  const BehaviorDiscovery = typeof module !== 'undefined' && module.exports ? require('./behavior_discovery.js') : root.BehaviorDiscoveryEngine;

  const CYCLE_STAGES = [
    'Ingest',
    'Extract',
    'Observe',
    'Analyze',
    'Identify Patterns',
    'Interpret Rules',
    'Reflect',
    'Test',
    'Learn',
    'Organize',
    'Address',
    'Index',
    'Preserve',
    'Apply'
  ];

  /**
   * AutoMind Unified Self-Organizing Knowledge Engine.
   * Coordinates the 14-stage Continuous Development Cycle in pure JavaScript.
   */
  class AutoMindEngine {
    constructor() {
      this.halEngine = new HAL();
      this.spacetimeGraph = new Spacetime();
      this.rulesetEngine = new Ruleset();
      this.ontologyEngine = new Ontology5D();
      this.automataEngine = new Automata();
      this.swarmEngine = new Swarm();
      this.reflectionEngine = new Reflection();
      this.behaviorEngine = new BehaviorDiscovery();
      this.settings = {
        bookModeEnabled: true,
        autoDiscoverBehaviors: true,
        behavioralAddressing: true
      };

      // Map<artifactId, ArtifactRecord>
      this.artifacts = new Map();
      // Set<contentHash> to avoid repeating completed work after restore
      this.completedHashes = new Set();
      this.cycleTraces = [];
      this.lineageRevisions = [];
      this.cycleCounter = 0;
      this.revisionCounter = 0;
    }

    updateSettings(newSettings) {
      if (!newSettings || typeof newSettings !== 'object') return this.settings;
      if (typeof newSettings.bookModeEnabled === 'boolean') {
        this.settings.bookModeEnabled = newSettings.bookModeEnabled;
      }
      if (typeof newSettings.autoDiscoverBehaviors === 'boolean') {
        this.settings.autoDiscoverBehaviors = newSettings.autoDiscoverBehaviors;
      }
      if (typeof newSettings.behavioralAddressing === 'boolean') {
        this.settings.behavioralAddressing = newSettings.behavioralAddressing;
      }
      if (this.settings.behavioralAddressing) {
        this.revisitUnresolved();
      }
      return this.settings;
    }

    /**
     * Execute the full 14-stage Continuous Development Cycle for any payload:
     * Ingest -> Extract -> Observe -> Analyze -> Identify Patterns -> Interpret Rules ->
     * Reflect -> Test -> Learn -> Organize -> Address -> Index -> Preserve -> Apply
     */
    ingestAndDevelop(payload) {
      const startedAt = Date.now();
      const cycleId = `cycle_${++this.cycleCounter}`;
      const stages = [];
      const recordStage = (name, detail, metrics) => {
        stages.push({
          stage: name,
          status: 'completed',
          detail,
          metrics: metrics || {},
          timestamp: Date.now()
        });
      };

      // 1. Ingest
      const title = payload.title || `artifact_${this.artifacts.size + 1}`;
      const modality = (payload.modality || 'text').toLowerCase();
      const rawPreview = typeof payload.content === 'string' ? payload.content.slice(0, 600) : '';
      recordStage('Ingest', `Accepted ${modality} source '${title}'`, {
        parentArtifactId: payload.parentArtifactId || null,
        hasMetadata: Boolean(payload.metadata)
      });

      // 2. Extract
      const extracted = Extractor.extract(payload);
      const duplicate = this.completedHashes.has(extracted.contentHash) && !payload.forceReprocess;
      if (duplicate) {
        recordStage('Extract', `Content hash ${extracted.contentHash} already processed; skipping redundant work.`, {
          deduplicated: true
        });
        return {
          cycleId,
          skippedDuplicate: true,
          contentHash: extracted.contentHash,
          stages
        };
      }

      const artifactId = payload.id || `art_${extracted.contentHash}`;
      const nodeId = `artifact:${artifactId}`;
      const artifactRecord = {
        id: artifactId,
        nodeId,
        title,
        modality,
        kind: payload.isRuleset ? 'ruleset' : modality,
        contentHash: extracted.contentHash,
        rawPreview,
        rawContent: typeof payload.content === 'string' ? payload.content.slice(0, 24000) : '',
        topTokens: extracted.topTokens,
        equations: extracted.equations,
        structuralDepth: extracted.structuralDepth,
        unsupportedNotes: extracted.unsupportedNotes,
        metadata: payload.metadata || {},
        parentArtifactId: payload.parentArtifactId || null,
        sourceLocation: payload.sourceLocation || title,
        cycleId,
        observations: 1,
        createdAt: Date.now()
      };
      recordStage('Extract', `Extracted ${extracted.tokens.length} tokens, ${extracted.equations.length} math exprs, depth ${extracted.structuralDepth}`, extracted.metrics);

      // 3. Observe (Automaton Observer)
      const obsResult = this.automataEngine.executeAutomaton('auto_observer', {
        text: `${title} ${typeof payload.content === 'string' ? payload.content : ''}`,
        tokens: extracted.tokens,
        artifactId,
        cycleId
      }, this._ctx());
      recordStage('Observe', `Observer Automaton processed ${extracted.tokens.length} primitives`, {
        gain: Number((obsResult.gain || 0).toFixed(3))
      });

      // 4. Analyze (HAL incremental co-occurrence & Spacetime anchor)
      const halUpdate = this.halEngine.observeTokens(extracted.tokens, payload.isRuleset ? 1.4 : 1.0);
      this.spacetimeGraph.upsertNode({
        id: nodeId,
        label: title,
        kind: artifactRecord.kind,
        properties: {
          modality,
          structuralDepth: extracted.structuralDepth,
          contentHash: extracted.contentHash,
          sourceLocation: artifactRecord.sourceLocation
        },
        artifactId,
        cycleId
      });
      if (payload.parentArtifactId) {
        this.spacetimeGraph.link(`artifact:${payload.parentArtifactId}`, 'CONTAINS', nodeId, {
          artifactId,
          cycleId,
          weight: 1.0,
          confidence: 0.99,
          rationale: 'Book/archive container structural provenance'
        });
      }
      if (payload.previousArtifactId) {
        this.spacetimeGraph.link(`artifact:${payload.previousArtifactId}`, 'FOLLOWS', nodeId, {
          artifactId,
          cycleId,
          weight: 0.95,
          confidence: 0.96,
          rationale: 'Sequential chapter/section progression'
        });
      }
      for (const rel of extracted.relations.slice(0, 30)) {
        this.spacetimeGraph.link(`concept:${rel.from}`, rel.rel, `concept:${rel.to}`, {
          artifactId,
          cycleId,
          weight: 0.65,
          confidence: 0.78,
          rationale: `Extracted ${modality} structural relationship`
        });
      }
      recordStage('Analyze', `Updated HAL space (${halUpdate.updatedTerms} terms) & anchored Semantic Spacetime`, {
        vocabSize: this.halEngine.termFreq.size
      });

      // 5. Identify Patterns (Pattern Miner Automaton + Unsupervised Behavior Discovery)
      const patternRes = this.automataEngine.executeAutomaton('auto_pattern_miner', {
        text: typeof payload.content === 'string' ? payload.content : '',
        tokens: extracted.tokens,
        artifactId,
        cycleId
      }, this._ctx());
      const discoveredPatterns = (patternRes.output && patternRes.output.recurringBigrams) || extracted.recurringBigrams;
      const behaviorOut = this.behaviorEngine.analyze(extracted, this.spacetimeGraph, {
        autoDiscover: this.settings.autoDiscoverBehaviors
      });
      recordStage('Identify Patterns', `Identified ${discoveredPatterns.length} motif(s) & ${behaviorOut.discovered.length} implicit subject behavior(s)`, {
        motifs: discoveredPatterns.length,
        discoveredBehaviors: behaviorOut.discovered.length
      });

      // 6. Interpret Rules (Ruleset Acquisition + Empirical Pattern & Behavioral Addressing Rules)
      let ruleDelta = { added: [], updated: [], diagnostics: [] };
      if (payload.isRuleset || this._looksLikeRuleset(payload.content)) {
        ruleDelta = this.rulesetEngine.acquireRuleset(payload.content, { artifactId, cycleId });
      }
      for (let i = 0; i < Math.min(3, discoveredPatterns.length); i++) {
        const dp = discoveredPatterns[i];
        const parts = dp.seq.split(' -> ');
        if (parts.length === 2) {
          this.rulesetEngine.registerRule({
            name: `EmpiricalSeq:${parts[0]}->${parts[1]}`,
            type: 'pattern',
            epistemicStatus: 'empirical',
            sourceText: `PATTERN ${parts[0]} -> ${parts[1]} (observed ${dp.count}x)`,
            condition: { kind: 'has_token', value: parts[0] },
            action: { kind: 'link_spacetime', source: `concept:${parts[0]}`, target: `concept:${parts[1]}`, relation: 'FOLLOWS' },
            evidenceCount: dp.count,
            sourceArtifactId: artifactId,
            cycleId
          });
        }
      }
      for (const bProf of behaviorOut.discovered) {
        const primaryDim = bProf.kind === 'morphological_derivation' ? 'design' : 'movement';
        const descriptor = bProf.kind === 'morphological_derivation' ? 'morpho-derivational' : 'spacetime-trajectory';
        this.rulesetEngine.registerRule({
          id: `rule_${bProf.id}`,
          name: `BehaviorLens:${bProf.label}`,
          type: 'addressing',
          epistemicStatus: 'inferred',
          sourceText: `DISCOVERED_BEHAVIOR ${bProf.kind}: ${bProf.evidenceSummary}`,
          condition: { kind: 'always' },
          action: {
            kind: 'assign_dimension',
            dimension: primaryDim,
            descriptor,
            boost: 0.18
          },
          confidence: bProf.strength,
          sourceArtifactId: artifactId,
          cycleId
        });
      }
      recordStage('Interpret Rules', `Acquired ${ruleDelta.added.length} explicit rule(s), updated ${ruleDelta.updated.length}, ${behaviorOut.discovered.length} behavioral lens(es)`, {
        totalRules: this.rulesetEngine.rules.size
      });

      // 7. Reflect (Cross-knowledge comparison & Hypothesis generation)
      const reflectionOut = this.reflectionEngine.reflectAndTest(artifactRecord, extracted, this._ctx());
      recordStage('Reflect', reflectionOut.finding.summary, {
        similarities: reflectionOut.similarities.length,
        contradictions: reflectionOut.contradictions.length,
        newHypotheses: reflectionOut.newHypotheses.length
      });

      // 8. Test (Constraint Validator + Executable Capability Testing)
      const validatorOut = this.automataEngine.executeAutomaton('auto_validator', {
        tokens: extracted.tokens,
        metrics: extracted.metrics,
        artifactId,
        cycleId
      }, this._ctx());
      let testedCaps = 0;
      for (const r of ruleDelta.added) {
        if (r.type === 'composition' || r.type === 'transformation' || r.type === 'constraint') {
          this.automataEngine.learnCapabilityFromRule(r, {
            text: payload.content,
            tokens: extracted.tokens,
            metrics: extracted.metrics
          }, this._ctx());
          testedCaps += 1;
        }
      }
      recordStage('Test', `Validator checked ${this.rulesetEngine.rules.size} rules (${validatorOut.ok ? 'compliant' : 'violations flagged'}); tested ${testedCaps} rule capabilities`, {
        compliant: validatorOut.ok,
        testedCapabilities: testedCaps
      });

      // 9. Learn (Spacetime Motif Linking + Automata Hex Mesh diffusion + Capability promotion)
      this.automataEngine.executeAutomaton('auto_linker', {
        tokens: extracted.topTokens,
        artifactId,
        cycleId
      }, this._ctx());
      this.automataEngine.stepHexMesh();
      recordStage('Learn', `Promoted ${reflectionOut.promotedRules.length} inferred rule(s); stepped Hexagram Mesh Automata`, {
        executableCapabilities: this.automataEngine.executableCapabilities.size,
        knownOperations: this.automataEngine.knownOperations.size
      });

      // 10. Organize (5D Swarm Self-Organization)
      const basePos = [
        Math.min(0.95, 0.25 + (discoveredPatterns.length * 0.08)),
        Math.min(0.95, 0.2 + (this.cycleCounter * 0.05)),
        payload.isRuleset ? 0.78 : 0.52,
        Math.min(0.95, 0.2 + (extracted.structuralDepth * 0.16)),
        Math.min(0.95, 0.25 + (reflectionOut.similarities.length * 0.12))
      ];
      this.swarmEngine.spawnOrUpdateParticle({
        id: nodeId,
        label: title,
        kind: artifactRecord.kind,
        position5D: basePos,
        tags: extracted.topTokens.slice(0, 8),
        artifactId
      });
      for (const tok of extracted.topTokens.slice(0, 8)) {
        const cId = `concept:${tok}`;
        this.spacetimeGraph.upsertNode({
          id: cId,
          label: tok,
          kind: 'concept',
          artifactId,
          cycleId
        });
        this.spacetimeGraph.link(nodeId, 'EXPRESSES', cId, {
          artifactId,
          cycleId,
          weight: 0.7,
          confidence: 0.8,
          rationale: 'Extracted primary concept'
        });
        this.swarmEngine.spawnOrUpdateParticle({
          id: cId,
          label: tok,
          kind: 'concept',
          position5D: basePos.map((v, idx) => Math.max(0.05, Math.min(0.95, v + (((tok.charCodeAt(idx % tok.length) % 9) - 4) * 0.03)))),
          tags: [modality, ...extracted.topTokens.slice(0, 4)],
          artifactId
        });
      }
      const swarmStep = this.swarmEngine.step(4, this._ctx());
      recordStage('Organize', `Swarm ticked (${swarmStep.particleCount} units, ${swarmStep.formationCount} formations, ${swarmStep.newlyCrystallized.length} newly crystallized)`, swarmStep);

      // 11. Address (5D Ontological Addressing shaped by rules & discovered behaviors)
      const activeBehaviorEngine = this.settings.behavioralAddressing ? this.behaviorEngine : null;
      const swarmP = this.swarmEngine.particles.get(nodeId);
      const speed = swarmP
        ? Math.sqrt(swarmP.velocity5D.reduce((acc, v) => acc + v * v, 0))
        : 0;
      const addr = this.ontologyEngine.resolveAddress({
        id: nodeId,
        label: title,
        kind: artifactRecord.kind,
        tokens: extracted.topTokens,
        observations: artifactRecord.observations,
        structuralDepth: extracted.structuralDepth,
        beingSignal: extracted.unsupportedNotes.length > 0 ? 0 : undefined,
        movementSignal: extracted.unsupportedNotes.length > 0 ? 0 : undefined
      }, this.rulesetEngine, this.spacetimeGraph, {
        resonance: swarmP ? swarmP.resonance : 0.4,
        speed,
        clusterDensity: swarmStep.formationCount > 0 ? 0.6 : 0.2
      }, activeBehaviorEngine);
      artifactRecord.addressCode = addr.addressCode;
      artifactRecord.addressStatus = addr.status;

      for (const tok of extracted.topTokens.slice(0, 6)) {
        const cId = `concept:${tok}`;
        const cParticle = this.swarmEngine.particles.get(cId);
        this.ontologyEngine.resolveAddress({
          id: cId,
          label: tok,
          kind: 'concept',
          tokens: [tok, ...extracted.topTokens.slice(0, 3)],
          observations: (this.spacetimeGraph.nodes.get(cId) || {}).observations || 1,
          structuralDepth: Math.max(1, extracted.structuralDepth - 1)
        }, this.rulesetEngine, this.spacetimeGraph, {
          resonance: cParticle ? cParticle.resonance : 0.35,
          speed: 0.02,
          clusterDensity: swarmStep.formationCount > 0 ? 0.5 : 0.2
        }, activeBehaviorEngine);
      }
      recordStage('Address', `Assigned 5D Address ${addr.addressCode} (${addr.status})`, {
        status: addr.status,
        unresolved: addr.unresolvedDimensions
      });

      // 12. Index (Unified Vector + Spacetime + Ontological Indexing)
      recordStage('Index', `Indexed in HAL (${this.halEngine.termFreq.size} terms), Spacetime (${this.spacetimeGraph.nodes.size} nodes), and 5D Ontology`, {
        halVocab: this.halEngine.termFreq.size,
        spacetimeNodes: this.spacetimeGraph.nodes.size,
        addresses: this.ontologyEngine.addresses.size
      });

      // 13. Preserve (Unified KB + Revision Lineage)
      this.artifacts.set(artifactId, artifactRecord);
      this.completedHashes.add(extracted.contentHash);
      const rev = {
        revision: ++this.revisionCounter,
        cycleId,
        artifactId,
        title,
        addressCode: addr.addressCode,
        timestamp: Date.now(),
        rulesCount: this.rulesetEngine.rules.size,
        formationsCount: this.swarmEngine.formations.size
      };
      this.lineageRevisions.unshift(rev);
      if (this.lineageRevisions.length > 60) this.lineageRevisions.pop();
      recordStage('Preserve', `Preserved artifact & revision #${rev.revision} in Unified Knowledge Base`, {
        revision: rev.revision
      });

      // 14. Apply (Trigger revisit of unresolved entities if new rules, behaviors, or formations emerged)
      let revisitSummary = { revisited: 0, newlyResolved: 0 };
      if (ruleDelta.added.length > 0 || reflectionOut.promotedRules.length > 0 || swarmStep.newlyCrystallized.length > 0 || behaviorOut.discovered.length > 0) {
        revisitSummary = this.revisitUnresolved();
      }
      recordStage('Apply', `Applied new knowledge; revisited ${revisitSummary.revisited} item(s), improved ${revisitSummary.newlyResolved} address(es)`, revisitSummary);

      const cycleTrace = {
        cycleId,
        artifactId,
        title,
        modality,
        durationMs: Date.now() - startedAt,
        stages,
        timestamp: Date.now()
      };
      this.cycleTraces.unshift(cycleTrace);
      if (this.cycleTraces.length > 25) this.cycleTraces.pop();

      return {
        cycleId,
        artifactId,
        address: addr,
        cycleTrace,
        reflection: reflectionOut.finding,
        revisitSummary
      };
    }

    _looksLikeRuleset(text) {
      if (!text || typeof text !== 'string') return false;
      return /(^|\n)\s*(PRIMITIVE|RELATION|LAW|CONSTRAINT|BOUNDARY|COMPOSE|EMERGE|ADDRESS|IF\s+.+\s+THEN)\b/i.test(text) ||
        /"rules"\s*:/.test(text);
    }

    _ctx() {
      return {
        halEngine: this.halEngine,
        spacetimeGraph: this.spacetimeGraph,
        rulesetEngine: this.rulesetEngine,
        ontologyEngine: this.ontologyEngine,
        automataEngine: this.automataEngine,
        swarmEngine: this.swarmEngine,
        artifacts: this.artifacts
      };
    }

    /**
     * Revisit previously unresolved or partial entities when new rules or
     * semantic relationships become available.
     */
    revisitUnresolved() {
      const unresolved = this.ontologyEngine.getUnresolvedEntities();
      let revisited = 0;
      let newlyResolved = 0;

      for (const rec of unresolved) {
        revisited += 1;
        const node = this.spacetimeGraph.nodes.get(rec.entityId);
        const art = this.artifacts.get(rec.entityId.replace(/^artifact:/, ''));
        const tokens = art ? art.topTokens : [rec.label];
        const p = this.swarmEngine.particles.get(rec.entityId);

        const activeBehaviorEngine = this.settings.behavioralAddressing ? this.behaviorEngine : null;
        const updated = this.ontologyEngine.resolveAddress({
          id: rec.entityId,
          label: rec.label,
          kind: rec.kind,
          tokens,
          observations: (node ? node.observations : 1) + 1,
          structuralDepth: art ? Math.max(1, art.structuralDepth) : 1
        }, this.rulesetEngine, this.spacetimeGraph, {
          resonance: p ? p.resonance : 0.45,
          speed: 0.03,
          clusterDensity: this.swarmEngine.formations.size > 0 ? 0.5 : 0.2
        }, activeBehaviorEngine);

        if (rec.status !== 'resolved' && updated.status === 'resolved') {
          newlyResolved += 1;
        }
        if (art) {
          art.addressCode = updated.addressCode;
          art.addressStatus = updated.status;
        }
      }

      return { revisited, newlyResolved };
    }

    stepSwarm(iterations) {
      this.automataEngine.stepHexMesh();
      return this.swarmEngine.step(iterations || 5, this._ctx());
    }

    /**
     * Unified retrieval across HAL vectors, Semantic Spacetime, 5D Ontology,
     * and Swarm Formations.
     */
    queryUnified(queryText) {
      const halHits = this.halEngine.querySimilar(queryText, 10);
      const stHits = this.spacetimeGraph.searchNodes(queryText, 10);
      const seedIds = stHits.slice(0, 4).map((h) => h.node.id);
      const traversal = seedIds.length > 0 ? this.spacetimeGraph.traverse(seedIds, 2) : { nodes: [], paths: [] };

      const qLower = (queryText || '').toLowerCase();
      const ontologyHits = [];
      for (const addr of this.ontologyEngine.addresses.values()) {
        if (addr.label.toLowerCase().includes(qLower) || addr.addressCode.toLowerCase().includes(qLower)) {
          ontologyHits.push(addr);
        }
      }

      const matchingFormations = [];
      for (const f of this.swarmEngine.formations.values()) {
        if (f.name.toLowerCase().includes(qLower) || f.memberLabels.some((m) => m.toLowerCase().includes(qLower))) {
          matchingFormations.push(f);
        }
      }

      return {
        query: queryText,
        halHits,
        spacetimeHits: stHits.map((h) => ({
          id: h.node.id,
          label: h.node.label,
          kind: h.node.kind,
          score: h.score,
          observations: h.node.observations,
          provenanceArtifacts: h.node.provenance.artifactIds
        })),
        spacetimeTraversal: {
          activatedNodes: traversal.nodes.slice(0, 10).map((n) => ({
            id: n.node.id,
            label: n.node.label,
            kind: n.node.kind,
            activation: n.activation
          })),
          paths: traversal.paths.slice(0, 16)
        },
        ontologyHits: ontologyHits.slice(0, 10),
        formationHits: matchingFormations.slice(0, 8)
      };
    }

    /**
     * Real empirical validation experiment on an isolated engine instance:
     * Feeds previously unseen rulesets and artifacts, measures actual
     * before-vs-after improvement in 5D address resolution, HAL retrieval,
     * inferred rule discovery, and Automaton capability acquisition.
     */
    static runValidationExperiment() {
      const sandbox = new AutoMindEngine();

      // Phase 1: Baseline unseen ambiguous artifact before ruleset knowledge
      const unseenArtifact = {
        id: 'val_art_1',
        title: 'telemetry_pulse_log',
        modality: 'text',
        content: 'hex_lattice_alpha resonance_wave flux_vector_omega hex_lattice_alpha resonance_wave harmonic_lock'
      };
      const beforeRes = sandbox.ingestAndDevelop(unseenArtifact);
      const beforeAddrStatus = beforeRes.address.status;
      const beforeUnresolvedCount = sandbox.ontologyEngine.getUnresolvedEntities().length;
      const beforeQuery = sandbox.queryUnified('harmonic_lock');
      const beforeCaps = sandbox.automataEngine.executableCapabilities.size;
      const beforeRules = sandbox.rulesetEngine.rules.size;

      // Phase 2: Introduce unseen governing ruleset + second related corpus
      const unseenRuleset = {
        id: 'val_rules_1',
        title: 'Hexagram Lattice Governing Law',
        modality: 'text',
        isRuleset: true,
        content: [
          'PRIMITIVE hex_lattice_alpha : structural_resonator',
          'RELATION hex_lattice_alpha EXPRESSES harmonic_lock',
          'ADDRESS Movement WHEN resonance_wave -> kinetic_harmonic',
          'ADDRESS Design WHEN hex_lattice_alpha -> hexagram_lattice',
          'COMPOSE tokenize_structure + mine_bigrams -> LatticeMotifMiner',
          'EMERGE HarmonicCluster WHEN resonance >= 0.4'
        ].join('\n')
      };
      sandbox.ingestAndDevelop(unseenRuleset);

      const secondCorpus = {
        id: 'val_art_2',
        title: 'lattice_harmonic_report',
        modality: 'text',
        content: 'hex_lattice_alpha resonance_wave harmonic_lock phase_coherence hex_lattice_alpha resonance_wave'
      };
      sandbox.ingestAndDevelop(secondCorpus);
      sandbox.stepSwarm(8);
      const revisit = sandbox.revisitUnresolved();

      const afterAddr = sandbox.ontologyEngine.addresses.get('artifact:val_art_1');
      const afterQuery = sandbox.queryUnified('harmonic_lock');
      const afterCaps = sandbox.automataEngine.executableCapabilities.size;
      const afterRules = sandbox.rulesetEngine.rules.size;

      return {
        timestamp: Date.now(),
        passed: afterRules > beforeRules &&
          afterCaps > beforeCaps &&
          afterQuery.halHits.length >= beforeQuery.halHits.length &&
          (afterAddr.unresolvedDimensions.length <= beforeRes.address.unresolvedDimensions.length),
        baseline: {
          addressStatus: beforeAddrStatus,
          addressCode: beforeRes.address.addressCode,
          unresolvedEntities: beforeUnresolvedCount,
          rulesCount: beforeRules,
          executableCapabilities: beforeCaps,
          halHitsForHarmonic: beforeQuery.halHits.length
        },
        afterLearning: {
          addressStatus: afterAddr ? afterAddr.status : 'unknown',
          addressCode: afterAddr ? afterAddr.addressCode : 'none',
          unresolvedEntities: sandbox.ontologyEngine.getUnresolvedEntities().length,
          rulesCount: afterRules,
          executableCapabilities: afterCaps,
          halHitsForHarmonic: afterQuery.halHits.length,
          inferredRules: sandbox.rulesetEngine.getRulesByStatus().inferred,
          formationsCreated: sandbox.swarmEngine.formations.size,
          revisitNewlyResolved: revisit.newlyResolved
        }
      };
    }

    getDashboardSnapshot() {
      return {
        cycleCounter: this.cycleCounter,
        revisionCounter: this.revisionCounter,
        cycleStages: CYCLE_STAGES,
        engineSettings: this.settings,
        behaviorProfiles: this.behaviorEngine.getProfiles(),
        stats: {
          artifacts: this.artifacts.size,
          hal: this.halEngine.getStats(),
          spacetime: this.spacetimeGraph.getStats(),
          rules: {
            total: this.rulesetEngine.rules.size,
            primitives: this.rulesetEngine.primitives.size,
            byStatus: this.rulesetEngine.getRulesByStatus()
          },
          automata: this.automataEngine.getStats(),
          swarm: this.swarmEngine.getStats(),
          ontology: this.ontologyEngine.getStats(),
          reflection: this.reflectionEngine.getStats()
        },
        latestCycle: this.cycleTraces[0] || null,
        cycleHistory: this.cycleTraces.slice(0, 8),
        swarmParticles: Array.from(this.swarmEngine.particles.values()).slice(0, 80),
        swarmFormations: Array.from(this.swarmEngine.formations.values()).slice(0, 20),
        hexMeshCells: Array.from(this.automataEngine.hexMesh.values()).slice(0, 48),
        automataList: Array.from(this.automataEngine.automata.values()),
        knownOperations: Array.from(this.automataEngine.knownOperations.values()),
        executableCapabilities: Array.from(this.automataEngine.executableCapabilities.values()),
        rulesList: Array.from(this.rulesetEngine.rules.values()).slice(-50).reverse(),
        addressesList: Array.from(this.ontologyEngine.addresses.values()).slice(-50).reverse(),
        hypothesesList: Array.from(this.reflectionEngine.hypotheses.values()).slice(-30).reverse(),
        findingsList: this.reflectionEngine.findings.slice(0, 20),
        artifactsList: Array.from(this.artifacts.values()).slice(-30).reverse(),
        revisions: this.lineageRevisions.slice(0, 25)
      };
    }

    exportState() {
      return {
        schemaVersion: 2,
        exportedAt: Date.now(),
        cycleCounter: this.cycleCounter,
        revisionCounter: this.revisionCounter,
        settings: this.settings,
        completedHashes: Array.from(this.completedHashes),
        artifacts: Array.from(this.artifacts.values()),
        cycleTraces: this.cycleTraces,
        lineageRevisions: this.lineageRevisions,
        hal: this.halEngine.toJSON(),
        spacetime: this.spacetimeGraph.toJSON(),
        ruleset: this.rulesetEngine.toJSON(),
        ontology5D: this.ontologyEngine.toJSON(),
        automata: this.automataEngine.toJSON(),
        swarm: this.swarmEngine.toJSON(),
        reflection: this.reflectionEngine.toJSON(),
        behaviorDiscovery: this.behaviorEngine.toJSON()
      };
    }

    importState(snapshot) {
      if (!snapshot || typeof snapshot !== 'object') {
        throw new Error('Invalid Knowledge Base snapshot JSON');
      }
      this.cycleCounter = snapshot.cycleCounter || 0;
      this.revisionCounter = snapshot.revisionCounter || 0;
      if (snapshot.settings && typeof snapshot.settings === 'object') {
        this.settings = Object.assign({
          bookModeEnabled: true,
          autoDiscoverBehaviors: true,
          behavioralAddressing: true
        }, snapshot.settings);
      }
      this.completedHashes = new Set(Array.isArray(snapshot.completedHashes) ? snapshot.completedHashes : []);
      this.artifacts = new Map();
      if (Array.isArray(snapshot.artifacts)) {
        for (const a of snapshot.artifacts) this.artifacts.set(a.id, a);
      }
      this.cycleTraces = Array.isArray(snapshot.cycleTraces) ? snapshot.cycleTraces : [];
      this.lineageRevisions = Array.isArray(snapshot.lineageRevisions) ? snapshot.lineageRevisions : [];

      this.halEngine = HAL.fromJSON(snapshot.hal);
      this.spacetimeGraph = Spacetime.fromJSON(snapshot.spacetime);
      this.rulesetEngine = Ruleset.fromJSON(snapshot.ruleset);
      this.ontologyEngine = Ontology5D.fromJSON(snapshot.ontology5D);
      this.automataEngine = Automata.fromJSON(snapshot.automata);
      this.swarmEngine = Swarm.fromJSON(snapshot.swarm);
      this.reflectionEngine = Reflection.fromJSON(snapshot.reflection);
      this.behaviorEngine = BehaviorDiscovery.fromJSON(snapshot.behaviorDiscovery);
      return this.getDashboardSnapshot();
    }
  }

  if (typeof module !== 'undefined' && module.exports) {
    module.exports = { AutoMindEngine, CYCLE_STAGES };
  } else {
    root.AutoMindEngine = AutoMindEngine;
    root.AutoMindCycleStages = CYCLE_STAGES;
  }
})(typeof globalThis !== 'undefined' ? globalThis : this);

(function (root) {
  'use strict';

  /**
   * Hexagram Mesh Automata & Executable Capability Composition Engine.
   *
   * - Maintains a 2D axial Hexagram Mesh (q, r) with 6-neighbor connectivity
   *   and 6-bit hexagram state vectors [M, E, B, D, S, Resonance].
   * - Strictly distinguishes:
   *     1. knownOperations (declarative knowledge about an operation/rule)
   *     2. executableCapabilities (tested, verified, runnable JS pipelines)
   * - Composes simpler verified Automata into higher-order composite Automata
   *   and evaluates transformations against governing constraints.
   */
  const HEX_DIRS = [
    { q: 1, r: 0 },
    { q: 1, r: -1 },
    { q: 0, r: -1 },
    { q: -1, r: 0 },
    { q: -1, r: 1 },
    { q: 0, r: 1 }
  ];

  // Built-in pure-JS atomic operation primitives executable by Automata
  const PRIMITIVE_OPS = {
    tokenize_structure: (payload) => {
      const text = payload.text || '';
      const tokens = text.toLowerCase().replace(/[^a-z0-9_.\-/:#]+/g, ' ').trim().split(/\s+/).filter((t) => t.length >= 2);
      return { ok: tokens.length > 0, gain: Math.min(1, tokens.length / 25), output: { tokens } };
    },
    mine_bigrams: (payload) => {
      const toks = payload.tokens || [];
      const counts = new Map();
      for (let i = 0; i < toks.length - 1; i++) {
        const pair = `${toks[i]} -> ${toks[i + 1]}`;
        counts.set(pair, (counts.get(pair) || 0) + 1);
      }
      const recurring = Array.from(counts.entries())
        .filter((e) => e[1] >= 2)
        .sort((a, b) => b[1] - a[1])
        .slice(0, 12);
      return {
        ok: true,
        gain: Math.min(1, recurring.length * 0.18),
        output: { recurringBigrams: recurring.map(([seq, count]) => ({ seq, count })) }
      };
    },
    extract_math: (payload) => {
      const text = payload.text || '';
      const equations = text.match(/[a-zA-Z0-9_]+\s*[=<>]=?\s*[-+*/^()a-zA-Z0-9_.\s]+/g) || [];
      const numbers = text.match(/-?\d+(?:\.\d+)?/g) || [];
      return {
        ok: true,
        gain: Math.min(1, (equations.length * 0.25) + (numbers.length > 0 ? 0.15 : 0)),
        output: { equations: equations.slice(0, 16), numericCount: numbers.length }
      };
    },
    validate_constraints: (payload, ctx) => {
      if (!ctx || !ctx.rulesetEngine) return { ok: true, gain: 0.1, output: { violations: [], fired: [] } };
      const res = ctx.rulesetEngine.executeApplicableRules({
        tokens: payload.tokens || [],
        tokensSet: new Set(payload.tokens || []),
        metrics: payload.metrics || {}
      });
      return {
        ok: res.violations.length === 0,
        gain: Math.min(1, res.fired.length * 0.15),
        output: res
      };
    },
    link_spacetime_motifs: (payload, ctx) => {
      if (!ctx || !ctx.spacetimeGraph) return { ok: false, gain: 0, output: {} };
      const toks = (payload.tokens || []).slice(0, 18);
      let links = 0;
      for (let i = 0; i < toks.length - 1; i++) {
        if (toks[i] !== toks[i + 1]) {
          ctx.spacetimeGraph.link(`concept:${toks[i]}`, 'FOLLOWS', `concept:${toks[i + 1]}`, {
            artifactId: payload.artifactId,
            cycleId: payload.cycleId,
            weight: 0.35,
            confidence: 0.55,
            rationale: 'Sequential Automaton observation'
          });
          links += 1;
        }
      }
      return { ok: true, gain: Math.min(1, links * 0.08), output: { linksCreated: links } };
    },
    resolve_ontology: (payload, ctx) => {
      if (!ctx || !ctx.ontologyEngine || !payload.entity) return { ok: false, gain: 0, output: {} };
      const addr = ctx.ontologyEngine.resolveAddress(
        payload.entity,
        ctx.rulesetEngine,
        ctx.spacetimeGraph,
        payload.swarmInfo
      );
      return {
        ok: addr.status !== 'unresolved',
        gain: addr.status === 'resolved' ? 0.9 : addr.status === 'partial' ? 0.5 : 0.1,
        output: { address: addr }
      };
    }
  };

  class AutomataEngine {
    constructor() {
      // Map<automatonId, AutomatonUnit>
      this.automata = new Map();
      // Map<cellKey, { q, r, hexState, occupantIds, resonance }>
      this.hexMesh = new Map();
      // Declarative knowledge about operations (NOT yet executable capabilities)
      this.knownOperations = new Map();
      // Verified executable pipelines
      this.executableCapabilities = new Map();
      this.compositionCounter = 0;
      this.executionLog = [];
      this._bootstrapBaseAutomata();
    }

    _cellKey(q, r) {
      return `${q},${r}`;
    }

    _bootstrapBaseAutomata() {
      const seeds = [
        {
          id: 'auto_observer',
          name: 'Lexical & Structural Observer',
          kind: 'observer',
          q: 0,
          r: 0,
          hexState: 0b101101,
          ops: ['tokenize_structure']
        },
        {
          id: 'auto_pattern_miner',
          name: 'Sequence & Math Miner',
          kind: 'pattern_miner',
          q: 1,
          r: 0,
          hexState: 0b011110,
          ops: ['mine_bigrams', 'extract_math']
        },
        {
          id: 'auto_validator',
          name: 'Governing Law Validator',
          kind: 'validator',
          q: 0,
          r: 1,
          hexState: 0b001111,
          ops: ['validate_constraints']
        },
        {
          id: 'auto_linker',
          name: 'Spacetime Motif Linker',
          kind: 'transformer',
          q: -1,
          r: 1,
          hexState: 0b110011,
          ops: ['link_spacetime_motifs']
        },
        {
          id: 'auto_addresser',
          name: '5D Ontological Resolver',
          kind: 'address_resolver',
          q: -1,
          r: 0,
          hexState: 0b111110,
          ops: ['resolve_ontology']
        }
      ];

      for (const s of seeds) {
        this.registerAutomaton({
          id: s.id,
          name: s.name,
          kind: s.kind,
          meshPos: { q: s.q, r: s.r },
          hexState: s.hexState,
          pipeline: s.ops,
          verified: true,
          isComposite: false
        });
        for (const op of s.ops) {
          this.registerKnownOperation(op, `Core primitive operation: ${op}`, 'explicit');
          this.executableCapabilities.set(op, {
            id: op,
            name: op,
            automatonId: s.id,
            pipeline: [op],
            verified: true,
            passCount: 1,
            failCount: 0,
            avgGain: 0.5
          });
        }
      }
    }

    registerKnownOperation(name, description, origin) {
      const key = (name || '').toLowerCase().trim();
      if (!key) return null;
      if (!this.knownOperations.has(key)) {
        this.knownOperations.set(key, {
          name: key,
          description: description || key,
          origin: origin || 'discovered',
          hasExecutableCapability: this.executableCapabilities.has(key),
          discoveredAt: Date.now()
        });
      }
      return this.knownOperations.get(key);
    }

    registerAutomaton(spec) {
      const q = spec.meshPos ? spec.meshPos.q : 0;
      const r = spec.meshPos ? spec.meshPos.r : 0;
      const unit = {
        id: spec.id,
        name: spec.name,
        kind: spec.kind || 'transformer',
        meshPos: { q, r },
        hexState: typeof spec.hexState === 'number' ? spec.hexState & 63 : 0b010101,
        pipeline: Array.isArray(spec.pipeline) ? spec.pipeline.slice() : [],
        ruleIds: Array.isArray(spec.ruleIds) ? spec.ruleIds.slice() : [],
        energy: typeof spec.energy === 'number' ? spec.energy : 1.0,
        executionCount: spec.executionCount || 0,
        successCount: spec.successCount || 0,
        verified: Boolean(spec.verified),
        isComposite: Boolean(spec.isComposite),
        parents: spec.parents || [],
        createdAt: Date.now()
      };
      this.automata.set(unit.id, unit);
      this._placeInHexMesh(unit);
      return unit;
    }

    _placeInHexMesh(unit) {
      const key = this._cellKey(unit.meshPos.q, unit.meshPos.r);
      let cell = this.hexMesh.get(key);
      if (!cell) {
        cell = {
          q: unit.meshPos.q,
          r: unit.meshPos.r,
          hexState: unit.hexState,
          occupantIds: [],
          resonance: 0.5
        };
        this.hexMesh.set(key, cell);
      }
      if (!cell.occupantIds.includes(unit.id)) {
        cell.occupantIds.push(unit.id);
      }
      cell.hexState = (cell.hexState ^ unit.hexState) & 63;
    }

    /**
     * Hexagram Mesh Cellular Automaton tick:
     * Neighboring cells exchange 6-bit hexagram parity & resonance.
     */
    stepHexMesh() {
      const nextStates = new Map();
      for (const [key, cell] of this.hexMesh.entries()) {
        let neighborMask = 0;
        let neighborRes = 0;
        let nCount = 0;
        for (const d of HEX_DIRS) {
          const nb = this.hexMesh.get(this._cellKey(cell.q + d.q, cell.r + d.r));
          if (nb) {
            neighborMask ^= nb.hexState;
            neighborRes += nb.resonance;
            nCount += 1;
          }
        }
        const newState = nCount > 0 ? ((cell.hexState & 0b101010) | (neighborMask & 0b010101)) & 63 : cell.hexState;
        const avgRes = nCount > 0 ? (cell.resonance * 0.7 + (neighborRes / nCount) * 0.3) : cell.resonance;
        nextStates.set(key, { newState, avgRes });
      }

      for (const [key, upd] of nextStates.entries()) {
        const cell = this.hexMesh.get(key);
        cell.hexState = upd.newState;
        cell.resonance = Number(upd.avgRes.toFixed(4));
      }
    }

    executeAutomaton(automatonId, payload, ctx) {
      const unit = this.automata.get(automatonId);
      if (!unit) return { ok: false, error: 'Automaton not found' };

      let currentPayload = Object.assign({}, payload);
      let totalGain = 0;
      let allOk = true;
      const trace = [];

      for (const opName of unit.pipeline) {
        const fn = PRIMITIVE_OPS[opName];
        if (fn) {
          const res = fn(currentPayload, ctx);
          trace.push({ op: opName, ok: res.ok, gain: res.gain });
          totalGain += res.gain || 0;
          if (!res.ok) allOk = false;
          if (res.output) {
            currentPayload = Object.assign({}, currentPayload, res.output);
          }
        } else {
          // Rule-backed transform operation
          const cap = this.executableCapabilities.get(opName);
          if (cap && cap.ruleAction) {
            trace.push({ op: opName, ok: true, gain: 0.25, ruleAction: cap.ruleAction });
            totalGain += 0.25;
          } else {
            trace.push({ op: opName, ok: false, gain: 0, reason: 'Unimplemented primitive' });
            allOk = false;
          }
        }
      }

      unit.executionCount += 1;
      if (allOk) unit.successCount += 1;
      unit.hexState = (unit.hexState ^ (allOk ? 0b000101 : 0b100000)) & 63;

      const avgGain = unit.pipeline.length > 0 ? totalGain / unit.pipeline.length : 0;
      const logEntry = {
        automatonId: unit.id,
        ok: allOk,
        gain: Number(avgGain.toFixed(3)),
        timestamp: Date.now()
      };
      this.executionLog.push(logEntry);
      if (this.executionLog.length > 80) this.executionLog.shift();

      return { ok: allOk, gain: avgGain, output: currentPayload, trace };
    }

    /**
     * Converts a learned/explicit composition or transformation rule into
     * a tested executable Automaton capability.
     */
    learnCapabilityFromRule(rule, testPayload, ctx) {
      if (!rule) return null;
      const opKey = (rule.name || rule.id).toLowerCase().replace(/[^a-z0-9_]+/g, '_');
      this.registerKnownOperation(opKey, rule.sourceText, rule.epistemicStatus);

      if (rule.type === 'composition' && rule.action && rule.action.opA && rule.action.opB) {
        const composed = this.composeAutomataByOps(rule.action.opA, rule.action.opB, rule.action.targetName, testPayload, ctx);
        if (composed) return composed;
      }

      // Build a runnable capability wrapping rule validation + motif linking
      const candidateId = `auto_rule_${opKey.slice(0, 24)}`;
      if (this.automata.has(candidateId)) return this.automata.get(candidateId);

      const angle = (this.automata.size % 6);
      const dir = HEX_DIRS[angle];
      const ring = 1 + Math.floor(this.automata.size / 6);
      const candidate = this.registerAutomaton({
        id: candidateId,
        name: `RuleExec:${rule.name.slice(0, 24)}`,
        kind: 'transformer',
        meshPos: { q: dir.q * ring, r: dir.r * ring },
        hexState: (this.automata.size * 11) & 63,
        pipeline: ['tokenize_structure', 'validate_constraints'],
        ruleIds: [rule.id],
        verified: false,
        isComposite: true
      });

      const testRes = this.executeAutomaton(candidate.id, testPayload || { text: rule.sourceText }, ctx);
      if (testRes.ok) {
        candidate.verified = true;
        this.executableCapabilities.set(opKey, {
          id: opKey,
          name: rule.name,
          automatonId: candidate.id,
          pipeline: candidate.pipeline.slice(),
          ruleAction: rule.action,
          verified: true,
          passCount: 1,
          failCount: 0,
          avgGain: Number(testRes.gain.toFixed(3))
        });
        const known = this.knownOperations.get(opKey);
        if (known) known.hasExecutableCapability = true;
      }
      return candidate;
    }

    /**
     * Cooperatively compose two existing Automata pipelines into a new composite
     * Automaton, test it on current data, and preserve only if valid.
     */
    composeAutomataByOps(opA, opB, targetName, testPayload, ctx) {
      const resolvePipe = (name) => {
        if (PRIMITIVE_OPS[name]) return [name];
        for (const a of this.automata.values()) {
          if (a.id === name || a.kind === name || a.name.toLowerCase().includes(name.toLowerCase())) {
            return a.pipeline;
          }
        }
        return [];
      };

      const pipeA = resolvePipe(opA);
      const pipeB = resolvePipe(opB);
      const merged = Array.from(new Set([...pipeA, ...pipeB]));
      if (merged.length < 2) return null;

      const compName = targetName || `${opA}_x_${opB}`;
      const compId = `auto_comp_${++this.compositionCounter}`;
      const dir = HEX_DIRS[this.compositionCounter % 6];
      const ring = 2 + Math.floor(this.compositionCounter / 6);

      const unit = this.registerAutomaton({
        id: compId,
        name: compName,
        kind: 'composer',
        meshPos: { q: dir.q * ring, r: dir.r * ring },
        hexState: 0b111011,
        pipeline: merged,
        verified: false,
        isComposite: true,
        parents: [opA, opB]
      });

      const res = this.executeAutomaton(unit.id, testPayload || { text: 'composite test signal' }, ctx);
      if (res.ok) {
        unit.verified = true;
        const key = compName.toLowerCase().replace(/[^a-z0-9_]+/g, '_');
        this.registerKnownOperation(key, `Composite capability (${opA} + ${opB})`, 'composed');
        this.executableCapabilities.set(key, {
          id: key,
          name: compName,
          automatonId: unit.id,
          pipeline: merged,
          verified: true,
          passCount: 1,
          failCount: 0,
          avgGain: Number(res.gain.toFixed(3))
        });
        const known = this.knownOperations.get(key);
        if (known) known.hasExecutableCapability = true;
      }
      return unit;
    }

    getStats() {
      let verifiedCount = 0;
      let compositeCount = 0;
      for (const a of this.automata.values()) {
        if (a.verified) verifiedCount += 1;
        if (a.isComposite) compositeCount += 1;
      }
      return {
        automataCount: this.automata.size,
        verifiedAutomata: verifiedCount,
        compositeAutomata: compositeCount,
        hexCells: this.hexMesh.size,
        knownOperationsCount: this.knownOperations.size,
        executableCapabilitiesCount: this.executableCapabilities.size
      };
    }

    toJSON() {
      return {
        compositionCounter: this.compositionCounter,
        automata: Array.from(this.automata.values()),
        hexMesh: Array.from(this.hexMesh.entries()),
        knownOperations: Array.from(this.knownOperations.values()),
        executableCapabilities: Array.from(this.executableCapabilities.values()),
        executionLog: this.executionLog
      };
    }

    static fromJSON(data) {
      const eng = new AutomataEngine();
      if (!data) return eng;
      eng.automata.clear();
      eng.hexMesh.clear();
      eng.knownOperations.clear();
      eng.executableCapabilities.clear();

      eng.compositionCounter = data.compositionCounter || 0;
      if (Array.isArray(data.automata)) {
        for (const a of data.automata) eng.automata.set(a.id, a);
      }
      if (Array.isArray(data.hexMesh)) {
        for (const [k, cell] of data.hexMesh) eng.hexMesh.set(k, cell);
      }
      if (Array.isArray(data.knownOperations)) {
        for (const op of data.knownOperations) eng.knownOperations.set(op.name, op);
      }
      if (Array.isArray(data.executableCapabilities)) {
        for (const cap of data.executableCapabilities) eng.executableCapabilities.set(cap.id, cap);
      }
      eng.executionLog = Array.isArray(data.executionLog) ? data.executionLog : [];
      return eng;
    }
  }

  if (typeof module !== 'undefined' && module.exports) {
    module.exports = AutomataEngine;
  } else {
    root.AutomataEngine = AutomataEngine;
  }
})(typeof globalThis !== 'undefined' ? globalThis : this);

(function (root) {
  'use strict';

  /**
   * Five-Dimensional Ontological Addressing Engine.
   * Implements canonical 5D axes: Movement, Evolution, Being, Design, Space.
   * Assigns addresses from learned rules, structural evidence, and relational
   * context — never from arbitrary IDs, file paths, or raw vector hashes.
   * Preserves partial/unresolved addresses for future re-examination.
   */
  const DIMENSIONS = ['movement', 'evolution', 'being', 'design', 'space'];

  class Ontology5DEngine {
    constructor() {
      // Map<entityId, AddressRecord>
      this.addresses = new Map();
      this.lineageCounter = 0;
    }

    _tier(score) {
      return Math.min(5, Math.max(0, Math.round(score * 5)));
    }

    _descriptorFor(dim, score, context) {
      if (dim === 'movement') {
        if (score >= 0.72) return 'kinetic-flux';
        if (score >= 0.45) return 'oscillatory';
        if (score >= 0.2) return 'drift';
        return 'stationary';
      }
      if (dim === 'evolution') {
        if (score >= 0.75) return 'emergent-lineage';
        if (score >= 0.45) return 'adaptive';
        if (score >= 0.2) return 'nascent';
        return 'seed';
      }
      if (dim === 'being') {
        if (context && context.beingClass) return context.beingClass;
        if (score >= 0.7) return 'autonomous-agent';
        if (score >= 0.4) return 'coherent-entity';
        return 'proto-form';
      }
      if (dim === 'design') {
        if (score >= 0.72) return 'compositional';
        if (score >= 0.45) return 'structured';
        if (score >= 0.2) return 'modular';
        return 'amorphous';
      }
      if (dim === 'space') {
        if (score >= 0.7) return 'dense-hub';
        if (score >= 0.4) return 'connected-mesh';
        if (score >= 0.2) return 'peripheral';
        return 'isolated';
      }
      return 'undefined';
    }

    /**
     * Resolve or preserve-as-unresolved an entity's 5D Ontological Address
     * based on active ruleset triggers, structural properties, and Spacetime context.
     */
    resolveAddress(entity, rulesetEngine, spacetimeGraph, swarmInfo, behaviorEngine) {
      const prev = this.addresses.get(entity.id);
      const lineage = prev ? prev.lineage + 1 : ++this.lineageCounter;
      const tokensSet = new Set(entity.tokens || []);

      const context = {
        tokens: entity.tokens || [],
        tokensSet,
        metrics: {
          frequency: entity.observations || 1,
          resonance: swarmInfo ? swarmInfo.resonance : 0,
          coherence: entity.coherence || 0.5,
          tokens: (entity.tokens || []).length
        }
      };

      const ruleOutcome = rulesetEngine
        ? rulesetEngine.executeApplicableRules(context)
        : { fired: [], violations: [] };

      const dimData = {};
      const unresolvedDimensions = [];

      // Baseline empirical signals from structural/relational evidence (NOT paths/IDs)
      const relNeighbors = spacetimeGraph ? spacetimeGraph.getNeighbors(entity.id) : [];
      const hasRules = ruleOutcome.fired.filter((f) => f.action && f.action.kind === 'assign_dimension');

      const signals = {
        movement: {
          score: entity.movementSignal !== undefined ? entity.movementSignal : (swarmInfo ? swarmInfo.speed : 0),
          hasEvidence: entity.movementSignal !== undefined || (swarmInfo && swarmInfo.speed > 0),
          evidence: []
        },
        evolution: {
          score: Math.min(1, ((entity.observations || 1) - 1) * 0.2 + (prev ? 0.25 : 0) + (entity.evolutionSignal || 0)),
          hasEvidence: (entity.observations || 1) > 1 || Boolean(prev) || entity.evolutionSignal !== undefined,
          evidence: []
        },
        being: {
          score: entity.beingSignal !== undefined ? entity.beingSignal : (entity.kind ? 0.55 : 0),
          hasEvidence: Boolean(entity.kind) || entity.beingSignal !== undefined,
          evidence: []
        },
        design: {
          score: entity.designSignal !== undefined ? entity.designSignal : Math.min(1, (entity.structuralDepth || 0) * 0.25),
          hasEvidence: (entity.structuralDepth || 0) > 0 || entity.designSignal !== undefined,
          evidence: []
        },
        space: {
          score: Math.min(1, relNeighbors.length * 0.16 + (swarmInfo ? swarmInfo.clusterDensity * 0.35 : 0)),
          hasEvidence: relNeighbors.length > 0 || Boolean(swarmInfo),
          evidence: []
        }
      };

      if (signals.being.hasEvidence && entity.kind) {
        signals.being.evidence.push({ ruleId: 'ontic_kind', rationale: `Identified ontological kind: ${entity.kind}` });
      }
      if (signals.space.hasEvidence) {
        signals.space.evidence.push({
          ruleId: 'spacetime_topology',
          rationale: `Anchored by ${relNeighbors.length} Semantic Spacetime relation(s)`
        });
      }
      if (signals.movement.hasEvidence) {
        signals.movement.evidence.push({
          ruleId: 'dynamic_flux',
          rationale: `Observed dynamic state transition / swarm velocity`
        });
      }
      if (signals.evolution.hasEvidence) {
        signals.evolution.evidence.push({
          ruleId: 'lineage_progression',
          rationale: `Revision/observation lineage depth ${lineage}`
        });
      }
      if (signals.design.hasEvidence) {
        signals.design.evidence.push({
          ruleId: 'structural_form',
          rationale: `Structural signature depth ${entity.structuralDepth || 1}`
        });
      }

      // Apply empirically discovered subject behaviors (e.g., unnamed morphological & spacetime dynamics)
      let behavioralBasis = [];
      if (behaviorEngine && entity.adaptAddressing !== false) {
        const bOut = behaviorEngine.scoreEntityWithBehaviors(entity, spacetimeGraph);
        behavioralBasis = bOut.appliedBehaviors || [];
        for (const dim of DIMENSIONS) {
          const adj = (bOut.adjustments && bOut.adjustments[dim]) || 0;
          if (adj > 0.01) {
            signals[dim].score = Math.min(1, signals[dim].score + adj);
            signals[dim].hasEvidence = true;
            const bRats = (bOut.rationales && bOut.rationales[dim]) || [];
            for (const rat of bRats) {
              signals[dim].evidence.push({ ruleId: 'discovered_behavior', rationale: rat });
            }
          }
        }
      }

      // Apply explicit/learned addressing rules
      for (let i = 0; i < hasRules.length; i++) {
        const f = hasRules[i];
        const d = f.action.dimension;
        if (signals[d]) {
          signals[d].score = Math.min(1, Math.max(0.35, signals[d].score + (f.action.boost || 0.2)));
          signals[d].hasEvidence = true;
          signals[d].descriptorOverride = f.action.descriptor;
          signals[d].evidence.push({ ruleId: f.ruleId, rationale: `Rule ${f.name} assigned ${d}` });
        }
      }

      for (const dim of DIMENSIONS) {
        const s = signals[dim];
        const resolved = s.hasEvidence && s.score > 0.05;
        if (!resolved) unresolvedDimensions.push(dim);
        const clamped = Number(Math.max(0, Math.min(1, s.score)).toFixed(3));
        dimData[dim] = {
          score: clamped,
          tier: resolved ? this._tier(clamped) : null,
          descriptor: resolved
            ? s.descriptorOverride || this._descriptorFor(dim, clamped, { beingClass: entity.kind })
            : 'unresolved',
          resolved,
          evidence: s.evidence
        };
      }

      const status =
        unresolvedDimensions.length === 0
          ? 'resolved'
          : unresolvedDimensions.length < DIMENSIONS.length
          ? 'partial'
          : 'unresolved';

      const codeParts = DIMENSIONS.map((d) => {
        const prefix = d.charAt(0).toUpperCase();
        return dimData[d].resolved ? `${prefix}${dimData[d].tier}` : `${prefix}?`;
      });

      const addressCode = `${codeParts.join('.')}::${entity.kind || 'unknown'}#${lineage}`;

      const record = {
        entityId: entity.id,
        label: entity.label || entity.id,
        kind: entity.kind || 'unknown',
        addressCode,
        status,
        lineage,
        dimensions: dimData,
        unresolvedDimensions,
        behavioralBasis,
        vector5D: DIMENSIONS.map((d) => dimData[d].score),
        hexCoord: this._project5DToHex(dimData),
        updatedAt: Date.now()
      };

      this.addresses.set(entity.id, record);
      return record;
    }

    _project5DToHex(dimData) {
      const q = Math.round((dimData.movement.score - dimData.being.score) * 3 + (dimData.space.score - 0.5) * 4);
      const r = Math.round((dimData.evolution.score - dimData.design.score) * 3 + (dimData.space.score - 0.5) * 2);
      return { q, r };
    }

    getUnresolvedEntities() {
      const list = [];
      for (const rec of this.addresses.values()) {
        if (rec.status !== 'resolved') list.push(rec);
      }
      return list;
    }

    navigateByDimension(dimension, minScore) {
      const dim = (dimension || 'being').toLowerCase();
      const threshold = typeof minScore === 'number' ? minScore : 0.4;
      const out = [];
      for (const rec of this.addresses.values()) {
        const d = rec.dimensions[dim];
        if (d && d.resolved && d.score >= threshold) {
          out.push(rec);
        }
      }
      out.sort((a, b) => b.dimensions[dim].score - a.dimensions[dim].score);
      return out;
    }

    getStats() {
      let resolved = 0;
      let partial = 0;
      let unresolved = 0;
      for (const rec of this.addresses.values()) {
        if (rec.status === 'resolved') resolved += 1;
        else if (rec.status === 'partial') partial += 1;
        else unresolved += 1;
      }
      return {
        totalAddressed: this.addresses.size,
        resolved,
        partial,
        unresolved
      };
    }

    toJSON() {
      return {
        lineageCounter: this.lineageCounter,
        addresses: Array.from(this.addresses.values())
      };
    }

    static fromJSON(data) {
      const eng = new Ontology5DEngine();
      if (!data) return eng;
      eng.lineageCounter = data.lineageCounter || 0;
      if (Array.isArray(data.addresses)) {
        for (const a of data.addresses) eng.addresses.set(a.entityId, a);
      }
      return eng;
    }
  }

  if (typeof module !== 'undefined' && module.exports) {
    module.exports = Ontology5DEngine;
  } else {
    root.Ontology5DEngine = Ontology5DEngine;
  }
})(typeof globalThis !== 'undefined' ? globalThis : this);

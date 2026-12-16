(function (root) {
  'use strict';

  const FUNCTION_WORDS = new Set([
    'the', 'and', 'for', 'with', 'from', 'into', 'onto', 'that', 'this', 'these', 'those',
    'where', 'when', 'which', 'while', 'within', 'across', 'toward', 'towards', 'through',
    'between', 'among', 'above', 'below', 'under', 'over', 'after', 'before', 'about',
    'their', 'there', 'here', 'every', 'each', 'some', 'many', 'such', 'more', 'most',
    'have', 'has', 'had', 'were', 'was', 'are', 'been', 'being', 'will', 'would', 'could',
    'should', 'than', 'then', 'only', 'also', 'very', 'just', 'like', 'make', 'made'
  ]);

  /**
   * Unsupervised Subject-Behavior Discovery Engine (Pure JavaScript).
   *
   * Empirically identifies structural, morphological, and spacetime-relational
   * behaviors from raw ingested corpora and graphs WITHOUT relying on explicit
   * topic names or keyword labels. Discovered behavioral profiles dynamically
   * drive 5D Ontological Addressing and inferred ruleset generation.
   */
  class BehaviorDiscoveryEngine {
    constructor() {
      // Map<behaviorId, BehaviorProfile>
      this.profiles = new Map();
      // Persistent empirical root families across books/sections: Map<stem, Set<variant>>
      this.stemFamilies = new Map();
      this.affixCounts = new Map();
      this.observedPairs = new Map();
    }

    /**
     * Analyze tokens + structural relations for unnamed morphological and
     * relational-topological behaviors.
     */
    analyze(extracted, spacetimeGraph, opts) {
      const options = opts || {};
      const autoDiscover = options.autoDiscover !== false;
      const tokens = Array.isArray(extracted && extracted.tokens) ? extracted.tokens : [];
      if (!autoDiscover || tokens.length === 0) {
        return {
          discovered: [],
          morphoMetrics: null,
          topologyMetrics: null,
          activeProfiles: Array.from(this.profiles.values())
        };
      }

      const morpho = this._analyzeMorphology(tokens);
      const topology = this._analyzeRelationalTopology(tokens, extracted, spacetimeGraph);
      const discovered = [];

      // 1) Implicit Morphological Behavior (detected strictly from affix & stem-family structure)
      if (morpho.morphoSignal >= 0.18 || morpho.productiveFamilyCount >= 2) {
        const id = 'behavior_implicit_morpho_paradigm';
        const prev = this.profiles.get(id);
        const strength = Number(Math.min(0.99, Math.max(prev ? prev.strength : 0, morpho.morphoSignal)).toFixed(3));
        const profile = {
          id,
          kind: 'morphological_derivation',
          label: 'Unnamed Morpho-Derivational Paradigm',
          strength,
          observations: (prev ? prev.observations : 0) + 1,
          evidenceSummary: `${morpho.productiveFamilyCount} multi-variant root families, ${morpho.topAffixes.length} productive affixes (density ${(morpho.morphoSignal * 100).toFixed(0)}%)`,
          sampleFamilies: morpho.sampleFamilies,
          topAffixes: morpho.topAffixes,
          addressingWeights: {
            beingBoost: Number((morpho.stemInvarianceRatio * 0.35).toFixed(3)),
            designBoost: Number((morpho.affixDiversityRatio * 0.42).toFixed(3)),
            evolutionBoost: Number((morpho.variantSpreadRatio * 0.4).toFixed(3))
          },
          updatedAt: Date.now()
        };
        this.profiles.set(id, profile);
        discovered.push(profile);
      }

      // 2) Implicit Spacetime-Relational Behavior (detected strictly from directed trajectories,
      // nesting containment, projection hubs, and neighborhood clustering — no topic words needed)
      if (topology.topologySignal >= 0.22 || topology.asymmetricFlowCount >= 2 || topology.containmentDepth >= 2) {
        const id = 'behavior_implicit_spacetime_topology';
        const prev = this.profiles.get(id);
        const strength = Number(Math.min(0.99, Math.max(prev ? prev.strength : 0, topology.topologySignal)).toFixed(3));
        const profile = {
          id,
          kind: 'spacetime_relational_flow',
          label: 'Unnamed Directional Flow & Relational Topology',
          strength,
          observations: (prev ? prev.observations : 0) + 1,
          evidenceSummary: `${topology.asymmetricFlowCount} directed state chains, nesting depth ${topology.containmentDepth}, clustering ${(topology.hubReciprocity * 100).toFixed(0)}%`,
          sampleChains: topology.sampleChains,
          addressingWeights: {
            movementBoost: Number((topology.directionalFlowRatio * 0.45).toFixed(3)),
            spaceBoost: Number((topology.hubDensityRatio * 0.42).toFixed(3)),
            evolutionBoost: Number((topology.chainDepthRatio * 0.32).toFixed(3)),
            beingBoost: Number((topology.projectionRatio * 0.25).toFixed(3))
          },
          updatedAt: Date.now()
        };
        this.profiles.set(id, profile);
        discovered.push(profile);
      }

      return {
        discovered,
        morphoMetrics: morpho,
        topologyMetrics: topology,
        activeProfiles: Array.from(this.profiles.values())
      };
    }

    _analyzeMorphology(tokens) {
      const uniqueWords = [];
      const seen = new Set();
      for (let i = 0; i < tokens.length; i++) {
        const w = tokens[i].replace(/[^a-z]/g, '');
        if (w.length >= 4 && w.length <= 28 && !FUNCTION_WORDS.has(w) && !seen.has(w)) {
          seen.add(w);
          uniqueWords.push(w);
        }
      }

      // Build shared root stems (length >= 4) across corpus + persistent stemFamilies
      const localRoots = new Map();
      const sorted = uniqueWords.slice().sort((a, b) => a.length - b.length);
      for (let i = 0; i < sorted.length; i++) {
        const word = sorted[i];
        let matchedRoot = null;
        for (let rLen = Math.min(word.length - 1, 7); rLen >= 4; rLen--) {
          const cand = word.slice(0, rLen);
          if (!FUNCTION_WORDS.has(cand) && (seen.has(cand) || this.stemFamilies.has(cand) || localRoots.has(cand))) {
            matchedRoot = cand;
            break;
          }
        }
        const rootKey = matchedRoot || (word.length >= 5 ? word.slice(0, Math.max(4, word.length - 2)) : word);
        if (!localRoots.has(rootKey)) localRoots.set(rootKey, new Set());
        localRoots.get(rootKey).add(word);

        if (!this.stemFamilies.has(rootKey)) this.stemFamilies.set(rootKey, new Set());
        this.stemFamilies.get(rootKey).add(word);

        if (matchedRoot && word.length > matchedRoot.length) {
          const suffix = `-${word.slice(matchedRoot.length)}`;
          if (suffix.length >= 2 && suffix.length <= 6) {
            this.affixCounts.set(suffix, (this.affixCounts.get(suffix) || 0) + 1);
          }
        }
        // Check recurring prefixes against existing roots (>= 4 chars)
        for (let pLen = 2; pLen <= 4; pLen++) {
          if (word.length - pLen >= 4) {
            const remainder = word.slice(pLen);
            if (!FUNCTION_WORDS.has(remainder) && (seen.has(remainder) || this.stemFamilies.has(remainder))) {
              const prefix = `${word.slice(0, pLen)}-`;
              this.affixCounts.set(prefix, (this.affixCounts.get(prefix) || 0) + 1);
              if (!this.stemFamilies.has(remainder)) this.stemFamilies.set(remainder, new Set());
              this.stemFamilies.get(remainder).add(word);
              this.stemFamilies.get(remainder).add(remainder);
            }
          }
        }
      }

      const productiveFamilies = [];
      let variantTokenTotal = 0;
      for (const [stem, variants] of this.stemFamilies.entries()) {
        if (variants.size >= 2) {
          variantTokenTotal += variants.size;
          productiveFamilies.push({
            stem,
            variants: Array.from(variants).slice(0, 6),
            size: variants.size
          });
        }
      }
      productiveFamilies.sort((a, b) => b.size - a.size);

      const topAffixes = Array.from(this.affixCounts.entries())
        .filter((e) => e[1] >= 2)
        .sort((a, b) => b[1] - a[1])
        .slice(0, 8)
        .map(([affix, count]) => ({ affix, count }));

      const denom = Math.max(1, uniqueWords.length);
      const localMultiCount = Array.from(localRoots.values()).filter((s) => s.size >= 2).length;
      const stemInvarianceRatio = Math.min(1, productiveFamilies.length / Math.max(4, denom * 0.25));
      const affixDiversityRatio = Math.min(1, topAffixes.length / 5);
      const variantSpreadRatio = Math.min(1, (localMultiCount * 2 + variantTokenTotal * 0.25) / Math.max(6, denom));
      const morphoSignal = Number(
        Math.min(1, stemInvarianceRatio * 0.4 + affixDiversityRatio * 0.35 + variantSpreadRatio * 0.25).toFixed(3)
      );

      return {
        uniqueWords: uniqueWords.length,
        productiveFamilyCount: productiveFamilies.length,
        sampleFamilies: productiveFamilies.slice(0, 5),
        topAffixes,
        stemInvarianceRatio,
        affixDiversityRatio,
        variantSpreadRatio,
        morphoSignal
      };
    }

    _analyzeRelationalTopology(tokens, extracted, spacetimeGraph) {
      // Track directed asymmetric transitions over content tokens across chapters/sections
      const contentTokens = tokens.filter((t) => t && t.length >= 3 && !FUNCTION_WORDS.has(t));
      for (let i = 0; i < contentTokens.length - 1; i++) {
        const a = contentTokens[i];
        const b = contentTokens[i + 1];
        if (!a || !b || a === b) continue;
        const k = `${a}|${b}`;
        this.observedPairs.set(k, (this.observedPairs.get(k) || 0) + 1);
      }
      // Also incorporate directed structural relations discovered in spacetimeGraph
      if (spacetimeGraph && Array.isArray(spacetimeGraph.edges)) {
        for (let i = 0; i < Math.min(80, spacetimeGraph.edges.length); i++) {
          const e = spacetimeGraph.edges[i];
          if (!e) continue;
          if (e.canonicalType === 'FOLLOWS' || e.canonicalType === 'CAUSES') {
            const fromNode = spacetimeGraph.nodes.get(e.from);
            const toNode = spacetimeGraph.nodes.get(e.to);
            if (fromNode && toNode) {
              const k = `${fromNode.label}|${toNode.label}`;
              this.observedPairs.set(k, Math.max(this.observedPairs.get(k) || 0, e.observations || 1));
            }
          }
        }
      }

      let asymmetricFlowCount = 0;
      const sampleChains = [];
      for (const [k, fwd] of this.observedPairs.entries()) {
        const [a, b] = k.split('|');
        const rev = this.observedPairs.get(`${b}|${a}`) || 0;
        if (fwd >= 2 && fwd > rev * 1.5) {
          asymmetricFlowCount += 1;
          if (sampleChains.length < 5) sampleChains.push(`${a} -> ${b} (${fwd}x)`);
        }
      }

      const stStats = spacetimeGraph ? spacetimeGraph.getStats() : { nodeCount: 0, edgeCount: 0, relationsByType: {} };
      const byRel = stStats.relationsByType || {};
      const containsCount = byRel.CONTAINS || 0;
      const followsCount = byRel.FOLLOWS || 0;
      const expressesCount = byRel.EXPRESSES || 0;
      const nearCount = byRel.NEAR || 0;
      const totalEdges = Math.max(1, stStats.edgeCount || 0);

      const containmentDepth = (extracted && extracted.structuralDepth ? extracted.structuralDepth : 1) +
        (containsCount >= 3 ? 1 : 0);

      const directionalFlowRatio = Math.min(1, (asymmetricFlowCount + followsCount * 0.5) / 6);
      const hubDensityRatio = Math.min(1, (stStats.edgeCount / Math.max(1, stStats.nodeCount)) / 3);
      const chainDepthRatio = Math.min(1, (containmentDepth + (followsCount > 0 ? 1 : 0)) / 5);
      const projectionRatio = Math.min(1, (expressesCount + nearCount * 0.5) / Math.max(4, totalEdges));
      const hubReciprocity = Math.min(1, (nearCount + expressesCount) / Math.max(3, totalEdges));

      const topologySignal = Number(
        Math.min(
          1,
          directionalFlowRatio * 0.35 +
            hubDensityRatio * 0.25 +
            chainDepthRatio * 0.22 +
            projectionRatio * 0.18
        ).toFixed(3)
      );

      return {
        asymmetricFlowCount,
        containmentDepth,
        sampleChains,
        directionalFlowRatio,
        hubDensityRatio,
        chainDepthRatio,
        projectionRatio,
        hubReciprocity,
        topologySignal
      };
    }

    /**
     * Compute entity-specific 5D ontological signals derived from discovered
     * morphological & relational behaviors.
     */
    scoreEntityWithBehaviors(entity, spacetimeGraph) {
      const tokens = Array.isArray(entity && entity.tokens) ? entity.tokens : [];
      const activeProfiles = Array.from(this.profiles.values());
      if (activeProfiles.length === 0) {
        return { adjustments: {}, appliedBehaviors: [], rationales: {} };
      }

      const adjustments = { movement: 0, evolution: 0, being: 0, design: 0, space: 0 };
      const rationales = { movement: [], evolution: [], being: [], design: [], space: [] };
      const appliedBehaviors = [];

      // Check how strongly this entity participates in discovered stem families
      let matchedFamilies = 0;
      let totalVariants = 0;
      for (const tok of tokens) {
        const clean = tok.replace(/[^a-z]/g, '');
        if (!clean) continue;
        for (const [stem, variants] of this.stemFamilies.entries()) {
          if (variants.size >= 2 && (clean === stem || variants.has(clean))) {
            matchedFamilies += 1;
            totalVariants += variants.size;
            break;
          }
        }
      }

      const morphoProfile = this.profiles.get('behavior_implicit_morpho_paradigm');
      if (morphoProfile && matchedFamilies > 0) {
        const participation = Math.min(1, matchedFamilies / 4);
        const dBoost = morphoProfile.addressingWeights.designBoost * (0.5 + 0.5 * participation);
        const eBoost = morphoProfile.addressingWeights.evolutionBoost * (0.4 + 0.6 * Math.min(1, totalVariants / 10));
        const bBoost = morphoProfile.addressingWeights.beingBoost * (0.5 + 0.5 * participation);
        adjustments.design += dBoost;
        adjustments.evolution += eBoost;
        adjustments.being += bBoost;
        rationales.design.push(`Implicit morpho-affix structure (${matchedFamilies} root families)`);
        rationales.evolution.push(`Root-to-variant derivation span (${totalVariants} forms)`);
        rationales.being.push(`Invariant lexical root anchor`);
        appliedBehaviors.push('Morphological Derivation');
      }

      const topoProfile = this.profiles.get('behavior_implicit_spacetime_topology');
      if (topoProfile && spacetimeGraph) {
        const neighbors = spacetimeGraph.getNeighbors(entity.id);
        let follows = 0;
        let contains = 0;
        let expresses = 0;
        for (const n of neighbors) {
          const ct = n.edge.canonicalType;
          if (ct === 'FOLLOWS') follows++;
          else if (ct === 'CONTAINS') contains++;
          else if (ct === 'EXPRESSES') expresses++;
        }
        const mBoost = topoProfile.addressingWeights.movementBoost * Math.min(1, 0.35 + follows * 0.22);
        const sBoost = topoProfile.addressingWeights.spaceBoost * Math.min(1, 0.3 + neighbors.length * 0.14);
        const eBoost = topoProfile.addressingWeights.evolutionBoost * Math.min(1, 0.25 + (follows + contains) * 0.18);
        const bBoost = topoProfile.addressingWeights.beingBoost * Math.min(1, 0.3 + expresses * 0.2);

        adjustments.movement += mBoost;
        adjustments.space += sBoost;
        adjustments.evolution += eBoost;
        adjustments.being += bBoost;
        rationales.movement.push(`Implicit directed trajectory flow (${follows} seq edges)`);
        rationales.space.push(`Relational topology connectivity (${neighbors.length} links, ${contains} containment)`);
        if (expresses > 0) rationales.being.push(`Cross-form projection invariant (${expresses} expressions)`);
        appliedBehaviors.push('Spacetime-Relational Topology');
      }

      return { adjustments, appliedBehaviors, rationales };
    }

    getProfiles() {
      return Array.from(this.profiles.values());
    }

    toJSON() {
      return {
        profiles: Array.from(this.profiles.values()),
        stemFamilies: Array.from(this.stemFamilies.entries())
          .filter((e) => e[1].size >= 2)
          .slice(0, 120)
          .map(([k, v]) => [k, Array.from(v)]),
        affixCounts: Array.from(this.affixCounts.entries()).slice(0, 60),
        observedPairs: Array.from(this.observedPairs.entries())
          .filter((e) => e[1] >= 2)
          .slice(0, 120)
      };
    }

    static fromJSON(data) {
      const eng = new BehaviorDiscoveryEngine();
      if (!data) return eng;
      if (Array.isArray(data.profiles)) {
        for (const p of data.profiles) eng.profiles.set(p.id, p);
      }
      if (Array.isArray(data.stemFamilies)) {
        for (const [k, vals] of data.stemFamilies) {
          eng.stemFamilies.set(k, new Set(Array.isArray(vals) ? vals : []));
        }
      }
      if (Array.isArray(data.affixCounts)) {
        for (const [k, c] of data.affixCounts) eng.affixCounts.set(k, c);
      }
      if (Array.isArray(data.observedPairs)) {
        for (const [k, c] of data.observedPairs) eng.observedPairs.set(k, c);
      }
      return eng;
    }
  }

  if (typeof module !== 'undefined' && module.exports) {
    module.exports = BehaviorDiscoveryEngine;
  } else {
    root.BehaviorDiscoveryEngine = BehaviorDiscoveryEngine;
  }
})(typeof globalThis !== 'undefined' ? globalThis : this);

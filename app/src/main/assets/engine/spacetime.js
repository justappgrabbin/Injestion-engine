(function (root) {
  'use strict';

  /**
   * Semantic Spacetime Graph Engine.
   * Models durable contextual relationships with the 4 canonical spacetime
   * relation types (CONTAINS, FOLLOWS, EXPRESSES, NEAR) plus rule-derived
   * predicates, tracking full provenance and multi-hop spreading activation.
   */
  const CANONICAL_RELATIONS = ['CONTAINS', 'FOLLOWS', 'EXPRESSES', 'NEAR'];

  class SemanticSpacetimeGraph {
    constructor() {
      // Map<nodeId, NodeObj>
      this.nodes = new Map();
      // Map<edgeKey, EdgeObj>
      this.edges = new Map();
      // Adjacency indices
      this.outgoing = new Map();
      this.incoming = new Map();
    }

    upsertNode(nodeInput) {
      const id = nodeInput.id;
      const now = Date.now();
      const existing = this.nodes.get(id);
      if (existing) {
        existing.label = nodeInput.label || existing.label;
        existing.kind = nodeInput.kind || existing.kind;
        existing.updatedAt = now;
        existing.observations += 1;
        if (nodeInput.properties) {
          existing.properties = Object.assign({}, existing.properties, nodeInput.properties);
        }
        if (nodeInput.artifactId && !existing.provenance.artifactIds.includes(nodeInput.artifactId)) {
          existing.provenance.artifactIds.push(nodeInput.artifactId);
        }
        if (nodeInput.cycleId && !existing.provenance.cycleIds.includes(nodeInput.cycleId)) {
          existing.provenance.cycleIds.push(nodeInput.cycleId);
        }
        if (nodeInput.ruleId && !existing.provenance.ruleIds.includes(nodeInput.ruleId)) {
          existing.provenance.ruleIds.push(nodeInput.ruleId);
        }
        return existing;
      }

      const node = {
        id: id,
        label: nodeInput.label || id,
        kind: nodeInput.kind || 'concept',
        properties: nodeInput.properties ? Object.assign({}, nodeInput.properties) : {},
        observations: 1,
        createdAt: now,
        updatedAt: now,
        provenance: {
          artifactIds: nodeInput.artifactId ? [nodeInput.artifactId] : [],
          cycleIds: nodeInput.cycleId ? [nodeInput.cycleId] : [],
          ruleIds: nodeInput.ruleId ? [nodeInput.ruleId] : []
        }
      };
      this.nodes.set(id, node);
      if (!this.outgoing.has(id)) this.outgoing.set(id, new Set());
      if (!this.incoming.has(id)) this.incoming.set(id, new Set());
      return node;
    }

    link(sourceId, relation, targetId, meta) {
      if (!sourceId || !targetId || sourceId === targetId) return null;
      if (!this.nodes.has(sourceId)) this.upsertNode({ id: sourceId, label: sourceId });
      if (!this.nodes.has(targetId)) this.upsertNode({ id: targetId, label: targetId });

      const rel = (relation || 'NEAR').toUpperCase();
      const key = `${sourceId}|${rel}|${targetId}`;
      const info = meta || {};
      const now = Date.now();
      const existing = this.edges.get(key);

      if (existing) {
        existing.weight = Math.min(10.0, existing.weight + (info.weight || 0.25));
        existing.evidenceCount += 1;
        existing.confidence = Math.min(0.99, Math.max(existing.confidence, info.confidence || 0.5) + 0.04);
        existing.updatedAt = now;
        if (info.artifactId && !existing.provenance.artifactIds.includes(info.artifactId)) {
          existing.provenance.artifactIds.push(info.artifactId);
        }
        if (info.ruleId && !existing.provenance.ruleIds.includes(info.ruleId)) {
          existing.provenance.ruleIds.push(info.ruleId);
        }
        if (info.rationale && !existing.provenance.rationales.includes(info.rationale)) {
          existing.provenance.rationales.push(info.rationale);
        }
        return existing;
      }

      const edge = {
        key: key,
        source: sourceId,
        target: targetId,
        relation: rel,
        canonicalType: CANONICAL_RELATIONS.includes(rel) ? rel : (info.canonicalType || 'EXPRESSES'),
        weight: info.weight || 1.0,
        confidence: info.confidence || 0.6,
        evidenceCount: 1,
        createdAt: now,
        updatedAt: now,
        provenance: {
          artifactIds: info.artifactId ? [info.artifactId] : [],
          cycleId: info.cycleId || null,
          ruleIds: info.ruleId ? [info.ruleId] : [],
          rationales: info.rationale ? [info.rationale] : []
        }
      };

      this.edges.set(key, edge);
      this.outgoing.get(sourceId).add(key);
      this.incoming.get(targetId).add(key);
      return edge;
    }

    getNeighbors(nodeId, relationFilter) {
      const results = [];
      const outKeys = this.outgoing.get(nodeId);
      if (outKeys) {
        for (const k of outKeys) {
          const e = this.edges.get(k);
          if (!e) continue;
          if (!relationFilter || e.relation === relationFilter || e.canonicalType === relationFilter) {
            results.push({ direction: 'outgoing', edge: e, node: this.nodes.get(e.target) });
          }
        }
      }
      const inKeys = this.incoming.get(nodeId);
      if (inKeys) {
        for (const k of inKeys) {
          const e = this.edges.get(k);
          if (!e) continue;
          if (!relationFilter || e.relation === relationFilter || e.canonicalType === relationFilter) {
            results.push({ direction: 'incoming', edge: e, node: this.nodes.get(e.source) });
          }
        }
      }
      return results;
    }

    /**
     * Spreading activation traversal across Semantic Spacetime.
     */
    traverse(seedIds, maxHops, relationFilter) {
      const hops = Math.min(4, maxHops || 2);
      const activation = new Map();
      const visitedPaths = [];
      const queue = [];

      for (const sid of seedIds) {
        if (this.nodes.has(sid)) {
          activation.set(sid, 1.0);
          queue.push({ id: sid, depth: 0, energy: 1.0 });
        }
      }

      while (queue.length > 0) {
        const curr = queue.shift();
        if (curr.depth >= hops) continue;
        const neighbors = this.getNeighbors(curr.id, relationFilter);
        for (let i = 0; i < neighbors.length; i++) {
          const n = neighbors[i];
          if (!n.node) continue;
          const decay = 0.62 * Math.min(1.0, n.edge.weight * 0.45) * n.edge.confidence;
          const nextEnergy = curr.energy * Math.max(0.15, decay);
          if (nextEnergy < 0.08) continue;

          const prev = activation.get(n.node.id) || 0;
          if (nextEnergy > prev) {
            activation.set(n.node.id, nextEnergy);
            queue.push({ id: n.node.id, depth: curr.depth + 1, energy: nextEnergy });
          }
          visitedPaths.push({
            from: curr.id,
            relation: n.edge.relation,
            to: n.node.id,
            direction: n.direction,
            confidence: Number(n.edge.confidence.toFixed(3)),
            evidenceCount: n.edge.evidenceCount
          });
        }
      }

      const rankedNodes = Array.from(activation.entries())
        .map(([id, score]) => ({
          node: this.nodes.get(id),
          activation: Number(score.toFixed(4))
        }))
        .sort((a, b) => b.activation - a.activation);

      return {
        nodes: rankedNodes,
        paths: visitedPaths.slice(0, 60)
      };
    }

    searchNodes(query, limit) {
      const q = (query || '').toLowerCase().trim();
      if (!q) return [];
      const terms = q.split(/\s+/).filter(Boolean);
      const matches = [];

      for (const node of this.nodes.values()) {
        const hay = `${node.id} ${node.label} ${node.kind} ${JSON.stringify(node.properties)}`.toLowerCase();
        let hit = 0;
        for (const t of terms) {
          if (hay.includes(t)) hit += 1;
        }
        if (hit > 0) {
          const score = (hit / terms.length) * (0.7 + 0.3 * Math.min(1, node.observations / 5));
          matches.push({ node, score: Number(score.toFixed(4)) });
        }
      }
      matches.sort((a, b) => b.score - a.score);
      return matches.slice(0, limit || 20);
    }

    getStats() {
      const byRel = {};
      for (const e of this.edges.values()) {
        byRel[e.canonicalType] = (byRel[e.canonicalType] || 0) + 1;
      }
      return {
        nodeCount: this.nodes.size,
        edgeCount: this.edges.size,
        relationsByType: byRel
      };
    }

    toJSON() {
      return {
        nodes: Array.from(this.nodes.values()),
        edges: Array.from(this.edges.values())
      };
    }

    static fromJSON(data) {
      const g = new SemanticSpacetimeGraph();
      if (data && Array.isArray(data.nodes)) {
        for (const n of data.nodes) {
          g.nodes.set(n.id, n);
          if (!g.outgoing.has(n.id)) g.outgoing.set(n.id, new Set());
          if (!g.incoming.has(n.id)) g.incoming.set(n.id, new Set());
        }
      }
      if (data && Array.isArray(data.edges)) {
        for (const e of data.edges) {
          g.edges.set(e.key, e);
          if (!g.outgoing.has(e.source)) g.outgoing.set(e.source, new Set());
          if (!g.incoming.has(e.target)) g.incoming.set(e.target, new Set());
          g.outgoing.get(e.source).add(e.key);
          g.incoming.get(e.target).add(e.key);
        }
      }
      return g;
    }
  }

  if (typeof module !== 'undefined' && module.exports) {
    module.exports = SemanticSpacetimeGraph;
  } else {
    root.SemanticSpacetimeGraph = SemanticSpacetimeGraph;
  }
})(typeof globalThis !== 'undefined' ? globalThis : this);

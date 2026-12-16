(function (root) {
  'use strict';

  /**
   * Rule-Governed 5D Computational Swarm Engine.
   *
   * Units exist in 5D Ontological Space [Movement, Evolution, Being, Design, Space]
   * and carry state, charge, resonance, mass, and permitted interactions derived from
   * acquired rulesets. Stable formations emerge through interaction, resonance, and
   * feedback, promoting validated clusters into reusable knowledge structures.
   */
  class SwarmEngine {
    constructor(options) {
      const opts = options || {};
      this.maxParticles = opts.maxParticles || 160;
      // Map<particleId, SwarmParticle>
      this.particles = new Map();
      // Map<formationId, StableFormation>
      this.formations = new Map();
      this.tickCount = 0;
      this.formationCounter = 0;
    }

    spawnOrUpdateParticle(spec) {
      const id = spec.id;
      const existing = this.particles.get(id);
      if (existing) {
        existing.energy = Math.min(2.0, existing.energy + 0.2);
        existing.mass += 0.15;
        existing.resonance = Math.min(1.0, existing.resonance + 0.08);
        if (spec.position5D) {
          for (let d = 0; d < 5; d++) {
            existing.position5D[d] = Number(((existing.position5D[d] * 0.7) + (spec.position5D[d] * 0.3)).toFixed(4));
          }
        }
        if (spec.tags) {
          for (const t of spec.tags) {
            if (!existing.tags.includes(t)) existing.tags.push(t);
          }
        }
        return existing;
      }

      // Bounded population eviction of lowest-energy dormant unit if at capacity
      if (this.particles.size >= this.maxParticles) {
        let lowestKey = null;
        let lowestScore = Infinity;
        for (const [k, p] of this.particles.entries()) {
          if (p.state === 'crystallized') continue;
          const sc = p.energy + p.resonance;
          if (sc < lowestScore) {
            lowestScore = sc;
            lowestKey = k;
          }
        }
        if (lowestKey) this.particles.delete(lowestKey);
      }

      const pos = Array.isArray(spec.position5D) && spec.position5D.length === 5
        ? spec.position5D.map((v) => Math.max(0.02, Math.min(0.98, v)))
        : [0.35, 0.25, 0.5, 0.4, 0.3];

      const p = {
        id,
        label: spec.label || id,
        kind: spec.kind || 'concept',
        state: 'exploring',
        position5D: pos,
        velocity5D: [
          ((id.length % 7) - 3) * 0.008,
          ((id.charCodeAt(0) % 5) - 2) * 0.007,
          0.004,
          -0.004,
          0.006
        ],
        resonance: spec.resonance || 0.45,
        energy: spec.energy || 1.0,
        mass: 1.0,
        clusterId: null,
        tags: Array.isArray(spec.tags) ? spec.tags.slice(0, 12) : [],
        permittedInteractions: ['resonates', 'bonds', 'transfers_tag'],
        artifactId: spec.artifactId || null,
        stableTicks: 0
      };
      this.particles.set(id, p);
      return p;
    }

    _dist5D(a, b) {
      let sq = 0;
      for (let i = 0; i < 5; i++) {
        const diff = a[i] - b[i];
        sq += diff * diff;
      }
      return Math.sqrt(sq);
    }

    /**
     * Run bounded CPU swarm computation ticks governed by HAL similarity,
     * Semantic Spacetime edges, and active Ruleset constraints.
     */
    step(iterations, ctx) {
      const steps = Math.min(15, Math.max(1, iterations || 4));
      const hal = ctx && ctx.halEngine;
      const st = ctx && ctx.spacetimeGraph;
      const rules = ctx && ctx.rulesetEngine;

      const list = Array.from(this.particles.values());
      const newlyCrystallized = [];

      for (let iter = 0; iter < steps; iter++) {
        this.tickCount += 1;

        for (let i = 0; i < list.length; i++) {
          const p = list[i];
          let force = [0, 0, 0, 0, 0];
          let localResonance = 0;
          let resonantNeighbors = 0;

          // Check governing constraint rules for this particle
          let constrained = false;
          if (rules) {
            const ruleCheck = rules.executeApplicableRules({
              tokens: [p.label.toLowerCase(), ...p.tags],
              tokensSet: new Set([p.label.toLowerCase(), ...p.tags]),
              metrics: { resonance: p.resonance, energy: p.energy, movement: p.position5D[0] }
            });
            if (ruleCheck.violations.length > 0) {
              constrained = true;
              p.permittedInteractions = ['repel_only'];
            } else {
              p.permittedInteractions = ['resonates', 'bonds', 'transfers_tag'];
            }
          }

          for (let j = 0; j < list.length; j++) {
            if (i === j) continue;
            const q = list[j];
            const dist = this._dist5D(p.position5D, q.position5D);

            // Compute semantic affinity via HAL + Spacetime
            let affinity = 0;
            if (hal) {
              affinity += hal.computePairSimilarity(p.label, q.label) * 0.7;
            }
            if (st) {
              if (st.edges.has(`${p.id}|NEAR|${q.id}`) || st.edges.has(`${q.id}|NEAR|${p.id}`)) {
                affinity += 0.35;
              } else if (st.edges.has(`${p.id}|FOLLOWS|${q.id}`) || st.edges.has(`${q.id}|FOLLOWS|${p.id}`) ||
                         st.edges.has(`${p.id}|EXPRESSES|${q.id}`) || st.edges.has(`${q.id}|EXPRESSES|${p.id}`)) {
                affinity += 0.25;
              }
            }

            if (constrained) {
              // Repulsion under constraint boundary
              if (dist < 0.35) {
                for (let d = 0; d < 5; d++) {
                  force[d] += ((p.position5D[d] - q.position5D[d]) / dist) * 0.025;
                }
              }
              continue;
            }

            if (affinity > 0.14) {
              if (dist < 0.42) {
                localResonance += Math.max(0.45, affinity);
                resonantNeighbors += 1;
              }
              if (dist > 0.06) {
                // Semantic attraction
                const pull = Math.min(0.055, affinity * 0.085);
                for (let d = 0; d < 5; d++) {
                  force[d] += ((q.position5D[d] - p.position5D[d]) / dist) * pull;
                }
              }
            } else if (dist < 0.12 && dist > 1e-4) {
              // Prevent collapse of unrelated concepts
              const push = (0.12 - dist) * 0.06;
              for (let d = 0; d < 5; d++) {
                force[d] += ((p.position5D[d] - q.position5D[d]) / dist) * push;
              }
            }
          }

          // Damped velocity update
          let speedSq = 0;
          for (let d = 0; d < 5; d++) {
            p.velocity5D[d] = (p.velocity5D[d] * 0.62) + force[d];
            p.velocity5D[d] = Math.max(-0.06, Math.min(0.06, p.velocity5D[d]));
            p.position5D[d] = Number(Math.max(0.03, Math.min(0.97, p.position5D[d] + p.velocity5D[d])).toFixed(4));
            speedSq += p.velocity5D[d] * p.velocity5D[d];
          }

          const speed = Math.sqrt(speedSq);
          if (resonantNeighbors > 0) {
            p.resonance = Number(Math.min(1.0, p.resonance * 0.68 + (localResonance / resonantNeighbors) * 0.45 + 0.06).toFixed(4));
            p.state = p.resonance >= 0.64 ? 'bonding' : 'resonating';
          } else {
            p.resonance = Number(Math.max(0.15, p.resonance * 0.96).toFixed(4));
            p.state = p.energy < 0.25 ? 'dormant' : 'exploring';
          }

          if (p.state === 'bonding' && speed < 0.085) {
            p.stableTicks += 1;
          } else {
            p.stableTicks = Math.max(0, p.stableTicks - 1);
          }

          p.energy = Number(Math.max(0.2, Math.min(2.0, p.energy * 0.99 + (resonantNeighbors > 0 ? 0.03 : 0))).toFixed(4));
        }
      }

      // Detect stable formations and promote emergent knowledge structures
      const formed = this._detectFormations(list, ctx);
      for (const f of formed) {
        newlyCrystallized.push(f);
      }

      return {
        tickCount: this.tickCount,
        particleCount: this.particles.size,
        formationCount: this.formations.size,
        newlyCrystallized
      };
    }

    _detectFormations(particles, ctx) {
      const bonding = particles.filter((p) => p.resonance >= 0.56 && p.stableTicks >= 1);
      if (bonding.length < 2) return [];

      const visited = new Set();
      const created = [];

      for (let i = 0; i < bonding.length; i++) {
        const seed = bonding[i];
        if (visited.has(seed.id)) continue;

        const cluster = [seed];
        visited.add(seed.id);
        for (let j = i + 1; j < bonding.length; j++) {
          const other = bonding[j];
          if (visited.has(other.id)) continue;
          if (this._dist5D(seed.position5D, other.position5D) <= 0.36) {
            cluster.push(other);
            visited.add(other.id);
          }
        }

        if (cluster.length >= 2) {
          const labels = cluster.map((c) => c.label).sort();
          const sig = labels.slice(0, 5).join('+');

          let existingForm = null;
          for (const f of this.formations.values()) {
            if (f.signature === sig) {
              existingForm = f;
              break;
            }
          }

          const centroid5D = [0, 0, 0, 0, 0];
          let avgRes = 0;
          for (const c of cluster) {
            for (let d = 0; d < 5; d++) centroid5D[d] += c.position5D[d];
            avgRes += c.resonance;
          }
          for (let d = 0; d < 5; d++) centroid5D[d] = Number((centroid5D[d] / cluster.length).toFixed(3));
          avgRes = Number((avgRes / cluster.length).toFixed(3));

          if (existingForm) {
            existingForm.coherence = avgRes;
            existingForm.centroid5D = centroid5D;
            existingForm.reinforcements += 1;
            existingForm.memberIds = cluster.map((c) => c.id);
            for (const c of cluster) {
              c.clusterId = existingForm.id;
              c.state = 'crystallized';
            }
          } else {
            const fid = `form_${++this.formationCounter}`;
            const formation = {
              id: fid,
              name: `Cluster(${labels.slice(0, 3).join(', ')})`,
              signature: sig,
              memberIds: cluster.map((c) => c.id),
              memberLabels: labels,
              centroid5D,
              coherence: avgRes,
              reinforcements: 1,
              emergedRuleId: null,
              createdAt: Date.now()
            };

            for (const c of cluster) {
              c.clusterId = fid;
              c.state = 'crystallized';
            }

            // Link members in Semantic Spacetime & register empirical emergence rule
            if (ctx && ctx.spacetimeGraph) {
              for (let k = 0; k < cluster.length - 1; k++) {
                ctx.spacetimeGraph.link(cluster[k].id, 'NEAR', cluster[k + 1].id, {
                  weight: avgRes,
                  confidence: avgRes,
                  rationale: `Swarm formation ${fid} coherence=${avgRes}`
                });
              }
            }

            if (ctx && ctx.rulesetEngine && labels.length >= 2) {
              const res = ctx.rulesetEngine.registerRule({
                name: `SwarmCluster:${labels[0]}-${labels[1]}`,
                type: 'pattern',
                epistemicStatus: 'empirical',
                sourceText: `EMERGE cluster(${labels.slice(0, 3).join(', ')}) WHEN resonance >= ${avgRes}`,
                condition: { kind: 'has_any_token', values: labels.slice(0, 3).map((l) => l.toLowerCase()) },
                action: { kind: 'link_spacetime', source: cluster[0].id, target: cluster[1].id, relation: 'NEAR' },
                confidence: Math.min(0.88, avgRes)
              });
              formation.emergedRuleId = res.rule.id;
            }

            this.formations.set(fid, formation);
            created.push(formation);
          }
        }
      }
      return created;
    }

    getStats() {
      const byState = { exploring: 0, resonating: 0, bonding: 0, crystallized: 0, dormant: 0 };
      for (const p of this.particles.values()) {
        byState[p.state] = (byState[p.state] || 0) + 1;
      }
      return {
        particleCount: this.particles.size,
        formationCount: this.formations.size,
        tickCount: this.tickCount,
        byState
      };
    }

    toJSON() {
      return {
        maxParticles: this.maxParticles,
        tickCount: this.tickCount,
        formationCounter: this.formationCounter,
        particles: Array.from(this.particles.values()),
        formations: Array.from(this.formations.values())
      };
    }

    static fromJSON(data) {
      const eng = new SwarmEngine({ maxParticles: data ? data.maxParticles : 160 });
      if (!data) return eng;
      eng.tickCount = data.tickCount || 0;
      eng.formationCounter = data.formationCounter || 0;
      if (Array.isArray(data.particles)) {
        for (const p of data.particles) eng.particles.set(p.id, p);
      }
      if (Array.isArray(data.formations)) {
        for (const f of data.formations) eng.formations.set(f.id, f);
      }
      return eng;
    }
  }

  if (typeof module !== 'undefined' && module.exports) {
    module.exports = SwarmEngine;
  } else {
    root.SwarmEngine = SwarmEngine;
  }
})(typeof globalThis !== 'undefined' ? globalThis : this);

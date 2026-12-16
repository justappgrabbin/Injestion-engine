(function (root) {
  'use strict';

  /**
   * Reflection, Hypothesis Testing & Reasoning Engine.
   *
   * Compares newly ingested artifacts against accumulated knowledge to identify:
   * - Similarities & cross-artifact resonances
   * - Differences & rule contradictions
   * - Recurring structural/sequential dependencies
   * Develops testable hypotheses, evaluates them against empirical evidence,
   * and promotes confirmed discoveries to persistent inferred rules with full provenance.
   */
  class ReflectionEngine {
    constructor() {
      this.hypotheses = new Map();
      this.findings = [];
      this.counter = 0;
    }

    reflectAndTest(artifactRecord, extracted, kbContext) {
      const hal = kbContext.halEngine;
      const st = kbContext.spacetimeGraph;
      const rules = kbContext.rulesetEngine;
      const artifacts = kbContext.artifacts;

      const similarities = [];
      const differences = [];
      const contradictions = [];
      const newHypotheses = [];
      const promotedRules = [];

      const currentTokens = extracted.tokens || [];

      // 1. Compare against prior artifacts for similarities & differences
      for (const prev of artifacts.values()) {
        if (prev.id === artifactRecord.id) continue;
        const prevTokens = prev.topTokens || [];
        if (prevTokens.length === 0 || currentTokens.length === 0) continue;

        const sim = hal.computeDocumentSimilarity(currentTokens, prevTokens);
        const currSet = new Set(currentTokens);
        const prevSet = new Set(prevTokens);
        const shared = [];
        const uniqueCurr = [];
        for (const t of currSet) {
          if (prevSet.has(t)) shared.push(t);
          else uniqueCurr.push(t);
        }

        if (sim >= 0.28 || shared.length >= 3) {
          similarities.push({
            otherArtifactId: prev.id,
            otherTitle: prev.title,
            similarity: Number(sim.toFixed(3)),
            sharedConcepts: shared.slice(0, 6)
          });
          st.link(artifactRecord.nodeId, 'NEAR', prev.nodeId, {
            artifactId: artifactRecord.id,
            weight: Math.max(0.3, sim),
            confidence: Math.min(0.95, 0.45 + sim * 0.5),
            rationale: `HAL semantic similarity ${sim.toFixed(2)} (${shared.length} shared terms)`
          });
        } else if (uniqueCurr.length > 0 && prev.kind === artifactRecord.kind) {
          differences.push({
            otherArtifactId: prev.id,
            otherTitle: prev.title,
            divergentConcepts: uniqueCurr.slice(0, 5)
          });
        }
      }

      // 2. Check governing constraints for contradictions
      const ruleEval = rules.executeApplicableRules({
        tokens: currentTokens,
        tokensSet: new Set(currentTokens),
        metrics: extracted.metrics || {}
      });
      for (const v of ruleEval.violations) {
        contradictions.push({
          ruleId: v.ruleId,
          ruleName: v.name,
          reason: v.reason,
          artifactId: artifactRecord.id
        });
      }

      // 3. Generate hypotheses from recurring bigrams & structural signatures
      const bigrams = extracted.recurringBigrams || [];
      for (let i = 0; i < Math.min(4, bigrams.length); i++) {
        const bg = bigrams[i];
        const parts = bg.seq.split(' -> ');
        if (parts.length !== 2) continue;

        const hKey = `seq:${parts[0]}->${parts[1]}`;
        let hyp = this.hypotheses.get(hKey);
        if (!hyp) {
          hyp = {
            id: `hyp_${++this.counter}`,
            key: hKey,
            statement: `Concept '${parts[0]}' structurally/sequentially precedes '${parts[1]}'`,
            lhs: parts[0],
            rhs: parts[1],
            status: 'testing',
            supportCount: bg.count,
            counterCount: 0,
            artifactIds: [artifactRecord.id],
            confidence: 0.45,
            reasoningTrace: [
              `Observed ${bg.count} co-occurrences in ${artifactRecord.title}`
            ],
            createdAt: Date.now()
          };
          this.hypotheses.set(hKey, hyp);
          newHypotheses.push(hyp);
        } else {
          hyp.supportCount += bg.count;
          if (!hyp.artifactIds.includes(artifactRecord.id)) {
            hyp.artifactIds.push(artifactRecord.id);
          }
          hyp.reasoningTrace.push(`Re-observed (${bg.count}x) in ${artifactRecord.title}`);
        }
      }

      // 4. Test all active hypotheses against current KB & HAL co-occurrence
      for (const hyp of this.hypotheses.values()) {
        if (hyp.status === 'promoted' || hyp.status === 'refuted') continue;
        const halSim = hal.computePairSimilarity(hyp.lhs, hyp.rhs);
        const evidenceScore = Math.min(
          0.98,
          (hyp.supportCount * 0.12) + (hyp.artifactIds.length * 0.18) + (halSim * 0.45)
        );
        hyp.confidence = Number(evidenceScore.toFixed(3));

        // Promote to persistent inferred rule if supported across >= 2 artifacts or strong evidence
        if (hyp.artifactIds.length >= 2 || (hyp.supportCount >= 3 && halSim >= 0.25)) {
          hyp.status = 'promoted';
          hyp.reasoningTrace.push(
            `Validated (HAL sim=${halSim.toFixed(2)}, support=${hyp.supportCount}, artifacts=${hyp.artifactIds.length})`
          );
          const ruleRes = rules.registerRule({
            name: `Inferred:${hyp.lhs}->${hyp.rhs}`,
            type: 'relation',
            epistemicStatus: 'inferred',
            sourceText: `RELATION ${hyp.lhs} FOLLOWS ${hyp.rhs}`,
            condition: { kind: 'has_any_token', values: [hyp.lhs, hyp.rhs] },
            action: { kind: 'link_spacetime', source: `concept:${hyp.lhs}`, target: `concept:${hyp.rhs}`, relation: 'FOLLOWS' },
            confidence: hyp.confidence,
            evidenceCount: hyp.supportCount,
            sourceArtifactId: artifactRecord.id
          });
          hyp.promotedRuleId = ruleRes.rule.id;
          promotedRules.push(ruleRes.rule);
        }
      }

      const finding = {
        id: `finding_${Date.now()}_${this.findings.length + 1}`,
        artifactId: artifactRecord.id,
        artifactTitle: artifactRecord.title,
        timestamp: Date.now(),
        similaritiesCount: similarities.length,
        differencesCount: differences.length,
        contradictionsCount: contradictions.length,
        promotedRulesCount: promotedRules.length,
        similarities: similarities.slice(0, 5),
        contradictions,
        summary: `Linked ${similarities.length} similar artifact(s), detected ${contradictions.length} constraint contradiction(s), promoted ${promotedRules.length} inferred rule(s).`
      };

      this.findings.unshift(finding);
      if (this.findings.length > 50) this.findings.pop();

      return {
        finding,
        similarities,
        differences,
        contradictions,
        newHypotheses,
        promotedRules
      };
    }

    getStats() {
      let testing = 0;
      let promoted = 0;
      let refuted = 0;
      for (const h of this.hypotheses.values()) {
        if (h.status === 'promoted') promoted += 1;
        else if (h.status === 'refuted') refuted += 1;
        else testing += 1;
      }
      return {
        hypothesisCount: this.hypotheses.size,
        testing,
        promoted,
        refuted,
        findingsCount: this.findings.length
      };
    }

    toJSON() {
      return {
        counter: this.counter,
        hypotheses: Array.from(this.hypotheses.values()),
        findings: this.findings
      };
    }

    static fromJSON(data) {
      const eng = new ReflectionEngine();
      if (!data) return eng;
      eng.counter = data.counter || 0;
      if (Array.isArray(data.hypotheses)) {
        for (const h of data.hypotheses) eng.hypotheses.set(h.key, h);
      }
      eng.findings = Array.isArray(data.findings) ? data.findings : [];
      return eng;
    }
  }

  if (typeof module !== 'undefined' && module.exports) {
    module.exports = ReflectionEngine;
  } else {
    root.ReflectionEngine = ReflectionEngine;
  }
})(typeof globalThis !== 'undefined' ? globalThis : this);

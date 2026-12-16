(function (root) {
  'use strict';

  /**
   * HAL (Hyperspace Analogue to Language) Sparse Semantic Vector Engine.
   * Pure JavaScript CPU implementation with incremental sliding-window
   * co-occurrence learning, bounded sparse retention, and 1st/2nd-order
   * associative retrieval.
   */
  class HALVectorEngine {
    constructor(options) {
      const opts = options || {};
      this.windowSize = opts.windowSize || 5;
      this.maxVocab = opts.maxVocab || 2500;
      this.maxNeighborsPerTerm = opts.maxNeighborsPerTerm || 64;
      this.termFreq = new Map();
      // Map<term, Map<neighborTerm, weight>>
      this.forwardMatrix = new Map();
      this.backwardMatrix = new Map();
      this.normCache = new Map();
      this.totalTokensObserved = 0;
      this.dirtyNorms = new Set();
    }

    static tokenize(text) {
      if (!text || typeof text !== 'string') return [];
      const matches = text
        .toLowerCase()
        .replace(/[^a-z0-9_.\-/:#]+/g, ' ')
        .trim()
        .split(/\s+/);
      const stop = HALVectorEngine.STOP_WORDS;
      const out = [];
      for (let i = 0; i < matches.length; i++) {
        const tok = matches[i];
        if (tok.length >= 2 && tok.length <= 48 && !stop.has(tok)) {
          out.push(tok);
        }
      }
      return out;
    }

    observeTokens(tokens, weightScale) {
      if (!Array.isArray(tokens) || tokens.length === 0) return { updatedTerms: 0 };
      const scale = typeof weightScale === 'number' && weightScale > 0 ? weightScale : 1.0;
      const w = this.windowSize;
      const touched = new Set();

      for (let i = 0; i < tokens.length; i++) {
        const center = tokens[i];
        this.totalTokensObserved += 1;
        this.termFreq.set(center, (this.termFreq.get(center) || 0) + 1);
        touched.add(center);

        const end = Math.min(tokens.length - 1, i + w);
        for (let j = i + 1; j <= end; j++) {
          const dist = j - i;
          const weight = (w + 1 - dist) * scale;
          const right = tokens[j];

          this._addWeight(this.forwardMatrix, center, right, weight);
          this._addWeight(this.backwardMatrix, right, center, weight);
          touched.add(right);
          this.dirtyNorms.add(center);
          this.dirtyNorms.add(right);
        }
      }

      if (this.termFreq.size > this.maxVocab) {
        this._pruneVocabulary();
      }
      this._recomputeDirtyNorms();
      return { updatedTerms: touched.size };
    }

    observeText(text, weightScale) {
      return this.observeTokens(HALVectorEngine.tokenize(text), weightScale);
    }

    _addWeight(matrix, rowKey, colKey, delta) {
      let row = matrix.get(rowKey);
      if (!row) {
        row = new Map();
        matrix.set(rowKey, row);
      }
      row.set(colKey, (row.get(colKey) || 0) + delta);
      if (row.size > this.maxNeighborsPerTerm * 2) {
        this._pruneRow(row, this.maxNeighborsPerTerm);
      }
    }

    _pruneRow(row, limit) {
      const entries = Array.from(row.entries()).sort((a, b) => b[1] - a[1]);
      row.clear();
      for (let i = 0; i < Math.min(limit, entries.length); i++) {
        row.set(entries[i][0], entries[i][1]);
      }
    }

    _pruneVocabulary() {
      const entries = Array.from(this.termFreq.entries()).sort((a, b) => b[1] - a[1]);
      const keep = new Set();
      const target = Math.floor(this.maxVocab * 0.85);
      for (let i = 0; i < Math.min(target, entries.length); i++) {
        keep.add(entries[i][0]);
      }
      for (const k of Array.from(this.termFreq.keys())) {
        if (!keep.has(k)) {
          this.termFreq.delete(k);
          this.forwardMatrix.delete(k);
          this.backwardMatrix.delete(k);
          this.normCache.delete(k);
        }
      }
    }

    _getCombinedRow(term) {
      const combined = new Map();
      const fwd = this.forwardMatrix.get(term);
      if (fwd) {
        for (const [k, v] of fwd.entries()) {
          combined.set('F:' + k, v);
        }
      }
      const bwd = this.backwardMatrix.get(term);
      if (bwd) {
        for (const [k, v] of bwd.entries()) {
          combined.set('B:' + k, v);
        }
      }
      return combined;
    }

    _recomputeDirtyNorms() {
      for (const term of this.dirtyNorms) {
        const row = this._getCombinedRow(term);
        let sq = 0;
        for (const v of row.values()) {
          sq += v * v;
        }
        this.normCache.set(term, Math.sqrt(sq));
      }
      this.dirtyNorms.clear();
    }

    _cosine(termA, termB) {
      if (termA === termB) return 1.0;
      const normA = this.normCache.get(termA) || 0;
      const normB = this.normCache.get(termB) || 0;
      if (normA === 0 || normB === 0) return 0;
      const rowA = this._getCombinedRow(termA);
      const rowB = this._getCombinedRow(termB);
      let dot = 0;
      const smaller = rowA.size <= rowB.size ? rowA : rowB;
      const larger = rowA.size <= rowB.size ? rowB : rowA;
      for (const [k, v] of smaller.entries()) {
        const other = larger.get(k);
        if (other !== undefined) {
          dot += v * other;
        }
      }
      return dot / (normA * normB);
    }

    computePairSimilarity(termA, termB) {
      if (!termA || !termB) return 0;
      const a = termA.toLowerCase();
      const b = termB.toLowerCase();
      if (a === b) return 1.0;
      const cos = this._cosine(a, b);
      const fwd = this.forwardMatrix.get(a);
      const bwd = this.backwardMatrix.get(a);
      const directWeight = (fwd && fwd.get(b) ? fwd.get(b) : 0) + (bwd && bwd.get(b) ? bwd.get(b) : 0);
      const directNorm = directWeight > 0 ? Math.min(0.85, directWeight / (directWeight + 6.0)) : 0;
      return Math.min(1.0, Math.max(cos, directNorm * 0.8 + cos * 0.4));
    }

    getTermVectorSummary(term, limit) {
      const t = (term || '').toLowerCase();
      const max = limit || 8;
      const neighbors = new Map();
      const fwd = this.forwardMatrix.get(t);
      if (fwd) {
        for (const [k, v] of fwd.entries()) {
          neighbors.set(k, (neighbors.get(k) || 0) + v);
        }
      }
      const bwd = this.backwardMatrix.get(t);
      if (bwd) {
        for (const [k, v] of bwd.entries()) {
          neighbors.set(k, (neighbors.get(k) || 0) + v);
        }
      }
      return Array.from(neighbors.entries())
        .sort((a, b) => b[1] - a[1])
        .slice(0, max)
        .map(([token, weight]) => ({ token, weight: Number(weight.toFixed(3)) }));
    }

    /**
     * Incremental semantic query combining direct co-occurrence overlap,
     * 1st-order HAL cosine similarity, and 2nd-order associative discovery.
     */
    querySimilar(queryText, topK) {
      const k = topK || 12;
      const queryTokens = HALVectorEngine.tokenize(queryText);
      if (queryTokens.length === 0) return [];

      // Build sparse query vector from known query terms + their top neighbors
      const queryVec = new Map();
      const seedSet = new Set();
      for (let i = 0; i < queryTokens.length; i++) {
        const qt = queryTokens[i];
        seedSet.add(qt);
        const row = this._getCombinedRow(qt);
        if (row.size > 0) {
          for (const [feat, val] of row.entries()) {
            queryVec.set(feat, (queryVec.get(feat) || 0) + val);
          }
        } else {
          queryVec.set('F:' + qt, (queryVec.get('F:' + qt) || 0) + 1.0);
          queryVec.set('B:' + qt, (queryVec.get('B:' + qt) || 0) + 1.0);
        }
      }

      let qSq = 0;
      for (const v of queryVec.values()) qSq += v * v;
      const qNorm = Math.sqrt(qSq);
      if (qNorm === 0) return [];

      // Candidate generation via inverted neighborhood scan + frequency fallback
      const candidates = new Set();
      for (const qt of queryTokens) {
        if (this.termFreq.has(qt)) candidates.add(qt);
        const fwd = this.forwardMatrix.get(qt);
        if (fwd) for (const n of fwd.keys()) candidates.add(n);
        const bwd = this.backwardMatrix.get(qt);
        if (bwd) for (const n of bwd.keys()) candidates.add(n);
      }
      if (candidates.size < 40) {
        for (const term of this.termFreq.keys()) {
          candidates.add(term);
          if (candidates.size >= 250) break;
        }
      }

      const scored = [];
      for (const cand of candidates) {
        const cNorm = this.normCache.get(cand) || 0;
        if (cNorm === 0) continue;
        const cRow = this._getCombinedRow(cand);
        let dot = 0;
        for (const [feat, val] of cRow.entries()) {
          const qv = queryVec.get(feat);
          if (qv !== undefined) dot += val * qv;
        }
        const cos = dot / (qNorm * cNorm);
        const directBoost = seedSet.has(cand) ? 0.25 : 0;
        const score = Math.min(1.0, cos + directBoost);
        if (score > 0.03) {
          scored.push({
            term: cand,
            similarity: Number(score.toFixed(4)),
            frequency: this.termFreq.get(cand) || 0,
            isDirectMatch: seedSet.has(cand),
            topAssociations: this.getTermVectorSummary(cand, 4)
          });
        }
      }

      scored.sort((a, b) => b.similarity - a.similarity);
      return scored.slice(0, k);
    }

    computeDocumentSimilarity(tokensA, tokensB) {
      if (!tokensA.length || !tokensB.length) return 0;
      const setA = Array.from(new Set(tokensA)).slice(0, 20);
      const setB = Array.from(new Set(tokensB)).slice(0, 20);
      let total = 0;
      let count = 0;
      for (let i = 0; i < setA.length; i++) {
        let best = 0;
        for (let j = 0; j < setB.length; j++) {
          const sim = this._cosine(setA[i], setB[j]);
          if (sim > best) best = sim;
        }
        total += best;
        count += 1;
      }
      return count > 0 ? total / count : 0;
    }

    getStats() {
      let edgeCount = 0;
      for (const row of this.forwardMatrix.values()) edgeCount += row.size;
      return {
        vocabularySize: this.termFreq.size,
        cooccurrenceEdges: edgeCount,
        totalTokensObserved: this.totalTokensObserved
      };
    }

    toJSON() {
      const serializeMatrix = (m) => {
        const obj = {};
        for (const [k, row] of m.entries()) {
          obj[k] = Array.from(row.entries());
        }
        return obj;
      };
      return {
        windowSize: this.windowSize,
        maxVocab: this.maxVocab,
        maxNeighborsPerTerm: this.maxNeighborsPerTerm,
        totalTokensObserved: this.totalTokensObserved,
        termFreq: Array.from(this.termFreq.entries()),
        forwardMatrix: serializeMatrix(this.forwardMatrix),
        backwardMatrix: serializeMatrix(this.backwardMatrix)
      };
    }

    static fromJSON(data) {
      const eng = new HALVectorEngine({
        windowSize: data.windowSize,
        maxVocab: data.maxVocab,
        maxNeighborsPerTerm: data.maxNeighborsPerTerm
      });
      eng.totalTokensObserved = data.totalTokensObserved || 0;
      if (Array.isArray(data.termFreq)) {
        for (const [k, v] of data.termFreq) eng.termFreq.set(k, v);
      }
      const restoreMatrix = (raw, target) => {
        if (!raw) return;
        for (const k of Object.keys(raw)) {
          target.set(k, new Map(raw[k]));
          eng.dirtyNorms.add(k);
        }
      };
      restoreMatrix(data.forwardMatrix, eng.forwardMatrix);
      restoreMatrix(data.backwardMatrix, eng.backwardMatrix);
      eng._recomputeDirtyNorms();
      return eng;
    }
  }

  HALVectorEngine.STOP_WORDS = new Set([
    'the', 'and', 'for', 'that', 'this', 'with', 'from', 'into', 'are', 'was',
    'were', 'been', 'have', 'has', 'had', 'not', 'but', 'can', 'will', 'all',
    'any', 'its', 'use', 'using', 'used', 'such', 'than', 'then', 'when', 'where'
  ]);

  if (typeof module !== 'undefined' && module.exports) {
    module.exports = HALVectorEngine;
  } else {
    root.HALVectorEngine = HALVectorEngine;
  }
})(typeof globalThis !== 'undefined' ? globalThis : this);

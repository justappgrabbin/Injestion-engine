(function (root) {
  'use strict';

  /**
   * General-Purpose Ruleset Acquisition, Parser & Executable JS Compiler.
   *
   * Acquires rules from JSON, declarative DSLs, IF/THEN clauses, structural
   * constraints, and empirical pattern discoveries. Compiles rules into safe,
   * inspectable pure-JS AST guard/action evaluators (never unsafe eval).
   * Strictly tracks epistemic status:
   *   explicit | empirical | inferred | hypothesis
   */
  const RULE_TYPES = [
    'primitive',
    'relation',
    'transformation',
    'constraint',
    'pattern',
    'composition',
    'boundary',
    'emergence',
    'addressing'
  ];

  const EPISTEMIC_STATUSES = ['explicit', 'empirical', 'inferred', 'hypothesis'];

  class RulesetEngine {
    constructor() {
      // Map<ruleId, RuleObject>
      this.rules = new Map();
      // Map<primitiveName, PrimitiveSpec>
      this.primitives = new Map();
      this.rulesetHistory = [];
      this.counter = 0;
    }

    _nextId(prefix) {
      this.counter += 1;
      return `${prefix}_${this.counter}`;
    }

    /**
     * Parse and ingest any ruleset text (JSON, DSL, IF/THEN, Markdown rules).
     */
    acquireRuleset(rawInput, sourceMeta) {
      const meta = sourceMeta || {};
      const artifactId = meta.artifactId || 'inline_ruleset';
      const cycleId = meta.cycleId || 'cycle_0';
      const added = [];
      const updated = [];
      const diagnostics = [];

      const text = typeof rawInput === 'string' ? rawInput.trim() : JSON.stringify(rawInput);
      if (!text) return { added, updated, diagnostics };

      // 1) Try JSON Ruleset structure first
      let parsedAsJson = false;
      if (text.startsWith('{') || text.startsWith('[')) {
        try {
          const obj = JSON.parse(text);
          parsedAsJson = true;
          const items = Array.isArray(obj)
            ? obj
            : Array.isArray(obj.rules)
            ? obj.rules
            : [obj];

          if (obj && Array.isArray(obj.primitives)) {
            for (const p of obj.primitives) {
              this._registerPrimitive(p, artifactId);
            }
          }

          for (const item of items) {
            if (!item || typeof item !== 'object') continue;
            const res = this.registerRule(
              Object.assign({}, item, {
                epistemicStatus: item.epistemicStatus || 'explicit',
                sourceArtifactId: artifactId,
                cycleId: cycleId
              })
            );
            if (res.isNew) added.push(res.rule);
            else updated.push(res.rule);
          }
        } catch (err) {
          diagnostics.push(`JSON parse fallback to line DSL: ${err.message}`);
        }
      }

      // 2) Line-by-line DSL / Natural Rule Parser
      if (!parsedAsJson) {
        const lines = text.split(/\r?\n/);
        for (let i = 0; i < lines.length; i++) {
          const line = lines[i].replace(/^[-*•\d.)\s]+/, '').trim();
          if (!line || line.startsWith('//') || line.startsWith('#')) continue;

          const parsed = this._parseRuleLine(line, artifactId, cycleId);
          if (parsed) {
            if (parsed.type === 'primitive') {
              this._registerPrimitive(parsed.primitiveSpec, artifactId);
            }
            const res = this.registerRule(parsed);
            if (res.isNew) added.push(res.rule);
            else updated.push(res.rule);
          }
        }
      }

      this.rulesetHistory.push({
        artifactId,
        cycleId,
        timestamp: Date.now(),
        addedCount: added.length,
        updatedCount: updated.length
      });

      return { added, updated, diagnostics };
    }

    _registerPrimitive(spec, artifactId) {
      if (!spec) return;
      const name = typeof spec === 'string' ? spec : spec.name || spec.id;
      if (!name) return;
      const key = name.toLowerCase();
      const existing = this.primitives.get(key);
      const props = typeof spec === 'object' ? spec.properties || spec : {};
      if (existing) {
        existing.properties = Object.assign({}, existing.properties, props);
        if (!existing.sources.includes(artifactId)) existing.sources.push(artifactId);
      } else {
        this.primitives.set(key, {
          name: name,
          key: key,
          properties: props,
          sources: [artifactId],
          discoveredAt: Date.now()
        });
      }
    }

    _parseRuleLine(line, artifactId, cycleId) {
      const upper = line.toUpperCase();

      // Pattern: PRIMITIVE <name> : <props>
      if (upper.startsWith('PRIMITIVE ')) {
        const rest = line.slice(10).trim();
        const parts = rest.split(/[:=]/);
        const name = parts[0].trim();
        const propText = parts.slice(1).join(':').trim();
        return {
          name: `Primitive:${name}`,
          type: 'primitive',
          epistemicStatus: 'explicit',
          sourceText: line,
          sourceArtifactId: artifactId,
          cycleId,
          primitiveSpec: { name, description: propText, tokens: propText.split(/[,\s]+/).filter(Boolean) },
          condition: { kind: 'has_token', value: name.toLowerCase() },
          action: { kind: 'tag_primitive', target: name.toLowerCase(), properties: propText }
        };
      }

      // Pattern: RELATION <A> <REL> <B>
      if (upper.startsWith('RELATION ') || upper.startsWith('LAW ')) {
        const body = line.replace(/^(RELATION|LAW)\s+/i, '').trim();
        const arrow = body.match(/^([^\s]+)\s+(?:--|->|RELATES|FOLLOWS|CONTAINS|EXPRESSES|NEAR|:)\s+([^\s]+)(?:\s+(?:AS|VIA|->|:)\s+(.+))?$/i);
        if (arrow) {
          return {
            name: `Rel:${arrow[1]}->${arrow[2]}`,
            type: 'relation',
            epistemicStatus: 'explicit',
            sourceText: line,
            sourceArtifactId: artifactId,
            cycleId,
            condition: { kind: 'has_any_token', values: [arrow[1].toLowerCase(), arrow[2].toLowerCase()] },
            action: {
              kind: 'link_spacetime',
              source: arrow[1].toLowerCase(),
              target: arrow[2].toLowerCase(),
              relation: (arrow[3] || 'EXPRESSES').toUpperCase()
            }
          };
        }
      }

      // Pattern: ADDRESS <dim> WHEN <cond> -> <tier/descriptor>
      if (upper.startsWith('ADDRESS ')) {
        const body = line.slice(8).trim();
        const m = body.match(/^(Movement|Evolution|Being|Design|Space)\s+(?:WHEN|IF)\s+(.+?)\s*(?:->|THEN|=)\s*(.+)$/i);
        if (m) {
          return {
            name: `Address:${m[1]}`,
            type: 'addressing',
            epistemicStatus: 'explicit',
            sourceText: line,
            sourceArtifactId: artifactId,
            cycleId,
            condition: this._compileConditionExpr(m[2]),
            action: {
              kind: 'assign_dimension',
              dimension: m[1].toLowerCase(),
              descriptor: m[3].trim(),
              boost: 0.22
            }
          };
        }
      }

      // Pattern: CONSTRAINT / BOUNDARY <expr>
      if (upper.startsWith('CONSTRAINT ') || upper.startsWith('BOUNDARY ')) {
        const isBoundary = upper.startsWith('BOUNDARY ');
        const body = line.replace(/^(CONSTRAINT|BOUNDARY)\s+/i, '').trim();
        return {
          name: `${isBoundary ? 'Boundary' : 'Constraint'}:${body.slice(0, 32)}`,
          type: isBoundary ? 'boundary' : 'constraint',
          epistemicStatus: 'explicit',
          sourceText: line,
          sourceArtifactId: artifactId,
          cycleId,
          condition: this._compileConditionExpr(body),
          action: { kind: 'enforce_constraint', ruleText: body }
        };
      }

      // Pattern: COMPOSE <opA> + <opB> -> <composite>
      if (upper.startsWith('COMPOSE ')) {
        const body = line.slice(8).trim();
        const m = body.match(/^([a-zA-Z0-9_]+)\s*\+\s*([a-zA-Z0-9_]+)\s*(?:->|=|AS)\s*([a-zA-Z0-9_]+)/i);
        if (m) {
          return {
            name: `Compose:${m[1]}+${m[2]}`,
            type: 'composition',
            epistemicStatus: 'explicit',
            sourceText: line,
            sourceArtifactId: artifactId,
            cycleId,
            condition: { kind: 'always' },
            action: { kind: 'compose_operations', opA: m[1], opB: m[2], targetName: m[3] }
          };
        }
      }

      // Pattern: EMERGE <name> WHEN <cond>
      if (upper.startsWith('EMERGE ')) {
        const body = line.slice(7).trim();
        const m = body.match(/^(.+?)\s+WHEN\s+(.+)$/i);
        if (m) {
          return {
            name: `Emerge:${m[1].trim()}`,
            type: 'emergence',
            epistemicStatus: 'explicit',
            sourceText: line,
            sourceArtifactId: artifactId,
            cycleId,
            condition: this._compileConditionExpr(m[2]),
            action: { kind: 'promote_emergence', structureName: m[1].trim() }
          };
        }
      }

      // Pattern: IF/WHEN <cond> THEN/-> <action>
      const ifThen = line.match(/^(?:IF|WHEN)\s+(.+?)\s+(?:THEN|->|=>)\s+(.+)$/i);
      if (ifThen) {
        const condExpr = ifThen[1].trim();
        const actExpr = ifThen[2].trim();
        const type = actExpr.toLowerCase().includes('forbid') || actExpr.toLowerCase().includes('block')
          ? 'constraint'
          : actExpr.toLowerCase().includes('transform') || actExpr.toLowerCase().includes('map')
          ? 'transformation'
          : 'pattern';
        return {
          name: `Rule:${condExpr.slice(0, 26)}`,
          type,
          epistemicStatus: 'explicit',
          sourceText: line,
          sourceArtifactId: artifactId,
          cycleId,
          condition: this._compileConditionExpr(condExpr),
          action: this._compileActionExpr(actExpr)
        };
      }

      // Pattern: key -> value or A => B transformation
      const arrowSimple = line.match(/^([a-zA-Z0-9_.\s-]{2,36})\s*(?:->|=>)\s*([a-zA-Z0-9_.\s,-]{2,64})$/);
      if (arrowSimple) {
        const lhs = arrowSimple[1].trim().toLowerCase();
        const rhs = arrowSimple[2].trim().toLowerCase();
        return {
          name: `Transform:${lhs}->${rhs}`,
          type: 'transformation',
          epistemicStatus: 'explicit',
          sourceText: line,
          sourceArtifactId: artifactId,
          cycleId,
          condition: { kind: 'has_token', value: lhs },
          action: { kind: 'transform_emit', from: lhs, to: rhs }
        };
      }

      return null;
    }

    _compileConditionExpr(expr) {
      const clean = (expr || '').trim();
      const lower = clean.toLowerCase();

      const metricMatch = lower.match(/(resonance|coherence|frequency|energy|tokens|similarity|movement|evolution|being|design|space)\s*(>=|<=|>|<|==|=)\s*([0-9.]+)/);
      if (metricMatch) {
        return {
          kind: 'metric_compare',
          field: metricMatch[1],
          op: metricMatch[2] === '=' ? '==' : metricMatch[2],
          threshold: parseFloat(metricMatch[3])
        };
      }

      const containsMatch = lower.match(/(?:contains|has|includes|token)\s+['"]?([a-z0-9_.-]+)['"]?/);
      if (containsMatch) {
        return { kind: 'has_token', value: containsMatch[1] };
      }

      const tokens = lower.split(/[^a-z0-9_.-]+/).filter((t) => t.length >= 2);
      if (tokens.length > 1) {
        return { kind: 'has_any_token', values: tokens.slice(0, 6) };
      }
      if (tokens.length === 1) {
        return { kind: 'has_token', value: tokens[0] };
      }
      return { kind: 'always' };
    }

    _compileActionExpr(expr) {
      const clean = (expr || '').trim();
      const lower = clean.toLowerCase();

      const dimMatch = clean.match(/(Movement|Evolution|Being|Design|Space)\s*[:=]\s*([a-zA-Z0-9_.-]+)/i);
      if (dimMatch) {
        return {
          kind: 'assign_dimension',
          dimension: dimMatch[1].toLowerCase(),
          descriptor: dimMatch[2],
          boost: 0.2
        };
      }

      if (lower.includes('link') || lower.includes('connect') || lower.includes('relates')) {
        const toks = lower.split(/[^a-z0-9_.-]+/).filter((t) => t.length >= 2 && !['link', 'connect', 'relates', 'to', 'with'].includes(t));
        if (toks.length >= 2) {
          return { kind: 'link_spacetime', source: toks[0], target: toks[1], relation: 'EXPRESSES' };
        }
      }

      if (lower.includes('forbid') || lower.includes('reject') || lower.includes('prevent') || lower.includes('disallow')) {
        return { kind: 'enforce_constraint', mode: 'forbid', ruleText: clean };
      }

      return { kind: 'tag_concept', tag: clean.slice(0, 40) };
    }

    registerRule(ruleSpec) {
      const normalizedKey = (ruleSpec.sourceText || ruleSpec.name || '').toLowerCase().trim();
      for (const existing of this.rules.values()) {
        if ((ruleSpec.id && existing.id === ruleSpec.id) ||
            (existing.sourceText || existing.name || '').toLowerCase().trim() === normalizedKey) {
          existing.evidenceCount += 1;
          existing.confidence = Math.min(0.99, Math.max(existing.confidence, ruleSpec.confidence || 0) + 0.04);
          if (ruleSpec.sourceText) existing.sourceText = ruleSpec.sourceText;
          if (ruleSpec.epistemicStatus === 'explicit') existing.epistemicStatus = 'explicit';
          existing.updatedAt = Date.now();
          return { isNew: false, rule: existing };
        }
      }

      const type = RULE_TYPES.includes(ruleSpec.type) ? ruleSpec.type : 'pattern';
      const epistemic = EPISTEMIC_STATUSES.includes(ruleSpec.epistemicStatus)
        ? ruleSpec.epistemicStatus
        : 'hypothesis';

      const id = ruleSpec.id || this._nextId('rule');
      const rule = {
        id,
        name: ruleSpec.name || id,
        type,
        epistemicStatus: epistemic,
        sourceText: ruleSpec.sourceText || ruleSpec.name || id,
        condition: ruleSpec.condition || { kind: 'always' },
        action: ruleSpec.action || { kind: 'tag_concept', tag: id },
        confidence: typeof ruleSpec.confidence === 'number'
          ? ruleSpec.confidence
          : epistemic === 'explicit'
          ? 0.95
          : epistemic === 'empirical'
          ? 0.72
          : epistemic === 'inferred'
          ? 0.65
          : 0.4,
        evidenceCount: ruleSpec.evidenceCount || 1,
        executions: 0,
        passes: 0,
        sourceArtifactId: ruleSpec.sourceArtifactId || null,
        cycleId: ruleSpec.cycleId || null,
        createdAt: Date.now(),
        updatedAt: Date.now(),
        executableJS: this._renderInspectableJS(ruleSpec.condition, ruleSpec.action)
      };

      this.rules.set(id, rule);
      return { isNew: true, rule };
    }

    _renderInspectableJS(cond, act) {
      const c = cond || { kind: 'always' };
      const a = act || { kind: 'noop' };
      return `if (${JSON.stringify(c)}) => apply(${JSON.stringify(a)})`;
    }

    evaluateCondition(condition, context) {
      if (!condition || condition.kind === 'always') return true;
      const tokens = context.tokensSet || new Set(context.tokens || []);
      const metrics = context.metrics || {};

      switch (condition.kind) {
        case 'has_token':
          return tokens.has(condition.value);
        case 'has_any_token':
          return Array.isArray(condition.values) && condition.values.some((v) => tokens.has(v));
        case 'has_all_tokens':
          return Array.isArray(condition.values) && condition.values.every((v) => tokens.has(v));
        case 'metric_compare': {
          const val = typeof metrics[condition.field] === 'number' ? metrics[condition.field] : 0;
          const th = condition.threshold;
          if (condition.op === '>=') return val >= th;
          if (condition.op === '<=') return val <= th;
          if (condition.op === '>') return val > th;
          if (condition.op === '<') return val < th;
          return Math.abs(val - th) < 1e-6;
        }
        default:
          return false;
      }
    }

    executeApplicableRules(context) {
      const fired = [];
      const violations = [];
      for (const rule of this.rules.values()) {
        const matched = this.evaluateCondition(rule.condition, context);
        if (matched) {
          rule.executions += 1;
          rule.passes += 1;
          if (rule.type === 'constraint' && rule.action && rule.action.mode === 'forbid') {
            violations.push({ ruleId: rule.id, name: rule.name, reason: rule.action.ruleText });
          } else {
            fired.push({
              ruleId: rule.id,
              name: rule.name,
              type: rule.type,
              epistemicStatus: rule.epistemicStatus,
              action: rule.action
            });
          }
        }
      }
      return { fired, violations };
    }

    getRulesByStatus() {
      const summary = { explicit: 0, empirical: 0, inferred: 0, hypothesis: 0 };
      for (const r of this.rules.values()) {
        summary[r.epistemicStatus] = (summary[r.epistemicStatus] || 0) + 1;
      }
      return summary;
    }

    toJSON() {
      return {
        counter: this.counter,
        rules: Array.from(this.rules.values()),
        primitives: Array.from(this.primitives.values()),
        rulesetHistory: this.rulesetHistory
      };
    }

    static fromJSON(data) {
      const eng = new RulesetEngine();
      if (!data) return eng;
      eng.counter = data.counter || 0;
      if (Array.isArray(data.rules)) {
        for (const r of data.rules) eng.rules.set(r.id, r);
      }
      if (Array.isArray(data.primitives)) {
        for (const p of data.primitives) eng.primitives.set(p.key, p);
      }
      eng.rulesetHistory = Array.isArray(data.rulesetHistory) ? data.rulesetHistory : [];
      return eng;
    }
  }

  if (typeof module !== 'undefined' && module.exports) {
    module.exports = RulesetEngine;
  } else {
    root.RulesetEngine = RulesetEngine;
  }
})(typeof globalThis !== 'undefined' ? globalThis : this);

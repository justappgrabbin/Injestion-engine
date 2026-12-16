(function (root) {
  'use strict';

  /**
   * Pure JavaScript Multimodal Structural, Mathematical, Code & Telemetry Extractor.
   * Preserves provenance, internal relationships, unsupported format reports,
   * and extracts textual, structural, mathematical, visual, and auditory signals.
   */
  class MultimodalIngestionExtractor {
    static hashString(str) {
      let h = 2166136261;
      for (let i = 0; i < str.length; i++) {
        h ^= str.charCodeAt(i);
        h = (h * 16777619) >>> 0;
      }
      return h.toString(16);
    }

    static extract(payload) {
      const modality = (payload.modality || 'text').toLowerCase();
      const title = payload.title || 'untitled';
      const rawText = typeof payload.content === 'string' ? payload.content : '';
      const telemetry = payload.telemetry || {};
      const metadata = payload.metadata || {};

      const concepts = [];
      const relations = [];
      const equations = [];
      const unsupportedNotes = [];
      let structuralDepth = 1;
      let textCorpus = rawText;

      // 1. JSON structural extraction
      if (modality === 'json' || (rawText.trim().startsWith('{') || rawText.trim().startsWith('['))) {
        try {
          const parsed = JSON.parse(rawText);
          const walk = (obj, parentKey, depth) => {
            structuralDepth = Math.max(structuralDepth, depth);
            if (!obj || typeof obj !== 'object' || depth > 5) return;
            if (Array.isArray(obj)) {
              for (let i = 0; i < Math.min(20, obj.length); i++) walk(obj[i], parentKey, depth + 1);
            } else {
              for (const k of Object.keys(obj).slice(0, 30)) {
                concepts.push(k.toLowerCase());
                if (parentKey) relations.push({ from: parentKey, rel: 'CONTAINS', to: k.toLowerCase() });
                const val = obj[k];
                if (typeof val === 'string' && val.length < 64) {
                  concepts.push(val.toLowerCase());
                  relations.push({ from: k.toLowerCase(), rel: 'EXPRESSES', to: val.toLowerCase() });
                } else if (typeof val === 'object') {
                  walk(val, k.toLowerCase(), depth + 1);
                }
              }
            }
          };
          walk(parsed, title.toLowerCase(), 1);
        } catch (_) {
          // Fallback to regular text extraction
        }
      }

      // 2. CSV / Spreadsheet extraction
      if (modality === 'csv' || modality === 'spreadsheet') {
        const lines = rawText.split(/\r?\n/).filter((l) => l.trim().length > 0);
        if (lines.length >= 1) {
          const headers = lines[0].split(/[,;\t]/).map((h) => h.trim().toLowerCase()).filter(Boolean);
          structuralDepth = Math.max(2, Math.min(5, headers.length));
          for (const h of headers) {
            concepts.push(h);
            relations.push({ from: title.toLowerCase(), rel: 'CONTAINS', to: h });
          }
          textCorpus = `${headers.join(' ')} ${lines.slice(1, 30).join(' ')}`;
        }
      }

      // 3. Source Code structural extraction
      if (modality === 'code') {
        const fnMatches = rawText.match(/(?:function|class|fun|def|const|let|interface)\s+([a-zA-Z0-9_]+)/g) || [];
        for (const fm of fnMatches.slice(0, 30)) {
          const sym = fm.split(/\s+/)[1];
          if (sym) {
            concepts.push(sym.toLowerCase());
            relations.push({ from: title.toLowerCase(), rel: 'CONTAINS', to: sym.toLowerCase() });
          }
        }
        structuralDepth = Math.max(2, Math.min(5, (rawText.match(/\{/g) || []).length > 3 ? 4 : 2));
      }

      // 4. Visual / Image telemetry extraction (delivered by Android Bitmap analyzer)
      if (modality === 'image') {
        const domColors = telemetry.dominantColors || [];
        const width = telemetry.width || 0;
        const height = telemetry.height || 0;
        const edgeDensity = telemetry.edgeDensity || 0;
        const symmetry = telemetry.symmetry || 0;
        const tokens = [
          'visual_artifact',
          width > height ? 'landscape_aspect' : height > width ? 'portrait_aspect' : 'square_aspect',
          edgeDensity > 0.3 ? 'high_edge_complexity' : 'smooth_gradient',
          symmetry > 0.7 ? 'bilateral_symmetry' : 'asymmetric_composition',
          ...domColors.map((c) => `hue_${c}`)
        ];
        textCorpus = `${title} ${tokens.join(' ')} ${rawText}`;
        structuralDepth = 3;
      }

      // 5. Audio / Video telemetry extraction (delivered by Android MediaMetadataRetriever + PCM analyzer)
      if (modality === 'audio' || modality === 'video') {
        const durationMs = telemetry.durationMs || 0;
        const zcr = telemetry.zeroCrossingRate || 0;
        const rms = telemetry.rmsEnergy || 0;
        const mime = telemetry.mimeType || modality;
        const tokens = [
          `${modality}_stream`,
          mime.replace(/[^a-z0-9]+/gi, '_').toLowerCase(),
          durationMs > 30000 ? 'long_temporal_arc' : 'short_segment',
          zcr > 0.15 ? 'high_frequency_transient' : 'harmonic_low_zcr',
          rms > 0.2 ? 'high_amplitude_energy' : 'ambient_amplitude'
        ];
        textCorpus = `${title} ${tokens.join(' ')} ${rawText}`;
        structuralDepth = 3;
      }

      // 6. Archive / ZIP tree extraction
      if (modality === 'archive' && Array.isArray(telemetry.entries)) {
        structuralDepth = 4;
        const entryLabels = telemetry.entries.slice(0, 40).map((e) => e.path || e.name || '');
        textCorpus = `${title} archive_package ${entryLabels.join(' ')} ${rawText}`;
        for (const e of telemetry.entries.slice(0, 30)) {
          const clean = (e.path || e.name || '').toLowerCase();
          if (clean) relations.push({ from: title.toLowerCase(), rel: 'CONTAINS', to: clean });
        }
      }

      // 7. Unsupported binary preservation
      if (modality === 'unsupported_binary') {
        unsupportedNotes.push(
          telemetry.unsupportedReason || 'Binary format lacks a specialized decoder; raw metadata and entropy signature preserved as unresolved.'
        );
        textCorpus = `${title} unresolved_binary ${telemetry.magicHex || ''} ${telemetry.mimeType || ''}`;
        structuralDepth = 0;
      }

      // Extract mathematical patterns
      const eqMatches = textCorpus.match(/[a-zA-Z0-9_]+\s*[=<>]=?\s*[-+*/^()a-zA-Z0-9_.]+/g) || [];
      for (const eq of eqMatches.slice(0, 12)) equations.push(eq);

      // Tokenize & compute frequency / bigrams
      const cleanTokens = textCorpus
        .toLowerCase()
        .replace(/[^a-z0-9_.\-/:#]+/g, ' ')
        .trim()
        .split(/\s+/)
        .filter((t) => t.length >= 2 && t.length <= 48);

      const freq = new Map();
      for (const t of cleanTokens) freq.set(t, (freq.get(t) || 0) + 1);
      const topTokens = Array.from(freq.entries())
        .sort((a, b) => b[1] - a[1])
        .slice(0, 24)
        .map(([token]) => token);

      const bigramCounts = new Map();
      for (let i = 0; i < cleanTokens.length - 1; i++) {
        if (cleanTokens[i] === cleanTokens[i + 1]) continue;
        const k = `${cleanTokens[i]} -> ${cleanTokens[i + 1]}`;
        bigramCounts.set(k, (bigramCounts.get(k) || 0) + 1);
      }
      const recurringBigrams = Array.from(bigramCounts.entries())
        .filter((e) => e[1] >= 2)
        .sort((a, b) => b[1] - a[1])
        .slice(0, 10)
        .map(([seq, count]) => ({ seq, count }));

      const contentHash = MultimodalIngestionExtractor.hashString(`${modality}:${title}:${rawText.slice(0, 4096)}:${JSON.stringify(telemetry)}`);

      return {
        modality,
        title,
        contentHash,
        tokens: cleanTokens,
        topTokens: Array.from(new Set([...concepts.slice(0, 10), ...topTokens])).slice(0, 24),
        relations,
        equations,
        recurringBigrams,
        structuralDepth,
        unsupportedNotes,
        metadata,
        telemetry,
        metrics: {
          tokens: cleanTokens.length,
          uniqueTokens: freq.size,
          equationsCount: equations.length,
          structuralDepth
        }
      };
    }
  }

  if (typeof module !== 'undefined' && module.exports) {
    module.exports = MultimodalIngestionExtractor;
  } else {
    root.MultimodalIngestionExtractor = MultimodalIngestionExtractor;
  }
})(typeof globalThis !== 'undefined' ? globalThis : this);

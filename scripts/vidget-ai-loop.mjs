#!/usr/bin/env node
/**
 * vidget-ai-loop — Headless Budget Auditor, LAN Live Pusher, and Optional BYOK AI Self-Repair CLI.
 *
 * 1. Audits any `vhtml-2` HTML file or compiled `vwgt-2` JSON against Android runtime budgets
 *    (≤250 nodes, ≤12 depth, ≤128 KB target / 256 KB cap, ≤4 blurs ≤24dp, forbidden tags, unclosed formulas).
 * 2. Optionally renders PNG via `scripts/vidget-render.mjs`.
 * 3. Optionally iterates with any OpenAI-compatible or Ollama endpoint (VIDGETS_AI_URL / VIDGETS_AI_MODEL)
 *    to self-repair failing budget/syntax diagnostics (inspired by Nothing Playground's visual feedback loop).
 * 4. Optionally pushes the compiled widget directly to an Android phone over LAN Live Sync (`--push-lan`).
 */
import fs from 'node:fs';
import path from 'node:path';
import { execFileSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';

const SCRIPT_DIR = path.dirname(fileURLToPath(import.meta.url));
const RENDER_CLI = path.join(SCRIPT_DIR, 'vidget-render.mjs');

const LIMITS = {
  maxNodes: 250,
  maxDepth: 12,
  targetBytes: 128 * 1024,
  hardBytes: 256 * 1024,
  maxBlurs: 4,
  maxBlurDp: 24,
};

function auditHtmlSource(html) {
  const issues = [];
  const forbidden = html.match(/<\s*(script|iframe|object|embed|form)\b/gi);
  if (forbidden) issues.push(`Forbidden HTML tag(s): ${[...new Set(forbidden.map(s => s.toLowerCase()))].join(', ')}`);
  if (/@keyframes\b/i.test(html)) issues.push('CSS @keyframes is ignored on Android; use data-anim="loop:..." instead');
  if (/backdrop-filter\s*:/i.test(html)) issues.push('CSS backdrop-filter is ignored on Android; use data-blur-behind="12"');
  if (/overflow\s*:\s*scroll/i.test(html)) issues.push('overflow: scroll is unsupported in static RemoteViews widgets');

  // Check for unbalanced $...$ formulas (ignoring $$ escapes)
  const noEsc = html.replace(/\$\$/g, '');
  const dollarCount = (noEsc.match(/\$/g) || []).length;
  if (dollarCount % 2 !== 0) issues.push(`Unbalanced '$' formula delimiters (${dollarCount} found)`);

  // Check data-blur-behind count & radius
  const blurs = [...html.matchAll(/data-blur-behind\s*=\s*["'](\d+(?:\.\d+)?)["']/gi)];
  if (blurs.length > LIMITS.maxBlurs) issues.push(`Too many data-blur-behind layers (${blurs.length} > ${LIMITS.maxBlurs})`);
  for (const b of blurs) {
    if (parseFloat(b[1]) > LIMITS.maxBlurDp) issues.push(`data-blur-behind="${b[1]}" exceeds ${LIMITS.maxBlurDp} dp cap`);
  }
  return issues;
}

function auditVwgtDoc(doc) {
  const issues = [];
  const warnings = [];
  const bytes = Buffer.byteLength(JSON.stringify(doc), 'utf8');
  if (bytes > LIMITS.hardBytes) issues.push(`Document size ${(bytes / 1024).toFixed(1)} KB exceeds 256 KB hard cap`);
  else if (bytes > LIMITS.targetBytes) warnings.push(`Document size ${(bytes / 1024).toFixed(1)} KB exceeds 128 KB target`);

  let nodes = 0;
  let maxDepth = 0;
  let blurCount = 0;
  function walk(layer, depth) {
    if (!layer || typeof layer !== 'object') return;
    nodes++;
    if (depth > maxDepth) maxDepth = depth;
    if (layer.blurBehind > 0) {
      blurCount++;
      if (layer.blurBehind > LIMITS.maxBlurDp) issues.push(`Layer "${layer.name || layer.id}" blurBehind ${layer.blurBehind} > ${LIMITS.maxBlurDp}dp`);
    }
    if (Array.isArray(layer.children)) layer.children.forEach(c => walk(c, depth + 1));
  }
  walk(doc.root, 0);
  if (nodes > LIMITS.maxNodes) issues.push(`Node count ${nodes} exceeds ${LIMITS.maxNodes} cap`);
  if (maxDepth > LIMITS.maxDepth) issues.push(`Tree depth ${maxDepth} exceeds ${LIMITS.maxDepth} cap`);
  if (blurCount > LIMITS.maxBlurs) issues.push(`Blur count ${blurCount} exceeds ${LIMITS.maxBlurs} cap`);
  return { bytes, nodes, maxDepth, blurCount, issues, warnings };
}

async function pushToLan(lanUrl, token, doc) {
  const url = lanUrl.replace(/\/+$/, '') + '/push';
  const res = await fetch(url, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', 'X-Vidgets-Token': token },
    body: JSON.stringify(doc),
  });
  const body = await res.json().catch(() => ({}));
  if (!res.ok || !body.ok) throw new Error(`LAN push failed (${res.status}): ${body.error || 'unknown'}`);
  return body;
}

async function callAiRepair(sourceHtml, diagnostics, outPngPath) {
  const endpoint = process.env.VIDGETS_AI_URL;
  const model = process.env.VIDGETS_AI_MODEL || 'gpt-4o-mini';
  const apiKey = process.env.VIDGETS_AI_KEY || '';
  if (!endpoint) return null;

  const content = [
    {
      type: 'text',
      text: `Repair this Vidgets vhtml-2 HTML/CSS widget to fix all audit issues while preserving its visual design. Return ONLY the repaired HTML document.\n\nAudit issues:\n- ${diagnostics.join('\n- ')}\n\nCurrent HTML:\n${sourceHtml}`,
    },
  ];
  if (outPngPath && fs.existsSync(outPngPath)) {
    const b64 = fs.readFileSync(outPngPath).toString('base64');
    content.push({ type: 'image_url', image_url: { url: `data:image/png;base64,${b64}` } });
  }

  const headers = { 'Content-Type': 'application/json' };
  if (apiKey) headers.Authorization = `Bearer ${apiKey}`;
  const res = await fetch(endpoint, {
    method: 'POST',
    headers,
    body: JSON.stringify({
      model,
      messages: [
        { role: 'system', content: 'You are an expert Vidgets vhtml-2 widget engineer. Output valid HTML/CSS with zero scripts.' },
        { role: 'user', content },
      ],
      temperature: 0.2,
    }),
  });
  if (!res.ok) throw new Error(`AI endpoint HTTP ${res.status}`);
  const data = await res.json();
  const raw = data?.choices?.[0]?.message?.content || '';
  const fenced = raw.match(/```(?:html)?\s*([\s\S]*?)```/i);
  return (fenced ? fenced[1] : raw).trim();
}

async function main() {
  const args = process.argv.slice(2);
  if (args.length === 0 || args.includes('-h') || args.includes('--help')) {
    console.log(`Usage: node scripts/vidget-ai-loop.mjs <widget.html|widget.json> [--out preview.png] [--repair] [--max-iters 3] [--push-lan http://IP:41789 --token 123456]`);
    process.exit(0);
  }
  const inputPath = path.resolve(args[0]);
  const getFlag = (name) => {
    const i = args.indexOf(name);
    return i >= 0 && i + 1 < args.length ? args[i + 1] : null;
  };
  const outPng = getFlag('--out');
  const lanUrl = getFlag('--push-lan');
  const lanToken = getFlag('--token') || '';
  const doRepair = args.includes('--repair');
  const maxIters = Math.max(1, Math.min(5, parseInt(getFlag('--max-iters') || '3', 10)));

  const isHtml = /\.html?$/i.test(inputPath);
  let raw = fs.readFileSync(inputPath, 'utf8');

  for (let iter = 1; iter <= (doRepair ? maxIters : 1); iter++) {
    let issues = [];
    let report = {};
    let compiledDoc = null;

    if (isHtml) {
      issues.push(...auditHtmlSource(raw));
      if (outPng) {
        const tmpJson = inputPath + '.compiled.tmp.json';
        try {
          execFileSync(process.execPath, [RENDER_CLI, inputPath, '-o', outPng, '--export-json', tmpJson], { stdio: 'inherit' });
          compiledDoc = JSON.parse(fs.readFileSync(tmpJson, 'utf8'));
          fs.unlinkSync(tmpJson);
          report = auditVwgtDoc(compiledDoc);
          issues.push(...report.issues);
        } catch (err) {
          issues.push(`Render/compile failed: ${err.message}`);
        }
      }
    } else {
      compiledDoc = JSON.parse(raw);
      report = auditVwgtDoc(compiledDoc);
      issues.push(...report.issues);
    }

    console.log(JSON.stringify({ iteration: iter, input: path.basename(inputPath), ok: issues.length === 0, ...report, issues }, null, 2));

    if (issues.length === 0) {
      if (lanUrl && compiledDoc) {
        const pushed = await pushToLan(lanUrl, lanToken, compiledDoc);
        console.log(`✓ Pushed live to Android: ${JSON.stringify(pushed)}`);
      }
      process.exit(0);
    }

    if (doRepair && isHtml && iter < maxIters && process.env.VIDGETS_AI_URL) {
      console.log(`→ Requesting AI self-repair (iteration ${iter}/${maxIters})...`);
      const fixed = await callAiRepair(raw, issues, outPng);
      if (fixed && fixed.length > 20) {
        raw = fixed;
        fs.writeFileSync(inputPath, raw, 'utf8');
        continue;
      }
    }
    process.exit(1);
  }
}

export { auditHtmlSource, auditVwgtDoc };

if (process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  main().catch((err) => {
    console.error(err.message);
    process.exit(1);
  });
}

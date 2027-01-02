#!/usr/bin/env node
/**
 * Compiles the built-in JSX presets to vwgt-2 JSON for the Android app's Gallery
 * (app/src/main/assets/gallery/<id>.json plus index.json for the order), and writes the metadata next to it:
 * meta.json (each preset's `does` and `look`) and looks.json (the built-in looks as v2 look JSON).
 * Run `npm run build:app-gallery` after changing src/engine/jsx-presets.ts or looks.ts and commit the output.
 * `--meta-only` rewrites only index.json, meta.json and looks.json, without re-rendering the widgets.
 */
import fs from 'node:fs';
import path from 'node:path';
import { execFileSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import { JSX_PRESETS } from '../src/engine/jsx-presets.ts';
import { BUILTIN_LOOKS } from '../src/engine/looks.ts';

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const outDir = path.join(root, 'app/src/main/assets/gallery');

function writeMeta(dir) {
  fs.writeFileSync(path.join(dir, 'index.json'), JSON.stringify(JSX_PRESETS.map((p) => p.id)) + '\n');
  fs.writeFileSync(path.join(dir, 'meta.json'), JSON.stringify(Object.fromEntries(JSX_PRESETS.map((p) => [p.id, { does: p.does ?? [], ...(p.look ? { look: p.look } : {}) }]))) + '\n');
  fs.writeFileSync(path.join(dir, 'looks.json'), JSON.stringify(BUILTIN_LOOKS) + '\n');
}

if (!process.argv.includes('--meta-only')) {
  // Render into a staging dir on the same filesystem; swap only after every render succeeds.
  const staging = fs.mkdtempSync(path.join(path.dirname(outDir), '.gallery-'));
  let swapped = false;
  try {
    for (const p of JSX_PRESETS) {
      const json = path.join(staging, `${p.id}.json`);
      const png = path.join(staging, `${p.id}.png`);
      execFileSync(process.execPath, [path.join(root, 'scripts/alloy-render.mjs'), '--preset', p.id, '--export-json', json, '-o', png], { stdio: 'inherit' });
      fs.rmSync(png, { force: true });
      const doc = JSON.parse(fs.readFileSync(json, 'utf8'));
      doc.description = p.desc;
      fs.writeFileSync(json, JSON.stringify(doc));
    }
    writeMeta(staging);
    for (const keep of ['wallpapers', 'pictures.json']) {
      const src = path.join(outDir, keep);
      if (fs.existsSync(src)) fs.cpSync(src, path.join(staging, keep), { recursive: true });
    }
    fs.rmSync(outDir, { recursive: true, force: true });
    fs.renameSync(staging, outDir);
    swapped = true;
  } finally {
    if (!swapped) fs.rmSync(staging, { recursive: true, force: true });
  }
} else {
  writeMeta(outDir);
}
console.log(`Wrote ${JSX_PRESETS.length} gallery widgets and ${BUILTIN_LOOKS.length} looks to ${path.relative(root, outDir)}`);

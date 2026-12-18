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

if (!process.argv.includes('--meta-only')) {
  const tmp = fs.mkdtempSync(path.join(fs.realpathSync(process.env.TMPDIR || '/tmp'), 'alloy-gallery-'));
  fs.rmSync(outDir, { recursive: true, force: true });
  fs.mkdirSync(outDir, { recursive: true });
  for (const p of JSX_PRESETS) {
    const json = path.join(tmp, `${p.id}.json`);
    execFileSync(process.execPath, [path.join(root, 'scripts/alloy-render.mjs'), '--preset', p.id, '--export-json', json, '-o', path.join(tmp, `${p.id}.png`)], { stdio: 'inherit' });
    const doc = JSON.parse(fs.readFileSync(json, 'utf8'));
    doc.description = p.desc;
    fs.writeFileSync(path.join(outDir, `${p.id}.json`), JSON.stringify(doc));
  }
  fs.rmSync(tmp, { recursive: true, force: true });
}
fs.writeFileSync(path.join(outDir, 'index.json'), JSON.stringify(JSX_PRESETS.map((p) => p.id)) + '\n');
fs.writeFileSync(path.join(outDir, 'meta.json'), JSON.stringify(Object.fromEntries(JSX_PRESETS.map((p) => [p.id, { does: p.does ?? [], ...(p.look ? { look: p.look } : {}) }]))) + '\n');
fs.writeFileSync(path.join(outDir, 'looks.json'), JSON.stringify(BUILTIN_LOOKS) + '\n');
console.log(`Wrote ${JSX_PRESETS.length} gallery widgets and ${BUILTIN_LOOKS.length} looks to ${path.relative(root, outDir)}`);

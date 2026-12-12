#!/usr/bin/env node
/**
 * Compiles the built-in JSX presets to vwgt-2 JSON for the Android app's Gallery
 * (app/src/main/assets/gallery/<id>.json plus index.json for the order).
 * Run `npm run build:app-gallery` after changing src/engine/jsx-presets.ts and commit the output.
 */
import fs from 'node:fs';
import path from 'node:path';
import { execFileSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import { JSX_PRESETS } from '../src/engine/jsx-presets.ts';

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const outDir = path.join(root, 'app/src/main/assets/gallery');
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
fs.writeFileSync(path.join(outDir, 'index.json'), JSON.stringify(JSX_PRESETS.map((p) => p.id)) + '\n');
fs.rmSync(tmp, { recursive: true, force: true });
console.log(`Wrote ${JSX_PRESETS.length} gallery widgets to ${path.relative(root, outDir)}`);

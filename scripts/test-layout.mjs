#!/usr/bin/env node
/**
 * Layout regression checks that need a real browser layout pass (happy-dom has none).
 * Compiles one fixture through the built Studio (scripts/alloy-render.mjs) and asserts on the vwgt-2 JSON.
 * Run `npm run build` first.
 */
import assert from 'node:assert/strict';
import { execFileSync } from 'node:child_process';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const RENDER_CLI = path.join(path.dirname(fileURLToPath(import.meta.url)), 'alloy-render.mjs');

const FIXTURE = `
const Sq = () => <svg width="14" height="14" viewBox="0 0 14 14"><rect width="14" height="14" fill="red" /></svg>;
export default function W() {
  return (
    <Widget className="relative text-[18px]">
      <div className="absolute overflow-hidden" style={{ left: '100px', top: '40px', width: '120px', height: '60px' }} name="Clip">
        <div className="absolute bg-[#f00]" style={{ width: '80px', height: '30px' }} yExpr="$40$" name="Mover" />
      </div>
      <div className="absolute left-0 top-0 w-full flex justify-center">{f('df("EEEE")')}</div>
      <div className="absolute left-0 top-[24px] w-full flex justify-end pr-4"><span>{f('df("EEEE")')}</span></div>
      <div className="absolute left-[20px] top-[110px] w-[72px] text-[28px]" name="Fixed">{f('bi(level)')}<sup>[size=0.6]%[/size]</sup></div>
      <div className="absolute left-[200px] top-[110px] text-[28px]" name="Auto">{f('bi(level)')}<sup>[size=0.6]%[/size]</sup></div>
      <div className="absolute left-[10px] top-[10px] w-[14px] h-[14px] text-[20px]"><Sq /></div>
      <div className="absolute left-[300px] top-[140px] w-[20px] text-[13px]" name="Empty">{f('gv(nothing)')}</div>
    </Widget>
  );
}`;

const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'alloy-layout-'));
const src = path.join(dir, 'layout.tsx');
const out = path.join(dir, 'layout.json');
fs.writeFileSync(src, FIXTURE);
execFileSync(process.execPath, [RENDER_CLI, src, '--size', '336x168', '--sim', '{"battery":100}', '-o', path.join(dir, 'layout.png'), '--export-json', out], { stdio: 'pipe' });
const doc = JSON.parse(fs.readFileSync(out, 'utf8'));
const all = [];
(function walk(n) { all.push(n); (n.children || []).forEach(walk); })(doc.root);
const named = (name) => all.find((n) => n.name === name);
const num = (v) => parseFloat(v);

// overflow-hidden without a radius still clips, and a live y inside it is relative to that box.
const clip = named('Clip');
assert.equal(clip.type, 'overlap');
assert.equal(clip.clip, true);
assert.equal(clip.children.find((c) => c.name === 'Mover').t.y, '$40$');

// Live text that hugs a centred / end-aligned box keeps that alignment, and its headroom stays inside the parent.
const [centred, end] = all.filter((n) => n.text === '$df("EEEE")$').sort((a, b) => num(a.t.y) - num(b.t.y));
assert.equal(centred.align, 'center');
assert.ok(Math.abs(num(centred.t.x) + num(centred.t.w) / 2 - 168) <= 1, `centred text is off-centre: ${JSON.stringify(centred.t)}`);
assert.equal(end.align, 'right');
assert.ok(Math.abs(num(end.t.x) + num(end.t.w) - 320) <= 1, `end text should stay pinned to the padding edge: ${JSON.stringify(end.t)}`);

// BBCode is measured as the text it draws, so "100%" stays on one line, and a fixed-width box gets no headroom past it.
const fixed = named('Fixed');
assert.equal(fixed.maxLines, undefined, 'BBCode markup wrapped the fixed box');
assert.ok(num(fixed.t.w) <= 72, `text grew past its 72px box: ${fixed.t.w}`);
// An empty value is measured as "Sample", which overflows this box: fit it, don't grow the box.
assert.equal(num(named('Empty').t.w), 20);
const auto = named('Auto');
assert.equal(auto.maxLines, undefined, 'BBCode markup wrapped the auto box');
assert.ok(num(auto.t.w) < 100, `auto box measured the markup: ${auto.t.w}`);

// An inline <svg> sits at the top of its wrapper (no baseline/descender gap).
const svg = all.find((n) => n.type === 'path');
assert.equal(num(svg.t.y), 10);

fs.rmSync(dir, { recursive: true, force: true });
console.log('✓ layout: overflow clip, live-text alignment and headroom, BBCode measurement, inline svg');

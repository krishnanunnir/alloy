#!/usr/bin/env node
/**
 * Shared Web <-> Android Golden Parity Test Runner for Vidgets Studio.
 * Executes the ACTUAL inline JavaScript from web/index.html inside a sandboxed VM
 * and verifies every formula vector, security payload, color converter, API blueprint handoff,
 * .vwgt ZIP round-trip, and web/catalog.json schema against docs/golden-parity.json.
 */
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import vm from 'node:vm';
import { fileURLToPath } from 'node:url';

const rootDir = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const html = fs.readFileSync(path.join(rootDir, 'web/index.html'), 'utf8');
const golden = JSON.parse(fs.readFileSync(path.join(rootDir, 'docs/golden-parity.json'), 'utf8'));
const catalog = JSON.parse(fs.readFileSync(path.join(rootDir, 'web/catalog.json'), 'utf8'));

const match = html.match(/<script>([\s\S]*?)<\/script>/);
assert.ok(match, 'Inline <script> not found in web/index.html');
const scriptSrc = match[1];

// Strip the trailing auto-boot lines so we can cleanly invoke functions in Node without a browser DOM
const bootIdx = scriptSrc.indexOf('restoreWorkspaceState();');
assert.ok(bootIdx > 0, 'Could not locate boot section in web/index.html');
const testableSrc = scriptSrc.slice(0, bootIdx) + `
globalThis.__vidgets = {
  evalTpl, evalFormulaExpr, toCssColor, toCssColorAlpha,
  prepareExportDoc, validateImportedDoc,
  buildVwgtZipBytes, extractWidgetJsonFromZipBytes,
  flattenJsonFields, detectUsedApis,
  cssRgbToAndroidHex, parseCssGradient, parseCssShadow, parseCssShadows, clipPathToSvgD, matchesWhenSize, parseDataTouch, extractCssVarGlobals, resolveColorExpr, parseTransformMatrix,
  setState(nextDoc, nextSim, nextApis) {
    doc = nextDoc;
    Object.assign(sim, nextSim);
    apiConns = nextApis;
  }
};
`;

// Minimal DOM stubs for module-level document.getElementById / addEventListener references
function makeStubEl() {
  return {
    style: {},
    classList: { add() {}, remove() {}, toggle() {} },
    addEventListener() {},
    getBoundingClientRect: () => ({ left: 0, top: 0, width: 336, height: 168 }),
    getContext: () => ({}),
    querySelectorAll: () => [],
    value: '',
    innerHTML: '',
    textContent: ''
  };
}

const sandbox = {
  console,
  Math, Date, JSON, Array, Object, String, Number, Boolean, Set, Map, RegExp, Error, TypeError,
  Uint8Array, DataView, ArrayBuffer, TextEncoder, TextDecoder,
  parseInt, parseFloat, isNaN, isFinite, encodeURIComponent, decodeURIComponent, btoa, atob,
  structuredClone,
  setTimeout: () => 0,
  clearTimeout: () => {},
  setInterval: () => 0,
  window: { addEventListener() {}, devicePixelRatio: 1, location: { hash: '', search: '', origin: 'https://vulcanlauncher.dev', pathname: '/widgets' } },
  document: { getElementById: () => makeStubEl(), activeElement: { tagName: 'BODY' } },
  localStorage: { getItem: () => null, setItem() {} },
  navigator: { clipboard: { writeText: async () => {} } },
  fetch: async () => ({ ok: false }),
};
sandbox.globalThis = sandbox;
vm.createContext(sandbox);
vm.runInContext(testableSrc, sandbox, { filename: 'web/index.html' });

const api = sandbox.__vidgets;
assert.ok(api, 'Failed to expose __vidgets test harness');

// Seed fixture identical to Android GoldenParityTest.kt
const fix = golden.fixture;
const globalsArr = Object.entries(fix.globals).map(([name, value]) => ({ name, type: 'text', value }));
const apisArr = Object.entries(fix.apis).map(([id, data]) => ({
  id, name: id, method: 'GET', url: 'https://api.github.com/repos/krishnanunnir/vulcan-launcher',
  headers: [{ k: 'Authorization', v: 'ghp_SUPER_SECRET_TOKEN_12345' }],
  data, status: 'live'
}));

api.setState(
  { ...golden.canonicalWidget, globals: globalsArr },
  {
    battery: fix.batteryPct,
    charging: fix.batteryCharging,
    temp: fix.batteryTempC,
    ramPct: fix.ramPct,
    mediaTitle: fix.mediaTitle,
    mediaArtist: fix.mediaArtist,
    mediaPlaying: fix.mediaPlaying,
    mediaPosMs: fix.mediaPosMs,
    mediaDurMs: fix.mediaDurMs,
    notifCount: fix.notifCount,
    weatherTemp: fix.weatherTempC,
    weatherCond: fix.weatherCond,
    aqi: fix.aqiUs,
    counters: { ...fix.counters }
  },
  apisArr
);

// 1. Assert every shared formula vector
let passedFormulas = 0;
for (const vec of golden.formulaVectors) {
  const actual = api.evalTpl(vec.expr);
  assert.equal(actual, vec.expected, `Formula mismatch [${vec.name}]: ${vec.expr}\n  expected: ${vec.expected}\n  actual:   ${actual}`);
  passedFormulas++;
}
console.log(`✓ ${passedFormulas}/${golden.formulaVectors.length} shared golden formula vectors matched Android 1:1`);

// 2. Assert zero-eval AST rejects XSS / code injection payloads safely without throwing or executing
for (const payload of golden.securityPayloads) {
  let threw = false;
  let out = '';
  try { out = api.evalTpl(payload); } catch { threw = true; }
  assert.equal(threw, false, `Security payload should not throw uncaught exception: ${payload}`);
  assert.ok(!String(out).includes('[object process]'), `Security payload leaked process object: ${out}`);
}
console.log(`✓ ${golden.securityPayloads.length} XSS / JS code-injection payloads safely neutralized by pure-JS AST`);

// 3. Assert Android #AARRGGBB color parsing -> CSS rgba()
assert.equal(api.toCssColor('#802563EB'), 'rgba(37,99,235,0.502)');
assert.equal(api.toCssColor('#2563EB'), 'rgb(37,99,235)');
assert.equal(api.toCssColor('#FF000000'), 'rgb(0,0,0)');
console.log('✓ Android #AARRGGBB -> CSS rgba() color conversion verified');

// 4. Assert non-secret API Blueprint handoff strips secret header values!
const exported = api.prepareExportDoc(golden.canonicalWidget, true);
assert.ok(Array.isArray(exported.apiSpecs) && exported.apiSpecs.length === 1, 'Expected 1 apiSpec');
assert.deepEqual(Array.from(exported.apiSpecs[0].headerNames), ['Authorization']);
assert.ok(!JSON.stringify(exported).includes('ghp_SUPER_SECRET_TOKEN_12345'), 'Secret token leaked into exported widget!');
console.log('✓ API blueprint handoff strips secret header values and exports headerNames only');

// 5. Assert zero-dependency .vwgt ZIP round-trip
const zipBytes = api.buildVwgtZipBytes(JSON.stringify(exported));
assert.equal(zipBytes[0], 0x50); // 'P'
assert.equal(zipBytes[1], 0x4b); // 'K'
const extractedJson = await api.extractWidgetJsonFromZipBytes(zipBytes);
const roundTripped = JSON.parse(extractedJson);
assert.equal(roundTripped.id, 'golden_api_widget');
assert.equal(roundTripped.apiSpecs[0].id, 'github');
console.log(`✓ Zero-dependency .vwgt ZIP archive built (${zipBytes.length} bytes) and extracted cleanly`);

// 6. Assert all Marketplace catalog widgets validate cleanly
assert.ok(Array.isArray(catalog.widgets) && catalog.widgets.length > 0, 'Catalog must contain widgets');
for (const entry of catalog.widgets) {
  const validated = api.validateImportedDoc(entry.document);
  assert.ok(validated.root, `Catalog widget ${entry.id} missing root`);
}
console.log(`✓ All ${catalog.widgets.length} web/catalog.json Marketplace widgets pass schema & depth validation`);

// 7. Assert HTML/CSS -> Native vwgt-1 converter parsers
assert.equal(api.cssRgbToAndroidHex('rgba(37, 99, 235, 0.5)'), '#802563EB');
assert.equal(api.cssRgbToAndroidHex('rgb(20, 23, 29)'), '#14171D');
const grad = api.parseCssGradient('linear-gradient(145deg, rgb(255, 255, 255) 0%, rgb(247, 249, 252) 100%)');
assert.equal(grad.mode, 'linear');
assert.equal(grad.angle, 145);
assert.equal(grad.color, '#FFFFFF');
assert.equal(grad.endColor, '#F7F9FC');
const sh = api.parseCssShadow('rgba(20, 23, 29, 0.22) 0px 4px 12px');
assert.equal(sh.dx, 0); assert.equal(sh.dy, 4); assert.equal(sh.r, 12);
const td = api.parseDataTouch('toggle_global:focus_mode; api_call:home_assistant; refresh');
assert.equal(td.type, 'toggle_global'); assert.equal(td.target, 'focus_mode');
assert.equal(td.chain.length, 2);
assert.equal(td.chain[0].type, 'api_call'); assert.equal(td.chain[0].target, 'home_assistant');
assert.equal(td.chain[1].type, 'refresh');
const urlTd = api.parseDataTouch('open_url:https://vulcanlauncher.dev/widgets');
assert.equal(urlTd.type, 'open_url'); assert.equal(urlTd.target, 'https://vulcanlauncher.dev/widgets');
const vars = api.extractCssVarGlobals(':root { --accent: #2563EB; --city: TYO; /* @type:tz @label:World City @options:BLR,NYC,TYO */ --goal: 8; /* @type:number @min:1 @max:20 @step:1 */ }', '');
assert.ok(vars.some(v => v.name === 'accent' && v.type === 'color' && v.value === '#2563EB'));
const cityVar = vars.find(v => v.name === 'city');
assert.equal(cityVar.type, 'tz');
assert.deepEqual(Array.from(cityVar.options), ['BLR', 'NYC', 'TYO']);
const goalVar = vars.find(v => v.name === 'goal');
assert.equal(goalVar.type, 'number'); assert.equal(goalVar.min, 1); assert.equal(goalVar.max, 20);
assert.equal(api.resolveColorExpr('var(--accent)', '#000'), '$gv(accent)$');
assert.equal(api.resolveColorExpr('$if(bi(level)<20,"#DC2626","#2563EB")$', '#000'), '$if(bi(level)<20,"#DC2626","#2563EB")$');
const tr = api.parseTransformMatrix('matrix(0, 1, -1, 0, 0, 0)');
assert.equal(tr.rot, 90); assert.equal(tr.sx, 1); assert.equal(tr.sy, 1);

// 8. Assert vwgt-2 universal CSS parsers (N-stop gradients, direction keywords, multi/inset shadows, clip-path, responsive when, vwgt-2 validation)
const nGrad = api.parseCssGradient('linear-gradient(to right, #2563EB 0%, #7C3AED 50%, #EA580C 100%)');
assert.equal(nGrad.mode, 'linear');
assert.equal(nGrad.angle, 0);
assert.equal(nGrad.stops.length, 3);
assert.equal(nGrad.stops[1].color, '#7C3AED');
assert.equal(nGrad.stops[1].pos, 0.5);
const multiSh = api.parseCssShadows('rgba(0, 0, 0, 0.12) 0px 4px 12px, inset rgba(255, 255, 255, 0.9) 0px 1px 2px');
assert.equal(multiSh.length, 2);
assert.equal(multiSh[0].inset, undefined);
assert.equal(multiSh[1].inset, true);
const polyD = api.clipPathToSvgD('polygon(50% 0%, 100% 100%, 0% 100%)', 100, 100);
assert.equal(polyD, 'M 50.0 0.0 L 100.0 100.0 L 0.0 100.0 Z');
assert.equal(api.matchesWhenSize('compact', 168, 168), true);
assert.equal(api.matchesWhenSize('wide,large', 168, 168), false);
assert.equal(api.matchesWhenSize('wide,large', 336, 168), true);
assert.equal(api.matchesWhenSize('!compact', 336, 168), true);
const v2Valid = api.validateImportedDoc(golden.canonicalWidgetV2);
assert.equal(v2Valid.v, 2);
assert.ok(api.detectUsedApis(golden.canonicalWidgetV2).includes('github'));
console.log('✓ Exhaustive vwgt-2 compiler parsers (N-stop gradients, multi/inset shadows, clip-path, responsive when, vwgt-2 schema) verified');

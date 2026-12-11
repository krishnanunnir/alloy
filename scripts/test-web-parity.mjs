#!/usr/bin/env node
/**
 * Shared Web <-> Android Golden Parity Test Runner for Alloy Studio.
 * Executes the ACTUAL inline JavaScript from web/studio.html inside a sandboxed VM
 * and verifies every formula vector, security payload, color converter, API blueprint handoff,
 * .vwgt ZIP round-trip, and web/catalog.json schema against docs/golden-parity.json.
 */
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import vm from 'node:vm';
import { fileURLToPath } from 'node:url';

const rootDir = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const html = fs.readFileSync(path.join(rootDir, 'web/studio.html'), 'utf8');
const golden = JSON.parse(fs.readFileSync(path.join(rootDir, 'docs/golden-parity.json'), 'utf8'));
const catalog = JSON.parse(fs.readFileSync(path.join(rootDir, 'web/catalog.json'), 'utf8'));

const match = html.match(/<script>([\s\S]*?)<\/script>/);
assert.ok(match, 'Inline <script> not found in web/studio.html');
const scriptSrc = match[1];

// Strip the trailing auto-boot lines so we can cleanly invoke functions in Node without a browser DOM
const bootIdx = scriptSrc.indexOf('restoreWorkspaceState();');
assert.ok(bootIdx > 0, 'Could not locate boot section in web/studio.html');
const testableSrc = scriptSrc.slice(0, bootIdx) + `
globalThis.__alloy = {
  evalTpl, evalFormulaExpr, toCssColor, toCssColorAlpha,
  prepareExportDoc, validateImportedDoc, importKustomPresetJson,
  buildVwgtZipBytes, extractWidgetJsonFromZipBytes, extractZipPackageFromBytes,
  flattenJsonFields, detectUsedApis,
  extractFontFaces, resolveCompiledFontFamily, measureDocBytesWithoutFonts, measureFontsBytes, fontCss, VWGT2_LIMITS,
  cssRgbToAndroidHex, parseCssGradient, parseCssShadow, parseCssShadows, clipPathToSvgD, matchesWhenSize, parseDataTouch, parseDataAnim, applyAnimEase, evalKeyframes, synthesizeAudioSpectrum, evalLayerAnimations, extractCssVarGlobals, resolveColorExpr, parseTransformMatrix,
  parsePagerInterval, parsePagerTransition, computeNextPagerPage, collectDocPagers, simPagerPages, normalizeLiveTimerKey, shouldEnableRepeatScroll, docHasLiveMotion, formatSimTimer, execSingleTap, parseSceneConfig,
  getAlloyAiSpecText, buildAiSystemPrompt, describeAiTarget, buildAiUserMessage, buildAiRepairUserMessage, buildClaudeRequestParams,
  extractHtmlFromModelReply, collectAiCompileIssues, classifyAnthropicError, runAiWidgetGeneration,
  getStoredAiApiKey, saveStoredAiApiKey, clearStoredAiApiKey, maskApiKeyHint, saveWorkspaceState, encodeDocPayload, buildKomponentFromDoc, AI_KEY_STORAGE, STORAGE_KEY,
  BUILTIN_SHADER_NAMES, SHADER_GLSL_BODIES, normalizeShaderName, isKnownShaderName, splitShaderColors, clampShaderParam, parseShaderAttrs, docHasLiveShader, PRESETS,
  parseCssBgUrl, parseCssBgPosition, parseCssBgSize, parseCssBgRepeat, parseCssOutline, parseCssTextDecoration, parseCssWhiteSpace, parseCssLineClamp, wrapAndClampCanvasLines,
  parseCssKeyframes, mapCssAnimationsToSpecs, hasLiveContent, detectBakeReason, selectBakeDensity, inspectUnsupportedInput, extractAuthoredCssProperties, auditUnsupportedComputedStyles, HANDLED_CSS_PROPS, BAKED_CSS_PROPS,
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

const __lsMap = new Map();
const sandbox = {
  console,
  Math, Date, JSON, Array, Object, String, Number, Boolean, Set, Map, RegExp, Error, TypeError,
  Uint8Array, DataView, ArrayBuffer, TextEncoder, TextDecoder, CompressionStream, DecompressionStream, Response,
  parseInt, parseFloat, isNaN, isFinite, encodeURIComponent, decodeURIComponent, btoa, atob,
  structuredClone,
  setTimeout: () => 0,
  clearTimeout: () => {},
  setInterval: () => 0,
  window: { addEventListener() {}, devicePixelRatio: 1, location: { hash: '', search: '', origin: 'https://alloy.vulcanlauncher.dev', pathname: '/' } },
  document: { getElementById: () => makeStubEl(), activeElement: { tagName: 'BODY' } },
  localStorage: {
    getItem: (k) => (__lsMap.has(k) ? __lsMap.get(k) : null),
    setItem: (k, v) => { __lsMap.set(k, String(v)); },
    removeItem: (k) => { __lsMap.delete(k); }
  },
  navigator: { clipboard: { writeText: async () => {} } },
  fetch: async () => ({ ok: false }),
};
sandbox.globalThis = sandbox;
vm.createContext(sandbox);
vm.runInContext(testableSrc, sandbox, { filename: 'web/studio.html' });

const api = sandbox.__alloy;
assert.ok(api, 'Failed to expose __alloy test harness');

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
    batteryChargeEtaMin: fix.batteryChargeEtaMin,
    batteryCycles: fix.batteryCycles,
    batteryHealth: fix.batteryHealth,
    ramPct: fix.ramPct,
    wifiSignal: fix.wifiSignalPct,
    wifiLevel: fix.wifiLevel,
    wifiRssi: fix.wifiRssi,
    cellLevel: fix.cellLevel,
    dataUsage: { ...fix.dataUsage },
    ambientSensors: { ...fix.ambientSensors },
    scene: { ...fix.scene },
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
const urlTd = api.parseDataTouch('open_url:https://alloy.vulcanlauncher.dev');
assert.equal(urlTd.type, 'open_url'); assert.equal(urlTd.target, 'https://alloy.vulcanlauncher.dev');
const vars = api.extractCssVarGlobals(':root { --accent: #2563EB; --city: TYO; /* @type:tz @label:World City @options:BLR,NYC,TYO */ --goal: 8; /* @type:number @min:1 @max:20 @step:1 */ --next_task: "Design Review"; /* @type:text @label:Focus Task */ }', '');
assert.ok(vars.some(v => v.name === 'accent' && v.type === 'color' && v.value === '#2563EB'));
const cityVar = vars.find(v => v.name === 'city');
assert.equal(cityVar.type, 'tz');
assert.deepEqual(Array.from(cityVar.options), ['BLR', 'NYC', 'TYO']);
const goalVar = vars.find(v => v.name === 'goal');
assert.equal(goalVar.type, 'number'); assert.equal(goalVar.min, 1); assert.equal(goalVar.max, 20);
const taskVar = vars.find(v => v.name === 'next_task');
assert.ok(taskVar, 'Quoted CSS custom-property global should be extracted');
assert.equal(taskVar.type, 'text');
assert.equal(taskVar.value, 'Design Review');
// Numeric date tokens & num() helper must add numerically rather than concatenating strings
assert.equal(api.evalTpl('$num("40") + num("2.5")$', {}), '42.5');
const curHr = new Date().getHours();
const curMin = new Date().getMinutes();
const expectedDecHr = Number((curHr + curMin / 60).toFixed(4));
const actualDecHr = Number(parseFloat(api.evalTpl('$df(H) + df(m) / 60$', {})).toFixed(4));
assert.ok(Math.abs(actualDecHr - expectedDecHr) < 0.02, `Expected numeric df(H)+df(m)/60 (~${expectedDecHr}), got ${actualDecHr}`);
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

// 9. Assert KLWP Live Wallpaper animation parser, evaluator, and si() telemetry parity with Kotlin AnimationEvaluator / FormulaEngine
const parsedAnims = api.parseDataAnim('bg_scroll:scroll:115:angle=180:center=2; gyro:scroll:24; global:drawer_open:fade_in:100:dur=360');
assert.equal(parsedAnims.length, 3);
assert.equal(parsedAnims[0].trigger, 'bg_scroll');
assert.equal(parsedAnims[0].action, 'scroll');
assert.equal(parsedAnims[0].amount, 115);
assert.equal(parsedAnims[0].angle, 180);
assert.equal(parsedAnims[0].center, 2);
assert.equal(parsedAnims[1].trigger, 'gyro');
assert.equal(parsedAnims[1].amount, 24);
assert.equal(parsedAnims[2].trigger, 'global');
assert.equal(parsedAnims[2].global, 'drawer_open');
assert.equal(parsedAnims[2].action, 'fade_in');
assert.equal(parsedAnims[2].dur, 360);

// Scroll parallax at Page 1 (scrollX=0), Page 2 (scrollX=0.5), Page 3 (scrollX=1) with center=2 & angle=180
api.setState(
  { ...golden.canonicalWidget, kind: 'wallpaper', screens: 3, defaultScreen: 2, globals: [...globalsArr, { name: 'drawer_open', type: 'toggle', value: '0' }] },
  { isWallpaper: true, screenCount: 3, screenIndex: 1, scrollX: 0.0, gyroX: 0.0, gyroY: 0.0 },
  apisArr
);
let dScroll = api.evalLayerAnimations([parsedAnims[0]]);
assert.ok(Math.abs(dScroll.dx - 115) < 0.01, `Expected Page 1 dx=+115, got ${dScroll.dx}`);
assert.equal(api.evalTpl('$si(wp)$'), '1');
assert.equal(api.evalTpl('$si(screen)$'), '1');
assert.equal(api.evalTpl('$si(screenc)$'), '3');
assert.equal(api.evalTpl('$si(scroll)$'), '0');

api.setState(
  { ...golden.canonicalWidget, kind: 'wallpaper', screens: 3, defaultScreen: 2, globals: [...globalsArr, { name: 'drawer_open', type: 'toggle', value: '0' }] },
  { isWallpaper: true, screenCount: 3, screenIndex: 2, scrollX: 0.5, gyroX: 0.5, gyroY: -0.25 },
  apisArr
);
dScroll = api.evalLayerAnimations([parsedAnims[0]]);
assert.ok(Math.abs(dScroll.dx) < 0.01, `Expected Page 2 center dx=0, got ${dScroll.dx}`);
const dGyro = api.evalLayerAnimations([parsedAnims[1]]);
assert.ok(Math.abs(dGyro.dx - 12) < 0.01, `Expected gyroX=0.5 amount=24 -> dx=+12, got ${dGyro.dx}`);
const dClosed = api.evalLayerAnimations([parsedAnims[2]]);
assert.ok(dClosed.alpha <= 0.01, `Expected drawer_open=0 -> alpha=0, got ${dClosed.alpha}`);
assert.equal(api.evalTpl('$si(scroll)$'), '50');
assert.equal(api.evalTpl('$si(gyrox)$'), '50');

api.setState(
  { ...golden.canonicalWidget, kind: 'wallpaper', screens: 3, defaultScreen: 2, globals: [...globalsArr, { name: 'drawer_open', type: 'toggle', value: '1' }] },
  { isWallpaper: true, screenCount: 3, screenIndex: 3, scrollX: 1.0, gyroX: 0.0, gyroY: 0.0 },
  apisArr
);
dScroll = api.evalLayerAnimations([parsedAnims[0]]);
assert.ok(Math.abs(dScroll.dx + 115) < 0.01, `Expected Page 3 dx=-115, got ${dScroll.dx}`);
const dOpen = api.evalLayerAnimations([parsedAnims[2]]);
assert.ok(Math.abs(dOpen.alpha - 1) < 0.01, `Expected drawer_open=1 -> alpha=1, got ${dOpen.alpha}`);
console.log('✓ KLWP Live Wallpaper animation parser, evaluator (BG_SCROLL/GYRO/GLOBAL), and si() telemetry parity verified');

// 10. Assert Advanced KLWP features: 3D flip (ROTATE_3D_X/Y), multi-keyframe Complex Animations, formula trigger, & audio FFT spectrum
const advAnims = api.parseDataAnim('bg_scroll:flip_y:30:center=2; gyro:flip_x:20; loop_return:complex:dur=4000:kf=0(y=0,s=1,ry=0,a=0.5)|50(y=-20,s=1.2,ry=24,a=1)|100(y=0,s=1,ry=0,a=0.5); formula:$bi(level)$:rotate_3d_y:90:ease=straight');
assert.equal(advAnims.length, 4);
assert.equal(advAnims[0].action, 'rotate_3d_y');
assert.equal(advAnims[1].action, 'rotate_3d_x');
assert.equal(advAnims[2].action, 'complex');
assert.equal(advAnims[2].kf.length, 3);
assert.equal(advAnims[3].trigger, 'formula');
assert.equal(advAnims[3].action, 'rotate_3d_y');

// Verify complex keyframe interpolation at 25% (halfway between 0 and 50)
const kf25 = api.evalKeyframes(advAnims[2].kf, 0.25);
assert.ok(Math.abs(kf25.dy - (-10)) < 0.01, `Expected kf25 dy=-10, got ${kf25.dy}`);
assert.ok(Math.abs(kf25.sx - 1.1) < 0.01, `Expected kf25 sx=1.1, got ${kf25.sx}`);
assert.ok(Math.abs(kf25.ry - 12) < 0.01, `Expected kf25 ry=12, got ${kf25.ry}`);
assert.ok(Math.abs(kf25.alpha - 0.75) < 0.01, `Expected kf25 alpha=0.75, got ${kf25.alpha}`);

// Verify 3D scroll + gyro + formula trigger (battery=80 -> 0.8 * 90 = 72 deg)
api.setState(
  { ...golden.canonicalWidget, kind: 'wallpaper', screens: 3, defaultScreen: 2, globals: globalsArr },
  { isWallpaper: true, screenCount: 3, screenIndex: 1, scrollX: 0.0, gyroX: 0.0, gyroY: 0.5, battery: 80, mediaState: 'PLAYING', audioFft: [0.25, 0.85, 0.4] },
  apisArr
);
const d3d = api.evalLayerAnimations([advAnims[0], advAnims[1]]);
assert.ok(Math.abs(d3d.ry - (-30)) < 0.01, `Expected Page 1 flip_y=-30, got ${d3d.ry}`);
assert.ok(Math.abs(d3d.rx - 10) < 0.01, `Expected gyroY=0.5 flip_x=+10, got ${d3d.rx}`);
const dForm = api.evalLayerAnimations([advAnims[3]]);
assert.ok(Math.abs(dForm.ry - 72) < 0.01, `Expected battery=80 formula rotate_3d_y=72, got ${dForm.ry}`);
assert.equal(api.evalTpl('$mi(fft, 1)$'), '85');
assert.equal(api.evalTpl('$mi(peak)$'), '85');
const synthPlaying = api.synthesizeAudioSpectrum(16, 123456, true, 0.08);
const synthPaused = api.synthesizeAudioSpectrum(16, 123456, false, 0.08);
assert.equal(synthPlaying.length, 16);
assert.ok(synthPlaying.some(v => v > 0.2), 'Expected active synthesized audio bins > 0.2');
assert.ok(synthPaused.every(v => Math.abs(v - 0.08) < 0.001), 'Expected paused spectrum at floor 0.08');
console.log('✓ Advanced KLWP animations (3D flip_x/flip_y, complex keyframes, formula trigger, audio FFT & mi(fft/peak)) verified');

// 11. Assert Bluetooth ($bt$), Screen Time ($ut$), Health ($hc$) parity & Kustom .kwgt/.klwp importer
api.setState(
  { ...golden.canonicalWidget, globals: globalsArr },
  {
    bluetoothDevices: [
      { name: 'Pixel Buds Pro', batteryPct: 85, deviceType: 'earbuds', connected: true },
      { name: 'Galaxy Watch', batteryPct: 62, deviceType: 'watch', connected: true }
    ],
    screenTime: {
      totalMinutes: 134, pickups: 28,
      topApps: [{ pkg: 'com.android.chrome', label: 'Chrome', minutesToday: 48, pct: 36 }]
    },
    health: { stepsToday: 7420, stepGoal: 10000, heartRateBpm: 68, sleepMinutes: 445, activeCalories: 296 }
  },
  apisArr
);
assert.equal(api.evalTpl('$bt(count)$'), '2');
assert.equal(api.evalTpl('$bt(name, 0)$'), 'Pixel Buds Pro');
assert.equal(api.evalTpl('$bt(bat, 0)$'), '85');
assert.equal(api.evalTpl('$bt(summary)$'), 'Pixel Buds Pro 85%');
assert.equal(api.evalTpl('$ut(total)$'), '2h 14m');
assert.equal(api.evalTpl('$ut(pickups)$'), '28');
assert.equal(api.evalTpl('$ut(app, 0)$'), 'Chrome');
assert.equal(api.evalTpl('$ut(app_time, 0)$'), '48m');
assert.equal(api.evalTpl('$hc(steps)$'), '7420');
assert.equal(api.evalTpl('$hc(pct)$'), '74');
assert.equal(api.evalTpl('$hc(sleep)$'), '7h 25m');

const kustomImported = api.validateImportedDoc({
  preset_info: { title: 'Test KWGT', width: 720, height: 360 },
  preset_root: {
    background_color: '#FF121417',
    globals: { accent: { index: 'accent', title: 'Accent', type: 'COLOR', value: '#FF2563EB' } },
    viewgroup_items: [
      { internal_type: 'TextModule', internal_title: 'Time', text_expression: '$df(HH:mm)$', text_size: 48, paint_color: '#FFFFFFFF' },
      { internal_type: 'ProgressModule', progress_style: 'LINEAR', progress_progress: 'BATTERY', progress_size: 320, progress_height: 12 }
    ]
  }
});
assert.equal(kustomImported.name, 'Test KWGT');
assert.equal(kustomImported.v, 2);
assert.equal(kustomImported.root.children.length, 2);
assert.equal(kustomImported.root.children[0].text, '$df(HH:mm)$');
console.log('✓ Bluetooth ($bt$), Screen Time ($ut$), Health ($hc$) formula parity & Kustom .kwgt/.klwp importer verified');

// 12. Assert flashlight toggle, generic intent, haptic touch parsing & $si(torch)$ parity
const flashTd = api.parseDataTouch('toggle_flashlight|haptic');
assert.equal(flashTd.type, 'toggle_flashlight');
assert.equal(flashTd.haptic, true);
const intentTd = api.parseDataTouch('launch_intent:android.intent.action.DIAL|data=tel:5550199|pkg=com.android.dialer|cls=.DialtactsActivity|extra.source=alloy|haptic');
assert.equal(intentTd.type, 'launch_intent');
assert.equal(intentTd.target, 'android.intent.action.DIAL');
assert.equal(intentTd.data, 'tel:5550199');
assert.equal(intentTd.pkg, 'com.android.dialer');
assert.equal(intentTd.cls, '.DialtactsActivity');
assert.equal(intentTd.extras.source, 'alloy');
assert.equal(intentTd.haptic, true);
const attrHapticTd = api.parseDataTouch('counter_step:habit:1; refresh', true);
assert.equal(attrHapticTd.haptic, true);
assert.equal(attrHapticTd.chain[0].haptic, undefined);
const orFormulaTd = api.parseDataTouch('copy:$if(a||b,"yes","no")$|haptic');
assert.equal(orFormulaTd.type, 'copy');
assert.equal(orFormulaTd.target, '$if(a||b,"yes","no")$');
assert.equal(orFormulaTd.haptic, true);
api.setState({ ...golden.canonicalWidget, globals: globalsArr }, { torch: false }, apisArr);
assert.equal(api.evalTpl('$si(torch)$'), '0');
assert.equal(api.evalTpl('$si(flashlight)$'), '0');
api.setState({ ...golden.canonicalWidget, globals: globalsArr }, { torch: true }, apisArr);
assert.equal(api.evalTpl('$si(torch)$'), '1');
assert.equal(api.evalTpl('$si(flashlight)$'), '1');
console.log('✓ Flashlight ($si(torch)$), generic intent, and haptic data-touch parsing verified');

// 13. Assert unavailable-value ("--") parity for data usage, signal strength, ambient sensors, and battery extras
api.setState(
  { ...golden.canonicalWidget, globals: globalsArr },
  {
    batteryCycles: -1,
    batteryHealth: '',
    wifiLevel: -1,
    wifiRssi: -127,
    cellLevel: -1,
    dataUsage: { mobileTodayBytes: -1, mobileMonthBytes: -1, wifiTodayBytes: -1, wifiMonthBytes: -1, source: 'boot' },
    ambientSensors: { lux: null, pressureHpa: null, altitudeM: null }
  },
  apisArr
);
assert.equal(api.evalTpl('$ts(mobile_today)$|$ts(mt_bytes)$|$ts(source)$'), '--|--|boot');
assert.equal(api.evalTpl('$nc(csig)$|$nc(wlevel)$|$nc(wrssi)$'), '--|--|--');
assert.equal(api.evalTpl('$si(lux)$|$si(pressure)$|$si(altitude)$'), '--|--|--');
assert.equal(api.evalTpl('$bi(cycles)$|$bi(health)$'), '--|--');
console.log('✓ Unavailable telemetry fallback ("--") verified across ts(), nc(), si(), and bi()');

// 14. Assert embedded custom fonts (@font-face data: & local studio fonts, remote URL & WOFF2 rejection, caps, separate budget, Kustom font import)
const fontValid = api.validateImportedDoc(golden.canonicalFontWidget);
assert.equal(fontValid.fonts.AlloyDisplay, 'AAEAAAAAAAAAAAAA');
assert.equal(fontValid.root.children[0].font, 'AlloyDisplay');
assert.ok(api.fontCss(fontValid.root.children[0], false, false).includes('"AlloyDisplay"'));

const fontWarnings = [];
const warnRec = (m) => fontWarnings.push(m);
const extractedFonts = api.extractFontFaces(`
  @font-face { font-family: 'AlloyDisplay'; src: url('data:font/ttf;base64,AAEAAAAAAAAAAAAA'); }
  @font-face { font-family: 'PickedFace'; src: url('fonts/PickedFace.otf'); }
  @font-face { font-family: 'RemoteFont'; src: url('https://fonts.gstatic.com/s/inter/inter.ttf'); }
  @font-face { font-family: 'WoffFont'; src: url('data:font/woff2;base64,d09GMgAAAAAAAAAA'); }
`, { PickedFace: { b64: 'T1RUTwAAAAAAAAAA', fileName: 'PickedFace.otf', bytes: 12, mime: 'font/otf' } }, warnRec);
assert.equal(extractedFonts.fontCount, 2);
assert.equal(extractedFonts.fonts.AlloyDisplay, 'AAEAAAAAAAAAAAAA');
assert.equal(extractedFonts.fonts.PickedFace, 'T1RUTwAAAAAAAAAA');
assert.equal(extractedFonts.fonts.RemoteFont, undefined);
assert.equal(extractedFonts.fonts.WoffFont, undefined);
assert.ok(fontWarnings.some(w => w.includes('Remote font URL')));
assert.ok(fontWarnings.some(w => w.includes('WOFF/WOFF2')));
assert.equal(api.resolveCompiledFontFamily('"alloydisplay", Georgia, serif', Object.keys(extractedFonts.fonts)), 'AlloyDisplay');
assert.equal(api.resolveCompiledFontFamily('Georgia, serif', Object.keys(extractedFonts.fonts)), 'serif');
assert.equal(api.resolveCompiledFontFamily('Roboto Condensed, sans-serif', []), 'condensed');

// Separate font budget: 400 KB font passes 256 KB doc budget, while caps (>4 fonts, >1 MB/font, >2 MB total) throw
const bigFontBytes = new Uint8Array(400 * 1024);
bigFontBytes[1] = 1;
const bigFontB64 = Buffer.from(bigFontBytes).toString('base64');
const docWithBigFont = { ...golden.canonicalFontWidget, fonts: { BigVar: bigFontB64 } };
assert.ok(JSON.stringify(docWithBigFont).length > api.VWGT2_LIMITS.hardBytes);
assert.ok(api.measureDocBytesWithoutFonts(docWithBigFont) < api.VWGT2_LIMITS.hardBytes);
assert.equal(api.measureFontsBytes(docWithBigFont.fonts).bytes, 400 * 1024);
const validBigFontDoc = api.validateImportedDoc(docWithBigFont);
assert.equal(validBigFontDoc.fonts.BigVar, bigFontB64);

assert.throws(() => api.validateImportedDoc({
  ...golden.canonicalFontWidget,
  fonts: { F1: 'AAEAAAAAAAAAAAAA', F2: 'AAEAAAAAAAAAAAAA', F3: 'AAEAAAAAAAAAAAAA', F4: 'AAEAAAAAAAAAAAAA', F5: 'AAEAAAAAAAAAAAAA' }
}), /4-font limit/);
const overSingleB64 = Buffer.alloc(api.VWGT2_LIMITS.maxFontBytes + 64).toString('base64');
assert.throws(() => api.validateImportedDoc({
  ...golden.canonicalFontWidget,
  fonts: { Huge: overSingleB64 }
}), /cap/);

// Kustom preset import with bundled fonts carries fonts into doc.fonts
const kustomWithFont = api.importKustomPresetJson({
  preset_info: { title: 'Font KWGT', width: 720, height: 360 },
  preset_root: {
    viewgroup_items: [
      { internal_type: 'TextModule', text_expression: '10:09', text_family: 'kfile://org.kustom.provider/fonts/Display Serif.ttf', text_size: 48 }
    ]
  }
}, { 'Display Serif.ttf': new Uint8Array([0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0]) });
assert.equal(kustomWithFont.fonts['Display Serif'], 'AAEAAAAAAAAAAAAA');
assert.equal(kustomWithFont.root.children[0].font, 'Display Serif');
console.log('✓ Custom embedded fonts (@font-face, studio fonts, remote/WOFF2 rejection, separate budget & caps, Kustom font import) verified');

// 15. Assert launcher-driven motion helpers (live clocks, live timers, scrollable repeats, auto-cycling pagers)
assert.equal(api.parsePagerInterval('4000', null), 4000);
assert.equal(api.parsePagerInterval('true', '500'), 1500);
assert.equal(api.parsePagerInterval('true', '999999'), 60000);
assert.equal(api.parsePagerInterval('true', null), 4000);
assert.equal(api.normalizeLiveTimerKey(' Focus_1! '), 'focus_1');
assert.equal(api.shouldEnableRepeatScroll('true', 'visible', 'visible'), true);
assert.equal(api.shouldEnableRepeatScroll(null, 'hidden', 'scroll'), true);
assert.equal(api.shouldEnableRepeatScroll(null, 'auto', 'visible'), true);
assert.equal(api.shouldEnableRepeatScroll('false', 'scroll', 'scroll'), false);
assert.equal(api.shouldEnableRepeatScroll(null, 'hidden', 'hidden'), false);

// validateImportedDoc caps pager children at 8 and clamps interval
const bigPagerDoc = api.validateImportedDoc({
  format: 'vwgt', v: 2, id: 'live_motion_web', name: 'Live Motion',
  root: {
    id: 'root', type: 'overlap', children: [
      { id: 'ck', type: 'clock', style: 'swiss', live: true, showSec: true, tz: 'Asia/Tokyo' },
      { id: 'tm', type: 'text', text: '$st(timer, focus)$', liveTimer: 'focus', liveTimerFmt: 'Focus %s' },
      { id: 'rp', type: 'repeat', source: 'api.hn.items', limit: 12, scroll: true, children: [{ id: 'r0', type: 'text', text: '{{ item.title }}' }] },
      {
        id: 'pg', type: 'overlap', pager: true, interval: 400,
        children: Array.from({ length: 12 }, (_, i) => ({ id: 'p' + i, type: 'text', text: 'Page ' + (i + 1) }))
      }
    ]
  }
});
const pgNode = bigPagerDoc.root.children[3];
assert.equal(pgNode.children.length, 8, 'Pager should cap pages at 8');
assert.equal(pgNode.interval, 1500, 'Pager interval should clamp to 1500 ms minimum');
assert.equal(api.docHasLiveMotion(bigPagerDoc.root), true);
assert.equal(api.docHasLiveMotion({ id: 'root', type: 'overlap', children: [{ id: 't', type: 'text', text: 'Static' }] }), false);

// Web Play-mode timer_toggle & timer_reset update live simulated timer state
api.setState(bigPagerDoc, { timerState: {} }, apisArr);
const startMsg = api.execSingleTap({ type: 'timer_toggle', target: 'focus', arg: '10' });
assert.ok(startMsg.includes('started'), `Expected timer start message, got: ${startMsg}`);
assert.equal(api.evalTpl('$st(timer_state, focus)$'), 'RUNNING');
assert.equal(api.evalTpl('$st(timer_running, focus)$'), '1');
const pauseMsg = api.execSingleTap({ type: 'timer_toggle', target: 'focus', arg: '10' });
assert.ok(pauseMsg.includes('paused'), `Expected timer pause message, got: ${pauseMsg}`);
assert.equal(api.evalTpl('$st(timer_state, focus)$'), 'PAUSED');
api.execSingleTap({ type: 'timer_reset', target: 'focus' });
assert.equal(api.evalTpl('$st(timer_state, focus)$'), 'IDLE');
console.log('✓ Launcher-driven motion helpers (live clock, live timer, scrollable repeat, capped pager) verified');

// 16. Assert in-studio Claude widget generator (HTML extraction, request schema, 1-round repair, stop_reason, typed errors, zero key leakage)
{
  // 16a. HTML extraction from fenced, multi-fence, prose-wrapped, and full-document replies
  const fenced = api.extractHtmlFromModelReply(
    'Here is your minimal weather card:\n\n```html\n<style>\n:root { --accent: #B8501A; }\n.card { padding: 14px; }\n</style>\n<div class="card" style="width:100%;height:100%;">\n  <div>$wi(temp)$°</div>\n</div>\n```\n\nLet me know if you want changes -> enjoy!'
  );
  assert.ok(fenced.css.includes('--accent: #B8501A'), 'Should extract <style> into css');
  assert.ok(fenced.html.startsWith('<div class="card"'), 'Should strip prose and fences');
  assert.ok(!fenced.html.includes('```') && !fenced.html.includes('enjoy!'), 'No fence or trailing prose in extracted html');

  const splitFences = api.extractHtmlFromModelReply(
    '```css\n.wrap { background: #111; }\n```\n```html\n<div class="wrap">$df("HH:mm")$</div>\n```'
  );
  assert.equal(splitFences.css, '.wrap { background: #111; }');
  assert.equal(splitFences.html, '<div class="wrap">$df("HH:mm")$</div>');

  const proseWithArrow = api.extractHtmlFromModelReply(
    'Sure thing:\n<div style="width:100%;height:100%;">$bi(level)$%</div>\nTip -> try resizing to 4x2.'
  );
  assert.equal(proseWithArrow.html, '<div style="width:100%;height:100%;">$bi(level)$%</div>');

  const fullDoc = api.extractHtmlFromModelReply(
    '<!doctype html><html><head><style>@import url("https://evil.test/x.css"); .w{color:#fff;}</style></head><body><div class="w">Hello</div></body></html>'
  );
  assert.equal(fullDoc.html, '<div class="w">Hello</div>');
  assert.ok(!fullDoc.css.includes('@import'), 'CSS sanitizer must strip @import');
  assert.ok(fullDoc.css.includes('.w{color:#fff;}'));

  // 16b. Request building: exact model ID, no forbidden parameters, byte-identical cached system block, target + refine user message
  const sys1 = api.buildAiSystemPrompt();
  const sys2 = api.buildAiSystemPrompt();
  assert.equal(sys1, sys2, 'System prompt must be byte-identical across calls');
  assert.ok(sys1.includes(api.getAlloyAiSpecText()), 'System prompt must reuse getAlloyAiSpecText()');

  const newMsg = api.buildAiUserMessage({ prompt: 'a minimal weather card', mode: 'new', w: 336, h: 168 });
  assert.ok(newMsg.includes('4×2') && newMsg.includes('336×168 dp'), 'User message must include widget target size');
  const wpMsg = api.buildAiUserMessage({ prompt: 'zen parallax mountain', mode: 'new', w: 360, h: 780, kind: 'wallpaper', screens: 3, defaultScreen: 2 });
  assert.ok(wpMsg.includes('live wallpaper') && wpMsg.includes('360×780 dp') && wpMsg.includes('3 screens'), 'Wallpaper message must include wallpaper target');
  const refineMsg = api.buildAiUserMessage({
    prompt: 'make it darker, add a battery ring',
    mode: 'refine',
    currentHtml: '<div class="c">$wi(temp)$°</div>',
    currentCss: '.c { color: #111; }',
    w: 336, h: 168
  });
  assert.ok(refineMsg.includes('<div class="c">$wi(temp)$°</div>') && refineMsg.includes('.c { color: #111; }'), 'Refine message must include current HTML & CSS');
  assert.ok(refineMsg.includes('make it darker, add a battery ring'));

  const req = JSON.parse(JSON.stringify(api.buildClaudeRequestParams(newMsg)));
  assert.equal(req.model, 'claude-opus-5-5');
  assert.equal(req.max_tokens, 16000);
  assert.deepEqual(req.thinking, { type: 'adaptive' });
  assert.deepEqual(req.output_config, { effort: 'medium' });
  for (const forbidden of ['temperature', 'top_p', 'top_k', 'budget_tokens']) {
    assert.equal(Object.prototype.hasOwnProperty.call(req, forbidden), false, `Forbidden param "${forbidden}" must not be sent`);
  }
  assert.equal(Object.prototype.hasOwnProperty.call(req.thinking, 'budget_tokens'), false, 'thinking.budget_tokens must not be sent');
  assert.ok(Array.isArray(req.system) && req.system.length === 1);
  assert.equal(req.system[0].type, 'text');
  assert.deepEqual(req.system[0].cache_control, { type: 'ephemeral' });
  assert.equal(req.system[0].text, sys1);
  assert.equal(req.messages.length, 1);
  assert.equal(req.messages[0].role, 'user');

  // 16c. Stubbed @anthropic-ai/sdk client: streaming, 1-round repair loop, repair cap, stop_reason, typed errors
  class StubAPIError extends Error {
    constructor(status, message, type) { super(message); this.status = status; this.type = type; }
  }
  class StubAuthenticationError extends StubAPIError { constructor(m) { super(401, m, 'authentication_error'); } }
  class StubRateLimitError extends StubAPIError { constructor(m) { super(429, m, 'rate_limit_error'); } }
  class StubAPIConnectionError extends StubAPIError { constructor(m) { super(undefined, m, 'connection_error'); } }
  class StubAPIUserAbortError extends StubAPIConnectionError { constructor(m) { super(m || 'aborted'); } }

  function makeStubSdk(responses) {
    const clientOpts = [];
    const streamCalls = [];
    let idx = 0;
    class StubAnthropic {
      constructor(opts) {
        clientOpts.push(opts);
        this.messages = {
          stream: (params, callOpts) => {
            streamCalls.push({ params, callOpts });
            const resp = responses[idx++];
            if (!resp) throw new Error('Unexpected extra Claude API call #' + idx);
            return {
              abort() {},
              async *[Symbol.asyncIterator]() {
                if (resp.thinking) yield { type: 'content_block_start', content_block: { type: 'thinking' } };
                for (const chunk of (resp.chunks || [])) {
                  yield { type: 'content_block_delta', delta: { type: 'text_delta', text: chunk } };
                }
              },
              async finalMessage() {
                return {
                  stop_reason: resp.stop_reason || 'end_turn',
                  stop_details: resp.stop_details,
                  content: [{ type: 'text', text: (resp.chunks || []).join('') }],
                  usage: resp.usage || { input_tokens: 100, output_tokens: 50, cache_read_input_tokens: idx > 1 ? 800 : 0 }
                };
              }
            };
          }
        };
      }
    }
    StubAnthropic.APIError = StubAPIError;
    StubAnthropic.AuthenticationError = StubAuthenticationError;
    StubAnthropic.RateLimitError = StubRateLimitError;
    StubAnthropic.APIConnectionError = StubAPIConnectionError;
    StubAnthropic.APIUserAbortError = StubAPIUserAbortError;
    return { StubAnthropic, clientOpts, streamCalls };
  }

  // Case 1: Round 1 has compiler warning -> automatic 1 repair round succeeds cleanly
  const stubFix = makeStubSdk([
    { thinking: true, chunks: ['```html\n<div style="backdrop-filter:blur(8px);">', '$wi(temp)$°</div>\n```'] },
    { chunks: ['<div data-blur-behind="12" style="width:100%;height:100%;">$wi(temp)$°</div>'] }
  ]);
  const streamedChunks = [];
  const fixedRun = await api.runAiWidgetGeneration({
    apiKey: 'sk-ant-test-stub',
    prompt: 'glass weather card',
    mode: 'new',
    w: 336, h: 168,
    sdkLoader: async () => stubFix.StubAnthropic,
    onStreamText: (t) => streamedChunks.push(t),
    compileAndCollect: (h, c) => {
      const warnings = /backdrop-filter/i.test(h + c) ? ['Use data-blur-behind="12" for intra-widget glass'] : [];
      const compileRes = {
        doc: { format: 'vwgt', v: 2, id: 't1', name: 'T', w: 336, h: 168, root: { id: 'root', type: 'overlap', children: [{ id: 'a', type: 'text', text: '$wi(temp)$°' }] } },
        layerCount: 1, pathOps: 0, blurCount: 1, bytes: 320, fontCount: 0, fontBytes: 0, warnings
      };
      return { compileRes, issues: api.collectAiCompileIssues(compileRes, { nodes: 1, blurs: 1, pathOps: 0 }) };
    }
  });
  assert.equal(stubFix.clientOpts[0].dangerouslyAllowBrowser, true, 'Browser client must set dangerouslyAllowBrowser: true');
  assert.equal(fixedRun.ok, true);
  assert.equal(fixedRun.repairAttempts, 1, 'Should perform 1 auto-repair round');
  assert.equal(fixedRun.requestsSent.length, 2, 'Should make exactly 2 requests total');
  assert.equal(fixedRun.issues.length, 0, 'Issues should be resolved after repair');
  assert.equal(fixedRun.requestsSent[0].system[0].text, fixedRun.requestsSent[1].system[0].text, 'Repair call must reuse byte-identical cached system prompt');
  assert.ok(fixedRun.requestsSent[1].messages[0].content.includes('Use data-blur-behind="12"'), 'Repair user message must feed back compiler warnings');
  assert.ok(streamedChunks.length >= 2, 'Streaming text deltas should fire live');

  // Case 2: Repair loop strictly caps at 1 round even when Round 2 still violates VWGT2_LIMITS
  const stubCap = makeStubSdk([
    { chunks: ['<div>too many layers v1</div>'] },
    { chunks: ['<div>still too many layers v2</div>'] }
  ]);
  const cappedRun = await api.runAiWidgetGeneration({
    apiKey: 'sk-ant-test-stub',
    prompt: 'huge dashboard',
    mode: 'new',
    w: 336, h: 320,
    sdkLoader: async () => stubCap.StubAnthropic,
    compileAndCollect: () => {
      const compileRes = {
        doc: { format: 'vwgt', v: 2, id: 't2', name: 'T', w: 336, h: 320, root: { id: 'root', type: 'overlap', children: [] } },
        layerCount: 280, pathOps: 0, blurCount: 0, bytes: 2048, fontCount: 0, fontBytes: 0, warnings: ['Hit 250-node render budget']
      };
      return { compileRes, issues: api.collectAiCompileIssues(compileRes, { nodes: 280, blurs: 0, pathOps: 0 }) };
    }
  });
  assert.equal(cappedRun.ok, true);
  assert.equal(cappedRun.repairAttempts, 1, 'Must stop after 1 repair round');
  assert.equal(cappedRun.requestsSent.length, 2, 'Must never send a 3rd request');
  assert.ok(cappedRun.issues.some(i => i.includes('250')), 'Remaining budget violation should be surfaced');

  // Case 3: stop_reason "refusal" and "max_tokens" handled cleanly
  const stubRefusal = makeStubSdk([
    { chunks: ['Cannot do that'], stop_reason: 'refusal', stop_details: { category: 'cyber', explanation: 'Unsafe request.' } }
  ]);
  const refusedRun = await api.runAiWidgetGeneration({
    apiKey: 'sk-ant-test-stub',
    prompt: 'test refusal',
    sdkLoader: async () => stubRefusal.StubAnthropic,
    compileAndCollect: () => { throw new Error('Should not compile a refused response'); }
  });
  assert.equal(refusedRun.ok, false);
  assert.equal(refusedRun.stopReason, 'refusal');
  assert.ok(refusedRun.message.includes('Unsafe request.'));

  const stubTrunc = makeStubSdk([
    { chunks: ['<div>partial...'], stop_reason: 'max_tokens' }
  ]);
  const truncRun = await api.runAiWidgetGeneration({
    apiKey: 'sk-ant-test-stub',
    prompt: 'test truncation',
    sdkLoader: async () => stubTrunc.StubAnthropic,
    compileAndCollect: () => { throw new Error('Should not compile a max_tokens truncated response'); }
  });
  assert.equal(truncRun.ok, false);
  assert.equal(truncRun.stopReason, 'max_tokens');
  assert.ok(truncRun.message.includes('max_tokens'));

  // Case 4: Typed SDK error classification (most-specific first, APIConnectionError before APIError)
  const { StubAnthropic: ErrSdk } = makeStubSdk([]);
  assert.equal(api.classifyAnthropicError(new StubAuthenticationError('bad key'), ErrSdk).kind, 'auth');
  assert.ok(api.classifyAnthropicError(new StubAuthenticationError('bad key'), ErrSdk).message.toLowerCase().includes('invalid claude api key'));
  assert.equal(api.classifyAnthropicError(new StubRateLimitError('429'), ErrSdk).kind, 'rate_limit');
  assert.equal(api.classifyAnthropicError(new StubAPIConnectionError('offline'), ErrSdk).kind, 'connection');
  assert.equal(api.classifyAnthropicError(new StubAPIUserAbortError('stopped'), ErrSdk).kind, 'abort');
  assert.equal(api.classifyAnthropicError(new StubAPIError(529, 'busy', 'overloaded_error'), ErrSdk).kind, 'overloaded');

  // 16d. API key stays only in dedicated localStorage slot and NEVER appears in workspace save, exported docs, ZIP, Komponent, or share links
  const fakeKey = 'sk-ant-api03-TEST-SECRET-NEVER-EXPORT-99999';
  api.saveStoredAiApiKey(fakeKey);
  assert.equal(api.getStoredAiApiKey(), fakeKey);
  assert.ok(!api.maskApiKeyHint(fakeKey).includes('SECRET'), 'Masked key hint must not reveal secret body');
  api.saveWorkspaceState();
  const savedWorkspaceRaw = __lsMap.get(api.STORAGE_KEY) || '';
  assert.ok(!savedWorkspaceRaw.includes(fakeKey), 'API key must never be saved into workspace state');
  const exportFull = api.prepareExportDoc(golden.canonicalWidget, false);
  const exportCompact = api.prepareExportDoc(golden.canonicalWidget, true);
  const sharePayload = await api.encodeDocPayload(exportCompact);
  const vwgtZip = api.buildVwgtZipBytes(JSON.stringify(exportFull));
  const kompJson = JSON.stringify(api.buildKomponentFromDoc(exportFull));
  assert.ok(!JSON.stringify(exportFull).includes(fakeKey), 'API key must never appear in exported JSON');
  assert.ok(!JSON.stringify(exportCompact).includes(fakeKey), 'API key must never appear in compact export');
  assert.ok(!sharePayload.includes(fakeKey), 'API key must never appear in share link payload');
  assert.ok(!Buffer.from(vwgtZip).toString('latin1').includes(fakeKey), 'API key must never appear in .vwgt ZIP');
  assert.ok(!kompJson.includes(fakeKey), 'API key must never appear in .vkomp.json export');
  api.clearStoredAiApiKey();
  assert.equal(api.getStoredAiApiKey(), '', 'One-click clear must remove key from localStorage');
  console.log('✓ In-studio Claude generator (HTML extraction, request schema, 1-round repair, stop_reason, typed errors, zero key leakage) verified');
}

// 17. Assert shared cross-surface scene bus ($sc(...)$ fallbacks & opt-in scene ripple config)
api.setState(
  { ...golden.canonicalWidget, globals: globalsArr },
  {
    scene: {
      tapAgeSec: null, lastTapMs: 0, tapX: null, tapY: null, tapWidgetId: -1, audioLevel: 0,
      wallPrimaryHex: '', wallSecondaryHex: '', wallTertiaryHex: '', accentHex: '', wallpaperActive: false
    }
  },
  apisArr
);
assert.equal(api.evalTpl('$sc(tap_age)$|$sc(tapped)$|$sc(tap_has_pos)$|$sc(tap_x)$|$sc(tap_x, 50)$|$sc(tap_widget)$|$sc(audio)$|$sc(wp_active)$'), '9999|0|0|--|50|--|0|0');
assert.equal(api.evalTpl('$sc(wall_primary, "#112233")$|$sc(wall_secondary, "#445566")$|$sc(accent, "#778899")$'), '#112233|#445566|#778899');
assert.deepEqual({ ...api.parseSceneConfig('ripple', '#38BDF8', '900') }, { ripple: true, color: '#38BDF8', durationMs: 900 });
assert.deepEqual({ ...api.parseSceneConfig('ripple', '', '100') }, { ripple: true, durationMs: 250 });
assert.deepEqual({ ...api.parseSceneConfig('ripple', '', '9000') }, { ripple: true, durationMs: 2000 });
assert.equal(api.parseSceneConfig('none'), null);
const sceneValidDoc = api.validateImportedDoc({
  ...golden.canonicalWidgetV2,
  scene: { ripple: true, color: '$gv(accent)$', durationMs: 5000 }
});
assert.deepEqual({ ...sceneValidDoc.scene }, { ripple: true, color: '$gv(accent)$', durationMs: 2000 });
const sceneOffDoc = api.validateImportedDoc({
  ...golden.canonicalWidgetV2,
  scene: { ripple: false }
});
assert.equal(sceneOffDoc.scene, undefined);
console.log('✓ Shared scene formulas ($sc(...)$ fallbacks) and opt-in ripple scene config verified');

// 18. Assert built-in live GPU shader layers (registry, HTML hook parser, formula color splitting, budget cap, preset & golden parity)
assert.deepEqual(Array.from(api.BUILTIN_SHADER_NAMES), ['aurora', 'liquid-metal', 'mesh-gradient', 'glass', 'grain', 'ripple']);
for (const shName of api.BUILTIN_SHADER_NAMES) {
  assert.equal(api.isKnownShaderName(shName), true);
  assert.ok(api.SHADER_GLSL_BODIES[shName].includes('vec4 shade(vec2 fragCoord)'), `Missing shade() in ${shName}`);
  assert.ok(!api.SHADER_GLSL_BODIES[shName].includes('#version'), `Disallowed #version in ${shName}`);
  assert.ok(!api.SHADER_GLSL_BODIES[shName].includes('gl_FragCoord'), `Disallowed gl_FragCoord in ${shName}`);
}
assert.equal(api.normalizeShaderName('  Liquid_Metal '), 'liquid-metal');
assert.equal(api.isKnownShaderName('custom-evil'), false);

// Formula-aware comma splitting preserves $if(a, b, c)$ commas
const splitCols = api.splitShaderColors('#06101F, $if(bi(level)<20, "#EF4444", "#10B981")$, var(--accent), #818CF8, #IGNORED');
assert.equal(splitCols.length, 4);
assert.equal(splitCols[1], '$if(bi(level)<20, "#EF4444", "#10B981")$');
assert.equal(splitCols[2], 'var(--accent)');

const shWarnings = [];
const parsedShader = api.parseShaderAttrs({
  shader: 'aurora',
  colors: '#06101F, var(--accent), $if(bi(level)<20, "#EF4444", "#38BDF8")$',
  speed: '$if(mi(state)=\'PLAYING\', 1.5, 0.85)$',
  intensity: '1.1',
  scale: '1.2'
}, m => shWarnings.push(m));
assert.equal(shWarnings.length, 0);
assert.equal(parsedShader.shader, 'aurora');
assert.equal(parsedShader.colors[1], '$gv(accent)$');
assert.equal(parsedShader.colors[2], '$if(bi(level)<20, "#EF4444", "#38BDF8")$');
assert.equal(parsedShader.speed, "$if(mi(state)='PLAYING', 1.5, 0.85)$");

// Unknown shader name is skipped with warning
const unknownRes = api.parseShaderAttrs({ shader: 'plasma-void' }, m => shWarnings.push(m));
assert.equal(unknownRes, null);
assert.ok(shWarnings.some(w => w.includes('Unknown shader "plasma-void"')));

// Parameter clamping matches Android bounds
assert.equal(api.clampShaderParam(99, 0, 4, 1), 4);
assert.equal(api.clampShaderParam(-2, 0, 4, 1), 0);
assert.equal(api.clampShaderParam(0.05, 0.25, 4, 1), 0.25);
assert.equal(api.clampShaderParam('bad', 0, 2, 1), 1);

// Golden shader wallpaper validates cleanly & triggers live shader detection
assert.equal(api.VWGT2_LIMITS.maxShaders, 2);
const shDoc = api.validateImportedDoc(structuredClone(golden.canonicalShaderWallpaper));
assert.equal(shDoc.root.children.length, 2);
assert.equal(shDoc.root.children[0].shader, 'aurora');
assert.equal(shDoc.root.children[1].shader, 'glass');
assert.equal(api.docHasLiveShader(shDoc.root), true);
assert.equal(api.docHasLiveMotion(shDoc.root), true);

// >2 shader layers rejected by budget guard
assert.throws(() => api.validateImportedDoc({
  format: 'vwgt', v: 2, id: 'too_many_shaders', name: 'Too Many Shaders',
  root: {
    id: 'root', type: 'overlap', children: [
      { id: 's1', type: 'shader', shader: 'aurora' },
      { id: 's2', type: 'shader', shader: 'glass' },
      { id: 's3', type: 'shader', shader: 'grain' }
    ]
  }
}), /2 GPU shader layer limit/);

// Built-in wallpaper preset showcasing live shaders exists in Studio PRESETS
const shaderPreset = api.PRESETS.find(p => p.id === 'aurora_veil_wallpaper');
assert.ok(shaderPreset, 'Expected aurora_veil_wallpaper preset in Studio PRESETS');
assert.ok(shaderPreset.html.includes('data-shader="aurora"'));
assert.ok(shaderPreset.html.includes('data-shader="glass"'));
console.log('✓ Live GPU shader layers (6 built-in shaders, formula color parsing, unknown warning, 2-shader cap, preset & golden parity) verified');

// 19. Assert HTML/CSS parity Layer 1 (native gaps: bg-size/pos/repeat, outline, text-overflow/line-clamp/white-space, text-decoration, conic angle)
const plain = (v) => JSON.parse(JSON.stringify(v));
assert.deepEqual(plain(api.parseCssBgUrl('url("https://example.com/a.png")')), { url: 'https://example.com/a.png', isHttpInsecure: false });
assert.deepEqual(plain(api.parseCssBgUrl('url(http://insecure.example/a.png)')), { url: 'http://insecure.example/a.png', isHttpInsecure: true });
assert.equal(api.parseCssBgUrl('linear-gradient(red, blue), url("a.png")'), null);
assert.deepEqual(plain(api.parseCssBgPosition('right bottom', '', '', 200, 100)), { posX: 1, posY: 1 });
assert.deepEqual(plain(api.parseCssBgPosition('25% 75%', '', '', 200, 100)), { posX: 0.25, posY: 0.75 });
assert.deepEqual(plain(api.parseCssBgPosition('50px 25px', '', '', 200, 100)), { posX: 0.25, posY: 0.25 });
assert.deepEqual(plain(api.parseCssBgSize('cover', 200, 100)), { scale: 'cover', tileW: 0, tileH: 0 });
assert.deepEqual(plain(api.parseCssBgSize('contain', 200, 100)), { scale: 'contain', tileW: 0, tileH: 0 });
assert.deepEqual(plain(api.parseCssBgSize('100% 100%', 200, 100)), { scale: 'fill', tileW: 0, tileH: 0 });
assert.deepEqual(plain(api.parseCssBgSize('32px 16px', 200, 100)), { scale: 'none', tileW: 32, tileH: 16 });
assert.equal(api.parseCssBgRepeat('repeat no-repeat'), 'repeat-x');
assert.equal(api.parseCssBgRepeat('no-repeat repeat'), 'repeat-y');
assert.equal(api.parseCssBgRepeat('repeat'), 'repeat');
assert.equal(api.parseCssBgRepeat('no-repeat'), 'no-repeat');

const ol = api.parseCssOutline({ outlineStyle: 'dashed', outlineWidth: '2px', outlineColor: 'rgb(37, 99, 235)', outlineOffset: '4px' });
assert.deepEqual(plain(ol), { outline: { w: 2, color: '#2563EB', dash: 4, gap: 3 }, outlineOffset: 4 });
assert.equal(api.parseCssOutline({ outlineStyle: 'none', outlineWidth: '2px', outlineColor: 'rgb(0,0,0)', outlineOffset: '0px' }), null);

const dec = api.parseCssTextDecoration({ textDecorationLine: 'underline line-through', textDecorationColor: 'rgb(220, 38, 38)', textDecorationStyle: 'wavy', textDecorationThickness: '1.5px', color: 'rgb(20, 23, 29)' });
assert.deepEqual(plain(dec), { line: 'underline line-through', color: '#DC2626', style: 'wavy', w: 1.5 });
assert.equal(api.parseCssWhiteSpace('pre-wrap'), 'pre-wrap');
assert.equal(api.parseCssWhiteSpace('break-spaces'), 'pre-wrap');
assert.equal(api.parseCssWhiteSpace('nowrap'), 'nowrap');
assert.equal(api.parseCssLineClamp({ webkitLineClamp: '3' }), 3);

// Conic-gradient starts at 12 o'clock (-90deg = 270deg in 3-o'clock sweep coords)
const conicGrad = api.parseCssGradient('conic-gradient(from 0deg, #2563EB, #EA580C)');
assert.equal(conicGrad.mode, 'sweep');
assert.equal(conicGrad.angle, 270);

// Pure text wrapping, line clamping, white-space, and ellipsis
const monoMeasure = (s) => String(s).length * 8;
assert.deepEqual(
  Array.from(api.wrapAndClampCanvasLines('Hello world this is long', 80, 1, 'nowrap', true, monoMeasure)),
  ['Hello wor\u2026']
);
assert.deepEqual(
  Array.from(api.wrapAndClampCanvasLines('  keep   spaces\nline2', 200, 3, 'pre', true, monoMeasure)),
  ['  keep   spaces', 'line2']
);
assert.deepEqual(
  Array.from(api.wrapAndClampCanvasLines('alpha beta gamma delta epsilon', 88, 2, 'normal', true, monoMeasure)),
  ['alpha beta', 'gamma delt\u2026']
);
assert.deepEqual(
  Array.from(api.wrapAndClampCanvasLines('alpha beta gamma delta epsilon', 88, 2, 'normal', false, monoMeasure)),
  ['alpha beta', 'gamma delta']
);

// Canonical HTML parity widget validates cleanly
const parityDoc = api.validateImportedDoc(golden.canonicalHtmlParityWidget);
assert.equal(parityDoc.root.children.length, 3);
assert.equal(parityDoc.root.children[0].outlineOffset, 4);
assert.equal(parityDoc.root.children[1].ws, 'pre-wrap');
assert.equal(parityDoc.root.children[2].repeat, 'repeat-x');

// 17. Assert @keyframes mapping onto native loop/loop_return complex animations
const kfMap = api.parseCssKeyframes(`
  @keyframes pulse {
    0%, 100% { opacity: 0.4; transform: scale(0.95) translateY(0px); }
    50% { opacity: 1; transform: scale(1.05) translateY(-6px) rotate(12deg); }
  }
`);
assert.ok(kfMap.has('pulse'));
assert.equal(kfMap.get('pulse').stops.length, 3);
const kfWarns = [];
const mappedWpAnims = api.mapCssAnimationsToSpecs({
  animationName: 'pulse', animationDuration: '2s', animationDelay: '100ms',
  animationIterationCount: 'infinite', animationDirection: 'alternate', animationTimingFunction: 'ease'
}, kfMap, 'wallpaper', (m) => kfWarns.push(m));
assert.equal(mappedWpAnims.length, 1);
assert.equal(mappedWpAnims[0].trigger, 'loop_return');
assert.equal(mappedWpAnims[0].action, 'complex');
assert.equal(mappedWpAnims[0].dur, 2000);
assert.equal(mappedWpAnims[0].delay, 100);
assert.equal(kfWarns.length, 0, 'Wallpaper @keyframes with opacity/transform should map cleanly without warnings');

const widgetKfWarns = [];
const mappedWidgetAnims = api.mapCssAnimationsToSpecs({
  animationName: 'pulse', animationDuration: '1.5s', animationDelay: '0s',
  animationIterationCount: 'infinite', animationDirection: 'normal', animationTimingFunction: 'linear'
}, kfMap, 'widget', (m) => widgetKfWarns.push(m));
assert.equal(mappedWidgetAnims[0].trigger, 'loop');
assert.equal(mappedWidgetAnims[0].ease, 'straight');
assert.ok(widgetKfWarns.some(w => w.includes('static frame')), 'Widget @keyframes should note static home-screen rendering');

// 18. Assert Layer 2 baking eligibility, live-content exclusion, and density budget
const fakeSvgWithFilter = { tagName: 'SVG', querySelector: (sel) => sel.includes('filter') ? {} : null };
assert.ok(api.detectBakeReason(fakeSvgWithFilter, {}, 48, 48).includes('SVG'));
assert.equal(api.detectBakeReason({ tagName: 'CANVAS' }, {}, 100, 100), 'canvas element');
assert.ok(api.detectBakeReason({ tagName: 'DIV' }, { maskImage: 'linear-gradient(black, transparent)' }, 100, 100).includes('mask-image'));
assert.ok(api.detectBakeReason({ tagName: 'DIV' }, { filter: 'blur(4px) hue-rotate(45deg)' }, 100, 100).includes('filter'));
assert.ok(api.detectBakeReason({ tagName: 'DIV' }, { backgroundImage: 'repeating-linear-gradient(45deg, red, blue 10px)' }, 100, 100).includes('repeating'));
assert.equal(api.detectBakeReason({ tagName: 'DIV' }, { backgroundImage: 'linear-gradient(90deg, #fff, #000)', backgroundSize: 'auto', filter: 'none', maskImage: 'none', clipPath: 'none', transform: 'none', mixBlendMode: 'normal', writingMode: 'horizontal-tb' }, 100, 100), null);
// Live content must NEVER be baked
assert.equal(api.hasLiveContent({ nodeType: 1, tagName: 'DIV', hasAttribute: (a) => a === 'data-touch', getAttribute: () => null, textContent: 'Tap' }).live, true);
assert.equal(api.hasLiveContent({ nodeType: 1, tagName: 'DIV', hasAttribute: () => false, getAttribute: () => null, textContent: '$bi(level)$%' }).live, true);
assert.equal(api.hasLiveContent({ nodeType: 1, tagName: 'DIV', hasAttribute: () => false, getAttribute: () => null, textContent: 'Static Badge' }).live, false);
assert.equal(api.selectBakeDensity(80, 80, 100 * 1024), 2);
assert.equal(api.selectBakeDensity(300, 350, 100 * 1024), 1);

// 19. Assert Layer 3 plain-English unsupported diagnostics & no-silent-drop CSS property audit
const notices = api.inspectUnsupportedInput(
  '<script>alert(1)</script><div onclick="go()"><video></video><input type="text"><img src="http://bad.test/a.png"></div>',
  '@import url("x.css"); .a:hover { color: red; } .b { transition: opacity 0.3s; } @media (max-width: 200px) { .a { display: none; } }',
  'widget'
);
assert.ok(notices.some(n => n.includes('<script>')), 'Expected <script> warning');
assert.ok(notices.some(n => n.includes('onclick')), 'Expected event handler warning');
assert.ok(notices.some(n => n.includes('<video>')), 'Expected <video> warning');
assert.ok(notices.some(n => n.includes('Text inputs')), 'Expected text input warning');
assert.ok(notices.some(n => n.includes(':hover')), 'Expected :hover warning');
assert.ok(notices.some(n => n.includes('transitions')), 'Expected transition warning');
assert.ok(notices.some(n => n.includes('@import')), 'Expected @import warning');
assert.ok(notices.some(n => n.includes('@media')), 'Expected @media warning');
assert.ok(notices.some(n => n.includes('http://')), 'Expected insecure http:// warning');

const authored = api.extractAuthoredCssProperties('.box { aspect-ratio: 16/9; outline: 2px solid red; text-indent: 12px; column-count: 2; }', '<div style="word-spacing: 4px; background-size: cover;"></div>');
assert.ok(authored.has('aspect-ratio') && api.HANDLED_CSS_PROPS.has('aspect-ratio'), 'aspect-ratio must be handled with zero warning');
assert.ok(authored.has('outline') && api.HANDLED_CSS_PROPS.has('outline'), 'outline must be handled with zero warning');
assert.ok(authored.has('background-size') && api.HANDLED_CSS_PROPS.has('background-size'), 'background-size must be handled with zero warning');
const dropped = new Set();
for (const p of authored) if (!api.HANDLED_CSS_PROPS.has(p)) dropped.add(p);
assert.deepEqual([...dropped].sort(), ['column-count', 'text-indent', 'word-spacing']);
const computedDropped = new Set();
api.auditUnsupportedComputedStyles({ tagName: 'DIV' }, { backgroundBlendMode: 'multiply', textIndent: '8px', wordSpacing: '0px', textAlign: 'justify' }, false, computedDropped);
assert.ok(computedDropped.has('background-blend-mode') && computedDropped.has('text-indent') && computedDropped.has('text-align: justify'));
console.log('✓ HTML/CSS parity Layer 1 (native gaps), Layer 2 (baking rules), Layer 3 (diagnostics & no-silent-drop audit), and @keyframes verified');

// 20. Assert tap-driven pagers (manual mode, fade/slide/flip transitions, pager touch actions, preview switching)
assert.equal(api.parsePagerInterval('manual', null), 0);
assert.equal(api.parsePagerInterval('0', null), 0);
assert.equal(api.parsePagerInterval('true', '0'), 0);
assert.equal(api.parsePagerInterval('true', 'manual'), 0);
assert.equal(api.parsePagerInterval(null, 0), 0);
assert.equal(api.parsePagerTransition('fade'), 'fade');
assert.equal(api.parsePagerTransition('slide'), 'slide');
assert.equal(api.parsePagerTransition('flip'), 'flip');
assert.equal(api.parsePagerTransition('unknown'), 'fade');

const pNext = api.parseDataTouch('pager:next|haptic');
assert.equal(pNext.type, 'pager');
assert.equal(pNext.target, 'next');
assert.equal(pNext.arg, '');
assert.equal(pNext.haptic, true);
const pPrevSlot = api.parseDataTouch('pager:prev:1');
assert.equal(pPrevSlot.type, 'pager');
assert.equal(pPrevSlot.target, 'prev');
assert.equal(pPrevSlot.arg, '1');
const pJump = api.parseDataTouch('pager:2:deck');
assert.equal(pJump.type, 'pager');
assert.equal(pJump.target, '2');
assert.equal(pJump.arg, 'deck');
const pAlias = api.parseDataTouch('pager_next:1');
assert.equal(pAlias.type, 'pager');
assert.equal(pAlias.target, 'next');
assert.equal(pAlias.arg, '1');

const validPagerDoc = api.validateImportedDoc(golden.canonicalPagerWidget);
assert.equal(validPagerDoc.root.children[0].interval, 0, 'Manual pager must preserve interval=0');
assert.equal(validPagerDoc.root.children[0].transition, 'flip');
assert.equal(validPagerDoc.root.children[1].interval, 5000);
assert.equal(validPagerDoc.root.children[1].transition, 'slide');
assert.equal(api.docHasLiveMotion({ id: 'root', type: 'overlap', children: [validPagerDoc.root.children[0]] }), false, 'Idle manual pager should not report continuous live motion');
assert.equal(api.docHasLiveMotion(validPagerDoc.root), true, 'Auto-advancing pager should report live motion');

api.setState(validPagerDoc, {}, apisArr);
delete api.simPagerPages[0];
delete api.simPagerPages[1];
const flipMsg1 = api.execSingleTap({ type: 'pager', target: 'next', arg: '' }, 0);
assert.ok(flipMsg1.includes('Page 2/2'), `Expected Page 2/2, got: ${flipMsg1}`);
assert.equal(api.simPagerPages[0].page, 1);
const flipMsg2 = api.execSingleTap({ type: 'pager', target: 'next', arg: '' }, 0);
assert.ok(flipMsg2.includes('Page 1/2'), `Expected wrap to Page 1/2, got: ${flipMsg2}`);
assert.equal(api.simPagerPages[0].page, 0);
const jumpMsg = api.execSingleTap({ type: 'pager', target: '2', arg: '1' }, 0);
assert.ok(jumpMsg.includes('Page 3/3'), `Expected Page 3/3 on slot 1, got: ${jumpMsg}`);
assert.equal(api.simPagerPages[1].page, 2);
const prevMsg = api.execSingleTap({ type: 'pager', target: 'prev', arg: 'Ticker' }, 0);
assert.ok(prevMsg.includes('Page 2/3'), `Expected Page 2/3 by pager name, got: ${prevMsg}`);
assert.equal(api.simPagerPages[1].page, 1);
console.log('✓ Tap-driven pagers (manual interval=0, fade/slide/flip transitions, pager touch actions & preview switching) verified');

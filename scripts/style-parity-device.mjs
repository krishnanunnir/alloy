// Icon-style parity and timing on a device: Android's StyleIconPainter vs software Chrome drawing renderStyledIcon.
// Needs a debug build installed and ANDROID_SERIAL set to a disposable emulator. Inputs stay local (adb push/pull).
// usage: ANDROID_SERIAL=emulator-5556 node --experimental-strip-types scripts/style-parity-device.mjs <spec.json>... [--quick] [--png dir]
import { spawn, execFileSync } from 'node:child_process';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { renderStyledIcon, parseIconStyle } from '../src/engine/icon-style.ts';

const PKG = 'dev.vulcanlauncher.alloy';
const args = process.argv.slice(2), quick = args.includes('--quick');
const pngDir = args.includes('--png') ? args[args.indexOf('--png') + 1] : null;
const files = args.filter((a, i) => a.endsWith('.json') && args[i - 1] !== '--png');
if (!process.env.ANDROID_SERIAL || !files.length) throw new Error('Set ANDROID_SERIAL and pass spec files');
const GLYPHS = JSON.parse(fs.readFileSync('app/src/main/assets/icons/glyphs.json', 'utf8'));
const GL = quick ? ['calendar', 'whatsapp', 'h_and_m'] : ['_10', '_0h_h1', 'androtainer', 'h_and_m', 'hay_day', '_360', 'calendar', 'generic_camera', 'whatsapp', 'spotify'];
const ACC = quick ? ['#3a7bd5', '#e63946', '#f2f2f2'] : ['#3a7bd5', '#e63946', '#f5c518', '#ffffff', '#b9b9b9', '#000000', '#808080', '#1db954'];
const THEMES = quick ? [[24, 2]] : [[24, 2], [0, .5], [50, 4]];
const SIZES = [48, 108, 192, 216, 432];
const styles = Object.fromEntries(files.map(f => [path.basename(f, '.json'), JSON.parse(fs.readFileSync(f, 'utf8'))]));
const cases = [];
for (const s of Object.keys(styles)) for (const g of GL) for (const a of ACC) for (const [r, w] of THEMES) for (const n of SIZES) cases.push([s, g, a, r, w, n]);
const timingIds = Object.keys(GLYPHS).filter((_, i) => i % 97 === 0).slice(0, 100);
const job = { glyphs: Object.fromEntries(GL.map(g => [g, GLYPHS[g]])), styles, cases, timing: { glyphs: timingIds, px: 147 } };

const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'alloy-parity-'));
const adb = (...a) => execFileSync('adb', a, { encoding: 'utf8', maxBuffer: 1 << 26 });
const jobPath = path.join(tmp, 'job.json');
fs.writeFileSync(jobPath, JSON.stringify(job));
// Bring the debug app to the foreground so its worker thread isn't frozen in background, and write into app-private files via run-as.
adb('shell', 'am', 'start', '-W', '-n', `${PKG}/.ui.MainActivity`);
adb('push', jobPath, '/data/local/tmp/alloy-parity-job.json');
adb('shell', `run-as ${PKG} sh -c 'mkdir -p files/parity && rm -rf files/parity/out && cp /data/local/tmp/alloy-parity-job.json files/parity/job.json'`);
adb('shell', 'rm', '-f', '/data/local/tmp/alloy-parity-job.json');
adb('shell', 'am', 'broadcast', '-f', '0x00000020', '-n', `${PKG}/.debug.StyleParityReceiver`);
for (let i = 0; ; i++) {
  if (adb('shell', `run-as ${PKG} sh -c 'test -f files/parity/out/done.json && echo ok || true'`).trim() === 'ok') break;
  if (i > 1200) throw new Error('device harness timed out');
  await new Promise(r => setTimeout(r, 500));
}
const tarBuf = execFileSync('adb', ['exec-out', `run-as ${PKG} tar -cf - -C files/parity out`], { maxBuffer: 1 << 28 });
const tarPath = path.join(tmp, 'out.tar');
fs.writeFileSync(tarPath, tarBuf);
execFileSync('tar', ['-xf', tarPath, '-C', tmp]);
const report = JSON.parse(fs.readFileSync(path.join(tmp, 'out/done.json'), 'utf8'));
if (report.error) throw new Error(report.error);

// Software Chrome over CDP: SVG -> straight RGBA at an explicit n x n viewport.
const CHROME = process.env.CHROME || path.join(os.homedir(), '.t3/tools/chrome-headless-shell/mac-arm64/158.0.8127.88/chrome-headless-shell');
const proc = spawn(CHROME, ['--headless', '--disable-gpu', '--no-first-run', '--no-proxy-server', '--host-resolver-rules=MAP * ~NOTFOUND',
  '--force-device-scale-factor=1', '--remote-debugging-port=0', '--user-data-dir=' + path.join(tmp, 'chrome'), 'about:blank'], { stdio: ['ignore', 'ignore', 'pipe'] });
const wsUrl = await new Promise((res, rej) => { let b = ''; proc.stderr.on('data', d => { b += d; const m = /DevTools listening on (ws:\S+)/.exec(b); if (m) res(m[1]); }); proc.on('exit', () => rej(new Error(b))); });
const { waitForPageTarget } = await import('./headless-page.mjs');
const ws = new WebSocket((await waitForPageTarget(wsUrl)).webSocketDebuggerUrl);
await new Promise(r => ws.addEventListener('open', r, { once: true }));
let id = 0; const pending = new Map();
ws.addEventListener('message', ev => { const m = JSON.parse(ev.data); pending.get(m.id)?.(m); pending.delete(m.id); });
const evaluate = expr => new Promise(r => { const i = ++id; pending.set(i, r); ws.send(JSON.stringify({ id: i, method: 'Runtime.evaluate', params: { expression: expr, awaitPromise: true, returnByValue: true } })); })
  .then(m => { if (m.result?.exceptionDetails) throw new Error(JSON.stringify(m.result.exceptionDetails)); return m.result.result.value; });
await evaluate(`window.__draw = async (svg, n, png) => {
  const img = new Image(n, n); img.src = 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(svg); await img.decode();
  const c = document.createElement('canvas'); c.width = n; c.height = n; const x = c.getContext('2d', { willReadFrequently: true });
  x.drawImage(img, 0, 0, n, n); if (png) return c.toDataURL('image/png');
  const d = x.getImageData(0, 0, n, n).data; let s = ''; for (let i = 0; i < d.length; i += 0x8000) s += String.fromCharCode.apply(null, d.subarray(i, i + 0x8000)); return btoa(s); }; 1`);
const sized = (svg, n) => svg.replace(/<svg([^>]*?) width="[^"]*" height="[^"]*"/, `<svg$1 width="${n}" height="${n}"`);
const raster = async (svg, n) => Buffer.from(await evaluate(`__draw(${JSON.stringify(sized(svg, n))}, ${n}, false)`), 'base64');
const premul = d => { const o = new Uint8Array(d.length); for (let i = 0; i < d.length; i += 4) { for (let c = 0; c < 3; c++) o[i + c] = Math.round(d[i + c] * d[i + 3] / 255); o[i + 3] = d[i + 3]; } return o; };
// Android PNGs decoded by Chrome too, so both sides go through the same unpremultiply.
const decode = async (file, n) => Buffer.from(await evaluate(`(async () => { const img = new Image(); img.src = 'data:image/png;base64,${fs.readFileSync(file).toString('base64')}'; await img.decode();
  const c = document.createElement('canvas'); c.width = ${n}; c.height = ${n}; const x = c.getContext('2d', { willReadFrequently: true }); x.drawImage(img, 0, 0);
  const d = x.getImageData(0, 0, ${n}, ${n}).data; let s = ''; for (let i = 0; i < d.length; i += 0x8000) s += String.fromCharCode.apply(null, d.subarray(i, i + 0x8000)); return btoa(s); })()`), 'base64');

const out = {};
if (pngDir) fs.mkdirSync(pngDir, { recursive: true });
for (let k = 0; k < cases.length; k++) {
  const [s, g, accent, radius, weight, size] = cases[k];
  // The web rasterises at min(size, 216) and resizes once above it, like the app.
  const n = Math.min(size, 216);
  let web = await raster(renderStyledIcon(GLYPHS[g], parseIconStyle(styles[s]), { accent, radius, weight }), n);
  if (size > n) {
    const scaled = await evaluate(`(async () => { const img = new Image(); img.src = 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(${JSON.stringify(sized(renderStyledIcon(GLYPHS[g], parseIconStyle(styles[s]), { accent, radius, weight }), n))}); await img.decode();
      const a = document.createElement('canvas'); a.width = a.height = ${n}; a.getContext('2d').drawImage(img, 0, 0, ${n}, ${n});
      const c = document.createElement('canvas'); c.width = c.height = ${size}; const x = c.getContext('2d', { willReadFrequently: true }); x.imageSmoothingQuality = 'low'; x.drawImage(a, 0, 0, ${size}, ${size});
      const d = x.getImageData(0, 0, ${size}, ${size}).data; let s = ''; for (let i = 0; i < d.length; i += 0x8000) s += String.fromCharCode.apply(null, d.subarray(i, i + 0x8000)); return btoa(s); })()`);
    web = Buffer.from(scaled, 'base64');
  }
  const A = premul(web), B = premul(await decode(path.join(tmp, 'out', k + '.png'), size));
  let sum = 0, max = 0, over16 = 0;
  for (let i = 0; i < A.length; i += 4) { let px = 0; for (let c = 0; c < 4; c++) { const e = Math.abs(A[i + c] - B[i + c]); sum += e; px = Math.max(px, e); } max = Math.max(max, px); if (px > 16) over16++; }
  const o = ((out[s] ??= {})[size] ??= { mean: 0, over16: 0, max: 0, n: 0, worst: '' });
  o.mean += sum / A.length; o.over16 += over16 / (A.length / 4); o.n++;
  if (max > o.max) { o.max = max; o.worst = `${g} ${accent} r${radius} w${weight}`; }
  if (pngDir && size === 216 && accent === ACC[0] && radius === THEMES[0][0]) fs.copyFileSync(path.join(tmp, 'out', k + '.png'), path.join(pngDir, `${s}-${g}-android.png`));
  if (pngDir && size === 216 && accent === ACC[0] && radius === THEMES[0][0]) fs.writeFileSync(path.join(pngDir, `${s}-${g}-web.png`), Buffer.from((await evaluate(`__draw(${JSON.stringify(sized(renderStyledIcon(GLYPHS[g], parseIconStyle(styles[s]), { accent, radius, weight }), 216))}, 216, true)`)).slice(22), 'base64'));
}
for (const s of Object.values(out)) for (const o of Object.values(s)) { o.mean = +(o.mean / o.n).toFixed(3); o.over16 = +(100 * o.over16 / o.n).toFixed(3) + '%'; }
console.log(JSON.stringify({ parity: out, timing: report.timing }, null, 1));
ws.close(); proc.kill();
fs.rmSync(tmp, { recursive: true, force: true });

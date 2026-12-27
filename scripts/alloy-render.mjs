#!/usr/bin/env node
/**
 * alloy-render — Zero-dependency CLI that compiles HTML/CSS (or widget JSON / Studio presets)
 * through Alloy Studio's exact vwgt-2 compiler & native canvas renderer and outputs PNG(s).
 *
 * Uses local headless Brave/Chrome/Chromium over CDP with Node's built-in WebSocket.
 */
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import http from 'node:http';
import { spawn } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import { waitForPageTarget } from './headless-page.mjs';

const SCRIPT_PATH = fs.realpathSync(fileURLToPath(import.meta.url));
const REPO_ROOT = path.resolve(path.dirname(SCRIPT_PATH), '..');
const DEFAULT_STUDIO = path.join(REPO_ROOT, 'dist', 'studio.html');

const SIZE_SHORTHANDS = {
  '1x1': [84, 84],
  '2x2': [168, 168],
  '4x1': [336, 84],
  '4x2': [336, 168],
  '4x4': [336, 320],
  '5x2': [420, 168],
  'wallpaper': [360, 780],
  'klwp': [360, 780],
};

function printHelp() {
  console.log(`alloy-render — Compile HTML/CSS widgets via Alloy Studio (vwgt-2) to PNG

Usage:
  alloy-render <input.html|input.json|-> [options]
  alloy-render --preset <id|name> [options]
  alloy-render --list-presets

Inputs:
  <input>                  .html/.htm file (extracts <style> + markup), .json (source or vwgt-2),
                           or "-" to read from stdin.
  --css <file.css>         Optional stylesheet appended to any inline <style>.
  --preset <id|name>       Render a built-in preset from web/studio.html.
  --list-presets           List all built-in Studio presets and exit.

Rendering options:
  -o, --out <file.png>     Output PNG path (default: <input-basename>.png or alloy.png).
  --out-dir <dir>          Directory for per-time PNGs when using --times.
  --grid <file.png>        Composite a labeled light-theme contact sheet for --times.
  --size <WxH|grid>        Widget size in dp (e.g. 336x320, or 2x2|4x1|4x2|4x4|5x2).
                           Also reads <meta name="alloy-size" content="336x320"> or /* @size: 336x320 */.
  --scale <n>              Pixel scale factor (default: 2).
  --time <HH:MM[:SS]|ISO>  Mock local clock time (e.g. 17:05, 17:05:42 or 2026-06-21T17:05).
  --times <t1,t2,...>      Comma-separated mock times (same formats) rendered in one browser launch.
  --sim <json>             JSON object deep-merged into Studio simulator telemetry.
  --globals <json>         JSON object of widget global overrides (e.g. '{"seal":"#2563EB"}').
  --bg <color>             Backdrop fill behind widget (default: transparent; e.g. #F4F6F9).
  --pad <dp>               Padding around widget in dp (default: 0, or 18 when --bg is set).

Exports & utilities:
  --export-json <file>     Save compiled vwgt-2 JSON (secret-stripped export).
  --export-vwgt <file>     Save compiled .vwgt ZIP archive.
  --open                   Open the output image in Preview after rendering.
  --json                   Print machine-readable JSON result to stdout.
  --browser <path>         Path to Brave/Chrome/Chromium binary (or set ALLOY_BROWSER).
  --studio <path>          Path to web/studio.html (default: repo web/studio.html).
  -h, --help               Show this help.

Examples:
  alloy-render widget.html -o preview.png --size 336x320
  alloy-render widget.html --times 06:15,12:30,17:05,22:04 --grid review.png --open
  alloy-render --preset living_woodblock --time 17:05 --bg "#F4F6F9" -o sunset.png
  alloy-render .local/fable-widget.json --export-vwgt woodblock.vwgt -o woodblock.png`);
}

function parseSize(raw) {
  if (!raw) return null;
  const key = String(raw).trim().toLowerCase();
  if (SIZE_SHORTHANDS[key]) return { w: SIZE_SHORTHANDS[key][0], h: SIZE_SHORTHANDS[key][1] };
  const m = key.match(/^(\d+)\s*[x×,]\s*(\d+)$/);
  if (!m) throw new Error(`Invalid --size "${raw}" (expected WxH like 336x320 or 2x2|4x1|4x2|4x4|5x2)`);
  return { w: parseInt(m[1], 10), h: parseInt(m[2], 10) };
}

function parseArgs(argv) {
  const opts = {
    input: null,
    cssFile: null,
    preset: null,
    listPresets: false,
    out: null,
    outDir: null,
    grid: null,
    size: null,
    scale: 2,
    times: [],
    scrolls: [],
    gyro: null,
    sim: null,
    globals: null,
    bg: null,
    pad: null,
    exportJson: null,
    exportVwgt: null,
    open: false,
    jsonOut: false,
    browser: process.env.ALLOY_BROWSER || null,
    studio: DEFAULT_STUDIO,
  };

  const nextVal = (i, flag) => {
    if (i + 1 >= argv.length) throw new Error(`Missing value for ${flag}`);
    return argv[i + 1];
  };

  for (let i = 0; i < argv.length; i++) {
    const a = argv[i];
    if (a === '-h' || a === '--help') { printHelp(); process.exit(0); }
    else if (a === '--list-presets') opts.listPresets = true;
    else if (a === '--open') opts.open = true;
    else if (a === '--json') opts.jsonOut = true;
    else if (a === '-o' || a === '--out') opts.out = nextVal(i++, a);
    else if (a === '--out-dir') opts.outDir = nextVal(i++, a);
    else if (a === '--grid') opts.grid = nextVal(i++, a);
    else if (a === '--css') opts.cssFile = nextVal(i++, a);
    else if (a === '--preset') opts.preset = nextVal(i++, a);
    else if (a === '--size') opts.size = parseSize(nextVal(i++, a));
    else if (a === '--scale') {
      opts.scale = Number(nextVal(i++, a));
      if (!Number.isFinite(opts.scale) || opts.scale <= 0 || opts.scale > 8) {
        throw new Error(`Invalid --scale "${opts.scale}" (must be between 0.25 and 8)`);
      }
    }
    else if (a === '--time') opts.times.push(nextVal(i++, a));
    else if (a === '--times') {
      const parts = nextVal(i++, a).split(',').map(s => s.trim()).filter(Boolean);
      opts.times.push(...parts);
    }
    else if (a === '--scroll') opts.scrolls.push(parseFloat(nextVal(i++, a)));
    else if (a === '--scrolls') {
      const parts = nextVal(i++, a).split(',').map(s => parseFloat(s.trim())).filter(Number.isFinite);
      opts.scrolls.push(...parts);
    }
    else if (a === '--gyro') {
      const [gx, gy] = nextVal(i++, a).split(',').map(s => parseFloat(s.trim()));
      opts.gyro = { x: Number.isFinite(gx) ? gx : 0, y: Number.isFinite(gy) ? gy : 0 };
    }
    else if (a === '--sim') opts.sim = JSON.parse(nextVal(i++, a));
    else if (a === '--globals') opts.globals = JSON.parse(nextVal(i++, a));
    else if (a === '--bg') opts.bg = nextVal(i++, a);
    else if (a === '--pad') {
      opts.pad = Number(nextVal(i++, a));
      if (!Number.isFinite(opts.pad) || opts.pad < 0) throw new Error(`Invalid --pad`);
    }
    else if (a === '--export-json') opts.exportJson = nextVal(i++, a);
    else if (a === '--export-vwgt') opts.exportVwgt = nextVal(i++, a);
    else if (a === '--browser') opts.browser = nextVal(i++, a);
    else if (a === '--studio') opts.studio = path.resolve(nextVal(i++, a));
    else if (a.startsWith('-') && a !== '-') throw new Error(`Unknown flag: ${a}`);
    else if (!opts.input) opts.input = a;
    else throw new Error(`Unexpected extra argument: ${a}`);
  }

  return opts;
}

function parseTimeSpec(spec) {
  if (!spec) return null;
  const s = spec.trim();
  const hm = s.match(/^(\d{1,2}):(\d{2})(?::(\d{2}))?$/);
  if (hm) {
    const now = new Date();
    const d = new Date(
      now.getFullYear(),
      now.getMonth(),
      now.getDate(),
      parseInt(hm[1], 10),
      parseInt(hm[2], 10),
      hm[3] ? parseInt(hm[3], 10) : 0,
      0
    );
    return { label: s, ms: d.getTime() };
  }
  const parsed = new Date(s);
  if (Number.isNaN(parsed.getTime())) {
    throw new Error(`Invalid time "${spec}" (use HH:MM, HH:MM:SS, or ISO date-time)`);
  }
  return { label: s, ms: parsed.getTime() };
}

function extractHtmlAndCss(rawText, fallbackName) {
  const styles = [];
  let stripped = rawText.replace(/<style\b[^>]*>([\s\S]*?)<\/style>/gi, (_, css) => {
    styles.push(css.trim());
    return '';
  });

  // Extract optional metadata hints before stripping <head>
  let metaSize = null;
  const metaMatch = rawText.match(/<meta\b[^>]*name=["']alloy-size["'][^>]*content=["']([^"']+)["'][^>]*>/i)
    || rawText.match(/<meta\b[^>]*content=["']([^"']+)["'][^>]*name=["']alloy-size["'][^>]*>/i)
    || rawText.match(/data-alloy-size=["']([^"']+)["']/i)
    || rawText.match(/@size\s*:\s*(\d+\s*[x×,]\s*\d+|\dx\d|wallpaper|klwp)/i);
  if (metaMatch) {
    try { metaSize = parseSize(metaMatch[1]); } catch {}
  }
  const metaKindMatch = rawText.match(/<meta\b[^>]*name=["']alloy-kind["'][^>]*content=["']([^"']+)["'][^>]*>/i)
    || rawText.match(/<meta\b[^>]*content=["']([^"']+)["'][^>]*name=["']alloy-kind["'][^>]*>/i);
  const metaScreensMatch = rawText.match(/<meta\b[^>]*name=["']alloy-screens["'][^>]*content=["']([^"']+)["'][^>]*>/i)
    || rawText.match(/<meta\b[^>]*content=["']([^"']+)["'][^>]*name=["']alloy-screens["'][^>]*>/i);
  const metaDefScreenMatch = rawText.match(/<meta\b[^>]*name=["']alloy-default-screen["'][^>]*content=["']([^"']+)["'][^>]*>/i)
    || rawText.match(/<meta\b[^>]*content=["']([^"']+)["'][^>]*name=["']alloy-default-screen["'][^>]*>/i);
  const metaKind = metaKindMatch ? metaKindMatch[1].trim().toLowerCase() : null;
  const metaScreens = metaScreensMatch ? parseInt(metaScreensMatch[1].trim(), 10) : null;
  const metaDefaultScreen = metaDefScreenMatch ? parseInt(metaDefScreenMatch[1].trim(), 10) : null;

  let title = fallbackName || 'Widget';
  const titleMatch = rawText.match(/<title\b[^>]*>([\s\S]*?)<\/title>/i);
  if (titleMatch && titleMatch[1].trim()) title = titleMatch[1].trim();

  const bodyMatch = stripped.match(/<body\b[^>]*>([\s\S]*?)<\/body>/i);
  if (bodyMatch) {
    stripped = bodyMatch[1];
  } else {
    stripped = stripped
      .replace(/<!doctype[^>]*>/gi, '')
      .replace(/<head\b[^>]*>[\s\S]*?<\/head>/gi, '')
      .replace(/<\/?html\b[^>]*>/gi, '');
  }

  return {
    html: stripped.trim(),
    css: styles.join('\n\n'),
    metaSize,
    metaKind,
    metaScreens,
    metaDefaultScreen,
    name: title,
  };
}

function loadInputPayload(opts) {
  if (opts.preset) {
    return { mode: 'preset', preset: opts.preset };
  }
  if (!opts.input) {
    throw new Error('Provide an input .html/.json file (or "-" for stdin), or use --preset <id>. Run with --help for usage.');
  }

  const raw = opts.input === '-'
    ? fs.readFileSync(0, 'utf8')
    : fs.readFileSync(path.resolve(opts.input), 'utf8');

  const baseName = opts.input === '-' ? 'alloy' : path.basename(opts.input, path.extname(opts.input));
  const extraCss = opts.cssFile ? fs.readFileSync(path.resolve(opts.cssFile), 'utf8') : '';

  const trimmed = raw.trim();
  const isJson = (opts.input !== '-' && opts.input.toLowerCase().endsWith('.json'))
    || (trimmed.startsWith('{') && trimmed.endsWith('}'));

  if (isJson) {
    const parsed = JSON.parse(raw);
    if (parsed.schema === 'vwgt-2' || (parsed.root && typeof parsed.html !== 'string')) {
      return {
        mode: 'vwgt2',
        doc: parsed,
        w: opts.size?.w || parsed.w || 336,
        h: opts.size?.h || parsed.h || 168,
        name: parsed.name || baseName,
        baseName,
      };
    }
    return {
      mode: 'html',
      id: parsed.id || baseName,
      name: parsed.name || baseName,
      w: opts.size?.w || parsed.w || 336,
      h: opts.size?.h || parsed.h || 168,
      kind: parsed.kind || null,
      screens: parsed.screens || null,
      defaultScreen: parsed.defaultScreen || null,
      html: parsed.html || '',
      css: [parsed.css || '', extraCss].filter(Boolean).join('\n\n'),
      baseName,
    };
  }

  const isJsx = opts.input !== '-' && /\.(jsx|tsx)$/i.test(opts.input);
  if (isJsx) {
    return {
      mode: 'jsx',
      id: baseName.toLowerCase().replace(/[^a-z0-9_-]+/g, '_') || 'widget',
      name: baseName,
      w: opts.size?.w || 336,
      h: opts.size?.h || 168,
      jsx: raw,
      css: extraCss,
      baseName,
    };
  }

  const extracted = extractHtmlAndCss(raw, baseName);
  return {
    mode: 'html',
    id: baseName.toLowerCase().replace(/[^a-z0-9_-]+/g, '_') || 'widget',
    name: extracted.name,
    w: opts.size?.w || extracted.metaSize?.w || (extracted.metaKind === 'wallpaper' ? 360 : 336),
    h: opts.size?.h || extracted.metaSize?.h || (extracted.metaKind === 'wallpaper' ? 780 : 168),
    kind: extracted.metaKind || null,
    screens: extracted.metaScreens || null,
    defaultScreen: extracted.metaDefaultScreen || null,
    html: extracted.html,
    css: [extracted.css, extraCss].filter(Boolean).join('\n\n'),
    baseName,
  };
}

function findInCacheDirs(roots, binNames, maxDepth = 4) {
  const queue = roots.filter(r => r && fs.existsSync(r)).map(dir => ({ dir, depth: 0 }));
  while (queue.length > 0) {
    const { dir, depth } = queue.shift();
    let entries;
    try { entries = fs.readdirSync(dir, { withFileTypes: true }); } catch { continue; }
    for (const ent of entries) {
      const full = path.join(dir, ent.name);
      if (ent.isFile() && binNames.includes(ent.name)) {
        try { fs.accessSync(full, fs.constants.X_OK); return full; } catch {}
      } else if (ent.isDirectory() && depth < maxDepth) {
        queue.push({ dir: full, depth: depth + 1 });
      }
    }
  }
  return null;
}

function findBrowser(explicitPath) {
  if (explicitPath) {
    if (!fs.existsSync(explicitPath)) throw new Error(`Browser binary not found: ${explicitPath}`);
    return explicitPath;
  }
  const candidates = process.platform === 'darwin'
    ? [
        '/Applications/Brave Browser.app/Contents/MacOS/Brave Browser',
        '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome',
        '/Applications/Google Chrome Canary.app/Contents/MacOS/Google Chrome Canary',
        '/Applications/Chromium.app/Contents/MacOS/Chromium',
        '/Applications/Microsoft Edge.app/Contents/MacOS/Microsoft Edge',
        '/Applications/Arc.app/Contents/MacOS/Arc',
      ]
    : [
        '/usr/bin/google-chrome',
        '/usr/bin/google-chrome-stable',
        '/usr/bin/chromium',
        '/usr/bin/chromium-browser',
        '/usr/bin/brave-browser',
      ];
  for (const c of candidates) {
    if (fs.existsSync(c)) return c;
  }
  const home = os.homedir();
  const cached = findInCacheDirs(
    [
      path.join(home, '.t3', 'tools', 'chrome-headless-shell'),
      path.join(home, '.cache', 'ms-playwright'),
      path.join(home, '.cache', 'puppeteer'),
      path.join(home, 'Library', 'Caches', 'ms-playwright'),
    ],
    ['chrome-headless-shell', 'chrome', 'chromium', 'Google Chrome for Testing']
  );
  if (cached) return cached;
  throw new Error('No Chromium/Brave/Chrome binary found. Pass --browser <path> or set ALLOY_BROWSER.');
}

function startStaticStudioServer(studioPath) {
  if (!fs.existsSync(studioPath)) {
    throw new Error(`Alloy Studio build not found at ${studioPath}. Run "npm run build" first.`);
  }
  const studioDir = path.dirname(studioPath);
  const studioFile = path.basename(studioPath);
  const MIME = {
    '.html': 'text/html; charset=utf-8',
    '.js': 'text/javascript; charset=utf-8',
    '.mjs': 'text/javascript; charset=utf-8',
    '.css': 'text/css; charset=utf-8',
    '.svg': 'image/svg+xml',
    '.png': 'image/png',
    '.jpg': 'image/jpeg',
    '.ico': 'image/x-icon',
    '.json': 'application/json; charset=utf-8',
  };
  return new Promise((resolve, reject) => {
    const server = http.createServer((req, res) => {
      let reqPath;
      try {
        reqPath = decodeURIComponent((req.url || '/').split('?')[0]);
      } catch {
        res.writeHead(400);
        res.end('Bad request');
        return;
      }
      const rel = (reqPath === '/' || reqPath === '/index.html') ? studioFile : reqPath.replace(/^\/+/, '');
      const full = path.resolve(studioDir, rel);
      // Prefix check must include the path separator: without it, /foo/bar-baz passes startsWith('/foo/bar').
      if ((full !== studioDir && !full.startsWith(studioDir + path.sep)) || !fs.existsSync(full) || fs.statSync(full).isDirectory()) {
        res.writeHead(404);
        res.end('Not found');
        return;
      }
      const ext = path.extname(full).toLowerCase();
      res.writeHead(200, { 'Content-Type': MIME[ext] || 'application/octet-stream', 'Cache-Control': 'no-store' });
      res.end(fs.readFileSync(full));
    });
    server.on('error', reject);
    server.listen(0, '127.0.0.1', () => {
      const addr = server.address();
      resolve({ server, url: `http://127.0.0.1:${addr.port}/` });
    });
  });
}

class CdpClient {
  constructor(ws) {
    this.ws = ws;
    this.nextId = 1;
    this.pending = new Map();
    this.listeners = new Map();
    ws.addEventListener('message', (ev) => {
      const msg = JSON.parse(String(ev.data));
      if (msg.id && this.pending.has(msg.id)) {
        const { resolve, reject } = this.pending.get(msg.id);
        this.pending.delete(msg.id);
        if (msg.error) reject(new Error(`CDP ${msg.error.code}: ${msg.error.message}`));
        else resolve(msg.result);
      } else if (msg.method) {
        const set = this.listeners.get(msg.method);
        if (set) for (const fn of set) fn(msg.params);
      }
    });
    ws.addEventListener('close', () => {
      for (const { reject } of this.pending.values()) reject(new Error('CDP socket closed'));
      this.pending.clear();
    });
  }

  send(method, params = {}) {
    const id = this.nextId++;
    return new Promise((resolve, reject) => {
      this.pending.set(id, { resolve, reject });
      this.ws.send(JSON.stringify({ id, method, params }));
    });
  }

  on(method, fn) {
    if (!this.listeners.has(method)) this.listeners.set(method, new Set());
    this.listeners.get(method).add(fn);
    return () => this.listeners.get(method)?.delete(fn);
  }

  waitForEvent(method, timeoutMs = 15000) {
    return new Promise((resolve, reject) => {
      const timer = setTimeout(() => {
        off();
        reject(new Error(`Timed out waiting for CDP event ${method}`));
      }, timeoutMs);
      const off = this.on(method, (params) => {
        clearTimeout(timer);
        off();
        resolve(params);
      });
    });
  }

  async eval(expression) {
    const res = await this.send('Runtime.evaluate', {
      expression,
      awaitPromise: true,
      returnByValue: true,
    });
    if (res.exceptionDetails) {
      const desc = res.exceptionDetails.exception?.description || res.exceptionDetails.text || 'JS error';
      throw new Error(`Page evaluation failed: ${desc}`);
    }
    return res.result?.value;
  }

  close() {
    try { this.ws.close(); } catch {}
  }
}

async function launchHeadlessBrowser(browserBin) {
  const userDataDir = fs.mkdtempSync(path.join(os.tmpdir(), 'alloy-render-'));
  const proc = spawn(browserBin, [
    '--headless=new',
    '--remote-debugging-port=0',
    `--user-data-dir=${userDataDir}`,
    '--no-first-run',
    '--no-default-browser-check',
    '--disable-background-networking',
    '--disable-component-update',
    '--disable-sync',
    '--disable-extensions',
    '--mute-audio',
    '--window-size=1280,900',
    'about:blank',
  ], { stdio: ['ignore', 'ignore', 'pipe'] });

  const wsUrl = await new Promise((resolve, reject) => {
    let stderrBuf = '';
    const timer = setTimeout(() => reject(new Error(`Timed out waiting for headless browser DevTools.\n${stderrBuf}`)), 15000);
    proc.stderr.on('data', (chunk) => {
      stderrBuf += chunk.toString('utf8');
      const m = stderrBuf.match(/DevTools listening on (ws:\/\/[^\s]+)/);
      if (m) {
        clearTimeout(timer);
        resolve(m[1]);
      }
    });
    proc.on('exit', (code) => {
      clearTimeout(timer);
      reject(new Error(`Browser exited prematurely (code ${code}).\n${stderrBuf}`));
    });
    proc.on('error', (err) => {
      clearTimeout(timer);
      reject(err);
    });
  });

  const pageTarget = await waitForPageTarget(wsUrl).catch(error => {
    proc.kill();
    throw error;
  });
  const ws = new WebSocket(pageTarget.webSocketDebuggerUrl);
  await new Promise((resolve, reject) => {
    ws.addEventListener('open', resolve, { once: true });
    ws.addEventListener('error', (e) => reject(new Error(`WebSocket failed: ${e.message || e}`)), { once: true });
  });

  const cdp = new CdpClient(ws);
  const cleanup = () => {
    cdp.close();
    try { proc.kill('SIGKILL'); } catch {}
    // Chromium helpers may inherit the pipe and outlive the browser.
    proc.stderr.destroy();
    try { fs.rmSync(userDataDir, { recursive: true, force: true }); } catch {}
  };

  return { cdp, cleanup };
}

function sanitizeTimeTag(label) {
  return label.replace(/[^a-zA-Z0-9]+/g, '-').replace(/^-|-$/g, '');
}

function decodeDataUrlPng(dataUrl) {
  const prefix = 'data:image/png;base64,';
  if (!dataUrl || !dataUrl.startsWith(prefix)) {
    throw new Error('Canvas did not return a PNG data URL');
  }
  return Buffer.from(dataUrl.slice(prefix.length), 'base64');
}

async function main() {
  const opts = parseArgs(process.argv.slice(2));
  const payload = opts.listPresets ? null : loadInputPayload(opts);
  const browserBin = findBrowser(opts.browser);
  const { server, url } = await startStaticStudioServer(opts.studio);
  const { cdp, cleanup } = await launchHeadlessBrowser(browserBin);

  const onSig = () => { cleanup(); server.close(); process.exit(130); };
  process.on('SIGINT', onSig);
  process.on('SIGTERM', onSig);

  try {
    await cdp.send('Page.enable');
    await cdp.send('Runtime.enable');
    await cdp.send('Emulation.setDeviceMetricsOverride', {
      width: 1280,
      height: 900,
      deviceScaleFactor: 1,
      mobile: false,
    });

    const loadDone = cdp.waitForEvent('Page.loadEventFired');
    await cdp.send('Page.navigate', { url });
    await loadDone;

    // Wait for Studio React + engine bundle & fonts to boot
    await cdp.eval(`(async () => {
      const deadline = Date.now() + 8000;
      while (!window.__alloyEngine && Date.now() < deadline) {
        await new Promise(r => setTimeout(r, 25));
      }
      if (!window.__alloyEngine) throw new Error('Alloy Studio engine did not boot');
      if (document.fonts && document.fonts.ready) await document.fonts.ready;
      return true;
    })()`);

    if (opts.listPresets) {
      const list = await cdp.eval(`PRESETS.map(p => ({ id: p.id, name: p.name, w: p.w, h: p.h }))`);
      if (opts.jsonOut) {
        console.log(JSON.stringify(list, null, 2));
      } else {
        for (const p of list) {
          console.log(`${p.id.padEnd(22)} ${String(p.w + 'x' + p.h).padEnd(9)} ${p.name}`);
        }
      }
      return;
    }

    // Install reversible Date mock inside the page
    await cdp.eval(`(() => {
      const RealDate = Date;
      let mockMs = null;
      class MockDate extends RealDate {
        constructor(...args) {
          if (args.length === 0 && mockMs !== null) super(mockMs);
          else super(...args);
        }
        static now() { return mockMs !== null ? mockMs : RealDate.now(); }
      }
      window.__setMockTime = (ms) => { mockMs = (ms == null ? null : Number(ms)); };
      window.Date = MockDate;
      return true;
    })()`);

    const timeSpecs = opts.times.length
      ? opts.times.map(parseTimeSpec)
      : [{ label: null, ms: null }];

    const scrollSpecs = opts.scrolls.length ? opts.scrolls : [null];
    const effectivePad = opts.pad !== null ? opts.pad : (opts.bg ? 18 : 0);

    const renderConfig = {
      payload,
      sizeOverride: opts.size,
      scale: opts.scale,
      simOverrides: opts.sim,
      globalOverrides: opts.globals,
      bg: opts.bg,
      pad: effectivePad,
      times: timeSpecs,
      scrolls: scrollSpecs,
      gyro: opts.gyro,
      wantGrid: Boolean(opts.grid && (timeSpecs.length > 1 || scrollSpecs.length > 1)),
      wantExportJson: Boolean(opts.exportJson),
      wantExportVwgt: Boolean(opts.exportVwgt),
    };

    const result = await cdp.eval(`(async () => {
      const cfg = ${JSON.stringify(renderConfig)};

      function deepMerge(target, src) {
        if (!src || typeof src !== 'object') return;
        for (const [k, v] of Object.entries(src)) {
          if (v && typeof v === 'object' && !Array.isArray(v) && target[k] && typeof target[k] === 'object' && !Array.isArray(target[k])) {
            deepMerge(target[k], v);
          } else {
            target[k] = v;
          }
        }
      }

      if (cfg.simOverrides) deepMerge(sim, cfg.simOverrides);

      let compileStats = null;
      let warnings = [];
      let resolvedName = 'Widget';

      const initialGlobals = (cfg.globalOverrides && typeof cfg.globalOverrides === 'object')
        ? Object.entries(cfg.globalOverrides).map(([k, v]) => ({
            name: k.replace(/^--/, '').replace(/-/g, '_'),
            type: (String(v).startsWith('#') || String(v).toLowerCase().startsWith('rgb')) ? 'color' : 'text',
            value: String(v),
          }))
        : [];

      if (cfg.payload.mode === 'preset') {
        const q = String(cfg.payload.preset).toLowerCase();
        const idx = PRESETS.findIndex(p => p.id.toLowerCase() === q || p.name.toLowerCase() === q);
        if (idx < 0) throw new Error('Preset not found: ' + cfg.payload.preset + ' (available: ' + PRESETS.map(p => p.id).join(', ') + ')');
        const p = PRESETS[idx];
        doc.globals = [...initialGlobals];
        widgetHtml = p.html;
        widgetCss = p.css || '';
        widgetW = cfg.sizeOverride?.w || p.w || 336;
        widgetH = cfg.sizeOverride?.h || p.h || 168;
        resolvedName = p.name;
        const res = await window.__alloyEngine.compileHtmlToWidgetDocAsync(widgetHtml, widgetCss, {
          w: widgetW, h: widgetH, name: p.name, id: p.id, kind: p.kind,
        });
        doc = res.doc;
        warnings = res.warnings || [];
        compileStats = { bakedBytes: res.bakedBytes, bytes: res.bytes || 0, layerCount: res.layerCount || 0, pathOps: res.pathOps || 0, blurCount: res.blurCount || 0 };
      } else if (cfg.payload.mode === 'vwgt2') {
        doc = validateImportedDoc(cfg.payload.doc);
        if (cfg.sizeOverride) { doc.w = cfg.sizeOverride.w; doc.h = cfg.sizeOverride.h; }
        widgetW = doc.w || 336;
        widgetH = doc.h || 168;
        resolvedName = doc.name || cfg.payload.name || 'Widget';
        compileStats = { bytes: JSON.stringify(doc).length, layerCount: 0, pathOps: 0, blurCount: 0 };
      } else if (cfg.payload.mode === 'jsx') {
        doc.globals = [...initialGlobals];
        const jsxOut = compileJsxToHtml(cfg.payload.jsx || '', cfg.payload.css || '');
        if (!jsxOut.ok) throw new Error(jsxOut.error || 'JSX compilation failed');
        widgetHtml = jsxOut.html;
        widgetCss = jsxOut.css;
        widgetW = cfg.payload.w || 336;
        widgetH = cfg.payload.h || 168;
        resolvedName = cfg.payload.name || 'Widget';
        const res = compileHtmlToWidgetDoc(widgetHtml, widgetCss, {
          w: widgetW,
          h: widgetH,
          name: resolvedName,
          id: cfg.payload.id,
        });
        doc = res.doc;
        warnings = res.warnings || [];
        compileStats = { bytes: res.bytes || 0, layerCount: res.layerCount || 0, pathOps: res.pathOps || 0, blurCount: res.blurCount || 0 };
      } else {
        doc.globals = [...initialGlobals];
        widgetHtml = cfg.payload.html || '';
        widgetCss = cfg.payload.css || '';
        widgetW = cfg.payload.w || 336;
        widgetH = cfg.payload.h || 168;
        resolvedName = cfg.payload.name || 'Widget';
        const res = compileHtmlToWidgetDoc(widgetHtml, widgetCss, {
          w: widgetW,
          h: widgetH,
          name: resolvedName,
          id: cfg.payload.id,
          ...(cfg.payload.kind ? { kind: cfg.payload.kind } : {}),
          ...(cfg.payload.screens ? { screens: cfg.payload.screens } : {}),
          ...(cfg.payload.defaultScreen ? { defaultScreen: cfg.payload.defaultScreen } : {}),
        });
        doc = res.doc;
        warnings = res.warnings || [];
        compileStats = { bytes: res.bytes || 0, layerCount: res.layerCount || 0, pathOps: res.pathOps || 0, blurCount: res.blurCount || 0 };
      }

      if (cfg.globalOverrides && typeof cfg.globalOverrides === 'object') {
        doc.globals = Array.isArray(doc.globals) ? doc.globals : [];
        for (const [k, v] of Object.entries(cfg.globalOverrides)) {
          const existing = doc.globals.find(g => g.name === k);
          if (existing) existing.value = String(v);
          else doc.globals.push({ name: k, type: 'text', value: String(v) });
        }
      }

      zoom = cfg.scale;

      function captureFramePng() {
        // A detached canvas: the Studio's own #nativeCanvas auto-fits zoom to its box (max 1.35x), ignoring --scale.
        const src = document.createElement('canvas');
        renderNativeCanvas(src);
        const W = doc.w || widgetW || 336;
        const H = doc.h || widgetH || 168;
        const s = cfg.scale;
        const padPx = Math.round(cfg.pad * s);

        if (!cfg.bg && padPx === 0) {
          return { dataUrl: src.toDataURL('image/png'), pxW: src.width, pxH: src.height };
        }

        const out = document.createElement('canvas');
        out.width = src.width + padPx * 2;
        out.height = src.height + padPx * 2;
        const octx = out.getContext('2d');
        if (cfg.bg && cfg.bg !== 'transparent') {
          octx.fillStyle = cfg.bg;
          octx.fillRect(0, 0, out.width, out.height);
        }
        if (padPx > 0) {
          octx.save();
          octx.shadowColor = 'rgba(15, 23, 42, 0.18)';
          octx.shadowBlur = 16 * s;
          octx.shadowOffsetY = 6 * s;
          octx.drawImage(src, padPx, padPx);
          octx.restore();
        } else {
          octx.drawImage(src, 0, 0);
        }
        return { dataUrl: out.toDataURL('image/png'), pxW: out.width, pxH: out.height };
      }

      // Embedded fonts decode asynchronously in Studio; load them before the one-shot capture.
      for (const [fam, b64] of Object.entries(doc.fonts || {})) {
        const face = new FontFace(fam, Uint8Array.from(atob(b64), c => c.charCodeAt(0)));
        await face.load().then(f => document.fonts.add(f), () => {});
      }

      const frames = [];
      let maxNodes = compileStats.layerCount;
      let maxPaths = compileStats.pathOps;
      let maxBlurs = compileStats.blurCount;

      if (doc.kind === 'wallpaper') {
        sim.isWallpaper = true;
        sim.screenCount = doc.screens || 3;
      }
      if (cfg.gyro) {
        sim.gyroX = cfg.gyro.x;
        sim.gyroY = cfg.gyro.y;
      }

      for (const t of cfg.times) {
        window.__setMockTime(t.ms);
        for (const sc of cfg.scrolls) {
          if (sc !== null) sim.scrollX = Math.max(0, Math.min(1, sc));
          const cap = captureFramePng();
          maxNodes = Math.max(maxNodes, lastRenderStats.nodes || 0);
          maxPaths = Math.max(maxPaths, lastRenderStats.pathOps || 0);
          maxBlurs = Math.max(maxBlurs, lastRenderStats.blurs || 0);
          const scLbl = sc !== null ? ('Page ' + (1 + Math.round(sim.scrollX * Math.max(0, (sim.screenCount || 3) - 1))) + ' (' + Math.round(sim.scrollX * 100) + '%)') : null;
          const lbl = [t.label, scLbl].filter(Boolean).join(' · ') || null;
          frames.push({ label: lbl, dataUrl: cap.dataUrl, pxW: cap.pxW, pxH: cap.pxH });
        }
      }
      window.__setMockTime(null);

      let gridDataUrl = null;
      let gridPx = null;
      if (cfg.wantGrid && frames.length > 1) {
        const imgs = await Promise.all(frames.map(f => new Promise((res, rej) => {
          const im = new Image();
          im.onload = () => res(im);
          im.onerror = rej;
          im.src = f.dataUrl;
        })));
        const s = cfg.scale;
        const cols = frames.length <= 3 ? frames.length : 2;
        const rows = Math.ceil(frames.length / cols);
        const cellW = imgs[0].width;
        const cellH = imgs[0].height;
        const outer = Math.round(24 * s);
        const gap = Math.round(20 * s);
        const headerH = Math.round(44 * s);
        const labelH = Math.round(22 * s);
        const titleFont = '700 ' + Math.round(14 * s) + 'px -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif';
        const statsFont = '500 ' + Math.round(10 * s) + 'px ui-monospace, SFMono-Regular, Menlo, monospace';
        const title = resolvedName + '  ·  ' + (doc.w || widgetW) + '×' + (doc.h || widgetH) + ' dp';
        const stats = 'Nodes ' + maxNodes + '/' + VWGT2_LIMITS.maxNodes +
          ' · Paths ' + maxPaths + '/' + VWGT2_LIMITS.maxTotalPathOps +
          ' · Blurs ' + maxBlurs + '/' + VWGT2_LIMITS.maxBlurs +
          ' · ' + ((compileStats.bytes || 0) / 1024).toFixed(1) + ' KB';
        const gc = document.createElement('canvas');
        const gctx = gc.getContext('2d');
        const textW = (font, t) => { gctx.font = font; return Math.ceil(gctx.measureText(t).width); };
        // Narrow widgets: widen the sheet so the header text is never cut off.
        const gridW = Math.max(outer * 2 + cols * cellW + (cols - 1) * gap, outer * 2 + Math.max(textW(titleFont, title), textW(statsFont, stats)));
        const gridH = outer * 2 + headerH + rows * (cellH + labelH) + (rows - 1) * gap;
        gc.width = gridW;
        gc.height = gridH;
        gctx.fillStyle = '#F6F7FA';
        gctx.fillRect(0, 0, gridW, gridH);

        // Header
        gctx.fillStyle = '#0F172A';
        gctx.font = titleFont;
        gctx.fillText(title, outer, outer + Math.round(14 * s));
        gctx.fillStyle = '#64748B';
        gctx.font = statsFont;
        gctx.fillText(
          stats,
          outer, outer + Math.round(28 * s)
        );

        imgs.forEach((im, idx) => {
          const col = idx % cols;
          const row = Math.floor(idx / cols);
          const x = outer + col * (cellW + gap);
          const y = outer + headerH + row * (cellH + labelH + gap);
          gctx.fillStyle = '#475569';
          gctx.font = '700 ' + Math.round(11 * s) + 'px ui-monospace, SFMono-Regular, Menlo, monospace';
          gctx.fillText(frames[idx].label || ('Frame ' + (idx + 1)), x + Math.round(4 * s), y + Math.round(14 * s));
          gctx.save();
          if (!cfg.bg && cfg.pad === 0) {
            gctx.shadowColor = 'rgba(15, 23, 42, 0.14)';
            gctx.shadowBlur = 14 * s;
            gctx.shadowOffsetY = 4 * s;
          }
          gctx.drawImage(im, x, y + labelH);
          gctx.restore();
        });

        gridDataUrl = gc.toDataURL('image/png');
        gridPx = { w: gridW, h: gridH };
      }

      let exportJsonText = null;
      let exportVwgtB64 = null;
      if (cfg.wantExportJson || cfg.wantExportVwgt) {
        const exported = prepareExportDoc(doc, true);
        exportJsonText = JSON.stringify(exported, null, 2);
        if (cfg.wantExportVwgt) {
          const bytes = buildVwgtZipBytes(JSON.stringify(exported));
          let bin = '';
          for (let i = 0; i < bytes.length; i++) bin += String.fromCharCode(bytes[i]);
          exportVwgtB64 = btoa(bin);
        }
      }

      return {
        name: resolvedName,
        w: doc.w || widgetW,
        h: doc.h || widgetH,
        stats: {
          nodes: maxNodes,
          maxNodes: VWGT2_LIMITS.maxNodes,
          paths: maxPaths,
          maxPaths: VWGT2_LIMITS.maxTotalPathOps,
          blurs: maxBlurs,
          maxBlurs: VWGT2_LIMITS.maxBlurs,
          bytes: compileStats.bytes || 0,
          bakedBytes: compileStats.bakedBytes || 0,
        },
        warnings,
        frames,
        gridDataUrl,
        gridPx,
        exportJsonText,
        exportVwgtB64,
      };
    })()`);

    const writtenFiles = [];
    const baseName = payload.baseName || payload.preset || 'alloy';

    if (result.frames.length === 1) {
      const outPath = path.resolve(opts.out || (opts.outDir ? path.join(opts.outDir, `${baseName}.png`) : `${baseName}.png`));
      fs.mkdirSync(path.dirname(outPath), { recursive: true });
      fs.writeFileSync(outPath, decodeDataUrlPng(result.frames[0].dataUrl));
      writtenFiles.push({ path: outPath, label: result.frames[0].label, width: result.frames[0].pxW, height: result.frames[0].pxH });
    } else {
      const shouldWriteIndividuals = Boolean(opts.outDir || opts.out || !opts.grid);
      if (shouldWriteIndividuals) {
        const dir = path.resolve(opts.outDir || (opts.out ? path.dirname(opts.out) : '.'));
        const stem = opts.out ? path.basename(opts.out, path.extname(opts.out)) : baseName;
        fs.mkdirSync(dir, { recursive: true });
        for (const f of result.frames) {
          const tag = sanitizeTimeTag(f.label || 'frame');
          const fp = path.join(dir, `${stem}-${tag}.png`);
          fs.writeFileSync(fp, decodeDataUrlPng(f.dataUrl));
          writtenFiles.push({ path: fp, label: f.label, width: f.pxW, height: f.pxH });
        }
      }
    }

    let gridPath = null;
    if (opts.grid && result.gridDataUrl) {
      gridPath = path.resolve(opts.grid);
      fs.mkdirSync(path.dirname(gridPath), { recursive: true });
      fs.writeFileSync(gridPath, decodeDataUrlPng(result.gridDataUrl));
    }

    let exportJsonPath = null;
    if (opts.exportJson && result.exportJsonText) {
      exportJsonPath = path.resolve(opts.exportJson);
      fs.mkdirSync(path.dirname(exportJsonPath), { recursive: true });
      fs.writeFileSync(exportJsonPath, result.exportJsonText, 'utf8');
    }

    let exportVwgtPath = null;
    if (opts.exportVwgt && result.exportVwgtB64) {
      exportVwgtPath = path.resolve(opts.exportVwgt);
      fs.mkdirSync(path.dirname(exportVwgtPath), { recursive: true });
      fs.writeFileSync(exportVwgtPath, Buffer.from(result.exportVwgtB64, 'base64'));
    }

    const summary = {
      name: result.name,
      dp: { w: result.w, h: result.h },
      scale: opts.scale,
      stats: result.stats,
      warnings: result.warnings,
      files: writtenFiles,
      grid: gridPath ? { path: gridPath, ...result.gridPx } : null,
      exportJson: exportJsonPath,
      exportVwgt: exportVwgtPath,
    };

    if (opts.jsonOut) {
      console.log(JSON.stringify(summary, null, 2));
    } else {
      const kb = (result.stats.bytes / 1024).toFixed(1);
      console.log(`✓ ${result.name} (${result.w}×${result.h} dp @ ${opts.scale}x)`);
      console.log(`  Budget: Nodes ${result.stats.nodes}/${result.stats.maxNodes} · Paths ${result.stats.paths}/${result.stats.maxPaths} · Blurs ${result.stats.blurs}/${result.stats.maxBlurs} · ${kb} KB`);
      for (const w of result.warnings) console.log(`  ⚠ ${w}`);
      for (const f of writtenFiles) {
        console.log(`  PNG${f.label ? ` [${f.label}]` : ''}: ${f.path} (${f.width}×${f.height}px)`);
      }
      if (gridPath) console.log(`  Grid: ${gridPath} (${result.gridPx.w}×${result.gridPx.h}px)`);
      if (exportJsonPath) console.log(`  JSON: ${exportJsonPath}`);
      if (exportVwgtPath) console.log(`  VWGT: ${exportVwgtPath}`);
    }

    if (opts.open) {
      const target = gridPath || writtenFiles[0]?.path;
      if (target && process.platform === 'darwin') {
        spawn('open', [target], { detached: true, stdio: 'ignore' }).unref();
      }
    }
  } finally {
    cleanup();
    server.close();
  }
}

main().catch((err) => {
  console.error(`alloy-render error: ${err?.message || err}`);
  process.exit(1);
});

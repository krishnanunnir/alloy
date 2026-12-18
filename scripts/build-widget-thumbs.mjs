#!/usr/bin/env node
/**
 * Renders every built-in JSX preset once through Alloy Studio's exact CanvasRenderer
 * into crisp transparent WebP thumbnails under web/public/widget-thumbs/<id>.webp,
 * and writes lightweight metadata (no JSX source, no engine) to src/site/preset-meta.ts.
 *
 * Run `npm run build:thumbs` after adding or editing presets in src/engine/jsx-presets.ts.
 */
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import http from 'node:http';
import { execFileSync, spawn, spawnSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import { waitForPageTarget } from './headless-page.mjs';

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const distDir = path.join(root, 'dist');
const outDir = path.join(root, 'web', 'public', 'widget-thumbs');
const metaPath = path.join(root, 'src', 'site', 'preset-meta.ts');

if (!fs.existsSync(path.join(distDir, 'studio.html'))) {
  console.error('dist/studio.html not found — run `npm run build` first.');
  process.exit(1);
}

const MIME = {
  '.html': 'text/html; charset=utf-8',
  '.js': 'application/javascript; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.svg': 'image/svg+xml',
  '.png': 'image/png',
  '.webp': 'image/webp',
  '.ico': 'image/x-icon',
  '.json': 'application/json; charset=utf-8',
};

function findBrowser() {
  const candidates = [
    process.env.ALLOY_BROWSER,
    '/Applications/Brave Browser.app/Contents/MacOS/Brave Browser',
    '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome',
    '/Applications/Chromium.app/Contents/MacOS/Chromium',
    '/usr/bin/chromium',
    '/usr/bin/chromium-browser',
    '/usr/bin/google-chrome',
  ].filter(Boolean);
  for (const c of candidates) {
    if (fs.existsSync(c)) return c;
  }
  throw new Error('No headless Chromium/Chrome/Brave binary found. Set ALLOY_BROWSER.');
}

const hasCwebp = spawnSync('cwebp', ['-version'], { stdio: 'ignore' }).status === 0;

// Serve dist/ locally so studio.html loads cleanly over http://127.0.0.1
const server = http.createServer((req, res) => {
  const cleanUrl = (req.url || '/').split('?')[0];
  const filePath = path.join(distDir, cleanUrl === '/' ? 'index.html' : cleanUrl);
  if (!filePath.startsWith(distDir) || !fs.existsSync(filePath) || fs.statSync(filePath).isDirectory()) {
    res.writeHead(404);
    res.end();
    return;
  }
  res.writeHead(200, { 'Content-Type': MIME[path.extname(filePath)] || 'application/octet-stream' });
  fs.createReadStream(filePath).pipe(res);
});
await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
const port = server.address().port;

const userDataDir = fs.mkdtempSync(path.join(os.tmpdir(), 'alloy-thumbs-'));
const browserPath = findBrowser();
const proc = spawn(
  browserPath,
  [
    '--headless=new',
    '--remote-debugging-port=0',
    '--no-first-run',
    '--no-default-browser-check',
    '--disable-background-networking',
    '--disable-sync',
    `--user-data-dir=${userDataDir}`,
    'about:blank',
  ],
  { stdio: ['ignore', 'pipe', 'pipe'] },
);

const wsUrl = await new Promise((resolve, reject) => {
  const timer = setTimeout(() => {
    proc.kill();
    reject(new Error('Timed out waiting for DevTools WebSocket'));
  }, 60000);
  let buf = '';
  const onData = (d) => {
    buf += d.toString();
    const m = buf.match(/DevTools listening on (ws:\/\/[^\s]+)/);
    if (m) {
      clearTimeout(timer);
      resolve(m[1]);
    }
  };
  proc.stderr.on('data', onData);
  proc.stdout.on('data', onData);
  proc.once('exit', (code) => reject(new Error(`Browser exited early (${code})`)));
});

const pageTarget = await waitForPageTarget(wsUrl).catch(error => {
  proc.kill();
  throw error;
});
const ws = new WebSocket(pageTarget.webSocketDebuggerUrl);
await new Promise((resolve, reject) => {
  ws.addEventListener('open', resolve, { once: true });
  ws.addEventListener('error', reject, { once: true });
});

let msgId = 1;
const pending = new Map();
ws.addEventListener('message', (ev) => {
  const m = JSON.parse(ev.data);
  if (m.id && pending.has(m.id)) {
    const { resolve, reject } = pending.get(m.id);
    pending.delete(m.id);
    if (m.error) reject(new Error(m.error.message || JSON.stringify(m.error)));
    else resolve(m.result);
  }
});
const send = (method, params = {}) =>
  new Promise((resolve, reject) => {
    const id = msgId++;
    pending.set(id, { resolve, reject });
    ws.send(JSON.stringify({ id, method, params }));
  });

try {
  await send('Page.enable');
  await send('Runtime.enable');

  // Freeze showcase date/time to a bright, legible 10:10 AM (Fri, Jun 12 2026)
  await send('Page.addScriptToEvaluateOnNewDocument', {
    source: `(() => {
      const FIXED_MS = new Date(2026, 5, 12, 10, 10, 35, 0).getTime();
      const RealDate = Date;
      class MockDate extends RealDate {
        constructor(...args) {
          if (args.length === 0) super(FIXED_MS);
          else super(...args);
        }
        static now() { return FIXED_MS; }
      }
      window.Date = MockDate;
    })();`,
  });

  await send('Page.navigate', { url: `http://127.0.0.1:${port}/studio.html` });
  await new Promise((resolve) => {
    const onMsg = (ev) => {
      const m = JSON.parse(ev.data);
      if (m.method === 'Page.loadEventFired') {
        ws.removeEventListener('message', onMsg);
        resolve();
      }
    };
    ws.addEventListener('message', onMsg);
  });

  // Wait for fonts and __alloyEngine
  await send('Runtime.evaluate', {
    awaitPromise: true,
    expression: `new Promise(async (resolve) => {
      while (!window.__alloyEngine) await new Promise(r => setTimeout(r, 25));
      if (document.fonts && document.fonts.ready) {
        await Promise.race([document.fonts.ready, new Promise(r => setTimeout(r, 2000))]);
      }
      resolve(true);
    })`,
  });

  const evalRes = await send('Runtime.evaluate', {
    awaitPromise: true,
    returnByValue: true,
    expression: `(async () => {
      const Engine = window.__alloyEngine;
      const results = [];
      const canvas = document.createElement('canvas');
      for (const p of Engine.JSX_PRESETS) {
        const compiled = Engine.compileJsxToHtml(p.jsx, p.css || '');
        if (!compiled.ok) throw new Error('JSX compile failed for ' + p.id);
        const w = p.w || 336;
        const h = p.h || 168;
        const scale = h >= 600 ? 1 : 2;
        const target = { ...p, html: compiled.html, css: compiled.css };
        let apis = [];
        let dataUrl = '';
        // Resolve static artwork before withPresetDoc paints its synchronous frame.
        const thumbDoc = await Engine.compileHtmlToWidgetDocAsync(target.html, target.css, { w, h, kind: p.kind, name: p.name, id: 'thumb' });
        // Embedded fonts decode asynchronously in Studio; load them before the one-shot capture.
        for (const [fam, b64] of Object.entries(thumbDoc?.doc?.fonts || {})) {
          const face = new FontFace(fam, Uint8Array.from(atob(b64), c => c.charCodeAt(0)));
          await face.load().then(f => document.fonts.add(f), () => {});
        }
        Engine.withPresetDoc(
          target,
          () => scale / (window.devicePixelRatio || 1),
          (_preset, doc) => {
            const exported = Engine.prepareExportDoc(doc, true);
            const str = JSON.stringify(exported || {});
            const ids = new Set();
            for (const m of str.matchAll(/api(?:_len|_age)?\\s*\\(\\s*(?:["']([A-Za-z0-9_-]+)["']|([A-Za-z0-9_-]+))/gi)) {
              const id = (m[1] || m[2] || '').trim().toLowerCase();
              if (id) ids.add(id);
            }
            for (const m of str.matchAll(/(?:\\{\\{\\s*|"(?:source|value|text)"\\s*:\\s*")api\\.([A-Za-z0-9_-]+)/gi)) {
              if (m[1]) ids.add(m[1].trim().toLowerCase());
            }
            for (const m of str.matchAll(/"type"\\s*:\\s*"api_call"[^}]*"target"\\s*:\\s*"([A-Za-z0-9_-]+)"/gi)) {
              ids.add(m[1].trim().toLowerCase());
            }
            apis = [...ids];
            Engine.renderNativeCanvas(canvas);
            dataUrl = canvas.toDataURL(${JSON.stringify(hasCwebp ? 'image/png' : 'image/webp')}, 0.9);
          },
        );
        results.push({
          id: p.id,
          name: p.name,
          w,
          h,
          size: Engine.sizeLabel(w, h, p.kind),
          desc: p.desc || '',
          apis,
          dataUrl,
        });
      }
      return results;
    })()`,
  });

  if (evalRes.exceptionDetails) {
    throw new Error(evalRes.exceptionDetails.exception?.description || evalRes.exceptionDetails.text);
  }

  const items = evalRes.result.value;
  fs.rmSync(outDir, { recursive: true, force: true });
  fs.mkdirSync(outDir, { recursive: true });

  const tmpPngDir = fs.mkdtempSync(path.join(os.tmpdir(), 'alloy-thumbs-png-'));
  let totalBytes = 0;
  const metaList = [];

  for (const item of items) {
    const b64 = item.dataUrl.split(',')[1];
    const buf = Buffer.from(b64, 'base64');
    const dest = path.join(outDir, `${item.id}.webp`);
    if (hasCwebp) {
      const pngPath = path.join(tmpPngDir, `${item.id}.png`);
      fs.writeFileSync(pngPath, buf);
      execFileSync('cwebp', ['-quiet', '-q', '88', '-m', '6', '-alpha_q', '95', pngPath, '-o', dest]);
    } else {
      fs.writeFileSync(dest, buf);
    }
    totalBytes += fs.statSync(dest).size;
    metaList.push({
      id: item.id,
      name: item.name,
      w: item.w,
      h: item.h,
      size: item.size,
      desc: item.desc,
      ...(item.apis.length ? { apis: item.apis } : {}),
    });
  }
  fs.rmSync(tmpPngDir, { recursive: true, force: true });

  const metaSrc = `// Generated by scripts/build-widget-thumbs.mjs — do not edit by hand.
// Keeps Home and Gallery free of the 595 KB engine + Sucrase bundle on initial load.

export interface BuiltinPresetMeta {
  id: string;
  name: string;
  w: number;
  h: number;
  size: string;
  desc: string;
  apis?: string[];
}

export const BUILTIN_WIDGETS: readonly BuiltinPresetMeta[] = ${JSON.stringify(metaList, null, 2)};
`;
  fs.writeFileSync(metaPath, metaSrc);
  console.log(
    `Wrote ${items.length} WebP thumbnails (${Math.round(totalBytes / 1024)} KB total, avg ${(totalBytes / items.length / 1024).toFixed(1)} KB) to ${path.relative(root, outDir)} and metadata to ${path.relative(root, metaPath)}`,
  );
} finally {
  try { ws.close(); } catch {}
  try { proc.kill(); } catch {}
  proc.stdout.destroy();
  proc.stderr.destroy();
  server.close();
  await new Promise((r) => setTimeout(r, 200));
  try { fs.rmSync(userDataDir, { recursive: true, force: true }); } catch {}
}

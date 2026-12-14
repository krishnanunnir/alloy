/**
 * Lightweight Home & Gallery runtime.
 *
 * Built-in widgets render from pre-baked WebP thumbnails (web/public/widget-thumbs/<id>.webp)
 * and static metadata (preset-meta.ts), keeping Home and Gallery free of the ~600 KB
 * engine + Sucrase bundle on initial load.
 *
 * The engine is dynamically imported ONLY when the user views saved custom widgets
 * ("My widgets") or sends a custom widget to their phone.
 */
import { BUILTIN_WIDGETS, type BuiltinPresetMeta } from './preset-meta.ts';
import type { SendDialogInfo } from './send-dialog.ts';

const CUSTOM_PRESETS_KEY = 'alloy_custom_presets_v1';
const DEFAULT_SITE_URL = 'https://alloy.vulcanlauncher.dev/';

interface StoredCustomPreset {
  id: string;
  name?: string;
  w?: number;
  h?: number;
  desc?: string;
  mode?: string;
  kind?: 'widget' | 'wallpaper';
  html?: string;
  jsx?: string;
  css?: string;
}

export interface GalleryCardItem {
  id: string;
  name: string;
  w: number;
  h: number;
  size: string;
  desc: string;
  mode: string;
  mine: boolean;
}

const BUILTIN_BY_ID = new Map<string, BuiltinPresetMeta>(
  BUILTIN_WIDGETS.map((w) => [w.id, w]),
);

function esc(s: string): string {
  return String(s ?? '').replace(/[&<>"']/g, (c) => (
    c === '&' ? '&amp;' : c === '<' ? '&lt;' : c === '>' ? '&gt;' : c === '"' ? '&quot;' : '&#39;'
  ));
}

function sizeLabel(w: number, h: number, kind?: 'widget' | 'wallpaper'): string {
  if (kind === 'wallpaper') return 'Wallpaper';
  return w <= 180 ? '2×2' : h <= 96 ? '4×1' : h >= 600 && kind !== 'widget' ? 'Wallpaper' : h >= 260 ? '4×4' : '4×2';
}

function getSiteBaseUrl(): string {
  if (typeof location !== 'undefined' && /^https?:$/i.test(location.protocol)) {
    return new URL('./', location.href).href;
  }
  return DEFAULT_SITE_URL;
}

function buildBuiltinSendInfo(w: BuiltinPresetMeta): SendDialogInfo {
  const hash = `p=${encodeURIComponent(w.id)}`;
  const apis = w.apis || [];
  return {
    name: w.name,
    size: w.size,
    link: `${getSiteBaseUrl()}open#${hash}`,
    deepLink: `alloy://import#${hash}`,
    note: apis.length
      ? `Uses ${apis.length > 1 ? 'the APIs' : 'the API'} ${apis.join(', ')}. The URL and method go to the phone; tokens stay in this browser, so add them again in the app.`
      : '',
  };
}

function readCustomPresets(): StoredCustomPreset[] {
  try {
    const raw = typeof localStorage !== 'undefined' ? localStorage.getItem(CUSTOM_PRESETS_KEY) : null;
    if (!raw) return [];
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    return [];
  }
}

export function listWidgets(): GalleryCardItem[] {
  const builtins: GalleryCardItem[] = BUILTIN_WIDGETS.map((p) => ({
    id: p.id,
    name: p.name,
    w: p.w,
    h: p.h,
    size: p.size,
    desc: p.desc,
    mode: 'jsx',
    mine: false,
  }));
  const custom: GalleryCardItem[] = readCustomPresets()
    .filter((p) => p && typeof p.id === 'string' && p.id !== 'blank')
    .map((p) => {
      const w = p.w || 336;
      const h = p.h || 168;
      return {
        id: p.id,
        name: p.name || 'Saved widget',
        w,
        h,
        size: sizeLabel(w, h, p.kind),
        desc: p.desc || '',
        mode: p.mode || 'html',
        mine: true,
      };
    });
  return [...builtins, ...custom];
}

export function removeSavedWidget(id: string): boolean {
  const custom = readCustomPresets();
  const idx = custom.findIndex((p) => p.id === id);
  if (idx < 0) return false;
  custom.splice(idx, 1);
  try {
    localStorage.setItem(CUSTOM_PRESETS_KEY, JSON.stringify(custom));
  } catch {}
  return true;
}

export function cardHtml(
  w: GalleryCardItem,
  withActions: boolean,
  opts?: { eager?: boolean },
): string {
  const id = encodeURIComponent(w.id);
  const rm = withActions && w.mine ? `<button class="rm" data-remove="${esc(w.id)}">Remove</button>` : '';
  let preview: string;
  if (!w.mine) {
    const scale = w.h >= 600 ? 1 : 2;
    const loadingAttr = opts?.eager ? '' : ' loading="lazy"';
    preview = `<img class="widget-thumb" src="widget-thumbs/${id}.webp" width="${w.w * scale}" height="${w.h * scale}"${loadingAttr} decoding="async" alt="${esc(w.name)}">`;
  } else {
    preview = `<canvas data-widget="${esc(w.id)}" aria-label="${esc(w.name)}" role="img"></canvas>`;
  }
  const body = `<div class="stage">${preview}</div>
    <div class="meta"><div class="meta-h"><b>${esc(w.name)}</b><em>${esc(w.size)}</em>${rm}</div>${w.desc ? `<p>${esc(w.desc)}</p>` : ''}</div>`;
  return withActions
    ? `<div class="card">${body}<div class="acts"><button class="btn p sm" data-send="${esc(w.id)}">Send to phone</button><a class="btn sm" href="studio.html#preset=${id}">Open in Studio</a></div></div>`
    : `<a class="card" href="studio.html#preset=${id}">${body}</a>`;
}

let enginePromise: Promise<typeof import('../engine/index.ts')> | null = null;
function loadEngine() {
  if (!enginePromise) enginePromise = import('../engine/index.ts');
  return enginePromise;
}

export async function paintWidgets(): Promise<void> {
  const canvases = document.querySelectorAll<HTMLCanvasElement>('canvas[data-widget]');
  if (canvases.length === 0) return;

  const Engine = await loadEngine();
  const custom = Engine.loadCustomPresets() as StoredCustomPreset[];
  canvases.forEach((c) => {
    const id = c.dataset.widget;
    if (!id) return;
    const preset = custom.find((p) => p.id === id);
    if (!preset) return;
    const box = c.parentElement?.getBoundingClientRect();
    const pad = Number(c.dataset.pad ?? 56);
    if (box && box.width) {
      let html = preset.html || '';
      let css = preset.css || '';
      if (preset.mode === 'jsx' && preset.jsx) {
        const res = Engine.compileJsxToHtml(preset.jsx, css);
        if (res.ok) {
          html = res.html;
          css = res.css;
        }
      }
      Engine.paintPresetToCanvas(c, { ...preset, html, css }, box.width - pad, box.height - pad);
    }
  });
}

export function paintWidgetsSoon(): void {
  if (document.querySelectorAll('canvas[data-widget]').length === 0) return;
  void paintWidgets();
  window.setTimeout(() => void paintWidgets(), 500);
}

export function bindSiteInteractions(): void {
  let resizeTimer: number | undefined;
  window.addEventListener('resize', () => {
    if (document.querySelectorAll('canvas[data-widget]').length === 0) return;
    window.clearTimeout(resizeTimer);
    resizeTimer = window.setTimeout(() => void paintWidgets(), 150);
  });

  document.addEventListener('click', async (e) => {
    const btn = (e.target as HTMLElement | null)?.closest<HTMLElement>('[data-send]');
    if (!btn) return;
    const id = btn.dataset.send;
    if (!id) return;

    const builtin = BUILTIN_BY_ID.get(id);
    if (builtin) {
      const { showSendDialog } = await import('./send-dialog.ts');
      showSendDialog(buildBuiltinSendInfo(builtin));
      return;
    }

    const [Engine, { showSendDialog }] = await Promise.all([
      loadEngine(),
      import('./send-dialog.ts'),
    ]);
    const custom = Engine.loadCustomPresets() as StoredCustomPreset[];
    const preset = custom.find((p) => p.id === id);
    if (!preset) return;
    let html = preset.html || '';
    let css = preset.css || '';
    if (preset.mode === 'jsx' && preset.jsx) {
      const res = Engine.compileJsxToHtml(preset.jsx, css);
      if (res.ok) {
        html = res.html;
        css = res.css;
      }
    }
    const targetPreset = { ...preset, html, css };
    const state = Engine.getEngineState();
    const info = await Engine.withPresetDoc(targetPreset, () => state.zoom, () => {
      const exportDoc = Engine.prepareExportDoc(state.doc, true);
      return Engine.buildSendInfo(exportDoc, Engine.builtinPresetIdFor(exportDoc));
    });
    if (info) showSendDialog(info);
  });
}

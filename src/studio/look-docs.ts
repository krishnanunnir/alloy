// Widget documents behind a look's built-in and edited widgets: compile, decode, draw and encode them with the
// engine. Browser-only (canvas, gzip); the pure look model is in look.ts.
import {
  JSX_PRESETS, builtinPresetIdFor, compileSourceToWidgetDoc, encodeDocPayload, ensureDocumentFontsLoaded, decodeWidgetPayload,
  getEngineState, newId, prepareExportDoc, renderNativeCanvas, sizeLabel, validateImportedDoc, type JsxPreset,
} from '../engine/index.ts';
import type { LookWidget } from '../engine/theme.ts';

export type WidgetDoc = { name?: string; w?: number; h?: number; kind?: string; globals?: any[] } & Record<string, any>;

export const PRESET_BY_ID = new Map<string, JsxPreset>(JSX_PRESETS.map(p => [p.id, p]));
export const presetThumb = (id: string) => `widget-thumbs/${encodeURIComponent(id)}.webp`;

export function compilePreset(p: JsxPreset): WidgetDoc | null {
  const res = compileSourceToWidgetDoc({ mode: 'jsx', html: '', jsx: p.jsx, css: p.css, w: p.w, h: p.h, name: p.name, id: newId('vw'), kind: p.kind });
  return res.ok && res.compileRes ? res.compileRes.doc : null;
}

const docs = new Map<string, Promise<WidgetDoc | null>>();
/** The document behind a built-in (`preset`) or edited (`w`) widget, cached; null when it can't be read. */
export function widgetDoc(w: LookWidget): Promise<WidgetDoc | null> | null {
  const key = 'preset' in w ? 'p:' + w.preset : 'w' in w ? 'w:' + w.w : null;
  if (!key) return null;
  let doc = docs.get(key);
  if (!doc) {
    doc = 'preset' in w
      ? Promise.resolve().then(() => {
          try {
            return PRESET_BY_ID.has(w.preset) ? compilePreset(PRESET_BY_ID.get(w.preset)!) : null;
          } catch {
            return null;
          }
        })
      : decodeWidgetPayload('#w=' + (w as { w: string }).w).then(x => validateImportedDoc(x) as WidgetDoc).catch(() => null);
    if (docs.size > 60) docs.clear();
    docs.set(key, doc);
  }
  return doc;
}

const images = new WeakMap<object, string>();
/** The document drawn by the same renderer as the Studio preview, as a PNG data URL (2× for sharp phones). */
export function docImage(doc: WidgetDoc): string {
  const cached = images.get(doc);
  if (cached) return cached;
  const st = getEngineState();
  const keep = {
    doc: st.doc,
    zoom: st.zoom,
    renderedBoxes: st.renderedBoxes,
    renderedScrollBoxes: st.renderedScrollBoxes,
    lastRenderStats: st.lastRenderStats,
  };
  try {
    // Thumbnails are pure previews: render without flows so sim/flowBaselines and Studio listeners are untouched.
    st.doc = Array.isArray(doc.flows) && doc.flows.length ? { ...doc, flows: [] } : doc;
    st.zoom = 2;
    ensureDocumentFontsLoaded(doc);
    const canvas = document.createElement('canvas');
    renderNativeCanvas(canvas);
    const url = canvas.width && canvas.height ? canvas.toDataURL('image/png') : '';
    if (url) images.set(doc, url);
    return url;
  } catch {
    return '';
  } finally {
    st.doc = keep.doc;
    st.zoom = keep.zoom;
    st.renderedBoxes = keep.renderedBoxes;
    st.renderedScrollBoxes = keep.renderedScrollBoxes;
    st.lastRenderStats = keep.lastRenderStats;
  }
}

/**
 * A document as a look widget: an unchanged built-in widget stays a short `{ preset }`, anything else carries its
 * document as `{ w }` (the same payload a `#w=` link carries).
 */
export async function docToLookWidget(doc: WidgetDoc): Promise<LookWidget> {
  const exportDoc = prepareExportDoc(doc, true);
  const preset = builtinPresetIdFor(exportDoc);
  return preset ? { preset } : { w: await encodeDocPayload(exportDoc) };
}

/** A built-in widget or wallpaper as a look piece; presets the app doesn't ship yet carry their document. */
export async function presetToLookWidget(p: JsxPreset): Promise<LookWidget | null> {
  if (!p.portableLink) return { preset: p.id };
  const doc = compilePreset(p);
  return doc ? docToLookWidget(doc) : null;
}

export const docSize = (d: { w?: number; h?: number; kind?: string }) =>
  sizeLabel(d.w || 336, d.h || 168, d.kind === 'wallpaper' ? 'wallpaper' : d.kind === 'widget' ? 'widget' : undefined);

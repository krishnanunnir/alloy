/**
 * Shared Home & Gallery engine bindings — imports src/engine directly!
 * Eliminates the legacy hidden 520 KB studio.html iframe hack.
 */
import {
  buildSendInfo,
  builtinPresetIdFor,
  esc,
  getAllPresetsWithCompiledJsx,
  listGalleryWidgets,
  loadCustomPresets,
  paintPresetToCanvas,
  prepareExportDoc,
  saveCustomPresets,
  withPresetDoc,
  getEngineState,
} from '../engine/index.ts';
import { showSendDialog } from './send-dialog.ts';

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

function getAllPresetsLookup() {
  const { all } = getAllPresetsWithCompiledJsx();
  return all;
}

export function listWidgets(): GalleryCardItem[] {
  const { jsxPresets } = getAllPresetsWithCompiledJsx();
  return listGalleryWidgets(jsxPresets) as GalleryCardItem[];
}

export function removeSavedWidget(id: string): boolean {
  const custom = loadCustomPresets();
  const idx = custom.findIndex((p: { id: string }) => p.id === id);
  if (idx < 0) return false;
  custom.splice(idx, 1);
  saveCustomPresets(custom);
  return true;
}

export function cardHtml(w: GalleryCardItem, withActions: boolean): string {
  const id = encodeURIComponent(w.id);
  const rm = withActions && w.mine ? `<button class="rm" data-remove="${esc(w.id)}">Remove</button>` : '';
  const body = `<div class="stage"><canvas data-widget="${esc(w.id)}" aria-label="${esc(w.name)}" role="img"></canvas></div>
    <div class="meta"><div class="meta-h"><b>${esc(w.name)}</b><em>${esc(w.size)}</em>${rm}</div>${w.desc ? `<p>${esc(w.desc)}</p>` : ''}</div>`;
  return withActions
    ? `<div class="card">${body}<div class="acts"><button class="btn p sm" data-send="${esc(w.id)}">Send to phone</button><a class="btn sm" href="studio.html#preset=${id}">Open in Studio</a></div></div>`
    : `<a class="card" href="studio.html#preset=${id}">${body}</a>`;
}

export function paintWidgets(): void {
  const lookup = getAllPresetsLookup();
  document.querySelectorAll<HTMLCanvasElement>('canvas[data-widget]').forEach((c) => {
    const id = c.dataset.widget;
    if (!id) return;
    const preset = lookup.find((p: { id: string }) => p.id === id);
    if (!preset) return;
    const box = c.parentElement?.getBoundingClientRect();
    const pad = Number(c.dataset.pad ?? 56);
    if (box && box.width) {
      const targetPreset = preset.mode === 'jsx'
        ? { ...preset, css: preset.compiledCss || preset.css }
        : preset;
      paintPresetToCanvas(c, targetPreset, box.width - pad, box.height - pad);
    }
  });
}

export function paintWidgetsSoon(): void {
  paintWidgets();
  window.setTimeout(paintWidgets, 500);
}

export function bindSiteInteractions(): void {
  let resizeTimer: number | undefined;
  window.addEventListener('resize', () => {
    window.clearTimeout(resizeTimer);
    resizeTimer = window.setTimeout(paintWidgets, 150);
  });

  document.addEventListener('click', async (e) => {
    const btn = (e.target as HTMLElement | null)?.closest<HTMLElement>('[data-send]');
    if (!btn) return;
    const id = btn.dataset.send;
    if (!id) return;
    const lookup = getAllPresetsLookup();
    const preset = lookup.find((p: { id: string }) => p.id === id);
    if (!preset) return;
    const targetPreset = preset.mode === 'jsx'
      ? { ...preset, css: preset.compiledCss || preset.css }
      : preset;
    const state = getEngineState();
    const info = await withPresetDoc(targetPreset, () => state.zoom, () => {
      const exportDoc = prepareExportDoc(state.doc, true);
      return buildSendInfo(exportDoc, builtinPresetIdFor(exportDoc));
    });
    if (info) showSendDialog(info);
  });
}

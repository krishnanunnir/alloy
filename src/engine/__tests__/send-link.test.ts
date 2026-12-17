// @vitest-environment happy-dom
import { describe, expect, it } from 'vitest';
import {
  buildSendInfo,
  builtinPresetIdFor,
  getAllPresetsWithCompiledJsx,
  getEngineState,
  JSX_PRESETS,
  prepareExportDoc,
  withPresetDoc,
} from '../index.ts';

const compiledPresets = getAllPresetsWithCompiledJsx().jsxPresets;

function galleryExportDoc(id: string) {
  const p = compiledPresets.find((x) => x.id === id)!;
  return withPresetDoc({ ...p, css: p.compiledCss || p.css }, () => 1, () => prepareExportDoc(getEngineState().doc, true));
}

describe('send links for built-in widgets', () => {
  it('sends Daybloom to phones without the new gallery entry', async () => {
    const doc = galleryExportDoc('daybloom');
    expect(builtinPresetIdFor(doc)).toBeNull();
    const info = await buildSendInfo(doc, builtinPresetIdFor(doc));
    expect(info.link).toContain('#w=');
    expect(info.link.length).toBeLessThan(2300);
  });

  it.each(JSX_PRESETS.filter(p => !p.portableLink))('names $id by id so its link fits a QR code', async (p) => {
    const doc = galleryExportDoc(p.id);
    expect(builtinPresetIdFor(doc), p.id).toBe(p.id);
    const info = await buildSendInfo(doc, p.id);
    expect(info.link).toMatch(new RegExp(`#p=${p.id}$`));
    expect(info.deepLink).toBe(`alloy://import#p=${p.id}`);
    expect(info.link.length).toBeLessThan(2300);
  });

  it('keeps a preset wallpaper a wallpaper through gallery export and sharing', async () => {
    const doc = galleryExportDoc('mission_control');
    expect(doc.kind).toBe('wallpaper');
    expect(doc.scaleMode).toBe('fill');
    expect((await buildSendInfo(doc, 'mission_control')).size).toBe('Wallpaper');
  });

  it('keeps the full document link for an edited widget', async () => {
    const doc = galleryExportDoc('horizon');
    const edited = { ...doc, root: { ...doc.root, children: doc.root.children.slice(1) } };
    expect(builtinPresetIdFor(edited)).toBeNull();
    expect(builtinPresetIdFor({ ...doc, name: 'My Horizon' })).toBeNull();
    const info = await buildSendInfo(edited, builtinPresetIdFor(edited));
    expect(info.link).toMatch(/#w=[A-Za-z0-9_-]+$/);
    expect(info.deepLink).toMatch(/^alloy:\/\/import#w=/);
  });
});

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
  it.each(JSX_PRESETS)('names $id by id so its link fits a QR code', async (p) => {
    const doc = galleryExportDoc(p.id);
    expect(builtinPresetIdFor(doc), p.id).toBe(p.id);
    const info = await buildSendInfo(doc, p.id);
    expect(info.link).toMatch(new RegExp(`#p=${p.id}$`));
    expect(info.deepLink).toBe(`alloy://import#p=${p.id}`);
    expect(info.link.length).toBeLessThan(2300);
  });

  it('keeps a tall widget in fit mode through gallery export and sharing', async () => {
    const doc = galleryExportDoc('mission_control');
    expect(doc.scaleMode).toBe('fit');
    expect(doc.kind).toBeUndefined();
    expect(doc.screens).toBeUndefined();
    expect(doc.defaultScreen).toBeUndefined();
    expect((await buildSendInfo(doc, 'mission_control')).size).toBe('4×4');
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

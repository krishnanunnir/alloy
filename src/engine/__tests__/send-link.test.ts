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

// The Gallery's "Send to phone" path (src/site/shared.ts).
function galleryExportDoc(id: string) {
  const p = getAllPresetsWithCompiledJsx().jsxPresets.find((x) => x.id === id)!;
  return withPresetDoc({ ...p, css: p.compiledCss || p.css }, () => 1, () => prepareExportDoc(getEngineState().doc, true));
}

describe('send links for built-in widgets', () => {
  it('names every unchanged built-in preset by id, so each one fits a QR code', async () => {
    for (const p of JSX_PRESETS) {
      const doc = galleryExportDoc(p.id);
      expect(builtinPresetIdFor(doc), p.id).toBe(p.id);
      const info = await buildSendInfo(doc, p.id);
      expect(info.link).toMatch(new RegExp(`#p=${p.id}$`));
      expect(info.deepLink).toBe(`alloy://import#p=${p.id}`);
      expect(info.link.length).toBeLessThan(2300);
    }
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

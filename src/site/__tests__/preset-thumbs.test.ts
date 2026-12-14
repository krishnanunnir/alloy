import { describe, expect, it } from 'vitest';
import { JSX_PRESETS } from '../../engine/jsx-presets.ts';
import { BUILTIN_WIDGETS } from '../preset-meta.ts';

describe('static widget metadata (preset-meta.ts)', () => {
  it('stays in sync with JSX_PRESETS (run `npm run build:thumbs` if stale)', () => {
    expect(BUILTIN_WIDGETS.map((w) => w.id)).toEqual(JSX_PRESETS.map((p) => p.id));
    for (const p of JSX_PRESETS) {
      const m = BUILTIN_WIDGETS.find((w) => w.id === p.id)!;
      if (p.kind === 'widget') expect(m.size, p.id).not.toBe('Wallpaper');
      if (p.kind === 'wallpaper') expect(m.size, p.id).toBe('Wallpaper');
      expect(m.name, p.id).toBe(p.name);
      expect(m.w, p.id).toBe(p.w);
      expect(m.h, p.id).toBe(p.h);
      expect(m.desc, p.id).toBe(p.desc || '');
    }
  });
});

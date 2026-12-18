import { describe, expect, it } from 'vitest';
import {
  lookToTheme, normalizeTheme, parseLookLink, parseThemeLink, readLook, starterThemes, themeLink, themeToLook,
  LOOK_LIMITS, type AlloyLook, type ThemePart,
} from '../theme.ts';
import { BUILTIN_LOOKS } from '../looks.ts';
import { JSX_PRESETS, PRESET_DOES } from '../jsx-presets.ts';
import fixture from '../../../docs/look-link-fixture.json';
import shippedLooks from '../../../app/src/main/assets/gallery/looks.json';
import shippedMeta from '../../../app/src/main/assets/gallery/meta.json';

const b64 = (x: unknown) => btoa(String.fromCharCode(...new TextEncoder().encode(JSON.stringify(x))))
  .replaceAll('+', '-').replaceAll('/', '_').replace(/=+$/, '');
const payload = (link: string) => JSON.parse(new TextDecoder().decode(
  Uint8Array.from(atob(link.split('#theme=')[1].replaceAll('-', '+').replaceAll('_', '/')), c => c.charCodeAt(0))));
const base: AlloyLook = { v: 2, name: 'Test', palette: 'Dusk', widgets: [] };

describe('look v2', () => {
  it('converts v1 to v2 and back without losing anything visible', () => {
    const themes = [...starterThemes, normalizeTheme({ name: '夕暮れ 🌅', wall: 2, seed: 0, horizon: 66, wallPalette: 'Matcha',
      widget: 2, hours: 1, weather: 1, player: 1, opacity: 50, clockPalette: 'Coast', musicPalette: 'Iris',
      finish: 'ink', iconsRadius: 0, iconsWeight: 10, variation: 0, iconsPalette: 'Sepia', appColors: false,
      overrides: { spotify: { palette: 'Matcha', radius: 0, weight: 15, finish: 'ink', color: '#010203' } } })];
    for (const t of themes) {
      const look = themeToLook(t);
      expect(readLook(look)).toEqual(look);
      expect(lookToTheme(look)).toEqual(t);
      expect(parseLookLink(themeLink(t))).toEqual(look);
    }
    const hidden = normalizeTheme({ clockHidden: true, musicHidden: true });
    expect(themeToLook(hidden).widgets).toEqual([]);
    expect(lookToTheme(themeToLook(hidden))).toEqual(hidden);
  });

  it('emits v1 whenever v1 can hold the look, so released apps open it', () => {
    for (const t of starterThemes) {
      const link = themeLink(themeToLook(t), ['icons']);
      expect(link).toBe(themeLink(t, ['icons']));
      expect(payload(link).v).toBe(1);
      expect(parseThemeLink(link)).toEqual({ ...t, parts: ['icons'] });
    }
    const groove = BUILTIN_LOOKS.find(l => l.id === 'groove')!.look;
    const link = themeLink(groove);
    expect(payload(link).v).toBe(2);
    expect(parseLookLink(link)).toEqual(groove);
    expect(parseThemeLink(link)).toBeNull(); // Theme Studio can't hold preset pieces
    // Player before clock, or different opacities, need v2.
    const v1 = themeToLook(starterThemes[0]);
    expect(payload(themeLink({ ...v1, widgets: [...v1.widgets].reverse() })).v).toBe(2);
    expect(payload(themeLink({ ...v1, widgets: [v1.widgets[0], { player: 0, opacity: 60 }] })).v).toBe(2);
  });

  it('decodes the shared fixture link the same way the app does', () => {
    expect(parseLookLink(fixture.link)).toEqual(fixture.look);
    const { parts, ...look } = fixture.look;
    expect(themeLink(look as AlloyLook, parts as ThemePart[])).toBe(fixture.link);
  });

  it('rejects bad input at the boundary', () => {
    const icons = themeToLook(starterThemes[0]).icons!;
    const bad: unknown[] = [
      { ...base, v: 3 }, { ...base, name: '' }, { ...base, name: 'x'.repeat(49) }, { ...base, name: 'a\nb' },
      { ...base, palette: 'constructor' }, { ...base, extra: 1 }, { ...base, widgets: undefined },
      { ...base, widgets: Array(13).fill({ preset: 'horizon' }) },
      { ...base, widgets: [{ preset: '../x' }] }, { ...base, widgets: [{ preset: 'horizon', size: '9x9' }] },
      { ...base, widgets: [{ preset: 'horizon', extra: 1 }] }, { ...base, widgets: [{}] }, { ...base, widgets: ['horizon'] },
      { ...base, widgets: [{ clock: 3, hours: 0, weather: 0, opacity: 92 }] },
      { ...base, widgets: [{ clock: 0, hours: 0, weather: 0 }] },
      { ...base, widgets: [{ player: 0, opacity: 92 }, { player: 1, opacity: 92 }] },
      { ...base, widgets: [{ w: 'short' }] }, { ...base, widgets: [{ w: 'a+b/c=====' }] },
      { ...base, wallpaper: { preset: 'horizon', scene: 0 } }, { ...base, wallpaper: { scene: 0, seed: 0, horizon: 0 } },
      { ...base, icons: { ...icons, finish: 'glitter' } }, { ...base, icons: { ...icons, appColors: undefined } },
      { ...base, icons: { ...icons, overrides: { '../x': {} } } },
      { ...base, icons: { ...icons, overrides: Object.fromEntries(Array.from({ length: 65 }, (_, i) => [`a${i}`, { radius: 1 }])) } },
    ];
    for (const x of bad) {
      expect(() => readLook(x)).toThrow();
      expect(parseLookLink('#theme=' + b64(x))).toBeNull();
    }
    expect(parseLookLink('#theme=' + b64({ ...base, widgets: [{ w: 'a'.repeat(LOOK_LIMITS.link) }] }))).toBeNull();
    expect(() => themeLink({ ...base, widgets: [{ w: 'a'.repeat(LOOK_LIMITS.link) }] })).toThrow();
    expect(parseLookLink('#theme=' + b64(base))).toEqual(base);
  });
});

describe('built-in looks and preset tags', () => {
  const presets = new Map(JSX_PRESETS.map(p => [p.id, p]));
  // Same rule as sizeLabel in core.js: a tall preset without a kind is a wallpaper.
  const isWall = (id: string) => { const p = presets.get(id); return !!p && (p.kind === 'wallpaper' || (p.kind !== 'widget' && p.h >= 600)); };
  it('tags every preset from the fixed vocabulary', () => {
    for (const p of JSX_PRESETS) {
      expect(p.does, p.id).toBeDefined();
      for (const d of p.does!) expect(PRESET_DOES).toContain(d);
      if (p.look) expect(BUILTIN_LOOKS.map(l => l.id), p.id).toContain(p.look);
    }
  });
  it('builds every look from real presets of the right kind, and is valid v2', () => {
    expect(new Set(BUILTIN_LOOKS.map(l => l.id)).size).toBe(BUILTIN_LOOKS.length);
    for (const { id, look } of BUILTIN_LOOKS) {
      expect(readLook(look)).toEqual(look);
      expect(parseLookLink(themeLink(look))).toEqual(look);
      const wall = look.wallpaper;
      if (wall && 'preset' in wall) expect(isWall(wall.preset), id).toBe(true);
      for (const w of look.widgets) {
        if ('preset' in w) {
          expect(presets.has(w.preset) && !isWall(w.preset), `${id}: ${w.preset}`).toBe(true);
        }
      }
    }
    // A preset tagged with a look is in that look.
    for (const p of JSX_PRESETS.filter(p => p.look)) {
      const look = BUILTIN_LOOKS.find(l => l.id === p.look)!.look;
      const ids = [...look.widgets.map(w => 'preset' in w && w.preset), look.wallpaper && 'preset' in look.wallpaper && look.wallpaper.preset];
      expect(ids, p.id).toContain(p.id);
    }
  });
  it('ships the same looks and tags in the app assets', () => {
    expect(shippedLooks).toEqual(JSON.parse(JSON.stringify(BUILTIN_LOOKS)));
    const meta: Record<string, unknown> = shippedMeta;
    for (const p of JSX_PRESETS) expect(meta[p.id], p.id).toEqual({ does: p.does, ...(p.look ? { look: p.look } : {}) });
  });
});

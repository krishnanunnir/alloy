import { describe, expect, it } from 'vitest';
import type { AlloyTheme } from '../../engine/theme.ts';
import { activePalette, addSaved, crc32, MAX_OVERRIDES, readSaved, resetPart, SAVE_KEY, searchIcons, setOverride, withPalette, zip } from '../lib.ts';

const base = {
  v: 1, name: 'Afterglow', palette: 'Dusk', wall: 0, seed: 812, horizon: 53, widget: 0, hours: 0, weather: 0, player: 0,
  opacity: 92, clockHidden: false, musicHidden: false, finish: 'porcelain', iconsRadius: 30, iconsWeight: 20, variation: 100, overrides: {},
} as AlloyTheme;

describe('palettes', () => {
  it('falls back from icon to pack to theme', () => {
    let t = withPalette(base, 'icons', 'Coast');
    expect(activePalette(t, 'icons', 'spotify')).toBe('Coast');
    expect(activePalette(t, 'wall')).toBe('Dusk');
    t = setOverride(t, 'spotify', 'palette', 'Matcha');
    expect(activePalette(t, 'icons', 'spotify')).toBe('Matcha');
    expect('iconsPalette' in withPalette(t, 'icons', undefined)).toBe(false);
  });
});

describe('overrides', () => {
  it('removes empty entries and caps new icons', () => {
    let t = setOverride(base, 'gmail', 'radius', 10);
    expect(t.overrides.gmail).toEqual({ radius: 10 });
    t = setOverride(t, 'gmail', 'radius', undefined);
    expect(t.overrides).toEqual({});
    for (let i = 0; i < MAX_OVERRIDES + 3; i++) t = setOverride(t, 'a' + i, 'weight', 15);
    expect(Object.keys(t.overrides)).toHaveLength(MAX_OVERRIDES);
    expect(setOverride(t, 'a0', 'finish', 'ink').overrides.a0).toEqual({ weight: 15, finish: 'ink' });
  });
});

describe('resetPart', () => {
  it('restores only the chosen part', () => {
    const t = { ...withPalette(base, 'wall', 'Coast'), seed: 5, widget: 2, overrides: { gmail: { radius: 4 } } } as AlloyTheme;
    const wall = resetPart(t, base, 'wall');
    expect(wall.seed).toBe(812);
    expect('wallPalette' in wall).toBe(false);
    expect(wall.widget).toBe(2);
    expect(resetPart(t, base, 'icons', 'gmail').overrides).toEqual({});
    expect(resetPart(t, base, 'clock').widget).toBe(0);
  });
});

describe('saved themes', () => {
  it('replaces by name and survives bad storage', () => {
    const list = addSaved(addSaved([], base), { ...base, name: 'Two' });
    expect(addSaved(list, { ...base, seed: 1 }).map(t => [t.name, t.seed])).toEqual([['Afterglow', 1], ['Two', 812]]);
    const store = (v: string) => ({ getItem: (k: string) => (k === SAVE_KEY ? v : null) });
    expect(readSaved(store('{bad'), x => x as AlloyTheme)).toEqual([]);
    expect(readSaved(store('{"a":1}'), x => x as AlloyTheme)).toEqual([]);
    expect(readSaved(store(JSON.stringify(list)), x => ({ ...(x as AlloyTheme), v: 1 }))).toHaveLength(2);
  });
});

describe('zip', () => {
  it('writes a readable store-only archive', () => {
    const data = new TextEncoder().encode('hello');
    expect(crc32(data)).toBe(0x3610a686);
    const out = zip([{ name: 'a.svg', data }, { name: 'b/c.svg', data }]);
    const v = new DataView(out.buffer);
    expect(v.getUint32(0, true)).toBe(0x04034b50);
    const end = out.length - 22;
    expect(v.getUint32(end, true)).toBe(0x06054b50);
    expect(v.getUint16(end + 10, true)).toBe(2);
    const dir = v.getUint32(end + 16, true);
    expect(v.getUint32(dir, true)).toBe(0x02014b50);
    expect(new TextDecoder().decode(out.slice(30 + 5, 30 + 5 + 5))).toBe('hello');
  });
});

describe('searchIcons', () => {
  it('ranks earlier matches first and keeps order otherwise', () => {
    expect(searchIcons(['google_maps', 'maps_me', 'gmail'], 'maps')).toEqual(['maps_me', 'google_maps']);
    expect(searchIcons(['b', 'a'], ' ')).toEqual(['b', 'a']);
  });
});

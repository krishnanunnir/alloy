import { describe, expect, it } from 'vitest';
import { iconThemeFor, parseLookLink, starterThemes, themeLink, themeToLook, type AlloyLook } from '../../engine/theme.ts';
import { BUILTIN_LOOKS } from '../../engine/looks.ts';
import fixture from '../../../docs/look-link-fixture.json';
import {
  addSaved, addWidget, blankLook, builtinLook, crc32, cssUrl, DEFAULT_CLOCK, DEFAULT_PLAYER, hasPiece, lookFileUrlFromHash, lookFromUrl, lookHash, lookTheme,
  MAX_OVERRIDES, moveWidget, OLD_SAVE_KEY, readSaved, removeWidget, replaceWidget, SAVE_KEY, searchIcons, selAfterRemove,
  selForParts, setOverride, setPiece, withPalette, zip,
} from '../look.ts';

const groove = () => builtinLook('groove')!;

describe('pieces', () => {
  it('adds, reorders and removes widgets within the v2 limits', () => {
    let look = addWidget(groove(), { preset: 'vinyl_deck' });
    look = addWidget(look, DEFAULT_CLOCK, 0);
    expect(look.widgets.map(w => ('preset' in w ? w.preset : 'clock'))).toEqual(['clock', 'pop_groove_clock', 'pop_groove_tape', 'vinyl_deck']);
    expect(() => addWidget(look, DEFAULT_CLOCK)).toThrow(/one theme clock/);
    look = addWidget(look, DEFAULT_PLAYER);
    expect(() => addWidget(look, DEFAULT_PLAYER)).toThrow(/one music player/);
    look = moveWidget(look, 0, 99);
    expect('clock' in look.widgets[4]).toBe(true);
    look = moveWidget(look, 4, -3);
    expect('clock' in look.widgets[0]).toBe(true);
    look = removeWidget(look, 0);
    expect(look.widgets).toHaveLength(4);
    expect(replaceWidget(look, 0, { preset: 'horizon' }).widgets[0]).toEqual({ preset: 'horizon' });
    let full = blankLook();
    for (let i = 0; i < 12; i++) full = addWidget(full, { preset: 'horizon' });
    expect(() => addWidget(full, { preset: 'horizon' })).toThrow(/at most 12/);
    // The original look is never changed in place.
    expect(groove().widgets).toHaveLength(2);
  });

  it('sets and removes the wallpaper and icons, and keeps a valid selection', () => {
    let look = setPiece(groove(), 'wallpaper', { scene: 1, seed: 3, horizon: 40 });
    expect(look.wallpaper).toEqual({ scene: 1, seed: 3, horizon: 40 });
    look = setPiece(look, 'wallpaper', undefined);
    expect('wallpaper' in look).toBe(false);
    expect(hasPiece(look, 'wallpaper')).toBe(false);
    expect(selAfterRemove(look, 1)).toBe(1);
    expect(selAfterRemove(removeWidget(look, 1), 1)).toBe(0);
    expect(selAfterRemove(look, 'wallpaper')).toBe('icons');
    expect(selAfterRemove(blankLook(), 0)).toBeNull();
    expect(hasPiece(look, 2)).toBe(false);
  });

  it('draws icons and stills through the theme renderers', () => {
    const look = themeToLook(starterThemes[1]);
    const t = lookTheme(look);
    expect(t.wall).toBe(1);
    expect(iconThemeFor(t, 'gmail')).toEqual(iconThemeFor(starterThemes[1], 'gmail'));
    expect(lookTheme(blankLook()).finish).toBe('porcelain');
  });

  it('gives a piece its own palette or lets it follow the look', () => {
    const w = withPalette(DEFAULT_CLOCK, 'Matcha');
    expect(w.palette).toBe('Matcha');
    expect('palette' in withPalette(w, undefined)).toBe(false);
  });

  it('caps icon overrides and drops empty ones', () => {
    let icons = groove().icons!;
    icons = setOverride(icons, 'gmail', 'radius', 10);
    expect(icons.overrides.gmail).toEqual({ radius: 10 });
    expect(setOverride(icons, 'gmail', 'radius', undefined).overrides).toEqual({});
    for (let i = 0; i < MAX_OVERRIDES + 3; i++) icons = setOverride(icons, 'a' + i, 'weight', 15);
    expect(Object.keys(icons.overrides)).toHaveLength(MAX_OVERRIDES);
  });
});

describe('links', () => {
  it('names an unchanged built-in look by id and round-trips every other look', () => {
    for (const b of BUILTIN_LOOKS) {
      expect(lookHash(b.look)).toBe('#look=' + b.id);
      expect(lookFromUrl('https://x/studio#look=' + b.id)).toEqual(b.look);
    }
    const edited = addWidget(groove(), { preset: 'vinyl_deck' });
    const hash = lookHash(edited);
    expect(hash).toMatch(/^#theme=/);
    expect(lookFromUrl('https://x/studio' + hash)).toEqual(edited);
    expect(lookFromUrl('https://x/studio#look=nope')).toBeNull();
    expect(lookFromUrl('https://x/studio#w=abc')).toBeNull();
  });

  it('detects #look=<file-url> links separately from built-in look ids', () => {
    expect(lookFileUrlFromHash('https://x/studio#look=https://example.com/look.json')).toBe('https://example.com/look.json');
    expect(lookFileUrlFromHash('https://x/studio#look=http://192.168.1.1/look.json')).toBe('http://192.168.1.1/look.json');
    // Built-in look ids are not file URLs.
    expect(lookFileUrlFromHash('https://x/studio#look=groove')).toBeNull();
    expect(lookFileUrlFromHash('https://x/studio#theme=abc')).toBeNull();
    expect(lookFileUrlFromHash('https://x/studio#w=abc')).toBeNull();
    expect(lookFileUrlFromHash('https://x/studio')).toBeNull();
  });

  it('opens old /themes v1 links and v2 links, including the published fixture', () => {
    const v1 = themeLink(starterThemes[2], ['icons']);
    const old = lookFromUrl(v1.replace('https://alloy.vulcanlauncher.dev/open', 'https://alloy.vulcanlauncher.dev/studio'))!;
    expect(old.name).toBe('Blue hour');
    expect(old.parts).toEqual(['icons']);
    expect(selForParts(old, old.parts)).toBe('icons');
    const v2 = lookFromUrl(fixture.link)!;
    expect(v2).toEqual(parseLookLink(fixture.link));
    expect(v2.widgets.length).toBeGreaterThan(0);
    expect(selForParts(v2)).toBe(0);
    expect(selForParts(blankLook())).toBeNull();
  });
});

describe('saved looks', () => {
  it('keeps Theme Studio saves, replaces by name and survives bad storage', () => {
    const a: AlloyLook = { ...groove(), name: 'Mine' };
    const list = addSaved(addSaved([], a), { ...a, name: 'Two' });
    expect(addSaved(list, { ...a, palette: 'Coast' }).map(l => [l.name, l.palette])).toEqual([['Mine', 'Coast'], ['Two', 'Candy Shop']]);
    const store = (v: Record<string, string>) => ({ getItem: (k: string) => v[k] ?? null });
    expect(readSaved(store({ [SAVE_KEY]: '{bad' }))).toEqual([]);
    expect(readSaved(store({ [SAVE_KEY]: JSON.stringify([...list, { v: 2 }]) }))).toHaveLength(2);
    const old = readSaved(store({ [SAVE_KEY]: JSON.stringify(list), [OLD_SAVE_KEY]: JSON.stringify([{ ...starterThemes[1], name: 'Two' }, starterThemes[2]]) }));
    expect(old.map(l => l.name)).toEqual(['Two', 'Mine', 'Blue hour']);
    expect(old[0].palette).toBe('Candy Shop');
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
    expect(v.getUint32(v.getUint32(end + 16, true), true)).toBe(0x02014b50);
    expect(new TextDecoder().decode(out.slice(30 + 5, 30 + 5 + 5))).toBe('hello');
  });
});

describe('searchIcons', () => {
  it('ranks earlier matches first and keeps order otherwise', () => {
    expect(searchIcons(['google_maps', 'maps_me', 'gmail'], 'maps')).toEqual(['maps_me', 'google_maps']);
    expect(searchIcons(['b', 'a'], ' ')).toEqual(['b', 'a']);
  });
});

describe('cssUrl', () => {
  it('escapes quotes, backslashes and newlines inside double-quoted CSS url()', () => {
    expect(cssUrl('https://example.com/a.png')).toBe('url("https://example.com/a.png")');
    expect(cssUrl('https://example.com/a"b\\c\nd\re')).toBe('url("https://example.com/a%22b%5Cc%0Ad%0De")');
  });
});

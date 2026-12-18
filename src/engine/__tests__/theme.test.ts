import { describe, expect, it } from 'vitest';
import { iconThemeFor, themedIcon, themeToLook, lookFileLink, lookToTheme, normalizeTheme, parseLookLink, parseThemeLink, readLook, starterThemes, themeLink } from '../theme.ts';
import { renderWallpaper, resolveRecipe, scenes } from '../wallpapers.ts';
import { defaultAppColor, iconPalettes, type IconPalette } from '../icon-palettes.ts';

describe('theme recipes', () => {
  it('opens all starters in either editor or the Android bridge', () => {
    for (const t of starterThemes) {
      expect(t.appColors).toBe(true);
      expect(parseThemeLink(themeLink({ ...t, appColors: false }))?.appColors).toBe(false);
      const link = themeLink(t);
      expect(parseThemeLink(link)).toEqual(t);
      expect(parseThemeLink('alloy://import' + new URL(link).hash)).toEqual(t);
      expect(parseThemeLink(new URL(link).hash)).toEqual(t);
    }
  });
  it('keeps older palette-based exports in palette mode', () => {
    expect(normalizeTheme({v:1, variation:100}).appColors).toBe(false);
  });
  it('preserves independent settings, unicode and zero values', () => {
    const t = normalizeTheme({ name:'夕暮れ 🌅', wall:2, seed:0, clockHidden:true, variation:0,
      iconsPalette:'Dusk', overrides:{spotify:{palette:'Matcha',radius:0,weight:15,finish:'ink'}} });
    expect(parseThemeLink(themeLink(t))).toEqual(t);
    expect(iconThemeFor(t,'spotify')).toMatchObject({style:'ink',radius:0,weight:1.5});
    expect(iconPalettes.Matcha).toContain(iconThemeFor(t,'spotify').accent);
    expect(iconPalettes.Dusk).toContain(iconThemeFor(t,'instagram').accent);
  });
  it('repairs local drafts but rejects invalid shared settings', () => {
    expect(normalizeTheme({ wall:-1, finish:'invalid', seed:1e8 })).toEqual(starterThemes[0]);
    for (const obj of [{v:0}, {v:1,wall:-1}, {v:1,seed:'0'}, {v:1,wallPalette:'constructor'},
      {v:1,overrides:{'../escape':{}}}, {v:1, overrides:{spotify:{radius:51}}},
      {v:1,overrides:Object.fromEntries(Array.from({length:65},(_,i)=>[i,{radius:1}]))}]) {
      expect(parseThemeLink('#theme='+btoa(JSON.stringify(obj)).replaceAll('+','-').replaceAll('/','_').replace(/=+$/, ''))).toBeNull();
    }
    expect(parseThemeLink('#theme='+'a'.repeat(24577))).toBeNull();
  });
  it('renders each scene reproducibly across palettes with safe defaults', () => {
    expect(renderWallpaper()).toEqual(renderWallpaper(resolveRecipe({ ratio:NaN,seed:-1 })));
    for (const scene of scenes) {
      for (const palette of Object.keys(iconPalettes) as IconPalette[]) {
        const input = {scene,palette,seed:0};
        const svg = renderWallpaper(input);
        expect(svg).not.toMatch(/NaN|undefined|Infinity/);
        expect(svg === renderWallpaper(input)).toBe(true);
        expect(svg !== renderWallpaper({...input,seed:1})).toBe(true);
      }
    }
  });
});

// Same cases as ThemeCodecTest.appDefaultsUseBrandColors.
it('uses brand colors for app defaults, with hand picks first', () => {
  expect(defaultAppColor('spotify')).toBe('#1db954'); // hand pick beats Simple Icons #1ed760
  expect(defaultAppColor('udemy')).toBe('#a435f0'); // Simple Icons
  expect(defaultAppColor('dazn')).toBe('#26946b'); // near-white #f8f8f5 dropped: Sorbet fallback
  expect(defaultAppColor('medium')).toBe('#25252a'); // #000000 softened
  expect(defaultAppColor('not_a_real_app')).toBe('#58793a');
  expect(defaultAppColor('themed_icon_calendar_7')).toBe('#4285f4');
});

it('keeps app defaults independent of the theme, honors manual overrides and resets safely', () => {
  const t = normalizeTheme({ appColors: true, overrides: { spotify: {color:'#010203'} } });
  expect(iconThemeFor(t,'spotify').accent).toBe('#010203');
  expect(iconThemeFor(t,'gmail').accent).toBe('#ea4335');
  expect(iconThemeFor(t,'other').accent).toBe(iconThemeFor({...t,palette:'Matcha',variation:0},'other').accent);
  expect(parseThemeLink(themeLink(t))).toEqual(t);
  expect(normalizeTheme({overrides:{bad:{color:'url(x)'}}}).overrides).toEqual({});
  expect(normalizeTheme({})).toEqual(starterThemes[0]);
});

describe('theme link parts', () => {
  const t = starterThemes[1];
  it('round-trips a subset in the query and leaves plain links whole', () => {
    const plain = themeLink(t);
    expect(plain).not.toContain('?');
    expect(parseThemeLink(plain)?.parts).toBeUndefined();
    const link = themeLink(t, ['icons', 'wallpaper']);
    expect(link).toBe(plain.replace('/open#', '/open?parts=wallpaper,icons#'));
    const back = parseThemeLink(link)!;
    expect(back.parts).toEqual(['wallpaper', 'icons']);
    const { parts, ...theme } = back;
    expect(theme).toEqual(t);
    expect(parseThemeLink('/themes?x=1&parts=icons%2Cclock#' + link.split('#')[1])?.parts).toEqual(['icons']);
  });
  it('treats an empty, unknown or complete list as all three', () => {
    const hash = '#' + themeLink(t).split('#')[1];
    for (const q of ['?parts=', '?parts=clock', '?other=icons', '?parts=wallpaper,widgets,icons']) {
      const back = parseThemeLink('/open' + q + hash);
      expect(back?.name).toBe(t.name);
      expect(back?.parts).toBeUndefined();
    }
    expect(themeLink(t, [])).toBe(themeLink(t));
  });
});

describe('picture and edited wallpapers, look files', () => {
  const sha = 'ab'.repeat(32);
  const look = (wallpaper: unknown) => ({ v: 2, name: 'A', palette: 'Dusk', widgets: [], wallpaper });

  it('reads an edited live wallpaper and a picture, and keeps them out of v1', () => {
    for (const w of [{ w: 'H4sIAAAAAAAA' }, { image: 'https://themes.example/wallpapers/full/a.jpg', sha256: sha }]) {
      const l = readLook({ ...look(w), icons: { finish: 'ink', radius: 0, weight: 10, variation: 0, appColors: true } });
      expect(l.wallpaper).toEqual(w);
      expect(lookToTheme(l)).toBeNull();
      expect(parseLookLink(themeLink(l))).toEqual(l);
    }
  });

  it('rejects bad pictures and edited wallpapers', () => {
    const url = 'https://themes.example/a.jpg';
    for (const w of [
      { image: 'http://themes.example/a.jpg', sha256: sha },
      { image: 'https://user:pw@themes.example/a.jpg', sha256: sha },
      { image: 'https://localhost/a.jpg', sha256: sha },
      { image: 'https://192.168.1.2/a.jpg', sha256: sha },
      { image: 'https://172.16.0.1/a.jpg', sha256: sha },
      { image: 'https://[::1]/a.jpg', sha256: sha },
      { image: 'https://nas.local/a.jpg', sha256: sha },
      { image: 'https://themes.example/' + 'a'.repeat(2049), sha256: sha },
      { image: url, sha256: 'AB'.repeat(32) },
      { image: url, sha256: 'ab'.repeat(31) },
      { image: url },
      { sha256: sha },
      { image: url, sha256: sha, extra: 1 },
      { w: 'short' },
      { w: 'H4sIAAAAAAAA', extra: 1 },
    ]) expect(() => readLook(look(w)), JSON.stringify(w)).toThrow();
  });

  it('builds look-file links', () => {
    const file = 'https://themes.example/looks/a.json';
    expect(lookFileLink(file)).toBe('https://alloy.vulcanlauncher.dev/open#look=' + file);
    expect(lookFileLink(file, ['widgets', 'icons'], 'alloy://import')).toBe('alloy://import?parts=widgets,icons#look=' + file);
    expect(lookFileLink(file, ['wallpaper', 'widgets', 'icons'])).toBe('https://alloy.vulcanlauncher.dev/open#look=' + file);
    for (const bad of ['http://themes.example/a.json', 'https://127.0.0.1/a.json', 'https://themes.example/' + 'a'.repeat(2048)]) {
      expect(() => lookFileLink(bad)).toThrow();
    }
  });
});

describe('icon styles in looks', () => {
  const style = { v: 1, name: 'Line', layers: [{ circle: [54, 54, 46], stroke: '#1d1d1f', width: 1.9 }, { glyph: { scale: 2.45, color: '#1d1d1f', width: [0.62, 0, 0] } }] };
  const glyph = { size: 24, shapes: [{ tag: 'circle' as const, attrs: { cx: '12', cy: '12', r: '8', fill: 'none', stroke: '#000' } }] };

  it('round-trips icons.style in v2 and iconStyle in v1, and v1 still holds it', () => {
    const t = { ...starterThemes[0], iconStyle: JSON.stringify(style) };
    expect(parseThemeLink(themeLink(t))).toEqual(t);
    const look = themeToLook(t);
    expect(look.icons?.style).toEqual(style);
    expect(lookToTheme(look)?.iconStyle).toBe(JSON.stringify(style));
    expect(parseLookLink(themeLink(look))).toEqual(look);
    expect(themeLink(look)).toBe(themeLink(t)); // a v1 link: older apps open it and draw the finish
    const v2 = { v: 2, name: 'Icons', palette: 'Dusk', widgets: [], icons: { finish: 'porcelain', radius: 30, weight: 20, variation: 100, appColors: true, style } };
    expect(readLook(v2).icons?.style).toEqual(style);
    expect(parseLookLink(themeLink(readLook(v2)))).toEqual(readLook(v2));
  });

  it('refuses a broken style and keeps old links working', () => {
    const bad = { ...style, layers: [] };
    expect(() => readLook({ v: 2, name: 'A', palette: 'Dusk', widgets: [], icons: { finish: 'ink', radius: 0, weight: 10, variation: 0, appColors: true, style: bad } })).toThrow();
    expect(parseThemeLink(themeLink({ ...starterThemes[0] }).replace(/#theme=.*/, '#theme=' + btoa(JSON.stringify({ v: 1, iconStyle: JSON.stringify(bad) }))))).toBeNull();
    expect(parseThemeLink(themeLink({ ...starterThemes[0] }).replace(/#theme=.*/, '#theme=' + btoa(JSON.stringify({ v: 1, iconStyle: 'not json' }))))).toBeNull();
    expect(normalizeTheme({ v: 1, iconStyle: 'not json' }).iconStyle).toBeUndefined();
    expect(parseThemeLink(themeLink(starterThemes[0]))?.iconStyle).toBeUndefined();
  });

  it('draws the style unless the icon has its own finish', () => {
    const t = { ...starterThemes[0], iconStyle: JSON.stringify(style), overrides: { spotify: { finish: 'ink' as const } } };
    expect(themedIcon(t, 'gmail', glyph)).toContain('r="46"');
    expect(themedIcon(t, 'spotify', glyph)).not.toContain('r="46"');
  });
});

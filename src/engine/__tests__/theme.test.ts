import { describe, expect, it } from 'vitest';
import { iconThemeFor, normalizeTheme, parseThemeLink, starterThemes, themeLink } from '../theme.ts';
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

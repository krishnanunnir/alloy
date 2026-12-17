import { describe, expect, it } from 'vitest';
import { parseThemeLink, starterThemes } from '../../engine/theme.ts';
import { navHtml, themesHref } from '../nav-html.ts';
import { BUILTIN_WIDGETS } from '../preset-meta.ts';
import {
  chipsFor, filterChip, galleryWallpapers, iconStyleTheme, LIVE_WALLPAPERS, partSendInfo,
  savedIconStyles, savedWallpapers, wallKind, WIDGETS,
} from '../shelves.ts';

describe('shelves', () => {
  it('splits built-in presets into widgets and live wallpapers', () => {
    expect(LIVE_WALLPAPERS.length + WIDGETS.length).toBe(BUILTIN_WIDGETS.length);
    expect(LIVE_WALLPAPERS.map((p) => p.id)).toContain('aurora_veil_wallpaper');
    expect(WIDGETS.some((p) => p.size === 'Wallpaper')).toBe(false);
    const walls = galleryWallpapers();
    expect(walls.filter((w) => w.live).length).toBe(LIVE_WALLPAPERS.length);
    expect(walls.filter((w) => !w.live).map((w) => w.name)).toEqual(['Stillwater', 'Petal press', 'Silk dunes']);
  });

  it('counts and filters chips', () => {
    const walls = galleryWallpapers();
    expect(chipsFor(walls, wallKind)).toEqual([
      { label: 'All', count: walls.length },
      { label: 'Live', count: LIVE_WALLPAPERS.length },
      { label: 'Still', count: 3 },
    ]);
    expect(filterChip(walls, wallKind, 'Still').every((w) => !w.live)).toBe(true);
    expect(filterChip(walls, wallKind, 'All')).toHaveLength(walls.length);
    expect(chipsFor(WIDGETS, (w) => w.size).map((c) => c.label)).toEqual(['All', '2×2', '4×1', '4×2', '4×4']);
  });

  it('lists each saved wallpaper and icon style once', () => {
    const [a, b] = starterThemes;
    const sameWall = { ...a, name: 'Copy', finish: 'ink' as const };
    const saved = savedWallpapers(
      [{ id: 'mine1', name: 'Mine', desc: '', size: 'Wallpaper' }, { id: 'w', name: 'Clock', desc: '', size: '4×2' }],
      [a, sameWall, b],
    );
    expect(saved.map((w) => [w.name, w.live])).toEqual([['Mine', true], ['Afterglow', false], ['Flower market', false]]);
    expect(savedIconStyles([a, { ...a, name: 'Twin' }, sameWall]).map((t) => t.name)).toEqual(['Afterglow', 'Copy']);
    // A different per-app color is a different icon style.
    expect(savedIconStyles([a, { ...a, overrides: { gmail: { color: '#112233' } } }])).toHaveLength(2);
  });

  it('sends one part of a theme', () => {
    const t = iconStyleTheme('glaze', 'Coast');
    const info = partSendInfo(t, 'icons', t.name, 'Glaze · Coast');
    expect(info.kind).toBe('Icons');
    expect(info.deepLink).toBe('alloy://import?parts=icons#' + info.link.split('#')[1]);
    const back = parseThemeLink(info.link)!;
    expect(back.parts).toEqual(['icons']);
    expect([back.finish, back.iconsPalette, back.appColors]).toEqual(['glaze', 'Coast', false]);
    expect(parseThemeLink(partSendInfo(starterThemes[2], 'wallpaper', 'Silk dunes', '').link)?.parts).toEqual(['wallpaper']);
  });

  it('marks the current page in the nav and opens Theme Studio on icons', () => {
    expect(navHtml('icons').match(/aria-current/g)).toHaveLength(1);
    expect(navHtml('icons')).toMatch(/href="\/icons" aria-current="page"/);
    expect(navHtml('home')).not.toMatch(/aria-current/);
    expect(parseThemeLink(themesHref(['icons']))?.parts).toEqual(['icons']);
  });
});

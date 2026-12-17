/**
 * Shelf data shared by Home, /wallpapers, /widgets and /icons: what each shelf lists, its filter chips,
 * and the theme links that carry one part. No DOM here, so it is tested on its own.
 */
import { iconPalettes, type IconPalette } from '../engine/icon-palettes.ts';
import type { IconTheme, VectorGlyph } from '../engine/icons.ts';
import { normalizeTheme, starterThemes, themedIcon, themeLink, type AlloyTheme } from '../engine/theme.ts';
import previewGlyphs from '../themes/preview-glyphs.json';
import { scenes } from '../engine/wallpapers.ts';
import { readSaved, uniquePart } from '../themes/lib.ts';
import { BUILTIN_WIDGETS, type BuiltinPresetMeta } from './preset-meta.ts';
import type { SendDialogInfo } from './send-dialog.ts';

/** Lawnicons glyphs in app/src/main/assets/icons/glyphs.json (a test keeps this in step). */
export const ICON_COUNT = 11460;
export const FINISHES: IconTheme['style'][] = ['porcelain', 'pals', 'glaze', 'press', 'ink', 'sticker', 'solid'];
export const PALETTE_COUNT = Object.keys(iconPalettes).length;
export const APP_COLORS = 'App colors';
export type IconChoice = IconPalette | typeof APP_COLORS;

export const isWallpaper = (p: { size: string }) => p.size === 'Wallpaper';
export const LIVE_WALLPAPERS = BUILTIN_WIDGETS.filter(isWallpaper);
export const WIDGETS = BUILTIN_WIDGETS.filter((p) => !isWallpaper(p));

/** "All" plus one chip per value, sorted (2×2 before 4×1, Live before Still), each with its count. */
export function chipsFor<T>(items: readonly T[], key: (x: T) => string): { label: string; count: number }[] {
  const counts = new Map<string, number>();
  for (const x of items) counts.set(key(x), (counts.get(key(x)) ?? 0) + 1);
  return [
    { label: 'All', count: items.length },
    ...[...counts].sort(([a], [b]) => a.localeCompare(b)).map(([label, count]) => ({ label, count })),
  ];
}
export const filterChip = <T>(items: readonly T[], key: (x: T) => string, chip: string): T[] =>
  chip === 'All' ? [...items] : items.filter((x) => key(x) === chip);

export const cap = (s: string) => s[0].toUpperCase() + s.slice(1);
const SCENE_DESC = ['Mountain lake', 'Flower market', 'Flowing dunes'];

export interface WallItem {
  id: string;
  name: string;
  desc: string;
  live: boolean;
  /** Saved in this browser. */
  mine: boolean;
  /** Still wallpapers come from a theme. */
  theme?: AlloyTheme;
}
export const wallKind = (w: WallItem) => (w.live ? 'Live' : 'Still');

const stillItem = (t: AlloyTheme, mine: boolean, i: number): WallItem => ({
  id: (mine ? 'saved-' : 'still-') + i,
  name: mine ? t.name : scenes[t.wall],
  desc: `${SCENE_DESC[t.wall]}, ${t.wallPalette ?? t.palette}.`,
  live: false,
  mine,
  theme: t,
});

/** Built-in live wallpapers, then the three still scenes in the starter themes' palettes. */
export function galleryWallpapers(): WallItem[] {
  return [
    ...LIVE_WALLPAPERS.map((p: BuiltinPresetMeta) => ({ id: p.id, name: p.name, desc: p.desc, live: true, mine: false })),
    ...starterThemes.map((t, i) => stillItem(t, false, i)),
  ];
}

/** Saved live-wallpaper documents, then each different still wallpaper among the saved themes. */
export function savedWallpapers(
  custom: readonly { id: string; name: string; desc: string; size: string }[],
  themes: AlloyTheme[],
): WallItem[] {
  return [
    ...custom.filter(isWallpaper).map((p) => ({ id: p.id, name: p.name, desc: p.desc, live: true, mine: true })),
    ...uniquePart(themes, 'wall').map((t, i) => stillItem(t, true, i)),
  ];
}

/** A starter theme dressed in one icon finish and palette (or each app's own color). */
export function iconStyleTheme(finish: IconTheme['style'], choice: IconChoice): AlloyTheme {
  const base = starterThemes[0];
  const colors = choice === APP_COLORS ? { appColors: true } : { appColors: false, palette: choice, iconsPalette: choice };
  return { ...base, ...colors, finish, name: `${cap(finish)} · ${choice}`, overrides: {} };
}

export function savedThemes(): AlloyTheme[] {
  let store: Storage | null = null;
  try { store = localStorage; } catch { /* blocked storage: nothing saved */ }
  return readSaved(store, normalizeTheme);
}
export const savedIconStyles = (themes: AlloyTheme[]) => uniquePart(themes, 'icons');

/** Send one part of a theme: the app opens it in that part's tab. */
export function partSendInfo(t: AlloyTheme, part: 'wallpaper' | 'icons', name: string, detail: string): SendDialogInfo {
  const link = themeLink(t, [part]);
  return {
    kind: part === 'wallpaper' ? 'Wallpaper' : 'Icons',
    name,
    size: detail,
    link,
    deepLink: link.replace('https://alloy.vulcanlauncher.dev/open', 'alloy://import'),
  };
}

export const svgUri = (svg: string) => 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(svg);

/** The eight preview icons (bundled, no fetch) drawn in a theme's icon style, as <img> tags. */
export function iconRow(t: AlloyTheme): string {
  const glyphs = previewGlyphs as unknown as Record<string, VectorGlyph>;
  return Object.keys(glyphs)
    .map((id) => {
      let svg = '';
      try { svg = themedIcon(t, id, glyphs[id]); } catch { /* a bad glyph shows as a gap */ }
      return svg ? `<img src="${svgUri(svg)}" alt="" width="48" height="48">` : '<span></span>';
    })
    .join('');
}

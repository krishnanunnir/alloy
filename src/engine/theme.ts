import { defaultAppColor, iconPalettes, paletteColor, type IconPalette } from './icon-palettes.ts';
import { renderIcon, type IconTheme, type VectorGlyph } from './icons.ts';
import { renderWallpaper, scenes } from './wallpapers.ts';

export interface IconOverride {
  palette?: IconPalette;
  finish?: IconTheme['style'];
  color?: string;
  radius?: number;
  weight?: number;
}

export interface AlloyTheme {
  v: 1;
  name: string;
  palette: IconPalette;
  wall: number;
  seed: number;
  horizon: number;
  wallPalette?: IconPalette;
  widget: number;
  hours: number;
  weather: number;
  player: number;
  opacity: number;
  clockHidden: boolean;
  musicHidden: boolean;
  clockPalette?: IconPalette;
  musicPalette?: IconPalette;
  finish: IconTheme['style'];
  iconsRadius: number;
  iconsWeight: number;
  variation: number;
  iconsPalette?: IconPalette;
  appColors?: boolean;
  overrides: Record<string, IconOverride>;
}

const defaults: AlloyTheme = {
  v: 1, name: 'Afterglow', palette: 'Dusk', wall: 0, seed: 812, horizon: 53,
  widget: 0, hours: 0, weather: 0, player: 0, opacity: 92,
  clockHidden: false, musicHidden: false, finish: 'porcelain', iconsRadius: 30,
  iconsWeight: 20, variation: 100, appColors: true, overrides: {},
};

export const starterThemes: AlloyTheme[] = [
  { ...defaults, overrides: {} },
  { ...defaults, name: 'Flower market', palette: 'Candy Shop', wall: 1, widget: 1, finish: 'pals', overrides: {} },
  { ...defaults, name: 'Blue hour', palette: 'Coast', wall: 2, widget: 2, finish: 'glaze', overrides: {} },
];

const finishes = ['porcelain', 'pals', 'glaze', 'ink', 'sticker', 'solid', 'press'];
const isRecord = (x: unknown): x is Record<string, unknown> =>
  !!x && typeof x === 'object' && !Array.isArray(x);
const isPalette = (x: unknown): x is IconPalette => typeof x === 'string' && Object.hasOwn(iconPalettes, x);
const isFinish = (x: unknown): x is IconTheme['style'] => typeof x === 'string' && finishes.includes(x);
const inRange = (x: unknown, min: number, max: number): x is number =>
  typeof x === 'number' && Number.isInteger(x) && x >= min && x <= max;

function readTheme(input: unknown, strict: boolean): AlloyTheme {
  const obj = isRecord(input) ? input : {};
  const theme = { ...defaults, overrides: {} } as AlloyTheme;
  function check(ok: boolean) {
    if (!ok && strict) throw Error('Invalid theme');
    return ok;
  }
  check(obj.v === 1);
  if (typeof obj.name === 'string' && obj.name.trim() && obj.name.length <= 48 && !/[\x00-\x1f]/.test(obj.name)) {
    theme.name = obj.name.trim();
  } else check(obj.name === undefined);
  for (const key of ['palette', 'wallPalette', 'clockPalette', 'musicPalette', 'iconsPalette'] as const) {
    const value = obj[key];
    if (isPalette(value)) theme[key] = value;
    else check(value === undefined);
  }
  if (isFinish(obj.finish)) theme.finish = obj.finish;
  else check(obj.finish === undefined);
  for (const key of ['clockHidden', 'musicHidden'] as const) {
    const value = obj[key];
    if (typeof value === 'boolean') theme[key] = value;
    else check(value === undefined);
  }
  for (const [key,min,max] of [
    ['wall',0,2], ['widget',0,2], ['hours',0,1], ['weather',0,1], ['player',0,1],
    ['seed',0,999999], ['horizon',38,66], ['opacity',50,100], ['iconsRadius',0,50],
    ['iconsWeight',10,30], ['variation',0,100],
  ] as const) {
    const value = obj[key];
    if (inRange(value,min,max)) theme[key] = value;
    else check(value === undefined);
  }
  // Older exported recipes omitted the flag in palette mode.
  if (typeof obj.appColors === 'boolean') theme.appColors = obj.appColors;
  else if (check(obj.appColors === undefined)) theme.appColors = !(obj.v === 1 && 'variation' in obj) && !theme.iconsPalette;
  if (isRecord(obj.overrides)) {
    const entries = Object.entries(obj.overrides);
    check(entries.length <= 64);
    for (const [id, value] of entries.slice(0, 64)) {
      if (!check(/^[a-zA-Z0-9_-]{1,128}$/.test(id) && !Object.hasOwn(Object.prototype, id)) || !isRecord(value)) {
        check(false);
        continue;
      }
      const item: IconOverride = {};
      if (typeof value.color === 'string' && /^#[0-9a-fA-F]{6}$/.test(value.color)) item.color = value.color;
      else check(value.color === undefined);
      if (isPalette(value.palette)) item.palette = value.palette;
      else check(value.palette === undefined);
      if (isFinish(value.finish)) item.finish = value.finish;
      else check(value.finish === undefined);
      if (inRange(value.radius,0,50)) item.radius = value.radius;
      else check(value.radius === undefined);
      if (inRange(value.weight,10,30)) item.weight = value.weight;
      else check(value.weight === undefined);
      if (Object.keys(item).length) theme.overrides[id] = item;
    }
  } else check(obj.overrides === undefined);
  return theme;
}

export const normalizeTheme = (input: unknown) => readTheme(input, false);

// A link may carry only some parts of a theme as `?parts=wallpaper,icons` before the hash. It stays outside the
// theme JSON because released apps refuse unknown arrays there; absent or unknown means all three.
export const THEME_PARTS = ['wallpaper', 'widgets', 'icons'] as const;
export type ThemePart = typeof THEME_PARTS[number];
function readParts(x: readonly unknown[] | undefined): ThemePart[] | undefined {
  const named = THEME_PARTS.filter(p => x?.includes(p));
  return named.length && named.length < THEME_PARTS.length ? named : undefined;
}

export function themeLink(t: AlloyTheme, parts?: readonly ThemePart[]): string {
  const bytes = new TextEncoder().encode(JSON.stringify(readTheme(t, true)));
  const payload = btoa(String.fromCharCode(...bytes)).replaceAll('+','-').replaceAll('/','_').replace(/=+$/, '');
  const only = readParts(parts);
  return 'https://alloy.vulcanlauncher.dev/open' + (only ? '?parts=' + only.join(',') : '') + '#theme=' + payload;
}

/** The theme, plus `parts` when the link names only some of them. */
export function parseThemeLink(url: string): (AlloyTheme & { parts?: ThemePart[] }) | null {
  if (url.length > 24576) return null;
  const payload = /#theme=([\w-]+)$/.exec(url)?.[1];
  if (!payload) return null;
  try {
    const bytes = Uint8Array.from(atob(payload.replaceAll('-','+').replaceAll('_','/')), c => c.charCodeAt(0));
    const theme: AlloyTheme & { parts?: ThemePart[] } = readTheme(JSON.parse(new TextDecoder('utf-8',{fatal:true}).decode(bytes)), true);
    const parts = readParts(/[?&]parts=([^&#]*)/.exec(url.split('#')[0])?.[1].replace(/%2C/gi, ',').split(','));
    if (parts) theme.parts = parts;
    return theme;
  } catch { return null; }
}

/** The theme's still wallpaper as SVG markup. */
export const themeWallpaper = (t: AlloyTheme) =>
  renderWallpaper({ scene: scenes[t.wall], palette: t.wallPalette ?? t.palette, seed: t.seed, horizon: t.horizon / 100 });

export function iconThemeFor(t: AlloyTheme, id: string): IconTheme {
  const item = Object.hasOwn(t.overrides, id) ? t.overrides[id] : undefined;
  return {
    style: item?.finish ?? t.finish,
    accent: item?.color ?? (t.appColors && !item?.palette ? defaultAppColor(id)
      : paletteColor(item?.palette ?? t.iconsPalette ?? t.palette, id, t.variation / 100)),
    radius: item?.radius ?? t.iconsRadius,
    weight: (item?.weight ?? t.iconsWeight) / 10,
  };
}

export function themedIcon(t: AlloyTheme, id: string, glyph: VectorGlyph): string {
  const index = [...id].reduce((n, c) => n + c.charCodeAt(0), 0) % 3;
  const pal = (['cat','bunny','frog'] as const)[index];
  return renderIcon({ ...glyph, pal }, iconThemeFor(t,id));
}

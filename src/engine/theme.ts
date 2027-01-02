import { defaultAppColor, iconPalettes, paletteColor, type IconPalette } from './icon-palettes.ts';
import { renderIcon, type IconTheme, type VectorGlyph } from './icons.ts';
import { parseIconStyle, renderStyledIcon, type IconStyle } from './icon-style.ts';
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
  /** An icon style (docs/ICON-STYLES.md) as its JSON text. Apps that predate styles ignore it and draw `finish`. */
  iconStyle?: string;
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
  if (typeof obj.iconStyle === 'string') {
    try { parseIconStyle(JSON.parse(obj.iconStyle)); theme.iconStyle = obj.iconStyle; } catch { check(false); }
  } else check(obj.iconStyle === undefined);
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

// ---------- Look v2 ----------
// A look is a set of pieces plus a palette. v1 links (AlloyTheme) stay valid and convert to v2; docs/LOOK-LINKS.md
// is the public contract. Readers reject unknown fields, so any new field needs a new `v`.

export type LookWallpaper =
  | { scene: number; seed: number; horizon: number; palette?: IconPalette }
  | { preset: string }
  /** An edited live wallpaper: the payload of a `#w=` link. */
  | { w: string }
  /** A picture the app downloads only while setting the look up; `sha256` is 64 lowercase hex digits. */
  | { image: string; sha256: string };
export type LookWidget =
  | { preset: string; size?: string }
  | { clock: number; hours: number; weather: number; opacity: number; palette?: IconPalette }
  | { player: number; opacity: number; palette?: IconPalette }
  /** An edited widget: the same payload a `#w=` link carries (gzipped vwgt JSON, base64url). */
  | { w: string };
export interface LookIcons {
  finish: IconTheme['style'];
  radius: number;
  weight: number;
  variation: number;
  palette?: IconPalette;
  appColors: boolean;
  overrides: Record<string, IconOverride>;
  /** Drawn instead of `finish` for every icon without its own finish override. */
  style?: IconStyle;
}
export interface AlloyLook {
  v: 2;
  name: string;
  palette: IconPalette;
  wallpaper?: LookWallpaper;
  widgets: LookWidget[];
  icons?: LookIcons;
}

export const LOOK_LIMITS = { link: 24576, widgets: 12, overrides: 64, name: 48, url: 2048, file: 18432 } as const;
const PRESET_ID = /^[a-z0-9_]{1,64}$/;
const DOC_PAYLOAD = /^[\w-]{8,}$/;

/**
 * Mirrors isSafeHttpsUrl in the app (model/SafeUrl.kt): https, a host, no credentials, not localhost/.local/.internal
 * or a literal private/reserved IP (incl. CGNAT, 0.0.0.0/8, 192.0.0.0/24, 198.18.0.0/15, multicast 224.0.0.0/4+,
 * IPv6 ULA fc00::/7 and IPv4-mapped IPv6 ::ffff:...), and at most LOOK_LIMITS.url characters.
 */
export function isSafeHttpsUrl(url: string): boolean {
  if (typeof url !== 'string') return false;
  const s = url.trim();
  if (!s || s.length > LOOK_LIMITS.url || !/^https:\/\//i.test(s)) return false;
  // Reject raw URL syntax Android's java.net.URI rejects before JS new URL() can normalize it.
  if (/[\u0000-\u0020\u007f"'<>\\]/.test(s)) return false;
  if (/^https:\/\/[^/?#]*@/i.test(s)) return false;
  let u: URL;
  try { u = new URL(s); } catch { return false; }
  const host = u.hostname.toLowerCase().replace(/\.$/, '');
  if (u.username || u.password || !host || host.includes('%') || /(^|\.)localhost$|\.local$|\.internal$/.test(host)) return false;
  // Mirror Android SafeUrl.kt: reject every bracketed IPv6 literal (incl. IPv4-mapped/translated forms).
  if (host.startsWith('[')) return false;
  // Reject non-canonical IPv4 literal forms (decimal, hex, octal, short dotted forms).
  if (/^\d{1,10}$/.test(host) || /^0x[0-9a-f]{1,8}$/i.test(host)) return false;
  if (host.includes('.')) {
    const parts = host.split('.');
    if (parts.every((p) => /^(?:0x[0-9a-f]+|\d+)$/i.test(p))) {
      if (parts.length !== 4) return false;
      for (const part of parts) {
        if (/^0x/i.test(part) || (part.length > 1 && part.startsWith('0'))) return false;
        const octet = Number(part);
        if (!Number.isInteger(octet) || octet < 0 || octet > 255) return false;
      }
    }
  }
  return !isPrivateOrReservedIp(host);
}

/**
 * True when `host` is a literal IP in a private, loopback, link-local, CGNAT, reserved or multicast range.
 * Covers IPv4 (incl. 0.0.0.0/8, 100.64.0.0/10 CGNAT, 192.0.0.0/24, 198.18.0.0/15, 224.0.0.0/4+) and
 * IPv6 (ULA fc00::/7, link-local fe80::/10, loopback ::1, IPv4-mapped ::ffff:0:0/96).
 */
export function isPrivateOrReservedIp(host: string): boolean {
  const h = host.toLowerCase().replace(/\.$/, '');
  // IPv6 literal (with or without brackets; URL.hostname keeps brackets for IPv6)
  const v6 = h.replace(/^\[|\]$/g, '');
  if (v6.includes(':')) {
    // IPv4-mapped IPv6: ::ffff:x.x.x.x (dotted) or ::ffff:hex:hex (URL-normalized hex form)
    const mapped = /^::ffff:(\d+\.\d+\.\d+\.\d+)$/.exec(v6);
    if (mapped) return isPrivateOrReservedIp(mapped[1]);
    const mappedHex = /^::ffff:([0-9a-f]{1,4}):([0-9a-f]{1,4})$/.exec(v6);
    if (mappedHex) {
      const hi = parseInt(mappedHex[1], 16), lo = parseInt(mappedHex[2], 16);
      const ip = `${hi >> 8}.${hi & 255}.${lo >> 8}.${lo & 255}`;
      return isPrivateOrReservedIp(ip);
    }
    // ULA fc00::/7, link-local fe80::/10, loopback ::1, unspecified ::, multicast ff00::/8
    if (/^(fc|fd)/.test(v6)) return true; // fc00::/7
    if (/^fe[89ab]/.test(v6)) return true; // fe80::/10
    if (v6 === '::1' || v6 === '::') return true;
    if (/^ff/.test(v6)) return true; // ff00::/8 multicast
    return false;
  }
  // IPv4 literal
  const parts = h.split('.');
  if (parts.length !== 4 || !parts.every((p) => /^\d{1,3}$/.test(p) && Number(p) <= 255)) return false;
  const [a, b, c] = parts.map(Number);
  if (a === 0) return true; // 0.0.0.0/8
  if (a === 10) return true; // 10.0.0.0/8
  if (a === 127) return true; // 127.0.0.0/8 loopback
  if (a === 169 && b === 254) return true; // 169.254.0.0/16 link-local
  if (a === 172 && b >= 16 && b <= 31) return true; // 172.16.0.0/12
  if (a === 192 && b === 168) return true; // 192.168.0.0/16
  if (a === 100 && b >= 64 && b <= 127) return true; // 100.64.0.0/10 CGNAT
  if (a === 192 && b === 0 && c === 0) return true; // 192.0.0.0/24 (IETF protocol assignments)
  if (a === 198 && (b === 18 || b === 19)) return true; // 198.18.0.0/15 benchmark
  if (a >= 224) return true; // 224.0.0.0/4 multicast + 240.0.0.0/4 reserved
  return false;
}

function readOverrides(x: unknown): Record<string, IconOverride> {
  // v1's strict reader already checks every override; reuse it.
  return readTheme({ v: 1, overrides: x }, true).overrides;
}

/** Strict v2 reader: anything unknown, out of range or too long throws. */
export function readLook(input: unknown): AlloyLook {
  const bad = () => { throw Error('Invalid look'); };
  const only = (o: Record<string, unknown>, keys: string[]) => Object.keys(o).every(k => keys.includes(k)) || bad();
  const int = (x: unknown, min: number, max: number) => (inRange(x, min, max) ? x : bad()) as number;
  const pal = (x: unknown) => (x === undefined || isPalette(x) ? x : bad()) as IconPalette | undefined;
  const opt = <T extends object>(o: T): T => Object.fromEntries(Object.entries(o).filter(([, v]) => v !== undefined)) as T;
  if (!isRecord(input) || input.v !== 2) bad();
  const o = input as Record<string, unknown>;
  only(o, ['v', 'name', 'palette', 'wallpaper', 'widgets', 'icons']);
  const raw = typeof o.name === 'string' ? o.name : '';
  const name = raw.trim();
  if (!name || raw.length > LOOK_LIMITS.name || /[\x00-\x1f]/.test(raw)) bad();
  const look: AlloyLook = { v: 2, name, palette: isPalette(o.palette) ? o.palette : bad() as never, widgets: [] };
  if (o.wallpaper !== undefined) {
    const w = isRecord(o.wallpaper) ? o.wallpaper : bad() as never;
    if ('preset' in w) {
      only(w, ['preset']);
      look.wallpaper = { preset: typeof w.preset === 'string' && PRESET_ID.test(w.preset) ? w.preset : bad() as never };
    } else if ('w' in w) {
      only(w, ['w']);
      look.wallpaper = { w: typeof w.w === 'string' && DOC_PAYLOAD.test(w.w) ? w.w : bad() as never };
    } else if ('image' in w) {
      only(w, ['image', 'sha256']);
      look.wallpaper = {
        image: typeof w.image === 'string' && isSafeHttpsUrl(w.image) ? w.image : bad() as never,
        sha256: typeof w.sha256 === 'string' && /^[0-9a-f]{64}$/.test(w.sha256) ? w.sha256 : bad() as never,
      };
    } else {
      only(w, ['scene', 'seed', 'horizon', 'palette']);
      look.wallpaper = opt({ scene: int(w.scene, 0, 2), seed: int(w.seed, 0, 999999), horizon: int(w.horizon, 38, 66), palette: pal(w.palette) });
    }
  }
  const widgets = Array.isArray(o.widgets) && o.widgets.length <= LOOK_LIMITS.widgets ? o.widgets : bad() as never;
  for (const x of widgets) {
    const w = isRecord(x) ? x : bad() as never;
    if ('preset' in w) {
      only(w, ['preset', 'size']);
      if (typeof w.preset !== 'string' || !PRESET_ID.test(w.preset)) bad();
      if (w.size !== undefined && !(typeof w.size === 'string' && /^[1-8]x[1-8]$/.test(w.size))) bad();
      look.widgets.push(opt({ preset: w.preset as string, size: w.size as string | undefined }));
    } else if ('clock' in w) {
      only(w, ['clock', 'hours', 'weather', 'opacity', 'palette']);
      look.widgets.push(opt({ clock: int(w.clock, 0, 2), hours: int(w.hours, 0, 1), weather: int(w.weather, 0, 1), opacity: int(w.opacity, 50, 100), palette: pal(w.palette) }));
    } else if ('player' in w) {
      only(w, ['player', 'opacity', 'palette']);
      look.widgets.push(opt({ player: int(w.player, 0, 1), opacity: int(w.opacity, 50, 100), palette: pal(w.palette) }));
    } else {
      only(w, ['w']);
      // The whole link is capped at LOOK_LIMITS.link; the app decodes the payload with its #w= caps.
      look.widgets.push({ w: typeof w.w === 'string' && DOC_PAYLOAD.test(w.w) ? w.w : bad() as never });
    }
  }
  if (look.widgets.filter(w => 'clock' in w).length > 1 || look.widgets.filter(w => 'player' in w).length > 1) bad();
  if (o.icons !== undefined) {
    const i = isRecord(o.icons) ? o.icons : bad() as never;
    only(i, ['finish', 'radius', 'weight', 'variation', 'palette', 'appColors', 'overrides', 'style']);
    look.icons = opt({
      finish: isFinish(i.finish) ? i.finish : bad() as never,
      radius: int(i.radius, 0, 50), weight: int(i.weight, 10, 30), variation: int(i.variation, 0, 100),
      palette: pal(i.palette),
      appColors: typeof i.appColors === 'boolean' ? i.appColors : bad() as never,
      overrides: i.overrides === undefined ? {} : readOverrides(i.overrides),
      style: i.style === undefined ? undefined : (() => { try { return parseIconStyle(i.style); } catch { return bad(); } })(),
    });
  }
  return look;
}

/** Every v1 theme as a v2 look. Settings of a hidden v1 widget are not part of the look and are dropped. */
export function themeToLook(input: AlloyTheme): AlloyLook {
  const t = readTheme(input, true);
  const p = (x?: IconPalette) => (x ? { palette: x } : {});
  const widgets: LookWidget[] = [];
  if (!t.clockHidden) widgets.push({ clock: t.widget, hours: t.hours, weather: t.weather, opacity: t.opacity, ...p(t.clockPalette) });
  if (!t.musicHidden) widgets.push({ player: t.player, opacity: t.opacity, ...p(t.musicPalette) });
  return {
    v: 2, name: t.name, palette: t.palette,
    wallpaper: { scene: t.wall, seed: t.seed, horizon: t.horizon, ...p(t.wallPalette) },
    widgets,
    icons: { finish: t.finish, radius: t.iconsRadius, weight: t.iconsWeight, variation: t.variation, ...p(t.iconsPalette), appColors: !!t.appColors, overrides: t.overrides,
      ...(t.iconStyle ? { style: parseIconStyle(JSON.parse(t.iconStyle)) } : {}) },
  };
}

/** The look as a v1 theme, or null when v1 can't hold it (no still, preset or edited pieces, missing parts, widget order). */
export function lookToTheme(input: AlloyLook): AlloyTheme | null {
  const l = readLook(input);
  const wall = l.wallpaper, icons = l.icons;
  if (!wall || !('scene' in wall) || !icons) return null;
  const clock = l.widgets.find(w => 'clock' in w) as Extract<LookWidget, { clock: number }> | undefined;
  const player = l.widgets.find(w => 'player' in w) as Extract<LookWidget, { player: number }> | undefined;
  const fits = l.widgets.length === [clock, player].filter(Boolean).length
    && (!clock || l.widgets[0] === clock) && (!clock || !player || clock.opacity === player.opacity);
  if (!fits) return null;
  return readTheme({
    v: 1, name: l.name, palette: l.palette,
    wall: wall.scene, seed: wall.seed, horizon: wall.horizon, wallPalette: wall.palette,
    widget: clock?.clock, hours: clock?.hours, weather: clock?.weather, clockPalette: clock?.palette, clockHidden: !clock,
    player: player?.player, musicPalette: player?.palette, musicHidden: !player, opacity: (clock ?? player)?.opacity,
    finish: icons.finish, iconsRadius: icons.radius, iconsWeight: icons.weight, variation: icons.variation,
    iconsPalette: icons.palette, appColors: icons.appColors, overrides: icons.overrides,
    iconStyle: icons.style && JSON.stringify(icons.style),
  }, true);
}

const encodePayload = (x: unknown) => {
  const bytes = new TextEncoder().encode(JSON.stringify(x));
  let bin = '';
  for (const b of bytes) bin += String.fromCharCode(b);
  return btoa(bin).replaceAll('+','-').replaceAll('/','_').replace(/=+$/, '');
};

/**
 * A share link for a theme or look. It is a v1 link whenever v1 can hold it, so released apps keep opening it,
 * and a v2 link only when it can't. Throws on invalid input or a link over LOOK_LIMITS.link.
 */
export function themeLink(t: AlloyTheme | AlloyLook, parts?: readonly ThemePart[]): string {
  if (!isRecord(t)) throw Error('Invalid theme');
  const v1 = t.v === 1 ? readTheme(t, true) : lookToTheme(t as AlloyLook);
  const only = readParts(parts);
  const link = 'https://alloy.vulcanlauncher.dev/open' + (only ? '?parts=' + only.join(',') : '') + '#theme=' + encodePayload(v1 ?? readLook(t));
  if (link.length > LOOK_LIMITS.link) throw Error('Look too large for a link');
  return link;
}

/**
 * A link to a look kept in a JSON file at `url` (`#look=`): short enough for a QR code however big the look is. The
 * file holds a v1 or v2 look as plain UTF-8 JSON of at most LOOK_LIMITS.file bytes. `base` is the page that opens it.
 */
export function lookFileLink(url: string, parts?: readonly ThemePart[], base = 'https://alloy.vulcanlauncher.dev/open'): string {
  if (!isSafeHttpsUrl(url)) throw Error('Look file URL must be a public https URL');
  const only = readParts(parts);
  return base + (only ? '?parts=' + only.join(',') : '') + '#look=' + url;
}

function linkPayload(url: string): { json: unknown; parts?: ThemePart[] } | null {
  if (url.length > LOOK_LIMITS.link) return null;
  const payload = /#theme=([\w-]+)$/.exec(url)?.[1];
  if (!payload) return null;
  try {
    const bytes = Uint8Array.from(atob(payload.replaceAll('-','+').replaceAll('_','/')), c => c.charCodeAt(0));
    const json: unknown = JSON.parse(new TextDecoder('utf-8',{fatal:true}).decode(bytes));
    const parts = readParts(/[?&]parts=([^&#]*)/.exec(url.split('#')[0])?.[1].replace(/%2C/gi, ',').split(','));
    return parts ? { json, parts } : { json };
  } catch { return null; }
}

/** A v1 or v2 link as a v2 look, plus `parts` when the link names only some of them. */
export function parseLookLink(url: string): (AlloyLook & { parts?: ThemePart[] }) | null {
  const p = linkPayload(url);
  try {
    const look: AlloyLook & { parts?: ThemePart[] } = isRecord(p?.json) && p.json.v === 1 ? themeToLook(readTheme(p.json, true)) : readLook(p?.json);
    if (p?.parts) look.parts = p.parts;
    return look;
  } catch { return null; }
}

/** The theme, plus `parts` when the link names only some of them. A v2 link opens only when v1 can hold it. */
export function parseThemeLink(url: string): (AlloyTheme & { parts?: ThemePart[] }) | null {
  const p = linkPayload(url);
  try {
    const theme: AlloyTheme & { parts?: ThemePart[] } | null = isRecord(p?.json) && p.json.v === 2 ? lookToTheme(readLook(p.json)) : readTheme(p?.json, true);
    if (theme && p?.parts) theme.parts = p.parts;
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

// A set draws thousands of icons from one style; parse its JSON once.
let lastStyle: [string, IconStyle] | null = null;
const styleOf = (json: string) => (lastStyle?.[0] === json ? lastStyle[1] : (lastStyle = [json, parseIconStyle(JSON.parse(json))])[1]);

export function themedIcon(t: AlloyTheme, id: string, glyph: VectorGlyph): string {
  const index = [...id].reduce((n, c) => n + c.charCodeAt(0), 0) % 3;
  const pal = (['cat','bunny','frog'] as const)[index];
  const theme = iconThemeFor(t, id);
  if (t.iconStyle && !(Object.hasOwn(t.overrides, id) && t.overrides[id].finish)) return renderStyledIcon(glyph, styleOf(t.iconStyle), theme);
  return renderIcon({ ...glyph, pal }, theme);
}

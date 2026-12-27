// The look Studio's Look mode edits: a v2 look (src/engine/theme.ts) plus framework-free helpers to change its
// pieces. Type-only and pure engine imports keep this testable on its own.
import { BUILTIN_LOOKS } from '../engine/looks.ts';
import type { IconPalette } from '../engine/icon-palettes.ts';
import {
  LOOK_LIMITS, normalizeTheme, parseLookLink, readLook, themeLink, themeToLook,
  type AlloyLook, type AlloyTheme, type IconOverride, type LookIcons, type LookWallpaper, type LookWidget, type ThemePart,
} from '../engine/theme.ts';

/** The selected piece: the wallpaper, the icons, or a widget by its index in the look. */
export type Sel = 'wallpaper' | 'icons' | number;
export type ClockWidget = Extract<LookWidget, { clock: number }>;
export type PlayerWidget = Extract<LookWidget, { player: number }>;
export type StillWallpaper = Extract<LookWallpaper, { scene: number }>;

export const MAX_OVERRIDES = LOOK_LIMITS.overrides;
export const DEFAULT_STILL: StillWallpaper = { scene: 0, seed: 812, horizon: 53 };
export const DEFAULT_CLOCK: ClockWidget = { clock: 0, hours: 0, weather: 0, opacity: 92 };
export const DEFAULT_PLAYER: PlayerWidget = { player: 0, opacity: 92 };
export const DEFAULT_ICONS: LookIcons = { finish: 'porcelain', radius: 30, weight: 20, variation: 100, appColors: true, overrides: {} };

export const blankLook = (): AlloyLook => ({ v: 2, name: 'Untitled', palette: 'Dusk', widgets: [] });
export const builtinLook = (id: string): AlloyLook | null => {
  const b = BUILTIN_LOOKS.find(x => x.id === id);
  return b ? structuredClone(b.look) : null;
};

/** Why `w` can't join the look, or null when it can. */
export function whyNotAdd(look: AlloyLook, w: LookWidget): string | null {
  if (look.widgets.length >= LOOK_LIMITS.widgets) return `A look holds at most ${LOOK_LIMITS.widgets} widgets.`;
  if ('clock' in w && look.widgets.some(x => 'clock' in x)) return 'A look has one theme clock. Change the one it has.';
  if ('player' in w && look.widgets.some(x => 'player' in x)) return 'A look has one music player. Change the one it has.';
  return null;
}

/** The look with `w` added at the end (or at `at`). Throws with a readable message past the limits. */
export function addWidget(look: AlloyLook, w: LookWidget, at = look.widgets.length): AlloyLook {
  const why = whyNotAdd(look, w);
  if (why) throw Error(why);
  const widgets = [...look.widgets];
  widgets.splice(at, 0, w);
  return { ...look, widgets };
}

export const removeWidget = (look: AlloyLook, i: number): AlloyLook =>
  ({ ...look, widgets: look.widgets.filter((_, j) => j !== i) });

export const replaceWidget = (look: AlloyLook, i: number, w: LookWidget): AlloyLook =>
  ({ ...look, widgets: look.widgets.map((x, j) => (j === i ? w : x)) });

/** Move widget `i` to index `to` (clamped). */
export function moveWidget(look: AlloyLook, i: number, to: number): AlloyLook {
  const widgets = [...look.widgets];
  const [w] = widgets.splice(i, 1);
  if (!w) return look;
  widgets.splice(Math.max(0, Math.min(widgets.length, to)), 0, w);
  return { ...look, widgets };
}

/** Set or remove (undefined) the wallpaper or icons. */
export function setPiece<K extends 'wallpaper' | 'icons'>(look: AlloyLook, key: K, value: AlloyLook[K] | undefined): AlloyLook {
  const next = { ...look };
  if (value === undefined) delete next[key];
  else next[key] = value;
  return next;
}

/** The selection after removing `sel`: the next widget, else the previous one, else the wallpaper or icons. */
export function selAfterRemove(look: AlloyLook, sel: Sel): Sel | null {
  if (typeof sel === 'number' && look.widgets.length) return Math.min(sel, look.widgets.length - 1);
  return look.wallpaper ? 'wallpaper' : look.icons ? 'icons' : look.widgets.length ? 0 : null;
}

/** Whether `sel` still points at a piece of the look. */
export const hasPiece = (look: AlloyLook, sel: Sel | null): sel is Sel =>
  sel === 'wallpaper' ? !!look.wallpaper : sel === 'icons' ? !!look.icons : sel !== null && sel >= 0 && sel < look.widgets.length;

/**
 * The look as the v1 theme fields the Theme Studio renderers read (still wallpaper, theme clock and player, icons).
 * Pieces the look doesn't have get defaults; only use it for drawing.
 */
export function lookTheme(look: AlloyLook): AlloyTheme {
  const still = look.wallpaper && 'scene' in look.wallpaper ? look.wallpaper : DEFAULT_STILL;
  const clock = look.widgets.find((w): w is ClockWidget => 'clock' in w) ?? DEFAULT_CLOCK;
  const player = look.widgets.find((w): w is PlayerWidget => 'player' in w) ?? DEFAULT_PLAYER;
  const icons = look.icons ?? DEFAULT_ICONS;
  return {
    v: 1, name: look.name, palette: look.palette,
    wall: still.scene, seed: still.seed, horizon: still.horizon, wallPalette: still.palette,
    widget: clock.clock, hours: clock.hours, weather: clock.weather, clockPalette: clock.palette, clockHidden: false,
    player: player.player, musicPalette: player.palette, musicHidden: false, opacity: clock.opacity,
    finish: icons.finish, iconsRadius: icons.radius, iconsWeight: icons.weight, variation: icons.variation,
    iconsPalette: icons.palette, appColors: icons.appColors, overrides: icons.overrides,
    ...(icons.style ? { iconStyle: JSON.stringify(icons.style) } : {}),
  };
}

/** Set (value) or clear (undefined) one field of an icon's override. Refuses a new icon past the cap. */
export function setOverride<T extends { overrides: Record<string, IconOverride> }, K extends keyof IconOverride>(
  t: T, id: string, key: K, value: IconOverride[K] | undefined,
): T {
  const current = t.overrides[id];
  if (!current && value === undefined) return t;
  if (!current && Object.keys(t.overrides).length >= MAX_OVERRIDES) return t;
  const entry: IconOverride = { ...current };
  if (value === undefined) delete entry[key];
  else entry[key] = value;
  const overrides = { ...t.overrides };
  if (Object.keys(entry).length) overrides[id] = entry;
  else delete overrides[id];
  return { ...t, overrides };
}

/** Give an object its own palette, or drop the key (undefined) so it follows the look again. */
export function withPalette<T extends { palette?: IconPalette }>(t: T, palette: IconPalette | undefined): T {
  const next = { ...t };
  if (palette) next.palette = palette;
  else delete next.palette;
  return next;
}

// ---------- links ----------

/** The address-bar hash for a look: `#look=<id>` for an unchanged built-in look, else its share link's hash. */
export function lookHash(look: AlloyLook): string {
  const same = BUILTIN_LOOKS.find(b => sameLook(b.look, look));
  if (same) return '#look=' + same.id;
  return '#' + themeLink(look).split('#')[1];
}

/** A look from a `#look=<id>` or `#theme=` (v1 or v2) URL, plus the parts a link names; null if it holds none. */
export function lookFromUrl(url: string): (AlloyLook & { parts?: ThemePart[] }) | null {
  const id = /#look=([a-z0-9_]+)$/.exec(url)?.[1];
  if (id) return builtinLook(id);
  return url.includes('#theme=') ? parseLookLink(url) : null;
}

/** Escape characters that could break out of a double-quoted CSS `url("...")` value. */
export function cssUrl(url: string): string {
  return `url("${String(url).replace(/["\\\r\n]/g, (ch) => encodeURIComponent(ch))}")`;
}

/**
 * The remote file URL in a `#look=https://…` link, or null when the hash is not a look-file link.
 * The web Studio cannot fetch remote look files (SSRF / CORS); these links are meant for the Android app.
 */
export function lookFileUrlFromHash(url: string): string | null {
  const m = /#look=(https?:\/\/[^\s#]+)/.exec(url);
  return m ? m[1] : null;
}

/** The piece a link that names one part should open on. */
export function selForParts(look: AlloyLook, parts?: ThemePart[]): Sel | null {
  const only = parts?.length === 1 ? parts[0] : null;
  if (only === 'icons' && look.icons) return 'icons';
  if (only === 'widgets' && look.widgets.length) return 0;
  if (look.wallpaper && (only === 'wallpaper' || !look.widgets.length)) return 'wallpaper';
  return look.widgets.length ? 0 : look.icons ? 'icons' : null;
}

function canonical(look: AlloyLook): string {
  try { return JSON.stringify(readLook(look)); } catch { return ''; }
}
export const sameLook = (a: AlloyLook, b: AlloyLook) => !!canonical(a) && canonical(a) === canonical(b);

// ---------- saved looks ----------
// Saved looks live in this browser only; every entry is re-validated on read. Theme Studio's saved v1 themes are
// read too, so nothing saved there is lost.
export const SAVE_KEY = 'alloy.looks.v2';
export const OLD_SAVE_KEY = 'alloy.themes.v1';
const MAX_SAVED = 50;

function readList(storage: Pick<Storage, 'getItem'> | null, key: string, read: (x: unknown) => AlloyLook): AlloyLook[] {
  try {
    const list = JSON.parse(storage?.getItem(key) ?? '[]');
    if (!Array.isArray(list)) return [];
    return list.slice(0, MAX_SAVED).flatMap(x => { try { return [read(x)]; } catch { return []; } });
  } catch {
    return [];
  }
}

export function readSaved(storage: Pick<Storage, 'getItem'> | null): AlloyLook[] {
  const looks = readList(storage, SAVE_KEY, readLook);
  const old = readList(storage, OLD_SAVE_KEY, x => themeToLook(normalizeTheme(x)));
  return [...looks, ...old.filter(o => !looks.some(l => l.name === o.name))].slice(0, MAX_SAVED);
}

/** Newest first; saving under an existing name replaces it. */
export function addSaved(list: AlloyLook[], look: AlloyLook): AlloyLook[] {
  return [look, ...list.filter(x => x.name !== look.name)].slice(0, MAX_SAVED);
}

// ---------- icons ----------

export const iconLabel = (id: string) => id.replaceAll('_', ' ').trim();

/** Ids matching a search, best (earliest match, then featured order) first. */
export function searchIcons(ids: readonly string[], query: string): string[] {
  const q = query.trim().toLowerCase().replaceAll(' ', '_');
  if (!q) return [...ids];
  return ids.filter(id => id.includes(q)).sort((a, b) => a.indexOf(q) - b.indexOf(q));
}

// Minimal store-only ZIP so the icon pack downloads as one file without a dependency.
const CRC = Array.from({ length: 256 }, (_, n) => {
  let c = n;
  for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
  return c >>> 0;
});
export function crc32(data: Uint8Array): number {
  let c = 0xffffffff;
  for (const b of data) c = CRC[(c ^ b) & 255] ^ (c >>> 8);
  return (c ^ 0xffffffff) >>> 0;
}

export function zip(files: { name: string; data: Uint8Array }[]): Uint8Array {
  const enc = new TextEncoder();
  const chunks: Uint8Array[] = [];
  const central: Uint8Array[] = [];
  let offset = 0;
  const header = (size: number) => { const b = new Uint8Array(size); return [b, new DataView(b.buffer)] as const; };
  for (const f of files) {
    const name = enc.encode(f.name), crc = crc32(f.data), n = f.data.length;
    const [local, l] = header(30);
    l.setUint32(0, 0x04034b50, true); l.setUint16(4, 20, true); l.setUint16(6, 0x0800, true);
    l.setUint32(14, crc, true); l.setUint32(18, n, true); l.setUint32(22, n, true); l.setUint16(26, name.length, true);
    chunks.push(local, name, f.data);
    const [dir, d] = header(46);
    d.setUint32(0, 0x02014b50, true); d.setUint16(4, 20, true); d.setUint16(6, 20, true); d.setUint16(8, 0x0800, true);
    d.setUint32(16, crc, true); d.setUint32(20, n, true); d.setUint32(24, n, true); d.setUint16(28, name.length, true);
    d.setUint32(42, offset, true);
    central.push(dir, name);
    offset += 30 + name.length + n;
  }
  const size = central.reduce((s, c) => s + c.length, 0);
  const [end, e] = header(22);
  e.setUint32(0, 0x06054b50, true); e.setUint16(8, files.length, true); e.setUint16(10, files.length, true);
  e.setUint32(12, size, true); e.setUint32(16, offset, true);
  const all = [...chunks, ...central, end];
  const out = new Uint8Array(all.reduce((s, c) => s + c.length, 0));
  let p = 0;
  for (const c of all) { out.set(c, p); p += c.length; }
  return out;
}

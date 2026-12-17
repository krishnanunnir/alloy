// Framework-free helpers for Theme Studio. Type-only engine imports keep this testable on its own.
import type { AlloyTheme, IconOverride } from '../engine/theme.ts';
import type { IconPalette } from '../engine/icon-palettes.ts';

export type Part = 'wall' | 'clock' | 'music' | 'icons';
export const MAX_OVERRIDES = 64;

const PART_KEYS: Record<Part, (keyof AlloyTheme)[]> = {
  wall: ['wall', 'seed', 'horizon', 'wallPalette'],
  clock: ['widget', 'hours', 'weather', 'clockHidden', 'clockPalette'],
  music: ['player', 'opacity', 'musicHidden', 'musicPalette'],
  icons: ['finish', 'iconsRadius', 'iconsWeight', 'variation', 'iconsPalette', 'appColors'],
};
export const PALETTE_KEY = { wall: 'wallPalette', clock: 'clockPalette', music: 'musicPalette', icons: 'iconsPalette' } as const;

/** The palette a part (or one icon) actually uses: its own, else the pack's (icons), else the theme's. */
export function activePalette(t: AlloyTheme, part: Part, icon?: string | null): IconPalette {
  if (icon && t.overrides[icon]?.palette) return t.overrides[icon].palette!;
  return t[PALETTE_KEY[part]] ?? t.palette;
}

/** Put one part (or one icon) back to how `base` had it; everything else stays. */
export function resetPart(t: AlloyTheme, base: AlloyTheme, part: Part, icon?: string | null): AlloyTheme {
  const next = { ...t, overrides: { ...t.overrides } };
  if (icon) {
    if (base.overrides[icon]) next.overrides[icon] = base.overrides[icon];
    else delete next.overrides[icon];
    return next;
  }
  const loose = next as Record<string, unknown>;
  for (const k of PART_KEYS[part]) {
    if (base[k] === undefined) delete loose[k];
    else loose[k] = base[k];
  }
  return next;
}

/** Set (value) or clear (undefined) one field of an icon's override. Refuses a new icon past the cap. */
export function setOverride<K extends keyof IconOverride>(t: AlloyTheme, id: string, key: K, value: IconOverride[K] | undefined): AlloyTheme {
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

/** Drop optional palette keys set to undefined so they fall back again. */
export function withPalette(t: AlloyTheme, part: Part, palette: IconPalette | undefined): AlloyTheme {
  const next = { ...t } as Record<string, unknown> & AlloyTheme;
  if (palette) next[PALETTE_KEY[part]] = palette;
  else delete next[PALETTE_KEY[part]];
  return next;
}

// Saved themes live in this browser only; every entry is re-validated on read.
export const SAVE_KEY = 'alloy.themes.v1';
const MAX_SAVED = 50;

export function readSaved(storage: Pick<Storage, 'getItem'> | null, normalize: (x: unknown) => AlloyTheme): AlloyTheme[] {
  try {
    const list = JSON.parse(storage?.getItem(SAVE_KEY) ?? '[]');
    return Array.isArray(list) ? list.slice(0, MAX_SAVED).map(normalize) : [];
  } catch {
    return [];
  }
}

/** Saved themes that differ in one part (wall or icons), newest first: two themes sharing a wallpaper list it once. */
export function uniquePart(list: AlloyTheme[], part: Part): AlloyTheme[] {
  const seen = new Set<string>();
  return list.filter(t => {
    const key = JSON.stringify([activePalette(t, part), ...PART_KEYS[part].map(k => t[k]), part === 'icons' ? t.overrides : null]);
    return !seen.has(key) && !!seen.add(key);
  });
}

/** Newest first; saving under an existing name replaces it. */
export function addSaved(list: AlloyTheme[], t: AlloyTheme): AlloyTheme[] {
  return [t, ...list.filter(x => x.name !== t.name)].slice(0, MAX_SAVED);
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

export const iconLabel = (id: string) => id.replaceAll('_', ' ').trim();

/** Ids matching a search, best (earliest match, then featured order) first. */
export function searchIcons(ids: readonly string[], query: string): string[] {
  const q = query.trim().toLowerCase().replaceAll(' ', '_');
  if (!q) return [...ids];
  return ids.filter(id => id.includes(q)).sort((a, b) => a.indexOf(q) - b.indexOf(q));
}

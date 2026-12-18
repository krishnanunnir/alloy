import { appBrandColors } from './app-brand-colors.ts';

export const iconPalettes = {
 Pop:['#80e68d','#ffa352','#fe94be','#ac9aff','#94dbff','#ff8591','#65d9c8','#ffcd49','#bc93ff','#a5de54','#ffc76d','#ff98bb'],
 Sorbet:['#e35938','#7755c8','#287ade','#da8220','#229568','#e45176','#3860bd','#e99a19','#b750a3','#267f89','#638840','#dc414b'],
 Coast:['#19597d','#228780','#4589b5','#596cb5'],
 Orchard:['#b44f22','#ca7922','#708137','#a63b50'],
 Iris:['#4f46b1','#865cb7','#bf5383','#5668b4'],
 'Frog Radio':['#71da79','#ff986d','#b6ee76','#53caa1'],
 'Candy Shop':['#ff5395','#52def0','#ffd042','#a880ff'],
 'Sunny Side':['#ffb51b','#fa6570','#ffda72','#ff934b'],
 'Berry Milk':['#ff7999','#ffb6bb','#bc82c8','#f55b79'],
 'Bubble Tea':['#c99776','#ffba80','#a5c68e','#d3a8cc'],
 'Laser Lime':['#c5fa38','#34e3ac','#fc753d','#6cc5ff'],
 'Paper Parade':['#ff754f','#30beb1','#f2bf40','#528add'],
 'Arcade':['#ff3975','#5634cd','#00c3bf','#ff9d12'],
 'Pool Party':['#32b9ef','#ff886b','#48d8bb','#ffcd58'],
 'Sakura':['#f3a5bb','#d6688b','#926491','#ffcbbe'],
 'Matcha':['#94b672','#b1d282','#527f55','#d2d894'],
 'Monsoon':['#426884','#759da2','#3a8485','#8b93b1'],
 'Lagoon':['#0086ac','#1bb9ab','#006586','#52d7ca'],
 'Alpine':['#286252','#82b594','#557ba3','#acc6db'],
 'Desert':['#c36642','#e39a51','#9b5147','#e4b883'],
 'Dusk':['#7660b0','#d35680','#f48863','#5755a3'],
 'Blueprint':['#16499e','#2b70c4','#193574','#438bcc'],
 'Sepia':['#704d3f','#9f7456','#815440','#b49375'],
 'Graphite':['#364049','#5b6370','#222932','#828c96'],
} as const;

export type IconPalette = keyof typeof iconPalettes;


// FNV-1a followed by a 32-bit avalanche so related IDs also mix well in small palettes.
function iconHash(id: string) {
  let hash = 2166136261;
  for (let i = 0; i < id.length; i++) hash = Math.imul(hash ^ id.charCodeAt(i), 16777619);
  hash = Math.imul(hash ^ (hash >>> 16), 0x85ebca6b);
  hash = Math.imul(hash ^ (hash >>> 13), 0xc2b2ae35);
  return (hash ^ (hash >>> 16)) >>> 0;
}

// Use disjoint bits for swatch, hue and tone. Palette changes retain the same
// relative position. The catalog order, finish and export size never enter the hash.
export function paletteColor(palette: IconPalette, id: string, variation = 1): string {
  if (!Number.isFinite(variation) || variation < 0 || variation > 1) {
    throw new RangeError('Expected palette variation between 0 and 1');
  }
  const colors = iconPalettes[palette];
  const hash = iconHash(id);
  const base = colors[Math.floor((hash >>> 16) * colors.length / 65536)];
  if (!variation) return base;

  // Shift toward an adjacent RGB channel rotation by at most 14%. This
  // naturally limits hue changes in muted palettes and keeps grays neutral.
  const hue = (((hash >>> 8) & 255) / 127.5 - 1) * .14 * variation;
  const tone = ((hash & 255) / 127.5 - 1) * .16 * variation;
  const rgb = [1, 3, 5].map(i => parseInt(base.slice(i, i + 2), 16));
  return '#' + rgb.map((channel, i) => {
    const adjacent = rgb[(i + (hue > 0 ? 1 : 2)) % 3];
    const shifted = channel + (adjacent - channel) * Math.abs(hue);
    const value = shifted + ((tone > 0 ? 255 : 0) - shifted) * Math.abs(tone);
    return Math.round(value).toString(16).padStart(2, '0');
  }).join('');
}

// Brand colors for familiar apps (generated, see app-brand-colors.ts). Unknown apps get a fixed
// Sorbet shade, independent of the catalog, active theme and variation slider.
export function defaultAppColor(id: string): string {
  if (id.startsWith('themed_icon_calendar_')) return appBrandColors.get('google_calendar')!;
  return appBrandColors.get(id) ?? paletteColor('Sorbet', id);
}

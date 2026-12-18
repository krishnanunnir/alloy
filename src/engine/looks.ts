import { starterThemes, themeToLook, type AlloyLook, type LookIcons } from './theme.ts';
import type { IconPalette } from './icon-palettes.ts';

/** A built-in look: a whole home screen made from built-in pieces. `id` is what a preset's `look` names. */
export interface BuiltinLook {
  id: string;
  look: AlloyLook;
}

const icons = (finish: LookIcons['finish'], palette: IconPalette): LookIcons =>
  ({ finish, radius: 30, weight: 20, variation: 100, palette, appColors: false, overrides: {} });
const presets = (...ids: string[]) => ids.map(preset => ({ preset }));
const live = (preset: string) => ({ preset });
const still = (scene: number, seed: number, horizon = 53) => ({ scene, seed, horizon });

// Presets keep their own colors; a look's palette drives its still wallpaper and icons.
export const BUILTIN_LOOKS: BuiltinLook[] = [
  { id: 'groove', look: { v: 2, name: 'Groove', palette: 'Candy Shop', wallpaper: live('pop_groove_wallpaper'),
    widgets: presets('pop_groove_clock', 'pop_groove_tape'), icons: icons('sticker', 'Candy Shop') } },
  { id: 'solstice', look: { v: 2, name: 'Solstice', palette: 'Sakura', wallpaper: live('solstice_wallpaper'),
    widgets: presets('solstice_almanac'), icons: icons('porcelain', 'Sakura') } },
  { id: 'strata', look: { v: 2, name: 'Strata', palette: 'Desert', wallpaper: live('strata_wallpaper'),
    widgets: presets('strata_survey'), icons: icons('ink', 'Desert') } },
  { id: 'aurora', look: { v: 2, name: 'Aurora', palette: 'Lagoon', wallpaper: live('aurora_veil_wallpaper'),
    widgets: presets('neon_drive'), icons: icons('glaze', 'Lagoon') } },
  { id: 'dot_matrix', look: { v: 2, name: 'Dot Matrix', palette: 'Graphite', wallpaper: still(2, 4096, 60),
    widgets: presets('matrix_signal', 'matrix_charge', 'matrix_tape'), icons: icons('solid', 'Graphite') } },
  { id: 'bold_pop', look: { v: 2, name: 'Bold Pop', palette: 'Sunny Side', wallpaper: still(1, 2718),
    widgets: presets('pop_stamp', 'pop_stride', 'pop_lamp'), icons: icons('pals', 'Sunny Side') } },
  { id: 'retro', look: { v: 2, name: 'Retro', palette: 'Arcade', wallpaper: still(0, 1985, 58),
    widgets: presets('retro_valley', 'retro_quest', 'retro_deck'), icons: icons('press', 'Arcade') } },
  { id: 'woodblock', look: { v: 2, name: 'Woodblock', palette: 'Monsoon', wallpaper: still(0, 1831, 46),
    widgets: presets('living_woodblock', 'coast_breeze', 'woodblock_player'), icons: icons('ink', 'Monsoon') } },
  { id: 'horizon', look: { v: 2, name: 'Horizon', palette: 'Dusk', wallpaper: still(2, 640, 48),
    widgets: presets('horizon', 'horizon_sky', 'horizon_next'), icons: icons('glaze', 'Dusk') } },
  // The three starter themes, as they open in Theme Studio.
  ...(['afterglow', 'flower_market', 'blue_hour'] as const).map((id, i) => ({ id, look: themeToLook(starterThemes[i]) })),
];

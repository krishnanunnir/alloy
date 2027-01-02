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
  // The 18 curated themes from themes.vulcanlauncher.dev (picture wallpapers bundled offline in Android assets).
  { id: 'indigo_great_wave', look: { v: 2, name: 'Indigo Swell', palette: 'Blueprint', wallpaper: { image: 'https://themes.vulcanlauncher.dev/wallpapers/full/indigo_great_wave.jpg', sha256: '77dec215ac3e2788e5720571416abba7df98b29dbe38b45fbc982cc049a2daa1' }, widgets: presets('indigo_great_wave'), icons: { finish: 'ink', radius: 10, weight: 12, variation: 10, appColors: false, overrides: {} } } },
  { id: 'poppy_field_graphic', look: { v: 2, name: 'Poppy Field', palette: 'Orchard', wallpaper: { image: 'https://themes.vulcanlauncher.dev/wallpapers/full/poppy_field_graphic.jpg', sha256: '4cf27e986a716351e4485608349272a75824d1bdea046bf271997ad0490971a7' }, widgets: presets('poppy_field_graphic'), icons: { finish: 'press', radius: 28, weight: 22, variation: 60, appColors: false, overrides: {} } } },
  { id: 'aurora_curtain', look: { v: 2, name: 'Aurora Curtain', palette: 'Iris', wallpaper: live('aurora_curtain_wallpaper'), widgets: presets('aurora_curtain'), icons: { finish: 'glaze', radius: 50, weight: 20, variation: 50, appColors: false, overrides: {} } } },
  { id: 'mediterranean_stair', look: { v: 2, name: 'Island Stairway', palette: 'Pool Party', wallpaper: { image: 'https://themes.vulcanlauncher.dev/wallpapers/full/mediterranean_stair.jpg', sha256: '4d7dae4388dbbf010cc3b6d70f9046d22d344454f04e453ef59e7e331e5a38b0' }, widgets: presets('mediterranean_stair'), icons: { finish: 'porcelain', radius: 28, weight: 18, variation: 60, appColors: false, overrides: {} } } },
  { id: 'kinetic_moire', look: { v: 2, name: 'Kinetic Moiré', palette: 'Graphite', wallpaper: live('kinetic_moire_wallpaper'), widgets: presets('kinetic_moire'), icons: { finish: 'solid', radius: 50, weight: 26, variation: 0, appColors: false, overrides: {} } } },
  { id: 'azulejo_tiles', look: { v: 2, name: 'Azulejo Tiles', palette: 'Blueprint', wallpaper: { image: 'https://themes.vulcanlauncher.dev/wallpapers/full/azulejo_tiles.jpg', sha256: 'bf37bc7ea0520cf7a736fb31cd37ea9f94ae7b0cf2c68c41a4e12bef45c53521' }, widgets: presets('azulejo_tiles'), icons: { finish: 'glaze', radius: 10, weight: 20, variation: 40, appColors: false, overrides: {} } } },
  { id: 'glacier_survey_ridges', look: { v: 2, name: 'Glacier Survey', palette: 'Alpine', wallpaper: { image: 'https://themes.vulcanlauncher.dev/wallpapers/full/glacier_survey_ridges.jpg', sha256: '62e64f9b1e9159bb2ce0e67f7a69ceda0f5021268165efd06a261f4d720bf8e2' }, widgets: presets('glacier_survey_ridges'), icons: { finish: 'ink', radius: 50, weight: 12, variation: 20, appColors: false, overrides: {} } } },
  { id: 'ringed_gas_giant_dusk', look: { v: 2, name: 'Ringed Dusk', palette: 'Dusk', wallpaper: { image: 'https://themes.vulcanlauncher.dev/wallpapers/full/ringed_gas_giant_dusk.jpg', sha256: '437626acf15512e3bc91b9d4e13175ea8751879260addb70cd9d1770e0970475' }, widgets: presets('ringed_gas_giant_dusk'), icons: { finish: 'sticker', radius: 28, weight: 22, variation: 60, appColors: false, overrides: {} } } },
  { id: 'terracotta_stairs', look: { v: 2, name: 'Terracotta Stairs', palette: 'Desert', wallpaper: { image: 'https://themes.vulcanlauncher.dev/wallpapers/full/terracotta_stairs.jpg', sha256: '6c83a326837452c1dd37af73345849878fd64af38e4bbe72371f037fddb8e7b0' }, widgets: presets('terracotta_stairs'), icons: { finish: 'solid', radius: 10, weight: 26, variation: 40, appColors: false, overrides: {} } } },
  { id: 'lily_pad_stillness', look: { v: 2, name: 'Lily Stillness', palette: 'Frog Radio', wallpaper: { image: 'https://themes.vulcanlauncher.dev/wallpapers/full/lily_pad_stillness.jpg', sha256: '2d3de1addf3046ad9c88958ef3157c7f8481ddb95c98bfbe133fd2e3fc379368' }, widgets: presets('lily_pad_stillness'), icons: { finish: 'pals', radius: 30, weight: 20, variation: 50, appColors: false, overrides: {} } } },
  { id: 'nordic_fjord_mirror', look: { v: 2, name: 'Fjord Mirror', palette: 'Monsoon', wallpaper: { image: 'https://themes.vulcanlauncher.dev/wallpapers/full/nordic_fjord_mirror.jpg', sha256: 'd202459fe8eb7c5ed2a4c6b2171a0fc419686aa48ec7985cd27cfbb6db11a31a' }, widgets: presets('nordic_fjord_mirror'), icons: { finish: 'porcelain', radius: 10, weight: 16, variation: 30, appColors: false, overrides: {} } } },
  { id: 'ginkgo_autumn_drift', look: { v: 2, name: 'Ginkgo Drift', palette: 'Sunny Side', wallpaper: { image: 'https://themes.vulcanlauncher.dev/wallpapers/full/ginkgo_autumn_drift.jpg', sha256: 'da481789ff090628d5278fa983abcb0a5fa508388b2360038108d911b50ede5c' }, widgets: presets('ginkgo_autumn_drift'), icons: { finish: 'glaze', radius: 28, weight: 20, variation: 40, appColors: false, overrides: {} } } },
  { id: 'switchback_pass', look: { v: 2, name: 'Switchback Pass', palette: 'Matcha', wallpaper: { image: 'https://themes.vulcanlauncher.dev/wallpapers/full/switchback_pass.jpg', sha256: '7ed978f9f0b3973d880db49eabb073be1809383941b2499006d45f6aefb483c8' }, widgets: presets('switchback_pass'), icons: { finish: 'solid', radius: 28, weight: 24, variation: 40, appColors: false, overrides: {} } } },
  { id: 'lunar_phase_almanac', look: { v: 2, name: 'Lunar Almanac', palette: 'Graphite', wallpaper: { image: 'https://themes.vulcanlauncher.dev/wallpapers/full/lunar_phase_almanac.jpg', sha256: 'ed07e5cbd608b65cd931bdde482388c9cc9602ed94898276214de2297641ca18' }, widgets: presets('lunar_phase_almanac'), icons: { finish: 'porcelain', radius: 50, weight: 16, variation: 10, appColors: false, overrides: {} } } },
  { id: 'pendulum_arcs', look: { v: 2, name: 'Pendulum Arcs', palette: 'Coast', wallpaper: live('pendulum_arcs_wallpaper'), widgets: presets('pendulum_arcs'), icons: { finish: 'ink', radius: 28, weight: 14, variation: 30, appColors: false, overrides: {} } } },
  { id: 'horizon_bars', look: { v: 2, name: 'Horizon Bars', palette: 'Arcade', wallpaper: live('horizon_bars_wallpaper'), widgets: presets('horizon_bars'), icons: { finish: 'solid', radius: 50, weight: 26, variation: 70, appColors: false, overrides: {} } } },
  { id: 'leaded_mondrian', look: { v: 2, name: 'Leaded Mondrian', palette: 'Paper Parade', wallpaper: { image: 'https://themes.vulcanlauncher.dev/wallpapers/full/leaded_mondrian.jpg', sha256: '919e24f3f097e69b9dc75ea3f4093b7bee15be066411eef974e27b8960856c2b' }, widgets: presets('leaded_mondrian'), icons: { finish: 'sticker', radius: 10, weight: 24, variation: 90, appColors: false, overrides: {} } } },
  { id: 'perspective_floor', look: { v: 2, name: 'Perspective Floor', palette: 'Graphite', wallpaper: { image: 'https://themes.vulcanlauncher.dev/wallpapers/full/perspective_floor.jpg', sha256: 'b176f626769746bc70cc0f253aa2c62d92c23c96abef1887bf43f2cb40880510' }, widgets: presets('perspective_floor'), icons: { finish: 'press', radius: 50, weight: 20, variation: 20, appColors: false, overrides: {} } } },
  // The three starter themes, as v1 themes.
  ...(['afterglow', 'flower_market', 'blue_hour'] as const).map((id, i) => ({ id, look: themeToLook(starterThemes[i]) })),
];

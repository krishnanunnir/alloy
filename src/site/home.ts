import { starterThemes, themeWallpaper } from '../engine/theme.ts';
import { scenes } from '../engine/wallpapers.ts';
import { bindNav } from './nav.ts';
import {
  FINISHES, ICON_COUNT, iconRow, iconStyleTheme, LIVE_WALLPAPERS, PALETTE_COUNT, svgUri, WIDGETS,
} from './shelves.ts';

bindNav();

// The static page carries the same numbers; this keeps them true when presets change.
const counts: Record<string, string | number> = {
  live: LIVE_WALLPAPERS.length,
  still: scenes.length,
  widgets: WIDGETS.length,
  icons: ICON_COUNT.toLocaleString('en-US'),
  styles: FINISHES.length,
  palettes: PALETTE_COUNT,
};
document.querySelectorAll<HTMLElement>('[data-count]').forEach((el) => {
  el.textContent = String(counts[el.dataset.count ?? ''] ?? el.textContent);
});

const still = document.querySelector<HTMLImageElement>('img[data-still]');
if (still) still.src = svgUri(themeWallpaper(starterThemes[1]));
const icons = document.querySelector<HTMLElement>('[data-icons]');
if (icons) icons.innerHTML = iconRow(iconStyleTheme('pals', 'Candy Shop'));

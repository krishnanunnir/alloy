import { iconPalettes } from '../engine/icon-palettes.ts';
import { bindNav } from './nav.ts';

/** Lawnicons glyphs in app/src/main/assets/icons/glyphs.json (a test keeps this in step). */
export const ICON_COUNT = 11460;

if (typeof document !== 'undefined') {
  bindNav();

  const counts: Record<string, string | number> = {
    icons: ICON_COUNT.toLocaleString('en-US'),
    palettes: Object.keys(iconPalettes).length,
  };
  document.querySelectorAll<HTMLElement>('[data-count]').forEach((el) => {
    el.textContent = String(counts[el.dataset.count ?? ''] ?? el.textContent);
  });
}

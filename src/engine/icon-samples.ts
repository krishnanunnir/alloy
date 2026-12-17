import type { IconGlyph } from './icons.ts';

export const sampleIcons: ReadonlyMap<string, IconGlyph> = new Map([
  ['Camera', {body:'M2 8Q2 6 4 6H7L9 3H15L17 6H20Q22 6 22 8V18Q22 20 20 20H4Q2 20 2 18Z',detail:'M16 13A4 4 0 1 1 8 13A4 4 0 1 1 16 13Z'}],
  ['Music', {pal:'cat', body:'M9 17V6L20 3V14M9 10L20 7',detail:'M9 17A3 3 0 1 1 3 17A3 3 0 1 1 9 17M20 14A3 3 0 1 1 14 14A3 3 0 1 1 20 14'}],
  ['Mail', {pal:'bunny', body:'M5 5H19Q22 5 22 8V16Q22 19 19 19H5Q2 19 2 16V8Q2 5 5 5Z',detail:'M3 7L12 14L21 7'}],
  ['Clock', {pal:'bunny', body:'M22 12A10 10 0 1 1 2 12A10 10 0 1 1 22 12Z',detail:'M12 6V12L16 15'}],
  ['Chat', {pal:'bunny', body:'M21 11Q21 19 12 19H9L4 22L5 17Q2 15 2 11Q2 3 12 3Q21 3 21 11Z',detail:'M7 11H7.1M12 11H12.1M17 11H17.1'}],
  ['Home', {pal:'cat', body:'M2 11L12 2L22 11M5 9V21H19V9',detail:'M10 20V14H14V20'}],
  ['Compass', {body:'M22 12A10 10 0 1 1 2 12A10 10 0 1 1 22 12Z',detail:'M17 7L14 14L7 17L10 10Z'}],
  ['Files', {pal:'cat', body:'M2 6Q2 4 4 4H9L12 7H20Q22 7 22 9V18Q22 20 20 20H4Q2 20 2 18Z',detail:'M7 12H17'}],
  ['Video', {pal:'cat', body:'M7 3H17Q22 3 22 8V16Q22 21 17 21H7Q2 21 2 16V8Q2 3 7 3Z',detail:'M10 8L16 12L10 16Z'}],
  ['Radio', {body:'M4 8L18 2M5 8H19Q22 8 22 11V18Q22 21 19 21H5Q2 21 2 18V11Q2 8 5 8Z',detail:'M11 14.5A3 3 0 1 1 5 14.5A3 3 0 1 1 11 14.5M15 13H19M15 16H17'}],
  ['Notes', {pal:'bunny', body:'M5 3H19V17L15 21H5Z',detail:'M9 8H15M9 12H15M9 16H12'}],
  ['Fitness', {pal:'cat', body:'M4 14C-2 5 7 0 12 7C17 0 26 5 20 14L12 21Z',detail:'M7 12H10L12 10L14 14L16 12H17'}],
]);

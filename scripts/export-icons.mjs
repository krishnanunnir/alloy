// Node 22.18+ supports importing this erasable TypeScript module directly.
import { readFileSync, mkdirSync, writeFileSync, copyFileSync, existsSync } from 'node:fs';
import { join } from 'node:path';
import { defaultIconTheme, renderIconPack } from '../src/engine/icons.ts';

import { iconPalettes } from '../src/engine/icon-palettes.ts';

const [source, output, style = 'press', accent = '#bd4626', weight = '2', radius = '26', ...ids] = process.argv.slice(2);
if (!source || !output || !['ink','solid','press','glaze','porcelain','pals','sticker'].includes(style)) {
  throw Error('Usage: node scripts/export-icons.mjs PACK NEW_DIRECTORY [STYLE ACCENT WEIGHT RADIUS [ID ...]]');
}
const glyphs = JSON.parse(readFileSync(join(source, 'glyphs.json'), 'utf8'));
const selected = new Map();
for (const name of ids.length ? ids : Object.keys(glyphs)) {
  if (!/^[a-zA-Z0-9_-]+$/.test(name) || !Object.hasOwn(glyphs, name)) throw Error('Invalid icon ID: ' + name);
  selected.set(name, glyphs[name]);
}
const palette = Object.keys(iconPalettes).find(name => name.toLowerCase() === accent.toLowerCase());
const variation = Number(process.env.ALLOY_ICON_VARIATION ?? 100) / 100;
const theme = { ...defaultIconTheme, style, ...(palette ? {palette, variation} : {accent}), weight: Number(weight), radius: Number(radius) };
let count = 0;
for (const {id, svg} of renderIconPack(selected, theme, palette)) {
  if (!count) {
    mkdirSync(output);
    for (const file of ['LICENSE','SOURCE.txt','NOTICE']) {
      if (existsSync(join(source, file))) copyFileSync(join(source, file), join(output, file));
    }
    writeFileSync(join(output, 'theme.json'), JSON.stringify(theme, null, 2));
  }
  writeFileSync(join(output, id + '.svg'), svg, { flag: 'wx' });
  count++;
}
console.log('Exported', count, 'icons to', output);

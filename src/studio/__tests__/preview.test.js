import { readFileSync } from 'node:fs';
import { expect, it } from 'vitest';
import { defaultAppColor } from '../../engine/icon-palettes.ts';
import preview from '../preview-glyphs.json';

it('previews the shipped glyphs and assigns a default color to every icon', () => {
  const pack = JSON.parse(readFileSync('app/src/main/assets/icons/glyphs.json', 'utf8'));
  for (const [id, glyph] of Object.entries(preview)) expect(pack[id]).toEqual(glyph);
  expect(Object.keys(pack).filter(id => !/^#[0-9a-f]{6}$/i.test(defaultAppColor(id)))).toEqual([]);
});

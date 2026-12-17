// Plain JS so the type-check needs no Node types.
import fs from 'node:fs';
import { expect, it } from 'vitest';
import { ICON_COUNT } from '../shelves.ts';

it('keeps the icon count true to the glyph library', () => {
  const glyphs = JSON.parse(fs.readFileSync('app/src/main/assets/icons/glyphs.json', 'utf8'));
  expect(Object.keys(glyphs).length).toBe(ICON_COUNT);
});

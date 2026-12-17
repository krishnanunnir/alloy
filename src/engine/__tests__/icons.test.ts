import { expect, it } from 'vitest';
import { defaultIconTheme, renderIcon, renderIconPack } from '../icons.ts';
import { sampleIcons } from '../icon-samples.ts';

it('restyles the same 10,000 entries with one accent change', () => {
  const samples = [...sampleIcons.values()];
  const library = new Map(Array.from({ length: 10000 }, (_, i) => [String(i), samples[i % samples.length]] as const));
  for (const accent of ['#237345', '#cf6832']) {
    let count = 0;
    for (const { id, svg } of renderIconPack(library, { ...defaultIconTheme, accent })) {
      if (id === String(count) && svg.includes(accent) && svg.includes(library.get(id)!.body)) count++;
    }
    expect(count).toBe(library.size);
  }
});

it('retains both layers across distinct styles', () => {
  for (const glyph of sampleIcons.values()) {
    const variants = (['ink', 'solid', 'press', 'glaze', 'porcelain', 'pals', 'sticker'] as const).map(style => renderIcon(glyph, { ...defaultIconTheme, style }));
    expect(new Set(variants).size).toBe(7);
    for (const svg of variants) {
      expect(svg).toContain(glyph.body);
      expect(svg).toContain(glyph.detail);
    }
  }
});

it('rejects markup and invalid dimensions', () => {
  const glyph = sampleIcons.get('Mail')!;
  expect(() => renderIcon({ ...glyph, body: 'M1 1"/><script/>' }, defaultIconTheme)).toThrow();
  expect(() => renderIcon(glyph, { ...defaultIconTheme, accent: 'url(x)' })).toThrow();
  expect(() => renderIcon(glyph, { ...defaultIconTheme, weight: NaN })).toThrow();
});

import { iconPalettes, paletteColor, type IconPalette } from '../icon-palettes.ts';

it('keeps palette assignments stable across partial exports', () => {
  for (const name of Object.keys(iconPalettes) as IconPalette[]) {
    for (const color of iconPalettes[name]) expect(color).toMatch(/^#[a-f0-9]{6}$/);
    const full = [...renderIconPack(sampleIcons, defaultIconTheme, name)];
    const partial = [...renderIconPack(new Map([['Mail', sampleIcons.get('Mail')!]]), defaultIconTheme, name)];
    expect(partial[0]).toEqual(full.find(icon => icon.id === 'Mail'));
    expect(partial[0].svg).toContain(paletteColor(name, 'Mail'));
  }
});

it('generates repeatable shades without leaving the palette at zero variation', () => {
  expect(paletteColor('Pop', 'instagram')).toBe('#9addff');
  expect(paletteColor('Graphite', 'github')).toBe('#8d969e');
  for (const palette of Object.keys(iconPalettes) as IconPalette[]) {
    const shades = new Set<string>();
    for (let i = 0; i < 128; i++) {
      const id = 'app_' + i;
      expect(iconPalettes[palette]).toContain(paletteColor(palette, id, 0));
      shades.add(paletteColor(palette, id));
    }
    expect(shades.size).toBeGreaterThan(85);
  }
  expect(() => paletteColor('Pop', 'test', NaN)).toThrow();
  expect(() => paletteColor('Pop', 'test', 1.5)).toThrow();
});

it('honors the requested variation in batch exports', () => {
  const first = renderIconPack(sampleIcons, {...defaultIconTheme, variation: .42}, 'Coast').next().value!;
  expect(first.svg).toContain(paletteColor('Coast', first.id, .42));
});

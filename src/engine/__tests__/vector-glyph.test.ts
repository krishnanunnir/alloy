import { it, expect } from 'vitest';
import { defaultIconTheme, lookupIcons, renderGlyph, renderIcon, type VectorGlyph } from '../icons.ts';

const glyph: VectorGlyph = {
  size: 192,
  shapes: [
    { tag: 'rect', attrs: { x:'10', y:'10', width:'172', height:'172', fill:'none', stroke:'black', 'stroke-width':'12' } },
    { tag: 'circle', attrs: { cx:'96', cy:'96', r:'18', fill:'black' } },
    { tag: 'ellipse', attrs: { cx:'96', cy:'96', rx:'70', ry:'50', transform:'rotate(15 96 96)' } },
    { tag: 'path', attrs: { d:'M0 0L1 1', fill:'none', stroke:'#000', 'stroke-width':'6' } },
  ],
};

it('scales widths proportionally and preserves fills and transforms', () => {
  const svg = renderGlyph(glyph, '#125678', 1);
  expect(svg).toContain('scale(0.125)');
  expect(svg).toContain('stroke-width="6"');
  expect(svg).toContain('stroke-width="3"');
  expect(svg).toContain('stroke="none" fill="#125678"');
  expect(svg).toContain('rotate(15 96 96)');
});

it('renders imported geometry in every finish', () => {
  for (const style of ['pals','sticker','press','glaze','porcelain','solid','ink'] as const) {
    for (const accent of ['#fffbee', '#241133']) {
      const svg = renderIcon(glyph, { ...defaultIconTheme, accent, style });
      expect(svg).toContain('rotate(15 96 96)');
      expect(svg).not.toMatch(/NaN|undefined/);
    }
  }
});

it('rejects active markup even in deserialized geometry', () => {
  const cases: Record<string,string>[] = [{onload:'alert(1)'}, {transform:'rotate(5)" onclick="x'}, {d:'M0 0"/>'}];
  for (const attrs of cases) {
    expect(() => renderGlyph({size:24, shapes:[{tag:'path', attrs}]})).toThrow();
  }
});

it('looks up relative activities, keeps alternatives and prefers valid calendar days', () => {
  const index = {components:{'pkg/pkg.Main':['first','second']},calendars:{'pkg/pkg.Main':'day_'}};
  expect(lookupIcons(index,'pkg','.Main',5)).toEqual(['day_5']);
  expect(lookupIcons(index,'pkg','pkg.Main',32)).toEqual(['first','second']);
  expect(lookupIcons(index,'pkg','.Unknown')).toEqual([]);
});

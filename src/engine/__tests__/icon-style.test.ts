// @ts-ignore: the app's tsconfig has no Node types; vitest runs this in Node.
import fs from 'node:fs';
// @ts-ignore: as above
import path from 'node:path';
import { describe, expect, it } from 'vitest';
import { glyphCells, glyphParts, iconStyleBudget, parseIconStyle, renderStyledIcon, styleColors, styleRegions, type IconStyle } from '../icon-style.ts';
import type { VectorGlyph } from '../vector-glyph.ts';

declare const process: { env: Record<string, string | undefined> };
const root = '.'; // vitest runs from the repo root
const FIXTURE = path.join(root, 'app/src/test/resources/icon-style-parity.json');
const ANVIL_SPECS = path.join(root, '../anvil/src/icon-styles/specs');
const GLYPHS = JSON.parse(fs.readFileSync(path.join(root, 'app/src/main/assets/icons/glyphs.json'), 'utf8')) as Record<string, VectorGlyph>;
// Arcs and circles (_10), rects (_0h_h1), transforms (androtainer, h_and_m), filled shapes (hay_day), ellipses (_360),
// inner pieces (calendar, generic_camera) and a closed bubble (whatsapp).
const GLYPH_IDS = ['_10', '_0h_h1', 'androtainer', 'h_and_m', 'hay_day', '_360', 'calendar', 'generic_camera', 'whatsapp', 'spotify'];
const ACCENTS = ['#3a7bd5', '#1db954', '#f5c518', '#e63946', '#ffffff', '#f2f2f2', '#000000', '#111111', '#808080', '#7a3412'];

// Every colour op and every layer kind, within the depth cap.
const STYLE = {
  v: 1,
  name: 'Parity',
  colors: [
    ['soft', ['tint', 'accent', 0.45]],
    ['deep', ['tint', 'accent', -0.5]],
    ['blend', ['mix', 'soft', '#7a3412', 0.35]],
    ['tube', ['hsl', 'accent', 48, [1, 0, 0.8, 1], 0.58]],
    ['band', ['hsl', 'accent', -10, 0.6, [1, -0.22, 0, 1]]],
    ['face', ['luma', 'accent', 0.7843137, 'accent', ['tint', 'accent', 0.45]]],
    ['glaze', ['darken', ['hsl', 'accent', 0, [0.9, 0, 0.405, 0.9], [1, 0, 0.3, 0.46]], 0.42, '#1a1206', 0.12]],
    ['base', ['darken', 'soft', 0.6, ['hsl', 'accent', -8, [1, 0, 0.5, 1], 0.3], 0.12]],
    ['pop', ['hueNear', 'accent', 355, 40, '#ffd21f', 'deep']],
  ],
  layers: [
    { rect: [4, 7, 100, 100], rx: [1, 0], fill: 'deep', opacity: 0.35, blur: 2.2 },
    { rect: [4, 4, 100, 100], rx: [1, -2], fill: { linear: [0, 0, 1, 1], stops: [[0, 'face'], [0.5, 'base', 0.8], [1, 'band']] },
      shadow: { dy: 2, blur: 2.4, color: '#000000', opacity: 0.4 } },
    { circle: [54, 53, 47], stroke: { radial: [0.4, 0.3, 0.7], stops: [[0, '#ffffff'], [1, 'glaze', 0]], units: 'box' }, width: 1.4, dash: [2.4, 1.7], cap: 'round' },
    { ellipse: [38, 25, 20, 9], rotate: -28, fill: '#ffffff', opacity: 0.5 },
    { path: 'M18 40C22 18 40 9 54 9s32 9 36 31C80 30 68 27 54 27S28 30 18 40Z', fill: 'soft', dx: -1, dy: 1 },
    { group: [
      { rect: [12, 12, 84, 84], rx: 9, fill: 'blend' },
      { glyph: { scale: 2.7, color: '#000000', mode: 'blob', width: [0.75, 1.7, 0] }, erase: true },
      { circle: [54, 54, 6], fill: '#000000', erase: true, opacity: 0.5 },
    ], clip: { rect: [6, 6, 96, 96], rx: [1, -2] }, shadow: { dy: 1.3, blur: 1.5, color: 'deep', opacity: 0.55 } },
    { glyph: { scale: 2.5, color: { linear: [24, 24, 84, 84], stops: [[0, 'tube'], [1, 'glaze']], units: 'user' }, width: [1.155, 1.89, 0], round: true } },
    { glyph: { scale: 2.75, color: 'tube', detail: 'band', split: true, width: [1, 0, 0.5] }, blur: 1.4 },
    { glyph: { scale: 3, color: 'face', parts: 'inner', width: [1.21, 1.98, 0], round: true } },
    { glyph: { scale: 3, color: 'deep', parts: 'outer', mode: 'blob', width: [0.4125, 2.575, 0] }, opacity: 0.3 },
    { group: [{ group: [{ pixel: { width: [1.15, 0], min: 1.9, base: 'accent', edge: 'deep', hi: 'soft', shade: 'band', spark: 'tube', mark: '#ffffff', markShade: 'face', outline: 'deep' } }] }], opacity: 0.2 },
  ],
};

const small = { v: 1, name: 'x', layers: [{ circle: [54, 54, 40], fill: 'accent' }] };
const withLayer = (l: unknown) => ({ ...small, layers: [l] });
const nest = (n: number): unknown => (n ? ['tint', nest(n - 1), 0.1] : 'accent');
const groups = (n: number): unknown => (n ? { group: [groups(n - 1)] } : { circle: [54, 54, 40], fill: 'accent' });
const INVALID: [string, unknown][] = [
  ['unknown top-level key', { ...small, extra: 1 }],
  ['v is not 1', { ...small, v: 2 }],
  ['empty name', { ...small, name: '' }],
  ['name over 32 characters', { ...small, name: 'n'.repeat(33) }],
  ['name with a control character', { ...small, name: 'a\nb' }],
  ['colour named accent', { ...small, colors: [['accent', '#000000']] }],
  ['colour name used twice', { ...small, colors: [['a', '#000000'], ['a', '#ffffff']] }],
  ['colour names a later entry', { ...small, colors: [['a', 'b'], ['b', '#ffffff']] }],
  ['bad colour name', { ...small, colors: [['Bad', '#000000']] }],
  ['three-digit hex', withLayer({ circle: [54, 54, 40], fill: '#fff' })],
  ['unknown colour op', withLayer({ circle: [54, 54, 40], fill: ['lighten', 'accent', 0.2] })],
  ['tint out of range', withLayer({ circle: [54, 54, 40], fill: ['tint', 'accent', 2] })],
  ['wrong colour arity', withLayer({ circle: [54, 54, 40], fill: ['mix', 'accent', '#000000'] })],
  ['hsl clamp lo above hi', withLayer({ circle: [54, 54, 40], fill: ['hsl', 'accent', 0, [1, 0, 0.8, 0.2], 0.5] })],
  ['colour nested 7 deep', withLayer({ circle: [54, 54, 40], fill: nest(7) })],
  ['33 colours', { ...small, colors: Array.from({ length: 33 }, (_, i) => ['c' + i, '#000000']) }],
  ['no layers', { ...small, layers: [] }],
  ['49 layers', { ...small, layers: Array.from({ length: 49 }, () => small.layers[0]) }],
  ['groups 4 deep', withLayer(groups(4))],
  ['empty group', withLayer({ group: [] })],
  ['layer with two kinds', withLayer({ circle: [54, 54, 40], rect: [0, 0, 1, 1], fill: 'accent' })],
  ['unknown layer key', withLayer({ circle: [54, 54, 40], fill: 'accent', rx: 3 })],
  ['shape without fill or stroke', withLayer({ circle: [54, 54, 40] })],
  ['width without stroke', withLayer({ circle: [54, 54, 40], fill: 'accent', width: 2 })],
  ['stroke width over 30', withLayer({ circle: [54, 54, 40], stroke: 'accent', width: 31 })],
  ['zero dash', withLayer({ circle: [54, 54, 40], stroke: 'accent', dash: [0] })],
  ['square cap', withLayer({ circle: [54, 54, 40], stroke: 'accent', cap: 'square' })],
  ['negative rect width', withLayer({ rect: [0, 0, -1, 10], fill: 'accent' })],
  ['coordinate out of range', withLayer({ circle: [301, 54, 40], fill: 'accent' })],
  ['path with a disallowed character', withLayer({ path: 'M0 0L10 10"/><script>', fill: 'accent' })],
  ['path over 600 characters', withLayer({ path: 'M0 0' + 'L1 1'.repeat(150), fill: 'accent' })],
  ['opacity above 1', withLayer({ circle: [54, 54, 40], fill: 'accent', opacity: 1.5 })],
  ['offset beyond 54', withLayer({ circle: [54, 54, 40], fill: 'accent', dx: 60 })],
  ['blur above 20', withLayer({ circle: [54, 54, 40], fill: 'accent', blur: 21 })],
  ['blur with shadow', withLayer({ circle: [54, 54, 40], fill: 'accent', blur: 1, shadow: { color: '#000000' } })],
  ['shadow without colour', withLayer({ circle: [54, 54, 40], fill: 'accent', shadow: { dy: 1 } })],
  ['clip with paint keys', withLayer({ circle: [54, 54, 40], fill: 'accent', clip: { rect: [0, 0, 10, 10], fill: 'accent' } })],
  ['erase outside a group', withLayer({ circle: [54, 54, 40], fill: 'accent', erase: true })],
  ['erase is false', withLayer({ group: [{ circle: [54, 54, 40], fill: 'accent', erase: false }] })],
  ['erase with blur', withLayer({ group: [{ circle: [54, 54, 40], fill: 'accent', erase: true, blur: 1 }] })],
  ['erase on a group', withLayer({ group: [{ group: [{ circle: [54, 54, 40], fill: 'accent' }], erase: true }] })],
  ['one gradient stop', withLayer({ circle: [54, 54, 40], fill: { linear: [0, 0, 1, 1], stops: [[0, 'accent']] } })],
  ['decreasing stop offsets', withLayer({ circle: [54, 54, 40], fill: { linear: [0, 0, 1, 1], stops: [[0.6, 'accent'], [0.2, '#000000']] } })],
  ['radial with zero radius', withLayer({ circle: [54, 54, 40], fill: { radial: [0.5, 0.5, 0], stops: [[0, 'accent'], [1, '#000000']] } })],
  ['gradient with linear and radial', withLayer({ circle: [54, 54, 40], fill: { linear: [0, 0, 1, 1], radial: [0.5, 0.5, 0.5], stops: [[0, 'accent'], [1, '#000000']] } })],
  ['box gradient on a glyph', withLayer({ glyph: { scale: 2, color: { linear: [0, 0, 1, 1], stops: [[0, 'accent'], [1, '#000000']] } } })],
  ['glyph scale above 4', withLayer({ glyph: { scale: 5, color: 'accent' } })],
  ['glyph without colour', withLayer({ glyph: { scale: 2 } })],
  ['blob with a gradient', withLayer({ glyph: { scale: 2, mode: 'blob', color: { linear: [0, 0, 1, 1], stops: [[0, 'accent'], [1, '#000000']], units: 'user' } } })],
  ['blob with detail', withLayer({ glyph: { scale: 2, mode: 'blob', color: 'accent', detail: '#000000' } })],
  ['blob width with extra', withLayer({ glyph: { scale: 2, mode: 'blob', color: 'accent', width: [1, 0, 1] } })],
  ['unknown glyph parts', withLayer({ glyph: { scale: 2, color: 'accent', parts: 'middle' } })],
  ['pixel missing a colour', withLayer({ pixel: { width: [1.15, 0], min: 1.9, base: 'accent', edge: 'accent', hi: 'accent', shade: 'accent', spark: 'accent', mark: 'accent', markShade: 'accent' } })],
  ['JSON over 12,000 characters', { ...small, layers: Array.from({ length: 40 }, () => ({ path: 'M0 0' + 'L1 1'.repeat(70), fill: 'accent' })) }],
  ['nested over 10 deep', withLayer({ group: [{ group: [{ group: [{ circle: [54, 54, 40], fill: { linear: [0, 0, 1, 1], stops: [[0, 'accent'], [1, '#000000']] } }] }] }] })],
];

const blurs = (n: number) => Array.from({ length: n }, () => ['blur', 'S', 1]);
const chain = (first: unknown[], rest: number) => [first, ...Array.from({ length: rest }, (_, k) => ['matrix', k, 1, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 1, 0])];
const noise = (octaves = 1) => ['noise', 'fractalNoise', .5, .5, octaves, 1];
const filtered = (filter: unknown, extra = {}) => ({ circle: [54, 54, 40], fill: 'accent', filter, ...extra });
INVALID.push(
  ['hueNear with five values', withLayer({ circle: [54, 54, 40], fill: ['hueNear', 'accent', 355, 40, '#000000'] })],
  ['hueNear tolerance above 180', withLayer({ circle: [54, 54, 40], fill: ['hueNear', 'accent', 355, 181, '#000000', '#ffffff'] })],
  ['turn on a shape', withLayer({ circle: [54, 54, 40], fill: 'accent', turn: 10 })],
  ['turn beyond 360', withLayer({ group: [small.layers[0]], turn: 361 })],
  ['pattern on a glyph', withLayer({ glyph: { scale: 2, color: { pattern: ['dot', 3, 1, 0, 0, 0, 'accent', 1] } } })],
  ['dot wider than half its pitch', withLayer({ circle: [54, 54, 40], fill: { pattern: ['dot', 3, 1.6, 0, 0, 0, 'accent', 1] } })],
  ['pattern pitch under .75', withLayer({ circle: [54, 54, 40], fill: { pattern: ['bar', .5, .2, 0, 0, 0, 'accent', 1] } })],
  ['unknown pattern kind', withLayer({ circle: [54, 54, 40], fill: { pattern: ['star', 3, 1, 0, 0, 0, 'accent', 1] } })],
  ['pattern with a url colour', withLayer({ circle: [54, 54, 40], fill: { pattern: ['dot', 3, 1, 0, 0, 0, 'url(#x)', 1] } })],
  ['four patterns', { ...small, layers: Array.from({ length: 4 }, () => ({ circle: [54, 54, 40], fill: { pattern: ['dot', 3, 1, 0, 0, 0, 'accent', 1] } })) }],
  ['mask inside a mask', withLayer({ ...small.layers[0], mask: { ...small.layers[0], mask: small.layers[0] } })],
  ['erase at a mask root', withLayer({ group: [{ ...small.layers[0], mask: { ...small.layers[0], erase: true } }] })],
  ['four masks', { ...small, layers: Array.from({ length: 4 }, () => ({ ...small.layers[0], mask: small.layers[0] })) }],
  ['filter step reads a later step', withLayer(filtered([['blur', 1, 1], noise()]))],
  ['filter step reads itself', withLayer(filtered([['blur', 0, 1]]))],
  ['unreachable filter step', withLayer(filtered([noise(), ['blur', 'S', 1]]))],
  ['filter input not an integer', withLayer(filtered([noise(), ['blur', 0.5, 1]]))],
  ['13 filter steps', withLayer(filtered(chain(['blur', 'S', 1], 12)))],
  ['five filters', { ...small, layers: Array.from({ length: 5 }, () => filtered([['blur', 'S', 1]])) }],
  ['21 filter steps in all', { ...small, layers: [filtered(chain(['blur', 'S', 1], 10)), filtered(chain(['blur', 'S', 1], 9))] }],
  ['nine noise octaves', { ...small, layers: [filtered([noise(4)]), filtered([noise(4)]), filtered([noise(1)])] }],
  ['five octaves in one noise', withLayer(filtered([noise(5)]))],
  ['three lights', withLayer(filtered([['light', 'A', 1, 0, 45, '#ffffff', 1], ['light', 0, 1, 0, 45, '#ffffff', 1], ['light', 1, 1, 0, 45, '#ffffff', 1]]))],
  ['three warps', withLayer(filtered([['warp', 'S', 'S', 1, 'R', 'G'], ['warp', 0, 'S', 1, 'R', 'G'], ['warp', 1, 'S', 1, 'R', 'G']]))],
  ['warp channel X', withLayer(filtered([['warp', 'S', 'S', 1, 'X', 'G']]))],
  ['unknown comp op', withLayer(filtered([['comp', 'S', 'A', 'xor']]))],
  ['seven blurs', withLayer(filtered(blurs(1).concat(Array.from({ length: 6 }, (_, k) => ['blur', k, 1]))))],
  ['seven buffers alive', withLayer(filtered([...Array.from({ length: 6 }, () => noise()), ['comp', 0, 1, 'over'], ['comp', 6, 2, 'over'], ['comp', 7, 3, 'over'], ['comp', 8, 4, 'over'], ['comp', 9, 5, 'over']]))],
  ['too costly', withLayer(filtered([noise(4), ['light', 0, 1, 0, 45, '#ffffff', 1], ['light', 1, 1, 0, 45, '#ffffff', 1], ['blur', 2, 1], ['blur', 3, 1], ['blur', 4, 1], ['blur', 5, 1], ['blur', 6, 1], ['blur', 7, 1], ...chain(['blur', 8, 0], 3).slice(1).map(t => { const m = [...t]; m[1] = (m[1] as number) + 8; return m; })], { region: ['box', -.5, -.5, 2, 2] }))],
  ['filter with blur', withLayer(filtered([['blur', 'S', 1]], { blur: 1 }))],
  ['space without filter', withLayer({ ...small.layers[0], space: 'linearRGB' })],
  ['unknown space', withLayer(filtered([['blur', 'S', 1]], { space: 'display-p3' }))],
  ['region without an effect', withLayer({ ...small.layers[0], region: 'canvas' })],
  ['region box too wide', withLayer(filtered([['blur', 'S', 1]], { region: ['box', -.5, -.5, 2.5, 2] }))],
  ['erase with a filter', withLayer({ group: [{ ...small.layers[0], erase: true, filter: [['blur', 'S', 1]] }] })],
  ['dash under .25', withLayer({ circle: [54, 54, 40], stroke: 'accent', dash: [.2] })],
  ['dash too fine for its path', withLayer({ rect: [0, 0, 300, 300], stroke: 'accent', dash: [.25] })],
  ['outline with detail', withLayer({ glyph: { scale: 2, mode: 'outline', color: 'accent', detail: '#000000' } })],
  ['outline width above 8', withLayer({ glyph: { scale: 2, mode: 'outline', color: 'accent', width: [9, 0, 0] } })],
  ['matrix with 19 values', withLayer(filtered([['matrix', 'S', ...Array(19).fill(0)]]))],
  ['matrix value as a string', withLayer(filtered([['matrix', 'S', ...Array(19).fill(0), '1']]))],
  ['noise frequency NaN text', withLayer(filtered([['noise', 'turbulence', 'NaN', .5, 1, 1]]))],
);
/** Exactly at the limits: both readers must take these. */
const EDGE: unknown[] = [
  { ...small, layers: [filtered(blurs(1).concat(Array.from({ length: 5 }, (_, k) => ['blur', k, 1])))] },
  { ...small, layers: Array.from({ length: 4 }, () => filtered([['blur', 'S', 1]])) },
  { ...small, layers: [filtered([noise(4)]), filtered([noise(4)])] },
  { ...small, layers: Array.from({ length: 3 }, () => ({ ...small.layers[0], mask: small.layers[0] })) },
  withLayer(filtered([...Array.from({ length: 5 }, () => noise()), ['comp', 0, 1, 'over'], ['comp', 5, 2, 'over'], ['comp', 6, 3, 'over'], ['comp', 7, 4, 'over']])),
  withLayer({ rect: [0, 0, 300, 300], stroke: 'accent', dash: [.3] }),
  withLayer({ group: [small.layers[0]], turn: -360 }),
  withLayer({ circle: [54, 54, 40], fill: { pattern: ['dot', 3, 1.5, 0, 0, 0, 'accent', 1] } }),
  withLayer({ glyph: { scale: 2, mode: 'outline', color: 'accent', width: [8, 8, 0] } }),
  withLayer(filtered([['blur', 'S', 1]], { region: ['box', -.5, -.5, 2, 2], space: 'linearRGB' })),
];
const THEMES = [{ accent: '#e63946', radius: 24, weight: 2 }, { accent: '#3a7bd5', radius: 0, weight: .5 }, { accent: '#f5c518', radius: 50, weight: 4 }];

const cellRows = (cells: boolean[][]) => cells.map(r => r.map(c => (c ? '1' : '0')).join(''));

function computeFixture(valid: unknown[]) {
  const style = parseIconStyle(STYLE);
  return {
    style: STYLE,
    colors: ACCENTS.map(accent => ({ accent, values: styleColors(style, accent) })),
    glyphs: GLYPH_IDS.map(id => {
      const parts = glyphParts(GLYPHS[id]);
      return { id, closed: parts.map(p => p.closed), inner: parts.map(p => p.inner), cells: cellRows(glyphCells(GLYPHS[id], Math.max(2 * 1.15, 1.9))) };
    }),
    invalid: INVALID.map(([, spec]) => spec),
    edge: EDGE,
    valid,
    // What each style spends, and its filter regions per glyph and theme: the app must decide and place the same.
    budgets: [STYLE, ...valid, ...EDGE].map(iconStyleBudget),
    regions: (valid as IconStyle[]).map(spec => GLYPH_IDS.flatMap(id => THEMES.map(t => styleRegions(GLYPHS[id], parseIconStyle(spec), t)))),
  };
}

/** Balanced tags, unique ids, and every url(#id) defined. */
function checkSvg(svg: string) {
  const stack: string[] = [];
  let balanced = true;
  for (const [, close, name, self] of svg.matchAll(/<(\/?)([a-zA-Z]+)[^<>]*?(\/?)>/g)) {
    if (close) balanced &&= stack.pop() === name;
    else if (!self) stack.push(name);
  }
  expect(balanced && !stack.length).toBe(true);
  const ids = [...svg.matchAll(/ id="([^"]+)"/g)].map(m => m[1]);
  expect(new Set(ids).size).toBe(ids.length);
  const missing = [...svg.matchAll(/url\(#([^)]+)\)/g)].map(m => m[1]).filter(ref => !ids.includes(ref));
  expect(missing).toEqual([]);
  expect(svg).not.toMatch(/NaN|undefined|Infinity|<script|<image|<text|href=/);
}

describe('icon styles (vstyle-1)', () => {
  it("refuses every broken rule", () => {
    for (const [why, spec] of INVALID) expect(() => parseIconStyle(spec), why).toThrow(/Invalid icon style/);
    for (const spec of EDGE) expect(() => parseIconStyle(spec), JSON.stringify(spec)).not.toThrow();
    expect(() => parseIconStyle(STYLE)).not.toThrow();
  });

  it('evaluates colour ops as the doc defines them', () => {
    const c = (expr: unknown, accent = '#3a7bd5') => styleColors(parseIconStyle({ ...small, colors: [['x', expr]] }), accent).x;
    expect(c(['tint', 'accent', 0.5], '#000000')).toBe('#808080'); // 127.5 rounds up
    expect(c(['tint', 'accent', -0.5], '#ffffff')).toBe('#808080');
    expect(c(['mix', '#000000', '#ffffff', 0.25])).toBe('#404040');
    expect(c(['hsl', '#ff0000', 120, 1, 0.5])).toBe('#00ff00');
    expect(c(['hsl', '#808080', 0, [1, 0, 0.5, 1], 0.5])).toBe('#bf4040'); // grey has hue 0, saturation raised to 0.5
    expect(c(['luma', 'accent', 0.5, '#ffffff', '#000000'], '#f5c518')).toBe('#ffffff');
    expect(c(['luma', 'accent', 0.5, '#ffffff', '#000000'], '#222222')).toBe('#000000');
    expect(c(['darken', '#ffffff', 0.5, '#000000', 0.5])).toBe('#404040');
    expect(c('#ABCDEF')).toBe('#abcdef');
    expect(c(['hueNear', 'accent', 355, 40, '#000000', '#ffffff'], '#ff0000')).toBe('#000000'); // hue 0 is 5 degrees round
    expect(c(['hueNear', 'accent', 355, 40, '#000000', '#ffffff'], '#808080')).toBe('#000000'); // greys have hue 0
    expect(c(['hueNear', 'accent', 355, 40, '#000000', '#ffffff'], '#00ff00')).toBe('#ffffff');
    expect(c(['hueNear', 'accent', 0, 0, '#000000', '#ffffff'], '#ff0000')).toBe('#ffffff'); // strictly within
  });

  it('draws well-formed SVG for every glyph and accent', () => {
    const style = parseIconStyle(STYLE);
    for (const id of GLYPH_IDS) {
      for (const accent of ['#3a7bd5', '#ffffff', '#000000']) {
        const svg = renderStyledIcon(GLYPHS[id], style, { accent, radius: 30, weight: 2 });
        expect(svg.startsWith('<svg xmlns="http://www.w3.org/2000/svg" width="432" height="432" viewBox="0 0 108 108">')).toBe(true);
        checkSvg(svg);
        for (const f of svg.match(/<filter [^>]*>/g) ?? []) expect(f).toContain('color-interpolation-filters="sRGB"');
      }
    }
    const a = renderStyledIcon(GLYPHS.calendar, style, { accent: '#3a7bd5', radius: 30, weight: 2 });
    const b = renderStyledIcon(GLYPHS.whatsapp, style, { accent: '#3a7bd5', radius: 30, weight: 2 });
    const ids = (s: string) => new Set([...s.matchAll(/ id="([^"]+)"/g)].map(m => m[1]));
    expect([...ids(a)].filter(x => ids(b).has(x))).toEqual([]);
    expect(() => renderStyledIcon(GLYPHS.calendar, style, { accent: 'red', radius: 30, weight: 2 })).toThrow();
  }, 15_000);

  it('matches the parity fixture the app tests read', () => {
    const update = process.env.UPDATE_FIXTURES === '1';
    const old = fs.existsSync(FIXTURE) ? JSON.parse(fs.readFileSync(FIXTURE, 'utf8')) : null;
    const valid = update && fs.existsSync(ANVIL_SPECS)
      ? fs.readdirSync(ANVIL_SPECS).filter((f: string) => f.endsWith('.json')).sort().map((f: string) => JSON.parse(fs.readFileSync(path.join(ANVIL_SPECS, f), 'utf8')))
      : old?.valid ?? [];
    const fixture = computeFixture(valid);
    if (update) fs.writeFileSync(FIXTURE, JSON.stringify(fixture, null, 1) + '\n');
    else expect(old).toEqual(fixture);
    expect(fixture.valid.length).toBeGreaterThanOrEqual(14);
    for (const spec of fixture.valid as IconStyle[]) {
      const style = parseIconStyle(spec);
      checkSvg(renderStyledIcon(GLYPHS.calendar, style, { accent: '#e63946', radius: 30, weight: 2 }));
      checkSvg(renderStyledIcon(GLYPHS.h_and_m, style, { accent: '#3a7bd5', radius: 0, weight: 0.5 }));
    }
  });
});

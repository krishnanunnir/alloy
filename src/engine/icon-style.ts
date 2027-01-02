// Icon styles (`vstyle-1`): data that draws layers around an app's glyph. docs/ICON-STYLES.md is the contract;
// the app draws the same JSON in render/StyleIconPainter.kt. No code runs from a style.
import { vectorMark, type VectorGlyph } from './vector-glyph.ts';

export type StyleColor = string | readonly unknown[];
export interface StyleGradient {
  linear?: [number, number, number, number];
  radial?: [number, number, number];
  stops: [number, StyleColor, number?][];
  units?: 'box' | 'user';
}
/** `[kind, pitch, extent, angle, x, y, colour, opacity]`: a square userSpaceOnUse tile, `translate(x y) rotate(angle)`. */
export interface StylePattern { pattern: ['dot' | 'bar', number, number, number, number, number, StyleColor, number] }
export type StylePaint = StyleColor | StyleGradient | StylePattern;
/** A filter step's input: `S` (SourceGraphic), `A` (SourceAlpha) or an earlier step's index. */
export type StyleInput = 'S' | 'A' | number;
export type StyleStep = readonly unknown[];
export type StyleRegion = 'canvas' | ['box', number, number, number, number];
export interface StyleShadow { dx?: number; dy?: number; blur?: number; color: StyleColor; opacity?: number }
export interface StyleGlyph {
  scale: number;
  color: StylePaint;
  detail?: StylePaint;
  split?: boolean;
  parts?: 'all' | 'outer' | 'inner';
  mode?: 'stroke' | 'blob' | 'outline';
  width?: [number, number, number];
  round?: boolean;
}
export interface StylePixel {
  width: [number, number];
  min: number;
  base: StyleColor; edge: StyleColor; hi: StyleColor; shade: StyleColor; spark: StyleColor;
  mark: StyleColor; markShade: StyleColor; outline: StyleColor;
}
export interface StyleClip {
  rect?: [number, number, number, number];
  rx?: number | [number, number];
  circle?: [number, number, number];
  ellipse?: [number, number, number, number];
  rotate?: number;
  path?: string;
}
export interface StyleLayer extends StyleClip {
  opacity?: number;
  dx?: number;
  dy?: number;
  blur?: number;
  shadow?: StyleShadow;
  clip?: StyleClip;
  erase?: true;
  fill?: StylePaint;
  stroke?: StylePaint;
  width?: number;
  dash?: number[];
  cap?: 'butt' | 'round';
  glyph?: StyleGlyph;
  pixel?: StylePixel;
  group?: StyleLayer[];
  turn?: number;
  mask?: StyleLayer;
  filter?: StyleStep[];
  space?: 'sRGB' | 'linearRGB';
  region?: StyleRegion;
}
export interface IconStyle {
  v: 1;
  name: string;
  colors?: [string, StyleColor][];
  layers: StyleLayer[];
}
export interface StyleTheme { accent: string; radius: number; weight: number }

export const ICON_STYLE_LIMITS = { json: 12000, depth: 10, colors: 32, layers: 48, groupDepth: 3, colorDepth: 6, path: 600, name: 32 } as const;
/** Whole-style budgets for the texture features (masks included). docs/ICON-STYLES.md, "Limits". */
export const ICON_STYLE_BUDGET = {
  graphs: 4, steps: 20, stepsPerGraph: 12, octaves: 8, lights: 2, warps: 2, patterns: 3, masks: 3, blurs: 6, cost: 128,
  buffers: 6, dashSegments: 4096, scratch: 32 * 1024 * 1024,
} as const;
/** Worst-case filter window side in pixels at the 216 px working size (236 units at 2 px per unit). */
const WINDOW = 472;

// ---------- validation ----------
const HEX = /^#[0-9a-fA-F]{6}$/;
const NAME = /^[a-z][a-zA-Z0-9]{0,15}$/;
const PATH = /^[Mm][MmLlHhVvCcSsQqTtAaZz0-9eE., +\-\s]+$/;
const SHAPES = ['rect', 'circle', 'ellipse', 'path'] as const;
const KINDS = [...SHAPES, 'glyph', 'pixel', 'group'] as const;
const COMMON = ['opacity', 'dx', 'dy', 'blur', 'shadow', 'clip', 'erase', 'mask', 'filter', 'space', 'region'];
const PAINT_KEYS = ['fill', 'stroke', 'width', 'dash', 'cap'];

const fail = (why: string): never => { throw new Error('Invalid icon style: ' + why); };
const isObj = (x: unknown): x is Record<string, unknown> => !!x && typeof x === 'object' && !Array.isArray(x);
const only = (o: Record<string, unknown>, keys: readonly string[], where: string) => {
  for (const k of Object.keys(o)) if (!keys.includes(k)) fail(`unknown key "${k}" in ${where}`);
};
const num = (x: unknown, lo: number, hi: number, what: string) =>
  (typeof x === 'number' && Number.isFinite(x) && x >= lo && x <= hi ? x : fail(what)) as number;
const nums = (x: unknown, n: number, lo: number, hi: number, what: string) =>
  (Array.isArray(x) && x.length === n ? x.map(v => num(v, lo, hi, what)) : fail(what)) as number[];
const coord = (x: unknown, what: string) => num(x, -200, 300, what);
function depthOf(x: unknown): number {
  if (Array.isArray(x)) return 1 + Math.max(0, ...x.map(depthOf));
  if (isObj(x)) return 1 + Math.max(0, ...Object.values(x).map(depthOf));
  return 0;
}

function checkColor(c: unknown, names: Set<string>, d = 1): void {
  if (typeof c === 'string') {
    if (!(HEX.test(c) || c === 'accent' || names.has(c))) fail(`unknown colour "${c}"`);
    return;
  }
  if (!Array.isArray(c) || d > ICON_STYLE_LIMITS.colorDepth) fail('colour');
  const [op, ...a] = c as unknown[];
  const sub = (x: unknown) => checkColor(x, names, d + 1);
  const arity = (n: number) => a.length === n || fail(`${String(op)} takes ${n} arguments`);
  const sl = (x: unknown) => {
    if (typeof x === 'number') return num(x, 0, 1, 'hsl value');
    const [mul, add, lo, hi] = nums(x, 4, -200, 300, 'hsl clamp');
    if (!(lo >= 0 && hi <= 1 && lo <= hi)) fail('hsl clamp');
    return mul + add;
  };
  switch (op) {
    case 'tint': arity(2); sub(a[0]); num(a[1], -1, 1, 'tint'); break;
    case 'mix': arity(3); sub(a[0]); sub(a[1]); num(a[2], 0, 1, 'mix'); break;
    case 'hsl': arity(4); sub(a[0]); num(a[1], -360, 360, 'hue'); sl(a[2]); sl(a[3]); break;
    case 'luma': arity(4); sub(a[0]); num(a[1], 0, 1, 'luma'); sub(a[2]); sub(a[3]); break;
    case 'darken': arity(4); sub(a[0]); num(a[1], 0, 1, 'darken'); sub(a[2]); num(a[3], 0, 1, 'darken step'); break;
    case 'hueNear': arity(5); sub(a[0]); num(a[1], 0, 360, 'hue centre'); num(a[2], 0, 180, 'hue tolerance'); sub(a[3]); sub(a[4]); break;
    default: fail(`unknown colour op "${String(op)}"`);
  }
}

function checkPaint(p: unknown, names: Set<string>, userOnly = false) {
  if (!isObj(p)) return checkColor(p, names);
  only(p, ['linear', 'radial', 'stops', 'units'], 'gradient');
  if (('linear' in p) === ('radial' in p)) fail('gradient needs one of linear or radial');
  if ('linear' in p) nums(p.linear, 4, -200, 300, 'linear');
  else if (nums(p.radial, 3, -200, 300, 'radial')[2] <= 0) fail('radial r');
  if (p.units !== undefined && p.units !== 'box' && p.units !== 'user') fail('units');
  if (userOnly && p.units !== 'user') fail('a glyph takes only user gradients');
  const stops = Array.isArray(p.stops) && p.stops.length >= 2 && p.stops.length <= 8 ? p.stops : fail('stops');
  let last = 0;
  for (const s of stops) {
    if (!Array.isArray(s) || s.length < 2 || s.length > 3) fail('stop');
    const o = num(s[0], 0, 1, 'stop offset');
    if (o < last) fail('stop offsets decrease');
    last = o;
    checkColor(s[1], names);
    if (s.length === 3) num(s[2], 0, 1, 'stop opacity');
  }
}

function checkGeometry(l: Record<string, unknown>, kind: string) {
  if (kind === 'rect') {
    const [, , w, h] = nums(l.rect, 4, -200, 300, 'rect');
    if (w < 0 || h < 0) fail('rect size');
    if (Array.isArray(l.rx)) nums(l.rx, 2, -200, 300, 'rx');
    else if (l.rx !== undefined) num(l.rx, 0, 300, 'rx');
  } else if (kind === 'circle') {
    if (nums(l.circle, 3, -200, 300, 'circle')[2] < 0) fail('circle r');
  } else if (kind === 'ellipse') {
    const [, , rx, ry] = nums(l.ellipse, 4, -200, 300, 'ellipse');
    if (rx < 0 || ry < 0) fail('ellipse radii');
    if (l.rotate !== undefined) num(l.rotate, -360, 360, 'rotate');
  } else if (kind === 'path') {
    const pathStr = l.path;
    if (typeof pathStr !== 'string' || pathStr.length > ICON_STYLE_LIMITS.path || !PATH.test(pathStr)) { fail('path'); return; }
    try { walkPath(pathStr, { move() {}, line() {}, curve() {}, arc() {}, close() {} }); } catch { fail('path'); }
  }
}
const geometryKeys = (kind: string) => [kind, ...(kind === 'rect' ? ['rx'] : kind === 'ellipse' ? ['rotate'] : [])];

const B = ICON_STYLE_BUDGET;
interface Walk {
  names: Set<string>; count: number;
  graphs: number; steps: number; octaves: number; lights: number; warps: number; patterns: number; masks: number; blurs: number;
  cost: number; peaks: number[];
}
/** What a style spends of ICON_STYLE_BUDGET, and each filter's peak live buffers (both readers must agree). */
export type IconStyleBudget = Omit<Walk, 'names'>;

const int = (x: unknown, lo: number, hi: number, what: string) => (Number.isInteger(x) ? num(x, lo, hi, what) : fail(what));
const CHANNELS = ['R', 'G', 'B', 'A'];

function checkPattern(p: Record<string, unknown>, w: Walk) {
  only(p, ['pattern'], 'pattern');
  const t = Array.isArray(p.pattern) && p.pattern.length === 8 ? p.pattern : fail('pattern');
  if (t[0] !== 'dot' && t[0] !== 'bar') fail('pattern kind');
  const pitch = num(t[1], .75, 48, 'pattern pitch');
  if (num(t[2], 0, t[0] === 'dot' ? pitch / 2 : pitch, 'pattern extent') <= 0) fail('pattern extent');
  num(t[3], -360, 360, 'pattern angle');
  coord(t[4], 'pattern x'); coord(t[5], 'pattern y');
  checkColor(t[6], w.names);
  num(t[7], 0, 1, 'pattern opacity');
  if (++w.patterns > B.patterns) fail('too many patterns');
  w.cost += 1;
}

/** Cost multiplier for a pass over `region`: 1 for the canvas, the box's area in bounding boxes, 5 for the old wide window. */
function regionFactor(r: unknown): number {
  if (r === undefined) return 5;
  if (r === 'canvas') return 1;
  const t = Array.isArray(r) && r.length === 5 && r[0] === 'box' ? r : fail('region');
  num(t[1], -.5, 0, 'region x'); num(t[2], -.5, 0, 'region y');
  // shortcut: prices a box as if its geometry filled the canvas (the painter crops work to the visible clip); price true bounds if big marks appear.
  return Math.ceil(num(t[3], 1, 2, 'region width') * num(t[4], 1, 2, 'region height'));
}

/** Backward reachability from the last step, then the most float buffers alive at once:
 *  S while anything still reads S or A (A is a view of S), every earlier result still to be read, the step's own output and a blur's temporary. */
export function filterSchedule(steps: readonly StyleStep[]): { last: number[]; peak: number } {
  const n = steps.length, ins = steps.map(inputsOf), reach = new Array<boolean>(n).fill(false), last = new Array<number>(n).fill(-1);
  reach[n - 1] = true;
  for (let k = n - 1; k >= 0; k--) if (reach[k]) for (const i of ins[k]) if (typeof i === 'number') reach[i] = true;
  if (reach.some(r => !r)) fail('unreachable filter step');
  let lastS = -1;
  ins.forEach((list, k) => { for (const i of list) if (typeof i === 'number') last[i] = k; else lastS = k; });
  last[n - 1] = n;
  let peak = 0;
  for (let k = 0; k < n; k++) {
    let live = (lastS >= k ? 1 : 0) + 1 + (steps[k][0] === 'blur' ? 1 : 0);
    for (let j = 0; j < k; j++) if (last[j] >= k) live++;
    peak = Math.max(peak, live);
  }
  return { last, peak };
}
function inputsOf(t: StyleStep): StyleInput[] {
  switch (t[0]) {
    case 'noise': case 'flood': return [];
    case 'warp': case 'comp': case 'math': return [t[1], t[2]] as StyleInput[];
    default: return [t[1]] as StyleInput[];
  }
}

function checkFilter(f: unknown, w: Walk, factor: number, nest: number) {
  const steps = Array.isArray(f) && f.length >= 1 && f.length <= B.stepsPerGraph ? f : fail('filter');
  if (++w.graphs > B.graphs) fail('too many filters');
  let units = 0;
  steps.forEach((x, k) => {
    const t = Array.isArray(x) && x.length ? x : fail('filter step');
    const arity = (n: number) => t.length === n || fail(`${String(t[0])} takes ${n - 1} values`);
    const input = (v: unknown) => v === 'S' || v === 'A' || (Number.isInteger(v) && (v as number) >= 0 && (v as number) < k) || fail(`filter step ${k} input`);
    units += 1;
    switch (t[0]) {
      case 'noise': {
        arity(6);
        if (t[1] !== 'turbulence' && t[1] !== 'fractalNoise') fail('noise kind');
        num(t[2], 0, 2, 'noise frequency'); num(t[3], 0, 2, 'noise frequency');
        const o = int(t[4], 1, 4, 'noise octaves');
        int(t[5], 0, 65535, 'noise seed');
        w.octaves += o; units += o;
        break;
      }
      case 'matrix': arity(22); input(t[1]); for (let i = 2; i < 22; i++) num(t[i], -32, 32, 'matrix'); break;
      case 'blur': arity(3); input(t[1]); num(t[2], 0, 8, 'blur'); w.blurs++; units += 3; break;
      case 'light':
        arity(7); input(t[1]); num(t[2], 0, 8, 'light height'); num(t[3], -360, 360, 'light azimuth'); num(t[4], 0, 90, 'light elevation');
        checkColor(t[5], w.names); num(t[6], 0, 2, 'light gain'); w.lights++; units += 2;
        break;
      case 'warp':
        arity(6); input(t[1]); input(t[2]); num(t[3], -12, 12, 'warp scale');
        if (!CHANNELS.includes(t[4] as string) || !CHANNELS.includes(t[5] as string)) fail('warp channel');
        w.warps++;
        break;
      case 'offset': arity(4); input(t[1]); num(t[2], -54, 54, 'offset'); num(t[3], -54, 54, 'offset'); break;
      case 'flood': arity(3); checkColor(t[1], w.names); num(t[2], 0, 1, 'flood opacity'); break;
      case 'comp': arity(4); input(t[1]); input(t[2]); if (!['over', 'in', 'out', 'multiply'].includes(t[3] as string)) fail('comp op'); break;
      case 'math': arity(7); input(t[1]); input(t[2]); for (let i = 3; i < 7; i++) num(t[i], -8, 8, 'math'); break;
      default: fail(`unknown filter step "${String(t[0])}"`);
    }
  });
  w.steps += steps.length;
  w.cost += units * factor;
  const { peak } = filterSchedule(steps);
  // Float RGBA buffers at the worst window, plus one ARGB offscreen per nesting level and the two around it.
  if (peak > B.buffers || peak * WINDOW * WINDOW * 16 + (nest + 2) * WINDOW * WINDOW * 4 > B.scratch) fail('filter needs too much memory');
  w.peaks.push(peak);
}

/** Upper bound on the dash segments one stroked shape draws. */
function dashSegments(l: Record<string, unknown>, dash: number[]): number {
  let len: number;
  if (l.rect) { const r = l.rect as number[]; len = 2 * (r[2] + r[3]); }
  else if (l.circle) len = 2 * Math.PI * (l.circle as number[])[2];
  else if (l.ellipse) { const e = l.ellipse as number[]; len = 2 * Math.PI * Math.max(e[2], e[3]); }
  else {
    let polys: { pts: Pt[] }[];
    try { polys = flattenPath(l.path as string); } catch { return fail('path'); }
    len = 0;
    for (const { pts } of polys) for (let k = 1; k < pts.length; k++) len += Math.hypot(pts[k][0] - pts[k - 1][0], pts[k][1] - pts[k - 1][1]);
    len *= 1.25; // shortcut: flattened curves run slightly short of their true length; 25% covers it, measure exactly if a style sits near the cap.
  }
  return Math.ceil(len / dash.reduce((a, b) => a + b, 0)) * dash.length;
}

function checkLayer(x: unknown, w: Walk, groupLevel: number, inMask = false) {
  if (++w.count > ICON_STYLE_LIMITS.layers) fail('too many layers');
  const l = isObj(x) ? x : fail('layer');
  const kinds = KINDS.filter(k => k in l);
  if (kinds.length !== 1) fail('a layer needs exactly one kind');
  const kind = kinds[0];
  const shape = (SHAPES as readonly string[]).includes(kind);
  only(l, [...COMMON, ...(shape ? [...geometryKeys(kind), ...PAINT_KEYS] : [kind]), ...(kind === 'group' ? ['turn'] : [])], kind + ' layer');
  if (l.opacity !== undefined) num(l.opacity, 0, 1, 'opacity');
  if (l.dx !== undefined) num(l.dx, -54, 54, 'dx');
  if (l.dy !== undefined) num(l.dy, -54, 54, 'dy');
  if (l.turn !== undefined) num(l.turn, -360, 360, 'turn');
  if (l.blur !== undefined) num(l.blur, 0, 20, 'blur');
  if (l.shadow !== undefined) {
    if (l.blur !== undefined) fail('blur with shadow');
    const s = isObj(l.shadow) ? l.shadow : fail('shadow');
    only(s, ['dx', 'dy', 'blur', 'color', 'opacity'], 'shadow');
    if (s.dx !== undefined) num(s.dx, -54, 54, 'shadow dx');
    if (s.dy !== undefined) num(s.dy, -54, 54, 'shadow dy');
    if (s.blur !== undefined) num(s.blur, 0, 20, 'shadow blur');
    if (s.opacity !== undefined) num(s.opacity, 0, 1, 'shadow opacity');
    checkColor(s.color, w.names);
  }
  if (l.filter !== undefined && (l.blur !== undefined || l.shadow !== undefined)) fail('a layer takes one of filter, blur or shadow');
  const effect = l.filter !== undefined || l.blur !== undefined || l.shadow !== undefined;
  if (l.region !== undefined && !effect) fail('region without filter, blur or shadow');
  if (l.space !== undefined && (l.filter === undefined || (l.space !== 'sRGB' && l.space !== 'linearRGB'))) fail('space');
  if (effect) {
    const factor = l.region === undefined && l.filter !== undefined ? 1 : regionFactor(l.region);
    if (l.filter !== undefined) checkFilter(l.filter, w, factor, groupLevel + (inMask ? 1 : 0));
    else {
      if (++w.blurs > B.blurs) fail('too many blurs and shadows');
      w.cost += 4 * factor;
    }
  }
  if (l.clip !== undefined) {
    const c = isObj(l.clip) ? l.clip : fail('clip');
    const ck = SHAPES.filter(k => k in c);
    if (ck.length !== 1) fail('clip needs exactly one shape');
    only(c, geometryKeys(ck[0]), 'clip');
    checkGeometry(c, ck[0]);
  }
  if (l.erase !== undefined) {
    if (l.erase !== true) fail('erase');
    if (!groupLevel) fail('erase outside a group');
    if (l.blur !== undefined || l.shadow !== undefined || l.clip !== undefined) fail('erase with blur, shadow or clip');
    if (l.filter !== undefined || l.mask !== undefined || l.region !== undefined || l.space !== undefined) fail('erase with filter or mask');
    if (!shape && kind !== 'glyph') fail('erase on a ' + kind);
  }
  if (l.mask !== undefined) {
    if (inMask) fail('mask inside a mask');
    if (++w.masks > B.masks) fail('too many masks');
    w.cost += 1;
    const m = isObj(l.mask) ? l.mask : fail('mask');
    if (m.erase !== undefined) fail('erase at a mask root');
    checkLayer(m, w, groupLevel, true);
  }
  if (shape) {
    checkGeometry(l, kind);
    if (l.fill === undefined && l.stroke === undefined) fail('shape needs fill or stroke');
    const paint = (p: unknown) => (isObj(p) && 'pattern' in p ? checkPattern(p, w) : checkPaint(p, w.names));
    if (l.fill !== undefined) paint(l.fill);
    if (l.stroke !== undefined) paint(l.stroke);
    else if (l.width !== undefined || l.dash !== undefined || l.cap !== undefined) fail('width, dash or cap without stroke');
    if (l.width !== undefined) num(l.width, 0, 30, 'width');
    if (l.dash !== undefined) {
      const d = Array.isArray(l.dash) && l.dash.length >= 1 && l.dash.length <= 4 ? l.dash : fail('dash');
      for (const v of d) if (num(v, 0, 300, 'dash') < .25) fail('dash');
      if (dashSegments(l, d as number[]) > B.dashSegments) fail('dash too fine for its path');
    }
    if (l.cap !== undefined && l.cap !== 'butt' && l.cap !== 'round') fail('cap');
  } else if (kind === 'glyph') {
    const g = isObj(l.glyph) ? l.glyph : fail('glyph');
    only(g, ['scale', 'color', 'detail', 'split', 'parts', 'mode', 'width', 'round'], 'glyph');
    num(g.scale, 1, 4, 'glyph scale');
    const fat = g.mode === 'blob' || g.mode === 'outline';
    if (g.mode !== undefined && g.mode !== 'stroke' && !fat) fail('glyph mode');
    if (g.parts !== undefined && !['all', 'outer', 'inner'].includes(g.parts as string)) fail('glyph parts');
    if (g.split !== undefined && typeof g.split !== 'boolean') fail('split');
    if (g.round !== undefined && typeof g.round !== 'boolean') fail('round');
    if (g.color === undefined) fail('glyph color');
    if (fat) {
      if (g.detail !== undefined || g.split !== undefined) fail(`${String(g.mode)} takes no detail or split`);
      checkColor(g.color, w.names);
    } else {
      checkPaint(g.color, w.names, true);
      if (g.detail !== undefined) checkPaint(g.detail, w.names, true);
    }
    if (g.width !== undefined) {
      const [mul, add, extra] = nums(g.width, 3, -200, 300, 'glyph width');
      if (fat && extra !== 0) fail(`${String(g.mode)} width takes no extra`);
      if (g.mode === 'outline' && !(mul >= 0 && mul <= 8 && add >= 0 && add <= 8)) fail('outline width');
    }
  } else if (kind === 'pixel') {
    const p = isObj(l.pixel) ? l.pixel : fail('pixel');
    const colours = ['base', 'edge', 'hi', 'shade', 'spark', 'mark', 'markShade', 'outline'];
    only(p, ['width', 'min', ...colours], 'pixel');
    nums(p.width, 2, -200, 300, 'pixel width');
    num(p.min, 0, 4, 'pixel min');
    for (const k of colours) checkColor(p[k] ?? fail('pixel ' + k), w.names);
  } else {
    if (groupLevel >= ICON_STYLE_LIMITS.groupDepth) fail('groups nest too deep');
    const kids = Array.isArray(l.group) && l.group.length ? l.group : fail('group');
    for (const k of kids) checkLayer(k, w, groupLevel + 1, inMask);
  }
}

function walkStyle(json: unknown): [Record<string, unknown>, Walk, string] {
  const s = isObj(json) ? json : fail('not an object');
  const text = JSON.stringify(s);
  if (text.length > ICON_STYLE_LIMITS.json) fail('too long');
  if (depthOf(s) > ICON_STYLE_LIMITS.depth) fail('nested too deep');
  only(s, ['v', 'name', 'colors', 'layers'], 'style');
  if (s.v !== 1) fail('v');
  if (typeof s.name !== 'string' || !s.name.length || s.name.length > ICON_STYLE_LIMITS.name || /[\x00-\x1f]/.test(s.name)) fail('name');
  const names = new Set<string>();
  if (s.colors !== undefined) {
    const list = Array.isArray(s.colors) && s.colors.length <= ICON_STYLE_LIMITS.colors ? s.colors : fail('colors');
    for (const e of list) {
      if (!Array.isArray(e) || e.length !== 2 || typeof e[0] !== 'string' || !NAME.test(e[0]) || e[0] === 'accent' || names.has(e[0])) fail('colour name');
      checkColor(e[1], names);
      names.add(e[0]);
    }
  }
  const layers = Array.isArray(s.layers) && s.layers.length ? s.layers : fail('layers');
  const w: Walk = { names, count: 0, graphs: 0, steps: 0, octaves: 0, lights: 0, warps: 0, patterns: 0, masks: 0, blurs: 0, cost: 0, peaks: [] };
  for (const l of layers) checkLayer(l, w, 0);
  if (w.steps > B.steps) fail('too many filter steps');
  if (w.octaves > B.octaves) fail('too many noise octaves');
  if (w.lights > B.lights) fail('too many lights');
  if (w.warps > B.warps) fail('too many warps');
  if (w.blurs > B.blurs) fail('too many blurs and shadows');
  if (w.cost > B.cost) fail('too costly');
  return [s, w, text];
}

/** Strict reader: anything unknown, out of range, too big or too costly throws. Returns a plain copy. */
export function parseIconStyle(json: unknown): IconStyle {
  return JSON.parse(walkStyle(json)[2]) as IconStyle;
}

/** What a valid style spends of ICON_STYLE_BUDGET. Throws like parseIconStyle. */
export function iconStyleBudget(json: unknown): IconStyleBudget {
  const { names: _, ...rest } = walkStyle(json)[1];
  return rest;
}

// ---------- colour ----------
const rgbOf = (hex: string) => [1, 3, 5].map(i => parseInt(hex.slice(i, i + 2), 16));
const hexOf = (rgb: number[]) => '#' + rgb.map(c => Math.min(255, Math.max(0, c)).toString(16).padStart(2, '0')).join('');
const lumaOf = (hex: string) => { const [r, g, b] = rgbOf(hex); return (0.299 * r + 0.587 * g + 0.114 * b) / 255; };
const mixHex = (a: string, b: string, t: number) => { const y = rgbOf(b); return hexOf(rgbOf(a).map((c, i) => Math.round(c + (y[i] - c) * t))); };
function hslOf(hex: string) { // anvil b.ts
  const [r, g, b] = rgbOf(hex).map(c => c / 255), max = Math.max(r, g, b), min = Math.min(r, g, b), l = (max + min) / 2, d = max - min;
  if (!d) return [0, 0, l];
  const s = d / (1 - Math.abs(2 * l - 1));
  const h = max === r ? ((g - b) / d + 6) % 6 : max === g ? (b - r) / d + 2 : (r - g) / d + 4;
  return [h * 60, s, l];
}
function hslHex(h: number, s: number, l: number) { // anvil b.ts
  h = ((h % 360) + 360) % 360; s = Math.min(1, Math.max(0, s)); l = Math.min(1, Math.max(0, l));
  const c = (1 - Math.abs(2 * l - 1)) * s, x = c * (1 - Math.abs((h / 60) % 2 - 1)), m = l - c / 2;
  const [r, g, b] = h < 60 ? [c, x, 0] : h < 120 ? [x, c, 0] : h < 180 ? [0, c, x] : h < 240 ? [0, x, c] : h < 300 ? [x, 0, c] : [c, 0, x];
  return hexOf([r + m, g + m, b + m].map(v => Math.round(Math.min(1, Math.max(0, v)) * 255)));
}

function evalColor(c: StyleColor, env: Record<string, string>): string {
  if (typeof c === 'string') return HEX.test(c) ? c.toLowerCase() : env[c];
  const [op, ...a] = c as [string, ...unknown[]];
  const col = (x: unknown) => evalColor(x as StyleColor, env);
  const n = (x: unknown) => x as number;
  switch (op) {
    case 'tint': { const t = n(a[1]); return hexOf(rgbOf(col(a[0])).map(ch => Math.round(ch * (1 - Math.abs(t)) + 255 * Math.max(0, t)))); }
    case 'mix': return mixHex(col(a[0]), col(a[1]), n(a[2]));
    case 'hsl': {
      const [h, s, l] = hslOf(col(a[0]));
      const pick = (x: unknown, v: number) => {
        if (typeof x === 'number') return x;
        const [mul, add, lo, hi] = x as number[];
        return Math.min(hi, Math.max(lo, v * mul + add));
      };
      return hslHex(h + n(a[1]), pick(a[2], s), pick(a[3], l));
    }
    case 'luma': return lumaOf(col(a[0])) > n(a[1]) ? col(a[2]) : col(a[3]);
    case 'hueNear': { // shortest hue distance; greys have hue 0
      const d = Math.abs(hslOf(col(a[0]))[0] - n(a[1])) % 360;
      return Math.min(d, 360 - d) < n(a[2]) ? col(a[3]) : col(a[4]);
    }
    default: { // darken
      let x = col(a[0]);
      const toward = col(a[2]);
      for (let i = 0; i < 40 && lumaOf(x) > n(a[1]); i++) x = mixHex(x, toward, n(a[3]));
      return x;
    }
  }
}

/** The style's colour table for one accent: `accent` plus every named colour, as lowercase `#rrggbb`. */
export function styleColors(style: IconStyle, accent: string): Record<string, string> {
  if (!HEX.test(accent)) throw new Error('Invalid icon theme');
  const env: Record<string, string> = { accent: accent.toLowerCase() };
  for (const [name, c] of style.colors ?? []) env[name] = evalColor(c, env);
  return env;
}

// ---------- glyph part analysis (ported from anvil src/icon-styles/b.ts) ----------
type Shape = VectorGlyph['shapes'][number];
export interface GlyphPart { shape: Shape; box: number[]; closed: boolean; inner: boolean }

function pathPieces(d: string) {
  const tokens = d.match(/[a-zA-Z]|[-+]?(?:\d+\.?\d*|\.\d+)(?:[eE][-+]?\d+)?/g) ?? [];
  type Piece = { parts: string[]; pts: number[][]; closed: boolean };
  const pieces: Piece[] = [];
  let i = 0, cmd = '', cx = 0, cy = 0, sx = 0, sy = 0, cur: Piece | null = null;
  const num = () => Number(tokens[i++]);
  const counts: Record<string, number> = { m: 2, l: 2, h: 1, v: 1, c: 6, s: 4, q: 4, t: 2, a: 7, z: 0 };
  // Arc flags may be packed ("0 01" or "011"); re-split them so the coordinate walk stays aligned.
  const fixFlags = () => {
    for (const k of [3, 4]) {
      const t = tokens[i + k];
      if (t && /^[01]\d/.test(t)) tokens.splice(i + k, 1, t[0], t.slice(1));
    }
  };
  while (i < tokens.length) {
    if (/[a-zA-Z]/.test(tokens[i])) cmd = tokens[i++];
    else if (!cmd) break;
    const lower = cmd.toLowerCase(), rel = cmd !== cmd.toUpperCase();
    if (lower === 'm') {
      const anchor = `M${+cx.toFixed(3)} ${+cy.toFixed(3)}m`;
      const x = num(), y = num();
      // A relative m keeps its implicit relative linetos, so anchor it with an absolute M first.
      const head = rel && pieces.length ? `${anchor}${x} ${y}` : `M${rel ? cx + x : x} ${rel ? cy + y : y}`;
      cx = rel ? cx + x : x; cy = rel ? cy + y : y; sx = cx; sy = cy;
      cur = { parts: [head], pts: [[cx, cy]], closed: false };
      pieces.push(cur);
      cmd = rel ? 'l' : 'L';
      continue;
    }
    if (!cur) break;
    if (lower === 'z') { cur.parts.push('Z'); cur.closed = true; cx = sx; cy = sy; cmd = ''; continue; }
    if (lower === 'a') fixFlags();
    const n = counts[lower];
    if (n === undefined) break;
    const args: number[] = [];
    for (let k = 0; k < n; k++) args.push(num());
    if (args.some(v => !Number.isFinite(v))) break;
    cur.parts.push(cmd + args.join(' '));
    const pt = (x: number, y: number) => rel ? [cx + x, cy + y] : [x, y];
    if (lower === 'h') { cx = rel ? cx + args[0] : args[0]; }
    else if (lower === 'v') { cy = rel ? cy + args[0] : args[0]; }
    else if (lower === 'a') { [cx, cy] = pt(args[5], args[6]); }
    else {
      for (let k = 0; k < n - 2; k += 2) cur.pts.push(pt(args[k], args[k + 1]));
      [cx, cy] = pt(args[n - 2], args[n - 1]);
    }
    cur.pts.push([cx, cy]);
  }
  return pieces.map(p => ({ d: p.parts.join(''), pts: p.pts, closed: p.closed }));
}

/** The glyph split into pieces, each closed or open and inner or outer (docs/ICON-STYLES.md, "Part analysis"). */
export function glyphParts(glyph: VectorGlyph): GlyphPart[] {
  const tol = glyph.size * .035;
  const parts: Omit<GlyphPart, 'inner'>[] = [];
  for (const shape of glyph.shapes) {
    const a = shape.attrs, n = (k: string) => Number(a[k] ?? 0);
    if (shape.tag === 'path') {
      for (const p of pathPieces(a.d ?? '')) {
        const xs = p.pts.map(q => q[0]), ys = p.pts.map(q => q[1]);
        const [f, l] = [p.pts[0], p.pts[p.pts.length - 1]];
        parts.push({ shape: { ...shape, attrs: { ...a, d: p.d } }, box: [Math.min(...xs), Math.min(...ys), Math.max(...xs), Math.max(...ys)],
          closed: p.closed || Math.hypot(f[0] - l[0], f[1] - l[1]) < tol });
      }
    } else if (shape.tag === 'rect') {
      parts.push({ shape, box: [n('x'), n('y'), n('x') + n('width'), n('y') + n('height')], closed: true });
    } else {
      const rx = shape.tag === 'circle' ? n('r') : n('rx'), ry = shape.tag === 'circle' ? n('r') : n('ry');
      parts.push({ shape, box: [n('cx') - rx, n('cy') - ry, n('cx') + rx, n('cy') + ry], closed: true });
    }
  }
  const area = (b: number[]) => (b[2] - b[0]) * (b[3] - b[1]);
  const inside = (b: number[], o: number[]) => b[0] >= o[0] - tol && b[1] >= o[1] - tol && b[2] <= o[2] + tol && b[3] <= o[3] + tol;
  const held = parts.map(p => parts.some(o => o !== p && o.closed && area(o.box) > area(p.box) * 1.3 && inside(p.box, o.box)));
  if (held.some(Boolean)) return parts.map((p, i) => ({ ...p, inner: held[i] }));
  const all = [0, 1, 2, 3].map(k => (k < 2 ? Math.min : Math.max)(...parts.map(p => p.box[k])));
  const edge = glyph.size * .1;
  const out = parts.map(p => ({ ...p, inner: p.box[0] - all[0] > edge && p.box[1] - all[1] > edge && all[2] - p.box[2] > edge && all[3] - p.box[3] > edge }));
  return out.some(p => !p.inner) ? out : out.map(p => ({ ...p, inner: false }));
}

// ---------- pixel grid (ported from anvil src/icon-styles/a.ts) ----------
type Pt = [number, number];
type Affine = [number, number, number, number, number, number]; // SVG matrix(a b c d e f)
const CELL = 3;
const MARK_SCALE = 2.6; // 24-unit glyph grid -> canvas units

function parseTransform(value: string | undefined): Affine {
  if (!value) return [1, 0, 0, 1, 0, 0];
  const name = value.slice(0, value.indexOf('('));
  const n = (value.match(/[+-]?(?:\d+\.?\d*|\.\d+)(?:[eE][+-]?\d+)?/g) ?? []).map(Number);
  if (name === 'matrix' && n.length === 6) return n as Affine;
  if (name === 'translate') return [1, 0, 0, 1, n[0] ?? 0, n[1] ?? 0];
  if (name === 'scale') return [n[0] ?? 1, 0, 0, n[1] ?? n[0] ?? 1, 0, 0];
  if (name === 'rotate') {
    const a = (n[0] ?? 0) * Math.PI / 180, c = Math.cos(a), sn = Math.sin(a), cx = n[1] ?? 0, cy = n[2] ?? 0;
    return [c, sn, -sn, c, cx - c * cx + sn * cy, cy - sn * cx - c * cy];
  }
  throw new Error('Invalid transform');
}

/** One SVG path's segments, absolute, with arcs already in centre form (SVG spec F.6.5). */
interface PathSink {
  move(x: number, y: number): void;
  line(x: number, y: number): void;
  /** Cubic or quadratic Bezier: `pts[0]` is the current point. */
  curve(pts: Pt[]): void;
  /** Ellipse centre, radii, rotation cos/sin, start angle and sweep, then the end point. */
  arc(mx: number, my: number, rx: number, ry: number, cs: number, sn: number, t1: number, dt: number, px: number, py: number): void;
  close(): void;
}

/** Walks every command of `d`: relative forms, implicit repeats and packed arc flags. Throws on a malformed path. */
function walkPath(d: string, sink: PathSink) {
  let i = 0, cmd = '', x = 0, y = 0, sx = 0, sy = 0, cx = 0, cy = 0, prev = '';
  const skip = () => { while (i < d.length && /[\s,]/.test(d[i])) i++; };
  const num = () => {
    skip();
    const m = /^[+-]?(?:\d+\.?\d*|\.\d+)(?:[eE][+-]?\d+)?/.exec(d.slice(i));
    if (!m) throw new Error('Invalid path');
    i += m[0].length;
    const v = Number(m[0]);
    if (!Number.isFinite(v)) throw new Error('Invalid path');
    return v;
  };
  const flag = () => { skip(); const f = d[i++]; if (f !== '0' && f !== '1') throw new Error('Invalid path'); return f === '1'; };
  const to = (px: number, py: number) => { sink.line(px, py); x = px; y = py; };
  while (true) {
    skip();
    if (i >= d.length) break;
    const before = i;
    if (/[A-Za-z]/.test(d[i])) cmd = d[i++];
    else if (!cmd) throw new Error('Invalid path');
    const rel = cmd === cmd.toLowerCase(), C = cmd.toUpperCase(), ox = rel ? x : 0, oy = rel ? y : 0;
    if (C === 'M') {
      x = sx = num() + ox; y = sy = num() + oy;
      sink.move(x, y);
      cmd = rel ? 'l' : 'L'; // extra pairs after a move are lines
    } else if (C === 'L') to(num() + ox, num() + oy);
    else if (C === 'H') to(num() + ox, y);
    else if (C === 'V') to(x, num() + oy);
    else if (C === 'Z') { sink.close(); x = sx; y = sy; cmd = ''; }
    else if (C === 'C' || C === 'S') {
      const smooth = C === 'S';
      const c1: Pt = smooth ? (/[CS]/i.test(prev) ? [2 * x - cx, 2 * y - cy] : [x, y]) : [num() + ox, num() + oy];
      const c2: Pt = [num() + ox, num() + oy], p: Pt = [num() + ox, num() + oy];
      sink.curve([[x, y], c1, c2, p]); [x, y] = p; [cx, cy] = c2;
    } else if (C === 'Q' || C === 'T') {
      const c1: Pt = C === 'T' ? (/[QT]/i.test(prev) ? [2 * x - cx, 2 * y - cy] : [x, y]) : [num() + ox, num() + oy];
      const p: Pt = [num() + ox, num() + oy];
      sink.curve([[x, y], c1, p]); [x, y] = p; [cx, cy] = c1;
    } else if (C === 'A') {
      let rx = Math.abs(num()), ry = Math.abs(num());
      const phi = num() * Math.PI / 180, large = flag(), sweep = flag(), px = num() + ox, py = num() + oy;
      if (!rx || !ry) to(px, py);
      else if (px !== x || py !== y) {
        const cs = Math.cos(phi), sn = Math.sin(phi), dx = (x - px) / 2, dy = (y - py) / 2;
        const x1 = cs * dx + sn * dy, y1 = -sn * dx + cs * dy;
        const lam = x1 * x1 / (rx * rx) + y1 * y1 / (ry * ry);
        if (lam > 1) { rx *= Math.sqrt(lam); ry *= Math.sqrt(lam); }
        const sq = Math.max(0, (rx * rx * ry * ry - rx * rx * y1 * y1 - ry * ry * x1 * x1) / (rx * rx * y1 * y1 + ry * ry * x1 * x1));
        const co = (large === sweep ? -1 : 1) * Math.sqrt(sq), ccx = co * rx * y1 / ry, ccy = -co * ry * x1 / rx;
        const mx = cs * ccx - sn * ccy + (x + px) / 2, my = sn * ccx + cs * ccy + (y + py) / 2;
        const t1 = Math.atan2((y1 - ccy) / ry, (x1 - ccx) / rx);
        let dt = Math.atan2((-y1 - ccy) / ry, (-x1 - ccx) / rx) - t1;
        if (sweep && dt < 0) dt += 2 * Math.PI;
        if (!sweep && dt > 0) dt -= 2 * Math.PI;
        sink.arc(mx, my, rx, ry, cs, sn, t1, dt, px, py);
        x = px; y = py;
      }
    } else throw new Error('Invalid path');
    if (i <= before) throw new Error('Invalid path');
    if (!/[CSQT]/.test(C)) { cx = x; cy = y; }
    prev = C;
  }
}

const bezierAt = (all: Pt[], t: number): Pt => {
  let p = all.map(q => [...q] as Pt);
  while (p.length > 1) p = p.slice(1).map((q, j) => [p[j][0] + (q[0] - p[j][0]) * t, p[j][1] + (q[1] - p[j][1]) * t] as Pt);
  return p[0];
};

/** Flattens one SVG path `d` into polylines (glyph units). */
function flattenPath(d: string): { pts: Pt[]; closed: boolean }[] {
  const out: { pts: Pt[]; closed: boolean }[] = [];
  let cur: Pt[] = [], x = 0, y = 0, sx = 0, sy = 0;
  const end = () => { if (cur.length) out.push({ pts: cur, closed: false }); cur = []; };
  const to = (px: number, py: number) => { if (!cur.length) cur.push([x, y]); cur.push([px, py]); x = px; y = py; };
  walkPath(d, {
    move(px, py) { end(); x = sx = px; y = sy = py; },
    line: to,
    curve(all) { for (let k = 1; k <= 16; k++) { const p = bezierAt(all, k / 16); to(p[0], p[1]); } },
    arc(mx, my, rx, ry, cs, sn, t1, dt, px, py) {
      const steps = Math.max(2, Math.ceil(Math.abs(dt) / (Math.PI / 16)));
      for (let k = 1; k <= steps; k++) {
        const a = t1 + dt * k / steps;
        if (k === steps) to(px, py);
        else to(mx + rx * Math.cos(a) * cs - ry * Math.sin(a) * sn, my + rx * Math.cos(a) * sn + ry * Math.sin(a) * cs);
      }
    },
    close() { if (cur.length) { to(sx, sy); out.push({ pts: cur, closed: true }); cur = []; } x = sx; y = sy; },
  });
  end();
  return out;
}

type Box = [number, number, number, number]; // x0 y0 x1 y1
const grow = (b: Box | null, x: number, y: number): Box =>
  b ? [Math.min(b[0], x), Math.min(b[1], y), Math.max(b[2], x), Math.max(b[3], y)] : [x, y, x, y];
const union = (a: Box | null, b: Box | null): Box | null => (!a ? b : !b ? a : grow(grow(a, b[0], b[1]), b[2], b[3]));
const mapBox = (m: Affine, b: Box | null): Box | null => {
  if (!b) return null;
  let o: Box | null = null;
  for (const [x, y] of [[b[0], b[1]], [b[2], b[1]], [b[0], b[3]], [b[2], b[3]]]) o = grow(o, m[0] * x + m[2] * y + m[4], m[1] * x + m[3] * y + m[5]);
  return o;
};

/** Tight bounds of a path's geometry, as Skia's computeTightBounds gives them: every point, curve extrema, no stroke. */
function pathBox(d: string): Box | null {
  let b: Box | null = null;
  const add = (p: Pt) => { b = grow(b, p[0], p[1]); };
  walkPath(d, {
    move(x, y) { add([x, y]); },
    line(x, y) { add([x, y]); },
    curve(all) {
      add(all[all.length - 1]);
      for (const k of [0, 1]) { // roots of the derivative on each axis
        const p = all.map(q => q[k]);
        const ts: number[] = [];
        if (p.length === 3) { const den = p[0] - 2 * p[1] + p[2]; if (den) ts.push((p[0] - p[1]) / den); }
        else {
          const a = -p[0] + 3 * p[1] - 3 * p[2] + p[3], bb = 2 * (p[0] - 2 * p[1] + p[2]), c = p[1] - p[0];
          if (Math.abs(a) < 1e-12) { if (bb) ts.push(-c / bb); }
          else { const disc = bb * bb - 4 * a * c; if (disc >= 0) { const r = Math.sqrt(disc); ts.push((-bb + r) / (2 * a), (-bb - r) / (2 * a)); } }
        }
        for (const t of ts) if (t > 0 && t < 1) add(bezierAt(all, t));
      }
    },
    arc(mx, my, rx, ry, cs, sn, t1, dt, px, py) {
      add([px, py]);
      const a0 = Math.atan2(-ry * sn, rx * cs), a1 = Math.atan2(ry * cs, rx * sn);
      for (const a of [a0, a0 + Math.PI, a1, a1 + Math.PI]) {
        const along = ((dt > 0 ? a - t1 : t1 - a) % (2 * Math.PI) + 2 * Math.PI) % (2 * Math.PI);
        if (along <= Math.abs(dt)) add([mx + rx * Math.cos(a) * cs - ry * Math.sin(a) * sn, my + rx * Math.cos(a) * sn + ry * Math.sin(a) * cs]);
      }
    },
    close() {},
  });
  return b;
}

const ellipsePts = (cx: number, cy: number, rx: number, ry: number): Pt[] =>
  Array.from({ length: 49 }, (_, k) => [cx + rx * Math.cos(k * Math.PI / 24), cy + ry * Math.sin(k * Math.PI / 24)] as Pt);

/** One glyph shape as polylines in glyph units, after its own transform. */
function shapePolys(tag: string, a: Readonly<Record<string, string>>, m: Affine): { pts: Pt[]; closed: boolean }[] {
  const n = (k: string, dflt = 0) => (a[k] === undefined ? dflt : Number(a[k]));
  let polys: { pts: Pt[]; closed: boolean }[];
  if (tag === 'path') polys = flattenPath(a.d ?? '');
  else if (tag === 'circle') polys = [{ pts: ellipsePts(n('cx'), n('cy'), n('r'), n('r')), closed: true }];
  else if (tag === 'ellipse') polys = [{ pts: ellipsePts(n('cx'), n('cy'), n('rx'), n('ry')), closed: true }];
  else if (tag === 'rect') {
    const x = n('x'), y = n('y'), w = n('width'), h = n('height');
    const rx = Math.min(w / 2, n('rx', n('ry'))), ry = Math.min(h / 2, n('ry', n('rx')));
    const pts: Pt[] = [];
    const corner = (ccx: number, ccy: number, from: number) => {
      for (let k = 0; k <= 8; k++) { const t = (from + k / 8) * Math.PI / 2; pts.push([ccx + rx * Math.cos(t), ccy + ry * Math.sin(t)]); }
    };
    corner(x + w - rx, y + ry, 3); corner(x + w - rx, y + h - ry, 0); corner(x + rx, y + h - ry, 1); corner(x + rx, y + ry, 2);
    pts.push(pts[0]);
    polys = [{ pts, closed: true }];
  } else throw new Error('Invalid primitive');
  return polys.map(p => ({ closed: p.closed, pts: p.pts.map(([px, py]) => [m[0] * px + m[2] * py + m[4], m[1] * px + m[3] * py + m[5]] as Pt) }));
}

/** Which cells of the 36 x 36 pixel grid the glyph covers at stroke weight `weight` (rows top to bottom). */
export function glyphCells(glyph: VectorGlyph, weight: number, size = 36, cell = CELL): boolean[][] {
  const unit = MARK_SCALE * 24 / glyph.size, off = 54 - 12 * MARK_SCALE; // glyph unit -> canvas
  const shapes = glyph.shapes.map(({ tag, attrs }) => {
    const m = parseTransform(attrs.transform);
    const sw = Number(attrs['stroke-width'] ?? 1) * weight / 2 * Math.sqrt(Math.abs(m[0] * m[3] - m[1] * m[2]));
    if (!Number.isFinite(sw)) throw new Error('Invalid stroke width');
    return {
      polys: shapePolys(tag, attrs, m),
      hw: (attrs.stroke ?? 'none') !== 'none' ? sw / 2 : 0,
      cap: attrs['stroke-linecap'] ?? 'butt',
      fill: attrs.fill !== 'none',
      evenodd: attrs['fill-rule'] === 'evenodd',
    };
  });
  const onStroke = (px: number, py: number, s: (typeof shapes)[number]) => {
    for (const { pts, closed } of s.polys) {
      for (let k = 1; k < pts.length; k++) {
        const [ax, ay] = pts[k - 1], [bx, by] = pts[k], dx = bx - ax, dy = by - ay, len2 = dx * dx + dy * dy;
        const t = len2 ? ((px - ax) * dx + (py - ay) * dy) / len2 : 0;
        const capped = !closed && ((t < 0 && k === 1) || (t > 1 && k === pts.length - 1));
        if ((capped || !len2) && s.cap === 'butt') continue; // butt caps draw nothing past the ends
        const tc = Math.max(0, Math.min(1, t)), qx = ax + dx * tc - px, qy = ay + dy * tc - py;
        if (capped && s.cap === 'square') {
          const len = Math.sqrt(len2) || 1, along = Math.abs(t - tc) * len, perp = Math.abs((px - ax) * dy - (py - ay) * dx) / len;
          if (along <= s.hw && (len2 ? perp : Math.hypot(qx, qy)) <= s.hw) return true;
        } else if (qx * qx + qy * qy <= s.hw * s.hw) return true;
      }
    }
    return false;
  };
  const inFill = (px: number, py: number, s: (typeof shapes)[number]) => {
    let wind = 0;
    for (const { pts } of s.polys) {
      const ring = pts[0] === pts[pts.length - 1] ? pts : [...pts, pts[0]]; // fills close open subpaths
      for (let k = 1; k < ring.length; k++) {
        const [ax, ay] = ring[k - 1], [bx, by] = ring[k];
        if ((ay <= py) !== (by <= py)) {
          const xh = ax + (py - ay) * (bx - ax) / (by - ay);
          if (xh > px) wind += by > ay ? 1 : -1;
        }
      }
    }
    return s.evenodd ? wind % 2 !== 0 : wind !== 0;
  };
  return Array.from({ length: size }, (_, j) => Array.from({ length: size }, (_, i) => {
    const px = ((i + .5) * cell - off) / unit, py = ((j + .5) * cell - off) / unit;
    return shapes.some(s => (s.hw > 0 && onStroke(px, py, s)) || (s.fill && inFill(px, py, s)));
  }));
}

/** Each cell's role ('' for empty): roles, not colours, so sparkles land only on base cells even when two roles share a colour. */
function pixelRoles(p: StylePixel, glyph: VectorGlyph, radius: number, weight: number): string[][] {
  const n = 108 / CELL; // 36 cells
  const R = Math.round(radius / 6);
  const inside = (i: number, j: number, inset: number) => {
    const lo = 1 + inset, hiE = n - 1 - inset, r = Math.max(0, R - inset), x = i + .5, y = j + .5;
    if (x < lo || x > hiE || y < lo || y > hiE) return false;
    const dx = Math.max(lo + r - x, 0, x - (hiE - r)), dy = Math.max(lo + r - y, 0, y - (hiE - r));
    return dx * dx + dy * dy <= r * r + .01;
  };
  const cells: string[][] = [];
  for (let j = 0; j < n; j++) {
    cells.push([]);
    for (let i = 0; i < n; i++) {
      cells[j].push(!inside(i, j, 0) ? '' : !inside(i, j, 1) ? 'edge'
        : !inside(i - 1, j, 1) || !inside(i, j - 1, 1) ? 'hi'
        : !inside(i + 1, j, 1) || !inside(i, j + 1, 1) ? 'shade' : 'base');
    }
  }
  const o = 2 + Math.max(0, R - 1);
  for (const [i, j] of [[o + 1, 2], [o + 2, 2], [2, o + 1], [2, o + 2]]) if (cells[j]?.[i] === 'base') cells[j][i] = 'hi';
  for (const [i, j] of [[n - 3, n - o - 3], [n - 3, n - o - 2], [n - o - 3, n - 3], [n - o - 2, n - 3]]) if (cells[j]?.[i] === 'base') cells[j][i] = 'spark';
  const w = Math.max(weight * p.width[0] + p.width[1], p.min);
  vectorMark(glyph, '#000000', '#000000', w); // same glyph validation as the other layers; throws on bad input
  const mark = glyphCells(glyph, w, n, CELL);
  const on = (i: number, j: number) => mark[j]?.[i] === true;
  for (let j = 0; j < n; j++) {
    for (let i = 0; i < n; i++) {
      if (on(i, j)) cells[j][i] = on(i + 1, j + 1) ? 'mark' : 'markShade';
      else if ([-1, 0, 1].some(dj => [-1, 0, 1].some(di => on(i + di, j + dj)))) cells[j][i] = 'outline';
    }
  }
  return cells;
}

function pixelArt(p: StylePixel, env: Record<string, string>, glyph: VectorGlyph, radius: number, weight: number) {
  const c = (x: StyleColor) => evalColor(x, env);
  const base = c(p.base), edge = c(p.edge), hi = c(p.hi), shade = c(p.shade), spark = c(p.spark);
  const n = 108 / CELL, cells = pixelRoles(p, glyph, radius, weight);
  const colour: Record<string, string> = { base, edge, hi, shade, spark, mark: c(p.mark), markShade: c(p.markShade), outline: c(p.outline) };
  let rects = '';
  cells.forEach((row, j) => {
    for (let i = 0; i < n;) {
      let e = i;
      while (e < n && colour[row[e]] === colour[row[i]]) e++;
      if (row[i]) rects += `<rect x="${i * CELL}" y="${j * CELL}" width="${(e - i) * CELL}" height="${CELL}" fill="${colour[row[i]]}"/>`;
      i = e;
    }
  });
  return `<g shape-rendering="crispEdges">${rects}</g>`;
}

// ---------- SVG ----------
interface Ctx {
  key: string; n: number; defs: string[]; env: Record<string, string>;
  glyph: VectorGlyph; radius: number; weight: number; parts?: GlyphPart[];
}
const nextId = (c: Ctx) => `${c.key}_${(c.n++).toString(36)}`;
const BIG = 'x="-200" y="-200" width="500" height="500"';
// Filters reach well past the canvas so a 20-unit blur (3σ = 60) at a 54-unit offset is not clipped.
const REGION = 'filterUnits="userSpaceOnUse" x="-64" y="-64" width="236" height="236" color-interpolation-filters="sRGB"';

function paintAttr(p: StylePaint, c: Ctx): string {
  if (!isObj(p)) return evalColor(p as StyleColor, c.env);
  if ('pattern' in p) {
    const [kind, pitch, extent, angle, x, y, col, o] = (p as StylePattern).pattern, id = nextId(c);
    const fill = `fill="${evalColor(col, c.env)}"${o === 1 ? '' : ` fill-opacity="${o}"`}`;
    c.defs.push(`<pattern id="${id}" patternUnits="userSpaceOnUse" width="${pitch}" height="${pitch}" patternTransform="translate(${x} ${y}) rotate(${angle})">` +
      (kind === 'dot' ? `<circle cx="${pitch / 2}" cy="${pitch / 2}" r="${extent}" ${fill}/>` : `<rect width="${extent}" height="${pitch}" ${fill}/>`) + '</pattern>');
    return `url(#${id})`;
  }
  const g = p as StyleGradient, id = nextId(c);
  const stops = g.stops.map(([o, col, a]) =>
    `<stop offset="${o}" stop-color="${evalColor(col, c.env)}"${a === undefined ? '' : ` stop-opacity="${a}"`}/>`).join('');
  const units = g.units === 'user' ? ' gradientUnits="userSpaceOnUse"' : '';
  c.defs.push(g.linear
    ? `<linearGradient id="${id}" x1="${g.linear[0]}" y1="${g.linear[1]}" x2="${g.linear[2]}" y2="${g.linear[3]}"${units}>${stops}</linearGradient>`
    : `<radialGradient id="${id}" cx="${g.radial![0]}" cy="${g.radial![1]}" r="${g.radial![2]}"${units}>${stops}</radialGradient>`);
  return `url(#${id})`;
}

function shapeTag(l: StyleClip, radius: number): string {
  if (l.rect) {
    const [x, y, w, h] = l.rect;
    const raw = Array.isArray(l.rx) ? Math.max(0, radius * l.rx[0] + l.rx[1]) : l.rx ?? 0;
    const rx = Math.min(raw, w / 2, h / 2);
    return `<rect x="${x}" y="${y}" width="${w}" height="${h}"${rx ? ` rx="${rx}"` : ''}`;
  }
  if (l.circle) return `<circle cx="${l.circle[0]}" cy="${l.circle[1]}" r="${l.circle[2]}"`;
  if (l.ellipse) {
    const [cx, cy, rx, ry] = l.ellipse;
    return `<ellipse cx="${cx}" cy="${cy}" rx="${rx}" ry="${ry}"${l.rotate ? ` transform="rotate(${l.rotate} ${cx} ${cy})"` : ''}`;
  }
  return `<path d="${l.path}"`;
}

function shapeMarkup(l: StyleLayer, c: Ctx, black: boolean): string {
  const paint = (p: StylePaint) => (black ? '#000000' : paintAttr(p, c));
  let attrs = ` fill="${l.fill === undefined ? 'none' : paint(l.fill)}"`;
  if (l.stroke !== undefined) {
    attrs += ` stroke="${paint(l.stroke)}" stroke-width="${l.width ?? 1}"`;
    if (l.dash) attrs += ` stroke-dasharray="${l.dash.join(' ')}"`;
    if (l.cap === 'round') attrs += ' stroke-linecap="round"';
  }
  return shapeTag(l, c.radius) + attrs + '/>';
}

const ROUND = (s: string) => s.replace('stroke-linejoin="miter" stroke-linecap="butt"', 'stroke-linejoin="round" stroke-linecap="round"');

function glyphMarkup(g: StyleGlyph, c: Ctx, black: boolean): string {
  const s = g.scale, o = 54 - 12 * s;
  const place = (inner: string) => `<g transform="translate(${o} ${o}) scale(${s})">${inner}</g>`;
  const [mul, add, extra] = g.width ?? [1, 0, 0];
  const pick = () => pickParts(g, c);
  if (g.mode === 'outline') { // vectorMark's outline: every piece filled and stroked, the glyph's own joins and caps
    const color = black ? '#000000' : evalColor(g.color as StyleColor, c.env);
    const shapes = glyphShapes(g, c);
    if (!shapes.length) return '';
    const m = vectorMark({ size: c.glyph.size, shapes }, color, color, 1, c.weight * mul + add);
    return place(g.round ? ROUND(m) : m);
  }
  if (g.mode === 'blob') {
    const color = black ? '#000000' : evalColor(g.color as StyleColor, c.env), w = Math.max(0, c.weight * mul + add);
    const list = pick(), closed = list.filter(p => p.closed), open = list.filter(p => !p.closed);
    const sub = (ps: GlyphPart[]) => ({ size: c.glyph.size, shapes: ps.map(p => p.shape) });
    return place((closed.length ? ROUND(vectorMark(sub(closed), color, color, 1, w)) : '') +
      (open.length ? ROUND(vectorMark(sub(open), color, color, 1, w)).replace(/fill="#[\da-f]{6}"/gi, 'fill="none"') : ''));
  }
  const shapes = glyphShapes(g, c);
  if (!shapes.length) return '';
  const first = c.glyph.shapes.find(sh => (sh.attrs.stroke ?? 'none') !== 'none');
  const k = Number(first?.attrs['stroke-width'] ?? 1) * 12 / c.glyph.size || .75;
  const weight = Math.max(0, c.weight * mul + add + extra / k);
  const runs: [typeof shapes, StylePaint][] = g.split
    ? [[shapes.slice(0, 1), g.color], [shapes.slice(1), g.detail ?? g.color]]
    : [[shapes, g.color]];
  let out = '';
  for (const [list, p] of runs) {
    if (!list.length) continue;
    const mark = (hex: string) => {
      const m = vectorMark({ size: c.glyph.size, shapes: list }, hex, hex, weight);
      return place(g.round ? ROUND(m) : m);
    };
    if (black || !isObj(p)) { out += mark(black ? '#000000' : evalColor(p as StyleColor, c.env)); continue; }
    const id = nextId(c);
    c.defs.push(`<mask id="${id}" maskUnits="userSpaceOnUse" ${BIG}>${mark('#ffffff')}</mask>`);
    out += `<rect ${BIG} fill="${paintAttr(p, c)}" mask="url(#${id})"/>`;
  }
  return out;
}

function pickParts(g: StyleGlyph, c: Ctx): GlyphPart[] {
  c.parts ??= glyphParts(c.glyph);
  const parts = g.parts ?? 'all';
  return parts === 'all' ? c.parts : c.parts.filter(p => p.inner === (parts === 'inner'));
}
/** The glyph shapes a glyph layer draws: whole shapes for 'all' (pieces for blob), else the chosen pieces. */
function glyphShapes(g: StyleGlyph, c: Ctx): Shape[] {
  return (g.parts ?? 'all') === 'all' && g.mode !== 'blob' ? [...c.glyph.shapes] : pickParts(g, c).map(p => p.shape);
}

// ---------- geometry bounds (for box regions; render/StyleIconPainter.kt computes the same) ----------
function shapeBox(tag: string, a: Readonly<Record<string, string>>): Box | null {
  const n = (k: string) => Number(a[k] ?? 0);
  if (tag === 'path') return pathBox(a.d ?? '');
  if (tag === 'rect') return [n('x'), n('y'), n('x') + n('width'), n('y') + n('height')];
  const rx = tag === 'circle' ? n('r') : n('rx'), ry = tag === 'circle' ? n('r') : n('ry');
  return [n('cx') - rx, n('cy') - ry, n('cx') + rx, n('cy') + ry];
}
const turnOf = (deg: number, cx: number, cy: number) => parseTransform(`rotate(${deg} ${cx} ${cy})`);

/** Bounds of a layer's geometry in its own frame, before its dx/dy: no strokes, clips, masks or effects; erase layers left out. */
function contentBox(l: StyleLayer, c: Ctx): Box | null {
  if (l.glyph) {
    const s = l.glyph.scale, o = 54 - 12 * s, k = 24 / c.glyph.size;
    let b: Box | null = null;
    for (const sh of glyphShapes(l.glyph, c)) {
      b = union(b, mapBox([s, 0, 0, s, o, o], mapBox([k, 0, 0, k, 0, 0], mapBox(parseTransform(sh.attrs.transform), shapeBox(sh.tag, sh.attrs)))));
    }
    return b;
  }
  if (l.pixel) {
    let b: Box | null = null;
    pixelRoles(l.pixel, c.glyph, c.radius, c.weight).forEach((row, j) => row.forEach((r, i) => {
      if (r) b = union(b, [i * CELL, j * CELL, (i + 1) * CELL, (j + 1) * CELL]);
    }));
    return b;
  }
  if (l.group) {
    let b: Box | null = null;
    for (const k of l.group) if (!k.erase) b = union(b, placedBox(k, c));
    return b;
  }
  if (l.rect) return [l.rect[0], l.rect[1], l.rect[0] + l.rect[2], l.rect[1] + l.rect[3]];
  if (l.circle) return [l.circle[0] - l.circle[2], l.circle[1] - l.circle[2], l.circle[0] + l.circle[2], l.circle[1] + l.circle[2]];
  if (l.ellipse) {
    const [cx, cy, rx, ry] = l.ellipse, b: Box = [cx - rx, cy - ry, cx + rx, cy + ry];
    return l.rotate ? mapBox(turnOf(l.rotate, cx, cy), b) : b;
  }
  return pathBox(l.path ?? '');
}
/** A layer's bounds in its parent's frame: after its dx/dy and turn. */
function placedBox(l: StyleLayer, c: Ctx): Box | null {
  let b = contentBox(l, c);
  if (b && (l.dx || l.dy)) b = [b[0] + (l.dx ?? 0), b[1] + (l.dy ?? 0), b[2] + (l.dx ?? 0), b[3] + (l.dy ?? 0)];
  return l.turn ? mapBox(turnOf(l.turn, 54, 54), b) : b;
}

/** The filter region `[x, y, w, h]` in the layer's frame, or null when it is empty (the layer draws nothing). */
function filterRegion(l: StyleLayer, c: Ctx): number[] | null {
  if (l.region === undefined) return l.filter ? [0, 0, 108, 108] : [-64, -64, 236, 236];
  if (l.region === 'canvas') return [0, 0, 108, 108];
  const b = contentBox(l, c), dx = l.dx ?? 0, dy = l.dy ?? 0;
  if (!b || !(b[2] > b[0]) || !(b[3] > b[1])) return null;
  const [, fx, fy, fw, fh] = l.region, bw = b[2] - b[0], bh = b[3] - b[1];
  // SVG objectBoundingBox arithmetic, then clipped to the working window [-64, 172].
  let x = b[0] + dx + fx * bw, y = b[1] + dy + fy * bh, w = fw * bw, h = fh * bh;
  if (x < -64) { w -= -64 - x; x = -64; }
  if (y < -64) { h -= -64 - y; y = -64; }
  w = Math.min(w, 172 - x); h = Math.min(h, 172 - y);
  return w > 0 && h > 0 ? [x, y, w, h] : null;
}

function graphMarkup(steps: readonly StyleStep[], c: Ctx): string {
  const ref = (x: unknown) => (x === 'S' ? 'SourceGraphic' : x === 'A' ? 'SourceAlpha' : 'r' + x);
  return steps.map((t, k) => {
    const io = (n: number) => ` in="${ref(t[1])}"${n > 1 ? ` in2="${ref(t[2])}"` : ''}`, res = ` result="r${k}"`;
    switch (t[0]) {
      case 'noise': return `<feTurbulence type="${t[1]}" baseFrequency="${t[2]} ${t[3]}" numOctaves="${t[4]}" seed="${t[5]}"${res}/>`;
      case 'matrix': return `<feColorMatrix${io(1)} type="matrix" values="${t.slice(2).join(' ')}"${res}/>`;
      case 'blur': return `<feGaussianBlur${io(1)} stdDeviation="${t[2]}"${res}/>`;
      case 'light': return `<feDiffuseLighting${io(1)} surfaceScale="${t[2]}" diffuseConstant="${t[6]}" lighting-color="${evalColor(t[5] as StyleColor, c.env)}"${res}>` +
        `<feDistantLight azimuth="${t[3]}" elevation="${t[4]}"/></feDiffuseLighting>`;
      case 'warp': return `<feDisplacementMap${io(2)} scale="${t[3]}" xChannelSelector="${t[4]}" yChannelSelector="${t[5]}"${res}/>`;
      case 'offset': return `<feOffset${io(1)} dx="${t[2]}" dy="${t[3]}"${res}/>`;
      case 'flood': return `<feFlood flood-color="${evalColor(t[1] as StyleColor, c.env)}" flood-opacity="${t[2]}"${res}/>`;
      case 'comp': return t[3] === 'multiply' ? `<feBlend${io(2)} mode="multiply"${res}/>` : `<feComposite${io(2)} operator="${t[3]}"${res}/>`;
      default: return `<feComposite${io(2)} operator="arithmetic" k1="${t[3]}" k2="${t[4]}" k3="${t[5]}" k4="${t[6]}"${res}/>`;
    }
  }).join('');
}

// Order inside a layer: content (with group cuts) -> dx/dy -> filter, blur or shadow -> clip -> mask -> opacity, all inside its turn.
function layerMarkup(l: StyleLayer, c: Ctx, black = false): string {
  let out: string;
  if (l.glyph) out = glyphMarkup(l.glyph, c, black);
  else if (l.pixel) out = pixelArt(l.pixel, c.env, c.glyph, c.radius, c.weight);
  else if (l.group) {
    const kept = l.group.filter(k => !k.erase), cut = l.group.filter(k => k.erase);
    out = kept.map(k => layerMarkup(k, c)).join('');
    if (cut.length) {
      const id = nextId(c);
      c.defs.push(`<mask id="${id}" maskUnits="userSpaceOnUse" ${BIG}><rect ${BIG} fill="#ffffff"/>${cut.map(k => layerMarkup(k, c, true)).join('')}</mask>`);
      out = `<g mask="url(#${id})">${out}</g>`;
    }
  } else out = shapeMarkup(l, c, black);
  if (l.dx || l.dy) out = `<g transform="translate(${l.dx ?? 0} ${l.dy ?? 0})">${out}</g>`;
  // One element applies filter, then clip, then mask, then opacity (SVG's own order), so the clip ignores the offset above.
  let attrs = '';
  if (l.filter || l.blur || l.shadow) {
    const r = filterRegion(l, c);
    if (!r) return '';
    const region = l.region === undefined && !l.filter ? REGION
      : `filterUnits="userSpaceOnUse" x="${r[0]}" y="${r[1]}" width="${r[2]}" height="${r[3]}" color-interpolation-filters="${l.space ?? 'sRGB'}"`;
    const s = l.shadow, id = nextId(c);
    const body = l.filter ? graphMarkup(l.filter, c) : l.blur ? `<feGaussianBlur stdDeviation="${l.blur}"/>`
      : `<feDropShadow dx="${s!.dx ?? 0}" dy="${s!.dy ?? 0}" stdDeviation="${s!.blur ?? 0}" flood-color="${evalColor(s!.color, c.env)}" flood-opacity="${s!.opacity ?? 1}"/>`;
    c.defs.push(`<filter id="${id}" ${region}>${body}</filter>`);
    attrs += ` filter="url(#${id})"`;
  }
  if (l.clip) {
    const id = nextId(c);
    c.defs.push(`<clipPath id="${id}">${shapeTag(l.clip, c.radius)}/></clipPath>`);
    attrs += ` clip-path="url(#${id})"`;
  }
  if (l.mask) {
    const id = nextId(c);
    c.defs.push(`<mask id="${id}" maskUnits="userSpaceOnUse" x="-64" y="-64" width="236" height="236" mask-type="alpha">${layerMarkup(l.mask, c)}</mask>`);
    attrs += ` mask="url(#${id})"`;
  }
  if (l.opacity !== undefined && l.opacity !== 1) attrs += ` opacity="${l.opacity}"`;
  if (attrs) out = `<g${attrs}>${out}</g>`;
  return l.turn ? `<g transform="rotate(${l.turn} 54 54)">${out}</g>` : out;
}

/** Every filter, blur or shadow region of `style` for one glyph, in layer order (a mask before group children): the app's parity check. */
export function styleRegions(glyph: VectorGlyph, style: IconStyle, t: StyleTheme): (number[] | null)[] {
  const c: Ctx = { key: '', n: 0, defs: [], env: {}, glyph, radius: t.radius, weight: t.weight };
  const out: (number[] | null)[] = [];
  const visit = (l: StyleLayer) => {
    if (l.filter || l.blur || l.shadow) out.push(filterRegion(l, c));
    if (l.mask) visit(l.mask);
    l.group?.forEach(visit);
  };
  style.layers.forEach(visit);
  return out;
}

/** The glyph drawn in `style` as a 108 x 108 SVG icon. Throws on an invalid theme or glyph (no icon for that app). */
export function renderStyledIcon(glyph: VectorGlyph, style: IconStyle, t: StyleTheme): string {
  const { accent, radius, weight } = t;
  if (!HEX.test(accent) || !Number.isFinite(radius) || radius < 0 || radius > 50 ||
      !Number.isFinite(weight) || weight < 0.5 || weight > 4) throw new Error('Invalid icon theme');
  // Masks and filters hold the glyph, so ids hash the style, glyph and theme: many icons can share one page.
  let h = 5381;
  const src = JSON.stringify(style) + JSON.stringify(glyph.shapes) + glyph.size + accent + '/' + weight + '/' + radius;
  for (let i = 0; i < src.length; i++) h = (h * 33 + src.charCodeAt(i)) >>> 0;
  const c: Ctx = { key: 's' + h.toString(36), n: 0, defs: [], env: styleColors(style, accent), glyph, radius, weight };
  const body = style.layers.map(l => layerMarkup(l, c)).join('');
  return `<svg xmlns="http://www.w3.org/2000/svg" width="432" height="432" viewBox="0 0 108 108">${c.defs.length ? `<defs>${c.defs.join('')}</defs>` : ''}${body}</svg>`;
}

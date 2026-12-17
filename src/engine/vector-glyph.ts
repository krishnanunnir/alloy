// Source coordinates are retained so transforms and fractional stroke widths survive import.
export interface VectorGlyph {
  readonly size: number;
  readonly pal?: 'frog' | 'cat' | 'bunny';
  readonly shapes: readonly {
    tag: 'path' | 'circle' | 'rect' | 'ellipse';
    attrs: Readonly<Record<string, string>>;
    role?: 'detail';
  }[];
}

export interface IconMappings {
  components: Record<string, readonly string[]>;
  calendars: Record<string, string>;
}

export function lookupIcons(index: IconMappings, pkg: string, activity: string, day?: number) {
  const key = pkg + '/' + (activity.startsWith('.') ? pkg : '') + activity;
  const prefix = index.calendars[key];
  if (prefix && day !== undefined && Number.isInteger(day) && day >= 1 && day <= 31) {
    return [prefix + day];
  }
  return index.components[key] ?? [];
}

const numeric = /^[+-]?(?:\d+\.?\d*|\.\d+)(?:[eE][+-]?\d+)?$/;
const allowed = new Map<string, RegExp>([
  ['d', /^[Mm][MmLlHhVvCcSsQqTtAaZz0-9eE., +\-\s]+$/],
  ['transform', /^(matrix|rotate|translate|scale)\([0-9eE., +\-\s]+\)$/],
  ['stroke-linecap', /^(butt|round|square)$/],
  ['stroke-linejoin', /^(miter|round|bevel)$/],
  ['stroke-dasharray', /^(none|[0-9eE., +\-\s]+)$/],
  ['fill-rule', /^(evenodd|nonzero)$/],
  ['paint-order', /^(?:fill|stroke|markers| )+$/],
]);
for (const key of ['x','y','width','height','cx','cy','rx','ry','r','stroke-miterlimit','stroke-dashoffset']) {
  allowed.set(key, numeric);
}

export function vectorMark(glyph: VectorGlyph, body: string, detail: string, weight: number, outline?: number) {
  if (!Number.isFinite(glyph.size) || glyph.size <= 0 || glyph.size > 10000 ||
      !glyph.shapes.length || glyph.shapes.length > 512 ||
      ![body, detail].every(c => /^#[\da-f]{6}$/i.test(c)) ||
      !Number.isFinite(weight) || (outline !== undefined && !Number.isFinite(outline))) {
    throw new Error('Invalid vector glyph');
  }
  const scale = 24 / glyph.size;
  const shapes = glyph.shapes.map(({ tag, attrs, role }) => {
    if (!['path','circle','rect','ellipse'].includes(tag)) throw new Error('Invalid primitive');
    const color = role === 'detail' ? detail : body;
    const stroke = outline !== undefined || (attrs.stroke ?? 'none') !== 'none';
    const fill = outline !== undefined || attrs.fill !== 'none';
    const width = outline === undefined ? Number(attrs['stroke-width'] ?? 1) * weight / 2 : outline / scale;
    if (!Number.isFinite(width) || width < 0) throw new Error('Invalid stroke width');
    let markup = '';
    for (const [key, value] of Object.entries(attrs)) {
      if (key === 'fill' || key === 'stroke' || key === 'stroke-width') continue;
      if (typeof value !== 'string' || !allowed.get(key)?.test(value)) throw new Error('Invalid vector attribute: ' + key);
      markup += ` ${key}="${value}"`;
    }
    return `<${tag}${markup} stroke="${stroke ? color : 'none'}" fill="${fill ? color : 'none'}" stroke-width="${width}"/>`;
  }).join('');
  return `<g transform="scale(${scale})" stroke-linejoin="miter" stroke-linecap="butt">${shapes}</g>`;
}

export function renderGlyph(glyph: VectorGlyph, color = '#000000', weight = 2) {
  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24">${vectorMark(glyph, color, color, weight)}</svg>`;
}

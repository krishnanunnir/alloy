import { paletteColor, type IconPalette } from './icon-palettes.ts';
import { vectorMark, type VectorGlyph } from './vector-glyph.ts';
export { lookupIcons, renderGlyph, type VectorGlyph, type IconMappings } from './vector-glyph.ts';

// Glyphs are centerlines on a 24-unit square. Keep app identity out of the theme.
export interface IconGlyph {
  readonly pal?: 'frog' | 'cat' | 'bunny';
  readonly body: string;
  readonly detail: string;
}

export interface IconTheme {
  style: 'ink' | 'solid' | 'press' | 'glaze' | 'porcelain' | 'pals' | 'sticker';
  accent: string;
  radius: number;
  weight: number;
  variation?: number;
}

export const defaultIconTheme: Readonly<IconTheme> = {
  style: 'press', accent: '#bd4626', radius: 26, weight: 2,
};

function path(d: string, color: string) {
  // Only path data can enter the SVG. Never interpolate source SVG markup.
  if (!/^[Mm][MmLlHhVvCcSsQqTtAaZz0-9eE., +\-\s]+$/.test(d)) {
    throw new Error('Expected SVG path data');
  }
  return `<path d="${d}" stroke="${color}"/>`;
}

export function renderIcon(glyph: IconGlyph | VectorGlyph, theme: IconTheme): string {
  const { style, accent, radius, weight } = theme;
  if (!/^#[0-9a-f]{6}$/i.test(accent) || !Number.isFinite(radius) || radius < 0 || radius > 50 ||
      !Number.isFinite(weight) || weight < 0.5 || weight > 4) {
    throw new Error('Invalid icon theme');
  }
  const rgb = [1, 3, 5].map(i => parseInt(accent.slice(i, i + 2), 16));
  const brightness = rgb[0] * .299 + rgb[1] * .587 + rgb[2] * .114;
  const tint = (amount: number) => '#' + rgb.map(c =>
    Math.round(c * (1 - Math.abs(amount)) + 255 * Math.max(0, amount)).toString(16).padStart(2, '0')).join('');
  const paper = '#fff9eb';
  const ink = '#29231f';
  const contrast = brightness > 150 ? ink : paper;
  const pressed = style === 'press';
  const solid = style === 'solid';
  const plate = (y: number, fill: string) =>
    `<rect x="4" y="${y}" width="100" height="100" rx="${radius}" fill="${fill}"/>`;
  const face = pressed ? plate(8, ink) + plate(0, accent) : plate(4, solid ? accent : paper);
  const mark = (body: string, detail: string, outline?: number) => {
    if ('shapes' in glyph) {
      const primary = style === 'ink' || style === 'porcelain' ? detail : body;
      return vectorMark(glyph, primary, detail, style === 'sticker' ? weight * .79 : weight, outline);
    }
    return path(glyph.body, body) + path(glyph.detail, detail);
  };
  if (style === 'pals' || style === 'sticker') {
    const line = '#302035';
    const candy = brightness < 135 ? tint(.48) : accent;
    const milk = '#fff9e6';
    const svg = (art: string) =>
      `<svg xmlns="http://www.w3.org/2000/svg" width="432" height="432" viewBox="0 0 108 108" stroke-linejoin="round" stroke-linecap="round">${art}</svg>`;
    if (style === 'sticker') {
      const layer = (color: string, width: number, y = 0) =>
        `<g transform="translate(0 ${y})" stroke-width="${width}" fill="${color}">${mark(color, color, width)}</g>`;
      return svg(`<g transform="translate(14.4 11.4) scale(3.3) rotate(-8 12 12)">
        ${layer(line, 7.4, 1.3)}${layer(line, 7.4)}${layer(milk, 6.4)}${layer(candy, 4.6)}
        <g stroke-width="${weight * .79}" fill="none">${mark(line, line)}</g></g>`);
    }
    const species = glyph.pal ?? 'frog';
    const frog = species === 'frog';
    const cat = species === 'cat';
    const r = Math.min(34, radius);
    const ear = frog ? '<circle cx="29" cy="24" r="18"/>' : cat
      ? '<path d="M11 41Q6 1 16 5L45 23"/>' :
        '<path d="M21 34C-5 0 32 -10 38 29Z"/>';
    const head = `<rect x="6" y="20" width="96" height="80" rx="${r}"/>`;
    const pair = (shape: string) => shape + `<g transform="translate(108 0) scale(-1 1)">${shape}</g>`;
    const outline = pair(ear) + head;
    const eyeY = frog ? 23 : 34;
    const eye = frog ? '<circle r="11.5" fill="#fffdf1" stroke-width="2.8"/>' : '';
    const eyes = pair(`<g transform="translate(29 ${eyeY})">${eye}
      <ellipse rx="4.6" ry="6" fill="${line}" stroke="none"/>
      <circle cx="-1" cy="-2.3" r="1.55" fill="white" stroke="none"/></g>`);
    const smile = cat ? 'M46 35Q49 42 54 35Q59 42 62 35' : 'M47 33Q54 42 61 33';
    return svg(`<g stroke="${line}" stroke-width="4">
      <g transform="translate(0 4)" fill="${line}">${outline}</g>
      <g fill="${candy}">${outline}</g>
      <g fill="${candy}" stroke="none">${outline}</g>
      ${cat ? pair('<path fill="#ffac95" stroke="none" d="M16 25L15 11L29 20Z"/>') : ''}
      ${eyes}<path d="${smile}" fill="none" stroke-width="3"/>
      ${pair('<ellipse cx="18" cy="41" rx="6" ry="3.5" stroke="none" fill="#ff857d"/>')}
      <rect x="17" y="46" width="74" height="47" rx="${Math.min(r, 23)}" fill="${milk}" stroke-width="3"/>
      <g transform="translate(33 48.5) scale(1.75)" stroke-width="${weight}" fill="none">
        ${mark(line, line)}
      </g></g>`);
  }
  if (style === 'glaze' || style === 'porcelain') {
    const glazed = style === 'glaze';
    const key = style + accent.slice(1);
    const gradient = (id: string, stops: string[]) =>
      `<linearGradient id="${key}${id}" x1="25%" y1="0%" x2="65%" y2="100%">${stops.map((color, i) =>
        `<stop offset="${i / (stops.length - 1)}" stop-color="${color}"/>`).join('')}</linearGradient>`;
    const paint = (id: string) => `url(#${key}${id})`;
    const dark = tint(-0.45);
    const defs = gradient('rim', ['#ffffff', tint(.7), dark, tint(-.18)]) +
      gradient('face', glazed ? [tint(.52), accent, tint(-.13), tint(.14)] :
        ['#ffffff', '#faf8f4', '#eeeae4', '#fffdf9']) +
      gradient('light', ['#ffffff99', '#ffffff15', '#ffffff00', '#ffffff55']);
    const tile = (inset: number, y: number, fill: string) =>
      `<rect x="${inset}" y="${y}" width="${108 - inset * 2}" height="${108 - inset * 2}" rx="${Math.max(0, radius + 4 - inset)}" fill="${fill}"/>`;
    const bright = brightness > 150;
    const fg = bright ? dark : '#fffef9';
    const body = glazed ? fg : '#34312e';
    const detail = glazed ? fg : bright ? dark : accent;
    return `<svg xmlns="http://www.w3.org/2000/svg" width="432" height="432" viewBox="0 0 108 108">
      <defs>${defs}</defs>
      ${tile(4, 7, glazed ? dark : '#c6bfb5')}
      ${tile(4, 4, glazed ? paint('rim') : '#ddd7cf')}
      ${tile(5, 3, paint('face'))}
      ${tile(7, 4, paint('light'))}
      <g transform="translate(21 19) scale(2.75)" fill="none" stroke-width="${weight}" stroke-linecap="round" stroke-linejoin="round">
        <g transform="translate(0 .65)" opacity=".35">${mark(glazed ? dark : '#ffffff', glazed ? dark : '#ffffff')}</g>
        ${mark(body, detail)}
      </g></svg>`;
  }
  const artwork = solid ? mark(contrast, contrast) : pressed
    ? `<g transform="translate(0 .9)">${mark(contrast === ink ? paper : ink, contrast === ink ? paper : ink)}</g>${mark(contrast, contrast)}`
    : mark(ink, brightness > 155 ? tint(-.4) : accent);
  return `<svg xmlns="http://www.w3.org/2000/svg" width="432" height="432" viewBox="0 0 108 108">${face}<g transform="translate(18 ${pressed ? 14 : 18}) scale(3)" fill="none" stroke-width="${weight}" stroke-linecap="round" stroke-linejoin="round">${artwork}</g></svg>`;
}

// Consume lazily so callers can write one file at a time.
export function* renderIconPack(glyphs: ReadonlyMap<string, IconGlyph | VectorGlyph>, theme: IconTheme, palette?: IconPalette) {
  const snapshot = { ...theme };
  for (const [id, glyph] of glyphs) yield { id, svg: renderIcon(glyph, palette ? { ...snapshot, accent: paletteColor(palette, id, snapshot.variation) } : snapshot) };
}

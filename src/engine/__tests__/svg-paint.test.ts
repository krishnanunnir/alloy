// @vitest-environment happy-dom
import { describe, expect, it } from 'vitest';
import { compileHtmlToWidgetDoc, resolveSvgGradientUrl } from '../core.js';

const VB = { w: 300, h: 320, vx: 0, vy: 0 };
const svgWith = (defs: string) => {
  const host = document.createElement('div');
  host.innerHTML = `<svg viewBox="0 0 300 320"><defs>${defs}</defs></svg>`;
  return host.firstElementChild as SVGSVGElement;
};
const STOPS = '<stop offset="0%" stop-color="#FF0000"/><stop offset="100%" stop-color="#0000FF"/>';

describe('SVG gradient geometry', () => {
  it('measures objectBoundingBox gradients in the shape box, not the viewBox', () => {
    const svg = svgWith(`<linearGradient id="g" x1="0" y1="0" x2="0" y2="1">${STOPS}</linearGradient>`);
    const fill = resolveSvgGradientUrl('url(#g)', svg, '#000', { x: 0, y: 206, w: 300, h: 114 }, VB);
    expect(fill.geo).toEqual([0, 0.6438, 0, 1]);
  });

  it('keeps userSpaceOnUse gradients in viewBox units', () => {
    const svg = svgWith(`<linearGradient id="u" gradientUnits="userSpaceOnUse" x1="0" y1="0" x2="0" y2="320">${STOPS}</linearGradient>`);
    const fill = resolveSvgGradientUrl('url(#u)', svg, '#000', { x: 0, y: 206, w: 300, h: 114 }, VB);
    expect(fill.geo).toEqual([0, 0, 0, 1]);
  });

  it('skews a diagonal objectBoundingBox gradient so the corners land on 0% and 100%', () => {
    const svg = svgWith(`<linearGradient id="d" x2="1" y2="1">${STOPS}</linearGradient>`);
    const [x0, y0, x1, y1] = resolveSvgGradientUrl('url(#d)', svg, '#000', { x: 0, y: 0, w: 300, h: 160 }, VB).geo;
    const t = (x: number, y: number) => ((x - x0 * 300) * (x1 - x0) * 300 + (y - y0 * 320) * (y1 - y0) * 320) / (((x1 - x0) * 300) ** 2 + ((y1 - y0) * 320) ** 2);
    expect(t(300, 160)).toBeCloseTo(1, 3);
    expect(t(300, 0)).toBeCloseTo(0.5, 3); // the other two corners share the 50% isoline
    expect(t(0, 160)).toBeCloseTo(0.5, 3);
  });

  it('centres a radial gradient on the shape', () => {
    const svg = svgWith(`<radialGradient id="r">${STOPS}</radialGradient>`);
    const fill = resolveSvgGradientUrl('url(#r)', svg, '#000', { x: 20, y: 20, w: 100, h: 100 }, VB);
    expect(fill.geo).toEqual([0.2333, 0.2188, 0.1563]);
  });

  it('keeps transparent stop colours instead of turning them black', () => {
    const svg = svgWith('<linearGradient id="c"><stop offset="0" stop-color="rgba(255,255,255,0)"/><stop offset="1" stop-color="#FFFFFF"/></linearGradient>');
    const fill = resolveSvgGradientUrl('url(#c)', svg, '#000', { x: 0, y: 0, w: 300, h: 320 }, VB);
    expect(fill.color).toBe('#00FFFFFF');
  });
});

describe('SVG path visibility and opacity', () => {
  const compile = (svg: string) =>
    compileHtmlToWidgetDoc(`<div style="width:100%;height:100%">${svg}</div>`, '', { w: 336, h: 168 }).doc.root.children;

  it('honours vis on a path', () => {
    const [path] = compile('<svg viewBox="0 0 10 10"><path data-vis="$0$" d="M0 0h10v10z" fill="#E11"/></svg>');
    expect(path.type).toBe('path');
    expect(path.t.vis).toBe('$0$');
  });

  it('nests paths with their own opacity under the svg live opacity instead of replacing it', () => {
    const [group] = compile('<svg viewBox="0 0 10 10" data-opacity="$20$"><path opacity="0.9" d="M0 0h10v10z" fill="#E11"/></svg>');
    expect(group.type).toBe('overlap');
    expect(group.t.alpha).toBe('$20$');
    expect(group.children[0].t).toMatchObject({ x: '0', y: '0', alpha: '90' });
  });
});

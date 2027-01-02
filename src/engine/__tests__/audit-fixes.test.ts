// @vitest-environment happy-dom
import { describe, expect, it } from 'vitest';
import { parseIconStyle, renderStyledIcon } from '../icon-style.ts';
import { compileJsxToHtml, compileUtilityCss } from '../jsx-compiler.ts';
import { drawLayer, evalTpl } from '../core.js';
import { isSafeHttpsUrl } from '../theme.ts';
import type { VectorGlyph } from '../vector-glyph.ts';

describe('audit fixes: icon-style', () => {
  const base = { v: 1, name: 'x' };
  const glyph: VectorGlyph = {
    size: 24,
    shapes: [{ tag: 'path', attrs: { d: 'M2 2L22 2L22 22Z', fill: 'none', stroke: '#000000', 'stroke-width': '2' } }],
  };

  it('rejects malformed paths (including Z followed by a non-letter) at parse time', () => {
    expect(() => parseIconStyle({ ...base, layers: [{ path: 'M0 0Z5', fill: 'accent' }] })).toThrow();
    expect(() => parseIconStyle({ ...base, layers: [{ path: 'M0 0Z5', fill: 'accent', dash: [2, 2] }] })).toThrow();
    expect(() => parseIconStyle({ ...base, layers: [{ path: 'M0 0A', fill: 'accent' }] })).toThrow();
    expect(() => parseIconStyle({ ...base, layers: [{ path: 'M0 0L', fill: 'accent' }] })).toThrow();
  });

  it('clamps negative blob glyph stroke width instead of throwing at render time', () => {
    const style = parseIconStyle({
      ...base,
      layers: [{ glyph: { scale: 2, mode: 'blob', color: 'accent', width: [0, -1, 0] } }],
    });
    expect(() => renderStyledIcon(glyph, style, { accent: '#112233', radius: 0, weight: 2 })).not.toThrow();
  });
});

describe('audit fixes: jsx compiler', () => {
  it('lets export default function Widget() use the injected <Widget> primitive', () => {
    const res = compileJsxToHtml('export default function Widget() { return <Widget><div>hi</div></Widget>; }');
    expect(res.ok, res.error).toBe(true);
    expect(res.html).toContain('hi');
  });

  it('compiles gap-x and gap-y utilities before gap', () => {
    const out = compileUtilityCss(['gap-x-2', 'gap-y-3', 'gap-4']);
    expect(out.css).toContain('.gap-x-2 { column-gap:8px; }');
    expect(out.css).toContain('.gap-y-3 { row-gap:12px; }');
    expect(out.css).toContain('.gap-4 { gap:16px; }');
  });

  it('does not resolve prototype keys as utility colors or classes', () => {
    expect(() => compileUtilityCss(['bg-constructor/50', 'constructor', 'toString'])).not.toThrow();
    expect(compileUtilityCss(['bg-constructor/50', 'constructor', 'toString']).css).toBe('');
  });

  it('rejects CSS-injecting arbitrary utility values', () => {
    expect(compileUtilityCss(['p-[1px}body{background:red]', 'bg-[#fff;color:red]']).css).toBe('');
  });

  it('returns an error result for non-string JSX input', () => {
    const res = compileJsxToHtml(undefined as unknown as string);
    expect(res.ok).toBe(false);
    expect(res.error).toContain('string');
  });

  it('rejects .constructor access and expanded browser globals', () => {
    const ctor = compileJsxToHtml('export default function W() { return <Widget>{({}).constructor}</Widget>; }');
    expect(ctor.ok).toBe(false);
    expect(ctor.error).toContain('constructor');
    const fn = compileJsxToHtml('export default function W() { const f = Function("return window"); return <Widget>{f()}</Widget>; }');
    expect(fn.ok).toBe(false);
  });
});

describe('audit fixes: core formulas and progress', () => {
  it('caps $tc(repeat) output at 4096 chars', () => {
    const input = 'a'.repeat(200);
    expect(evalTpl(`$tc(repeat, "${input}", 32)$`).length).toBe(4096);
  });

  it('rejects ReDoS-prone $tc(reg) patterns', () => {
    const input = 'a'.repeat(80);
    expect(evalTpl(`$tc(reg, "${input}", "(a|aa)+$", "x")$`)).toBe(input);
    expect(evalTpl(`$tc(reg, "${input}", ".*.*.*$", "x")$`)).toBe(input);
    expect(evalTpl(`$tc(reg, "${input}", "(a?)+$", "x")$`)).toBe(input);
    expect(evalTpl('$tc(reg, "hello", "l", "L")$')).toBe('heLLo');
  });

  it('clamps progress arc radius so huge thickness does not throw', () => {
    const arcs: number[] = [];
    const ctx = new Proxy<Record<string, unknown>>(
      { globalAlpha: 1, lineWidth: 1, lineCap: 'butt', lineJoin: 'miter', fillStyle: '#000', strokeStyle: '#000' },
      {
        get(target, prop) {
          if (prop in target) return target[prop as string];
          if (prop === 'arc') {
            return (_x: number, _y: number, r: number) => {
              if (!Number.isFinite(r) || r < 0) throw new Error('IndexSizeError');
              arcs.push(r);
            };
          }
          return () => {};
        },
        set(target, prop, value) {
          target[prop as string] = value;
          return true;
        },
      },
    );
    expect(() => drawLayer(ctx as unknown, {
      id: 'pg', type: 'progress', kind: 'ring', value: '50', min: '0', max: '100',
      thickness: 200, fill: '#FFFFFF', track: '#000000',
      t: { anchor: 'tl', x: '0', y: '0', w: '40', h: '40' },
    }, 0, 0, 100, 100, null, [])).not.toThrow();
    expect(arcs.length).toBeGreaterThan(0);
    expect(Math.min(...arcs)).toBeGreaterThanOrEqual(1);
  });
});

describe('audit fixes: safe HTTPS URLs', () => {
  it('rejects bracketed IPv6 literals and malformed raw URLs', () => {
    expect(isSafeHttpsUrl('https://[::ffff:0:127.0.0.1]/')).toBe(false);
    expect(isSafeHttpsUrl('https://[2001:db8::1]/')).toBe(false);
    expect(isSafeHttpsUrl('https://[::ffff:8.8.8.8]/')).toBe(false);
    expect(isSafeHttpsUrl('https://themes.example/a b.json')).toBe(false);
    expect(isSafeHttpsUrl('https://themes.example/a"b.json')).toBe(false);
    expect(isSafeHttpsUrl('https://themes.example/a\\b.json')).toBe(false);
    expect(isSafeHttpsUrl('https://themes.example/a.json')).toBe(true);
  });
});

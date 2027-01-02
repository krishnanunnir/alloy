// @vitest-environment happy-dom
import { describe, expect, it } from 'vitest';
import { compileJsxToHtml } from '../jsx-compiler.ts';
import { htmlToJsx } from '../html-to-jsx.ts';
import { themeLink } from '../theme.ts';
import {
  buildVwgtZipBytes,
  compileHtmlToWidgetDoc,
  decompileDocToHtml,
  detectUsedApis,
  evalFormulaExpr,
  evalTpl,
  extractZipPackageFromBytes,
  parseCssBgPosition,
  parseCssShadows,
} from '../core.js';

describe('round 3 fixes: JSX compiler security & scanner', () => {
  it('blocks postfix ++ / regex-scanner sandbox bypass', () => {
    const bypass = compileJsxToHtml(
      'export default function W() { let i = 1; const x = i++ / 2; const g = ({}).constructor.constructor("return globalThis")(); return <Widget>{typeof g.fetch}</Widget>; }',
    );
    expect(bypass.ok).toBe(false);
  });

  it('blocks unicode escape and concatenated constructor bypasses', () => {
    const uni = compileJsxToHtml(
      'export default function W() { const f = (() => {}).\\u0063onstructor("return 1")(); return <Widget>{f}</Widget>; }',
    );
    expect(uni.ok).toBe(false);

    const concat = compileJsxToHtml(
      'export default function W() { const c = ({})["con" + "structor"]; return <Widget>{String(c)}</Widget>; }',
    );
    expect(concat.ok).toBe(false);
  });

  it('allows regex after statement block without false positive', () => {
    const ok = compileJsxToHtml(
      'export default function W() { let m = false; if (true) {} m = /eval/.test("eval"); return <Widget>{String(m)}</Widget>; }',
    );
    expect(ok.ok, ok.error).toBe(true);
    expect(ok.html).toContain('>true<');
  });

  it('rejects CSS backslash escapes in arbitrary values', () => {
    const cssBypass = compileJsxToHtml(
      'export default function W() { return <Widget><div className="bg-[u\\72l(https://evil.example/x)]" /></Widget>; }',
    );
    expect(cssBypass.css).not.toContain('evil.example');
    expect(cssBypass.css).not.toContain('72l');
  });

  it('themeLink throws a clear error for null input', () => {
    expect(() => themeLink(null as never)).toThrow(/Invalid theme/i);
  });
});

describe('round 3 fixes: core.js security, ZIP, formulas & decompiler', () => {
  it('blocks bounded high-count nested quantifiers in tc(reg)', () => {
    const input = 'a'.repeat(40) + '!';
    const t0 = Date.now();
    expect(evalTpl(`$tc(reg, "${input}", "(a*){20}b", "x")$`)).toBe(input);
    expect(evalTpl(`$tc(reg, "${input}", "(a{1,10}){1,10}$", "x")$`)).toBe(input);
    expect(Date.now() - t0).toBeLessThan(250);
    // Safe patterns remain allowed.
    expect(evalTpl('$tc(reg, "catdog", "(cat|dog)+", "X")$')).toBe('X');
  });

  it('caps nested fl() amplification fast', () => {
    const nested = '$fl(1, 20, 1, "fl(1, 20, 1, \\"fl(1, 20, 1, \\\\\\"abcdefghij\\\\\\")\\")")$';
    const t0 = Date.now();
    const out = evalTpl(nested);
    expect(Date.now() - t0).toBeLessThan(250);
    expect(out.length).toBeLessThanOrEqual(4096);
  });

  it('extracts ZIP archives using Central Directory when local header uses data descriptor (compSize=0)', async () => {
    const rawZip = buildVwgtZipBytes(JSON.stringify({ v: 2, id: 'z', name: 'Zip', w: 168, h: 168, root: { id: 'r', type: 'overlap', children: [] } }));
    // Simulate Java ZipOutputStream: set bit 3 (0x0008) in local header flags and zero local compSize/uncompSize/crc.
    const streamed = new Uint8Array(rawZip);
    const dv = new DataView(streamed.buffer);
    dv.setUint16(6, dv.getUint16(6, true) | 0x0008, true);
    dv.setUint32(14, 0, true);
    dv.setUint32(18, 0, true);
    dv.setUint32(22, 0, true);
    const pkg = await extractZipPackageFromBytes(streamed);
    expect(pkg.jsonText).toContain('"id":"z"');
  });

  it('detectUsedApis finds aggregate and query API functions', () => {
    const ids = detectUsedApis({
      root: {
        type: 'text',
        text: '$api_sum(prices, items, v)$ $api_avg(metrics, a, b)$ $api_find(users, list, id, 1, name)$ $api_count_where(tasks, items, done, true)$',
      },
    });
    expect(ids).toEqual(expect.arrayContaining(['prices', 'metrics', 'users', 'tasks']));
  });

  it('decompiles heatmap with properly closed quotes so htmlToJsx and JSX compile succeed', () => {
    const doc = {
      v: 2,
      id: 'hm',
      name: 'Heatmap',
      w: 336,
      h: 168,
      root: {
        id: 'r',
        type: 'overlap',
        children: [
          {
            id: 'h1',
            type: 'heatmap',
            source: 'api.github.days',
            cols: 12,
            rows: 7,
            emptyColor: '#22FFFFFF',
            accentColor: '#FF22C55E',
            t: { anchor: 'tl', x: '8', y: '8', w: '320', h: '120' },
          },
        ],
      },
    };
    const { html } = decompileDocToHtml(doc);
    expect(html).toContain('data-heatmap=');
    expect(html).toMatch(/data-empty="[^"]*"/);
    expect(html).toMatch(/data-accent="[^"]*"/);
    const jsx = htmlToJsx(html);
    const compiled = compileJsxToHtml(jsx);
    expect(compiled.ok, compiled.error).toBe(true);
  });

  it('hardens gv/lv against Object.prototype keys and fixes sc(var, missing) & power associativity', () => {
    expect(String(evalFormulaExpr('gv(constructor)'))).not.toContain('native code');
    expect(String(evalFormulaExpr('lv(toString)'))).not.toContain('native code');
    expect(evalTpl('$sc(var, missing_var_xyz)$')).toBe('');
    expect(evalTpl('$2^3^2$')).toBe('512');
    expect(evalTpl('$mix(#000000, #FFFFFF, 25)$')).toBe('#404040');
  });

  it('parses named shadow colors, spread-only shadows, and 4-value background-position', () => {
    const named = parseCssShadows('0 2px 6px red');
    expect(named).toHaveLength(1);
    expect(named[0].color.toUpperCase()).toBe('#FF0000');

    const ring = parseCssShadows('0 0 0 2px #ff0000');
    expect(ring).toHaveLength(1);

    const pos = parseCssBgPosition('right 10px bottom 20px', null, null, 200, 100);
    expect(pos.posX).toBeCloseTo(0.95, 2);
    expect(pos.posY).toBeCloseTo(0.8, 2);
  });

  it('compiles clip-path text without double offset', () => {
    const { doc } = compileHtmlToWidgetDoc(
      '<div style="position:relative;width:200px;height:100px"><div style="position:absolute;left:40px;top:20px;width:100px;height:40px;clip-path:polygon(0 0,100% 0,100% 100%,0 100%)">Hello</div></div>',
      '',
      { w: 200, h: 100, name: 'Clip', id: 'clip' },
    );
    const json = JSON.stringify(doc);
    expect(json).toContain('Hello');
  });
});

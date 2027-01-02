// @vitest-environment happy-dom
import { describe, expect, it } from 'vitest';
import { compileJsxToHtml } from '../jsx-compiler.ts';
import { htmlToJsx } from '../html-to-jsx.ts';
import {
  compileHtmlToWidgetDoc,
  cssRgbToAndroidHex,
  decodeWidgetPayload,
  evalFormulaExpr,
  evalTpl,
  parseCssShadows,
  sanitizeUserHtml,
} from '../core.js';

describe('round 2 fixes: JSX compiler', () => {
  it('does not false-positive on JSX text or template-literal text', () => {
    const image = compileJsxToHtml('export default function W() { return <Widget><div>Image</div></Widget>; }');
    expect(image.ok, image.error).toBe(true);
    expect(image.html).toContain('>Image<');

    const fetchText = compileJsxToHtml('export default function W() { return <Widget><div>fetch(1)</div></Widget>; }');
    expect(fetchText.ok, fetchText.error).toBe(true);
    expect(fetchText.html).toContain('>fetch(1)<');

    const template = compileJsxToHtml('export default function W() { return <Widget><div>{`fetch(1) useState(1)`}</div></Widget>; }');
    expect(template.ok, template.error).toBe(true);
    expect(template.html).toContain('fetch(1) useState(1)');

    // Template expressions are still scanned as code.
    const templateExpr = compileJsxToHtml('export default function W() { return <Widget><div>{`${fetch(1)}`}</div></Widget>; }');
    expect(templateExpr.ok).toBe(false);
  });

  it('rejects eval/Function, bracket constructor, dynamic tags and async/generator defaults', () => {
    const indirectEval = compileJsxToHtml('export default function W() { const x = (0, eval)("1+2"); return <Widget>{x}</Widget>; }');
    expect(indirectEval.ok).toBe(false);
    expect(indirectEval.error).toMatch(/eval/i);

    const bracketCtor = compileJsxToHtml('export default function W() { return <Widget>{Object["constructor"]}</Widget>; }');
    expect(bracketCtor.ok).toBe(false);
    expect(bracketCtor.error).toContain('constructor');

    const dynamicTag = compileJsxToHtml('export default function W() { const S = "script"; return <Widget><S>alert(1)</S></Widget>; }');
    expect(dynamicTag.ok).toBe(false);
    expect(dynamicTag.error).toMatch(/script/i);

    const asyncDefault = compileJsxToHtml('export default async function W() { return <Widget />; }');
    expect(asyncDefault.ok).toBe(false);
    expect(asyncDefault.error).toMatch(/async/i);

    const generatorDefault = compileJsxToHtml('export default function* W() { yield <Widget />; }');
    expect(generatorDefault.ok).toBe(false);
    expect(generatorDefault.error).toMatch(/generator/i);
  });

  it('rejects invalid tag and attribute names', () => {
    const badAttr = compileJsxToHtml('export default function W() { return <Widget><div {...{"><img src=x onerror=alert(1)>": "x"}} /></Widget>; }');
    expect(badAttr.ok).toBe(false);
  });

  it('compiles Countdown timer mode with a %s Chronometer template', () => {
    const res = compileJsxToHtml('export default function W() { return <Widget><Countdown id="t" /></Widget>; }');
    expect(res.ok, res.error).toBe(true);
    expect(res.html).toContain('data-timer-format="%s"');
    expect(res.html).not.toContain('data-timer-format="HH:mm:ss"');
  });

  it('DigitalClock passes tz to the date formula and respects custom format with tz', () => {
    const res = compileJsxToHtml('export default function W() { return <Widget><DigitalClock tz="UTC" showDate /></Widget>; }');
    expect(res.ok, res.error).toBe(true);
    expect(res.html).toContain('$df("EEE, MMM d", "UTC")$');

    const custom = compileJsxToHtmlSafe('export default function W() { return <Widget><DigitalClock tz="UTC" format="hh:mm a" /></Widget>; }');
    expect(custom).toContain('$df("hh:mm a", "UTC")$');
  });
});

function compileJsxToHtmlSafe(src: string): string {
  const res = compileJsxToHtml(src);
  expect(res.ok, res.error).toBe(true);
  return res.html;
}

describe('round 2 fixes: htmlToJsx whitespace', () => {
  it('preserves spaces inside $...$ formulas and white-space: pre elements', () => {
    const jsx = htmlToJsx('<div style="white-space:pre">a   b</div><div>$tc(up,"a  b")$</div>');
    expect(jsx).toContain('a   b');
    expect(jsx).toContain('$tc(up,"a  b")$');
    expect(jsx).not.toContain('a b</div>');
  });
});

describe('round 2 fixes: core.js', () => {
  it('keeps remote img src when compiling and sanitizing', () => {
    expect(sanitizeUserHtml('<img src="https://example.com/a.png">')).toContain('https://example.com/a.png');
    const { doc } = compileHtmlToWidgetDoc('<div><img src="https://example.com/a.png"></div>', '', { w: 168, h: 168, name: 'R', id: 'r' });
    expect(JSON.stringify(doc)).toContain('https://example.com/a.png');
  });

  it('tc(reg) blocks wrapped quantified groups while allowing safe alternations', () => {
    const input = 'a'.repeat(80) + 'b';
    expect(evalTpl(`$tc(reg, "${input}", "(?:(a+))+$", "x")$`)).toBe(input);
    expect(evalTpl('$tc(reg, "catdog", "(cat|dog)+", "X")$')).toBe('X');
  });

  it('tc(lpad) caps width at 32', () => {
    expect(evalTpl('$tc(lpad, "x", 1000000)$').length).toBe(32);
  });

  it('converts 8-digit CSS hex to ARGB and parses shadows', () => {
    expect(cssRgbToAndroidHex('#FF000080')).toBe('#80FF0000');
    expect(parseCssShadows('0 4px 12px rgba(0,0,0,0.5)')).toEqual([
      expect.objectContaining({ dx: 0, dy: 4, r: 12 }),
    ]);
  });

  it('bp() does not leak Object.prototype values', () => {
    const out = String(evalFormulaExpr('bp(constructor)'));
    expect(out).not.toContain('native code');
  });

  it('corrupt gzip payload rejects without an unhandled rejection', async () => {
    const bytes = new Uint8Array([0x1f, 0x8b, 0x08, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x03]);
    const b64 = btoa(String.fromCharCode(...bytes)).replaceAll('+', '-').replaceAll('/', '_').replace(/=+$/, '');
    const proc = (globalThis as any).process;
    let unhandled: unknown = null;
    const onUnhandled = (reason: unknown) => { unhandled = reason; };
    proc?.on?.('unhandledRejection', onUnhandled);
    try {
      await expect(decodeWidgetPayload('#w=' + b64)).rejects.toThrow();
      await new Promise((resolve) => setTimeout(resolve, 50));
      expect(unhandled).toBeNull();
    } finally {
      proc?.off?.('unhandledRejection', onUnhandled);
    }
  });
});

// @vitest-environment happy-dom
import { describe, expect, it } from 'vitest';
import { PRESETS } from '../core.js';
import { htmlToJsx } from '../html-to-jsx.ts';
import { compileJsxToHtml } from '../jsx-compiler.ts';
import { JSX_PRESETS } from '../jsx-presets.ts';

// Same element tree, attributes and text, ignoring formatting whitespace and attribute order.
function normalize(html: string): string {
  const tpl = document.createElement('template');
  tpl.innerHTML = html;
  const walk = (n: Node): string => {
    if (n.nodeType === 3) return (n.textContent || '').replace(/\s+/g, ' ').trim().replace(/\{\{\s*(.*?)\s*\}\}/g, '{{$1}}');
    if (n.nodeType !== 1 && n.nodeType !== 11) return '';
    const el = n as Element;
    const attrs = el.attributes ? [...el.attributes].map((a) => `${a.name}=${a.value.trim()}`).sort().join(' ') : '';
    return `<${el.localName || '#'} ${attrs}>${[...n.childNodes].map(walk).join('')}</>`;
  };
  return walk(tpl.content);
}

describe('htmlToJsx', () => {
  // Real widget markup: the HTML blank plus what every built-in JSX preset compiles to.
  const samples = [
    ...PRESETS.map((p: { id: string; html: string }) => [p.id, p.html]),
    ...JSX_PRESETS.map((p) => [p.id, compileJsxToHtml(p.jsx).html]),
  ];
  it.each(samples)('%s round-trips to the same HTML', (_id, html) => {
    const res = compileJsxToHtml(htmlToJsx(html as string));
    expect(res.error).toBeUndefined();
    expect(normalize(res.html)).toBe(normalize(html as string));
  });

  it('escapes JSX-special text and attributes and keeps mustache bindings', () => {
    const src = '<div class="a" data-x=\'say "hi" & go\'>{{ api.hn.points | compact }} pts &lt;3 <b>x</b></div>';
    const jsx = htmlToJsx(src);
    expect(jsx).toContain('{expr("api.hn.points | compact")}');
    expect(normalize(compileJsxToHtml(jsx).html)).toBe(normalize(src));
  });
});

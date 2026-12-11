// @vitest-environment happy-dom
// Layout-free compiler checks (happy-dom has no layout, so every rect is 0x0). Geometry lives in scripts/test-layout.mjs.
import { describe, expect, it } from 'vitest';
import { compileSourceToWidgetDoc } from '../index.ts';

// happy-dom has no user-agent stylesheet, so inline elements need their display spelled out.
const UA_CSS = 'span, b, sup { display: inline; }';

type Layer = { type: string; text?: string; color?: string; clip?: boolean; t?: { y?: string }; children?: Layer[] };

function compileRoot(body: string): Layer {
  const res = compileSourceToWidgetDoc({
    mode: 'jsx',
    jsx: `export default function W() { return <Widget className="relative">${body}</Widget>; }`,
    css: UA_CSS,
    w: 336,
    h: 168,
  } as Parameters<typeof compileSourceToWidgetDoc>[0]);
  return (res.compileRes as { doc: { root: Layer } }).doc.root;
}

const texts = (n: Layer): Layer[] => [...(n.type === 'text' ? [n] : []), ...(n.children || []).flatMap(texts)];

describe('compileHtmlToWidgetDoc text runs', () => {
  it('keeps the formula of a flex box that has a live position', () => {
    const root = compileRoot(
      `<div className="absolute flex items-center justify-center" yExpr="$10$">{f('df("HH:mm")')}</div>` +
        `<div className="absolute flex" yExpr="$30$" colorExpr="$gv(accent)$">{f('gv(nothing)')}</div>`,
    );
    expect(texts(root).map((t) => t.text)).toEqual(['$df("HH:mm")$', '$gv(nothing)$']);
    expect(texts(root)[1].color).toBe('$gv(accent)$');
  });

  it('clips overflow-hidden boxes without a radius and keeps live positions inside them', () => {
    const root = compileRoot(
      `<div className="absolute overflow-hidden"><div className="absolute" yExpr="$40$">{f('bi(level)')}</div></div>`,
    );
    const group = root.children![0];
    expect(group.clip).toBe(true);
    expect(group.children![0].t!.y).toBe('$40$');
  });

  it('collapses the spaces between inline runs like CSS', () => {
    const root = compileRoot(
      `<div>{f('mi(pos)')} <span> / {f('mi(len)')}</span></div>` + `<div>{f('bi(level)')}{'\\n  '}<b>%</b></div>`,
    );
    expect(texts(root).map((t) => t.text)).toEqual(['$mi(pos)$ / $mi(len)$', '$bi(level)$ [b]%[/b]']);
  });
});

// @vitest-environment happy-dom
import { describe, expect, it } from 'vitest';
import { compileHtmlToWidgetDoc, decompileDocToHtml, getEngineState } from '../core.js';
import { compileJsxToHtml } from '../jsx-compiler.ts';

describe('widget globals', () => {
  it('a fresh compile keeps the widget\'s own accent, not an engine demo value', () => {
    const html = '<div data-global="accent" data-type="color" data-label="Accent" data-value="#E8721C"></div><div>$gv(accent)$</div>';
    const { doc } = compileHtmlToWidgetDoc(html, '', { w: 168, h: 168, name: 'G', id: 'g' });
    expect(doc.globals.find((g: { name: string }) => g.name === 'accent')?.value).toBe('#E8721C');
    expect(getEngineState().doc.globals).toEqual([]);
  });
});

describe('<Clock> hand styling', () => {
  it('maps hands/handWidth/lengths and showDate={false} onto the clock layer', () => {
    const { html } = compileJsxToHtml(`export default function W() {
      return <Widget><Clock live showSec hands="taper" handWidth={1.5} hourLen={45} minLen={90} secLen={95} showDate={false} className="size-[120px]" /></Widget>;
    }`);
    const { doc } = compileHtmlToWidgetDoc(html, '', { w: 168, h: 168, name: 'C', id: 'c' });
    const find = (l: any): any => (l.type === 'clock' ? l : (l.children || []).map(find).find(Boolean));
    expect(find(doc.root)).toMatchObject({ handShape: 'taper', handWidth: 1.5, hourLen: 45, minLen: 90, secLen: 95, showDate: false, live: true });
    const back = decompileDocToHtml(doc) as any;
    const again = compileHtmlToWidgetDoc(back.html, back.css, { w: 168, h: 168, name: 'C', id: 'c' }).doc;
    expect(find(again.root)).toMatchObject({ handShape: 'taper', handWidth: 1.5, hourLen: 45, minLen: 90, secLen: 95, showDate: false, live: true });
  });
});

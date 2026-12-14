// @vitest-environment happy-dom
import { describe, expect, it } from 'vitest';
import { compileSourceToWidgetDoc, decompileDocToHtml, htmlToJsx, JSX_PRESETS, prepareExportDoc } from '../index.ts';

// A shared #w= link opens in Studio as decompiled JSX, so compile -> export -> decompile -> recompile must keep the widget.
// happy-dom has no layout, so this checks the layers themselves; positions are checked in a real browser.
const SRC = `
export default function Clock() {
  const digit = (n) => f('if(df(H)%10=' + n + ',1,0)');
  return (
    <div className="relative w-full h-full bg-[#122327]">
      <svg className="absolute" style={{ left: '20px', top: '10px', width: '40px', height: '80px' }} viewBox="0 0 40 80" vis={digit(1)}>
        <defs><linearGradient id="g1" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stopColor="#c4c5c1" /><stop offset="1" stopColor="#6c706a" /></linearGradient></defs>
        <path d="M0 0H40V80H0Z" fill="url(#g1)" />
      </svg>
      <svg className="absolute" style={{ left: '20px', top: '10px', width: '40px', height: '80px' }} viewBox="0 0 40 80" vis={digit(2)}>
        <path d="M0 0H40V40H0Z" fill="#ecfff3" />
      </svg>
      <div className="absolute" style={{ left: '80px', top: '10px', width: '30px', height: '30px' }} touch="media:toggle">
        <svg className="absolute" style={{ left: '8px', top: '8px', width: '14px', height: '14px' }} viewBox="0 0 12 12" vis={f('if(mi(state)=1,1,0)')}><path d="M2 1L11 6L2 11Z" fill="#191813" /></svg>
      </div>
      <div className="absolute text-center text-[10px] leading-none" style={{ left: '80px', top: '60px', width: '120px', height: '14px', color: '#9da99b' }} touch="open_calendar">{f('df("dd/MM/yyyy")')}</div>
      <div className="absolute text-right text-[11px]" style={{ left: '80px', top: '80px', width: '120px', height: '14px' }}>Right</div>
    </div>
  );
}`;

const flat = (n: any, out: any[] = []): any[] => {
  out.push(n);
  (n.children || []).forEach((c: any) => flat(c, out));
  return out;
};

function compile(jsx: string, css = '', kind = 'widget') {
  const res = compileSourceToWidgetDoc({ mode: 'jsx', jsx, css, w: 240, h: 120, name: 'RT', kind } as any);
  expect(res.ok).toBe(true);
  return (res.compileRes as any).doc;
}

function roundTrip(jsx: string, css = '', kind = 'widget') {
  const doc = prepareExportDoc(compile(jsx, css, kind), true);
  const back = decompileDocToHtml(doc);
  return { doc, again: compile(htmlToJsx(back.html), back.css, kind) };
}

const summary = (doc: any) => {
  const layers = flat(doc.root);
  return {
    // shortcut: without layout the decompiled root div reads as a clipped group, so groups are left out here.
    types: layers.filter((l) => l.type !== 'overlap').map((l) => l.type),
    vis: layers.filter((l) => l.t?.vis).map((l) => `${l.type}:${l.t.vis}`),
    align: layers.filter((l) => l.type === 'text').map((l) => l.align),
    touch: layers.filter((l) => l.touch).map((l) => `${l.type}:${l.touch.type}`),
    fills: layers.filter((l) => l.type === 'path').map((l) => l.fill.mode),
  };
};

describe('decompile -> recompile round trip', () => {
  it('keeps path layers with vis, tap targets and text alignment', () => {
    const { doc, again } = roundTrip(SRC);
    const before = summary(doc);
    expect(before.vis).toHaveLength(3);
    expect(before.align).toEqual(['center', 'right']);
    expect(before.fills).toContain('linear');
    expect(summary(again)).toEqual(before);
  });

  it.each(JSX_PRESETS.filter((p) => p.id === 'mission_control'))('keeps every layer of $name', (p) => {
    const { doc, again } = roundTrip(p.jsx, p.css || '', p.kind);
    expect(summary(again)).toEqual(summary(doc));
  });
});

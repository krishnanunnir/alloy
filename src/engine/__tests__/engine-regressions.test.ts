// @vitest-environment happy-dom
import { describe, it, expect, vi, afterEach } from 'vitest';
import {
  evaluateParticles,
  decompileDocToHtml,
  measureLayer,
  drawLayer,
  evalLayerAnimations,
  extractZipPackageFromBytes,
  buildVwgtZipBytes,
  compileJsxToHtml,
  compileUtilityCss,
  buildTokensCss,
  isSafeHttpsUrl,
  evalTpl,
  setState,
  matchesWhenSize,
  solveCubicBezier,
} from '../index.ts';

function mockCtx() {
  const calls: Array<{ fn: string; args: unknown[]; alpha: number }> = [];
  let alpha = 1;
  const ctx: any = {
    get globalAlpha() { return alpha; },
    set globalAlpha(v: number) { alpha = v; },
    globalCompositeOperation: 'source-over',
    fillStyle: '#000',
    strokeStyle: '#000',
    lineWidth: 1,
    lineCap: 'butt',
    lineJoin: 'miter',
    font: '16px sans-serif',
    textAlign: 'left',
    textBaseline: 'alphabetic',
    shadowColor: '',
    shadowBlur: 0,
    shadowOffsetX: 0,
    shadowOffsetY: 0,
    save: vi.fn(),
    restore: vi.fn(),
    beginPath: vi.fn(),
    closePath: vi.fn(),
    moveTo: vi.fn(),
    lineTo: vi.fn(),
    arc: vi.fn(),
    arcTo: vi.fn(),
    ellipse: vi.fn(),
    rect: vi.fn(),
    clip: vi.fn(),
    fill: vi.fn(() => calls.push({ fn: 'fill', args: [], alpha })),
    stroke: vi.fn(),
    fillRect: vi.fn((...args: unknown[]) => calls.push({ fn: 'fillRect', args, alpha })),
    fillText: vi.fn(),
    measureText: vi.fn((s: string) => ({ width: String(s).length * 8, fontBoundingBoxAscent: 10, fontBoundingBoxDescent: 2 })),
    translate: vi.fn(),
    rotate: vi.fn(),
    scale: vi.fn(),
    transform: vi.fn(),
    setTransform: vi.fn((...args: unknown[]) => calls.push({ fn: 'setTransform', args, alpha })),
    setLineDash: vi.fn(),
    drawImage: vi.fn((...args: unknown[]) => calls.push({ fn: 'drawImage', args, alpha })),
    createLinearGradient: vi.fn(() => ({ addColorStop: vi.fn() })),
    createRadialGradient: vi.fn(() => ({ addColorStop: vi.fn() })),
  };
  return { ctx, calls };
}

afterEach(() => {
  vi.restoreAllMocks();
});

describe('core.js regression fixes', () => {
  it('evaluateParticles embers with bounce:true does not crash (reflectCoord vs missing triangleFold)', () => {
    const out = evaluateParticles(
      { emitter: 'embers', count: 16, bounce: true, seed: 42 },
      300,
      160,
      3.5,
    );
    expect(out.length).toBe(16);
    for (const p of out) {
      expect(Number.isFinite(p.x)).toBe(true);
      expect(Number.isFinite(p.y)).toBe(true);
      expect(Number.isFinite(p.alpha)).toBe(true);
      expect(p.alpha).toBeGreaterThanOrEqual(0);
      expect(p.alpha).toBeLessThanOrEqual(1);
    }
  });

  it('decompileDocToHtml preserves scene.durationMs as data-duration', () => {
    const { html } = decompileDocToHtml({
      format: 'vwgt',
      v: 2,
      id: 'scene_dur_test',
      name: 'Scene Dur',
      w: 336,
      h: 168,
      scene: { ripple: true, color: '#38BDF8', durationMs: 1200 },
      root: { id: 'root', type: 'overlap', t: { anchor: 'c', w: 'match', h: 'match' }, children: [] },
    });
    expect(html).toContain('data-scene="ripple"');
    expect(html).toContain('data-duration="1200"');
  });

  it('measureLayer stack grid sums individual row heights instead of rows * maxRowH', () => {
    const { ctx } = mockCtx();
    const stack = {
      id: 'g',
      type: 'stack',
      dir: 'h',
      cols: 2,
      gap: 4,
      crossGap: 0,
      children: [
        { id: 'a', type: 'shape', t: { w: '50', h: '100' } },
        { id: 'b', type: 'shape', t: { w: '50', h: '80' } },
        { id: 'c', type: 'shape', t: { w: '50', h: '20' } },
        { id: 'd', type: 'shape', t: { w: '50', h: '10' } },
      ],
    };
    // Row 1 max height = 100, Row 2 max height = 20, crossGap = 0 -> total = 120 (not 2 * 100 = 200)
    const [, h] = measureLayer(ctx, stack, 200, 300);
    expect(h).toBe(120);
  });

  it('evalLayerAnimations does not double ping-pong loop_return when alt is set', () => {
    const nowSpy = vi.spyOn(Date, 'now').mockReturnValue(250); // phase = 0.25 for dur = 1000
    const res = evalLayerAnimations([
      { trigger: 'loop_return', action: 'scroll', amount: 100, angle: 0, dur: 1000, ease: 'straight', alt: true },
    ]);
    // At phase=0.25, loop_return gives rawP = (1 - cos(pi/2))/2 = 0.5.
    // With double ping-pong, it would give (1 - cos(pi))/2 = 1.0 (dx=100).
    expect(res.dx).toBeCloseTo(50, 1);
    nowSpy.mockRestore();
  });

  it('drawLayer bars chart preserves parent globalAlpha, aligns markers to bars, and does not leak alpha=1', () => {
    const { ctx, calls } = mockCtx();
    const arcs: number[] = [];
    const origArc = ctx.arc;
    ctx.arc = (cx: number, cy: number, r: number, a0: number, a1: number) => {
      arcs.push(cx);
      return origArc(cx, cy, r, a0, a1);
    };
    ctx.globalAlpha = 0.4;
    const layer = {
      id: 'ch',
      type: 'chart',
      kind: 'bars',
      source: '10,20,30',
      markers: true,
      t: { anchor: 'tl', x: '0', y: '0', w: '120', h: '60' },
    };
    drawLayer(ctx, layer, 0, 0, 120, 60);
    const barFills = calls.filter((c) => c.fn === 'fill');
    expect(barFills[0].alpha).toBeCloseTo(0.4 * 0.65, 3);
    expect(barFills[2].alpha).toBeCloseTo(0.4, 3);
    expect(ctx.globalAlpha).toBeCloseTo(0.4, 3);
    // Markers must stay inside the chart width (last bar center <= 120 - padX)
    expect(arcs.length).toBe(3);
    expect(arcs[2]).toBeLessThan(116);
  });

  it('buildShapePath supports exp=1 superellipse diamond matching Android superellipsePoints', () => {
    const { ctx } = mockCtx();
    const pts: Array<[number, number]> = [];
    ctx.moveTo = (x: number, y: number) => { pts.push([x, y]); };
    ctx.lineTo = (x: number, y: number) => { pts.push([x, y]); };
    drawLayer(ctx, { id: 'dm', type: 'shape', kind: 'round_rect', exp: 1, fill: { mode: 'solid', color: '#2563EB' }, t: { w: '100', h: '100' } }, 0, 0, 100, 100);
    expect(pts.length).toBeGreaterThan(8);
    // At 45 deg on a diamond (exp=1), |dx| + |dy| == r (50), not r*sqrt(2) (~70.7 for circle/ellipse)
    const diag = pts.find(([x, y]) => Math.abs(Math.abs(x - 50) - Math.abs(y - 50)) < 2 && x > 50 && y > 50);
    expect(diag).toBeTruthy();
    expect(Math.abs(diag![0] - 50) + Math.abs(diag![1] - 50)).toBeCloseTo(50, 0);
  });

  it('drawLayer stacked_bars normalizes equal values by bar sum instead of blowing up', () => {
    const { ctx } = mockCtx();
    const arcOrRound: number[] = [];
    const origArcTo = ctx.arcTo;
    ctx.arcTo = (...args: unknown[]) => {
      arcOrRound.push(Number(args[3]));
      return origArcTo(...args);
    };
    const layer = {
      id: 'sb',
      type: 'chart',
      kind: 'stacked_bars',
      source: '10,10,10,10',
      colors: ['#2563EB', '#EA580C'],
      t: { anchor: 'tl', x: '0', y: '0', w: '120', h: '60' },
    };
    drawLayer(ctx, layer, 0, 0, 120, 60);
    // All drawn coordinates must remain within chart bounds (no 1000x span overflow)
    expect(arcOrRound.length).toBeGreaterThan(0);
    for (const y of arcOrRound) {
      expect(y).toBeGreaterThanOrEqual(-2);
      expect(y).toBeLessThanOrEqual(62);
    }
  });

  it('drawLayer qr does not throw when window is undefined', () => {
    const origWindow = (globalThis as any).window;
    delete (globalThis as any).window;
    try {
      const { ctx } = mockCtx();
      expect(() =>
        drawLayer(ctx, { id: 'q', type: 'qr', value: 'https://example.com', t: { w: '80', h: '80' } }, 0, 0, 80, 80),
      ).not.toThrow();
    } finally {
      (globalThis as any).window = origWindow;
    }
  });

  it('extractZipPackageFromBytes stops safely on truncated entry sizes', async () => {
    const validZip = buildVwgtZipBytes(JSON.stringify({ ok: true }));
    const ok = await extractZipPackageFromBytes(validZip);
    expect(JSON.parse(ok.jsonText)).toEqual({ ok: true });

    // Corrupt compressed size beyond buffer length
    const bad = new Uint8Array(validZip);
    const dv = new DataView(bad.buffer);
    dv.setUint32(18, 0x0fffffff, true);
    await expect(extractZipPackageFromBytes(bad)).rejects.toThrow(/not found/);
  });

  it('ai(sol_noon) wraps properly and golden_am/pm stay in [00:00, 23:59]', () => {
    setState(undefined, { latitude: 12.9716, longitude: 77.5946 });
    const noon = evalTpl('$ai(sol_noon)$');
    expect(noon).toMatch(/^\d{2}:\d{2}$/);
    const hr = parseInt(noon.slice(0, 2), 10);
    expect(hr).toBeGreaterThanOrEqual(0);
    expect(hr).toBeLessThan(24);
    expect(evalTpl('$ai(golden_am)$')).toMatch(/^\d{2}:\d{2}$/);
    expect(evalTpl('$ai(golden_pm)$')).toMatch(/^\d{2}:\d{2}$/);
  });

  it('matchesWhenSize supports pipe and whitespace OR separators matching Android', () => {
    expect(matchesWhenSize('compact|wide', 336, 168)).toBe(true);
    expect(matchesWhenSize('compact wide', 336, 168)).toBe(true);
    expect(matchesWhenSize('compact | tall', 336, 168)).toBe(false);
    expect(matchesWhenSize('w >= 280 & h >= 120', 336, 168)).toBe(true);
    expect(matchesWhenSize('w >= 280 & h >= 200', 336, 168)).toBe(false);
  });

  it('solveCubicBezier keeps Newton-Raphson bracketed in [0, 1] and falls back cleanly', () => {
    const y = solveCubicBezier(0.1, 0.99, 0.01, 0.01, 0.99);
    expect(Number.isFinite(y)).toBe(true);
    expect(y).toBeGreaterThanOrEqual(0);
    expect(y).toBeLessThanOrEqual(1);
    expect(solveCubicBezier(0, 0.4, 0, 0.2, 1)).toBe(0);
    expect(solveCubicBezier(1, 0.4, 0, 0.2, 1)).toBe(1);
  });
});

describe('jsx-components / jsx-compiler / theme regression fixes', () => {
  it('DigitalClock with tz and showSeconds emits live seconds instead of empty tz split', () => {
    const res = compileJsxToHtml(
      'export default function W() { return <DigitalClock tz="UTC" showSeconds />; }',
    );
    expect(res.ok).toBe(true);
    expect(res.html).not.toContain('":", 2');
    expect(res.html).toContain('$df("ss")$');
  });

  it('SceneController handles null var defaults without throwing TypeError', () => {
    const res = compileJsxToHtml(
      'export default function W() { return <Widget><SceneController vars={{ flag: null, label: "hi" }} /></Widget>; }',
    );
    expect(res.ok).toBe(true);
  });

  it('buildTokensCss ignores inherited Object.prototype keys like toString', () => {
    const css = buildTokensCss({
      colors: { toString: '#112233', accent: '#B8501A' },
      dark: { accent: '#F59E0B' },
      dynamic: 'material-you',
    });
    // toString must NOT be treated as a dark override or dynamic role
    expect(css).toContain('--tok-colors-toString: #112233;');
    expect(css).toContain('--tok-colors-accent: $if(si(dark)=1, "#F59E0B", sc(accent, "#B8501A"))$;');
  });

  it('GlassPanel preserves string radius and WorldClock avoids grid-cols-NaN', () => {
    const res = compileJsxToHtml(
      'export default function W() { return <Widget><GlassPanel radius="50%" /><WorldClock cols={NaN} /></Widget>; }',
    );
    expect(res.ok).toBe(true);
    expect(res.html).toContain('border-radius:50%');
    expect(res.html).not.toContain('grid-cols-NaN');
  });

  it('Carousel flattens mapped child arrays and ignores null/boolean entries', () => {
    const res = compileJsxToHtml(
      'export default function W() { const items = ["A", "B", "C"]; return <Carousel>{items.map(x => <div>{x}</div>)}{false}</Carousel>; }',
    );
    expect(res.ok).toBe(true);
    // 3 pages -> 3 indicator dots
    expect((res.html.match(/border-radius:50%/g) || []).length).toBe(3);
  });

  it('compileUtilityCss handles 3-digit hex alpha and underscored arbitrary rounded', () => {
    const { css } = compileUtilityCss(['bg-[#fff]/50', 'rounded-[4px_8px]']);
    expect(css).toContain('background-color:rgba(255,255,255,0.5)');
    expect(css).toContain('border-radius:4px 8px');
  });

  it('isSafeHttpsUrl rejects empty userinfo https://@example.com matching SafeUrl.kt', () => {
    expect(isSafeHttpsUrl('https://@example.com/look.json')).toBe(false);
    expect(isSafeHttpsUrl('https://example.com/@user/look.json')).toBe(true);
  });
});

// @vitest-environment happy-dom
import { describe, expect, it, vi, afterEach } from 'vitest';
import {
  matchesWhenSize,
  solveCubicBezier,
  evalSpring,
  parseDataAnim,
  evalLayerAnimations,
  evalKeyframes,
  applyAnimEase,
  resolveRepeatItemsWeb,
  compileHtmlToWidgetDoc,
  decompileDocToHtml,
  validateImportedDoc,
  getEngineState,
} from '../core.js';
import { compileJsxToHtml } from '../jsx-compiler.ts';

afterEach(() => { vi.useRealTimers(); });

// ---- matchesWhenSize: numeric container queries ----

describe('matchesWhenSize numeric container queries', () => {
  it('matches keyword classes as before', () => {
    expect(matchesWhenSize('compact', 180, 160)).toBe(true);
    expect(matchesWhenSize('compact', 300, 200)).toBe(false);
    expect(matchesWhenSize('wide', 220, 180)).toBe(true);
    expect(matchesWhenSize('large', 300, 240)).toBe(true);
    expect(matchesWhenSize('tall', 200, 240)).toBe(true);
    expect(matchesWhenSize('!compact', 300, 200)).toBe(true);
    expect(matchesWhenSize('!compact', 180, 160)).toBe(false);
  });

  it('matches numeric width queries', () => {
    expect(matchesWhenSize('w>=280', 300, 200)).toBe(true);
    expect(matchesWhenSize('w>=280', 200, 200)).toBe(false);
    expect(matchesWhenSize('w>200', 201, 200)).toBe(true);
    expect(matchesWhenSize('w>200', 200, 200)).toBe(false);
    expect(matchesWhenSize('w<=180', 180, 200)).toBe(true);
    expect(matchesWhenSize('w<=180', 181, 200)).toBe(false);
    expect(matchesWhenSize('w<160', 159, 200)).toBe(true);
    expect(matchesWhenSize('w<160', 160, 200)).toBe(false);
  });

  it('matches numeric height queries', () => {
    expect(matchesWhenSize('h>=150', 200, 150)).toBe(true);
    expect(matchesWhenSize('h>=150', 200, 149)).toBe(false);
    expect(matchesWhenSize('h<100', 200, 99)).toBe(true);
    expect(matchesWhenSize('h<100', 200, 100)).toBe(false);
  });

  it('matches aspect ratio queries', () => {
    expect(matchesWhenSize('aspect>=1.5', 300, 200)).toBe(true);
    expect(matchesWhenSize('aspect>=1.5', 290, 200)).toBe(false);
    expect(matchesWhenSize('ar<1.0', 180, 200)).toBe(true);
    expect(matchesWhenSize('ar<1.0', 200, 200)).toBe(false);
  });

  it('supports comma (OR) combinations', () => {
    expect(matchesWhenSize('w>=280,h>=200', 300, 100)).toBe(true);
    expect(matchesWhenSize('w>=280,h>=200', 100, 250)).toBe(true);
    expect(matchesWhenSize('w>=280,h>=200', 100, 100)).toBe(false);
    expect(matchesWhenSize('compact,large', 180, 160)).toBe(true);
    expect(matchesWhenSize('compact,large', 300, 240)).toBe(true);
    expect(matchesWhenSize('compact,large', 220, 180)).toBe(false);
  });

  it('supports ampersand (AND) combinations', () => {
    expect(matchesWhenSize('w>=280&h>=200', 300, 250)).toBe(true);
    expect(matchesWhenSize('w>=280&h>=200', 300, 100)).toBe(false);
    expect(matchesWhenSize('w>=280&h>=200', 100, 250)).toBe(false);
    // wide means "wide but not large" — use a mid-size widget
    expect(matchesWhenSize('wide&tall', 220, 240)).toBe(true);
    expect(matchesWhenSize('wide&tall', 220, 100)).toBe(false);
  });

  it('supports mixed OR of AND groups', () => {
    expect(matchesWhenSize('w>=280&h>=200,compact', 300, 250)).toBe(true);
    expect(matchesWhenSize('w>=280&h>=200,compact', 180, 160)).toBe(true);
    expect(matchesWhenSize('w>=280&h>=200,compact', 220, 180)).toBe(false);
  });

  it('supports negation on numeric queries', () => {
    expect(matchesWhenSize('!w>=280', 200, 200)).toBe(true);
    expect(matchesWhenSize('!w>=280', 300, 200)).toBe(false);
  });

  it('returns true for empty query', () => {
    expect(matchesWhenSize('', 300, 200)).toBe(true);
    expect(matchesWhenSize(null as any, 300, 200)).toBe(true);
  });
});

// ---- Cubic Bezier & Spring easing ----

describe('solveCubicBezier', () => {
  it('returns 0 at t=0 and 1 at t=1', () => {
    expect(solveCubicBezier(0, 0.2, 0.8, 0.2, 1)).toBe(0);
    expect(solveCubicBezier(1, 0.2, 0.8, 0.2, 1)).toBe(1);
  });

  it('linear bezier (0,0,1,1) is identity', () => {
    for (const t of [0.1, 0.25, 0.5, 0.75, 0.9]) {
      expect(solveCubicBezier(t, 0, 0, 1, 1)).toBeCloseTo(t, 5);
    }
  });

  it('ease-in-out cubic(0.42,0,0.58,1) is symmetric around 0.5', () => {
    const a = solveCubicBezier(0.25, 0.42, 0, 0.58, 1);
    const b = solveCubicBezier(0.75, 0.42, 0, 0.58, 1);
    expect(a + b).toBeCloseTo(1, 3);
  });

  it('matches known CSS ease value at midpoint', () => {
    const y = solveCubicBezier(0.5, 0.25, 0.1, 0.25, 1);
    expect(y).toBeCloseTo(0.8024, 2);
  });

  it('clamps input to [0,1]', () => {
    expect(solveCubicBezier(-0.5, 0.2, 0.8, 0.2, 1)).toBe(0);
    expect(solveCubicBezier(1.5, 0.2, 0.8, 0.2, 1)).toBe(1);
  });
});

describe('evalSpring', () => {
  it('returns 0 at t=0 and 1 at t=1', () => {
    expect(evalSpring(0, 240, 16)).toBe(0);
    expect(evalSpring(1, 240, 16)).toBe(1);
  });

  it('is monotonically increasing for critical damping', () => {
    let prev = -1;
    for (let t = 0; t <= 1; t += 0.05) {
      const v = evalSpring(t, 240, 2 * Math.sqrt(240));
      expect(v).toBeGreaterThanOrEqual(prev);
      prev = v;
    }
  });

  it('underdamped spring overshoots before settling', () => {
    const mid = evalSpring(0.3, 240, 4);
    expect(mid).toBeGreaterThan(1);
  });

  it('clamps input to [0,1]', () => {
    expect(evalSpring(-1, 240, 16)).toBe(0);
    expect(evalSpring(2, 240, 16)).toBe(1);
  });
});

describe('applyAnimEase with structured easing', () => {
  it('handles cubic bezier flat wire format', () => {
    const spec = { ease: 'cubic', bezier: [0, 0, 1, 1] };
    expect((applyAnimEase as any)(0.5, spec.ease, spec)).toBeCloseTo(0.5, 5);
  });

  it('handles legacy nested cubic bezier object', () => {
    const ease = { ease: 'cubic', bezier: [0, 0, 1, 1] };
    expect(applyAnimEase(0.5, ease)).toBeCloseTo(0.5, 5);
  });

  it('handles spring flat wire format', () => {
    const spec = { ease: 'spring', stiff: 240, damp: 16 };
    const v = (applyAnimEase as any)(0.5, spec.ease, spec);
    expect(v).toBeGreaterThan(0);
    expect(v).toBeLessThan(2);
  });

  it('handles legacy nested spring object', () => {
    const ease = { ease: 'spring', stiff: 240, damp: 16 };
    const v = applyAnimEase(0.5, ease);
    expect(v).toBeGreaterThan(0);
    expect(v).toBeLessThan(2);
  });

  it('still handles string easings', () => {
    expect(applyAnimEase(0.5, 'straight')).toBe(0.5);
    expect(applyAnimEase(0.5, 'inverted')).toBe(0.5);
    expect(applyAnimEase(0, 'normal')).toBe(0);
    expect(applyAnimEase(1, 'normal')).toBe(1);
  });
});

// ---- parseDataAnim: new triggers, easing, options ----

describe('parseDataAnim extended syntax', () => {
  it('parses audio trigger', () => {
    const anims = parseDataAnim('audio:bass:scale_in:25');
    expect(anims).toHaveLength(1);
    expect(anims[0].trigger).toBe('audio');
    expect(anims[0].global).toBe('bass');
    expect(anims[0].action).toBe('scale_in');
    expect(anims[0].amount).toBe(25);
  });

  it('parses time trigger', () => {
    const anims = parseDataAnim('time:second:rotate:360');
    expect(anims).toHaveLength(1);
    expect(anims[0].trigger).toBe('time');
    expect(anims[0].global).toBe('second');
    expect(anims[0].action).toBe('rotate');
    expect(anims[0].amount).toBe(360);
  });

  it('parses time trigger with minute/hour/day units', () => {
    for (const unit of ['minute', 'hour', 'day']) {
      const anims = parseDataAnim(`time:${unit}:rotate:360`);
      expect(anims[0].trigger).toBe('time');
      expect(anims[0].global).toBe(unit);
    }
  });

  it('parses event trigger with dur option', () => {
    const anims = parseDataAnim('event:focus_done:scale_in:20:dur=500');
    expect(anims).toHaveLength(1);
    expect(anims[0].trigger).toBe('event');
    expect(anims[0].global).toBe('focus_done');
    expect(anims[0].action).toBe('scale_in');
    expect(anims[0].amount).toBe(20);
    expect(anims[0].dur).toBe(500);
  });

  it('parses cubic bezier easing (flat wire format)', () => {
    const anims = parseDataAnim('loop:scroll:100:ease=cubic(0.2,0.8,0.2,1)');
    expect(anims[0].ease).toBe('cubic');
    expect(anims[0].bezier).toEqual([0.2, 0.8, 0.2, 1]);
  });

  it('parses spring easing (flat wire format)', () => {
    const anims = parseDataAnim('loop:scroll:100:ease=spring(240,16)');
    expect(anims[0].ease).toBe('spring');
    expect(anims[0].stiff).toBe(240);
    expect(anims[0].damp).toBe(16);
  });

  it('parses spring easing with defaults 180/18', () => {
    const anims = parseDataAnim('loop:scroll:100:ease=spring()');
    expect(anims[0].ease).toBe('spring');
    expect(anims[0].stiff).toBe(180);
    expect(anims[0].damp).toBe(18);
  });

  it('parses rep option (flat wire key)', () => {
    const anims = parseDataAnim('loop:rotate:360:rep=3');
    expect(anims[0].rep).toBe(3);
  });

  it('parses alt option (flat wire key)', () => {
    expect(parseDataAnim('loop:rotate:360:alt=1')[0].alt).toBe(true);
    expect(parseDataAnim('loop:rotate:360:alt=true')[0].alt).toBe(true);
    expect(parseDataAnim('loop:rotate:360:alt=0')[0].alt).toBe(false);
  });

  it('parses keyframe color (c) and trim', () => {
    const anims = parseDataAnim('loop:complex:kf=0%(c=#FF0000,trim=0)|100%(c=#00FF00,trim=1)');
    expect(anims[0].kf).toHaveLength(2);
    expect(anims[0].kf[0].c).toBe('#FF0000');
    expect(anims[0].kf[0].trim).toBe(0);
    expect(anims[0].kf[1].c).toBe('#00FF00');
    expect(anims[0].kf[1].trim).toBe(1);
  });

  it('still parses existing triggers', () => {
    const anims = parseDataAnim('bg_scroll:scroll:50;gyro:rotate:30;loop:fade_in:100');
    expect(anims).toHaveLength(3);
    expect(anims[0].trigger).toBe('bg_scroll');
    expect(anims[1].trigger).toBe('gyro');
    expect(anims[2].trigger).toBe('loop');
  });
});

// ---- evalKeyframes: color & trim interpolation ----

describe('evalKeyframes color and trim', () => {
  it('interpolates color across keyframes', () => {
    const kfs = [
      { p: 0, c: '#FF0000' },
      { p: 100, c: '#0000FF' },
    ];
    const mid = evalKeyframes(kfs, 0.5);
    expect(mid.tintColor).toBeTruthy();
    const [r, g, b] = hexToRgbLocal(mid.tintColor);
    expect(r).toBeGreaterThan(100);
    expect(b).toBeGreaterThan(100);
    expect(g).toBeLessThan(50);
  });

  it('interpolates trim across keyframes', () => {
    const kfs = [
      { p: 0, trim: 0 },
      { p: 100, trim: 1 },
    ];
    expect(evalKeyframes(kfs, 0).pathTrim).toBeCloseTo(0, 5);
    expect(evalKeyframes(kfs, 0.5).pathTrim).toBeCloseTo(0.5, 5);
    expect(evalKeyframes(kfs, 1).pathTrim).toBeCloseTo(1, 5);
  });

  it('returns null tintColor/pathTrim when not specified', () => {
    const kfs = [{ p: 0, x: 10 }, { p: 100, x: 20 }];
    const result = evalKeyframes(kfs, 0.5);
    expect(result.tintColor).toBeNull();
    expect(result.pathTrim).toBeNull();
  });
});

function hexToRgbLocal(hex: string): [number, number, number] {
  const h = String(hex).replace('#', '');
  const full = h.length === 8 ? h.slice(2) : h.slice(-6).padStart(6, '0');
  const n = parseInt(full, 16);
  return [(n >> 16) & 255, (n >> 8) & 255, n & 255];
}

// ---- evalLayerAnimations: new triggers ----

describe('evalLayerAnimations new triggers', () => {
  it('audio trigger responds to sim.scene.audioLevel', () => {
    const { sim } = getEngineState();
    const prev = sim.scene?.audioLevel;
    if (sim.scene) sim.scene.audioLevel = 0.8;
    const anims = parseDataAnim('audio:bass:scale_in:50');
    const result = evalLayerAnimations(anims);
    expect(result.sx).toBeGreaterThan(1);
    if (sim.scene && prev !== undefined) sim.scene.audioLevel = prev;
  });

  it('time trigger produces rotation based on current time', () => {
    vi.useFakeTimers();
    vi.setSystemTime(new Date(2026, 0, 1, 12, 30, 45));
    const anims = parseDataAnim('time:second:rotate:360:ease=straight');
    const result = evalLayerAnimations(anims);
    // At 45 seconds, phase = 45/60 = 0.75, so rotation should be ~270 degrees with linear ease
    expect(result.rot).toBeCloseTo(270, 0);
  });

  it('event trigger animates after matching event fires', () => {
    const { sim } = getEngineState();
    sim.lastEvent = 'focus_done';
    sim.lastEventMs = Date.now() - 250;
    const anims = parseDataAnim('event:focus_done:scale_in:20:dur=500');
    const result = evalLayerAnimations(anims);
    expect(result.sx).toBeGreaterThan(1);
    expect(result.sx).toBeLessThan(1.2);
    sim.lastEvent = '';
    sim.lastEventMs = 0;
  });

  it('event trigger is idle when event has not fired', () => {
    const { sim } = getEngineState();
    sim.lastEvent = 'other_event';
    sim.lastEventMs = Date.now();
    const anims = parseDataAnim('event:focus_done:scale_in:20:dur=500');
    const result = evalLayerAnimations(anims);
    expect(result.sx).toBe(1);
    sim.lastEvent = '';
    sim.lastEventMs = 0;
  });

  it('returns tintColor and pathTrim from complex keyframes', () => {
    const anims = parseDataAnim('loop:complex:dur=1000:kf=0%(c=#FF0000,trim=0)|100%(c=#00FF00,trim=1)');
    const result = evalLayerAnimations(anims);
    expect(result).toHaveProperty('tintColor');
    expect(result).toHaveProperty('pathTrim');
  });
});

// ---- RepeatLayer: filter / sortBy / sortDir / cols / empty ----

describe('RepeatLayer filter/sort/cols/empty', () => {
  it('compiles data-filter, data-sort-by, data-sort-dir, data-cols, data-empty', () => {
    const html = `<div style="width:100%;height:100%;"><div data-each="weather.daily" data-limit="7" data-filter="item.max > 20" data-sort-by="max" data-sort-dir="desc" data-cols="2" data-empty="No data"><div data-chart="weather.hourly_temp" style="width:60px;height:20px;"></div></div></div>`;
    const { doc } = compileHtmlToWidgetDoc(html, '', { w: 336, h: 168, name: 'T', id: 't' });
    const find = (l: any): any => (l.type === 'repeat' ? l : (l.children || []).map(find).find(Boolean));
    const rep = find(doc.root);
    expect(rep).toBeTruthy();
    expect(rep.filter).toBe('item.max > 20');
    expect(rep.sortBy).toBe('max');
    expect(rep.sortDir).toBe('desc');
    expect(rep.cols).toBe(2);
    expect(rep.empty).toBe('No data');
  });

  it('resolveRepeatItemsWeb applies sortBy + sortDir', () => {
    const asc = resolveRepeatItemsWeb({ source: 'weather.daily', limit: 7, sortBy: 'max', sortDir: 'asc', itemVar: 'item' }, []);
    const desc = resolveRepeatItemsWeb({ source: 'weather.daily', limit: 7, sortBy: 'max', sortDir: 'desc', itemVar: 'item' }, []);
    expect(asc.length).toBeGreaterThan(1);
    expect(desc.length).toBe(asc.length);
    expect(parseFloat(asc[0].max)).toBeLessThanOrEqual(parseFloat(asc[asc.length - 1].max));
    expect(parseFloat(desc[0].max)).toBeGreaterThanOrEqual(parseFloat(desc[desc.length - 1].max));
  });

  it('resolveRepeatItemsWeb applies numeric filter', () => {
    // Filter using item field directly (no formula functions needed)
    const items = resolveRepeatItemsWeb({ source: 'weather.daily', limit: 7, filter: 'item.max > 24', itemVar: 'item' }, []);
    for (const item of items) {
      expect(parseFloat(item.max)).toBeGreaterThan(24);
    }
  });

  it('round-trips repeat attrs through decompile', () => {
    const html = `<div style="width:100%;height:100%;"><div data-each="weather.daily" data-limit="7" data-sort-by="max" data-sort-dir="desc" data-cols="2" data-empty="None"><div data-chart="weather.hourly_temp" style="width:60px;height:20px;"></div></div></div>`;
    const { doc } = compileHtmlToWidgetDoc(html, '', { w: 336, h: 168, name: 'T', id: 't' });
    const back = decompileDocToHtml(doc);
    expect(back.html).toContain('data-sort-by="max"');
    expect(back.html).toContain('data-sort-dir="desc"');
    expect(back.html).toContain('data-cols="2"');
    expect(back.html).toContain('data-empty="None"');
  });
});

// ---- StackGroup: wrap / cols / autoFit compilation ----

describe('StackGroup wrap/cols/autoFit', () => {
  const wrapHtml = (attrs: string) => `<div style="width:100%;height:100%;"><div ${attrs}><div data-chart="weather.hourly_temp" style="width:50px;height:20px;"></div><div data-chart="weather.hourly_temp" style="width:50px;height:20px;"></div><div data-chart="weather.hourly_temp" style="width:50px;height:20px;"></div></div></div>`;
  const findStack = (doc: any): any => {
    const find = (l: any): any => (l.type === 'stack' ? l : (l.children || []).map(find).find(Boolean));
    return find(doc.root);
  };

  it('compiles data-wrap container to stack layer with wrap', () => {
    const { doc } = compileHtmlToWidgetDoc(wrapHtml('data-wrap="true" style="display:flex;flex-wrap:wrap;gap:6px;width:200px;"'), '', { w: 336, h: 168, name: 'T', id: 't' });
    const stack = findStack(doc);
    expect(stack).toBeTruthy();
    expect(stack.wrap).toBe(true);
  });

  it('compiles data-cols container to stack layer with cols', () => {
    const { doc } = compileHtmlToWidgetDoc(wrapHtml('data-cols="3" style="display:flex;gap:6px;width:200px;"'), '', { w: 336, h: 168, name: 'T', id: 't' });
    const stack = findStack(doc);
    expect(stack).toBeTruthy();
    expect(stack.cols).toBe(3);
  });

  it('compiles data-auto-fit container to stack layer with autoFit', () => {
    const { doc } = compileHtmlToWidgetDoc(wrapHtml('data-auto-fit="60" style="display:flex;gap:6px;width:200px;"'), '', { w: 336, h: 168, name: 'T', id: 't' });
    const stack = findStack(doc);
    expect(stack).toBeTruthy();
    expect(stack.autoFit).toBe(60);
  });

  it('compiles data-cross-gap', () => {
    const { doc } = compileHtmlToWidgetDoc(wrapHtml('data-wrap="true" data-cross-gap="12" style="display:flex;flex-wrap:wrap;gap:6px;width:200px;"'), '', { w: 336, h: 168, name: 'T', id: 't' });
    const stack = findStack(doc);
    expect(stack).toBeTruthy();
    expect(stack.crossGap).toBe(12);
  });
});

// ---- ChartLayer: new kinds & attributes ----

describe('ChartLayer expanded kinds & attributes', () => {
  const chartKinds = ['pie', 'donut', 'radar', 'stacked_bars', 'sparkline', 'line', 'area', 'bars', 'step'];

  it.each(chartKinds)('compiles chart kind "%s"', (kind) => {
    const html = `<div style="width:100%;height:100%;"><div data-chart="weather.hourly_temp" data-chart-kind="${kind}" style="width:140px;height:52px;color:#2563EB;"></div></div>`;
    const { doc } = compileHtmlToWidgetDoc(html, '', { w: 336, h: 168, name: 'T', id: 't' });
    const find = (l: any): any => (l.type === 'chart' ? l : (l.children || []).map(find).find(Boolean));
    const chart = find(doc.root);
    expect(chart).toBeTruthy();
    expect(chart.kind).toBe(kind);
  });

  it('compiles all new chart attributes', () => {
    const html = `<div style="width:100%;height:100%;"><div data-chart="weather.hourly_temp" data-chart-kind="donut"
      data-chart-colors="#FF0000,#00FF00,#0000FF"
      data-chart-labels="A,B,C"
      data-threshold="25"
      data-threshold-color="#DC2626"
      data-markers="true"
      data-show-labels="true"
      data-grid="true"
      data-min="0"
      data-max="100"
      data-donut-ratio="0.6"
      style="width:140px;height:52px;color:#2563EB;"></div></div>`;
    const { doc } = compileHtmlToWidgetDoc(html, '', { w: 336, h: 168, name: 'T', id: 't' });
    const find = (l: any): any => (l.type === 'chart' ? l : (l.children || []).map(find).find(Boolean));
    const chart = find(doc.root);
    expect(chart).toBeTruthy();
    expect(chart.colors).toEqual(['#FF0000', '#00FF00', '#0000FF']);
    expect(chart.labels).toEqual(['A', 'B', 'C']);
    expect(chart.thresh).toBe(25);
    expect(chart.threshC).toBe('#DC2626');
    expect(chart.markers).toBe(true);
    expect(chart.showLabels).toBe(true);
    expect(chart.grid).toBe(true);
    expect(chart.minV).toBe(0);
    expect(chart.maxV).toBe(100);
    expect(chart.donutR).toBe(0.6);
  });

  it('caps colors at 12 and labels at 16', () => {
    const manyColors = Array.from({ length: 20 }, (_, i) => `#${String(i).padStart(6, '0')}`).join(',');
    const manyLabels = Array.from({ length: 20 }, (_, i) => `L${i}`).join(',');
    const html = `<div style="width:100%;height:100%;"><div data-chart="weather.hourly_temp" data-chart-colors="${manyColors}" data-chart-labels="${manyLabels}" style="width:140px;height:52px;"></div></div>`;
    const { doc } = compileHtmlToWidgetDoc(html, '', { w: 336, h: 168, name: 'T', id: 't' });
    const find = (l: any): any => (l.type === 'chart' ? l : (l.children || []).map(find).find(Boolean));
    const chart = find(doc.root);
    expect(chart.colors.length).toBeLessThanOrEqual(12);
    expect(chart.labels.length).toBeLessThanOrEqual(16);
  });

  it('round-trips chart attrs through decompile', () => {
    const html = `<div style="width:100%;height:100%;"><div data-chart="weather.hourly_temp" data-chart-kind="donut" data-chart-colors="#FF0000,#00FF00" data-chart-labels="A,B" data-threshold="25" data-markers="true" data-grid="true" data-donut-ratio="0.6" style="width:140px;height:52px;color:#2563EB;"></div></div>`;
    const { doc } = compileHtmlToWidgetDoc(html, '', { w: 336, h: 168, name: 'T', id: 't' });
    const back = decompileDocToHtml(doc);
    expect(back.html).toContain('data-chart-kind="donut"');
    expect(back.html).toContain('data-chart-colors="#FF0000,#00FF00"');
    expect(back.html).toContain('data-chart-labels="A,B"');
    expect(back.html).toContain('data-threshold="25"');
    expect(back.html).toContain('data-markers="true"');
    expect(back.html).toContain('data-grid="true"');
    expect(back.html).toContain('data-donut-ratio="0.6"');
  });
});

// ---- ProgressLayer: activity_rings & gauge ----

describe('ProgressLayer activity_rings & gauge', () => {
  it('compiles activity_rings kind with multi-value attrs', () => {
    const html = `<div style="width:100%;height:100%;"><div data-progress="$bi(level)$" data-progress-kind="activity_rings"
      data-values="75,50,25"
      data-colors="#FF0000,#00FF00,#0000FF"
      data-max-values="100,100,100"
      data-ring-gap="6"
      style="width:80px;height:80px;color:#2563EB;"></div></div>`;
    const { doc } = compileHtmlToWidgetDoc(html, '', { w: 336, h: 168, name: 'T', id: 't' });
    const find = (l: any): any => (l.type === 'progress' ? l : (l.children || []).map(find).find(Boolean));
    const prog = find(doc.root);
    expect(prog).toBeTruthy();
    expect(prog.kind).toBe('activity_rings');
    expect(prog.vals).toEqual(['75', '50', '25']);
    expect(prog.colors).toEqual(['#FF0000', '#00FF00', '#0000FF']);
    expect(prog.maxVals).toEqual(['100', '100', '100']);
    expect(prog.ringGap).toBe(6);
  });

  it('compiles gauge kind with ticks and needle color', () => {
    const html = `<div style="width:100%;height:100%;"><div data-progress="$bi(level)$" data-progress-kind="gauge"
      data-ticks="true"
      data-needle-color="#DC2626"
      style="width:100px;height:80px;color:#2563EB;"></div></div>`;
    const { doc } = compileHtmlToWidgetDoc(html, '', { w: 336, h: 168, name: 'T', id: 't' });
    const find = (l: any): any => (l.type === 'progress' ? l : (l.children || []).map(find).find(Boolean));
    const prog = find(doc.root);
    expect(prog).toBeTruthy();
    expect(prog.kind).toBe('gauge');
    expect(prog.ticks).toBe(true);
    expect(prog.needleC).toBe('#DC2626');
  });

  it('caps colors at 5', () => {
    const html = `<div style="width:100%;height:100%;"><div data-progress="50" data-progress-kind="activity_rings"
      data-colors="#1,#2,#3,#4,#5,#6,#7,#8"
      style="width:80px;height:80px;"></div></div>`;
    const { doc } = compileHtmlToWidgetDoc(html, '', { w: 336, h: 168, name: 'T', id: 't' });
    const find = (l: any): any => (l.type === 'progress' ? l : (l.children || []).map(find).find(Boolean));
    const prog = find(doc.root);
    expect(prog.colors.length).toBeLessThanOrEqual(5);
  });

  it('round-trips progress attrs through decompile', () => {
    const html = `<div style="width:100%;height:100%;"><div data-progress="$bi(level)$" data-progress-kind="activity_rings" data-values="75,50" data-colors="#FF0000,#00FF00" data-ring-gap="6" data-ticks="true" data-needle-color="#DC2626" style="width:80px;height:80px;color:#2563EB;"></div></div>`;
    const { doc } = compileHtmlToWidgetDoc(html, '', { w: 336, h: 168, name: 'T', id: 't' });
    const back = decompileDocToHtml(doc);
    expect(back.html).toContain('data-progress-kind="activity_rings"');
    expect(back.html).toContain('data-values="75,50"');
    expect(back.html).toContain('data-colors="#FF0000,#00FF00"');
    expect(back.html).toContain('data-ring-gap="6"');
    expect(back.html).toContain('data-ticks="true"');
    expect(back.html).toContain('data-needle-color="#DC2626"');
  });
});

// ---- JSX Compiler: new props ----

describe('JSX compiler new props', () => {
  it('<Chart> emits all new props', () => {
    const { html, ok } = compileJsxToHtml(`export default function W() {
      return <Widget><Chart source="weather.hourly_temp" kind="donut"
        colors={['#FF0000', '#00FF00']}
        labels={['A', 'B']}
        threshold={25}
        thresholdColor="#DC2626"
        markers
        showLabels
        grid
        min={0}
        max={100}
        donutRatio={0.6}
      /></Widget>;
    }`);
    expect(ok).toBe(true);
    expect(html).toContain('data-chart-kind="donut"');
    expect(html).toContain('data-chart-colors="#FF0000,#00FF00"');
    expect(html).toContain('data-chart-labels="A,B"');
    expect(html).toContain('data-threshold="25"');
    expect(html).toContain('data-threshold-color="#DC2626"');
    expect(html).toContain('data-markers="true"');
    expect(html).toContain('data-show-labels="true"');
    expect(html).toContain('data-grid="true"');
    expect(html).toContain('data-min="0"');
    expect(html).toContain('data-max="100"');
    expect(html).toContain('data-donut-ratio="0.6"');
  });

  it('<Progress> emits all new props', () => {
    const { html, ok } = compileJsxToHtml(`export default function W() {
      return <Widget><Progress kind="activity_rings"
        values={[75, 50, 25]}
        colors={['#FF0000', '#00FF00', '#0000FF']}
        maxValues={[100, 100, 100]}
        ringGap={6}
        ticks
        needleColor="#DC2626"
      /></Widget>;
    }`);
    expect(ok).toBe(true);
    expect(html).toContain('data-progress-kind="activity_rings"');
    expect(html).toContain('data-values="75,50,25"');
    expect(html).toContain('data-colors="#FF0000,#00FF00,#0000FF"');
    expect(html).toContain('data-max-values="100,100,100"');
    expect(html).toContain('data-ring-gap="6"');
    expect(html).toContain('data-ticks="true"');
    expect(html).toContain('data-needle-color="#DC2626"');
  });

  it('<Each> emits filter/sortBy/sortDir/cols/empty props', () => {
    const { html, ok } = compileJsxToHtml(`export default function W() {
      return <Widget><Each from="weather.daily" limit={7}
        filter="item.max > 20"
        sortBy="max"
        sortDir="desc"
        cols={2}
        empty="No data"
      ><div>Item</div></Each></Widget>;
    }`);
    expect(ok).toBe(true);
    expect(html).toContain('data-filter="item.max &gt; 20"');
    expect(html).toContain('data-sort-by="max"');
    expect(html).toContain('data-sort-dir="desc"');
    expect(html).toContain('data-cols="2"');
    expect(html).toContain('data-empty="No data"');
  });

  it('emits layout shorthand props on any element', () => {
    const { html, ok } = compileJsxToHtml(`export default function W() {
      return <Widget><div wrap crossGap={12} cols={3} autoFit={60} minW={100} maxW={200} minH={50} maxH={100} aspect={1.5} style={{ width: 150, height: 80 }}>X</div></Widget>;
    }`);
    expect(ok).toBe(true);
    expect(html).toContain('data-wrap="true"');
    expect(html).toContain('data-cross-gap="12"');
    expect(html).toContain('data-cols="3"');
    expect(html).toContain('data-auto-fit="60"');
    expect(html).toContain('data-min-w="100"');
    expect(html).toContain('data-max-w="200"');
    expect(html).toContain('data-min-h="50"');
    expect(html).toContain('data-max-h="100"');
    expect(html).toContain('data-aspect="1.5"');
  });
});

// ---- validateImportedDoc: new fields preserved ----

describe('validateImportedDoc preserves new fields', () => {
  it('preserves chart fields through validation', () => {
    const doc = {
      format: 'vwgt', v: 2, id: 'test', name: 'Test', w: 336, h: 168,
      root: {
        id: 'root', type: 'overlap', t: { anchor: 'c', w: 'match', h: 'match' },
        children: [{
          id: 'ch_1', type: 'chart', kind: 'donut', source: 'weather.hourly_temp',
          colors: ['#FF0000', '#00FF00'], labels: ['A', 'B'],
          thresh: 25, threshC: '#DC2626', markers: true, showLabels: true, grid: true,
          minV: 0, maxV: 100, donutR: 0.6,
          t: { anchor: 'tl', x: '0', y: '0', w: '140', h: '52' },
        }],
      },
    };
    const validated = validateImportedDoc(JSON.parse(JSON.stringify(doc)));
    const chart = validated.root.children[0];
    expect(chart.kind).toBe('donut');
    expect(chart.colors).toEqual(['#FF0000', '#00FF00']);
    expect(chart.labels).toEqual(['A', 'B']);
    expect(chart.thresh).toBe(25);
    expect(chart.donutR).toBe(0.6);
  });

  it('preserves progress fields through validation', () => {
    const doc = {
      format: 'vwgt', v: 2, id: 'test', name: 'Test', w: 336, h: 168,
      root: {
        id: 'root', type: 'overlap', t: { anchor: 'c', w: 'match', h: 'match' },
        children: [{
          id: 'pg_1', type: 'progress', kind: 'activity_rings', value: '50',
          vals: '75,50,25', colors: ['#FF0000', '#00FF00'], maxVals: '100,100',
          ringGap: 6, ticks: true, needleC: '#DC2626',
          t: { anchor: 'tl', x: '0', y: '0', w: '80', h: '80' },
        }],
      },
    };
    const validated = validateImportedDoc(JSON.parse(JSON.stringify(doc)));
    const prog = validated.root.children[0];
    expect(prog.kind).toBe('activity_rings');
    expect(prog.vals).toBe('75,50,25'); // validateImportedDoc preserves legacy CSV string
    expect(prog.ringGap).toBe(6);
    expect(prog.ticks).toBe(true);
    expect(prog.needleC).toBe('#DC2626');
  });

  it('preserves repeat fields through validation', () => {
    const doc = {
      format: 'vwgt', v: 2, id: 'test', name: 'Test', w: 336, h: 168,
      root: {
        id: 'root', type: 'overlap', t: { anchor: 'c', w: 'match', h: 'match' },
        children: [{
          id: 'rp_1', type: 'repeat', source: 'weather.daily', itemVar: 'item', limit: 7,
          filter: 'item.max > 20', sortBy: 'max', sortDir: 'desc', cols: 2, empty: 'None',
          children: [], t: { anchor: 'tl', x: '0', y: '0', w: '200', h: '100' },
        }],
      },
    };
    const validated = validateImportedDoc(JSON.parse(JSON.stringify(doc)));
    const rep = validated.root.children[0];
    expect(rep.filter).toBe('item.max > 20');
    expect(rep.sortBy).toBe('max');
    expect(rep.sortDir).toBe('desc');
    expect(rep.cols).toBe(2);
    expect(rep.empty).toBe('None');
  });

  it('preserves LayerTransform clamping fields through validation', () => {
    const doc = {
      format: 'vwgt', v: 2, id: 'test', name: 'Test', w: 336, h: 168,
      root: {
        id: 'root', type: 'overlap', t: { anchor: 'c', w: 'match', h: 'match' },
        children: [{
          id: 'sh_1', type: 'shape', kind: 'round_rect',
          t: { anchor: 'tl', x: '0', y: '0', w: '150', h: '80', minW: 100, maxW: 200, minH: 50, maxH: 100, ar: 1.5 },
        }],
      },
    };
    const validated = validateImportedDoc(JSON.parse(JSON.stringify(doc)));
    const shape = validated.root.children[0];
    expect(shape.t.minW).toBe(100);
    expect(shape.t.maxW).toBe(200);
    expect(shape.t.minH).toBe(50);
    expect(shape.t.maxH).toBe(100);
    expect(shape.t.ar).toBe(1.5);
  });

  it('preserves stack fields through validation', () => {
    const doc = {
      format: 'vwgt', v: 2, id: 'test', name: 'Test', w: 336, h: 168,
      root: {
        id: 'root', type: 'overlap', t: { anchor: 'c', w: 'match', h: 'match' },
        children: [{
          id: 'st_1', type: 'stack', dir: 'h', gap: 6, wrap: true, crossGap: 12, cols: 3, autoFit: 60,
          children: [], t: { anchor: 'tl', x: '0', y: '0', w: '200', h: '100' },
        }],
      },
    };
    const validated = validateImportedDoc(JSON.parse(JSON.stringify(doc)));
    const stack = validated.root.children[0];
    expect(stack.wrap).toBe(true);
    expect(stack.crossGap).toBe(12);
    expect(stack.cols).toBe(3);
    expect(stack.autoFit).toBe(60);
  });
});

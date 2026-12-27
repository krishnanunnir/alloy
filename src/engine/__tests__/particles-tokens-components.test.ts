// @vitest-environment happy-dom
import { describe, expect, it } from 'vitest';
import {
  evaluateParticles,
  parseParticleAttrs,
  docHasLiveParticles,
  PARTICLE_EMITTERS,
  VWGT_MAX_PARTICLE_LAYERS,
  VWGT_MAX_PARTICLES,
  VWGT_MIN_PARTICLES,
  normalizeParticleEmitter,
  normalizeParticleShape,
  normalizeParticleTouch,
  compileHtmlToWidgetDoc,
  validateImportedDoc,
  decompileDocToHtml,
} from '../core.js';
import { compileJsxToHtml, tok, buildTokensCss } from '../jsx-compiler.ts';
import { compileSourceToWidgetDoc } from '../index.ts';

// ---------------------------------------------------------------------------
// Particle System: evaluateParticles
// ---------------------------------------------------------------------------

describe('evaluateParticles — all 9 emitters produce deterministic output', () => {
  const W = 336, H = 168;

  it.each(PARTICLE_EMITTERS)('emitter "%s" returns the requested particle count', (emitter) => {
    const layer = { emitter, count: 24, seed: 42 };
    const parts = evaluateParticles(layer, W, H, 1.5, {});
    expect(parts).toHaveLength(24);
    for (const p of parts) {
      expect(Number.isFinite(p.x)).toBe(true);
      expect(Number.isFinite(p.y)).toBe(true);
      expect(Number.isFinite(p.size)).toBe(true);
      expect(Number.isFinite(p.rotation)).toBe(true);
      expect(Number.isFinite(p.alpha)).toBe(true);
      expect(p.alpha).toBeGreaterThanOrEqual(0);
      expect(p.alpha).toBeLessThanOrEqual(1);
      expect(typeof p.color).toBe('string');
    }
  });

  it('is fully deterministic: same inputs -> same outputs', () => {
    const layer = { emitter: 'snow', count: 48, seed: 1337, colors: ['#FFF', '#000'] };
    const a = evaluateParticles(layer, W, H, 2.0, { tiltX: 0.3, tiltY: -0.2 });
    const b = evaluateParticles(layer, W, H, 2.0, { tiltX: 0.3, tiltY: -0.2 });
    expect(a).toEqual(b);
  });

  it('different seeds produce different layouts', () => {
    const a = evaluateParticles({ emitter: 'stars', count: 16, seed: 1 }, W, H, 0, {});
    const b = evaluateParticles({ emitter: 'stars', count: 16, seed: 2 }, W, H, 0, {});
    expect(a).not.toEqual(b);
  });

  it('different times produce different positions for moving emitters', () => {
    const layer = { emitter: 'rain', count: 16, seed: 7 };
    const a = evaluateParticles(layer, W, H, 0, {});
    const b = evaluateParticles(layer, W, H, 3, {});
    expect(a.map(p => p.y)).not.toEqual(b.map(p => p.y));
  });
});

describe('evaluateParticles — count clamping', () => {
  it('clamps count below minimum to 4', () => {
    const parts = evaluateParticles({ emitter: 'snow', count: 1 }, 100, 100, 0, {});
    expect(parts).toHaveLength(VWGT_MIN_PARTICLES);
  });

  it('clamps count above maximum to 120', () => {
    const parts = evaluateParticles({ emitter: 'snow', count: 9999 }, 100, 100, 0, {});
    expect(parts).toHaveLength(VWGT_MAX_PARTICLES);
  });

  it('defaults to 48 when count is missing', () => {
    const parts = evaluateParticles({ emitter: 'snow' }, 100, 100, 0, {});
    expect(parts).toHaveLength(48);
  });
});

describe('evaluateParticles — gyro / touch / audio reactivity', () => {
  const W = 200, H = 200;

  it('gyro tilt shifts particle positions when gyro=true', () => {
    const layer = { emitter: 'rain', count: 8, seed: 5, gyro: true };
    const noTilt = evaluateParticles(layer, W, H, 1, { tiltX: 0, tiltY: 0 });
    const withTilt = evaluateParticles(layer, W, H, 1, { tiltX: 0.8, tiltY: 0.8 });
    expect(noTilt.map(p => p.x)).not.toEqual(withTilt.map(p => p.x));
  });

  it('gyro tilt has no effect when gyro=false', () => {
    const layer = { emitter: 'snow', count: 8, seed: 5, gyro: false };
    const noTilt = evaluateParticles(layer, W, H, 1, { tiltX: 0, tiltY: 0 });
    const withTilt = evaluateParticles(layer, W, H, 1, { tiltX: 0.8, tiltY: 0.8 });
    // snow includes tiltX in its own motion, but with gyro=false the additive tilt is skipped.
    // The snow emitter still applies tiltX internally, so we test with an emitter that doesn't.
    const rainLayer = { emitter: 'rain', count: 8, seed: 5, gyro: false };
    const r1 = evaluateParticles(rainLayer, W, H, 1, { tiltX: 0, tiltY: 0 });
    const r2 = evaluateParticles(rainLayer, W, H, 1, { tiltX: 0.8, tiltY: 0.8 });
    expect(r1.map(p => p.x)).toEqual(r2.map(p => p.x));
  });

  it('touch repel pushes particles away from touch point', () => {
    const layer = { emitter: 'stars', count: 16, seed: 3, touchReact: 'repel', gyro: false };
    const noTouch = evaluateParticles(layer, W, H, 0, {});
    const withTouch = evaluateParticles(layer, W, H, 0, { touchX: 0.5, touchY: 0.5, touchAgeSec: 0 });
    // At least some particles should have moved
    const moved = noTouch.some((p, i) => Math.abs(p.x - withTouch[i].x) > 0.01 || Math.abs(p.y - withTouch[i].y) > 0.01);
    expect(moved).toBe(true);
  });

  it('touch none ignores touch input', () => {
    const layer = { emitter: 'stars', count: 16, seed: 3, touchReact: 'none', gyro: false };
    const noTouch = evaluateParticles(layer, W, H, 0, {});
    const withTouch = evaluateParticles(layer, W, H, 0, { touchX: 0.5, touchY: 0.5, touchAgeSec: 0 });
    expect(noTouch.map(p => p.x)).toEqual(withTouch.map(p => p.x));
  });

  it('P1-7: repel INCREASES avg distance from touch, attract DECREASES it', () => {
    const W2 = 200, H2 = 200;
    const tx = 0.5 * W2, ty = 0.5 * H2;
    const avgDist = (parts: any[]) => parts.reduce((s, p) => s + Math.hypot(p.x - tx, p.y - ty), 0) / parts.length;

    const baseLayer = { emitter: 'stars', count: 32, seed: 42, gyro: false, fade: false };
    const noTouch = evaluateParticles(baseLayer, W2, H2, 0, {});
    const baseAvg = avgDist(noTouch);

    const repelLayer = { ...baseLayer, touchReact: 'repel' };
    const repelParts = evaluateParticles(repelLayer, W2, H2, 0, { touchX: 0.5, touchY: 0.5, touchAgeSec: 0 });
    const repelAvg = avgDist(repelParts);
    expect(repelAvg).toBeGreaterThan(baseAvg);

    const attractLayer = { ...baseLayer, touchReact: 'attract' };
    const attractParts = evaluateParticles(attractLayer, W2, H2, 0, { touchX: 0.5, touchY: 0.5, touchAgeSec: 0 });
    const attractAvg = avgDist(attractParts);
    expect(attractAvg).toBeLessThan(baseAvg);
  });

  it('audio boosts speed when audio=true', () => {
    const layer = { emitter: 'rain', count: 8, seed: 11, audio: true };
    const quiet = evaluateParticles(layer, W, H, 2, { audioLevel: 0 });
    const loud = evaluateParticles(layer, W, H, 2, { audioLevel: 1 });
    expect(quiet.map(p => p.y)).not.toEqual(loud.map(p => p.y));
  });
});

describe('evaluateParticles — bounce vs wrap', () => {
  it('bounce keeps particles within [0, size] bounds', () => {
    const layer = { emitter: 'custom', count: 32, seed: 9, gx: 200, gy: 0, bounce: true, fade: false };
    const parts = evaluateParticles(layer, 100, 100, 5, {});
    for (const p of parts) {
      expect(p.x).toBeGreaterThanOrEqual(0);
      expect(p.x).toBeLessThanOrEqual(100);
      expect(p.y).toBeGreaterThanOrEqual(0);
      expect(p.y).toBeLessThanOrEqual(100);
    }
  });

  it('wrap mode allows particles outside [0, size] (with margin)', () => {
    const layer = { emitter: 'custom', count: 32, seed: 9, gx: 200, gy: 0, bounce: false, fade: false };
    const parts = evaluateParticles(layer, 100, 100, 5, {});
    // With wrap, particles can be at -10 to W+10
    const anyOutOfStrictBounds = parts.some(p => p.x < 0 || p.x > 100 || p.y < 0 || p.y > 100);
    expect(anyOutOfStrictBounds).toBe(true);
  });
});

describe('evaluateParticles — fade near edges', () => {
  it('fade=true reduces alpha near edges', () => {
    const layer = { emitter: 'stars', count: 64, seed: 13, fade: true };
    const parts = evaluateParticles(layer, 200, 200, 0, {});
    // Stars near the edge should have lower alpha than center stars
    const edgeParts = parts.filter(p => p.x < 10 || p.x > 190 || p.y < 10 || p.y > 190);
    const centerParts = parts.filter(p => p.x > 80 && p.x < 120 && p.y > 80 && p.y < 120);
    if (edgeParts.length > 0 && centerParts.length > 0) {
      const avgEdge = edgeParts.reduce((s, p) => s + p.alpha, 0) / edgeParts.length;
      const avgCenter = centerParts.reduce((s, p) => s + p.alpha, 0) / centerParts.length;
      expect(avgEdge).toBeLessThan(avgCenter);
    }
  });

  it('fade=false keeps full alpha everywhere', () => {
    const layer = { emitter: 'stars', count: 64, seed: 13, fade: false };
    const parts = evaluateParticles(layer, 200, 200, 0, {});
    // All alphas should be > 0 (no edge fade zeroing them out)
    expect(parts.every(p => p.alpha > 0)).toBe(true);
  });
});

// ---------------------------------------------------------------------------
// Particle System: parseParticleAttrs & normalization
// ---------------------------------------------------------------------------

describe('parseParticleAttrs', () => {
  it('parses all wire attributes with defaults', () => {
    const parsed = parseParticleAttrs({ emitter: 'rain' }, () => {});
    expect(parsed.emitter).toBe('rain');
    expect(parsed.count).toBe(48);
    expect(parsed.speed).toBe('1');
    expect(parsed.gx).toBe(0);
    expect(parsed.gy).toBe(0);
    expect(parsed.spread).toBe(360);
    expect(parsed.sizeMin).toBe(2);
    expect(parsed.sizeMax).toBe(6);
    expect(parsed.shape).toBe('circle');
    expect(parsed.turb).toBe(0.4);
    expect(parsed.gyro).toBe(true);
    expect(parsed.touchReact).toBe('repel');
    expect(parsed.audio).toBe(false);
    expect(parsed.bounce).toBe(false);
    expect(parsed.fade).toBe(true);
    expect(parsed.seed).toBe(1337);
    expect(parsed.blend).toBe('normal');
  });

  it('clamps out-of-range values', () => {
    const parsed = parseParticleAttrs({
      emitter: 'snow', count: 9999, gx: 9999, gy: -9999,
      spread: 999, sizeMin: 0, sizeMax: 999, turb: 99, seed: 42,
    }, () => {});
    expect(parsed.count).toBe(VWGT_MAX_PARTICLES);
    expect(parsed.gx).toBe(400);
    expect(parsed.gy).toBe(-400);
    expect(parsed.spread).toBe(360);
    expect(parsed.sizeMin).toBe(1);
    expect(parsed.sizeMax).toBe(48);
    expect(parsed.turb).toBe(4);
    expect(parsed.seed).toBe(42);
  });

  it('normalizes unknown emitter/shape/touch to defaults', () => {
    expect(normalizeParticleEmitter('nonexistent')).toBe('snow');
    expect(normalizeParticleShape('triangle')).toBe('circle');
    expect(normalizeParticleTouch('explode')).toBe('repel');
  });

  it('warns for custom emitter with zero gx/gy', () => {
    const warnings: string[] = [];
    parseParticleAttrs({ emitter: 'custom', gx: 0, gy: 0 }, (m) => warnings.push(m));
    expect(warnings.length).toBe(1);
    expect(warnings[0]).toContain('custom');
  });

  it('parses colors up to 6 entries', () => {
    const parsed = parseParticleAttrs({
      emitter: 'confetti',
      colors: '#FF0000,#00FF00,#0000FF,#FFFF00,#FF00FF,#00FFFF,#FFFFFF',
    }, () => {});
    expect(parsed.colors.length).toBeLessThanOrEqual(6);
  });
});

// ---------------------------------------------------------------------------
// Particle System: HTML compilation -> vwgt-2 -> decompile round-trip
// ---------------------------------------------------------------------------

describe('ParticleLayer HTML compilation', () => {
  it('compiles data-particles div into a particles layer', () => {
    const html = '<div data-particles="snow" data-count="32" data-shape="star" data-colors="#FFF,#ACC" data-seed="99" style="position:absolute;left:0;top:0;width:336px;height:168px;"></div>';
    const { doc } = compileHtmlToWidgetDoc(html, '', { w: 336, h: 168, name: 'P', id: 'p' });
    const find = (n: any): any => (n.type === 'particles' ? n : (n.children || []).map(find).find(Boolean));
    const layer = find(doc.root);
    expect(layer).toBeTruthy();
    expect(layer.type).toBe('particles');
    expect(layer.emitter).toBe('snow');
    expect(layer.count).toBe(32);
    expect(layer.shape).toBe('star');
    expect(layer.seed).toBe(99);
    expect(Array.isArray(layer.colors)).toBe(true);
  });

  it('enforces 2-particle-layer cap with warning', () => {
    const html = `
      <div data-particles="snow" style="position:absolute;left:0;top:0;width:100px;height:100px;"></div>
      <div data-particles="rain" style="position:absolute;left:0;top:0;width:100px;height:100px;"></div>
      <div data-particles="stars" style="position:absolute;left:0;top:0;width:100px;height:100px;"></div>
    `;
    const res = compileHtmlToWidgetDoc(html, '', { w: 336, h: 168, name: 'P', id: 'p' });
    const findAll = (n: any, acc: any[] = []): any[] => {
      if (n.type === 'particles') acc.push(n);
      (n.children || []).forEach((c: any) => findAll(c, acc));
      return acc;
    };
    const layers = findAll(res.doc.root);
    expect(layers.length).toBe(VWGT_MAX_PARTICLE_LAYERS);
    expect(res.warnings.some((w: string) => w.includes('particle layer cap'))).toBe(true);
  });

  it('validateImportedDoc rejects docs exceeding particle layer cap', () => {
    const mkLayer = (id: string) => ({
      id, type: 'particles', emitter: 'snow', count: 24,
      t: { anchor: 'tl', x: '0', y: '0', w: '100', h: '100' },
    });
    const doc = {
      format: 'vwgt', v: 2, id: 'test', name: 'Test', w: 336, h: 168,
      root: { id: 'root', type: 'overlap', t: { anchor: 'c', w: 'match', h: 'match' }, children: [
        mkLayer('p1'), mkLayer('p2'), mkLayer('p3'),
      ]},
      globals: [],
    };
    expect(() => validateImportedDoc(JSON.parse(JSON.stringify(doc)))).toThrow(/particle layer limit/);
  });

  it('validateImportedDoc normalizes particle layer fields', () => {
    const doc = {
      format: 'vwgt', v: 2, id: 'test', name: 'Test', w: 336, h: 168,
      root: { id: 'root', type: 'overlap', t: { anchor: 'c', w: 'match', h: 'match' }, children: [
        { id: 'p1', type: 'particles', emitter: 'INVALID', count: 9999, shape: 'bad', touch: 'bad', t: { anchor: 'tl', x: '0', y: '0', w: '100', h: '100' } },
      ]},
      globals: [],
    };
    const validated = validateImportedDoc(JSON.parse(JSON.stringify(doc)));
    const layer = validated.root.children[0];
    expect(layer.emitter).toBe('snow');
    expect(layer.count).toBe(VWGT_MAX_PARTICLES);
    expect(layer.shape).toBe('circle');
    expect(layer.touchReact).toBe('repel');
    expect(layer.touch).toBeUndefined(); // string touch is deleted, TouchAction objects preserved
  });

  it('decompileDocToHtml round-trips particle layers', () => {
    const html = '<div data-particles="embers" data-count="24" data-shape="circle" data-colors="#F59E0B,#EF4444" data-turbulence="0.8" data-seed="7" style="position:absolute;left:0;top:0;width:336px;height:168px;"></div>';
    const { doc } = compileHtmlToWidgetDoc(html, '', { w: 336, h: 168, name: 'P', id: 'p' });
    const back = decompileDocToHtml(doc);
    expect(back.html).toContain('data-particles="embers"');
    expect(back.html).toContain('data-count="24"');
    expect(back.html).toContain('data-turbulence="0.8"');
    expect(back.html).toContain('data-seed="7"');
    // Recompile the decompiled HTML
    const again = compileHtmlToWidgetDoc(back.html, back.css, { w: 336, h: 168, name: 'P', id: 'p' });
    const find = (n: any): any => (n.type === 'particles' ? n : (n.children || []).map(find).find(Boolean));
    const layer = find(again.doc.root);
    expect(layer.emitter).toBe('embers');
    expect(layer.count).toBe(24);
    expect(layer.seed).toBe(7);
  });

  it('P0-1: touchReact and touch (TouchAction) coexist on particle layers', () => {
    const html = '<div data-particles="snow" data-touch-react="attract" data-touch="emit_event:spark" style="position:absolute;left:0;top:0;width:336px;height:168px;"></div>';
    const { doc } = compileHtmlToWidgetDoc(html, '', { w: 336, h: 168, name: 'P', id: 'p' });
    const find = (n: any): any => (n.type === 'particles' ? n : (n.children || []).map(find).find(Boolean));
    const layer = find(doc.root);
    expect(layer).toBeTruthy();
    expect(layer.touchReact).toBe('attract');
    expect(layer.touch).toBeTruthy();
    expect(layer.touch.type).toBe('emit_event');
    expect(layer.touch.target).toBe('spark');

    // Survives validateImportedDoc
    const validated = validateImportedDoc(JSON.parse(JSON.stringify(doc)));
    const vLayer = find(validated.root);
    expect(vLayer.touchReact).toBe('attract');
    expect(vLayer.touch).toBeTruthy();
    expect(vLayer.touch.type).toBe('emit_event');

    // Survives decompileDocToHtml round-trip
    const back = decompileDocToHtml(validated);
    expect(back.html).toContain('data-touch-react="attract"');
    expect(back.html).toContain('data-touch="emit_event:spark"');

    // Recompile the decompiled HTML
    const again = compileHtmlToWidgetDoc(back.html, back.css, { w: 336, h: 168, name: 'P', id: 'p' });
    const aLayer = find(again.doc.root);
    expect(aLayer.touchReact).toBe('attract');
    expect(aLayer.touch?.type).toBe('emit_event');
    expect(aLayer.touch?.target).toBe('spark');
  });

  it('docHasLiveParticles detects particle layers', () => {
    expect(docHasLiveParticles({ type: 'particles', emitter: 'snow' })).toBe(true);
    expect(docHasLiveParticles({ type: 'text' })).toBe(false);
    expect(docHasLiveParticles({ type: 'overlap', children: [{ type: 'particles' }] })).toBe(true);
    expect(docHasLiveParticles({ type: 'overlap', children: [{ type: 'text' }] })).toBe(false);
  });
});

// ---------------------------------------------------------------------------
// Design Token System
// ---------------------------------------------------------------------------

describe('tok() helper', () => {
  it('returns var(--name) for simple names', () => {
    expect(tok('accent')).toBe('var(--accent)');
  });

  it('returns var(--name, fallback) with fallback', () => {
    expect(tok('accent', '#B8501A')).toBe('var(--accent, #B8501A)');
  });

  it('supports dot notation for grouped tokens', () => {
    expect(tok('colors.accent')).toBe('var(--tok-colors-accent)');
    expect(tok('spacing.md', '14px')).toBe('var(--tok-spacing-md, 14px)');
  });
});

describe('buildTokensCss', () => {
  it('emits :root CSS variables for all groups', () => {
    const css = buildTokensCss({
      colors: { accent: '#B8501A', surface: '#FCF9F2' },
      spacing: { sm: '8px', md: '14px' },
      radii: { card: '24px' },
    });
    expect(css).toContain(':root');
    expect(css).toContain('--tok-colors-accent: #B8501A');
    expect(css).toContain('--accent: var(--tok-colors-accent)');
    expect(css).toContain('--tok-spacing-sm: 8px');
    expect(css).toContain('--tok-radii-card: 24px');
  });

  it('resolves dark overrides via $if(si(dark)=1, ...)$', () => {
    const css = buildTokensCss({
      colors: { surface: '#FFFFFF' },
      dark: { surface: '#14171D' },
    });
    expect(css).toContain('$if(si(dark)=1, "#14171D", "#FFFFFF")$');
  });

  it('resolves dynamic="material-you" color tokens via $sc(accent, ...)$', () => {
    const css = buildTokensCss({
      colors: { accent: '#2563EB' },
      dynamic: 'material-you',
    });
    expect(css).toContain('$sc(accent, "#2563EB")$');
  });

  it('resolves dynamic="wallpaper" color tokens via $sc(wall_primary, ...)$', () => {
    const css = buildTokensCss({
      colors: { primary: '#3B82F6' },
      dynamic: 'wallpaper',
    });
    expect(css).toContain('$sc(wall_primary, "#3B82F6")$');
  });

  it('returns empty string when no tokens are provided', () => {
    expect(buildTokensCss({})).toBe('');
  });
});

describe('<Tokens> JSX compilation', () => {
  it('compiles <Tokens> and extracts CSS variables into the CSS output', () => {
    const res = compileJsxToHtml(`
      export default function W() {
        return <Widget>
          <Tokens colors={{ accent: '#B8501A', surface: '#FCF9F2' }} spacing={{ md: '14px' }} />
          <div style={{ color: tok('accent') }}>Hello</div>
        </Widget>;
      }
    `);
    expect(res.ok).toBe(true);
    expect(res.css).toContain('--tok-colors-accent: #B8501A');
    expect(res.css).toContain('--accent: var(--tok-colors-accent)');
    expect(res.css).toContain('--tok-spacing-md: 14px');
    // The <style> block should be extracted from HTML
    expect(res.html).not.toContain('data-alloy-tokens');
    // tok() should appear in the HTML output
    expect(res.html).toContain('var(--accent)');
  });

  it('compiles <Tokens> with dark overrides', () => {
    const res = compileJsxToHtml(`
      export default function W() {
        return <Widget>
          <Tokens colors={{ surface: '#FFFFFF' }} dark={{ surface: '#14171D' }} />
        </Widget>;
      }
    `);
    expect(res.ok).toBe(true);
    expect(res.css).toContain('$if(si(dark)=1, "#14171D", "#FFFFFF")$');
  });

  it('compiles <Tokens exposeGlobals> with data-global bindings', () => {
    const res = compileJsxToHtml(`
      export default function W() {
        return <Widget>
          <Tokens colors={{ accent: '#B8501A' }} exposeGlobals={true} />
        </Widget>;
      }
    `);
    expect(res.ok).toBe(true);
    expect(res.html).toContain('data-global="colors_accent"');
  });
});

// ---------------------------------------------------------------------------
// 26 Composable Built-in Components — compile cleanly
// ---------------------------------------------------------------------------

describe('26 built-in components compile through compileJsxToHtml -> compileHtmlToWidgetDoc', () => {
  const compile = (jsx: string) => {
    const res = compileSourceToWidgetDoc({
      mode: 'jsx', html: '', jsx, css: '', w: 336, h: 168, name: 'T', id: 't',
    } as any);
    return res;
  };

  const expectClean = (name: string, jsx: string) => {
    const res = compile(jsx);
    expect(res.ok, `${name}: ${res.jsxRes?.error || res.compileRes?.error || 'unknown error'}`).toBe(true);
    const errors = (res.jsxRes?.diagnostics || []).filter((d: any) => d.severity === 'error');
    expect(errors, `${name} has JSX errors: ${JSON.stringify(errors)}`).toHaveLength(0);
    expect(res.compileRes?.doc?.format).toBe('vwgt');
    expect(res.compileRes?.doc?.v).toBe(2);
  };

  it('1. AnalogClock', () => expectClean('AnalogClock', `
    export default function W() { return <Widget><AnalogClock size={100} accent="#B8501A" /></Widget>; }
  `));

  it('2. DigitalClock', () => expectClean('DigitalClock', `
    export default function W() { return <Widget><DigitalClock format="HH:mm" showSeconds showDate size={28} color="#14171D" /></Widget>; }
  `));

  it('3. FlipClock', () => expectClean('FlipClock', `
    export default function W() { return <Widget><FlipClock cardBg="#1E293B" textColor="#F8FAFC" radius={16} size={40} /></Widget>; }
  `));

  it('4. WorldClock', () => expectClean('WorldClock', `
    export default function W() { return <Widget><WorldClock cities={[{ code: 'NYC', label: 'New York' }, { code: 'LON', label: 'London' }]} cols={2} /></Widget>; }
  `));

  it('5. WeatherIcon', () => expectClean('WeatherIcon', `
    export default function W() { return <Widget><WeatherIcon size={48} color="#F59E0B" strokeWidth={2} /></Widget>; }
  `));

  it('6. WeatherForecast', () => expectClean('WeatherForecast', `
    export default function W() { return <Widget><WeatherForecast mode="daily" limit={5} /></Widget>; }
  `));

  it('7. Agenda', () => expectClean('Agenda', `
    export default function W() { return <Widget><Agenda limit={3} empty="No events" /></Widget>; }
  `));

  it('8. MediaPlayer', () => expectClean('MediaPlayer', `
    export default function W() { return <Widget><MediaPlayer showProgress showControls accent="#2563EB" /></Widget>; }
  `));

  it('9. AlbumArtwork', () => expectClean('AlbumArtwork', `
    export default function W() { return <Widget><AlbumArtwork size={64} radius={12} fallbackColor="#EFE7D9" /></Widget>; }
  `));

  it('10. AudioVisualizer', () => expectClean('AudioVisualizer', `
    export default function W() { return <Widget><AudioVisualizer kind="bars" bars={24} /></Widget>; }
  `));

  it('11. BatteryGauge', () => expectClean('BatteryGauge', `
    export default function W() { return <Widget><BatteryGauge size={80} showLabel showTicks /></Widget>; }
  `));

  it('12. ActivityRing', () => expectClean('ActivityRing', `
    export default function W() { return <Widget><ActivityRing values={['$hc(pct)$']} colors={['#F43F5E']} size={80} /></Widget>; }
  `));

  it('13. Countdown (date)', () => expectClean('Countdown', `
    export default function W() { return <Widget><Countdown date="2026-12-31T00:00:00" label="New Year" /></Widget>; }
  `));

  it('13b. Countdown (timer)', () => expectClean('Countdown', `
    export default function W() { return <Widget><Countdown id="focus" label="Focus" format="mm:ss" /></Widget>; }
  `));

  it('14. Stopwatch', () => expectClean('Stopwatch', `
    export default function W() { return <Widget><Stopwatch id="sw" size={32} showReset /></Widget>; }
  `));

  it('15. ProgressBar', () => expectClean('ProgressBar', `
    export default function W() { return <Widget><ProgressBar value="$bi(level)$" fill="#2563EB" thickness={8} /></Widget>; }
  `));

  it('16. CircularProgress', () => expectClean('CircularProgress', `
    export default function W() { return <Widget><CircularProgress value="$bi(level)$" size={64}><span>$bi(level)$%</span></CircularProgress></Widget>; }
  `));

  it('17. Carousel', () => expectClean('Carousel', `
    export default function W() {
      return <Widget><Carousel interval={3000} showIndicators>
        <div>Page 1</div><div>Page 2</div><div>Page 3</div>
      </Carousel></Widget>;
    }
  `));

  it('18. DynamicList', () => expectClean('DynamicList', `
    export default function W() { return <Widget><DynamicList from="weather.daily" limit={4} gap={8}><div>{'{{ item.day }}'}</div></DynamicList></Widget>; }
  `));

  it('19. GlassPanel', () => expectClean('GlassPanel', `
    export default function W() { return <Widget><GlassPanel blur={20} radius={24} tint="rgba(255,255,255,0.1)"><span>Content</span></GlassPanel></Widget>; }
  `));

  it('20. Particles', () => expectClean('Particles', `
    export default function W() { return <Widget><Particles emitter="snow" count={32} shape="circle" colors={['#FFFFFF']} /></Widget>; }
  `));

  it('20b. ParticleLayer', () => expectClean('ParticleLayer', `
    export default function W() { return <Widget><ParticleLayer emitter="stars" count={64} shape="star" gyro touch="repel" seed={42} /></Widget>; }
  `));

  it('21. ShaderLayer', () => expectClean('ShaderLayer', `
    export default function W() { return <Widget><ShaderLayer kind="nebula" speed={1.5} intensity={0.8} /></Widget>; }
  `));

  it('22. SceneController', () => expectClean('SceneController', `
    export default function W() {
      return <Widget><SceneController mode="ripple" vars={{ mode: 'idle' }} flows={[{ id: 'f1', on: '$bi(charging)$', do: 'set_scene_var:mode:charging' }]}>
        <div>Scene content</div>
      </SceneController></Widget>;
    }
  `));
});

// ---------------------------------------------------------------------------
// End-to-end showcase composition
// ---------------------------------------------------------------------------

describe('End-to-end showcase composition', () => {
  it('compiles a complex widget combining Tokens, State, GlassPanel, ShaderLayer, ParticleLayer, ActivityRing, BatteryGauge, DigitalClock, MediaPlayer, SceneController', () => {
    const jsx = `
      export default function Showcase() {
        return (
          <Widget className="relative w-full h-full">
            <Tokens
              colors={{ accent: '#B8501A', surface: '#FCF9F2', ink: '#1D1814' }}
              spacing={{ sm: '8px', md: '14px' }}
              radii={{ card: '24px' }}
              dark={{ surface: '#14171D', ink: '#F8FAFC' }}
            />
            <State name="mode" default="idle" type="text" scope="scene" />
            <SceneController mode="ripple" color="#B8501A" duration={600} />
            <ShaderLayer kind="nebula" speed={0.8} intensity={0.6} />
            <ParticleLayer emitter="stars" count={48} shape="star" colors={['#FFFFFF', '#FDE68A']} gyro touch="repel" seed={2024} />
            <GlassPanel blur={18} radius={24} tint="rgba(255,255,255,0.08)" className="absolute inset-0 flex flex-col items-center justify-center gap-3 p-4">
              <DigitalClock format="HH:mm" showDate size={36} color="var(--ink)" />
              <div className="flex items-center gap-4">
                <ActivityRing values={['$hc(pct)$']} colors={['#F43F5E']} size={56} thickness={6} />
                <BatteryGauge size={56} showLabel />
              </div>
              <MediaPlayer showProgress showControls accent="var(--accent)" />
            </GlassPanel>
          </Widget>
        );
      }
    `;
    const res = compileSourceToWidgetDoc({
      mode: 'jsx', html: '', jsx, css: '', w: 336, h: 168, name: 'Showcase', id: 'showcase',
    } as any);
    expect(res.ok).toBe(true);
    const errors = (res.jsxRes?.diagnostics || []).filter((d: any) => d.severity === 'error');
    expect(errors).toHaveLength(0);
    expect(res.compileRes?.doc?.format).toBe('vwgt');
    expect(res.compileRes?.doc?.v).toBe(2);
    // CSS should contain the token variables
    expect(res.compiledCss).toContain('--tok-colors-accent');
    // HTML should contain particle and shader layers
    expect(res.compiledHtml).toContain('data-particles="stars"');
    expect(res.compiledHtml).toContain('data-shader="nebula"');
    // Doc should have particle and shader layers
    const doc = res.compileRes.doc;
    const findAll = (n: any, type: string, acc: any[] = []): any[] => {
      if (n.type === type) acc.push(n);
      (n.children || []).forEach((c: any) => findAll(c, type, acc));
      return acc;
    };
    expect(findAll(doc.root, 'particles').length).toBeGreaterThanOrEqual(1);
    expect(findAll(doc.root, 'shader').length).toBeGreaterThanOrEqual(1);
    // Validate the doc passes import validation
    expect(() => validateImportedDoc(JSON.parse(JSON.stringify(doc)))).not.toThrow();
  });

  it('ParticleLayer preserves both touchReact and tap action touch simultaneously', () => {
    const jsx = `
      export default function DualTouch() {
        return (
          <Widget>
            <ParticleLayer emitter="stars" count={40} touchReact="attract" touch={emit('spark')} />
          </Widget>
        );
      }
    `;
    const res = compileSourceToWidgetDoc({
      mode: 'jsx', html: '', jsx, css: '', w: 336, h: 168, name: 'DualTouch', id: 'dual',
    } as any);
    expect(res.ok).toBe(true);
    expect(res.compiledHtml).toContain('data-touch-react="attract"');
    expect(res.compiledHtml).toContain('data-touch="emit_event:spark"');
    const ptc = (res.compileRes.doc.root.children || []).find((c: any) => c.type === 'particles');
    expect(ptc).toBeTruthy();
    expect(ptc.touchReact).toBe('attract');
    expect(ptc.touch).toEqual({ type: 'emit_event', target: 'spark', arg: '' });
  });

  it('validates and decompiles shared docs/golden-parity.json canonicalExpansionWidget (Waves 1-4 cross-codec parity)', async () => {
    const golden: any = (await import('../../../docs/golden-parity.json')).default;
    const fixture = golden.canonicalExpansionWidget;
    expect(fixture).toBeTruthy();
    const validated = validateImportedDoc(JSON.parse(JSON.stringify(fixture)));
    const ptc = validated.root.children.find((c: any) => c.id === 'ptc_stars');
    expect(ptc.touchReact).toBe('attract');
    expect(ptc.touch.type).toBe('emit_event');
    expect(ptc.touch.if).toBe('bi(level)>20');
    const rings = validated.root.children.find((c: any) => c.id === 'pr_rings');
    expect(Array.isArray(rings.vals)).toBe(true);
    expect(rings.vals).toEqual(['$hc(pct)$', '$bi(level)$']);
    expect(rings.t.anims[0].ease).toBe('cubic');
    expect(rings.t.anims[0].rep).toBe(3);
    expect(rings.t.anims[0].alt).toBe(true);
    const htmlOut = decompileDocToHtml(validated);
    expect(htmlOut.html).toContain('data-touch-react="attract"');
    expect(htmlOut.html).toContain('data-fps="45"');
  });
});

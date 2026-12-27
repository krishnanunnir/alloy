// @vitest-environment happy-dom
// Wave 2C: Web Engine Graphics, Shaders & Typography Parity tests.
// Verifies the 12 built-in shaders, multi-layer fills, gradient borders, glow, boolean path ops,
// trim, extra blend modes, transform origin & static 3D, variable font axes, multiple text shadows,
// textImg, pathD/pathOff, wordSp, minSp/maxSp, BBCode [bg=]/[icon=], round-trip preservation,
// and JSX shorthand props compilation.
import { describe, expect, it, beforeAll } from 'vitest';
import {
  BUILTIN_SHADER_NAMES,
  SHADER_GLSL_BODIES,
  isKnownShaderName,
  normalizeShaderName,
  parseShaderAttrs,
  splitShaderColors,
  compileHtmlToWidgetDoc,
  decompileDocToHtml,
  validateImportedDoc,
  parseBbCode,
  mapBlendMode,
  parseSceneConfig,
} from '../core.js';
import { compileJsxToHtml } from '../jsx-compiler.ts';

// happy-dom has no layout (every rect is 0x0), so shape layers are never created.
// Patch getBoundingClientRect to parse inline style width/height so layout-dependent
// compilation paths (shape layers, clip-path) can be tested.
beforeAll(() => {
  const proto = (globalThis as any).HTMLElement?.prototype;
  if (!proto) return;
  const original = proto.getBoundingClientRect;
  proto.getBoundingClientRect = function () {
    const style = (this as any).style;
    let w = 0, h = 0, left = 0, top = 0;
    if (style) {
      w = parseFloat(style.width) || 0;
      h = parseFloat(style.height) || 0;
      left = parseFloat(style.left) || 0;
      top = parseFloat(style.top) || 0;
    }
    // Also check data-w/data-h attributes used by some primitives
    const dw = parseFloat((this as any).getAttribute?.('data-w') || '') || 0;
    const dh = parseFloat((this as any).getAttribute?.('data-h') || '') || 0;
    if (dw > 0) w = dw;
    if (dh > 0) h = dh;
    // Default non-zero for elements with visual styles so shape compilation proceeds
    if (w === 0 && h === 0 && style && (style.background || style.backgroundColor || style.border || style.borderRadius)) {
      w = 50; h = 50;
    }
    return {
      x: left, y: top, left, top, width: w, height: h,
      right: left + w, bottom: top + h,
      toJSON: () => ({}),
    };
  };
});

// ---- Helpers ----

function compileRoot(body: string, css = '') {
  const res = compileHtmlToWidgetDoc(body, css, { w: 336, h: 168, name: 'T', id: 't' });
  return res.doc.root;
}

function flat(n: any, out: any[] = []): any[] {
  out.push(n);
  (n.children || []).forEach((c: any) => flat(c, out));
  return out;
}

function findLayer(root: any, pred: (l: any) => boolean): any {
  return flat(root).find(pred);
}

// ---- 1. Built-in Shaders (12 total) ----

describe('built-in shaders (12 total)', () => {
  const EXPECTED = [
    'aurora', 'liquid-metal', 'mesh-gradient', 'glass', 'grain', 'ripple',
    'starfield', 'nebula', 'plasma', 'dynamic-sky', 'rain-glass', 'chromatic',
  ];

  it('recognizes all 12 built-in shader names', () => {
    expect(BUILTIN_SHADER_NAMES.length).toBe(12);
    for (const name of EXPECTED) {
      expect(BUILTIN_SHADER_NAMES).toContain(name);
      expect(isKnownShaderName(name)).toBe(true);
    }
  });

  it('has GLSL bodies for all 12 shaders', () => {
    for (const name of EXPECTED) {
      expect(SHADER_GLSL_BODIES[name]).toBeTruthy();
      expect(SHADER_GLSL_BODIES[name]).toContain('shade(');
    }
  });

  it('normalizes shader names (underscores, spaces, case)', () => {
    expect(normalizeShaderName('Starfield')).toBe('starfield');
    expect(normalizeShaderName('dynamic_sky')).toBe('dynamic-sky');
    expect(normalizeShaderName('Rain Glass')).toBe('rain-glass');
    expect(isKnownShaderName('STARFIELD')).toBe(true);
    expect(isKnownShaderName('unknown-shader')).toBe(false);
  });

  it('parseShaderAttrs returns default colors for new shaders', () => {
    const attrs = parseShaderAttrs({ shader: 'starfield', colors: '', speed: '1', intensity: '1', scale: '1' });
    expect(attrs).not.toBeNull();
    expect(attrs!.shader).toBe('starfield');
  });

  it('parseShaderAttrs rejects unknown shaders', () => {
    const attrs = parseShaderAttrs({ shader: 'nonexistent', colors: '', speed: '1', intensity: '1', scale: '1' });
    expect(attrs).toBeNull();
  });

  it('parseShaderAttrs parses custom colors for new shaders', () => {
    const attrs = parseShaderAttrs({
      shader: 'nebula',
      colors: '#FF0000, #00FF00, #0000FF, #FFFFFF',
      speed: '2',
      intensity: '1.5',
      scale: '0.5',
    });
    expect(attrs).not.toBeNull();
    expect(attrs!.colors.length).toBe(4);
    expect(attrs!.speed).toBe('2');
    expect(attrs!.intensity).toBe('1.5');
    expect(attrs!.scale).toBe('0.5');
  });

  it('splitShaderColors handles formula-containing colors', () => {
    const colors = splitShaderColors('$if(bi(level)<20, "#EF4444", "#38BDF8")$, #818CF8');
    expect(colors.length).toBeGreaterThanOrEqual(2);
  });

  it('compiles data-shader with new shader names', () => {
    const root = compileRoot('<div data-shader="starfield" style="width:100px;height:100px;"></div>');
    const shader = findLayer(root, (l) => l.type === 'shader');
    expect(shader).toBeTruthy();
    expect(shader.shader).toBe('starfield');
  });

  it('compiles all 6 new shaders via data-shader', () => {
    for (const name of ['starfield', 'nebula', 'plasma', 'dynamic-sky', 'rain-glass', 'chromatic']) {
      const root = compileRoot(`<div data-shader="${name}" style="width:100px;height:100px;"></div>`);
      const shader = findLayer(root, (l) => l.type === 'shader');
      expect(shader, `shader ${name} should compile`).toBeTruthy();
      expect(shader.shader).toBe(name);
    }
  });
});

// ---- 2. Blend Modes ----

describe('extended blend modes', () => {
  it('mapBlendMode maps new wire kinds to canvas composite ops', () => {
    expect(mapBlendMode('add')).toBe('lighter');
    expect(mapBlendMode('xor')).toBe('xor');
    expect(mapBlendMode('src_in')).toBe('source-in');
    expect(mapBlendMode('src_atop')).toBe('source-atop');
    expect(mapBlendMode('difference')).toBe('difference');
    expect(mapBlendMode('exclusion')).toBe('exclusion');
    expect(mapBlendMode('multiply')).toBe('multiply');
    expect(mapBlendMode('normal')).toBe('source-over');
    expect(mapBlendMode('unknown')).toBe('source-over');
  });

  it('compiles data-blend with new blend modes', () => {
    const root = compileRoot('<div data-blend="add" style="width:50px;height:50px;background:#FF0000;"></div>');
    const shape = findLayer(root, (l) => l.type === 'shape');
    expect(shape?.blend).toBe('add');
  });
});

// ---- 3. Multi-layer fills & gradient borders ----

describe('multi-layer fills and gradient borders', () => {
  it('compiles data-border-gradient into stroke.fill', () => {
    const root = compileRoot(
      '<div data-shape="round_rect" data-border-gradient="linear-gradient(90deg, #FF0000, #0000FF)" style="width:100px;height:100px;border:2px solid #000;border-radius:8px;"></div>',
    );
    const shape = findLayer(root, (l) => l.type === 'shape');
    expect(shape).toBeTruthy();
    expect(shape.stroke).toBeTruthy();
    expect(shape.stroke.fill).toBeTruthy();
    expect(shape.stroke.fill.mode).toBe('linear');
  });

  it('compiles data-inner-ratio on shape layers', () => {
    const root = compileRoot(
      '<div data-shape="star" data-inner-ratio="0.3" style="width:80px;height:80px;background:#FFD700;"></div>',
    );
    const shape = findLayer(root, (l) => l.type === 'shape');
    expect(shape?.innerRatio).toBe(0.3);
  });

  it('compiles data-exp for superellipse squircles', () => {
    const root = compileRoot(
      '<div data-shape="round_rect" data-exp="5" style="width:100px;height:100px;background:#2563EB;border-radius:16px;"></div>',
    );
    const shape = findLayer(root, (l) => l.type === 'shape');
    expect(shape?.exp).toBe(5);
  });

  it('compiles data-glow and data-glow-color on shape layers', () => {
    const root = compileRoot(
      '<div data-shape="round_rect" data-glow="12" data-glow-color="#38BDF8" style="width:100px;height:100px;background:#1E293B;border-radius:12px;"></div>',
    );
    const shape = findLayer(root, (l) => l.type === 'shape');
    expect(shape?.glowR).toBe(12);
    expect(shape?.glowC).toBe('#38BDF8');
  });

  it('clamps data-exp to 2..12 range', () => {
    const root = compileRoot(
      '<div data-shape="round_rect" data-exp="99" style="width:100px;height:100px;background:#000;"></div>',
    );
    const shape = findLayer(root, (l) => l.type === 'shape');
    expect(shape?.exp).toBe(12);
  });

  it('clamps data-inner-ratio to 0..1 range', () => {
    const root = compileRoot(
      '<div data-shape="star" data-inner-ratio="1.5" style="width:80px;height:80px;background:#000;"></div>',
    );
    const shape = findLayer(root, (l) => l.type === 'shape');
    expect(shape?.innerRatio).toBe(1);
  });
});

// ---- 4. Path layer: boolean ops, trim, glow ----

describe('path layer boolean ops, trim, and glow', () => {
  const SVG = '<svg data-boolean-op="union" data-boolean-paths="M0 0 L10 0 L10 10 Z||M5 5 L15 5 L15 15 Z" data-trim-start="0.1" data-trim-end="0.9" data-glow="8" data-glow-color="#FF00FF" style="width:48px;height:48px;" viewBox="0 0 24 24"><path d="M2 2 L22 2 L22 22 Z" fill="#2563EB"/></svg>';

  it('compiles data-boolean-op and data-boolean-paths on SVG', () => {
    const root = compileRoot(SVG);
    const path = findLayer(root, (l) => l.type === 'path');
    expect(path).toBeTruthy();
    expect(path.boolOp).toBe('union');
    expect(Array.isArray(path.boolPaths)).toBe(true);
    expect(path.boolPaths.length).toBe(2);
  });

  it('compiles data-trim-start and data-trim-end on SVG (raw strings)', () => {
    const root = compileRoot(SVG);
    const path = findLayer(root, (l) => l.type === 'path');
    expect(path?.trimStart).toBe('0.1');
    expect(path?.trimEnd).toBe('0.9');
  });

  it('compiles data-glow and data-glow-color on SVG paths', () => {
    const root = compileRoot(SVG);
    const path = findLayer(root, (l) => l.type === 'path');
    expect(path?.glowR).toBe(8);
    expect(path?.glowC).toBe('#FF00FF');
  });

  it('rejects invalid boolean-op values', () => {
    const root = compileRoot(
      '<svg data-boolean-op="invalid" style="width:48px;height:48px;" viewBox="0 0 24 24"><path d="M2 2 L22 2 L22 22 Z" fill="#2563EB"/></svg>',
    );
    const path = findLayer(root, (l) => l.type === 'path');
    expect(path?.boolOp).toBeUndefined();
  });
});

// ---- 5. Image layer: hue, color matrix, glow ----

describe('image layer hue, color matrix, and glow', () => {
  it('compiles data-hue on img elements', () => {
    const root = compileRoot(
      '<img data-src="data:image/png;base64,iVBORw0KGgo=" data-hue="90" style="width:64px;height:64px;" />',
    );
    const img = findLayer(root, (l) => l.type === 'image');
    expect(img?.hue).toBe(90);
  });

  it('compiles CSS filter hue-rotate on img elements', () => {
    const root = compileRoot(
      '<img data-src="data:image/png;base64,iVBORw0KGgo=" style="width:64px;height:64px;filter:hue-rotate(45deg);" />',
    );
    const img = findLayer(root, (l) => l.type === 'image');
    expect(img?.hue).toBe(45);
  });

  it('compiles data-color-matrix (20 floats) on img elements', () => {
    const cm = '1,0,0,0,0,0,1,0,0,0,0,0,1,0,0,0,0,0,1,0';
    const root = compileRoot(
      `<img data-src="data:image/png;base64,iVBORw0KGgo=" data-color-matrix="${cm}" style="width:64px;height:64px;" />`,
    );
    const img = findLayer(root, (l) => l.type === 'image');
    expect(Array.isArray(img?.cm)).toBe(true);
    expect(img.cm.length).toBe(20);
  });

  it('rejects color-matrix with wrong float count', () => {
    const root = compileRoot(
      '<img data-src="data:image/png;base64,iVBORw0KGgo=" data-color-matrix="1,0,0" style="width:64px;height:64px;" />',
    );
    const img = findLayer(root, (l) => l.type === 'image');
    expect(img?.cm).toBeUndefined();
  });

  it('compiles data-glow and data-glow-color on img elements', () => {
    const root = compileRoot(
      '<img data-src="data:image/png;base64,iVBORw0KGgo=" data-glow="10" data-glow-color="#FF0000" style="width:64px;height:64px;" />',
    );
    const img = findLayer(root, (l) => l.type === 'image');
    expect(img?.glowR).toBe(10);
    expect(img?.glowC).toBe('#FF0000');
  });
});

// ---- 6. Text layer: axes, wordSp, shadows, textImg, pathD, minSp/maxSp ----

describe('text layer typography fields', () => {
  it('compiles data-font-axes into axes object', () => {
    const root = compileRoot(
      '<div data-font-axes="&quot;wdth&quot; 115, &quot;slnt&quot; -8" style="font-size:16px;">Hello</div>',
    );
    const text = findLayer(root, (l) => l.type === 'text');
    expect(text?.axes).toEqual({ wdth: 115, slnt: -8 });
  });

  it('compiles CSS font-variation-settings into axes', () => {
    const root = compileRoot(
      '<div style="font-size:16px;font-variation-settings:\'wght\' 700, \'wdth\' 125;">Hello</div>',
    );
    const text = findLayer(root, (l) => l.type === 'text');
    expect(text?.axes).toEqual({ wght: 700, wdth: 125 });
  });

  it('compiles data-word-spacing into wordSp', () => {
    const root = compileRoot(
      '<div data-word-spacing="4" style="font-size:16px;">Hello World</div>',
    );
    const text = findLayer(root, (l) => l.type === 'text');
    expect(text?.wordSp).toBe(4);
  });

  it('compiles CSS word-spacing into wordSp', () => {
    const root = compileRoot(
      '<div style="font-size:16px;word-spacing:6px;">Hello World</div>',
    );
    const text = findLayer(root, (l) => l.type === 'text');
    expect(text?.wordSp).toBe(6);
  });

  it('compiles multiple CSS text-shadow values into shadows array', () => {
    const root = compileRoot(
      '<div style="font-size:16px;text-shadow:0 1px 2px #000000, 0 2px 4px #FF0000, 0 3px 6px #00FF00;">Hello</div>',
    );
    const text = findLayer(root, (l) => l.type === 'text');
    expect(Array.isArray(text?.shadows)).toBe(true);
    expect(text.shadows.length).toBeGreaterThanOrEqual(2);
  });

  it('compiles data-text-image into textImg', () => {
    const root = compileRoot(
      '<div data-text-image="$mi(cover)$" style="font-size:16px;">Hello</div>',
    );
    const text = findLayer(root, (l) => l.type === 'text');
    expect(text?.textImg).toBe('$mi(cover)$');
  });

  it('compiles data-text-path and data-text-path-offset', () => {
    const root = compileRoot(
      '<div data-text-path="M 10,80 Q 100,10 190,80" data-text-path-offset="10" style="font-size:16px;">Hello</div>',
    );
    const text = findLayer(root, (l) => l.type === 'text');
    expect(text?.pathD).toBe('M 10,80 Q 100,10 190,80');
    expect(text?.pathOff).toBe(10);
  });

  it('compiles data-min-size and data-max-size into minSp/maxSp', () => {
    const root = compileRoot(
      '<div data-min-size="10" data-max-size="24" style="font-size:16px;">$df("HH:mm")$</div>',
    );
    const text = findLayer(root, (l) => l.type === 'text');
    expect(text?.minSp).toBe(10);
    expect(text?.maxSp).toBe(24);
  });
});

// ---- 7. BBCode [bg=] and [icon=] ----

describe('BBCode [bg=] and [icon=] parsing', () => {
  it('parseBbCode handles [bg=#...] tags', () => {
    const runs = parseBbCode('[bg=#FF0000]Hello[/bg] World');
    expect(runs.length).toBe(2);
    expect(runs[0].bg).toBe('#FF0000');
    expect(runs[0].text).toBe('Hello');
    expect(runs[1].bg).toBeNull();
    expect(runs[1].text).toBe(' World');
  });

  it('parseBbCode handles [icon=name] tags', () => {
    const runs = parseBbCode('[icon=sun]Hello');
    expect(runs.length).toBe(2);
    expect(runs[0].icon).toBe('sun');
    expect(runs[0].text).toBe('');
    expect(runs[1].text).toBe('Hello');
  });

  it('parseBbCode handles [icon=name:color] tags', () => {
    const runs = parseBbCode('[icon=sun:#FF0000]Hi');
    const iconRun = runs.find((r) => r.icon);
    expect(iconRun?.icon).toBe('sun:#FF0000');
  });

  it('parseBbCode still handles existing tags (b, i, c=, size=)', () => {
    const runs = parseBbCode('[b]Bold[/b] [c=#FF0000]Red[/c] [size=1.5]Big[/size]');
    expect(runs.some((r) => r.bold)).toBe(true);
    expect(runs.some((r) => r.color === '#FF0000')).toBe(true);
    expect(runs.some((r) => r.scale === 1.5)).toBe(true);
  });

  it('compiles BBCode [bg=] in text content', () => {
    const root = compileRoot('<div style="font-size:16px;">[bg=#FFFF00]Highlight[/bg]</div>');
    const text = findLayer(root, (l) => l.type === 'text');
    expect(text?.text).toContain('[bg=#FFFF00]');
  });
});

// ---- 8. Transform: origin & static 3D ----

describe('transform origin and static 3D rotation', () => {
  it('compiles CSS transform-origin into ox/oy', () => {
    const root = compileRoot(
      '<div style="width:100px;height:100px;background:#000;transform-origin:0% 0%;transform:rotate(15deg);"></div>',
    );
    const shape = findLayer(root, (l) => l.type === 'shape');
    expect(shape?.t?.ox).toBe(0);
    expect(shape?.t?.oy).toBe(0);
  });

  it('compiles CSS transform-origin percentages into ox/oy', () => {
    const root = compileRoot(
      '<div style="width:100px;height:100px;background:#000;transform-origin:25% 75%;transform:rotate(15deg);"></div>',
    );
    const shape = findLayer(root, (l) => l.type === 'shape');
    expect(shape?.t?.ox).toBe(0.25);
    expect(shape?.t?.oy).toBe(0.75);
  });

  it('compiles static CSS rotateX into rx', () => {
    const root = compileRoot(
      '<div style="width:100px;height:100px;background:#000;transform:rotateX(30deg);"></div>',
    );
    const shape = findLayer(root, (l) => l.type === 'shape');
    expect(shape?.t?.rx).toBe('30');
  });

  it('compiles static CSS rotateY into ry', () => {
    const root = compileRoot(
      '<div style="width:100px;height:100px;background:#000;transform:rotateY(-45deg);"></div>',
    );
    const shape = findLayer(root, (l) => l.type === 'shape');
    expect(shape?.t?.ry).toBe('-45');
  });

  it('compiles CSS perspective with rotateX into persp', () => {
    const root = compileRoot(
      '<div style="width:100px;height:100px;background:#000;transform:perspective(800px) rotateX(20deg);"></div>',
    );
    const shape = findLayer(root, (l) => l.type === 'shape');
    expect(shape?.t?.rx).toBe('20');
    expect(shape?.t?.persp).toBe(800);
  });

  it('defaults persp to 600 when not specified', () => {
    const root = compileRoot(
      '<div style="width:100px;height:100px;background:#000;transform:rotateX(20deg);"></div>',
    );
    const shape = findLayer(root, (l) => l.type === 'shape');
    expect(shape?.t?.persp).toBeUndefined(); // Only emitted when != 600
  });
});

// ---- 9. SceneConfig: fps & battery ----

describe('SceneConfig fps and battery mode', () => {
  it('parseSceneConfig handles fps clamping (10..60)', () => {
    const sc = parseSceneConfig({ ripple: true, fps: 120 });
    expect(sc?.fps).toBe(60);
    const sc2 = parseSceneConfig({ ripple: true, fps: 5 });
    expect(sc2?.fps).toBe(10);
    const sc3 = parseSceneConfig({ ripple: true, fps: 30 });
    expect(sc3?.fps).toBeUndefined(); // 30 is default, not emitted
  });

  it('parseSceneConfig handles battery mode', () => {
    const sc = parseSceneConfig({ ripple: true, battery: 'eco' });
    expect(sc?.battery).toBe('eco');
    const sc2 = parseSceneConfig({ ripple: true, battery: 'invalid' });
    expect(sc2?.battery).toBeUndefined();
  });

  it('parseSceneConfig returns config with only fps (no ripple)', () => {
    const sc = parseSceneConfig({ ripple: false, fps: 60 });
    expect(sc).toBeTruthy();
    expect(sc?.fps).toBe(60);
    expect(sc?.ripple).toBeUndefined();
  });

  it('compiles meta alloy-fps and alloy-battery-mode tags', () => {
    const html = '<meta name="alloy-fps" content="60"><meta name="alloy-battery-mode" content="eco"><div style="width:50px;height:50px;">Hi</div>';
    const res = compileHtmlToWidgetDoc(html, '', { w: 336, h: 168 });
    expect(res.doc.scene).toBeTruthy();
    expect(res.doc.scene?.fps).toBe(60);
    expect(res.doc.scene?.battery).toBe('eco');
  });

  it('compiles data-fps and data-battery-mode on scene elements', () => {
    const root = compileRoot(
      '<div data-scene="ripple" data-fps="48" data-battery-mode="full" style="width:50px;height:50px;"></div>',
    );
    // Scene config is on the doc, not the root; recompile to check
    const res = compileHtmlToWidgetDoc(
      '<div data-scene="ripple" data-fps="48" data-battery-mode="full" style="width:50px;height:50px;"></div>',
      '',
      { w: 336, h: 168 },
    );
    expect(res.doc.scene?.fps).toBe(48);
    expect(res.doc.scene?.battery).toBe('full');
  });
});

// ---- 10. Textures ----

describe('procedural canvas textures (9 total)', () => {
  const TEXTURES = ['grain', 'dots', 'grid', 'hatch', 'waves', 'crosshatch', 'checker', 'scanlines', 'noise-color'];

  it('compiles all 9 texture kinds via data-texture', () => {
    for (const tex of TEXTURES) {
      const root = compileRoot(
        `<div data-texture="${tex}" style="width:100px;height:100px;background:#2563EB;"></div>`,
      );
      const shape = findLayer(root, (l) => l.type === 'shape');
      expect(shape?.fill?.texture, `texture ${tex} should compile`).toBe(tex);
    }
  });

  it('rejects unknown texture kinds', () => {
    const root = compileRoot(
      '<div data-texture="unknown-tex" style="width:100px;height:100px;background:#2563EB;"></div>',
    );
    const shape = findLayer(root, (l) => l.type === 'shape');
    expect(shape?.fill?.texture).toBeUndefined();
  });
});

// ---- 11. Round-trip preservation ----

describe('decompile -> recompile round-trip preservation', () => {
  it('preserves shape glowR/glowC/innerRatio/exp through decompile', () => {
    const doc = compileHtmlToWidgetDoc(
      '<div data-shape="star" data-inner-ratio="0.3" data-exp="5" data-glow="10" data-glow-color="#FF0000" style="width:80px;height:80px;background:#FFD700;"></div>',
      '',
      { w: 336, h: 168, name: 'RT', id: 'rt' },
    ).doc;
    const back = decompileDocToHtml(doc);
    expect(back.html).toContain('data-inner-ratio');
    expect(back.html).toContain('data-exp');
    expect(back.html).toContain('data-glow');
    expect(back.html).toContain('data-glow-color');
  });

  it('preserves text axes/wordSp/textImg/pathD/minSp/maxSp through decompile', () => {
    const doc = compileHtmlToWidgetDoc(
      '<div data-font-axes="&quot;wdth&quot; 115" data-word-spacing="4" data-text-image="$mi(cover)$" data-text-path="M 10,80 Q 100,10 190,80" data-text-path-offset="10" data-min-size="10" data-max-size="24" style="font-size:16px;">Hello</div>',
      '',
      { w: 336, h: 168, name: 'RT', id: 'rt' },
    ).doc;
    const back = decompileDocToHtml(doc);
    expect(back.html).toContain('data-font-axes');
    expect(back.html).toContain('data-word-spacing');
    expect(back.html).toContain('data-text-image');
    expect(back.html).toContain('data-text-path');
    expect(back.html).toContain('data-min-size');
    expect(back.html).toContain('data-max-size');
  });

  it('preserves image hue/cm/glow through decompile', () => {
    const doc = compileHtmlToWidgetDoc(
      '<img data-src="data:image/png;base64,iVBORw0KGgo=" data-hue="90" data-glow="8" data-glow-color="#00FF00" style="width:64px;height:64px;" />',
      '',
      { w: 336, h: 168, name: 'RT', id: 'rt' },
    ).doc;
    const back = decompileDocToHtml(doc);
    expect(back.html).toContain('data-hue');
    expect(back.html).toContain('data-glow');
    expect(back.html).toContain('data-glow-color');
  });

  it('preserves path boolOp/trim/glow through decompile', () => {
    const doc = compileHtmlToWidgetDoc(
      '<svg data-boolean-op="xor" data-trim-start="0.2" data-trim-end="0.8" data-glow="6" style="width:48px;height:48px;" viewBox="0 0 24 24"><path d="M2 2 L22 2 L22 22 Z" fill="#2563EB"/></svg>',
      '',
      { w: 336, h: 168, name: 'RT', id: 'rt' },
    ).doc;
    const back = decompileDocToHtml(doc);
    expect(back.html).toContain('data-boolean-op');
    expect(back.html).toContain('data-trim-start');
    expect(back.html).toContain('data-trim-end');
    expect(back.html).toContain('data-glow');
  });

  it('validateImportedDoc preserves new fields on layers', () => {
    const doc = compileHtmlToWidgetDoc(
      '<div data-shape="star" data-inner-ratio="0.3" data-glow="10" style="width:80px;height:80px;background:#FFD700;"></div>',
      '',
      { w: 336, h: 168, name: 'V', id: 'v' },
    ).doc;
    const validated = validateImportedDoc(JSON.parse(JSON.stringify(doc)));
    const shape = findLayer(validated.root, (l) => l.type === 'shape');
    expect(shape?.innerRatio).toBe(0.3);
    expect(shape?.glowR).toBe(10);
  });

  it('validateImportedDoc preserves scene fps/battery', () => {
    const doc = compileHtmlToWidgetDoc(
      '<meta name="alloy-fps" content="60"><meta name="alloy-battery-mode" content="eco"><div>Hi</div>',
      '',
      { w: 336, h: 168, name: 'V', id: 'v' },
    ).doc;
    const validated = validateImportedDoc(JSON.parse(JSON.stringify(doc)));
    expect(validated.scene?.fps).toBe(60);
    expect(validated.scene?.battery).toBe('eco');
  });
});

// ---- 12. JSX shorthand props ----

describe('JSX shorthand props compilation', () => {
  it('compiles glow/glowColor shorthand props', () => {
    const res = compileJsxToHtml(
      `export default function W() { return <Widget><div glow={12} glowColor="#38BDF8" style={{ width: 100, height: 100, background: '#000' }} /></Widget>; }`,
    );
    expect(res.ok).toBe(true);
    expect(res.html).toContain('data-glow="12"');
    expect(res.html).toContain('data-glow-color="#38BDF8"');
  });

  it('compiles borderGradient shorthand prop', () => {
    const res = compileJsxToHtml(
      `export default function W() { return <Widget><div borderGradient="linear-gradient(90deg, #FF0000, #0000FF)" style={{ width: 100, height: 100, border: '2px solid #000' }} /></Widget>; }`,
    );
    expect(res.ok).toBe(true);
    expect(res.html).toContain('data-border-gradient');
  });

  it('compiles innerRatio/exp shorthand props', () => {
    const res = compileJsxToHtml(
      `export default function W() { return <Widget><div innerRatio={0.3} exp={5} style={{ width: 80, height: 80, background: '#000' }} /></Widget>; }`,
    );
    expect(res.ok).toBe(true);
    expect(res.html).toContain('data-inner-ratio="0.3"');
    expect(res.html).toContain('data-exp="5"');
  });

  it('compiles boolOp/boolPaths/trimStart/trimEnd shorthand props', () => {
    const res = compileJsxToHtml(
      `export default function W() { return <Widget><svg boolOp="union" boolPaths="M0 0 L10 0 Z||M5 5 L15 5 Z" trimStart={0.1} trimEnd={0.9} style={{ width: 48, height: 48 }} viewBox="0 0 24 24"><path d="M2 2 L22 2 L22 22 Z" fill="#2563EB" /></svg></Widget>; }`,
    );
    expect(res.ok).toBe(true);
    expect(res.html).toContain('data-boolean-op="union"');
    expect(res.html).toContain('data-boolean-paths');
    expect(res.html).toContain('data-trim-start="0.1"');
    expect(res.html).toContain('data-trim-end="0.9"');
  });

  it('compiles hue/colorMatrix shorthand props', () => {
    const res = compileJsxToHtml(
      `export default function W() { return <Widget><img hue={90} colorMatrix="1,0,0,0,0,0,1,0,0,0,0,0,1,0,0,0,0,0,1,0" src="data:image/png;base64,iVBORw0KGgo=" style={{ width: 64, height: 64 }} /></Widget>; }`,
    );
    expect(res.ok).toBe(true);
    expect(res.html).toContain('data-hue="90"');
    expect(res.html).toContain('data-color-matrix');
  });

  it('compiles fontAxes/wordSpacing/textImage/textPath/textPathOffset/minSize/maxSize shorthand props', () => {
    const res = compileJsxToHtml(
      `export default function W() { return <Widget><div fontAxes="&quot;wdth&quot; 115" wordSpacing={4} textImage="$mi(cover)$" textPath="M 10,80 Q 100,10 190,80" textPathOffset={10} minSize={10} maxSize={24} style={{ fontSize: 16 }}>Hello</div></Widget>; }`,
    );
    expect(res.ok).toBe(true);
    expect(res.html).toContain('data-font-axes');
    expect(res.html).toContain('data-word-spacing="4"');
    expect(res.html).toContain('data-text-image');
    expect(res.html).toContain('data-text-path');
    expect(res.html).toContain('data-text-path-offset="10"');
    expect(res.html).toContain('data-min-size="10"');
    expect(res.html).toContain('data-max-size="24"');
  });

  it('compiles Scene with fps and batteryMode props', () => {
    const res = compileJsxToHtml(
      `export default function W() { return <Widget><Scene mode="ripple" fps={60} batteryMode="eco" /></Widget>; }`,
    );
    expect(res.ok).toBe(true);
    expect(res.html).toContain('data-fps="60"');
    expect(res.html).toContain('data-battery-mode="eco"');
  });

  it('end-to-end: JSX shorthand props compile through to widget doc layers', () => {
    const jsxRes = compileJsxToHtml(
      `export default function W() { return <Widget><div glow={12} glowColor="#38BDF8" innerRatio={0.5} style={{ width: 80, height: 80, background: '#FFD700' }}>Hi</div></Widget>; }`,
    );
    expect(jsxRes.ok).toBe(true);
    const doc = compileHtmlToWidgetDoc(jsxRes.html, jsxRes.css, { w: 336, h: 168 }).doc;
    const shape = findLayer(doc.root, (l) => l.type === 'shape');
    expect(shape?.glowR).toBe(12);
    expect(shape?.glowC).toBe('#38BDF8');
    expect(shape?.innerRatio).toBe(0.5);
  });
});

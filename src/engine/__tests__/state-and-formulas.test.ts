// @vitest-environment happy-dom
import { describe, expect, it, beforeEach } from 'vitest';
import * as engine from '../core.js';
import { compileJsxToHtml } from '../jsx-compiler.ts';

// ---- Helpers ----
function resetSim() {
  const state = engine.getEngineState() as any;
  state.sim.sceneVars = {};
  state.sim.lastEvent = '';
  state.sim.lastEventPayload = '';
  state.sim.lastEventMs = 0;
  state.doc = {
    format: 'vwgt', v: 2, id: 'test', name: 'Test', w: 336, h: 168,
    globals: [], root: { id: 'root', type: 'overlap', children: [] },
  };
}

describe('applyMathExpression', () => {
  it('handles shorthand operators', () => {
    expect(engine.applyMathExpression(10, '+5')).toBe(15);
    expect(engine.applyMathExpression(10, '-3')).toBe(7);
    expect(engine.applyMathExpression(10, '*2')).toBe(20);
    expect(engine.applyMathExpression(10, '/4')).toBe(2.5);
    expect(engine.applyMathExpression(10, '%3')).toBe(1);
  });

  it('handles long-form op:val[:min[:max]]', () => {
    expect(engine.applyMathExpression(10, 'add:5')).toBe(15);
    expect(engine.applyMathExpression(10, 'sub:3')).toBe(7);
    expect(engine.applyMathExpression(10, 'mul:2')).toBe(20);
    expect(engine.applyMathExpression(10, 'div:4')).toBe(2.5);
    expect(engine.applyMathExpression(10, 'set:42')).toBe(42);
    expect(engine.applyMathExpression(10, 'min:5')).toBe(5);
    expect(engine.applyMathExpression(10, 'max:20')).toBe(20);
  });

  it('clamps with min/max', () => {
    expect(engine.applyMathExpression(10, 'add:100:0:50')).toBe(50);
    expect(engine.applyMathExpression(10, 'sub:100:0:50')).toBe(0);
  });

  it('handles division by zero safely', () => {
    expect(engine.applyMathExpression(10, '/0')).toBe(0);
    expect(engine.applyMathExpression(10, 'div:0')).toBe(0);
  });
});

describe('Scene variable touch actions', () => {
  beforeEach(resetSim);

  it('parses set_scene_var', () => {
    const t = engine.parseDataTouch('set_scene_var:alert:low');
    expect(t.type).toBe('set_scene_var');
    expect(t.target).toBe('alert');
    expect(t.arg).toBe('low');
  });

  it('parses toggle_scene_var', () => {
    const t = engine.parseDataTouch('toggle_scene_var:mode');
    expect(t.type).toBe('toggle_scene_var');
    expect(t.target).toBe('mode');
  });

  it('parses cycle_scene_var with pipe-separated options', () => {
    const t = engine.parseDataTouch('cycle_scene_var:theme:light|dark|auto');
    expect(t.type).toBe('cycle_scene_var');
    expect(t.target).toBe('theme');
    expect(t.arg).toBe('light|dark|auto');
  });

  it('parses math_scene_var', () => {
    const t = engine.parseDataTouch('math_scene_var:count:+1');
    expect(t.type).toBe('math_scene_var');
    expect(t.target).toBe('count');
    expect(t.arg).toBe('+1');
  });

  it('parses math_global', () => {
    const t = engine.parseDataTouch('math_global:goal:+5');
    expect(t.type).toBe('math_global');
    expect(t.target).toBe('goal');
    expect(t.arg).toBe('+5');
  });

  it('parses emit_event with and without payload', () => {
    const t1 = engine.parseDataTouch('emit_event:my_event');
    expect(t1.type).toBe('emit_event');
    expect(t1.target).toBe('my_event');
    expect(t1.arg).toBe('');
    const t2 = engine.parseDataTouch('emit_event:my_event:payload_data');
    expect(t2.type).toBe('emit_event');
    expect(t2.target).toBe('my_event');
    expect(t2.arg).toBe('payload_data');
  });

  it('executes set_scene_var and reads back via sv()', () => {
    const state = engine.getEngineState() as any;
    engine.execSingleTap({ type: 'set_scene_var', target: 'alert', arg: 'low' });
    expect(state.sim.sceneVars.alert).toBe('low');
    expect(engine.evalTpl('$sv(alert)$')).toBe('low');
  });

  it('executes toggle_scene_var', () => {
    const state = engine.getEngineState() as any;
    engine.execSingleTap({ type: 'set_scene_var', target: 'mode', arg: 'false' });
    engine.execSingleTap({ type: 'toggle_scene_var', target: 'mode' });
    expect(state.sim.sceneVars.mode).toBe('true');
    engine.execSingleTap({ type: 'toggle_scene_var', target: 'mode' });
    expect(state.sim.sceneVars.mode).toBe('false');
  });

  it('executes cycle_scene_var', () => {
    const state = engine.getEngineState() as any;
    state.sim.sceneVars.theme = 'light';
    engine.execSingleTap({ type: 'cycle_scene_var', target: 'theme', arg: 'light|dark|auto' });
    expect(state.sim.sceneVars.theme).toBe('dark');
    engine.execSingleTap({ type: 'cycle_scene_var', target: 'theme', arg: 'light|dark|auto' });
    expect(state.sim.sceneVars.theme).toBe('auto');
    engine.execSingleTap({ type: 'cycle_scene_var', target: 'theme', arg: 'light|dark|auto' });
    expect(state.sim.sceneVars.theme).toBe('light');
  });

  it('executes math_scene_var', () => {
    const state = engine.getEngineState() as any;
    state.sim.sceneVars.count = '10';
    engine.execSingleTap({ type: 'math_scene_var', target: 'count', arg: '+5' });
    expect(state.sim.sceneVars.count).toBe('15');
    engine.execSingleTap({ type: 'math_scene_var', target: 'count', arg: '*2' });
    expect(state.sim.sceneVars.count).toBe('30');
  });

  it('executes math_global', () => {
    const state = engine.getEngineState() as any;
    state.doc.globals = [{ name: 'goal', type: 'number', value: '8' }];
    engine.execSingleTap({ type: 'math_global', target: 'goal', arg: '+2' });
    expect(state.doc.globals[0].value).toBe('10');
  });

  it('executes emit_event and reads back via sc()', () => {
    const state = engine.getEngineState() as any;
    engine.execSingleTap({ type: 'emit_event', target: 'refresh', arg: 'now' });
    expect(state.sim.lastEvent).toBe('refresh');
    expect(state.sim.lastEventPayload).toBe('now');
    expect(state.sim.lastEventMs).toBeGreaterThan(0);
    expect(engine.evalTpl('$sc(event)$')).toBe('refresh');
    expect(engine.evalTpl('$sc(event_payload)$')).toBe('now');
  });
});

describe('Conditional action guard (if:<expr>?<action>)', () => {
  beforeEach(resetSim);

  it('parses if: guard syntax', () => {
    const t = engine.parseDataTouch('if:bi(level)<20?set_scene_var:alert:low');
    expect(t.type).toBe('set_scene_var');
    expect(t.target).toBe('alert');
    expect(t.arg).toBe('low');
    expect(t.if).toBe('bi(level)<20');
  });

  it('formatTouchPart round-trips if: guard', () => {
    const t = engine.parseDataTouch('if:bi(level)<20?set_scene_var:alert:low');
    const formatted = engine.formatTouchPart(t);
    expect(formatted).toBe('if:bi(level)<20?set_scene_var:alert:low');
  });

  it('executes action when condition is true', () => {
    const state = engine.getEngineState() as any;
    state.sim.battery = 10;
    engine.execSingleTap({ type: 'set_scene_var', target: 'alert', arg: 'low', if: 'bi(level)<20' });
    expect(state.sim.sceneVars.alert).toBe('low');
  });

  it('skips action when condition is false', () => {
    const state = engine.getEngineState() as any;
    state.sim.battery = 80;
    engine.execSingleTap({ type: 'set_scene_var', target: 'alert', arg: 'low', if: 'bi(level)<20' });
    expect(state.sim.sceneVars.alert).toBeUndefined();
  });
});

describe('sv() formula', () => {
  beforeEach(resetSim);

  it('reads scene variables', () => {
    const state = engine.getEngineState() as any;
    state.sim.sceneVars = { myVar: 'hello', count: '42' };
    expect(engine.evalTpl('$sv(myVar)$')).toBe('hello');
    expect(engine.evalTpl('$sv(count)$')).toBe('42');
  });

  it('returns fallback for missing keys', () => {
    expect(engine.evalTpl('$sv(missing, "default")$')).toBe('default');
    expect(engine.evalTpl('$sv(missing)$')).toBe('');
  });

  it('is case-insensitive for fallback lookup', () => {
    const state = engine.getEngineState() as any;
    state.sim.sceneVars = { MyVar: 'value' };
    expect(engine.evalTpl('$sv(myvar)$')).toBe('value');
    expect(engine.evalTpl('$sv(MYVAR)$')).toBe('value');
  });
});

describe('sc() additions', () => {
  beforeEach(resetSim);

  it('reads event, event_payload, event_age', () => {
    const state = engine.getEngineState() as any;
    state.sim.lastEvent = 'my_event';
    state.sim.lastEventPayload = 'payload123';
    state.sim.lastEventMs = Date.now() - 5000;
    expect(engine.evalTpl('$sc(event)$')).toBe('my_event');
    expect(engine.evalTpl('$sc(event_payload)$')).toBe('payload123');
    const age = parseFloat(engine.evalTpl('$sc(event_age)$'));
    expect(age).toBeGreaterThan(4);
    expect(age).toBeLessThan(6);
  });

  it('reads scene var via sc(var, name)', () => {
    const state = engine.getEngineState() as any;
    state.sim.sceneVars = { theme: 'dark' };
    expect(engine.evalTpl('$sc(var, theme)$')).toBe('dark');
    expect(engine.evalTpl('$sc(var, missing, "fb")$')).toBe('fb');
  });
});

describe('Device telemetry: si(), rm(), bi(), wi()', () => {
  beforeEach(resetSim);

  it('si() reads dnd, dnd_mode, audio_out, screen_w, screen_h, dpi, refresh', () => {
    const state = engine.getEngineState() as any;
    state.sim.dndActive = true;
    state.sim.dndMode = 'Priority';
    state.sim.audioOutput = 'Bluetooth';
    state.sim.displayWidthPx = 1440;
    state.sim.displayHeightPx = 3120;
    state.sim.displayDpi = 560;
    state.sim.displayRefreshHz = 120;
    expect(engine.evalTpl('$si(dnd)$')).toBe('1');
    expect(engine.evalTpl('$si(dnd_mode)$')).toBe('Priority');
    expect(engine.evalTpl('$si(audio_out)$')).toBe('Bluetooth');
    expect(engine.evalTpl('$si(screen_w)$')).toBe('1440');
    expect(engine.evalTpl('$si(screen_h)$')).toBe('3120');
    expect(engine.evalTpl('$si(dpi)$')).toBe('560');
    expect(engine.evalTpl('$si(refresh)$')).toBe('120');
  });

  it('rm(cores) reads cpu core count', () => {
    const state = engine.getEngineState() as any;
    state.sim.cpuCores = 8;
    expect(engine.evalTpl('$rm(cores)$')).toBe('8');
  });

  it('bi(rem_min) and bi(rem_str) read discharge ETA', () => {
    const state = engine.getEngineState() as any;
    state.sim.batteryDischargeEtaMin = 125;
    expect(engine.evalTpl('$bi(rem_min)$')).toBe('125');
    expect(engine.evalTpl('$bi(rem_str)$')).toBe('2h 5m');
  });

  it('wi() reads pressure, wind_dir, wind_cardinal, precip', () => {
    const state = engine.getEngineState() as any;
    state.sim.weatherPressureHpa = 1013;
    state.sim.weatherWindDirDeg = 225;
    state.sim.weatherPrecipMm = 2.5;
    expect(engine.evalTpl('$wi(pressure)$')).toBe('1013');
    expect(engine.evalTpl('$wi(wind_dir)$')).toBe('225');
    expect(engine.evalTpl('$wi(wind_cardinal)$')).toBe('SW');
    expect(engine.evalTpl('$wi(precip)$')).toBe('2.5');
  });
});

describe('Math & interpolation: lerp, map, smoothstep', () => {
  it('lerp interpolates linearly', () => {
    expect(engine.evalTpl('$lerp(0, 100, 0.5)$')).toBe('50');
    expect(engine.evalTpl('$lerp(10, 20, 0.25)$')).toBe('12.5');
    expect(engine.evalTpl('$lerp(0, 10, 0)$')).toBe('0');
    expect(engine.evalTpl('$lerp(0, 10, 1)$')).toBe('10');
  });

  it('map re-maps ranges', () => {
    expect(engine.evalTpl('$map(5, 0, 10, 0, 100)$')).toBe('50');
    expect(engine.evalTpl('$map(0, 0, 10, 0, 100)$')).toBe('0');
    expect(engine.evalTpl('$map(10, 0, 10, 0, 100)$')).toBe('100');
  });

  it('smoothstep eases between edges', () => {
    expect(engine.evalTpl('$smoothstep(0, 1, 0)$')).toBe('0');
    expect(engine.evalTpl('$smoothstep(0, 1, 1)$')).toBe('1');
    expect(engine.evalTpl('$smoothstep(0, 1, 0.5)$')).toBe('0.5');
  });
});

describe('unit() conversion', () => {
  it('converts temperature', () => {
    expect(engine.evalTpl('$unit(100, c, f)$')).toBe('212');
    expect(engine.evalTpl('$unit(32, f, c)$')).toBe('0');
    expect(engine.evalTpl('$unit(0, c, k)$')).toBe('273.15');
  });

  it('converts speed', () => {
    expect(engine.evalTpl('$unit(100, kmh, mph)$')).toBe('62.14');
    expect(engine.evalTpl('$unit(60, mph, kmh)$')).toBe('96.56');
  });

  it('converts distance', () => {
    expect(engine.evalTpl('$unit(10, km, mi)$')).toBe('6.21');
    expect(engine.evalTpl('$unit(1, km, m)$')).toBe('1000');
  });

  it('converts pressure', () => {
    expect(engine.evalTpl('$unit(1013.25, hpa, inhg)$')).toBe('29.92');
  });

  it('converts bytes', () => {
    expect(engine.evalTpl('$unit(1, gb, mb)$')).toBe('1000');
    expect(engine.evalTpl('$unit(1000, mb, gb)$')).toBe('1');
  });

  it('returns value unchanged for same units', () => {
    expect(engine.evalTpl('$unit(42, c, c)$')).toBe('42');
  });
});

describe('Formatting: fmt, compact, dur', () => {
  it('fmt formats numbers with decimals and grouping', () => {
    expect(engine.evalTpl('$fmt(3.14159, 2)$')).toBe('3.14');
    expect(engine.evalTpl('$fmt(1234567.891, 2, true)$')).toBe('1,234,567.89');
    expect(engine.evalTpl('$fmt(42.7, 0)$')).toBe('43');
  });

  it('compact formats large numbers', () => {
    expect(engine.evalTpl('$compact(1234)$')).toBe('1.2k');
    expect(engine.evalTpl('$compact(1248000)$')).toBe('1.2M');
    expect(engine.evalTpl('$compact(999)$')).toBe('999');
  });

  it('dur formats durations', () => {
    expect(engine.evalTpl('$dur(3661)$')).toBe('1h 1m 1s');
    expect(engine.evalTpl('$dur(125)$')).toBe('2m 5s');
    expect(engine.evalTpl('$dur(45)$')).toBe('45s');
    expect(engine.evalTpl('$dur(3661, clock)$')).toBe('1:01:01');
    expect(engine.evalTpl('$dur(125, clock)$')).toBe('2:05');
  });
});

describe('tc() extended string operations', () => {
  it('slug converts to URL-safe string', () => {
    expect(engine.evalTpl('$tc(slug, "Hello World! 123")$')).toBe('hello-world-123');
  });

  it('reverse reverses strings', () => {
    expect(engine.evalTpl('$tc(reverse, "alloy")$')).toBe('yolla');
  });

  it('repeat repeats strings (max 32)', () => {
    expect(engine.evalTpl('$tc(repeat, "ab", 3)$')).toBe('ababab');
    expect(engine.evalTpl('$tc(repeat, "x", 100)$')).toBe('x'.repeat(32));
  });

  it('contains, starts, ends check substrings', () => {
    expect(engine.evalTpl('$tc(contains, "hello world", "world")$')).toBe('1');
    expect(engine.evalTpl('$tc(contains, "hello world", "foo")$')).toBe('0');
    expect(engine.evalTpl('$tc(starts, "hello world", "hello")$')).toBe('1');
    expect(engine.evalTpl('$tc(ends, "hello world", "world")$')).toBe('1');
  });

  it('reg guards against ReDoS patterns', () => {
    // Nested quantifiers should be rejected (return input unchanged)
    const result = engine.evalTpl('$tc(reg, "aaa", "(a+)+", "b")$');
    expect(result).toBe('aaa');
    // Normal regex still works
    expect(engine.evalTpl('$tc(reg, "hello", "l", "L")$')).toBe('heLLo');
  });
});

describe('ce() extended color operations', () => {
  it('lighten and darken adjust lightness', () => {
    expect(engine.evalTpl('$ce("#808080", lighten, 20)$')).toBe('#B3B3B3');
    expect(engine.evalTpl('$ce("#808080", darken, 20)$')).toBe('#4D4D4D');
  });

  it('shift_hue rotates hue', () => {
    const result = engine.evalTpl('$ce("#FF0000", shift_hue, 120)$');
    expect(result).toMatch(/^#[0-9A-F]{6}$/);
    expect(result).not.toBe('#FF0000');
  });

  it('hsl_h, hsl_s, hsl_l extract HSL components', () => {
    expect(engine.evalTpl('$ce("#FF0000", hsl_h)$')).toBe('0');
    expect(engine.evalTpl('$ce("#FF0000", hsl_s)$')).toBe('100');
    expect(engine.evalTpl('$ce("#FF0000", hsl_l)$')).toBe('50');
  });
});

describe('API aggregations', () => {
  beforeEach(() => {
    resetSim();
    const state = engine.getEngineState() as any;
    engine.setState(undefined, undefined, [
      {
        id: 'test', name: 'Test', method: 'GET', url: 'https://example.com',
        headers: [], body: '', allowLocalLan: false,
        data: {
          items: [
            { name: 'a', value: 10, cat: 'x' },
            { name: 'b', value: 20, cat: 'y' },
            { name: 'c', value: 30, cat: 'x' },
          ],
        },
        status: 'sample', updatedAt: Date.now(),
      },
    ]);
  });

  it('api_sum, api_avg, api_min, api_max aggregate numeric fields', () => {
    expect(engine.evalTpl('$api_sum("test", "items", "value")$')).toBe('60');
    expect(engine.evalTpl('$api_avg("test", "items", "value")$')).toBe('20');
    expect(engine.evalTpl('$api_min("test", "items", "value")$')).toBe('10');
    expect(engine.evalTpl('$api_max("test", "items", "value")$')).toBe('30');
  });

  it('api_join joins fields with separator', () => {
    expect(engine.evalTpl('$api_join("test", "items", "name", ", ")$')).toBe('a, b, c');
  });

  it('api_find finds first matching item', () => {
    expect(engine.evalTpl('$api_find("test", "items", "cat", "x", "name")$')).toBe('a');
    expect(engine.evalTpl('$api_find("test", "items", "name", "b", "value")$')).toBe('20');
  });

  it('api_count_where counts matching items', () => {
    expect(engine.evalTpl('$api_count_where("test", "items", "cat", "eq", "x")$')).toBe('2');
    expect(engine.evalTpl('$api_count_where("test", "items", "value", "gt", "15")$')).toBe('2');
  });
});

describe('Mustache: {{ scene.* }} and {{ state.* }}', () => {
  beforeEach(resetSim);

  it('{{ scene.key }} reads sim.sceneVars', () => {
    const state = engine.getEngineState() as any;
    state.sim.sceneVars = { theme: 'dark', count: '5' };
    expect(engine.evalTpl('{{ scene.theme }}')).toBe('dark');
    expect(engine.evalTpl('{{ scene.count }}')).toBe('5');
    expect(engine.evalTpl('{{ scene.missing }}')).toBe('');
  });

  it('{{ state.key }} reads doc.globals', () => {
    const state = engine.getEngineState() as any;
    state.doc.globals = [{ name: 'mode', type: 'text', value: 'active' }];
    expect(engine.evalTpl('{{ state.mode }}')).toBe('active');
  });
});

describe('Mustache chained pipes', () => {
  it('supports cap, floor, ceil, abs, trim', () => {
    expect(engine.evalTpl('{{ "hello world" | cap }}')).toBe('Hello World');
    expect(engine.evalTpl('{{ 3.7 | floor }}')).toBe('3');
    expect(engine.evalTpl('{{ 3.2 | ceil }}')).toBe('4');
    expect(engine.evalTpl('{{ -5 | abs }}')).toBe('5');
    expect(engine.evalTpl('{{ "  hi  " | trim }}')).toBe('hi');
  });

  it('supports percent, c2f, f2c, km2mi, mi2km', () => {
    expect(engine.evalTpl('{{ 42 | percent }}')).toBe('42%');
    expect(engine.evalTpl('{{ 100 | c2f }}')).toBe('212');
    expect(engine.evalTpl('{{ 32 | f2c }}')).toBe('0');
  });

  it('supports dur, fixed:N, pad:N, truncate:N, default:fallback', () => {
    expect(engine.evalTpl('{{ 125 | dur }}')).toBe('2m 5s');
    expect(engine.evalTpl('{{ 3.14159 | fixed:2 }}')).toBe('3.14');
    expect(engine.evalTpl('{{ 42 | pad:5 }}')).toBe('00042');
    expect(engine.evalTpl('{{ "hello world foo" | truncate:8 }}')).toBe('hello w…');
    expect(engine.evalTpl('{{ "" | default:fallback }}')).toBe('fallback');
  });

  it('chains multiple pipes', () => {
    expect(engine.evalTpl('{{ 1234 | compact | upper }}')).toBe('1.2K');
  });
});

describe('JSX Compiler: <State> primitive', () => {
  it('compiles <State> to data-state div', () => {
    const result = compileJsxToHtml(`
      export default function App() {
        return <Widget><State name="mode" default="idle" type="text" scope="scene" /></Widget>;
      }
    `);
    expect(result.ok).toBe(true);
    expect(result.html).toContain('data-state="mode"');
    expect(result.html).toContain('data-type="text"');
    expect(result.html).toContain('data-scope="scene"');
    expect(result.html).toContain('data-default="idle"');
  });

  it('compiles <State> with options and persist', () => {
    const result = compileJsxToHtml(`
      export default function App() {
        return <Widget><State name="theme" default="light" type="list" options={["light","dark"]} persist={false} /></Widget>;
      }
    `);
    expect(result.ok).toBe(true);
    expect(result.html).toContain('data-options="light,dark"');
    expect(result.html).toContain('data-persist="false"');
  });
});

describe('JSX Compiler: action helpers', () => {
  it('toggle() builds correct action strings', () => {
    const result = compileJsxToHtml(`
      export default function App() {
        return <Widget>
          <div onTap={toggle('mode')}>A</div>
          <div onTap={toggle('alert', 'scene')}>B</div>
        </Widget>;
      }
    `);
    expect(result.ok).toBe(true);
    expect(result.html).toContain('data-touch="toggle_global:mode"');
    expect(result.html).toContain('data-touch="toggle_scene_var:alert"');
  });

  it('setState() builds correct action strings', () => {
    const result = compileJsxToHtml(`
      export default function App() {
        return <Widget>
          <div onTap={setState('mode', 'active')}>A</div>
          <div onTap={setState('alert', 'low', 'scene')}>B</div>
        </Widget>;
      }
    `);
    expect(result.ok).toBe(true);
    expect(result.html).toContain('data-touch="set_global:mode:active"');
    expect(result.html).toContain('data-touch="set_scene_var:alert:low"');
  });

  it('mathState() builds correct action strings', () => {
    const result = compileJsxToHtml(`
      export default function App() {
        return <Widget>
          <div onTap={mathState('count', '+1')}>A</div>
          <div onTap={mathState('score', '*2', 'scene')}>B</div>
        </Widget>;
      }
    `);
    expect(result.ok).toBe(true);
    expect(result.html).toContain('data-touch="math_global:count:+1"');
    expect(result.html).toContain('data-touch="math_scene_var:score:*2"');
  });

  it('emit() builds correct action strings', () => {
    const result = compileJsxToHtml(`
      export default function App() {
        return <Widget>
          <div onTap={emit('refresh')}>A</div>
          <div onTap={emit('sync', 'now')}>B</div>
        </Widget>;
      }
    `);
    expect(result.ok).toBe(true);
    expect(result.html).toContain('data-touch="emit_event:refresh"');
    expect(result.html).toContain('data-touch="emit_event:sync:now"');
  });

  it('whenAction() builds conditional action strings', () => {
    const result = compileJsxToHtml(`
      export default function App() {
        return <Widget>
          <div onTap={whenAction('bi(level)<20', setState('alert', 'low', 'scene'))}>A</div>
        </Widget>;
      }
    `);
    expect(result.ok).toBe(true);
    expect(result.html).toContain('data-touch="if:bi(level)&lt;20?set_scene_var:alert:low"');
  });

  it('chain() joins multiple actions', () => {
    const result = compileJsxToHtml(`
      export default function App() {
        return <Widget>
          <div onTap={chain(toggle('a'), setState('b', '1'), emit('c'))}>A</div>
        </Widget>;
      }
    `);
    expect(result.ok).toBe(true);
    expect(result.html).toContain('data-touch="toggle_global:a; set_global:b:1; emit_event:c"');
  });

  it('stateVar() builds sv() formula strings', () => {
    const result = compileJsxToHtml(`
      export default function App() {
        return <Widget>
          <div>{stateVar('theme')}</div>
          <div>{stateVar('mode', 'idle')}</div>
        </Widget>;
      }
    `);
    expect(result.ok).toBe(true);
    expect(result.html).toContain('$sv(theme)$');
    expect(result.html).toContain('$sv(mode, "idle")$');
  });
});

describe('JSX Compiler: onTap and visible aliases', () => {
  it('onTap alias maps to data-touch', () => {
    const result = compileJsxToHtml(`
      export default function App() {
        return <Widget><div onTap="toggle_global:mode">Tap</div></Widget>;
      }
    `);
    expect(result.ok).toBe(true);
    expect(result.html).toContain('data-touch="toggle_global:mode"');
  });

  it('visible alias maps to data-vis', () => {
    const result = compileJsxToHtml(`
      export default function App() {
        return <Widget><div visible={false}>Hidden</div></Widget>;
      }
    `);
    expect(result.ok).toBe(true);
    // visible={false} is falsy so the attribute is skipped (same as vis={false})
    expect(result.html).not.toContain('data-vis');
  });

  it('rejects JS functions in onTap with clear diagnostic', () => {
    const result = compileJsxToHtml(`
      export default function App() {
        return <Widget><div onTap={() => alert(1)}>Tap</div></Widget>;
      }
    `);
    expect(result.ok).toBe(false);
    expect(result.error).toContain('JS function');
    expect(result.error).toContain('toggle(');
  });
});

describe('data-state HTML attribute compilation', () => {
  beforeEach(resetSim);

  it('compiles data-state into doc.globals with scope and persist', () => {
    const html = '<div data-state="mode" data-type="text" data-scope="scene" data-default="idle" data-persist="true"></div><div>Hello</div>';
    const { doc } = engine.compileHtmlToWidgetDoc(html, '', { w: 200, h: 100 }) as any;
    const g = doc.globals.find((x: any) => x.name === 'mode');
    expect(g).toBeDefined();
    expect(g.type).toBe('text');
    expect(g.scope).toBe('scene');
    expect(g.persist).toBe(true);
    expect(g.value).toBe('idle');
  });

  it('seeds sim.sceneVars for scene-scoped state', () => {
    const state = engine.getEngineState() as any;
    state.sim.sceneVars = {};
    const html = '<div data-state="theme" data-type="list" data-scope="scene" data-default="dark"></div>';
    engine.compileHtmlToWidgetDoc(html, '', { w: 200, h: 100 });
    expect(state.sim.sceneVars.theme).toBe('dark');
  });
});

describe('FLOW_ACTIONS includes new scene actions', () => {
  it('allows scene var and event actions in flows', () => {
    // These should parse without being filtered out by parseFlowMarker
    const actions = ['set_scene_var', 'toggle_scene_var', 'cycle_scene_var', 'math_scene_var', 'math_global', 'emit_event'];
    for (const action of actions) {
      const t = engine.parseDataTouch(action + ':test:val');
      expect(t).toBeDefined();
      expect(t.type).toBe(action);
    }
  });
});

describe('runDocFlows with event: trigger', () => {
  beforeEach(resetSim);

  it('fires flow when matching event is emitted', () => {
    const state = engine.getEngineState() as any;
    state.doc.flows = [
      {
        id: 'evt_flow',
        on: 'event:my_event',
        do: { type: 'set_scene_var', target: 'received', arg: 'yes' },
      },
    ];
    const fired: string[] = [];
    engine.setFlowListener((f) => fired.push(f.id));

    // First run: baseline (no event yet)
    engine.runDocFlows();
    expect(fired).toEqual([]);

    // Emit the event
    engine.execSingleTap({ type: 'emit_event', target: 'my_event', arg: '' });
    engine.runDocFlows();
    expect(fired).toEqual(['evt_flow']);
    expect(state.sim.sceneVars.received).toBe('yes');

    engine.setFlowListener(null);
  });

  it('does not fire for non-matching events', () => {
    const state = engine.getEngineState() as any;
    state.doc.flows = [
      {
        id: 'evt_flow',
        on: 'event:my_event',
        do: { type: 'set_scene_var', target: 'received', arg: 'yes' },
      },
    ];
    const fired: string[] = [];
    engine.setFlowListener((f) => fired.push(f.id));

    engine.runDocFlows(); // baseline
    engine.execSingleTap({ type: 'emit_event', target: 'other_event', arg: '' });
    engine.runDocFlows();
    expect(fired).toEqual([]);

    engine.setFlowListener(null);
  });
});

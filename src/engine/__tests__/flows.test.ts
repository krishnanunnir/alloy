// @vitest-environment happy-dom
import { describe, expect, it } from 'vitest';
import * as engine from '../core.js';
import { compileSourceToWidgetDoc } from '../index.ts';

const SRC = `
export default function Flows() {
  return (
    <Widget>
      <Global name="mode" value="idle" />
      <Flow id="plug" on="$bi(charging)$" if="$bi(charging)=1$" do="set_global:mode:charging|haptic; open_url:https://x.dev; counter_step:plugs" />
      <Flow on="$bi(level)$" do="launch_app:com.example" />
      <div>{f('gv(mode)')}</div>
    </Widget>
  );
}`;

function compile(jsx: string) {
  const res = compileSourceToWidgetDoc({ mode: 'jsx', jsx, css: '', w: 200, h: 100, name: 'Flows' } as any);
  expect(res.ok).toBe(true);
  return res.compileRes as any;
}

describe('<Flow>', () => {
  it('compiles to doc.flows, keeping only actions that need no tap', () => {
    const res = compile(SRC);
    expect(res.doc.flows).toEqual([
      {
        id: 'plug',
        on: '$bi(charging)$',
        if: '$bi(charging)=1$',
        do: { type: 'set_global', target: 'mode', arg: 'charging', chain: [{ type: 'counter_step', target: 'plugs', arg: '' }] },
      },
    ]);
    expect(res.warnings.join('\n')).toContain('can\'t run "open_url" without a tap');
    expect(res.warnings.join('\n')).toContain('needs on="$...$" and at least one do="..." action');
  });

  it('survives a decompile -> recompile round trip', () => {
    const doc = compile(SRC).doc;
    const back = engine.decompileDocToHtml(doc);
    const again = engine.compileHtmlToWidgetDoc(back.html, back.css, { w: 200, h: 100 }) as any;
    expect(again.doc.flows).toEqual(doc.flows);
  });

  it('fires in the preview only when the trigger changes and the condition holds', () => {
    const { doc } = compile(SRC);
    const state = engine.getEngineState() as any;
    state.doc = doc;
    const fired: string[] = [];
    engine.setFlowListener((f) => fired.push(f.id));
    const mode = () => state.doc.globals.find((g: any) => g.name === 'mode').value;
    state.sim.charging = false;
    engine.runDocFlows(); // baseline
    engine.runDocFlows();
    expect(fired).toEqual([]);
    state.sim.charging = true;
    engine.runDocFlows();
    expect(fired).toEqual(['plug']);
    expect(mode()).toBe('charging');
    state.sim.charging = false;
    engine.runDocFlows(); // changed, but the condition is false
    expect(fired).toEqual(['plug']);
    engine.setFlowListener(null);
  });
});

// @vitest-environment happy-dom
import { describe, expect, it } from 'vitest';
import { compileJsxToHtml, compileUtilityCss } from '../jsx-compiler.ts';
import { JSX_PRESETS } from '../jsx-presets.ts';

describe('compileJsxToHtml (Compile-Time JSX/TSX -> vhtml-2)', () => {
  it('compiles stateless components, Array.from loops, inline styles, and Alloy primitives', () => {
    const res = compileJsxToHtml(`
      function Pill({ text }: { text: string }) {
        return <span className="px-2 py-1 rounded-full bg-alloy-copper text-white text-xs">{text}</span>;
      }
      export default function Demo() {
        const ticks = Array.from({ length: 4 }, (_, i) => i * 90);
        return (
          <Widget className="flex flex-col p-4 rounded-3xl bg-alloy-canvas" texture="grain" touch="open_clock|haptic">
            <Global name="accent" type="color" label="Accent" value="#B8501A" />
            <Pill text="Live" />
            <Clock kind="braun" live showSec tz="Asia/Tokyo" className="size-[100px]" />
            <svg viewBox="0 0 100 100" className="w-10 h-10">
              {ticks.map((deg) => (
                <circle cx="50" cy="10" r="2" strokeWidth={1.5} />
              ))}
            </svg>
            <div style={{ fontSize: 18, opacity: 0.85, fontWeight: 700 }} fit>{f('df("HH:mm")')}</div>
            <div>{expr('api.github.stargazers_count | compact')}</div>
          </Widget>
        );
      }
    `);

    expect(res.ok).toBe(true);
    expect(res.html).toContain('data-texture="grain"');
    expect(res.html).toContain('data-touch="open_clock|haptic"');
    expect(res.html).toContain('data-global="accent"');
    expect(res.html).toContain('data-clock="braun"');
    expect(res.html).toContain('data-live="true"');
    expect(res.html).toContain('data-show-sec="true"');
    expect(res.html).toContain('data-tz="Asia/Tokyo"');
    expect(res.html).toContain('viewBox="0 0 100 100"');
    expect(res.html).toContain('stroke-width="1.5"');
    expect(res.html).toContain('style="font-size:18px;opacity:0.85;font-weight:700"');
    expect(res.html).toContain('data-fit="true"');
    expect(res.html).toContain('$df("HH:mm")$');
    expect(res.html).toContain('{{ api.github.stargazers_count | compact }}');
    expect(res.utilityCss).toContain('.p-4 { padding:16px; }');
    expect(res.utilityCss).toContain('.bg-alloy-copper { background-color:#B8501A; }');
    expect(res.utilityCss).toContain('.size-\\[100px\\] { width:100px;height:100px; }');
    expect((res.html.match(/<circle /g) || []).length).toBe(4);
  });

  it('compiles bare JSX fragments without export default boilerplate', () => {
    const res = compileJsxToHtml(`
      <Widget className="flex items-center justify-center bg-[#FCF9F2] rounded-[24px]">
        <Qr value="https://vulcanlauncher.dev" fg="#1D1814" className="size-24" />
      </Widget>
    `);
    expect(res.ok).toBe(true);
    expect(res.html).toContain('data-qr="https://vulcanlauncher.dev"');
    expect(res.utilityCss).toContain('.bg-\\[\\#FCF9F2\\] { background-color:#FCF9F2; }');
    expect(res.utilityCss).toContain('.rounded-\\[24px\\] { border-radius:24px; }');
  });

  it('rejects React hooks with an actionable zero-JS-on-Android error', () => {
    const res = compileJsxToHtml(`
      export default function Bad() {
        const [n, setN] = useState(0);
        return <Widget>{n}</Widget>;
      }
    `);
    expect(res.ok).toBe(false);
    expect(res.error).toContain('useState');
    expect(res.error).toContain('Quick Globals');
  });

  it('rejects JS event handlers like onClick and points authors to touch="..."', () => {
    const res = compileJsxToHtml(`
      export default function BadClick() {
        return <Widget onClick={() => console.log('hi')}>Tap</Widget>;
      }
    `);
    expect(res.ok).toBe(false);
    expect(res.error).toContain('onClick');
    expect(res.error).toContain('touch=');
  });

  it('rejects fetch / setInterval browser runtime APIs', () => {
    const resFetch = compileJsxToHtml(`
      export default function BadFetch() {
        fetch('https://example.com');
        return <Widget />;
      }
    `);
    expect(resFetch.ok).toBe(false);
    expect(resFetch.error).toContain('<Api');

    // Words like "fetch" inside comments should never be rejected
    const resComment = compileJsxToHtml(`
      // Tap refresh to fetch latest stories
      export default function Ok() { return <Widget><div>Hello</div></Widget>; }
    `);
    expect(resComment.ok).toBe(true);

    const resTimer = compileJsxToHtml(`
      export default function BadTimer() {
        setInterval(() => {}, 1000);
        return <Widget />;
      }
    `);
    expect(resTimer.ok).toBe(false);
    expect(resTimer.error).toContain('<Clock live />');
  });

  it('turns <Api> into a data-api marker with header names only and JSON sample data', () => {
    const res = compileJsxToHtml(`
      export default function Repo() {
        return (
          <Widget>
            <Api id="gh" url="https://api.github.com/repos/o/r" method="get" headers={{ Authorization: 'token secret' }} sample={{ stars: 3 }} />
          </Widget>
        );
      }
    `);
    expect(res.ok, res.error).toBe(true);
    const marker = new DOMParser().parseFromString(res.html, 'text/html').querySelector('[data-api]')!;
    expect(marker.getAttribute('data-api')).toBe('gh');
    expect(marker.getAttribute('data-url')).toBe('https://api.github.com/repos/o/r');
    expect(marker.getAttribute('data-method')).toBe('GET');
    expect(marker.getAttribute('data-headers')).toBe('Authorization');
    expect(JSON.parse(marker.getAttribute('data-sample')!)).toEqual({ stars: 3 });
    expect(res.html).not.toContain('secret');
  });

  it('supports opacity modifiers, grid helpers, and arbitrary colors in utility CSS', () => {
    const out = compileUtilityCss(['grid', 'grid-cols-3', 'gap-2.5', 'bg-white/70', 'text-[#1D1814]', 'border-alloy-line']);
    expect(out.count).toBe(6);
    expect(out.css).toContain('grid-template-columns:repeat(3,minmax(0,1fr))');
    expect(out.css).toContain('gap:10px');
    expect(out.css).toContain('background-color:rgba(255,255,255,0.7)');
    expect(out.css).toContain('color:#1D1814');
  });

  it('compiles all built-in JSX showcase presets cleanly with zero errors', () => {
    expect(JSX_PRESETS.length).toBeGreaterThanOrEqual(2);
    for (const preset of JSX_PRESETS) {
      const res = compileJsxToHtml(preset.jsx, preset.css);
      expect(res.ok, `Preset ${preset.id} failed: ${res.error}`).toBe(true);
      expect(res.html.length).toBeGreaterThan(100);
      expect(res.utilityClassCount, preset.id).toBeGreaterThanOrEqual(3);
    }
  });
});

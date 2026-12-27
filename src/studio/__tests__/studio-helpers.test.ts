import { describe, expect, it } from 'vitest';
import { patchGlobalValueInJsx, stripFontFaceFromCss } from '../hooks/useAlloyStudio.ts';

describe('patchGlobalValueInJsx', () => {
  it('writes special replacement sequences literally ($&, $$, $1)', () => {
    const src = `<Widget><Global name="label" value="old" type="text" label="Label" /></Widget>`;
    const next = patchGlobalValueInJsx(src, 'label', '$100 $& $$');
    expect(next).toBe(`<Widget><Global name="label" value="$100 $& $$" type="text" label="Label" /></Widget>`);
  });

  it('escapes double quotes inside value attribute', () => {
    const src = `<Widget><Global name="msg" value="hi" /></Widget>`;
    expect(patchGlobalValueInJsx(src, 'msg', 'say "yo"')).toBe(
      `<Widget><Global name="msg" value="say &quot;yo&quot;" /></Widget>`,
    );
  });

  it('returns null when the global tag is missing or unchanged', () => {
    const src = `<Widget><Global name="accent" value="#D44B1A" /></Widget>`;
    expect(patchGlobalValueInJsx(src, 'missing', 'x')).toBeNull();
    expect(patchGlobalValueInJsx(src, 'accent', '#D44B1A')).toBeNull();
  });
});

describe('stripFontFaceFromCss', () => {
  it('removes only the matching @font-face rule and preserves other fonts and styles', () => {
    const css = [
      `@font-face {\n  font-family: "My Sans";\n  src: url("data:font/ttf;base64,AAA");\n}`,
      `@font-face {\n  font-family: "Other Font";\n  src: url("data:font/ttf;base64,BBB");\n}`,
      `.title { font-family: "My Sans", sans-serif; }`,
    ].join('\n\n');
    const out = stripFontFaceFromCss(css, 'My Sans');
    expect(out).not.toContain('data:font/ttf;base64,AAA');
    expect(out).toContain('data:font/ttf;base64,BBB');
    expect(out).toContain('.title { font-family: "My Sans", sans-serif; }');
  });

  it('handles @font-face rules with regex chars and missing trailing semicolon', () => {
    const css = `@font-face { src: url("data:font/otf;base64,CCC"); font-family: "A+B.C" }\n.x { color: red; }`;
    expect(stripFontFaceFromCss(css, 'A+B.C')).toBe('.x { color: red; }');
  });
});

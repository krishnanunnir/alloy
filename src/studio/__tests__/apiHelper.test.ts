import { describe, expect, it } from 'vitest';
import {
  buildApiTagCode,
  buildBindingsCode,
  buildCompactSample,
  detectObjectArrays,
  isSafeApiId,
  isSafeFieldPath,
  parseCurlOrUrl,
} from '../apiHelper.ts';

describe('apiHelper security: code injection prevention', () => {
  it('isSafeApiId rejects dangerous identifiers', () => {
    expect(isSafeApiId('hn')).toBe(true);
    expect(isSafeApiId('my_api')).toBe(true);
    expect(isSafeApiId('__proto__')).toBe(false);
    expect(isSafeApiId('constructor')).toBe(false);
    expect(isSafeApiId('prototype')).toBe(false);
    expect(isSafeApiId("x');globalThis.pwned=1;(")).toBe(false);
    expect(isSafeApiId('foo bar')).toBe(false);
    expect(isSafeApiId('foo-bar')).toBe(false);
    expect(isSafeApiId('')).toBe(false);
    expect(isSafeApiId('123abc')).toBe(false);
  });

  it('isSafeFieldPath rejects dangerous path segments', () => {
    expect(isSafeFieldPath('title')).toBe(true);
    expect(isSafeFieldPath('user.name')).toBe(true);
    expect(isSafeFieldPath('a.b.c')).toBe(true);
    expect(isSafeFieldPath('__proto__')).toBe(false);
    expect(isSafeFieldPath('constructor')).toBe(false);
    expect(isSafeFieldPath('prototype')).toBe(false);
    expect(isSafeFieldPath('foo.__proto__')).toBe(false);
    expect(isSafeFieldPath('foo.constructor.bar')).toBe(false);
    expect(isSafeFieldPath("x');globalThis.pwned=1;(")).toBe(false);
    expect(isSafeFieldPath('')).toBe(false);
    expect(isSafeFieldPath('foo..bar')).toBe(false);
  });

  it('buildApiTagCode never raw-interpolates untrusted values', () => {
    const code = buildApiTagCode({
      id: 'hn',
      name: 'Hacker "News" <script>',
      url: 'https://example.com/api?x="onmouseover=alert(1)"',
      method: 'GET',
      headerNames: ['Authorization'],
      allowLocalLan: false,
      body: '{"key": "value"}',
      sample: { hits: [{ title: "x');globalThis.pwned=1;(" }] },
    });
    // All dynamic values must be inside JSX expression containers with JSON.stringify escaping.
    expect(code).toContain('id={"hn"}');
    // The URL with embedded quotes must be JSON-escaped (backslash-escaped double quotes).
    expect(code).toContain('url={"https://example.com/api?x=\\"onmouseover=alert(1)\\""}');
    // The malicious name must not appear raw-interpolated as name="..."
    expect(code).not.toContain('name="Hacker "News"');
    // The malicious sample key must appear JSON-escaped inside the sample attribute.
    expect(code).toContain("x');globalThis.pwned=1;(");
    // Verify the whole thing is still a single <Api /> tag.
    expect(code.startsWith('<Api ')).toBe(true);
    expect(code.endsWith(' />')).toBe(true);
  });

  it('buildApiTagCode falls back to safe id for dangerous input', () => {
    const code = buildApiTagCode({
      id: "x');globalThis.pwned=1;(",
      name: 'Evil',
      url: 'https://example.com',
      method: 'GET',
      headerNames: [],
      allowLocalLan: false,
      body: '',
      sample: {},
    });
    expect(code).toContain('id={"feed"}');
    expect(code).not.toContain('globalThis.pwned');
  });

  it('buildBindingsCode uses JSON.stringify (double quotes) not raw single-quoted strings', () => {
    const code = buildBindingsCode('hn', null, ['title', 'user.name']);
    // Labels must be in JSX expression containers: {"label"}
    expect(code).toContain('{"title"}');
    expect(code).toContain('{"name"}');
    // The generated code must NOT use raw single-quoted JS strings (which could be broken out of).
    // JSON.stringify always produces double-quoted strings.
    expect(code).not.toContain("f('");
    expect(code).not.toContain("expr('");
    // The f() and expr() calls must be present.
    expect(code).toContain('f(');
  });

  it('buildBindingsCode skips unsafe field paths entirely', () => {
    const code = buildBindingsCode('hn', null, [
      'title',
      "x');globalThis.pwned=1;(",
      '__proto__',
      'constructor',
      'foo.__proto__.bar',
    ]);
    expect(code).toContain('title');
    expect(code).not.toContain('globalThis.pwned');
    expect(code).not.toContain('__proto__');
    expect(code).not.toContain('constructor');
  });

  it('buildBindingsCode escapes list item keys in Each blocks', () => {
    const code = buildBindingsCode('hn', {
      path: 'hits',
      count: 3,
      itemKeys: ['title', 'url', "x');evil();("],
      sampleItems: [],
    }, []);
    expect(code).toContain('from={"api.hn.hits"}');
    expect(code).not.toContain('evil()');
  });

  it('buildBindingsCode falls back to safe id for dangerous id', () => {
    const code = buildBindingsCode("';globalThis.pwned=1;//", null, ['title']);
    expect(code).not.toContain('globalThis.pwned');
    expect(code).toContain('feed');
  });
});

describe('apiHelper security: prototype pollution prevention', () => {
  it('buildCompactSample blocks __proto__ pollution via field paths', () => {
    const result = buildCompactSample(
      null,
      null,
      ['__proto__.polluted', 'constructor.prototype.polluted', 'safe.field'],
      [
        { path: '__proto__.polluted', value: 'pwned' },
        { path: 'constructor.prototype.polluted', value: 'pwned' },
        { path: 'safe.field', value: 'ok' },
      ],
    ) as Record<string, unknown>;
    expect(({} as any).polluted).toBeUndefined();
    expect(result).toEqual({ safe: { field: 'ok' } });
    expect((Object.prototype as any).polluted).toBeUndefined();
  });

  it('buildCompactSample blocks prototype pollution via list path', () => {
    const result = buildCompactSample(
      null,
      { path: '__proto__', count: 1, itemKeys: ['a'], sampleItems: [{ a: 1 }] },
      ['__proto__.x'],
      [{ path: '__proto__.x', value: 'pwned' }],
    ) as Record<string, unknown>;
    expect(({} as any).x).toBeUndefined();
    expect((Object.prototype as any).x).toBeUndefined();
    expect(Object.prototype.hasOwnProperty.call(result, '__proto__')).toBe(false);
  });

  it('parseCurlOrUrl ignores URLs inside header and data flags', () => {
    const parsed = parseCurlOrUrl(
      `curl -H "Referer: https://other.example/page" -H "Authorization: Bearer secret123" -d '{"link":"https://body.example"}' "https://api.example.com/v1/items"`,
    );
    expect(parsed).not.toBeNull();
    expect(parsed!.url).toBe('https://api.example.com/v1/items');
    expect(parsed!.method).toBe('POST');
    expect(parsed!.headerNames).toEqual(['Referer', 'Authorization']);
    expect(parsed!.discardedSecrets).toBe(true);
    expect(parsed!.body).toBe('{"link":"https://body.example"}');
  });

  it('detectObjectArrays filters prototype-pollution keys from itemKeys', () => {
    // Use JSON.parse to create own __proto__/constructor/prototype properties (object literals
    // treat __proto__ specially and would set the prototype instead of creating an own key).
    const lists = detectObjectArrays(JSON.parse(
      '{"items":[{"title":"safe","__proto__":{"polluted":1},"constructor":"evil","prototype":"evil"}]}',
    ));
    expect(lists.length).toBe(1);
    expect(lists[0].itemKeys).not.toContain('__proto__');
    expect(lists[0].itemKeys).not.toContain('constructor');
    expect(lists[0].itemKeys).not.toContain('prototype');
    expect(lists[0].itemKeys).toContain('title');
  });

  it('detectObjectArrays filters dangerous top-level keys', () => {
    const lists = detectObjectArrays(JSON.parse(
      '{"__proto__":[{"a":1}],"constructor":[{"b":2}],"safe_list":[{"title":"ok"}]}',
    ));
    const paths = lists.map((l) => l.path);
    expect(paths).not.toContain('__proto__');
    expect(paths).not.toContain('constructor');
    expect(paths).toContain('safe_list');
  });
});

/**
 * Alloy Compile-Time JSX/TSX -> vhtml-2 (HTML + CSS) Compiler.
 *
 * Design principles:
 * - Zero JS on Android: JSX executes ONCE in the browser at compile time via Sucrase + static h().
 * - Enforces the zero-runtime contract: rejects React hooks (useState/useEffect/...) and JS event
 *   handlers (onClick/onChange/...) with actionable Alloy alternatives (Globals, data-touch, formulas).
 * - Ships built-in Alloy primitives (<Widget>, <Clock>, <Timer>, <Each>, <Pager>, <Page>, <Chart>,
 *   <Heatmap>, <Qr>, <Shader>, <Progress>, <Icon>, <Visualizer>, <Calendar>, <Shape>, <Scene>, <Global>, <Api>, <Flow>).
 * - Includes an offline, zero-CDN Tailwind-compatible utility CSS compiler that emits only the
 *   utility rules referenced by the compiled markup.
 */
import { transform } from 'sucrase';
import { makeComponents } from './jsx-components.ts';

export interface JsxCompileDiagnostic {
  severity: 'error' | 'warning';
  message: string;
  hint?: string;
}

export interface JsxCompileResult {
  ok: boolean;
  html: string;
  css: string;
  utilityCss: string;
  utilityClassCount: number;
  vnodeCount: number;
  diagnostics: JsxCompileDiagnostic[];
  error?: string;
}

interface VNode {
  tag: string | typeof FRAGMENT | ((props: Record<string, unknown>) => VNodeChild);
  props: Record<string, unknown>;
  children: VNodeChild[];
}

type VNodeChild = VNode | string | number | boolean | null | undefined | VNodeChild[];

const FRAGMENT = Symbol('AlloyFragment');
const MAX_VNODES = 600;
const MAX_TREE_DEPTH = 28;
const hasOwn = (o: object, k: string): boolean => Object.prototype.hasOwnProperty.call(o, k);
// Names injected into the compile-time scope; a default export with one of these names must not shadow it.
const BUILTIN_SCOPE_NAMES = new Set([
  'Widget', 'Global', 'State', 'Api', 'Flow', 'Clock', 'Timer', 'Each', 'Pager', 'Page', 'Chart',
  'Heatmap', 'Qr', 'Shader', 'Progress', 'Icon', 'Visualizer', 'Calendar', 'Shape', 'Scene',
  'f', 'expr', 'toggle', 'setState', 'mathState', 'cycleState', 'emit', 'whenAction', 'chain', 'stateVar',
  'Tokens', 'tok', 'AnalogClock', 'DigitalClock', 'FlipClock', 'WorldClock', 'WeatherIcon',
  'WeatherForecast', 'Agenda', 'MediaPlayer', 'AlbumArtwork', 'AudioVisualizer', 'BatteryGauge',
  'ActivityRing', 'Countdown', 'Stopwatch', 'ProgressBar', 'CircularProgress', 'Carousel',
  'DynamicList', 'GlassPanel', 'Particles', 'ParticleLayer', 'ShaderLayer', 'SceneController',
]);

// Unitless CSS numeric properties (matches React DOM)
const UNITLESS_CSS_PROPS = new Set([
  'opacity', 'zIndex', 'fontWeight', 'lineHeight', 'flex', 'flexGrow', 'flexShrink',
  'order', 'gridColumn', 'gridRow', 'gridColumnStart', 'gridColumnEnd', 'gridRowStart',
  'gridRowEnd', 'fillOpacity', 'strokeOpacity', 'strokeMiterlimit', 'stopOpacity',
  'aspectRatio', 'zoom', 'scale', 'columns', 'orphans', 'widows',
]);

// Void HTML tags that cannot have closing tags
const VOID_TAGS = new Set(['img', 'hr', 'br', 'meta', 'link', 'source']);

// Tags that must never be emitted by user JSX.
const FORBIDDEN_TAGS = new Set(['script', 'iframe', 'object', 'embed', 'link', 'meta', 'base']);

// SVG attributes that must keep their exact casing or hyphenation
const SVG_ATTR_MAP: Record<string, string> = {
  viewBox: 'viewBox',
  preserveAspectRatio: 'preserveAspectRatio',
  gradientUnits: 'gradientUnits',
  gradientTransform: 'gradientTransform',
  spreadMethod: 'spreadMethod',
  strokeWidth: 'stroke-width',
  strokeLinecap: 'stroke-linecap',
  strokeLinejoin: 'stroke-linejoin',
  strokeDasharray: 'stroke-dasharray',
  strokeDashoffset: 'stroke-dashoffset',
  strokeOpacity: 'stroke-opacity',
  strokeMiterlimit: 'stroke-miterlimit',
  fillRule: 'fill-rule',
  fillOpacity: 'fill-opacity',
  clipRule: 'clip-rule',
  clipPath: 'clip-path',
  stopColor: 'stop-color',
  stopOpacity: 'stop-opacity',
  textAnchor: 'text-anchor',
  dominantBaseline: 'dominant-baseline',
  fontSize: 'font-size',
  fontWeight: 'font-weight',
  fontFamily: 'font-family',
  letterSpacing: 'letter-spacing',
  xlinkHref: 'xlink:href',
};

// Shorthand Alloy props accepted on ANY JSX element -> data-* attributes
const ALLOY_SHORTHAND_ATTRS: Record<string, string> = {
  touch: 'data-touch',
  onTap: 'data-touch',
  haptic: 'data-haptic',
  blurBehind: 'data-blur-behind',
  texture: 'data-texture',
  textureAlpha: 'data-texture-alpha',
  rot: 'data-rot',
  vis: 'data-vis',
  visible: 'data-vis',
  when: 'data-when',
  anim: 'data-anim',
  fit: 'data-fit',
  arc: 'data-arc',
  arcStart: 'data-arc-start',
  blend: 'data-blend',
  clip: 'data-clip',
  name: 'data-name',
  colorExpr: 'data-color',
  bgExpr: 'data-bg',
  bgEnd: 'data-bg-end',
  bgMid: 'data-bg-mid',
  opacityExpr: 'data-opacity',
  xExpr: 'data-x',
  yExpr: 'data-y',
  maxLines: 'data-max-lines',
  strokeColor: 'data-stroke-color',
  strokeW: 'data-stroke-w',
  komponent: 'data-komponent',
  // Wave 2A graphics & typography shorthand props
  glow: 'data-glow',
  glowColor: 'data-glow-color',
  borderGradient: 'data-border-gradient',
  innerRatio: 'data-inner-ratio',
  exp: 'data-exp',
  boolOp: 'data-boolean-op',
  boolPaths: 'data-boolean-paths',
  trimStart: 'data-trim-start',
  trimEnd: 'data-trim-end',
  hue: 'data-hue',
  colorMatrix: 'data-color-matrix',
  fontAxes: 'data-font-axes',
  wordSpacing: 'data-word-spacing',
  textImage: 'data-text-image',
  textPath: 'data-text-path',
  textPathOffset: 'data-text-path-offset',
  minSize: 'data-min-size',
  maxSize: 'data-max-size',
  // Wave 3C: responsive layout shorthand props
  wrap: 'data-wrap',
  crossGap: 'data-cross-gap',
  cols: 'data-cols',
  autoFit: 'data-auto-fit',
  minW: 'data-min-w',
  maxW: 'data-max-w',
  minH: 'data-min-h',
  maxH: 'data-max-h',
  aspect: 'data-aspect',
};

const FORBIDDEN_HOOKS = [
  'useState', 'useEffect', 'useLayoutEffect', 'useReducer', 'useRef',
  'useCallback', 'useMemo', 'useContext', 'useTransition', 'useDeferredValue',
  'useId', 'useSyncExternalStore',
];

const FORBIDDEN_EVENTS = [
  'onClick', 'onDoubleClick', 'onChange', 'onInput', 'onSubmit',
  'onMouseDown', 'onMouseUp', 'onMouseEnter', 'onMouseLeave', 'onMouseMove',
  'onPointerDown', 'onPointerUp', 'onTouchStart', 'onTouchEnd', 'onKeyDown', 'onKeyUp',
  'onFocus', 'onBlur', 'onScroll',
];

function escapeAttr(val: string): string {
  return val
    .replace(/&/g, '&amp;')
    .replace(/"/g, '&quot;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;');
}

function escapeText(val: string): string {
  return val
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;');
}

function camelToKebab(prop: string): string {
  if (prop.startsWith('--')) return prop;
  return prop.replace(/[A-Z]/g, (m) => '-' + m.toLowerCase());
}

function serializeStyleObject(style: Record<string, unknown> | string | undefined): string {
  if (!style) return '';
  if (typeof style === 'string') return style.trim();
  const parts: string[] = [];
  for (const [k, v] of Object.entries(style)) {
    if (v === null || v === undefined || v === false || v === '') continue;
    const cssKey = camelToKebab(k);
    let cssVal: string;
    if (typeof v === 'number') {
      cssVal = (v === 0 || cssKey.startsWith('--') || UNITLESS_CSS_PROPS.has(k)) ? String(v) : `${v}px`;
    } else {
      cssVal = String(v);
    }
    parts.push(`${cssKey}:${cssVal}`);
  }
  return parts.join(';');
}

function mergeStyles(base: Record<string, unknown> | undefined, extra: unknown): Record<string, unknown> | string | undefined {
  if (!base && !extra) return undefined;
  if (typeof extra === 'string') {
    const b = serializeStyleObject(base);
    return b ? `${b};${extra}` : extra;
  }
  return { ...(base || {}), ...((extra as Record<string, unknown>) || {}) };
}

function canStartRegex(out: string): boolean {
  let i = out.length - 1;
  while (i >= 0 && /\s/.test(out[i])) i--;
  if (i < 0) return true;
  const ch = out[i];
  if (ch === '+' || ch === '-') {
    // Postfix `++`/`--` leaves its operand before it: `/` after `i++` is division.
    let p = i - 1;
    while (p >= 0 && /\s/.test(out[p])) p--;
    if (p >= 0 && out[p] === ch) {
      let q = p - 1;
      while (q >= 0 && /\s/.test(out[q])) q--;
      if (q >= 0 && /[A-Za-z0-9_$)\]]/.test(out[q])) return false;
    }
    return true;
  }
  if (ch === '}') {
    // `}` closing a statement block (`if (x) {}`) can precede a regex; one closing an object or
    // function expression (`({}) / 2`, `(function(){}) / 2`) is followed by division.
    let depth = 1;
    let open = -1;
    for (let p = i - 1; p >= 0; p--) {
      if (out[p] === '}') depth++;
      else if (out[p] === '{') { depth--; if (depth === 0) { open = p; break; } }
    }
    if (open < 0) return false;
    let p = open - 1;
    while (p >= 0 && /\s/.test(out[p])) p--;
    if (p < 0) return true;
    const prev = out[p];
    if (prev === ')') {
      let d = 1;
      let op = -1;
      for (let q = p - 1; q >= 0; q--) {
        if (out[q] === ')') d++;
        else if (out[q] === '(') { d--; if (d === 0) { op = q; break; } }
      }
      if (op < 0) return false;
      let w = op - 1;
      while (w >= 0 && /\s/.test(out[w])) w--;
      const end = w + 1;
      while (w >= 0 && /[A-Za-z0-9_$]/.test(out[w])) w--;
      return /^(?:if|while|for|with|switch|catch)$/.test(out.slice(w + 1, end));
    }
    if (/[A-Za-z0-9_$]/.test(prev)) {
      const end = p + 1;
      let w = p;
      while (w >= 0 && /[A-Za-z0-9_$]/.test(out[w])) w--;
      return /^(?:else|do|try|finally)$/.test(out.slice(w + 1, end));
    }
    return prev === ';' || prev === '{' || prev === '}';
  }
  if ('([{:;,=!&|?+-*%^~<>'.includes(ch)) return true;
  if (/[A-Za-z0-9_$]/.test(ch)) {
    let j = i;
    while (j >= 0 && /[A-Za-z0-9_$]/.test(out[j])) j--;
    const word = out.slice(j + 1, i + 1);
    return /^(?:return|typeof|case|in|of|new|delete|void|throw|else|do|yield|await|instanceof)$/.test(word);
  }
  return false;
}

// Single-pass scanner that removes comments (and optionally string/template/regex contents).
// Template-literal text is stripped while `${...}` expressions are kept as code.
function stripCodeNoise(src: string, keepStrings: boolean): string {
  const scan = (start: number, stopBrace: boolean): { out: string; i: number } => {
    let out = '';
    let i = start;
    let brace = 0;
    while (i < src.length) {
      const ch = src[i];
      const nx = src[i + 1];
      if (ch === '/' && nx === '/') {
        i += 2;
        while (i < src.length && src[i] !== '\n' && src[i] !== '\r') i++;
        out += ' ';
        continue;
      }
      if (ch === '/' && nx === '*') {
        i += 2;
        while (i < src.length && !(src[i] === '*' && src[i + 1] === '/')) i++;
        i = Math.min(src.length, i + 2);
        out += ' ';
        continue;
      }
      if (ch === "'" || ch === '"') {
        const quote = ch;
        const s = i;
        i++;
        while (i < src.length) {
          if (src[i] === '\\') { i += 2; continue; }
          if (src[i] === quote) { i++; break; }
          i++;
        }
        out += keepStrings ? src.slice(s, i) : '""';
        continue;
      }
      if (ch === '`') {
        i++;
        if (keepStrings) out += '`';
        while (i < src.length) {
          const c = src[i];
          if (c === '\\') {
            if (keepStrings) out += src.slice(i, i + 2);
            i += 2;
            continue;
          }
          if (c === '`') {
            if (keepStrings) out += '`';
            i++;
            break;
          }
          if (c === '$' && src[i + 1] === '{') {
            const res = scan(i + 2, true);
            if (keepStrings) out += '${' + res.out + '}';
            else out += ' ' + res.out + ' ';
            i = res.i;
            continue;
          }
          if (keepStrings) out += c;
          i++;
        }
        if (!keepStrings) out += '""';
        continue;
      }
      if (ch === '/' && canStartRegex(out)) {
        // Only a slash with a matching closing slash on the same line is a regex literal. Without one
        // it was division (e.g. a misread `i++ / 2`), so emit `/` as code and keep scanning.
        let j = i + 1;
        let inClass = false;
        let closed = false;
        while (j < src.length) {
          const c = src[j];
          if (c === '\\') { j += 2; continue; }
          if (c === '\n' || c === '\r') break;
          if (c === '[') inClass = true;
          else if (c === ']') inClass = false;
          else if (c === '/' && !inClass) { closed = true; j++; break; }
          j++;
        }
        if (closed) {
          const s = i;
          while (j < src.length && /[a-z]/i.test(src[j])) j++;
          out += keepStrings ? src.slice(s, j) : ' ';
          i = j;
          continue;
        }
        out += ch;
        i++;
        continue;
      }
      if (ch === '{') { brace++; out += ch; i++; continue; }
      if (ch === '}') {
        if (stopBrace && brace === 0) return { out, i: i + 1 };
        brace--; out += ch; i++; continue;
      }
      out += ch;
      i++;
    }
    return { out, i };
  };
  return scan(0, false).out;
}

function stripCommentsAndStrings(src: string): string {
  return stripCodeNoise(src, false);
}

function stripCommentsOnly(src: string): string {
  return stripCodeNoise(src, true);
}

// Decode JS `\uXXXX` / `\u{XXXXX}` escapes so identifier and string-literal checks see the real text.
function decodeUnicodeEscapes(s: string): string {
  return s.replace(/\\u(?:\{([0-9a-fA-F]+)\}|([0-9a-fA-F]{4}))/g, (m, braced: string | undefined, four: string | undefined) => {
    const cp = parseInt(braced ?? four ?? '', 16);
    if (!Number.isFinite(cp) || cp > 0x10ffff) return m;
    try { return String.fromCodePoint(cp); } catch { return m; }
  });
}

// Fold `"con" + "structor"` into `"constructor"` so split literals can't hide forbidden names.
function foldAdjacentStrings(s: string): string {
  let prev: string;
  do {
    prev = s;
    s = s.replace(/(["'])([^"'\\]*)\1\s*\+\s*\1([^"'\\]*)\1/g, (_m, q: string, a: string, b: string) => q + a + b + q);
  } while (s !== prev);
  return s;
}

function checkForbiddenRuntimePatterns(source: string): JsxCompileDiagnostic[] {
  const diagnostics: JsxCompileDiagnostic[] = [];
  const codeOnly = decodeUnicodeEscapes(stripCommentsAndStrings(source));
  const withStrings = foldAdjacentStrings(decodeUnicodeEscapes(stripCommentsOnly(source)));

  for (const hook of FORBIDDEN_HOOKS) {
    const re = new RegExp(`\\b${hook}\\s*\\(`);
    if (re.test(codeOnly)) {
      diagnostics.push({
        severity: 'error',
        message: `React hook \`${hook}()\` cannot run on Android (Alloy compiles to 0-JS Skia layers).`,
        hint: 'Use Quick Globals (<Global name="..." /> + $gv(name)$) and touch="toggle_global:name" for interactive state.',
      });
    }
  }

  for (const ev of FORBIDDEN_EVENTS) {
    // Match both raw JSX (`onClick={...}`) and Sucrase-transpiled props (`onClick: ...`).
    const re = new RegExp(`\\b${ev}\\s*[:=]`);
    if (re.test(codeOnly)) {
      diagnostics.push({
        severity: 'error',
        message: `JS event handler \`${ev}={...}\` cannot execute on Android home screens.`,
        hint: 'Use string actions via `touch="..."` / `onTap="..."`, or the compile-time helpers: `toggle("name")`, `setState("name", value)`, `emit("event")`, `whenAction(cond, action)`, `chain(a, b)`.',
      });
    }
  }

  if (/\bfetch\s*\(|\b(XMLHttpRequest|WebSocket|EventSource|SharedWorker|Worker|Image|localStorage|sessionStorage|navigator|importScripts)\b|\bnew\s+(?:Image|Worker|SharedWorker|WebSocket|EventSource)\b/.test(codeOnly)) {
    diagnostics.push({
      severity: 'error',
      message: 'Browser network/storage APIs cannot execute inside compiled Android widgets.',
      hint: 'Declare `<Api id="..." url="..." sample={{...}} />` (or use "Add API data…") and bind via `f(\'api("id","field")\')` or `<Each from="api.id.items" />`.',
    });
  }

  if (/\b(?:eval|Function)\b/.test(codeOnly)) {
    diagnostics.push({
      severity: 'error',
      message: 'Dynamic code execution (`eval` / `Function`) cannot run inside compiled Android widgets.',
      hint: 'Use compile-time JSX, formulas, and Alloy primitives instead of runtime code generation.',
    });
  }

  // `top` is allowed as a style key (`top:`), destructured prop (`top = 0`) or shorthand (`{ top }`), but not as a host global.
  if (/\b(?:globalThis|window|document|self|parent|frames|process|require|ServiceWorker|Atomics|SharedArrayBuffer|WebAssembly)\b|\btop\b(?!\s*[:=,}\]])/.test(codeOnly)) {
    diagnostics.push({
      severity: 'error',
      message: 'Host global APIs cannot execute inside compiled Android widgets.',
      hint: 'Use Alloy primitives (<Global />, <State />, f(...), expr(...)) instead of browser globals.',
    });
  }

  if (/\bimport\s*\(/.test(codeOnly)) {
    diagnostics.push({
      severity: 'error',
      message: 'Dynamic `import()` cannot run inside compiled Android widgets.',
      hint: 'All Alloy primitives are pre-injected; remove the dynamic import.',
    });
  }

  if (
    /\b(?:constructor|__proto__|prototype)\b/.test(codeOnly) ||
    /\bconstructor\b/.test(withStrings) ||
    /\b__proto__\b/.test(withStrings) ||
    /\b(?:Reflect|Proxy)\b/.test(codeOnly)
  ) {
    diagnostics.push({
      severity: 'error',
      message: 'Accessing `.constructor` / JS prototype reflection is not allowed in compile-time Alloy JSX.',
      hint: 'Use plain data and Alloy primitives; do not reach through JS prototypes.',
    });
  }

  if (/\b(setInterval|setTimeout|requestAnimationFrame)\s*\(/.test(codeOnly)) {
    diagnostics.push({
      severity: 'error',
      message: 'JS timers cannot run in compiled Android widgets.',
      hint: 'Use `<Clock live />`, `<Timer id="focus" />`, `<Pager interval={4000} />`, or `anim="loop:..."` for zero-wakeup motion.',
    });
  }

  if (/\b(new\s+Date\s*\(|Date\.now\s*\()/.test(codeOnly)) {
    diagnostics.push({
      severity: 'warning',
      message: '`new Date()` / `Date.now()` freezes the browser compile time instead of updating on your phone.',
      hint: 'Use `{f(\'df("HH:mm")\')}` or `{f(\'df("EEE, MMM d")\')}` for live phone time.',
    });
  }

  return diagnostics;
}

/**
 * Strip `import ...` and normalize `export default` so user TSX/JSX evaluates cleanly in a sandboxed function.
 */
function prepareTranspiledCode(source: string): { code: string; diagnostics: JsxCompileDiagnostic[] } {
  const diagnostics: JsxCompileDiagnostic[] = [];
  let cleaned = source.trim();

  // Strip import statements cleanly (Alloy primitives are pre-injected in scope)
  cleaned = cleaned.replace(/^\s*import\s+[\s\S]*?from\s+['"][^'"]+['"]\s*;?\s*$/gm, (m) => {
    if (!/['"](alloy|@alloy\/|react)['"]/.test(m)) {
      diagnostics.push({
        severity: 'warning',
        message: `Ignored import \`${m.trim()}\` — Alloy JSX runs self-contained with built-in primitives.`,
      });
    }
    return '';
  });

  const defaultCode = stripCommentsAndStrings(cleaned);
  if (/\bexport\s+default\s+async\b/.test(defaultCode) || /\bexport\s+default\s+function\s*\*/.test(defaultCode)) {
    throw new Error('Async and generator default exports are not supported in Alloy JSX (widgets must render synchronously).');
  }

  // Replace `export default function Name(...)` / `export default (...)` / `export default Identifier`
  let hasDefaultExport = false;
  cleaned = cleaned.replace(/\bexport\s+default\s+function\s+([A-Za-z_$][\w$]*)/, (_, name) => {
    hasDefaultExport = true;
    return BUILTIN_SCOPE_NAMES.has(name)
      ? 'const __AlloyDefault = function __AlloyUserDefault'
      : `const __AlloyDefault = function ${name}`;
  });
  if (!hasDefaultExport) {
    cleaned = cleaned.replace(/\bexport\s+default\s+/, () => {
      hasDefaultExport = true;
      return 'const __AlloyDefault = ';
    });
  }
  cleaned = cleaned.replace(/\bexport\s+(?=(const|let|var|function|type|interface)\b)/g, '');

  // If the author wrote a bare JSX fragment/element (starts with `<`), wrap it as default export
  if (!hasDefaultExport && /^\s*</.test(cleaned)) {
    cleaned = `const __AlloyDefault = () => (\n${cleaned}\n);`;
    hasDefaultExport = true;
  }

  const transformed = transform(cleaned, {
    transforms: ['typescript', 'jsx'],
    jsxRuntime: 'classic',
    jsxPragma: '__h',
    jsxFragmentPragma: '__Frag',
    production: true,
  });

  const footer = hasDefaultExport
    ? `\nconst __AlloyResult = typeof __AlloyDefault === 'function' ? __AlloyDefault({}) : __AlloyDefault;\nif (__AlloyResult && typeof __AlloyResult.then === 'function') throw new Error('Async components are not supported in Alloy JSX (widgets must render synchronously).');\nif (__AlloyResult && typeof __AlloyResult.next === 'function') throw new Error('Generator components are not supported in Alloy JSX.');\nreturn __AlloyResult;`
    : `\nif (typeof Widget === 'function' && Widget !== __AlloyWidget) return Widget({});\nif (typeof App === 'function') return App({});\nif (typeof Main === 'function') return Main({});\nthrow new Error('Export a default component (export default function MyWidget() { return <Widget>...</Widget>; }) or write a JSX element directly.');`;

  return { code: transformed.code + footer, diagnostics };
}

// ---- Built-in Alloy JSX Primitives ----

function makePrimitives(h: (tag: VNode['tag'], props: Record<string, unknown> | null, ...children: VNodeChild[]) => VNode) {
  const Widget = (props: Record<string, unknown>) => {
    const { children, style, ...rest } = props;
    return h('div', {
      ...rest,
      style: mergeStyles({ width: '100%', height: '100%' }, style),
    }, children as VNodeChild);
  };

  const Global = (props: Record<string, unknown>) => {
    const { name, type = 'text', label, value = '', options, min, max, step } = props;
    const attrs: Record<string, unknown> = {
      'data-global': String(name || ''),
      'data-type': String(type),
      'data-value': String(value),
    };
    if (label) attrs['data-label'] = String(label);
    if (options) attrs['data-options'] = Array.isArray(options) ? options.join(',') : String(options);
    if (min !== undefined) attrs['data-min'] = String(min);
    if (max !== undefined) attrs['data-max'] = String(max);
    if (step !== undefined) attrs['data-step'] = String(step);
    return h('div', attrs);
  };

  // Declares a data connection the widget reads as api.<id>... It becomes an apiSpecs blueprint that the phone
  // pre-fills in its API Vault. Header NAMES only: secret values are typed on the phone, never shipped in source.
  const Api = (props: Record<string, unknown>) => {
    const { id, url, method = 'GET', name, body, headers, lan, sample } = props;
    const attrs: Record<string, unknown> = {
      'data-api': String(id || ''),
      'data-url': String(url || ''),
      'data-method': String(method).toUpperCase(),
    };
    if (name) attrs['data-label'] = String(name);
    if (body !== undefined) attrs['data-body'] = typeof body === 'string' ? body : JSON.stringify(body);
    if (headers) {
      // An object's values are dropped on purpose: only its keys (the header names) are kept.
      const names = Array.isArray(headers) ? headers : typeof headers === 'object' ? Object.keys(headers) : String(headers).split(',');
      attrs['data-headers'] = names.map((n) => String(n).trim()).filter(Boolean).join(',');
    }
    if (lan) attrs['data-lan'] = 'true';
    if (sample !== undefined) attrs['data-sample'] = JSON.stringify(sample);
    return h('div', attrs);
  };

  // Logic without JS on the phone: when the `on` formula changes value and `if` holds, run `do` (touch actions
  // that need no tap: globals, counters, timers, media, api_call, refresh, broadcast).
  const Flow = (props: Record<string, unknown>) => {
    const attrs: Record<string, unknown> = {
      'data-flow': String(props.id || ''),
      'data-flow-on': String(props.on || ''),
      'data-flow-do': String(props.do || ''),
    };
    if (props.if) attrs['data-flow-if'] = String(props.if);
    return h('div', attrs);
  };

  const Clock = (props: Record<string, unknown>) => {
    const { kind = 'braun', live, showSec, showDate, tz, brand, dial, tick, hand, accent, hands, handWidth, hourLen, minLen, secLen, children, ...rest } = props;
    const attrs: Record<string, unknown> = { ...rest, 'data-clock': String(kind) };
    if (live) attrs['data-live'] = 'true';
    if (showSec) attrs['data-show-sec'] = 'true';
    if (showDate !== undefined) attrs['data-show-date'] = String(Boolean(showDate)); // the date window defaults on
    if (hands) attrs['data-hands'] = String(hands);
    if (handWidth !== undefined) attrs['data-hand-width'] = String(handWidth);
    if (hourLen !== undefined) attrs['data-hour-len'] = String(hourLen);
    if (minLen !== undefined) attrs['data-min-len'] = String(minLen);
    if (secLen !== undefined) attrs['data-sec-len'] = String(secLen);
    if (tz) attrs['data-tz'] = String(tz);
    if (brand) attrs['data-brand'] = String(brand);
    if (dial) attrs['data-dial'] = String(dial);
    if (tick) attrs['data-tick'] = String(tick);
    if (hand) attrs['data-hand'] = String(hand);
    if (accent) attrs['data-accent'] = String(accent);
    return h('div', attrs, children as VNodeChild);
  };

  const Timer = (props: Record<string, unknown>) => {
    const { id = 'focus', format, children, ...rest } = props;
    const attrs: Record<string, unknown> = { ...rest, 'data-timer': String(id) };
    if (format) attrs['data-timer-format'] = String(format);
    return h('div', attrs, (children ?? `$st(timer, ${id})$`) as VNodeChild);
  };

  const Each = (props: Record<string, unknown>) => {
    const {
      from, as = 'item', limit = 6, scroll, gap, dir,
      filter, sortBy, sortDir, cols, empty,
      children, ...rest
    } = props;
    const attrs: Record<string, unknown> = {
      ...rest,
      'data-each': String(from || ''),
      'data-as': String(as),
      'data-limit': String(limit),
    };
    if (scroll) attrs['data-scroll'] = 'true';
    if (gap !== undefined) attrs['data-gap'] = String(gap);
    if (dir) attrs['data-dir'] = String(dir);
    if (filter) attrs['data-filter'] = String(filter);
    if (sortBy) attrs['data-sort-by'] = String(sortBy);
    if (sortDir) attrs['data-sort-dir'] = String(sortDir);
    if (cols !== undefined) attrs['data-cols'] = String(cols);
    if (empty) attrs['data-empty'] = String(empty);
    return h('div', attrs, children as VNodeChild);
  };

  const Pager = (props: Record<string, unknown>) => {
    const { mode, interval, transition, children, ...rest } = props;
    const pagerVal = mode === 'manual' ? 'manual' : (interval !== undefined ? String(interval) : '4000');
    const attrs: Record<string, unknown> = { ...rest, 'data-pager': pagerVal };
    if (transition) attrs['data-transition'] = String(transition);
    return h('div', attrs, children as VNodeChild);
  };

  const Page = (props: Record<string, unknown>) => {
    const { children, ...rest } = props;
    return h('div', rest, children as VNodeChild);
  };

  const Chart = (props: Record<string, unknown>) => {
    const {
      source = 'weather.hourly_temp', kind = 'area',
      colors, labels, threshold, thresholdColor, markers, showLabels, grid, min, max, donutRatio,
      ...rest
    } = props;
    const attrs: Record<string, unknown> = { ...rest, 'data-chart': String(source), 'data-chart-kind': String(kind) };
    if (colors) attrs['data-chart-colors'] = Array.isArray(colors) ? colors.join(',') : String(colors);
    if (labels) attrs['data-chart-labels'] = Array.isArray(labels) ? labels.join(',') : String(labels);
    if (threshold !== undefined) attrs['data-threshold'] = String(threshold);
    if (thresholdColor) attrs['data-threshold-color'] = String(thresholdColor);
    if (markers) attrs['data-markers'] = 'true';
    if (showLabels) attrs['data-show-labels'] = 'true';
    if (grid) attrs['data-grid'] = 'true';
    if (min !== undefined) attrs['data-min'] = String(min);
    if (max !== undefined) attrs['data-max'] = String(max);
    if (donutRatio !== undefined) attrs['data-donut-ratio'] = String(donutRatio);
    return h('div', attrs);
  };

  const Heatmap = (props: Record<string, unknown>) => {
    const { source = 'habit', cols = 12, rows = 7, gap = 3, radius = 3, empty = '#E4ECE7', accent = '#15803D', ...rest } = props;
    return h('div', {
      ...rest,
      'data-heatmap': String(source),
      'data-cols': String(cols),
      'data-rows': String(rows),
      'data-gap': String(gap),
      'data-radius': String(radius),
      'data-empty': String(empty),
      'data-accent': String(accent),
    });
  };

  const Qr = (props: Record<string, unknown>) => {
    const { value = 'https://vulcanlauncher.dev', fg = '#14171D', bg = '#FFFFFF', quiet = 2, ...rest } = props;
    return h('div', {
      ...rest,
      'data-qr': String(value),
      'data-fg': String(fg),
      'data-bg': String(bg),
      'data-quiet': String(quiet),
    });
  };

  const Shader = (props: Record<string, unknown>) => {
    const { kind = 'aurora', colors, speed, intensity, scale, ...rest } = props;
    const attrs: Record<string, unknown> = { ...rest, 'data-shader': String(kind) };
    if (colors) attrs['data-shader-colors'] = Array.isArray(colors) ? colors.join(',') : String(colors);
    if (speed !== undefined) attrs['data-shader-speed'] = String(speed);
    if (intensity !== undefined) attrs['data-shader-intensity'] = String(intensity);
    if (scale !== undefined) attrs['data-shader-scale'] = String(scale);
    return h('div', attrs);
  };

  const Progress = (props: Record<string, unknown>) => {
    const {
      value = '$bi(level)$', kind = 'ring', min, max, start, sweep, thickness, segments, gap, roundCap,
      fill, endFill, track, dotSeries, dotLabels,
      values, colors, maxValues, ringGap, ticks, needleColor,
      ...rest
    } = props;
    const attrs: Record<string, unknown> = { ...rest, 'data-progress': String(value), 'data-progress-kind': String(kind) };
    if (min !== undefined) attrs['data-min'] = String(min);
    if (max !== undefined) attrs['data-max'] = String(max);
    if (start !== undefined) attrs['data-start'] = String(start);
    if (sweep !== undefined) attrs['data-sweep'] = String(sweep);
    if (thickness !== undefined) attrs['data-thickness'] = String(thickness);
    if (segments !== undefined) attrs['data-segments'] = String(segments);
    if (gap !== undefined) attrs['data-gap'] = String(gap);
    if (roundCap !== undefined) attrs['data-round-cap'] = String(roundCap);
    if (fill) attrs['data-fill'] = String(fill);
    if (endFill) attrs['data-end-fill'] = String(endFill);
    if (track) attrs['data-track'] = String(track);
    if (dotSeries) attrs['data-dot-series'] = String(dotSeries);
    if (dotLabels) attrs['data-dot-labels'] = Array.isArray(dotLabels) ? dotLabels.join(',') : String(dotLabels);
    if (values !== undefined) attrs['data-values'] = Array.isArray(values) ? values.join(',') : String(values);
    if (colors) attrs['data-colors'] = Array.isArray(colors) ? colors.join(',') : String(colors);
    if (maxValues !== undefined) attrs['data-max-values'] = Array.isArray(maxValues) ? maxValues.join(',') : String(maxValues);
    if (ringGap !== undefined) attrs['data-ring-gap'] = String(ringGap);
    if (ticks) attrs['data-ticks'] = 'true';
    if (needleColor) attrs['data-needle-color'] = String(needleColor);
    return h('div', attrs);
  };

  const Icon = (props: Record<string, unknown>) => {
    const { name = 'sun', strokeWidth, ...rest } = props;
    const attrs: Record<string, unknown> = { ...rest, 'data-icon': String(name) };
    if (strokeWidth !== undefined) attrs['data-sw'] = String(strokeWidth);
    return h('div', attrs);
  };

  const Visualizer = (props: Record<string, unknown>) => {
    const { kind = 'bars', bars = 20, gap = 3, radius = 3, ...rest } = props;
    return h('div', {
      ...rest,
      'data-visualizer': String(kind),
      'data-bars': String(bars),
      'data-gap': String(gap),
      'data-radius': String(radius),
    });
  };

  const Calendar = (props: Record<string, unknown>) => {
    const { monday = true, header, headerFmt, accent, weekend, todayText, ...rest } = props;
    const attrs: Record<string, unknown> = { ...rest, 'data-calendar': 'true', 'data-monday': String(!!monday) };
    if (header !== undefined) attrs['data-header'] = String(!!header);
    if (headerFmt) attrs['data-header-fmt'] = String(headerFmt);
    if (accent) attrs['data-accent'] = String(accent);
    if (weekend) attrs['data-weekend'] = String(weekend);
    if (todayText) attrs['data-today-text'] = String(todayText);
    return h('div', attrs);
  };

  const Shape = (props: Record<string, unknown>) => {
    const { kind = 'round_rect', sides, start, sweep, dash, gap, ...rest } = props;
    const attrs: Record<string, unknown> = { ...rest, 'data-shape': String(kind) };
    if (sides !== undefined) attrs['data-sides'] = String(sides);
    if (start !== undefined) attrs['data-start'] = String(start);
    if (sweep !== undefined) attrs['data-sweep'] = String(sweep);
    if (dash !== undefined) attrs['data-dash'] = String(dash);
    if (gap !== undefined) attrs['data-gap'] = String(gap);
    return h('div', attrs);
  };

  const Scene = (props: Record<string, unknown>) => {
    const { mode = 'ripple', color, duration, fps, batteryMode, ...rest } = props;
    const attrs: Record<string, unknown> = { ...rest, 'data-scene': String(mode) };
    if (color) attrs['data-color'] = String(color);
    if (duration !== undefined) attrs['data-duration'] = String(duration);
    if (fps !== undefined) attrs['data-fps'] = String(fps);
    if (batteryMode) attrs['data-battery-mode'] = String(batteryMode);
    return h('div', attrs);
  };

  // Scoped state declaration: <State name="..." default={...} type="switch|number|text|list" scope="widget|scene" persist={true} options={...} label="..." />
  // Compiles to <div data-state="..."> which core.js picks up into doc.globals with scope/persist.
  const State = (props: Record<string, unknown>) => {
    const { name, type = 'text', label, default: defaultValue, value, options, scope = 'widget', persist = true, min, max, step } = props;
    const attrs: Record<string, unknown> = {
      'data-state': String(name || ''),
      'data-type': String(type),
      'data-scope': String(scope),
      'data-persist': String(Boolean(persist)),
      'data-default': String(defaultValue ?? value ?? ''),
    };
    if (label) attrs['data-label'] = String(label);
    if (options) attrs['data-options'] = Array.isArray(options) ? options.join(',') : String(options);
    if (min !== undefined) attrs['data-min'] = String(min);
    if (max !== undefined) attrs['data-max'] = String(max);
    if (step !== undefined) attrs['data-step'] = String(step);
    return h('div', attrs);
  };

  // Formula helpers so JSX authors can write {f('df("HH:mm")')} or {expr('api.github.stargazers_count | compact')}
  const f = (formula: string) => `$${formula}$`;
  const expr = (mustache: string) => `{{ ${mustache} }}`;

  // ---- Declarative action helpers (pure compile-time string builders — ZERO JS shipped to Android) ----
  const toggle = (name: string, scope: string = 'widget') =>
    scope === 'scene' ? 'toggle_scene_var:' + name : 'toggle_global:' + name;
  const setState = (name: string, value: unknown, scope: string = 'widget') =>
    scope === 'scene' ? 'set_scene_var:' + name + ':' + String(value) : 'set_global:' + name + ':' + String(value);
  const mathState = (name: string, expr: string, scope: string = 'widget') =>
    scope === 'scene' ? 'math_scene_var:' + name + ':' + expr : 'math_global:' + name + ':' + expr;
  const cycleState = (name: string, options: string[] | string, scope: string = 'widget') => {
    const opts = Array.isArray(options) ? options.join('|') : String(options);
    return scope === 'scene' ? 'cycle_scene_var:' + name + ':' + opts : 'cycle_global:' + name;
  };
  const emit = (eventName: string, payload: string = '') =>
    'emit_event:' + eventName + (payload ? ':' + payload : '');
  const whenAction = (condExpr: string, actionStr: string) =>
    'if:' + condExpr + '?' + actionStr;
  const chain = (...actions: (string | null | undefined | false)[]) =>
    actions.filter(Boolean).join('; ');
  const stateVar = (name: string, fallback: string = '') =>
    fallback ? '$sv(' + name + ', "' + fallback + '")$' : '$sv(' + name + ')$';

  return {
    Widget, Global, State, Api, Flow, Clock, Timer, Each, Pager, Page, Chart, Heatmap,
    Qr, Shader, Progress, Icon, Visualizer, Calendar, Shape, Scene,
    f, expr,
    toggle, setState, mathState, cycleState, emit, whenAction, chain, stateVar,
  };
}

// ---- Offline Utility CSS Compiler (Tailwind-compatible subset) ----

const COLOR_PALETTE: Record<string, string> = {
  white: '#FFFFFF',
  black: '#000000',
  transparent: 'transparent',
  // Alloy Foundry tokens
  'alloy-canvas': '#F5EFE4',
  'alloy-surface': '#FCF9F2',
  'alloy-subtle': '#EFE7D9',
  'alloy-line': '#DDD2C0',
  'alloy-ink': '#1D1814',
  'alloy-muted': '#655A4E',
  'alloy-copper': '#B8501A',
  'alloy-amber': '#F0A030',
  // Slate
  'slate-50': '#F8FAFC', 'slate-100': '#F1F5F9', 'slate-200': '#E2E8F0', 'slate-300': '#CBD5E1',
  'slate-400': '#94A3B8', 'slate-500': '#64748B', 'slate-600': '#475569', 'slate-700': '#334155',
  'slate-800': '#1E293B', 'slate-900': '#0F172A', 'slate-950': '#020617',
  // Stone
  'stone-50': '#FAFAF9', 'stone-100': '#F5F5F4', 'stone-200': '#E7E5E4', 'stone-300': '#D6D3D1',
  'stone-400': '#A8A29E', 'stone-500': '#78716C', 'stone-600': '#57534E', 'stone-700': '#44403C',
  'stone-800': '#292524', 'stone-900': '#1C1917', 'stone-950': '#0C0A09',
  // Zinc
  'zinc-50': '#FAFAFA', 'zinc-100': '#F4F4F5', 'zinc-200': '#E4E4E7', 'zinc-300': '#D4D4D8',
  'zinc-400': '#A1A1AA', 'zinc-500': '#71717A', 'zinc-600': '#52525B', 'zinc-700': '#3F3F46',
  'zinc-800': '#27272A', 'zinc-900': '#18181B', 'zinc-950': '#09090B',
  // Warm accents
  'amber-50': '#FFFBEB', 'amber-100': '#FEF3C7', 'amber-200': '#FDE68A', 'amber-300': '#FCD34D',
  'amber-400': '#FBBF24', 'amber-500': '#F59E0B', 'amber-600': '#D97706', 'amber-700': '#B45309',
  'orange-50': '#FFF7ED', 'orange-100': '#FFEDD5', 'orange-400': '#FB923C', 'orange-500': '#F97316',
  'orange-600': '#EA580C', 'orange-700': '#C2410C',
  'red-50': '#FEF2F2', 'red-400': '#F87171', 'red-500': '#EF4444', 'red-600': '#DC2626', 'red-700': '#B91C1C',
  'rose-400': '#FB7185', 'rose-500': '#F43F5E', 'rose-600': '#E11D48',
  // Cool accents
  'emerald-50': '#ECFDF5', 'emerald-400': '#34D399', 'emerald-500': '#10B981', 'emerald-600': '#059669', 'emerald-700': '#047857',
  'green-50': '#F0FDF4', 'green-500': '#22C55E', 'green-600': '#16A34A', 'green-700': '#15803D',
  'teal-400': '#2DD4BF', 'teal-500': '#14B8A6', 'teal-600': '#0D9488',
  'sky-400': '#38BDF8', 'sky-500': '#0EA5E9', 'sky-600': '#0284C7',
  'blue-50': '#EFF6FF', 'blue-400': '#60A5FA', 'blue-500': '#3B82F6', 'blue-600': '#2563EB', 'blue-700': '#1D4ED8',
  'indigo-400': '#818CF8', 'indigo-500': '#6366F1', 'indigo-600': '#4F46E5',
  'violet-400': '#A78BFA', 'violet-500': '#8B5CF6', 'violet-600': '#7C3AED',
};

function hexToRgba(hex: string, alpha: number): string {
  let clean = hex.replace('#', '');
  if (clean.length === 3) clean = clean[0] + clean[0] + clean[1] + clean[1] + clean[2] + clean[2];
  if (clean.length !== 6) return hex;
  const r = parseInt(clean.slice(0, 2), 16);
  const g = parseInt(clean.slice(2, 4), 16);
  const b = parseInt(clean.slice(4, 6), 16);
  return `rgba(${r},${g},${b},${alpha})`;
}

function sanitizeArbitraryValue(value: string): string | null {
  // Reject backslashes so CSS escapes (`u\\72l(...)`, `e\\78pression(...)`) cannot smuggle forbidden tokens.
  if (/[\\;{}\r\n]|<\/style|url\s*\(|expression\s*\(|@import/i.test(value)) return null;
  return value;
}

function resolveColorToken(token: string): string | null {
  let base = token;
  let alpha: number | null = null;
  const slashIdx = token.lastIndexOf('/');
  if (slashIdx > 0) {
    const aNum = Number(token.slice(slashIdx + 1));
    if (Number.isFinite(aNum)) {
      base = token.slice(0, slashIdx);
      alpha = Math.max(0, Math.min(1, aNum / 100));
    }
  }
  let resolved: string | null = null;
  if (base.startsWith('[') && base.endsWith(']')) {
    const inner = sanitizeArbitraryValue(base.slice(1, -1).replace(/_/g, ' '));
    if (inner && /^(#|rgb|hsl|oklch|var\(|color-mix\()/i.test(inner)) resolved = inner;
  } else if (hasOwn(COLOR_PALETTE, base)) {
    resolved = COLOR_PALETTE[base];
  }
  if (!resolved || typeof resolved !== 'string') return null;
  if (alpha !== null && resolved.startsWith('#')) return hexToRgba(resolved, alpha);
  return resolved;
}

function resolveSpacing(tok: string): string | null {
  if (tok === 'px') return '1px';
  if (tok === 'auto') return 'auto';
  if (tok === 'full') return '100%';
  if (tok === '1/2') return '50%';
  if (tok === '1/3') return '33.3333%';
  if (tok === '2/3') return '66.6667%';
  if (tok === '1/4') return '25%';
  if (tok === '3/4') return '75%';
  if (tok.startsWith('[') && tok.endsWith(']')) {
    return sanitizeArbitraryValue(tok.slice(1, -1).replace(/_/g, ' '));
  }
  if (/^\d+(\.\d+)?$/.test(tok)) {
    const n = parseFloat(tok);
    return `${n * 4}px`;
  }
  return null;
}

function escapeCssSelector(cls: string): string {
  return cls.replace(/([^a-zA-Z0-9_-])/g, '\\$1');
}

const STATIC_UTILITIES: Record<string, string> = {
  flex: 'display:flex',
  'inline-flex': 'display:inline-flex',
  grid: 'display:grid',
  block: 'display:block',
  'inline-block': 'display:inline-block',
  hidden: 'display:none',
  relative: 'position:relative',
  absolute: 'position:absolute',
  'inset-0': 'top:0;right:0;bottom:0;left:0',
  'flex-row': 'flex-direction:row',
  'flex-col': 'flex-direction:column',
  'flex-wrap': 'flex-wrap:wrap',
  'flex-1': 'flex:1 1 0%',
  'flex-auto': 'flex:1 1 auto',
  'flex-none': 'flex:none',
  'shrink-0': 'flex-shrink:0',
  grow: 'flex-grow:1',
  'items-start': 'align-items:flex-start',
  'items-center': 'align-items:center',
  'items-end': 'align-items:flex-end',
  'items-stretch': 'align-items:stretch',
  'items-baseline': 'align-items:baseline',
  'justify-start': 'justify-content:flex-start',
  'justify-center': 'justify-content:center',
  'justify-end': 'justify-content:flex-end',
  'justify-between': 'justify-content:space-between',
  'justify-around': 'justify-content:space-around',
  'justify-evenly': 'justify-content:space-evenly',
  'self-start': 'align-self:flex-start',
  'self-center': 'align-self:center',
  'self-end': 'align-self:flex-end',
  'place-items-center': 'place-items:center',
  'overflow-hidden': 'overflow:hidden',
  'overflow-visible': 'overflow:visible',
  'overflow-y-scroll': 'overflow-y:scroll',
  'object-cover': 'object-fit:cover',
  'object-contain': 'object-fit:contain',
  'aspect-square': 'aspect-ratio:1/1',
  'text-left': 'text-align:left',
  'text-center': 'text-align:center',
  'text-right': 'text-align:right',
  'font-sans': 'font-family:-apple-system,BlinkMacSystemFont,"Inter","Segoe UI",Roboto,sans-serif',
  'font-serif': 'font-family:"Noto Serif","Iowan Old Style",Georgia,serif',
  'font-mono': 'font-family:"Roboto Mono",ui-monospace,SFMono-Regular,Menlo,monospace',
  'font-light': 'font-weight:300',
  'font-normal': 'font-weight:400',
  'font-medium': 'font-weight:500',
  'font-semibold': 'font-weight:600',
  'font-bold': 'font-weight:700',
  'font-extrabold': 'font-weight:800',
  italic: 'font-style:italic',
  uppercase: 'text-transform:uppercase',
  lowercase: 'text-transform:lowercase',
  capitalize: 'text-transform:capitalize',
  underline: 'text-decoration:underline',
  'line-through': 'text-decoration:line-through',
  truncate: 'overflow:hidden;text-overflow:ellipsis;white-space:nowrap',
  'whitespace-nowrap': 'white-space:nowrap',
  'tabular-nums': 'font-variant-numeric:tabular-nums',
  'tracking-tighter': 'letter-spacing:-0.05em',
  'tracking-tight': 'letter-spacing:-0.025em',
  'tracking-normal': 'letter-spacing:0em',
  'tracking-wide': 'letter-spacing:0.04em',
  'tracking-wider': 'letter-spacing:0.08em',
  'tracking-widest': 'letter-spacing:0.14em',
  'leading-none': 'line-height:1',
  'leading-tight': 'line-height:1.15',
  'leading-snug': 'line-height:1.3',
  'leading-normal': 'line-height:1.45',
  'leading-relaxed': 'line-height:1.6',
  'text-xs': 'font-size:11px;line-height:1.35',
  'text-sm': 'font-size:13px;line-height:1.35',
  'text-base': 'font-size:15px;line-height:1.4',
  'text-lg': 'font-size:18px;line-height:1.3',
  'text-xl': 'font-size:20px;line-height:1.25',
  'text-2xl': 'font-size:24px;line-height:1.15',
  'text-3xl': 'font-size:30px;line-height:1.1',
  'text-4xl': 'font-size:36px;line-height:1.05',
  'text-5xl': 'font-size:46px;line-height:1',
  rounded: 'border-radius:6px',
  'rounded-sm': 'border-radius:4px',
  'rounded-md': 'border-radius:8px',
  'rounded-lg': 'border-radius:12px',
  'rounded-xl': 'border-radius:16px',
  'rounded-2xl': 'border-radius:20px',
  'rounded-3xl': 'border-radius:26px',
  'rounded-full': 'border-radius:9999px',
  'rounded-none': 'border-radius:0px',
  border: 'border:1px solid #DDD2C0',
  'border-0': 'border-width:0px',
  'border-2': 'border-width:2px;border-style:solid',
  'border-t': 'border-top:1px solid #DDD2C0',
  'border-r': 'border-right:1px solid #DDD2C0',
  'border-b': 'border-bottom:1px solid #DDD2C0',
  'border-l': 'border-left:1px solid #DDD2C0',
  'border-dashed': 'border-style:dashed',
  'border-dotted': 'border-style:dotted',
  'shadow-sm': 'box-shadow:0 1px 2px rgba(29,24,20,0.08)',
  shadow: 'box-shadow:0 2px 6px rgba(29,24,20,0.12)',
  'shadow-md': 'box-shadow:0 4px 12px rgba(29,24,20,0.14)',
  'shadow-lg': 'box-shadow:0 10px 24px rgba(29,24,20,0.18)',
  'shadow-inner': 'box-shadow:inset 0 1px 2px rgba(29,24,20,0.12)',
  'shadow-none': 'box-shadow:none',
};

function resolveUtilityRule(cls: string): string | null {
  if (hasOwn(STATIC_UTILITIES, cls)) return STATIC_UTILITIES[cls];

  let m: RegExpMatchArray | null;

  // Grid columns / rows / spans
  if ((m = cls.match(/^grid-cols-(\d+)$/))) return `grid-template-columns:repeat(${m[1]},minmax(0,1fr))`;
  if ((m = cls.match(/^grid-rows-(\d+)$/))) return `grid-template-rows:repeat(${m[1]},minmax(0,1fr))`;
  if ((m = cls.match(/^col-span-(\d+)$/))) return `grid-column:span ${m[1]} / span ${m[1]}`;
  if ((m = cls.match(/^row-span-(\d+)$/))) return `grid-row:span ${m[1]} / span ${m[1]}`;

  // Line clamp
  if ((m = cls.match(/^line-clamp-(\d+)$/))) {
    return `display:-webkit-box;-webkit-line-clamp:${m[1]};-webkit-box-orient:vertical;overflow:hidden`;
  }

  // Spacing: padding, margin, gap, inset
  if ((m = cls.match(/^(-)?(p|px|py|pt|pr|pb|pl|m|mx|my|mt|mr|mb|ml|gap-x|gap-y|gap|inset-x|inset-y|inset|top|right|bottom|left)-(.+)$/))) {
    const neg = m[1] ? '-' : '';
    const prefix = m[2];
    const val = resolveSpacing(m[3]);
    if (!val) return null;
    const v = val === 'auto' ? 'auto' : `${neg}${val}`;
    switch (prefix) {
      case 'p': return `padding:${v}`;
      case 'px': return `padding-left:${v};padding-right:${v}`;
      case 'py': return `padding-top:${v};padding-bottom:${v}`;
      case 'pt': return `padding-top:${v}`;
      case 'pr': return `padding-right:${v}`;
      case 'pb': return `padding-bottom:${v}`;
      case 'pl': return `padding-left:${v}`;
      case 'm': return `margin:${v}`;
      case 'mx': return `margin-left:${v};margin-right:${v}`;
      case 'my': return `margin-top:${v};margin-bottom:${v}`;
      case 'mt': return `margin-top:${v}`;
      case 'mr': return `margin-right:${v}`;
      case 'mb': return `margin-bottom:${v}`;
      case 'ml': return `margin-left:${v}`;
      case 'gap': return `gap:${v}`;
      case 'gap-x': return `column-gap:${v}`;
      case 'gap-y': return `row-gap:${v}`;
      case 'inset': return `top:${v};right:${v};bottom:${v};left:${v}`;
      case 'inset-x': return `left:${v};right:${v}`;
      case 'inset-y': return `top:${v};bottom:${v}`;
      case 'top': return `top:${v}`;
      case 'right': return `right:${v}`;
      case 'bottom': return `bottom:${v}`;
      case 'left': return `left:${v}`;
    }
  }

  // Width / Height / Size
  if ((m = cls.match(/^(w|h|size|min-w|max-w|min-h|max-h)-(.+)$/))) {
    const val = resolveSpacing(m[2]);
    if (!val) return null;
    if (m[1] === 'w') return `width:${val}`;
    if (m[1] === 'h') return `height:${val}`;
    if (m[1] === 'size') return `width:${val};height:${val}`;
    if (m[1] === 'min-w') return `min-width:${val}`;
    if (m[1] === 'max-w') return `max-width:${val}`;
    if (m[1] === 'min-h') return `min-height:${val}`;
    if (m[1] === 'max-h') return `max-height:${val}`;
  }

  // Rounded arbitrary
  if ((m = cls.match(/^rounded-\[([^\]]+)\]$/))) {
    const v = sanitizeArbitraryValue(m[1].replace(/_/g, ' '));
    return v ? `border-radius:${v}` : null;
  }

  // Text size arbitrary or color
  if ((m = cls.match(/^text-(.+)$/))) {
    const tok = m[1];
    if (/^\[\d/.test(tok) && tok.endsWith(']')) {
      const v = sanitizeArbitraryValue(tok.slice(1, -1));
      if (v) return `font-size:${v}`;
    }
    const col = resolveColorToken(tok);
    if (col) return `color:${col}`;
  }

  // Background color or arbitrary gradient
  if ((m = cls.match(/^bg-(.+)$/))) {
    const tok = m[1];
    if (tok.startsWith('[linear-gradient(') || tok.startsWith('[radial-gradient(') || tok.startsWith('[conic-gradient(')) {
      const v = sanitizeArbitraryValue(tok.slice(1, -1).replace(/_/g, ' '));
      return v ? `background:${v}` : null;
    }
    const col = resolveColorToken(tok);
    if (col) return `background-color:${col}`;
  }

  // Border color
  if ((m = cls.match(/^border-(.+)$/))) {
    const col = resolveColorToken(m[1]);
    if (col) return `border-color:${col}`;
  }

  // Opacity
  if ((m = cls.match(/^opacity-(\d+)$/))) {
    const n = Math.max(0, Math.min(100, parseInt(m[1], 10)));
    return `opacity:${n / 100}`;
  }

  // Z-index
  if ((m = cls.match(/^z-(\d+)$/))) {
    return `z-index:${m[1]}`;
  }

  return null;
}

export function compileUtilityCss(classNames: Iterable<string>): { css: string; count: number } {
  const seen = new Set<string>();
  const rules: string[] = [];
  for (const raw of classNames) {
    const cls = raw.trim();
    if (!cls || seen.has(cls)) continue;
    seen.add(cls);
    const decl = resolveUtilityRule(cls);
    if (decl) {
      rules.push(`.${escapeCssSelector(cls)} { ${decl}; }`);
    }
  }
  return { css: rules.join('\n'), count: rules.length };
}

export function extractClassNamesFromHtml(html: string): Set<string> {
  const classes = new Set<string>();
  const re = /\bclass\s*=\s*"([^"]*)"/g;
  let m: RegExpExecArray | null;
  while ((m = re.exec(html)) !== null) {
    for (const tok of m[1].split(/\s+/)) {
      if (tok) classes.add(tok);
    }
  }
  return classes;
}

// ---- VNode -> HTML Serializer ----

function serializeVNode(
  node: VNodeChild,
  state: { count: number; classes: Set<string>; diagnostics: JsxCompileDiagnostic[] },
  depth: number,
  inSvg: boolean,
): string {
  if (node === null || node === undefined || typeof node === 'boolean') return '';
  if (typeof node === 'string' || typeof node === 'number') return escapeText(String(node));
  if (Array.isArray(node)) {
    return node.map((c) => serializeVNode(c, state, depth, inSvg)).join('');
  }
  if (typeof node !== 'object' || !('tag' in node)) {
    throw new Error(`JSX rendered an unsupported value (${Object.prototype.toString.call(node)}).`);
  }

  if (depth > MAX_TREE_DEPTH) {
    throw new Error(`JSX tree exceeded maximum nesting depth (${MAX_TREE_DEPTH}).`);
  }
  state.count++;
  if (state.count > MAX_VNODES) {
    throw new Error(`JSX tree exceeded ${MAX_VNODES} nodes (Android widget cap is 250 rendered nodes).`);
  }

  if (node.tag === FRAGMENT) {
    return node.children.map((c) => serializeVNode(c, state, depth + 1, inSvg)).join('');
  }

  if (typeof node.tag === 'function') {
    const next = node.tag({ ...node.props, children: node.children.length === 1 ? node.children[0] : node.children });
    return serializeVNode(next, state, depth + 1, inSvg);
  }

  const tagName = String(node.tag);
  if (!/^[a-zA-Z][a-zA-Z0-9-]*$/.test(tagName)) {
    throw new Error(`Invalid JSX tag name \`${tagName}\`.`);
  }
  if (FORBIDDEN_TAGS.has(tagName.toLowerCase())) {
    throw new Error(`Forbidden JSX tag <${tagName}>: only safe HTML/SVG markup is allowed.`);
  }
  const nextInSvg = inSvg || tagName.toLowerCase() === 'svg';
  const attrs: string[] = [];

  for (const [rawKey, rawVal] of Object.entries(node.props || {})) {
    if (rawKey === 'children' || rawKey === 'key' || rawKey === 'ref') continue;
    if (rawVal === null || rawVal === undefined || rawVal === false) continue;

    // Alloy shorthand attrs (including onTap/visible aliases) are checked BEFORE the on* rejection
    if (hasOwn(ALLOY_SHORTHAND_ATTRS, rawKey)) {
      const attrName = ALLOY_SHORTHAND_ATTRS[rawKey];
      // Reject JS functions passed to onTap/touch — only string actions are allowed
      if (typeof rawVal === 'function') {
        state.diagnostics.push({
          severity: 'error',
          message: `JS function in \`${rawKey}={...}\` cannot execute on Android.`,
          hint: 'Pass a string action instead, or use compile-time helpers: toggle("name"), setState("name", value), emit("event"), whenAction(cond, action), chain(a, b).',
        });
        continue;
      }
      attrs.push(`${attrName}="${escapeAttr(rawVal === true ? 'true' : String(rawVal))}"`);
      continue;
    }

    if (/^on[A-Z]/.test(rawKey)) {
      state.diagnostics.push({
        severity: 'error',
        message: `Event prop \`${rawKey}\` cannot execute on Android.`,
        hint: 'Replace with `touch="..."` / `onTap="..."` (e.g. `onTap={toggle("focus_mode")}`) or string actions.',
      });
      continue;
    }

    if (!/^[a-zA-Z_:][a-zA-Z0-9_.:-]*$/.test(rawKey) || /^on/i.test(rawKey)) {
      throw new Error(`Invalid JSX attribute name \`${rawKey}\`.`);
    }

    if (rawKey === 'className' || rawKey === 'class') {
      const clsStr = String(rawVal).trim();
      if (clsStr) {
        for (const tok of clsStr.split(/\s+/)) state.classes.add(tok);
        attrs.push(`class="${escapeAttr(clsStr)}"`);
      }
      continue;
    }

    if (rawKey === 'style') {
      const cssStr = serializeStyleObject(rawVal as Record<string, unknown> | string);
      if (cssStr) attrs.push(`style="${escapeAttr(cssStr)}"`);
      continue;
    }

    if (rawKey === 'src' && tagName.toLowerCase() === 'img' && (String(rawVal).includes('$') || String(rawVal).includes('{{'))) {
      attrs.push(`data-src="${escapeAttr(String(rawVal))}"`);
      continue;
    }

    let attrName = rawKey;
    if (nextInSvg && hasOwn(SVG_ATTR_MAP, rawKey)) {
      attrName = SVG_ATTR_MAP[rawKey];
    } else if (!rawKey.startsWith('data-') && !rawKey.startsWith('aria-') && !nextInSvg && /[A-Z]/.test(rawKey)) {
      attrName = camelToKebab(rawKey);
    }

    if (rawVal === true) {
      attrs.push(`${attrName}="true"`);
    } else {
      attrs.push(`${attrName}="${escapeAttr(String(rawVal))}"`);
    }
  }

  const attrStr = attrs.length ? ' ' + attrs.join(' ') : '';
  if (VOID_TAGS.has(tagName.toLowerCase()) && !nextInSvg) {
    return `<${tagName}${attrStr}>`;
  }

  const inner = node.children.map((c) => serializeVNode(c, state, depth + 1, nextInSvg)).join('');
  if (!inner && nextInSvg && tagName.toLowerCase() !== 'svg') {
    return `<${tagName}${attrStr}/>`;
  }
  return `<${tagName}${attrStr}>${inner}</${tagName}>`;
}

/**
 * Compile Alloy JSX/TSX source (plus optional custom CSS) into clean HTML + CSS
 * ready for Alloy's DOM->vwgt-2 compiler.
 */
export function compileJsxToHtml(jsxSource: string, extraCss = ''): JsxCompileResult {
  if (typeof jsxSource !== 'string') {
    const message = 'JSX source must be a string';
    return {
      ok: false,
      html: '',
      css: extraCss,
      utilityCss: '',
      utilityClassCount: 0,
      vnodeCount: 0,
      diagnostics: [{ severity: 'error', message }],
      error: message,
    };
  }

  let prepared: { code: string; diagnostics: JsxCompileDiagnostic[] };
  try {
    prepared = prepareTranspiledCode(jsxSource);
  } catch (err) {
    const message = err instanceof Error ? err.message : String(err);
    return {
      ok: false,
      html: '',
      css: extraCss,
      utilityCss: '',
      utilityClassCount: 0,
      vnodeCount: 0,
      diagnostics: [{ severity: 'error', message: `JSX syntax error: ${message}` }],
      error: `JSX syntax error: ${message}`,
    };
  }

  // Run the forbidden-API scan on the transpiled JS: JSX text has already become string
  // literals, so labels like <div>Image</div> or <div>fetch(1)</div> never false-positive.
  let staticDiagnostics: JsxCompileDiagnostic[];
  try {
    staticDiagnostics = checkForbiddenRuntimePatterns(prepared.code);
  } catch (err) {
    const message = err instanceof Error ? err.message : String(err);
    return {
      ok: false,
      html: '',
      css: extraCss,
      utilityCss: '',
      utilityClassCount: 0,
      vnodeCount: 0,
      diagnostics: [{ severity: 'error', message }],
      error: message,
    };
  }
  const fatalStatic = staticDiagnostics.find((d) => d.severity === 'error');
  if (fatalStatic) {
    return {
      ok: false,
      html: '',
      css: extraCss,
      utilityCss: '',
      utilityClassCount: 0,
      vnodeCount: 0,
      diagnostics: [...staticDiagnostics, ...prepared.diagnostics],
      error: fatalStatic.message + (fatalStatic.hint ? ` ${fatalStatic.hint}` : ''),
    };
  }

  const h = (
    tag: VNode['tag'],
    props: Record<string, unknown> | null,
    ...children: VNodeChild[]
  ): VNode => ({
    tag,
    props: props || {},
    children,
  });

  const primitives = makePrimitives(h);
  const components = makeComponents(h, primitives);
  const allScope = { ...primitives, ...components };
  const diagnostics: JsxCompileDiagnostic[] = [...staticDiagnostics, ...prepared.diagnostics];

  try {
    const shadowGlobals = [
      // Shadow dangerous / runtime-only browser globals inside widget JSX
      'window', 'document', 'globalThis', 'self', 'fetch', 'XMLHttpRequest',
      'WebSocket', 'EventSource', 'localStorage', 'sessionStorage', 'setTimeout', 'setInterval',
      'requestAnimationFrame', 'Function', 'eval', 'Reflect', 'Proxy', 'navigator', 'location', 'Image', 'Worker',
      'SharedWorker', 'ServiceWorker', 'indexedDB', 'crypto', 'URL', 'Blob', 'WebAssembly', 'process',
      'importScripts', 'self', 'top', 'parent', 'frames', 'Atomics', 'SharedArrayBuffer', 'require',
    ];
    const scopeNames = [
      '__h', '__Frag', '__AlloyWidget',
      ...Object.keys(allScope),
      ...shadowGlobals,
    ];
    const scopeValues = [
      h, FRAGMENT, primitives.Widget,
      ...Object.values(allScope),
      ...shadowGlobals.map(() => undefined),
    ];

    // The outer function stays sloppy so `eval` can be shadowed as a parameter (strict mode forbids
    // binding the name `eval`); the inner IIFE restores strict execution for user code.
    // eslint-disable-next-line no-new-func
    const runner = new Function(...scopeNames, `return (function(){\n'use strict';\n${prepared.code}\n})();`);
    const rootVNode = runner(...scopeValues) as VNodeChild;

    const state = { count: 0, classes: new Set<string>(), diagnostics };
    let html = serializeVNode(rootVNode, state, 0, false);

    const runtimeFatal = state.diagnostics.find((d) => d.severity === 'error');
    if (runtimeFatal) {
      return {
        ok: false,
        html: '',
        css: extraCss,
        utilityCss: '',
        utilityClassCount: 0,
        vnodeCount: state.count,
        diagnostics: state.diagnostics,
        error: runtimeFatal.message + (runtimeFatal.hint ? ` ${runtimeFatal.hint}` : ''),
      };
    }

    // Extract <style data-alloy-tokens="true"> blocks emitted by <Tokens> and move their
    // content into the CSS output (the HTML compiler skips <style> tags).
    let tokensCss = '';
    html = html.replace(/<style data-alloy-tokens="true">([\s\S]*?)<\/style>/g, (_m, inner) => {
      const unescaped = String(inner)
        .replace(/&lt;/g, '<')
        .replace(/&gt;/g, '>')
        .replace(/&amp;/g, '&');
      tokensCss += (tokensCss ? '\n' : '') + unescaped;
      return '';
    });

    const util = compileUtilityCss(state.classes);
    const combinedCss = [tokensCss, util.css, extraCss.trim()].filter(Boolean).join('\n\n');

    return {
      ok: true,
      html,
      css: combinedCss,
      utilityCss: util.css,
      utilityClassCount: util.count,
      vnodeCount: state.count,
      diagnostics: state.diagnostics,
    };
  } catch (err) {
    const message = err instanceof Error ? err.message : String(err);
    diagnostics.push({ severity: 'error', message: `JSX render error: ${message}` });
    return {
      ok: false,
      html: '',
      css: extraCss,
      utilityCss: '',
      utilityClassCount: 0,
      vnodeCount: 0,
      diagnostics,
      error: `JSX render error: ${message}`,
    };
  }
}

export const ALLOY_JSX_SPEC_ADDENDUM = `
COMPILE-TIME JSX/TSX MODE (Zero JS on Android — evaluated once in browser -> HTML+CSS -> vwgt-2 Skia):
- Write pure, stateless JSX/TSX components with \`export default function Widget() { return (<Widget ...>...</Widget>); }\`.
- Pre-injected primitives (no imports needed): <Widget>, <Global>, <State>, <Api>, <Flow>, <Clock>, <Timer>, <Each>, <Pager>, <Page>, <Chart>, <Heatmap>, <Qr>, <Shader>, <Progress>, <Icon>, <Visualizer>, <Calendar>, <Shape>, <Scene>, plus formula helpers \`f('df("HH:mm")')\` -> \`$df("HH:mm")$\` and \`expr('api.github.stargazers_count | compact')\` -> \`{{ ... }}\`.
- Composable built-in components (no imports needed): <Tokens>, <AnalogClock>, <DigitalClock>, <FlipClock>, <WorldClock>, <WeatherIcon>, <WeatherForecast>, <Agenda>, <MediaPlayer>, <AlbumArtwork>, <AudioVisualizer>, <BatteryGauge>, <ActivityRing>, <Countdown>, <Stopwatch>, <ProgressBar>, <CircularProgress>, <Carousel>, <DynamicList>, <GlassPanel>, <Particles>/<ParticleLayer>, <ShaderLayer>, <SceneController>. Use \`tok('accent')\` -> \`var(--accent)\` or \`tok('colors.accent', '#B8501A')\` -> \`var(--tok-colors-accent, #B8501A)\` for design tokens.
- Design tokens: <Tokens colors={{ accent: '#B8501A' }} spacing={{ md: '14px' }} dark={{ surface: '#14171D' }} dynamic="material-you|wallpaper" exposeGlobals={false} /> emits :root CSS variables (--tok-<group>-<key> and --<key>). Dark overrides resolve via $if(si(dark)=1, "<dark>", "<light>")$. Dynamic color tokens resolve via $sc(accent, ...)$ / $sc(wall_primary, ...)$.
- Particles: <ParticleLayer emitter="snow|rain|stars|embers|bubbles|confetti|fireflies|flow_field|custom" count={48} shape="circle|line|star|square|ring" colors={['#fff']} gyro touch="none|attract|repel|burst" audio bounce fade seed={1337} blend="normal" /> compiles to a native particle layer (max 2 per doc, 4-120 particles each).
- Data: declare each connection in the source with \`<Api id="gh" url="https://api.github.com/repos/o/r" headers={['Authorization']} sample={{ stargazers_count: 12 }} />\`, then read it with \`f('api("gh","stargazers_count")')\` or \`source="api.gh.items"\`. \`sample\` is preview data only; header values are entered on the phone. A \`*\` path segment flattens arrays (\`api.gh.*.days\`).
- State: <State name="mode" default="idle" type="text" scope="widget|scene" persist={true} /> declares scoped state. Scene-scoped state is shared across widgets via $sv(name)$ / {{ scene.name }}. Widget-scoped state uses $gv(name)$ / {{ state.name }}.
- Logic: \`<Flow on="$bi(charging)$" if="$bi(charging)=1$" do="set_global:mode:charging; api_call:home" />\` runs \`do\` when the \`on\` value changes and \`if\` holds (up to 8 flows). Use \`on="event:my_event"\` to fire on named events emitted via \`emit_event:my_event\`. \`do\` takes touch actions that need no tap (set/toggle/cycle/math_global, set/toggle/cycle/math_scene_var, emit_event, counter_*, timer_*, media, api_call, refresh, broadcast).
- Action helpers (compile-time string builders): \`toggle(name, scope?)\`, \`setState(name, value, scope?)\`, \`mathState(name, expr, scope?)\`, \`cycleState(name, options, scope?)\`, \`emit(event, payload?)\`, \`whenAction(cond, action)\`, \`chain(...actions)\`, \`stateVar(name, fallback?)\`.
- Universal shorthand props on any element: \`touch\` / \`onTap\`, \`haptic\`, \`blurBehind\`, \`texture\`, \`textureAlpha\`, \`rot\`, \`vis\` / \`visible\`, \`when\`, \`anim\`, \`fit\`, \`arc\`, \`arcStart\`, \`blend\`, \`clip\`, \`name\`.
- Conditional actions: \`onTap={whenAction('bi(level)<20', setState('alert', 'low', 'scene'))}\` compiles to \`if:bi(level)<20?set_scene_var:alert:low\`.
- Offline Tailwind utility classes work out of the box (flex, grid, grid-cols-*, gap-*, p-*, px-*, py-*, m-*, w-*, h-*, rounded-*, bg-*, text-*, font-*, border-*, shadow-*, opacity-*, arbitrary values like bg-[#FCF9F2] or p-[14px]).
- Use JS \`.map()\` / \`Array.from()\` ONLY for compile-time static geometry (e.g., 60 clock ticks, reusable <MetricCard /> components).
- FORBIDDEN: React hooks (useState, useEffect, useRef, ...), JS event handlers (onClick, onChange, ...), fetch(), setInterval(), window/document. Use <Global />, <State />, touch="...", and live $...$ / {{ ... }} formulas for Android runtime behavior.
`.trim();

// Re-export the component factory and token helpers for external consumers.
export { makeComponents, tok, buildTokensCss } from './jsx-components.ts';
export type { TokensProps, TokenGroups } from './jsx-components.ts';

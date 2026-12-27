/**
 * Public entry point for Alloy's framework-free engine.
 * Shared by Studio (React), Home/Gallery (vanilla TS), CLI (alloy-render), and tests (Vitest + parity).
 */
export * from './core.js';
export {
  compileJsxToHtml,
  compileUtilityCss,
  extractClassNamesFromHtml,
  ALLOY_JSX_SPEC_ADDENDUM,
  makeComponents,
  tok,
  buildTokensCss,
  type JsxCompileDiagnostic,
  type JsxCompileResult,
  type TokensProps,
  type TokenGroups,
} from './jsx-compiler.ts';
export { JSX_PRESETS, PRESET_DOES, type JsxPreset, type PresetDoes } from './jsx-presets.ts';
export { htmlToJsx } from './html-to-jsx.ts';

import { compileHtmlToWidgetDoc, PRESETS, loadCustomPresets, prepareExportDoc } from './core.js';
import { compileJsxToHtml, compileUtilityCss, extractClassNamesFromHtml } from './jsx-compiler.ts';
import { JSX_PRESETS } from './jsx-presets.ts';

export interface UnifiedCompileInput {
  mode: 'html' | 'jsx';
  html: string;
  jsx: string;
  css: string;
  w: number;
  h: number;
  name?: string;
  id?: string;
  kind?: string;
  screens?: number;
  defaultScreen?: number;
}

/**
 * Compiles either raw HTML+CSS (with automatic utility-class CSS support if Tailwind classes are present!)
 * OR compile-time JSX/TSX -> HTML+CSS -> native vwgt-2 Skia IR.
 */
export function compileSourceToWidgetDoc(input: UnifiedCompileInput) {
  if (input.mode === 'jsx') {
    const jsxRes = compileJsxToHtml(input.jsx, input.css);
    if (!jsxRes.ok) {
      return {
        ok: false as const,
        jsxRes,
        compileRes: null,
        compiledHtml: '',
        compiledCss: input.css,
      };
    }
    const compileRes = compileHtmlToWidgetDoc(jsxRes.html, jsxRes.css, {
      w: input.w,
      h: input.h,
      name: input.name,
      id: input.id,
      kind: input.kind,
      screens: input.screens,
      defaultScreen: input.defaultScreen,
    });
    const jsxWarnings = jsxRes.diagnostics
      .filter((d) => d.severity === 'warning')
      .map((d) => d.message);
    if (jsxWarnings.length) {
      compileRes.warnings = [...jsxWarnings, ...(compileRes.warnings || [])];
    }
    return {
      ok: true as const,
      jsxRes,
      compileRes,
      compiledHtml: jsxRes.html,
      compiledCss: jsxRes.css,
    };
  }

  // Also allow offline Tailwind utility classes inside plain HTML mode without breaking custom CSS!
  const classes = extractClassNamesFromHtml(input.html);
  const util = compileUtilityCss(classes);
  const effectiveCss = util.css ? `${util.css}\n\n${input.css || ''}` : (input.css || '');
  const compileRes = compileHtmlToWidgetDoc(input.html, effectiveCss, {
    w: input.w,
    h: input.h,
    name: input.name,
    id: input.id,
    kind: input.kind,
    screens: input.screens,
    defaultScreen: input.defaultScreen,
  });
  return {
    ok: true as const,
    jsxRes: null,
    compileRes,
    compiledHtml: input.html,
    compiledCss: effectiveCss,
  };
}

/**
 * Returns every built-in preset (HTML + JSX showcases) plus user-saved custom presets,
 * ensuring JSX presets also have pre-compiled `html`/`css` for gallery thumbnails.
 */
export function getAllPresetsWithCompiledJsx() {
  const custom = loadCustomPresets();
  const compiledJsx = JSX_PRESETS.map((p) => {
    const res = compileJsxToHtml(p.jsx, p.css);
    return {
      ...p,
      html: res.ok ? res.html : '',
      compiledCss: res.ok ? res.css : p.css,
    };
  });
  return {
    htmlPresets: PRESETS,
    jsxPresets: compiledJsx,
    customPresets: custom,
    all: [...PRESETS, ...compiledJsx, ...custom],
  };
}

/**
 * The id of the built-in JSX preset that `exportDoc` (a `prepareExportDoc(doc, true)` result) is an unchanged
 * copy of, or null. The Android app ships these presets, so a send link can name the id (`#p=<id>`) instead of
 * carrying the whole document. Edited or custom widgets return null and keep the full `#w=` link.
 */
export function builtinPresetIdFor(exportDoc: { id?: string; name?: string; w?: number; h?: number } | null): string | null {
  const p = JSX_PRESETS.find((x) => x.name === exportDoc?.name && x.w === exportDoc?.w && x.h === exportDoc?.h);
  if (!p || p.portableLink || !exportDoc) return null;
  const res = compileSourceToWidgetDoc({ mode: 'jsx', html: '', jsx: p.jsx, css: p.css, w: p.w, h: p.h, name: p.name, id: exportDoc.id, kind: p.kind });
  if (!res.ok || !res.compileRes) return null;
  return JSON.stringify(prepareExportDoc(res.compileRes.doc, true)) === JSON.stringify(exportDoc) ? p.id : null;
}
export * from './icons.ts';
export * from './icon-palettes.ts';
export * from './theme.ts';
export * from './looks.ts';
export { renderWallpaper, resolveRecipe, scenes, type Recipe } from './wallpapers.ts';
export * from './icon-style.ts';

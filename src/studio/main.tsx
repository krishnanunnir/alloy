import React from 'react';
import { createRoot } from 'react-dom/client';
import * as Engine from '../engine/index.ts';
import { App } from './App.tsx';
import './studio.css';

// Expose headless CLI bridge for scripts/alloy-render.mjs (CDP automation)
const state = Engine.getEngineState();
const w = window as any;
w.__alloyEngine = Engine;
let cachedPresets: unknown[] | null = null;
Object.defineProperty(w, 'PRESETS', {
  configurable: true,
  enumerable: true,
  get() {
    if (!cachedPresets) {
      cachedPresets = [
        ...Engine.PRESETS,
        ...Engine.JSX_PRESETS.map((p) => {
          const compiled = Engine.compileJsxToHtml(p.jsx, p.css);
          return { ...p, html: compiled.html, css: compiled.css };
        }),
      ];
    }
    return cachedPresets;
  },
});
w.VWGT2_LIMITS = Engine.VWGT2_LIMITS;
w.ensureDocumentFontsLoaded = Engine.ensureDocumentFontsLoaded;
w.compileHtmlToWidgetDoc = Engine.compileHtmlToWidgetDoc;
w.compileJsxToHtml = Engine.compileJsxToHtml;
w.compileSourceToWidgetDoc = Engine.compileSourceToWidgetDoc;
w.validateImportedDoc = Engine.validateImportedDoc;
w.prepareExportDoc = Engine.prepareExportDoc;
w.buildVwgtZipBytes = Engine.buildVwgtZipBytes;
w.renderNativeCanvas = Engine.renderNativeCanvas;
w.setWallpaperScroll = Engine.setWallpaperScroll;

Object.defineProperties(w, {
  doc: { configurable: true, get: () => state.doc, set: (v) => { state.doc = v; } },
  sim: { configurable: true, get: () => state.sim },
  widgetHtml: { configurable: true, get: () => state.widgetHtml, set: (v) => { state.widgetHtml = v; } },
  widgetCss: { configurable: true, get: () => state.widgetCss, set: (v) => { state.widgetCss = v; } },
  widgetW: { configurable: true, get: () => state.widgetW, set: (v) => { state.widgetW = v; } },
  widgetH: { configurable: true, get: () => state.widgetH, set: (v) => { state.widgetH = v; } },
  zoom: { configurable: true, get: () => state.zoom, set: (v) => { state.zoom = v; } },
  lastRenderStats: { configurable: true, get: () => state.lastRenderStats },
});

const rootEl = document.getElementById('root');
if (rootEl) {
  createRoot(rootEl).render(
    <React.StrictMode>
      <App />
    </React.StrictMode>,
  );
}

export const PRESETS: any[];
export const API_TEMPLATES: any[];
export const SPEC_SECTIONS: any[];
export const VWGT2_LIMITS: {
  maxNodes: number;
  maxDepth: number;
  maxPathOps: number;
  maxTotalPathOps: number;
  maxBlurs: number;
  maxBlurDp: number;
  maxShaders: number;
  maxRepeat: number;
  maxPagerPages: number;
  targetBytes: number;
  hardBytes: number;
  maxFonts: number;
  maxFontBytes: number;
  maxTotalFontBytes: number;
};
export const BUILTIN_SHADER_NAMES: string[];
export const SHADER_GLSL_BODIES: Record<string, string>;
export const HANDLED_CSS_PROPS: Set<string>;
export const BAKED_CSS_PROPS: Set<string>;
export const STORAGE_KEY: string;
export const CUSTOM_PRESETS_KEY: string;

export function newId(prefix: string): string;
export function sizeLabel(w: number, h: number): string;
export function esc(s: unknown): string;

export function evalTpl(str: string, extraGlobals?: any, depth?: number): string;
export function evalFormulaExpr(expr: string, extraGlobals?: any, localVars?: any, depth?: number): any;
export function toCssColor(raw: string, fallback?: string): string;
export function toCssColorAlpha(raw: string, alpha01: number): string;

export function prepareExportDoc(widgetDoc: any, compact?: boolean): any;
export function validateImportedDoc(parsed: any, bundledFonts?: Record<string, string>): any;
export function importKustomPresetJson(obj: any, bundledFonts?: Record<string, string>): any;

export function buildVwgtZipBytes(jsonText: string): Uint8Array;
export function extractWidgetJsonFromZipBytes(bytes: Uint8Array): Promise<string>;
export function extractZipPackageFromBytes(bytes: Uint8Array): Promise<{ jsonText: string; fonts: Record<string, string> }>;
export function encodeDocPayload(widgetDoc: any): Promise<string>;
export function decodeWidgetPayload(rawInput: string): Promise<any>;
export function buildSendInfo(exportDoc: any, presetId?: string | null): Promise<{ name: string; size: string; link: string; deepLink: string; note: string }>;
export function buildKomponentFromDoc(targetDoc?: any): any;

export function flattenJsonFields(obj: any, maxFields?: number): any[];
export function detectUsedApis(widgetDoc: any): string[];
export function lookupJsonNode(obj: any, pathStr: string): any;
export function lookupJsonPath(obj: any, pathStr: string): string;

export function extractFontFaces(cssText: string, localFonts?: any, warnOnce?: (m: string) => void): any;
export function resolveCompiledFontFamily(csFontFamily: string, embeddedFontNames?: string[]): string;
export function ensureDocumentFontsLoaded(targetDoc: any): void;
export function measureDocBytesWithoutFonts(targetDoc: any): number;
export function measureFontsBytes(fontsMap: any): number;
export function fontCss(layer: any, bold?: boolean, italic?: boolean, scale?: number, extraGlobals?: any): string;
export function sanitizeFontFamily(raw: string): string;
export function normalizeFontBase64(raw: string): string;
export function bytesToBase64(bytes: Uint8Array): string;
export function detectFontFormat(bytes: Uint8Array): string | null;

export function docHasLiveMotion(node: any): boolean;
export function docHasLiveShader(node: any): boolean;
export function execSingleTap(t: any, defaultPagerSlot?: number): string;
export function setFlowListener(fn: ((flow: { id: string; on: string; if?: string }, messages: string[]) => void) | null): void;
export function runDocFlows(): void;

export function sanitizeUserHtml(rawHtml: string): string;
export function sanitizeUserCss(rawCss: string): string;
export function scheduleBakePass(jobs: any[], onDone: () => void): void;
export function compileHtmlToWidgetDoc(htmlInput: string, cssInput: string, opts?: any): any;
export function resolveSvgGradientUrl(paintAttr: string, svg: Element, svgColor: string, box: { x: number; y: number; w: number; h: number }, vb: { w: number; h: number; vx: number; vy: number }): any;
export function compileHtmlToWidgetDocAsync(htmlInput: string, cssInput: string, opts?: any): Promise<any>;
export function decompileDocToHtml(wDoc: any): { html: string; css: string };

export function renderNativeCanvas(target?: HTMLCanvasElement): void;
export function setWallpaperScroll(v: number): void;
export function pushToLanPhone(baseUrlArg?: string, tokenArg?: string, onStatus?: (msg: string) => void): Promise<{ ok: boolean; message: string; data?: any }>;

export function getAlloyAiSpecText(): string;

export function loadCustomPresets(): any[];
export function saveCustomPresets(list?: any[]): any[];
export function saveWorkspaceState(extra?: Record<string, any>): void;
export function readWorkspaceState(): any;
export function withPresetDoc<T>(presetOrId: any, zoomFor: (w: number, h: number) => number, fn: (p: any, doc: any) => T): T | null;
export function listGalleryWidgets(extraPresets?: any[]): any[];
export function paintPresetToCanvas(canvas: HTMLCanvasElement, presetOrId: any, maxW: number, maxH: number): void;

export interface AlloyEngineState {
  doc: any;
  sim: any;
  apiConns: any[];
  studioFonts: Record<string, { b64: string; bytes: number; fmt: string }>;
  customPresets: any[];
  widgetHtml: string;
  widgetCss: string;
  widgetW: number;
  widgetH: number;
  activePresetId: string;
  zoom: number;
  playMode: boolean;
  roundTripWidgetId: string | null;
  renderedBoxes: any[];
  renderedScrollBoxes: any[];
  simScrollOffsets: Record<string, number>;
  lastRenderStats: { nodes: number; blurs: number; pathOps: number; shaders: number };
}

export function getEngineState(): AlloyEngineState;
export function setState(nextDoc?: any, nextSim?: any, nextApis?: any): void;

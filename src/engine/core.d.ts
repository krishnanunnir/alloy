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
export function sizeLabel(w: number, h: number, kind?: 'widget' | 'wallpaper'): string;
export function esc(s: unknown): string;

export function evalTpl(str: string, extraGlobals?: any, depth?: number): string;
export function evalFormulaExpr(expr: string, extraGlobals?: any, localVars?: any, depth?: number): any;
export function applyMathExpression(current: any, expr: string): number;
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
export function formatTouchPart(t: any): string;
export function parseDataTouch(raw: string, hapticAttr?: boolean): any;
export function parseDataAnim(raw: string): any[];
export function setFlowListener(fn: ((flow: { id: string; on: string; if?: string }, messages: string[]) => void) | null): void;
export function runDocFlows(): void;

export function sanitizeUserHtml(rawHtml: string): string;
export function sanitizeUserCss(rawCss: string): string;
export function scheduleBakePass(jobs: any[], onDone: () => void): void;
export function isLoadableImageUrl(url: unknown): boolean;
export function compileHtmlToWidgetDoc(htmlInput: string, cssInput: string, opts?: any): any;
export function resolveSvgGradientUrl(paintAttr: string, svg: Element, svgColor: string, box: { x: number; y: number; w: number; h: number }, vb: { w: number; h: number; vx: number; vy: number }): any;
export function compileHtmlToWidgetDocAsync(htmlInput: string, cssInput: string, opts?: any): Promise<any>;
export function decompileDocToHtml(wDoc: any): { html: string; css: string };

// Wave 2C: graphics & typography parity exports
export function parseBbCode(input: string): any[];
export function mapBlendMode(b: string): string;
export function applyTextExtras(ctx: any, layer: any): void;
export function parseSceneConfig(raw: any, fallbackColor?: string, fallbackDur?: any, fallbackFps?: any, fallbackBattery?: any): any;
export function normalizeShaderName(raw: string): string;
export function isKnownShaderName(raw: string): boolean;
export function splitShaderColors(raw: string): string[];
export function clampShaderParam(raw: any, minV: number, maxV: number, defV: number): number;
export function parseShaderAttrs(attrs: any, warnFn?: (m: string) => void): any;

// Wave 4B: Native Composable ParticleLayer
export const PARTICLE_EMITTERS: string[];
export const PARTICLE_SHAPES: string[];
export const PARTICLE_TOUCH_MODES: string[];
export const VWGT_MAX_PARTICLE_LAYERS: number;
export const VWGT_MAX_PARTICLES: number;
export const VWGT_MIN_PARTICLES: number;
export function normalizeParticleEmitter(raw: string): string;
export function normalizeParticleShape(raw: string): string;
export function normalizeParticleTouch(raw: string): string;
export function parseParticleAttrs(attrs: any, warnFn?: (m: string) => void): any;
export function evaluateParticles(
  layer: any,
  width: number,
  height: number,
  timeSec: number,
  opts?: { tiltX?: number; tiltY?: number; touchX?: number; touchY?: number; touchAgeSec?: number; audioLevel?: number; ecoMode?: boolean }
): Array<{ x: number; y: number; size: number; rotation: number; colorIndex: number; color: string; alpha: number }>;
export function docHasLiveParticles(node: any): boolean;
export function docHasActiveLiveEffects(node: any, simRef?: any): boolean;
export function cssRgbToAndroidHex(raw: string): string | null;
export function parseCssGradient(bgImg: string, w?: number, h?: number): any;
export function parseCssShadow(sh: string): any;
export function parseCssShadows(sh: string): any[];
export function clipPathToSvgD(clipPath: string, w: number, h: number): string | null;
export function matchesWhenSize(whenSize: string, W: number, H: number): boolean;
export function solveCubicBezier(t: number, x1: number, y1: number, x2: number, y2: number): number;
export function evalSpring(t: number, stiffness: number, damping: number): number;
export function resolveRepeatItemsWeb(layer: any, extraGlobals?: any): any[];
export function measureLayer(ctx: any, layer: any, availW: number, availH: number, extraGlobals?: any): [number, number];
export function drawLayer(ctx: any, layer: any, px: number, py: number, pw: number, ph: number, topId?: any, extraGlobals?: any): void;
export function applyAnimEase(t: number, ease: string | { ease: string; bezier?: number[]; stiff?: number; damp?: number }, spec?: any): number;
export function evalKeyframes(keyframes: any, progress: number): any;
export function synthesizeAudioSpectrum(n: number, nowMs: number, playing: boolean, floor: number): number[];
export function evalLayerAnimations(anims: any[], extraGlobals?: any): any;
export function extractCssVarGlobals(cssText: string, htmlText: string): any[];
export function resolveColorExpr(raw: string, fallback: string): string;
export function parseTransformMatrix(tr: string): { rot: number; sx: number; sy: number };
export function parsePagerInterval(raw: any, intervalAttr?: any): number;
export function parsePagerTransition(raw: string): string;
export function computeNextPagerPage(cur: number, count: number, target: string): number;
export function collectDocPagers(node: any): any[];
export const simPagerPages: Record<string, any>;
export function normalizeLiveTimerKey(raw: string): string;
export function shouldEnableRepeatScroll(scrollAttr: string, overflow: string, overflowY: string): boolean;
export function formatSimTimer(key: string): string;
export function parseCssBgUrl(bgImg: string): any;
export function parseCssBgPosition(pos: string, posX: any, posY: any, w: number, h: number): any;
export function parseCssBgSize(size: string, w: number, h: number): any;
export function parseCssBgRepeat(repeat: string): string;
export function parseCssOutline(cs: any, el: any, resolveInlineVarColor: any): any;
export function parseCssTextDecoration(cs: any, el: any, resolveInlineVarColor: any): any;
export function parseCssWhiteSpace(ws: string): string;
export function parseCssLineClamp(cs: any): number;
export function wrapAndClampCanvasLines(raw: string, maxW: number, maxLines: number, wsMode: string, useEllipsis: boolean, measure: (s: string) => number): string[];
export function parseCssKeyframes(cssText: string): any;
export function mapCssAnimationsToSpecs(cs: any, keyframesMap: any, docKind: string, warnOnce: (m: string) => void): any[];
export function hasLiveContent(el: any, rawTextMap: Map<string, string>): { live: boolean; reason: string };
export function detectBakeReason(el: any, cs: any, w: number, h: number): string | null;
export function selectBakeDensity(w: number, h: number, remainingBytes: number): number;
export function inspectUnsupportedInput(rawHtml: string, rawCss: string, docKind: string): string[];
export function extractAuthoredCssProperties(cssText: string, htmlText: string): Set<string>;
export function auditUnsupportedComputedStyles(el: any, cs: any, wasBaked: boolean, droppedProps: Set<string>): void;
export function walkApiPath(node: any, path: string): any;
export function heatLevels(vals: number[]): number[];
export function resolveDotLevels(src: string, frac: number, segments: number): number[];
export function calendarGrid(width: number, height: number, leadBlanks: number, daysInMonth: number, showHeader: boolean): any;
export function clockHandGeometry(side: number, scale: number, handWidth?: number, hourLen?: number, minLen?: number, secLen?: number): any;

export function renderNativeCanvas(target?: HTMLCanvasElement): void;
export function setWallpaperScroll(v: number): void;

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

import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  JSX_PRESETS,
  PRESETS,
  VWGT2_LIMITS,
  buildKomponentFromDoc,
  buildSendInfo,
  builtinPresetIdFor,
  buildVwgtZipBytes,
  bytesToBase64,
  compileSourceToWidgetDoc,
  decodeWidgetPayload,
  decompileDocToHtml,
  detectFontFormat,
  docHasActiveLiveEffects,
  docHasLiveMotion,
  docHasLiveParticles,
  docHasLiveShader,
  ensureDocumentFontsLoaded,
  execSingleTap,
  runDocFlows,
  setFlowListener,
  extractZipPackageFromBytes,
  getEngineState,
  htmlToJsx,
  isSafeHttpsUrl,
  loadCustomPresets,
  newId,
  prepareExportDoc,
  readWorkspaceState,
  renderNativeCanvas,
  sanitizeFontFamily,
  sanitizeUserCss,
  sanitizeUserHtml,
  saveCustomPresets,
  saveWorkspaceState,
  scheduleBakePass,
  setWallpaperScroll,
  validateImportedDoc,
  type JsxCompileDiagnostic,
} from '../../engine/index.ts';
import { showSendDialog } from '../../site/send-dialog.ts';
import { readTextCapped } from '../apiHelper.ts';
import type { SimSnapshot, WidgetApiDef, WidgetGlobalDef } from '../components/SimulatorDrawer.tsx';
import { invalidatePresetThumb, type CustomPresetEntry } from '../components/TopBar.tsx';

export type EditorTab = 'jsx' | 'css';
export type ActiveModal = null | 'api' | 'import' | 'export' | 'save';
export type StageBackdrop = 'daylight' | 'slag' | 'photo';

export interface CompileSummary {
  ok: boolean;
  warnings: string[];
  jsxDiagnostics: JsxCompileDiagnostic[];
  jsxError: string | null;
  isWallpaper: boolean;
  screens: number;
}

export const STUDIO_STARTER = {
  id: 'starter_morning',
  name: 'Morning Card',
  w: 336,
  h: 168,
  css: '',
  jsx: `// Compiles once in your browser → native Android widget.
// Live phone data uses f('...') formulas.
export default function MorningCard() {
  return (
    <Widget className="flex flex-col justify-between p-4 rounded-[26px] bg-white border border-stone-200">
      <Global name="accent" value="#D44B1A" type="color" label="Accent" />
      <Global name="h24" value="1" type="switch" label="24-hour clock" />

      <div className="flex items-center justify-between">
        <span className="font-mono text-[10px] font-semibold uppercase tracking-[0.14em]" colorExpr="$gv(accent)$">
          {f('df("EEE · MMM d")')}
        </span>
        <div className="flex items-center gap-1.5">
          <span className="font-mono text-[10px] text-stone-500">{f('bi(level)')}%</span>
          <Progress kind="ring" value="$bi(level)$" thickness={3} fill="$gv(accent)$" track="#E7E7E3" className="size-4" />
        </div>
      </div>

      <div className="font-serif text-[44px] leading-none tracking-tight text-stone-900" touch="open_clock|haptic">
        {f('if(gv(h24)=1, df("HH:mm"), df("h:mm a"))')}
      </div>

      <div className="flex items-center justify-between text-xs text-stone-500">
        <span>{f('wi(temp)')}° · {f('wi(cond)')}</span>
        <span className="font-mono text-[10px] font-semibold uppercase tracking-wider" colorExpr="$gv(accent)$">
          {f('upper(li(city))')}
        </span>
      </div>
    </Widget>
  );
}
`,
};

const BACKDROP_KEY = 'alloy_studio_backdrop_v2';

// Returns true when the document needs a fast rAF loop: live shaders, particles, or
// continuous/event/audio/second animations that require smooth per-frame rendering.
function docNeedsFastRaf(root: any, sim: any): boolean {
  if (!root) return false;
  if (docHasLiveShader(root)) return true;
  if (docHasLiveParticles(root)) return true;
  if (docHasActiveLiveEffects(root, sim)) return true;
  return false;
}

const DEFAULT_SIM: SimSnapshot = {
  timeMinutes: null,
  battery: 84,
  charging: false,
  weatherTemp: 24,
  weatherCond: 'Clear sky',
  mediaState: 'PLAYING',
  mediaTitle: 'Midnight City',
  mediaArtist: 'M83',
  notifCount: 3,
  stepsToday: 7420,
  gyroX: 0,
  gyroY: 0,
  accentHex: '#D44B1A',
  dndMode: 'Off',
  audioOutput: 'Speaker',
  lastEvent: '',
  sceneVars: {},
};

function readInitialBackdrop(): StageBackdrop {
  try {
    const v = localStorage.getItem(BACKDROP_KEY);
    if (v === 'daylight' || v === 'slag' || v === 'photo') return v;
  } catch {}
  return 'daylight';
}

function readSimSnapshot(sim: any): SimSnapshot {
  return {
    timeMinutes: typeof sim.timeMinutes === 'number' && Number.isFinite(sim.timeMinutes) ? sim.timeMinutes : null,
    battery: Number(sim.battery ?? DEFAULT_SIM.battery),
    charging: Boolean(sim.charging),
    weatherTemp: Number(sim.weatherTemp ?? DEFAULT_SIM.weatherTemp),
    weatherCond: String(sim.weatherCond ?? DEFAULT_SIM.weatherCond),
    mediaState: String(sim.mediaState ?? DEFAULT_SIM.mediaState),
    mediaTitle: String(sim.mediaTitle ?? DEFAULT_SIM.mediaTitle),
    mediaArtist: String(sim.mediaArtist ?? DEFAULT_SIM.mediaArtist),
    notifCount: Number(sim.notifCount ?? DEFAULT_SIM.notifCount),
    stepsToday: Number(sim.health?.stepsToday ?? DEFAULT_SIM.stepsToday),
    gyroX: Number(sim.gyroX ?? 0),
    gyroY: Number(sim.gyroY ?? 0),
    accentHex: String(sim.scene?.accentHex ?? sim.palette?.vibrant ?? DEFAULT_SIM.accentHex),
    dndMode: String(sim.dndMode ?? DEFAULT_SIM.dndMode),
    audioOutput: String(sim.audioOutput ?? DEFAULT_SIM.audioOutput),
    lastEvent: String(sim.lastEvent ?? ''),
    sceneVars: { ...(sim.sceneVars ?? {}) },
  };
}

// Lightweight formatter: cleans trailing whitespace and normalizes 2-space indentation for JSX/CSS
function tidySourceCode(src: string): string {
  const lines = src.replace(/\r\n/g, '\n').split('\n');
  let depth = 0;
  const out: string[] = [];
  for (const rawLine of lines) {
    const trimmed = rawLine.trim();
    if (!trimmed) {
      if (out.length > 0 && out[out.length - 1] !== '') out.push('');
      continue;
    }
    const startsClosing = /^(\}|\]|\)|<\/)/.test(trimmed);
    if (startsClosing) depth = Math.max(0, depth - 1);
    out.push('  '.repeat(depth) + trimmed);
    const opens = (trimmed.match(/(\{|\[|\(|<[A-Za-z][^/>]*>)/g) || []).length;
    const closes = (trimmed.match(/(\}|\]|\)|<\/[A-Za-z][^>]*>)/g) || []).length;
    const net = opens - closes + (startsClosing ? 1 : 0);
    depth = Math.max(0, depth + net);
  }
  return out.join('\n').trimEnd() + '\n';
}

// Keep literal <Global name="..." value="..." /> in sync when edited from Customize drawer.
// Uses a replacer function so `$&`, `$$`, `$1` etc. inside nextValue are written literally.
export function patchGlobalValueInJsx(src: string, globalName: string, nextValue: string): string | null {
  const escapedName = globalName.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
  const tagRe = new RegExp(`<Global\\b[^>]*\\bname\\s*=\\s*["']${escapedName}["'][^>]*\\/?>`, 'i');
  const match = tagRe.exec(src);
  if (!match) return null;
  const tag = match[0];
  const safeVal = nextValue.replace(/"/g, '&quot;');
  const updatedTag = /\bvalue\s*=\s*(?:"[^"]*"|'[^']*')/.test(tag)
    ? tag.replace(/\bvalue\s*=\s*(?:"[^"]*"|'[^']*')/, () => `value="${safeVal}"`)
    : tag.replace(/\/?>$/, (end) => ` value="${safeVal}" ${end}`);
  if (updatedTag === tag) return null;
  return src.slice(0, match.index) + updatedTag + src.slice(match.index + tag.length);
}

/** Remove an embedded `@font-face` rule matching `family` from user CSS. */
export function stripFontFaceFromCss(cssText: string, family: string): string {
  const escaped = family.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
  const re = new RegExp(`@font-face\\s*\\{[^{}]*font-family\\s*:\\s*["']?${escaped}["']?\\s*(?:;|(?=\\s*\\}))[^{}]*\\}\\s*`, 'gi');
  return cssText.replace(re, '').trim();
}

// Collect only the APIs actually declared via <Api> or referenced in this widget's source
function collectWidgetApis(conns: any[], specs: any[] | undefined, html: string, jsxSrc: string): WidgetApiDef[] {
  const seen = new Set<string>();
  const out: WidgetApiDef[] = [];

  const pushConn = (id: string, spec?: any) => {
    const key = String(id || '').toLowerCase();
    if (!key || seen.has(key)) return;
    seen.add(key);
    const live = conns.find((c) => String(c.id || '').toLowerCase() === key);
    if (!live && !spec) return;
    out.push({
      id: key,
      name: String(live?.name || spec?.name || key),
      method: String(live?.method || spec?.method || 'GET'),
      url: String(live?.url || spec?.url || ''),
      headers: Array.isArray(live?.headers)
        ? live.headers.map((h: any) => ({ k: String(h.k || ''), v: String(h.v || '') }))
        : (spec?.headerNames || []).map((k: string) => ({ k: String(k), v: '' })),
      body: String(live?.body || spec?.body || ''),
      status: live?.status === 'live' ? 'live' : 'sample',
      data: live?.data ?? spec?.sample ?? {},
    });
  };

  for (const s of specs || []) pushConn(s.id, s);

  const combined = `${html}\n${jsxSrc}`;
  const refPatterns = [
    /\bapi\(\s*['"]([a-z0-9_]+)['"]/gi,
    /\bapi_len\(\s*['"]([a-z0-9_]+)['"]/gi,
    /\bapi\.([a-z0-9_]+)\b/gi,
    /\bapi_call:([a-z0-9_]+)\b/gi,
  ];
  for (const re of refPatterns) {
    let m: RegExpExecArray | null;
    while ((m = re.exec(combined))) {
      pushConn(m[1]);
    }
  }
  return out;
}

function sameOrigin(a: string, b: string): boolean {
  try {
    return new URL(a).origin === new URL(b).origin;
  } catch {
    return false;
  }
}

// <Api> blueprints declared in Widget.tsx join Studio's connections (so the drawer can fetch them live).
function syncDeclaredApis(conns: any[], specs: any[] | undefined) {
  for (const s of specs || []) {
    const id = String(s.id || '').toLowerCase();
    if (!id) continue;
    const c = conns.find((x) => String(x.id).toLowerCase() === id);
    const nextUrl = String(s.url || '');
    // Keep secret header values only when the URL origin is unchanged; never forward them to another host.
    const kept = new Map<string, string>(c && sameOrigin(c.url, nextUrl) ? (c.headers || []).map((x: any) => [x.k, x.v]) : []);
    const headerNames: string[] = Array.isArray(s.headerNames) ? s.headerNames : [];
    const isLive = c?.status === 'live';
    const next = {
      id: c?.id ?? id,
      name: String(s.name || c?.name || id),
      method: String(s.method || c?.method || 'GET'),
      url: nextUrl,
      headers: headerNames.map((k: string) => ({ k, v: kept.get(k) || '' })),
      body: String(s.body || ''),
      // Never adopt LAN permission from a widget spec; preserve only the user's explicit choice.
      allowLocalLan: Boolean(c?.allowLocalLan ?? false),
      data: isLive ? c.data : (s.sample ?? {}),
      status: isLive ? 'live' : 'sample',
      updatedAt: Date.now(),
    };
    if (c) Object.assign(c, next);
    else conns.push(next);
  }
}

export function useAlloyStudio() {
  const engine = useMemo(() => getEngineState(), []);

  const [tab, setTab] = useState<EditorTab>('jsx');
  const [name, setNameState] = useState<string>(STUDIO_STARTER.name);
  const [w, setW] = useState<number>(STUDIO_STARTER.w);
  const [h, setH] = useState<number>(STUDIO_STARTER.h);
  const [jsx, setJsx] = useState<string>(STUDIO_STARTER.jsx);
  const [css, setCss] = useState<string>(STUDIO_STARTER.css);
  const [compiledHtml, setCompiledHtml] = useState<string>('');
  const [activePresetId, setActivePresetId] = useState<string>(STUDIO_STARTER.id);
  const [customPresets, setCustomPresets] = useState<CustomPresetEntry[]>(() => loadCustomPresets());
  const [scrollX, setScrollX] = useState<number>(0.5);
  const [activeModal, setActiveModal] = useState<ActiveModal>(null);
  const [toastMsg, setToastMsg] = useState<string>('');
  const [fontsTick, setFontsTick] = useState<number>(0);
  const [apisTick, setApisTick] = useState<number>(0);

  // Preview stage & Customize/Test drawer
  const [backdrop, setBackdropState] = useState<StageBackdrop>(readInitialBackdrop);
  const [zoom, setZoomState] = useState<number>(1.35);
  const [simOpen, setSimOpen] = useState<boolean>(false);
  const [globals, setGlobals] = useState<WidgetGlobalDef[]>([]);
  const [widgetApis, setWidgetApis] = useState<WidgetApiDef[]>([]);
  const [simSnap, setSimSnap] = useState<SimSnapshot>(() => readSimSnapshot(engine.sim));

  const [summary, setSummary] = useState<CompileSummary>({
    ok: true,
    warnings: [],
    jsxDiagnostics: [],
    jsxError: null,
    isWallpaper: false,
    screens: 1,
  });

  const stageRef = useRef<HTMLDivElement | null>(null);
  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const toastTimerRef = useRef<number | undefined>(undefined);
  const compileTimerRef = useRef<number | undefined>(undefined);
  const bootedRef = useRef<boolean>(false);
  const presetKind = useRef<'widget' | 'wallpaper' | undefined>(undefined);
  const latestSourceRef = useRef({ jsx, css, w, h, name, activePresetId });
  latestSourceRef.current = { jsx, css, w, h, name, activePresetId };

  useEffect(() => () => {
    window.clearTimeout(toastTimerRef.current);
    window.clearTimeout(compileTimerRef.current);
  }, []);

  const persist = (jsxSrc: string = latestSourceRef.current.jsx) => saveWorkspaceState({ mode: 'jsx', jsx: jsxSrc });

  const toast = useCallback((msg: string) => {
    setToastMsg(msg);
    window.clearTimeout(toastTimerRef.current);
    toastTimerRef.current = window.setTimeout(() => setToastMsg(''), 2200);
  }, []);

  const computeEffectiveZoom = useCallback((docW: number, docH: number) => {
    const stageEl = stageRef.current;
    if (stageEl) {
      const rect = stageEl.getBoundingClientRect();
      if (rect.width > 60 && rect.height > 60) {
        const padX = 56;
        const padY = 56;
        return Math.max(0.28, Math.min(1.6, (rect.width - padX) / docW, (rect.height - padY) / docH));
      }
    }
    return Math.min(1.35, 360 / Math.max(docW, 1));
  }, []);

  const paintStageNow = useCallback(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const docW = engine.doc?.w || latestSourceRef.current.w || 336;
    const docH = engine.doc?.h || latestSourceRef.current.h || 168;
    const nextZoom = computeEffectiveZoom(docW, docH);
    engine.zoom = nextZoom;
    setZoomState(nextZoom);
    renderNativeCanvas(canvas);
  }, [engine, computeEffectiveZoom]);

  const runCompileNow = useCallback(
    (
      override?: Partial<{ jsx: string; css: string; w: number; h: number; name: string }>,
      opts?: { resetGlobals?: boolean },
    ) => {
      const cur = { ...latestSourceRef.current, ...override };
      // The source compiled here is the newest, even before React re-renders with it: a bake pass that
      // finishes first recompiles without an override and must not fall back to the previous widget.
      latestSourceRef.current = cur;
      if (opts?.resetGlobals) {
        engine.doc.globals = [];
      }
      engine.widgetCss = cur.css;
      engine.widgetW = cur.w;
      engine.widgetH = cur.h;
      engine.doc.name = cur.name;

      const unified = compileSourceToWidgetDoc({
        mode: 'jsx',
        html: '',
        jsx: cur.jsx,
        css: cur.css,
        w: cur.w,
        h: cur.h,
        name: cur.name,
        id: engine.doc.id,
        kind: presetKind.current,
      });

      if (!unified.ok || !unified.compileRes) {
        const errMsg = unified.jsxRes?.error || 'JSX compile error';
        setSummary((prev) => ({
          ...prev,
          ok: false,
          jsxError: errMsg,
          jsxDiagnostics: unified.jsxRes?.diagnostics || [],
        }));
        return null;
      }

      const res = unified.compileRes;
      engine.doc = res.doc;
      syncDeclaredApis(engine.apiConns as any[], res.doc.apiSpecs);
      ensureDocumentFontsLoaded(engine.doc);
      engine.widgetHtml = unified.compiledHtml;
      setCompiledHtml(unified.compiledHtml);
      setWidgetApis(collectWidgetApis(engine.apiConns as any[], res.doc.apiSpecs, unified.compiledHtml, cur.jsx));
      setGlobals(
        (engine.doc.globals || []).map((g: any) => ({
          name: String(g.name || ''),
          type: String(g.type || 'text'),
          label: String(g.label || g.name || ''),
          value: String(g.value ?? ''),
          options: Array.isArray(g.options) ? g.options : undefined,
          min: typeof g.min === 'number' ? g.min : undefined,
          max: typeof g.max === 'number' ? g.max : undefined,
          step: typeof g.step === 'number' ? g.step : undefined,
        })),
      );

      paintStageNow();

      if (res.pendingBakes && res.pendingBakes.length > 0) {
        scheduleBakePass(res.pendingBakes, () => runCompileNow());
      }

      const isWallpaper = engine.doc.kind === 'wallpaper' || (engine.doc.screens || 1) > 1;
      setSummary({
        ok: true,
        warnings: res.warnings || [],
        jsxDiagnostics: unified.jsxRes?.diagnostics || [],
        jsxError: null,
        isWallpaper,
        screens: engine.doc.screens || 1,
      });

      return res;
    },
    [engine, paintStageNow],
  );

  const scheduleCompile = useCallback(
    (
      override?: Partial<{ jsx: string; css: string; w: number; h: number; name: string }>,
      opts?: { resetGlobals?: boolean },
    ) => {
      window.clearTimeout(compileTimerRef.current);
      compileTimerRef.current = window.setTimeout(() => {
        runCompileNow(override, opts);
        persist(override?.jsx);
      }, 90);
    },
    [runCompileNow],
  );

  const updateName = useCallback(
    (nextName: string) => {
      latestSourceRef.current = { ...latestSourceRef.current, name: nextName };
      setNameState(nextName);
      engine.doc.name = nextName;
      persist();
    },
    [engine],
  );

  const updateSize = useCallback(
    (nextW: number, nextH: number) => {
      setW(nextW);
      setH(nextH);
      runCompileNow({ w: nextW, h: nextH });
      persist();
    },
    [runCompileNow],
  );

  const updateCode = useCallback(
    (val: string, targetTab?: EditorTab) => {
      const effectiveTab = targetTab ?? tab;
      if (effectiveTab === 'jsx') {
        latestSourceRef.current = { ...latestSourceRef.current, jsx: val };
        setJsx(val);
        // Reset cached globals on source edits so editing <Global value="..." /> updates immediately
        scheduleCompile({ jsx: val }, { resetGlobals: true });
      } else {
        latestSourceRef.current = { ...latestSourceRef.current, css: val };
        setCss(val);
        scheduleCompile({ css: val });
      }
    },
    [tab, scheduleCompile],
  );

  const formatCurrentCode = useCallback(() => {
    const formatted = tidySourceCode(tab === 'jsx' ? jsx : css);
    updateCode(formatted, tab);
    toast('Formatted code');
  }, [tab, jsx, css, updateCode, toast]);

  const loadPresetById = useCallback(
    (id: string) => {
      const p = [STUDIO_STARTER, ...JSX_PRESETS, ...PRESETS, ...loadCustomPresets()].find(
        (x: { id: string }) => x.id === id,
      );
      if (!p) return false;
      const nextJsx: string = (p as any).jsx || htmlToJsx((p as any).html || '');
      presetKind.current = p.kind;
      const next = { jsx: nextJsx, css: p.css || '', w: p.w || 336, h: p.h || 168, name: p.name };
      engine.activePresetId = p.id;
      engine.doc.id = newId('vw');
      engine.doc.globals = [];
      setActivePresetId(p.id);
      setTab('jsx');
      setNameState(next.name);
      setW(next.w);
      setH(next.h);
      setJsx(next.jsx);
      setCss(next.css);
      runCompileNow(next, { resetGlobals: true });
      persist(next.jsx);
      return true;
    },
    [engine, runCompileNow],
  );

  const canResetPreset = useMemo(() => {
    const orig = [STUDIO_STARTER, ...JSX_PRESETS].find((p) => p.id === activePresetId);
    if (!orig) return false;
    return orig.jsx !== jsx || (orig.css || '') !== css || orig.w !== w || orig.h !== h;
  }, [activePresetId, jsx, css, w, h]);

  const resetCurrentPreset = useCallback(() => {
    if (loadPresetById(activePresetId)) {
      toast('Reset to original template');
    }
  }, [activePresetId, loadPresetById, toast]);

  // `kind` comes from the site's New menu (#new=wallpaper); the editor's own button passes nothing.
  const newBlankWidget = useCallback((kind?: unknown) => {
    const wp = kind === 'wallpaper';
    const blankJsx = wp
      ? `export default function MyWallpaper() {\n  return (\n    <Widget className="relative overflow-hidden" style={{ background: '#1D1814' }}>\n      \n    </Widget>\n  );\n}\n`
      : `export default function MyWidget() {\n  return (\n    <Widget className="flex flex-col justify-center items-center p-4 rounded-3xl bg-white">\n      \n    </Widget>\n  );\n}\n`;
    const blank = wp ? { w: 360, h: 780, name: 'Untitled Wallpaper' } : { w: 336, h: 168, name: 'Untitled Widget' };
    engine.doc.globals = [];
    for (const fam of Object.keys(engine.studioFonts || {})) {
      delete engine.studioFonts[fam];
    }
    setFontsTick((t) => t + 1);
    presetKind.current = wp ? 'wallpaper' : undefined;
    engine.activePresetId = 'blank';
    setActivePresetId('blank');
    setTab('jsx');
    setNameState(blank.name);
    setW(blank.w);
    setH(blank.h);
    setJsx(blankJsx);
    setCss('');
    if (typeof window !== 'undefined' && window.location.hash) {
      window.history.replaceState(null, '', window.location.pathname + window.location.search);
    }
    runCompileNow({ jsx: blankJsx, css: '', ...blank }, { resetGlobals: true });
    persist(blankJsx);
    toast(wp ? 'New blank wallpaper' : 'Reset to blank widget');
  }, [engine, runCompileNow, toast]);

  const saveCurrentPreset = useCallback(
    (label: string, overwriteId?: string) => {
      const clean = label.trim().slice(0, 32);
      if (!clean) return;
      const cur = latestSourceRef.current;
      const list: CustomPresetEntry[] = [...loadCustomPresets()];
      const entryId = overwriteId || newId('pre');
      const entry: CustomPresetEntry = {
        id: entryId,
        kind: presetKind.current,
        name: clean,
        w: cur.w,
        h: cur.h,
        mode: 'jsx',
        html: compiledHtml,
        jsx: cur.jsx,
        css: cur.css,
      };
      const existingIdx = overwriteId ? list.findIndex((p) => p.id === overwriteId) : -1;
      if (existingIdx >= 0) {
        list[existingIdx] = entry;
        invalidatePresetThumb(entryId);
      } else {
        list.push(entry);
      }
      saveCustomPresets(list);
      setCustomPresets(list);
      setNameState(clean);
      engine.doc.name = clean;
      engine.activePresetId = entryId;
      setActivePresetId(entryId);
      persist(cur.jsx);
      toast(existingIdx >= 0 ? `Updated "${entry.name}"` : `Saved "${entry.name}" to My widgets`);
    },
    [compiledHtml, engine, toast],
  );

  const deleteCustomPreset = useCallback(
    (id: string) => {
      const list: CustomPresetEntry[] = loadCustomPresets().filter((p: CustomPresetEntry) => p.id !== id);
      saveCustomPresets(list);
      setCustomPresets(list);
      if (activePresetId === id) {
        setActivePresetId('');
        engine.activePresetId = '';
      }
      toast('Deleted saved widget');
    },
    [activePresetId, engine, toast],
  );

  const activeCustomPreset = useMemo(
    () => customPresets.find((p) => p.id === activePresetId) || null,
    [customPresets, activePresetId],
  );

  const openTransfer = useCallback(async () => {
    runCompileNow();
    const exportDoc = prepareExportDoc(engine.doc, true);
    const info = await buildSendInfo(exportDoc, builtinPresetIdFor(exportDoc));
    try {
      await navigator.clipboard.writeText(info.link);
      toast('Link copied');
    } catch {} // the dialog below still has a Copy link button
    showSendDialog(info);
  }, [engine, runCompileNow, toast]);

  const downloadJson = useCallback(() => {
    runCompileNow();
    const target = prepareExportDoc(engine.doc, false);
    const a = document.createElement('a');
    const url = URL.createObjectURL(new Blob([JSON.stringify(target, null, 2)], { type: 'application/json' }));
    a.href = url;
    a.download = (target.name || 'widget').toLowerCase().replace(/[^a-z0-9]+/g, '-') + '.json';
    a.click();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
    toast('Downloaded .json');
  }, [engine, runCompileNow, toast]);

  const downloadVwgt = useCallback(() => {
    runCompileNow();
    const target = prepareExportDoc(engine.doc, false);
    const zip = buildVwgtZipBytes(JSON.stringify(target, null, 2));
    const a = document.createElement('a');
    const url = URL.createObjectURL(new Blob([new Uint8Array(zip)], { type: 'application/vnd.vulcanlauncher.vwgt' }));
    a.href = url;
    a.download = (target.name || 'widget').toLowerCase().replace(/[^a-z0-9]+/g, '-') + '.vwgt';
    a.click();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
    toast('Downloaded .vwgt');
  }, [engine, runCompileNow, toast]);

  const exportKomponent = useCallback(() => {
    runCompileNow();
    const komp = buildKomponentFromDoc(engine.doc);
    const a = document.createElement('a');
    const url = URL.createObjectURL(new Blob([JSON.stringify(komp, null, 2)], { type: 'application/json' }));
    a.href = url;
    a.download = (engine.doc.name || 'component').toLowerCase().replace(/[^a-z0-9]+/g, '-') + '.vkomp.json';
    a.click();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
    toast('Downloaded .vkomp.json');
  }, [engine, runCompileNow, toast]);

  const handleCanvasTap = useCallback(
    (e: React.MouseEvent<HTMLCanvasElement>) => {
      const canvas = canvasRef.current;
      if (!canvas || !engine.zoom || engine.zoom <= 0) return;
      const rect = canvas.getBoundingClientRect();
      const x = (e.clientX - rect.left) / engine.zoom;
      const y = (e.clientY - rect.top) / engine.zoom;

      if ((docHasLiveShader(engine.doc.root) || docHasLiveParticles(engine.doc.root)) && rect.width > 0 && rect.height > 0) {
        engine.sim.shaderTouchX = Math.max(0, Math.min(1, (e.clientX - rect.left) / rect.width));
        engine.sim.shaderTouchY = Math.max(0, Math.min(1, (e.clientY - rect.top) / rect.height));
        engine.sim.shaderTouchMs = Date.now();
        paintStageNow();
      }

      if (!engine.playMode) return;
      const hit = [...engine.renderedBoxes]
        .reverse()
        .find((b: any) => b.touch && b.touch.type && b.touch.type !== 'none' && x >= b.x && x <= b.x + b.w && y >= b.y && y <= b.y + b.h);
      const targetTouch =
        hit
          ? hit.touch
          : engine.doc.rootTouch && engine.doc.rootTouch.type && engine.doc.rootTouch.type !== 'none'
            ? engine.doc.rootTouch
            : null;
      if (!targetTouch) return;
      const slot = hit && hit.pagerSlot >= 0 ? hit.pagerSlot : 0;
      const msgs: string[] = [];
      const m1 = execSingleTap(targetTouch, slot);
      if (m1) msgs.push(m1);
      if (Array.isArray(targetTouch.chain)) {
        for (const ch of targetTouch.chain) {
          const mc = execSingleTap(ch, slot);
          if (mc) msgs.push(mc);
        }
      }
      runDocFlows();
      setSimSnap(readSimSnapshot(engine.sim));
      runCompileNow();
      if (msgs.length) toast(msgs.join(' · '));
    },
    [engine, paintStageNow, runCompileNow, toast],
  );

  const handleWallpaperScroll = useCallback((v01: number) => {
    setScrollX(v01);
    setWallpaperScroll(v01);
  }, []);

  const setBackdrop = useCallback((next: StageBackdrop) => {
    setBackdropState(next);
    try {
      localStorage.setItem(BACKDROP_KEY, next);
    } catch {}
  }, []);

  const updateGlobal = useCallback(
    (globalName: string, value: string) => {
      const list = Array.isArray(engine.doc.globals) ? engine.doc.globals : [];
      const item = list.find((g: any) => g.name === globalName);
      if (item) {
        item.value = value;
      }
      setGlobals((prev) => prev.map((g) => (g.name === globalName ? { ...g, value } : g)));
      const patched = patchGlobalValueInJsx(latestSourceRef.current.jsx, globalName, value);
      if (patched !== null) {
        latestSourceRef.current = { ...latestSourceRef.current, jsx: patched };
        setJsx(patched);
        persist(patched);
      }
      paintStageNow();
    },
    [engine, paintStageNow],
  );

  const updateSim = useCallback(
    (patch: Partial<SimSnapshot>) => {
      const s = engine.sim;
      if ('timeMinutes' in patch) s.timeMinutes = patch.timeMinutes;
      if (patch.battery !== undefined) s.battery = patch.battery;
      if (patch.charging !== undefined) s.charging = patch.charging;
      if (patch.weatherTemp !== undefined) {
        s.weatherTemp = patch.weatherTemp;
        s.weatherFeels = patch.weatherTemp + 1;
      }
      if (patch.weatherCond !== undefined) s.weatherCond = patch.weatherCond;
      if (patch.mediaState !== undefined) s.mediaState = patch.mediaState;
      if (patch.mediaTitle !== undefined) s.mediaTitle = patch.mediaTitle;
      if (patch.mediaArtist !== undefined) s.mediaArtist = patch.mediaArtist;
      if (patch.notifCount !== undefined) s.notifCount = patch.notifCount;
      if (patch.stepsToday !== undefined && s.health) s.health.stepsToday = patch.stepsToday;
      if (patch.gyroX !== undefined) s.gyroX = patch.gyroX;
      if (patch.gyroY !== undefined) s.gyroY = patch.gyroY;
      if (patch.accentHex !== undefined) {
        if (s.palette) s.palette.vibrant = patch.accentHex;
        if (s.scene) {
          s.scene.accentHex = patch.accentHex;
          s.scene.wallPrimaryHex = patch.accentHex;
        }
      }
      if (patch.dndMode !== undefined) {
        s.dndMode = patch.dndMode;
        s.dndActive = patch.dndMode !== 'Off';
      }
      if (patch.audioOutput !== undefined) s.audioOutput = patch.audioOutput;
      if (patch.sceneVars !== undefined) s.sceneVars = { ...patch.sceneVars };
      setSimSnap(readSimSnapshot(s));
      paintStageNow();
    },
    [engine, paintStageNow],
  );

  const resetSim = useCallback(() => {
    engine.sim.lastEvent = '';
    engine.sim.lastEventPayload = '';
    engine.sim.lastEventMs = 0;
    updateSim(DEFAULT_SIM);
    toast('Reset phone state');
  }, [engine, updateSim, toast]);

  const onFireEvent = useCallback(
    (name: string, payload?: string) => {
      const s = engine.sim;
      const evtName = String(name || '').trim();
      if (!evtName) return;
      s.lastEvent = evtName;
      s.lastEventPayload = String(payload ?? '');
      s.lastEventMs = Date.now();
      runDocFlows();
      setSimSnap(readSimSnapshot(s));
      renderNativeCanvas(canvasRef.current || undefined);
      toast(`Event: ${evtName}${payload ? ` (${payload})` : ''}`);
    },
    [engine, toast],
  );

  const onClearSceneVars = useCallback(() => {
    engine.sim.sceneVars = {};
    setSimSnap(readSimSnapshot(engine.sim));
    paintStageNow();
    toast('Cleared scene vars');
  }, [engine, paintStageNow, toast]);

  const addFontFile = useCallback(
    async (file: File) => {
      if (file.size > VWGT2_LIMITS.maxFontBytes) {
        toast(`Font "${file.name}" exceeds 1 MB cap`);
        return;
      }
      let bytes: Uint8Array;
      try {
        bytes = new Uint8Array(await file.arrayBuffer());
      } catch {
        toast(`Could not read "${file.name}"`);
        return;
      }
      const fmt = detectFontFormat(bytes);
      if (!fmt || fmt === 'woff2' || fmt === 'woff') {
        toast('Only .ttf, .otf, or .ttc fonts can be embedded on Android');
        return;
      }
      if (bytes.length > VWGT2_LIMITS.maxFontBytes) {
        toast(`Font "${file.name}" exceeds 1 MB cap`);
        return;
      }
      const fam = sanitizeFontFamily(file.name.replace(/\.[^.]+$/, '').replace(/[_-]+/g, ' ')) || 'CustomFont';
      if (!engine.studioFonts[fam] && Object.keys(engine.studioFonts).length >= VWGT2_LIMITS.maxFonts) {
        toast(`Max ${VWGT2_LIMITS.maxFonts} embedded fonts per widget`);
        return;
      }
      const b64 = bytesToBase64(bytes);
      engine.studioFonts[fam] = { b64, bytes: bytes.length, fmt };
      const faceCss = `@font-face {\n  font-family: "${fam}";\n  src: url("data:font/${fmt};base64,${b64}");\n}`;
      const baseCss = stripFontFaceFromCss(latestSourceRef.current.css, fam);
      const nextCss = `${faceCss}\n\n${baseCss}`.trim();
      latestSourceRef.current = { ...latestSourceRef.current, css: nextCss };
      setCss(nextCss);
      setFontsTick((t) => t + 1);
      runCompileNow({ css: nextCss });
      persist();
      toast(`Embedded font "${fam}" (${(bytes.length / 1024).toFixed(1)} KB)`);
    },
    [engine, runCompileNow, toast],
  );

  const removeFont = useCallback(
    (family: string) => {
      if (!engine.studioFonts[family]) return;
      delete engine.studioFonts[family];
      const nextCss = stripFontFaceFromCss(latestSourceRef.current.css, family);
      latestSourceRef.current = { ...latestSourceRef.current, css: nextCss };
      setCss(nextCss);
      setFontsTick((t) => t + 1);
      runCompileNow({ css: nextCss });
      persist();
      toast(`Removed font "${family}"`);
    },
    [engine, runCompileNow, toast],
  );

  const importRawOrFile = useCallback(
    async (rawText: string, bundledFonts?: Record<string, string>) => {
      // A built-in widget's link names it by id (#p=…) instead of carrying the document.
      const presetLink = /[#?&]p=([\w-]+)/.exec(rawText);
      if (presetLink && !/[#?&][wc]=/.test(rawText)) {
        if (!loadPresetById(presetLink[1])) throw new Error(`Unknown widget "${presetLink[1]}"`);
        setActiveModal(null);
        toast('Loaded into editor');
        return;
      }
      const parsed = validateImportedDoc(await decodeWidgetPayload(rawText), bundledFonts);
      engine.doc = parsed;
      // Recompile as what the document is, not as what its size suggests (a tall widget is not a wallpaper).
      presetKind.current = parsed.kind === 'wallpaper' ? 'wallpaper' : 'widget';
      engine.activePresetId = '';
      setActivePresetId('');
      const dec = decompileDocToHtml(parsed);
      const decJsx = htmlToJsx(dec.html);
      setTab('jsx');
      setW(parsed.w || 336);
      setH(parsed.h || 168);
      setNameState(parsed.name || 'Imported');
      setJsx(decJsx);
      setCss(dec.css);
      setFontsTick((t) => t + 1);
      runCompileNow({ jsx: decJsx, css: dec.css, w: parsed.w || 336, h: parsed.h || 168, name: parsed.name || 'Imported' });
      persist(decJsx);
      setActiveModal(null);
      toast('Loaded into editor');
    },
    [engine, runCompileNow, loadPresetById, toast],
  );

  const importFile = useCallback(
    async (file: File) => {
      if (file.size > 8 * 1024 * 1024) {
        toast('Max 8 MB');
        return;
      }
      const buf = new Uint8Array(await file.arrayBuffer());
      if (buf.length >= 4 && buf[0] === 0x50 && buf[1] === 0x4b) {
        const pkg = await extractZipPackageFromBytes(buf);
        await importRawOrFile(pkg.jsonText, pkg.fonts);
      } else {
        await importRawOrFile(new TextDecoder().decode(buf));
      }
    },
    [importRawOrFile, toast],
  );

  // Global Cmd/Ctrl+S shortcut to open Save modal
  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      if ((e.metaKey || e.ctrlKey) && e.key.toLowerCase() === 's') {
        e.preventDefault();
        setActiveModal('save');
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, []);

  useEffect(() => {
    let flowTimer: number | undefined;
    setFlowListener((flow, msgs) => {
      toast(`Flow ${flow.id}${msgs.length ? ': ' + msgs.join(' · ') : ''}`);
      window.clearTimeout(flowTimer);
      flowTimer = window.setTimeout(() => runCompileNow(), 0);
    });
    return () => {
      window.clearTimeout(flowTimer);
      setFlowListener(null);
    };
  }, [runCompileNow, toast]);

  // Initial boot: restore workspace, handle #preset= or #w= hash
  useEffect(() => {
    let cancelled = false;
    let bootDone = false;
    try { localStorage.removeItem('alloy_anthropic_api_key_v1'); } catch {}

    // Handles #w= / #c= / #new= / #preset= hashes. Returns true when the hash was consumed.
    // Never falls through to a boot-time recompile — that would overwrite the latest source with stale code.
    const handleImportHash = async (): Promise<boolean> => {
      const raw = (window.location.hash || '') + ' ' + (window.location.search || '');
      if (/[#?&][wc]=/.test(raw)) {
        try {
          await importRawOrFile(raw);
        } catch (err) {
          if (!cancelled) toast(`Import failed: ${err instanceof Error ? err.message : String(err)}`);
        }
        return true;
      }

      const blank = /[#&]new=(widget|wallpaper)\b/.exec(window.location.hash);
      if (blank) {
        newBlankWidget(blank[1]);
        return true;
      }

      const m = /[#&](?:preset|p)=([\w-]+)/.exec(window.location.hash);
      if (m) {
        const loaded = loadPresetById(m[1]);
        const send = /[#&]send\b/.test(window.location.hash);
        window.history.replaceState(null, '', window.location.pathname + window.location.search);
        if (loaded && send) {
          const exportDoc = prepareExportDoc(engine.doc, true);
          const info = await buildSendInfo(exportDoc, builtinPresetIdFor(exportDoc));
          if (!cancelled) showSendDialog(info);
        }
        return true;
      }
      return false;
    };

    if (!bootedRef.current) {
      bootedRef.current = true;
      const saved = readWorkspaceState();
      setCustomPresets(loadCustomPresets());
      let initJsx = STUDIO_STARTER.jsx;
      let initCss = STUDIO_STARTER.css;
      let initW = STUDIO_STARTER.w;
      let initH = STUDIO_STARTER.h;
      let initName = STUDIO_STARTER.name;

      if (saved) {
        if (saved.mode === 'jsx' && saved.jsx) initJsx = String(saved.jsx);
        else if (saved.html) initJsx = htmlToJsx(sanitizeUserHtml(saved.html));
        if (typeof saved.css === 'string') initCss = sanitizeUserCss(saved.css);
        if (saved.w) initW = saved.w;
        if (saved.h) initH = saved.h;
        if (saved.name) initName = saved.name;
        if (saved.activePresetId) {
          engine.activePresetId = saved.activePresetId;
          setActivePresetId(saved.activePresetId);
          presetKind.current = [...JSX_PRESETS, ...loadCustomPresets()].find((p) => p.id === saved.activePresetId)?.kind;
        }
        if (Array.isArray(saved.apiConns) && saved.apiConns.length) engine.apiConns = saved.apiConns;
        if (saved.studioFonts && typeof saved.studioFonts === 'object') engine.studioFonts = saved.studioFonts;
      }

      setTab('jsx');
      setJsx(initJsx);
      setCss(initCss);
      setW(initW);
      setH(initH);
      setNameState(initName);
      setFontsTick((t) => t + 1);
      setApisTick((t) => t + 1);

      const runInitialBoot = async () => {
        const qs = new URLSearchParams(window.location.search || '');
        const wid = qs.get('wid');
        if (wid && /^\d+$/.test(wid)) engine.roundTripWidgetId = wid;

        const handled = await handleImportHash();
        if (cancelled) return;
        if (!handled) {
          runCompileNow({ jsx: initJsx, css: initCss, w: initW, h: initH, name: initName }, { resetGlobals: true });
        }
        bootDone = true;
      };

      runInitialBoot();
    }

    // On hashchange, only react to import-style hashes. Unmatched hashes (e.g. #theme=, #look=) are
    // handled by the Look mode in App.tsx and must NOT trigger a recompile with stale boot-time source.
    const onHash = () => {
      handleImportHash();
    };
    window.addEventListener('hashchange', onHash);
    return () => {
      cancelled = true;
      // React StrictMode runs setup -> cleanup -> setup before boot finishes; allow the second setup to boot.
      if (!bootDone) bootedRef.current = false;
      window.removeEventListener('hashchange', onHash);
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  // ResizeObserver on preview stage so Fit zoom stays sharp when dragging the split divider or resizing window
  useEffect(() => {
    const el = stageRef.current;
    if (!el || typeof ResizeObserver === 'undefined') return;
    let raf = 0;
    const ro = new ResizeObserver(() => {
      window.cancelAnimationFrame(raf);
      raf = window.requestAnimationFrame(() => paintStageNow());
    });
    ro.observe(el);
    return () => {
      window.cancelAnimationFrame(raf);
      ro.disconnect();
    };
  }, [paintStageNow]);

  // Periodic clock refresh + live motion / timer ticker + adaptive rAF loop (shaders, particles, live anims) + resize
  useEffect(() => {
    let resizeTimer: number | undefined;
    const onResize = () => {
      window.clearTimeout(resizeTimer);
      resizeTimer = window.setTimeout(() => paintStageNow(), 120);
    };
    window.addEventListener('resize', onResize);

    const isCanvasVisible = () => {
      if (typeof document !== 'undefined' && document.hidden) return false;
      const c = canvasRef.current;
      return Boolean(c && c.getClientRects().length > 0);
    };

    const slowInterval = window.setInterval(() => {
      if (isCanvasVisible()) runCompileNow();
    }, 30000);
    const motionInterval = window.setInterval(() => {
      if (!isCanvasVisible()) return;
      const nowMs = Date.now();
      const hasActiveTimer =
        engine.sim.timerState &&
        Object.values(engine.sim.timerState).some((t: any) => t && t.running && t.targetMs > nowMs - 1000);
      // Skip redundant paints when the fast rAF loop is already driving rendering
      const fastRafActive = docNeedsFastRaf(engine.doc.root, engine.sim);
      if (!fastRafActive && (hasActiveTimer || docHasLiveMotion(engine.doc.root))) {
        renderNativeCanvas(canvasRef.current || undefined);
      }
    }, 200);

    let rafId = 0;
    let lastRenderMs = 0;
    const tickLive = (ts: number) => {
      if (isCanvasVisible() && docNeedsFastRaf(engine.doc.root, engine.sim)) {
        const rawFps = engine.doc?.scene?.fps ?? 30;
        const eco = engine.doc?.scene?.battery === 'eco';
        const targetFps = eco ? Math.min(rawFps, 15) : Math.max(10, Math.min(60, rawFps));
        const minMs = Math.max(16, Math.floor(1000 / targetFps) - 2);
        if (ts - lastRenderMs >= minMs) {
          lastRenderMs = ts;
          renderNativeCanvas(canvasRef.current || undefined);
        }
      }
      rafId = window.requestAnimationFrame(tickLive);
    };
    rafId = window.requestAnimationFrame(tickLive);

    return () => {
      window.removeEventListener('resize', onResize);
      window.clearTimeout(resizeTimer);
      window.clearInterval(slowInterval);
      window.clearInterval(motionInterval);
      window.cancelAnimationFrame(rafId);
    };
  }, [engine, paintStageNow, runCompileNow]);

  // Native wheel scroll for data-scroll repeat lists
  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const onWheel = (e: WheelEvent) => {
      if (!engine.renderedScrollBoxes.length || !engine.zoom || engine.zoom <= 0) return;
      const rect = canvas.getBoundingClientRect();
      const mx = (e.clientX - rect.left) / engine.zoom;
      const my = (e.clientY - rect.top) / engine.zoom;
      const hit = engine.renderedScrollBoxes.find(
        (b: any) => mx >= b.x && mx <= b.x + b.w && my >= b.y && my <= b.y + b.h && b.maxScroll > 0,
      );
      if (!hit) return;
      e.preventDefault();
      engine.simScrollOffsets[hit.id] = Math.max(
        0,
        Math.min(hit.maxScroll, (engine.simScrollOffsets[hit.id] || 0) + e.deltaY * 0.6),
      );
      renderNativeCanvas(canvas);
    };
    canvas.addEventListener('wheel', onWheel, { passive: false });
    return () => canvas.removeEventListener('wheel', onWheel);
  }, [engine]);

  const editorValue = tab === 'jsx' ? jsx : css;
  const hasCss = css.trim().length > 0 || Object.keys(engine.studioFonts || {}).length > 0;

  return {
    tab,
    setTab,
    hasCss,
    name,
    updateName,
    w,
    h,
    updateSize,
    activePresetId,
    customPresets,
    activeCustomPreset,
    loadPresetById,
    deleteCustomPreset,
    canResetPreset,
    resetCurrentPreset,
    formatCurrentCode,
    jsx,
    editorValue,
    updateCode,
    stageRef,
    canvasRef,
    zoom,
    backdrop,
    setBackdrop,
    simOpen,
    toggleSim: () => setSimOpen((v) => !v),
    globals,
    updateGlobal,
    sim: simSnap,
    updateSim,
    resetSim,
    onFireEvent,
    onClearSceneVars,
    handleCanvasTap,
    summary,
    scrollX,
    handleWallpaperScroll,
    activeModal,
    setActiveModal,
    toastMsg,
    toast,
    fonts: engine.studioFonts as Record<string, { bytes: number; fmt: string; b64: string }>,
    fontsTick,
    addFontFile,
    removeFont,
    apiConns: engine.apiConns as any[],
    apisTick,
    widgetApis,
    fetchWidgetApi: async (apiId: string) => {
      const conn = (engine.apiConns as any[]).find((c) => String(c.id || '').toLowerCase() === apiId.toLowerCase());
      if (!conn || !conn.url) {
        toast('No URL configured for this API');
        return false;
      }
      // SSRF guard: only fetch public HTTPS URLs unless the user explicitly enabled LAN access.
      if (!conn.allowLocalLan && !isSafeHttpsUrl(conn.url)) {
        toast('Blocked: API URL must be a public https:// address (no private/LAN/metadata IPs). Enable LAN access explicitly if this is your own server.');
        return false;
      }
      if (conn.allowLocalLan) {
        try {
          const u = new URL(conn.url);
          if (u.protocol !== 'http:' && u.protocol !== 'https:') throw new Error('protocol');
        } catch {
          toast('Blocked: API URL must be an http(s) address.');
          return false;
        }
      }
      const ctrl = new AbortController();
      const timer = window.setTimeout(() => ctrl.abort(), 10000);
      try {
        const hdrs: Record<string, string> = {};
        for (const h of conn.headers || []) {
          if (h.k?.trim() && h.v?.trim()) hdrs[h.k.trim()] = h.v.trim();
        }
        const opts: RequestInit = {
          method: conn.method || 'GET',
          headers: hdrs,
          redirect: 'error',
          credentials: 'omit',
          signal: ctrl.signal,
        };
        if (conn.method && conn.method !== 'GET' && conn.body?.trim()) {
          if (!Object.keys(hdrs).some((k) => k.toLowerCase() === 'content-type')) {
            hdrs['Content-Type'] = 'application/json';
          }
          opts.body = conn.body;
        }
        const r = await fetch(conn.url, opts);
        if (!r.ok) throw new Error('HTTP ' + r.status);
        if (r.status === 202) {
          toast(`${conn.name} is still computing this data — try again in a minute.`);
          return false;
        }
        const txt = await readTextCapped(r);
        conn.data = txt.trim() ? JSON.parse(txt) : { ok: true, status: r.status };
        conn.status = 'live';
        conn.updatedAt = Date.now();
        setApisTick((t) => t + 1);
        persist();
        runCompileNow();
        toast(`Fetched live JSON from ${conn.name}`);
        return true;
      } catch (err) {
        const msg = err instanceof Error ? err.message : '';
        if (ctrl.signal.aborted) toast(`Fetch timed out after 10s from ${conn.name}`);
        else if (msg.startsWith('HTTP ') || msg.startsWith('Response exceeds') || err instanceof SyntaxError) toast(`Fetch failed: ${msg}`);
        else toast(`Fetch failed (CORS or network) — edit sample={{…}} in Widget.tsx to preview`);
        return false;
      } finally {
        window.clearTimeout(timer);
      }
    },
    setWidgetApiHeader: (apiId: string, key: string, value: string) => {
      const conn = (engine.apiConns as any[]).find((c) => String(c.id || '').toLowerCase() === apiId.toLowerCase());
      if (!conn) return;
      const list = Array.isArray(conn.headers) ? conn.headers : (conn.headers = []);
      const row = list.find((h: any) => h.k === key);
      if (row) row.v = value;
      else list.push({ k: key, v: value });
      setWidgetApis(collectWidgetApis(engine.apiConns as any[], engine.doc.apiSpecs, engine.widgetHtml || '', latestSourceRef.current.jsx));
    },
    registerLiveApiData: (entry: {
      id: string;
      name: string;
      url: string;
      method: string;
      headerNames: string[];
      body: string;
      allowLocalLan: boolean;
      data: unknown;
      status: 'live' | 'sample';
    }) => {
      const conns = engine.apiConns as any[];
      const key = entry.id.toLowerCase();
      const existing = conns.find((c) => String(c.id || '').toLowerCase() === key);
      const next = {
        id: key,
        name: entry.name || key,
        method: entry.method || 'GET',
        url: entry.url,
        headers: entry.headerNames.map((k) => ({ k, v: '' })),
        body: entry.body || '',
        allowLocalLan: !!entry.allowLocalLan,
        data: entry.data,
        status: entry.status,
        updatedAt: Date.now(),
      };
      if (existing) Object.assign(existing, next);
      else conns.push(next);
      setApisTick((t) => t + 1);
    },
    refreshApis: () => {
      setApisTick((t) => t + 1);
      persist();
      runCompileNow();
    },
    newBlankWidget,
    saveCurrentPreset,
    openTransfer,
    downloadJson,
    downloadVwgt,
    exportKomponent,
    importRawOrFile,
    importFile,
    runCompileNow,
  };
}

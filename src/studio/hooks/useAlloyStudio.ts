import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  ALLOY_JSX_SPEC_ADDENDUM,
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
  docHasLiveMotion,
  docHasLiveShader,
  ensureDocumentFontsLoaded,
  execSingleTap,
  setFlowListener,
  extractZipPackageFromBytes,
  getAlloyAiSpecText,
  getEngineState,
  htmlToJsx,
  loadCustomPresets,
  newId,
  prepareExportDoc,
  pushToLanPhone,
  readWorkspaceState,
  renderNativeCanvas,
  sanitizeFontFamily,
  sanitizeUserCss,
  sanitizeUserHtml,
  saveCustomPresets,
  saveWorkspaceState,
  scheduleBakePass,
  setWallpaperScroll,
  sizeLabel,
  validateImportedDoc,
  type JsxCompileDiagnostic,
} from '../../engine/index.ts';
import { showSendDialog } from '../../site/send-dialog.ts';

export type EditorTab = 'jsx' | 'css' | 'json';
export type ActiveModal = null | 'spec' | 'api' | 'import' | 'export';

export interface CompileSummary {
  ok: boolean;
  shortText: string;
  fullText: string;
  meter: string;
  tone: 'ok' | 'warn' | 'err';
  warnings: string[];
  bakedElements: Array<{ el: string; tag: string; reason: string; bytes: number }>;
  bakedBytes: number;
  jsxDiagnostics: JsxCompileDiagnostic[];
  jsxError: string | null;
  isWallpaper: boolean;
  screens: number;
  utilityClassCount: number;
}

const DEFAULT = JSX_PRESETS[0];

// <Api> blueprints declared in Widget.tsx join Studio's connections (so "Connect an API" can fetch them live).
// The source is the truth: a changed URL resets that connection to the new sample; header values typed here stay.
function syncDeclaredApis(conns: any[], specs: any[] | undefined) {
  for (const s of specs || []) {
    const c = conns.find((x) => String(x.id).toLowerCase() === s.id);
    if (c && c.url === s.url && (c.method || 'GET') === s.method) continue;
    const kept = new Map<string, string>((c?.headers || []).map((x: any) => [x.k, x.v]));
    const next = {
      id: s.id,
      name: s.name,
      method: s.method,
      url: s.url,
      headers: (s.headerNames || []).map((k: string) => ({ k, v: kept.get(k) || '' })),
      body: s.body || '',
      allowLocalLan: !!s.allowLocalLan,
      data: s.sample ?? {},
      status: 'sample',
      updatedAt: Date.now(),
    };
    if (c) Object.assign(c, next);
    else conns.push(next);
  }
}

export function useAlloyStudio() {
  const engine = getEngineState();

  const [tab, setTab] = useState<EditorTab>('jsx');
  const [name, setNameState] = useState<string>(DEFAULT.name);
  const [w, setW] = useState<number>(DEFAULT.w);
  const [h, setH] = useState<number>(DEFAULT.h);
  const [jsx, setJsx] = useState<string>(DEFAULT.jsx);
  const [css, setCss] = useState<string>(DEFAULT.css || '');
  const [compiledHtml, setCompiledHtml] = useState<string>('');
  const [compiledJson, setCompiledJson] = useState<string>('');
  const [activePresetId, setActivePresetId] = useState<string>(DEFAULT.id);
  const [scrollX, setScrollX] = useState<number>(0.5);
  const [noticesOpen, setNoticesOpen] = useState<boolean>(false);
  const [activeModal, setActiveModal] = useState<ActiveModal>(null);
  const [toastMsg, setToastMsg] = useState<string>('');
  const [fontsTick, setFontsTick] = useState<number>(0);
  const [apisTick, setApisTick] = useState<number>(0);

  const [summary, setSummary] = useState<CompileSummary>({
    ok: true,
    shortText: 'Ready for Android',
    fullText: 'Ready for Android',
    meter: '',
    tone: 'ok',
    warnings: [],
    bakedElements: [],
    bakedBytes: 0,
    jsxDiagnostics: [],
    jsxError: null,
    isWallpaper: false,
    screens: 1,
    utilityClassCount: 0,
  });

  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const toastTimerRef = useRef<number | undefined>(undefined);
  const compileTimerRef = useRef<number | undefined>(undefined);
  const noticesTouchedRef = useRef<boolean>(false);
  const latestSourceRef = useRef({ jsx, css, w, h, name, activePresetId });
  latestSourceRef.current = { jsx, css, w, h, name, activePresetId };
  // `mode` stays in the saved workspace so older saves with HTML source can be told apart on restore.
  const persist = (jsxSrc: string = latestSourceRef.current.jsx) => saveWorkspaceState({ mode: 'jsx', jsx: jsxSrc });

  const toast = useCallback((msg: string) => {
    setToastMsg(msg);
    window.clearTimeout(toastTimerRef.current);
    toastTimerRef.current = window.setTimeout(() => setToastMsg(''), 2200);
  }, []);

  const runCompileNow = useCallback(
    (override?: Partial<{ jsx: string; css: string; w: number; h: number; name: string }>) => {
      const cur = { ...latestSourceRef.current, ...override };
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
      });

      if (!unified.ok || !unified.compileRes) {
        const errMsg = unified.jsxRes?.error || 'JSX compile error';
        setSummary((prev) => ({
          ...prev,
          ok: false,
          tone: 'err',
          shortText: `JSX error · ${errMsg.slice(0, 72)}`,
          fullText: errMsg,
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
      renderNativeCanvas(canvasRef.current || undefined);

      if (res.pendingBakes && res.pendingBakes.length > 0) {
        scheduleBakePass(res.pendingBakes, () => runCompileNow());
      }

      const kb = ((res.bytes || 0) / 1024).toFixed(1);
      const fontCount = res.fontCount || 0;
      const fontBytes = res.fontBytes || 0;
      const fontKb = (fontBytes / 1024).toFixed(1);
      const nodesUsed = Math.max(res.layerCount || 0, engine.lastRenderStats.nodes || 0);
      const pathsUsed = Math.max(res.pathOps || 0, engine.lastRenderStats.pathOps || 0);
      const blursUsed = Math.max(res.blurCount || 0, engine.lastRenderStats.blurs || 0);
      const bakedCount = (res.bakedElements || []).length;
      const bakedKb = ((res.bakedBytes || 0) / 1024).toFixed(1);
      const nearCap =
        nodesUsed > 200 ||
        pathsUsed > 1600 ||
        blursUsed > 4 ||
        (res.bytes || 0) > VWGT2_LIMITS.targetBytes ||
        fontBytes > VWGT2_LIMITS.maxTotalFontBytes * 0.85;

      const fontPart = fontCount > 0 ? `Fonts ${fontCount}/${VWGT2_LIMITS.maxFonts} (${fontKb} KB)` : 'Fonts 0 KB';
      const bakedPart = bakedCount > 0 ? ` · Baked ${bakedCount} (${bakedKb} KB)` : '';
      const utilPart = unified.jsxRes && unified.jsxRes.utilityClassCount > 0 ? ` · ${unified.jsxRes.utilityClassCount} utils` : '';
      const meter = `Nodes ${nodesUsed}/${VWGT2_LIMITS.maxNodes} · Paths ${pathsUsed}/${VWGT2_LIMITS.maxTotalPathOps} · Blurs ${blursUsed}/${VWGT2_LIMITS.maxBlurs} · ${kb} KB${bakedPart}${utilPart} · ${fontPart}`;
      const warns = res.warnings || [];
      const fullText = (warns.length ? `⚠ ${warns.length} notice${warns.length > 1 ? 's' : ''} · ` : '') + meter;

      let shortText: string;
      if (warns.length > 0 && bakedCount > 0) {
        shortText = `⚠ ${warns.length} warning${warns.length > 1 ? 's' : ''} · ${bakedCount} baked (${bakedKb} KB)`;
      } else if (warns.length > 1) {
        shortText = `⚠ ${warns.length} warnings · ${warns[0]}`;
      } else if (warns.length === 1) {
        shortText = `⚠ ${warns[0]}`;
      } else if (bakedCount > 0) {
        shortText = `Ready · ${bakedCount} baked (${bakedKb} KB) · ${nodesUsed} layers`;
      } else {
        shortText = `JSX → Skia · ${nodesUsed}/${VWGT2_LIMITS.maxNodes} layers`;
      }

      const isWallpaper = engine.doc.kind === 'wallpaper' || (engine.doc.screens || 1) > 1;
      setSummary({
        ok: true,
        shortText,
        fullText,
        meter,
        tone: warns.length || nearCap ? 'warn' : 'ok',
        warnings: warns,
        bakedElements: res.bakedElements || [],
        bakedBytes: res.bakedBytes || 0,
        jsxDiagnostics: unified.jsxRes?.diagnostics || [],
        jsxError: null,
        isWallpaper,
        screens: engine.doc.screens || 1,
        utilityClassCount: unified.jsxRes?.utilityClassCount || 0,
      });

      if (!noticesTouchedRef.current) {
        setNoticesOpen(warns.length > 0 || bakedCount > 0);
      }

      setCompiledJson(JSON.stringify(prepareExportDoc(engine.doc, false), null, 2));
      return res;
    },
    [engine],
  );

  const scheduleCompile = useCallback(
    (override?: Partial<{ jsx: string; css: string; w: number; h: number; name: string }>) => {
      window.clearTimeout(compileTimerRef.current);
      compileTimerRef.current = window.setTimeout(() => {
        runCompileNow(override);
        persist(override?.jsx);
      }, 90);
    },
    [runCompileNow],
  );

  const updateName = useCallback(
    (nextName: string) => {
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
    (val: string) => {
      if (tab === 'jsx') {
        setJsx(val);
        scheduleCompile({ jsx: val });
      } else if (tab === 'css') {
        setCss(val);
        scheduleCompile({ css: val });
      }
    },
    [tab, scheduleCompile],
  );

  const loadPresetById = useCallback(
    (id: string) => {
      const p = [...JSX_PRESETS, ...PRESETS, ...loadCustomPresets()].find((x: { id: string }) => x.id === id);
      if (!p) return false;
      const nextJsx: string = p.jsx || htmlToJsx(p.html || '');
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
      noticesTouchedRef.current = false;
      runCompileNow(next);
      persist(next.jsx);
      return true;
    },
    [engine, runCompileNow],
  );

  const newBlankWidget = useCallback(() => {
    const blankJsx = `export default function MyWidget() {\n  return (\n    <Widget className="flex flex-col justify-between p-4 rounded-3xl bg-alloy-surface border border-alloy-line">\n      <div className="font-mono text-[10px] uppercase tracking-widest text-alloy-copper">Alloy JSX</div>\n      <div className="font-serif text-3xl font-bold text-alloy-ink" fit>{f('df("HH:mm")')}</div>\n      <div className="text-xs text-alloy-muted">{f('wi(temp)')}° · {f('wi(cond)')} · {f('bi(level)')}%</div>\n    </Widget>\n  );\n}`;
    setTab('jsx');
    setNameState('Untitled JSX Widget');
    setJsx(blankJsx);
    setCss('');
    runCompileNow({ jsx: blankJsx, css: '', name: 'Untitled JSX Widget' });
    persist(blankJsx);
  }, [runCompileNow]);

  const saveCurrentPreset = useCallback(() => {
    const label = window.prompt('Save to My widgets as:', latestSourceRef.current.name || 'My widget');
    if (!label || !label.trim()) return;
    const cur = latestSourceRef.current;
    const list = loadCustomPresets();
    const entry = {
      id: newId('pre'),
      name: label.trim().slice(0, 28),
      w: cur.w,
      h: cur.h,
      mode: 'jsx',
      html: compiledHtml,
      jsx: cur.jsx,
      css: cur.css,
    };
    list.push(entry);
    saveCustomPresets(list);
    setActivePresetId(entry.id);
    toast(`Saved "${entry.name}" to My widgets`);
  }, [compiledHtml, toast]);

  const openTransfer = useCallback(async () => {
    runCompileNow();
    const exportDoc = prepareExportDoc(engine.doc, true);
    const info = await buildSendInfo(exportDoc, builtinPresetIdFor(exportDoc));
    showSendDialog(info);
  }, [engine, runCompileNow]);

  const downloadJson = useCallback(() => {
    runCompileNow();
    const target = prepareExportDoc(engine.doc, false);
    const a = document.createElement('a');
    a.href = URL.createObjectURL(new Blob([JSON.stringify(target, null, 2)], { type: 'application/json' }));
    a.download = (target.name || 'widget').toLowerCase().replace(/[^a-z0-9]+/g, '-') + '.json';
    a.click();
    toast('Downloaded .json');
  }, [engine, runCompileNow, toast]);

  const downloadVwgt = useCallback(() => {
    runCompileNow();
    const target = prepareExportDoc(engine.doc, false);
    const zip = buildVwgtZipBytes(JSON.stringify(target, null, 2));
    const a = document.createElement('a');
    a.href = URL.createObjectURL(new Blob([new Uint8Array(zip)], { type: 'application/vnd.vulcanlauncher.vwgt' }));
    a.download = (target.name || 'widget').toLowerCase().replace(/[^a-z0-9]+/g, '-') + '.vwgt';
    a.click();
    toast('Downloaded .vwgt');
  }, [engine, runCompileNow, toast]);

  const exportKomponent = useCallback(() => {
    runCompileNow();
    const komp = buildKomponentFromDoc(engine.doc);
    const a = document.createElement('a');
    a.href = URL.createObjectURL(new Blob([JSON.stringify(komp, null, 2)], { type: 'application/json' }));
    a.download = (engine.doc.name || 'component').toLowerCase().replace(/[^a-z0-9]+/g, '-') + '.vkomp.json';
    a.click();
    toast('Downloaded .vkomp.json');
  }, [engine, runCompileNow, toast]);

  const copyAiPrompt = useCallback(() => {
    const cur = latestSourceRef.current;
    const prompt = `Write a compile-time Alloy JSX/TSX component for a ${cur.w}x${cur.h}dp Android widget (compiled to 100% native Android Skia vwgt-2 — ZERO WebView, ZERO JS on Android).\n\n${ALLOY_JSX_SPEC_ADDENDUM}\n\n${getAlloyAiSpecText()}`;
    navigator.clipboard?.writeText(prompt);
    toast('Copied JSX + vwgt-2 AI prompt!');
  }, [toast]);

  const handleCanvasTap = useCallback(
    (e: React.MouseEvent<HTMLCanvasElement>) => {
      const canvas = canvasRef.current;
      if (!canvas) return;
      const rect = canvas.getBoundingClientRect();
      const x = (e.clientX - rect.left) / engine.zoom;
      const y = (e.clientY - rect.top) / engine.zoom;

      if (docHasLiveShader(engine.doc.root) && rect.width > 0 && rect.height > 0) {
        engine.sim.shaderTouchX = Math.max(0, Math.min(1, (e.clientX - rect.left) / rect.width));
        engine.sim.shaderTouchY = Math.max(0, Math.min(1, (e.clientY - rect.top) / rect.height));
        engine.sim.shaderTouchMs = Date.now();
        renderNativeCanvas(canvas);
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
      runCompileNow();
      if (msgs.length) toast(msgs.join(' · '));
    },
    [engine, runCompileNow, toast],
  );

  const handleWallpaperScroll = useCallback((v01: number) => {
    setScrollX(v01);
    setWallpaperScroll(v01);
  }, []);

  const addFontFile = useCallback(
    async (file: File) => {
      const bytes = new Uint8Array(await file.arrayBuffer());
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
      const nextCss = latestSourceRef.current.css.includes(`"${fam}"`)
        ? latestSourceRef.current.css
        : `${faceCss}\n\n${latestSourceRef.current.css}`.trim();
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
      setFontsTick((t) => t + 1);
      runCompileNow();
      persist();
      toast(`Removed font "${family}"`);
    },
    [engine, runCompileNow, toast],
  );

  const importRawOrFile = useCallback(
    async (rawText: string, bundledFonts?: Record<string, string>) => {
      const parsed = validateImportedDoc(await decodeWidgetPayload(rawText), bundledFonts);
      engine.doc = parsed;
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
    [engine, runCompileNow, toast],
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

  const pushLan = useCallback(async (url: string, token: string) => {
    runCompileNow();
    const res = await pushToLanPhone(url, token);
    if (res?.ok) toast(res.message);
    return res;
  }, [runCompileNow, toast]);

  // A flow that fires in the preview says so, like a tap, and refreshes the panels it changed (globals, counters).
  useEffect(() => {
    setFlowListener((flow, msgs) => {
      toast(`Flow ${flow.id}${msgs.length ? ': ' + msgs.join(' · ') : ''}`);
      window.setTimeout(() => runCompileNow(), 0);
    });
    return () => setFlowListener(null);
  }, [runCompileNow, toast]);

  // Initial boot: restore workspace, handle #preset= or #w= hash
  useEffect(() => {
    // The in-studio Claude generator is gone; don't leave a saved API key behind in this browser.
    try { localStorage.removeItem('alloy_anthropic_api_key_v1'); } catch {}
    const saved = readWorkspaceState();
    let initJsx = DEFAULT.jsx;
    let initCss = DEFAULT.css || '';
    let initW = DEFAULT.w;
    let initH = DEFAULT.h;
    let initName = DEFAULT.name;

    if (saved) {
      if (saved.mode === 'jsx' && saved.jsx) initJsx = String(saved.jsx);
      else if (saved.html) initJsx = htmlToJsx(sanitizeUserHtml(saved.html));
      if (typeof saved.css === 'string') initCss = sanitizeUserCss(saved.css);
      if (saved.w) initW = saved.w;
      if (saved.h) initH = saved.h;
      if (saved.name) initName = saved.name;
      if (saved.activePresetId) setActivePresetId(saved.activePresetId);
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

    const runHashHandlers = async () => {
      const qs = new URLSearchParams(window.location.search || '');
      const wid = qs.get('wid');
      if (wid && /^\d+$/.test(wid)) engine.roundTripWidgetId = wid;

      const raw = (window.location.hash || '') + ' ' + (window.location.search || '');
      if (/[#?&][wc]=/.test(raw)) {
        try {
          await importRawOrFile(raw);
          return;
        } catch {}
      }

      const m = /[#&]preset=([\w-]+)/.exec(window.location.hash);
      if (m) {
        const loaded = loadPresetById(m[1]);
        const send = /[#&]send\b/.test(window.location.hash);
        window.history.replaceState(null, '', window.location.pathname + window.location.search);
        if (loaded && send) {
          const exportDoc = prepareExportDoc(engine.doc, true);
          const info = await buildSendInfo(exportDoc, builtinPresetIdFor(exportDoc));
          showSendDialog(info);
        }
        return;
      }

      runCompileNow({ jsx: initJsx, css: initCss, w: initW, h: initH, name: initName });
    };

    runHashHandlers();

    const onHash = () => {
      runHashHandlers();
    };
    window.addEventListener('hashchange', onHash);
    return () => window.removeEventListener('hashchange', onHash);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  // Periodic clock refresh + live motion / timer ticker + 30fps shader rAF loop + resize
  useEffect(() => {
    let resizeTimer: number | undefined;
    const onResize = () => {
      window.clearTimeout(resizeTimer);
      resizeTimer = window.setTimeout(() => renderNativeCanvas(canvasRef.current || undefined), 120);
    };
    window.addEventListener('resize', onResize);

    const slowInterval = window.setInterval(() => runCompileNow(), 30000);
    const motionInterval = window.setInterval(() => {
      const hasActiveTimer =
        engine.sim.timerState &&
        Object.values(engine.sim.timerState).some((t: any) => t && t.running && t.targetMs > Date.now());
      if ((hasActiveTimer || docHasLiveMotion(engine.doc.root)) && !docHasLiveShader(engine.doc.root)) {
        renderNativeCanvas(canvasRef.current || undefined);
      }
    }, 200);

    let rafId = 0;
    let lastShaderMs = 0;
    const tickShader = (ts: number) => {
      if (docHasLiveShader(engine.doc.root) && ts - lastShaderMs >= 33) {
        lastShaderMs = ts;
        renderNativeCanvas(canvasRef.current || undefined);
      }
      rafId = window.requestAnimationFrame(tickShader);
    };
    rafId = window.requestAnimationFrame(tickShader);

    return () => {
      window.removeEventListener('resize', onResize);
      window.clearInterval(slowInterval);
      window.clearInterval(motionInterval);
      window.cancelAnimationFrame(rafId);
    };
  }, [engine, runCompileNow]);

  // Native wheel scroll for data-scroll repeat lists
  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const onWheel = (e: WheelEvent) => {
      if (!engine.renderedScrollBoxes.length) return;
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

  const editorValue = useMemo(() => {
    if (tab === 'jsx') return jsx;
    if (tab === 'css') return css;
    return compiledJson;
  }, [tab, jsx, css, compiledJson]);

  const editorReadOnly = tab === 'json';

  const sizeSummaryLabel = `${sizeLabel(w, h)} · ${w}×${h} dp`;

  return {
    tab,
    setTab,
    name,
    updateName,
    w,
    h,
    updateSize,
    sizeSummaryLabel,
    activePresetId,
    loadPresetById,
    editorValue,
    editorReadOnly,
    updateCode,
    canvasRef,
    handleCanvasTap,
    summary,
    noticesOpen,
    toggleNotices: () => {
      noticesTouchedRef.current = true;
      setNoticesOpen((o) => !o);
    },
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
    copyAiPrompt,
    importRawOrFile,
    importFile,
    pushLan,
    runCompileNow,
  };
}

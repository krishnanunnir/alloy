import React, { useCallback, useEffect, useRef, useState } from 'react';
import { buildSendInfo, builtinPresetIdFor, getEngineState, prepareExportDoc, readLook, themeLink, type AlloyLook, type ThemePart } from '../engine/index.ts';
import { showSendDialog, type SendKind } from '../site/send-dialog.ts';
import type { CodeEditorHandle } from './components/CodeEditor.tsx';
import { EditorPane } from './components/EditorPane.tsx';
import { LookMode, useWallpaperUri, wallpaperKind } from './components/LookMode.tsx';
import { Modals, type AddApiPayload } from './components/Modals.tsx';
import { PreviewStage } from './components/PreviewStage.tsx';
import { TopBar } from './components/TopBar.tsx';
import { useAlloyStudio } from './hooks/useAlloyStudio.ts';
import { addWidget, builtinLook, hasPiece, lookFileUrlFromHash, lookFromUrl, lookHash, replaceWidget, sameLook, selForParts, setPiece, type Sel } from './look.ts';
import { docToLookWidget, PRESET_BY_ID, widgetDoc } from './look-docs.ts';

const SPLIT_STORAGE_KEY = 'alloy_studio_split_pct_v1';
// The look being edited, so a reload opens it again.
const LOOK_STORAGE_KEY = 'alloy_studio_look_v2';
// Links about one widget open in Code mode; everything else opens in Look mode.
const CODE_LINK = /[#?&](?:[wc]|new|preset)=/;
const SEND_BASE = 'https://alloy.vulcanlauncher.dev/open';

type Mode = 'look' | 'code';

function readStoredLook(): AlloyLook | null {
  try {
    const raw = localStorage.getItem(LOOK_STORAGE_KEY);
    return raw ? readLook(JSON.parse(raw)) : null;
  } catch {
    return null;
  }
}

function initialState(): { mode: Mode; look: AlloyLook; sel: Sel | null } {
  const linked = lookFromUrl(location.href);
  if (linked) {
    const { parts, ...look } = linked;
    return { mode: 'look', look, sel: selForParts(look, parts) };
  }
  const look = readStoredLook() ?? builtinLook('groove')!;
  const mode: Mode = CODE_LINK.test(location.hash + location.search) ? 'code' : 'look';
  return { mode, look, sel: selForParts(look) };
}

/** Message shown when a `#look=https://…` file link is opened in the web Studio. */
const LOOK_FILE_URL_NOTICE = 'Remote look links (#look=https://…) open in the Alloy Android app. Install Alloy on your phone and open the link there.';

const lookSummary = (look: AlloyLook) =>
  [
    look.wallpaper ? wallpaperKind(look.wallpaper) : '',
    look.widgets.length ? `${look.widgets.length} widget${look.widgets.length > 1 ? 's' : ''}` : '',
    look.icons ? 'Icons' : '',
  ].filter(Boolean).join(' · ');
const DEFAULT_SPLIT_PCT = 44;

function readInitialSplit(): number {
  try {
    const raw = Number(localStorage.getItem(SPLIT_STORAGE_KEY));
    if (Number.isFinite(raw) && raw >= 28 && raw <= 72) return raw;
  } catch {}
  return DEFAULT_SPLIT_PCT;
}

function injectApiIntoJsx(source: string, apiTagCode: string, bindingsCode: string): string {
  let next = source;
  const openMatch = /<Widget\b[^>]*>/.exec(next);
  if (openMatch) {
    const insertAt = openMatch.index + openMatch[0].length;
    next = `${next.slice(0, insertAt)}\n      ${apiTagCode}${next.slice(insertAt)}`;
  } else {
    next = `${apiTagCode}\n${next}`;
  }

  if (bindingsCode.trim()) {
    const indented = bindingsCode
      .trim()
      .split('\n')
      .map((line) => `      ${line}`)
      .join('\n');
    const closeIdx = next.lastIndexOf('</Widget>');
    if (closeIdx >= 0) {
      const beforeClose = next.slice(0, closeIdx);
      const lineStart = beforeClose.lastIndexOf('\n') + 1;
      next = `${next.slice(0, lineStart)}${indented}\n${next.slice(lineStart)}`;
    } else {
      next = `${next}\n${indented}\n`;
    }
  }
  return next;
}

export const App: React.FC = () => {
  const studio = useAlloyStudio();
  const [init] = useState(initialState);
  const [mode, setMode] = useState<Mode>(init.mode);
  const [look, setLookState] = useState<AlloyLook>(init.look);
  const [base, setBase] = useState<AlloyLook>(init.look);
  const [sel, setSel] = useState<Sel | null>(init.sel);
  // The widget open in Code mode: its index in the look, a new one to add, or none (plain widget editing).
  const [editing, setEditing] = useState<number | 'new' | null>(null);
  const [looksOpen, setLooksOpen] = useState(false);
  const lookRef = useRef(look);
  const wallUri = useWallpaperUri(look);
  lookRef.current = look;
  const setLook = useCallback((f: (l: AlloyLook) => AlloyLook) => setLookState((l) => f(l)), []);
  const codeEditorRef = useRef<CodeEditorHandle | null>(null);
  const splitRef = useRef<HTMLElement | null>(null);
  const snippetRafRef = useRef<number[]>([]);
  const studioTabRef = useRef(studio.tab);
  studioTabRef.current = studio.tab;
  const [splitPct, setSplitPct] = useState<number>(readInitialSplit);
  const [draggingSplit, setDraggingSplit] = useState<boolean>(false);

  useEffect(() => () => {
    snippetRafRef.current.forEach((id) => window.cancelAnimationFrame(id));
    snippetRafRef.current = [];
  }, []);

  const insertSnippet = useCallback(
    (code: string, targetTab?: 'jsx' | 'css') => {
      const desiredTab: 'jsx' | 'css' = targetTab ?? studio.tab;
      if (studio.tab !== desiredTab) {
        studio.setTab(desiredTab);
        snippetRafRef.current.forEach((id) => window.cancelAnimationFrame(id));
        const r1 = window.requestAnimationFrame(() => {
          const r2 = window.requestAnimationFrame(() => {
            snippetRafRef.current = [];
            if (studioTabRef.current === desiredTab) {
              codeEditorRef.current?.insertSnippet(code);
            }
          });
          snippetRafRef.current = [r2];
        });
        snippetRafRef.current = [r1];
        return;
      }
      codeEditorRef.current?.insertSnippet(code);
    },
    [studio],
  );

  const handleAddApiToWidget = useCallback(
    (payload: AddApiPayload) => {
      studio.registerLiveApiData({
        id: payload.id,
        name: payload.name,
        url: payload.url,
        method: payload.method,
        headerNames: payload.headerNames,
        body: payload.body,
        allowLocalLan: payload.allowLocalLan,
        data: payload.data,
        status: payload.status,
      });
      if (studio.tab !== 'jsx') studio.setTab('jsx');
      const nextJsx = injectApiIntoJsx(studio.jsx, payload.apiTagCode, payload.bindingsCode);
      studio.updateCode(nextJsx, 'jsx');
      studio.toast(`Added <Api id="${payload.id}" /> to Widget.tsx`);
    },
    [studio],
  );

  // Dragging split divider
  useEffect(() => {
    if (!draggingSplit) return;
    const onMove = (e: PointerEvent) => {
      const el = splitRef.current;
      if (!el) return;
      const rect = el.getBoundingClientRect();
      if (rect.width <= 0) return;
      const pct = Math.max(28, Math.min(72, ((e.clientX - rect.left) / rect.width) * 100));
      setSplitPct(pct);
    };
    const onUp = () => setDraggingSplit(false);
    document.body.style.cursor = 'col-resize';
    document.body.style.userSelect = 'none';
    window.addEventListener('pointermove', onMove);
    window.addEventListener('pointerup', onUp);
    return () => {
      document.body.style.cursor = '';
      document.body.style.userSelect = '';
      window.removeEventListener('pointermove', onMove);
      window.removeEventListener('pointerup', onUp);
    };
  }, [draggingSplit]);

  useEffect(() => {
    if (!draggingSplit) {
      try {
        localStorage.setItem(SPLIT_STORAGE_KEY, String(Math.round(splitPct)));
      } catch {}
    }
  }, [draggingSplit, splitPct]);

  const loadLook = useCallback((next: AlloyLook, parts?: ThemePart[]) => {
    setLookState(next);
    setBase(next);
    setSel(selForParts(next, parts));
    setEditing(null);
    setMode('look');
  }, []);

  // Keep the address bar a live link to the look, and the look itself for the next visit.
  useEffect(() => {
    if (mode !== 'look') return;
    const id = window.setTimeout(() => {
      // Preserve `#look=https://…` links until the user explicitly loads or edits a look.
      if (!lookFileUrlFromHash(location.href)) {
        try {
          history.replaceState(null, '', location.pathname + lookHash(look));
        } catch {} // a look past the link limit keeps the last good address
      }
      try {
        localStorage.setItem(LOOK_STORAGE_KEY, JSON.stringify(look));
      } catch {}
    }, 300);
    return () => window.clearTimeout(id);
  }, [look, mode]);

  // A look link pasted into the address bar opens like any other.
  useEffect(() => {
    const onHash = () => {
      const fileUrl = lookFileUrlFromHash(location.href);
      if (fileUrl) {
        studio.toast(LOOK_FILE_URL_NOTICE);
        return;
      }
      const linked = lookFromUrl(location.href);
      if (!linked) {
        if (CODE_LINK.test(location.hash)) setMode('code');
        return;
      }
      const { parts, ...next } = linked;
      if (!sameLook(next, lookRef.current)) loadLook(next, parts);
    };
    window.addEventListener('hashchange', onHash);
    return () => window.removeEventListener('hashchange', onHash);
  }, [loadLook]);

  // On first mount, surface a `#look=https://…` file link with a clear message.
  useEffect(() => {
    if (lookFileUrlFromHash(location.href)) {
      studio.toast(LOOK_FILE_URL_NOTICE);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  /** Put the widget open in Code mode back into the look; true when saved (or nothing to save), false on failure. */
  const commitCode = useCallback(async (): Promise<boolean> => {
    if (editing === null) return true;
    const compiled = studio.runCompileNow();
    if (!compiled) {
      studio.toast('Fix the compile error before saving this widget into the look.');
      return false;
    }
    const doc = getEngineState().doc;
    const w = await docToLookWidget(doc);
    const latest = lookRef.current;
    let next = latest;
    let nextSel: Sel = editing === 'new' ? latest.widgets.length : Math.min(editing, Math.max(0, latest.widgets.length - 1));
    if (doc.kind === 'wallpaper') {
      if ('clock' in w || 'player' in w) {
        studio.toast('This wallpaper can’t be saved into a look.');
        return false;
      }
      next = setPiece(latest, 'wallpaper', w);
      nextSel = 'wallpaper';
    } else {
      try {
        next = editing === 'new' || editing >= latest.widgets.length
          ? addWidget(latest, w)
          : replaceWidget(latest, editing, w);
        nextSel = editing === 'new' || editing >= latest.widgets.length ? next.widgets.length - 1 : editing;
      } catch (e) {
        studio.toast((e as Error).message);
        return false;
      }
    }
    setLookState(next);
    lookRef.current = next;
    setSel(nextSel);
    setEditing(null);
    return true;
  }, [editing, studio]);

  const goLook = useCallback(async () => {
    if (!(await commitCode())) return;
    setMode('look');
  }, [commitCode]);

  const openCode = useCallback(async (i: number | 'new') => {
    const w = i === 'new' ? null : lookRef.current.widgets[i];
    try {
      if (!w) studio.newBlankWidget();
      else if ('preset' in w) {
        if (!studio.loadPresetById(w.preset)) throw Error('unknown');
      } else if ('w' in w) await studio.importRawOrFile('#w=' + w.w);
      else return;
    } catch {
      studio.toast('Couldn’t open this widget’s code.');
      return;
    }
    if (lookRef.current.wallpaper) studio.setBackdrop('photo');
    setEditing(i);
    setMode('code');
  }, [studio]);

  // The Code switch edits the selected widget when it has code, else whatever is in the editor.
  const goCode = useCallback(() => {
    const w = typeof sel === 'number' ? lookRef.current.widgets[sel] : undefined;
    if (w && ('w' in w || ('preset' in w && PRESET_BY_ID.has(w.preset)))) openCode(sel as number);
    else setMode('code');
  }, [sel, openCode]);

  const lookLink = (l: AlloyLook, parts?: ThemePart[]) => {
    try {
      return themeLink({ ...l, name: l.name.trim() || 'Untitled' }, parts);
    } catch {
      studio.toast('This look is too large for a link. Remove an edited widget and try again.');
      return null;
    }
  };
  const showLink = (l: AlloyLook, link: string, kind: SendKind = 'Theme') =>
    showSendDialog({ kind, name: l.name.trim() || 'Untitled', size: lookSummary(l), link, deepLink: link.replace(SEND_BASE, 'alloy://import') });

  const sendLook = async () => {
    if (mode === 'code' && !(await commitCode())) return;
    const l = lookRef.current;
    const link = lookLink(l);
    if (link) showLink(l, link);
  };
  const shareLook = async () => {
    if (mode === 'code' && !(await commitCode())) return;
    const l = lookRef.current;
    const link = lookLink(l);
    if (!link) return;
    try {
      await navigator.clipboard.writeText(link);
      studio.toast('Link copied');
    } catch {
      showLink(l, link);
    }
  };

  const sendPiece = async (s: Sel) => {
    if (!hasPiece(look, s)) return;
    const w = s === 'wallpaper' ? look.wallpaper! : s === 'icons' ? null : look.widgets[s];
    if (w && ('preset' in w || 'w' in w)) {
      const doc = await widgetDoc(w);
      if (!doc) {
        studio.toast('This piece can’t be read here.');
        return;
      }
      const exportDoc = prepareExportDoc(doc, true);
      const info = await buildSendInfo(exportDoc, builtinPresetIdFor(exportDoc));
      showSendDialog({ ...info, kind: s === 'wallpaper' ? 'Wallpaper' : 'Widget' });
      return;
    }
    // Still wallpapers, theme widgets and icons travel in a look link that names their part.
    const part: ThemePart = s === 'wallpaper' ? 'wallpaper' : s === 'icons' ? 'icons' : 'widgets';
    const link = lookLink(look, [part]);
    if (link) showLink(look, link, part === 'icons' ? 'Icons' : 'Theme');
  };

  const openLink = (text: string) => {
    // Raw JSON is widget data, never a link: skip all link shortcuts so `?p=` inside data isn't misrouted.
    const trimmed = text.trim();
    if (trimmed.startsWith('{') || trimmed.startsWith('[')) {
      studio.importRawOrFile(text).then(
        () => { setEditing(null); setMode('code'); },
        () => studio.toast('That widget data couldn’t be imported.'),
      );
      return true;
    }
    const fileUrl = lookFileUrlFromHash(text);
    if (fileUrl) {
      studio.toast(LOOK_FILE_URL_NOTICE);
      return true;
    }
    const linked = lookFromUrl(text);
    if (linked) {
      const { parts, ...next } = linked;
      loadLook(next, parts);
      return true;
    }
    const presetMatch = /[#?&]preset=([\w-]+)/.exec(text);
    if (presetMatch) {
      if (studio.loadPresetById(presetMatch[1])) {
        setEditing(null);
        setMode('code');
        return true;
      }
      studio.toast('That preset couldn’t be found.');
      return false;
    }
    if (/[#?&][wcp]=/.test(text)) {
      studio.importRawOrFile(text).then(
        () => { setEditing(null); setMode('code'); },
        () => studio.toast('That link couldn’t be opened.'),
      );
      return true;
    }
    studio.toast('That isn’t an Alloy link. Look links contain #theme=, widget links #w= or #p=.');
    return false;
  };

  const edited = !sameLook(look, base);
  const editingName = editing === null ? null : editing === 'new' ? 'a new widget' : null;

  return (
    <div className="app" id="app">
      <header className="studio-head">
        <div className="hl">
          <a className="brand" href="/" title="Alloy home"><img src="icon.svg" alt="Alloy home" /></a>
          <span className="crumb">Studio /</span>
          <input
            className="lookName"
            value={look.name}
            maxLength={48}
            aria-label="Look name"
            onChange={(e) => setLook((l) => ({ ...l, name: e.target.value }))}
            onBlur={() => !look.name.trim() && setLook((l) => ({ ...l, name: base.name }))}
          />
          {edited && <span className="edited">(edited)</span>}
          {mode === 'look' && (
            <button className="btn sm" onClick={() => setLooksOpen(true)}>Looks</button>
          )}
        </div>
        <div className="mid seg" role="group" aria-label="Mode">
          <button aria-pressed={mode === 'look'} onClick={() => mode !== 'look' && goLook()}>Look</button>
          <button aria-pressed={mode === 'code'} onClick={() => mode !== 'code' && goCode()}>Code</button>
        </div>
        <div className="hr">
          <button className="btn sm" onClick={shareLook} title="Copy a link to the whole look">Share link</button>
          <button className="btn p sm" onClick={sendLook} title="Send the whole look to your phone">Send to phone</button>
        </div>
      </header>

      <div className="studio-desk" hidden={mode !== 'look'}>
        <LookMode
          look={look}
          setLook={setLook}
          sel={sel}
          setSel={setSel}
          onLoad={(l) => loadLook(l)}
          onOpenLink={openLink}
          onEditCode={openCode}
          onNewCode={() => openCode('new')}
          onSendPiece={sendPiece}
          looksOpen={looksOpen}
          setLooksOpen={setLooksOpen}
          toast={studio.toast}
        />
      </div>

      <div className="studio-desk code-desk" hidden={mode !== 'code'}>
      <div className="code-ctx">
        {editing === null ? (
          <>
            <span>This widget isn’t part of <b>{look.name}</b>.</span>
            <button onClick={() => { setEditing('new'); }}>Add it to the look</button>
          </>
        ) : (
          <>
            <span>
              Editing {editingName ?? <b>{studio.name}</b>} in <b>{look.name}</b>. The look gets your changes when you go back.
            </span>
          </>
        )}
        <span className="sp" />
        <button onClick={goLook}>← Back to look</button>
      </div>
      <TopBar
        name={studio.name}
        onNameChange={studio.updateName}
        w={studio.w}
        h={studio.h}
        onSizeChange={studio.updateSize}
        activePresetId={studio.activePresetId}
        customPresets={studio.customPresets}
        onSelectPreset={studio.loadPresetById}
        onNewBlank={studio.newBlankWidget}
        onDeleteCustomPreset={studio.deleteCustomPreset}
        onOpen={() => studio.setActiveModal('import')}
        onSend={studio.openTransfer}
      />

      <main
        ref={splitRef}
        className={`split${draggingSplit ? ' is-dragging' : ''}`}
        style={{ ['--split-left' as string]: `${splitPct}%` }}
      >
        <PreviewStage
          stageRef={studio.stageRef}
          canvasRef={studio.canvasRef}
          w={studio.w}
          h={studio.h}
          zoom={studio.zoom}
          backdrop={studio.backdrop}
          wallpaper={wallUri || undefined}
          onBackdropChange={studio.setBackdrop}
          onCanvasTap={studio.handleCanvasTap}
          summary={studio.summary}
          scrollX={studio.scrollX}
          onWallpaperScroll={studio.handleWallpaperScroll}
          simOpen={studio.simOpen}
          onToggleSim={studio.toggleSim}
          globals={studio.globals}
          apis={studio.widgetApis}
          sim={studio.sim}
          onUpdateGlobal={studio.updateGlobal}
          onFetchApi={studio.fetchWidgetApi}
          onSetApiHeader={studio.setWidgetApiHeader}
          onInsertSnippet={insertSnippet}
          onOpenAddApi={() => studio.setActiveModal('api')}
          onUpdateSim={studio.updateSim}
          onResetSim={studio.resetSim}
          onFireEvent={studio.onFireEvent}
          onClearSceneVars={studio.onClearSceneVars}
          onInsertGlobalSnippet={() =>
            insertSnippet('<Global name="accent" value="#D44B1A" type="color" label="Accent" />', 'jsx')
          }
        />

        <div
          className="split-handle"
          role="separator"
          aria-orientation="vertical"
          aria-label="Resize preview and editor panes"
          title="Drag to resize · Double-click to reset"
          onPointerDown={(e) => {
            e.preventDefault();
            setDraggingSplit(true);
          }}
          onDoubleClick={() => setSplitPct(DEFAULT_SPLIT_PCT)}
        />

        <EditorPane
          editorRef={codeEditorRef}
          tab={studio.tab}
          hasCss={studio.hasCss}
          onSelectTab={studio.setTab}
          editorValue={studio.editorValue}
          onCodeChange={(val) => studio.updateCode(val)}
          onInsertSnippet={insertSnippet}
          onFormatCode={studio.formatCurrentCode}
          canResetPreset={studio.canResetPreset}
          onResetPreset={studio.resetCurrentPreset}
          onRequestSave={() => studio.setActiveModal('save')}
          summary={studio.summary}
          fonts={studio.fonts}
          onAddFontFile={studio.addFontFile}
          onRemoveFont={studio.removeFont}
          onOpenModal={studio.setActiveModal}
          onNewBlank={studio.newBlankWidget}
        />
      </main>
      </div>

      <Modals
        activeModal={studio.activeModal}
        onClose={() => studio.setActiveModal(null)}
        onAddApiToWidget={handleAddApiToWidget}
        onImportText={studio.importRawOrFile}
        onImportFile={studio.importFile}
        onDownloadVwgt={studio.downloadVwgt}
        onDownloadJson={studio.downloadJson}
        onExportKomponent={studio.exportKomponent}
        currentName={studio.name}
        activeCustomPreset={studio.activeCustomPreset}
        onSavePreset={studio.saveCurrentPreset}
        toast={studio.toast}
      />

      <div className={`toast${studio.toastMsg ? ' show' : ''}`} id="toast">
        {studio.toastMsg}
      </div>
    </div>
  );
};

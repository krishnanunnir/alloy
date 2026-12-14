import React, { useCallback, useEffect, useRef, useState } from 'react';
import type { CodeEditorHandle } from './components/CodeEditor.tsx';
import { EditorPane } from './components/EditorPane.tsx';
import { Modals, type AddApiPayload } from './components/Modals.tsx';
import { PreviewStage } from './components/PreviewStage.tsx';
import { TopBar } from './components/TopBar.tsx';
import { useAlloyStudio } from './hooks/useAlloyStudio.ts';

const SPLIT_STORAGE_KEY = 'alloy_studio_split_pct_v1';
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
  const codeEditorRef = useRef<CodeEditorHandle | null>(null);
  const splitRef = useRef<HTMLElement | null>(null);
  const [splitPct, setSplitPct] = useState<number>(readInitialSplit);
  const [draggingSplit, setDraggingSplit] = useState<boolean>(false);

  const insertSnippet = useCallback(
    (code: string, targetTab?: 'jsx' | 'css') => {
      const desiredTab: 'jsx' | 'css' = targetTab ?? studio.tab;
      if (studio.tab !== desiredTab) {
        studio.setTab(desiredTab);
        window.requestAnimationFrame(() => {
          window.requestAnimationFrame(() => {
            codeEditorRef.current?.insertSnippet(code);
          });
        });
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
      const nextJsx = injectApiIntoJsx(studio.editorValue, payload.apiTagCode, payload.bindingsCode);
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

  return (
    <div className="app" id="app">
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

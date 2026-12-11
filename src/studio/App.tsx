import React from 'react';
import { EditorPane } from './components/EditorPane.tsx';
import { Modals } from './components/Modals.tsx';
import { PreviewStage } from './components/PreviewStage.tsx';
import { TopBar } from './components/TopBar.tsx';
import { useAlloyStudio } from './hooks/useAlloyStudio.ts';

export const App: React.FC = () => {
  const studio = useAlloyStudio();

  return (
    <div className="app" id="app">
      <TopBar
        name={studio.name}
        onNameChange={studio.updateName}
        w={studio.w}
        h={studio.h}
        onSizeChange={studio.updateSize}
        activePresetId={studio.activePresetId}
        onSelectPreset={studio.loadPresetById}
        onSave={studio.saveCurrentPreset}
        onSend={studio.openTransfer}
      />

      <main className="split">
        <PreviewStage
          canvasRef={studio.canvasRef}
          onCanvasTap={studio.handleCanvasTap}
          summary={studio.summary}
          noticesOpen={studio.noticesOpen}
          onToggleNotices={studio.toggleNotices}
          sizeSummaryLabel={studio.sizeSummaryLabel}
          scrollX={studio.scrollX}
          onWallpaperScroll={studio.handleWallpaperScroll}
        />

        <EditorPane
          tab={studio.tab}
          onSelectTab={studio.setTab}
          editorValue={studio.editorValue}
          editorReadOnly={studio.editorReadOnly}
          onCodeChange={studio.updateCode}
          summary={studio.summary}
          fonts={studio.fonts}
          onAddFontFile={studio.addFontFile}
          onRemoveFont={studio.removeFont}
          onOpenModal={studio.setActiveModal}
          onCopyAiPrompt={studio.copyAiPrompt}
          onNewBlank={studio.newBlankWidget}
        />
      </main>

      <Modals
        activeModal={studio.activeModal}
        onClose={() => studio.setActiveModal(null)}
        onInsertSnippet={(code) => studio.updateCode(studio.editorValue + code)}
        onCopyAiPrompt={studio.copyAiPrompt}
        apiConns={studio.apiConns}
        onApisChanged={studio.refreshApis}
        onImportText={studio.importRawOrFile}
        onImportFile={studio.importFile}
        onDownloadVwgt={studio.downloadVwgt}
        onDownloadJson={studio.downloadJson}
        onExportKomponent={studio.exportKomponent}
        onPushLan={studio.pushLan}
        toast={studio.toast}
      />

      <div className={`toast${studio.toastMsg ? ' show' : ''}`} id="toast">
        {studio.toastMsg}
      </div>
    </div>
  );
};

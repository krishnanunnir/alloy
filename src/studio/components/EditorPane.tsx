import React, { useEffect, useRef, useState } from 'react';
import type { ActiveModal, CompileSummary, EditorTab } from '../hooks/useAlloyStudio.ts';
import { CodeEditor, type CodeEditorHandle } from './CodeEditor.tsx';
import {
  IconAlert,
  IconAlign,
  IconBook,
  IconClose,
  IconCode,
  IconDownload,
  IconFile,
  IconFont,
  IconMore,
  IconPlug,
  IconPlus,
  IconReset,
  IconUpload,
} from './Icons.tsx';

interface EditorPaneProps {
  editorRef: React.RefObject<CodeEditorHandle | null>;
  tab: EditorTab;
  hasCss: boolean;
  onSelectTab: (t: EditorTab) => void;
  editorValue: string;
  onCodeChange: (v: string) => void;
  onInsertSnippet: (code: string, targetTab?: EditorTab) => void;
  onFormatCode: () => void;
  canResetPreset: boolean;
  onResetPreset: () => void;
  onRequestSave: () => void;
  summary: CompileSummary;
  fonts: Record<string, { bytes: number; fmt: string; b64: string }>;
  onAddFontFile: (f: File) => void;
  onRemoveFont: (fam: string) => void;
  onOpenModal: (m: ActiveModal) => void;
  onNewBlank: () => void;
}

const JSX_SNIPPETS: Array<[string, string, string]> = [
  ['<Clock live />', 'Analog clock', '<Clock kind="braun" live showSec className="size-24" />'],
  ['<Progress ring />', 'Ring / bar / arc', '<Progress value="$bi(level)$" kind="ring" thickness={5} fill="#D44B1A" className="size-10" />'],
  ['<Chart area />', 'Weather / telemetry chart', '<Chart source="weather.hourly_temp" kind="area" className="w-full h-10 text-orange-600" />'],
  ['<Each scroll />', 'Scrollable list', '<Each from="api.hn.items" limit={6} scroll gap={6}>\n  <div className="text-xs">{expr("item.title")}</div>\n</Each>'],
  ['<Pager flip />', 'Tap-switched faces', '<Pager mode="manual" transition="flip" touch="pager:next">\n  <Page>Face 1</Page>\n  <Page>Face 2</Page>\n</Pager>'],
  ['<Heatmap />', 'Contribution grid', '<Heatmap source="habit" cols={12} rows={7} className="w-48 h-20" />'],
  ['<Qr />', 'Native QR code', '<Qr value="https://vulcanlauncher.dev" className="size-20" />'],
  ['<Global />', 'Customize knob', '<Global name="accent" value="#D44B1A" type="color" label="Accent" />'],
  ['{f("df(HH:mm)")}', 'Live time formula', `{f('df("HH:mm")')}`],
  ['{f("wi(temp)")}', 'Live temperature', `{f('wi(temp)')}`],
];

export const EditorPane: React.FC<EditorPaneProps> = ({
  editorRef,
  tab,
  hasCss,
  onSelectTab,
  editorValue,
  onCodeChange,
  onInsertSnippet,
  onFormatCode,
  canResetPreset,
  onResetPreset,
  onRequestSave,
  summary,
  fonts,
  onAddFontFile,
  onRemoveFont,
  onOpenModal,
  onNewBlank,
}) => {
  const menuRef = useRef<HTMLDetailsElement | null>(null);
  const snippetMenuRef = useRef<HTMLDetailsElement | null>(null);
  const [dropActive, setDropActive] = useState(false);

  useEffect(() => {
    const onDocClick = (e: MouseEvent) => {
      const target = e.target as Node;
      if (menuRef.current?.open && !menuRef.current.contains(target)) {
        menuRef.current.open = false;
      }
      if (snippetMenuRef.current?.open && !snippetMenuRef.current.contains(target)) {
        snippetMenuRef.current.open = false;
      }
    };
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        if (menuRef.current) menuRef.current.open = false;
        if (snippetMenuRef.current) snippetMenuRef.current.open = false;
      }
    };
    document.addEventListener('mousedown', onDocClick);
    document.addEventListener('keydown', onKey);
    return () => {
      document.removeEventListener('mousedown', onDocClick);
      document.removeEventListener('keydown', onKey);
    };
  }, []);

  const fontEntries = Object.entries(fonts || {});
  const errorDiags = summary.jsxDiagnostics.filter((d) => d.severity === 'error');
  const warningDiags = summary.jsxDiagnostics.filter((d) => d.severity === 'warning');
  const showBanner = Boolean(summary.jsxError || errorDiags.length > 0 || warningDiags.length > 0);
  const showCssTab = hasCss || tab === 'css';
  const dotTone = summary.jsxError || errorDiags.length > 0 ? 'err' : warningDiags.length > 0 ? 'warn' : 'ok';

  return (
    <section
      className={`editor-card${dropActive ? ' drop-active' : ''}`}
      id="editorCard"
      onDragOver={(e) => {
        e.preventDefault();
        setDropActive(true);
      }}
      onDragLeave={() => setDropActive(false)}
      onDrop={async (e) => {
        e.preventDefault();
        setDropActive(false);
        const files = [...(e.dataTransfer?.files || [])];
        for (const f of files) {
          if (/\.(ttf|otf|ttc|woff2?)$/i.test(f.name || '')) {
            await onAddFontFile(f);
          }
        }
      }}
    >
      <div className="pane-head">
        <div className="pane-head-left">
          {showCssTab ? (
            <div className="utabs">
              <button className={tab === 'jsx' ? 'active' : ''} onClick={() => onSelectTab('jsx')}>
                <span className={`file-dot ${dotTone}`} aria-hidden="true" />
                <span>Widget.tsx</span>
              </button>
              <button id="tabCss" className={tab === 'css' ? 'active' : ''} onClick={() => onSelectTab('css')}>
                CSS
              </button>
            </div>
          ) : (
            <div className="file-title">
              <span className={`file-dot ${dotTone}`} aria-hidden="true" />
              <span>Widget.tsx</span>
            </div>
          )}
        </div>

        <div className="pane-actions">
          <details className="menu" ref={snippetMenuRef}>
            <summary className="pane-pill" title="Insert a component or live formula">
              <IconPlus size={12} />
              <span>Insert</span>
            </summary>
            <div
              className="menu-pop wide-pop"
              onClick={(e) => {
                if (!(e.target as HTMLElement).closest('summary') && snippetMenuRef.current) {
                  snippetMenuRef.current.open = false;
                }
              }}
            >
              {JSX_SNIPPETS.map(([lbl, desc, code]) => (
                <button key={lbl} className="snippet-item" onClick={() => onInsertSnippet(code, 'jsx')}>
                  <span className="snippet-code">{lbl}</span>
                  <span className="snippet-desc">{desc}</span>
                </button>
              ))}
            </div>
          </details>

          <button
            type="button"
            className="pane-pill"
            onClick={onNewBlank}
            title="Reset editor to a blank widget"
          >
            <IconReset size={12} />
            <span>Reset</span>
          </button>

          <a
            className="pane-pill"
            href="docs.html#reference"
            target="_blank"
            rel="noopener noreferrer"
            title="Open the Alloy Docs & Reference in a new tab"
          >
            <IconBook size={12} />
            <span>Docs</span>
          </a>

          <details className="menu" id="moreMenu" ref={menuRef}>
            <summary className="dots" aria-label="More editor tools" title="More editor tools">
              <IconMore size={15} />
            </summary>
            <div
              className="menu-pop tools-pop"
              onClick={(e) => {
                if (!(e.target as HTMLElement).closest('summary,input') && menuRef.current) {
                  menuRef.current.open = false;
                }
              }}
            >
              <div className="menu-sec">Editor</div>
              <button onClick={onFormatCode}>
                <IconAlign size={14} className="menu-ico" />
                <span>Tidy indentation</span>
              </button>
              {!showCssTab && (
                <button onClick={() => onSelectTab('css')}>
                  <IconCode size={14} className="menu-ico" />
                  <span>Add custom CSS</span>
                </button>
              )}
              {canResetPreset && (
                <button onClick={onResetPreset}>
                  <IconReset size={14} className="menu-ico" />
                  <span>Reset to template</span>
                </button>
              )}

              <div className="menu-sec">Assets &amp; data</div>
              <label title="Embed a .ttf or .otf font (or drop font files onto the editor)">
                <IconFont size={14} className="menu-ico" />
                <span>Add font (.ttf / .otf)</span>
                <input
                  type="file"
                  accept=".ttf,.otf,.ttc"
                  multiple
                  style={{ display: 'none' }}
                  onChange={async (e) => {
                    const files = [...(e.target.files || [])];
                    for (const f of files) await onAddFontFile(f);
                    e.target.value = '';
                  }}
                />
              </label>
              <button onClick={() => onOpenModal('api')}>
                <IconPlug size={14} className="menu-ico" />
                <span>Add API data…</span>
              </button>

              <div className="menu-sec">Widget</div>
              <button onClick={onNewBlank}>
                <IconFile size={14} className="menu-ico" />
                <span>Reset to blank</span>
              </button>
              <button onClick={() => onOpenModal('import')}>
                <IconUpload size={14} className="menu-ico" />
                <span>Import file or link…</span>
              </button>
              <button onClick={() => onOpenModal('export')}>
                <IconDownload size={14} className="menu-ico" />
                <span>Export file…</span>
              </button>
            </div>
          </details>
        </div>
      </div>

      {fontEntries.length > 0 && (
        <div className="fx-strip" id="fontChipsBar">
          <span className="fx-label">Fonts</span>
          {fontEntries.map(([fam, info]) => (
            <span key={fam} className="fx-chip">
              <button
                type="button"
                className="fx-chip-btn"
                onClick={() => onInsertSnippet(`font-family: '${fam}', sans-serif;`, 'css')}
                title="Click to insert font-family into CSS"
              >
                {fam} ({((info.bytes || 0) / 1024).toFixed(1)} KB)
              </button>
              <button
                type="button"
                className="fx-chip-x"
                onClick={() => onRemoveFont(fam)}
                title="Remove font"
                aria-label={`Remove ${fam}`}
              >
                <IconClose size={10} />
              </button>
            </span>
          ))}
        </div>
      )}

      {showBanner && (
        <div
          className={`jsx-error-banner${summary.jsxError || errorDiags.length > 0 ? '' : ' is-warn-only'}`}
          role="alert"
        >
          {errorDiags.length > 0 ? (
            errorDiags.map((d, idx) => (
              <div key={idx} className="diag-row">
                <strong>{d.message}</strong>
                {d.hint && <span className="hint">{d.hint}</span>}
              </div>
            ))
          ) : summary.jsxError ? (
            <div className="diag-row">
              <strong>{summary.jsxError}</strong>
            </div>
          ) : null}
          {warningDiags.map((w, idx) => (
            <div key={`w-${idx}`} className="diag-row warn">
              <span className="diag-warn-line">
                <IconAlert size={12} />
                <span>{w.message}</span>
              </span>
              {w.hint && <span className="hint">{w.hint}</span>}
            </div>
          ))}
        </div>
      )}

      <CodeEditor
        ref={editorRef}
        value={editorValue}
        language={tab}
        diagnostics={summary.jsxDiagnostics}
        errorMessage={summary.jsxError}
        onChange={onCodeChange}
        onSave={onRequestSave}
      />
    </section>
  );
};

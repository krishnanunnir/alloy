import React, { useRef, useState } from 'react';
import type { ActiveModal, CompileSummary, EditorTab } from '../hooks/useAlloyStudio.ts';

interface EditorPaneProps {
  tab: EditorTab;
  onSelectTab: (t: EditorTab) => void;
  editorValue: string;
  editorReadOnly: boolean;
  onCodeChange: (v: string) => void;
  summary: CompileSummary;
  fonts: Record<string, { bytes: number; fmt: string; b64: string }>;
  onAddFontFile: (f: File) => void;
  onRemoveFont: (fam: string) => void;
  onOpenModal: (m: ActiveModal) => void;
  onCopyAiPrompt: () => void;
  onNewBlank: () => void;
}

const JSX_SNIPPETS: Array<[string, string]> = [
  ['<Clock live />', '<Clock kind="braun" live showSec className="size-28" />'],
  ['<Progress ring />', '<Progress value="$bi(level)$" kind="ring" thickness={5} fill="var(--accent)" className="size-10" />'],
  ['<Chart area />', '<Chart source="weather.hourly_temp" kind="area" className="w-full h-10 text-alloy-copper" />'],
  ['<Each scroll />', '<Each from="api.hn.items" limit={6} scroll gap={6}>\n  <div className="text-xs">{expr("item.title")}</div>\n</Each>'],
  ['<Pager flip />', '<Pager mode="manual" transition="flip" touch="pager:next">\n  <Page>Face 1</Page>\n  <Page>Face 2</Page>\n</Pager>'],
  ['<Heatmap />', '<Heatmap source="habit" cols={12} rows={7} className="w-48 h-20" />'],
  ['<Qr />', '<Qr value="https://vulcanlauncher.dev" className="size-20" />'],
  ['{f("df(HH:mm)")}', `{f('df("HH:mm")')}`],
  ['{expr("... | compact")}', `{expr('api.github.stargazers_count | compact')}`],
];

export const EditorPane: React.FC<EditorPaneProps> = ({
  tab,
  onSelectTab,
  editorValue,
  editorReadOnly,
  onCodeChange,
  summary,
  fonts,
  onAddFontFile,
  onRemoveFont,
  onOpenModal,
  onCopyAiPrompt,
  onNewBlank,
}) => {
  const editorRef = useRef<HTMLTextAreaElement | null>(null);
  const menuRef = useRef<HTMLDetailsElement | null>(null);
  const [dropActive, setDropActive] = useState(false);

  const insertSnippet = (snippet: string) => {
    if (tab === 'json') onSelectTab('jsx');
    const ed = editorRef.current;
    if (!ed) {
      onCodeChange(editorValue + snippet);
      return;
    }
    const start = ed.selectionStart ?? editorValue.length;
    const end = ed.selectionEnd ?? editorValue.length;
    const next = editorValue.slice(0, start) + snippet + editorValue.slice(end);
    onCodeChange(next);
    window.requestAnimationFrame(() => {
      ed.focus();
      ed.setSelectionRange(start + snippet.length, start + snippet.length);
    });
  };

  const fontEntries = Object.entries(fonts || {});
  const primaryErrorDiag = summary.jsxDiagnostics.find((d) => d.severity === 'error');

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
          <div className="utabs">
            <button className={tab === 'jsx' ? 'active' : ''} onClick={() => onSelectTab('jsx')}>
              Widget.tsx
            </button>
            <button id="tabCss" className={tab === 'css' ? 'active' : ''} onClick={() => onSelectTab('css')}>
              CSS
            </button>
            <button
              id="tabJson"
              className={tab === 'json' ? 'active' : ''}
              onClick={() => onSelectTab('json')}
              title="The native vwgt-2 layers sent to the phone (read-only)"
            >
              Compiled
            </button>
          </div>
        </div>

        <div className="utabs quiet">
          <span className="mode-badge">0-JS on Android</span>
          <details className="menu" id="moreMenu" ref={menuRef}>
            <summary className="dots" aria-label="More" title="More">
              ···
            </summary>
            <div
              className="menu-pop"
              onClick={(e) => {
                if (!(e.target as HTMLElement).closest('summary,input') && menuRef.current) {
                  menuRef.current.open = false;
                }
              }}
            >
              <details>
                <summary>Insert snippet</summary>
                {JSX_SNIPPETS.map(([lbl, code]) => (
                  <button key={lbl} className="fx-chip" onClick={() => insertSnippet(code)}>
                    {lbl}
                  </button>
                ))}
              </details>
              <label title="Embed a .ttf or .otf font (or drop font files onto the editor)">
                Add a font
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
              <button onClick={() => onOpenModal('api')}>Connect an API</button>
              <hr />
              <button onClick={() => onOpenModal('spec')}>Reference</button>
              <button onClick={onCopyAiPrompt}>Copy prompt for AI</button>
              <hr />
              <button onClick={onNewBlank}>New blank widget</button>
              <button onClick={() => onOpenModal('import')}>Import</button>
              <button onClick={() => onOpenModal('export')}>Export</button>
            </div>
          </details>
        </div>
      </div>

      {fontEntries.length > 0 && (
        <div className="fx-strip" id="fontChipsBar" style={{ borderTop: 'none', borderBottom: '1px solid var(--line-soft)' }}>
          <span style={{ fontSize: 11, fontWeight: 600, color: 'var(--muted)', whiteSpace: 'nowrap' }}>Fonts:</span>
          {fontEntries.map(([fam, info]) => (
            <span key={fam} className="fx-chip" style={{ display: 'inline-flex', alignItems: 'center', gap: 5 }}>
              <span
                onClick={() => insertSnippet(`font-family: '${fam}', sans-serif;`)}
                title="Click to insert font-family"
              >
                {fam} ({((info.bytes || 0) / 1024).toFixed(1)} KB)
              </span>
              <span onClick={() => onRemoveFont(fam)} style={{ opacity: 0.65, cursor: 'pointer' }} title="Remove font">
                ✕
              </span>
            </span>
          ))}
        </div>
      )}

      {summary.jsxError && (
        <div className="jsx-error-banner" role="alert">
          <strong>{primaryErrorDiag ? primaryErrorDiag.message : summary.jsxError}</strong>
          {primaryErrorDiag?.hint && <span className="hint">{primaryErrorDiag.hint}</span>}
        </div>
      )}

      <textarea
        ref={editorRef}
        id="codeEditor"
        className="code-editor"
        spellCheck={false}
        aria-label="Widget code"
        readOnly={editorReadOnly}
        value={editorValue}
        onChange={(e) => onCodeChange(e.target.value)}
      />
    </section>
  );
};

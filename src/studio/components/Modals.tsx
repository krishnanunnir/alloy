import React, { useEffect, useState } from 'react';
import { API_TEMPLATES, flattenJsonFields, newId } from '../../engine/index.ts';
import type { ActiveModal } from '../hooks/useAlloyStudio.ts';
import { IconClose, IconPlus } from './Icons.tsx';
import type { CustomPresetEntry } from './TopBar.tsx';

interface ModalsProps {
  activeModal: ActiveModal;
  onClose: () => void;
  onInsertSnippet: (code: string, targetTab?: 'jsx' | 'css') => void;
  apiConns: any[];
  onApisChanged: () => void;
  onImportText: (raw: string) => Promise<void>;
  onImportFile: (file: File) => Promise<void>;
  onDownloadVwgt: () => void;
  onDownloadJson: () => void;
  onExportKomponent: () => void;
  currentName: string;
  activeCustomPreset: CustomPresetEntry | null;
  onSavePreset: (label: string, overwriteId?: string) => void;
  toast: (msg: string) => void;
}

export const Modals: React.FC<ModalsProps> = ({
  activeModal,
  onClose,
  onInsertSnippet,
  apiConns,
  onApisChanged,
  onImportText,
  onImportFile,
  onDownloadVwgt,
  onDownloadJson,
  onExportKomponent,
  currentName,
  activeCustomPreset,
  onSavePreset,
  toast,
}) => {
  const [selectedApiIdx, setSelectedApiIdx] = useState(0);
  const [apiSearch, setApiSearch] = useState('');
  const [importText, setImportText] = useState('');
  const [saveLabel, setSaveLabel] = useState(currentName);

  useEffect(() => {
    if (activeModal === 'save') {
      setSaveLabel(currentName || 'My widget');
    }
  }, [activeModal, currentName]);

  useEffect(() => {
    if (!activeModal) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        e.preventDefault();
        onClose();
      }
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [activeModal, onClose]);

  if (!activeModal) return null;

  if (activeModal === 'save') {
    const cleanLabel = saveLabel.trim();
    return (
      <div className="modal-bg" onClick={(e) => e.target === e.currentTarget && onClose()}>
        <div className="modal" style={{ width: 440 }}>
          <div className="modal-head">
            <div>
              <h3>Save to My widgets</h3>
              <p>Stored locally in this browser and available in both Studio and Gallery.</p>
            </div>
            <button className="btn ghost icon-only" aria-label="Close" onClick={onClose}>
              <IconClose size={14} />
            </button>
          </div>
          <form
            onSubmit={(e) => {
              e.preventDefault();
              if (!cleanLabel) return;
              onSavePreset(cleanLabel, activeCustomPreset?.id);
              onClose();
            }}
          >
            <div className="modal-body">
              <div className="field">
                <label className="field-label" htmlFor="saveWidgetName">
                  <span>Widget name</span>
                </label>
                <input
                  id="saveWidgetName"
                  type="text"
                  maxLength={32}
                  value={saveLabel}
                  onChange={(e) => setSaveLabel(e.target.value)}
                  autoFocus
                />
              </div>
            </div>
            <div className="modal-foot">
              <button type="button" className="btn ghost" onClick={onClose}>
                Cancel
              </button>
              <div style={{ display: 'flex', gap: 8 }}>
                {activeCustomPreset && (
                  <button
                    type="button"
                    className="btn"
                    disabled={!cleanLabel}
                    onClick={() => {
                      if (!cleanLabel) return;
                      onSavePreset(cleanLabel);
                      onClose();
                    }}
                  >
                    Save as copy
                  </button>
                )}
                <button type="submit" className="btn primary" disabled={!cleanLabel}>
                  {activeCustomPreset ? 'Update saved' : 'Save widget'}
                </button>
              </div>
            </div>
          </form>
        </div>
      </div>
    );
  }

  if (activeModal === 'api') {
    const safeIdx = Math.min(selectedApiIdx, Math.max(0, apiConns.length - 1));
    const conn = apiConns[safeIdx] || apiConns[0];
    const isTemplate = conn ? API_TEMPLATES.some((t: any) => t.id === conn.id) : false;
    const fields = conn ? flattenJsonFields(conn.data, 200) : [];
    const fq = apiSearch.trim().toLowerCase();
    const visibleFields = fq
      ? fields.filter((f: any) => f.path.toLowerCase().includes(fq) || String(f.value).toLowerCase().includes(fq))
      : fields;

    const addNewApi = () => {
      const uid = newId('api').replace(/[^a-z0-9_]/gi, '').slice(0, 12);
      apiConns.push({
        id: uid,
        name: 'Custom API',
        method: 'GET',
        url: 'https://api.example.com/v1/data',
        headers: [],
        body: '',
        allowLocalLan: false,
        data: { status: 'ok', value: 42 },
        status: 'sample',
        updatedAt: Date.now(),
      });
      setSelectedApiIdx(apiConns.length - 1);
      onApisChanged();
    };

    const deleteCurrentApi = () => {
      if (!conn || isTemplate) return;
      apiConns.splice(safeIdx, 1);
      setSelectedApiIdx(Math.max(0, safeIdx - 1));
      onApisChanged();
      toast(`Removed API "${conn.name}"`);
    };

    const fetchLive = async () => {
      if (!conn) return;
      try {
        const hdrs: Record<string, string> = {};
        for (const h of conn.headers || []) {
          if (h.k?.trim() && h.v?.trim()) hdrs[h.k.trim()] = h.v.trim();
        }
        const opts: RequestInit = { method: conn.method || 'GET', headers: hdrs };
        if (conn.method && conn.method !== 'GET' && conn.body?.trim()) {
          if (!Object.keys(hdrs).some((k) => k.toLowerCase() === 'content-type')) {
            hdrs['Content-Type'] = 'application/json';
          }
          opts.body = conn.body;
        }
        const r = await fetch(conn.url, opts);
        if (!r.ok) throw new Error('HTTP ' + r.status);
        if (r.status === 202) return toast(`${conn.name} is still preparing this data. Try again in a minute.`);
        const txt = await r.text();
        conn.data = txt.trim() ? JSON.parse(txt) : { ok: true, status: r.status };
        conn.status = 'live';
        conn.updatedAt = Date.now();
        onApisChanged();
        toast(`Live JSON loaded from ${conn.name}`);
      } catch (err) {
        toast(`Fetch failed: ${err instanceof Error ? err.message : String(err)}`);
      }
    };

    return (
      <div className="modal-bg" onClick={(e) => e.target === e.currentTarget && onClose()}>
        <div className="modal wide">
          <div className="modal-head">
            <div>
              <h3>3rd-Party REST APIs</h3>
              <p>
                Configure endpoints, headers, and request bodies, then click any JSON field to insert its formula.
                Header values stay strictly local.
              </p>
            </div>
            <button className="btn ghost icon-only" aria-label="Close" onClick={onClose}>
              <IconClose size={14} />
            </button>
          </div>
          <div className="modal-body two-col">
            <div className="modal-col">
              <div className="service-grid">
                {API_TEMPLATES.map((t: any) => (
                  <button
                    key={t.id}
                    className={`service-btn${conn?.id === t.id ? ' on' : ''}`}
                    onClick={() => {
                      let idx = apiConns.findIndex((c) => c.id === t.id);
                      if (idx < 0) {
                        apiConns.push({
                          id: t.id,
                          name: t.name,
                          method: t.method,
                          url: t.url,
                          headers: [],
                          body: '',
                          allowLocalLan: t.badge === 'Local LAN',
                          data: t.sample,
                          status: 'sample',
                          updatedAt: Date.now(),
                        });
                        idx = apiConns.length - 1;
                      }
                      setSelectedApiIdx(idx);
                      onApisChanged();
                    }}
                  >
                    <strong>{t.name}</strong>
                    <span>{t.badge}</span>
                  </button>
                ))}
                {apiConns
                  .filter((c) => !API_TEMPLATES.some((t: any) => t.id === c.id))
                  .map((c) => (
                    <button
                      key={c.id}
                      className={`service-btn${conn?.id === c.id ? ' on' : ''}`}
                      onClick={() => setSelectedApiIdx(apiConns.indexOf(c))}
                    >
                      <strong>{c.name}</strong>
                      <span>api.{c.id}</span>
                    </button>
                  ))}
                <button type="button" className="service-btn add-service" onClick={addNewApi}>
                  <strong>+ New API</strong>
                  <span>Custom endpoint</span>
                </button>
              </div>

              {conn && (
                <>
                  <div className="row-2">
                    <div className="field">
                      <span className="field-label">Name</span>
                      <input
                        value={conn.name || ''}
                        onChange={(e) => {
                          conn.name = e.target.value;
                          onApisChanged();
                        }}
                      />
                    </div>
                    <div className="field">
                      <span className="field-label">ID (formula key)</span>
                      <input
                        value={conn.id || ''}
                        disabled={isTemplate}
                        onChange={(e) => {
                          conn.id = e.target.value.toLowerCase().replace(/[^a-z0-9_]/g, '');
                          onApisChanged();
                        }}
                      />
                    </div>
                  </div>

                  <div className="field">
                    <div className="field-label">
                      <span>Method &amp; Endpoint URL</span>
                      <span className="status-badge">{conn.status || 'sample'}</span>
                    </div>
                    <div className="api-url-row">
                      <select
                        aria-label="HTTP method"
                        value={conn.method || 'GET'}
                        onChange={(e) => {
                          conn.method = e.target.value;
                          onApisChanged();
                        }}
                      >
                        <option value="GET">GET</option>
                        <option value="POST">POST</option>
                        <option value="PUT">PUT</option>
                      </select>
                      <input
                        aria-label="Endpoint URL"
                        value={conn.url}
                        onChange={(e) => {
                          conn.url = e.target.value;
                          onApisChanged();
                        }}
                      />
                    </div>
                  </div>

                  <div className="field">
                    <div className="field-label">
                      <span>Headers (tokens never export)</span>
                      <button
                        type="button"
                        className="btn xs ghost"
                        onClick={() => {
                          conn.headers = [...(conn.headers || []), { k: '', v: '' }];
                          onApisChanged();
                        }}
                      >
                        <IconPlus size={11} />
                        <span>Header</span>
                      </button>
                    </div>
                    {(conn.headers || []).length === 0 ? (
                      <div className="api-empty-note">No custom headers.</div>
                    ) : (
                      <div className="api-headers-list">
                        {(conn.headers || []).map((h: { k: string; v: string }, idx: number) => (
                          <div key={idx} className="api-header-row">
                            <input
                              placeholder="Header name"
                              value={h.k}
                              onChange={(e) => {
                                h.k = e.target.value;
                                onApisChanged();
                              }}
                            />
                            <input
                              placeholder="Value (local only)"
                              value={h.v}
                              onChange={(e) => {
                                h.v = e.target.value;
                                onApisChanged();
                              }}
                            />
                            <button
                              type="button"
                              className="btn xs ghost icon-only"
                              aria-label="Remove header"
                              onClick={() => {
                                conn.headers.splice(idx, 1);
                                onApisChanged();
                              }}
                            >
                              <IconClose size={12} />
                            </button>
                          </div>
                        ))}
                      </div>
                    )}
                  </div>

                  {conn.method && conn.method !== 'GET' && (
                    <div className="field">
                      <span className="field-label">JSON Request Body</span>
                      <textarea
                        rows={2}
                        style={{ fontFamily: 'var(--mono)', fontSize: 11.5 }}
                        placeholder='{"key": "value"}'
                        value={conn.body || ''}
                        onChange={(e) => {
                          conn.body = e.target.value;
                          onApisChanged();
                        }}
                      />
                    </div>
                  )}

                  <div className="api-actions-row">
                    <label className="sim-check">
                      <input
                        type="checkbox"
                        checked={!!conn.allowLocalLan}
                        onChange={(e) => {
                          conn.allowLocalLan = e.target.checked;
                          onApisChanged();
                        }}
                      />
                      Allow local LAN
                    </label>
                    <div style={{ display: 'flex', gap: 6 }}>
                      {!isTemplate && (
                        <button type="button" className="btn sm ghost" onClick={deleteCurrentApi}>
                          Delete
                        </button>
                      )}
                      <button type="button" className="btn sm primary" onClick={fetchLive}>
                        Test &amp; Fetch Live JSON
                      </button>
                    </div>
                  </div>
                </>
              )}
            </div>

            <div className="modal-col">
              <input
                type="text"
                placeholder="Filter JSON fields…"
                style={{ border: '1px solid var(--line)', borderRadius: 9, padding: '7px 10px', fontSize: 12 }}
                value={apiSearch}
                onChange={(e) => setApiSearch(e.target.value)}
              />
              <div className="field-picker">
                {visibleFields.map((f: any) => (
                  <div key={f.path} className="json-row">
                    <div style={{ minWidth: 0, flex: 1 }}>
                      <div className="json-k">{f.path}</div>
                      <div className="json-v">{String(f.value)}</div>
                    </div>
                    <button
                      className="btn xs soft"
                      onClick={() => {
                        const snippet = f.isArray
                          ? `{f('api_len("${conn.id}", "${f.path}")')}`
                          : `{f('api("${conn.id}", "${f.path}")')}`;
                        onClose();
                        onInsertSnippet(snippet, 'jsx');
                        toast(`Inserted ${snippet}`);
                      }}
                    >
                      + Use
                    </button>
                  </div>
                ))}
              </div>
            </div>
          </div>
          <div className="modal-foot">
            <span style={{ fontSize: 12, color: 'var(--muted)' }}>
              URL &amp; method travel with the widget; secret header values are entered on your phone.
            </span>
            <button className="btn" onClick={onClose}>
              Done
            </button>
          </div>
        </div>
      </div>
    );
  }

  if (activeModal === 'import') {
    return (
      <div className="modal-bg" onClick={(e) => e.target === e.currentTarget && onClose()}>
        <div className="modal" style={{ width: 500 }}>
          <div className="modal-head">
            <div>
              <h3>Import a widget</h3>
              <p>Paste an Alloy link or widget JSON, or open a .vwgt, .kwgt, .klwp or .json file.</p>
            </div>
            <button className="btn ghost icon-only" aria-label="Close" onClick={onClose}>
              <IconClose size={14} />
            </button>
          </div>
          <div className="modal-body">
            <div className="field">
              <textarea
                rows={4}
                aria-label="Link or JSON"
                placeholder="Paste an Alloy #w= link, vwgt JSON, or Kustom preset.json…"
                value={importText}
                onChange={(e) => setImportText(e.target.value)}
                autoFocus
              />
              <div style={{ display: 'flex', gap: 8, marginTop: 4 }}>
                <button
                  className="btn sm ink"
                  onClick={async () => {
                    if (!importText.trim()) return;
                    try {
                      await onImportText(importText.trim());
                      setImportText('');
                    } catch (err) {
                      toast(`Import failed: ${err instanceof Error ? err.message : String(err)}`);
                    }
                  }}
                >
                  Load
                </button>
                <label className="btn sm" style={{ cursor: 'pointer' }}>
                  Open file
                  <input
                    type="file"
                    accept=".json,.vwgt,.kwgt,.klwp"
                    style={{ display: 'none' }}
                    onChange={async (e) => {
                      const f = e.target.files?.[0];
                      if (f) {
                        try {
                          await onImportFile(f);
                        } catch (err) {
                          toast(`Import failed: ${err instanceof Error ? err.message : String(err)}`);
                        }
                      }
                      e.target.value = '';
                    }}
                  />
                </label>
              </div>
            </div>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="modal-bg" onClick={(e) => e.target === e.currentTarget && onClose()}>
      <div className="modal" style={{ width: 460 }}>
        <div className="modal-head">
          <div>
            <h3>Export file</h3>
            <p>Download the native widget package, raw JSON, or a reusable Kustom Komponent.</p>
          </div>
          <button className="btn ghost icon-only" aria-label="Close" onClick={onClose}>
            <IconClose size={14} />
          </button>
        </div>
        <div className="modal-body">
          <div className="export-grid">
            <button className="export-card" onClick={onDownloadVwgt}>
              <strong>Alloy widget (.vwgt)</strong>
              <span>Compressed native package with embedded fonts</span>
            </button>
            <button className="export-card" onClick={onDownloadJson}>
              <strong>Compiled JSON (.json)</strong>
              <span>Readable native widget document</span>
            </button>
            <button className="export-card" onClick={onExportKomponent}>
              <strong>Kustom Komponent (.vkomp.json)</strong>
              <span>Reusable nested component format</span>
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};

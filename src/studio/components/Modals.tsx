import React, { useEffect, useMemo, useRef, useState } from 'react';
import { flattenJsonFields, isSafeHttpsUrl } from '../../engine/index.ts';
import {
  QUICK_API_EXAMPLES,
  buildApiTagCode,
  buildBindingsCode,
  buildCompactSample,
  detectObjectArrays,
  isSafeApiId,
  isSafeFieldPath,
  parseCurlOrUrl,
  readTextCapped,
  type DetectedList,
} from '../apiHelper.ts';
import type { ActiveModal } from '../hooks/useAlloyStudio.ts';
import {
  IconClose,
  IconCode,
  IconDownload,
  IconLayers,
  IconPackage,
  IconUpload,
} from './Icons.tsx';
import type { CustomPresetEntry } from './TopBar.tsx';

export interface AddApiPayload {
  id: string;
  name: string;
  url: string;
  method: string;
  headerNames: string[];
  body: string;
  allowLocalLan: boolean;
  data: unknown;
  status: 'live' | 'sample';
  apiTagCode: string;
  bindingsCode: string;
}

interface ModalsProps {
  activeModal: ActiveModal;
  onClose: () => void;
  onAddApiToWidget: (payload: AddApiPayload) => void;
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
  onAddApiToWidget,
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
  const [rawInput, setRawInput] = useState('');
  const [apiId, setApiId] = useState('');
  const [apiName, setApiName] = useState('');
  const [apiData, setApiData] = useState<unknown>(null);
  const [loadedUrl, setLoadedUrl] = useState('');
  const [apiStatus, setApiStatus] = useState<'live' | 'sample'>('sample');
  const [fetchingApi, setFetchingApi] = useState(false);
  const [fetchErr, setFetchErr] = useState('');
  const [showPasteJson, setShowPasteJson] = useState(false);
  const [pasteJsonText, setPasteJsonText] = useState('');
  const [selectedListPath, setSelectedListPath] = useState<string | null>(null);
  const [selectedFields, setSelectedFields] = useState<string[]>([]);
  const [showExtraFields, setShowExtraFields] = useState(false);

  const [importText, setImportText] = useState('');
  const [importDrag, setImportDrag] = useState(false);
  const [saveLabel, setSaveLabel] = useState(currentName);

  const parsed = useMemo(() => parseCurlOrUrl(rawInput), [rawInput]);
  const apiFetchSeqRef = useRef(0);
  const apiAbortRef = useRef<AbortController | null>(null);

  useEffect(() => {
    if (activeModal === 'save') {
      setSaveLabel(currentName || 'My widget');
    }
    if (activeModal === 'api') {
      apiFetchSeqRef.current += 1;
      apiAbortRef.current?.abort();
      apiAbortRef.current = null;
      setFetchingApi(false);
      setRawInput('');
      setApiId('');
      setApiName('');
      setApiData(null);
      setLoadedUrl('');
      setApiStatus('sample');
      setFetchErr('');
      setShowPasteJson(false);
      setPasteJsonText('');
      setSelectedListPath(null);
      setSelectedFields([]);
      setShowExtraFields(false);
    } else {
      apiFetchSeqRef.current += 1;
      apiAbortRef.current?.abort();
      apiAbortRef.current = null;
    }
    return () => {
      apiAbortRef.current?.abort();
      apiAbortRef.current = null;
    };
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

  const detectedLists = useMemo(() => (apiData ? detectObjectArrays(apiData) : []), [apiData]);
  const scalarFields = useMemo(() => {
    if (!apiData) return [];
    return flattenJsonFields(apiData, 60)
      .filter((f: any) => !f.isArray && !String(f.path).startsWith('_') && !/\[\d+\]/.test(String(f.path)) && isSafeFieldPath(String(f.path)))
      .slice(0, 12);
  }, [apiData]);

  if (!activeModal) return null;

  /* ── Save Modal ─────────────────────────────────────────────────── */
  if (activeModal === 'save') {
    const cleanLabel = saveLabel.trim();
    return (
      <div className="modal-bg" onClick={(e) => e.target === e.currentTarget && onClose()}>
        <div className="modal" style={{ width: 420 }}>
          <div className="modal-head">
            <div>
              <h3>Save widget</h3>
              <p>Saved locally in this browser under My widgets.</p>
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
                  placeholder="Morning Card"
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

  /* ── Add API Wizard (URL / cURL → Pick fields → Insert <Api />) ── */
  if (activeModal === 'api') {
    const applyLoadedData = (data: unknown, status: 'live' | 'sample', fallbackId: string, fallbackName: string, url: string) => {
      setApiData(data);
      setLoadedUrl(url);
      setApiStatus(status);
      setFetchErr('');
      setApiId((prev) => prev || fallbackId);
      setApiName((prev) => prev || fallbackName);
      const lists = detectObjectArrays(data);
      if (lists.length > 0) {
        setSelectedListPath(lists[0].path);
        setSelectedFields([]);
      } else {
        setSelectedListPath(null);
        const flat = flattenJsonFields(data, 20)
          .filter((f: any) => !f.isArray && !String(f.path).startsWith('_') && !/\[\d+\]/.test(String(f.path)) && isSafeFieldPath(String(f.path)))
          .slice(0, 3)
          .map((f: any) => String(f.path));
        setSelectedFields(flat);
      }
    };

    const runFetch = async (inputOverride?: string, fallbackSample?: unknown, forcedId?: string, forcedName?: string) => {
      const targetRaw = inputOverride ?? rawInput;
      const p = parseCurlOrUrl(targetRaw);
      if (!p) {
        setFetchErr('Enter an https:// URL or paste a curl command.');
        return;
      }
      // SSRF guard: only fetch public HTTPS URLs unless the URL is explicitly a local/LAN address
      // the user pasted themselves (parseCurlOrUrl sets allowLocalLan for those).
      if (!p.allowLocalLan && !isSafeHttpsUrl(p.url)) {
        setFetchErr('Blocked: this URL points to a private, loopback or reserved address. Only public https:// URLs can be fetched.');
        return;
      }
      apiAbortRef.current?.abort();
      const ctrl = new AbortController();
      apiAbortRef.current = ctrl;
      const seq = ++apiFetchSeqRef.current;
      const timer = window.setTimeout(() => ctrl.abort(), 10000);

      setApiId(forcedId || p.suggestedId);
      setApiName(forcedName || p.suggestedName);
      setFetchingApi(true);
      setFetchErr('');
      try {
        const opts: RequestInit = { method: p.method, signal: ctrl.signal, redirect: 'error', credentials: 'omit' };
        if (p.method !== 'GET' && p.body) {
          opts.headers = { 'Content-Type': 'application/json' };
          opts.body = p.body;
        }
        const res = await fetch(p.url, opts);
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        const txt = await readTextCapped(res);
        if (seq !== apiFetchSeqRef.current) return;
        const json = txt.trim() ? JSON.parse(txt) : { ok: true };
        applyLoadedData(json, 'live', forcedId || p.suggestedId, forcedName || p.suggestedName, p.url);
      } catch (err) {
        if (seq !== apiFetchSeqRef.current) return;
        if (ctrl.signal.aborted) {
          setShowPasteJson(true);
          setFetchErr('Browser fetch timed out after 10s. Paste a sample JSON response below — it will still fetch live on Android.');
          return;
        }
        if (fallbackSample) {
          applyLoadedData(fallbackSample, 'sample', forcedId || p.suggestedId, forcedName || p.suggestedName, p.url);
          setFetchErr('Browser blocked live fetch (CORS) — loaded sample preview instead. Works normally on Android.');
        } else {
          setShowPasteJson(true);
          setFetchErr('Browser could not fetch this URL (usually CORS or auth). Paste a sample JSON response below — it will still fetch live on Android.');
        }
      } finally {
        window.clearTimeout(timer);
        if (seq === apiFetchSeqRef.current) setFetchingApi(false);
      }
    };

    const applyPastedJson = () => {
      try {
        const json = JSON.parse(pasteJsonText);
        if (json === null || typeof json !== 'object') {
          setFetchErr('Sample JSON must be an object or array.');
          return;
        }
        if (!parsed) {
          setFetchErr('Enter the API URL first (or paste a curl command), then load the sample JSON.');
          return;
        }
        applyLoadedData(json, 'sample', parsed.suggestedId, parsed.suggestedName, parsed.url);
        setShowPasteJson(false);
      } catch {
        setFetchErr('Invalid JSON — check brackets and quotes.');
      }
    };

    const toggleField = (path: string) => {
      setSelectedFields((prev) => (prev.includes(path) ? prev.filter((x) => x !== path) : [...prev, path]));
    };

    const activeList: DetectedList | null =
      selectedListPath !== null ? detectedLists.find((l) => l.path === selectedListPath) || null : null;

    const rawCleanId = (apiId || parsed?.suggestedId || 'feed').toLowerCase().replace(/[^a-z0-9_]/g, '');
    const cleanId = isSafeApiId(rawCleanId) ? rawCleanId : 'feed';
    const canInsert = Boolean(parsed && apiData && loadedUrl === parsed.url);

    const handleInsert = () => {
      if (!parsed || !apiData || loadedUrl !== parsed.url) return;
      const sample = buildCompactSample(apiData, activeList, selectedFields, scalarFields as any);
      const apiTagCode = buildApiTagCode({
        id: cleanId,
        name: apiName || parsed.suggestedName,
        url: parsed.url,
        method: parsed.method,
        headerNames: parsed.headerNames,
        allowLocalLan: parsed.allowLocalLan,
        body: parsed.body,
        sample,
      });
      const bindingsCode = buildBindingsCode(cleanId, activeList, selectedFields);
      onAddApiToWidget({
        id: cleanId,
        name: apiName || parsed.suggestedName,
        url: parsed.url,
        method: parsed.method,
        headerNames: parsed.headerNames,
        body: parsed.body,
        allowLocalLan: parsed.allowLocalLan,
        data: apiData,
        status: apiStatus,
        apiTagCode,
        bindingsCode,
      });
      onClose();
    };

    return (
      <div className="modal-bg" onClick={(e) => e.target === e.currentTarget && onClose()}>
        <div className="modal" style={{ width: 540 }}>
          <div className="modal-head">
            <div>
              <h3>Add API data</h3>
              <p>Paste any JSON URL or cURL command to insert an <code>&lt;Api /&gt;</code> tag into Widget.tsx.</p>
            </div>
            <button className="btn ghost icon-only" aria-label="Close" onClick={onClose}>
              <IconClose size={14} />
            </button>
          </div>

          <div className="modal-body">
            <form
              className="add-api-bar"
              onSubmit={(e) => {
                e.preventDefault();
                runFetch();
              }}
            >
              <input
                type="text"
                className="add-api-input"
                aria-label="API URL or cURL command"
                placeholder="https://… or paste a curl command"
                value={rawInput}
                onChange={(e) => {
                  setRawInput(e.target.value);
                  // Any URL edit invalidates previously fetched/pasted data for the old endpoint.
                  apiAbortRef.current?.abort();
                  apiAbortRef.current = null;
                  apiFetchSeqRef.current += 1;
                  setFetchingApi(false);
                  setApiData(null);
                  setLoadedUrl('');
                  setSelectedListPath(null);
                  setSelectedFields([]);
                  setFetchErr('');
                }}
                autoFocus
              />
              <button type="submit" className="add-api-fetch" disabled={!rawInput.trim() || fetchingApi}>
                {fetchingApi ? 'Fetching…' : 'Fetch'}
              </button>
            </form>

            <div className="add-api-examples">
              <span>Try:</span>
              {QUICK_API_EXAMPLES.map((ex) => (
                <button
                  key={ex.id}
                  type="button"
                  className="ex-chip"
                  onClick={() => {
                    setRawInput(ex.url);
                    runFetch(ex.url, ex.sample, ex.id, ex.name);
                  }}
                >
                  {ex.name}
                </button>
              ))}
              <button
                type="button"
                className="ex-link"
                onClick={() => setShowPasteJson((v) => !v)}
              >
                {showPasteJson ? 'Hide sample JSON' : 'Paste sample JSON'}
              </button>
            </div>

            {parsed?.discardedSecrets && (
              <div className="api-inline-note">
                Secret header values from your cURL command were removed. Only header names (<code>{parsed.headerNames.join(', ')}</code>) go into <code>&lt;Api /&gt;</code>; enter the token privately on your phone.
              </div>
            )}

            {fetchErr && <div className="api-inline-warn">{fetchErr}</div>}

            {showPasteJson && (
              <div className="field">
                <span className="field-label">Sample JSON for preview</span>
                <textarea
                  rows={4}
                  className="mono-area"
                  placeholder='{"hits": [{"title": "Example story", "points": 120}]}'
                  value={pasteJsonText}
                  onChange={(e) => setPasteJsonText(e.target.value)}
                />
                <div style={{ display: 'flex', justifyContent: 'flex-end' }}>
                  <button type="button" className="btn xs" disabled={!pasteJsonText.trim()} onClick={applyPastedJson}>
                    Use sample JSON
                  </button>
                </div>
              </div>
            )}

            {apiData !== null && (
              <div className="pick-section">
                <div className="pick-meta-row">
                  <div className="pick-id-wrap">
                    <label htmlFor="newApiId">ID</label>
                    <input
                      id="newApiId"
                      type="text"
                      value={apiId}
                      onChange={(e) => setApiId(e.target.value.toLowerCase().replace(/[^a-z0-9_]/g, ''))}
                    />
                  </div>
                  <span className={`api-state-pill${apiStatus === 'live' ? ' live' : ''}`}>
                    {apiStatus === 'live' ? 'Live response' : 'Sample preview'}
                  </span>
                </div>

                {detectedLists.length > 0 && (
                  <div className="pick-group">
                    <div className="pick-group-lbl">Repeating list</div>
                    {detectedLists.map((lst) => {
                      const checked = selectedListPath === lst.path;
                      return (
                        <label key={lst.path || '__root__'} className={`pick-list-card${checked ? ' on' : ''}`}>
                          <input
                            type="checkbox"
                            checked={checked}
                            onChange={() => setSelectedListPath(checked ? null : lst.path)}
                          />
                          <span className="pick-list-info">
                            <strong>
                              {lst.path || 'items'} <span className="ext-tag">{lst.count} items</span>
                            </strong>
                            <span>Fields: {lst.itemKeys.join(', ')}</span>
                          </span>
                        </label>
                      );
                    })}
                  </div>
                )}

                {scalarFields.length > 0 && (
                  detectedLists.length > 0 && !showExtraFields ? (
                    <button
                      type="button"
                      className="ex-link"
                      style={{ marginLeft: 0, alignSelf: 'flex-start' }}
                      onClick={() => setShowExtraFields(true)}
                    >
                      Show {scalarFields.length} top-level fields…
                    </button>
                  ) : (
                    <div className="pick-group">
                      <div className="pick-group-lbl">Fields to show</div>
                      <div className="pick-field-grid">
                        {scalarFields.map((f: any) => {
                          const checked = selectedFields.includes(f.path);
                          return (
                            <label key={f.path} className={`pick-field-chip${checked ? ' on' : ''}`}>
                              <input
                                type="checkbox"
                                checked={checked}
                                onChange={() => toggleField(f.path)}
                              />
                              <span className="pfc-k">{f.path}</span>
                              <span className="pfc-v">{String(f.value).slice(0, 24)}</span>
                            </label>
                          );
                        })}
                      </div>
                    </div>
                  )
                )}
              </div>
            )}
          </div>

          <div className="modal-foot">
            <button type="button" className="btn ghost" onClick={onClose}>
              Cancel
            </button>
            <button type="button" className="btn primary" disabled={!canInsert} onClick={handleInsert}>
              Insert &lt;Api /&gt; into Widget.tsx
            </button>
          </div>
        </div>
      </div>
    );
  }

  /* ── Import Modal ───────────────────────────────────────────────── */
  if (activeModal === 'import') {
    const handleFile = async (f: File) => {
      try {
        await onImportFile(f);
      } catch (err) {
        toast(`Import failed: ${err instanceof Error ? err.message : String(err)}`);
      }
    };

    return (
      <div className="modal-bg" onClick={(e) => e.target === e.currentTarget && onClose()}>
        <div className="modal" style={{ width: 480 }}>
          <div className="modal-head">
            <div>
              <h3>Import widget</h3>
              <p>Open a widget file or paste an Alloy link / JSON.</p>
            </div>
            <button className="btn ghost icon-only" aria-label="Close" onClick={onClose}>
              <IconClose size={14} />
            </button>
          </div>

          <div className="modal-body">
            <label
              className={`dropzone${importDrag ? ' active' : ''}`}
              onDragOver={(e) => {
                e.preventDefault();
                setImportDrag(true);
              }}
              onDragLeave={() => setImportDrag(false)}
              onDrop={async (e) => {
                e.preventDefault();
                setImportDrag(false);
                const f = e.dataTransfer?.files?.[0];
                if (f) await handleFile(f);
              }}
            >
              <span className="dropzone-ico">
                <IconUpload size={18} />
              </span>
              <strong>Drop a file here, or click to browse</strong>
              <span className="dropzone-exts">
                <code>.vwgt</code> <code>.kwgt</code> <code>.klwp</code> <code>.json</code>
              </span>
              <input
                type="file"
                accept=".json,.vwgt,.kwgt,.klwp"
                style={{ display: 'none' }}
                onChange={async (e) => {
                  const f = e.target.files?.[0];
                  if (f) await handleFile(f);
                  e.target.value = '';
                }}
              />
            </label>

            <div className="modal-or">
              <span>or paste link / JSON</span>
            </div>

            <div className="field">
              <textarea
                rows={4}
                className="mono-area"
                aria-label="Link or JSON"
                placeholder="https://alloy.vulcanlauncher.dev/open#w=… or raw widget JSON"
                value={importText}
                onChange={(e) => setImportText(e.target.value)}
              />
            </div>
          </div>

          <div className="modal-foot">
            <button type="button" className="btn ghost" onClick={onClose}>
              Cancel
            </button>
            <button
              type="button"
              className="btn primary"
              disabled={!importText.trim()}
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
              Import widget
            </button>
          </div>
        </div>
      </div>
    );
  }

  /* ── Export Modal ───────────────────────────────────────────────── */
  return (
    <div className="modal-bg" onClick={(e) => e.target === e.currentTarget && onClose()}>
      <div className="modal" style={{ width: 460 }}>
        <div className="modal-head">
          <div>
            <h3>Export widget</h3>
            <p>Choose a format to download for backup, sharing, or inspection.</p>
          </div>
          <button className="btn ghost icon-only" aria-label="Close" onClick={onClose}>
            <IconClose size={14} />
          </button>
        </div>
        <div className="modal-body">
          <div className="export-grid">
            <button className="export-card featured" onClick={onDownloadVwgt}>
              <span className="export-ico">
                <IconPackage size={16} />
              </span>
              <span className="export-meta">
                <strong>
                  Alloy package <span className="ext-tag">.vwgt</span>
                </strong>
                <span>Compressed bundle with embedded fonts — best for backups</span>
              </span>
              <IconDownload size={14} className="export-dl" />
            </button>

            <button className="export-card" onClick={onDownloadJson}>
              <span className="export-ico">
                <IconCode size={16} />
              </span>
              <span className="export-meta">
                <strong>
                  Compiled JSON <span className="ext-tag">.json</span>
                </strong>
                <span>Human-readable native widget document</span>
              </span>
              <IconDownload size={14} className="export-dl" />
            </button>

            <button className="export-card" onClick={onExportKomponent}>
              <span className="export-ico">
                <IconLayers size={16} />
              </span>
              <span className="export-meta">
                <strong>
                  Komponent <span className="ext-tag">.vkomp.json</span>
                </strong>
                <span>Reusable nested sub-component format</span>
              </span>
              <IconDownload size={14} className="export-dl" />
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};

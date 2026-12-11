import React, { useState } from 'react';
import { API_TEMPLATES, SPEC_SECTIONS, flattenJsonFields } from '../../engine/index.ts';
import type { ActiveModal } from '../hooks/useAlloyStudio.ts';

interface ModalsProps {
  activeModal: ActiveModal;
  onClose: () => void;
  onInsertSnippet: (code: string) => void;
  onCopyAiPrompt: () => void;
  apiConns: any[];
  onApisChanged: () => void;
  onImportText: (raw: string) => Promise<void>;
  onImportFile: (file: File) => Promise<void>;
  onDownloadVwgt: () => void;
  onDownloadJson: () => void;
  onExportKomponent: () => void;
  onPushLan: (url: string, token: string) => Promise<{ ok: boolean; message: string } | undefined>;
  toast: (msg: string) => void;
}

const JSX_SPEC_GROUP = {
  group: 'Compile-Time JSX Primitives & Tailwind Utilities (Zero JS on Android)',
  items: [
    ['Root <Widget>', '<Widget className="flex flex-col p-4 rounded-3xl bg-alloy-canvas" texture="grain">...</Widget>', '100%×100% root wrapper; accepts Tailwind utilities + shorthand touch/texture/scene props'],
    ['Procedural Loop (Compile-Time)', '{Array.from({ length: 12 }, (_, i) => <circle cx={...} cy={...} r="2" />)}', 'Generates static SVG/DOM geometry once in Studio — 0 JS runs on Android'],
    ['<Clock live />', '<Clock kind="braun" live showSec tz="Asia/Tokyo" className="size-28" />', 'Compiles to data-clock + API 31+ launcher-ticked AnalogClock hands'],
    ['<Progress />', '<Progress value="$bi(level)$" kind="ring" thickness={5} fill="var(--accent)" className="size-10" />', 'ring | arc | linear | seg_bar | seg_ring | dots'],
    ['<Each scroll />', '<Each from="api.hn.items" as="item" limit={8} scroll gap={6}><div>{expr("item.title")}</div></Each>', 'Native RepeatLayer / API 31+ scrollable ListView'],
    ['<Pager flip />', '<Pager mode="manual" transition="flip" touch="pager:next"><Page>A</Page><Page>B</Page></Pager>', 'Auto or tap-driven API 31+ ViewFlipper'],
    ['Formula Helpers f() & expr()', `{f('df("HH:mm")')} · {expr('api.github.stargazers_count | compact')}`, 'Cleanly emit $...$ formulas and {{ ... | pipe }} Mustache expressions in JSX'],
  ],
};

export const Modals: React.FC<ModalsProps> = ({
  activeModal,
  onClose,
  onInsertSnippet,
  onCopyAiPrompt,
  apiConns,
  onApisChanged,
  onImportText,
  onImportFile,
  onDownloadVwgt,
  onDownloadJson,
  onExportKomponent,
  onPushLan,
  toast,
}) => {
  const [specSearch, setSpecSearch] = useState('');
  const [selectedApiIdx, setSelectedApiIdx] = useState(0);
  const [apiSearch, setApiSearch] = useState('');
  const [importText, setImportText] = useState('');
  const [lanUrl, setLanUrl] = useState('');
  const [lanToken, setLanToken] = useState('');
  const [lanStatus, setLanStatus] = useState('Enable "Desktop LAN Live Sync" in Android Settings');

  if (!activeModal) return null;

  if (activeModal === 'spec') {
    const q = specSearch.trim().toLowerCase();
    const allSections = [JSX_SPEC_GROUP, ...SPEC_SECTIONS];
    return (
      <div className="modal-bg" onClick={(e) => e.target === e.currentTarget && onClose()}>
        <div className="modal wide">
          <div className="modal-head">
            <div>
              <h3>
                Alloy Component Spec (<code>vhtml-2</code> + <code>JSX</code> → <code>vwgt-2</code>)
              </h3>
              <p>
                HTML/CSS &amp; compile-time JSX compiled directly to native Android Skia layers (≤250 nodes, ≤2000 SVG
                ops, ≤4 blurs, zero WebView). Click any item to insert.
              </p>
            </div>
            <button className="btn ghost" onClick={onClose}>
              ✕
            </button>
          </div>
          <div className="modal-body" style={{ gap: 12 }}>
            <input
              type="text"
              placeholder="Search capabilities (jsx, clock, pager, shader, arc, api, touch)…"
              style={{ border: '1px solid var(--line)', borderRadius: 9, padding: '8px 11px', fontSize: 12.5 }}
              value={specSearch}
              onChange={(e) => setSpecSearch(e.target.value)}
            />
            <div style={{ display: 'flex', flexDirection: 'column', gap: 12, maxHeight: 460, overflowY: 'auto' }}>
              {allSections.map((sec) => {
                const hits = sec.items.filter(
                  ([title, code, desc]: string[]) =>
                    !q ||
                    title.toLowerCase().includes(q) ||
                    code.toLowerCase().includes(q) ||
                    desc.toLowerCase().includes(q) ||
                    sec.group.toLowerCase().includes(q),
                );
                if (!hits.length) return null;
                return (
                  <div key={sec.group}>
                    <div className="field-label" style={{ marginBottom: 6 }}>
                      <span>{sec.group}</span>
                    </div>
                    <div className="field-picker" style={{ maxHeight: 'none' }}>
                      {hits.map(([title, code, desc]: string[]) => (
                        <div key={title} className="json-row">
                          <div style={{ minWidth: 0, flex: 1 }}>
                            <div className="json-v">
                              {title}{' '}
                              <span style={{ fontWeight: 400, color: 'var(--muted)', fontSize: 11 }}>— {desc}</span>
                            </div>
                            <div className="json-k" style={{ marginTop: 2 }}>
                              {code}
                            </div>
                          </div>
                          <button
                            className="btn xs soft"
                            onClick={() => {
                              onClose();
                              onInsertSnippet(code);
                              toast('Inserted snippet');
                            }}
                          >
                            + Insert
                          </button>
                        </div>
                      ))}
                    </div>
                  </div>
                );
              })}
            </div>
          </div>
          <div className="modal-foot">
            <span style={{ fontSize: 12, color: 'var(--muted)' }}>
              Full docs: <a href="https://github.com/krishnanunnir/alloy/blob/main/docs/JSX-AUTHORING.md" target="_blank" rel="noopener">Writing widgets in JSX</a> · <a href="https://github.com/krishnanunnir/alloy/blob/main/docs/HTML-COMPONENT-FORMAT.md" target="_blank" rel="noopener">Format spec</a>
            </span>
            <button
              className="btn primary"
              onClick={() => {
                onCopyAiPrompt();
                onClose();
              }}
            >
              Copy Full Spec for AI
            </button>
          </div>
        </div>
      </div>
    );
  }

  if (activeModal === 'api') {
    const conn = apiConns[selectedApiIdx] || apiConns[0];
    const fields = conn ? flattenJsonFields(conn.data, 200) : [];
    const fq = apiSearch.trim().toLowerCase();
    const visibleFields = fq
      ? fields.filter((f: any) => f.path.toLowerCase().includes(fq) || String(f.value).toLowerCase().includes(fq))
      : fields;

    const fetchLive = async () => {
      if (!conn) return;
      try {
        const hdrs: Record<string, string> = {};
        for (const h of conn.headers || []) {
          if (h.k?.trim() && h.v?.trim()) hdrs[h.k.trim()] = h.v.trim();
        }
        const opts: RequestInit = { method: conn.method || 'GET', headers: hdrs };
        if (conn.method && conn.method !== 'GET' && conn.body?.trim()) {
          hdrs['Content-Type'] = 'application/json';
          opts.body = conn.body;
        }
        const r = await fetch(conn.url, opts);
        if (!r.ok) throw new Error('HTTP ' + r.status);
        // 202 = not ready yet (GitHub stats compute on first request); keep the current data, as the phone does.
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
                Test any JSON endpoint and click a field to insert its <code>$api(...)</code> formula directly. Auth
                tokens stay local.
              </p>
            </div>
            <button className="btn ghost" onClick={onClose}>
              ✕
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
              </div>
              {conn && (
                <>
                  <div className="field">
                    <div className="field-label">
                      <span>Endpoint URL</span>
                      <span className="status-badge">{conn.status || 'sample'}</span>
                    </div>
                    <input
                      value={conn.url}
                      onChange={(e) => {
                        conn.url = e.target.value;
                        onApisChanged();
                      }}
                    />
                  </div>
                  <div style={{ display: 'flex', gap: 8 }}>
                    <button className="btn sm primary" onClick={fetchLive}>
                      Test &amp; Fetch Live JSON
                    </button>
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
                        const tpl = f.isArray ? `$api_len("${conn.id}", "${f.path}")$` : `$api("${conn.id}", "${f.path}")$`;
                        onClose();
                        onInsertSnippet(tpl);
                        toast(`Inserted ${tpl}`);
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
              Non-secret URL &amp; method travel in <code>apiSpecs</code> so Android pre-fills your encrypted API Vault.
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
            <button className="btn ghost" aria-label="Close" onClick={onClose}>
              ✕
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
      <div className="modal" style={{ width: 500 }}>
        <div className="modal-head">
          <div>
            <h3>Export</h3>
            <p>Download the widget as a file, or push it to a phone on the same Wi-Fi while you edit.</p>
          </div>
          <button className="btn ghost" aria-label="Close" onClick={onClose}>
            ✕
          </button>
        </div>
        <div className="modal-body">
          <b style={{ fontSize: 12.5 }}>Download as a file</b>
          <div className="field">
            <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
              <button className="btn sm" onClick={onDownloadVwgt}>
                Alloy widget (.vwgt)
              </button>
              <button className="btn sm" onClick={onDownloadJson}>
                JSON
              </button>
              <button className="btn sm" onClick={onExportKomponent}>
                Kustom komponent
              </button>
            </div>
          </div>
          <b style={{ fontSize: 12.5 }}>Push over Wi-Fi while editing</b>
          <div className="field">
            <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
              <input
                type="text"
                placeholder="http://192.168.1.42:41789"
                style={{ flex: 2, minWidth: 180, fontFamily: 'var(--mono)', fontSize: 11.5 }}
                value={lanUrl}
                onChange={(e) => setLanUrl(e.target.value)}
              />
              <input
                type="text"
                placeholder="6-digit token"
                style={{ flex: 1, minWidth: 96, fontFamily: 'var(--mono)', fontSize: 11.5 }}
                value={lanToken}
                onChange={(e) => setLanToken(e.target.value)}
              />
              <button
                className="btn sm ink"
                onClick={async () => {
                  const res = await onPushLan(lanUrl, lanToken);
                  if (res?.message) setLanStatus(res.message);
                }}
              >
                Push Live
              </button>
            </div>
            <span style={{ fontSize: 11, color: 'var(--muted)' }}>{lanStatus}</span>
          </div>
        </div>
      </div>
    </div>
  );
};

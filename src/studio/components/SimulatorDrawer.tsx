import React, { useEffect, useState } from 'react';
import { flattenJsonFields } from '../../engine/index.ts';
import { detectObjectArrays, isSafeApiId, isSafeFieldPath } from '../apiHelper.ts';
import { IconClose, IconPlus } from './Icons.tsx';

export interface WidgetGlobalDef {
  name: string;
  type: string;
  label: string;
  value: string;
  options?: string[];
  min?: number;
  max?: number;
  step?: number;
}

export interface WidgetApiDef {
  id: string;
  name: string;
  method: string;
  url: string;
  headers: Array<{ k: string; v: string }>;
  body: string;
  status: 'live' | 'sample';
  data: unknown;
}

export interface SimSnapshot {
  timeMinutes: number | null;
  battery: number;
  charging: boolean;
  weatherTemp: number;
  weatherCond: string;
  mediaState: string;
  mediaTitle: string;
  mediaArtist: string;
  notifCount: number;
  stepsToday: number;
  gyroX: number;
  gyroY: number;
  accentHex: string;
  dndMode: string;
  audioOutput: string;
  lastEvent: string;
  sceneVars: Record<string, string>;
}

interface SimulatorDrawerProps {
  globals: WidgetGlobalDef[];
  apis: WidgetApiDef[];
  sim: SimSnapshot;
  onUpdateGlobal: (name: string, value: string) => void;
  onFetchApi: (apiId: string) => Promise<boolean>;
  onSetApiHeader: (apiId: string, key: string, value: string) => void;
  onInsertSnippet: (code: string, targetTab?: 'jsx' | 'css') => void;
  onOpenAddApi: () => void;
  onUpdateSim: (patch: Partial<SimSnapshot>) => void;
  onResetSim: () => void;
  onInsertGlobalSnippet: () => void;
  onClose: () => void;
  onFireEvent?: (name: string, payload?: string) => void;
  onClearSceneVars?: () => void;
}

const WEATHER_CONDS = ['Clear sky', 'Partly cloudy', 'Light rain', 'Thunderstorm', 'Snow'];

const QUICK_COLOR_SWATCHES = ['#D44B1A', '#168053', '#2563EB', '#6D28D9', '#141413'];

const PALETTE_SWATCHES: Array<[string, string]> = [
  ['Ember', '#D44B1A'],
  ['Cobalt', '#2563EB'],
  ['Emerald', '#168053'],
  ['Violet', '#6D28D9'],
  ['Amber', '#D97706'],
  ['Carbon', '#141413'],
];

function formatMinutes(mins: number): string {
  const norm = ((Math.round(mins) % 1440) + 1440) % 1440;
  const h = String(Math.floor(norm / 60)).padStart(2, '0');
  const m = String(norm % 60).padStart(2, '0');
  return `${h}:${m}`;
}

const DND_MODES = ['Off', 'Priority', 'Alarms', 'None'];
const AUDIO_OUTPUTS = ['Speaker', 'Bluetooth', 'Headphones', 'USB'];

export const SimulatorDrawer: React.FC<SimulatorDrawerProps> = ({
  globals,
  apis,
  sim,
  onUpdateGlobal,
  onFetchApi,
  onSetApiHeader,
  onInsertSnippet,
  onOpenAddApi,
  onUpdateSim,
  onResetSim,
  onInsertGlobalSnippet,
  onClose,
  onFireEvent,
  onClearSceneVars,
}) => {
  const initialTab = globals.length > 0 ? 'globals' : apis.length > 0 ? 'apis' : 'phone';
  const [subTab, setSubTab] = useState<'globals' | 'apis' | 'phone'>(initialTab);
  const [fetchingId, setFetchingId] = useState<string | null>(null);
  const [eventName, setEventName] = useState<string>('');
  const [eventPayload, setEventPayload] = useState<string>('');
  const nowMinutes = new Date().getHours() * 60 + new Date().getMinutes();
  const displayMinutes = sim.timeMinutes ?? nowMinutes;
  const sceneVarEntries = Object.entries(sim.sceneVars ?? {});

  useEffect(() => {
    if (subTab === 'apis' && apis.length === 0) {
      setSubTab(globals.length > 0 ? 'globals' : 'phone');
    }
  }, [apis.length, globals.length, subTab]);

  return (
    <div className="sim-drawer" role="region" aria-label="Customize widget, APIs, and test phone state">
      <div className="sim-head">
        <div className="sim-tabs">
          <button
            type="button"
            className={subTab === 'globals' ? 'active' : ''}
            onClick={() => setSubTab('globals')}
          >
            Customize{globals.length > 0 ? ` (${globals.length})` : ''}
          </button>
          {apis.length > 0 && (
            <button
              type="button"
              className={subTab === 'apis' ? 'active' : ''}
              onClick={() => setSubTab('apis')}
            >
              APIs ({apis.length})
            </button>
          )}
          <button
            type="button"
            className={subTab === 'phone' ? 'active' : ''}
            onClick={() => setSubTab('phone')}
          >
            Phone state
          </button>
        </div>
        <div className="sim-head-acts">
          {subTab === 'phone' && (
            <button type="button" className="btn xs ghost" onClick={onResetSim}>
              Reset
            </button>
          )}
          {subTab === 'apis' && (
            <button type="button" className="btn xs ghost" onClick={onOpenAddApi}>
              <IconPlus size={11} />
              <span>Add API</span>
            </button>
          )}
          <button type="button" className="btn xs ghost icon-only" onClick={onClose} aria-label="Close panel">
            <IconClose size={13} />
          </button>
        </div>
      </div>

      {subTab === 'globals' ? (
        <div className="sim-body">
          {globals.length === 0 ? (
            <div className="sim-empty">
              <span>Add a <code>&lt;Global /&gt;</code> tag in Widget.tsx to expose customizable knobs here and on Android.</span>
              <button type="button" className="btn xs soft" onClick={onInsertGlobalSnippet}>
                <IconPlus size={11} />
                <span>Add Global</span>
              </button>
            </div>
          ) : (
            <div className="sim-grid">
              {globals.map((g) => {
                const type = (g.type || 'text').toLowerCase();
                if (type === 'color') {
                  const hexVal = /^#[0-9a-fA-F]{6}$/.test(g.value) ? g.value : '#D44B1A';
                  return (
                    <div key={g.name} className="sim-field">
                      <span className="sim-lbl">
                        {g.label} <code>gv({g.name})</code>
                      </span>
                      <div className="sim-color-row">
                        <div className="sim-swatches">
                          {QUICK_COLOR_SWATCHES.map((hex) => (
                            <button
                              key={hex}
                              type="button"
                              className={`swatch-btn${hexVal.toLowerCase() === hex.toLowerCase() ? ' active' : ''}`}
                              style={{ background: hex }}
                              aria-label={`${g.label} ${hex}`}
                              onClick={() => onUpdateGlobal(g.name, hex)}
                            />
                          ))}
                        </div>
                        <input
                          type="color"
                          value={hexVal}
                          aria-label={`Custom ${g.label} color`}
                          onChange={(e) => onUpdateGlobal(g.name, e.target.value)}
                        />
                      </div>
                    </div>
                  );
                }
                if (type === 'switch' || type === 'bool' || type === 'boolean') {
                  const isOn = g.value === '1' || g.value.toLowerCase() === 'true';
                  return (
                    <div key={g.name} className="sim-field sim-row-between">
                      <span className="sim-lbl">
                        {g.label} <code>gv({g.name})</code>
                      </span>
                      <button
                        type="button"
                        className={`toggle-pill${isOn ? ' on' : ''}`}
                        onClick={() => onUpdateGlobal(g.name, isOn ? '0' : '1')}
                      >
                        {isOn ? 'On' : 'Off'}
                      </button>
                    </div>
                  );
                }
                if (type === 'number' || g.min !== undefined || g.max !== undefined) {
                  const min = Number.isFinite(g.min) ? g.min! : 0;
                  const max = Number.isFinite(g.max) ? g.max! : 100;
                  const step = Number.isFinite(g.step) ? g.step! : 1;
                  const parsed = Number(g.value);
                  const numVal = Number.isFinite(parsed) ? Math.max(min, Math.min(max, parsed)) : min;
                  return (
                    <label key={g.name} className="sim-field">
                      <span className="sim-lbl">
                        {g.label} <strong>{numVal}</strong>
                      </span>
                      <input
                        type="range"
                        min={min}
                        max={max}
                        step={step}
                        value={numVal}
                        onChange={(e) => onUpdateGlobal(g.name, e.target.value)}
                      />
                    </label>
                  );
                }
                if (Array.isArray(g.options) && g.options.length > 0) {
                  return (
                    <div key={g.name} className="sim-field">
                      <span className="sim-lbl">
                        {g.label} <code>gv({g.name})</code>
                      </span>
                      <div className="sim-chips">
                        {g.options.map((rawOpt: any) => {
                          const optVal = typeof rawOpt === 'object' && rawOpt !== null ? String(rawOpt.value ?? '') : String(rawOpt);
                          const optLabel = typeof rawOpt === 'object' && rawOpt !== null ? String(rawOpt.label ?? rawOpt.value ?? '') : String(rawOpt);
                          return (
                            <button
                              key={optVal}
                              type="button"
                              className={`sim-chip${g.value === optVal ? ' active' : ''}`}
                              onClick={() => onUpdateGlobal(g.name, optVal)}
                            >
                              {optLabel}
                            </button>
                          );
                        })}
                      </div>
                    </div>
                  );
                }
                return (
                  <label key={g.name} className="sim-field">
                    <span className="sim-lbl">
                      {g.label} <code>gv({g.name})</code>
                    </span>
                    <input
                      type="text"
                      value={g.value}
                      onChange={(e) => onUpdateGlobal(g.name, e.target.value)}
                    />
                  </label>
                );
              })}
            </div>
          )}
        </div>
      ) : subTab === 'apis' ? (
        <div className="sim-body">
          <div className="drawer-api-list">
            {apis.map((api) => {
              const lists = detectObjectArrays(api.data);
              const fields = flattenJsonFields(api.data, 24).filter(
                (f: any) => !f.isArray && !String(f.path).startsWith('_') && !/\[\d+\]/.test(String(f.path)) && isSafeFieldPath(String(f.path)),
              );
              const itemKeys = (lists[0]?.itemKeys || []).filter((k: string) => isSafeFieldPath(k));
              const isBusy = fetchingId === api.id;
              return (
                <div key={api.id} className="drawer-api-card">
                  <div className="drawer-api-top">
                    <div className="drawer-api-id">
                      <strong>{api.name}</strong>
                      <code>api.{api.id}</code>
                      <span className={`api-state-pill${api.status === 'live' ? ' live' : ''}`}>
                        {api.status === 'live' ? 'Live' : 'Sample'}
                      </span>
                    </div>
                    <button
                      type="button"
                      className="btn xs"
                      disabled={isBusy}
                      onClick={async () => {
                        setFetchingId(api.id);
                        try {
                          await onFetchApi(api.id);
                        } finally {
                          setFetchingId((cur) => (cur === api.id ? null : cur));
                        }
                      }}
                    >
                      {isBusy ? 'Fetching…' : 'Fetch live'}
                    </button>
                  </div>

                  {api.headers.length > 0 && (
                    <div className="drawer-api-hdrs">
                      {api.headers.map((h) => (
                        <label key={h.k} className="drawer-hdr-row">
                          <span>{h.k}</span>
                          <input
                            type="password"
                            placeholder="Local test value (never exported)"
                            value={h.v}
                            onChange={(e) => onSetApiHeader(api.id, h.k, e.target.value)}
                          />
                        </label>
                      ))}
                    </div>
                  )}

                  {lists.length > 0 ? (
                    <div className="drawer-api-chips">
                      {itemKeys.map((k: string) => {
                        const snippet = `{expr(${JSON.stringify('item.' + k)})}`;
                        return (
                          <button
                            key={k}
                            type="button"
                            className="drawer-field-chip"
                            title={`Insert ${snippet}`}
                            onClick={() => onInsertSnippet(snippet, 'jsx')}
                          >
                            <span className="dfc-k">item.{k}</span>
                            <span className="dfc-v">{String(lists[0].sampleItems[0]?.[k] ?? '').slice(0, 20)}</span>
                          </button>
                        );
                      })}
                    </div>
                  ) : fields.length > 0 && isSafeApiId(api.id) ? (
                    <div className="drawer-api-chips">
                      {fields.slice(0, 8).map((f: any) => {
                        const snippet = `{f(${JSON.stringify(`api(${JSON.stringify(api.id)}, ${JSON.stringify(String(f.path))})`)})}`;
                        return (
                          <button
                            key={f.path}
                            type="button"
                            className="drawer-field-chip"
                            title={`Insert ${snippet}`}
                            onClick={() => onInsertSnippet(snippet, 'jsx')}
                          >
                            <span className="dfc-k">{f.path}</span>
                            <span className="dfc-v">{String(f.value).slice(0, 22)}</span>
                          </button>
                        );
                      })}
                    </div>
                  ) : null}
                </div>
              );
            })}
          </div>
        </div>
      ) : (
        <div className="sim-body">
          <div className="sim-grid">
            <div className="sim-field">
              <div className="sim-lbl">
                <span>
                  Time of day <strong>{sim.timeMinutes === null ? `Live (${formatMinutes(displayMinutes)})` : formatMinutes(displayMinutes)}</strong>
                </span>
                {sim.timeMinutes !== null && (
                  <button
                    type="button"
                    className="sim-link-btn"
                    onClick={() => onUpdateSim({ timeMinutes: null })}
                  >
                    Use live
                  </button>
                )}
              </div>
              <input
                type="range"
                min={0}
                max={1435}
                step={15}
                aria-label="Simulated time of day"
                value={displayMinutes}
                onChange={(e) => onUpdateSim({ timeMinutes: Number(e.target.value) })}
              />
            </div>

            <div className="sim-field">
              <div className="sim-lbl">
                <span>
                  Battery <strong>{sim.battery}%</strong>
                </span>
                <label className="sim-check">
                  <input
                    type="checkbox"
                    checked={sim.charging}
                    onChange={(e) => onUpdateSim({ charging: e.target.checked })}
                  />
                  Charging
                </label>
              </div>
              <input
                type="range"
                min={1}
                max={100}
                value={sim.battery}
                onChange={(e) => onUpdateSim({ battery: Number(e.target.value) })}
              />
            </div>

            <div className="sim-field">
              <span className="sim-lbl">
                Weather <strong>{sim.weatherTemp}°C</strong>
              </span>
              <input
                type="range"
                min={-10}
                max={45}
                value={sim.weatherTemp}
                onChange={(e) => onUpdateSim({ weatherTemp: Number(e.target.value) })}
              />
              <div className="sim-chips">
                {WEATHER_CONDS.map((c) => (
                  <button
                    key={c}
                    type="button"
                    className={`sim-chip${sim.weatherCond === c ? ' active' : ''}`}
                    onClick={() => onUpdateSim({ weatherCond: c })}
                  >
                    {c}
                  </button>
                ))}
              </div>
            </div>

            <div className="sim-field">
              <div className="sim-lbl">
                <span>Media</span>
                <button
                  type="button"
                  className={`toggle-pill${sim.mediaState === 'PLAYING' ? ' on' : ''}`}
                  onClick={() =>
                    onUpdateSim({ mediaState: sim.mediaState === 'PLAYING' ? 'PAUSED' : 'PLAYING' })
                  }
                >
                  {sim.mediaState === 'PLAYING' ? 'Playing' : 'Paused'}
                </button>
              </div>
              <div className="sim-two">
                <input
                  type="text"
                  aria-label="Track title"
                  placeholder="Track"
                  value={sim.mediaTitle}
                  onChange={(e) => onUpdateSim({ mediaTitle: e.target.value })}
                />
                <input
                  type="text"
                  aria-label="Artist"
                  placeholder="Artist"
                  value={sim.mediaArtist}
                  onChange={(e) => onUpdateSim({ mediaArtist: e.target.value })}
                />
              </div>
            </div>

            <div className="sim-field">
              <span className="sim-lbl">Notifications &amp; Steps</span>
              <div className="sim-two">
                <label className="sim-mini">
                  <span>Notifs</span>
                  <input
                    type="number"
                    min={0}
                    max={99}
                    value={sim.notifCount}
                    onChange={(e) => onUpdateSim({ notifCount: Math.max(0, Number(e.target.value) || 0) })}
                  />
                </label>
                <label className="sim-mini">
                  <span>Steps</span>
                  <input
                    type="number"
                    min={0}
                    max={50000}
                    step={250}
                    value={sim.stepsToday}
                    onChange={(e) => onUpdateSim({ stepsToday: Math.max(0, Number(e.target.value) || 0) })}
                  />
                </label>
              </div>
            </div>

            <div className="sim-field">
              <span className="sim-lbl">Wallpaper Accent</span>
              <div className="sim-swatches">
                {PALETTE_SWATCHES.map(([lbl, hex]) => (
                  <button
                    key={hex}
                    type="button"
                    className={`swatch-btn${sim.accentHex.toLowerCase() === hex.toLowerCase() ? ' active' : ''}`}
                    style={{ background: hex }}
                    title={lbl}
                    aria-label={`Accent ${lbl}`}
                    onClick={() => onUpdateSim({ accentHex: hex })}
                  />
                ))}
              </div>
            </div>

            <div className="sim-field">
              <span className="sim-lbl">DND Mode <code>$si(dnd)$</code></span>
              <div className="sim-chips">
                {DND_MODES.map((mode) => (
                  <button
                    key={mode}
                    type="button"
                    className={`sim-chip${sim.dndMode === mode ? ' active' : ''}`}
                    onClick={() => onUpdateSim({ dndMode: mode })}
                  >
                    {mode}
                  </button>
                ))}
              </div>
            </div>

            <div className="sim-field">
              <span className="sim-lbl">Audio Output <code>$si(audio_out)$</code></span>
              <div className="sim-chips">
                {AUDIO_OUTPUTS.map((out) => (
                  <button
                    key={out}
                    type="button"
                    className={`sim-chip${sim.audioOutput === out ? ' active' : ''}`}
                    onClick={() => onUpdateSim({ audioOutput: out })}
                  >
                    {out}
                  </button>
                ))}
              </div>
            </div>

            {onFireEvent && (
              <div className="sim-field">
                <span className="sim-lbl">
                  Scene Events &amp; Vars
                  {sim.lastEvent && <strong> · last: {sim.lastEvent}</strong>}
                </span>
                <div className="sim-two">
                  <input
                    type="text"
                    aria-label="Event name"
                    placeholder="Event name"
                    value={eventName}
                    onChange={(e) => setEventName(e.target.value)}
                    onKeyDown={(e) => {
                      if (e.key === 'Enter' && eventName.trim()) {
                        onFireEvent(eventName.trim(), eventPayload.trim() || undefined);
                      }
                    }}
                  />
                  <input
                    type="text"
                    aria-label="Event payload (optional)"
                    placeholder="Payload (opt)"
                    value={eventPayload}
                    onChange={(e) => setEventPayload(e.target.value)}
                    onKeyDown={(e) => {
                      if (e.key === 'Enter' && eventName.trim()) {
                        onFireEvent(eventName.trim(), eventPayload.trim() || undefined);
                      }
                    }}
                  />
                </div>
                <div className="sim-two" style={{ marginTop: 6 }}>
                  <button
                    type="button"
                    className="btn xs soft"
                    disabled={!eventName.trim()}
                    onClick={() => onFireEvent(eventName.trim(), eventPayload.trim() || undefined)}
                  >
                    Fire Event
                  </button>
                  {sceneVarEntries.length > 0 && onClearSceneVars ? (
                    <button type="button" className="btn xs ghost" onClick={onClearSceneVars}>
                      Clear Vars
                    </button>
                  ) : (
                    <span />
                  )}
                </div>
                {sceneVarEntries.length > 0 && (
                  <div className="sim-chips" style={{ marginTop: 6 }}>
                    {sceneVarEntries.map(([k, v]) => (
                      <span key={k} className="sim-chip" style={{ cursor: 'default' }}>
                        {k}={String(v).slice(0, 16)}
                      </span>
                    ))}
                  </div>
                )}
              </div>
            )}
          </div>
        </div>
      )}
    </div>
  );
};

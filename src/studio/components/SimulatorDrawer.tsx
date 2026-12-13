import React, { useState } from 'react';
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
}

interface SimulatorDrawerProps {
  globals: WidgetGlobalDef[];
  sim: SimSnapshot;
  onUpdateGlobal: (name: string, value: string) => void;
  onUpdateSim: (patch: Partial<SimSnapshot>) => void;
  onResetSim: () => void;
  onInsertGlobalSnippet: () => void;
  onClose: () => void;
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

export const SimulatorDrawer: React.FC<SimulatorDrawerProps> = ({
  globals,
  sim,
  onUpdateGlobal,
  onUpdateSim,
  onResetSim,
  onInsertGlobalSnippet,
  onClose,
}) => {
  const [subTab, setSubTab] = useState<'globals' | 'phone'>(globals.length > 0 ? 'globals' : 'phone');
  const nowMinutes = new Date().getHours() * 60 + new Date().getMinutes();
  const displayMinutes = sim.timeMinutes ?? nowMinutes;

  return (
    <div className="sim-drawer" role="region" aria-label="Customize widget and test phone state">
      <div className="sim-head">
        <div className="sim-tabs">
          <button
            type="button"
            className={subTab === 'globals' ? 'active' : ''}
            onClick={() => setSubTab('globals')}
          >
            Customize{globals.length > 0 ? ` (${globals.length})` : ''}
          </button>
          <button
            type="button"
            className={subTab === 'phone' ? 'active' : ''}
            onClick={() => setSubTab('phone')}
          >
            Test phone state
          </button>
        </div>
        <div className="sim-head-acts">
          {subTab === 'phone' && (
            <button type="button" className="btn xs ghost" onClick={onResetSim}>
              Reset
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
                  const numVal = Number(g.value) || 0;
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
                        {g.options.map((opt) => (
                          <button
                            key={opt}
                            type="button"
                            className={`sim-chip${g.value === opt ? ' active' : ''}`}
                            onClick={() => onUpdateGlobal(g.name, opt)}
                          >
                            {opt}
                          </button>
                        ))}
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
          </div>
        </div>
      )}
    </div>
  );
};

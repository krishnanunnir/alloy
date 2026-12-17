import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  JSX_PRESETS,
  compileJsxToHtml,
  paintPresetToCanvas,
  sizeLabel,
} from '../../engine/index.ts';
import {
  IconChevronDown,
  IconChevronRight,
  IconFile,
  IconGrid,
  IconSearch,
  IconSize,
  IconTrash,
} from './Icons.tsx';

export interface CustomPresetEntry {
  id: string;
  name: string;
  w: number;
  h: number;
  mode?: string;
  kind?: 'widget' | 'wallpaper';
  html?: string;
  jsx?: string;
  css?: string;
}

interface TopBarProps {
  name: string;
  onNameChange: (v: string) => void;
  w: number;
  h: number;
  onSizeChange: (w: number, h: number) => void;
  activePresetId: string;
  customPresets: CustomPresetEntry[];
  onSelectPreset: (id: string) => void;
  onNewBlank: () => void;
  onDeleteCustomPreset: (id: string) => void;
  onOpen: () => void;
  onSend: () => void;
}

const SIZE_PRESETS: Array<[number, number, string, string]> = [
  [84, 84, '1×1', 'Badge'],
  [168, 168, '2×2', 'Square tile'],
  [336, 84, '4×1', 'Compact strip'],
  [336, 168, '4×2', 'Standard card'],
  [420, 168, '5×2', 'Wide card'],
  [336, 320, '4×4', 'Large square'],
  [360, 780, 'Wallpaper', 'Full screen'],
];

const THUMB_CACHE = new Map<string, string>();

export function invalidatePresetThumb(id: string): void {
  THUMB_CACHE.delete(id);
}

interface PresetThumbProps {
  preset: { id: string; name: string; w: number; h: number; jsx?: string; html?: string; css?: string };
}

const StaticPresetThumb: React.FC<{ preset: { id: string; w: number; h: number } }> = ({ preset }) => {
  const scale = (preset.h || 168) >= 600 ? 1 : 2;
  return (
    <span className="preset-thumb" aria-hidden="true">
      <img
        src={`widget-thumbs/${encodeURIComponent(preset.id)}.webp`}
        width={(preset.w || 336) * scale}
        height={(preset.h || 168) * scale}
        loading="lazy"
        decoding="async"
        alt=""
      />
    </span>
  );
};

const PresetThumb: React.FC<PresetThumbProps> = ({ preset }) => {
  const [src, setSrc] = useState<string>(() => THUMB_CACHE.get(preset.id) || '');

  useEffect(() => {
    if (THUMB_CACHE.has(preset.id)) {
      setSrc(THUMB_CACHE.get(preset.id)!);
      return;
    }
    let cancelled = false;
    const raf = window.requestAnimationFrame(() => {
      if (cancelled) return;
      try {
        const canvas = document.createElement('canvas');
        let html = preset.html || '';
        let css = preset.css || '';
        if (preset.jsx && !html) {
          const res = compileJsxToHtml(preset.jsx, css);
          if (res.ok) {
            html = res.html;
            css = res.css;
          }
        }
        if (!html) return;
        paintPresetToCanvas(canvas, { ...preset, html, css }, 148, 86);
        if (canvas.width > 0 && canvas.height > 0) {
          const url = canvas.toDataURL('image/png');
          THUMB_CACHE.set(preset.id, url);
          if (!cancelled) setSrc(url);
        }
      } catch {
        // Fallback placeholder
      }
    });
    return () => {
      cancelled = true;
      window.cancelAnimationFrame(raf);
    };
  }, [preset]);

  return (
    <span className="preset-thumb" aria-hidden="true">
      {src ? <img src={src} alt="" /> : <span className="preset-thumb-ph" />}
    </span>
  );
};

export const TopBar: React.FC<TopBarProps> = ({
  name,
  onNameChange,
  w,
  h,
  onSizeChange,
  activePresetId,
  customPresets,
  onSelectPreset,
  onNewBlank,
  onDeleteCustomPreset,
  onOpen,
  onSend,
}) => {
  const [presetOpen, setPresetOpen] = useState(false);
  const [sizeOpen, setSizeOpen] = useState(false);
  const [presetQuery, setPresetQuery] = useState('');
  const [customW, setCustomW] = useState(String(w));
  const [customH, setCustomH] = useState(String(h));

  const presetPopRef = useRef<HTMLDivElement | null>(null);
  const sizePopRef = useRef<HTMLDivElement | null>(null);

  useEffect(() => {
    setCustomW(String(w));
    setCustomH(String(h));
  }, [w, h]);

  useEffect(() => {
    if (!presetOpen && !sizeOpen) return;
    const onDown = (e: MouseEvent) => {
      const target = e.target as Node;
      if (presetOpen && presetPopRef.current && !presetPopRef.current.contains(target)) {
        setPresetOpen(false);
      }
      if (sizeOpen && sizePopRef.current && !sizePopRef.current.contains(target)) {
        setSizeOpen(false);
      }
    };
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        setPresetOpen(false);
        setSizeOpen(false);
      }
    };
    document.addEventListener('mousedown', onDown);
    document.addEventListener('keydown', onKey);
    return () => {
      document.removeEventListener('mousedown', onDown);
      document.removeEventListener('keydown', onKey);
    };
  }, [presetOpen, sizeOpen]);

  const matchedSize = SIZE_PRESETS.find(([sw, sh]) => sw === w && Math.abs(sh - h) < 20);
  const currentSizeLabel = matchedSize ? matchedSize[2] : `${w}×${h}`;

  const q = presetQuery.trim().toLowerCase();
  const showBlankOption = !q || 'blank empty reset scratch new'.includes(q);
  const filteredCustom = useMemo(
    () => customPresets.filter((p) => !q || p.name.toLowerCase().includes(q)),
    [customPresets, q],
  );
  const filteredWidgets = useMemo(
    () =>
      JSX_PRESETS.filter(
        (p) => (p.kind ? p.kind === 'widget' : (p.h || 168) < 500) && (!q || p.name.toLowerCase().includes(q) || (p.desc || '').toLowerCase().includes(q)),
      ),
    [q],
  );
  const filteredWallpapers = useMemo(
    () =>
      JSX_PRESETS.filter(
        (p) => (p.kind ? p.kind === 'wallpaper' : (p.h || 168) >= 500) && (!q || p.name.toLowerCase().includes(q) || (p.desc || '').toLowerCase().includes(q)),
      ),
    [q],
  );

  const applyCustomSize = (e: React.FormEvent) => {
    e.preventDefault();
    const nw = Math.max(64, Math.min(1200, Math.round(Number(customW) || w)));
    const nh = Math.max(64, Math.min(1600, Math.round(Number(customH) || h)));
    onSizeChange(nw, nh);
    setSizeOpen(false);
  };

  return (
    <header className="topbar">
      <div className="top-left">
        <a className="brand" href="./" title="Alloy home" aria-label="Alloy home">
          <div className="brand-mark">
            <svg width="30" height="30" viewBox="18 18 72 72" fill="none" aria-hidden="true">
              <defs>
                <radialGradient id="alloyBg" cx="35%" cy="25%" r="90%">
                  <stop offset="0" stopColor="#3A2C22" />
                  <stop offset="1" stopColor="#120D0A" />
                </radialGradient>
                <linearGradient id="alloyTop" x1="36" y1="38" x2="76" y2="52" gradientUnits="userSpaceOnUse">
                  <stop offset="0" stopColor="#FFE0A6" />
                  <stop offset="1" stopColor="#F0A030" />
                </linearGradient>
                <linearGradient id="alloyFront" x1="66" y1="46" x2="66" y2="72" gradientUnits="userSpaceOnUse">
                  <stop offset="0" stopColor="#E27B2A" />
                  <stop offset="1" stopColor="#A8431A" />
                </linearGradient>
                <linearGradient id="alloySide" x1="39" y1="44" x2="39" y2="72" gradientUnits="userSpaceOnUse">
                  <stop offset="0" stopColor="#8A3512" />
                  <stop offset="1" stopColor="#541D08" />
                </linearGradient>
              </defs>
              <rect width="108" height="108" fill="url(#alloyBg)" />
              <path d="M36 44 L64 38 L76 46 L48 52 Z" fill="url(#alloyTop)" />
              <path d="M48 52 L76 46 L84 64 L50 72 Z" fill="url(#alloyFront)" />
              <path d="M36 44 L48 52 L50 72 L28 60 Z" fill="url(#alloySide)" />
              <path d="M72 24 L74 30.5 L80.5 32.5 L74 34.5 L72 41 L70 34.5 L63.5 32.5 L70 30.5 Z" fill="#FFE7B8" />
            </svg>
          </div>
        </a>
        <a className="crumb" href={h >= 500 ? '/wallpapers' : '/widgets'}>
          <span>{h >= 500 ? 'Wallpapers' : 'Widgets'}</span>
          <IconChevronRight size={13} className="crumb-sep" />
        </a>
        <input
          id="docTitle"
          className="title-input"
          value={name}
          aria-label="Widget name"
          onChange={(e) => onNameChange(e.target.value)}
        />

        <span className="top-divider" aria-hidden="true" />

        {/* Size Picker Popover */}
        <div className="pop-anchor" ref={sizePopRef}>
          <button
            id="sizeSel"
            type="button"
            className={`sel-trigger${sizeOpen ? ' open' : ''}`}
            aria-label="Widget size"
            aria-expanded={sizeOpen}
            onClick={() => {
              setSizeOpen((o) => !o);
              setPresetOpen(false);
            }}
          >
            <IconSize size={13} className="trigger-ico" />
            <span className="mono-val">{currentSizeLabel}</span>
            <IconChevronDown size={12} className="chev" />
          </button>

          {sizeOpen && (
            <div className="popover size-popover" role="dialog" aria-label="Widget size options">
              <div className="pop-sec-head">Android slots</div>
              <div className="size-grid">
                {SIZE_PRESETS.map(([sw, sh, lbl, hint]) => {
                  const active = sw === w && Math.abs(sh - h) < 20;
                  return (
                    <button
                      key={lbl}
                      type="button"
                      className={`size-opt${active ? ' active' : ''}`}
                      onClick={() => {
                        onSizeChange(sw, sh);
                        setSizeOpen(false);
                      }}
                    >
                      <strong>{lbl}</strong>
                      <span>
                        {sw}×{sh} · {hint}
                      </span>
                    </button>
                  );
                })}
              </div>
              <form className="custom-size-form" onSubmit={applyCustomSize}>
                <div className="pop-sec-head">Custom size (dp)</div>
                <div className="custom-size-row">
                  <input
                    type="number"
                    min={64}
                    max={1200}
                    aria-label="Width dp"
                    value={customW}
                    onChange={(e) => setCustomW(e.target.value)}
                  />
                  <span className="dim-x">×</span>
                  <input
                    type="number"
                    min={64}
                    max={1600}
                    aria-label="Height dp"
                    value={customH}
                    onChange={(e) => setCustomH(e.target.value)}
                  />
                  <button type="submit" className="btn xs soft">
                    Apply
                  </button>
                </div>
              </form>
            </div>
          )}
        </div>

        {/* Visual Templates Popover */}
        <div className="pop-anchor" ref={presetPopRef}>
          <button
            type="button"
            className={`sel-trigger${presetOpen ? ' open' : ''}`}
            aria-label="Switch template or saved widget"
            aria-expanded={presetOpen}
            onClick={() => {
              setPresetOpen((o) => !o);
              setSizeOpen(false);
            }}
          >
            <IconGrid size={13} className="trigger-ico" />
            <span>Templates</span>
            {customPresets.length > 0 && <span className="count-dot">{customPresets.length}</span>}
            <IconChevronDown size={12} className="chev" />
          </button>

          {presetOpen && (
            <div className="popover preset-popover" role="dialog" aria-label="Choose a template">
              <div className="pop-search-wrap">
                <IconSearch size={13} className="pop-search-ico" />
                <input
                  type="text"
                  className="pop-search"
                  placeholder="Search templates, wallpapers, or saved…"
                  value={presetQuery}
                  onChange={(e) => setPresetQuery(e.target.value)}
                  autoFocus
                />
              </div>
              <div className="preset-scroll">
                {showBlankOption && (
                  <button
                    type="button"
                    className={`preset-blank-btn${activePresetId === 'blank' ? ' active' : ''}`}
                    onClick={() => {
                      onNewBlank();
                      setPresetOpen(false);
                    }}
                  >
                    <IconFile size={14} />
                    <span>Start from blank</span>
                    <span className="preset-blank-meta">4×2 · empty canvas</span>
                  </button>
                )}

                {filteredCustom.length > 0 && (
                  <div className="preset-group">
                    <div className="pop-sec-head">My widgets ({filteredCustom.length})</div>
                    <div className="preset-grid">
                      {filteredCustom.map((p) => (
                        <div key={p.id} className={`preset-card${p.id === activePresetId ? ' active' : ''}`}>
                          <button
                            type="button"
                            className="preset-pick"
                            onClick={() => {
                              onSelectPreset(p.id);
                              setPresetOpen(false);
                            }}
                          >
                            <PresetThumb preset={p} />
                            <span className="preset-meta">
                              <strong>{p.name}</strong>
                              <span>
                                {sizeLabel(p.w || 336, p.h || 168, p.kind)} · {p.w || 336}×{p.h || 168}
                              </span>
                            </span>
                          </button>
                          <button
                            type="button"
                            className="preset-del"
                            title={`Delete "${p.name}"`}
                            aria-label={`Delete ${p.name}`}
                            onClick={(e) => {
                              e.stopPropagation();
                              invalidatePresetThumb(p.id);
                              onDeleteCustomPreset(p.id);
                            }}
                          >
                            <IconTrash size={12} />
                          </button>
                        </div>
                      ))}
                    </div>
                  </div>
                )}

                {filteredWidgets.length > 0 && (
                  <div className="preset-group">
                    <div className="pop-sec-head">Widgets ({filteredWidgets.length})</div>
                    <div className="preset-grid">
                      {filteredWidgets.map((p) => (
                        <div key={p.id} className={`preset-card${p.id === activePresetId ? ' active' : ''}`}>
                          <button
                            type="button"
                            className="preset-pick"
                            onClick={() => {
                              onSelectPreset(p.id);
                              setPresetOpen(false);
                            }}
                          >
                            <StaticPresetThumb preset={p} />
                            <span className="preset-meta">
                              <strong>{p.name}</strong>
                              <span>
                                {sizeLabel(p.w, p.h, p.kind)} · {p.w}×{p.h}
                              </span>
                            </span>
                          </button>
                        </div>
                      ))}
                    </div>
                  </div>
                )}

                {filteredWallpapers.length > 0 && (
                  <div className="preset-group">
                    <div className="pop-sec-head">Live Wallpapers ({filteredWallpapers.length})</div>
                    <div className="preset-grid">
                      {filteredWallpapers.map((p) => (
                        <div key={p.id} className={`preset-card${p.id === activePresetId ? ' active' : ''}`}>
                          <button
                            type="button"
                            className="preset-pick"
                            onClick={() => {
                              onSelectPreset(p.id);
                              setPresetOpen(false);
                            }}
                          >
                            <StaticPresetThumb preset={p} />
                            <span className="preset-meta">
                              <strong>{p.name}</strong>
                              <span>
                                Wallpaper · {p.w}×{p.h}
                              </span>
                            </span>
                          </button>
                        </div>
                      ))}
                    </div>
                  </div>
                )}

                {!showBlankOption && !filteredCustom.length && !filteredWidgets.length && !filteredWallpapers.length && (
                  <div className="preset-empty">No templates match “{presetQuery}”.</div>
                )}
              </div>
            </div>
          )}
        </div>
      </div>

      <div className="top-right">
        <button className="btn" onClick={onOpen} title="Open a widget from a shared link">
          Open link
        </button>
        <button className="btn primary" onClick={onSend} title="Copy this widget's link (and show its QR code)">
          Share link
        </button>
      </div>
    </header>
  );
};

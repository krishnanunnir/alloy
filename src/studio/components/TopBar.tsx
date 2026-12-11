import React from 'react';
import { JSX_PRESETS } from '../../engine/index.ts';

interface TopBarProps {
  name: string;
  onNameChange: (v: string) => void;
  w: number;
  h: number;
  onSizeChange: (w: number, h: number) => void;
  activePresetId: string;
  onSelectPreset: (id: string) => void;
  onSave: () => void;
  onSend: () => void;
}

const SIZE_PRESETS: Array<[number, number, string]> = [
  [168, 168, '2×2'],
  [336, 84, '4×1'],
  [336, 168, '4×2'],
  [336, 320, '4×4'],
  [360, 780, 'Wallpaper'],
];

export const TopBar: React.FC<TopBarProps> = ({
  name,
  onNameChange,
  w,
  h,
  onSizeChange,
  activePresetId,
  onSelectPreset,
  onSave,
  onSend,
}) => {
  const matchedSize = SIZE_PRESETS.find(([sw, sh]) => sw === w && Math.abs(sh - h) < 20);
  const sizeVal = matchedSize ? `${matchedSize[0]}x${matchedSize[1]}` : 'custom';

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
        <a className="crumb" href="gallery.html">
          Gallery <span>›</span>
        </a>
        <input
          id="docTitle"
          className="title-input"
          value={name}
          aria-label="Widget name"
          onChange={(e) => onNameChange(e.target.value)}
        />
        <select
          id="sizeSel"
          className="sel"
          aria-label="Widget size"
          value={sizeVal}
          onChange={(e) => {
            const [nw, nh] = e.target.value.split('x').map(Number);
            if (nw && nh) onSizeChange(nw, nh);
          }}
        >
          {SIZE_PRESETS.map(([sw, sh, lbl]) => (
            <option key={lbl} value={`${sw}x${sh}`}>
              {lbl}
            </option>
          ))}
          <option value="custom" hidden>
            Custom
          </option>
        </select>
        <select
          className="sel"
          aria-label="Load preset"
          value={activePresetId}
          onChange={(e) => onSelectPreset(e.target.value)}
        >
          {JSX_PRESETS.map((p) => (
            <option key={p.id} value={p.id}>
              {p.name}
            </option>
          ))}
        </select>
      </div>
      <div className="top-right">
        <button className="btn" onClick={onSave}>
          Save
        </button>
        <button className="btn primary" onClick={onSend}>
          Send to phone
        </button>
      </div>
    </header>
  );
};

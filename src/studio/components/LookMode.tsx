import React, { useEffect, useMemo, useRef, useState } from 'react';
import { JSX_PRESETS, type JsxPreset } from '../../engine/index.ts';
import { defaultAppColor, iconPalettes, type IconPalette } from '../../engine/icon-palettes.ts';
import type { IconTheme, VectorGlyph } from '../../engine/icons.ts';
import { BUILTIN_LOOKS } from '../../engine/looks.ts';
import { iconThemeFor, themedIcon, type AlloyLook, type AlloyTheme, type LookWidget } from '../../engine/theme.ts';
import { renderWallpaper, scenes } from '../../engine/wallpapers.ts';
import {
  addSaved, addWidget, cssUrl, DEFAULT_CLOCK, DEFAULT_ICONS, DEFAULT_PLAYER, DEFAULT_STILL, iconLabel, lookTheme, MAX_OVERRIDES, moveWidget,
  readSaved, removeWidget, replaceWidget, SAVE_KEY, searchIcons, selAfterRemove, setOverride, setPiece, whyNotAdd, withPalette, zip,
  type ClockWidget, type PlayerWidget, type Sel, type StillWallpaper,
} from '../look.ts';
import { docImage, docSize, docToLookWidget, PRESET_BY_ID, presetThumb, presetToLookWidget, widgetDoc, type WidgetDoc } from '../look-docs.ts';
import previewGlyphs from '../preview-glyphs.json';
import '../look.css';

type Glyphs = Record<string, VectorGlyph>;
const PALETTES = Object.keys(iconPalettes) as IconPalette[];
const FINISHES: IconTheme['style'][] = ['porcelain', 'pals', 'glaze', 'press', 'ink', 'sticker', 'solid'];
const CLOCKS = ['Almanac', 'Day card', 'Bold'];
// The eight preview icons are bundled so the phone is ready before the 11,000-icon library downloads.
const DOCK = Object.keys(previewGlyphs);
const PREVIEW = previewGlyphs as unknown as Glyphs;
const FEATURED = [...DOCK, 'discord', 'whatsapp', 'youtube', 'reddit', 'google_maps', 'signal', 'google_chrome', 'google_photos'];
const PAGE = 36;
const isWallpaperPreset = (p: JsxPreset) => p.kind === 'wallpaper' || (p.kind !== 'widget' && p.h >= 600);
const WIDGET_PRESETS = JSX_PRESETS.filter(p => !isWallpaperPreset(p) && p.h < 600);
const WALLPAPER_PRESETS = JSX_PRESETS.filter(isWallpaperPreset);
const cap = (s: string) => s[0].toUpperCase() + s.slice(1);

// ---------- drawing ----------

const uri = (svg: string) => 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(svg);
const cache = new Map<string, string>();
function memo(key: string, make: () => string) {
  if (cache.size > 400) cache.clear();
  let v = cache.get(key);
  if (v === undefined) cache.set(key, (v = make()));
  return v;
}
const stillUri = (s: StillWallpaper, palette: IconPalette) =>
  memo(['w', s.scene, palette, s.seed, s.horizon].join(), () =>
    uri(renderWallpaper({ scene: scenes[s.scene], palette, seed: s.seed, horizon: s.horizon / 100 })));
/** The wallpaper as an image URL; '' for an edited live wallpaper, which useWallpaperUri draws once decoded. */
export const wallpaperUri = (look: AlloyLook) => {
  const w = look.wallpaper;
  if (!w || 'w' in w) return '';
  return 'preset' in w ? presetThumb(w.preset) : 'image' in w ? w.image : stillUri(w, w.palette ?? look.palette);
};
/** [wallpaperUri], drawing an edited live wallpaper through the same document path as edited widgets. */
export function useWallpaperUri(look: AlloyLook) {
  const w = look.wallpaper;
  const doc = useWidgetDoc(w && 'w' in w ? { w: w.w } : undefined);
  return w && 'w' in w ? (doc ? docImage(doc) : '') : wallpaperUri(look);
}
/** "Live wallpaper", "Picture wallpaper" or "Still wallpaper". */
export const wallpaperKind = (w: NonNullable<AlloyLook['wallpaper']>) =>
  'preset' in w || 'w' in w ? 'Live wallpaper' : 'image' in w ? 'Picture wallpaper' : 'Still wallpaper';
// One malformed glyph shows as a blank tile instead of taking the page down.
const safeIcon = (t: AlloyTheme, id: string, glyph: VectorGlyph) => { try { return themedIcon(t, id, glyph); } catch { return ''; } };
const iconUri = (t: AlloyTheme, id: string, glyphs: Glyphs | null) =>
  glyphs?.[id] ? memo(id + JSON.stringify(iconThemeFor(t, id)) + (t.iconStyle ?? ''), () => { const svg = safeIcon(t, id, glyphs[id]); return svg && uri(svg); }) : '';

function download(name: string, data: Blob | string) {
  const a = document.createElement('a');
  a.download = name;
  a.href = typeof data === 'string' ? data : URL.createObjectURL(data);
  a.click();
  if (typeof data !== 'string') setTimeout(() => URL.revokeObjectURL(a.href), 30000);
}
const fileName = (s: string) => s.trim().replace(/[^\w-]+/g, '-').replace(/^-|-$/g, '').toLowerCase() || 'alloy';
function storage(): Storage | null {
  try { return window.localStorage ?? null; } catch { return null; }
}

function useNow() {
  const [now, setNow] = useState(() => new Date());
  useEffect(() => {
    const id = setInterval(() => setNow(new Date()), 20000);
    return () => clearInterval(id);
  }, []);
  return now;
}

/** The document behind a built-in or edited widget, once it has loaded. */
function useWidgetDoc(w: LookWidget | undefined): WidgetDoc | null | undefined {
  const [doc, setDoc] = useState<WidgetDoc | null | undefined>(undefined);
  useEffect(() => {
    setDoc(undefined);
    const p = w && widgetDoc(w);
    if (!p) return;
    let live = true;
    p.then(d => live && setDoc(d)).catch(() => live && setDoc(null));
    return () => { live = false; };
  }, [w && ('preset' in w ? 'p:' + w.preset : 'w' in w ? 'w:' + w.w : '')]);
  return doc;
}

// ---------- pieces ----------

interface PieceInfo { title: string; sub: string; spec: string }
function widgetInfo(w: LookWidget, doc?: WidgetDoc | null): PieceInfo {
  if ('clock' in w) return { title: CLOCKS[w.clock] + ' clock', sub: 'Widget · theme clock', spec: 'Widget' };
  if ('player' in w) return { title: 'Music player', sub: 'Widget · theme player', spec: 'Widget' };
  if ('preset' in w) {
    const p = PRESET_BY_ID.get(w.preset);
    return { title: p?.name ?? w.preset, sub: p ? `Widget · ${docSize(p)}` : 'Widget · not in this Studio', spec: 'Widget' };
  }
  return { title: doc?.name || 'Edited widget', sub: `Widget · edited${doc ? ' · ' + docSize(doc) : ''}`, spec: 'Widget' };
}
function pieceInfo(look: AlloyLook, sel: Sel, doc?: WidgetDoc | null): PieceInfo {
  if (sel === 'wallpaper') {
    const w = look.wallpaper!;
    if ('preset' in w) return { title: PRESET_BY_ID.get(w.preset)?.name ?? w.preset, sub: 'Wallpaper · live', spec: 'Wallpaper' };
    if ('w' in w) return { title: doc?.name || 'Edited live wallpaper', sub: 'Wallpaper · live · edited', spec: 'Wallpaper' };
    if ('image' in w) return { title: 'Picture', sub: 'Wallpaper · picture', spec: 'Wallpaper' };
    return { title: scenes[w.scene], sub: 'Wallpaper · still', spec: 'Wallpaper' };
  }
  if (sel === 'icons') {
    const i = look.icons!;
    const n = Object.keys(i.overrides).length;
    return { title: cap(i.finish) + ' icons', sub: (i.appColors ? 'App colors' : i.palette ?? look.palette) + (n ? ` · ${n} custom` : ''), spec: 'Icons' };
  }
  return widgetInfo(look.widgets[sel], doc);
}

/** A widget as the phone draws it: the built-in thumbnail, the engine's render of an edited document, or the theme widget. */
function WidgetFace({ w, look, now }: { w: LookWidget; look: AlloyLook; now: Date }) {
  const doc = useWidgetDoc('w' in w ? w : undefined);
  if ('clock' in w) {
    const ink = `color-mix(in srgb, ${iconPalettes[w.palette ?? look.palette][0]} 36%, #201724)`;
    const date = now.toLocaleDateString('en-US', { weekday: 'long', month: 'long', day: 'numeric' }).toUpperCase();
    const time = w.hours
      ? now.toLocaleTimeString('en-US', { hour: 'numeric', minute: '2-digit' })
      : now.toLocaleTimeString('en-GB', { hour: '2-digit', minute: '2-digit' });
    return (
      <span className={'tclock' + (w.clock === 2 ? ' bold' : w.clock === 1 ? ' card' : '')} style={{ color: ink, ...(w.clock === 1 ? { background: `rgba(255,250,240,${w.opacity / 100})` } : {}) }}>
        {date}
        <span className="time" style={w.hours ? { fontSize: '15cqw' } : undefined}>{time}</span>
        {!w.weather && '☀ 24° · Clear'}
      </span>
    );
  }
  if ('player' in w) {
    const music = iconPalettes[w.palette ?? look.palette];
    return (
      <span className="tmusic" style={{ background: `rgba(255,253,243,${w.opacity / 100})` }}>
        {!w.player && <span className="album" style={{ backgroundImage: cssUrl(stillUri({ scene: 2, seed: 812, horizon: 53 }, w.palette ?? look.palette)) }} />}
        <span><b>Slow tide</b><span>June &amp; the Pines</span></span>
        <span className="play" style={{ background: `color-mix(in srgb, ${music[0]} 55%, #231e28)` }} aria-hidden="true">Ⅱ</span>
      </span>
    );
  }
  if ('preset' in w) {
    const p = PRESET_BY_ID.get(w.preset);
    return p
      ? <img alt="" src={presetThumb(w.preset)} style={{ aspectRatio: `${p.w}/${p.h}` }} />
      : <span className="ghostW">{w.preset}</span>;
  }
  const src = doc ? docImage(doc) : '';
  return src ? <img alt="" src={src} style={{ aspectRatio: `${doc!.w}/${doc!.h}` }} /> : <span className="ghostW">{doc === null ? 'Can’t read this widget' : 'Loading…'}</span>;
}

// Live wallpapers that draw their own clock or text up top: widgets start below it (share of phone height). Mirrors WALL_CONTENT_TOP in app/.../ui/LookViews.kt.
const WALL_CONTENT_TOP: Record<string, number> = { solstice_wallpaper: 33, strata_wallpaper: 37, aurora_veil_wallpaper: 48 };

const widgetWidth = (w: LookWidget) => {
  if ('clock' in w || 'player' in w) return 100;
  const p = 'preset' in w ? PRESET_BY_ID.get(w.preset) : null;
  return Math.min(100, ((p?.w ?? 336) / 360) * 100);
};

function Phone({ look, sel, onSelect, now, target }: {
  look: AlloyLook; sel: Sel | null; onSelect: (s: Sel, icon?: string) => void; now: Date; target: string | null;
}) {
  const t = lookTheme(look);
  const status = now.toLocaleTimeString('en-GB', { hour: '2-digit', minute: '2-digit' });
  const wall = useWallpaperUri(look);
  return (
    <div className="frame">
      <div className={'screen' + (look.icons ? '' : ' noIcons')} style={wall ? { backgroundImage: cssUrl(wall) } : undefined}>
        <div className="status">{status}<svg viewBox="0 0 48 12" width="16%" fill="currentColor" aria-hidden="true"><path d="M0 11 10 1v10ZM13 3Q20-1 27 3L20 11ZM31 2h14v9H31Zm15 3h2v4h-2z" /></svg></div>
        {look.wallpaper && <button className="wallHit" aria-label="Select the wallpaper" aria-pressed={sel === 'wallpaper'} onClick={() => onSelect('wallpaper')} />}
        <div className="stack" style={look.wallpaper && 'preset' in look.wallpaper && WALL_CONTENT_TOP[look.wallpaper.preset] ? { top: WALL_CONTENT_TOP[look.wallpaper.preset] + '%' } : undefined}>
          {look.widgets.map((w, i) => (
            <button key={i} className="pw" aria-pressed={sel === i} style={{ width: widgetWidth(w) + '%' }}
              aria-label={'Select ' + widgetInfo(w).title} onClick={() => onSelect(i)}>
              <WidgetFace w={w} look={look} now={now} />
            </button>
          ))}
        </div>
        {look.icons && (
          <div className="apps">
            {DOCK.map(id => (
              <button key={id} aria-pressed={sel === 'icons' && target === id} onClick={() => onSelect('icons', id)} aria-label={'Edit ' + iconLabel(id) + ' icon'}>
                <img alt="" src={iconUri(t, id, PREVIEW)} />
              </button>
            ))}
          </div>
        )}
        <div className="bar" />
      </div>
    </div>
  );
}

function PieceThumb({ look, sel }: { look: AlloyLook; sel: Sel }) {
  if (sel === 'wallpaper') return <WallThumb look={look} />;
  if (sel === 'icons') {
    const t = lookTheme(look);
    return <span className="th icons">{DOCK.slice(0, 4).map(id => <img key={id} alt="" src={iconUri(t, id, PREVIEW)} />)}</span>;
  }
  const w = look.widgets[sel];
  if ('preset' in w) return <span className="th"><img alt="" src={presetThumb(w.preset)} /></span>;
  if ('w' in w) return <EditedThumb w={w} />;
  return <span className="th tw" style={{ background: iconPalettes[w.palette ?? look.palette][0] }}>{'clock' in w ? '9:41' : '▶'}</span>;
}

function WallThumb({ look }: { look: AlloyLook }) {
  const wall = useWallpaperUri(look);
  return <span className="th" style={wall ? { backgroundImage: cssUrl(wall) } : undefined} />;
}

function EditedThumb({ w }: { w: LookWidget }) {
  const doc = useWidgetDoc(w);
  const src = doc ? docImage(doc) : '';
  return src ? <span className="th"><img alt="" src={src} /></span> : <span className="th edited">{'</>'}</span>;
}

/** A piece's name and kind; an edited widget's name comes from its document once it has loaded. */
function PieceText({ look, sel }: { look: AlloyLook; sel: Sel }) {
  const w = typeof sel === 'number' ? look.widgets[sel] : sel === 'wallpaper' ? look.wallpaper : undefined;
  const doc = useWidgetDoc(w && 'w' in w ? { w: w.w } : undefined);
  const info = pieceInfo(look, sel, doc);
  return <span className="tx"><b>{info.title}</b><small>{info.sub}</small></span>;
}

// ---------- small controls ----------

function Tones({ value, onPick, label = 'Palettes' }: { value: IconPalette | undefined; onPick: (p: IconPalette) => void; label?: string }) {
  return (
    <div className="tones" role="group" aria-label={label}>
      {PALETTES.map(p => (
        <button key={p} className="tone" title={p} aria-label={p} aria-pressed={value === p} onClick={() => onPick(p)}>
          {iconPalettes[p].slice(0, 4).map((c, i) => <i key={i} style={{ background: c }} />)}
        </button>
      ))}
    </div>
  );
}

function Slider({ label, value, min, max, suffix = '', disabled, onChange }: {
  label: string; value: number; min: number; max: number; suffix?: string; disabled?: boolean; onChange: (v: number) => void;
}) {
  return (
    <label className="slider">
      {label}<output>{disabled ? '—' : value + suffix}</output>
      <input type="range" min={min} max={max} value={value} disabled={disabled} onChange={e => onChange(Number(e.target.value))} />
    </label>
  );
}

function Segments<T extends string | number>({ label, items, value, onPick }: { label: string; items: [T, string][]; value: T; onPick: (v: T) => void }) {
  return (
    <div className="tabs" role="group" aria-label={label}>
      {items.map(([v, name]) => <button key={String(v)} aria-pressed={v === value} onClick={() => onPick(v)}>{name}</button>)}
    </div>
  );
}

function Opt({ on, label, onClick, children }: { on: boolean; label: string; onClick: () => void; children: React.ReactNode }) {
  return <button className="opt" aria-pressed={on} onClick={onClick}><div>{children}</div>{label}</button>;
}

/** Palette for one piece: its own, or the look's (undefined). */
function PaletteGroup({ own, look, onPick, parent = 'the look’s' }: { own?: IconPalette; look: IconPalette; onPick: (p?: IconPalette) => void; parent?: string }) {
  return (
    <div className="group">
      <div className="row between"><h3>Palette</h3><small>{own ?? look}</small></div>
      <Tones value={own ?? look} onPick={onPick} />
      {own
        ? <button className="text" onClick={() => onPick()}>Use {parent} palette again</button>
        : <small className="follow">✓ Following {parent} palette. Pick one to change only this piece.</small>}
    </div>
  );
}

function Modal({ title, onClose, children, wide }: { title: string; onClose: () => void; children: React.ReactNode; wide?: boolean }) {
  const ref = useRef<HTMLDialogElement>(null);
  useEffect(() => { ref.current?.showModal?.(); }, []);
  return (
    <dialog ref={ref} className={'lmDialog' + (wide ? ' wide' : '')} aria-label={title} onClose={onClose}
      onClick={e => e.target === ref.current && ref.current?.close()}>
      <div className="row between dHead"><h2>{title}</h2><button className="x" aria-label="Close" onClick={() => ref.current?.close()}>✕</button></div>
      {children}
    </dialog>
  );
}

/** Widget globals as plain controls; changing one makes the widget an edited one. */
function GlobalField({ g, onChange }: { g: any; onChange: (v: string) => void }) {
  const type = String(g.type || 'text').toLowerCase();
  const value = String(g.value ?? '');
  const label = String(g.label || g.name);
  if (type === 'switch' || type === 'bool' || type === 'boolean') {
    const on = value === '1' || value.toLowerCase() === 'true';
    return (
      <label className="grow">{label}
        <button className="switch" role="switch" aria-checked={on} aria-label={label} onClick={() => onChange(on ? '0' : '1')}><i /></button>
      </label>
    );
  }
  if (type === 'color') {
    return <label className="grow">{label}<input type="color" value={/^#[0-9a-f]{6}$/i.test(value) ? value : '#000000'} onChange={e => onChange(e.target.value)} /></label>;
  }
  if (Array.isArray(g.options) && g.options.length) {
    return (
      <label className="grow">{label}
        <select value={value} onChange={e => onChange(e.target.value)}>
          {g.options.map((o: any) => { const v = typeof o === 'object' ? String(o.value) : String(o); return <option key={v} value={v}>{typeof o === 'object' ? String(o.label ?? o.value) : v}</option>; })}
        </select>
      </label>
    );
  }
  if (type === 'number' || type === 'range' || type === 'slider') {
    return <label className="grow">{label}<input type="number" min={g.min} max={g.max} step={g.step} value={value} onChange={e => onChange(e.target.value)} /></label>;
  }
  return <label className="grow">{label}<input type="text" value={value} onChange={e => onChange(e.target.value)} /></label>;
}

// ---------- Look mode ----------

export interface LookModeProps {
  look: AlloyLook;
  setLook: (f: (l: AlloyLook) => AlloyLook) => void;
  sel: Sel | null;
  setSel: (s: Sel | null) => void;
  onLoad: (look: AlloyLook) => void;
  /** Opens a pasted look or widget link; false when it isn't one. */
  onOpenLink: (text: string) => boolean;
  onEditCode: (i: number) => void;
  onNewCode: () => void;
  onSendPiece: (sel: Sel) => void;
  looksOpen: boolean;
  setLooksOpen: (open: boolean) => void;
  toast: (msg: string) => void;
}

export function LookMode({ look, setLook, sel, setSel, onLoad, onOpenLink, onEditCode, onNewCode, onSendPiece, looksOpen, setLooksOpen, toast }: LookModeProps) {
  const now = useNow();
  const [library, setLibrary] = useState<null | 'all' | 'wallpaper' | 'widget'>(null);
  const [target, setTarget] = useState<string | null>(null);
  const [glyphs, setGlyphs] = useState<Glyphs | null>(null);
  const [glyphError, setGlyphError] = useState(false);
  const [query, setQuery] = useState('');
  const [page, setPage] = useState(0);
  const [ratio, setRatio] = useState(19.5);
  const [busy, setBusy] = useState('');
  const [drag, setDrag] = useState<number | null>(null);
  const [saved, setSaved] = useState<AlloyLook[]>(() => readSaved(storage()));
  const lookRef = useRef(look);
  lookRef.current = look;
  const globalDocRef = useRef<{ widget: LookWidget; doc: WidgetDoc } | null>(null);
  const globalSeqRef = useRef(0);
  const selWidget = typeof sel === 'number' ? look.widgets[sel] : undefined;
  const selDoc = useWidgetDoc(selWidget);
  const t = lookTheme(look);

  useEffect(() => {
    if (!library) setLibQuery('');
  }, [library]);

  // The full icon library is only needed once someone edits icons.
  useEffect(() => {
    if (sel !== 'icons' || glyphs) return;
    let live = true;
    setGlyphError(false);
    fetch('/icons/glyphs.json')
      .then(r => (r.ok ? r.json() : Promise.reject(r.status)))
      .then(data => { if (live) setGlyphs(data); }, () => { if (live) setGlyphError(true); });
    return () => { live = false; };
  }, [sel, glyphs]);
  const lib = glyphs ?? PREVIEW;
  const ids = useMemo(() => (glyphs ? [...new Set([...FEATURED.filter(id => glyphs[id]), ...Object.keys(glyphs).sort()])] : DOCK), [glyphs]);
  const results = useMemo(() => searchIcons(ids, query), [ids, query]);

  const select = (s: Sel | null, icon?: string) => { setSel(s); setTarget(icon ?? null); };
  const tryAdd = (w: LookWidget) => {
    const cur = lookRef.current;
    const why = whyNotAdd(cur, w);
    if (why) { toast(why); return false; }
    const next = addWidget(cur, w);
    lookRef.current = next;
    setLook(() => next);
    select(next.widgets.length - 1);
    return true;
  };
  const remove = (s: Sel) => {
    const cur = lookRef.current;
    const next = s === 'wallpaper' || s === 'icons' ? setPiece(cur, s, undefined) : removeWidget(cur, s);
    lookRef.current = next;
    setLook(() => next);
    select(selAfterRemove(next, s));
  };
  const move = (i: number, to: number) => {
    const cur = lookRef.current;
    if (to < 0 || to >= cur.widgets.length) return;
    const next = moveWidget(cur, i, to);
    lookRef.current = next;
    setLook(() => next);
    select(to);
  };
  const patchWidget = <W extends LookWidget>(i: number, patch: Partial<W>) =>
    setLook(l => {
      const cur = l.widgets[i];
      return cur ? replaceWidget(l, i, { ...cur, ...patch } as LookWidget) : l;
    });
  const patchStill = (patch: Partial<StillWallpaper>) =>
    setLook(l => (l.wallpaper && 'scene' in l.wallpaper ? setPiece(l, 'wallpaper', { ...l.wallpaper, ...patch }) : l));
  const setIcons = (f: (i: NonNullable<AlloyLook['icons']>) => NonNullable<AlloyLook['icons']>) => setLook(l => setPiece(l, 'icons', f(l.icons ?? DEFAULT_ICONS)));
  const setGlobal = async (i: number, doc: WidgetDoc, name: string, value: string) => {
    const curWidget = lookRef.current.widgets[i];
    if (!curWidget) return;
    const baseDoc = globalDocRef.current && globalDocRef.current.widget === curWidget ? globalDocRef.current.doc : doc;
    const next = structuredClone(baseDoc);
    const g = (next.globals ?? []).find((x: any) => x.name === name);
    if (!g) return;
    g.value = value;
    globalDocRef.current = { widget: curWidget, doc: next };
    const seq = ++globalSeqRef.current;
    const w = await docToLookWidget(next);
    if (seq !== globalSeqRef.current) return;
    if (lookRef.current.widgets[i] !== curWidget) return;
    globalDocRef.current = { widget: w, doc: next };
    setLook(l => (l.widgets[i] === curWidget ? replaceWidget(l, i, w) : l));
  };

  const persistSaved = (list: AlloyLook[]) => {
    try {
      const store = storage();
      if (!store) throw Error('no storage');
      store.setItem(SAVE_KEY, JSON.stringify(list));
      setSaved(list);
      return true;
    } catch { return false; }
  };
  const save = () => {
    if (persistSaved(addSaved(saved, look))) toast('Saved “' + look.name + '” in this browser.');
    else toast('Couldn’t save. Browser storage is full or blocked; copy the link instead.');
  };

  async function exportPack() {
    if (!glyphs) return;
    const enc = new TextEncoder();
    const files: { name: string; data: Uint8Array }[] = [];
    const all = Object.keys(glyphs);
    for (let i = 0; i < all.length; i++) {
      const svg = safeIcon(t, all[i], glyphs[all[i]]);
      if (svg) files.push({ name: 'icons/' + all[i] + '.svg', data: enc.encode(svg) });
      if (i % 300 === 0) { setBusy(`Rendering ${i} of ${all.length}…`); await new Promise(r => setTimeout(r)); }
    }
    const license = await fetch('/icons/LICENSE').then(r => (r.ok ? r.text() : ''), () => '');
    if (!license) { setBusy(''); toast('Unable to include the icon license. Please retry.'); return; }
    files.push({ name: 'LICENSE-Lawnicons.txt', data: enc.encode(license) });
    files.push({ name: 'SOURCE.txt', data: enc.encode('Lawnicons by Lawnchair contributors, Apache 2.0. Recolored and styled by Alloy. https://github.com/LawnchairLauncher/lawnicons') });
    files.push({ name: 'look.json', data: enc.encode(JSON.stringify(look, null, 1)) });
    try { download(fileName(look.name) + '-icons.zip', new Blob([zip(files) as BlobPart], { type: 'application/zip' })); }
    catch { toast('Pack export failed. Try downloading single icons instead.'); }
    setBusy('');
  }

  const stillSvg = (s: StillWallpaper) =>
    renderWallpaper({ scene: scenes[s.scene], palette: s.palette ?? look.palette, seed: s.seed, horizon: s.horizon / 100, ratio: ratio / 9 });
  async function exportPng(s: StillWallpaper) {
    try {
      const img = new Image();
      img.src = uri(stillSvg(s));
      await img.decode();
      if (!img.naturalWidth || !img.naturalHeight) throw new Error('empty image');
      const scale = 1440 / img.naturalWidth;
      const canvas = document.createElement('canvas');
      canvas.width = 1440; canvas.height = Math.round(img.naturalHeight * scale);
      canvas.getContext('2d')!.drawImage(img, 0, 0, canvas.width, canvas.height);
      const blob = await new Promise<Blob | null>(r => canvas.toBlob(r, 'image/png'));
      if (!blob) throw new Error('no blob');
      download(fileName(look.name) + '-wallpaper.png', blob);
    } catch { toast('PNG export failed. Download the SVG instead.'); }
  }

  // ---------- left: pieces ----------
  const order: Sel[] = [...(look.wallpaper ? ['wallpaper' as const] : []), ...look.widgets.map((_, i) => i), ...(look.icons ? ['icons' as const] : [])];
  const pieces = (
    <aside className="pieces" aria-label="Pieces">
      <div className="spec">Pieces</div>
      {order.length ? (
        <div className="plist">
          {order.map(s => {
            const i = typeof s === 'number' ? s : -1;
            return (
              <div key={String(s)} className="prow" aria-current={sel === s} draggable={i >= 0}
                onDragStart={() => setDrag(i)} onDragEnd={() => setDrag(null)}
                onDragOver={e => { if (drag !== null && i >= 0) e.preventDefault(); }}
                onDrop={() => { if (drag !== null && i >= 0) move(drag, i); setDrag(null); }}>
                <button className="ppick" onClick={() => select(s)}>
                  <PieceThumb look={look} sel={s} />
                  <PieceText look={look} sel={s} />
                </button>
                {i >= 0 && sel === s && (
                  <span className="moves">
                    <button aria-label="Move up" title="Move up" disabled={i === 0} onClick={() => move(i, i - 1)}>↑</button>
                    <button aria-label="Move down" title="Move down" disabled={i === look.widgets.length - 1} onClick={() => move(i, i + 1)}>↓</button>
                  </span>
                )}
              </div>
            );
          })}
        </div>
      ) : <p className="hint">This look is empty. Add a wallpaper, widgets or icons.</p>}
      <div className="adds">
        <button className="btn sm" onClick={() => setLibrary('all')}>+ Add from library</button>
        <button className="btn sm" onClick={onNewCode}>+ New widget in code</button>
      </div>
      <div className="spec gap">Look</div>
      <div className="lookPal">
        <div className="row between"><span>Palette</span><small>{look.palette}</small></div>
        <Tones value={look.palette} label="Look palette" onPick={p => setLook(l => ({ ...l, palette: p }))} />
        <small className="follow">Recolors the still wallpaper, icons and theme clock and player. Built-in widgets keep their own colors.</small>
      </div>
    </aside>
  );

  // ---------- right: options ----------
  function Options() {
    if (sel === null) return <div className="opts"><p className="hint">Pick a piece on the left or on the phone to change it.</p></div>;
    const info = pieceInfo(look, sel, selDoc);
    let body: React.ReactNode = null;
    let footer: React.ReactNode = null;
    const removeBtn = <button className="btn quiet" onClick={() => remove(sel)}>Remove from look</button>;
    const sendBtn = <button className="btn" onClick={() => onSendPiece(sel)}>Send just this</button>;

    if (sel === 'wallpaper') {
      const w = look.wallpaper!;
      if (!('scene' in w)) {
        body = <>
          {'preset' in w && <p className="desc">{PRESET_BY_ID.get(w.preset)?.desc}</p>}
          <div className="note">{'image' in w ? 'Pictures keep their own colors. The app downloads this one when the look is set up.' : 'Live wallpapers keep their own colors.'}</div>
          <div className="row wrap gapTop">
            <button className="btn sm" onClick={() => setLook(l => setPiece(l, 'wallpaper', DEFAULT_STILL))}>Use a still wallpaper</button>
            <button className="btn sm" onClick={() => setLibrary('wallpaper')}>Other live wallpapers</button>
          </div>
        </>;
      } else {
        body = <>
          <div className="group"><h3>Design</h3>
            <div className="row">{scenes.map((name, i) => (
              <Opt key={name} on={w.scene === i} label={name} onClick={() => patchStill({ scene: i })}>
                <span className="fill" style={{ backgroundImage: cssUrl(stillUri({ ...w, scene: i }, w.palette ?? look.palette)) }} />
              </Opt>
            ))}</div>
            <button className="text" onClick={() => setLibrary('wallpaper')}>Use a live wallpaper</button>
          </div>
          <PaletteGroup own={w.palette} look={look.palette} onPick={p => setLook(l => setPiece(l, 'wallpaper', withPalette(l.wallpaper as StillWallpaper, p)))} />
          <div className="group">
            <Slider label="Horizon" value={w.horizon} min={38} max={66} suffix="%" onChange={v => patchStill({ horizon: v })} />
            <div className="row between">
              <label className="field inline">Seed
                <input type="number" min={0} max={999999} value={w.seed}
                  onChange={e => patchStill({ seed: Math.min(999999, Math.max(0, Math.floor(e.target.valueAsNumber || 0))) })} />
              </label>
              <button className="btn sm" onClick={() => patchStill({ seed: Math.floor(Math.random() * 1000000) })}>Shuffle</button>
            </div>
            <label className="field gapTop">Download size
              <select value={ratio} onChange={e => setRatio(Number(e.target.value))}>
                {[19.5, 20, 18, 16].map(r => <option key={r} value={r}>{r}∶9 · 1440 × {r * 160}</option>)}
              </select>
            </label>
            <div className="row wrap gapTop">
              <button className="btn sm" onClick={() => exportPng(w)}>Download PNG</button>
              <button className="btn sm" onClick={() => download(fileName(look.name) + '-wallpaper.svg', uri(stillSvg(w)))}>Download SVG</button>
            </div>
          </div>
        </>;
      }
      footer = <>{sendBtn}{removeBtn}</>;
    } else if (sel === 'icons') {
      const icons = look.icons!;
      const icon = target;
      const o = icon ? icons.overrides[icon] : undefined;
      const blocked = !!icon && !o && Object.keys(icons.overrides).length >= MAX_OVERRIDES;
      const field = <K extends 'finish' | 'radius' | 'weight'>(k: K, v: NonNullable<AlloyTheme['overrides'][string][K]>) =>
        setIcons(i => (icon ? setOverride(i, icon, k, v) : { ...i, [k]: v }));
      const finish = o?.finish ?? icons.finish;
      const custom = Object.keys(icons.overrides).length;
      const sample = icon ?? DOCK[0];
      const pages = Math.max(1, Math.ceil(results.length / PAGE));
      const own = icon ? o?.palette : icons.palette;
      const manual = icon ? o?.color : undefined;
      const appMode = icons.appColors && (!icon || !own);
      const pickPalette = (p?: IconPalette) => setIcons(i => {
        if (icon) return setOverride(setOverride(i, icon, 'color', undefined), icon, 'palette', p);
        return { ...withPalette(i, p), appColors: false };
      });
      let styles = <>
        {icon && blocked && <p className="hint">You’ve customized {MAX_OVERRIDES} icons, the most a look can hold. Reset one to change this icon on its own.</p>}
        <div className="group">
          <h3>Finish</h3>
          <div className="finishes">{FINISHES.map(f => (
            <Opt key={f} on={finish === f} label={cap(f)} onClick={() => field('finish', f)}>
              {lib[sample] ? <img alt="" src={iconUri(icon ? setOverride(t, sample, 'finish', f) : { ...t, finish: f }, sample, lib)} /> : <span className="ghost" />}
            </Opt>
          ))}</div>
          <Slider label="Corner radius" value={o?.radius ?? icons.radius} min={0} max={50} disabled={finish === 'sticker'} onChange={v => field('radius', v)} />
          <Slider label="Stroke weight" value={o?.weight ?? icons.weight} min={10} max={30} onChange={v => field('weight', v)} />
          {!icon && !icons.appColors && <Slider label="Color variation" value={icons.variation} min={0} max={100} suffix="%" onChange={v => setIcons(i => ({ ...i, variation: v }))} />}
        </div>
        <div className="group">
          {!icon && <Segments label="Icon colors" items={[[0, 'Palette'], [1, 'App defaults']]} value={icons.appColors ? 1 : 0} onPick={v => setIcons(i => ({ ...i, appColors: v === 1 }))} />}
          {icon && <div className="row between">
            <button className="text" onClick={() => setIcons(i => setOverride(setOverride(i, icon, 'palette', undefined), icon, 'color', defaultAppColor(icon)))}>
              <span className="appSwatch" style={{ backgroundColor: defaultAppColor(icon) }} /> App default
            </button>
            <label className="row">Custom <input type="color" value={iconThemeFor(t, icon).accent}
              onChange={e => { const c = e.target.value; setIcons(i => setOverride(setOverride(i, icon, 'palette', undefined), icon, 'color', c)); }} /></label>
          </div>}
          {appMode && !icon ? <small className="follow">Each app uses its own color unless you customize it.</small> : <>
            <div className="row between gapTop"><h3>Palette</h3><small>{manual ?? (appMode ? 'App default' : own ?? (icon ? icons.palette : undefined) ?? look.palette)}</small></div>
            <Tones value={manual || appMode ? undefined : own ?? (icon ? icons.palette : undefined) ?? look.palette} onPick={pickPalette} />
            {own || manual
              ? <button className="text" onClick={() => setIcons(i => (icon ? setOverride(setOverride(i, icon, 'color', undefined), icon, 'palette', undefined) : withPalette(i, undefined)))}>Use {icon ? 'the icon style’s' : 'the look’s'} colors again</button>
              : <small className="follow">✓ Following {icon ? 'the icon style’s' : 'the look’s'} colors.</small>}
          </>}
        </div>
      </>;
      if (blocked) styles = <fieldset disabled className="plain">{styles}</fieldset>;
      body = <>
        {icon && <button className="text back" onClick={() => setTarget(null)}>← All icons</button>}
        {styles}
        <div className="group">
          <h3>{icon ? 'This icon' : 'Customize one icon'}</h3>
          {!icon && <>
            <label className="search"><span className="vh">Search icons</span>
              <input type="search" placeholder={glyphs ? `Search ${ids.length.toLocaleString()} icons` : 'Loading icons…'} value={query}
                onChange={e => { setQuery(e.target.value); setPage(0); }} />
            </label>
            {glyphError && <p className="hint">Icons couldn’t load. Check your connection and reload.</p>}
            <div className="iconGrid">
              {results.slice(page * PAGE, page * PAGE + PAGE).map(id => {
                const src = iconUri(t, id, lib);
                return (
                  <button key={id} className="appItem" onClick={() => setTarget(id)} title={iconLabel(id)}>
                    {src ? <img alt="" src={src} loading="lazy" /> : <span className="ghost" />}
                    <span>{iconLabel(id)}</span>{icons.overrides[id] && <i className="dot" aria-label="customized" />}
                  </button>
                );
              })}
            </div>
            {glyphs && !results.length && <p className="hint">No icons match “{query}”.</p>}
            {results.length > PAGE && (
              <div className="row between pager">
                <button className="btn sm" disabled={page === 0} onClick={() => setPage(page - 1)}>Previous</button>
                <small>{page + 1} / {pages}</small>
                <button className="btn sm" disabled={page + 1 >= pages} onClick={() => setPage(page + 1)}>Next</button>
              </div>
            )}
          </>}
          <div className="row wrap gapTop">
            {icon
              ? <>
                <button className="btn sm" disabled={!lib[icon]} onClick={() => {
                  const svg = lib[icon] ? safeIcon(t, icon, lib[icon]) : '';
                  if (svg) download(icon + '.svg', uri(svg));
                  else toast('Couldn’t export this icon.');
                }}>Download SVG</button>
                {o && <button className="btn sm" onClick={() => setIcons(i => { const overrides = { ...i.overrides }; delete overrides[icon]; return { ...i, overrides }; })}>Reset this icon</button>}
              </>
              : <button className="btn sm" disabled={!glyphs || !!busy} onClick={exportPack}>{busy || `Download pack (${ids.length.toLocaleString()} SVGs, ZIP)`}</button>}
            {!icon && custom > 0 && <button className="btn sm" onClick={() => setIcons(i => ({ ...i, overrides: {} }))}>Clear {custom} custom icon{custom > 1 ? 's' : ''}</button>}
          </div>
        </div>
      </>;
      footer = <>{sendBtn}{removeBtn}</>;
    } else {
      const i = sel;
      const w = look.widgets[i];
      if ('clock' in w) {
        const accent = iconPalettes[w.palette ?? look.palette][2] ?? iconPalettes[w.palette ?? look.palette][0];
        body = <>
          <div className="group"><h3>Style</h3>
            <div className="row">{CLOCKS.map((name, c) => (
              <Opt key={name} on={w.clock === c} label={name} onClick={() => patchWidget<ClockWidget>(i, { clock: c })}>
                <span className={'clockChip c' + c} style={c === 1 ? undefined : { background: `linear-gradient(145deg, ${accent}88, #ffefdf)` }}>9:41</span>
              </Opt>
            ))}</div>
            <Segments label="Hours" items={[[0, '24 hour'], [1, '12 hour']]} value={w.hours} onPick={v => patchWidget<ClockWidget>(i, { hours: v })} />
            <Segments label="Weather" items={[[0, 'Weather on'], [1, 'Weather off']]} value={w.weather} onPick={v => patchWidget<ClockWidget>(i, { weather: v })} />
            <Slider label="Card background" value={w.opacity} min={50} max={100} suffix="%" onChange={v => patchWidget<ClockWidget>(i, { opacity: v })} />
          </div>
          <PaletteGroup own={w.palette} look={look.palette} onPick={p => setLook(l => replaceWidget(l, i, withPalette(l.widgets[i] as ClockWidget, p)))} />
        </>;
      } else if ('player' in w) {
        body = <>
          <div className="group"><h3>Style</h3>
            <Segments label="Player" items={[[0, 'Artwork'], [1, 'Minimal']]} value={w.player} onPick={v => patchWidget<PlayerWidget>(i, { player: v })} />
            <Slider label="Background" value={w.opacity} min={50} max={100} suffix="%" onChange={v => patchWidget<PlayerWidget>(i, { opacity: v })} />
          </div>
          <PaletteGroup own={w.palette} look={look.palette} onPick={p => setLook(l => replaceWidget(l, i, withPalette(l.widgets[i] as PlayerWidget, p)))} />
        </>;
      } else {
        const preset = 'preset' in w ? PRESET_BY_ID.get(w.preset) : undefined;
        const globals: any[] = selDoc?.globals ?? [];
        body = <>
          {preset?.desc && <p className="desc">{preset.desc}</p>}
          <h3 className="gapTop">Colors</h3>
          <div className="note">Built-in widgets keep their own colors{globals.some(g => String(g.type).toLowerCase() === 'color') ? '. Change them under Options.' : '.'}</div>
          <h3 className="gapTop">Options</h3>
          {selDoc === undefined ? <small>Loading…</small>
            : selDoc === null ? <p className="hint">This widget can’t be read here.</p>
            : globals.length
              ? <div className="card">{globals.map(g => <GlobalField key={g.name} g={g} onChange={v => setGlobal(i, selDoc, g.name, v)} />)}</div>
              : <small>This widget has no options. Edit its code to change it.</small>}
          {globals.length > 0 && <small className="follow">These come from the widget’s globals, the same ones the phone shows. Changing one sends the widget with its document.</small>}
        </>;
        footer = <>
          <button className="btn" disabled={!selDoc} onClick={() => onEditCode(i)}>Edit code</button>
          {sendBtn}
        </>;
      }
      footer = <>{footer}{removeBtn}</>;
    }
    return (
      <div className="opts">
        <div className="spec">{info.spec}</div>
        <h2 className="ptitle">{sel === 'icons' && target ? iconLabel(target) : info.title}</h2>
        <small className="meta">{sel === 'icons' && target ? 'One icon · ' + info.title : info.sub} · in {look.name}</small>
        {body}
        <div className="foot">{footer}</div>
      </div>
    );
  }

  // ---------- dialogs ----------
  const [libQuery, setLibQuery] = useState('');
  const q = libQuery.trim().toLowerCase();
  const match = (p: JsxPreset) => !q || p.name.toLowerCase().includes(q) || (p.desc || '').toLowerCase().includes(q);
  const addPreset = async (p: JsxPreset) => {
    const w = await presetToLookWidget(p);
    if (!w) { toast('Couldn’t add ' + p.name + '.'); return; }
    if (isWallpaperPreset(p)) {
      if ('clock' in w || 'player' in w) return;
      setLook(l => setPiece(l, 'wallpaper', w));
      select('wallpaper');
    } else if (!tryAdd(w)) return;
    setLibrary(null);
  };
  const libraryDialog = library && (
    <Modal title={library === 'wallpaper' ? 'Choose a wallpaper' : 'Add to the look'} wide onClose={() => { setLibrary(null); setLibQuery(''); }}>
      <input className="libSearch" type="search" placeholder="Search widgets and wallpapers" value={libQuery} onChange={e => setLibQuery(e.target.value)} autoFocus />
      <div className="libScroll">
        {library !== 'widget' && <>
          <div className="spec">Wallpapers</div>
          <div className="libGrid">
            {scenes.map((name, i) => (!q || name.toLowerCase().includes(q) || 'still'.includes(q)) && (
              <button key={name} className="libCard" onClick={() => {
                setLook(l => setPiece(l, 'wallpaper', l.wallpaper && 'scene' in l.wallpaper ? { ...l.wallpaper, scene: i } : { ...DEFAULT_STILL, scene: i }));
                select('wallpaper'); setLibrary(null);
              }}>
                <span className="lth tall" style={{ backgroundImage: cssUrl(stillUri({ ...DEFAULT_STILL, scene: i }, look.palette)) }} />
                <b>{name}</b><small>Still · follows the palette</small>
              </button>
            ))}
            {WALLPAPER_PRESETS.filter(match).map(p => (
              <button key={p.id} className="libCard" onClick={() => addPreset(p)}>
                <span className="lth tall" style={{ backgroundImage: cssUrl(presetThumb(p.id)) }} />
                <b>{p.name}</b><small>Live wallpaper</small>
              </button>
            ))}
          </div>
        </>}
        {library !== 'wallpaper' && <>
          <div className="spec gap">Widgets</div>
          <div className="libGrid">
            {(!q || 'theme clock'.includes(q)) && (
              <button className="libCard" onClick={() => tryAdd(DEFAULT_CLOCK) && setLibrary(null)}>
                <span className="lth tw"><span>9:41</span></span><b>Theme clock</b><small>4×2 · follows the palette</small>
              </button>
            )}
            {(!q || 'music player'.includes(q)) && (
              <button className="libCard" onClick={() => tryAdd(DEFAULT_PLAYER) && setLibrary(null)}>
                <span className="lth tw"><span>▶ Slow tide</span></span><b>Music player</b><small>4×1 · follows the palette</small>
              </button>
            )}
            {WIDGET_PRESETS.filter(match).map(p => (
              <button key={p.id} className="libCard" onClick={() => addPreset(p)}>
                <span className="lth"><img alt="" src={presetThumb(p.id)} loading="lazy" /></span>
                <b>{p.name}</b><small>{docSize(p)}</small>
              </button>
            ))}
          </div>
          {library === 'all' && !look.icons && (!q || 'icons'.includes(q)) && <>
            <div className="spec gap">Icons</div>
            <div className="libGrid">
              <button className="libCard" onClick={() => { setLook(l => setPiece(l, 'icons', { ...DEFAULT_ICONS })); select('icons'); setLibrary(null); }}>
                <span className="lth icons">{DOCK.slice(0, 4).map(id => <img key={id} alt="" src={iconUri(lookTheme({ ...look, icons: DEFAULT_ICONS }), id, PREVIEW)} />)}</span>
                <b>Icon style</b><small>11,460 icons in one style</small>
              </button>
            </div>
          </>}
        </>}
      </div>
    </Modal>
  );

  const card = (l: AlloyLook, key: string, onPick: () => void, extra?: React.ReactNode) => {
    const wall = wallpaperUri(l);
    const meta = [l.wallpaper ? wallpaperKind(l.wallpaper) : '', l.widgets.length ? `${l.widgets.length} widget${l.widgets.length > 1 ? 's' : ''}` : '', l.icons ? 'icons' : '']
      .filter(Boolean).join(' · ') || 'Empty';
    return (
      <div className="lookCardWrap" key={key}>
        <button className="lookCard" onClick={onPick}>
          <span className="lth tall" style={wall ? { backgroundImage: cssUrl(wall) } : undefined} />
          <b>{l.name}</b>
          <span className="dots">{iconPalettes[l.palette].slice(0, 4).map((c, i) => <i key={i} style={{ background: c }} />)}</span>
          <small>{meta}</small>
        </button>
        {extra}
      </div>
    );
  };
  const [paste, setPaste] = useState('');
  const looksDialog = looksOpen && (
    <Modal title="Start from a look" wide onClose={() => setLooksOpen(false)}>
      <div className="libScroll">
        <div className="libGrid looks">
          {BUILTIN_LOOKS.map(b => card(b.look, b.id, () => { onLoad(structuredClone(b.look)); setLooksOpen(false); }))}
          {card({ v: 2, name: 'Blank', palette: look.palette, widgets: [] }, 'blank', () => { onLoad({ v: 2, name: 'Untitled', palette: look.palette, widgets: [] }); setLooksOpen(false); })}
        </div>
        <div className="row between gap"><div className="spec">Saved in this browser</div><button className="btn sm" onClick={save}>Save “{look.name}”</button></div>
        {saved.length
          ? <div className="libGrid looks">{saved.map(l => card(l, 'm' + l.name, () => { onLoad(l); setLooksOpen(false); },
            <button className="rm" aria-label={'Delete ' + l.name} onClick={() => {
              const next = saved.filter(x => x.name !== l.name);
              if (!persistSaved(next)) {
                setSaved(next);
                toast('Couldn’t update browser storage.');
              }
            }}>Delete</button>))}</div>
          : <small>Save a look to reopen it here later.</small>}
        <div className="spec gap">Open a link</div>
        <form className="row" onSubmit={e => { e.preventDefault(); if (onOpenLink(paste.trim())) setLooksOpen(false); }}>
          <input className="libSearch" placeholder="Paste a look link (…#theme=…) or a widget link (…#w=…)" value={paste} onChange={e => setPaste(e.target.value)} />
          <button className="btn sm" disabled={!paste.trim()}>Open</button>
        </form>
      </div>
    </Modal>
  );

  return (
    <div className="ls">
      {pieces}
      <section className="stage" aria-label="Preview">
        <Phone look={look} sel={sel} now={now} target={target} onSelect={(s, icon) => select(s, icon)} />
        <small className="sample">The phone shows your pieces in order, not where they’ll sit. You place widgets in your launcher.</small>
      </section>
      <section className="settings" aria-label="Options">{Options()}</section>
      {libraryDialog}
      {looksDialog}
    </div>
  );
}

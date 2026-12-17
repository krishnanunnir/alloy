import React, { useEffect, useMemo, useRef, useState } from 'react';
import { createRoot } from 'react-dom/client';
import qrcode from 'qrcode-generator';
import { defaultAppColor, iconPalettes, type IconPalette } from '../engine/icon-palettes.ts';
import type { IconTheme, VectorGlyph } from '../engine/icons.ts';
import { iconThemeFor, normalizeTheme, parseThemeLink, starterThemes, themedIcon, themeLink, type AlloyTheme, type ThemePart } from '../engine/theme.ts';
import { renderWallpaper, scenes } from '../engine/wallpapers.ts';
import {
  activePalette, addSaved, iconLabel, MAX_OVERRIDES, readSaved, resetPart, SAVE_KEY, searchIcons, setOverride, withPalette, zip, type Part,
} from './lib.ts';
import previewGlyphs from './preview-glyphs.json';
import './themes.css';

type Mode = 'Theme' | 'Wallpaper' | 'Widgets' | 'Icons';
type Glyphs = Record<string, VectorGlyph>;
const MODES: Mode[] = ['Theme', 'Wallpaper', 'Widgets', 'Icons'];
const PALETTES = Object.keys(iconPalettes) as IconPalette[];
const FINISHES: IconTheme['style'][] = ['porcelain', 'pals', 'glaze', 'press', 'ink', 'sticker', 'solid'];
const WIDGETS = ['Almanac', 'Day card', 'Bold'];
// Bundle the eight preview icons so the phone is ready while the library downloads.
const DOCK = Object.keys(previewGlyphs);
const FEATURED = [...DOCK, 'discord', 'whatsapp', 'youtube', 'reddit', 'google_maps', 'signal', 'google_chrome', 'google_photos'];
const PAGE = 36;
// A link that carries one part opens on that part's editor.
const PART_MODE: Record<ThemePart, Mode> = { wallpaper: 'Wallpaper', widgets: 'Widgets', icons: 'Icons' };
const modeFor = (t: AlloyTheme & { parts?: ThemePart[] }): Mode => (t.parts?.length === 1 ? PART_MODE[t.parts[0]] : 'Theme');
const cap = (s: string) => s[0].toUpperCase() + s.slice(1);

const uri = (svg: string) => 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(svg);
const cache = new Map<string, string>();
function memo(key: string, make: () => string) {
  if (cache.size > 400) cache.clear();
  let v = cache.get(key);
  if (v === undefined) cache.set(key, (v = make()));
  return v;
}
const wallSvg = (t: AlloyTheme, wall = t.wall, palette = activePalette(t, 'wall')) =>
  renderWallpaper({ scene: scenes[wall], palette, seed: t.seed, horizon: t.horizon / 100 });
const wallUri = (t: AlloyTheme, wall = t.wall, palette = activePalette(t, 'wall')) =>
  memo(['w', wall, palette, t.seed, t.horizon].join(), () => uri(wallSvg(t, wall, palette)));
// One malformed glyph shows as a blank tile instead of taking the page down.
const safeIcon = (t: AlloyTheme, id: string, glyph: VectorGlyph) => { try { return themedIcon(t, id, glyph); } catch { return ''; } };
const iconUri = (t: AlloyTheme, id: string, glyphs: Glyphs | null) =>
  glyphs?.[id] ? memo(id + JSON.stringify(iconThemeFor(t, id)), () => { const svg = safeIcon(t, id, glyphs[id]); return svg && uri(svg); }) : '';

function download(name: string, data: Blob | string) {
  const a = document.createElement('a');
  a.download = name;
  a.href = typeof data === 'string' ? data : URL.createObjectURL(data);
  a.click();
  if (typeof data !== 'string') setTimeout(() => URL.revokeObjectURL(a.href), 30000);
}
const fileName = (s: string) => s.trim().replace(/[^\w-]+/g, '-').replace(/^-|-$/g, '').toLowerCase() || 'alloy';
const hashOf = (t: AlloyTheme) => themeLink(normalizeTheme(t)).split('#')[1] ?? '';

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

// ---------- small controls ----------

function Tones({ value, onPick }: { value: IconPalette | undefined; onPick: (p: IconPalette) => void }) {
  return (
    <div className="tones" role="group" aria-label="Palettes">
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

// ---------- preview ----------

function Screen({ t, glyphs, plain, now, go }: {
  t: AlloyTheme; glyphs: Glyphs | null; plain?: boolean; now: Date; go?: (mode: Mode, part?: 'clock' | 'music', icon?: string) => void;
}) {
  const clockInk = `color-mix(in srgb, ${iconPalettes[activePalette(t, 'clock')][0]} 36%, #201724)`;
  const music = iconPalettes[activePalette(t, 'music')];
  const date = now.toLocaleDateString('en-US', { weekday: 'long', month: 'long', day: 'numeric' }).toUpperCase();
  const time = t.hours
    ? now.toLocaleTimeString('en-US', { hour: 'numeric', minute: '2-digit' })
    : now.toLocaleTimeString('en-GB', { hour: '2-digit', minute: '2-digit' });
  const status = now.toLocaleTimeString('en-GB', { hour: '2-digit', minute: '2-digit' });
  return (
    <div className="screen" style={{ backgroundImage: `url("${wallUri(t)}")` }}>
      <div className="status">{status}<svg viewBox="0 0 48 12" width="16%" fill="currentColor" aria-hidden="true"><path d="M0 11 10 1v10ZM13 3Q20-1 27 3L20 11ZM31 2h14v9H31Zm15 3h2v4h-2z" /></svg></div>
      {!plain && <>
        {!t.clockHidden && (
          <button className={'clock' + (t.widget === 2 ? ' bold' : t.widget === 1 ? ' card' : '')} style={{ color: clockInk }}
            onClick={() => go?.('Widgets', 'clock')} aria-label="Edit clock widget">
            {date}
            <div className="time" style={t.hours ? { fontSize: '17cqw' } : undefined}>{time}</div>
            {!t.weather && '☀ 24° · Clear'}
          </button>
        )}
        {!t.musicHidden && (
          <button className="music" style={{ background: `rgba(255,253,243,${t.opacity / 100})` }} onClick={() => go?.('Widgets', 'music')} aria-label="Edit music widget">
            {!t.player && <span className="album" style={{ backgroundImage: `url("${wallUri(t, 2, activePalette(t, 'music'))}")` }} />}
            <span><b>Slow tide</b><span>June &amp; the Pines</span></span>
            <span className="play" style={{ background: `color-mix(in srgb, ${music[0]} 55%, #231e28)` }} aria-hidden="true">Ⅱ</span>
          </button>
        )}
        <div className="apps">
          {DOCK.map(id => (
            <button key={id} onClick={() => go?.('Icons', undefined, id)} aria-label={'Edit ' + iconLabel(id) + ' icon'}>
              {glyphs?.[id] ? <img alt="" src={iconUri(t, id, glyphs)} /> : <span className="ghost" />}
            </button>
          ))}
        </div>
      </>}
      <div className="bar" />
    </div>
  );
}

// ---------- send / share ----------

function ShareDialog({ t, onClose, onLoad }: { t: AlloyTheme; onClose: () => void; onLoad: (t: AlloyTheme) => void }) {
  const ref = useRef<HTMLDialogElement>(null);
  const link = useMemo(() => themeLink(normalizeTheme(t)), [t]);
  const [text, setText] = useState(link);
  const [note, setNote] = useState('');
  useEffect(() => { ref.current?.showModal(); }, []);
  useEffect(() => setText(link), [link]);
  const qr = useMemo(() => {
    if (link.length > 2300) return '';
    try {
      const q = qrcode(0, 'L');
      q.addData(link, 'Byte');
      q.make();
      return q.createSvgTag({ cellSize: 4, margin: 0, scalable: true });
    } catch { return ''; }
  }, [link]);
  const apply = () => {
    const next = parseThemeLink(text.trim());
    if (next) { onLoad(next); setNote('Theme loaded from link.'); }
    else setNote('That isn’t an Alloy theme link. It should contain #theme=.');
  };
  return (
    <dialog ref={ref} className="share" aria-labelledby="shareTitle" onClose={onClose} onClick={e => e.target === ref.current && ref.current?.close()}>
      <button className="x" aria-label="Close" onClick={() => ref.current?.close()}>✕</button>
      <div className="shareGrid">
        <div className="qr">{qr ? <div dangerouslySetInnerHTML={{ __html: qr }} /> : 'This theme is too large for a QR code. Copy the link instead.'}</div>
        <div>
          <span className="kindTag">Theme</span>
          <h2 id="shareTitle">Send “{t.name}” to your phone</h2>
          <p className="sub">Opens in Alloy, which asks which parts to add. This link carries all three:</p>
          <ul className="carries">
            <li><b>Wallpaper</b> {scenes[t.wall]} · {activePalette(t, 'wall')}</li>
            <li><b>Widgets</b> {[!t.clockHidden && WIDGETS[t.widget] + ' clock', !t.musicHidden && 'music player'].filter(Boolean).join(' and ') || 'none shown'}</li>
            <li><b>Icons</b> {cap(t.finish)} · {t.appColors ? 'app colors' : activePalette(t, 'icons')}</li>
          </ul>
          <ol>
            <li>Open <b>Alloy</b> on your Android phone.</li>
            <li>Tap <b>Scan</b> and point it at this code, or open the link on the phone.</li>
            <li>Review the theme, then apply the parts you want.</li>
          </ol>
          <label className="field">Theme link <small>Edit or paste a link, then load it</small>
            <textarea rows={3} spellCheck={false} value={text} onChange={e => { setText(e.target.value); setNote(''); }} />
          </label>
          <div className="row wrap">
            <button className="btn" onClick={() => navigator.clipboard?.writeText(link).then(() => setNote('Link copied.'), () => setNote('Copy failed. Select the link and copy it.'))}>Copy link</button>
            {text.trim() !== link && <button className="btn" onClick={apply}>Load this link</button>}
            <a className="btn" href={link}>Open in Alloy</a>
          </div>
          <p className="note" role="status">{note}</p>
        </div>
      </div>
    </dialog>
  );
}

// ---------- app ----------

function initial(): AlloyTheme {
  if (location.hash.includes('theme=')) {
    const t = parseThemeLink(location.href);
    if (t) return t;
  }
  return starterThemes[0];
}

function App() {
  const [theme, setTheme] = useState<AlloyTheme>(initial);
  const [base, setBase] = useState<AlloyTheme>(theme);
  const [mode, setMode] = useState<Mode>(() => modeFor(theme));
  const [part, setPart] = useState<'clock' | 'music'>('clock');
  const [target, setTarget] = useState<string | null>(null);
  const [view, setView] = useState<'Home' | 'Wallpaper'>(mode === 'Wallpaper' ? 'Wallpaper' : 'Home');
  const [glyphs, setGlyphs] = useState<Glyphs | null>(null);
  const preview = glyphs ?? (previewGlyphs as unknown as Glyphs);
  const [glyphError, setGlyphError] = useState(false);
  const [saved, setSaved] = useState<AlloyTheme[]>(() => readSaved(storage(), normalizeTheme));
  const [query, setQuery] = useState('');
  const [page, setPage] = useState(0);
  const [share, setShare] = useState(false);
  const [toast, setToast] = useState('');
  const [ratio, setRatio] = useState(19.5);
  const [busy, setBusy] = useState('');
  const now = useNow();

  useEffect(() => {
    fetch('/icons/glyphs.json').then(r => (r.ok ? r.json() : Promise.reject(r.status))).then(setGlyphs, () => setGlyphError(true));
  }, []);

  // Keep the address bar a live, shareable link to the current theme.
  useEffect(() => {
    const id = setTimeout(() => history.replaceState(null, '', location.pathname + '#' + hashOf(theme)), 300);
    return () => clearTimeout(id);
  }, [theme]);
  useEffect(() => {
    const onHash = () => {
      const t = location.hash.includes('theme=') && parseThemeLink(location.href);
      if (t && hashOf(t) !== hashOf(theme)) load(t);
    };
    addEventListener('hashchange', onHash);
    return () => removeEventListener('hashchange', onHash);
  });

  useEffect(() => {
    if (!toast) return;
    const id = setTimeout(() => setToast(''), 2600);
    return () => clearTimeout(id);
  }, [toast]);

  const set = (patch: Partial<AlloyTheme>) => setTheme(t => ({ ...t, ...patch }));
  const load = (t: AlloyTheme) => { setTheme(t); setBase(t); setTarget(null); go(modeFor(t)); };
  const go = (m: Mode, p?: 'clock' | 'music', icon?: string) => {
    setMode(m);
    if (p) setPart(p);
    if (icon !== undefined) setTarget(icon);
    setView(m === 'Wallpaper' ? 'Wallpaper' : 'Home');
  };
  const save = () => {
    const t = normalizeTheme(theme);
    const list = addSaved(saved, t);
    try {
      const store = storage();
      if (!store) throw Error('no storage');
      store.setItem(SAVE_KEY, JSON.stringify(list));
      setSaved(list); setBase(t); setToast('Saved “' + t.name + '” in this browser.');
    } catch { setToast('Couldn’t save. Browser storage is full or blocked; copy the link instead.'); }
  };
  const unsave = (name: string) => {
    const list = saved.filter(t => t.name !== name);
    try { storage()?.setItem(SAVE_KEY, JSON.stringify(list)); } catch { /* list still updates for this visit */ }
    setSaved(list);
  };

  const ids = useMemo(() => (glyphs ? [...new Set([...FEATURED.filter(id => glyphs[id]), ...Object.keys(glyphs).sort()])] : []), [glyphs]);
  const results = useMemo(() => searchIcons(ids, query), [ids, query]);

  const scope: Part = mode === 'Wallpaper' ? 'wall' : mode === 'Widgets' ? part : 'icons';
  const icon = mode === 'Icons' ? target : null;

  async function exportPack() {
    if (!glyphs) return;
    const enc = new TextEncoder();
    const files: { name: string; data: Uint8Array }[] = [];
    const all = Object.keys(glyphs);
    for (let i = 0; i < all.length; i++) {
      const svg = safeIcon(theme, all[i], glyphs[all[i]]);
      if (svg) files.push({ name: 'icons/' + all[i] + '.svg', data: enc.encode(svg) });
      if (i % 300 === 0) { setBusy(`Rendering ${i} of ${all.length}…`); await new Promise(r => setTimeout(r)); }
    }
    const license = await fetch('/icons/LICENSE').then(r => (r.ok ? r.text() : ''), () => '');
    if (!license) { setBusy(''); setToast('Unable to include the icon license. Please retry.'); return; }
    files.push({ name: 'LICENSE-Lawnicons.txt', data: enc.encode(license) });
    files.push({ name: 'SOURCE.txt', data: enc.encode('Lawnicons by Lawnchair contributors, Apache 2.0. Recolored and styled by Alloy. https://github.com/LawnchairLauncher/lawnicons') });
    files.push({ name: 'theme.json', data: enc.encode(JSON.stringify(normalizeTheme(theme), null, 1)) });
    try { download(fileName(theme.name) + '-icons.zip', new Blob([zip(files) as BlobPart], { type: 'application/zip' })); }
    catch { setToast('Pack export failed. Try downloading single icons instead.'); }
    setBusy('');
  }

  function exportWallpaper() {
    return renderWallpaper({ scene: scenes[theme.wall], palette: activePalette(theme,'wall'), seed: theme.seed,
      horizon: theme.horizon / 100, ratio: ratio / 9 });
  }

  async function exportPng() {
    try {
      const img = new Image();
      img.src = uri(exportWallpaper());
      await img.decode();
      const scale = 1440 / img.naturalWidth;
      const canvas = document.createElement('canvas');
      canvas.width = 1440; canvas.height = Math.round(img.naturalHeight * scale);
      canvas.getContext('2d')!.drawImage(img, 0, 0, canvas.width, canvas.height);
      const blob = await new Promise<Blob | null>(r => canvas.toBlob(r, 'image/png'));
      if (!blob) throw new Error('no blob');
      download(fileName(theme.name) + '-wallpaper.png', blob);
    } catch { setToast('PNG export failed. Download the SVG instead.'); }
  }

  // ---------- library (left) ----------
  function Library() {
    if (mode === 'Theme') {
      const pick = (t: AlloyTheme, key: string, extra?: React.ReactNode) => (
        <div className="pickWrap" key={key}>
          <button className="pick" aria-pressed={hashOf(t) === hashOf(base)} onClick={() => load(t)}>
            <div className="swatch" style={{ backgroundImage: `url("${wallUri(t)}")` }}>
              {DOCK.slice(0, 4).map(id => preview[id] ? <img key={id} alt="" src={iconUri(t, id, preview)} /> : null)}
            </div>
            <b>{t.name}</b>
          </button>
          {extra}
        </div>
      );
      return <>
        <h3>Starter sets</h3>
        <div className="picks">{starterThemes.map((t, i) => pick(t, 's' + i))}</div>
        <h3 className="gap">Saved in this browser</h3>
        {saved.length
          ? <div className="picks">{saved.map(t => pick(t, 'm' + t.name, <button className="rm" onClick={() => unsave(t.name)} aria-label={'Delete ' + t.name}>Delete</button>))}</div>
          : <small>Save a theme to reopen it here later.</small>}
      </>;
    }
    if (mode === 'Wallpaper') return <>
      <h3>Designs</h3>
      <div className="picks">{scenes.map((name, i) => (
        <button key={name} className="pick" aria-pressed={theme.wall === i} onClick={() => set({ wall: i })}>
          <div className="swatch" style={{ backgroundImage: `url("${wallUri(theme, i)}")` }} /><b>{name}</b>
        </button>
      ))}</div>
    </>;
    if (mode === 'Widgets') return <>
      <h3>On this screen</h3>
      <div className="picks">{(['clock', 'music'] as const).map(p => (
        <button key={p} className="pick" aria-pressed={part === p} onClick={() => setPart(p)}>
          <div className="example" style={{ backgroundImage: `url("${wallUri(theme, p === 'clock' ? 0 : 2, activePalette(theme, p))}")` }}>
            <b>{p === 'clock' ? WIDGETS[theme.widget] : '▶ Slow tide'}</b>
          </div>
          {p === 'clock' ? 'Clock' : 'Music'}{(p === 'clock' ? theme.clockHidden : theme.musicHidden) && <small> · hidden</small>}
        </button>
      ))}</div>
      <p className="hint">Need something else? <a href="/widgets">Browse widgets</a> or build any widget in <a href="/studio">Studio</a>.</p>
    </>;
    const pages = Math.max(1, Math.ceil(results.length / PAGE));
    return <>
      <label className="search"><span className="vh">Search icons</span>
        <input type="search" placeholder={glyphs ? `Search ${ids.length.toLocaleString()} icons` : 'Loading icons…'} value={query}
          onChange={e => { setQuery(e.target.value); setPage(0); }} />
      </label>
      <button className="appItem" aria-pressed={target === null} onClick={() => setTarget(null)}><span className="packDot" />Entire pack</button>
      {glyphError && <p className="hint">Icons couldn’t load. Check your connection and reload.</p>}
      <div className="iconGrid">
        {results.slice(page * PAGE, page * PAGE + PAGE).map(id => (
          <button key={id} className="appItem" aria-pressed={target === id} onClick={() => setTarget(id)} title={iconLabel(id)}>
            {iconUri(theme, id, glyphs) ? <img alt="" src={iconUri(theme, id, glyphs)} loading="lazy" /> : <span className="ghost" />}
            <span>{iconLabel(id)}</span>{theme.overrides[id] && <i className="dot" aria-label="customized" />}
          </button>
        ))}
      </div>
      {glyphs && !results.length && <p className="hint">No icons match “{query}”.</p>}
      {results.length > PAGE && (
        <div className="row between pager">
          <button className="btn sm" disabled={page === 0} onClick={() => setPage(page - 1)}>Previous</button>
          <small>{page + 1} / {pages}</small>
          <button className="btn sm" disabled={page + 1 >= pages} onClick={() => setPage(page + 1)}>Next</button>
        </div>
      )}
    </>;
  }

  // ---------- settings (right) ----------
  function paletteGroup() {
    const own = icon ? theme.overrides[icon]?.palette : theme[({ wall: 'wallPalette', clock: 'clockPalette', music: 'musicPalette', icons: 'iconsPalette' } as const)[scope]];
    const value = activePalette(theme, scope, icon);
    const parent = icon ? 'icon pack' : 'theme';
    const manual = icon ? theme.overrides[icon]?.color : undefined;
    const appMode = scope === 'icons' && theme.appColors && (!icon || !own);
    const pickPalette = (p?: IconPalette) => setTheme(t => {
      if (icon) return setOverride(setOverride(t, icon, 'color', undefined), icon, 'palette', p);
      const next = withPalette(t, scope, p);
      if (scope === 'icons') next.appColors = false;
      return next;
    });
    const follow = () => pickPalette();
    const chooseColor = (color: string) => {
      if (icon) setTheme(t => setOverride(setOverride(t, icon, 'palette', undefined), icon, 'color', color));
    };
    const blocked = !!icon && !theme.overrides[icon] && Object.keys(theme.overrides).length >= MAX_OVERRIDES;
    return (
      <div className="group">
        {scope === 'icons' && !icon && <Segments label="Icon colors"
          items={[[0, 'Palette'], [1, 'App defaults']]} value={theme.appColors ? 1 : 0}
          onPick={v => set({ appColors: v === 1 })} />}
        {scope === 'icons' && icon && <div className="row between">
          <button className="text" disabled={blocked} onClick={() => chooseColor(defaultAppColor(icon))}>
            <span className="appSwatch" style={{ backgroundColor: defaultAppColor(icon) }} /> App default
          </button>
          <label className="row">Custom <input type="color" disabled={blocked} value={iconThemeFor(theme, icon).accent}
            onChange={e => chooseColor(e.target.value)} /></label>
        </div>}
        {appMode && !icon ? <small className="follow">Each app uses its own color unless you customize it.</small> : <>
        <div className="row between"><h3>Palette</h3><small>{manual ?? (appMode ? 'App default' : value)}</small></div>
        <Tones value={manual || appMode ? undefined : value} onPick={pickPalette} />
        {own || manual
          ? <button className="text" onClick={follow}>Use {parent} colors again</button>
          : <small className="follow">✓ Following {parent} colors. Pick one to change only this part.</small>}</>}
      </div>
    );
  }

  function Settings() {
    if (mode === 'Theme') {
      const sample = DOCK[0];
      return <>
        <label className="field">Theme name
          <input value={theme.name} maxLength={48} onChange={e => set({ name: e.target.value })}
            onBlur={() => !theme.name.trim() && set({ name: base.name })} />
        </label>
        <div className="group">
          <div className="row between"><h3>Palette</h3><small>{theme.palette}</small></div>
          <Tones value={theme.palette} onPick={p => set({ palette: p })} />
          <small className="follow">Shared by every part that hasn’t picked its own.</small>
        </div>
        <div className="group"><h3>Wallpaper</h3>
          <div className="row">{scenes.map((name, i) => (
            <Opt key={name} on={theme.wall === i} label={name} onClick={() => set({ wall: i })}><span className="fill" style={{ backgroundImage: `url("${wallUri(theme, i)}")` }} /></Opt>
          ))}</div>
        </div>
        <div className="group"><h3>Clock widget</h3>{widgetStyles()}</div>
        <div className="group"><h3>Icon finish</h3>{finishes(sample, theme.finish, f => set({ finish: f }))}</div>
      </>;
    }
    const title = mode === 'Wallpaper' ? scenes[theme.wall] : mode === 'Widgets' ? (part === 'clock' ? 'Clock' : 'Music player') : icon ? iconLabel(icon) : 'Icon pack';
    let body: React.ReactNode;
    if (mode === 'Wallpaper') {
      body = <>
        <Slider label="Horizon" value={theme.horizon} min={38} max={66} suffix="%" onChange={v => set({ horizon: v })} />
        <div className="row between">
          <label className="field inline">Seed
            <input type="number" min={0} max={999999} value={theme.seed}
              onChange={e => set({ seed: Math.min(999999, Math.max(0, Math.floor(e.target.valueAsNumber || 0))) })} />
          </label>
          <button className="btn" onClick={() => set({ seed: Math.floor(Math.random() * 1000000) })}>Shuffle</button>
        </div>
        <label className="field">Download size
          <select value={ratio} onChange={e => setRatio(Number(e.target.value))}>
            {[19.5,20,18,16].map(r => <option key={r} value={r}>{r}∶9 · 1440 × {r * 160}</option>)}
          </select>
        </label>
        <div className="row wrap gapTop">
          <button className="btn p" onClick={exportPng}>Download PNG</button>
          <button className="btn" onClick={() => download(fileName(theme.name) + '-wallpaper.svg', uri(exportWallpaper()))}>Download SVG</button>
        </div>
      </>;
    } else if (mode === 'Widgets' && part === 'clock') {
      body = <>
        {widgetStyles()}
        <Segments label="Hours" items={[[0, '24 hour'], [1, '12 hour']]} value={theme.hours} onPick={v => set({ hours: v })} />
        <Segments label="Weather" items={[[0, 'Weather on'], [1, 'Weather off']]} value={theme.weather} onPick={v => set({ weather: v })} />
        <button className="text" onClick={() => set({ clockHidden: !theme.clockHidden })}>{theme.clockHidden ? 'Show clock' : 'Hide clock'}</button>
      </>;
    } else if (mode === 'Widgets') {
      body = <>
        <Segments label="Player" items={[[0, 'Artwork'], [1, 'Minimal']]} value={theme.player} onPick={v => set({ player: v })} />
        <Slider label="Background" value={theme.opacity} min={50} max={100} suffix="%" onChange={v => set({ opacity: v })} />
        <button className="text" onClick={() => set({ musicHidden: !theme.musicHidden })}>{theme.musicHidden ? 'Show player' : 'Hide player'}</button>
      </>;
    } else {
      const o = icon ? theme.overrides[icon] : undefined;
      const blocked = !!icon && !o && Object.keys(theme.overrides).length >= MAX_OVERRIDES;
      const field = <K extends 'finish' | 'radius' | 'weight'>(k: K, v: NonNullable<AlloyTheme['overrides'][string][K]>) =>
        setTheme(t => (icon ? setOverride(t, icon, k, v) : { ...t, [k === 'finish' ? 'finish' : k === 'radius' ? 'iconsRadius' : 'iconsWeight']: v }));
      const finish = o?.finish ?? theme.finish;
      const custom = Object.keys(theme.overrides).length;
      body = <>
        {blocked && <p className="hint">You’ve customized {MAX_OVERRIDES} icons, the most a theme can hold. Reset one to change this icon on its own.</p>}
        {finishes(icon ?? DOCK[0], finish, f => field('finish', f))}
        <Slider label="Corner radius" value={o?.radius ?? theme.iconsRadius} min={0} max={50} disabled={finish === 'sticker'} onChange={v => field('radius', v)} />
        <Slider label="Stroke weight" value={o?.weight ?? theme.iconsWeight} min={10} max={30} onChange={v => field('weight', v)} />
        {!icon && !theme.appColors && <Slider label="Color variation" value={theme.variation} min={0} max={100} suffix="%" onChange={v => set({ variation: v })} />}
        <div className="row wrap gapTop">
          {icon
            ? <button className="btn p" disabled={!glyphs?.[icon]} onClick={() => glyphs?.[icon] && download(icon + '.svg', uri(themedIcon(theme, icon, glyphs[icon])))}>Download SVG</button>
            : <button className="btn p" disabled={!glyphs || !!busy} onClick={exportPack}>{busy || `Download pack (${ids.length.toLocaleString()} SVGs, ZIP)`}</button>}
          {!icon && custom > 0 && <button className="btn" onClick={() => set({ overrides: {} })}>Clear {custom} custom icon{custom > 1 ? 's' : ''}</button>}
        </div>
      </>;
      if (blocked) body = <fieldset disabled className="plain">{body}</fieldset>;
    }
    return <>
      <div className="row between"><h2>{title}</h2>
        <button className="text" onClick={() => setTheme(t => resetPart(t, base, scope, icon))}>Reset</button>
      </div>
      {paletteGroup()}
      <div className="group">{body}</div>
      {mode === 'Widgets' && <p className="hint">Want a different layout? <a href="/studio">Open the full widget Studio</a> for advanced editing.</p>}
    </>;
  }

  function widgetStyles() {
    const accent = iconPalettes[activePalette(theme, 'clock')][2] ?? iconPalettes[activePalette(theme, 'clock')][0];
    return <div className="row">{WIDGETS.map((name, i) => (
      <Opt key={name} on={theme.widget === i} label={name} onClick={() => set({ widget: i })}>
        <span className={'clockChip c' + i} style={i === 1 ? undefined : { background: `linear-gradient(145deg, ${accent}88, #ffefdf)` }}>9:41</span>
      </Opt>
    ))}</div>;
  }

  function finishes(id: string, value: IconTheme['style'], onPick: (f: IconTheme['style']) => void) {
    return <div className="finishes">{FINISHES.map(f => (
      <Opt key={f} on={value === f} label={cap(f)} onClick={() => onPick(f)}>
        {glyphs?.[id] ? <img alt="" src={iconUri(icon ? setOverride(theme, id, 'finish', f) : { ...theme, finish: f }, id, glyphs)} /> : <span className="ghost" />}
      </Opt>
    ))}</div>;
  }

  return (
    <div id="themes">
      <header className="top">
        <div className="titleBlock"><h1>Theme Studio</h1><small>Match wallpaper, widgets and icons, then send them to your phone.</small></div>
        <div className="tabs modes" role="group" aria-label="Editor">
          {MODES.map(m => <button key={m} aria-pressed={mode === m} onClick={() => go(m)}>{m}</button>)}
        </div>
        <div className="row actions">
          <button className="btn" onClick={() => { setTheme(base); setTarget(null); setRatio(19.5); }} disabled={hashOf(theme) === hashOf(base) && ratio === 19.5}>Reset all</button>
          <button className="btn" onClick={save}>Save</button>
          <button className="btn p" onClick={() => setShare(true)}>Send to phone</button>
        </div>
      </header>
      <div className="desk">
        <aside className="library" aria-label="Library">{Library()}</aside>
        <section className="stage" aria-label="Preview">
          <div className="frame"><Screen t={theme} glyphs={preview} plain={view === 'Wallpaper'} now={now} go={go} /></div>
          <Segments label="Preview" items={[['Home', 'Home screen'], ['Wallpaper', 'Wallpaper only']]} value={view} onPick={setView} />
          <small className="sample">Sample widget data. Tap a widget or icon to edit it.</small>
        </section>
        <section className="settings" aria-label="Settings">{Settings()}</section>
      </div>
      <p className="credits">Icons adapted from <a href="https://github.com/LawnchairLauncher/lawnicons">Lawnicons</a> (<a href="/icons/LICENSE">Apache 2.0</a>). Everything is made in your browser; nothing is uploaded.</p>
      {toast && <div className="toast" role="status">{toast}</div>}
      {share && <ShareDialog t={theme} onClose={() => setShare(false)} onLoad={load} />}
    </div>
  );
}

createRoot(document.getElementById('root')!).render(<App />);

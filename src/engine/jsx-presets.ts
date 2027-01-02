import { KINETIC_PRESETS } from "./kinetic-presets.ts";
import { POP_PRESETS } from "./pop-presets.ts";
import { LANDSCAPE_PRESETS } from "./landscape-presets.ts";
import { CRAFT_PRESETS } from "./craft-presets.ts";
import { EDITION_PRESETS } from "./edition-presets.ts";
import { COMPANION_PRESETS } from "./companion-presets.ts";
import { DAILY_PRESETS } from "./daily-presets.ts";
import { STYLE_PRESETS } from "./style-presets.ts";
import { EXPANDED_PRESETS } from "./expanded-presets.ts";
import { ANVIL_PRESETS } from "./anvil-presets.ts";
/**
 * Built-in widget presets, written in compile-time Alloy JSX. Each source runs once in the browser
 * (geometry, star fields, grooves and formula strings are built in JS) and compiles to static HTML +
 * utility CSS -> vwgt-2 -> native Android Skia layers, so none of this code runs on the phone.
 * Array order is the Gallery order; the first preset is what Studio opens with.
 */

export interface JsxPreset {
  id: string;
  name: string;
  w: number;
  h: number;
  desc: string;
  mode: 'jsx';
  // Send the full document until the preset ships in the Android gallery.
  portableLink?: boolean;
  kind?: 'widget' | 'wallpaper';
  /** What it shows, for filters and search (see PRESET_DOES). */
  does?: PresetDoes[];
  /** The built-in look it belongs to (src/engine/looks.ts). */
  look?: string;
  jsx: string;
  css: string;
}

/** The fixed vocabulary for `does`. Keep it short: these become filter chips. */
export const PRESET_DOES = ['clock', 'date', 'weather', 'music', 'calendar', 'battery', 'steps', 'tasks', 'web', 'tools'] as const;
export type PresetDoes = typeof PRESET_DOES[number];

// One row per preset; a test fails when a preset has none.
const TAGS: Record<string, [PresetDoes[], string?]> = {
  horizon: [['clock'], 'horizon'],
  vinyl_deck: [['music']],
  living_woodblock: [['clock', 'weather'], 'woodblock'],
  daily_bento: [['clock', 'date', 'weather', 'battery', 'calendar']],
  weather_chart: [['weather']],
  precision_dial: [['clock', 'weather', 'battery']],
  now_playing: [['music']],
  battery_tile: [['battery']],
  braun_watch: [['clock']],
  calendar_habits: [['calendar', 'tasks']],
  daybloom: [['calendar', 'tasks', 'web']],
  hn_list: [['web']],
  github_api: [['web']],
  aurora_veil_wallpaper: [['clock'], 'aurora'],
  pop_stamp: [['clock', 'date'], 'bold_pop'],
  retro_valley: [['clock', 'weather'], 'retro'],
  matrix_signal: [['clock', 'date', 'battery'], 'dot_matrix'],
  mission_control: [['clock', 'weather', 'battery', 'music']],
  pop_stride: [['steps'], 'bold_pop'],
  matrix_charge: [['battery'], 'dot_matrix'],
  neon_drive: [['music'], 'aurora'],
  paper_bulletin: [['calendar']],
  retro_deck: [['tools'], 'retro'],
  terminal_usage: [['tools']],
  clay_sip: [['tools']],
  pop_lamp: [['tools'], 'bold_pop'],
  mint_three: [['tasks']],
  coast_breeze: [['weather'], 'woodblock'],
  woodblock_player: [['music'], 'woodblock'],
  matrix_tape: [['music'], 'dot_matrix'],
  horizon_sky: [['weather'], 'horizon'],
  horizon_next: [['calendar'], 'horizon'],
  retro_quest: [['steps'], 'retro'],
  folio: [['calendar', 'date']],
  prism: [['music']],
  atelier_chrono: [['clock', 'date', 'battery']],
  porcelain_clock: [['clock', 'date', 'battery', 'weather']],
  strata_wallpaper: [['weather'], 'strata'],
  strata_survey: [['weather'], 'strata'],
  solstice_wallpaper: [['date'], 'solstice'],
  solstice_almanac: [['weather'], 'solstice'],
  silk_clock: [['clock']],
  volt_city: [['battery']],
  side_a: [['music']],
  pop_frog: [['clock', 'date']],
  pop_gumball: [['battery']],
  pop_rocket: [['music']],
  pop_citrus: [['calendar', 'date']],
  pop_ticket: [['calendar']],
  pop_noodles: [['weather']],
  pop_mushroom: [['steps']],
  pop_cat: [['clock']],
  pop_groove_clock: [['clock', 'date'], 'groove'],
  pop_groove_tape: [['music'], 'groove'],
  pop_groove_wallpaper: [[], 'groove'],
  helios_almanac: [['weather', 'clock']],
  vital_rings: [['steps', 'battery']],
  prism_deck: [['music']],
  radar_brief: [['weather']],
  nebula_drift_wallpaper: [['clock', 'music']],
  indigo_great_wave: [['clock', 'date'], 'indigo_great_wave'],
  poppy_field_graphic: [['weather'], 'poppy_field_graphic'],
  aurora_curtain: [['clock', 'weather'], 'aurora_curtain'],
  aurora_curtain_wallpaper: [[], 'aurora_curtain'],
  mediterranean_stair: [['clock', 'date'], 'mediterranean_stair'],
  kinetic_moire: [['clock', 'date'], 'kinetic_moire'],
  kinetic_moire_wallpaper: [[], 'kinetic_moire'],
  azulejo_tiles: [['clock', 'date'], 'azulejo_tiles'],
  glacier_survey_ridges: [['weather'], 'glacier_survey_ridges'],
  ringed_gas_giant_dusk: [['music'], 'ringed_gas_giant_dusk'],
  terracotta_stairs: [['clock', 'date'], 'terracotta_stairs'],
  lily_pad_stillness: [['clock', 'date'], 'lily_pad_stillness'],
  nordic_fjord_mirror: [['clock', 'date', 'weather'], 'nordic_fjord_mirror'],
  ginkgo_autumn_drift: [['clock', 'date'], 'ginkgo_autumn_drift'],
  switchback_pass: [['steps'], 'switchback_pass'],
  lunar_phase_almanac: [['date', 'weather'], 'lunar_phase_almanac'],
  pendulum_arcs: [['clock', 'date'], 'pendulum_arcs'],
  pendulum_arcs_wallpaper: [[], 'pendulum_arcs'],
  horizon_bars: [['clock', 'weather'], 'horizon_bars'],
  horizon_bars_wallpaper: [[], 'horizon_bars'],
  leaded_mondrian: [['clock', 'date', 'battery'], 'leaded_mondrian'],
  perspective_floor: [['clock', 'date'], 'perspective_floor'],
};

export const JSX_PRESETS: JsxPreset[] = ([
  {
    id: "horizon",
    name: "Horizon",
    w: 336,
    h: 168,
    desc: "A live sun and moon ride one arc over a sky that fades from night to dawn, day and dusk.",
    mode: 'jsx',
    css: '',
    jsx: `// Horizon: the sun and moon ride one live arm across a sky that cross-fades night -> dawn -> day -> dusk.
// Stars, the sun path and the ridgelines are generated here at compile time; Android only sees layers.
const W = 336, H = 168;
const CX = 168, CY = 130, R = 112; // sun-path pivot sits on the horizon
const T = 'df(H)+df(m)/60'; // decimal hour, evaluated live on the phone

// Deterministic pseudo-random so the star field is identical on every compile.
function rng(seed) {
  let s = seed;
  return () => ((s = (s * 16807) % 2147483647) / 2147483647);
}

// Many tiny circles in ONE path -> one native layer instead of dozens.
function dots(points) {
  return points
    .map(([x, y, r]) => \`M\${(x - r).toFixed(2)} \${y.toFixed(2)}A\${r} \${r} 0 1 0 \${(x + r).toFixed(2)} \${y.toFixed(2)}A\${r} \${r} 0 1 0 \${(x - r).toFixed(2)} \${y.toFixed(2)}Z\`)
    .join('');
}

// Rolling ridge from summed sines, closed down to the widget floor.
function ridge(base, amps, phase) {
  const pts = Array.from({ length: 43 }, (_, i) => {
    const x = (i / 42) * W;
    const y = base - amps.reduce((acc, [a, f], k) => acc + a * Math.sin((x / W) * Math.PI * f + phase * (k + 1)), 0);
    return \`\${x.toFixed(1)} \${y.toFixed(1)}\`;
  });
  return \`M0 \${H}L\${pts.join('L')}L\${W} \${H}Z\`;
}

const random = rng(7);
const stars = Array.from({ length: 46 }, () => [random() * W, random() * 112, random() < 0.15 ? 1.1 : 0.55]);
const path = Array.from({ length: 49 }, (_, i) => {
  const a = Math.PI - (i / 48) * Math.PI;
  return [CX + Math.cos(a) * R, CY - Math.sin(a) * R, i % 12 === 0 ? 1.6 : 0.75];
});

const fade = (stops) => \`$if(\${stops})$\`;
const NIGHT = fade(\`\${T}<5,100, \${T}<7,(7-(\${T}))*50, \${T}<18,0, \${T}<20,((\${T})-18)*50, 100\`);
const GOLD = fade(\`\${T}<4.5,0, \${T}<6,((\${T})-4.5)*66, \${T}<8,(8-(\${T}))*50, \${T}<16.5,0, \${T}<18.5,((\${T})-16.5)*50, \${T}<20.5,(20.5-(\${T}))*50, 0\`);
const DAY = \`$if((\${T})>=6 & (\${T})<18, 1, 0)$\`;
const NIGHT_VIS = \`$if((\${T})>=6 & (\${T})<18, 0, 1)$\`;
const STARS = fade(\`\${T}<5,90, \${T}<6.5,(6.5-(\${T}))*60, \${T}<18.5,0, \${T}<20,((\${T})-18.5)*60, 90\`);

function Sky({ bg, opacity }) {
  return <div className="absolute inset-0" style={{ background: bg }} opacityExpr={opacity} />;
}

function Body({ glow, disc }) {
  return (
    <div className="relative size-[44px]">
      <div className="absolute left-[14px] top-[14px] size-[16px] rounded-full" style={{ background: disc, boxShadow: glow }} />
    </div>
  );
}

// Three ridgelines with atmospheric perspective (the far one is haze the sun glows through),
// one set per light, cross-faded like the sky.
const RIDGES = [
  ridge(120, [[5, 3.1], [3, 7.3], [1.4, 13]], 0.8),
  ridge(129, [[4.5, 2.4], [2.4, 6.1], [1.1, 12]], 2.1),
  ridge(139, [[2.6, 1.7], [1.6, 4.3], [0.7, 9]], 4.4),
];
function Ridges({ colors, opacity }) {
  return (
    <svg className="absolute inset-0" viewBox={\`0 0 \${W} \${H}\`} opacityExpr={opacity} name="Ridges">
      {RIDGES.map((d, i) => <path d={d} fill={colors[i]} />)}
    </svg>
  );
}

// The traced part of the path: gold behind the sun by day, silver behind the moon by night.
function Trail({ value, vis, from, to }) {
  return (
    <Progress
      value={value}
      vis={vis}
      kind="arc"
      start={180}
      sweep={180}
      thickness={1.4}
      fill={from}
      endFill={to}
      track="transparent"
      roundCap
      className="absolute"
      style={{ left: \`\${CX - R}px\`, top: \`\${CY - R}px\`, width: \`\${R * 2}px\`, height: \`\${R * 2}px\` }}
    />
  );
}

function Label({ children, align = 'left' }) {
  return (
    <div className="font-mono text-[9.5px] font-semibold uppercase tracking-[0.16em]" style={{ color: 'rgba(236,232,255,0.72)', textAlign: align }}>
      {children}
    </div>
  );
}

export default function Horizon() {
  return (
    <Widget className="relative overflow-hidden rounded-[28px]" texture="grain" textureAlpha={0.035} touch="open_clock|haptic" name="Horizon">
      <Sky bg="linear-gradient(180deg,#2C64AC 0%,#5E93CE 52%,#E9CFA6 100%)" />
      <Sky bg="linear-gradient(180deg,#26305E 0%,#7A5A8C 46%,#E58A62 78%,#F6C487 100%)" opacity={GOLD} />
      <Sky bg="linear-gradient(180deg,#050817 0%,#0F1534 55%,#262452 100%)" opacity={NIGHT} />

      <svg className="absolute inset-0" viewBox={\`0 0 \${W} \${H}\`} opacityExpr={STARS} name="Stars">
        <path d={dots(stars)} fill="#F4F1FF" />
      </svg>

      <svg className="absolute inset-0" viewBox={\`0 0 \${W} \${H}\`} name="Sun Path">
        <path d={dots(path)} fill="#FFFFFF" opacity="0.5" />
      </svg>
      <Trail value={\`$((\${T})-6)/12*100$\`} vis={DAY} from="#FFC98A" to="#FFF3D6" />
      <Trail value={\`$((\${T})+6)%24/12*100$\`} vis={NIGHT_VIS} from="#9FAEE0" to="#EEF1FF" />

      <div
        className="absolute flex items-center justify-between"
        style={{ left: \`\${CX - R - 22}px\`, top: \`\${CY - 22}px\`, width: \`\${R * 2 + 44}px\`, height: '44px' }}
        rot={\`$(\${T})*15-90$\`}
        name="Sun & Moon Arm"
      >
        <Body
          glow="0 0 24px 9px rgba(255,186,100,0.5)"
          disc="radial-gradient(circle,#FFFBEA 0%,#FFD47E 62%,#F6A447 100%)"
        />
        <Body
          glow="0 0 18px 6px rgba(196,210,255,0.32)"
          disc="radial-gradient(circle,#FFFFFF 0%,#E7EAF4 55%,#BFC6DA 100%)"
        />
      </div>

      <Ridges colors={['rgba(142,163,201,0.62)', '#4F6A98', '#17223F']} />
      <Ridges colors={['rgba(154,115,147,0.62)', '#5A4470', '#1A1630']} opacity={GOLD} />
      <Ridges colors={['rgba(43,51,102,0.62)', '#181E45', '#070A1A']} opacity={NIGHT} />

      <div className="absolute left-0 top-[50px] w-[336px] flex flex-col items-center text-center">
        <div className="font-mono text-[10px] font-semibold uppercase tracking-[0.22em]" style={{ color: 'rgba(255,255,255,0.78)' }}>
          {f('df("EEE · MMM d")')}
        </div>
        <div className="font-serif text-[46px] leading-none tracking-tight text-white mt-1">{f('df("HH:mm")')}</div>
      </div>

      <div className="absolute left-[22px] bottom-[11px] w-[292px] flex items-end justify-between">
        <Label>↑ {f('ai(sunrise)')}</Label>
        <Label align="center">{f('wi(temp)')}° · {f('wi(cond)')}</Label>
        <Label align="right">{f('ai(sunset)')} ↓</Label>
      </div>
    </Widget>
  );
}
`,
  },
  {
    id: "vinyl_deck",
    name: "Vinyl",
    w: 336,
    h: 168,
    desc: "Your song on a turning record, with a tonearm that follows the track and working transport keys.",
    mode: 'jsx',
    css: '',
    jsx: `// Vinyl: now playing as a turntable. The record turns with the song and the tonearm tracks from the
// lead-in to the run-out as it plays (it parks on its rest when paused). Grooves and arm are generated here.
const W = 336, H = 168;
const C = { x: 84, y: 84 }; // spindle
const R_PLATTER = 68, R_REC = 64, R_LABEL = 21;
const P = { x: 174, y: 40 }; // tonearm pivot
const R_OUT = 60.5, R_IN = 29; // first and last groove the stylus plays

const PLINTH = 'linear-gradient(180deg,#F2DC9A 0%,#EACD7E 100%)';
const INK = '#2A2116';
const MUTED = '#7C6643';
const ACCENT = '#D9472C';
const CREAM = '#FBF1DC';

function rng(seed) {
  let s = seed;
  return () => ((s = (s * 16807) % 2147483647) / 2147483647);
}
const n = (v) => v.toFixed(2);
// A full circle as path ops (M + 2 arcs + Z), so many rings share one native layer.
const ring = (cx, cy, r) => \`M\${n(cx - r)} \${n(cy)}A\${n(r)} \${n(r)} 0 1 0 \${n(cx + r)} \${n(cy)}A\${n(r)} \${n(r)} 0 1 0 \${n(cx - r)} \${n(cy)}Z\`;
const poly = (pts) => 'M' + pts.map(([x, y]) => \`\${n(x)} \${n(y)}\`).join('L') + 'Z';

// ---- Grooves: fine rings with jittered pitch; each track band has its own sheen; four track gaps ----
const RC = R_REC; // record-local centre
const random = rng(23);
const GAPS = [53.6, 46.4, 40.2, 33.8];
const BAND_LIGHT = [0.55, 0.85, 0.45, 0.7, 0.6]; // per track, outermost first
const grooves = [[], [], []]; // dim, mid, lit
for (let r = R_OUT + 0.4; r > R_IN - 1; r -= 0.62 + random() * 0.22) {
  if (GAPS.some((g) => Math.abs(r - g) < 1)) continue;
  const band = GAPS.filter((g) => g > r).length;
  const v = BAND_LIGHT[band] + (random() - 0.5) * 0.6;
  grooves[v < 0.45 ? 0 : v < 0.8 ? 1 : 2].push(ring(RC, RC, r));
}

// ---- Tonearm: solve the arm angle that puts the stylus on a given groove radius ----
const KINK = 76, HEAD = 19, BEND = 24 * Math.PI / 180; // tube length to the headshell, headshell length, offset
const dir = [-Math.sin(BEND), Math.cos(BEND)];
const nrm = [Math.cos(BEND), Math.sin(BEND)];
const at = (t, s = 0) => [dir[0] * t + nrm[0] * s, KINK + dir[1] * t + nrm[1] * s]; // point along the headshell
const STYLUS = at(HEAD - 5);
const L = Math.hypot(STYLUS[0], STYLUS[1]);
const localOffset = Math.atan2(-STYLUS[0], STYLUS[1]);
const D = Math.hypot(C.x - P.x, C.y - P.y);
const toCenter = Math.atan2(C.y - P.y, C.x - P.x);
function armAngle(r) {
  const phi = Math.acos((L * L + D * D - r * r) / (2 * L * D));
  const world = toCenter - phi; // the solution that meets the record on its right-hand side
  return ((world - Math.PI / 2 - localOffset) * 180) / Math.PI;
}
const A_OUT = armAngle(R_OUT), A_IN = armAngle(R_IN), A_REST = 3;
const ARM_ROT = \`$if(mi(playing)=1, \${A_OUT.toFixed(2)}+mi(percent)*\${((A_IN - A_OUT) / 100).toFixed(4)}, \${A_REST})$\`;
// 33 1/3 rpm is 200 deg/s; the record keeps its angle while paused.
const REC_ROT = \`$mi(percent)*11.7+if(mi(playing)=1, df(s)*200, 0)$\`;

const S = 2 * (KINK + HEAD + 24); // arm canvas, centred on the pivot
const o = S / 2;
const sh = (pts) => pts.map(([x, y]) => [x + o, y + o]);
const pt = (p) => sh([p])[0].map(n).join(' ');
const ARM_PARTS = {
  weight: poly(sh([[-5.5, -27], [5.5, -27], [5.5, -15], [-5.5, -15]])),
  weightBand: poly(sh([[-5.5, -20], [5.5, -20], [5.5, -18.2], [-5.5, -18.2]])),
  tube: \`M\${o} \${o - 13}L\${o} \${o + KINK}L\${pt(at(2))}\`,
  head: poly(sh([at(-1, -3.4), at(HEAD, -3), at(HEAD, 3), at(-1, 3.4)])),
  cart: poly(sh([at(HEAD - 9, -2.2), at(HEAD - 1.5, -2.2), at(HEAD - 1.5, 2.2), at(HEAD - 9, 2.2)])),
  lift: \`M\${pt(at(HEAD - 1, 3))}L\${pt(at(HEAD + 3, 7))}\`,
};

function Arm({ shadow }) {
  const dx = shadow ? 2.5 : 0, dy = shadow ? 4.5 : 0;
  const ink = 'rgba(70,46,8,0.2)';
  return (
    <svg
      className="absolute"
      style={{ left: \`\${P.x - o + dx}px\`, top: \`\${P.y - o + dy}px\`, width: \`\${S}px\`, height: \`\${S}px\` }}
      viewBox={\`0 0 \${S} \${S}\`}
      rot={ARM_ROT}
      name={shadow ? 'Tonearm Shadow' : 'Tonearm'}
    >
      <path d={ARM_PARTS.tube} fill="none" stroke={shadow ? ink : '#8A826F'} strokeWidth="3.4" strokeLinecap="round" strokeLinejoin="round" />
      {shadow ? null : <path d={ARM_PARTS.tube} fill="none" stroke="#F6F2EA" strokeWidth="1.5" strokeLinecap="round" strokeLinejoin="round" />}
      <path d={ARM_PARTS.weight} fill={shadow ? ink : '#2E2820'} />
      {shadow ? null : <path d={ARM_PARTS.weightBand} fill="#BDB5A4" />}
      <path d={ARM_PARTS.head} fill={shadow ? ink : '#26201A'} />
      {shadow ? null : <path d={ARM_PARTS.cart} fill={ACCENT} />}
      <path d={ARM_PARTS.lift} fill="none" stroke={shadow ? ink : '#8A826F'} strokeWidth="1.2" strokeLinecap="round" />
      {shadow ? null : <path d={ring(o, o, 7)} fill="#E3DDD1" stroke="#8A826F" strokeWidth="0.8" />}
      {shadow ? null : <path d={ring(o, o, 2.6)} fill="#2E2820" />}
    </svg>
  );
}

const G = {
  prev: 'M1.5 1.5h1.8v9H1.5ZM10.5 1.5v9L3.8 6Z',
  next: 'M8.7 1.5h1.8v9H8.7ZM1.5 1.5v9L8.2 6Z',
  play: 'M2.8 1.2v9.6L10.4 6Z',
  pause: 'M2.4 1.5h2.6v9H2.4ZM7 1.5h2.6v9H7Z',
};
function Glyph({ d, color, x, y, vis }) {
  return (
    <svg className="absolute block size-[12px]" style={{ left: \`\${x}px\`, top: \`\${y}px\` }} viewBox="0 0 12 12" vis={vis}>
      <path d={d} fill={color} />
    </svg>
  );
}

// One hardware key strip: prev | play-pause | next, each segment its own touch target.
const COL = 210; // text column
const KEYS = { x: COL, y: 122, w: 110, h: 30 };
const SEG = [33, 44, 33];
const FIT_W = 100; // left-aligned formula text gets ~8% + 2dp headroom; this keeps it inside the 16dp margin
function Keys() {
  const x1 = SEG[0], x2 = SEG[0] + SEG[1];
  const gy = (KEYS.h - 12) / 2;
  return (
    <div
      className="absolute rounded-[9px]"
      style={{
        left: \`\${KEYS.x}px\`, top: \`\${KEYS.y}px\`, width: \`\${KEYS.w}px\`, height: \`\${KEYS.h}px\`,
        background: 'linear-gradient(180deg,#3A2F21 0%,#251D13 100%)',
        boxShadow: '0 2px 4px rgba(84,58,14,0.28), inset 0 1px 0 rgba(255,240,210,0.16)',
      }}
      name="Keys"
    >
      <svg className="absolute block" style={{ left: '0px', top: '0px', width: \`\${KEYS.w}px\`, height: \`\${KEYS.h}px\` }} viewBox={\`0 0 \${KEYS.w} \${KEYS.h}\`}>
        <path d={\`M\${x1} 7V\${KEYS.h - 7}M\${x2} 7V\${KEYS.h - 7}\`} fill="none" stroke="rgba(251,241,220,0.16)" strokeWidth="1" />
      </svg>
      <Glyph d={G.prev} color="rgba(251,241,220,0.78)" x={(SEG[0] - 12) / 2} y={gy} />
      <Glyph d={G.pause} color={CREAM} x={x1 + (SEG[1] - 12) / 2} y={gy} vis="$if(mi(playing)=1, 1, 0)$" />
      <Glyph d={G.play} color={CREAM} x={x1 + (SEG[1] - 12) / 2} y={gy} vis="$if(mi(playing)=1, 0, 1)$" />
      <Glyph d={G.next} color="rgba(251,241,220,0.78)" x={x2 + (SEG[2] - 12) / 2} y={gy} />
      <div className="absolute" style={{ left: '0px', top: '0px', width: \`\${x1}px\`, height: \`\${KEYS.h}px\` }} touch="media:prev|haptic" name="Previous" />
      <div className="absolute" style={{ left: \`\${x1}px\`, top: '0px', width: \`\${SEG[1]}px\`, height: \`\${KEYS.h}px\` }} touch="media:toggle|haptic" name="Play Pause" />
      <div className="absolute" style={{ left: \`\${x2}px\`, top: '0px', width: \`\${SEG[2]}px\`, height: \`\${KEYS.h}px\` }} touch="media:next|haptic" name="Next" />
    </div>
  );
}

// Static light on the vinyl: a soft bow-tie toward the top-left light. Engine quirks: conic stops must be
// in %, and a stop with alpha 0 is dropped, so "clear" is alpha 0.004.
const SHEEN = 'conic-gradient(from 0deg, rgba(255,250,240,0.004) 0%, rgba(255,250,240,0.004) 26%, rgba(255,250,240,0.2) 37.5%, rgba(255,250,240,0.004) 49%, rgba(255,250,240,0.004) 76%, rgba(255,250,240,0.2) 87.5%, rgba(255,250,240,0.004) 99%, rgba(255,250,240,0.004) 100%)';

export default function Vinyl() {
  return (
    <Widget className="relative overflow-hidden rounded-[28px]" style={{ background: PLINTH }} texture="grain" textureAlpha={0.035} touch="media:toggle" name="Vinyl">
      {/* Platter with its strobe dots */}
      <div
        className="absolute rounded-full"
        style={{
          left: \`\${C.x - R_PLATTER}px\`, top: \`\${C.y - R_PLATTER}px\`, width: \`\${R_PLATTER * 2}px\`, height: \`\${R_PLATTER * 2}px\`,
          background: 'linear-gradient(to bottom right,#F1EDE5 0%,#CCC5B7 55%,#A49C8C 100%)',
          boxShadow: '0 6px 14px rgba(96,66,12,0.30), 0 1px 2px rgba(96,66,12,0.35)',
        }}
        name="Platter"
      />
      <svg className="absolute inset-0" viewBox={\`0 0 \${W} \${H}\`} name="Strobe">
        <circle cx={C.x} cy={C.y} r={R_PLATTER - 2} fill="none" stroke="#6E6656" strokeWidth="1.3" strokeDasharray="0.7 2.2" />
      </svg>

      {/* The record: grooves and label turn together */}
      <div
        className="absolute"
        style={{ left: \`\${C.x - R_REC}px\`, top: \`\${C.y - R_REC}px\`, width: \`\${R_REC * 2}px\`, height: \`\${R_REC * 2}px\` }}
        rot={REC_ROT}
        name="Record"
      >
        <svg className="absolute inset-0" viewBox={\`0 0 \${R_REC * 2} \${R_REC * 2}\`}>
          <path d={ring(RC, RC, R_REC)} fill="#121010" />
          <path d={ring(RC, RC, R_REC - 0.6)} fill="none" stroke="rgba(255,255,255,0.18)" strokeWidth="0.7" />
          <path d={grooves[0].join('')} fill="none" stroke="rgba(255,248,235,0.05)" strokeWidth="0.4" />
          <path d={grooves[1].join('')} fill="none" stroke="rgba(255,248,235,0.09)" strokeWidth="0.4" />
          <path d={grooves[2].join('')} fill="none" stroke="rgba(255,248,235,0.14)" strokeWidth="0.4" />
          <path d={ring(RC, RC, 24.8)} fill="none" stroke="rgba(255,248,235,0.12)" strokeWidth="0.5" />
          <path d={ring(RC, RC, R_LABEL)} fill={ACCENT} />
          <path
            d={\`M\${n(RC - 20.4)} \${RC - 5}L\${n(RC + 20.4)} \${RC - 5}A21 21 0 0 1 \${n(RC + 20.4)} \${RC + 5}L\${n(RC - 20.4)} \${RC + 5}A21 21 0 0 1 \${n(RC - 20.4)} \${RC - 5}Z\`}
            fill={CREAM}
          />
          <path d={\`M\${RC - 9} \${RC + 9.5}h18M\${RC - 6} \${RC + 12.5}h12\`} fill="none" stroke="rgba(251,241,220,0.75)" strokeWidth="0.7" />
          <path d={ring(RC, RC, R_LABEL - 1.6)} fill="none" stroke="rgba(251,241,220,0.45)" strokeWidth="0.4" />
        </svg>
        <div
          className="absolute font-mono text-[4.6px] font-semibold uppercase text-center"
          style={{ left: \`\${RC - 30}px\`, top: \`\${RC - 14.5 - 4}px\`, width: '60px', height: '8px', color: CREAM }}
          arc="14.5"
          arcStart="-90"
        >
          {f('tc(up, mi(artist))')}
        </div>
      </div>

      <div
        className="absolute rounded-full"
        style={{ left: \`\${C.x - R_REC}px\`, top: \`\${C.y - R_REC}px\`, width: \`\${R_REC * 2}px\`, height: \`\${R_REC * 2}px\`, background: SHEEN }}
        name="Sheen"
      />
      <svg className="absolute inset-0" viewBox={\`0 0 \${W} \${H}\`} name="Spindle">
        <path d={ring(C.x, C.y, 2.4)} fill="#E4DED2" stroke="#6E6656" strokeWidth="0.6" />
      </svg>

      {/* Tonearm: base, shadow, arm */}
      <div
        className="absolute rounded-full"
        style={{
          left: \`\${P.x - 15}px\`, top: \`\${P.y - 15}px\`, width: '30px', height: '30px',
          background: 'linear-gradient(to bottom right,#F4F0E8 0%,#CBC4B6 100%)',
          boxShadow: '0 3px 6px rgba(96,66,12,0.28), inset 0 1px 0 rgba(255,255,255,0.8)',
        }}
        name="Arm Base"
      />
      <Arm shadow />
      <Arm />

      {/* Track: fixed boxes, because layout is measured once at compile time */}
      <div
        className="absolute font-mono text-[9.5px] font-semibold uppercase tracking-[0.16em]"
        style={{ left: \`\${COL}px\`, top: '18px', width: \`\${FIT_W}px\`, height: '12px', color: MUTED }}
        fit
      >
        {f('mi(artist)')}
      </div>
      <div
        className="absolute font-serif text-[20px] leading-[1.1] tracking-tight"
        style={{ left: \`\${COL}px\`, top: '34px', width: \`\${KEYS.w}px\`, height: '46px', color: INK }}
        maxLines="2"
      >
        {f('mi(title)')}
      </div>
      <div
        className="absolute font-mono text-[9.5px] font-semibold uppercase tracking-[0.14em]"
        style={{ left: \`\${COL}px\`, top: \`\${KEYS.y - 19}px\`, width: \`\${FIT_W}px\`, height: '12px', color: INK }}
        vis="$if(mi(state)='STOPPED', 0, if(tc(len, mi(len))>0, 1, 0))$"
      >
        {f('mi(pos)')}<span style={{ color: MUTED }}>{f('" / " + mi(len)')}</span>
      </div>
      <Keys />
    </Widget>
  );
}
`,
  },
  {
    id: "living_woodblock",
    name: "Woodblock",
    w: 336,
    h: 320,
    desc: "A woodblock-print bay whose sky, sun and moon follow the time of day, with the time and weather.",
    mode: 'jsx',
    css: '',
    jsx: `// Woodblock: a generated ukiyo-e style bay. Sky, light, sun and moon follow the real sunrise and sunset,
// rain falls when the weather says so, and the time sits in a printed cartouche.
const W = 336, H = 320, HY = 206; // HY = sea horizon
const CX = 170, RX = 150, RY = 94, SR = 15; // sun/moon path (ellipse standing on the horizon) and disc radius

// Live clock maths, in minutes, against today's sunrise/sunset (evaluated on the phone).
const N = '(df(H)*60+df(m))';
const RISE = '(tc(split,ai(sunrise),":",0)*60+tc(split,ai(sunrise),":",1))';
const SET = '(tc(split,ai(sunset),":",0)*60+tc(split,ai(sunset),":",1))';
const pct = (e) => \`$clamp(\${e},0,100)$\`;
const DARK = \`max(\${RISE}-\${N},\${N}-\${SET})*2.2\`; // 0 at sunrise/sunset, 100 about 45 min beyond
const NIGHT = pct(DARK);
const DAYLIT = pct(\`100-\${DARK}\`);
const DAWN = pct(\`(100-abs(\${N}-\${RISE}))*2\`);
const DUSK = pct(\`(100-abs(\${N}-\${SET}))*2\`);
const WARM = pct(\`(100-min(abs(\${N}-\${RISE}),abs(\${N}-\${SET})))*2\`);
const SUN_GLINT = pct(\`clamp(min(\${N}-\${RISE},\${SET}-\${N})*4,0,100)*clamp((110-min(abs(\${N}-\${RISE}),abs(\${N}-\${SET})))*2,0,100)/100\`);
const SUN_A = \`180*clamp((\${N}-\${RISE})/(\${SET}-\${RISE}),-0.15,1.15)\`;
const MOON_A = \`180*clamp(((\${N}-\${SET}+1440)%1440)/(1440-\${SET}+\${RISE}),-0.15,1.15)\`;
const bodyX = (a, off) => \`$\${CX}-\${RX}*cos(\${a})-\${off}$\`;
const bodyY = (a, off) => \`$\${HY}-\${RY}*sin(\${a})-\${off}$\`;
const COND = 'tc(low,wi(cond))';
const RAIN = \`$if(tc(count,\${COND},"rain")+tc(count,\${COND},"drizzle")+tc(count,\${COND},"shower")+tc(count,\${COND},"storm")>0,1,0)$\`;

function rng(seed) {
  let s = seed;
  return () => ((s = (s * 16807) % 2147483647) / 2147483647);
}
const r1 = (v) => Math.round(v * 10) / 10;
const pt = (x, y) => \`\${r1(x)} \${r1(y)}\`;
const dots = (ps) => ps.map(([x, y, r]) => \`M\${r1(x - r)} \${r1(y)}a\${r} \${r} 0 1 0 \${r1(2 * r)} 0a\${r} \${r} 0 1 0 \${r1(-2 * r)} 0Z\`).join('');
const streak = ([x, y, len, t]) => \`M\${pt(x, y)}C\${pt(x + len * 0.22, y - t)} \${pt(x + len * 0.7, y - t)} \${pt(x + len, y)}C\${pt(x + len * 0.7, y + t * 0.3)} \${pt(x + len * 0.25, y + t * 0.3)} \${pt(x, y)}Z\`;
const capsule = ([x, y, len, t]) => {
  const r = t / 2;
  return \`M\${r1(x + r)} \${r1(y)}H\${r1(x + len - r)}A\${r} \${r} 0 0 1 \${r1(x + len - r)} \${r1(y + t)}H\${r1(x + r)}A\${r} \${r} 0 0 1 \${r1(x + r)} \${r1(y)}Z\`;
};
// SVG gradients span the whole viewBox on Android (not the path's box), so stops are given as y positions.
const vstops = (pairs) => pairs.map(([y, c]) => <stop offset={\`\${r1((y / H) * 100)}%\`} stopColor={c} />);

// ---- The mountain: concave volcano flanks, a notched crater rim, a streaked snow cap ----
const PK = { x: 122, y: 128 }, HWL = 104, HWR = 136;
function mtnY(x) {
  const d = x - PK.x, a = Math.abs(d), hw = d < 0 ? HWL : HWR;
  if (a < 7) return PK.y + 1.4 * Math.abs(Math.sin(a * 1.35));
  const t = Math.min(1, (a - 7) / (hw - 7));
  return PK.y + (HY + 6 - PK.y) * (1 - Math.pow(1 - t, 1.9));
}
const mx0 = PK.x - HWL, mx1 = PK.x + HWR;
const outline = (from, to, step) => {
  const ps = [];
  for (let x = from; x < to; x += step) ps.push(pt(x, mtnY(x)));
  ps.push(pt(to, mtnY(to)));
  return ps;
};
const MOUNTAIN = \`M\${mx0} \${HY + 8}L\${outline(mx0, mx1, 3).join('L')}L\${mx1} \${HY + 8}Z\`;

// Snow: the boundary runs along SNOW_Y, broken by narrow tapering streaks running down the gullies.
const SNOW_Y = 151;
const cross = (dir) => { let x = PK.x; while (mtnY(x) < SNOW_Y) x += dir * 0.5; return x; };
const sxl = cross(-1), sxr = cross(1);
const rs = rng(11);
const boundary = [];
for (let x = sxr - 1; x > sxl + 3; ) {
  const gap = 2 + rs() * 5;
  boundary.push([x - gap * 0.5, SNOW_Y - 1.5 + rs() * 4]);
  const fw = 2 + rs() * 3.4, edge = 1 - Math.abs(x - PK.x) / (sxr - sxl);
  const depth = (4 + rs() * (rs() < 0.25 ? 26 : 14)) * (0.45 + edge);
  const fx = x - gap, lean = Math.sign(fx - PK.x) * depth * 0.22;
  boundary.push([fx, SNOW_Y + rs() * 2], [fx - fw / 2 + lean, SNOW_Y + depth], [fx - fw, SNOW_Y + rs() * 2]);
  x = fx - fw;
}
const bpath = (pts) => pts.filter(([x, y]) => y > mtnY(x)).map(([x, y]) => pt(x, y)).join('L');
const SNOW = \`M\${pt(sxl, SNOW_Y)}L\${outline(sxl, sxr, 2).join('L')}L\${bpath(boundary)}Z\`;
const SNOW_SHADE = \`M\${pt(PK.x + 2, PK.y + 1.5)}L\${outline(PK.x + 3, sxr, 2).join('L')}L\${bpath(boundary.filter(([x]) => x > PK.x + 8))}L\${pt(PK.x + 7, SNOW_Y + 6)}Q\${pt(PK.x + 3, PK.y + 12)} \${pt(PK.x + 2, PK.y + 1.5)}Z\`;
const FLANK_SHADE = \`M\${pt(PK.x + 4, PK.y + 4)}L\${outline(PK.x + 5, mx1, 4).join('L')}L\${mx1} \${HY + 8}L\${PK.x + 66} \${HY + 8}Q\${PK.x + 24} \${PK.y + 52} \${pt(PK.x + 4, PK.y + 4)}Z\`;
// Ridge lines fanning down the flanks from the snowline.
const RIDGES = Array.from({ length: 10 }, (_, i) => {
  const sx = sxl + 4 + (i / 9) * (sxr - sxl - 8), k = 2.2 + rs() * 1.2;
  const ex = PK.x + (sx - PK.x) * k, ey = Math.min(HY - 4, mtnY(ex) + 20 + rs() * 14);
  return \`M\${pt(sx, SNOW_Y + 6)}Q\${pt(PK.x + (sx - PK.x) * 1.5, (SNOW_Y + ey) / 2 + 4)} \${pt(ex, ey)}\`;
}).join('');

// ---- Far shore: a low wooded band under the mountain, tree crowns as one scalloped edge ----
const SX0 = 40, SX1 = 262;
const shoreTop = (x) => 196 + 2.2 * Math.sin(x / 19) + 1.4 * Math.sin(x / 7.3 + 1);
function shore() {
  let d = \`M\${SX0} \${HY + 6}L\${pt(SX0, HY - 1)}\`;
  let x = SX0;
  const rt = rng(5);
  while (x < SX1) {
    const r = 2 + rt() * 1.9;
    const taper = Math.min(1, (x - SX0) / 30, (SX1 - x) / 30);
    const y = HY - 1 - (HY - 1 - shoreTop(x)) * taper;
    d += \`L\${pt(x, y)}A\${r1(r)} \${r1(r)} 0 0 1 \${pt(x + 2 * r, y)}\`;
    x += 2 * r;
  }
  return \`\${d}L\${pt(x, HY - 1)}L\${r1(x)} \${HY + 6}Z\`;
}
const SHORE = shore();

// Silhouette of everything below the skyline, used for the dawn/dusk and night glazes.
function skyline(x) {
  let y = HY;
  if (x >= mx0 && x <= mx1) y = Math.min(y, mtnY(x));
  if (x >= SX0 && x <= SX1) y = Math.min(y, shoreTop(x) - 3);
  return y;
}
const LAND = (() => {
  const ps = [];
  for (let x = 0; x <= W; x += 4) ps.push(pt(x, skyline(x) - 0.5));
  return \`M0 \${H}L\${ps.join('L')}L\${W} \${H}Z\`;
})();

// ---- Sea: engraved ripple dashes that widen toward the viewer ----
const rr = rng(23);
let RIPPLES = '';
for (let j = 0; j < 8; j++) {
  const y = HY + 5 + Math.pow(j, 1.32) * 5.4;
  const len = 5 + j * 2.4;
  let x = -rr() * 30;
  while (x < W) {
    const l = len * (0.6 + rr() * 0.8);
    RIPPLES += \`M\${pt(x, y)}q\${r1(l / 2)} \${r1(-0.6 - j * 0.12)} \${r1(l)} 0\`;
    x += l + 12 + rr() * (28 + j * 4);
  }
}

// ---- Boats: square-sailed sampans ----
function boat(x, y, s) {
  const hull = \`M\${pt(x - 10 * s, y - 1 * s)}L\${pt(x + 10 * s, y - 2 * s)}Q\${pt(x + 3 * s, y + 3.4 * s)} \${pt(x - 10 * s, y - 1 * s)}Z\`;
  const sail = \`M\${pt(x - 4 * s, y - 15 * s)}H\${r1(x + 3.5 * s)}V\${r1(y - 3.6 * s)}H\${r1(x - 4 * s)}Z\`;
  const seams = [0.3, 0.55, 0.8].map((f) => \`M\${pt(x - 4 * s, y - 15 * s + f * 11.4 * s)}H\${r1(x + 3.5 * s)}\`).join('');
  const mast = \`M\${pt(x - 0.3 * s, y - 16.5 * s)}V\${r1(y - 1.6 * s)}\`;
  return { hull, sail, lines: seams + mast };
}
const BOATS = [boat(214, 238, 0.95), boat(262, 250, 1.2), boat(178, 223, 0.6)];
const LAMPS = [[220, 235.5, 1.3], [269.5, 246.5, 1.5], [181.6, 221.5, 0.9]];

// ---- Foreground waves: rows of curling crests with foam lips, engraved body lines and spray ----
function crestRow({ base, w, h, phase, seed }) {
  const rw = rng(seed);
  let body = \`M0 \${H}L0 \${base}\`, lines = '', foam = '';
  const spray = [];
  for (let x0 = phase; x0 < W + 10; ) {
    const cw = w * (0.82 + rw() * 0.36), ch = h * (0.78 + rw() * 0.36);
    const P = (u, v) => pt(x0 + u * cw, base - v * ch);
    body += \`L\${P(0, 0)}C\${P(0.3, 0.05)} \${P(0.44, 1)} \${P(0.62, 1)}C\${P(0.8, 1)} \${P(0.93, 0.8)} \${P(0.86, 0.6)}C\${P(0.82, 0.48)} \${P(0.73, 0.45)} \${P(0.7, 0.53)}C\${P(0.72, 0.3)} \${P(0.86, 0.04)} \${P(1, 0)}\`;
    foam += \`M\${P(0.47, 0.9)}C\${P(0.52, 0.99)} \${P(0.57, 1)} \${P(0.62, 1)}C\${P(0.8, 1)} \${P(0.93, 0.8)} \${P(0.86, 0.6)}C\${P(0.82, 0.48)} \${P(0.73, 0.45)} \${P(0.7, 0.53)}C\${P(0.76, 0.62)} \${P(0.8, 0.76)} \${P(0.68, 0.86)}C\${P(0.6, 0.91)} \${P(0.53, 0.88)} \${P(0.47, 0.9)}Z\`;
    for (let k = 1; k <= 3; k++) {
      const v = 0.86 - k * 0.2;
      lines += \`M\${P(0.1 + k * 0.09, 0.02)}C\${P(0.3 + k * 0.05, 0.08)} \${P(0.4 + k * 0.02, v)} \${P(0.58, v + 0.04)}\`;
    }
    for (let k = 0; k < 5; k++) spray.push([x0 + (0.64 + rw() * 0.3) * cw, base - (1.02 + rw() * 0.25) * ch, 0.7 + rw() * 0.8]);
    x0 += cw;
  }
  return { body: \`\${body}L\${W} \${base}L\${W} \${H}Z\`, lines, foam, spray: dots(spray) };
}
const BACK = crestRow({ base: 290, w: 62, h: 24, phase: -18, seed: 3 });
const FRONT = crestRow({ base: 322, w: 98, h: 40, phase: -46, seed: 9 });

// ---- Sky details ----
const rsk = rng(7);
const STARS = [];
while (STARS.length < 34) {
  const x = rsk() * W, y = rsk() * 180;
  if (x > 188 && y < 112) continue; // keep the cartouche corner clear
  STARS.push([x, y, rsk() < 0.18 ? 1 : 0.55]);
}
const BIRDS = [[36, 66], [48, 60], [53, 71], [64, 64], [75, 57]]
  .map(([x, y], i) => { const s = 2.6 + (i % 2) * 0.6; return \`M\${pt(x - s, y - s * 0.5)}Q\${pt(x - s * 0.4, y - s * 0.6)} \${pt(x, y)}Q\${pt(x + s * 0.4, y - s * 0.6)} \${pt(x + s, y - s * 0.5)}\`; })
  .join('');
// Layered mist bars (kasumi): stepped capsules across the high sky, the low sun's path and the mountain's waist.
const CLOUDS = [
  ...[[10, 40, 112, 6], [40, 45, 70, 4], [96, 30, 64, 4], [-10, 172, 76, 5], [8, 177, 40, 3], [228, 182, 120, 5.5], [262, 187, 60, 3.5]].map(streak),
  ...[[60, 164, 100, 6.5], [86, 171, 124, 6.5], [178, 176, 42, 5]].map(capsule),
].join('');
// Glitter: a column of light on the water under the low sun or the moon.
const rg = rng(31);
const GLITTER = Array.from({ length: 11 }, (_, i) => {
  const y = 3 + i * 4.6 + i * i * 0.12, half = 3 + i * 1.1 + rg() * 3, off = (rg() - 0.5) * 5;
  return \`M\${pt(20 - half + off, y)}h\${r1(half * 2)}v1.1h\${r1(-half * 2)}Z\`;
}).join('');
const rn = rng(41);
const RAIN_LINES = Array.from({ length: 96 }, () => {
  const x = rn() * (W + 60) - 30, y = rn() * H, l = 14 + rn() * 22;
  return \`M\${pt(x, y)}l\${r1(-l * 0.18)} \${r1(l)}\`;
}).join('');

function Layer({ children, opacity, name, vis }) {
  return (
    <svg className="absolute inset-0" viewBox={\`0 0 \${W} \${H}\`} opacityExpr={opacity} vis={vis} name={name}>
      {children}
    </svg>
  );
}
function Sky({ bg, opacity, name }) {
  return <div className="absolute inset-0" style={{ background: bg }} opacityExpr={opacity} name={name} />;
}
function Clouds({ fill, opacity, name }) {
  return <Layer opacity={opacity} name={name}><path d={CLOUDS} fill={fill} /></Layer>;
}
function Glint({ angle, color, opacity, name }) {
  return (
    <svg className="absolute top-[206px] w-[40px] h-[70px]" viewBox="0 0 40 70" xExpr={bodyX(angle, 20)} opacityExpr={opacity} name={name}>
      <path d={GLITTER} fill={color} />
    </svg>
  );
}

export default function Woodblock() {
  return (
    <Widget className="relative overflow-hidden rounded-[28px] bg-[#F3ECDC]" texture="grain" textureAlpha={0.07} touch="open_clock|haptic" name="Woodblock">
      <Global name="seal" type="color" value="#C8432B" label="Sun & Seal" />

      <Sky name="Day Sky" bg="linear-gradient(180deg,#2B5486 0%,#5E89B3 15%,#B6CCD8 40%,#E8E3D0 68%,#F4EAD3 100%)" />
      <Sky name="Dawn Sky" opacity={DAWN} bg="linear-gradient(180deg,#36477A 0%,#8A7EA8 24%,#E0A6A4 50%,#F5CCA8 72%,#F8E2C2 100%)" />
      <Sky name="Dusk Sky" opacity={DUSK} bg="linear-gradient(180deg,#222C57 0%,#684777 22%,#C65E4B 50%,#EB9352 72%,#F6C783 100%)" />
      <Sky name="Night Sky" opacity={NIGHT} bg="linear-gradient(180deg,#070B1F 0%,#101C42 42%,#22325F 70%,#33456F 100%)" />

      <Layer name="Stars" opacity={NIGHT}><path d={dots(STARS)} fill="rgba(244,238,220,0.85)" /></Layer>
      <Layer name="Birds" opacity={DAYLIT}><path d={BIRDS} fill="none" stroke="rgba(32,36,52,0.7)" strokeWidth="1" strokeLinecap="round" /></Layer>

      <div className="absolute size-[30px] rounded-full" style={{ background: 'var(--seal)' }} xExpr={bodyX(SUN_A, SR)} yExpr={bodyY(SUN_A, SR)} name="Sun" />
      <div className="absolute size-[24px] rounded-full" style={{ background: '#F6EFDA', boxShadow: '0 0 18px 6px rgba(246,239,218,0.22)' }} xExpr={bodyX(MOON_A, 12)} yExpr={bodyY(MOON_A, 12)} name="Moon" />

      <Layer name="Mountain">
        <defs>
          <linearGradient id="mtn" gradientUnits="userSpaceOnUse" x1="0" y1="0" x2="0" y2={H}>
            {vstops([[PK.y, '#28466F'], [150, '#45658F'], [182, '#7896B4'], [HY, '#B3C4CF']])}
          </linearGradient>
        </defs>
        <path d={MOUNTAIN} fill="url(#mtn)" />
        <path d={FLANK_SHADE} fill="rgba(20,36,70,0.22)" />
        <path d={RIDGES} fill="none" stroke="rgba(24,44,82,0.26)" strokeWidth="0.8" strokeLinecap="round" />
        <path d={SNOW} fill="#F7F1E3" />
        <path d={SNOW_SHADE} fill="#C6D1DB" />
        <path d={SHORE} fill="#31504B" />
      </Layer>

      <Layer name="Sea">
        <defs>
          <linearGradient id="sea" gradientUnits="userSpaceOnUse" x1="0" y1="0" x2="0" y2={H}>
            {vstops([[HY, '#1F4677'], [216, '#386797'], [250, '#82A3C0'], [290, '#BACBD5'], [H, '#CED9DA']])}
          </linearGradient>
        </defs>
        <rect x="0" y={HY} width={W} height={H - HY} fill="url(#sea)" />
        <path d={RIPPLES} fill="none" stroke="rgba(30,64,110,0.42)" strokeWidth="0.9" strokeLinecap="round" />
        {BOATS.map((b) => <path d={b.hull} fill="#272932" />)}
        {BOATS.map((b) => <path d={b.sail} fill="#EFE6D0" />)}
        <path d={BOATS.map((b) => b.lines).join('')} fill="none" stroke="rgba(39,41,50,0.75)" strokeWidth="0.6" />
      </Layer>

      <Layer name="Waves">
        <path d={BACK.body} fill="#356496" />
        <path d={BACK.lines} fill="none" stroke="rgba(150,184,214,0.55)" strokeWidth="0.8" strokeLinecap="round" />
        <path d={BACK.foam} fill="#F3ECDB" />
        <path d={FRONT.body} fill="#1A3D6B" />
        <path d={FRONT.lines} fill="none" stroke="rgba(120,160,200,0.5)" strokeWidth="1" strokeLinecap="round" />
        <path d={FRONT.foam} fill="#F5EEDD" />
        <path d={BACK.spray + FRONT.spray} fill="#F5EEDD" />
      </Layer>

      <Layer name="Warm Glaze" opacity={WARM}><path d={LAND} fill="rgba(110,44,70,0.22)" /></Layer>
      <Layer name="Night Glaze" opacity={NIGHT}><path d={LAND} fill="rgba(6,11,34,0.62)" /></Layer>

      <Glint name="Sun Glitter" angle={SUN_A} color="#F4A55F" opacity={SUN_GLINT} />
      <Glint name="Moon Glitter" angle={MOON_A} color="rgba(246,239,218,0.72)" opacity={NIGHT} />
      <Layer name="Boat Lamps" opacity={NIGHT}>
        <path d={dots(LAMPS.map(([x, y, r]) => [x, y, r * 2.6]))} fill="rgba(242,178,78,0.25)" />
        <path d={dots(LAMPS)} fill="#F6BE5E" />
      </Layer>

      <Clouds name="Mist" fill="#FAF4E6" />
      <Clouds name="Dawn & Dusk Mist" fill="#F3BB9F" opacity={WARM} />
      <Clouds name="Night Mist" fill="rgba(58,74,118,0.82)" opacity={NIGHT} />

      <Layer name="Rain" vis={RAIN}>
        <rect x="0" y="0" width={W} height={H} fill="rgba(96,108,124,0.2)" />
        <path d={RAIN_LINES} fill="none" stroke="rgba(46,58,80,0.5)" strokeWidth="0.7" strokeLinecap="round" />
      </Layer>

      <div className="absolute left-[200px] top-[16px] w-[120px] h-[86px] rounded-[2px] border border-[#221D18] bg-[#F4EDDC]" name="Cartouche">
        <div className="absolute left-[2px] top-[2px] w-[114px] h-[80px] border border-[rgba(34,29,24,0.32)]" />
        <div className="absolute inset-0" style={{ background: '#1A2142' }} opacityExpr={\`$clamp(\${DARK},0,100)*0.14$\`} />
        <div className="absolute left-0 top-[6px] w-[118px] flex flex-col items-center">
          <div className="font-serif text-[30px] leading-[34px] tracking-tight text-[#1E1A16]">{f('df("HH:mm")')}</div>
          <div className="w-[84px] h-px mt-[2px] mb-[5px] bg-[rgba(34,29,24,0.38)]" />
          <div className="font-mono text-[9.5px] leading-[12px] font-semibold uppercase tracking-[0.16em] text-[#3B342C]">{f('df("EEE d MMM")')}</div>
          <div className="font-serif italic text-[12px] leading-[15px] text-[#5E5447] mt-[2px]">{f('wi(temp)')}° {f('wi(cond)')}</div>
        </div>
      </div>
      <svg className="absolute left-[184px] top-[16px] w-[12px] h-[22px]" viewBox="0 0 12 22" name="Seal">
        <rect x="0" y="0" width="12" height="22" rx="1.2" fill="var(--seal)" />
        <path d="M3.4 3.6h5.2v6.2H3.4zM3.4 6.7h5.2M3.4 12.6h5.2M6 12.6v6.2M3.4 15.7h5.2" fill="none" stroke="#F4EDDC" strokeWidth="1.2" />
      </svg>
    </Widget>
  );
}
`,
  },
  {
    id: "daily_bento",
    name: "Daily",
    w: 336,
    h: 168,
    desc: "Time, date, weather, battery and your next event, above a strip of today's daylight.",
    mode: 'jsx',
    css: '',
    jsx: `// Daily: one calm card for the day: time, weather, battery and the next event, over a live 24-hour strip
// whose night, daylight and elapsed spans, "now" needle and event pip all move with the clock.
const X0 = 16, RW = 304; // strip span: midnight to midnight
const SY = 132, SH = 10; // strip top and height
const T = 'df(H)+df(m)/60';
const hm = (s) => \`(tc(cut,\${s},0,2)+tc(cut,\${s},3,2)/60)\`;
const xAt = (h, shift = 0) => \`$(\${h})/24*\${RW}+\${shift}$\`; // inside the strip
const xAbs = (h, half) => \`$\${X0}+(\${h})/24*\${RW}-\${half}$\`;

// Card-colored cuts that split the strip into 24 hour cells, and a tick under every sixth hour (one path each).
const CUTS = Array.from({ length: 23 }, (_, k) => {
  const x = X0 + ((k + 1) / 24) * RW - 0.9;
  return \`M\${x.toFixed(2)} \${SY - 1}h1.8v\${SH + 2}h-1.8Z\`;
}).join('');
const SIXES = [0, 6, 12, 18, 24].map((h) => \`M\${(X0 + (h / 24) * RW).toFixed(2)} \${SY + SH + 3}V\${SY + SH + 7}\`).join('');

const INK = '#1D1814', MUTED = 'rgba(29,24,20,0.56)', LINE = 'rgba(29,24,20,0.12)', COPPER = '#B8501A';
const NIGHT = '#4A4862', DAY = '#F0D29A', CARD = '#F6F0E6';
const mono = 'font-mono text-[9.5px] font-semibold uppercase tracking-[0.16em]';
const HAS_EVENT = \`tc(len,ci(title))>0\`;
const TIMED = \`\${HAS_EVENT} & ci(count)>0 & tc(len,ci(start))=5 & ci(start)!='All day'\`;
const LOW = \`bi(level)<=20 & bi(charging)=0\`;

function Rule({ className }) {
  return <div className={\`absolute \${className}\`} style={{ background: LINE }} />;
}

// A strip-wide slab whose one edge rides a live hour; the strip's clip trims the rest.
function Span({ x, bg, name }) {
  return <div className="absolute top-0" style={{ left: '0px', width: \`\${RW}px\`, height: \`\${SH}px\`, background: bg }} xExpr={x} name={name} />;
}

export default function Daily() {
  return (
    <Widget
      className="relative overflow-hidden rounded-[28px]"
      style={{ background: 'linear-gradient(180deg,#FBF7F0 0%,#F3ECE0 100%)' }}
      texture="grain"
      textureAlpha={0.03}
      name="Daily"
    >
      <div className="absolute left-[16px] top-[15px] w-[184px] h-[80px]" touch="open_clock|haptic" name="Time">
        <div className={mono} style={{ color: MUTED }}>{f('df("EEEE · MMM d")')}</div>
        <div className="font-serif text-[56px] leading-none tracking-tight mt-[8px]" style={{ color: INK }}>{f('df("HH:mm")')}</div>
      </div>

      <Rule className="left-[208px] top-[16px] w-[1px] h-[82px]" />

      <div className="absolute left-[222px] top-[15px] w-[98px] h-[38px]" touch="refresh|haptic" name="Weather">
        <div className="font-serif text-[24px] leading-none" style={{ color: INK }}>{f('wi(temp)')}</div>
        <div className={\`\${mono} mt-[6px] w-[98px]\`} style={{ color: MUTED }}>{f('tc(ell,wi(cond),11)')}</div>
        <Icon name="$wi(icon)$" strokeWidth={1.8} className="absolute left-[78px] top-[1px] size-[20px]" style={{ color: COPPER }} />
      </div>
      <div
        className="absolute size-[6px] rounded-full"
        style={{ left: '250px', top: '17px', border: \`1.5px solid \${INK}\` }}
        xExpr="$223+tc(len,wi(temp))*13.2-if(wi(temp)<0,4,0)$"
        name="Degree"
      />
      <Rule className="left-[222px] top-[57px] w-[98px] h-[1px]" />
      <div className="absolute left-[222px] top-[63px] w-[98px] h-[36px]" touch="launch_intent:android.intent.action.POWER_USAGE_SUMMARY|haptic" name="Battery">
        <div className="font-serif text-[24px] leading-none" style={{ color: INK }} colorExpr={\`$if(\${LOW}, '#B4321F', '\${INK}')$\`}>
          {f('bi(level)')}%
        </div>
        <div className={\`\${mono} mt-[6px] w-[98px]\`} style={{ color: MUTED }}>{f('if(bi(charging)=1, "Charging", mu(round,bi(temp)) + "°C")')}</div>
        <div className="absolute left-[74px] top-[5px] w-[21px] h-[11px] rounded-[3px]" style={{ border: \`1.2px solid \${INK}\` }} />
        <div className="absolute left-[95px] top-[8.5px] w-[2px] h-[4px] rounded-[1px]" style={{ background: INK }} />
        <Progress
          value="$bi(level)$"
          kind="linear"
          thickness={7}
          roundCap={false}
          fill={\`$if(\${LOW}, '#B4321F', if(bi(charging)=1, '\${COPPER}', '\${INK}'))$\`}
          track="transparent"
          className="absolute left-[77px] top-[7px] w-[15px] h-[7px]"
        />
      </div>

      <div className="absolute left-[16px] top-[109px] w-[304px] h-[14px] flex items-center gap-[8px]" touch="open_calendar|haptic" name="Next Event">
        <div className={mono} style={{ color: COPPER }}>{f(\`if(\${HAS_EVENT}, ci(start), "Free")\`)}</div>
        <div className="text-[12px] font-semibold leading-none" style={{ color: INK }}>{f(\`if(\${HAS_EVENT}, tc(ell,ci(title),30), "Rest of the day")\`)}</div>
      </div>

      <div className="absolute overflow-hidden rounded-[3px]" style={{ left: \`\${X0}px\`, top: \`\${SY}px\`, width: \`\${RW}px\`, height: \`\${SH}px\`, background: DAY }} touch="open_calendar|haptic" name="Day Strip">
        <Span x={xAt(hm('ai(sunrise)'), -RW)} bg={NIGHT} name="Before Sunrise" />
        <Span x={xAt(hm('ai(sunset)'))} bg={NIGHT} name="After Sunset" />
        <Span x={xAt(T, -RW)} bg="rgba(246,240,230,0.64)" name="Elapsed" />
      </div>
      <svg className="absolute inset-0" viewBox="0 0 336 168" name="Hours">
        <path d={CUTS} fill={CARD} />
        <path d={SIXES} stroke="rgba(29,24,20,0.3)" strokeWidth="1" fill="none" />
      </svg>
      <div
        className="absolute size-[8px] rounded-full"
        style={{ left: '0px', top: \`\${SY - 11}px\`, background: COPPER }}
        xExpr={xAbs(hm('ci(start)'), 4)}
        vis={\`$if(\${TIMED} & \${hm('ci(start)')}>=\${T}, 1, 0)$\`}
        name="Event Pip"
      />
      <div
        className="absolute w-[2px] h-[18px] rounded-full"
        style={{ left: '0px', top: \`\${SY - 4}px\`, background: INK }}
        xExpr={xAbs(T, 1)}
        name="Now"
      />
    </Widget>
  );
}
`,
  },
  {
    id: "weather_chart",
    name: "Forecast",
    w: 336,
    h: 168,
    desc: "Today's temperature over a dot chart of the next 12 hours, colored by heat.",
    mode: 'jsx',
    css: '',
    jsx: `// Forecast: the temperature now in big type over a live 12-hour dot-matrix "thermal skyline".
// Each column's height and tint is a wfh() formula; the sky behind it follows the time of day.
const W = 336;
const N = 12, X0 = 18, PITCH = 25;
const WIN_Y = 54, WIN_H = 82; // clipped chart window; columns rise from below its floor
const HOT = 17, COLD = 62; // bead y inside the window for the warmest / coolest hour
const STEP = 4.5; // dot pitch: column tops snap to it so every column shares one matrix
const T = 'df(H)+df(m)/60';

const temp = (i) => \`wfh(\${i},temp)\`;
const ALL = Array.from({ length: N }, (_, i) => temp(i)).join(',');
const MN = \`mu(min,\${ALL})\`;
const MX = \`mu(max,\${ALL})\`;
const SPAN = \`mu(max,5,\${MX}-\${MN})\`; // at least 5° so a flat day stays flat
const beadY = (i) => \`mu(round,(\${COLD}-(\${temp(i)}-\${MN})/\${SPAN}*\${COLD - HOT})/\${STEP})*\${STEP}\`;

// Cool blues through sand to coral, by the hour's own temperature (dots light, bead deep).
const ramp = (t, c) => \`$if(\${t}<=4,'\${c[0]}', \${t}<=11,'\${c[1]}', \${t}<=17,'\${c[2]}', \${t}<=22,'\${c[3]}', \${t}<=27,'\${c[4]}', '\${c[5]}')$\`;
const LIGHT = ['#9DB8E6', '#98C6E2', '#9CD3B9', '#EBC77C', '#F1AB7E', '#EC8E73'];
const DEEP = ['#5F86C9', '#4F98C4', '#4FA884', '#D9A441', '#E58A4E', '#D9654A'];

// One column of halftone dots under a bead, in one path (bead drawn separately for its own color).
const DOTS = Array.from({ length: 16 }, (_, r) => [-2.6, 2.6].map((dx) => {
  const x = 7 + dx, y = 10.5 + r * STEP, rr = 1.55;
  return \`M\${(x - rr).toFixed(2)} \${y}A\${rr} \${rr} 0 1 0 \${(x + rr).toFixed(2)} \${y}A\${rr} \${rr} 0 1 0 \${(x - rr).toFixed(2)} \${y}Z\`;
}).join('')).join('');
const BEAD = 'M3 4A4 4 0 1 0 11 4A4 4 0 1 0 3 4Z';
const RING = \`\${BEAD}M4.7 4A2.3 2.3 0 1 0 9.3 4A2.3 2.3 0 1 0 4.7 4Z\`; // hollow bead for hours after dark
const hourOf = (i) => \`(df(H)+\${i})%24\`;
const hm = (s) => \`(tc(cut,\${s},0,2)+tc(cut,\${s},3,2)/60)\`;
const isDay = (i) => \`\${hourOf(i)}+0.5>=\${hm('ai(sunrise)')} & \${hourOf(i)}+0.5<\${hm('ai(sunset)')}\`;

// Hour ruler under the window: a tick per column, longer every third hour.
const TICKS = Array.from({ length: N }, (_, i) => {
  const x = X0 + PITCH * i + PITCH / 2;
  return \`M\${x} 136V\${i % 3 === 0 ? 141 : 139}\`;
}).join('');

const fade = (stops) => \`$if(\${stops})$\`;
const GOLD = fade(\`\${T}<5,0, \${T}<6.5,((\${T})-5)*66, \${T}<8.5,(8.5-(\${T}))*50, \${T}<16.5,0, \${T}<18.5,((\${T})-16.5)*50, \${T}<20.5,(20.5-(\${T}))*50, 0\`);
const NIGHT = fade(\`\${T}<5,100, \${T}<7,(7-(\${T}))*50, \${T}<18,0, \${T}<20,((\${T})-18)*50, 100\`);

function Sky({ bg, opacity }) {
  return <div className="absolute inset-0" style={{ background: bg }} opacityExpr={opacity} />;
}

// One forecast hour: halftone stem plus a bead (solid by day, hollow after dark), all on one live y.
// Path-level vis inside an <svg> is ignored, so each bead state is its own svg.
function Hour({ i }) {
  const left = \`\${X0 + PITCH * i + PITCH / 2 - 7}px\`;
  const y = \`$\${beadY(i)}-4$\`;
  const box = (h) => ({ left, top: '30px', width: '14px', height: \`\${h}px\` });
  return (
    <>
      <svg className="absolute" style={box(84)} viewBox="0 0 14 84" yExpr={y} name={\`Hour \${i}\`}>
        <path d={DOTS} fill={ramp(temp(i), LIGHT)} />
      </svg>
      <svg className="absolute" style={box(8)} viewBox="0 0 14 8" yExpr={y} vis={\`$if(\${isDay(i)}, 1, 0)$\`} name={\`Day \${i}\`}>
        <path d={BEAD} fill={ramp(temp(i), DEEP)} />
      </svg>
      <svg className="absolute" style={box(8)} viewBox="0 0 14 8" yExpr={y} vis={\`$if(\${isDay(i)}, 0, 1)$\`} name={\`Night \${i}\`}>
        <path d={RING} fill={ramp(temp(i), DEEP)} fillRule="evenodd" />
      </svg>
    </>
  );
}

const mono = 'font-mono text-[9.5px] font-semibold uppercase tracking-[0.16em]';
const INK = '#23303F', MUTED = 'rgba(35,48,63,0.55)';

export default function Forecast() {
  return (
    <Widget className="relative overflow-hidden rounded-[28px]" texture="grain" textureAlpha={0.03} touch="refresh|haptic" name="Forecast">
      <Sky bg="linear-gradient(180deg,#D5E7F7 0%,#EDF3F5 58%,#FBF7EF 100%)" />
      <Sky bg="linear-gradient(180deg,#F4D6C2 0%,#F8E8DB 58%,#FCF5EC 100%)" opacity={GOLD} />
      <Sky bg="linear-gradient(180deg,#D2D5EA 0%,#E3E3EE 58%,#F2EFF1 100%)" opacity={NIGHT} />

      <div className="absolute left-[16px] top-[10px] font-serif text-[46px] leading-none tracking-tight" style={{ color: INK }}>
        {f('wi(temp)')}
      </div>
      <div
        className="absolute size-[9px] rounded-full"
        style={{ left: '66px', top: '17px', border: \`2px solid \${INK}\` }}
        xExpr={\`$18+tc(len,wi(temp))*25.2-if(wi(temp)<0,9,0)$\`}
        name="Degree"
      />
      <div className="absolute left-[98px] top-[19px] flex flex-col gap-[6px]">
        <div className="text-[13px] font-semibold leading-none" style={{ color: INK }}>{f('wi(cond)')}</div>
        <div className={mono} style={{ color: MUTED }}>Feels {f('wi(feels)')}°</div>
      </div>
      <div className="absolute left-[190px] top-[19px] w-[128px] flex flex-col items-end gap-[6px]">
        <div className={mono} style={{ color: MUTED, textAlign: 'right' }}>{f('li(city)')}</div>
        <div className={mono} style={{ color: INK, textAlign: 'right' }}>↑{f('wi(hi)')}° ↓{f('wi(lo)')}°</div>
      </div>

      <div className="absolute overflow-hidden rounded-[1px]" style={{ left: '0px', top: \`\${WIN_Y}px\`, width: \`\${W}px\`, height: \`\${WIN_H}px\` }} vis="$if(wfh(0,temp)='--', 0, 1)$" name="Skyline">
        {Array.from({ length: N }, (_, i) => <Hour i={i} />)}
        {Array.from({ length: N }, (_, i) => (
          <div
            className="absolute font-mono text-[9px] font-semibold"
            style={{ left: \`\${X0 + PITCH * i}px\`, top: '16px', width: \`\${PITCH}px\`, textAlign: 'center', color: i === 0 ? INK : MUTED }}
            yExpr={\`$\${beadY(i)}-17$\`}
            vis={i === 0 ? undefined : \`$if(\${temp(i)}=\${MX} | \${temp(i)}=\${MN}, 1, 0)$\`}
          >
            {f(temp(i))}°
          </div>
        ))}
      </div>

      <svg className="absolute inset-0" viewBox="0 0 336 168" name="Ruler">
        <path d="M0 136H336" stroke="rgba(35,48,63,0.16)" strokeWidth="1" fill="none" />
        <path d={TICKS} stroke="rgba(35,48,63,0.34)" strokeWidth="1" fill="none" />
      </svg>
      {[0, 3, 6, 9].map((i) => (
        <div
          className={mono}
          style={{ position: 'absolute', left: \`\${X0 + PITCH * i - 6}px\`, top: '143px', width: \`\${PITCH + 12}px\`, textAlign: 'center', color: i === 0 ? INK : MUTED }}
        >
          {i === 0 ? 'Now' : f(\`tc(lpad,(df(H)+\${i})%24,2,'0')\`)}
        </div>
      ))}
    </Widget>
  );
}
`,
  },
  {
    id: "precision_dial",
    name: "Precision Dial",
    w: 336,
    h: 168,
    desc: "An analog dial ringed by today's day and night, beside world time, battery and weather.",
    mode: 'jsx',
    css: '',
    jsx: `// Precision Dial: an analog dial ringed by a live 24-hour day/night bezel (today's sunrise to sunset, with a
// marker at the current hour), beside the time and a small table of world time, battery and weather.
const D = 136, X0 = 16, C = D / 2; // dial box, its left/top, its centre (local)
const ACCENT = 'var(--copper)';
const INK = '#1D1814';
const r2 = (v) => Math.round(v * 100) / 100;
const at = (r, a) => [C + Math.cos(a) * r, C + Math.sin(a) * r];
const ang = (i, n) => (i / n) * Math.PI * 2 - Math.PI / 2;

// Live 24-hour maths (decimal hours) for the bezel; 0h sits at the bottom, noon at the top.
const T = '(df(H)+df(m)/60)';
const RISE = '(tc(split,ai(sunrise),":",0)+tc(split,ai(sunrise),":",1)/60)';
const SET = '(tc(split,ai(sunset),":",0)+tc(split,ai(sunset),":",1)/60)';

// Hour batons taper inward; 12 o'clock is doubled. Minute ticks sit in one stroked path.
function baton(i, off = 0) {
  const a = ang(i, 12), n = [-Math.sin(a), Math.cos(a)];
  const p = (r, w) => at(r, a).map((v, k) => v + n[k] * (w + off));
  const pts = [p(56.5, 1.35), p(45, 0.8), p(45, -0.8), p(56.5, -1.35)];
  return \`M\${pts.map(([x, y]) => \`\${r2(x)} \${r2(y)}\`).join('L')}Z\`;
}
const BATONS = Array.from({ length: 12 }, (_, i) => (i === 0 ? baton(0, -2.1) + baton(0, 2.1) : baton(i))).join('');
const MINUTES = Array.from({ length: 60 }, (_, i) => {
  if (i % 5 === 0) return '';
  const a = ang(i, 60), [x0, y0] = at(53.6, a), [x1, y1] = at(56.6, a);
  return \`M\${r2(x0)} \${r2(y0)}L\${r2(x1)} \${r2(y1)}\`;
}).join('');
const HOURS24 = Array.from({ length: 24 }, (_, h) => {
  const a = (90 + h * 15) * (Math.PI / 180), [x, y] = at(64, a), r = h % 6 === 0 ? 1.3 : 0.75;
  return \`M\${r2(x - r)} \${r2(y)}a\${r} \${r} 0 1 0 \${2 * r} 0a\${r} \${r} 0 1 0 \${-2 * r} 0Z\`;
}).join('');

function Dial() {
  const box = { left: \`\${X0}px\`, top: \`\${X0}px\`, width: \`\${D}px\`, height: \`\${D}px\` };
  return (
    <>
      <div className="absolute rounded-full" style={{ ...box, background: '#ECDFC3', boxShadow: '0 1px 0 rgba(255,255,255,0.8), 0 2px 8px rgba(70,50,30,0.12)' }} name="Day Bezel" />
      <div className="absolute" style={box} rot={\`$90+\${SET}*15$\`} name="Night Arc">
        <Progress
          value={\`$(24-\${SET}+\${RISE})/24*100$\`}
          kind="arc"
          start={0}
          sweep={360}
          thickness={8}
          roundCap={false}
          fill="#2B3148"
          track="transparent"
          className="absolute inset-0"
        />
      </div>
      <svg className="absolute" style={box} viewBox={\`0 0 \${D} \${D}\`} name="Hours">
        <path d={HOURS24} fill="#B09C79" />
      </svg>
      <div
        className="absolute rounded-full"
        style={{
          left: \`\${X0 + 8.5}px\`, top: \`\${X0 + 8.5}px\`, width: \`\${D - 17}px\`, height: \`\${D - 17}px\`,
          background: 'conic-gradient(#FBF8F1 0deg,#FFFDF8 45deg,#F5F0E6 135deg,#FFFDF8 225deg,#F5F0E6 315deg,#FBF8F1 360deg)',
          boxShadow: '0 0 0 1px rgba(29,24,20,0.12)',
        }}
        name="Face"
      />
      <svg className="absolute" style={box} viewBox={\`0 0 \${D} \${D}\`} name="Indices">
        <path d={MINUTES} fill="none" stroke="rgba(29,24,20,0.42)" strokeWidth="0.7" strokeLinecap="round" />
        <path d={BATONS} fill={INK} />
      </svg>
      <div className="absolute" style={box} rot={\`$\${T}*15$\`} name="Now">
        <div className="absolute size-[8px] rounded-full" style={{ left: \`\${C - 4}px\`, top: \`\${C + 64 - 4}px\`, background: ACCENT, boxShadow: '0 0 0 1.5px #FBF8F1' }} />
      </div>
      <Clock
        kind="minimal"
        live
        showSec
        dial="transparent"
        tick="transparent"
        hand={INK}
        accent={ACCENT}
        data-brand=""
        data-show-date="false"
        className="absolute left-[8px] top-[8px] size-[152px]"
        name="Hands"
      />
    </>
  );
}

function Row({ label, value, last }) {
  return (
    <div className={\`flex items-center justify-between h-[22px] \${last ? '' : 'border-b border-[rgba(29,24,20,0.12)]'}\`}>
      <span className="w-[92px] truncate font-mono text-[9.5px] font-semibold uppercase tracking-[0.16em] text-[#7A6D5E]">{label}</span>
      <span className="font-mono text-[12px] font-semibold text-[#1D1814]">{value}</span>
    </div>
  );
}

export default function PrecisionDial() {
  return (
    <Widget className="relative overflow-hidden rounded-[28px] bg-[#F4EEE3]" texture="grain" textureAlpha={0.03} touch="open_clock|haptic" name="Precision Dial">
      <Global name="copper" type="color" value="#C2541B" label="Seconds & Now" />
      <Global name="city" type="tz" label="World City" value="TYO" options={['BLR', 'NYC', 'LON', 'TYO', 'SFO']} />
      <Dial />
      <div className="absolute left-[176px] top-[17px] w-[144px] flex flex-col">
        <div className="font-mono text-[9.5px] font-semibold uppercase tracking-[0.18em] text-[#7A6D5E]">{f('df("EEE · MMM d")')}</div>
        <div className="font-serif text-[40px] leading-[40px] tracking-tight text-[#1D1814] mt-[4px]">{f('df("HH:mm")')}</div>
      </div>
      <div className="absolute left-[176px] top-[84px] w-[144px] flex flex-col">
        <Row label={f('gv(city)')} value={f('tz(gv(city), time)')} />
        <Row label={f('if(bi(charging)=1,"Charging","Battery")')} value={\`\${f('bi(level)')}%\`} />
        <Row label={f('wi(cond)')} value={\`\${f('wi(temp)')}°\`} last />
      </div>
    </Widget>
  );
}
`,
  },
  {
    id: "now_playing",
    name: "Now Playing",
    w: 336,
    h: 92,
    desc: "A slim strip with your song and its waveform filling in as it plays.",
    mode: 'jsx',
    css: '',
    jsx: `// Now Playing: a slim strip whose hero is a waveform generated at compile time; the part already played
// is inked in live, up to the song's position, through a clip window that slides with mi(percent).
const W = 336, H = 92;
const KEY = { x: 16, y: 24, d: 44 };
const WAVE = { x: 76, y: 50, w: 244, h: 26 }; // waveform box
const BAR = 2, PITCH = 3.6;

// Gradient angles are not converted from CSS degrees by the compiler, so use direction keywords.
const BG = 'linear-gradient(to right,#F3A487 0%,#F8C5B0 100%)';
const INK = '#2B1419';
const MUTED = 'rgba(43,20,25,0.62)';
const SOFT = 'rgba(43,20,25,0.2)';
const GLOW = '#FBE3D8';

function rng(seed) {
  let s = seed;
  return () => ((s = (s * 16807) % 2147483647) / 2147483647);
}

// A song-shaped envelope (intro, verse, chorus, bridge, chorus, outro) times seeded jitter, lightly smoothed.
const random = rng(41);
const COUNT = Math.floor((WAVE.w - BAR) / PITCH) + 1;
const SECTIONS = [[0, 0.3], [0.08, 0.55], [0.3, 0.95], [0.5, 0.6], [0.62, 1], [0.86, 0.75], [0.95, 0.25], [1, 0.12]];
const envelope = (t) => {
  for (let i = 1; i < SECTIONS.length; i++) {
    const [t1, v1] = SECTIONS[i];
    const [t0, v0] = SECTIONS[i - 1];
    if (t <= t1) return v0 + (v1 - v0) * ((t - t0) / (t1 - t0));
  }
  return SECTIONS[SECTIONS.length - 1][1];
};
const raw = Array.from({ length: COUNT }, (_, i) => envelope(i / (COUNT - 1)) * (0.45 + 0.55 * random()));
const amps = raw.map((v, i) => (v * 2 + (raw[i - 1] ?? v) + (raw[i + 1] ?? v)) / 4);
const mid = WAVE.h / 2;
// One stroked line per bar with round caps: 2 path ops each, all bars in a single layer.
const WAVE_D = amps
  .map((a, i) => {
    const x = (BAR / 2 + i * PITCH).toFixed(2);
    const half = Math.max(0.6, a * (mid - BAR / 2));
    return \`M\${x} \${(mid - half).toFixed(2)}V\${(mid + half).toFixed(2)}\`;
  })
  .join('');

function Wave({ color }) {
  return (
    <svg className="absolute block" style={{ left: '0px', top: '0px', width: \`\${WAVE.w}px\`, height: \`\${WAVE.h}px\` }} viewBox={\`0 0 \${WAVE.w} \${WAVE.h}\`}>
      <path d={WAVE_D} fill="none" stroke={color} strokeWidth={BAR} strokeLinecap="round" />
    </svg>
  );
}

const PCT = (k) => \`mi(percent)*\${(k / 100).toFixed(4)}\`;

export default function NowPlaying() {
  return (
    <Widget className="relative overflow-hidden rounded-[24px]" style={{ background: BG }} texture="grain" textureAlpha={0.04} touch="media:toggle" name="Now Playing">
      {/* Play / pause key */}
      <div
        className="absolute rounded-full"
        style={{ left: \`\${KEY.x}px\`, top: \`\${KEY.y}px\`, width: \`\${KEY.d}px\`, height: \`\${KEY.d}px\`, background: INK, boxShadow: '0 4px 10px rgba(90,30,20,0.22)' }}
        touch="media:toggle|haptic"
        name="Play Pause"
      >
        <svg className="absolute block size-[14px]" style={{ left: '15px', top: '15px' }} viewBox="0 0 14 14" vis="$if(mi(playing)=1, 1, 0)$">
          <path d="M2.8 1.5h3v11h-3ZM8.2 1.5h3v11h-3Z" fill={GLOW} />
        </svg>
        <svg className="absolute block size-[14px]" style={{ left: '16px', top: '15px' }} viewBox="0 0 14 14" vis="$if(mi(playing)=1, 0, 1)$">
          <path d="M2.6 1.2v11.6L12.4 7Z" fill={GLOW} />
        </svg>
      </div>

      {/* Title and artist */}
      <div
        className="absolute font-serif text-[17px] leading-none tracking-tight"
        style={{ left: \`\${WAVE.x}px\`, top: '17px', width: '150px', height: '22px', color: INK }}
        fit
      >
        {f('mi(title)')}
      </div>
      <div
        className="absolute font-mono text-[9.5px] font-semibold uppercase tracking-[0.16em] text-right"
        style={{ left: '232px', top: '22px', width: '88px', height: '12px', color: MUTED }}
        fit
      >
        {f('mi(artist)')}
      </div>

      {/* Waveform: the whole song, then the played part through a window that slides with the position */}
      <div
        className="absolute"
        style={{ left: \`\${WAVE.x}px\`, top: \`\${WAVE.y}px\`, width: \`\${WAVE.w}px\`, height: \`\${WAVE.h}px\` }}
        opacityExpr="$if(mi(state)='STOPPED', 40, 100)$"
        name="Waveform"
      >
        <Wave color={SOFT} />
      </div>
      <div
        className="absolute overflow-hidden rounded-[1px]"
        style={{ left: \`\${WAVE.x - WAVE.w}px\`, top: \`\${WAVE.y}px\`, width: \`\${WAVE.w}px\`, height: \`\${WAVE.h}px\` }}
        xExpr={\`$\${WAVE.x - WAVE.w}+\${PCT(WAVE.w)}$\`}
        opacityExpr="$if(mi(playing)=1, 100, 55)$"
        name="Played"
      >
        <div className="absolute" style={{ left: \`\${WAVE.w}px\`, top: '0px', width: \`\${WAVE.w}px\`, height: \`\${WAVE.h}px\` }} xExpr={\`$\${WAVE.w}-\${PCT(WAVE.w)}$\`}>
          <Wave color={INK} />
        </div>
      </div>
    </Widget>
  );
}
`,
  },
  {
    id: "battery_tile",
    name: "Battery",
    w: 168,
    h: 168,
    desc: "Your charge as liquid in a glass cell: coral when low, green with bubbles when charging.",
    mode: 'jsx',
    css: '',
    jsx: `// Battery: the tile is a glass cell and the charge is liquid in it, rising and falling with bi(level).
// Waves, graduations and bubbles are generated here; the surface height, tint and state are live formulas.
const S = 168;
const FULL = 14, EMPTY = 154; // surface y at 100% and 0%
const LV = 'bi(level)';
const SURF = \`\${EMPTY}-\${LV}*\${(EMPTY - FULL) / 100}\`;
const LOW = \`\${LV}<=20 & bi(charging)=0\`;

// Liquid body with a sine surface along its top edge, closed far below the tile floor.
function wave(amp, periods, phase) {
  const pts = Array.from({ length: 29 }, (_, i) => {
    const x = (i / 28) * S;
    return \`\${x.toFixed(1)} \${(6 + amp * Math.sin((x / S) * Math.PI * 2 * periods + phase)).toFixed(2)}\`;
  });
  return \`M0 200L\${pts.join('L')}L\${S} 200Z\`;
}
const BACK = wave(2.6, 1.5, 1.9);
const FRONT = wave(2.2, 1.25, 0);
const CREST = \`M\${Array.from({ length: 29 }, (_, i) => {
  const x = (i / 28) * S;
  return \`\${x.toFixed(1)} \${(6 + 2.2 * Math.sin((x / S) * Math.PI * 2 * 1.25)).toFixed(2)}\`;
}).join('L')}\`;

// Graduations up the right wall: every 10%, long at 50 and 100.
const TICKS = Array.from({ length: 11 }, (_, k) => {
  const y = EMPTY - k * (EMPTY - FULL) / 10;
  return \`M\${k % 5 === 0 ? 141 : 146} \${y.toFixed(1)}H152\`;
}).join('');

// Rising bubbles, one path (deterministic so every compile matches).
function rng(seed) {
  let s = seed;
  return () => ((s = (s * 16807) % 2147483647) / 2147483647);
}
const rand = rng(11);
const BUBBLES = Array.from({ length: 13 }, () => {
  const x = 22 + rand() * 110, y = 4 + rand() * 120, r = 0.9 + rand() * 1.9;
  return \`M\${(x - r).toFixed(2)} \${y.toFixed(2)}A\${r.toFixed(2)} \${r.toFixed(2)} 0 1 0 \${(x + r).toFixed(2)} \${y.toFixed(2)}A\${r.toFixed(2)} \${r.toFixed(2)} 0 1 0 \${(x - r).toFixed(2)} \${y.toFixed(2)}Z\`;
}).join('');

const tint = (charge, low, calm) => \`$if(bi(charging)=1,'\${charge}', \${LV}<=20,'\${low}', '\${calm}')$\`;
const INK = '#1E2B2E';
const mono = 'font-mono text-[9.5px] font-semibold uppercase tracking-[0.16em]';

export default function Battery() {
  return (
    <Widget
      className="relative overflow-hidden rounded-[28px]"
      style={{ background: 'linear-gradient(180deg,#FBF9F5 0%,#F1EEE8 100%)' }}
      texture="grain"
      textureAlpha={0.03}
      touch="launch_intent:android.intent.action.POWER_USAGE_SUMMARY|haptic"
      name="Battery"
    >
      <svg className="absolute" style={{ left: '0px', top: '60px', width: \`\${S}px\`, height: '200px' }} viewBox={\`0 0 \${S} 200\`} yExpr={\`$\${SURF}-8$\`} name="Back Wave">
        <path d={BACK} fill={tint('#C4EBCB', '#F8CDBF', '#C6E2EA')} />
      </svg>
      <svg className="absolute" style={{ left: '0px', top: '60px', width: \`\${S}px\`, height: '200px' }} viewBox={\`0 0 \${S} 200\`} yExpr={\`$\${SURF}-6$\`} name="Liquid">
        <defs>
          <linearGradient id="liquid" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stopColor={tint('#9ADDAA', '#F4A38D', '#9CCFDB')} />
            <stop offset="75%" stopColor={tint('#5FBF83', '#E0705A', '#5FA8BD')} />
          </linearGradient>
        </defs>
        <path d={FRONT} fill="url(#liquid)" />
        <path d={CREST} fill="none" stroke="rgba(255,255,255,0.75)" strokeWidth="1" />
      </svg>
      <svg className="absolute" style={{ left: '0px', top: '60px', width: \`\${S}px\`, height: '130px' }} viewBox={\`0 0 \${S} 130\`} yExpr={\`$\${SURF}+6$\`} vis="$bi(charging)$" name="Bubbles">
        <path d={BUBBLES} fill="rgba(255,255,255,0.7)" />
      </svg>

      <svg className="absolute inset-0" viewBox={\`0 0 \${S} \${S}\`} name="Graduations">
        <path d={TICKS} stroke="rgba(30,43,46,0.3)" strokeWidth="1" fill="none" />
      </svg>

      <div className={\`absolute left-[16px] top-[16px] w-[110px] \${mono}\`} style={{ color: 'rgba(30,43,46,0.6)' }}>
        {f('if(bi(charging)=1, "Charging", "Battery")')}
      </div>
      <svg className="absolute left-[122px] top-[13px] w-[12px] h-[16px]" viewBox="0 0 12 16" vis="$bi(charging)$" name="Bolt">
        <path d="M7.4 0.6L1 9.2H5.6L4.4 15.4L11 6.6H6.4Z" fill={INK} />
      </svg>
      <div
        className="absolute left-[14px] top-[34px] w-[150px] h-[60px] whitespace-nowrap font-serif text-[58px] leading-none tracking-tight"
        fit="false"
        style={{ color: INK }}
        colorExpr={\`$if(\${LOW}, '#B4321F', '\${INK}')$\`}
      >
        {f(LV)}<sup>[size=0.6]%[/size]</sup>
      </div>
      <div className={\`absolute left-[16px] top-[138px] w-[120px] \${mono}\`} style={{ color: INK }} colorExpr={\`$if(\${LOW}, '#B4321F', '\${INK}')$\`}>
        {f(\`if(bi(charging)=1, if(tc(len,bi(eta))>0, "Full in " + bi(eta), "Charging"), \${LV}<=20, "Low", mu(round,bi(temp)) + "°C" + if(tc(len,bi(health))>2, " · " + bi(health), ""))\`)}
      </div>
    </Widget>
  );
}
`,
  },
  {
    id: "braun_watch",
    name: "Watch",
    w: 168,
    h: 168,
    desc: "A quiet analog watch face with one yellow seconds hand.",
    mode: 'jsx',
    css: '',
    jsx: `// Watch: a quiet industrial clock face that fills its 2x2 tile. The minute track and numerals follow a
// generated squircle; the hands are the native live <Clock>, with one yellow seconds hand as the accent.
const S = 168, C = S / 2;
const ACCENT = '#F2B300';
const r2 = (v) => Math.round(v * 100) / 100;
// Distance from the centre to a squircle |x|^n + |y|^n = a^n along angle t.
const sq = (a, t, n = 4.2) => a / Math.pow(Math.pow(Math.abs(Math.cos(t)), n) + Math.pow(Math.abs(Math.sin(t)), n), 1 / n);
const at = (r, t) => [C + Math.cos(t) * r, C + Math.sin(t) * r];
const ang = (i, n) => (i / n) * Math.PI * 2 - Math.PI / 2;
const TRACK = 70; // outer edge of the minute track
const tick = (i, len) => {
  const t = ang(i, 60), r = sq(TRACK, t);
  const [x0, y0] = at(r - len, t), [x1, y1] = at(r, t);
  return \`M\${r2(x0)} \${r2(y0)}L\${r2(x1)} \${r2(y1)}\`;
};
const MINOR = Array.from({ length: 60 }, (_, i) => (i % 5 ? tick(i, 4) : '')).join('');
const MAJOR = Array.from({ length: 12 }, (_, i) => tick(i * 5, 8.5)).join('');
const FRAME = \`M\${Array.from({ length: 96 }, (_, i) => { const t = ang(i, 96); return at(sq(TRACK + 3.5, t), t).map(r2).join(' '); }).join('L')}Z\`;
const NUMERALS = Array.from({ length: 12 }, (_, i) => {
  const t = ang(i + 1, 12), [x, y] = at(sq(53, t, 3.6), t);
  return { n: i + 1, x, y };
});

export default function Watch() {
  return (
    <Widget
      className="relative overflow-hidden rounded-[30px]"
      style={{
        background: 'conic-gradient(#F3F1EC 0deg,#FAF9F6 45deg,#EFECE6 135deg,#FAF9F6 225deg,#EFECE6 315deg,#F3F1EC 360deg)',
        boxShadow: 'inset 0 1px 0 rgba(255,255,255,0.9), inset 0 0 0 1px rgba(60,50,40,0.08)',
      }}
      touch="open_clock|haptic"
      name="Watch"
    >
      <svg className="absolute inset-0" viewBox={\`0 0 \${S} \${S}\`} name="Minute Track">
        <path d={MINOR} fill="none" stroke="rgba(30,28,26,0.48)" strokeWidth="0.8" strokeLinecap="round" />
        <path d={MAJOR} fill="none" stroke="#1E1C1A" strokeWidth="1.8" strokeLinecap="round" />
        <path d={FRAME} fill="none" stroke="rgba(30,28,26,0.14)" strokeWidth="0.6" />
      </svg>
      {NUMERALS.map(({ n, x, y }) => (
        <div
          className="absolute flex items-center justify-center text-[12px] font-medium leading-none text-[#1E1C1A]"
          style={{ left: \`\${r2(x - 10)}px\`, top: \`\${r2(y - 7)}px\`, width: '20px', height: '14px' }}
        >
          {n}
        </div>
      ))}
      <Clock
        kind="minimal"
        live
        showSec
        dial="transparent"
        tick="transparent"
        hand="#1E1C1A"
        accent={ACCENT}
        data-brand=""
        data-show-date="false"
        className="absolute left-[1px] top-[1px] size-[166px]"
        name="Hands"
      />
    </Widget>
  );
}
`,
  },
  {
    id: "calendar_habits",
    name: "Calendar",
    w: 336,
    h: 320,
    desc: "This month with today circled, your next event and your habit streak.",
    mode: 'jsx',
    css: '',
    jsx: `// Calendar: this month as a printed wall calendar. Every day cell is a live formula (past days fade,
// today is circled in red, this week is banded), with the next event and a habit streak beneath.
const X0 = 18, GW = 300, COL = GW / 7;
const GRID_Y = 80, GH = 150, CELL_H = 24, DOT = 26;
const PAPER = '#FAF6EF', INK = '#211C18', MUTED = '#AEA598', LABEL = '#857B6E', ACCENT = '#D3402B';
const r = (n) => Math.round(n * 100) / 100;

// Live date maths, evaluated on the phone. Rows stretch so 4-, 5- and 6-week months all fill the grid.
const LEAD = '((df(f)-df(d)+35)%7)'; // blank cells before the 1st (Monday-first)
const ROW_H = \`(\${GH}/floor((\${LEAD}+df(o)+6)/7))\`;
const TODAY_ROW = \`floor((df(d)-1+\${LEAD})/7)\`;
const rowTop = (row) => \`\${GRID_Y}+\${row}*\${ROW_H}+(\${ROW_H}-\${CELL_H})/2\`;
const dayAt = (i) => \`(\${i}+1-\${LEAD})\`;

function Mono({ children, color = LABEL, className = '', style = {} }) {
  return (
    <div className={\`font-mono text-[9.5px] font-semibold uppercase tracking-[0.18em] \${className}\`} style={{ color, ...style }}>
      {children}
    </div>
  );
}

function Day({ i }) {
  const n = dayAt(i);
  const col = i % 7, row = Math.floor(i / 7);
  return (
    <div className="absolute text-center text-[13px] font-semibold"
      style={{ left: \`\${r(X0 + col * COL)}px\`, top: \`\${GRID_Y + row * CELL_H}px\`, width: \`\${r(COL)}px\`, height: \`\${CELL_H}px\`, lineHeight: \`\${CELL_H}px\` }}
      yExpr={\`$\${rowTop(row)}$\`}
      colorExpr={\`$if(\${n}=df(d), "#FFFFFF", if(\${n}<df(d), "\${MUTED}", "\${INK}"))$\`}>
      {\`$if(\${n}>=1 & \${n}<=df(o), \${n}, "")$\`}
    </div>
  );
}

export default function CalendarMonth() {
  return (
    <Widget className="relative overflow-hidden rounded-[28px]" style={{ background: PAPER }} texture="grain" textureAlpha={0.03} touch="open_calendar" name="Calendar">
      <div className="absolute flex items-baseline justify-between" style={{ left: \`\${X0}px\`, top: '18px', width: \`\${GW}px\`, height: '34px' }}>
        <div className="font-serif text-[30px] leading-none tracking-tight" style={{ color: INK }}>{f('df("MMMM")')}</div>
        <Mono>{f('df("yyyy")')}</Mono>
      </div>

      {['M', 'T', 'W', 'T', 'F', 'S', 'S'].map((d, c) => (
        <Mono color={c >= 5 ? ACCENT : LABEL} className="absolute text-center" style={{ left: \`\${r(X0 + c * COL)}px\`, top: '62px', width: \`\${r(COL)}px\` }}>{d}</Mono>
      ))}

      <div className="absolute rounded-[8px]" style={{ left: \`\${X0}px\`, top: \`\${GRID_Y}px\`, width: \`\${GW}px\`, height: \`\${CELL_H}px\`, background: 'rgba(211,64,43,0.08)' }}
        yExpr={\`$\${rowTop(TODAY_ROW)}$\`} name="This Week" />
      <div className="absolute rounded-full" style={{ left: \`\${X0}px\`, top: \`\${GRID_Y}px\`, width: \`\${DOT}px\`, height: \`\${DOT}px\`, background: ACCENT }}
        xExpr={\`$\${r(X0 + COL / 2 - DOT / 2)}+(df(f)-1)*\${r(COL)}$\`}
        yExpr={\`$\${rowTop(TODAY_ROW)}-\${(DOT - CELL_H) / 2}$\`} name="Today" />

      {Array.from({ length: 42 }, (_, i) => <Day i={i} />)}

      <div className="absolute" style={{ left: \`\${X0}px\`, top: '240px', width: \`\${GW}px\`, height: '1px', background: 'rgba(33,28,24,0.14)' }} />

      <div className="absolute" style={{ left: \`\${X0}px\`, top: '252px', width: '170px', height: '50px' }} name="Next Event">
        <div className="flex gap-[8px]">
          <Mono color={ACCENT}>Next</Mono>
          <Mono color={INK}>{f('ci(start,0)')}</Mono>
        </div>
        <div className="mt-[7px] w-[170px] text-[13px] font-semibold leading-none truncate" style={{ color: INK }}>{f('if(ci(title,0)="", "Nothing ahead", ci(title,0))')}</div>
        <Mono className="mt-[7px] w-[170px] truncate">{f('ci(loc,0)')}</Mono>
      </div>

      <div className="absolute" style={{ left: '206px', top: '252px', width: '112px', height: '50px' }} touch="counter_step:habit:1|haptic" name="Habit">
        <div className="flex items-baseline justify-end gap-[6px]">
          <div className="font-serif text-[30px] leading-none" style={{ color: INK }}>{f('st(streak,habit)')}</div>
          <Mono>Day streak</Mono>
        </div>
        <Progress value="$st(counter,habit)$" kind="dots" min={0} max={7} segments={7} gap={0} thickness={8} dotSeries="counter.week:habit" fill={ACCENT} track="#E8E1D5"
          className="absolute left-0 top-[36px] w-[112px] h-[10px]" />
      </div>
    </Widget>
  );
}
`,
  },
  {
    id: "daybloom",
    name: "Daybloom",
    w: 380,
    h: 216,
    desc: "A live month calendar beside today’s Todoist tasks. Scroll the list on Android 12+ and tap a task to open it. Requires a Todoist API token.",
    mode: 'jsx',
    portableLink: true,
    css: '',
    jsx: `
const box = (x,y,w,h) => ({position:'absolute',left:x+'px',top:y+'px',width:w+'px',height:h+'px'});
const sample = {results: ['Pick up film','Send the mockups','Water the basil','Book train tickets','Call Amma'].map(content => ({content}))};

export default function Daybloom() {
  return (
    <Widget className="relative rounded-[30px] bg-[#fffaf1] text-[#302051]">
      <Api id="daytasks" url="https://api.todoist.com/api/v1/tasks/filter?query=today" headers={['Authorization']} sample={sample} />
      <div style={box(6,6,184,204)} className="bg-[#e2d7ff] rounded-[25px]" touch="open_calendar">
        <div style={box(15,16,130,28)} className="text-[18px] font-extrabold">{f('df("MMMM")')}</div>
        <svg style={box(138,11,36,36)} viewBox="0 0 36 36">
          <path fill="#ff844f" d="M18 0L22 7L30 4L29 13L36 18L29 22L31 31L22 29L18 36L13 29L5 31L7 22L0 18L7 13L5 5L14 7Z"/>
          <path fill="#302051" d="M13 12h2v5h-2zM21 12h2v5h-2zM11 19Q18 27 25 19Q18 32 11 19Z"/>
        </svg>
        <Calendar header={false} accent="#6033cc" todayText="#ffffff" weekend="#824466" style={box(7,51,170,146)} />
      </div>
      <div style={box(207,22,120,28)} className="text-[18px] font-extrabold">Today</div>
      <div touch="refresh" style={box(333,17,32,32)} className="rounded-full bg-[#ffca84] text-center text-[22px] font-bold">↻</div>
      <Each from="api.daytasks.results" scroll dir="v" limit={24} gap={0} style={box(204,57,164,144)}>
        <div touch="open_url:https://app.todoist.com/app/task/{{ item.id }}" className="relative w-[164px] h-[36px]">
          <div style={{...box(3,10,15,15),border:'2px solid #8257d9'}} className="rounded-full" />
          <div style={box(26,9,137,18)} className="text-[13px] font-semibold truncate">{'{{ item.content }}'}</div>
          <div style={box(26,35,130,1)} className="bg-[#ede4da]" />
        </div>
      </Each>
    </Widget>
  );
}
`,
  },
  {
    id: "hn_list",
    name: "Hacker News",
    w: 336,
    h: 168,
    desc: "The top Hacker News stories as a ranked newspaper column.",
    mode: 'jsx',
    css: '',
    jsx: `// Hacker News: the front page as a newspaper column. Ranked headlines from the \`hn\` API, each
// ruled off by a hairline whose orange share is the story's points; tap a story to open it.
const W = 336, H = 168;
const X0 = 16, X1 = 320, CW = X1 - X0;
const PAPER = '#F4EEE3', INK = '#1E1A16', MUTED = '#8C8273', ACCENT = '#E4590F';
const ROW = 38;

// Masthead double rule: a heavy line over a hairline, as on a broadsheet.
const RULE = \`M\${X0} 31H\${X1}V32.6H\${X0}ZM\${X0} 34.4H\${X1}V35H\${X0}Z\`;

function Mono({ children, color = MUTED, className = '' }) {
  return (
    <div className={\`font-mono text-[9.5px] font-semibold uppercase tracking-[0.18em] \${className}\`} style={{ color }}>
      {children}
    </div>
  );
}

export default function HackerNews() {
  return (
    <Widget className="relative overflow-hidden rounded-[28px]" style={{ background: PAPER }} texture="grain" textureAlpha={0.04} touch="open_url:https://news.ycombinator.com" name="Hacker News">
      <div className="absolute flex items-center justify-between" style={{ left: \`\${X0}px\`, top: '14px', width: \`\${CW}px\`, height: '14px' }} touch="api_call:hn; refresh|haptic" name="Masthead">
        <Mono color={INK} className="w-[150px]">Hacker News</Mono>
        <Mono className="w-[130px] text-right">{f('df("EEE d MMM")')}  ↻</Mono>
      </div>
      <svg className="absolute inset-0" viewBox={\`0 0 \${W} \${H}\`} name="Rule">
        <path d={RULE} fill={INK} />
      </svg>

      {/* scroll: per-row open_url taps resolve {{ item.* }} only in the API 31+ ListView path; 3 rows fill it exactly. */}
      <Each from="api.hn.items" limit={3} scroll dir="v" gap={0} className="absolute" style={{ left: \`\${X0}px\`, top: '40px', width: \`\${CW}px\`, height: \`\${ROW * 3}px\` }} name="Stories">
        <div className="relative" style={{ width: \`\${CW}px\`, height: \`\${ROW}px\` }} touch="open_url:{{ item.url }}">
          <div className="absolute left-0 top-[0px] w-[24px] font-serif text-[30px] leading-none" style={{ color: ACCENT }}>{'{{ index1 }}'}</div>
          <div className="absolute left-[30px] top-[4px] w-[274px] text-[12.5px] font-semibold leading-none truncate" style={{ color: INK }}>{'{{ item.title }}'}</div>
          <div className="absolute left-[30px] top-[21px] w-[274px] flex justify-between">
            <Mono>{'{{ item.domain }}'}</Mono>
            <Mono>{'{{ item.points | compact }}'} pts</Mono>
          </div>
          <Progress value="{{ item.points }}" kind="linear" min={0} max={1500} thickness={1.25} fill={ACCENT} track="rgba(30,26,22,0.16)" className="absolute left-[30px] top-[35px] w-[274px] h-[2px]" />
        </div>
      </Each>
    </Widget>
  );
}
`,
  },
  {
    id: "github_api",
    name: "GitHub",
    w: 336,
    h: 168,
    desc: "A repository's stars and forks under half a year of contributions.",
    mode: 'jsx',
    css: '',
    jsx: `// GitHub: a repository at a glance. The last half year of commits as the hero grid (weeks run left
// to right, Sunday on top, today ringed), with stars and forks live from the \`github\` API.
const X0 = 16, CW = 304;
const COLS = 26, ROWS = 7, GAP = 2.5;
const CELL = (CW - GAP * (COLS - 1)) / COLS; // square cells that fill the column exactly
const PITCH = CELL + GAP;
const GRID_Y = 34, GRID_H = CELL * ROWS + GAP * (ROWS - 1);
const LAST_X = X0 + (COLS - 1) * PITCH;
const PAPER = '#F5F3EC', INK = '#1C2024', MUTED = '#7A7F86', EMPTY = '#E6E2D6', ACCENT = '#22863A';
const r = (n) => Math.round(n * 100) / 100;
const ROW = '(df(f)%7)'; // today's row: 0 = Sunday ... 6 = Saturday, the order of GitHub's \`days\`
const REPO = 'krishnanunnir/vulcan-launcher';

// Preview data in the shape of GitHub's stats/commit_activity: 52 weeks, oldest first, days Sun..Sat.
let seed = 7;
const rand = () => (seed = (seed * 16807) % 2147483647) / 2147483647;
const WEEKS = Array.from({ length: 52 }, (_, w) => {
  const quiet = w % 9 === 4;
  const days = Array.from({ length: 7 }, (_, d) => ((quiet || d === 0 || d === 6) && rand() < 0.75 ? 0 : Math.floor(rand() * 6)));
  return { total: days.reduce((a, b) => a + b, 0), days };
});

// One blank outlined cell; row i shows only while that day of this week is still to come.
function FutureCell({ row }) {
  return (
    <div className="absolute rounded-[2.2px]" vis={\`$if(\${ROW}<\${row},1,0)$\`}
      style={{ left: \`\${r(LAST_X)}px\`, top: \`\${r(GRID_Y + row * PITCH)}px\`, width: \`\${r(CELL)}px\`, height: \`\${r(CELL)}px\`, background: PAPER, border: '0.8px solid rgba(28,32,36,0.2)' }} />
  );
}

function Mono({ children, color = MUTED, className = '' }) {
  return (
    <div className={\`font-mono text-[9.5px] font-semibold uppercase tracking-[0.18em] \${className}\`} style={{ color }}>
      {children}
    </div>
  );
}

function Stat({ value, label }) {
  return (
    <div className="flex items-baseline gap-[6px]">
      <div className="font-serif text-[30px] leading-none tracking-tight" style={{ color: INK }}>{value}</div>
      <Mono>{label}</Mono>
    </div>
  );
}

export default function GitHub() {
  return (
    <Widget className="relative overflow-hidden rounded-[28px]" style={{ background: PAPER }} texture="grain" textureAlpha={0.03} touch="open_url:https://github.com/{{ api.github.full_name }}" name="GitHub">
      <Api id="github" name="GitHub repo" url={\`https://api.github.com/repos/\${REPO}\`}
        sample={{ full_name: REPO, stargazers_count: 1248, forks_count: 94, language: 'Kotlin' }} />
      <Api id="commits" name="GitHub commit activity" url={\`https://api.github.com/repos/\${REPO}/stats/commit_activity\`} sample={WEEKS} />

      <div className="absolute flex items-center justify-between" style={{ left: \`\${X0}px\`, top: '16px', width: \`\${CW}px\`, height: '12px' }}>
        <Mono color={INK} className="w-[220px] truncate">{f('api("github","full_name")')}</Mono>
        <Mono className="w-[80px] text-right">{f('df("MMM","r175d")')} – {f('df("MMM")')}</Mono>
      </div>

      <Heatmap source="api.commits.*.days" cols={COLS} rows={ROWS} gap={GAP} radius={2.2} empty={EMPTY} accent={ACCENT}
        className="absolute" style={{ left: \`\${X0}px\`, top: \`\${GRID_Y}px\`, width: \`\${CW}px\`, height: \`\${r(GRID_H)}px\` }} name="Commits" />

      {Array.from({ length: ROWS }, (_, i) => <FutureCell row={i} />)}
      <div className="absolute rounded-[3.5px]" style={{ left: \`\${r(LAST_X - 2)}px\`, top: '0px', width: \`\${r(CELL + 4)}px\`, height: \`\${r(CELL + 4)}px\`, border: \`1.5px solid \${INK}\` }}
        yExpr={\`$\${GRID_Y - 2}+\${ROW}*\${r(PITCH)}$\`} name="Today" />

      <div className="absolute flex items-end justify-between" style={{ left: \`\${X0}px\`, top: '124px', width: \`\${CW}px\`, height: '30px' }} touch="api_call:github; api_call:commits; refresh|haptic">
        <div className="flex items-baseline gap-[18px]">
          <Stat value={f('api("github","stargazers_count")')} label="Stars" />
          <Stat value={f('api("github","forks_count")')} label="Forks" />
        </div>
        <Mono className="mb-[2px]">{f('api("github","language")')}</Mono>
      </div>
    </Widget>
  );
}
`,
  },
  {
    id: "aurora_veil_wallpaper",
    name: "Aurora",
    w: 360,
    h: 780,
    desc: "A live wallpaper: northern lights over a mountain lake, behind a big clock.",
    mode: 'jsx',
    css: '',
    jsx: `// Aurora: a live wallpaper where the northern lights move over a fjord and mirror in the still water below.
// The ridges, treeline, their reflections and the water's ripples are generated here; the sky is the live aurora shader.
const W = 360, H = 780;
const SHORE = 640; // the waterline
const L = 28; // text column

const SKY = '#060D1A';
const ROSE = '#7E2E6E';
const TEAL = '#16808E';
const TEXT = '#F1FBF6';
const DIM = 'rgba(214,240,230,0.72)';

function rng(seed) {
  let s = seed;
  return () => ((s = (s * 16807) % 2147483647) / 2147483647);
}
const n = (v) => v.toFixed(1);
const poly = (pts) => pts.map(([x, y], i) => \`\${i ? 'L' : 'M'}\${n(x)} \${n(y)}\`).join('');
const mirror = (pts) => pts.map(([x, y]) => [x, 2 * SHORE - y]);

// Far mountains: a few key peaks, roughened by midpoint displacement.
function range(keys, rounds, rough, random) {
  let pts = keys;
  for (let r = 0, amp = rough; r < rounds; r++, amp /= 2) {
    const next = [];
    for (let i = 0; i < pts.length - 1; i++) {
      const [x0, y0] = pts[i], [x1, y1] = pts[i + 1];
      next.push(pts[i], [(x0 + x1) / 2, (y0 + y1) / 2 + (random() * 2 - 1) * amp]);
    }
    next.push(pts[pts.length - 1]);
    pts = next;
  }
  return pts;
}
const rand = rng(23);
const PEAKS = range(
  [[-4, 606], [34, 584], [70, 598], [118, 560], [150, 586], [196, 572], [236, 596], [292, 566], [330, 588], [364, 578]],
  3, 9, rand,
);

// Near shore: two forested points (left one larger) whose pines run down into the water.
const ground = (x) => SHORE - 4 - 26 * Math.exp(-(((x - 20) / 70) ** 2)) - 16 * Math.exp(-(((x - 350) / 40) ** 2));
// Two points per pine (tip, then the notch to the next one) keeps the whole treeline under 256 path ops.
const PINES = [[-6, ground(-6) + 1]];
for (let x = -6; x < W + 6;) {
  const tall = (SHORE - ground(x)) / 30; // taller trees on higher ground
  const h = 6 + tall * 22 * (0.55 + 0.45 * rand());
  const w = 4.5 + rand() * 4;
  PINES.push([x + w / 2, ground(x + w / 2) - h], [x + w, ground(x + w) - h * 0.18]);
  x += w * (0.75 + rand() * 0.35);
}
const closeDown = (pts) => \`\${poly(pts)}L\${n(pts[pts.length - 1][0])} \${SHORE}L\${n(pts[0][0])} \${SHORE}Z\`;
const RANGE_D = closeDown(PEAKS);
const PINES_D = closeDown(PINES);
const PINES_REFL = closeDown(mirror(PINES));

// Ripples: broken horizontal glints, packed tight near the far shore and opening up toward the viewer.
function ripples(count, seed) {
  const r = rng(seed);
  let d = '';
  for (let i = 0; i < count; i++) {
    const t = r() ** 1.6;
    const y = SHORE + 3 + t * (H - SHORE - 10);
    const len = 3 + t * 18 * (0.3 + r());
    const x = r() * (W + len) - len;
    d += \`M\${n(x)} \${n(y)}h\${n(len)}\`;
  }
  return d;
}
const RIPPLES = ripples(84, 5);

function Art({ d, fill, name }) {
  return (
    <svg className="absolute inset-0" viewBox={\`0 0 \${W} \${H}\`} name={name}>
      <path d={d} fill={fill} />
    </svg>
  );
}

const TIME = (fmt) => f(\`df("\${fmt}")\`);
const CLOCK = 'absolute font-serif text-[132px] leading-none tracking-[-0.03em]';
const SHADOW = '0 2px 22px rgba(2,8,18,0.55)';

export default function Aurora() {
  return (
    <Widget className="relative overflow-hidden" style={{ background: SKY }} name="Aurora">
      <Global name="accent" type="color" value="#3EE6A0" label="Aurora" />
      <Global name="shader_speed" type="number" value="1" label="Flow speed" min={0} max={3} step={0.25} />

      {/* Sky (taller than the frame so the curtains hang down to the ridge), then the same curtains
          mirrored in the water: band order reversed, dimmer */}
      <Shader
        className="absolute left-0 top-0"
        style={{ width: \`\${W}px\`, height: '800px' }}
        kind="aurora"
        colors={[SKY, ROSE, '$gv(accent)$', TEAL]}
        speed="$gv(shader_speed)$"
        intensity={1.15}
        name="Aurora Sky"
      />
      <Shader
        className="absolute left-0"
        style={{ top: \`\${SHORE}px\`, width: \`\${W}px\`, height: \`\${H - SHORE}px\` }}
        kind="aurora"
        colors={['#03070E', TEAL, '$gv(accent)$', ROSE]}
        speed="$gv(shader_speed)$"
        intensity={0.55}
        name="Aurora Reflection"
      />

      <Art d={PINES_REFL} fill="rgba(2,6,10,0.82)" name="Pines Reflection" />
      <svg className="absolute inset-0" viewBox={\`0 0 \${W} \${H}\`} name="Ripples">
        <path d={RIPPLES} fill="none" stroke="rgba(190,255,228,0.11)" strokeWidth={0.7} strokeLinecap="round" />
      </svg>
      <Art d={RANGE_D} fill="#07111A" name="Range" />
      <svg className="absolute inset-0" viewBox={\`0 0 \${W} \${H}\`} name="Ridge Light">
        <path d={poly(PEAKS)} fill="none" stroke="rgba(120,240,200,0.12)" strokeWidth={0.8} strokeLinejoin="round" />
      </svg>
      <Art d={PINES_D} fill="#03080D" name="Pines" />

      {/* Date, clock and one quiet line: the song when music plays, otherwise the weather */}
      <div
        className="absolute font-mono text-[10px] font-semibold uppercase tracking-[0.2em]"
        style={{ left: \`\${L}px\`, top: '84px', width: '240px', height: '14px', color: DIM }}
        fit
      >
        {f('df("EEEE · MMM d") + "  ·  " + bi(level) + "%"')}
      </div>
      <div className={CLOCK} style={{ left: \`\${L - 4}px\`, top: '100px', width: '220px', height: '120px', color: TEXT, textShadow: SHADOW }} touch="open_clock" name="Hours">
        {TIME('HH')}
      </div>
      <div className={CLOCK} style={{ left: \`\${L - 4}px\`, top: '214px', width: '220px', height: '120px', color: TEXT, textShadow: SHADOW }} touch="open_clock" name="Minutes">
        {TIME('mm')}
      </div>
      <div
        className="absolute font-serif text-[17px] italic"
        style={{ left: \`\${L}px\`, top: '346px', width: '260px', height: '24px', color: TEXT, textShadow: SHADOW }}
        touch="media:toggle"
        fit
        name="Now"
      >
        {f(\`if(mi(state)='PLAYING', mi(title) + " — " + mi(artist), wi(temp) + "° and " + lower(wi(cond)))\`)}
      </div>
    </Widget>
  );
}
`,
  },
  ...STYLE_PRESETS,
  ...DAILY_PRESETS,
  ...COMPANION_PRESETS,
  ...EDITION_PRESETS,
  ...CRAFT_PRESETS,
  ...LANDSCAPE_PRESETS,
  ...KINETIC_PRESETS,
  ...POP_PRESETS,
  ...EXPANDED_PRESETS,
  ...ANVIL_PRESETS,
] as JsxPreset[]).map((p) => {
  const tag = TAGS[p.id];
  return tag ? { ...p, does: tag[0], ...(tag[1] ? { look: tag[1] } : {}) } : p;
});

import type { JsxPreset } from "./jsx-presets";

/**
 * Built-in presets imported from themes.vulcanlauncher.dev (Anvil): 18 bespoke look widgets
 * plus 4 live shader/geometric wallpapers.
 */
export const ANVIL_PRESETS: JsxPreset[] = [
  {
    "id": "indigo_great_wave",
    "name": "Tategaki",
    "w": 96,
    "h": 224,
    "desc": "A paper strip read top to bottom: hour over minute in heavy indigo serif, a red seal with the weekday at the foot.",
    "mode": "jsx",
    "css": "",
    "jsx": "/* @size: 96x224 @look: indigo_great_wave @at: 24,72 @name: Tategaki */\n// A paper strip read top to bottom: hour over minute in heavy indigo serif, a red seal with the weekday at the foot.\nconst PAPER = '#F3EFE5', INDIGO = '#1F3A67', SEAL = '#CB5C4D';\nconst box = (x, y, w, h) => ({ left: `${x}px`, top: `${y}px`, width: `${w}px`, height: `${h}px` });\nconst NUM = 'absolute font-serif text-[56px] leading-none text-center';\nconst rule = (i) => ({ ...box(i, i, 96 - 2 * i, 224 - 2 * i), border: `1px solid ${INDIGO}` });\n\nexport default function Tategaki() {\n  return (\n    <Widget className=\"relative\" style={{ background: PAPER }} touch=\"open_clock|haptic\" name=\"Tategaki\">\n      <div className=\"absolute\" style={rule(6)} />\n      <div className=\"absolute\" style={rule(9)} />\n      <div className={NUM} style={{ ...box(10, 30, 76, 56), color: INDIGO, fontWeight: 700 }} name=\"Hour\">{f('df(\"HH\")')}</div>\n      <div className={NUM} style={{ ...box(10, 84, 76, 56), color: INDIGO, fontWeight: 700 }} name=\"Minute\">{f('df(\"mm\")')}</div>\n      <div className=\"absolute flex items-center justify-center\" style={{ ...box(30, 166, 36, 36), background: SEAL }} name=\"Seal\">\n        <span className=\"font-serif text-[12px] leading-none uppercase\" style={{ color: PAPER, fontWeight: 700, paddingTop: '1px' }}>{f('df(\"EEE\")')}</span>\n      </div>\n    </Widget>\n  );\n}"
  },
  {
    "id": "poppy_field_graphic",
    "name": "Bloom",
    "w": 336,
    "h": 96,
    "desc": "A field label on paper: one flat poppy holds the temperature in its dark centre,",
    "mode": "jsx",
    "css": "",
    "jsx": "/* @size: 336x96 @look: poppy_field_graphic @at: 12,80 @name: Bloom */\n// A field label on paper: one flat poppy holds the temperature in its dark centre,\n// its stem runs across under the condition, the day's high and low hang below it.\nconst PAPER = '#FAF1DC', INK = '#2D3B2A', LIGHT = '#E2483A', RED = '#D7372E', CREAM = '#F4E4C1';\nconst CX = 52, CY = 48;\nconst box = (x, y, w, h) => ({ left: `${x}px`, top: `${y}px`, width: `${w}px`, height: `${h}px` });\n\nexport default function Bloom() {\n  return (\n    <Widget className=\"relative\" bgExpr=\"#00000000\" touch=\"open_weather|haptic\" name=\"Bloom\">\n      <div className=\"absolute inset-0\" style={{ background: PAPER, border: `1px solid ${INK}` }} name=\"Paper\" />\n      <svg className=\"absolute inset-0\" viewBox=\"0 0 336 96\" name=\"Poppy\">\n        <path d={`M${CX + 34} ${CY}L320 ${CY}`} fill=\"none\" stroke={INK} strokeWidth=\"2\" />\n        <circle cx={CX} cy={CY} r=\"36\" fill={LIGHT} />\n        <circle cx={CX} cy={CY} r=\"30\" fill={RED} />\n        <circle cx={CX} cy={CY} r=\"21\" fill={INK} />\n      </svg>\n      <div className=\"absolute font-sans text-[18px] leading-none text-center\" style={{ ...box(CX - 17, CY - 9, 34, 18), color: CREAM, fontWeight: 700 }} name=\"Temp\">\n        {f('wi(temp)')}°\n      </div>\n      <div className=\"absolute font-sans text-[24px] leading-none text-right\" style={{ ...box(100, 14, 220, 26), color: INK, fontWeight: 500 }} name=\"Condition\">\n        {f('wi(cond)')}\n      </div>\n      <div className=\"absolute font-sans text-[14px] leading-none text-right\" style={{ ...box(160, 60, 160, 16), color: INK, whiteSpace: 'pre' }} name=\"HighLow\">\n        H {f('wf(0, max)')}°{'   '}L {f('wf(0, min)')}°\n      </div>\n    </Widget>\n  );\n}"
  },
  {
    "id": "aurora_curtain",
    "name": "Veil",
    "w": 336,
    "h": 104,
    "desc": "Almost-clear glass under the aurora: ultra-light time lit teal to violet, the sky's weather beside it.",
    "mode": "jsx",
    "css": "",
    "jsx": "/* @size: 336x104 @look: aurora_curtain @at: 12,480 @name: Veil */\n// Almost-clear glass under the aurora: ultra-light time lit teal to violet, the sky's weather beside it.\nconst TEAL = '#3EE6A0', VIOLET = '#8A5CF6', WHITE = '#FFFFFF';\nconst box = (x, y, w, h) => ({ left: `${x}px`, top: `${y}px`, width: `${w}px`, height: `${h}px` });\n\nexport default function Veil() {\n  return (\n    <Widget className=\"relative\" bgExpr=\"#00000000\" touch=\"open_clock|haptic\" name=\"Veil\">\n      <div className=\"absolute inset-0 rounded-[20px]\" blurBehind=\"16\"\n        style={{ background: 'rgba(255,255,255,0.06)', border: '1px solid rgba(255,255,255,0.18)' }} name=\"Glass\" />\n      <div className=\"absolute font-sans text-[76px] leading-none\" name=\"Time\"\n        style={{ ...box(18, 20, 196, 76), fontWeight: 100, letterSpacing: '-0.02em', color: 'transparent', background: `linear-gradient(90deg,${TEAL},${VIOLET})`, WebkitBackgroundClip: 'text', backgroundClip: 'text' }}>\n        {f('df(\"HH:mm\")')}\n      </div>\n      <div className=\"absolute font-sans text-[32px] leading-none text-right\" style={{ ...box(226, 21, 90, 34), color: WHITE, fontWeight: 300 }} name=\"Temp\">\n        {f('wi(temp)')}°\n      </div>\n      <div className=\"absolute font-sans text-[15px] leading-none text-right\" style={{ ...box(220, 67, 96, 18), color: WHITE, opacity: 0.72 }} name=\"Condition\">\n        {f('wi(cond)')}\n      </div>\n    </Widget>\n  );\n}"
  },
  {
    "id": "aurora_curtain_wallpaper",
    "name": "Aurora Curtain",
    "w": 360,
    "h": 780,
    "desc": "Green and violet curtains folding over a black tundra",
    "mode": "jsx",
    "kind": "wallpaper",
    "css": "",
    "jsx": "export default function Wallpaper() {\n  return (\n    <Widget className=\"relative w-full h-full overflow-hidden\" style={{ background: '#04080F' }}>\n      <Shader kind=\"aurora\" colors={['#04080F', '#3EE6A0', '#8A5CF6']} speed={0.6} intensity={1.1} scale={1.2} className=\"absolute inset-0 w-full h-full\" />\n      <svg viewBox=\"0 0 360 780\" width=\"360\" height=\"780\" className=\"absolute inset-0 w-full h-full\">\n        <defs>\n          <linearGradient id=\"snow\" x1=\"0\" y1=\"0\" x2=\"0\" y2=\"1\">\n            <stop offset=\"0\" stopColor=\"#0B1622\" />\n            <stop offset=\"1\" stopColor=\"#020407\" />\n          </linearGradient>\n        </defs>\n        <path d=\"M0 640 L60 612 L130 628 L200 596 L270 620 L360 604 L360 780 L0 780 Z\" fill=\"url(#snow)\" />\n        <path d=\"M0 640 L60 612 L130 628 L200 596 L270 620 L360 604\" fill=\"none\" stroke=\"rgba(160,255,220,0.18)\" strokeWidth=\"1\" />\n      </svg>\n    </Widget>\n  );\n}"
  },
  {
    "id": "mediterranean_stair",
    "name": "Shutter",
    "w": 176,
    "h": 212,
    "desc": "An arched window cut from the whitewashed wall: a confident cobalt frame, a cobalt sill with the date, bougainvillea at the corner.",
    "mode": "jsx",
    "css": "",
    "jsx": "/* @size: 176x212 @look: mediterranean_stair @at: 20,72 @name: Shutter */\n// An arched window cut from the whitewashed wall: a confident cobalt frame, a cobalt sill with the date, bougainvillea at the corner.\nconst WALL = '#F8F4EC', COBALT = '#2A62A8', PINK = '#D2438A', BLOOM = '#DC6CA4';\nconst box = (x, y, w, h) => ({ left: `${x}px`, top: `${y}px`, width: `${w}px`, height: `${h}px` });\n\nexport default function Shutter() {\n  return (\n    <Widget className=\"relative\" bgExpr=\"#00000000\" touch=\"open_clock|haptic\" name=\"Shutter\">\n      <svg className=\"absolute inset-0\" viewBox=\"0 0 176 212\" name=\"Window\">\n        <path d=\"M15 184V90A73 73 0 0 1 161 90V184\" fill={WALL} stroke={COBALT} strokeWidth=\"4\" />\n        <rect x=\"0\" y=\"180\" width=\"176\" height=\"32\" rx=\"2\" fill={COBALT} />\n        <circle cx=\"150\" cy=\"172\" r=\"9\" fill={PINK} />\n        <circle cx=\"164\" cy=\"166\" r=\"8\" fill={BLOOM} />\n        <circle cx=\"165\" cy=\"180\" r=\"7\" fill={PINK} />\n      </svg>\n      <div className=\"absolute font-serif font-bold text-[46px] leading-none text-center\" style={{ ...box(16, 86, 144, 50), color: COBALT }} name=\"Time\">\n        {f('df(\"HH:mm\")')}\n      </div>\n      <div className=\"absolute font-serif font-bold text-[13px] leading-none text-center uppercase\" style={{ ...box(4, 189, 168, 15), color: WALL, letterSpacing: '0.12em' }} name=\"Date\">\n        {f('df(\"EEE d MMMM\")')}\n      </div>\n    </Widget>\n  );\n}"
  },
  {
    "id": "kinetic_moire",
    "name": "One Red Dot",
    "w": 336,
    "h": 116,
    "desc": "Monoline numerals drawn in the wallpaper's ring weight, a single red dot for a colon, and a 24-hour tick rule.",
    "mode": "jsx",
    "css": "",
    "jsx": "/* @size: 336x116 @look: kinetic_moire @at: 12,84 @name: One Red Dot */\n// Monoline numerals drawn in the wallpaper's ring weight, a single red dot for a colon, and a 24-hour tick rule.\nconst INK = '#F1EEE6', RED = '#FF5A36';\n// Digits drawn on a 40x68 cell (stroke centred), one path per digit; the phone shows the one the time needs.\nconst GLYPHS = [\n  'M2 20A18 18 0 0 1 38 20V48A18 18 0 0 1 2 48Z',\n  'M8 10L21 1V67M8 67H34',\n  'M3 18A17 17 0 0 1 37 18C37 31 27 40 2 67H38',\n  'M4 1H36L20 28A19 19 0 1 1 3.5 56.5',\n  'M29 67V1L2 47H38',\n  'M35 1H8L6 30A19 19 0 1 1 3.5 56.5',\n  'M30 1L5 36M1 48A19 19 0 1 0 39 48A19 19 0 1 0 1 48',\n  'M2 1H38L14 67',\n  'M5 16A15 15 0 1 0 35 16A15 15 0 1 0 5 16M2 49A18 18 0 1 0 38 49A18 18 0 1 0 2 49',\n  'M35 32L10 67M1 20A19 19 0 1 0 39 20A19 19 0 1 0 1 20',\n];\nconst DW = 48, DH = 82, GAP = 10, DOT = 40, X0 = Math.round((336 - (DW * 4 + GAP * 2 + DOT)) / 2), Y0 = 4;\n// Each position: its x and the formula for its digit.\nconst SLOTS = [\n  [X0, 'tc(cut,df(\"HH\"),0,1)', 3],\n  [X0 + DW + GAP, 'tc(cut,df(\"HH\"),1,1)', 10],\n  [X0 + DW * 2 + GAP + DOT, 'tc(cut,df(\"mm\"),0,1)', 6],\n  [X0 + DW * 3 + GAP * 2 + DOT, 'tc(cut,df(\"mm\"),1,1)', 10],\n];\nconst TX = X0 + 1, TY = 98, STEP = 250 / 23; // 24 equal ticks spanning the numerals\nconst tx = (i) => Math.round((TX + i * STEP) * 3) / 3;\nconst TICKS = Array.from({ length: 24 }, (_, i) => `M${tx(i)} ${TY}V${TY + 12}`).join('');\n\nexport default function OneRedDot() {\n  return (\n    <Widget className=\"relative\" bgExpr=\"#00000000\" touch=\"open_clock|haptic\" name=\"One Red Dot\">\n      {SLOTS.map(([x, fx, n], s) => (\n        <svg key={s} className=\"absolute\" style={{ left: `${x}px`, top: `${Y0}px`, width: `${DW}px`, height: `${DH}px` }} viewBox=\"-1 -1 42 70\" name={`Digit ${s + 1}`}>\n          {GLYPHS.slice(0, n).map((d, g) => <path key={g} d={d} fill=\"none\" stroke={INK} strokeWidth=\"2\" vis={`$${fx}=${g}$`} />)}\n        </svg>\n      ))}\n      <div className=\"absolute rounded-full\" style={{ left: `${X0 + DW * 2 + GAP + DOT / 2 - 6}px`, top: `${Y0 + DH / 2 - 6}px`, width: '12px', height: '12px', background: RED }} name=\"Dot\" />\n      <svg className=\"absolute inset-0\" viewBox=\"0 0 336 116\" name=\"Hours\">\n        <path d={TICKS} fill=\"none\" stroke={INK} strokeWidth=\"1\" opacity=\"0.55\" />\n      </svg>\n      <div className=\"absolute\" style={{ left: '0px', top: `${TY - 4}px`, width: '2px', height: '20px', background: RED }} xExpr={`$${TX - 1}+df(H)*${STEP.toFixed(3)}$`} name=\"Hour\" />\n    </Widget>\n  );\n}"
  },
  {
    "id": "kinetic_moire_wallpaper",
    "name": "Kinetic Moiré",
    "w": 360,
    "h": 780,
    "desc": "Two drifting ring fields beating into interference",
    "mode": "jsx",
    "kind": "wallpaper",
    "css": "",
    "jsx": "const rings = (cx, cy) => Array.from({ length: 20 }, (_, i) => {\n  const r = 14 + i * 14;\n  return 'M' + (cx - r) + ' ' + cy + 'A' + r + ' ' + r + ' 0 1 0 ' + (cx + r) + ' ' + cy + 'A' + r + ' ' + r + ' 0 1 0 ' + (cx - r) + ' ' + cy;\n}).join('');\nexport default function Wallpaper() {\n  return (\n    <Widget className=\"relative w-full h-full overflow-hidden bg-[#0E0E10]\">\n      <svg viewBox=\"0 0 360 780\" width=\"360\" height=\"780\" className=\"absolute inset-0 w-full h-full\">\n        <defs>\n          <linearGradient id=\"fade\" x1=\"0\" y1=\"0\" x2=\"0\" y2=\"1\">\n            <stop offset=\"0\" stopColor=\"#0E0E10\" />\n            <stop offset=\"1\" stopColor=\"#0E0E10\" stopOpacity=\"0\" />\n          </linearGradient>\n        </defs>\n        <circle cx=\"196\" cy=\"548\" r=\"40\" fill=\"#FF5A36\" />\n        <path d={rings(150, 520)} fill=\"none\" stroke=\"#F1EEE6\" strokeWidth=\"3.2\" opacity=\"0.9\" />\n        <path d={rings(204, 548)} fill=\"none\" stroke=\"#F1EEE6\" strokeWidth=\"3.2\" opacity=\"0.9\" />\n        <rect x=\"0\" y=\"0\" width=\"360\" height=\"330\" fill=\"url(#fade)\" />\n      </svg>\n    </Widget>\n  );\n}"
  },
  {
    "id": "azulejo_tiles",
    "name": "Tile",
    "w": 148,
    "h": 148,
    "desc": "One loose glazed tile centred above the wallpaper's middle diamond, in the same cobalt, cream and clay:",
    "mode": "jsx",
    "css": "",
    "jsx": "/* @size: 148x148 @look: azulejo_tiles @at: 106,56 @name: Tile */\n// One loose glazed tile centred above the wallpaper's middle diamond, in the same cobalt, cream and clay:\n// a cobalt band, quatrefoils in the corners and a clay diamond set into the band.\nconst GLAZE = '#F8F2E8', COBALT = '#1F4F9C', CLAY = '#CA663A', GROUT = '#DAD5C9', S = 148;\nconst dot = (x, y, r) => `M${x - r} ${y}a${r} ${r} 0 1 0 ${2 * r} 0a${r} ${r} 0 1 0 ${-2 * r} 0`;\nconst foil = (x, y) => dot(x - 3.5, y, 3.5) + dot(x + 3.5, y, 3.5) + dot(x, y - 3.5, 3.5) + dot(x, y + 3.5, 3.5);\nconst F = 25, FE = S - F; // quatrefoil centres, just inside the band's corners\n\nexport default function Tile() {\n  return (\n    <Widget className=\"relative\" style={{ background: GLAZE }} touch=\"open_clock|haptic\" name=\"Tile\">\n      <svg className=\"absolute inset-0\" viewBox=\"0 0 148 148\" name=\"Glaze\">\n        <rect x=\"0.5\" y=\"0.5\" width=\"147\" height=\"147\" fill=\"none\" stroke={GROUT} strokeWidth=\"1\" />\n        <path d=\"M6 6H142V142H6ZM14 14V134H134V14Z\" fill={COBALT} fillRule=\"evenodd\" />\n        <path d={[[F, F], [FE, F], [F, FE], [FE, FE]].map(([x, y]) => foil(x, y)).join('')} fill={COBALT} />\n        <path d=\"M74 2L82 10L74 18L66 10Z\" fill={CLAY} />\n      </svg>\n      <div className=\"absolute font-serif text-[42px] leading-none text-center\" style={{ left: '14px', top: '56px', width: '120px', height: '42px', color: COBALT, fontWeight: 700 }} name=\"Time\">\n        {f('df(HH:mm)')}\n      </div>\n    </Widget>\n  );\n}"
  },
  {
    "id": "glacier_survey_ridges",
    "name": "Spot Height",
    "w": 336,
    "h": 108,
    "desc": "A spot height on the survey sheet: a survey triangle, the temperature as the height, its caption under it, contours behind.",
    "mode": "jsx",
    "css": "",
    "jsx": "/* @size: 336x108 @look: glacier_survey_ridges @at: 12,88 @name: Spot Height */\n// A spot height on the survey sheet: a survey triangle, the temperature as the height, its caption under it, contours behind.\nconst SLATE = '#284A5C', ICE = '#7FB3C9';\nconst box = (x, y, w, h) => ({ left: `${x}px`, top: `${y}px`, width: `${w}px`, height: `${h}px` });\n// Three contours as y(x); each is cut into short pieces so it can fade out before the widget's edges.\nconst r1 = (v) => Math.round(v * 10) / 10;\nconst wave = (y0, a, ph) => (x) => y0 - a * Math.sin((x / 336) * Math.PI * 1.6 + ph) + 2 * Math.sin((x / 336) * Math.PI * 4 + ph);\nconst CONTOURS = [wave(26, 7, 0.5), wave(50, 9, 0.35), wave(74, 7, 0.2)];\nconst CUTS = [0, 12, 24, 36, 48, 60, 72, 264, 276, 288, 300, 312, 324, 336];\n// Pieces stop 0.5px short of each joint so antialiased ends don't double up into dots.\nconst piece = (y, a, b) => { const s = b - a > 24 ? 8 : 4, xs = []; for (let x = a + 0.5; x < b - 0.5; x += s) xs.push(x); xs.push(b - 0.5); return xs.map((x, i) => `${i ? 'L' : 'M'}${x} ${r1(y(x))}`).join(''); };\nconst fade = (a, b) => Math.min(1, (a + b) / 2 / 84, (336 - (a + b) / 2) / 84);\n\nexport default function SpotHeight() {\n  return (\n    <Widget className=\"relative\" bgExpr=\"#00000000\" touch=\"open_weather|haptic\" name=\"Spot Height\">\n      <svg className=\"absolute inset-0\" viewBox=\"0 0 336 108\" name=\"Contours\">\n        {CONTOURS.flatMap((y, i) => CUTS.slice(1).map((b, j) => (\n          <path key={`${i}-${j}`} d={piece(y, CUTS[j], b)} fill=\"none\" stroke={ICE} strokeWidth=\"1\" opacity={r1(fade(CUTS[j], b) * (i === 1 ? 1 : 0.6))} />\n        )))}\n        <path d=\"M12 30L20 44L4 44Z\" fill={SLATE} />\n      </svg>\n      <div className=\"absolute font-sans leading-none\" style={{ ...box(28, 8, 296, 80), fontSize: '80px', fontWeight: 200, color: SLATE, letterSpacing: '-0.02em' }} name=\"Temp\">\n        {f('wi(temp)')}°\n      </div>\n      <div className=\"absolute font-mono leading-none uppercase truncate\" style={{ ...box(33, 86, 296, 14), fontSize: '12px', color: SLATE, letterSpacing: '0.3em' }} name=\"Condition\">\n        {f('wi(cond)')}\n      </div>\n    </Widget>\n  );\n}"
  },
  {
    "id": "ringed_gas_giant_dusk",
    "name": "Orbit",
    "w": 336,
    "h": 132,
    "desc": "A small peach planet is the play/pause button; its tilted ring is the track, and a moon rides it with progress.",
    "mode": "jsx",
    "css": "",
    "jsx": "/* @size: 336x132 @look: ringed_gas_giant_dusk @at: 12,84 @name: Orbit */\n// A small peach planet is the play/pause button; its tilted ring is the track, and a moon rides it with progress.\nconst PEACH = '#E8A87C', MAUVE = '#C38D9E', NIGHT = '#2A1B3D', MOON = '#F6D9C2';\nconst CX = 168, CY = 102, A = 156, B = 14, TILT = -8, R = 20, M = 4;\nconst rad = (TILT * Math.PI) / 180, cs = Math.cos(rad), sn = Math.sin(rad);\nconst r2 = (v) => Math.round(v * 100) / 100;\nconst at = (deg) => { const t = (deg * Math.PI) / 180; return [r2(CX + A * Math.cos(t) * cs - B * Math.sin(t) * sn), r2(CY + A * Math.cos(t) * sn + B * Math.sin(t) * cs)]; };\nconst [L, Rt] = [at(180), at(0)];\nconst arc = (to) => `A${A} ${B} ${TILT} 0 1 ${to[0]} ${to[1]}`;\nconst BACK = `M${L[0]} ${L[1]}${arc(Rt)}`; // over the top, behind the planet\nconst FRONT = `M${Rt[0]} ${Rt[1]}${arc(L)}`; // under the bottom, in front of it\n// Moon centre on the ring: angle 180° at 0 % (left), over the back to the right, round the front.\nconst T = '(180+mi(percent)*3.6)';\nconst MX = `$${r2(CX - M)}+${r2(A * cs)}*cos${T}-${r2(B * sn)}*sin${T}$`;\nconst MY = `$${r2(CY - M)}+${r2(A * sn)}*cos${T}+${r2(B * cs)}*sin${T}$`;\nconst moon = (vis) => <div className=\"absolute rounded-full\" style={{ left: '0px', top: '0px', width: `${2 * M}px`, height: `${2 * M}px`, background: MOON }} xExpr={MX} yExpr={MY} vis={vis} name=\"Moon\" />;\nconst box = (x, y, w, h) => ({ left: `${x}px`, top: `${y}px`, width: `${w}px`, height: `${h}px` });\n\nexport default function Orbit() {\n  return (\n    <Widget className=\"relative\" bgExpr=\"#00000000\" touch=\"open_music|haptic\" name=\"Orbit\">\n      <div className=\"absolute font-serif leading-none text-center truncate\" style={{ ...box(16, 0, 304, 40), fontSize: '34px', color: PEACH }} name=\"Title\">{f('mi(title)')}</div>\n      <div className=\"absolute font-serif leading-none text-center truncate\" style={{ ...box(16, 44, 304, 18), fontSize: '14px', color: MAUVE }} name=\"Artist\">{f('mi(artist)')}</div>\n      <svg className=\"absolute inset-0\" viewBox=\"0 0 336 132\" name=\"Ring back\">\n        <path d={BACK} fill=\"none\" stroke={MAUVE} strokeWidth=\"1\" opacity=\"0.8\" />\n      </svg>\n      {moon('$mi(percent)<50$')}\n      <div className=\"absolute rounded-full\" style={{ ...box(CX - R, CY - R, 2 * R, 2 * R), background: `linear-gradient(160deg,#F0BC8A 0%,${PEACH} 55%,#C98A78 100%)` }} touch=\"media:toggle|haptic\" name=\"Planet\" />\n      <svg className=\"absolute\" style={box(CX - 6, CY - 9, 12, 12)} viewBox=\"0 0 12 12\" vis=\"$mi(playing)=1$\" name=\"Pause\">\n        <path d=\"M2 1H5V11H2ZM7 1H10V11H7Z\" fill={NIGHT} />\n      </svg>\n      <svg className=\"absolute\" style={box(CX - 5, CY - 9, 12, 12)} viewBox=\"0 0 12 12\" vis=\"$mi(playing)!=1$\" name=\"Play\">\n        <path d=\"M2 0.5L11 6L2 11.5Z\" fill={NIGHT} />\n      </svg>\n      <svg className=\"absolute inset-0\" viewBox=\"0 0 336 132\" name=\"Ring front\">\n        <path d={FRONT} fill=\"none\" stroke={MAUVE} strokeWidth=\"1\" />\n      </svg>\n      {moon('$mi(percent)>=50$')}\n    </Widget>\n  );\n}"
  },
  {
    "id": "terracotta_stairs",
    "name": "Steps",
    "w": 336,
    "h": 128,
    "desc": "The wallpaper's seven clay steps, one per weekday, drawn in the same three faces; today's step is lit like the sun.",
    "mode": "jsx",
    "css": "",
    "jsx": "/* @size: 336x128 @look: terracotta_stairs @at: 12,64 @name: Steps */\n// The wallpaper's seven clay steps, one per weekday, drawn in the same three faces; today's step is lit like the sun.\nconst TREAD = '#E7A27C', RISER = '#C0603F', SIDE = '#8E3A29', SUN = '#F6D3B3', LIT = '#FAE6D4';\nconst X0 = 24, W = 44, DX = 20, DY = 12, GROUND = 124, TOP6 = 16, RISE = 14;\nconst stepY = (i) => TOP6 + (6 - i) * RISE;\nconst quad = (x, y, w, h) => `M${x} ${y}h${w}l${-DX} ${-DY}h${-w}Z`; // a face receding up-left, like the wallpaper's\nconst riser = (i) => `M${X0 + i * W} ${i ? stepY(i - 1) : GROUND}V${stepY(i)}l${-DX} ${-DY}V${(i ? stepY(i - 1) : GROUND) - DY}Z`;\nconst tread = (i) => quad(X0 + i * W, stepY(i), W, 0);\nconst ALL = (fn) => Array.from({ length: 7 }, (_, i) => fn(i)).join('');\nconst DAYS = ['M', 'T', 'W', 'T', 'F', 'S', 'S'];\nconst today = (i, on, off) => f(`if(df(f)=${i + 1},\"${on}\",\"${off}\")`);\nconst box = (x, y, w, h) => ({ left: `${x}px`, top: `${y}px`, width: `${w}px`, height: `${h}px` });\n\nexport default function Steps() {\n  return (\n    <Widget className=\"relative\" bgExpr=\"#00000000\" touch=\"open_calendar|haptic\" name=\"Steps\">\n      <svg className=\"absolute inset-0\" viewBox=\"0 0 336 128\" name=\"Stair\">\n        <path d={ALL(riser)} fill={RISER} />\n        <path d={ALL(tread)} fill={TREAD} />\n        {DAYS.map((_, i) => <path d={riser(i)} fill={TREAD} vis={f(`if(df(f)=${i + 1},1,0)`)} />)}\n        {DAYS.map((_, i) => <path d={tread(i)} fill={LIT} vis={f(`if(df(f)=${i + 1},1,0)`)} />)}\n      </svg>\n      {DAYS.map((d, i) => (\n        <div className=\"absolute flex items-end justify-center\" style={{ ...box(X0 + i * W, stepY(i), W, GROUND - stepY(i)), paddingBottom: '7px' }}\n          bgExpr={today(i, SUN, SIDE)} name={`Day ${i + 1}`}>\n          <span className=\"font-serif text-[13px] leading-none\" style={{ fontWeight: 700 }} colorExpr={today(i, SIDE, TREAD)}>{d}</span>\n        </div>\n      ))}\n      <div className=\"absolute font-serif text-[52px] leading-none\" style={{ ...box(2, 0, 96, 52), color: SIDE, fontWeight: 700 }} name=\"Day\">\n        {f('df(d)')}\n      </div>\n      <div className=\"absolute font-serif text-[15px] leading-none\" style={{ ...box(4, 52, 84, 18), color: SIDE }} name=\"Month\">\n        {f('df(MMMM)')}\n      </div>\n    </Widget>\n  );\n}"
  },
  {
    "id": "lily_pad_stillness",
    "name": "Pad",
    "w": 192,
    "h": 192,
    "desc": "The nearest lily pad: one narrow slit, faint veins, a lotus sitting on the rim like the one in the pond.",
    "mode": "jsx",
    "css": "",
    "jsx": "/* @size: 192x192 @look: lily_pad_stillness @at: 20,60 @name: Pad */\n// The nearest lily pad: one narrow slit, faint veins, a lotus sitting on the rim like the one in the pond.\nconst PAD = '#7EAE6B', PETAL = '#EEA7B6', DEEP = '#E58FA6', HEART = '#F3C9CE', CREAM = '#F6F1E3', CX = 90, CY = 102, R = 86;\nconst r2 = (v) => Math.round(v * 100) / 100;\nconst xy = (deg, r, cx = CX, cy = CY) => { const a = (deg * Math.PI) / 180; return [r2(cx + Math.cos(a) * r), r2(cy + Math.sin(a) * r)]; };\nconst pt = (deg, r) => xy(deg, r).join(' ');\nconst SLIT = 58, HALF = 3.5; // the slit points down-right and stops short of the weekday\nconst LEAF = `M${pt(SLIT, 46)}L${pt(SLIT + HALF, R)}A${R} ${R} 0 1 1 ${pt(SLIT - HALF, R)}Z`;\nconst JITTER = [0, 5, -3, 4, -5, 2, -2, 5, -4, 3, 0];\nconst VEINS = JITTER.map((j, i) => SLIT + 30 + i * 30 + j) // 11 veins, a little uneven, clear of the slit\n  .map((d) => `M${pt(d, 14)}L${pt(d, 80)}`).join('');\n// A petal is a lens from the lotus base (bx, by), pointing at angle deg, length l, half-width w.\nconst [BX, BY] = xy(-45, R - 12);\nconst petal = (deg, l, w) => {\n  const [tx, ty] = xy(deg, l, BX, BY), [mx, my] = xy(deg, l * 0.5, BX, BY);\n  const [ax, ay] = xy(deg + 90, w, mx, my), [cx, cy] = xy(deg - 90, w, mx, my);\n  return `M${BX} ${BY}Q${ax} ${ay} ${tx} ${ty}Q${cx} ${cy} ${BX} ${BY}Z`;\n};\n\nexport default function Pad() {\n  return (\n    <Widget className=\"relative\" bgExpr=\"#00000000\" touch=\"open_clock|haptic\" name=\"Pad\">\n      <svg className=\"absolute inset-0\" viewBox=\"0 0 192 192\" name=\"Leaf\">\n        <path d={LEAF} fill={PAD} />\n        <path d={VEINS} fill=\"none\" stroke={CREAM} strokeWidth=\"1\" opacity=\"0.16\" />\n        <path d={petal(-162, 22, 12) + petal(-18, 22, 12)} fill={DEEP} />\n        <path d={petal(-126, 28, 15) + petal(-54, 28, 15)} fill={PETAL} />\n        <path d={petal(-90, 32, 15)} fill={HEART} />\n      </svg>\n      <div className=\"absolute font-sans leading-none text-center\" style={{ left: '0px', top: '70px', width: '180px', height: '48px', fontSize: '44px', color: CREAM, fontWeight: 700, letterSpacing: '-0.02em' }} name=\"Time\">\n        {f('df(\"HH:mm\")')}\n      </div>\n      <div className=\"absolute font-sans text-[12px] leading-none text-center uppercase\" style={{ left: '15px', top: '120px', width: '150px', height: '14px', color: CREAM, fontWeight: 500, letterSpacing: '0.3em', opacity: 0.85 }} name=\"Weekday\">\n        {f('df(\"EEEE\")')}\n      </div>\n    </Widget>\n  );\n}"
  },
  {
    "id": "nordic_fjord_mirror",
    "name": "Waterline",
    "w": 336,
    "h": 152,
    "desc": "The time stands above a 1px waterline; the date and temperature lie below it, faint, as its reflection.",
    "mode": "jsx",
    "css": "",
    "jsx": "/* @size: 336x152 @look: nordic_fjord_mirror @at: 12,76 @name: Waterline */\n// The time stands above a 1px waterline; the date and temperature lie below it, faint, as its reflection.\nconst SLATE = '#1E3440', WATER = '#4F6F7C';\nconst box = (x, y, w, h) => ({ left: `${x}px`, top: `${y}px`, width: `${w}px`, height: `${h}px` });\n\nexport default function Waterline() {\n  return (\n    <Widget className=\"relative\" bgExpr=\"#00000000\" touch=\"open_clock|haptic\" name=\"Waterline\">\n      <div className=\"absolute font-serif text-[88px] leading-none text-center\" style={{ ...box(0, 14, 336, 92), color: SLATE }} name=\"Time\">\n        {f('df(\"HH:mm\")')}\n      </div>\n      <div className=\"absolute\" style={{ ...box(24, 102, 288, 1), background: `linear-gradient(90deg,${WATER}00,${WATER} 8%,${WATER} 92%,${WATER}00)` }} name=\"Waterline\" />\n      <div className=\"absolute font-serif text-[16px] leading-none text-center\" style={{ ...box(0, 115, 336, 18), color: SLATE, opacity: 0.45 }} name=\"Reflection\">\n        {f('df(\"EEEE d MMMM\")')}{'\\u00A0\\u00A0·\\u00A0\\u00A0'}{f('wi(temp)')}°\n      </div>\n    </Widget>\n  );\n}"
  },
  {
    "id": "ginkgo_autumn_drift",
    "name": "Leaf Fall",
    "w": 336,
    "h": 48,
    "desc": "The weekday set large in ginkgo yellow on the slate, one fan leaf drifting after it, date and time set small at the right.",
    "mode": "jsx",
    "css": "",
    "jsx": "/* @size: 336x48 @look: ginkgo_autumn_drift @at: 12,56 @name: Leaf Fall */\n// The weekday set large in ginkgo yellow on the slate, one fan leaf drifting after it, date and time set small at the right.\nconst YELLOW = '#E9B949', OCHRE = '#C98A2B', VEIN = '#8E5F1C', PAPER = '#E6DFCF';\nconst r2 = (v) => Math.round(v * 10) / 10;\n// One fan leaf drawn like the wallpaper's: a shallow top edge, a round foot, a single dark notch line; rotated and placed.\nconst place = (pts, deg, ox, oy) => {\n  const a = (deg * Math.PI) / 180, c = Math.cos(a), s = Math.sin(a);\n  return pts.map((p) => (typeof p === 'string' ? p : `${r2(ox + p[0] * c - p[1] * s)} ${r2(oy + p[0] * s + p[1] * c)}`)).join(' ');\n};\nconst LEAF = ['M', [-15, -7], 'Q', [0, -14], [15, -7], 'C', [17, 3], [9, 12], [1, 13], 'C', [-8, 13], [-17, 4], [-15, -7], 'Z'];\nconst NOTCH = ['M', [0, -10], 'L', [1, 12]];\nconst ROT = 28, LX = 20, LY = 20;\nconst box = (x, y, w, h) => ({ left: `${x}px`, top: `${y}px`, width: `${w}px`, height: `${h}px` });\n\nexport default function LeafFall() {\n  return (\n    <Widget className=\"relative\" bgExpr=\"#00000000\" touch=\"open_calendar|haptic\" name=\"Leaf Fall\">\n      <div className=\"absolute font-serif leading-none\" style={{ ...box(0, 2, 204, 44), fontSize: '40px', color: YELLOW }} name=\"Weekday\">\n        {f('df(\"EEEE\")')}\n      </div>\n      <svg className=\"absolute\" style={box(206, 0, 40, 40)} viewBox=\"0 0 40 40\" name=\"Leaf\">\n        <path d={place(LEAF, ROT, LX, LY)} fill={OCHRE} />\n        <path d={place(NOTCH, ROT, LX, LY)} fill=\"none\" stroke={VEIN} strokeWidth=\"1\" />\n      </svg>\n      <div className=\"absolute font-serif leading-none text-right\" style={{ ...box(248, 4, 88, 16), fontSize: '14px', color: PAPER }} name=\"Date\">\n        {f('df(\"d MMMM\")')}\n      </div>\n      <div className=\"absolute font-serif leading-none text-right\" style={{ ...box(248, 22, 88, 16), fontSize: '14px', color: PAPER }} name=\"Time\">\n        {f('df(\"HH:mm\")')}\n      </div>\n    </Widget>\n  );\n}"
  },
  {
    "id": "switchback_pass",
    "name": "Trail",
    "w": 336,
    "h": 112,
    "desc": "The wallpaper's switchback drawn as one long trail across the sky; the red marker climbs it with today's steps.",
    "mode": "jsx",
    "css": "",
    "jsx": "/* @size: 336x112 @look: switchback_pass @at: 12,88 @name: Trail */\n// The wallpaper's switchback drawn as one long trail across the sky; the red marker climbs it with today's steps.\nconst LIGHT = '#AEBAAB', SLATE = '#3E4A47', MUTED = '#5F6D68', FLAG = '#C55B3A';\n// The trail's turns, start to summit: long legs climbing to the upper right, each ended by a short switchback.\nconst TURNS = [[128, 100], [172, 90], [154, 81], [236, 62], [216, 52], [290, 35], [272, 26], [324, 14]];\nconst TRAIL = 'M' + TURNS.map((p) => p.join(' ')).join('L');\n// Piecewise position along the trail for p = share of the step goal (0..1).\nconst LEN = TURNS.slice(1).map((p, i) => Math.hypot(p[0] - TURNS[i][0], p[1] - TURNS[i][1]));\nconst TOTAL = LEN.reduce((a, b) => a + b, 0);\nconst CUM = LEN.map((_, i) => LEN.slice(0, i).reduce((a, b) => a + b, 0) / TOTAL);\nconst P = 'clamp(hc(steps)/max(hc(goal),1),0,1)';\nconst along = (k, off) => {\n  let e = String(TURNS[TURNS.length - 1][k] - off);\n  for (let i = LEN.length - 1; i >= 0; i--) {\n    const a = TURNS[i][k], d = TURNS[i + 1][k] - a, c0 = CUM[i], span = LEN[i] / TOTAL;\n    const leg = `${Math.round((a - off) * 10) / 10}+${Math.round(d * 10) / 10}*(${P}-${Math.round(c0 * 1e4) / 1e4})/${Math.round(span * 1e4) / 1e4}`;\n    e = `if(${P}<${Math.round((c0 + span) * 1e4) / 1e4},${leg},${e})`;\n  }\n  return `$${e}$`;\n};\n// The walked part: the trail cut into short pieces, each shown in slate once the flag has passed its middle.\nconst at = (t) => {\n  let i = CUM.findIndex((c, k) => t <= c + LEN[k] / TOTAL + 1e-9);\n  if (i < 0) i = LEN.length - 1;\n  const u = (t - CUM[i]) * TOTAL / LEN[i], a = TURNS[i], b = TURNS[i + 1];\n  return [a[0] + (b[0] - a[0]) * u, a[1] + (b[1] - a[1]) * u].map((v) => Math.round(v * 10) / 10).join(' ');\n};\nconst PIECES = 40;\nconst piece = (j) => {\n  const t0 = j / PIECES, t1 = (j + 1) / PIECES;\n  const mid = CUM.filter((c) => c > t0 && c < t1).map((c) => 'L' + at(c - 1e-9)).join('');\n  return `M${at(t0)}${mid}L${at(t1)}`;\n};\nconst grouped = (v) => f(`if(${v}>999,floor(${v}/1000)+\",\"+tc(lpad,${v}%1000,3,\"0\"),${v})`);\n\nexport default function Trail() {\n  return (\n    <Widget className=\"relative\" bgExpr=\"#00000000\" touch=\"open_app:com.google.android.apps.fitness|haptic\" name=\"Trail\">\n      <svg className=\"absolute inset-0\" viewBox=\"0 0 336 112\" name=\"Switchback\">\n        <path d={TRAIL} fill=\"none\" stroke={LIGHT} strokeWidth=\"2\" />\n        {Array.from({ length: PIECES }, (_, j) => (\n          <path d={piece(j)} fill=\"none\" stroke={SLATE} strokeWidth=\"2\" vis={f(`if(${P}>${(j + 0.5) / PIECES},1,0)`)} />\n        ))}\n      </svg>\n      <div className=\"absolute rounded-full\" style={{ left: '0px', top: '0px', width: '12px', height: '12px', background: FLAG }} xExpr={along(0, 6)} yExpr={along(1, 6)} name=\"Marker\" />\n      <div className=\"absolute font-sans text-[52px] leading-none\" style={{ left: '4px', top: '18px', width: '160px', height: '52px', color: SLATE }} name=\"Steps\">\n        {grouped('hc(steps)')}\n      </div>\n      <div className=\"absolute font-sans text-[16px] leading-none\" style={{ left: '6px', top: '76px', width: '120px', height: '18px', color: MUTED }} name=\"Goal\">\n        of {grouped('hc(goal)')}\n      </div>\n    </Widget>\n  );\n}"
  },
  {
    "id": "lunar_phase_almanac",
    "name": "Phase",
    "w": 336,
    "h": 104,
    "desc": "An almanac entry: tonight's phase in cream serif, and a ring lit to the moon's illumination.",
    "mode": "jsx",
    "css": "",
    "jsx": "/* @size: 336x104 @look: lunar_phase_almanac @at: 12,72 @name: Phase */\n// An almanac entry: tonight's phase in cream serif, and a ring lit to the moon's illumination.\nconst CREAM = '#E9E2C8', DUSK = '#6F7A99', MIST = '#9AA3BF', C = 52, R = 44, T = 6;\nconst box = (x, y, w, h) => ({ left: `${x}px`, top: `${y}px`, width: `${w}px`, height: `${h}px` });\n\nexport default function Phase() {\n  return (\n    <Widget className=\"relative\" bgExpr=\"#00000000\" name=\"Phase\">\n      <svg className=\"absolute\" style={box(0, 0, 104, 104)} viewBox=\"0 0 104 104\" name=\"Track\">\n        <circle cx={C} cy={C} r={R} fill=\"none\" stroke={DUSK} strokeWidth={T} opacity=\"0.6\" />\n      </svg>\n      <Progress kind=\"ring\" value={f('ai(millum)')} thickness={T} roundCap=\"false\" fill={CREAM} track=\"#00000000\"\n        className=\"absolute\" style={box(C - R - T / 2, C - R - T / 2, 2 * R + T, 2 * R + T)} name=\"Illumination\" />\n      <div className=\"absolute font-serif text-[26px] leading-none text-center\" style={{ ...box(C - 32, C - 13, 64, 26), color: CREAM }} name=\"Percent\">\n        {f('ai(millum)')}%\n      </div>\n      <div className=\"absolute font-serif text-[32px] leading-none\" style={{ ...box(124, 22, 212, 36), color: CREAM }} name=\"Phase name\">\n        {f('ai(mphase)')}\n      </div>\n      <div className=\"absolute font-serif text-[15px] leading-none\" style={{ ...box(125, 64, 200, 18), color: MIST }} name=\"Date\">\n        {f('df(\"EEE d MMMM\")')}\n      </div>\n    </Widget>\n  );\n}"
  },
  {
    "id": "pendulum_arcs",
    "name": "Swing",
    "w": 336,
    "h": 136,
    "desc": "One pendulum swing drawn like the wallpaper's arcs: the orange bob rides it from minute 0 (left) to 59 (right), the time hangs above it.",
    "mode": "jsx",
    "css": "",
    "jsx": "/* @size: 336x136 @look: pendulum_arcs @at: 12,56 @name: Swing */\n// One pendulum swing drawn like the wallpaper's arcs: the orange bob rides it from minute 0 (left) to 59 (right), the time hangs above it.\nconst NAVY = '#2B3A55', ORANGE = '#D9643A';\nconst CX = 168, R = 228.9, BOTTOM = 128, CY = BOTTOM - R, HALF = 40.9, BOB = 6;\nconst r2 = (v) => Math.round(v * 100) / 100;\nconst at = (deg) => [r2(CX + R * Math.sin((deg * Math.PI) / 180)), r2(CY + R * Math.cos((deg * Math.PI) / 180))];\nconst [x0, y0] = at(-HALF), [x1, y1] = at(HALF);\nconst ARC = `M${x0} ${y0}A${R} ${R} 0 0 0 ${x1} ${y1}`;\nconst SWING = `(${2 * HALF}*df(m)/59-${HALF})`; // degrees from the vertical\n\nexport default function Swing() {\n  return (\n    <Widget className=\"relative\" bgExpr=\"#00000000\" touch=\"open_clock|haptic\" name=\"Swing\">\n      <svg className=\"absolute inset-0\" viewBox=\"0 0 336 136\" name=\"Arc\">\n        <path d={ARC} fill=\"none\" stroke={NAVY} strokeWidth=\"2\" strokeLinecap=\"round\" />\n      </svg>\n      <div className=\"absolute rounded-full\" style={{ left: '0px', top: '0px', width: `${BOB * 2}px`, height: `${BOB * 2}px`, background: ORANGE }}\n        xExpr={`$${CX}+${R}*sin(${SWING})-${BOB}$`} yExpr={`$${CY}+${R}*cos(${SWING})-${BOB}$`} name=\"Bob\" />\n      <div className=\"absolute font-sans leading-none text-center\" style={{ left: '48px', top: '0px', width: '240px', height: '68px', fontSize: '64px', fontWeight: 300, color: NAVY, letterSpacing: '0.02em' }} name=\"Time\">\n        {f('df(\"HH:mm\")')}\n      </div>\n    </Widget>\n  );\n}"
  },
  {
    "id": "pendulum_arcs_wallpaper",
    "name": "Pendulum Arcs",
    "w": 360,
    "h": 780,
    "desc": "Nested swing paths of a pendulum frozen at full stroke",
    "mode": "jsx",
    "kind": "wallpaper",
    "css": "",
    "jsx": "const PX = 180, PY = 220;\nconst r1 = (v) => Math.round(v * 10) / 10;\nconst C = ['#2B3A55', '#3E5274', '#D9643A', '#2B3A55', '#6C7FA1', '#D9643A', '#2B3A55', '#A9B4C8'];\nconst ARCS = Array.from({ length: 8 }, (_, k) => {\n  const r = 160 + k * 50, s = (46 - k * 3.5) * Math.PI / 180;\n  const x1 = r1(PX - r * Math.sin(s)), x2 = r1(PX + r * Math.sin(s)), y = r1(PY + r * Math.cos(s));\n  return { d: 'M' + x1 + ' ' + y + 'A' + r + ' ' + r + ' 0 0 0 ' + x2 + ' ' + y, x: x2, y, c: C[k] };\n});\nexport default function Wallpaper() {\n  return (\n    <Widget className=\"relative w-full h-full overflow-hidden bg-[#F1E9DA]\" texture=\"grain\">\n      <svg viewBox=\"0 0 360 780\" width=\"360\" height=\"780\" className=\"absolute inset-0 w-full h-full\">\n        {ARCS.map((a) => <path d={a.d} fill=\"none\" stroke={a.c} strokeWidth=\"2.4\" opacity=\"0.85\" />)}\n        <line x1={PX} y1={PY} x2={ARCS[5].x} y2={ARCS[5].y} stroke=\"#2B3A55\" strokeWidth=\"1\" opacity=\"0.6\" />\n        {ARCS.map((a, k) => <circle cx={a.x} cy={a.y} r={k === 5 ? 16 : 5} fill={a.c} />)}\n        <circle cx={PX} cy={PY} r=\"4\" fill=\"#2B3A55\" />\n      </svg>\n    </Widget>\n  );\n}"
  },
  {
    "id": "horizon_bars",
    "name": "Dusk Bars",
    "w": 336,
    "h": 104,
    "desc": "Five slats cut from the wallpaper's sun, thinning as they sink; the gap between the top two slices the time.",
    "mode": "jsx",
    "css": "",
    "jsx": "/* @size: 336x104 @look: horizon_bars @at: 12,96 @name: Dusk Bars */\n// Five slats cut from the wallpaper's sun, thinning as they sink; the gap between the top two slices the time.\nconst CREAM = '#FFF2E2';\n// [top, height, colour]: sun orange down to the water's dusk purple.\nconst BARS = [[0, 30, '#F89E4D'], [33, 29, '#F1854B'], [65, 20, '#E46A4B'], [89, 8, '#A07077'], [101, 3, '#564365']];\nconst box = (x, y, w, h) => ({ left: `${x}px`, top: `${y}px`, width: `${w}px`, height: `${h}px` });\n\nexport default function DuskBars() {\n  return (\n    <Widget className=\"relative\" bgExpr=\"#00000000\" touch=\"open_clock|haptic\" name=\"Dusk Bars\">\n      {BARS.map(([y, h, c], i) => <div key={i} className=\"absolute\" style={{ ...box(0, y, 336, h), background: c }} name={`Bar ${i + 1}`} />)}\n      <div className=\"absolute leading-none text-center\" style={{ ...box(0, 7, 336, 60), fontFamily: 'sans-serif-condensed', fontSize: '68px', fontWeight: 700, color: CREAM }} name=\"Time\">\n        {f('df(\"HH:mm\")')}\n      </div>\n      <div className=\"absolute\" style={{ ...box(0, 30, 336, 3), background: '#000' }} blend=\"dst_out\" name=\"Slice\" />\n      <div className=\"absolute leading-none text-center uppercase\" style={{ ...box(0, 68, 336, 14), fontFamily: 'sans-serif-condensed', fontSize: '13px', fontWeight: 700, color: CREAM, letterSpacing: '0.2em' }} name=\"Sunset\">\n        Sunset {f('ai(sunset)')}\n      </div>\n    </Widget>\n  );\n}"
  },
  {
    "id": "horizon_bars_wallpaper",
    "name": "Horizon Bars",
    "w": 360,
    "h": 780,
    "desc": "A slatted sun sinking into widening bars of dusk",
    "mode": "jsx",
    "kind": "wallpaper",
    "css": "",
    "jsx": "const CUTS = Array.from({ length: 6 }, (_, i) => ({ y: 500 + i * 15, h: 2 + i * 1.6 }));\nconst SEA = Array.from({ length: 7 }, (_, i) => ({ y: 620 + i * 22, h: 3 + i * 2.6, o: 0.25 + i * 0.1 }));\nexport default function Wallpaper() {\n  return (\n    <Widget className=\"relative w-full h-full overflow-hidden bg-[linear-gradient(180deg,#FCEBD8,#F7D9B9_45%,#F2B48F_78%)]\" texture=\"grain\">\n      <svg viewBox=\"0 0 360 780\" width=\"360\" height=\"780\" className=\"absolute inset-0 w-full h-full\">\n        <defs>\n          <linearGradient id=\"sun\" x1=\"0\" y1=\"0\" x2=\"0\" y2=\"1\">\n            <stop offset=\"0\" stopColor=\"#F6A04D\" />\n            <stop offset=\"1\" stopColor=\"#E9684A\" />\n          </linearGradient>\n        </defs>\n        <circle cx=\"180\" cy=\"520\" r=\"96\" fill=\"url(#sun)\" />\n        {CUTS.map((c) => <rect x=\"60\" y={c.y} width=\"240\" height={c.h} fill=\"#F5CFAA\" />)}\n        <rect x=\"0\" y=\"606\" width=\"360\" height=\"174\" fill=\"#F2B48F\" />\n        {SEA.map((b) => <rect x=\"0\" y={b.y} width=\"360\" height={b.h} fill=\"#3B2F5C\" opacity={b.o} />)}\n      </svg>\n    </Widget>\n  );\n}"
  },
  {
    "id": "leaded_mondrian",
    "name": "Panes",
    "w": 336,
    "h": 168,
    "desc": "A small leaded window set into the wallpaper's grey panes; its leading continues the wallpaper's own lines.",
    "mode": "jsx",
    "css": "",
    "jsx": "/* @size: 336x168 @look: leaded_mondrian @at: 12,64 @name: Panes */\n// A small leaded window set into the wallpaper's grey panes; its leading continues the wallpaper's own lines.\nconst LEAD = '#1E1F1C', CHALK = '#D3CEC2', RED = '#BB312B', BLUE = '#2B519D', YELLOW = '#F4CE57';\n// Numerals sit low in their line box, so each pane pads its top a little to centre the digits optically.\n// Leading is 6dp, as in the wallpaper. At @at 12,64 the vertical bar at x 205 sits on the wallpaper's bar at x 217,\n// and the right-hand bar at y 93 on the wallpaper's bar at y 157.\nconst pane = (x, y, w, h) => ({ left: `${x}px`, top: `${y}px`, width: `${w}px`, height: `${h}px` });\n\nexport default function Panes() {\n  return (\n    <Widget className=\"relative\" style={{ background: LEAD }} touch=\"open_clock|haptic\" name=\"Panes\">\n      <div className=\"absolute flex items-center justify-center\" style={{ ...pane(6, 6, 199, 156), background: CHALK, paddingTop: '7px' }} name=\"Time pane\">\n        <span className=\"font-sans text-[64px] leading-none\" style={{ color: LEAD, fontWeight: 700 }}>{f('df(HH:mm)')}</span>\n      </div>\n      <div className=\"absolute flex items-center justify-center\" style={{ ...pane(211, 6, 119, 87), background: RED, paddingTop: '6px' }} touch=\"open_calendar|haptic\" name=\"Day pane\">\n        <span className=\"font-sans text-[56px] leading-none\" style={{ color: CHALK, fontWeight: 700 }}>{f('df(d)')}</span>\n      </div>\n      <div className=\"absolute flex items-center justify-center\" style={{ ...pane(211, 99, 77, 63), background: BLUE, paddingTop: '3px' }} name=\"Battery pane\">\n        <span className=\"font-sans text-[22px] leading-none\" style={{ color: CHALK, fontWeight: 700 }}>{f('bi(level)')}%</span>\n      </div>\n      <div className=\"absolute\" style={{ ...pane(294, 99, 36, 63), background: YELLOW }} name=\"Yellow pane\" />\n    </Widget>\n  );\n}"
  },
  {
    "id": "perspective_floor",
    "name": "Flap",
    "w": 336,
    "h": 120,
    "desc": "A split-flap clock cut from the floor's black squares; the colon is the wallpaper's red ball.",
    "mode": "jsx",
    "css": "",
    "jsx": "/* @size: 336x120 @look: perspective_floor @at: 12,80 @name: Flap */\n// A split-flap clock cut from the floor's black squares; the colon is the wallpaper's red ball.\nconst TILE = '#2B2520', UPPER = '#332C27', BONE = '#EFE7DB', SPLIT = '#15110E', BALL = '#C8553D', W = 72, GAP = 4;\nconst X = [0, W + GAP, 336 - 2 * W - GAP, 336 - W]; // pairs hug the edges; the ball centres in the 40dp middle gap\nconst DIGITS = [f('tc(cut,df(HH),1)'), f('tc(cut,df(HH),-1)'), f('tc(cut,df(mm),1)'), f('tc(cut,df(mm),-1)')];\n\nexport default function Flap() {\n  return (\n    <Widget className=\"relative\" bgExpr=\"#00000000\" touch=\"open_clock|haptic\" name=\"Flap\">\n      {DIGITS.map((d, i) => (\n        <div className=\"absolute flex items-center justify-center rounded-[3px]\" style={{ left: `${X[i]}px`, top: '0px', width: `${W}px`, height: '120px', background: `linear-gradient(180deg, ${UPPER} 50%, ${TILE} 50%)`, paddingTop: '16px' }} name={`Tile ${i + 1}`}>\n          <span className=\"leading-none\" style={{ fontFamily: 'sans-serif-condensed', fontSize: '96px', color: BONE, fontWeight: 700 }}>{d}</span>\n        </div>\n      ))}\n      {X.map((x, i) => (\n        <div className=\"absolute\" style={{ left: `${x}px`, top: '60px', width: `${W}px`, height: '1px', background: SPLIT }} name={`Split ${i + 1}`} />\n      ))}\n      <div className=\"absolute rounded-full\" style={{ left: '158px', top: '50px', width: '20px', height: '20px', background: BALL }} name=\"Ball\" />\n    </Widget>\n  );\n}"
  }
];

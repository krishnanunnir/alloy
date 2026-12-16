import type { JsxPreset } from "./jsx-presets.ts";
/**
 * Craft presets: two light, material-first clocks. Like every built-in, the JSX runs once at compile time
 * (all scales, rays, indices and crazing are generated here) and only formulas move on the phone.
 * Sources avoid backticks and ${} so they sit in plain template literals without escaping.
 */
export const CRAFT_PRESETS: JsxPreset[] = [
  {
    id: "atelier_chrono",
    name: "Atelier",
    w: 336,
    h: 336,
    desc: "A light haute-horlogerie chronograph: guilloché ivory dial, applied gold indices, blued hands, a tachymeter bezel and live 24-hour, battery-reserve and date subdials.",
    mode: 'jsx',
    css: '',
    jsx: `// Atelier: an ivory chronograph in a steel case. The bezel, sunburst guilloché, chapter ring, applied
// indices and the three subdials are generated here; on the phone the case is still layers and only the
// hands move: native live hands in the centre, formula-driven needles in the subdials.
const S = 336, C = 168;
const INK = '#2B241B', BLUE = '#22408C', RED = '#A8322A', MUTED = '#8A7656';
const r2 = (v) => Math.round(v * 100) / 100;
const px = (v) => r2(v) + 'px';
const disc = (cx, cy, r) => ({ left: px(cx - r), top: px(cy - r), width: px(2 * r), height: px(2 * r) });
// Angles are clockwise from 12 o'clock, in degrees.
const pt = (cx, cy, r, deg) => { const a = deg * Math.PI / 180; return [r2(cx + Math.sin(a) * r), r2(cy - Math.cos(a) * r)]; };
const seg = (cx, cy, deg, r0, r1) => 'M' + pt(cx, cy, r0, deg).join(' ') + 'L' + pt(cx, cy, r1, deg).join(' ');
const ticks = (cx, cy, degs, r0, r1) => degs.map((d) => seg(cx, cy, d, r0, r1)).join('');
const steps = (n, span = 360, from = 0) => Array.from({ length: span === 360 ? n : n + 1 }, (_, i) => from + (i * span) / n);
const circle = (cx, cy, r) => 'M' + r2(cx - r) + ' ' + r2(cy) + 'a' + r + ' ' + r + ' 0 1 0 ' + 2 * r + ' 0a' + r + ' ' + r + ' 0 1 0 ' + (-2 * r) + ' 0Z';
const arc = (cx, cy, r, d0, d1) => 'M' + pt(cx, cy, r, d0).join(' ') + 'A' + r + ' ' + r + ' 0 0 1 ' + pt(cx, cy, r, d1).join(' ');

// Sunburst guilloché: fine engraved rays with a polished ray between each pair.
const RAYS = steps(240);
const RAY_DARK = ticks(C, C, RAYS.filter((_, i) => i % 2), 14, 121);
const RAY_LIGHT = ticks(C, C, RAYS.filter((_, i) => i % 2 === 0), 14, 121);

// Chapter ring: fifth-of-a-second, minute and five-minute ticks.
const FIFTHS = [0, 150].map(start => ticks(C, C, steps(300).slice(start, start + 150).filter((_, i) => i % 5), 128.6, 131));
const MINUTES = ticks(C, C, steps(60).filter((_, i) => i % 5), 126.2, 131);
const FIVES = ticks(C, C, steps(12), 124, 131);

// Applied faceted batons; 12 o'clock is doubled. (r, t) = radial and tangential offsets.
function baton(deg, off, dx, dy) {
  const a = deg * Math.PI / 180, s = Math.sin(a), c = Math.cos(a);
  const p = (r, t) => r2(C + s * r + c * (t + off) + dx) + ' ' + r2(C - c * r + s * (t + off) + dy);
  return 'M' + [p(119, -2.7), p(119, 2.7), p(101, 2.1), p(98.6, 0), p(101, -2.1)].join('L') + 'Z';
}
function ridge(deg, off) {
  const a = deg * Math.PI / 180, s = Math.sin(a), c = Math.cos(a);
  const p = (r) => r2(C + s * r + c * off) + ' ' + r2(C - c * r + s * off);
  return 'M' + p(118) + 'L' + p(100.4);
}
const HOUR_DEGS = steps(12);
const batons = (dx, dy) => HOUR_DEGS.map((d) => (d === 0 ? baton(0, -3.7, dx, dy) + baton(0, 3.7, dx, dy) : baton(d, 0, dx, dy))).join('');
const RIDGES = HOUR_DEGS.map((d) => (d === 0 ? ridge(0, -3.7) + ridge(0, 3.7) : ridge(d, 0))).join('');

// Tachymeter: km/h for an event timed by the chronograph seconds hand.
const TACHY = [500, 400, 300, 250, 200, 180, 160, 140, 120, 110, 100, 90, 80, 75, 70, 65, 60].map((v) => ({ v, deg: ((3600 / v) * 6) % 360 }));
const upright = (deg) => (deg > 95 && deg < 265 ? deg + 180 : deg); // keep the lower scale readable

const SUBS = [
  {
    name: '24 Hours', cx: C - 56, cy: C, minor: steps(24), major: steps(4),
    nums: [[0, '24'], [90, '6'], [180, '12'], [270, '18']],
    label: '24 H', labelY: 6.5, rot: f('df(H)*15+df(m)/4'),
  },
  {
    name: 'Reserve', cx: C + 56, cy: C, minor: steps(10, 240, -120), major: steps(2, 240, -120),
    nums: [[-120, '0'], [0, '50'], [120, '100']],
    label: f('if(bi(charging)=1,"CHARGE","RÉSERVE")'), labelY: 12.5, rot: f('clamp(bi(level),0,100)*2.4-120'), low: true,
  },
  {
    name: 'Date', cx: C, cy: C + 56, minor: steps(31), major: [1, 8, 16, 24].map((d) => ((d - 1) * 360) / 31),
    nums: [1, 8, 16, 24].map((d) => [((d - 1) * 360) / 31, String(d)]),
    label: 'QUANTIÈME', labelY: 6.5, rot: f('(df(d)-1)*360/31'),
  },
];
const AZURAGE = Array.from({ length: 15 }, (_, i) => 2.6 + i * 1.6);
// One needle, drawn pointing at 12 in a 54x54 box; the box itself turns with the formula.
const NEEDLE = 'M26.1 32.5L26.8 5.2L27 4.2L27.2 5.2L27.9 32.5Z';

function Sub({ s }) {
  const R = 27;
  return (
    <>
      <div
        className="absolute rounded-full"
        style={{
          ...disc(s.cx, s.cy, R),
          background: 'radial-gradient(circle at 50% 38%,#FAF5EA 0%,#EFE6D3 70%,#E4D8C0 100%)',
          boxShadow: 'inset 0 1.6px 2.2px rgba(80,58,26,0.30), inset 0 -1px 1px rgba(255,255,255,0.95), 0 0 0 0.75px rgba(176,146,92,0.6)',
        }}
        name={s.name + ' Recess'}
      />
      <svg className="absolute" style={disc(s.cx, s.cy, R)} viewBox="0 0 54 54" name={s.name + ' Scale'}>
        <path d={AZURAGE.map((r) => circle(27, 27, r)).join('')} fill="none" stroke="rgba(120,92,48,0.14)" strokeWidth="0.45" />
        <path d={ticks(27, 27, s.minor, 23.4, 25.4)} fill="none" stroke="rgba(43,36,27,0.55)" strokeWidth="0.5" strokeLinecap="round" />
        <path d={ticks(27, 27, s.major, 21.2, 25.4)} fill="none" stroke={INK} strokeWidth="0.95" strokeLinecap="round" />
        {s.low ? <path d={arc(27, 27, 24.4, -120, -72)} fill="none" stroke={RED} strokeWidth="1.8" /> : null}
      </svg>
      {s.nums.map(([deg, text]) => {
        const [x, y] = pt(s.cx, s.cy, 15.6, deg);
        return (
          <div className="absolute flex items-center justify-center font-sans text-[5.6px] font-semibold leading-none" style={{ left: px(x - 7), top: px(y - 3.5), width: '14px', height: '7px', color: INK }}>
            {text}
          </div>
        );
      })}
      <div className="absolute flex items-center justify-center font-sans text-[4.6px] font-semibold uppercase leading-none tracking-[0.18em]" style={{ left: px(s.cx - 16), top: px(s.cy + s.labelY), width: '32px', height: '6px', color: MUTED }} fit="false">
        {s.label}
      </div>
      <div className="absolute" style={disc(s.cx, s.cy, R)} rot={s.rot} name={s.name + ' Hand'}>
        <svg className="absolute inset-0" viewBox="0 0 54 54">
          <path d={NEEDLE} fill={BLUE} />
          <path d={circle(27, 27, 2.1)} fill={BLUE} />
          <path d={circle(27, 27, 0.9)} fill="#D9B970" />
        </svg>
      </div>
    </>
  );
}

// A case part (lug, crown, pusher) centred at radius r on angle deg; its height runs along the radius.
function Part({ r, deg, w, h, bg, radius, children, name }) {
  const [x, y] = pt(C, C, r, deg);
  return (
    <div
      className="absolute"
      style={{ left: px(x - w / 2), top: px(y - h / 2), width: px(w), height: px(h), background: bg, borderRadius: px(radius), boxShadow: '0 2px 4px rgba(70,52,28,0.22), inset 0 0 0 0.6px rgba(60,50,36,0.25)' }}
      rot={String(deg)}
      name={name}
    >
      {children}
    </div>
  );
}

const STEEL_X = 'linear-gradient(90deg,#A8A296 0%,#F4F2EE 42%,#D9D5CD 60%,#9C9689 100%)';

export default function Atelier() {
  return (
    <Widget
      className="relative overflow-hidden rounded-[36px]"
      style={{ background: 'radial-gradient(circle at 50% 34%,#FCFAF5 0%,#F1ECE3 62%,#E6DED1 100%)' }}
      texture="grain"
      textureAlpha={0.03}
      touch="open_clock|haptic"
      name="Atelier"
    >
      {[27, -27, 153, 207].map((d) => <Part r={157} deg={d} w={17} h={30} radius={6} bg={STEEL_X} name="Lug" />)}
      {[60, 120].map((d) => <Part r={158} deg={d} w={11} h={13} radius={2.5} bg={STEEL_X} name="Pusher" />)}
      <Part r={159} deg={90} w={26} h={15} radius={3.5} bg={STEEL_X} name="Crown">
        <svg className="absolute inset-0" viewBox="0 0 26 15">
          <path d={Array.from({ length: 11 }, (_, i) => 'M' + (3 + i * 2) + ' 1.5L' + (3 + i * 2) + ' 13.5').join('')} fill="none" stroke="rgba(70,62,50,0.35)" strokeWidth="0.6" />
        </svg>
      </Part>

      <div
        className="absolute rounded-full"
        style={{
          ...disc(C, C, 156),
          background: 'conic-gradient(#BDB8AE 0deg,#F6F4F0 50deg,#A9A397 130deg,#ECE9E3 200deg,#9E988C 270deg,#F4F2ED 330deg,#BDB8AE 360deg)',
          boxShadow: '0 14px 28px rgba(70,52,28,0.22), 0 3px 6px rgba(70,52,28,0.16), inset 0 0 0 1px rgba(255,255,255,0.55)',
        }}
        name="Case"
      />
      <div
        className="absolute rounded-full"
        style={{
          ...disc(C, C, 149.5),
          background: 'conic-gradient(#ECE9E3 0deg,#FFFFFF 40deg,#D8D4CC 120deg,#F8F6F2 190deg,#D1CCC2 260deg,#FFFFFF 320deg,#ECE9E3 360deg)',
          boxShadow: 'inset 0 0 0 0.75px rgba(60,50,35,0.28), inset 0 1.5px 1px rgba(255,255,255,0.9), 0 0 0 0.6px rgba(60,50,35,0.2)',
        }}
        name="Bezel"
      />
      <svg className="absolute inset-0" viewBox={'0 0 ' + S + ' ' + S} name="Tachymeter Scale">
        <path d={ticks(C, C, steps(60), 148, 149.4)} fill="none" stroke="rgba(43,36,27,0.45)" strokeWidth="0.5" />
        <path d={ticks(C, C, TACHY.map((t) => t.deg), 146.6, 149.4)} fill="none" stroke={INK} strokeWidth="0.9" />
      </svg>
      {TACHY.map(({ v, deg }) => {
        const [x, y] = pt(C, C, 142.6, deg);
        return (
          <div className="absolute flex items-center justify-center font-sans text-[6.4px] font-semibold leading-none" style={{ left: px(x - 12), top: px(y - 4), width: '24px', height: '8px', color: INK }} rot={String(r2(upright(deg)))} fit="false">
            {v}
          </div>
        );
      })}
      {(() => {
        const [x, y] = pt(C, C, 142.6, 21.6);
        return (
          <div className="absolute flex items-center justify-center font-sans text-[5px] font-semibold uppercase leading-none tracking-[0.22em]" style={{ left: px(x - 24), top: px(y - 3.5), width: '48px', height: '7px', color: RED }} rot="21.6" fit="false">
            Tachymètre
          </div>
        );
      })()}

      <div className="absolute rounded-full" style={{ ...disc(C, C, 137), background: 'linear-gradient(180deg,#C2B393 0%,#EFE6D2 100%)', boxShadow: 'inset 0 2px 3px rgba(60,45,20,0.38)' }} name="Rehaut" />
      <div className="absolute rounded-full" style={{ ...disc(C, C, 134.5), background: 'radial-gradient(circle at 50% 38%,#FFFDF8 0%,#F7F0E2 52%,#EADFC9 100%)' }} name="Dial" />
      <svg className="absolute inset-0" viewBox={'0 0 ' + S + ' ' + S} name="Guilloché">
        <path d={RAY_DARK} fill="none" stroke="rgba(146,112,58,0.13)" strokeWidth="0.55" />
        <path d={RAY_LIGHT} fill="none" stroke="rgba(255,255,255,0.75)" strokeWidth="0.55" />
      </svg>
      <div
        className="absolute rounded-full"
        style={{
          ...disc(C, C, 134.5),
          background: 'conic-gradient(rgba(255,255,255,0) 0deg,rgba(255,255,255,0.55) 38deg,rgba(255,255,255,0) 88deg,rgba(160,126,70,0.10) 150deg,rgba(255,255,255,0) 200deg,rgba(255,255,255,0.5) 228deg,rgba(255,255,255,0) 278deg,rgba(160,126,70,0.10) 330deg,rgba(255,255,255,0) 360deg)',
        }}
        name="Sheen"
      />

      <svg className="absolute inset-0" viewBox={'0 0 ' + S + ' ' + S} name="Chapter Ring">
        <path d={circle(C, C, 131.4) + circle(C, C, 124)} fill="none" stroke="rgba(43,36,27,0.5)" strokeWidth="0.45" />
        {FIFTHS.map(d => <path d={d} fill="none" stroke="rgba(43,36,27,0.42)" strokeWidth="0.35" /> )}
        <path d={MINUTES} fill="none" stroke="rgba(43,36,27,0.75)" strokeWidth="0.6" />
        <path d={FIVES} fill="none" stroke={INK} strokeWidth="1.3" />
      </svg>

      <svg className="absolute inset-0" viewBox={'0 0 ' + S + ' ' + S} name="Applied Indices">
        <defs>
          <linearGradient id="gold" x1="0" y1="0" x2="1" y2="1">
            <stop offset="0" stopColor="#F7E8BA" />
            <stop offset="0.32" stopColor="#C89B47" />
            <stop offset="0.55" stopColor="#F2DA9E" />
            <stop offset="1" stopColor="#97712E" />
          </linearGradient>
        </defs>
        <path d={batons(0.9, 1.4)} fill="rgba(74,52,18,0.30)" />
        <path d={batons(0, 0)} fill="url(#gold)" stroke="rgba(120,88,34,0.55)" strokeWidth="0.35" />
        <path d={RIDGES} fill="none" stroke="rgba(255,250,232,0.95)" strokeWidth="0.55" strokeLinecap="round" />
      </svg>

      <div className="absolute flex flex-col items-center" style={{ left: px(C - 60), top: px(C - 88), width: '120px' }} name="Signature">
        <div className="font-serif text-[14px] leading-[16px] text-center w-[114px]" style={{ color: INK }}>ATELIER</div>
        <div className="mt-[2px] font-sans text-[4.8px] font-semibold uppercase leading-[6px] tracking-[0.3em]" style={{ color: MUTED }}>Chronographe · Automatique</div>
      </div>
      <div
        className="absolute flex items-center justify-center font-sans text-[7.5px] font-bold uppercase leading-none tracking-[0.12em]"
        style={{ left: px(C - 14), top: px(C - 46), width: '28px', height: '12px', color: INK, background: 'linear-gradient(180deg,#FFFFFF,#F3EEE4)', borderRadius: '1.5px', boxShadow: 'inset 0 1px 1.5px rgba(60,45,20,0.35), 0 0 0 1px #C9A55C, 0 0 0 1.6px rgba(120,88,34,0.4)' }}
        name="Day Window"
      >
        {f('df("EEE")')}
      </div>

      {SUBS.map((s) => <Sub s={s} />)}

      <Clock
        kind="minimal"
        live
        showSec
        dial="transparent"
        tick="transparent"
        hand={BLUE}
        accent={RED}
        hands="taper"
        handWidth={1.25}
        hourLen={58}
        minLen={90}
        secLen={95}
        data-brand=""
        data-show-date="false"
        className="absolute"
        style={disc(C, C, 144)}
        name="Hands"
      />
      <div className="absolute rounded-full" style={{ ...disc(C, C, 4.2), background: 'radial-gradient(circle at 35% 30%,#FFF4D2 0%,#D6B060 55%,#8C6A2C 100%)', boxShadow: '0 1px 2px rgba(60,40,10,0.4)' }} name="Cannon Cap" />
      <div className="absolute rounded-full" style={{ ...disc(C, C, 1.3), background: '#6E2A22' }} name="Jewel" />
    </Widget>
  );
}
`,
  },
  {
    id: "porcelain_clock",
    name: "Porcelain",
    w: 336,
    h: 168,
    desc: "A glazed porcelain tile with raised tone-on-tone digits, an engraved date, a cobalt-rimmed minute knob and day ring, and tactile battery and weather pills.",
    mode: 'jsx',
    css: '',
    jsx: `// Porcelain: a glazed white tile. The time is raised out of the glaze (a light edge, a cast shadow and a
// curved face, all native text layers), the date is pressed into it, and a turned ceramic knob points at
// the minute inside a cobalt day ring. Crazing and every dot are generated here at compile time.
const W = 336, H = 168;
const KX = 266, KY = 84; // knob centre
const COBALT = '#2F4C9A';
const r2 = (v) => Math.round(v * 100) / 100;
const px = (v) => r2(v) + 'px';
const box = (x, y, w, h) => ({ left: px(x), top: px(y), width: px(w), height: px(h) });
const disc = (cx, cy, r) => box(cx - r, cy - r, 2 * r, 2 * r);
const circle = (cx, cy, r) => 'M' + r2(cx - r) + ' ' + r2(cy) + 'a' + r + ' ' + r + ' 0 1 0 ' + 2 * r + ' 0a' + r + ' ' + r + ' 0 1 0 ' + (-2 * r) + ' 0Z';
const pt = (cx, cy, r, deg) => { const a = deg * Math.PI / 180; return [r2(cx + Math.sin(a) * r), r2(cy - Math.cos(a) * r)]; };

// Deterministic crazing: a few wandering hairlines in the glaze, identical on every compile.
function rng(seed) { let s = seed; return () => ((s = (s * 16807) % 2147483647) / 2147483647); }
const rand = rng(11);
const CRACKS = Array.from({ length: 10 }, () => {
  let x = rand() * W, y = rand() * H, a = rand() * Math.PI * 2;
  const pts = [[x, y]];
  for (let i = 0, n = 3 + Math.floor(rand() * 4); i < n; i++) {
    a += (rand() - 0.5) * 1.3;
    const len = 9 + rand() * 20;
    x += Math.cos(a) * len; y += Math.sin(a) * len;
    pts.push([x, y]);
  }
  return pts;
});
const craze = (dy) => CRACKS.map((pts) => 'M' + pts.map(([x, y]) => r2(x) + ' ' + r2(y + dy)).join('L')).join('');

// Five-minute dimples pressed around the knob: a shadowed top lip and a lit bottom lip.
const DIMPLES = Array.from({ length: 12 }, (_, i) => pt(KX, KY, 43.5, i * 30));
const dots = (dy, r) => DIMPLES.map(([x, y]) => circle(x, y + dy, r)).join('');
const TURNS = Array.from({ length: 8 }, (_, i) => 6 + i * 4);

// Raised text: a lit upper edge, a body that casts the shadow, then a curved glaze face on top.
function Raised({ x, y, w, h, cls, children, name }) {
  const c = 'absolute ' + cls;
  return (
    <>
      <div className={c} style={{ ...box(x - 0.8, y - 1.2, w, h), color: '#FFFFFF' }} name={name + ' Edge'}>{children}</div>
      <div className={c} style={{ ...box(x, y, w, h), color: '#E7E3DA', textShadow: '1px 3px 4px rgba(96,80,58,0.36)' }} name={name + ' Shadow'}>{children}</div>
      <div
        className={c}
        style={{ ...box(x, y, w, h), color: 'transparent', background: 'linear-gradient(180deg,#F9F8F4 0%,#D8D2C7 50%,#B4AA9C 100%)', WebkitBackgroundClip: 'text', backgroundClip: 'text' }}
        name={name}
      >
        {children}
      </div>
    </>
  );
}

// Pressed-in text: a lit lower lip, a shadowed upper lip, then the cavity.
function Engraved({ x, y, w, h, cls, children, name }) {
  const c = 'absolute ' + cls;
  return (
    <>
      <div className={c} style={{ ...box(x, y + 0.9, w, h), color: '#FFFFFF' }} name={name + ' Lip'}>{children}</div>
      <div className={c} style={{ ...box(x, y - 0.6, w, h), color: 'rgba(92,78,58,0.55)' }} name={name + ' Shade'}>{children}</div>
      <div className={c} style={{ ...box(x, y, w, h), color: '#A69D8E' }} name={name}>{children}</div>
    </>
  );
}

function Pill({ x, w, dot, children, name }) {
  return (
    <div
      className="absolute flex items-center gap-[6px] rounded-full px-[9px]"
      style={{
        ...box(x, 128, w, 22),
        background: 'linear-gradient(180deg,#FDFCFA 0%,#ECE8E0 100%)',
        boxShadow: '-2px -2px 4px rgba(255,255,255,0.95), 2px 3px 6px rgba(104,88,64,0.24), inset 0 1px 0 #FFFFFF, inset 0 -1px 1px rgba(120,104,82,0.14)',
      }}
      name={name}
    >
      <div className="size-[7px] shrink-0 rounded-full" style={{ background: COBALT, boxShadow: 'inset 0 -1px 1px rgba(10,20,60,0.35), inset 0 1px 0.5px rgba(255,255,255,0.45)' }} bgExpr={dot} />
      <div className="flex-1 truncate font-mono text-[10px] font-semibold leading-none" style={{ color: '#6E665A' }}>{children}</div>
    </div>
  );
}

export default function Porcelain() {
  return (
    <Widget
      className="relative overflow-hidden rounded-[30px]"
      style={{
        background: 'radial-gradient(circle at 20% 14%,#FFFFFF 0%,#F7F5F0 36%,#EDE9E1 100%)',
        boxShadow: 'inset 0 1px 0 #FFFFFF, inset 0 -2px 3px rgba(120,105,85,0.14), inset 0 0 0 0.75px rgba(120,105,85,0.12)',
      }}
      texture="grain"
      textureAlpha={0.022}
      touch="open_clock|haptic"
      name="Porcelain"
    >
      <svg className="absolute inset-0" viewBox={'0 0 ' + W + ' ' + H} name="Crazing">
        <path d={craze(0.6)} fill="none" stroke="rgba(255,255,255,0.8)" strokeWidth="0.6" />
        <path d={craze(0)} fill="none" stroke="rgba(140,124,98,0.10)" strokeWidth="0.45" />
      </svg>
      <div className="absolute rounded-[23px]" style={{ ...box(7, 7, W - 14, H - 14), border: '1px solid rgba(47,76,154,0.30)' }} name="Cobalt Rim" />
      <div className="absolute rounded-[20px]" style={{ ...box(10.5, 10.5, W - 21, H - 21), border: '0.5px solid rgba(47,76,154,0.22)' }} name="Cobalt Rim Inner" />

      <Raised x={24} y={24} w={186} h={70} cls="font-sans text-[62px] font-medium leading-[70px] tracking-[-0.02em]" name="Time">
        {f('df("HH:mm")')}
      </Raised>

      <div className="absolute" style={{ ...box(27, 99, 178, 1), background: 'rgba(96,80,58,0.22)' }} name="Groove" />
      <div className="absolute" style={{ ...box(27, 100, 178, 1), background: 'rgba(255,255,255,0.95)' }} name="Groove Lip" />

      <Engraved x={27} y={107} w={180} h={13} cls="font-sans text-[9.5px] font-bold uppercase leading-[13px] tracking-[0.2em] truncate" name="Date">
        {f('df("EEEE · d MMMM")')}
      </Engraved>

      <Pill x={24} w={60} dot={f('if(bi(charging)=1, "#3F8A68", bi(level)<=20, "#B4432F", "' + COBALT + '")')} name="Battery">
        {f('bi(level)')}%
      </Pill>
      <Pill x={92} w={114} dot={f('if(ai(isday)=1, "#C98A2B", "' + COBALT + '")')} name="Weather">
        {f('wi(temp)')}° {f('wi(cond)')}
      </Pill>

      <div
        className="absolute rounded-full"
        style={{ ...disc(KX, KY, 56), background: 'radial-gradient(circle at 50% 60%,#F1EEE8 0%,#E7E2D9 100%)', boxShadow: 'inset 3px 4px 8px rgba(110,95,75,0.30), inset -3px -3px 6px rgba(255,255,255,0.95)' }}
        name="Well"
      />
      <Progress
        value={f('(df(H)*60+df(m))/14.4')}
        kind="ring"
        thickness={3.5}
        roundCap
        fill={COBALT}
        endFill="#6C88D2"
        track="rgba(110,95,75,0.10)"
        className="absolute"
        style={disc(KX, KY, 51)}
        name="Day Ring"
      />
      <svg className="absolute inset-0" viewBox={'0 0 ' + W + ' ' + H} name="Dimples">
        <path d={dots(0.7, 1.7)} fill="#FFFFFF" />
        <path d={dots(-0.4, 1.6)} fill="rgba(92,78,58,0.42)" />
        <path d={dots(0, 1.3)} fill="#E2DDD3" />
      </svg>

      <div
        className="absolute rounded-full"
        style={{
          ...disc(KX, KY, 37),
          background: 'radial-gradient(circle at 38% 30%,#FFFFFF 0%,#F6F4EF 44%,#E2DDD3 100%)',
          boxShadow: '4px 6px 12px rgba(100,85,65,0.30), -3px -3px 6px rgba(255,255,255,0.9), inset 0 1px 1px #FFFFFF, inset 0 -2px 3px rgba(120,105,85,0.16)',
        }}
        name="Knob"
      />
      <svg className="absolute" style={disc(KX, KY, 37)} viewBox="0 0 74 74" name="Knob Turnings">
        <path d={TURNS.map((r) => circle(37, 37, r)).join('')} fill="none" stroke="rgba(140,124,98,0.11)" strokeWidth="0.5" />
      </svg>
      <div className="absolute" style={disc(KX, KY, 37)} rot={f('df(m)*6')} name="Minute Dimple">
        <div
          className="absolute rounded-full"
          style={{ ...box(31.5, 5, 11, 11), background: '#E6E1D7', boxShadow: 'inset 1px 2px 2px rgba(90,75,55,0.38), inset -1px -1px 1px rgba(255,255,255,0.95)' }}
        />
        <div className="absolute rounded-full" style={{ ...box(34.5, 8, 5, 5), background: COBALT, boxShadow: 'inset 0 1px 0.5px rgba(255,255,255,0.45)' }} />
      </div>
      <Engraved x={KX - 20} y={KY + 9} w={40} h={10} cls="text-center font-sans text-[7px] font-bold uppercase leading-[10px] tracking-[0.24em]" name="Hour">
        {f('df("h a")')}
      </Engraved>
    </Widget>
  );
}
`,
  },
];

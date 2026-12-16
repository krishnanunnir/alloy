import type { JsxPreset } from './jsx-presets.ts';

/**
 * Light landscape presets: Strata (generated survey strata) and Solstice (an illustrated pastel valley),
 * each as a live wallpaper plus a matching 4x2 widget. Terrain, occlusion and scenery are computed at
 * compile time; light, weather, season and forecasts are live formulas on the phone.
 */
export const LANDSCAPE_PRESETS: JsxPreset[] = [
  {
    id: 'strata_wallpaper',
    name: 'Strata',
    w: 360,
    h: 780,
    kind: 'wallpaper',
    desc: "A live wallpaper: generated survey strata on map paper. The sky, sun, moon, river and weather follow your real sunrise, sunset and forecast.",
    mode: 'jsx',
    css: '',
    jsx: `// Strata: a generated terrain drawn as survey strata, one ink line per depth, on warm map paper.
// Ridges, hidden-line occlusion, the river and the spot heights are computed here; the sky, sun, moon,
// clouds, rain, snow, fog and the temperature wash all follow the live weather and real sunrise/sunset.
const W = 360, H = 780;
const HY = 384; // far strata baseline (the horizon)
const ROWS = 30, COLS = 34;
const L = 28; // text column

// ---- Live light, in minutes against today's sunrise/sunset (evaluated on the phone) ----
const N = '(df(H)*60+df(m))';
const RISE = '(tc(split,ai(sunrise),":",0)*60+tc(split,ai(sunrise),":",1))';
const SET = '(tc(split,ai(sunset),":",0)*60+tc(split,ai(sunset),":",1))';
const pct = (e) => \`$clamp(\${e},0,100)$\`;
const DARK = \`max(\${RISE}-\${N},\${N}-\${SET})*2.2\`;
const NIGHT = pct(DARK);
const DAYLIT = pct(\`100-\${DARK}\`);
const WARM = pct(\`(100-min(abs(\${N}-\${RISE}),abs(\${N}-\${SET})))*2\`);
const SUN_A = \`180*clamp((\${N}-\${RISE})/(\${SET}-\${RISE}),-0.12,1.12)\`;
const MOON_A = \`180*clamp(((\${N}-\${SET}+1440)%1440)/(1440-\${SET}+\${RISE}),-0.12,1.12)\`;
const CX = 196, RX = 150, RY = 54; // sun/moon path, an ellipse standing on the horizon
const arcX = (a, r) => \`$\${CX}-\${RX}*cos(\${a})-\${r}$\`;
const arcY = (a, r) => \`$\${HY}-\${RY}*sin(\${a})-\${r}$\`;

// ---- Live weather ----
const COND = 'tc(low,wi(cond))';
const has = (w) => \`tc(count,\${COND},"\${w}")\`;
const WET = \`(\${has('rain')}+\${has('drizzle')}+\${has('shower')}+\${has('storm')})\`;
const RAIN = \`$if(\${WET}>0,1,0)$\`;
const SNOW = \`$if(\${has('snow')}+\${has('sleet')}>0,1,0)$\`;
const FOG = \`$if(\${has('fog')}+\${has('mist')}+\${has('haze')}>0,85,0)$\`;
const CLOUDS = \`$if(\${WET}+\${has('snow')}+\${has('overcast')}+\${has('fog')}>0,96,\${has('partly')}>0,60,\${has('cloud')}>0,86,12)$\`;
const HOT = pct('(wi(temp)-14)*4.5');
const COLD = pct('(12-wi(temp))*4.5');

// ---- Terrain ----
function rng(seed) {
  let s = seed;
  return () => ((s = (s * 16807) % 2147483647) / 2147483647);
}
const r1 = (v) => Math.round(v * 10) / 10;
const g = (x, y, sx, sy) => Math.exp(-(x * x) / (sx * sx) - (y * y) / (sy * sy));
const river = (Y) => 0.22 * Math.sin(Y * 1.9 + 0.6) - 0.08;
function height(X, Y) {
  const h = 0.62 * g(X + 0.62, Y - 2.3, 0.55, 0.5) // the massif
    + 0.48 * g(X - 0.95, Y - 2.0, 0.5, 0.6) // its eastern shoulder
    + 0.3 * g(X - 0.2, Y - 2.75, 0.9, 0.3) // a far ridge
    + 0.1 * (1 + Math.sin(X * 3.3 + Y * 2.1)) // rolling ground
    + 0.05 * Math.sin(X * 8.1 - Y * 3.7) + 0.025 * Math.sin(X * 17.3 + Y * 6.1);
  const d = (X - river(Y)) / 0.2;
  return Math.max(0, h * (1 - 0.75 * Math.exp(-d * d))); // the river cuts its valley
}
// Row z runs 0 (far) to 1 (near): perspective widens, deepens and lifts each line.
const persp = (z) => 0.55 + 2.4 * z ** 1.5;
const depth = (z) => 3.2 * (1 - z);
const base = (z) => HY + (H + 30 - HY) * z ** 1.8;
const amp = (z) => 46 + 250 * z ** 1.35;
const worldX = (x, z) => (x - 180) / (180 * persp(z));
const surface = (x, z) => base(z) - height(worldX(x, z), depth(z)) * amp(z);
const zOf = (i) => i / (ROWS - 1);
const hidden = (x, y, i) => { // a nearer line rises above this point
  for (let j = i + 1; j < ROWS; j++) if (surface(x, zOf(j)) < y - 0.5) return true;
  return false;
};

const ROW_PATHS = Array.from({ length: ROWS }, (_, i) => {
  const z = zOf(i);
  const pts = Array.from({ length: COLS }, (_, k) => {
    const x = -8 + (k / (COLS - 1)) * (W + 16);
    return \`\${r1(x)} \${r1(surface(x, z))}\`;
  });
  const index = i % 5 === 0; // index contours are drawn heavier, as on a survey sheet
  return {
    d: \`M-8 \${H + 4}L\${pts.join('L')}L\${W + 8} \${H + 4}Z\`,
    fill: i < 8 ? '#EFEBE4' : '#F2ECE1',
    stroke: \`rgba(44,50,64,\${(0.15 + 0.58 * z + (index ? 0.14 : 0)).toFixed(2)})\`,
    width: r1(0.5 + 0.85 * z + (index ? 0.4 : 0)),
  };
});

// The river: where it crosses each strata line, kept only where no nearer line hides it.
const RIVER = Array.from({ length: ROWS }, (_, i) => {
  const z = zOf(i);
  const x = 180 + river(depth(z)) * 180 * persp(z);
  const y = surface(x, z);
  return { x, y, z, seen: x > -4 && x < W + 4 && !hidden(x, y, i) };
});
function riverPath(from, to) {
  let d = '', pen = false;
  for (let i = from; i < to; i++) {
    const p = RIVER[i];
    if (!p.seen) { pen = false; continue; }
    d += \`\${pen ? 'L' : 'M'}\${r1(p.x)} \${r1(p.y)}\`;
    pen = true;
  }
  return d;
}
const RIVER_FAR = riverPath(0, 17);
const RIVER_NEAR = riverPath(16, ROWS);

// Spot heights sit on index contours, wherever that line is in view.
const SPOTS = [[10, 66], [15, 300], [20, 92], [25, 236]].map(([i, x]) => {
  const y = surface(x, zOf(i));
  return { x, y, label: String(2400 - i * 60), seen: !hidden(x, y, i) };
}).filter((s) => s.seen);

const dots = (ps) => ps.map(([x, y, r]) => \`M\${r1(x - r)} \${r1(y)}a\${r} \${r} 0 1 0 \${r1(2 * r)} 0a\${r} \${r} 0 1 0 \${r1(-2 * r)} 0Z\`).join('');
const rs = rng(19);
const STARS = dots(Array.from({ length: 32 }, () => [rs() * W, 20 + rs() * (HY - 60), rs() < 0.2 ? 1.3 : 0.7]));
const RAIN_D = Array.from({ length: 80 }, () => \`M\${r1(rs() * (W + 40))} \${r1(-30 + rs() * (H + 30))}l-3.2 11\`).join('');
const SNOW_D = dots(Array.from({ length: 44 }, () => [rs() * (W + 20), -60 + rs() * (H + 60), r1(1 + rs() * 1.5)]));

// ---- Pieces ----
const box = (x, y, w, h) => ({ left: \`\${x}px\`, top: \`\${y}px\`, width: \`\${w}px\`, height: \`\${h}px\` });
function Layer({ opacity, bg, top = 0, h = HY + 40, name, blend }) {
  return <div className="absolute" style={{ ...box(0, top, W, h), background: bg }} opacityExpr={opacity} blend={blend} name={name} />;
}
function Art({ children, name, opacity, vis, anim }) {
  return (
    <svg className="absolute inset-0" viewBox={\`0 0 \${W} \${H}\`} opacityExpr={opacity} vis={vis} anim={anim} name={name}>
      {children}
    </svg>
  );
}
// A cloud is a few overlapping puffs over a flat base.
function Cloud({ x, y, s, drift }) {
  const puffs = [[0, 10, 26], [16, 0, 34], [40, 4, 30], [60, 12, 22]];
  return (
    <div className="absolute" style={box(x, y, 96 * s, 40 * s)} anim={\`loop_return:complex:dur=\${drift}:ease=normal:kf=0(x=0)|100(x=22)\`}>
      {puffs.map(([px, py, d]) => (
        <div className="absolute rounded-full" style={{ ...box(px * s, py * s, d * s, d * s), background: 'rgba(255,255,255,0.92)' }} />
      ))}
      <div className="absolute rounded-full" style={{ ...box(4 * s, 24 * s, 84 * s, 12 * s), background: 'rgba(255,255,255,0.92)', boxShadow: '0 5px 10px rgba(110,120,150,0.12)' }} />
    </div>
  );
}
function Mist({ y, h, dur }) {
  return (
    <div
      className="absolute"
      style={{ ...box(-40, y, W + 80, h), background: 'linear-gradient(180deg,rgba(250,248,244,0) 0%,rgba(250,248,244,0.92) 50%,rgba(250,248,244,0) 100%)' }}
      anim={\`loop_return:complex:dur=\${dur}:ease=normal:kf=0(x=-18)|100(x=18)\`}
    />
  );
}
const INK = '#1E2330';
const DIM = '#5C6273';
const MONO = 'absolute font-mono text-[10px] font-semibold uppercase tracking-[0.2em]';

export default function Strata() {
  return (
    <Widget className="relative overflow-hidden" style={{ background: '#F2ECE1' }} texture="grain" textureAlpha={0.05} name="Strata">
      {/* Sky: day underneath, golden hour and a pale lavender night cross-fading over it */}
      <Layer bg="linear-gradient(180deg,#BCD4E6 0%,#D9E6EE 52%,#F1ECE3 100%)" name="Day Sky" />
      <Layer bg="linear-gradient(180deg,#E3BFC6 0%,#F2CDB6 50%,#F6E3CC 100%)" opacity={WARM} name="Golden Sky" />
      <Layer bg="linear-gradient(180deg,#AEB4D6 0%,#CACBE2 55%,#E8E2EA 100%)" opacity={NIGHT} name="Night Sky" />
      <Art opacity={NIGHT} name="Stars"><path d={STARS} fill="#FFFFFF" /></Art>

      {/* Sun (warmer as it nears the horizon) and the moon, with its real phase */}
      <div className="absolute" style={box(0, 0, 52, 52)} xExpr={arcX(SUN_A, 26)} yExpr={arcY(SUN_A, 26)} opacityExpr={DAYLIT} name="Sun">
        <div className="absolute rounded-full" style={{ ...box(4, 4, 44, 44), background: 'radial-gradient(circle,#FFF7E6 0%,#FBE0B8 58%,#F5BE8E 100%)', boxShadow: '0 0 40px 16px rgba(250,206,160,0.45)' }} />
        <div className="absolute rounded-full" style={{ ...box(4, 4, 44, 44), background: 'radial-gradient(circle,#FCD9B8 0%,#F4A07A 100%)' }} opacityExpr={WARM} />
      </div>
      <div className="absolute" style={box(0, 0, 32, 32)} xExpr={arcX(MOON_A, 16)} yExpr={arcY(MOON_A, 16)} opacityExpr={NIGHT} name="Moon">
        <div className="absolute rounded-full overflow-hidden" style={{ ...box(0, 0, 32, 32), background: '#FBF8F0', boxShadow: '0 0 22px 6px rgba(255,255,255,0.5)' }}>
          <div className="absolute rounded-full" style={{ ...box(0, 0, 32, 32), background: '#C3C5DE' }} xExpr="$clamp(ai(millum),0,100)/100*36$" />
        </div>
      </div>

      {/* Weather in the sky */}
      <div className="absolute inset-0" opacityExpr={CLOUDS} name="Clouds">
        <Cloud x={196} y={150} s={1.15} drift={42000} />
        <Cloud x={14} y={300} s={0.8} drift={36000} />
        <Cloud x={250} y={318} s={0.62} drift={30000} />
      </div>

      {/* The strata, far to near: each line is filled with paper so nearer ground hides what is behind it */}
      <Art name="Strata">
        {ROW_PATHS.map((r) => <path d={r.d} fill={r.fill} stroke={r.stroke} strokeWidth={r.width} strokeLinejoin="round" />)}
      </Art>
      <Art name="River">
        <path d={RIVER_FAR} fill="none" stroke="#7FA6C4" strokeWidth={1.4} strokeLinecap="round" strokeLinejoin="round" />
        <path d={RIVER_NEAR} fill="none" stroke="#7FA6C4" strokeWidth={2.6} strokeLinecap="round" strokeLinejoin="round" />
      </Art>
      <Art vis={RAIN} name="River in Spate">
        <path d={RIVER_FAR} fill="none" stroke="#6C97BA" strokeWidth={2.6} strokeLinecap="round" strokeLinejoin="round" />
        <path d={RIVER_NEAR} fill="none" stroke="#6C97BA" strokeWidth={4.6} strokeLinecap="round" strokeLinejoin="round" />
      </Art>
      {SPOTS.map((s) => (
        <div className="absolute font-mono text-[7.5px] font-semibold text-center leading-none" style={{ ...box(s.x - 13, s.y - 5, 26, 10), color: 'rgba(44,50,64,0.62)', background: '#F2ECE1', paddingTop: '1px' }}>
          {s.label}
        </div>
      ))}

      {/* Air over the land: horizon haze by light, then a wash that warms or cools with the temperature */}
      <Layer top={HY - 70} h={230} bg="linear-gradient(180deg,rgba(220,231,238,0) 0%,rgba(220,231,238,0.7) 38%,rgba(220,231,238,0) 100%)" name="Haze" />
      <Layer top={HY - 70} h={230} bg="linear-gradient(180deg,rgba(246,208,174,0) 0%,rgba(246,208,174,0.7) 38%,rgba(246,208,174,0) 100%)" opacity={WARM} name="Golden Haze" />
      <Layer top={HY - 70} h={230} bg="linear-gradient(180deg,rgba(200,200,228,0) 0%,rgba(200,200,228,0.75) 38%,rgba(200,200,228,0) 100%)" opacity={NIGHT} name="Night Haze" />
      <Layer top={HY - 40} h={H - HY + 40} bg="linear-gradient(180deg,rgba(247,214,170,0) 0%,#F5D3A6 45%,#F2C38E 100%)" opacity={HOT} blend="multiply" name="Warm Wash" />
      <Layer top={HY - 40} h={H - HY + 40} bg="linear-gradient(180deg,rgba(200,220,238,0) 0%,#CFE0EE 45%,#BCD3E8 100%)" opacity={COLD} blend="multiply" name="Cold Wash" />
      <Layer top={0} h={H} bg="linear-gradient(180deg,rgba(150,158,176,0) 0%,rgba(150,158,176,0.28) 100%)" opacity={NIGHT} blend="multiply" name="Night Dim" />

      <div className="absolute inset-0" opacityExpr={FOG} name="Fog">
        <Mist y={HY - 30} h={90} dur={26000} />
        <Mist y={HY + 70} h={120} dur={34000} />
        <Mist y={HY + 210} h={150} dur={30000} />
      </div>
      <Art vis={RAIN} anim="loop:complex:dur=700:kf=0(x=3,y=-22)|100(x=-3,y=0)" name="Rain">
        <path d={RAIN_D} fill="none" stroke="rgba(78,98,128,0.38)" strokeWidth={0.8} strokeLinecap="round" />
      </Art>
      <Art vis={SNOW} anim="loop:complex:dur=6000:kf=0(x=0,y=-60)|50(x=7,y=-30)|100(x=0,y=0)" name="Snow">
        <path d={SNOW_D} fill="#FFFFFF" stroke="rgba(110,122,146,0.4)" strokeWidth={0.5} />
      </Art>

      {/* The sheet's furniture: a north arrow and a scale bar */}
      <svg className="absolute" style={box(306, 82, 26, 40)} viewBox="0 0 26 40" name="North">
        <path d="M13 4L19 26L13 21L7 26Z" fill="none" stroke={DIM} strokeWidth={1} strokeLinejoin="round" />
        <path d="M13 4L13 21L7 26Z" fill={DIM} />
      </svg>
      <div className="absolute font-serif text-[11px] text-center leading-none" style={{ ...box(306, 124, 26, 12), color: DIM }}>N</div>

      {/* Date, clock and the day's weather, printed like a map title */}
      <div className={MONO} style={{ ...box(L, 86, 260, 14), color: DIM }} fit>
        {f('upper(df("EEEE · d MMMM"))')}
      </div>
      <div
        className="absolute font-serif font-light text-[112px] leading-none tracking-[-0.04em]"
        style={{ ...box(L - 6, 104, 300, 116), color: INK }}
        touch="open_clock|haptic"
        fit
        name="Clock"
      >
        {f('df("HH:mm")')}
      </div>
      <div className="absolute font-serif italic text-[19px] leading-none" style={{ ...box(L, 228, 300, 24), color: INK }} fit name="Weather">
        {f('wi(temp) + "° and " + lower(wi(cond))')}
      </div>
      <div className={MONO} style={{ ...box(L, 260, 300, 13), color: DIM, fontSize: '9.5px' }} fit>
        {f('"H " + wi(hi) + "°  ·  L " + wi(lo) + "°  ·  WIND " + wi(wind) + " KM/H  ·  HUM " + wi(hum) + "%"')}
      </div>
      <svg className="absolute" style={box(L, 284, 120, 8)} viewBox="0 0 120 8" name="Scale Bar">
        <path d="M0 2H24V6H0ZM48 2H72V6H48ZM96 2H120V6H96Z" fill={DIM} />
        <path d="M0.4 2.4H119.6V5.6H0.4Z" fill="none" stroke={DIM} strokeWidth={0.8} />
      </svg>
      <div className={MONO} style={{ ...box(L + 128, 282, 190, 12), color: DIM, fontSize: '8.5px', letterSpacing: '0.16em' }} fit>
        {f('"↑ " + ai(sunrise) + "   ↓ " + ai(sunset) + "   " + ai(daylight)')}
      </div>
    </Widget>
  );
}
`,
  },
  {
    id: 'strata_survey',
    name: 'Strata · Survey',
    w: 336,
    h: 168,
    kind: 'widget',
    desc: "The Strata terrain as a card: the next six hours stand on the ridge as survey stakes at their forecast temperatures.",
    mode: 'jsx',
    css: '',
    jsx: `// Strata · Survey: the Strata terrain as a 4x2 card. The next six hours stand on the ridge as survey
// stakes, each planted at its forecast temperature; sky, sun and the temperature wash are live.
const W = 336, H = 168;
const HY = 92; // far strata baseline
const ROWS = 16, COLS = 30;

const N = '(df(H)*60+df(m))';
const RISE = '(tc(split,ai(sunrise),":",0)*60+tc(split,ai(sunrise),":",1))';
const SET = '(tc(split,ai(sunset),":",0)*60+tc(split,ai(sunset),":",1))';
const pct = (e) => \`$clamp(\${e},0,100)$\`;
const DARK = \`max(\${RISE}-\${N},\${N}-\${SET})*2.2\`;
const NIGHT = pct(DARK);
const DAYLIT = pct(\`100-\${DARK}\`);
const WARM = pct(\`(100-min(abs(\${N}-\${RISE}),abs(\${N}-\${SET})))*2\`);
const SUN_A = \`180*clamp((\${N}-\${RISE})/(\${SET}-\${RISE}),-0.12,1.12)\`;
const HOT = pct('(wi(temp)-14)*4.5');
const COLD = pct('(12-wi(temp))*4.5');

// The same terrain as the wallpaper, at card scale.
const r1 = (v) => Math.round(v * 10) / 10;
const g = (x, y, sx, sy) => Math.exp(-(x * x) / (sx * sx) - (y * y) / (sy * sy));
const river = (Y) => 0.22 * Math.sin(Y * 1.9 + 0.6) - 0.08;
function height(X, Y) {
  const h = 0.62 * g(X + 0.62, Y - 2.3, 0.55, 0.5) + 0.48 * g(X - 0.95, Y - 2.0, 0.5, 0.6)
    + 0.3 * g(X - 0.2, Y - 2.75, 0.9, 0.3) + 0.1 * (1 + Math.sin(X * 3.3 + Y * 2.1))
    + 0.05 * Math.sin(X * 8.1 - Y * 3.7) + 0.025 * Math.sin(X * 17.3 + Y * 6.1);
  const d = (X - river(Y)) / 0.2;
  return Math.max(0, h * (1 - 0.75 * Math.exp(-d * d)));
}
const persp = (z) => 0.55 + 2.4 * z ** 1.5;
const depth = (z) => 3.2 * (1 - z);
const base = (z) => HY + (H + 12 - HY) * z ** 1.8;
const amp = (z) => 14 + 64 * z ** 1.35;
const surface = (x, z) => base(z) - height((x - W / 2) / ((W / 2) * persp(z)), depth(z)) * amp(z);
const zOf = (i) => i / (ROWS - 1);
const ROW_PATHS = Array.from({ length: ROWS }, (_, i) => {
  const z = zOf(i);
  const pts = Array.from({ length: COLS }, (_, k) => {
    const x = -6 + (k / (COLS - 1)) * (W + 12);
    return \`\${r1(x)} \${r1(surface(x, z))}\`;
  });
  const index = i % 5 === 0;
  return {
    d: \`M-6 \${H + 4}L\${pts.join('L')}L\${W + 6} \${H + 4}Z\`,
    stroke: \`rgba(44,50,64,\${(0.16 + 0.5 * z + (index ? 0.14 : 0)).toFixed(2)})\`,
    width: r1(0.45 + 0.6 * z + (index ? 0.3 : 0)),
  };
});
const RIVER_D = Array.from({ length: ROWS }, (_, i) => {
  const z = zOf(i), x = W / 2 + river(depth(z)) * (W / 2) * persp(z);
  return \`\${i ? 'L' : 'M'}\${r1(x)} \${r1(surface(x, z))}\`;
}).join('');

// Six hourly stakes; temperatures are scaled against the six-hour range on the phone.
const HOURS = 6;
const ALL = Array.from({ length: HOURS }, (_, i) => \`wfh(\${i + 1},temp)\`).join(',');
const MN = \`mu(min,\${ALL})\`, MX = \`mu(max,\${ALL})\`;
const SPAN = \`mu(max,4,\${MX}-\${MN})\`;
const SX = 174, STEP = 27; // first stake, spacing

const box = (x, y, w, h) => ({ left: \`\${x}px\`, top: \`\${y}px\`, width: \`\${w}px\`, height: \`\${h}px\` });
const INK = '#1E2330', DIM = '#5C6273', CORAL = '#E0785A';
function Layer({ opacity, bg, top = 0, h = HY + 24, blend }) {
  return <div className="absolute" style={{ ...box(0, top, W, h), background: bg }} opacityExpr={opacity} blend={blend} />;
}

export default function StrataSurvey() {
  return (
    <Widget className="relative overflow-hidden rounded-[28px]" style={{ background: '#F2ECE1' }} texture="grain" textureAlpha={0.05} name="Strata Survey">
      <Layer bg="linear-gradient(180deg,#C3D8E8 0%,#DDE8EE 60%,#F1ECE3 100%)" />
      <Layer bg="linear-gradient(180deg,#E6C3C8 0%,#F2CFB8 55%,#F6E3CC 100%)" opacity={WARM} />
      <Layer bg="linear-gradient(180deg,#B3B8D8 0%,#CDCDE3 60%,#E8E2EA 100%)" opacity={NIGHT} />
      <div className="absolute rounded-full" style={{ ...box(0, 0, 18, 18), background: 'radial-gradient(circle,#FFF7E6 0%,#FBDDB2 60%,#F4AE82 100%)', boxShadow: '0 0 16px 6px rgba(250,206,160,0.5)' }}
        xExpr={\`$\${W / 2}-48-32*cos(\${SUN_A})-9$\`} yExpr={\`$\${HY}-64*sin(\${SUN_A})-9$\`} opacityExpr={DAYLIT} name="Sun" />

      <svg className="absolute inset-0" viewBox={\`0 0 \${W} \${H}\`} name="Strata">
        {ROW_PATHS.map((r) => <path d={r.d} fill="#F2ECE1" stroke={r.stroke} strokeWidth={r.width} strokeLinejoin="round" />)}
        <path d={RIVER_D} fill="none" stroke="#7FA6C4" strokeWidth={1.4} strokeLinecap="round" strokeLinejoin="round" />
      </svg>
      <Layer top={HY - 30} h={70} bg="linear-gradient(180deg,rgba(220,231,238,0) 0%,rgba(220,231,238,0.7) 45%,rgba(220,231,238,0) 100%)" />
      <Layer top={HY - 30} h={70} bg="linear-gradient(180deg,rgba(246,208,174,0) 0%,rgba(246,208,174,0.7) 45%,rgba(246,208,174,0) 100%)" opacity={WARM} />
      <Layer top={HY - 10} h={H - HY + 10} bg="linear-gradient(180deg,rgba(247,214,170,0) 0%,#F5D3A6 60%,#F2C38E 100%)" opacity={HOT} blend="multiply" />
      <Layer top={HY - 10} h={H - HY + 10} bg="linear-gradient(180deg,rgba(200,220,238,0) 0%,#CFE0EE 60%,#BCD3E8 100%)" opacity={COLD} blend="multiply" />

      {/* Now */}
      <div className="absolute font-mono text-[9.5px] font-semibold uppercase tracking-[0.18em]" style={{ ...box(18, 16, 150, 12), color: DIM }} fit>
        {f('upper(li(city)) + " · " + df("HH:mm")')}
      </div>
      <div className="absolute font-serif font-light text-[50px] leading-none tracking-[-0.03em]" style={{ ...box(14, 30, 150, 52), color: INK }} touch="refresh|haptic" fit name="Temperature">
        {f('wi(temp) + "°"')}
      </div>
      <div className="absolute font-serif italic text-[13px] leading-none" style={{ ...box(18, 84, 150, 16), color: INK }} fit>
        {f('wi(cond) + " · " + wi(hi) + "° / " + wi(lo) + "°"')}
      </div>

      {/* Survey stakes: a flag at each hour's temperature, its pole running down into the terrain */}
      {Array.from({ length: HOURS }, (_, i) => (
        <div className="absolute overflow-hidden" style={box(SX + i * STEP - 10, 14, 20, 104)} name={\`Hour \${i + 1}\`}>
          <div className="absolute" style={box(0, 0, 20, 120)} yExpr={\`$2+(\${MX}-wfh(\${i + 1},temp))/\${SPAN}*46$\`}>
            <div className="absolute font-mono text-[9px] font-bold text-center leading-none" style={{ ...box(0, 0, 20, 10), color: INK }} fit>
              {f(\`wfh(\${i + 1},temp) + "°"\`)}
            </div>
            <div className="absolute rounded-full" style={{ ...box(6.5, 13, 7, 7), background: CORAL, boxShadow: '0 1px 2px rgba(120,60,40,0.3)' }} />
            <div className="absolute" style={{ ...box(9.5, 20, 1, 100), background: 'rgba(44,50,64,0.55)' }} />
          </div>
        </div>
      ))}
      {Array.from({ length: HOURS }, (_, i) => (
        <div className="absolute font-mono text-[8px] font-semibold text-center leading-none rounded-[4px]" style={{ ...box(SX + i * STEP - 11, 124, 22, 11), color: DIM, background: 'rgba(242,236,225,0.9)', paddingTop: '1.5px' }} fit>
          {f(\`tc(cut,wfh(\${i + 1},hour),2)\`)}
        </div>
      ))}
    </Widget>
  );
}
`,
  },
  {
    id: 'solstice_wallpaper',
    name: 'Solstice',
    w: 360,
    h: 780,
    kind: 'wallpaper',
    desc: "A live wallpaper: a pastel valley whose sun sets behind the mountains and glints on the lake, with seasonal trees and a countdown to the solstice.",
    mode: 'jsx',
    css: '',
    jsx: `// Solstice: a pastel valley in aerial perspective (each range paler and bluer with distance) under a
// sky that follows the real sun. The sun sets behind the mountains and glints on the lake, the moon shows
// its phase, the trees turn with the season, and clouds, rain, snow, fog and birds follow the weather.
const W = 360, H = 780;
const HY = 470; // the sun's horizon, behind the far range
const LAKE = 506; // lake surface

// ---- Live light ----
const N = '(df(H)*60+df(m))';
const RISE = '(tc(split,ai(sunrise),":",0)*60+tc(split,ai(sunrise),":",1))';
const SET = '(tc(split,ai(sunset),":",0)*60+tc(split,ai(sunset),":",1))';
const pct = (e) => \`$clamp(\${e},0,100)$\`;
const DARK = \`max(\${RISE}-\${N},\${N}-\${SET})*2.2\`;
const NIGHT = pct(DARK);
const DAYLIT = pct(\`100-\${DARK}\`);
const WARM = pct(\`(100-min(abs(\${N}-\${RISE}),abs(\${N}-\${SET})))*2\`);
const SUN_UP = \`$if(\${N}>\${RISE} && \${N}<\${SET},1,0)$\`;
const SUN_A = \`180*clamp((\${N}-\${RISE})/(\${SET}-\${RISE}),-0.12,1.12)\`;
const MOON_A = \`180*clamp(((\${N}-\${SET}+1440)%1440)/(1440-\${SET}+\${RISE}),-0.12,1.12)\`;
const CX = 180, RX = 150, RY = 196;
const sunX = (off) => \`$\${CX}-\${RX}*cos(\${SUN_A})-\${off}$\`;
const arcX = (a, r) => \`$\${CX}-\${RX}*cos(\${a})-\${r}$\`;
const arcY = (a, r) => \`$\${HY}-\${RY}*sin(\${a})-\${r}$\`;

// ---- Live weather and season ----
const COND = 'tc(low,wi(cond))';
const has = (w) => \`tc(count,\${COND},"\${w}")\`;
const WET = \`(\${has('rain')}+\${has('drizzle')}+\${has('shower')}+\${has('storm')})\`;
const RAIN = \`$if(\${WET}>0,1,0)$\`;
const SNOWING = \`$if(\${has('snow')}+\${has('sleet')}>0,1,0)$\`;
const FOG = \`$if(\${has('fog')}+\${has('mist')}+\${has('haze')}>0,90,0)$\`;
const CLOUDS = \`$if(\${WET}+\${has('snow')}+\${has('overcast')}+\${has('fog')}>0,96,\${has('partly')}>0,64,\${has('cloud')}>0,88,18)$\`;
const BIRDS = \`$if(\${WET}+\${has('snow')}>0,0,clamp(100-(\${DARK}),0,100))$\`;
const SEASON = 'tc(low,ai(season))';
const season = (s) => \`$if(tc(count,\${SEASON},"\${s}")>0,1,0)$\`;
const WINTER = season('winter');

// ---- Solstice countdown (day 172 is the June solstice, 355 the December one) ----
const D = 'dp(year_day)';
const DAYS = \`if(\${D}<=172,172-\${D},if(\${D}<=355,355-\${D},172+dp(year_days)-\${D}))\`;
const MONTH = \`if(\${D}<=172 || \${D}>355,"June","December")\`;

// ---- Drawing helpers ----
function rng(seed) {
  let s = seed;
  return () => ((s = (s * 16807) % 2147483647) / 2147483647);
}
const r1 = (v) => Math.round(v * 10) / 10;
const pt = ([x, y]) => \`\${r1(x)} \${r1(y)}\`;
// Catmull-Rom through the points, as cubic Beziers: one op per point, soft painted edges.
function smooth(pts) {
  let d = \`M\${pt(pts[0])}\`;
  for (let i = 0; i < pts.length - 1; i++) {
    const p0 = pts[Math.max(0, i - 1)], p1 = pts[i], p2 = pts[i + 1], p3 = pts[Math.min(pts.length - 1, i + 2)];
    const c1 = [p1[0] + (p2[0] - p0[0]) / 6, p1[1] + (p2[1] - p0[1]) / 6];
    const c2 = [p2[0] - (p3[0] - p1[0]) / 6, p2[1] - (p3[1] - p1[1]) / 6];
    d += \`C\${pt(c1)} \${pt(c2)} \${pt(p2)}\`;
  }
  return d;
}
const land = (pts, floor = H + 4) => \`\${smooth(pts)}L\${r1(pts[pts.length - 1][0])} \${floor}L\${r1(pts[0][0])} \${floor}Z\`;
const wave = (y, amps, n = 12, phase = 0) => Array.from({ length: n + 1 }, (_, i) => {
  const x = -10 + (i / n) * (W + 20);
  return [x, y - amps.reduce((a, [A, f], k) => a + A * Math.sin((x / W) * Math.PI * f + phase * (k + 1)), 0)];
});
const dots = (ps) => ps.map(([x, y, r]) => \`M\${r1(x - r)} \${r1(y)}a\${r} \${r} 0 1 0 \${r1(2 * r)} 0a\${r} \${r} 0 1 0 \${r1(-2 * r)} 0Z\`).join('');

// Far range: key peaks roughened by midpoint displacement, with snow above the snowline.
const rand = rng(31);
let PEAKS = [[-10, 470], [30, 446], [62, 458], [104, 410], [138, 440], [176, 426], [214, 452], [258, 404], [300, 436], [336, 422], [370, 448]];
for (let round = 0, a = 10; round < 2; round++, a /= 2) {
  const next = [];
  for (let i = 0; i < PEAKS.length - 1; i++) {
    const [x0, y0] = PEAKS[i], [x1, y1] = PEAKS[i + 1];
    next.push(PEAKS[i], [(x0 + x1) / 2, (y0 + y1) / 2 + (rand() * 2 - 1) * a]);
  }
  next.push(PEAKS[PEAKS.length - 1]);
  PEAKS = next;
}
const poly = (pts) => pts.map((p, i) => \`\${i ? 'L' : 'M'}\${pt(p)}\`).join('');
const RANGE = \`\${poly(PEAKS)}L370 \${LAKE + 2}L-10 \${LAKE + 2}Z\`;
// Snow: follow the ridge above the snowline, then return along a ragged line a little below it.
const SNOWLINE = 428;
let SNOW_CAPS = '';
for (let i = 1; i < PEAKS.length - 1; i++) {
  const [x, y] = PEAKS[i];
  if (y >= SNOWLINE || PEAKS[i - 1][1] < y || PEAKS[i + 1][1] < y) continue; // only true summits
  const left = [], right = [];
  for (let j = i; j > 0 && PEAKS[j][1] < SNOWLINE + 6; j--) left.unshift(PEAKS[j - 1]);
  for (let j = i; j < PEAKS.length - 1 && PEAKS[j][1] < SNOWLINE + 6; j++) right.push(PEAKS[j + 1]);
  const ridge = [...left, PEAKS[i], ...right];
  const a = ridge[0], b = ridge[ridge.length - 1];
  const drop = (t) => SNOWLINE + 8 + Math.sin(t * 11) * 4;
  SNOW_CAPS += \`\${poly(ridge)}L\${r1(b[0] - 4)} \${r1(drop(1))}L\${r1(x + 5)} \${r1(y + 14)}L\${r1(x - 2)} \${r1(drop(2))}L\${r1(x - 9)} \${r1(y + 16)}L\${r1(a[0] + 4)} \${r1(drop(3))}Z\`;
}
// Shadowed east faces: from each summit down the right-hand slope.
let FACES = '';
for (let i = 1; i < PEAKS.length - 2; i++) {
  const [x, y] = PEAKS[i];
  if (PEAKS[i - 1][1] < y || PEAKS[i + 1][1] < y) continue;
  const [x2, y2] = PEAKS[i + 1];
  FACES += \`M\${pt([x, y])}L\${pt([x2, y2])}L\${r1(x2 - 6)} \${LAKE}L\${r1(x - 3)} \${LAKE}Z\`;
}

// Hills, far to near. Two headlands frame the lake; the near ground carries the trees.
const RIDGE2 = wave(486, [[10, 2.2], [5, 5.1], [2, 11]], 12, 0.7);
const HEADLANDS = Array.from({ length: 13 }, (_, i) => {
  const x = -10 + (i / 12) * (W + 20);
  const dip = Math.exp(-(((x - 196) / 92) ** 2)); // the lake opens in the middle
  return [x, 528 + 88 * dip - 22 * Math.exp(-(((x - 20) / 60) ** 2)) + 3 * Math.sin(x / 13)];
});
const HILL4 = wave(640, [[16, 1.6], [8, 3.4], [3, 7.7]], 12, 1.9);
const HILL5 = wave(700, [[14, 1.2], [9, 2.9], [3, 6.3]], 12, 3.1);
const HILL6 = wave(752, [[10, 1.4], [6, 3.7]], 10, 0.4);
const yOn = (pts, x) => { // height of a hill line at x (linear between samples)
  for (let i = 0; i < pts.length - 1; i++) if (x <= pts[i + 1][0]) {
    const t = (x - pts[i][0]) / (pts[i + 1][0] - pts[i][0]);
    return pts[i][1] + t * (pts[i + 1][1] - pts[i][1]);
  }
  return pts[pts.length - 1][1];
};

// Cypresses along the far hill, round trees on the near one (their crowns follow the season).
const rt = rng(7);
const CYPRESS = [22, 34, 47, 268, 281, 296, 309].map((x) => {
  const y = yOn(HILL4, x) + 3, h = 30 + rt() * 22, w = 5 + rt() * 2;
  return \`M\${r1(x)} \${r1(y - h)}Q\${r1(x + w)} \${r1(y - h * 0.55)} \${r1(x + w * 0.6)} \${r1(y)}L\${r1(x - w * 0.6)} \${r1(y)}Q\${r1(x - w)} \${r1(y - h * 0.55)} \${r1(x)} \${r1(y - h)}Z\`;
}).join('');
const TREES = [[62, 1.1], [96, 0.8], [124, 1.25], [232, 0.9], [262, 1.15], [330, 0.95]].map(([x, s]) => ({ x, s, y: yOn(HILL5, x) + 2 }));
const TRUNKS = TREES.map(({ x, y, s }) => \`M\${r1(x - 1.3 * s)} \${r1(y)}L\${r1(x - 0.8 * s)} \${r1(y - 18 * s)}L\${r1(x + 0.8 * s)} \${r1(y - 18 * s)}L\${r1(x + 1.3 * s)} \${r1(y)}Z\`).join('');
const crown = (dx, dy, r) => TREES.map(({ x, y, s }) => [x + dx * s, y - 22 * s + dy * s, r * s]);
const CROWN = dots([...crown(0, -6, 11), ...crown(-7, 2, 8.5), ...crown(7, 1, 9)]);
const LIGHT = dots(crown(-3, -10, 5.5)); // the sunlit side of each crown
const BLOSSOM = dots(TREES.flatMap(({ x, y, s }) => [[x - 6 * s, y - 34 * s, 1.6], [x + 4 * s, y - 30 * s, 1.4], [x + 8 * s, y - 22 * s, 1.5]]));

// Lake shimmer, birds, stars, rain, snow.
const rw = rng(13);
const SHIMMER = Array.from({ length: 26 }, () => {
  const t = rw(), y = LAKE + 6 + t * 70, len = 4 + t * 14;
  return \`M\${r1(110 + rw() * 170)} \${r1(y)}h\${r1(len)}\`;
}).join('');
const GLINT = Array.from({ length: 9 }, (_, i) => \`M\${r1(20 - (3 + i * 1.6))} \${r1(4 + i * 7)}h\${r1(6 + i * 3.2)}\`).join('');
const BIRDS_D = [[92, 352, 1], [106, 358, 0.8], [118, 349, 0.9], [128, 361, 0.7], [80, 360, 0.75]].map(([x, y, s]) =>
  \`M\${r1(x - 6 * s)} \${r1(y - 2 * s)}Q\${r1(x - 3 * s)} \${r1(y - 4 * s)} \${r1(x)} \${r1(y)}Q\${r1(x + 3 * s)} \${r1(y - 4 * s)} \${r1(x + 6 * s)} \${r1(y - 2 * s)}\`).join('');
const rs = rng(29);
const STARS = dots(Array.from({ length: 34 }, () => [rs() * W, 16 + rs() * 360, rs() < 0.2 ? 1.3 : 0.7]));
const RAIN_D = Array.from({ length: 80 }, () => \`M\${r1(rs() * (W + 40))} \${r1(-30 + rs() * (H + 30))}l-3 12\`).join('');
const SNOW_D = dots(Array.from({ length: 44 }, () => [rs() * (W + 20), -60 + rs() * (H + 60), r1(1 + rs() * 1.6)]));

// ---- Pieces ----
const box = (x, y, w, h) => ({ left: \`\${x}px\`, top: \`\${y}px\`, width: \`\${w}px\`, height: \`\${h}px\` });
function Layer({ opacity, bg, top = 0, h = LAKE + 20, blend, name }) {
  return <div className="absolute" style={{ ...box(0, top, W, h), background: bg }} opacityExpr={opacity} blend={blend} name={name} />;
}
function Art({ children, name, opacity, vis, anim }) {
  return (
    <svg className="absolute inset-0" viewBox={\`0 0 \${W} \${H}\`} opacityExpr={opacity} vis={vis} anim={anim} name={name}>
      {children}
    </svg>
  );
}
// Painted clouds: a soft lilac underside, lit tops.
function Cloud({ x, y, s, drift }) {
  const puffs = [[0, 14, 30], [18, 2, 40], [46, 0, 46], [80, 8, 34], [100, 16, 24]];
  return (
    <div className="absolute" style={box(x, y, 128 * s, 56 * s)} anim={\`loop_return:complex:dur=\${drift}:ease=normal:kf=0(x=0)|100(x=26)\`}>
      <div className="absolute rounded-full" style={{ ...box(6 * s, 34 * s, 116 * s, 14 * s), background: 'rgba(214,204,228,0.85)' }} />
      {puffs.map(([px, py, d]) => (
        <div className="absolute rounded-full" style={{ ...box(px * s, py * s, d * s, d * s), background: 'radial-gradient(circle at 40% 35%,#FFFFFF 0%,#FBF7FA 60%,#EBE3EF 100%)' }} />
      ))}
    </div>
  );
}
function Mist({ y, h, dur, color = '250,246,246' }) {
  return (
    <div className="absolute" style={{ ...box(-40, y, W + 80, h), background: \`linear-gradient(180deg,rgba(\${color},0) 0%,rgba(\${color},0.9) 50%,rgba(\${color},0) 100%)\` }}
      anim={\`loop_return:complex:dur=\${dur}:ease=normal:kf=0(x=-16)|100(x=16)\`} />
  );
}
const INK = '#262838';
const DIM = '#55586F';

export default function Solstice() {
  return (
    <Widget className="relative overflow-hidden" style={{ background: '#F4ECE2' }} texture="grain" textureAlpha={0.045} name="Solstice">
      {/* Sky */}
      <Layer bg="linear-gradient(180deg,#A9CAE5 0%,#C9DEEC 40%,#EAEDEA 78%,#F6EBDD 100%)" name="Day Sky" />
      <Layer bg="linear-gradient(180deg,#C3B4DA 0%,#EEBFC5 42%,#F8D5B4 76%,#FCE9CF 100%)" opacity={WARM} name="Golden Sky" />
      <Layer bg="linear-gradient(180deg,#9DA3D0 0%,#B8B7DC 45%,#DCD0E2 80%,#EEE2E4 100%)" opacity={NIGHT} name="Night Sky" />
      <Art opacity={NIGHT} name="Stars"><path d={STARS} fill="#FFFFFF" /></Art>

      {/* The sun with its wide glow; it sets behind the far range */}
      <div className="absolute" style={box(0, 0, 240, 240)} xExpr={arcX(SUN_A, 120)} yExpr={arcY(SUN_A, 120)} opacityExpr={DAYLIT} name="Sun">
        <div className="absolute rounded-full" style={{ ...box(0, 0, 240, 240), background: 'radial-gradient(circle,rgba(255,240,214,0.75) 0%,rgba(255,232,204,0.32) 34%,rgba(255,228,200,0) 70%)' }} />
        <div className="absolute rounded-full" style={{ ...box(80, 80, 80, 80), background: 'radial-gradient(circle,rgba(255,236,206,0.7) 0%,rgba(255,236,206,0) 70%)' }} />
        <div className="absolute rounded-full" style={{ ...box(94, 94, 52, 52), background: 'radial-gradient(circle,#FFFBF1 0%,#FDEBCB 60%,#F9D3A4 100%)' }} />
        <div className="absolute rounded-full" style={{ ...box(94, 94, 52, 52), background: 'radial-gradient(circle,#FDDCBE 0%,#F49D7F 100%)' }} opacityExpr={WARM} />
      </div>
      <div className="absolute" style={box(0, 0, 36, 36)} xExpr={arcX(MOON_A, 18)} yExpr={arcY(MOON_A, 18)} opacityExpr={NIGHT} name="Moon">
        <div className="absolute rounded-full overflow-hidden" style={{ ...box(0, 0, 36, 36), background: '#FCFAF3', boxShadow: '0 0 30px 10px rgba(255,250,240,0.45)' }}>
          <div className="absolute rounded-full" style={{ ...box(9, 10, 7, 7), background: 'rgba(206,204,214,0.55)' }} />
          <div className="absolute rounded-full" style={{ ...box(20, 19, 5, 5), background: 'rgba(206,204,214,0.5)' }} />
          <div className="absolute rounded-full" style={{ ...box(0, 0, 36, 36), background: '#B4B5DA' }} xExpr="$clamp(ai(millum),0,100)/100*40$" />
        </div>
      </div>

      <div className="absolute inset-0" opacityExpr={CLOUDS} name="Clouds">
        <Cloud x={176} y={330} s={1} drift={46000} />
        <Cloud x={-16} y={372} s={0.72} drift={38000} />
        <Cloud x={238} y={176} s={0.58} drift={34000} />
      </div>
      <Art opacity={BIRDS} anim="loop_return:complex:dur=24000:ease=normal:kf=0(x=0,y=0)|50(x=30,y=-8)|100(x=60,y=4)" name="Birds">
        <path d={BIRDS_D} fill="none" stroke="#5E6078" strokeWidth={1.1} strokeLinecap="round" />
      </Art>

      {/* The far range, its shadowed faces and snow */}
      <Art name="Mountains">
        <path d={RANGE} fill="#C9CEE4" />
        <path d={FACES} fill="#B6BCD9" />
        <path d={SNOW_CAPS} fill="#F6F5FA" />
        <path d={land(RIDGE2, LAKE + 4)} fill="#B4C1D9" />
      </Art>
      <Mist y={470} h={50} dur={30000} color="246,240,244" />

      {/* The lake mirrors the sky; the sun lays a glint across it while it is up */}
      <Layer top={LAKE} h={130} bg="linear-gradient(180deg,#DCE7EE 0%,#C9DAE6 100%)" name="Lake" />
      <Layer top={LAKE} h={130} bg="linear-gradient(180deg,#F7D9C2 0%,#E9C5C4 100%)" opacity={WARM} name="Golden Lake" />
      <Layer top={LAKE} h={130} bg="linear-gradient(180deg,#D6D1E6 0%,#BDBCDB 100%)" opacity={NIGHT} name="Night Lake" />
      <Art name="Shimmer"><path d={SHIMMER} fill="none" stroke="rgba(255,255,255,0.7)" strokeWidth={0.9} strokeLinecap="round" /></Art>
      <svg className="absolute" style={box(0, LAKE + 2, 40, 70)} viewBox="0 0 40 70" xExpr={sunX(20)} vis={SUN_UP} name="Sun Glint">
        <path d={GLINT} fill="none" stroke="rgba(255,244,222,0.95)" strokeWidth={1.4} strokeLinecap="round" />
      </svg>

      {/* Hills, near and darker */}
      <Art name="Hills">
        <path d={land(HEADLANDS)} fill="#A9C3B6" />
        <path d={land(HILL4)} fill="#93B59E" />
        <path d={CYPRESS} fill="#6C977E" />
      </Art>
      <Mist y={610} h={60} dur={36000} />
      <Art name="Near Hills">
        <path d={land(HILL5)} fill="#7BA488" />
        <path d={TRUNKS} fill="#5B6E5E" />
      </Art>
      <Art vis={season('spring')} name="Spring Crowns">
        <path d={CROWN} fill="#9CCB88" /><path d={LIGHT} fill="#BBDDA4" /><path d={BLOSSOM} fill="#F6C3D0" />
      </Art>
      <Art vis={season('summer')} name="Summer Crowns">
        <path d={CROWN} fill="#5F9A6C" /><path d={LIGHT} fill="#7DB582" />
      </Art>
      <Art vis={season('autumn')} name="Autumn Crowns">
        <path d={CROWN} fill="#DE9A57" /><path d={LIGHT} fill="#EFBF73" />
      </Art>
      <Art vis={WINTER} name="Winter Crowns">
        <path d={CROWN} fill="#E3E9EE" /><path d={LIGHT} fill="#FBFCFD" />
      </Art>
      <Art name="Foreground"><path d={land(HILL6)} fill="#668F74" /></Art>
      <Art vis={WINTER} name="Winter Ground">
        <path d={land(HILL4)} fill="#DCE4E6" opacity="0.85" />
        <path d={land(HILL5)} fill="#E8EDEF" />
        <path d={land(HILL6)} fill="#F2F5F6" />
      </Art>

      {/* Light over the land: golden hour warms it, night cools and dims it */}
      <Layer top={400} h={H - 400} bg="linear-gradient(180deg,rgba(247,200,160,0.2) 0%,#F6CDA8 100%)" opacity={WARM} blend="multiply" name="Golden Light" />
      <Layer top={380} h={H - 380} bg="linear-gradient(180deg,rgba(184,186,222,0.3) 0%,#ABAED8 100%)" opacity={NIGHT} blend="multiply" name="Night Light" />

      <div className="absolute inset-0" opacityExpr={FOG} name="Fog">
        <Mist y={430} h={110} dur={28000} />
        <Mist y={560} h={130} dur={34000} />
        <Mist y={680} h={120} dur={30000} />
      </div>
      <Art vis={RAIN} anim="loop:complex:dur=700:kf=0(x=3,y=-24)|100(x=0,y=0)" name="Rain">
        <path d={RAIN_D} fill="none" stroke="rgba(88,100,140,0.36)" strokeWidth={0.8} strokeLinecap="round" />
      </Art>
      <Art vis={SNOWING} anim="loop:complex:dur=6500:kf=0(x=0,y=-60)|50(x=8,y=-30)|100(x=0,y=0)" name="Snow">
        <path d={SNOW_D} fill="#FFFFFF" stroke="rgba(120,124,160,0.38)" strokeWidth={0.5} />
      </Art>

      {/* Date, clock, weather and the turn of the year */}
      <div className="absolute font-mono text-[10px] font-semibold uppercase tracking-[0.24em] text-center" style={{ ...box(30, 90, 300, 14), color: DIM }} fit>
        {f('upper(df("EEEE · d MMMM"))')}
      </div>
      <div className="absolute font-serif font-light text-[104px] leading-none tracking-[-0.04em] text-center" style={{ ...box(20, 108, 320, 108), color: INK }} touch="open_clock|haptic" fit name="Clock">
        {f('df("HH:mm")')}
      </div>
      <div className="absolute font-serif italic text-[19px] leading-none text-center" style={{ ...box(30, 222, 300, 24), color: INK }} fit name="Weather">
        {f('wi(temp) + "°, " + lower(wi(cond))')}
      </div>
      <div className="absolute font-mono text-[9px] font-semibold uppercase tracking-[0.2em] text-center" style={{ ...box(30, 254, 300, 12), color: DIM }} fit>
        {f('"↑ " + ai(sunrise) + "   ·   " + ai(daylight) + " of light   ·   " + ai(sunset) + " ↓"')}
      </div>
      <div className="absolute font-serif italic text-[13px] leading-none text-center" style={{ ...box(30, 274, 300, 18), color: DIM }} fit name="Solstice">
        {f(\`if(\${DAYS}=0,"The solstice is today",\${DAYS} + " days to the " + \${MONTH} + " solstice")\`)}
      </div>
    </Widget>
  );
}
`,
  },
  {
    id: 'solstice_almanac',
    name: 'Solstice · Almanac',
    w: 336,
    h: 168,
    kind: 'widget',
    desc: "The Solstice valley as a card: the sun crosses between today's sunrise and sunset, with four days of forecast along the hill.",
    mode: 'jsx',
    css: '',
    jsx: `// Solstice · Almanac: the Solstice valley as a 4x2 card. The sun crosses its own small sky between
// today's sunrise and sunset, and the next four days are written along the near hill.
const W = 336, H = 168;
const HY = 112; // the sun's horizon, behind the far range

const N = '(df(H)*60+df(m))';
const RISE = '(tc(split,ai(sunrise),":",0)*60+tc(split,ai(sunrise),":",1))';
const SET = '(tc(split,ai(sunset),":",0)*60+tc(split,ai(sunset),":",1))';
const pct = (e) => \`$clamp(\${e},0,100)$\`;
const DARK = \`max(\${RISE}-\${N},\${N}-\${SET})*2.2\`;
const NIGHT = pct(DARK);
const DAYLIT = pct(\`100-\${DARK}\`);
const WARM = pct(\`(100-min(abs(\${N}-\${RISE}),abs(\${N}-\${SET})))*2\`);
const SUN_A = \`180*clamp((\${N}-\${RISE})/(\${SET}-\${RISE}),-0.12,1.12)\`;
const MOON_A = \`180*clamp(((\${N}-\${SET}+1440)%1440)/(1440-\${SET}+\${RISE}),-0.12,1.12)\`;
const CX = 248, RX = 66, RY = 70; // the sun's arc over the right half
const arcX = (a, r) => \`$\${CX}-\${RX}*cos(\${a})-\${r}$\`;
const arcY = (a, r) => \`$\${HY}-\${RY}*sin(\${a})-\${r}$\`;
const SEASON = 'tc(low,ai(season))';
const WINTER = \`$if(tc(count,\${SEASON},"winter")>0,1,0)$\`;
const D = 'dp(year_day)';
const DAYS = \`if(\${D}<=172,172-\${D},if(\${D}<=355,355-\${D},172+dp(year_days)-\${D}))\`;

const r1 = (v) => Math.round(v * 10) / 10;
const pt = ([x, y]) => \`\${r1(x)} \${r1(y)}\`;
function smooth(pts) {
  let d = \`M\${pt(pts[0])}\`;
  for (let i = 0; i < pts.length - 1; i++) {
    const p0 = pts[Math.max(0, i - 1)], p1 = pts[i], p2 = pts[i + 1], p3 = pts[Math.min(pts.length - 1, i + 2)];
    d += \`C\${pt([p1[0] + (p2[0] - p0[0]) / 6, p1[1] + (p2[1] - p0[1]) / 6])} \${pt([p2[0] - (p3[0] - p1[0]) / 6, p2[1] - (p3[1] - p1[1]) / 6])} \${pt(p2)}\`;
  }
  return d;
}
const land = (pts) => \`\${smooth(pts)}L\${r1(pts[pts.length - 1][0])} \${H + 4}L\${r1(pts[0][0])} \${H + 4}Z\`;
const wave = (y, amps, n, phase) => Array.from({ length: n + 1 }, (_, i) => {
  const x = -8 + (i / n) * (W + 16);
  return [x, y - amps.reduce((a, [A, f], k) => a + A * Math.sin((x / W) * Math.PI * f + phase * (k + 1)), 0)];
});
// A jagged far range (straight segments read as distant rock), then three soft hills.
const PEAKS = [[-8, 112], [18, 100], [40, 106], [70, 86], [96, 100], [124, 92], [150, 104], [182, 80], [206, 92], [230, 88], [262, 100], [296, 82], [318, 94], [344, 98]];
const RANGE = \`M\${PEAKS.map(pt).join('L')}L344 \${H}L-8 \${H}Z\`;
const SNOW = PEAKS.filter(([, y], i) => y < 90 && i > 0).map(([x, y]) => \`M\${r1(x - 7)} \${r1(y + 6)}L\${r1(x)} \${y}L\${r1(x + 8)} \${r1(y + 6.5)}L\${r1(x + 3)} \${r1(y + 5)}L\${r1(x)} \${r1(y + 8)}L\${r1(x - 3)} \${r1(y + 5)}Z\`).join('');
const HILL2 = wave(118, [[4, 2.3], [2, 5.7]], 10, 0.6);
const HILL3 = wave(130, [[5, 1.7], [2.5, 4.1]], 10, 2.2);
const HILL4 = wave(142, [[3, 1.3], [1.5, 3.3]], 8, 1.1);

const box = (x, y, w, h) => ({ left: \`\${x}px\`, top: \`\${y}px\`, width: \`\${w}px\`, height: \`\${h}px\` });
const INK = '#262838', DIM = '#55586F';
function Layer({ opacity, bg, top = 0, h = H, blend }) {
  return <div className="absolute" style={{ ...box(0, top, W, h), background: bg }} opacityExpr={opacity} blend={blend} />;
}

export default function SolsticeAlmanac() {
  return (
    <Widget className="relative overflow-hidden rounded-[28px]" style={{ background: '#F4ECE2' }} texture="grain" textureAlpha={0.04} name="Solstice Almanac">
      <Layer bg="linear-gradient(180deg,#AECDE6 0%,#CFE1EC 50%,#F5EBDD 100%)" h={130} />
      <Layer bg="linear-gradient(180deg,#C7B7DA 0%,#EFC2C6 50%,#FBE3C8 100%)" h={130} opacity={WARM} />
      <Layer bg="linear-gradient(180deg,#A3A9D3 0%,#BDBBDE 55%,#E6DAE4 100%)" h={130} opacity={NIGHT} />

      <div className="absolute" style={box(0, 0, 80, 80)} xExpr={arcX(SUN_A, 40)} yExpr={arcY(SUN_A, 40)} opacityExpr={DAYLIT} name="Sun">
        <div className="absolute rounded-full" style={{ ...box(0, 0, 80, 80), background: 'radial-gradient(circle,rgba(255,238,210,0.8) 0%,rgba(255,232,204,0) 70%)' }} />
        <div className="absolute rounded-full" style={{ ...box(29, 29, 22, 22), background: 'radial-gradient(circle,#FFFBF1 0%,#FDEBCB 60%,#F9D3A4 100%)' }} />
        <div className="absolute rounded-full" style={{ ...box(29, 29, 22, 22), background: 'radial-gradient(circle,#FDDCBE 0%,#F49D7F 100%)' }} opacityExpr={WARM} />
      </div>
      <div className="absolute rounded-full overflow-hidden" style={{ ...box(0, 0, 18, 18), background: '#FCFAF3', boxShadow: '0 0 14px 5px rgba(255,250,240,0.5)' }}
        xExpr={arcX(MOON_A, 9)} yExpr={arcY(MOON_A, 9)} opacityExpr={NIGHT} name="Moon">
        <div className="absolute rounded-full" style={{ ...box(0, 0, 18, 18), background: '#B4B5DA' }} xExpr="$clamp(ai(millum),0,100)/100*20$" />
      </div>

      <svg className="absolute inset-0" viewBox={\`0 0 \${W} \${H}\`} name="Valley">
        <path d={RANGE} fill="#C9CEE4" />
        <path d={SNOW} fill="#F6F5FA" />
        <path d={land(HILL2)} fill="#B2C6CF" />
        <path d={land(HILL3)} fill="#9DBCA7" />
        <path d={land(HILL4)} fill="#6F9A7E" />
      </svg>
      <svg className="absolute inset-0" viewBox={\`0 0 \${W} \${H}\`} vis={WINTER} name="Winter">
        <path d={land(HILL3)} fill="#DDE5E8" />
        <path d={land(HILL4)} fill="#8DA3AF" />
      </svg>
      <Layer top={70} h={98} bg="linear-gradient(180deg,rgba(247,200,160,0.15) 0%,#F6CDA8 100%)" opacity={WARM} blend="multiply" />
      <Layer top={70} h={98} bg="linear-gradient(180deg,rgba(184,186,222,0.3) 0%,#ABAED8 100%)" opacity={NIGHT} blend="multiply" />

      {/* Today */}
      <div className="absolute font-mono text-[9.5px] font-semibold uppercase tracking-[0.18em]" style={{ ...box(18, 16, 160, 12), color: DIM }} fit>
        {f('upper(df("EEE · d MMM"))')}
      </div>
      <div className="absolute font-serif font-light text-[46px] leading-none tracking-[-0.03em]" style={{ ...box(15, 30, 150, 48), color: INK }} touch="refresh|haptic" fit name="Temperature">
        {f('wi(temp) + "°"')}
      </div>
      <div className="absolute font-serif italic text-[13px] leading-none" style={{ ...box(18, 80, 150, 16), color: INK }} fit>
        {f('wi(cond)')}
      </div>
      <div className="absolute font-mono text-[8.5px] font-semibold uppercase tracking-[0.12em] text-right" style={{ ...box(186, 16, 132, 11), color: DIM }} fit>
        {f(\`if(\${DAYS}=0,"SOLSTICE TODAY",\${DAYS} + " DAYS TO SOLSTICE")\`)}
      </div>
      <div className="absolute font-mono text-[8.5px] font-semibold leading-none" style={{ ...box(170, 98, 52, 10), color: DIM }} fit>
        {f('"↑ " + ai(sunrise)')}
      </div>
      <div className="absolute font-mono text-[8.5px] font-semibold leading-none text-right" style={{ ...box(270, 98, 52, 10), color: DIM }} fit>
        {f('ai(sunset) + " ↓"')}
      </div>

      {/* The next four days, along the near hill */}
      {[0, 1, 2, 3].map((d, i) => (
        <div className="absolute flex items-baseline gap-[5px]" style={box(18 + i * 78, 146, 74, 14)}>
          <span className="font-mono text-[8.5px] font-bold tracking-[0.12em]" style={{ color: 'rgba(255,255,255,0.78)' }}>{f(\`upper(tc(cut,wf(\${d},day),3))\`)}</span>
          <span className="font-serif text-[12px]" style={{ color: '#FFFFFF' }}>{f(\`wf(\${d},max) + "° " + wf(\${d},min) + "°"\`)}</span>
        </div>
      ))}
    </Widget>
  );
}
`,
  },
];

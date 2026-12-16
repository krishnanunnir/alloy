import type { JsxPreset } from './jsx-presets';

/**
 * Edition presets: two light, high-detail showpieces. Folio is a print-style calendar whose month grid is
 * built from live date formulas (no native <Calendar>, so it can use serif numerals); Prism is a music
 * player made of stacked iridescent glass panes using native intra-widget blur (blurBehind).
 */
export const EDITION_PRESETS: JsxPreset[] = [
  {
    id: 'folio',
    name: 'Folio',
    w: 336,
    h: 320,
    desc: 'An editorial calendar page with a serif date, a live month grid, your next event and the year so far.',
    mode: 'jsx',
    css: '',
    jsx: `// Folio: a printed calendar page. Every grid cell is a live formula, so the month redraws itself on the phone.
const box = (x, y, w, h) => ({ position: 'absolute', left: x + 'px', top: y + 'px', width: w + 'px', height: h + 'px' });

const PAPER = 'linear-gradient(180deg,#FCFAF5 0%,#F6F1E7 100%)';
const INK = '#1C1A17';
const MUTED = '#8A8073';
const FAINT = '#C4BBAE';
const RULE = 'rgba(28,26,23,0.16)';
const RED = '#B2361F';
const kicker = 'font-mono text-[8.5px] font-semibold leading-none uppercase tracking-[0.2em]';

// Month grid geometry (Monday first).
const GX = 168, GY = 70, CW = 21, RH = 21, DOT = 19;
// Blank cells before the 1st: weekday of today (1=Mon) minus day of month, wrapped to 0..6.
const LEAD = '((df(f)-df(d)+35)%7)';
const SLOT = \`(\${LEAD}+df(d)-1)\`;

// Day of year and year length from the local date (Gregorian leap rule).
const K = 'if(df(yyyy)%400=0,1,if(df(yyyy)%100=0,2,if(df(yyyy)%4=0,1,2)))';
const DOY = \`(mu(floor,275*df(M)/9)-\${K}*mu(floor,(df(M)+9)/12)+df(d)-30)\`;
const DIY = \`(367-\${K})\`;

// Year timeline along the foot of the page.
const TX = 20, TW = 296, TY = 290;
const MONTHS = 'JFMAMJJASOND'.split('');

const HAS_EVENT = 'ci(title,0)!=""';

function Rule({ x, y, w, h, color = RULE }) {
  return <div style={{ ...box(x, y, w, h), background: color }} />;
}

function Text({ x, y, w, h, className, color = INK, children, ...rest }) {
  return (
    <div className={\`absolute \${className}\`} style={{ ...box(x, y, w, h), color }} {...rest}>
      {children}
    </div>
  );
}

export default function Folio() {
  return (
    <Widget
      className="relative overflow-hidden rounded-[26px]"
      style={{ background: PAPER, border: '1px solid rgba(28,26,23,0.10)' }}
      texture="grain"
      textureAlpha={0.035}
      touch="open_calendar|haptic"
      name="Folio"
    >
      {/* Masthead */}
      <Text x={20} y={15} w={120} h={18} className="font-serif italic font-bold text-[17px] leading-[18px] tracking-[0.02em]">Folio</Text>
      <Text x={150} y={20} w={166} h={10} className={\`\${kicker} text-right\`} color={MUTED} fit>
        {f('"Vol. " + df(yyyy) + "  ·  Nº " + df(e)')}
      </Text>
      <Rule x={20} y={37} w={296} h={1.4} color={INK} />
      <Rule x={20} y={40} w={296} h={0.6} color={INK} />

      {/* The date, set large */}
      <Text x={20} y={50} w={130} h={28} className="font-serif text-[25px] leading-[28px] tracking-tight" fit>
        {f('df("MMMM")')}
      </Text>
      <Text x={14} y={74} w={140} h={104} className="font-serif text-[104px] leading-[104px] tracking-[-0.04em]" fit>
        {f('df(d)')}
      </Text>
      <Text x={20} y={180} w={130} h={22} className="font-serif italic text-[18px] leading-[22px]" color={RED} fit>
        {f('df("EEEE")')}
      </Text>

      <Rule x={157} y={52} w={0.8} h={148} />

      {/* Month grid */}
      {['M', 'T', 'W', 'T', 'F', 'S', 'S'].map((d, i) => (
        <Text x={GX + i * CW} y={52} w={CW} h={12} className="font-serif italic text-[10.5px] leading-[12px] text-center" color={i > 4 ? RED : MUTED}>
          {d}
        </Text>
      ))}
      <Rule x={GX} y={66} w={CW * 7} h={0.6} />
      <div className="absolute" style={box(GX, GY, CW * 7, RH * 6)} name="Month Grid">
        <div
          className="absolute rounded-full"
          style={{ ...box((CW - DOT) / 2, (RH - DOT) / 2, DOT, DOT), background: RED }}
          xExpr={\`$(\${SLOT}%7)*\${CW}+\${GX + 1 + (CW - DOT) / 2}$\`}
          yExpr={\`$mu(floor,\${SLOT}/7)*\${RH}+\${GY + 1 + (RH - DOT) / 2}$\`}
          name="Today"
        />
        {Array.from({ length: 42 }, (_, i) => {
          const n = \`(\${i + 1}-\${LEAD})\`;
          const weekend = i % 7 > 4;
          return (
            <div
              className="absolute font-serif text-[11px] leading-[21px] text-center"
              style={{ ...box((i % 7) * CW, Math.floor(i / 7) * RH, CW, RH), color: INK }}
              colorExpr={\`$if(\${n}=df(d), '#FFFFFF', if(\${n}<df(d), '\${FAINT}', '\${weekend ? RED : INK}'))$\`}
            >
              {f(\`if(\${n}>=1 & \${n}<=df(o), \${n}, "")\`)}
            </div>
          );
        })}
      </div>

      <Rule x={20} y={212} w={296} h={0.8} color={INK} />

      {/* Next event */}
      <Text x={20} y={224} w={196} h={10} className={kicker} color={RED}>
        {f(\`if(\${HAS_EVENT}, "Next on the calendar", "The day is open")\`)}
      </Text>
      <Text x={20} y={239} w={196} h={26} className="font-serif font-semibold text-[21px] leading-[26px] tracking-tight" fit>
        {f(\`if(\${HAS_EVENT}, ci(title,0), "Nothing scheduled")\`)}
      </Text>
      <Text x={20} y={267} w={196} h={15} className="font-serif italic text-[12.5px] leading-[15px]" color={MUTED} fit>
        {f(\`if(\${HAS_EVENT}, ci(start,0) + if(ci(loc,0)="", "", "  ·  " + ci(loc,0)), "A blank page, " + df("d MMMM"))\`)}
      </Text>

      <Rule x={228} y={224} w={0.8} h={56} />

      {/* Day of year */}
      <Text x={240} y={222} w={76} h={10} className={\`\${kicker} text-right\`} color={MUTED}>Day</Text>
      <Text x={232} y={235} w={84} h={36} className="font-serif text-[36px] leading-[36px] text-right tracking-tight" fit>
        {f(DOY)}
      </Text>
      <Text x={232} y={271} w={84} h={10} className={\`\${kicker} text-right\`} color={MUTED} fit>
        {f(\`"of " + \${DIY} + " · wk " + df(e)\`)}
      </Text>

      {/* Year timeline: month ticks, elapsed rule, and a marker on today */}
      <svg className="absolute" style={box(TX, TY - 4, TW, 10)} viewBox={\`0 0 \${TW} 10\`} name="Month Ticks">
        <path
          d={Array.from({ length: 13 }, (_, k) => \`M\${((k / 12) * TW).toFixed(1)} 0V\${k % 3 === 0 ? 10 : 7}\`).join('')}
          stroke={FAINT}
          strokeWidth="0.8"
          fill="none"
        />
      </svg>
      <Progress
        kind="linear"
        value={\`$\${DOY}/\${DIY}*100$\`}
        thickness={1.6}
        roundCap={false}
        fill={INK}
        track={RULE}
        className="absolute"
        style={box(TX, TY, TW, 1.6)}
      />
      <div
        className="absolute rounded-full"
        style={{ ...box(TX - 3.5, TY - 2.7, 7, 7), background: RED, border: '1.5px solid #FCFAF5' }}
        xExpr={\`$\${TX - 3.5}+\${DOY}/\${DIY}*\${TW}$\`}
        name="Today Marker"
      />
      {MONTHS.map((m, k) => (
        <Text x={TX + (k / 12) * TW} y={TY + 9} w={TW / 12} h={9} className="font-mono text-[7px] leading-[9px] text-center" color={MUTED}>
          {m}
        </Text>
      ))}
    </Widget>
  );
}
`,
  },
  {
    id: 'prism',
    name: 'Prism',
    w: 336,
    h: 168,
    desc: 'A music player of stacked iridescent glass panes with live album art, progress and transport keys.',
    mode: 'jsx',
    css: '',
    jsx: `// Prism: soft spectrum light behind real intra-widget glass (blurBehind), with fanned glass sleeves behind the art.
const box = (x, y, w, h) => ({ position: 'absolute', left: x + 'px', top: y + 'px', width: w + 'px', height: h + 'px' });

const INK = '#2B2742';
const MUTED = 'rgba(43,39,66,0.58)';
const EDGE = '1px solid rgba(255,255,255,0.92)';
const SPECTRUM = 'linear-gradient(90deg,#FF9EC4 0%,#FFC48A 22%,#FFF0A0 40%,#9EE8C8 60%,#9CCBFF 80%,#B9A2FF 100%)';
const SHEEN = 'linear-gradient(135deg,rgba(255,214,232,0.62) 0%,rgba(222,212,255,0.52) 35%,rgba(198,232,255,0.50) 68%,rgba(206,246,228,0.60) 100%)';
const GLASS = 'linear-gradient(150deg,rgba(255,255,255,0.80) 0%,rgba(255,255,255,0.46) 55%,rgba(255,255,255,0.34) 100%)';
const LIFT = '0 10px 26px rgba(106,90,170,0.16), inset 0 1px 0 rgba(255,255,255,0.95)';

// Soft light sources the glass blurs: centred radial gradients only, so nothing gets baked.
function Glow({ x, y, s, color }) {
  return <div className="absolute rounded-full" style={{ ...box(x, y, s, s), background: \`radial-gradient(circle, \${color} 0%, rgba(255,255,255,0) 70%)\` }} />;
}

// A glass sleeve fanned out behind the cover.
function Sleeve({ x, y, alpha, name }) {
  return (
    <div
      className="absolute rounded-[20px]"
      style={{ ...box(x, y, 108, 108), background: SHEEN, border: EDGE, boxShadow: '0 6px 18px rgba(120,100,190,0.14)', opacity: alpha }}
      blurBehind={12}
      name={name}
    >
      <svg className="absolute inset-0" viewBox="0 0 108 108">
        <path d="M14 96L58 12M28 98L70 18" stroke="rgba(255,255,255,0.7)" strokeWidth="1.2" strokeLinecap="round" fill="none" />
      </svg>
    </div>
  );
}

function Glyph({ d, x, y, s = 14, vis }) {
  return (
    <svg className="absolute block" style={box(x, y, s, s)} viewBox="0 0 14 14" vis={vis}>
      <path d={d} fill={INK} />
    </svg>
  );
}

export default function Prism() {
  return (
    <Widget
      className="relative overflow-hidden rounded-[28px]"
      style={{ background: 'linear-gradient(160deg,#FBF9FF 0%,#F2F4FC 52%,#FFF4F1 100%)', border: '1px solid rgba(150,140,200,0.20)' }}
      name="Prism"
    >
      {/* Light behind the glass */}
      <Glow x={-50} y={-60} s={200} color="rgba(196,176,255,0.85)" />
      <Glow x={40} y={70} s={170} color="rgba(158,232,200,0.75)" />
      <Glow x={160} y={-70} s={180} color="rgba(156,203,255,0.80)" />
      <Glow x={230} y={50} s={190} color="rgba(255,176,196,0.80)" />
      <Glow x={180} y={100} s={120} color="rgba(255,214,150,0.70)" />

      {/* Fanned glass sleeves and the cover */}
      <Sleeve x={38} y={16} alpha={0.7} name="Sleeve Back" />
      <Sleeve x={28} y={28} alpha={1} name="Sleeve Front" />
      <div className="absolute rounded-[20px]" style={{ ...box(18, 42, 108, 108), background: SHEEN, border: EDGE, boxShadow: LIFT }} name="Cover Well">
        <svg className="absolute" style={box(30, 34, 48, 40)} viewBox="0 0 48 40">
          <path d="M24 4L44 36H4Z" fill="rgba(255,255,255,0.55)" stroke="rgba(43,39,66,0.55)" strokeWidth="1.4" strokeLinejoin="round" />
        </svg>
      </div>
      <img
        src={f('mi(cover)')}
        className="absolute rounded-[20px] object-cover"
        style={box(18, 42, 108, 108)}
        touch="media:toggle|haptic"
        name="Album Art"
      />
      <div
        className="absolute rounded-[20px]"
        style={{ ...box(18, 42, 108, 54), background: 'linear-gradient(180deg,rgba(255,255,255,0.34) 0%,rgba(255,255,255,0) 100%)' }}
        name="Cover Sheen"
      />
      <div className="absolute rounded-[20px]" style={{ ...box(18, 42, 108, 108), border: '1px solid rgba(255,255,255,0.75)' }} name="Cover Edge" />

      {/* Main glass pane */}
      <div
        className="absolute rounded-[24px]"
        style={{ ...box(146, 14, 174, 140), background: GLASS, border: EDGE, boxShadow: LIFT }}
        blurBehind={18}
        name="Glass Pane"
      >
        {/* Refracted light along the top edge */}
        <div className="absolute rounded-full" style={{ ...box(22, 0, 130, 1.6), background: SPECTRUM }} />

        <div className="absolute font-mono font-semibold text-[8.5px] leading-none tracking-[0.2em]" style={{ ...box(16, 16, 110, 10), color: MUTED }} fit>
          {f('if(mi(playing)=1,"NOW PLAYING",if(mi(state)="PAUSED","PAUSED","IDLE"))')}
        </div>
        {/* Prism mark: a beam in, a spectrum out */}
        <svg className="absolute" style={box(130, 12, 30, 16)} viewBox="0 0 30 16">
          <path d="M0 9.5L11 8.6" stroke={INK} strokeWidth="0.9" strokeLinecap="round" fill="none" />
          <path d="M9 14.5L14 2.5L19 14.5Z" fill="rgba(255,255,255,0.7)" stroke={INK} strokeWidth="1.1" strokeLinejoin="round" />
          {['#FF7FAE', '#FFB067', '#E9C94A', '#5FD3A2', '#6FB2FF', '#A08BFF'].map((c, i) => (
            <path d={\`M16.6 8.8L30 \${(4.5 + i * 1.6).toFixed(1)}\`} stroke={c} strokeWidth="1" strokeLinecap="round" fill="none" />
          ))}
        </svg>

        <div className="absolute font-bold text-[17px] leading-[21px] tracking-tight" style={{ ...box(16, 32, 142, 21), color: INK }} fit>
          {f('mi(title)')}
        </div>
        <div className="absolute text-[12px] leading-[16px]" style={{ ...box(16, 54, 142, 16), color: MUTED }} fit>
          {f('if(mi(artist)="","Tap play to start",mi(artist) + if(mi(album)="",""," — " + mi(album)))')}
        </div>

        <Progress
          kind="linear"
          value="$mi(percent)$"
          thickness={4}
          fill="#B9A2FF"
          endFill="#FF9EC4"
          track="rgba(43,39,66,0.10)"
          className="absolute"
          style={box(16, 80, 142, 4)}
        />
        <div
          className="absolute font-mono text-[9px] leading-none"
          style={{ ...box(16, 89, 142, 10), color: MUTED }}
          vis="$if(tc(len, mi(len))>0, 1, 0)$"
        >
          {f('mi(pos)')}
        </div>
        <div
          className="absolute font-mono text-[9px] leading-none text-right"
          style={{ ...box(16, 89, 142, 10), color: MUTED }}
          vis="$if(tc(len, mi(len))>0, 1, 0)$"
        >
          {f('mi(len)')}
        </div>

        {/* Transport */}
        <div className="absolute" style={box(18, 102, 40, 34)} touch="media:prev|haptic" name="Previous">
          <Glyph d="M2 2.5h2v9H2ZM11.5 2.5L4.5 7l7 4.5Z" x={13} y={10} />
        </div>
        <div
          className="absolute rounded-full"
          style={{ ...box(67, 100, 38, 38), background: SHEEN, border: EDGE, boxShadow: '0 5px 14px rgba(120,100,190,0.28), inset 0 1px 0 rgba(255,255,255,0.95)' }}
          touch="media:toggle|haptic"
          name="Play Pause"
        >
          <Glyph d="M2.8 1.5h3v11h-3ZM8.2 1.5h3v11h-3Z" x={11} y={11} vis="$if(mi(playing)=1, 1, 0)$" />
          <Glyph d="M2.6 1.2v11.6L12.4 7Z" x={12} y={11} vis="$if(mi(playing)=1, 0, 1)$" />
        </div>
        <div className="absolute" style={box(114, 102, 40, 34)} touch="media:next|haptic" name="Next">
          <Glyph d="M10 2.5h2v9h-2ZM2.5 2.5L9.5 7l-7 4.5Z" x={13} y={10} />
        </div>
      </div>
    </Widget>
  );
}
`,
  },
];

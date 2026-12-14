import type { JsxPreset } from './jsx-presets.ts';

/**
 * Companion widgets crafted to pair cleanly with flagship Alloy styles (Woodblock, Dot Matrix,
 * Horizon, and Retro) and Vulcan's matching home-screen looks.
 */
export const COMPANION_PRESETS: JsxPreset[] = [
  {
    id: 'woodblock_player',
    name: 'Woodblock · Hanko Player',
    w: 336,
    h: 92,
    desc: 'A washi-framed music strip with a vermilion hanko seal and working transport keys.',
    mode: 'jsx',
    css: '',
    jsx: `// Woodblock · Hanko Player: pairs under Living Woodblock with double ink framing and a red hanko seal.
const BG = '#F4EFE0';
const INK = '#1F2A34';
const INDIGO = '#284C6E';
const MUTED = '#5B6770';
const SEAL = '#C43B24';

export default function WoodblockPlayer() {
  return (
    <Widget
      className="relative overflow-hidden rounded-[22px]"
      style={{ background: BG, border: '1.5px solid #2A343E' }}
      texture="grain"
      textureAlpha={0.045}
      name="Hanko Player"
    >
      {/* Inner double-hairline print border */}
      <div
        className="absolute rounded-[16px]"
        style={{ left: '5px', top: '5px', width: '326px', height: '82px', border: '1px solid rgba(42,52,62,0.34)' }}
        name="Print Frame"
      />

      {/* Vermilion hanko seal */}
      <div
        className="absolute rounded-[5px]"
        style={{ left: '16px', top: '18px', width: '30px', height: '56px', background: SEAL }}
        name="Hanko Seal"
      >
        <div
          className="absolute font-serif font-bold text-[13px] leading-none text-center"
          style={{ left: '0px', top: '11px', width: '30px', height: '16px', color: BG }}
        >
          音
        </div>
        <div
          className="absolute font-serif font-bold text-[13px] leading-none text-center"
          style={{ left: '0px', top: '31px', width: '30px', height: '16px', color: BG }}
        >
          楽
        </div>
      </div>

      {/* Track title, artist, and live progress */}
      <div
        className="absolute font-serif font-bold text-[18px] leading-none tracking-tight"
        style={{ left: '58px', top: '17px', width: '160px', height: '22px', color: INK }}
        fit
      >
        {f('if(mi(title)="","Nothing playing",mi(title))')}
      </div>
      <div
        className="absolute font-serif italic text-[12px] leading-none"
        style={{ left: '58px', top: '42px', width: '160px', height: '16px', color: MUTED }}
        fit
      >
        {f('if(mi(artist)="","Tap play to start",mi(artist) + "  ·  " + mi(pos))')}
      </div>
      <Progress
        kind="linear"
        value="$mi(percent)$"
        thickness={4}
        fill={INDIGO}
        track="rgba(31,42,52,0.16)"
        style={{ position: 'absolute', left: '58px', top: '66px', width: '158px', height: '4px' }}
      />

      {/* Transport buttons */}
      <div
        className="absolute"
        style={{ left: '222px', top: '24px', width: '28px', height: '44px' }}
        touch="media:prev|haptic"
        name="Previous"
      >
        <svg className="absolute block size-[14px]" style={{ left: '7px', top: '15px' }} viewBox="0 0 14 14">
          <path d="M2 2.5h2v9H2ZM11.5 2.5L4.5 7l7 4.5Z" fill={INK} />
        </svg>
      </div>

      <div
        className="absolute rounded-full"
        style={{ left: '252px', top: '26px', width: '40px', height: '40px', background: '#233648' }}
        touch="media:toggle|haptic"
        name="Play Pause"
      >
        <svg className="absolute block size-[14px]" style={{ left: '13px', top: '13px' }} viewBox="0 0 14 14" vis="$if(mi(playing)=1, 1, 0)$">
          <path d="M2.8 1.5h3v11h-3ZM8.2 1.5h3v11h-3Z" fill={BG} />
        </svg>
        <svg className="absolute block size-[14px]" style={{ left: '14px', top: '13px' }} viewBox="0 0 14 14" vis="$if(mi(playing)=1, 0, 1)$">
          <path d="M2.6 1.2v11.6L12.4 7Z" fill={BG} />
        </svg>
      </div>

      <div
        className="absolute"
        style={{ left: '294px', top: '24px', width: '28px', height: '44px' }}
        touch="media:next|haptic"
        name="Next"
      >
        <svg className="absolute block size-[14px]" style={{ left: '7px', top: '15px' }} viewBox="0 0 14 14">
          <path d="M10 2.5h2v9h-2ZM2.5 2.5L9.5 7l-7 4.5Z" fill={INK} />
        </svg>
      </div>
    </Widget>
  );
}
`,
  },
  {
    id: 'matrix_tape',
    name: 'Dot Matrix · Tape',
    w: 336,
    h: 92,
    desc: 'A matte LED media strip with a 16-dot progress track, red status lamp, and tactile controls.',
    mode: 'jsx',
    css: '',
    jsx: `// Dot Matrix · Tape: matches Dot Matrix Signal & Charge with a live 16-LED progress strip.
const BG = '#19191B';
const INK = '#FAF9F5';
const DIM = '#8C8C94';
const RED = '#FD5749';
const OFF = '#323238';
const DOTS = 16;

export default function MatrixTape() {
  return (
    <Widget
      className="relative overflow-hidden rounded-[24px]"
      style={{ background: BG, border: '1px solid #2A2A2F' }}
      name="Matrix Tape"
    >
      {/* Red live status LED */}
      <div
        className="absolute rounded-full"
        style={{ left: '20px', top: '41px', width: '10px', height: '10px', background: RED }}
        bgExpr={f("if(mi(playing)=1, '#FD5749', '#4A4A52')")}
        name="Status LED"
      />

      {/* Track title & artist */}
      <div
        className="absolute font-mono font-bold text-[15px] leading-none tracking-[0.06em]"
        style={{ left: '42px', top: '18px', width: '204px', height: '19px', color: INK }}
        fit
      >
        {f('upper(if(mi(title)="","NO TRACK",mi(title)))')}
      </div>
      <div
        className="absolute font-mono text-[10.5px] leading-none tracking-[0.1em]"
        style={{ left: '42px', top: '40px', width: '204px', height: '14px', color: DIM }}
        fit
      >
        {f('upper(if(mi(artist)="","IDLE",mi(artist) + " · " + mi(state))) + " · " + mi(percent) + "%"')}
      </div>

      {/* 16-dot LED progress bar */}
      {Array.from({ length: DOTS }, (_, i) => {
        const lo = Math.floor((i * 100) / DOTS);
        const hi = Math.floor(((i + 1) * 100) / DOTS);
        return (
          <div
            className="absolute rounded-full"
            style={{ left: \`\${42 + i * 12}px\`, top: '64px', width: '6px', height: '6px', background: OFF }}
            bgExpr={f(\`if(mi(percent)>=\${hi}, '#FAF9F5', if(mi(percent)>=\${lo}, '#FD5749', '#323238'))\`)}
          />
        );
      })}

      {/* Play / pause button */}
      <div
        className="absolute rounded-full"
        style={{ left: '254px', top: '24px', width: '44px', height: '44px', background: '#26262B', border: '1px solid #3B3B44' }}
        touch="media:toggle|haptic"
        name="Play Pause"
      >
        <svg className="absolute block size-[14px]" style={{ left: '15px', top: '15px' }} viewBox="0 0 14 14" vis="$if(mi(playing)=1, 1, 0)$">
          <path d="M2.8 1.5h3v11h-3ZM8.2 1.5h3v11h-3Z" fill={INK} />
        </svg>
        <svg className="absolute block size-[14px]" style={{ left: '16px', top: '15px' }} viewBox="0 0 14 14" vis="$if(mi(playing)=1, 0, 1)$">
          <path d="M2.6 1.2v11.6L12.4 7Z" fill={INK} />
        </svg>
      </div>

      {/* Skip next */}
      <div
        className="absolute"
        style={{ left: '300px', top: '24px', width: '28px', height: '44px' }}
        touch="media:next|haptic"
        name="Next"
      >
        <svg className="absolute block size-[13px]" style={{ left: '7px', top: '15px' }} viewBox="0 0 14 14">
          <path d="M10 2.5h2v9h-2ZM2.5 2.5L9.5 7l-7 4.5Z" fill={DIM} />
        </svg>
      </div>
    </Widget>
  );
}
`,
  },
  {
    id: 'horizon_sky',
    name: 'Horizon · Sky Glass',
    w: 168,
    h: 168,
    desc: 'A twilight glass weather tile with live temperature, wind/UV, and a 6-hour golden sparkline.',
    mode: 'jsx',
    css: '',
    jsx: `// Horizon · Sky Glass: 2x2 translucent twilight tile built to sit beneath Horizon.
const BG = 'linear-gradient(to bottom, rgba(30,54,92,0.82) 0%, rgba(16,29,52,0.90) 100%)';
const INK = '#F2F7FE';
const DIM = 'rgba(216,232,252,0.74)';
const GOLD = '#FCD27F';
const N = 6;
const ALL = Array.from({ length: N }, (_, i) => \`wfh(\${i},temp)\`).join(',');
const MN = \`mu(min,\${ALL})\`;
const MX = \`mu(max,\${ALL})\`;
const SPAN = \`mu(max,4,\${MX}-\${MN})\`;

export default function HorizonSky() {
  return (
    <Widget
      className="relative overflow-hidden rounded-[28px]"
      style={{ background: BG, border: '1px solid rgba(255,255,255,0.22)' }}
      name="Horizon Sky"
    >
      {/* City kicker and warm sun dot */}
      <div
        className="absolute font-mono font-bold text-[10px] leading-none tracking-[0.12em]"
        style={{ left: '16px', top: '16px', width: '112px', height: '13px', color: DIM }}
        fit
      >
        {f('upper(li(city))')}
      </div>
      <div
        className="absolute rounded-full"
        style={{ left: '138px', top: '14px', width: '14px', height: '14px', background: GOLD, boxShadow: '0 0 10px rgba(252,210,127,0.75)' }}
      />

      {/* Big editorial temperature */}
      <div
        className="absolute font-serif font-semibold text-[48px] leading-none tracking-tight"
        style={{ left: '16px', top: '38px', width: '136px', height: '50px', color: INK }}
        fit
      >
        {f('wi(temp) + "°"')}
      </div>
      <div
        className="absolute text-[11.5px] leading-none"
        style={{ left: '16px', top: '92px', width: '136px', height: '15px', color: DIM }}
        fit
      >
        {f('"UV " + wi(uv) + " · " + wi(wind) + " km/h"')}
      </div>

      {/* 6-hour golden sparkline rising from bottom window */}
      <div
        className="absolute overflow-hidden"
        style={{ left: '16px', top: '118px', width: '136px', height: '34px' }}
        name="Hourly Bars"
      >
        {Array.from({ length: N }, (_, i) => {
          const yExpr = \`$26-(wfh(\${i},temp)-\${MN})/\${SPAN}*24$\`;
          return (
            <div
              className="absolute rounded-full"
              style={{
                left: \`\${i * 23}px\`,
                top: '0px',
                width: '18px',
                height: '38px',
                background: 'linear-gradient(to bottom, #FCD27F 0%, rgba(252,210,127,0.34) 100%)',
              }}
              yExpr={yExpr}
            />
          );
        })}
      </div>
    </Widget>
  );
}
`,
  },
  {
    id: 'horizon_next',
    name: 'Horizon · Up Next',
    w: 168,
    h: 168,
    desc: 'A twilight glass calendar tile showing your next event, place, and day count.',
    mode: 'jsx',
    css: '',
    jsx: `// Horizon · Up Next: 2x2 translucent twilight calendar tile matching Horizon Sky Glass.
const BG = 'linear-gradient(to bottom, rgba(30,54,92,0.82) 0%, rgba(16,29,52,0.90) 100%)';
const INK = '#F2F7FE';
const DIM = 'rgba(216,232,252,0.74)';
const GOLD = '#FCD27F';

export default function HorizonNext() {
  return (
    <Widget
      className="relative overflow-hidden rounded-[28px]"
      style={{ background: BG, border: '1px solid rgba(255,255,255,0.22)' }}
      touch="open_calendar|haptic"
      name="Horizon Next"
    >
      <div
        className="absolute font-mono font-bold text-[10px] leading-none tracking-[0.12em]"
        style={{ left: '16px', top: '16px', width: '84px', height: '13px', color: DIM }}
      >
        UP NEXT
      </div>
      <div
        className="absolute font-mono font-bold text-[10px] leading-none tracking-[0.12em] text-right"
        style={{ left: '104px', top: '16px', width: '48px', height: '13px', color: DIM }}
      >
        {f('upper(df("EEE"))')}
      </div>

      {/* Next event title & location */}
      <div
        className="absolute font-serif font-semibold text-[21px] leading-[25px]"
        style={{ left: '16px', top: '44px', width: '136px', height: '52px', color: INK }}
        maxLines={2}
      >
        {f('if(ci(title,0)="","Clear day ahead",ci(title,0))')}
      </div>
      <div
        className="absolute text-[12px] leading-none"
        style={{ left: '16px', top: '99px', width: '136px', height: '16px', color: DIM }}
        fit
      >
        {f('if(ci(loc,0)="", df("d MMMM"), ci(loc,0))')}
      </div>

      {/* Golden time pill */}
      <div
        className="absolute rounded-full"
        style={{
          left: '16px',
          top: '126px',
          width: '136px',
          height: '26px',
          background: 'rgba(252,210,127,0.16)',
          border: '1px solid rgba(252,210,127,0.38)',
        }}
      >
        <div
          className="absolute font-mono font-bold text-[10.5px] leading-[24px] text-center tracking-[0.04em]"
          style={{ left: '6px', top: '0px', width: '124px', height: '24px', color: GOLD }}
          fit
        >
          {f('if(ci(title,0)="","OPEN CALENDAR",ci(start,0) + " · " + ci(count) + " TODAY")')}
        </div>
      </div>
    </Widget>
  );
}
`,
  },
  {
    id: 'retro_quest',
    name: 'Retro · Pixel Quest',
    w: 336,
    h: 92,
    desc: 'An 8-bit HUD step quest bar in deep slate-teal matching Retro Cloud Valley.',
    mode: 'jsx',
    css: '',
    jsx: `// Retro · Pixel Quest: 4x1 pixel RPG step bar matching Retro Cloud Valley's HUD card.
const BG = '#18384A';
const GOLD = '#F8E16C';
const MINT = '#8AE890';
const SEGMENTS = 14;

export default function RetroQuest() {
  return (
    <Widget
      className="relative overflow-hidden rounded-[20px]"
      style={{ background: BG, border: '2px solid #2C6782' }}
      name="Pixel Quest"
    >
      {/* Symmetric 8-bit pixel star */}
      <svg className="absolute block size-[18px]" style={{ left: '18px', top: '19px' }} viewBox="0 0 18 18">
        <path d="M8 1h2v4h2v2h4v2h-4v2h-2v4H8v-4H6v-2H2V7h4V5h2Z" fill={GOLD} />
      </svg>

      <div
        className="absolute font-mono font-bold text-[13.5px] leading-none tracking-[0.04em]"
        style={{ left: '44px', top: '20px', width: '214px', height: '16px', color: GOLD }}
        fit
      >
        {f('"DAILY QUEST · " + hc(steps) + " STEPS"')}
      </div>
      <div
        className="absolute font-mono font-bold text-[14px] leading-none text-right"
        style={{ left: '262px', top: '20px', width: '56px', height: '16px', color: MINT }}
        fit
      >
        {f('hc(pct) + "%"')}
      </div>

      {/* 14 chunky 8-bit XP blocks */}
      {Array.from({ length: SEGMENTS }, (_, i) => {
        const lo = Math.floor((i * 100) / SEGMENTS);
        const hi = Math.floor(((i + 1) * 100) / SEGMENTS);
        return (
          <div
            className="absolute rounded-[3px]"
            style={{ left: \`\${18 + i * 22}px\`, top: '50px', width: '18px', height: '22px', background: '#244F65' }}
            bgExpr={f(\`if(hc(pct)>=\${hi}, '#6EDB68', if(hc(pct)>=\${lo}, '#F8E16C', '#244F65'))\`)}
          />
        );
      })}
    </Widget>
  );
}
`,
  },
];

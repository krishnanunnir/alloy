import type { JsxPreset } from './jsx-presets.ts';

/**
 * Expanded-capability showcase presets: five calm, object-first home-screen pieces designed to
 * Android Widget Guidelines (Material 3 Expressive silhouettes, glanceability, dynamic/dark tokens,
 * dramatic type hierarchy, generous breathing room) where each newly expanded vwgt-2 capability
 * serves the craft invisibly.
 */
export const EXPANDED_PRESETS: JsxPreset[] = [
  // 1. Editorial Observatory Solar Meridian (4x2, 336x168)
  {
    id: 'helios_almanac',
    name: 'Meridian · Solar Almanac',
    w: 336,
    h: 168,
    desc: 'An editorial parchment solar meridian with live NOAA sun altitude, trimmed daylight arc, boolean lunar crescent and golden-hour timing. Adapts cleanly to dark mode.',
    mode: 'jsx',
    css: '',
    jsx: `// Meridian: editorial parchment solar instrument (adapts automatically to dark observatory slate).
// Quietly pairs NOAA $ai(sol_alt|sol_az|golden_pm|day_pct)$, stroke trimEnd, boolean crescent cutout,
// and <Tokens dark={...}> with zero nested cards and generous breathing space.
const W = 336, H = 168;
const CX = 244, CY = 114, R = 64;
const r1 = (v) => Math.round(v * 10) / 10;
const pt = (r, deg) => {
  const a = (deg * Math.PI) / 180;
  return [r1(CX + Math.cos(a) * r), r1(CY - Math.sin(a) * r)];
};
// Fine meridian ticks across the upper horizon arc (0..180 deg)
const TICKS = Array.from({ length: 25 }, (_, i) => {
  const deg = 180 - (i / 24) * 180;
  const major = i % 6 === 0;
  const [x1, y1] = pt(major ? R - 7 : R - 3.5, deg);
  const [x2, y2] = pt(R, deg);
  return 'M' + x1 + ' ' + y1 + 'L' + x2 + ' ' + y2;
}).join('');
// Horizon rule + semicircular sun path trimmed live by $ai(day_pct)/100$
const SUN_ARC = 'M' + (CX - R) + ' ' + CY + 'A' + R + ' ' + R + ' 0 0 1 ' + (CX + R) + ' ' + CY;
const HORIZON = 'M' + (CX - R - 10) + ' ' + CY + 'H' + (CX + R + 10);
// Sculptural lunar crescent carved via boolean difference
const MOON_BASE = 'M11 2A9 9 0 1 0 11 20A9 9 0 1 0 11 2Z';
const MOON_CUT = 'M15 1A8 8 0 1 0 15 17A8 8 0 1 0 15 1Z';

export default function MeridianAlmanac() {
  return (
    <Widget
      className="relative overflow-hidden rounded-[28px]"
      style={{ background: tok('surface'), border: '1px solid rgba(140,118,88,0.22)' }}
      texture="grain"
      textureAlpha={0.035}
      touch="open_weather|haptic"
      name="Meridian Solar Almanac"
    >
      <Tokens
        colors={{
          surface: '#F6F1E7',
          ink: '#1C1915',
          muted: '#7B7060',
          accent: '#C4531A',
        }}
        dark={{
          surface: '#15171C',
          ink: '#F4EFE6',
          muted: '#9CA3AF',
          accent: '#E8833A',
        }}
      />

      {/* Left editorial typographic anchor (high contrast 6:1 scale ratio) */}
      <div className="absolute left-[22px] top-[18px] w-[140px] flex flex-col">
        <div className="font-mono text-[9px] font-semibold uppercase tracking-[0.2em]" style={{ color: tok('muted') }} fit>
          {f('upper(li(city))')}
        </div>
        <div
          className="font-serif text-[58px] leading-[58px] tracking-[-0.03em] mt-2"
          style={{ color: tok('ink') }}
          fit
        >
          {f('round(ai(sol_alt))')}°
        </div>
        <div className="font-serif italic text-[13.5px] leading-snug mt-1" style={{ color: tok('muted') }} fit>
          {f('wi(temp) + "° · " + wi(cond)')}
        </div>
      </div>

      {/* Quiet bottom editorial colophon */}
      <div
        className="absolute left-[22px] bottom-[16px] w-[150px] font-mono text-[9px] font-semibold uppercase tracking-[0.16em]"
        style={{ color: tok('accent') }}
        fit
      >
        {f('"GOLDEN " + ai(golden_pm)')}
      </div>

      {/* Right celestial horizon diagram — open, airy, zero box */}
      <svg className="absolute inset-0 size-full" viewBox={'0 0 ' + W + ' ' + H} name="Meridian Scale">
        <path d={HORIZON} fill="none" stroke="rgba(140,118,88,0.34)" strokeWidth="0.9" />
        <path d={TICKS} fill="none" stroke="rgba(140,118,88,0.44)" strokeWidth="0.9" strokeLinecap="round" />
        <path d={SUN_ARC} fill="none" stroke="rgba(140,118,88,0.22)" strokeWidth="1.4" strokeDasharray="2 3" />
      </svg>

      {/* Live path-trimmed daylight arc */}
      <svg
        className="absolute inset-0 size-full"
        viewBox={'0 0 ' + W + ' ' + H}
        trimStart="0"
        trimEnd={f('clamp(ai(day_pct)/100, 0.05, 1)')}
        glow={4}
        glowColor="#E8833A"
        name="Daylight Progress"
      >
        <path d={SUN_ARC} fill="none" stroke="#C4531A" strokeWidth="2.8" strokeLinecap="round" />
      </svg>

      {/* Live sun disc positioned along the exact meridian arc */}
      <div
        className="absolute size-[12px] rounded-full"
        style={{
          left: (CX - 6) + 'px',
          top: (CY - 6) + 'px',
          background: '#C4531A',
          boxShadow: '0 0 12px 3px rgba(232,131,58,0.45)',
        }}
        xExpr={'$' + CX + '-' + R + '*cos(clamp(ai(day_pct),0,100)*1.8)-6$'}
        yExpr={'$' + CY + '-' + R + '*sin(clamp(ai(day_pct),0,100)*1.8)-6$'}
        name="Sun Marker"
      />

      {/* Boolean-cutout crescent moon tucked quietly in the upper corner */}
      <svg
        className="absolute right-[20px] top-[18px] size-[20px]"
        viewBox="0 0 22 22"
        boolOp="difference"
        boolPaths={MOON_CUT}
        name="Lunar Seal"
      >
        <path d={MOON_BASE} fill="#C4531A" />
      </svg>

      {/* Sunrise / Sunset anchors resting directly under the horizon line */}
      <div
        className="absolute font-mono text-[9px] font-semibold tracking-[0.08em]"
        style={{ left: (CX - R - 8) + 'px', top: (CY + 8) + 'px', width: '56px', color: tok('muted') }}
      >
        {f('ai(sunrise)')}
      </div>
      <div
        className="absolute font-mono text-[9px] font-semibold tracking-[0.08em] text-right"
        style={{ left: (CX + R - 48) + 'px', top: (CY + 8) + 'px', width: '56px', color: tok('muted') }}
      >
        {f('ai(sunset)')}
      </div>
      <div
        className="absolute font-mono text-[8.5px] font-semibold uppercase tracking-[0.14em] text-center"
        style={{ left: (CX - 36) + 'px', top: (CY - 22) + 'px', width: '72px', color: tok('muted') }}
        fit
      >
        {f('"AZ " + round(ai(sol_az)) + "°"')}
      </div>
    </Widget>
  );
}`,
  },

  // 2. Android 16 Material 3 Expressive Scalloped Clover Activity Widget (2x2, 168x168)
  {
    id: 'vital_rings',
    name: 'Clover · Daily Pace',
    w: 168,
    h: 168,
    desc: 'A Material 3 Expressive scalloped silhouette with concentric Activity Rings and one bold focal metric. Tap anywhere to cycle Steps, Sleep and Battery across your scene.',
    mode: 'jsx',
    css: '',
    jsx: `// Clover: Android 16 Material 3 Expressive scalloped silhouette (non-rectangular expressive shape!).
// Tapping anywhere cycles Steps -> Sleep -> Battery via <State scope="scene"> + cycleState + emit,
// with zero headers, zero toolbars, and dynamic Material You tonal harmony.
const S = 168, C = 84;
// 8-lobe organic Material 3 Expressive cookie/clover path filling the 168x168 cell cleanly
const CLOVER = Array.from({ length: 160 }, (_, i) => {
  const a = (i / 160) * Math.PI * 2;
  const r = 74.5 + 6.5 * Math.cos(8 * a);
  return (i ? 'L' : 'M') + (C + r * Math.cos(a)).toFixed(2) + ' ' + (C + r * Math.sin(a)).toFixed(2);
}).join('') + 'Z';

export default function CloverPace() {
  return (
    <Widget
      className="relative overflow-hidden"
      style={{ background: 'rgba(0,0,0,0.004)' }}
      onTap={chain(cycleState('clover_metric', ['steps', 'sleep', 'power'], 'scene'), emit('clover_tap', 'cycle'))}
      haptic
      name="Clover Daily Pace"
    >
      <Tokens
        colors={{
          surface: '#E4EDE4',
          ink: '#172E1E',
          muted: '#4D6B55',
          ring1: '#1F6B43',
          ring2: '#4A8C64',
          ring3: '#95B89B',
        }}
        dark={{
          surface: '#1A261E',
          ink: '#E7F3E9',
          muted: '#8FB098',
          ring1: '#6EE7B7',
          ring2: '#34D399',
          ring3: '#10B981',
        }}
        dynamic="material-you"
      />
      <State name="clover_metric" default="steps" type="list" options={['steps', 'sleep', 'power']} scope="scene" />

      {/* Expressive 8-lobe scalloped body */}
      <svg className="absolute inset-0 size-full" viewBox={'0 0 ' + S + ' ' + S} name="Clover Silhouette">
        <path d={CLOVER} fill="#E4EDE4" stroke="rgba(23,46,30,0.08)" strokeWidth="1" />
      </svg>

      {/* Delicate concentric rings framing the focal numeral */}
      <ActivityRing
        values={['$hc(pct)$', '$hc(sleep_min)*100/480$', '$bi(level)$']}
        colors={['#1F6B43', '#4E8F67', '#94B89B']}
        track="rgba(23,46,30,0.09)"
        size={124}
        thickness={6.5}
        ringGap={4.5}
        className="absolute left-[22px] top-[22px]"
      />

      {/* Single bold focal reading centered inside the ring well */}
      <div className="absolute inset-0 flex flex-col items-center justify-center text-center px-6">
        <div
          className="font-sans text-[28px] font-bold leading-none tracking-[-0.03em]"
          style={{ color: '#172E1E' }}
          fit
        >
          {f('if(sv(clover_metric)="sleep", dur(hc(sleep_min)*60), if(sv(clover_metric)="power", bi(level) + "%", compact(hc(steps))))')}
        </div>
        <div
          className="font-mono text-[8.5px] font-semibold uppercase tracking-[0.18em] mt-1.5"
          style={{ color: '#4D6B55' }}
          fit
        >
          {f('if(sv(clover_metric)="sleep", "SLEEP", if(sv(clover_metric)="power", "BATTERY", "STEPS"))')}
        </div>
      </div>
    </Widget>
  );
}`,
  },

  // 3. Machined Silver-Aluminum Pocket Audio Deck (4x2, 336x168)
  {
    id: 'prism_deck',
    name: 'Sonora · Pocket Deck',
    w: 336,
    h: 168,
    desc: 'A machined silver-aluminum audio deck with a rotating aluminum tape wheel, live playback ring, recessed OLED audio spectrum slit and tactile international-orange controls. Adapts to dark anodized gunmetal.',
    mode: 'jsx',
    css: '',
    jsx: `// Sonora: Dieter Rams / Teenage Engineering-inspired brushed silver pocket audio deck.
// Avoids raw default album-art placeholders in favor of a precision machined rotary wheel that
// spins with live playback progress ($mi(percent)*3.6$), a recessed dark OLED FFT bar slit,
// variable fontAxes typography, <Tokens dark={...}>, and scene-event media controls.
const WS = 122, WC = 61;
// Subtle concentric machined lathe grooves + 3 recessed radial spokes on the aluminum wheel
const GROOVES = [24, 32, 40, 48].map((r) =>
  'M' + (WC - r) + ' ' + WC + 'a' + r + ' ' + r + ' 0 1 0 ' + (r * 2) + ' 0a' + r + ' ' + r + ' 0 1 0 ' + (-r * 2) + ' 0Z'
).join('');
const SPOKES = [0, 120, 240].map((deg) => {
  const a = (deg * Math.PI) / 180;
  const x1 = (WC + Math.cos(a) * 14).toFixed(1), y1 = (WC + Math.sin(a) * 14).toFixed(1);
  const x2 = (WC + Math.cos(a) * 44).toFixed(1), y2 = (WC + Math.sin(a) * 44).toFixed(1);
  return 'M' + x1 + ' ' + y1 + 'L' + x2 + ' ' + y2;
}).join('');

export default function SonoraPocketDeck() {
  return (
    <Widget
      className="relative overflow-hidden rounded-[28px]"
      style={{
        background: tok('surface'),
        border: '1px solid rgba(20,22,26,0.12)',
      }}
      texture="grain"
      textureAlpha={0.04}
      name="Sonora Pocket Deck"
    >
      <Tokens
        colors={{
          surface: '#EAECEF',
          wheel: '#F6F7F9',
          ink: '#15171B',
          muted: '#666C78',
          accent: '#DF4416',
        }}
        dark={{
          surface: '#191B1F',
          wheel: '#24272D',
          ink: '#F2F4F7',
          muted: '#949AA6',
          accent: '#EE5628',
        }}
      />

      {/* Clean edge-to-edge deck chassis */}
      <div className="absolute inset-0 flex items-center gap-4 px-[18px] py-[18px]">
        {/* Left: Machined Rotary Tape Wheel with live progress sweep & spinning index marker */}
        <div
          className="relative size-[122px] shrink-0 rounded-full flex items-center justify-center"
          style={{
            background: tok('wheel'),
            boxShadow: 'inset 0 1px 2px rgba(255,255,255,0.85), 0 6px 16px rgba(15,18,24,0.14), 0 0 0 1px rgba(20,22,26,0.10)',
          }}
          touch="open_media|haptic"
          name="Rotary Wheel"
        >
          {/* Rotating rotor grooves + spokes + orange index dot tied to playback % */}
          <div className="absolute inset-0 size-[122px]" rot={f('mi(percent)*3.6')} name="Spinning Rotor">
            <svg className="absolute inset-0 size-full" viewBox={'0 0 ' + WS + ' ' + WS}>
              <path d={GROOVES} fill="none" stroke="rgba(20,22,26,0.08)" strokeWidth="0.7" />
              <path d={SPOKES} fill="none" stroke="rgba(20,22,26,0.14)" strokeWidth="1.2" strokeLinecap="round" />
              <circle cx={WC} cy="16" r="3" fill="#DF4416" />
            </svg>
          </div>

          {/* Outer playback progress ring */}
          <Progress
            kind="ring"
            value="$mi(percent)$"
            min={0}
            max={100}
            start={-90}
            sweep={360}
            thickness={2.6}
            roundCap
            fill="#DF4416"
            track="rgba(20,22,26,0.09)"
            className="absolute inset-[4px] size-[114px]"
          />

          {/* Center anodized spindle cap */}
          <div
            className="relative size-[30px] rounded-full flex items-center justify-center"
            style={{
              background: '#1C1F24',
              boxShadow: '0 2px 5px rgba(0,0,0,0.28), inset 0 1px 1px rgba(255,255,255,0.22)',
            }}
          >
            <div className="size-[8px] rounded-full" style={{ background: '#DFE2E7' }} />
          </div>
        </div>

        {/* Right: Precision typography, recessed OLED spectrum slit, and machined transport buttons */}
        <div className="flex flex-col justify-between flex-1 h-[124px] min-w-0 py-0.5">
          <div className="flex flex-col min-w-0">
            <div
              className="font-sans text-[24px] font-bold leading-tight tracking-[-0.03em] truncate"
              style={{ color: tok('ink') }}
              fontAxes={'"wdth" 98, "wght" 700'}
              fit
            >
              {f('mi(title)')}
            </div>
            <div className="font-sans text-[12.5px] font-medium truncate mt-0.5" style={{ color: tok('muted') }}>
              {f('mi(artist)')}
            </div>
          </div>

          {/* Recessed dark OLED level meter slit */}
          <div
            className="w-full h-[24px] rounded-[7px] px-2 py-1 flex items-center"
            style={{
              background: '#14161A',
              boxShadow: 'inset 0 1.5px 3px rgba(0,0,0,0.65)',
            }}
            name="OLED Meter"
          >
            <AudioVisualizer
              kind="bars"
              bars={22}
              gap={2.2}
              radius={1.2}
              className="w-full h-[14px]"
              style={{ background: 'linear-gradient(90deg, #E2E5EB 0%, #E2E5EB 68%, #EE5628 100%)' }}
            />
          </div>

          {/* Elapsed timestamp + machined tactile transport row */}
          <div className="flex items-center justify-between gap-2">
            <span
              className="font-mono text-[9.5px] font-semibold w-[68px] shrink-0"
              style={{ color: tok('muted'), whiteSpace: 'nowrap' }}
            >
              {f('mi(pos) + " / " + mi(len)')}
            </span>

            <div className="flex items-center gap-1.5 shrink-0">
              <div
                className="size-[28px] rounded-full flex items-center justify-center"
                style={{
                  background: tok('wheel'),
                  boxShadow: '0 1px 2px rgba(15,18,24,0.12), 0 0 0 1px rgba(20,22,26,0.09)',
                }}
                onTap={chain('media:prev', emit('media_tap', 'prev'))}
                haptic
                name="Previous"
              >
                <Icon name="prev" className="size-[12px]" style={{ color: tok('ink') }} />
              </div>
              <div
                className="size-[34px] rounded-full flex items-center justify-center"
                style={{
                  background: tok('accent'),
                  boxShadow: '0 3px 8px rgba(223,68,22,0.34)',
                }}
                onTap={chain('media:toggle', emit('media_tap', 'toggle'))}
                haptic
                name="Play Pause"
              >
                <Icon name="$mi(icon)$" className="size-[14px] text-white" />
              </div>
              <div
                className="size-[28px] rounded-full flex items-center justify-center"
                style={{
                  background: tok('wheel'),
                  boxShadow: '0 1px 2px rgba(15,18,24,0.12), 0 0 0 1px rgba(20,22,26,0.09)',
                }}
                onTap={chain('media:next', emit('media_tap', 'next'))}
                haptic
                name="Next"
              >
                <Icon name="next" className="size-[12px]" style={{ color: tok('ink') }} />
              </div>
            </div>
          </div>
        </div>
      </div>
    </Widget>
  );
}`,
  },

  // 4. Nordic Rain-on-Glass Atmospheric Weather Window (4x2, 336x168)
  {
    id: 'radar_brief',
    name: 'Mist · Rain Glass',
    w: 336,
    h: 168,
    desc: 'A quiet Nordic rain-glass weather window with delicate rain particles, tap-to-switch °C/°F temperature, a smooth hourly curve and an uncluttered 4-day outlook.',
    mode: 'jsx',
    css: '',
    jsx: `// Mist: atmospheric Nordic rain-glass weather window.
// Zero inner boxes, zero generic labels: tap the oversized temperature to flip °C/°F via <State>
// + $unit(), framed over a cool rain-glass shader, subtle rain streaks, and clean typographic forecast.
export default function MistWeather() {
  return (
    <Widget
      className="relative overflow-hidden rounded-[28px]"
      style={{ background: 'linear-gradient(160deg, #324457 0%, #52687C 54%, #7E92A1 100%)' }}
      name="Mist Rain Glass"
    >
      <State name="unit_f" default="false" type="switch" scope="widget" />

      {/* Atmospheric Nordic twilight sky */}
      <div
        className="absolute inset-0"
        style={{ background: 'linear-gradient(155deg, #27384B 0%, #445B70 52%, #7D91A1 100%)' }}
      />

      {/* Delicate drifting rain streaks */}
      <ParticleLayer
        emitter="rain"
        count={26}
        sizeMin={0.9}
        sizeMax={1.9}
        shape="line"
        colors={['rgba(255,255,255,0.42)', 'rgba(219,234,254,0.32)']}
        turb={0.08}
        fade
        seed={712}
      />

      {/* Gentle depth scrim for effortless contrast */}
      <div
        className="absolute inset-0"
        style={{ background: 'linear-gradient(180deg, rgba(18,28,40,0.08) 0%, rgba(16,25,36,0.36) 100%)' }}
      />

      {/* Left hero: oversized numeral (tap silently toggles °C/°F via $unit$) */}
      <div
        className="absolute left-[22px] top-[18px] w-[142px] flex flex-col"
        onTap={toggle('unit_f')}
        haptic
        name="Temperature Toggle"
      >
        <div className="font-mono text-[9px] font-semibold uppercase tracking-[0.2em]" style={{ color: 'rgba(255,255,255,0.74)' }}>
          {f('upper(li(city))')}
        </div>
        <div className="font-sans text-[66px] font-light leading-[66px] tracking-[-0.04em] text-white mt-1" fit>
          {f('if(gv(unit_f)="true", round(unit(wi(temp),"c","f")) + "°", wi(temp) + "°")')}
        </div>
        <div className="font-serif italic text-[13.5px] leading-snug mt-1" style={{ color: 'rgba(255,255,255,0.88)' }} fit>
          {f('wi(cond)')}
        </div>
        <div className="font-mono text-[9px] tracking-[0.12em] mt-2" style={{ color: 'rgba(255,255,255,0.65)' }}>
          {f('"AQI " + aq(aqi) + " · " + wi(wind) + " KM/H"')}
        </div>
      </div>

      {/* Right column: whisper-thin hourly curve + pure typographic 4-day list (zero boxes) */}
      <div className="absolute right-[20px] top-[18px] w-[144px] h-[132px] flex flex-col gap-3" when="w>=260">
        <div className="w-full h-[38px] shrink-0">
          <Chart
            source="weather.hourly_temp"
            kind="line"
            colors={['#FFFFFF']}
            threshold={25}
            thresholdColor="rgba(255,255,255,0.35)"
            className="w-full h-full"
            style={{ color: '#FFFFFF' }}
          />
        </div>

        <DynamicList
          from="weather.daily"
          sortBy="max"
          sortDir="desc"
          dir="col"
          limit={4}
          gap={5}
          className="flex flex-col w-[144px] h-[80px]"
        >
          <div className="flex items-center justify-between w-[144px] h-[16px]">
            <span className="font-mono text-[9.5px] font-semibold uppercase tracking-[0.12em] w-[34px]" style={{ color: 'rgba(255,255,255,0.74)' }}>
              {expr('item.day | upper')}
            </span>
            <span className="font-mono text-[9px] w-[34px] text-right" style={{ color: 'rgba(186,230,253,0.8)' }}>
              {expr('item.rain')}%
            </span>
            <span className="font-mono text-[10.5px] font-semibold text-white w-[66px] text-right">
              {expr('item.max')}° <span style={{ color: 'rgba(255,255,255,0.52)' }}>{expr('item.min')}°</span>
            </span>
          </div>
        </DynamicList>
      </div>
    </Widget>
  );
}`,
  },

  // 5. Stillwater Dusk Sky Live Wallpaper (360x780, kind: 'wallpaper')
  {
    id: 'nebula_drift_wallpaper',
    name: 'Stillwater · Twilight',
    w: 360,
    h: 780,
    kind: 'wallpaper',
    desc: 'A calm twilight live wallpaper with a dynamic-sky shader, sparse high-altitude stars, dark mountain ridges over still water, stacked editorial serif time and a subtle ripple scene controller.',
    mode: 'jsx',
    css: '',
    jsx: `// Stillwater: calm twilight live wallpaper designed for real home screens.
// Keeps the lower half serene dark water for launcher icons, with an asymmetric stacked editorial
// serif clock in the upper sky, dynamic-sky shader, subtle stars, and opt-in ripple SceneController.
const W = 360, H = 780, SHORE = 548;
const ridge = (base, amps, phase) => {
  const pts = Array.from({ length: 49 }, (_, i) => {
    const x = (i / 48) * W;
    const y = base - amps.reduce((a, [amp, f], k) => a + amp * Math.sin((x / W) * Math.PI * f + phase * (k + 1)), 0);
    return x.toFixed(1) + ' ' + y.toFixed(1);
  });
  return 'M0 ' + SHORE + 'L' + pts.join('L') + 'L' + W + ' ' + SHORE + 'Z';
};
const FAR_RIDGE = ridge(512, [[22, 2.3], [11, 5.1], [4, 9.4]], 0.9);
const NEAR_RIDGE = ridge(530, [[16, 1.9], [9, 4.3], [3, 8.2]], 2.4);
const RIPPLES = Array.from({ length: 14 }, (_, i) => {
  const y = SHORE + 18 + i * 15;
  const x = 42 + ((i * 67) % 190);
  const len = 32 + ((i * 29) % 74);
  return 'M' + x + ' ' + y + 'h' + len;
}).join('');

export default function StillwaterTwilight() {
  return (
    <Widget className="relative overflow-hidden" style={{ background: '#090F1D' }} name="Stillwater Twilight">
      <Tokens
        colors={{
          skyTop: '#0B1326',
          skyMid: '#243454',
          horizon: '#C68B66',
          ink: '#F7F3EC',
        }}
        dynamic="wallpaper"
      />

      <SceneController
        mode="ripple"
        color="#E6B88A"
        duration={800}
        fps={30}
        batteryMode="auto"
        vars={{ dusk_mode: { default: 'calm', type: 'text' } }}
        flows={[
          { id: 'dusk_pulse', on: 'event:media_tap', do: 'set_scene_var:dusk_mode:listening' },
        ]}
      />

      {/* Full-bleed calm twilight gradient + subtle warm aurora mist */}
      <div
        className="absolute inset-0"
        style={{ background: 'linear-gradient(180deg, #091021 0%, #1C2B48 38%, #54465F 64%, #B57B62 72%, #090E1A 74%)' }}
      />
      <ShaderLayer
        kind="aurora"
        colors={['#091021', '#25395C', '#8C5B6E', '#C98967']}
        speed={0.3}
        intensity={0.42}
        scale={1.2}
      />

      {/* Sparse, delicate high-altitude stars (upper sky only) */}
      <div className="absolute left-0 top-0 w-[360px] h-[440px]">
        <ParticleLayer
          emitter="stars"
          count={44}
          sizeMin={0.8}
          sizeMax={1.9}
          shape="circle"
          colors={['#FFFFFF', '#FDE8C8', '#CBD5E1']}
          turb={0.1}
          gyro
          touch="repel"
          fade
          seed={1908}
        />
      </div>

      {/* Layered mountain silhouettes and dark mirror lake for calm icon legibility */}
      <svg className="absolute inset-0 size-full" viewBox={'0 0 ' + W + ' ' + H} name="Mountains">
        <path d={FAR_RIDGE} fill="rgba(18,26,45,0.72)" />
        <path d={NEAR_RIDGE} fill="#0B111E" />
      </svg>

      {/* Calm dark still-water lower zone (icon grid & dock breathing space) */}
      <div
        className="absolute left-0 w-[360px]"
        style={{
          top: SHORE + 'px',
          height: (H - SHORE) + 'px',
          background: 'linear-gradient(180deg, #101829 0%, #090E1A 45%, #060912 100%)',
        }}
      />
      <svg className="absolute inset-0 size-full" viewBox={'0 0 ' + W + ' ' + H} name="Water Ripples">
        <path d={RIPPLES} fill="none" stroke="rgba(230,184,138,0.14)" strokeWidth="0.9" strokeLinecap="round" />
      </svg>

      {/* Asymmetric left-aligned editorial clock in open upper sky */}
      <div className="absolute left-[30px] top-[86px] w-[260px] flex flex-col">
        <div
          className="font-mono text-[10px] font-semibold uppercase tracking-[0.22em]"
          style={{ color: 'rgba(247,243,236,0.68)' }}
        >
          {f('upper(df("EEE · MMM d")) + "  ·  " + wi(temp) + "°"')}
        </div>

        <div
          className="font-serif text-[108px] leading-[92px] tracking-[-0.04em] mt-2"
          style={{ color: '#F7F3EC', textShadow: '0 6px 28px rgba(6,10,20,0.45)' }}
          anim="event:media_tap:scale_in:5:dur=650:ease=spring(200,18)"
          touch="open_clock|haptic"
          name="Hours"
        >
          {f('df("HH")')}
        </div>
        <div
          className="font-serif text-[108px] leading-[92px] tracking-[-0.04em] -mt-2"
          style={{ color: 'rgba(247,243,236,0.92)', textShadow: '0 6px 28px rgba(6,10,20,0.45)' }}
          touch="open_clock|haptic"
          name="Minutes"
        >
          {f('df("mm")')}
        </div>

        {/* One quiet italic status line + whisper-thin wave spectrum */}
        <div
          className="font-serif italic text-[16px] mt-5"
          style={{ color: 'rgba(247,243,236,0.82)' }}
          touch="media:toggle|haptic"
          fit
        >
          {f('if(mi(state)="PLAYING", mi(title) + " — " + mi(artist), "Golden hour · " + ai(golden_pm))')}
        </div>
        <AudioVisualizer
          kind="wave"
          bars={24}
          gap={2}
          radius={2}
          className="w-[140px] h-[14px] mt-2.5"
          style={{ background: 'linear-gradient(90deg, rgba(230,184,138,0.75) 0%, rgba(247,243,236,0.22) 100%)' }}
        />
      </div>
    </Widget>
  );
}`,
  },
];

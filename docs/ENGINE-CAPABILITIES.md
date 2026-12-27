# Alloy Engine Capabilities — Showcase Examples

Three complete, copy-paste-ready JSX examples demonstrating the full breadth of the `vwgt-2` engine. Every example is verified to compile with **0 errors** through `compileJsxToHtml` → `compileHtmlToWidgetDoc` (see `src/engine/__tests__/doc-examples.test.ts`).

```
JSX/TSX ──(Sucrase + static h(), once in browser)──▶ HTML + utility CSS ──▶ vwgt-2 ──▶ Android Canvas
```

---

## Example 1: Interactive Responsive Dashboard Widget

A responsive home-screen widget that adapts its layout based on width, uses design tokens with Material You dynamic colors, scene-scoped persistent state, conditional action guards, and composes multiple built-in components.

**Demonstrates:** `<Tokens dynamic="material-you">`, `<State scope="scene">`, `whenAction`, `onTap={toggle(...)}`, `chain`, `emit`, numeric `when="w>=260"` container queries, `<ActivityRing>`, `<BatteryGauge>`, `<Chart kind="donut">`, `<GlassPanel>`, `<DigitalClock>`, `<ProgressBar>`, `stateVar()`.

```jsx
export default function Dashboard() {
  return (
    <Widget className="relative w-full h-full">
      <Tokens
        colors={{ accent: '#B8501A', surface: '#FCF9F2', ink: '#1D1814', muted: '#655A4E' }}
        spacing={{ sm: '8px', md: '14px' }}
        radii={{ card: '24px' }}
        dark={{ surface: '#14171D', ink: '#F8FAFC', muted: '#94A3B8' }}
        dynamic="material-you"
      />
      <State name="compactMode" default="false" type="switch" scope="scene" />
      <State name="alertLevel" default="none" type="text" scope="scene" />

      <GlassPanel blur={18} radius={24} tint="rgba(255,255,255,0.08)" className="absolute inset-0 flex flex-col p-4 gap-3">
        <div className="flex items-center justify-between" when="w>=260">
          <DigitalClock format="HH:mm" showDate size={32} color="var(--ink)" />
          <div
            onTap={chain(toggle('compactMode', 'scene'), emit('dashboard_tapped'))}
            style={{ padding: '8px', cursor: 'pointer' }}
          >
            <Icon name="settings" style={{ width: '20px', height: '20px', color: 'var(--muted)' }} />
          </div>
        </div>

        <div className="flex items-center gap-4" when="w>=260">
          <ActivityRing
            values={['$hc(pct)$', '$bi(level)$']}
            colors={['#F43F5E', '#10B981']}
            size={64}
            thickness={6}
            ringGap={4}
          />
          <BatteryGauge size={64} showLabel showTicks />
        </div>

        <div when="w>=260" style={{ flex: 1, minHeight: '60px' }}>
          <Chart
            source="weather.hourly_temp"
            kind="donut"
            colors={['#B8501A', '#F0A030', '#10B981']}
            labels={['Morning', 'Afternoon', 'Evening']}
            donutRatio={0.6}
            showLabels
            grid
          />
        </div>

        <div when="w<260" className="flex items-center justify-center flex-1">
          <span style={{ fontSize: '14px', color: 'var(--muted)' }}>
            {f('if(sv(compactMode)="true", "Compact", "Tap gear for details")')}
          </span>
        </div>

        <div
          onTap={whenAction('bi(level)<20', setState('alertLevel', 'low', 'scene'))}
          style={{ padding: '4px' }}
        >
          <ProgressBar value="$bi(level)$" fill="var(--accent)" thickness={4} />
        </div>
      </GlassPanel>
    </Widget>
  );
}
```

---

## Example 2: Cosmic Reactive Live Wallpaper

A full-screen live wallpaper with GPU shaders, native particles, audio-reactive animations, spring physics, and named event flows — all running at a configurable frame rate with battery-aware scaling.

**Demonstrates:** `<ShaderLayer kind="nebula">`, `<ParticleLayer emitter="stars" gyro touch="repel" audio>`, `<SceneController mode="ripple" fps={30} batteryMode="auto">`, `<DigitalClock>` with variable font axes (`fontAxes`) & multi-shadow, `<AudioVisualizer>`, spring (`ease=spring(240,16)`) + cubic-Bézier (`ease=cubic(...)`) + audio + event animations, `emit`/`mathState`/`chain` action helpers, `dynamic="wallpaper"` tokens.

```jsx
export default function CosmicWallpaper() {
  return (
    <Widget className="relative w-full h-full">
      <Tokens
        colors={{ nebula1: '#0B0118', nebula2: '#7C3AED', star: '#FFFFFF', accent: '#38BDF8' }}
        dynamic="wallpaper"
      />
      <State name="warpSpeed" default="1" type="number" scope="scene" />

      <SceneController
        mode="ripple"
        color="$sc(accent)$"
        duration={800}
        fps={30}
        batteryMode="auto"
        vars={{ warpSpeed: { default: 1, type: 'number' } }}
        flows={[
          { id: 'boost', on: 'event:warp_boost', do: 'math_scene_var:warpSpeed:+0.5' },
        ]}
      />

      <ShaderLayer
        kind="nebula"
        colors={['#0B0118', '#7C3AED', '#EC4899', '#38BDF8']}
        speed={0.8}
        intensity={0.7}
        scale={1.2}
      />

      <ParticleLayer
        emitter="stars"
        count={80}
        shape="star"
        colors={['#FFFFFF', '#FDE68A', '#38BDF8']}
        gyro={true}
        touch="repel"
        audio={true}
        fade={true}
        seed={2024}
        blend="add"
      />

      <div className="absolute inset-0 flex flex-col items-center justify-center gap-4">
        <DigitalClock
          format="HH:mm"
          showSeconds
          showDate
          size={48}
          color="#FFFFFF"
          fontAxes={'"wdth" 115, "wght" 300'}
          style={{ textShadow: '0 2px 8px rgba(56,189,248,0.6), 0 4px 16px rgba(124,58,237,0.4)' }}
          anim="event:warp_boost:scale_in:30:dur=600:ease=spring(240,16); audio:bass:scale_in:15"
        />

        <AudioVisualizer
          kind="radial"
          bars={32}
          gap={2}
          radius={4}
          style={{ width: '200px', height: '60px' }}
        />

        <div
          onTap={chain(
            emit('warp_boost'),
            mathState('warpSpeed', '+0.5', 'scene'),
          )}
          style={{
            padding: '12px 24px',
            borderRadius: '20px',
            background: 'rgba(56,189,248,0.2)',
            border: '1px solid rgba(56,189,248,0.4)',
            color: '#FFFFFF',
            fontSize: '14px',
            fontWeight: 600,
            cursor: 'pointer',
          }}
          anim="loop_return:complex:dur=3000:ease=cubic(0.2,0.8,0.2,1):kf=0(s=1,a=0.8)|50(s=1.05,a=1)|100(s=1,a=0.8)"
        >
          Warp Boost
        </div>
      </div>
    </Widget>
  );
}
```

**Wallpaper metadata** (add to `<head>` when using as a live wallpaper):

```html
<meta name="alloy-kind" content="wallpaper">
<meta name="alloy-size" content="360x780">
<meta name="alloy-screens" content="3">
<meta name="alloy-default-screen" content="2">
```

---

## Example 3: Data-Driven Filtered API & Solar Almanac Widget

A data-rich widget that declares an API connection, aggregates its data with bounded API functions, displays NOAA solar position telemetry, renders a radar chart, and shows a filterable/sortable grid list — all with dark-mode-aware design tokens.

**Demonstrates:** `<Api>` with `sample` data, `api_sum`/`api_avg`/`api_max` bounded aggregations, NOAA `$ai(sol_alt|sol_az|golden_pm|day_pct)$` solar formulas, `<Chart kind="radar">`, `<DynamicList filter=... sortBy=... cols={2}>`, `<WeatherForecast>`, `<WeatherIcon>`, dark mode token overrides, `f()` formula helper.

```jsx
export default function SolarAlmanac() {
  return (
    <Widget className="relative w-full h-full">
      <Tokens
        colors={{ accent: '#F59E0B', surface: '#FFFBEB', ink: '#1D1814', solar: '#F97316' }}
        spacing={{ sm: '8px', md: '12px' }}
        radii={{ card: '16px' }}
        dark={{ surface: '#1C1917', ink: '#FAFAF9' }}
      />

      <Api
        id="solcast"
        url="https://api.solcast.com.au/radiation/estimated_actuals"
        headers={['Authorization']}
        sample={{
          forecasts: [
            { period: '2026-01-15T08:00', pv_estimate: 0.12, cat: 'morning' },
            { period: '2026-01-15T10:00', pv_estimate: 0.45, cat: 'morning' },
            { period: '2026-01-15T12:00', pv_estimate: 0.89, cat: 'midday' },
            { period: '2026-01-15T14:00', pv_estimate: 0.72, cat: 'afternoon' },
            { period: '2026-01-15T16:00', pv_estimate: 0.34, cat: 'afternoon' },
            { period: '2026-01-15T18:00', pv_estimate: 0.08, cat: 'evening' },
          ],
        }}
      />

      <div className="flex flex-col p-4 gap-3 w-full h-full" style={{ background: 'var(--surface)' }}>
        <div className="flex items-center justify-between">
          <span style={{ fontSize: '18px', fontWeight: 700, color: 'var(--ink)' }}>Solar Almanac</span>
          <WeatherIcon size={32} color="var(--solar)" />
        </div>

        <div className="grid grid-cols-2 gap-2">
          <div className="flex flex-col p-2 rounded-lg" style={{ background: 'var(--surface)', border: '1px solid var(--line, #DDD2C0)' }}>
            <span style={{ fontSize: '10px', opacity: 0.6, textTransform: 'uppercase' }}>Sun Altitude</span>
            <span style={{ fontSize: '20px', fontWeight: 300, color: 'var(--solar)', fontVariantNumeric: 'tabular-nums' }}>{f('ai(sol_alt)')}°</span>
          </div>
          <div className="flex flex-col p-2 rounded-lg" style={{ background: 'var(--surface)', border: '1px solid var(--line, #DDD2C0)' }}>
            <span style={{ fontSize: '10px', opacity: 0.6, textTransform: 'uppercase' }}>Sun Azimuth</span>
            <span style={{ fontSize: '20px', fontWeight: 300, color: 'var(--solar)', fontVariantNumeric: 'tabular-nums' }}>{f('ai(sol_az)')}°</span>
          </div>
          <div className="flex flex-col p-2 rounded-lg" style={{ background: 'var(--surface)', border: '1px solid var(--line, #DDD2C0)' }}>
            <span style={{ fontSize: '10px', opacity: 0.6, textTransform: 'uppercase' }}>Golden PM</span>
            <span style={{ fontSize: '20px', fontWeight: 300, color: 'var(--ink)', fontVariantNumeric: 'tabular-nums' }}>{f('ai(golden_pm)')}</span>
          </div>
          <div className="flex flex-col p-2 rounded-lg" style={{ background: 'var(--surface)', border: '1px solid var(--line, #DDD2C0)' }}>
            <span style={{ fontSize: '10px', opacity: 0.6, textTransform: 'uppercase' }}>Day Elapsed</span>
            <span style={{ fontSize: '20px', fontWeight: 300, color: 'var(--ink)', fontVariantNumeric: 'tabular-nums' }}>{f('ai(day_pct)')}%</span>
          </div>
        </div>

        <div style={{ flex: 1, minHeight: '80px' }}>
          <Chart
            source="api.solcast.forecasts"
            kind="radar"
            colors={['#F59E0B']}
            labels={['8am', '10am', '12pm', '2pm', '4pm', '6pm']}
            grid
            showLabels
            min={0}
            max={1}
          />
        </div>

        <div className="flex items-center gap-4" style={{ fontSize: '12px', color: 'var(--ink)' }}>
          <span>Peak: {f('api_max("solcast", "forecasts", "pv_estimate")')}</span>
          <span>Avg: {f('api_avg("solcast", "forecasts", "pv_estimate")')}</span>
          <span>Total: {f('api_sum("solcast", "forecasts", "pv_estimate")')}</span>
        </div>

        <DynamicList
          from="api.solcast.forecasts"
          filter="item.pv_estimate > 0.2"
          sortBy="pv_estimate"
          sortDir="desc"
          cols={2}
          limit={4}
          gap={6}
          empty="No significant solar periods"
        >
          <div className="flex items-center justify-between p-2 rounded-lg" style={{ background: 'var(--surface)', border: '1px solid var(--line, #DDD2C0)' }}>
            <span style={{ fontSize: '12px', fontWeight: 600 }}>{'{{ item.period }}'}</span>
            <span style={{ fontSize: '13px', fontWeight: 700, color: 'var(--solar)' }}>{'{{ item.pv_estimate }}'}</span>
          </div>
        </DynamicList>

        <WeatherForecast mode="daily" limit={3} cols={3} gap={4} />
      </div>
    </Widget>
  );
}
```

---

## Verification

All three examples are verified in `src/engine/__tests__/doc-examples.test.ts`:

```sh
npx vitest run src/engine/__tests__/doc-examples.test.ts
# ✓ 3 tests passed — each compiles through compileJsxToHtml → compileHtmlToWidgetDoc with 0 errors
```

Full project verification:

```sh
npm run build && npm test
# 526 tests passed (25 files) + 83/83 golden parity vectors
```

---

## See Also

- [HTML-COMPONENT-FORMAT.md](HTML-COMPONENT-FORMAT.md) — complete `vhtml-2` → `vwgt-2` format specification with all wire keys, budgets, and platform fallbacks
- [JSX-AUTHORING.md](JSX-AUTHORING.md) — JSX authoring guide with all primitives, 26 composable components, action helpers, and design tokens

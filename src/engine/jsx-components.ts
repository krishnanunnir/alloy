/**
 * Alloy Composable Built-in JSX Components & Design Token System.
 *
 * Pure compile-time component factory — ZERO React, ZERO runtime JS on Android.
 * Every component compiles to plain Alloy HTML/CSS + data-* attributes via the
 * static h() factory, then to vwgt-2 native Skia layers.
 *
 * Usage: makeComponents(h, primitives) returns { Tokens, tok, AnalogClock, ... } 
 * which jsx-compiler.ts merges into the injected JSX scope.
 */

type H = (tag: any, props: Record<string, unknown> | null, ...children: any[]) => any;
type Props = Record<string, any>;

// Join className strings, filtering falsy values.
function cx(...parts: (string | undefined | null | false)[]): string {
  return parts.filter(Boolean).join(' ');
}

function posRel(className: unknown): string {
  const s = String(className || '');
  return /\b(absolute|fixed|sticky)\b/.test(s) ? '' : 'relative';
}

// Merge style objects (later wins) or append string styles.
function mergeStyle(base: Record<string, unknown> | string | undefined, extra: unknown): Record<string, unknown> | string | undefined {
  if (!base && !extra) return undefined;
  if (typeof extra === 'string') {
    const b = typeof base === 'string' ? base : Object.entries(base || {}).map(([k, v]) => `${k.replace(/[A-Z]/g, m => '-' + m.toLowerCase())}:${v}`).join(';');
    return b ? `${b};${extra}` : extra;
  }
  if (typeof base === 'string') return extra ? `${base};${Object.entries(extra as Record<string, unknown>).map(([k, v]) => `${k.replace(/[A-Z]/g, m => '-' + m.toLowerCase())}:${v}`).join(';')}` : base;
  return { ...(base || {}), ...((extra as Record<string, unknown>) || {}) };
}

// ---------------------------------------------------------------------------
// Design Token System
// ---------------------------------------------------------------------------

export interface TokenGroups {
  colors?: Record<string, string>;
  spacing?: Record<string, string>;
  radii?: Record<string, string>;
  typography?: Record<string, string>;
  motion?: Record<string, string>;
  [group: string]: Record<string, string> | undefined;
}

export interface TokensProps {
  colors?: Record<string, string>;
  spacing?: Record<string, string>;
  radii?: Record<string, string>;
  typography?: Record<string, string>;
  motion?: Record<string, string>
  dynamic?: 'material-you' | 'wallpaper';
  dark?: Record<string, string>;
  exposeGlobals?: boolean;
  [key: string]: unknown;
}

/**
 * Build the CSS text for a <Tokens> declaration.
 * Emits :root { --tok-<group>-<key>: value; --<key>: value; } for each token.
 * Dark overrides resolve via $if(si(dark)=1, "<dark>", "<light>")$ formulas.
 * Dynamic tokens (material-you / wallpaper) resolve via $sc(...)$ scene formulas.
 */
export function buildTokensCss(props: TokensProps): string {
  const lines: string[] = [];
  const groups: Record<string, Record<string, string> | undefined> = {
    colors: props.colors,
    spacing: props.spacing,
    radii: props.radii,
    typography: props.typography,
    motion: props.motion,
  };
  // Also accept any extra group via props (e.g. shadows={{...}})
  for (const [key, val] of Object.entries(props)) {
    if (['colors', 'spacing', 'radii', 'typography', 'motion', 'dynamic', 'dark', 'exposeGlobals', 'children', 'className', 'style'].includes(key)) continue;
    if (val && typeof val === 'object' && !Array.isArray(val)) {
      groups[key] = val as Record<string, string>;
    }
  }

  const dynamic = props.dynamic;
  const dark = props.dark || {};

  // Semantic key -> dynamic role mapping. ONLY these keys are mapped; unrelated tokens are never overwritten.
  const MATERIAL_YOU_ROLES: Record<string, string> = {
    accent: 'accent', primary: 'accent', secondary: 'wall_secondary', tertiary: 'wall_tertiary',
    surface: 'wall_primary', onSurface: 'accent', ink: 'accent',
  };
  const WALLPAPER_ROLES: Record<string, string> = {
    accent: 'wall_primary', primary: 'wall_primary', secondary: 'wall_secondary', tertiary: 'wall_tertiary',
    surface: 'wall_primary', onSurface: 'wall_secondary', ink: 'wall_tertiary',
  };

  for (const [group, entries] of Object.entries(groups)) {
    if (!entries) continue;
    for (const [name, rawValue] of Object.entries(entries)) {
      let value = String(rawValue);
      // Dynamic token resolution — ONLY semantic keys are mapped to $sc(...) roles.
      let dynamicInner: string | null = null;
      if (dynamic === 'material-you' && group === 'colors' && Object.hasOwn(MATERIAL_YOU_ROLES, name)) {
        dynamicInner = `sc(${MATERIAL_YOU_ROLES[name]}, "${rawValue}")`;
      } else if (dynamic === 'wallpaper' && group === 'colors' && Object.hasOwn(WALLPAPER_ROLES, name)) {
        dynamicInner = `sc(${WALLPAPER_ROLES[name]}, "${rawValue}")`;
      }
      // Dark mode override — never nest $...$ inside $if(...); emit clean $if(si(dark)=1, "...", sc(...))$ form.
      if (Object.hasOwn(dark, name) && dark[name] !== undefined) {
        if (dynamicInner) {
          value = `$if(si(dark)=1, "${dark[name]}", ${dynamicInner})$`;
        } else {
          value = `$if(si(dark)=1, "${dark[name]}", "${value}")$`;
        }
      } else if (dynamicInner) {
        value = `$${dynamicInner}$`;
      }
      const safeName = name.replace(/[^a-zA-Z0-9_-]/g, '-');
      lines.push(`  --tok-${group}-${safeName}: ${value};`);
      lines.push(`  --${safeName}: var(--tok-${group}-${safeName});`);
    }
  }
  if (!lines.length) return '';
  return `:root {\n${lines.join('\n')}\n}`;
}

/**
 * Resolve a token name to a CSS var() reference.
 * tok('accent') -> 'var(--accent)'
 * tok('accent', '#B8501A') -> 'var(--accent, #B8501A)'
 * tok('colors.accent') -> 'var(--tok-colors-accent)'
 */
export function tok(name: string, fallback?: string): string {
  const n = String(name || '').trim();
  if (!n) return fallback ? `var(--alloy-missing, ${fallback})` : 'var(--alloy-missing)';
  // Dot notation: tok('colors.accent') -> var(--tok-colors-accent)
  const varName = n.includes('.') ? `--tok-${n.replace(/\./g, '-')}` : `--${n}`;
  return fallback !== undefined ? `var(${varName}, ${fallback})` : `var(${varName})`;
}

// ---------------------------------------------------------------------------
// Component Factory
// ---------------------------------------------------------------------------

export function makeComponents(h: H, P: Record<string, any>) {
  // P contains the primitives from makePrimitives(h): Widget, Global, State, Api, Flow,
  // Clock, Timer, Each, Pager, Page, Chart, Heatmap, Qr, Shader, Progress, Icon,
  // Visualizer, Calendar, Shape, Scene, f, expr, toggle, setState, etc.

  const {
    Widget, Global, State, Api, Flow, Clock, Timer, Each, Pager, Page,
    Chart, Heatmap, Qr, Shader, Progress, Icon, Visualizer, Calendar, Shape, Scene,
    f, expr,
  } = P;

  // ---- Design Tokens ----

  const Tokens = (props: TokensProps) => {
    const css = buildTokensCss(props);
    const children: unknown[] = [];
    // Style block carries the :root CSS variables. jsx-compiler.ts extracts
    // <style data-alloy-tokens> blocks and moves them into the CSS output.
    if (css) {
      children.push(h('style', { 'data-alloy-tokens': 'true' }, css));
    }
    // exposeGlobals: also emit data-global bindings so users can tweak tokens in Studio UI.
    if (props.exposeGlobals) {
      const groups: Record<string, Record<string, string> | undefined> = {
        colors: props.colors, spacing: props.spacing, radii: props.radii,
        typography: props.typography, motion: props.motion,
      };
      for (const [group, entries] of Object.entries(groups)) {
        if (!entries) continue;
        for (const [name, value] of Object.entries(entries)) {
          const isColor = group === 'colors';
          children.push(h(Global, {
            name: `${group}_${name}`,
            type: isColor ? 'color' : 'text',
            label: `${group}.${name}`,
            value: String(value),
          }));
        }
      }
    }
    return children;
  };

  // ---- 1. AnalogClock ----
  const AnalogClock = (props: Props) => {
    const { className, style, size, color, accent, children, ...rest } = props;
    const s = size !== undefined ? (typeof size === 'number' ? `${size}px` : size) : undefined;
    return h(Clock, {
      kind: 'braun',
      ...rest,
      className: cx(posRel(className), className),
      style: mergeStyle({ width: s || '120px', height: s || '120px', color: color || undefined }, style),
      accent: accent,
    }, children);
  };

  // ---- 2. DigitalClock ----
  const DigitalClock = (props: Props) => {
    const {
      format = 'HH:mm', showSeconds = false, showDate = false, dateFormat = 'EEE, MMM d',
      tz, size = 32, color = '#14171D', className, style, children, ...rest
    } = props;
    const tzEsc = tz ? String(tz).replace(/"/g, '\\"') : '';
    const timeFormula = tz
      ? `$df("${format}", "${tzEsc}")$${showSeconds ? ':$df("ss")$' : ''}`
      : `$df("${format}${showSeconds ? ':ss' : ''}")$`;
    const dateFormula = tz ? `$df("${dateFormat}", "${tzEsc}")$` : `$df("${dateFormat}")$`;
    const s = typeof size === 'number' ? `${size}px` : size;
    return h('div', {
      ...rest,
      className: cx('flex flex-col items-center', className),
      style: mergeStyle({ color }, style),
    },
      h('span', { style: { fontSize: s, fontWeight: 300, fontVariantNumeric: 'tabular-nums', lineHeight: 1.1 } }, timeFormula),
      showDate ? h('span', { style: { fontSize: '0.4em', fontWeight: 600, opacity: 0.6, marginTop: '2px' } }, dateFormula) : null,
      children,
    );
  };

  // ---- 3. FlipClock ----
  const FlipClock = (props: Props) => {
    const {
      cardBg = '#1E293B', textColor = '#F8FAFC', dividerColor = '#0F172A',
      tz, radius = 12, size = 48, className, style, children, ...rest
    } = props;
    const s = typeof size === 'number' ? `${size}px` : size;
    const hourFormula = tz ? `$tc(split, tz(${tz}, 24h), ":", 0)$` : '$df("HH")$';
    const minFormula = tz ? `$tc(split, tz(${tz}, 24h), ":", 1)$` : '$df("mm")$';
    const cardStyle = {
      background: cardBg, color: textColor, borderRadius: `${radius}px`,
      fontSize: s, fontWeight: 700, fontVariantNumeric: 'tabular-nums',
      padding: '0.15em 0.3em', lineHeight: 1, position: 'relative' as const,
      borderBottom: `2px solid ${dividerColor}`,
    };
    return h('div', {
      ...rest,
      className: cx('flex items-center gap-1', className),
      style: mergeStyle({}, style),
    },
      h('div', { style: cardStyle }, hourFormula),
      h('div', { style: { ...cardStyle, padding: '0.15em 0.15em' }, className: 'flex flex-col items-center justify-center' },
        h('span', { style: { width: '4px', height: '4px', borderRadius: '50%', background: dividerColor, margin: '2px 0' } }),
        h('span', { style: { width: '4px', height: '4px', borderRadius: '50%', background: dividerColor, margin: '2px 0' } }),
      ),
      h('div', { style: cardStyle }, minFormula),
      children,
    );
  };

  // ---- 4. WorldClock ----
  const WorldClock = (props: Props) => {
    const {
      cities = [{ code: 'NYC', label: 'New York' }, { code: 'LON', label: 'London' }, { code: 'TYO', label: 'Tokyo' }],
      cols, gap = 8, className, style, renderCity, children, ...rest
    } = props;
    const items = Array.isArray(cities) ? cities : [];
    return h('div', {
      ...rest,
      className: cx(cols && Number.isFinite(Number(cols)) ? `grid grid-cols-${Math.min(6, Math.max(1, Math.trunc(Number(cols))))}` : 'flex flex-row', className),
      style: mergeStyle({ gap: typeof gap === 'number' ? `${gap}px` : gap }, style),
    },
      items.map((city: any, i: number) => {
        if (typeof renderCity === 'function') return renderCity(city, i);
        const code = String(city.code || city);
        const label = String(city.label || code);
        return h('div', { key: i, className: 'flex flex-col items-center' },
          h('span', { style: { fontSize: '10px', fontWeight: 600, opacity: 0.6, textTransform: 'uppercase' } }, label),
          h('span', { style: { fontSize: '16px', fontWeight: 300, fontVariantNumeric: 'tabular-nums' } }, `$tz(${code}, time)$`),
        );
      }),
      children,
    );
  };

  // ---- 5. WeatherIcon ----
  const WeatherIcon = (props: Props) => {
    const { size = 48, color = '#F59E0B', strokeWidth = 2, className, style, ...rest } = props;
    const s = typeof size === 'number' ? `${size}px` : size;
    return h(Icon, {
      name: '$wi(icon)$',
      strokeWidth,
      ...rest,
      className,
      style: mergeStyle({ width: s, height: s, color }, style),
    });
  };

  // ---- 6. WeatherForecast ----
  const WeatherForecast = (props: Props) => {
    const {
      mode = 'daily', limit = 5, cols, gap = 6, className, style, renderItem, children, ...rest
    } = props;
    const from = mode === 'hourly' ? 'weather.hourly' : 'weather.daily';
    return h(Each, {
      from,
      limit,
      cols,
      gap,
      ...rest,
      className,
      style,
    },
      typeof renderItem === 'function'
        ? renderItem()
        : h('div', { className: 'flex flex-col items-center gap-1 p-1' },
            h('span', { style: { fontSize: '10px', opacity: 0.6 } }, mode === 'hourly' ? '{{ item.hour }}' : '{{ item.day }}'),
            h(Icon, { name: mode === 'hourly' ? '{{ item.icon }}' : '{{ item.icon }}', style: { width: '24px', height: '24px' } }),
            h('span', { style: { fontSize: '13px', fontWeight: 600 } }, mode === 'hourly' ? '{{ item.temp }}°' : '{{ item.max }}° / {{ item.min }}°'),
          ),
      children,
    );
  };

  // ---- 7. Agenda ----
  const Agenda = (props: Props) => {
    const {
      limit = 3, scroll = false, empty = 'No upcoming events', gap = 4,
      className, style, renderItem, children, ...rest
    } = props;
    return h(Each, {
      from: 'calendar.events',
      limit,
      scroll,
      gap,
      empty,
      ...rest,
      className,
      style,
    },
      typeof renderItem === 'function'
        ? renderItem()
        : h('div', { className: 'flex items-center gap-2' },
            h('div', { style: { width: '3px', alignSelf: 'stretch', borderRadius: '2px', background: 'var(--accent, #2563EB)' } }),
            h('div', { className: 'flex flex-col' },
              h('span', { style: { fontSize: '13px', fontWeight: 600 } }, '{{ item.title }}'),
              h('span', { style: { fontSize: '11px', opacity: 0.6 } }, '{{ item.time }}'),
            ),
          ),
      children,
    );
  };

  // ---- 8. MediaPlayer ----
  const MediaPlayer = (props: Props) => {
    const {
      showProgress = true, showControls = true, accent = '#2563EB',
      className, style, children, ...rest
    } = props;
    return h('div', {
      ...rest,
      className: cx('flex items-center gap-3 p-3', className),
      style: mergeStyle({}, style),
    },
      h('img', {
        src: '$mi(cover)$',
        style: { width: '48px', height: '48px', borderRadius: '10px', objectFit: 'cover', background: 'var(--alloy-subtle, #EFE7D9)', flexShrink: 0 },
      }),
      h('div', { className: 'flex flex-col flex-1 min-w-0' },
        h('span', { className: 'truncate', style: { fontSize: '14px', fontWeight: 600 } }, '$mi(title)$'),
        h('span', { className: 'truncate', style: { fontSize: '12px', opacity: 0.6 } }, '$mi(artist)$'),
        showProgress ? h(Progress, {
          kind: 'linear',
          value: '$mi(percent)$',
          thickness: 3,
          fill: accent,
          style: { marginTop: '4px' },
        }) : null,
      ),
      showControls ? h('div', { className: 'flex items-center gap-2' },
        h('div', { touch: 'media:prev', style: { padding: '4px', cursor: 'pointer' } },
          h(Icon, { name: 'prev', style: { width: '20px', height: '20px' } })),
        h('div', { touch: 'media:toggle', style: { padding: '4px', cursor: 'pointer' } },
          h(Icon, { name: '$mi(icon)$', style: { width: '24px', height: '24px', color: accent } })),
        h('div', { touch: 'media:next', style: { padding: '4px', cursor: 'pointer' } },
          h(Icon, { name: 'next', style: { width: '20px', height: '20px' } })),
      ) : null,
      children,
    );
  };

  // ---- 9. AlbumArtwork ----
  const AlbumArtwork = (props: Props) => {
    const {
      size = 64, radius = 12, blur = 0, fallbackColor = '#EFE7D9',
      className, style, children, ...rest
    } = props;
    const s = typeof size === 'number' ? `${size}px` : size;
    return h('div', {
      ...rest,
      className: cx(posRel(className), 'overflow-hidden', className),
      style: mergeStyle({
        width: s, height: s, borderRadius: `${radius}px`,
        background: fallbackColor, flexShrink: 0,
      }, style),
    },
      h('img', {
        'data-src': '$mi(cover)$',
        style: {
          width: '100%', height: '100%', objectFit: 'cover',
          borderRadius: `${radius}px`,
          ...(blur > 0 ? { filter: `blur(${blur}px)` } : {}),
        },
      }),
      children,
    );
  };

  // ---- 10. AudioVisualizer ----
  const AudioVisualizer = (props: Props) => {
    const { kind = 'bars', bars = 20, gap = 3, radius = 3, className, style, ...rest } = props;
    return h(Visualizer, { kind, bars, gap, radius, ...rest, className, style });
  };

  // ---- 11. BatteryGauge ----
  const BatteryGauge = (props: Props) => {
    const {
      showLabel = true, showTicks = false, needleColor, fill, track, labelColor, size = 80,
      className, style, children, ...rest
    } = props;
    const s = typeof size === 'number' ? `${size}px` : size;
    return h('div', {
      ...rest,
      className: cx(posRel(className), 'flex items-center justify-center', className),
      style: mergeStyle({ width: s, height: s }, style),
    },
      h(Progress, {
        kind: 'gauge',
        value: '$bi(level)$',
        thickness: 6,
        ticks: showTicks,
        needleColor,
        fill,
        track,
        style: { width: '100%', height: '100%' },
      }),
      showLabel ? h('span', {
        style: { position: 'absolute', bottom: '12%', fontSize: '12px', fontWeight: 700, fontVariantNumeric: 'tabular-nums', color: labelColor },
      }, '$bi(level)$%') : null,
      children,
    );
  };

  // ---- 12. ActivityRing ----
  const ActivityRing = (props: Props) => {
    const {
      values = ['$hc(pct)$'], colors = ['#F43F5E'], maxValues, ringGap = 4, thickness = 8,
      track, size = 80, className, style, children, ...rest
    } = props;
    const s = typeof size === 'number' ? `${size}px` : size;
    return h('div', {
      ...rest,
      className: cx(posRel(className), 'flex items-center justify-center', className),
      style: mergeStyle({ width: s, height: s }, style),
    },
      h(Progress, {
        kind: 'activity_rings',
        values: Array.isArray(values) ? values : [values],
        colors: Array.isArray(colors) ? colors : [colors],
        maxValues,
        ringGap,
        thickness,
        track,
        style: { width: '100%', height: '100%' },
      }),
      children,
    );
  };

  // ---- 13. Countdown ----
  const Countdown = (props: Props) => {
    const {
      date, id, label, format = 'HH:mm:ss', size = 24, color,
      className, style, children, ...rest
    } = props;
    const s = typeof size === 'number' ? `${size}px` : size;
    if (date) {
      // Target ISO date countdown
      return h('div', {
        ...rest,
        className: cx('flex flex-col items-center', className),
        style: mergeStyle({ color }, style),
      },
        label ? h('span', { style: { fontSize: '0.5em', opacity: 0.6, fontWeight: 600, textTransform: 'uppercase' } }, label) : null,
        h('span', { style: { fontSize: s, fontWeight: 300, fontVariantNumeric: 'tabular-nums' } }, `$countdown("${date}")$`),
        children,
      );
    }
    // Live timer countdown
    return h('div', {
      ...rest,
      className: cx('flex flex-col items-center', className),
      style: mergeStyle({ color }, style),
    },
      label ? h('span', { style: { fontSize: '0.5em', opacity: 0.6, fontWeight: 600, textTransform: 'uppercase' } }, label) : null,
      h(Timer, { id: id || 'countdown', format: String(format).includes('%s') ? format : '%s', style: { fontSize: s, fontWeight: 300, fontVariantNumeric: 'tabular-nums' } }),
      children,
    );
  };

  // ---- 14. Stopwatch ----
  const Stopwatch = (props: Props) => {
    const {
      id = 'stopwatch', size = 32, color, showReset = true,
      className, style, children, ...rest
    } = props;
    const s = typeof size === 'number' ? `${size}px` : size;
    return h('div', {
      ...rest,
      className: cx('flex items-center gap-2', className),
      style: mergeStyle({ color }, style),
    },
      h('div', { touch: `timer_toggle:${id}`, style: { cursor: 'pointer' } },
        h(Timer, { id, style: { fontSize: s, fontWeight: 300, fontVariantNumeric: 'tabular-nums' } }),
      ),
      showReset ? h('div', {
        touch: `timer_reset:${id}`,
        style: { cursor: 'pointer', padding: '4px', opacity: 0.6 },
      }, h(Icon, { name: 'refresh', style: { width: '16px', height: '16px' } })) : null,
      children,
    );
  };

  // ---- 15. ProgressBar ----
  const ProgressBar = (props: Props) => {
    const {
      value = '$bi(level)$', fill = '#2563EB', track = '#DCE3F0', thickness = 6,
      className, style, children, ...rest
    } = props;
    return h('div', {
      ...rest,
      className: cx(posRel(className), className),
      style: mergeStyle({}, style),
    },
      h(Progress, { kind: 'linear', value, fill, track, thickness, style: { width: '100%', height: `${Math.max(2, Number(thickness) || 6)}px` } }),
      children,
    );
  };

  // ---- 16. CircularProgress ----
  const CircularProgress = (props: Props) => {
    const {
      value = '$bi(level)$', size = 64, thickness = 6, fill = '#2563EB', track = '#DCE3F0',
      className, style, children, ...rest
    } = props;
    const s = typeof size === 'number' ? `${size}px` : size;
    return h('div', {
      ...rest,
      className: cx(posRel(className), 'flex items-center justify-center', className),
      style: mergeStyle({ width: s, height: s }, style),
    },
      h(Progress, { kind: 'ring', value, thickness, fill, track, style: { width: '100%', height: '100%' } }),
      children ? h('div', { style: { position: 'absolute', inset: 0, display: 'flex', alignItems: 'center', justifyContent: 'center' } }, children) : null,
    );
  };

  // ---- 17. Carousel ----
  const Carousel = (props: Props) => {
    const {
      interval = 4000, transition = 'fade', showIndicators = true, indicatorColor = '#2563EB',
      className, style, children, ...rest
    } = props;
    const pages = (Array.isArray(children) ? children.flat() : [children]).filter((c) => c !== null && c !== undefined && typeof c !== 'boolean');
    return h('div', {
      ...rest,
      className: cx(posRel(className), className),
      style: mergeStyle({}, style),
    },
      h(Pager, { interval, transition, style: { width: '100%', height: '100%' } }, ...pages),
      showIndicators && pages.length > 1 ? h('div', {
        className: 'flex items-center justify-center gap-1',
        style: { position: 'absolute', bottom: '8px', left: 0, right: 0 },
      }, pages.map((_: unknown, i: number) =>
        h('div', {
          key: i,
          style: {
            width: '6px', height: '6px', borderRadius: '50%',
            background: indicatorColor, opacity: 0.4,
          },
        }),
      )) : null,
    );
  };

  // ---- 18. DynamicList ----
  const DynamicList = (props: Props) => {
    const {
      from, filter, sortBy, sortDir, cols, scroll, empty, limit = 6, gap = 6,
      className, style, children, ...rest
    } = props;
    return h(Each, {
      from, filter, sortBy, sortDir, cols, scroll, empty, limit, gap,
      ...rest,
      className,
      style,
    }, children);
  };

  // ---- 19. GlassPanel ----
  const GlassPanel = (props: Props) => {
    const {
      blur = 14, tint = 'rgba(255,255,255,0.08)', borderColor = 'rgba(255,255,255,0.18)',
      radius = 20, texture, className, style, children, ...rest
    } = props;
    return h('div', {
      ...rest,
      blurBehind: blur,
      texture,
      className: cx(posRel(className), 'overflow-hidden', className),
      style: mergeStyle({
        background: tint,
        border: `1px solid ${borderColor}`,
        borderRadius: typeof radius === 'number' ? `${radius}px` : String(radius),
      }, style),
    }, children);
  };

  // ---- 20. Particles & ParticleLayer ----
  const PARTICLE_TOUCH_MODES = new Set(['none', 'attract', 'repel', 'burst']);
  const ParticleLayer = (props: Props) => {
    const {
      emitter = 'snow', count = 48, speed = '1', gx = 0, gy = 0, spread = 360,
      sizeMin = 2, sizeMax = 6, shape = 'circle', colors, turb = 0.4,
      gyro = true, touchReact, touch, audio = false, bounce = false, fade = true,
      seed = 1337, blend = 'normal',
      className, style, children, ...rest
    } = props;
    const isTouchMode = typeof touch === 'string' && PARTICLE_TOUCH_MODES.has(touch.toLowerCase());
    const resolvedTouchReact = touchReact != null ? String(touchReact) : (isTouchMode ? String(touch) : 'repel');
    const attrs: Record<string, unknown> = {
      ...rest,
      'data-particles': String(emitter),
      'data-count': String(count),
      'data-speed': String(speed),
      'data-gx': String(gx),
      'data-gy': String(gy),
      'data-spread': String(spread),
      'data-size-min': String(sizeMin),
      'data-size-max': String(sizeMax),
      'data-shape': String(shape),
      'data-turbulence': String(turb),
      'data-gyro': String(gyro),
      'data-touch-react': resolvedTouchReact,
      'data-audio-react': String(audio),
      'data-bounce': String(bounce),
      'data-fade': String(fade),
      'data-seed': String(seed),
      'data-blend': String(blend),
      className: cx('absolute inset-0', className),
      style: mergeStyle({ pointerEvents: 'none' }, style),
    };
    if (touch != null && !isTouchMode) attrs.touch = touch;
    if (colors) attrs['data-colors'] = Array.isArray(colors) ? colors.join(',') : String(colors);
    return h('div', attrs, children);
  };

  const Particles = ParticleLayer;

  // ---- 21. ShaderLayer ----
  const ShaderLayer = (props: Props) => {
    const {
      kind = 'aurora', colors, speed, intensity, scale,
      className, style, children, ...rest
    } = props;
    return h('div', {
      ...rest,
      className: cx('absolute inset-0', className),
      style: mergeStyle({}, style),
    },
      h(Shader, { kind, colors, speed, intensity, scale, style: { position: 'absolute', inset: 0, width: '100%', height: '100%' } }),
      children,
    );
  };

  // ---- 22. SceneController ----
  const SceneController = (props: Props) => {
    const {
      mode = 'ripple', color, duration, fps, batteryMode, vars, flows,
      className, style, children, ...rest
    } = props;
    const childrenArr: unknown[] = [];
    // Scene vars as <State scope="scene">
    if (vars && typeof vars === 'object') {
      for (const [name, def] of Object.entries(vars)) {
        const isObj = def !== null && typeof def === 'object';
        childrenArr.push(h(State, {
          name,
          default: isObj ? (def as any).default : def,
          type: isObj ? (def as any).type || 'text' : 'text',
          scope: 'scene',
        }));
      }
    }
    // Flows
    if (Array.isArray(flows)) {
      for (const flow of flows) {
        childrenArr.push(h(Flow, flow));
      }
    }
    // Scene hook
    childrenArr.push(h(Scene, { mode, color, duration, fps, batteryMode }));
    // User children
    if (children) childrenArr.push(children);
    return childrenArr;
  };

  return {
    // Design tokens
    Tokens,
    tok,
    // 26 composable built-in components
    AnalogClock,
    DigitalClock,
    FlipClock,
    WorldClock,
    WeatherIcon,
    WeatherForecast,
    Agenda,
    MediaPlayer,
    AlbumArtwork,
    AudioVisualizer,
    BatteryGauge,
    ActivityRing,
    Countdown,
    Stopwatch,
    ProgressBar,
    CircularProgress,
    Carousel,
    DynamicList,
    GlassPanel,
    Particles,
    ParticleLayer,
    ShaderLayer,
    SceneController,
  };
}

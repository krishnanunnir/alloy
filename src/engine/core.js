// Alloy pure framework-free engine core (extracted from web/studio.html)
// Zero React dependencies — shared by Studio, Home, Gallery, CLI, and Node parity tests.

// ---- Component Presets ----
// Only the blank starter is HTML; the built-in widgets are JSX (src/engine/jsx-presets.ts).
const PRESETS = [
  {
    id: 'blank', name: 'Blank', w: 336, h: 168,
    css: ':root {\n  --accent: #2563EB;\n}',
    html: `<div style="width:100%;height:100%;padding:16px;border-radius:26px;background:#FFFFFF;border:1px solid #DCE2EC;display:flex;flex-direction:column;justify-content:center;align-items:center;gap:4px;">
  <div style="font-size:36px;font-weight:300;color:#14171D;">$df("HH:mm")$</div>
  <div style="font-size:12px;font-weight:600;color:#626B7A;">$df("EEE, MMM d")$</div>
</div>`
  }
];

// ---- State ----
let widgetW = PRESETS[0].w || 336, widgetH = PRESETS[0].h || 320;
let widgetHtml = PRESETS[0].html, widgetCss = PRESETS[0].css;
let activePresetId = PRESETS[0].id;
let customPresets = [];
let codeTab = 'html';
let zoom = 1.35, playMode = true, renderedBoxes = [];
let doc = {
  format: 'vwgt', v: 2, id: 'vw_glass', name: PRESETS[0].name, category: 'Custom',
  w: PRESETS[0].w || 336, h: PRESETS[0].h || 320, scaleMode: 'fit',
  bg: { fill: { mode: 'solid', color: '#FFFFFF' }, radius: 26, stroke: { w: 1, color: '#DCE2EC' }, pad: 0 },
  // Empty: compile keeps existing global values, so demo values here would override a widget's own.
  globals: [],
  root: { id: 'root', type: 'overlap', name: 'Root', t: { anchor: 'c', w: 'match', h: 'match' }, children: [] },
  rootTouch: { type: 'open_editor' }
};

const sim = {
  battery: 84, charging: false, tempC: 29, batteryChargeEtaMin: 35, batteryDischargeEtaMin: 0, batteryCycles: 142, batteryHealth: 'Good', ramPct: 48, storagePct: 62,
  weatherTemp: 24, weatherCond: 'Clear sky', weatherFeels: 25, humidity: 54, windKmh: 11, uv: 5,
  weatherPressureHpa: 1013, weatherWindDirDeg: 225, weatherPrecipMm: 0,
  // Device telemetry (mirrors FormulaContext on Android)
  dndActive: false, dndMode: 'Off', cpuCores: 8, audioOutput: 'Speaker',
  displayWidthPx: 1080, displayHeightPx: 2340, displayDpi: 420, displayRefreshHz: 60,
  // Shared scene variables & named events ($sv(...)$ / $sc(event...)$)
  sceneVars: {}, lastEvent: '', lastEventPayload: '', lastEventMs: 0,
  aqi: 42, aqiLabel: 'Good', city: 'Bengaluru', country: 'India',
  mediaTitle: 'Midnight City', mediaArtist: 'M83', mediaAlbum: 'Hurry Up', mediaState: 'PLAYING', mediaPosMs: 154000, mediaDurMs: 243000,
  notifCount: 3, notifTitle: 'Alex · Design review', notifApp: 'Messages',
  calTitle: 'Design Sync', calStart: '16:00', calLoc: 'Studio B', calCount: 4,
  wifiSsid: 'Home-5G', cellType: '5G', wifiSignal: 92, wifiLevel: 4, wifiRssi: -54, cellLevel: 3, torch: false,
  dataUsage: { mobileTodayBytes: 245000000, mobileMonthBytes: 4200000000, wifiTodayBytes: 1100000000, wifiMonthBytes: 42800000000, source: 'usage' },
  ambientSensors: { lux: 340, pressureHpa: 1001.3 },
  tasker: { status: 'At Desk', mode: 'Work', lights: 'On' },
  counters: { habit: 3 }, counterWeeks: { habit: [3, 0, 2, 3, 2, 3, 2] }, timers: { focus: '24:15' }, timerState: {},
  palette: { vibrant: '#2563EB', muted: '#64748B', dominant: '#1E293B', dark: '#0F172A', light: '#EFF6FF' },
  // KLWP Live Wallpaper simulator state
  isWallpaper: false, screenCount: 3, scrollX: 0.5, gyroX: 0, gyroY: 0, unlockProgress: 1,
  // Shared cross-surface Scene Bus preview state ($sc(...)$)
  scene: {
    tapAgeSec: 0.4, tapX: 0.5, tapY: 0.28, tapWidgetId: 12, audioLevel: 0.62,
    wallPrimaryHex: '#3B82F6', wallSecondaryHex: '#6366F1', wallTertiaryHex: '#0F172A',
    accentHex: '#3B82F6', wallpaperActive: true
  },
  // Connected Bluetooth accessories, Digital Wellbeing Screen Time, and Health telemetry
  bluetoothDevices: [
    { name: 'Pixel Buds Pro', batteryPct: 85, deviceType: 'earbuds', connected: true },
    { name: 'Galaxy Watch', batteryPct: 62, deviceType: 'watch', connected: true }
  ],
  screenTime: {
    totalMinutes: 134, pickups: 28,
    topApps: [
      { pkg: 'com.android.chrome', label: 'Chrome', minutesToday: 48, pct: 36 },
      { pkg: 'com.whatsapp', label: 'Messages', minutesToday: 31, pct: 23 },
      { pkg: 'com.spotify.music', label: 'Spotify', minutesToday: 22, pct: 16 }
    ]
  },
  health: { stepsToday: 7420, stepGoal: 10000, heartRateBpm: 68, sleepMinutes: 445, activeCalories: 296, stepsWeek: [5400, 7800, 6200, 9100, 8400, 10200, 7420] },
  forecast: [
    { day: 'Thu', max: 27, min: 18, cond: 'Sunny', rain: 10 },
    { day: 'Fri', max: 26, min: 17, cond: 'Partly Cloudy', rain: 20 },
    { day: 'Sat', max: 24, min: 17, cond: 'Light Rain', rain: 65 },
    { day: 'Sun', max: 25, min: 18, cond: 'Clear', rain: 15 }
  ],
  // 24 hours from the current hour, like Android's NetworkDataStore hourly slice.
  hourly: [21, 22, 24, 26, 27, 26, 24, 22, 21, 20, 19, 19, 18, 18, 17, 17, 17, 18, 19, 20, 21, 22, 23, 23].map((temp, i) => {
    const rain = [5, 10, 15, 45, 65, 30, 15, 10][i % 8];
    return { temp, rain, cond: rain >= 40 ? 'Rain' : rain >= 25 ? 'Partly cloudy' : 'Clear' };
  }),
  chartSeries: {
    'battery.history': [98, 95, 92, 90, 88, 86, 85, 84],
    'weather.hourly_temp': [21, 22, 24, 26, 27, 26, 24, 22],
    'weather.hourly_rain': [5, 10, 15, 45, 65, 30, 15, 10],
    'weather.daily_max': [24, 26, 25, 23, 27, 26, 25],
    'ram.history': [42, 46, 51, 49, 53, 47, 48, 48],
    'health.steps_week': [5400, 7800, 6200, 9100, 8400, 10200, 7420]
  }
};


// ---- No-Code 3rd-Party API Connector Presets & State ----
const API_TEMPLATES = [
  {
    id: 'github', name: 'GitHub Repo', badge: 'Live CORS',
    method: 'GET', url: 'https://api.github.com/repos/krishnanunnir/vulcan-launcher',
    sample: { full_name: 'krishnanunnir/vulcan-launcher', stargazers_count: 1248, forks_count: 94, open_issues_count: 7, language: 'Kotlin' }
  },
  {
    id: 'crypto', name: 'CoinGecko Crypto', badge: 'Live CORS',
    method: 'GET', url: 'https://api.coingecko.com/api/v3/simple/price?ids=bitcoin,ethereum&vs_currencies=usd&include_24hr_change=true',
    sample: { bitcoin: { usd: 95120, usd_24h_change: 2.4 }, ethereum: { usd: 3420, usd_24h_change: 1.8 } }
  },
  {
    id: 'hn', name: 'Hacker News', badge: 'Live CORS',
    method: 'GET', url: 'https://hacker-news.firebaseio.com/v0/item/8863.json',
    sample: { title: 'My YC app: Dropbox', score: 111, by: 'dhouston', descendants: 71 }
  },
  {
    id: 'home_assistant', name: 'Home Assistant', badge: 'Local LAN',
    method: 'POST', url: 'http://homeassistant.local:8123/api/services/light/toggle',
    sample: { entity_id: 'light.living_room', state: 'on', attributes: { friendly_name: 'Living Room', brightness_pct: 80, temperature: 22.5 } }
  },
  {
    id: 'webhook', name: 'Custom REST API', badge: 'Any API',
    method: 'GET', url: 'https://api.example.com/v1/status',
    sample: { status: 'Healthy', uptime: '99.98%', active_users: 412, latency_ms: 42 }
  }
];

let apiConns = [
  { id: 'github', name: 'GitHub Repo', method: 'GET', url: 'https://api.github.com/repos/krishnanunnir/vulcan-launcher', headers: [{ k: 'Accept', v: 'application/vnd.github+json' }], body: '', allowLocalLan: false, data: { full_name: 'krishnanunnir/vulcan-launcher', stargazers_count: 1248, forks_count: 94, open_issues_count: 7, language: 'Kotlin' }, status: 'sample', updatedAt: Date.now() },
  { id: 'hn', name: 'Hacker News Feed', method: 'GET', url: 'https://hn.algolia.com/api/v1/search?tags=front_page&hitsPerPage=5', headers: [], body: '', allowLocalLan: false, data: { items: [{ title: 'Show HN: Alloy vwgt-2 native Android IR', points: 1420, domain: 'vulcanlauncher.dev' }, { title: 'Designing zero-WebView Skia renderers', points: 618, domain: 'skia.org' }, { title: 'Why offline-first Android launchers win', points: 392, domain: 'github.com' }] }, status: 'sample', updatedAt: Date.now() },
  { id: 'crypto', name: 'CoinGecko Crypto', method: 'GET', url: 'https://api.coingecko.com/api/v3/simple/price?ids=bitcoin,ethereum&vs_currencies=usd&include_24hr_change=true', headers: [], body: '', allowLocalLan: false, data: { bitcoin: { usd: 95120, usd_24h_change: 2.4 }, ethereum: { usd: 3420, usd_24h_change: 1.8 } }, status: 'sample', updatedAt: Date.now() },
  { id: 'home_assistant', name: 'Home Assistant', method: 'POST', url: 'http://homeassistant.local:8123/api/services/light/toggle', headers: [{ k: 'Authorization', v: '' }], body: '{"entity_id":"light.living_room"}', allowLocalLan: true, data: { entity_id: 'light.living_room', state: 'on', attributes: { friendly_name: 'Living Room', brightness_pct: 80, temperature: 22.5 } }, status: 'sample', updatedAt: Date.now() }
];
let selectedApiId = 'github';
let apiFieldSearch = '';
let roundTripWidgetId = null;

function getEffectiveLinkPrefix() {
  if (typeof location !== 'undefined' && /^https?:$/i.test(location.protocol)) {
    return new URL('./', location.href).href + '#w=';
  }
  return LINK_PREFIX;
}

function lookupJsonNode(obj, pathStr) {
  if (obj == null || !pathStr) return obj;
  const parts = String(pathStr).trim().replace(/^\$\./, '').replace(/\[(\d+)\]/g, '.$1').split('.').filter(Boolean);
  let cur = obj;
  for (const p of parts) {
    if (cur == null || typeof cur !== 'object') return undefined;
    if (p === '__proto__' || p === 'constructor' || p === 'prototype') return undefined;
    if (!Object.prototype.hasOwnProperty.call(cur, p)) return undefined;
    cur = cur[p];
  }
  return cur;
}

function lookupJsonPath(obj, pathStr) {
  const cur = lookupJsonNode(obj, pathStr);
  if (cur == null) return '';
  if (typeof cur === 'number' && !Number.isInteger(cur)) return Number(cur.toFixed(2)).toString();
  return typeof cur === 'object' ? JSON.stringify(cur) : String(cur);
}

// Walks primitives first (cap 200) and ranks non-URL top-level values ahead of deep/URL fields so GitHub stars/forks always appear first!
function flattenJsonFields(obj, maxFields = 200) {
  const primary = [], secondary = [];
  function record(path, value, isArray, depth) {
    if (primary.length + secondary.length >= maxFields) return;
    const sVal = String(value ?? '');
    const isUrl = /^https?:\/\//i.test(sVal);
    const entry = { path, value: sVal.slice(0, 64), isArray };
    if (depth <= 2 && !isUrl) primary.push(entry); else secondary.push(entry);
  }
  function walk(node, prefix, depth) {
    if (node == null || depth > 5 || primary.length + secondary.length >= maxFields) return;
    if (Array.isArray(node)) {
      record(prefix || '', `[${node.length} items]`, true, depth + 1);
      if (node.length > 0 && typeof node[0] === 'object') walk(node[0], prefix ? `${prefix}.0` : '0', depth + 1);
      return;
    }
    if (typeof node === 'object') {
      const prims = [], nested = [];
      for (const [k, v] of Object.entries(node)) {
        if (v == null) continue;
        if (typeof v === 'object') nested.push([k, v]); else prims.push([k, v]);
      }
      for (const [k, v] of prims) {
        const p = prefix ? `${prefix}.${k}` : k;
        const formatted = typeof v === 'number' && !Number.isInteger(v) ? Number(v.toFixed(2)).toString() : String(v);
        record(p, formatted, false, depth + 1);
      }
      for (const [k, v] of nested) {
        walk(v, prefix ? `${prefix}.${k}` : k, depth + 1);
      }
    }
  }
  walk(obj, '', 0);
  return [...primary, ...secondary].slice(0, maxFields);
}

function newId(prefix) { return prefix + '_' + Math.random().toString(36).slice(2, 7); }


// ---- Full KWGT-Parity Formula Engine ----
const WORDS_0_19 = ['zero','one','two','three','four','five','six','seven','eight','nine','ten','eleven','twelve','thirteen','fourteen','fifteen','sixteen','seventeen','nineteen'];
WORDS_0_19[18] = 'eighteen'; WORDS_0_19[19] = 'nineteen';
const WORDS_TENS = ['','','twenty','thirty','forty','fifty','sixty','seventy','eighty','ninety'];
function numToWords(n) {
  n = Math.round(Number(n) || 0);
  if (n < 20) return WORDS_0_19[Math.max(0, n)];
  if (n < 100) return WORDS_TENS[Math.floor(n/10)] + (n%10 ? ' ' + WORDS_0_19[n%10] : '');
  return String(n);
}
function ordinal(n) {
  n = Math.round(Number(n) || 0);
  const s = ['th','st','nd','rd'], v = n % 100;
  return n + (s[(v - 20) % 10] || s[v] || s[0]);
}
function applyDateOffset(d, offset) {
  if (!offset) return d;
  const out = new Date(d.getTime());
  for (const m of String(offset).matchAll(/([ar])(\d+)([yMdhms])/g)) {
    const sign = m[1] === 'a' ? 1 : -1, amt = parseInt(m[2], 10) * sign, unit = m[3];
    if (unit === 'y') out.setFullYear(out.getFullYear() + amt);
    else if (unit === 'M') out.setMonth(out.getMonth() + amt);
    else if (unit === 'd') out.setDate(out.getDate() + amt);
    else if (unit === 'h') out.setHours(out.getHours() + amt);
    else if (unit === 'm') out.setMinutes(out.getMinutes() + amt);
    else if (unit === 's') out.setSeconds(out.getSeconds() + amt);
  }
  return out;
}
function simNow() {
  const d = new Date();
  if (typeof sim.timeMinutes === 'number' && Number.isFinite(sim.timeMinutes)) {
    const mins = ((Math.round(sim.timeMinutes) % 1440) + 1440) % 1440;
    d.setHours(Math.floor(mins / 60), mins % 60, 0, 0);
  }
  return d;
}
const TZ_IANA_PRESETS = {
  BLR: 'Asia/Kolkata', TYO: 'Asia/Tokyo', LON: 'Europe/London', NYC: 'America/New_York',
  SF: 'America/Los_Angeles', BER: 'Europe/Berlin', DXB: 'Asia/Dubai', SIN: 'Asia/Singapore',
  SYD: 'Australia/Sydney', PAR: 'Europe/Paris', TOR: 'America/Toronto', SEL: 'Asia/Seoul', UTC: 'UTC'
};
function resolveTzIana(raw) {
  const s = String(raw || '').trim();
  if (!s) return '';
  const preset = TZ_IANA_PRESETS[s.toUpperCase()];
  if (preset) return preset;
  return /^[A-Za-z_]+(?:\/[A-Za-z0-9_+\-]+)+$/.test(s) || /^UTC$/i.test(s) ? s : '';
}
function dateInZone(d, iana) {
  if (!iana || typeof Intl === 'undefined' || !Intl.DateTimeFormat) return null;
  try {
    const parts = new Intl.DateTimeFormat('en-US', { timeZone: iana, year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', second: '2-digit', hourCycle: 'h23' }).formatToParts(d);
    const p = (t) => parseInt(parts.find(x => x.type === t)?.value || '0', 10);
    return new Date(p('year'), p('month') - 1, p('day'), p('hour') % 24, p('minute'), p('second'), d.getMilliseconds());
  } catch { return null; }
}
function formatDateWith(d, fmt, epochMs) {
  const f = String(fmt || 'HH:mm');
  const h24 = d.getHours(), h12 = (h24 % 12) || 12, m = d.getMinutes(), s = d.getSeconds(), day = d.getDate(), mo = d.getMonth() + 1;
  if (f === 'S') return Math.floor((epochMs != null ? epochMs : d.getTime()) / 1000);
  if (f === 'o') return new Date(d.getFullYear(), d.getMonth() + 1, 0).getDate();
  if (f === 'f') return ((d.getDay() + 6) % 7) + 1;
  if (f === 'e') {
    const start = new Date(d.getFullYear(), 0, 1);
    return Math.ceil(((d - start) / 86400000 + start.getDay() + 1) / 7);
  }
  if (f === 'H') return h24;
  if (f === 'h') return h12;
  if (f === 'm') return m;
  if (f === 's') return s;
  if (f === 'd') return day;
  if (f === 'M') return mo;
  if (f === 'yyyy') return d.getFullYear();
  const days = ['Sunday','Monday','Tuesday','Wednesday','Thursday','Friday','Saturday'];
  const sDays = ['Sun','Mon','Tue','Wed','Thu','Fri','Sat'];
  const months = ['January','February','March','April','May','June','July','August','September','October','November','December'];
  const sMonths = ['Jan','Feb','Mar','Apr','May','Jun','Jul','Aug','Sep','Oct','Nov','Dec'];
  return f.replace(/'([^']*)'|EEEE|EEE|E|MMMM|MMM|MM|M|yyyy|yy|dd|d|HH|H|hh|h|mm|m|ss|s|a/g, (tok, lit) => {
    if (lit !== undefined) return lit;
    switch (tok) {
      case 'EEEE': return days[d.getDay()];
      case 'EEE': case 'E': return sDays[d.getDay()];
      case 'MMMM': return months[d.getMonth()];
      case 'MMM': return sMonths[d.getMonth()];
      case 'MM': return String(mo).padStart(2, '0');
      case 'M': return String(mo);
      case 'yyyy': return String(d.getFullYear());
      case 'yy': return String(d.getFullYear()).slice(-2);
      case 'dd': return String(day).padStart(2, '0');
      case 'd': return String(day);
      case 'HH': return String(h24).padStart(2, '0');
      case 'H': return String(h24);
      case 'hh': return String(h12).padStart(2, '0');
      case 'h': return String(h12);
      case 'mm': return String(m).padStart(2, '0');
      case 'm': return String(m);
      case 'ss': return String(s).padStart(2, '0');
      case 's': return String(s);
      case 'a': return h24 >= 12 ? 'PM' : 'AM';
      default: return tok;
    }
  });
}
function evalDate(fmt, offset) {
  const now = simNow();
  const offStr = String(offset || '').trim();
  if (offStr) {
    if (/^[ar]\d+[yMdhms]/.test(offStr)) return formatDateWith(applyDateOffset(now, offStr), fmt);
    const iana = resolveTzIana(offStr);
    if (iana) {
      const zoned = dateInZone(now, iana);
      if (zoned) return formatDateWith(zoned, fmt, now.getTime());
    }
    return formatDateWith(applyDateOffset(now, offStr), fmt);
  }
  return formatDateWith(now, fmt);
}
function hexToRgbaParts(hex) {
  const s = String(hex || '#2563EB').trim();
  const rm = s.match(/^rgba?\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)(?:\s*,\s*([0-9.]+))?\s*\)$/i);
  if (rm) return [+rm[1], +rm[2], +rm[3], rm[4] != null ? Math.round(Math.max(0, Math.min(1, +rm[4])) * 255) : 255];
  const h = s.replace('#', '');
  if (h.length === 3) return [parseInt(h[0]+h[0],16)||0, parseInt(h[1]+h[1],16)||0, parseInt(h[2]+h[2],16)||0, 255];
  if (h.length === 8) {
    // Android wire format is strictly #AARRGGBB!
    return [parseInt(h.slice(2,4),16)||0, parseInt(h.slice(4,6),16)||0, parseInt(h.slice(6,8),16)||0, parseInt(h.slice(0,2),16)||0];
  }
  const full = h.slice(-6).padStart(6, '0');
  const n = parseInt(full, 16) || 0;
  return [(n >> 16) & 255, (n >> 8) & 255, n & 255, 255];
}
function toCssColor(raw, fallback = '#121417') {
  const s = String(raw || '').trim();
  if (!s) return fallback;
  if (/^rgba?\(/i.test(s)) return s;
  if (s.startsWith('#')) {
    const [r, g, b, a] = hexToRgbaParts(s);
    if (a >= 255) return `rgb(${r},${g},${b})`;
    return `rgba(${r},${g},${b},${(a / 255).toFixed(3)})`;
  }
  return s;
}
function toCssColorAlpha(raw, alpha01) {
  const [r, g, b] = hexToRgbaParts(raw || '#2563EB');
  return `rgba(${r},${g},${b},${Math.max(0, Math.min(1, alpha01)).toFixed(3)})`;
}
function hexToRgb(hex) { const [r, g, b] = hexToRgbaParts(hex); return [r, g, b]; }
function rgbToHex(r, g, b, a) {
  const clamp = v => Math.max(0, Math.min(255, Math.round(v))).toString(16).padStart(2,'0').toUpperCase();
  const prefix = a != null && a < 255 ? clamp(a) : '';
  return '#' + prefix + clamp(r) + clamp(g) + clamp(b);
}
function evalColorEdit(hex, op, arg, arg2) {
  const [r, g, b] = hexToRgb(hex);
  const f = (parseFloat(arg) || 0) / 100;
  const o = String(op || '').toLowerCase();
  if (o === 'invert') return rgbToHex(255 - r, 255 - g, 255 - b);
  if (o === 'comp') return rgbToHex(255 - r, 255 - g, 255 - b);
  if (o === 'contrast') return (0.299*r + 0.587*g + 0.114*b) > 140 ? '#121417' : '#FFFFFF';
  if (o === 'alpha') return rgbToHex(r, g, b, Math.round(Math.max(0, Math.min(100, parseFloat(arg) || 50)) * 2.55));
  if (o === 'lum') return f >= 0 ? rgbToHex(r + (255-r)*f, g + (255-g)*f, b + (255-b)*f) : rgbToHex(r*(1+f), g*(1+f), b*(1+f));
  if (o === 'sat') { const avg = (r+g+b)/3; return rgbToHex(avg + (r-avg)*(1+f), avg + (g-avg)*(1+f), avg + (b-avg)*(1+f)); }
  if (o === 'mix') {
    const [r1,g1,b1,a1] = hexToRgbaParts(hex);
    const [r2,g2,b2,a2] = hexToRgbaParts(arg);
    const pctRaw = arg2 != null && String(arg2).trim() !== '' ? parseFloat(arg2) : 50;
    const t = Math.max(0, Math.min(100, Number.isFinite(pctRaw) ? pctRaw : 50)) / 100;
    const lerp = (x, y) => Math.round(x + (y - x) * t);
    return rgbToHex(lerp(r1,r2), lerp(g1,g2), lerp(b1,b2), lerp(a1,a2));
  }
  return hex;
}

// RGB <-> HSL helpers for ce(lighten|darken|shift_hue|hsl_h|hsl_s|hsl_l)
function rgbToHsl(r, g, b) {
  r /= 255; g /= 255; b /= 255;
  const max = Math.max(r, g, b), min = Math.min(r, g, b);
  const d = max - min;
  let h = 0, s = 0;
  const l = (max + min) / 2;
  if (d > 1e-5) {
    s = d / (1 - Math.abs(2 * l - 1));
    if (max === r) h = 60 * (((g - b) / d) % 6);
    else if (max === g) h = 60 * ((b - r) / d + 2);
    else h = 60 * ((r - g) / d + 4);
  }
  if (h < 0) h += 360;
  return [h, s, l];
}
function hslToRgb(h, s, l) {
  h = ((h % 360) + 360) % 360;
  s = Math.max(0, Math.min(1, s));
  l = Math.max(0, Math.min(1, l));
  const c = (1 - Math.abs(2 * l - 1)) * s;
  const x = c * (1 - Math.abs(((h / 60) % 2) - 1));
  const m = l - c / 2;
  let r1 = 0, g1 = 0, b1 = 0;
  if (h < 60) { r1 = c; g1 = x; }
  else if (h < 120) { r1 = x; g1 = c; }
  else if (h < 180) { g1 = c; b1 = x; }
  else if (h < 240) { g1 = x; b1 = c; }
  else if (h < 300) { r1 = x; b1 = c; }
  else { r1 = c; b1 = x; }
  return [Math.round((r1 + m) * 255), Math.round((g1 + m) * 255), Math.round((b1 + m) * 255)];
}

// ---- Zero-Eval Pure-JS Recursive-Descent KWGT Lexer / Parser / AST Evaluator ----
function kwgtFormatNum(n) {
  if (!Number.isFinite(n)) return '0';
  if (Math.abs(n - Math.round(n)) < 1e-6) return String(Math.round(n));
  return String(Number(n.toFixed(2)));
}
function kwgtToNum(v) {
  if (typeof v === 'number') return Number.isFinite(v) ? v : 0;
  const n = Number(String(v ?? '').trim());
  return Number.isFinite(n) ? n : 0;
}
function kwgtToBool(v) {
  if (typeof v === 'number') return v !== 0 && Number.isFinite(v);
  const s = String(v ?? '').trim().toLowerCase();
  return !(s === '' || s === '0' || s === '0.0' || s === 'false' || s === 'no' || s === 'off' || s === 'never');
}
function kwgtLex(src) {
  const toks = [];
  let i = 0;
  const n = src.length;
  while (i < n) {
    const ch = src[i];
    if (/\s/.test(ch)) { i++; continue; }
    if (ch === '"' || ch === "'") {
      const q = ch; i++; let buf = '';
      while (i < n && src[i] !== q) {
        if (src[i] === '\\' && i + 1 < n) {
          const esc = src[i+1];
          buf += esc === 'n' ? '\n' : esc === 't' ? '\t' : esc;
          i += 2;
        }
        else buf += src[i++];
      }
      if (i < n && src[i] === q) i++;
      toks.push({ t: 'STR', v: buf }); continue;
    }
    if (ch === '#') {
      let j = i + 1;
      while (j < n && /[0-9a-fA-F]/.test(src[j])) j++;
      if (j > i + 1) { toks.push({ t: 'STR', v: src.slice(i, j) }); i = j; continue; }
    }
    const two = src.slice(i, i + 2);
    if (['==','!=','<=','>=','&&','||'].includes(two)) { toks.push({ t: 'OP', v: two }); i += 2; continue; }
    if ('+-*/%^=<>!&|(),'.includes(ch)) {
      toks.push({ t: (ch === '(' || ch === ')' || ch === ',') ? ch : 'OP', v: ch });
      i++; continue;
    }
    if (/[0-9]/.test(ch) || (ch === '.' && i + 1 < n && /[0-9]/.test(src[i+1]))) {
      let j = i;
      while (j < n && /[0-9.]/.test(src[j])) j++;
      // Handle identifiers starting with digit like 12h or time patterns like 08:00
      if (j < n && /[a-zA-Z_:]/.test(src[j])) {
        while (j < n && /[a-zA-Z0-9_.:/]/.test(src[j])) j++;
        toks.push({ t: 'ID', v: src.slice(i, j) });
      } else {
        toks.push({ t: 'NUM', v: parseFloat(src.slice(i, j)) || 0 });
      }
      i = j; continue;
    }
    if (/[a-zA-Z_:/]/.test(ch)) {
      let j = i;
      while (j < n && /[a-zA-Z0-9_.:/]/.test(src[j])) j++;
      toks.push({ t: 'ID', v: src.slice(i, j) });
      i = j; continue;
    }
    i++;
  }
  toks.push({ t: 'EOF', v: '' });
  return toks;
}
function kwgtParse(src) {
  const toks = kwgtLex(src);
  let p = 0;
  const peek = () => toks[p] || { t: 'EOF', v: '' };
  const next = () => toks[p++] || { t: 'EOF', v: '' };
  function parseOr() {
    let left = parseAnd();
    while (peek().t === 'OP' && (peek().v === '|' || peek().v === '||')) { next(); left = { k: 'bin', op: '|', l: left, r: parseAnd() }; }
    return left;
  }
  function parseAnd() {
    let left = parseEq();
    while (peek().t === 'OP' && (peek().v === '&' || peek().v === '&&')) { next(); left = { k: 'bin', op: '&', l: left, r: parseEq() }; }
    return left;
  }
  function parseEq() {
    let left = parseCmp();
    while (peek().t === 'OP' && (peek().v === '=' || peek().v === '==' || peek().v === '!=')) {
      const op = next().v === '!=' ? '!=' : '=';
      left = { k: 'bin', op, l: left, r: parseCmp() };
    }
    return left;
  }
  function parseCmp() {
    let left = parseAdd();
    while (peek().t === 'OP' && ['<','<=','>','>='].includes(peek().v)) { const op = next().v; left = { k: 'bin', op, l: left, r: parseAdd() }; }
    return left;
  }
  function parseAdd() {
    let left = parseMul();
    while (peek().t === 'OP' && (peek().v === '+' || peek().v === '-')) { const op = next().v; left = { k: 'bin', op, l: left, r: parseMul() }; }
    return left;
  }
  function parseMul() {
    let left = parsePow();
    while (peek().t === 'OP' && ['*','/','%'].includes(peek().v)) { const op = next().v; left = { k: 'bin', op, l: left, r: parsePow() }; }
    return left;
  }
  function parsePow() {
    const left = parseUnary();
    if (peek().t === 'OP' && peek().v === '^') { next(); return { k: 'bin', op: '^', l: left, r: parsePow() }; }
    return left;
  }
  function parseUnary() {
    if (peek().t === 'OP' && (peek().v === '-' || peek().v === '!' || peek().v === '+')) {
      const op = next().v; return { k: 'un', op, x: parseUnary() };
    }
    return parsePrimary();
  }
  function parsePrimary() {
    const tk = peek();
    if (tk.t === 'NUM') { next(); return { k: 'num', v: tk.v }; }
    if (tk.t === 'STR') { next(); return { k: 'str', v: tk.v }; }
    if (tk.t === '(') { next(); const e = parseOr(); if (peek().t === ')') next(); return e; }
    if (tk.t === 'ID') {
      next();
      if (peek().t === '(') {
        next();
        const args = [];
        if (peek().t !== ')') {
          args.push(parseOr());
          while (peek().t === ',') { next(); args.push(parseOr()); }
        }
        if (peek().t === ')') next();
        return { k: 'call', name: tk.v.toLowerCase(), args };
      }
      return { k: 'id', v: tk.v };
    }
    return { k: 'str', v: '' };
  }
  return parseOr();
}

// ---- NOAA Solar Position Math (mirrors Android Astronomy.kt) ----
const SYNODIC_MONTH = 29.53058867;
function noaaSolarEventLocalHour(dayOfYear, latDeg, lonDeg, tzOffsetHours, zenithDeg, rising) {
  const lngHour = lonDeg / 15.0;
  const t = dayOfYear + ((rising ? 6.0 : 18.0) - lngHour) / 24.0;
  const m = (0.9856 * t) - 3.289;
  let l = m + (1.916 * Math.sin(m * Math.PI / 180)) + (0.020 * Math.sin(2 * m * Math.PI / 180)) + 282.634;
  l = ((l % 360) + 360) % 360;
  let ra = Math.atan2(0.91764 * Math.sin(l * Math.PI / 180), Math.cos(l * Math.PI / 180)) * 180 / Math.PI;
  ra = ((ra % 360) + 360) % 360;
  const lQuad = Math.floor(l / 90) * 90;
  const raQuad = Math.floor(ra / 90) * 90;
  ra = (ra + (lQuad - raQuad)) / 15.0;
  const sinDec = 0.39782 * Math.sin(l * Math.PI / 180);
  const cosDec = Math.cos(Math.asin(Math.max(-1, Math.min(1, sinDec))));
  const cosLat = Math.cos(latDeg * Math.PI / 180);
  const denom = cosDec * cosLat;
  const cosH = (Math.cos(zenithDeg * Math.PI / 180) - (sinDec * Math.sin(latDeg * Math.PI / 180))) / (Math.abs(denom) < 1e-6 ? 1e-6 : denom);
  if (cosH > 1 || cosH < -1) return null;
  const hDeg = rising ? 360 - Math.acos(cosH) * 180 / Math.PI : Math.acos(cosH) * 180 / Math.PI;
  const h = hDeg / 15.0;
  const localMean = h + ra - (0.06571 * t) - 6.622;
  const ut = ((localMean - lngHour) % 24 + 24) % 24;
  return ((ut + tzOffsetHours) % 24 + 24) % 24;
}
function noaaSolarPosition(nowMs, latDeg, lonDeg) {
  // Returns { altDeg, azDeg } using NOAA solar position equations
  const d = new Date(nowMs);
  const start = Date.UTC(d.getUTCFullYear(), 0, 0);
  const dayOfYear = Math.floor((nowMs - start) / 86400000);
  const utcHours = d.getUTCHours() + d.getUTCMinutes() / 60 + d.getUTCSeconds() / 3600;
  const lngHour = lonDeg / 15.0;
  const t = dayOfYear + (utcHours - lngHour) / 24.0;
  const m = (0.9856 * t) - 3.289;
  let l = m + (1.916 * Math.sin(m * Math.PI / 180)) + (0.020 * Math.sin(2 * m * Math.PI / 180)) + 282.634;
  l = ((l % 360) + 360) % 360;
  let ra = Math.atan2(0.91764 * Math.sin(l * Math.PI / 180), Math.cos(l * Math.PI / 180)) * 180 / Math.PI;
  ra = ((ra % 360) + 360) % 360;
  const lQuad = Math.floor(l / 90) * 90;
  const raQuad = Math.floor(ra / 90) * 90;
  ra = (ra + (lQuad - raQuad)) / 15.0;
  const sinDec = 0.39782 * Math.sin(l * Math.PI / 180);
  const dec = Math.asin(Math.max(-1, Math.min(1, sinDec)));
  const localMean = utcHours + ra - (0.06571 * t) - 6.622 + lngHour;
  const hAngle = ((localMean * 15) % 360 + 360) % 360;
  const hRad = (hAngle > 180 ? hAngle - 360 : hAngle) * Math.PI / 180;
  const latRad = latDeg * Math.PI / 180;
  const altRad = Math.asin(Math.sin(latRad) * Math.sin(dec) + Math.cos(latRad) * Math.cos(dec) * Math.cos(hRad));
  const altDeg = altRad * 180 / Math.PI;
  const azRad = Math.atan2(
    Math.sin(hRad),
    Math.cos(hRad) * Math.sin(latRad) - Math.tan(dec) * Math.cos(latRad)
  );
  let azDeg = (azRad * 180 / Math.PI + 180) % 360;
  return { altDeg, azDeg };
}
function noaaSolarNoonLocalHour(nowMs, lonDeg, tzOffsetHours) {
  const jd = (nowMs / 86400000) + 2440587.5;
  const t = (jd - 2451545.0) / 36525.0;
  const l0 = ((280.46646 + t * (36000.76983 + t * 0.0003032)) % 360 + 360) % 360;
  const mRad = (357.52911 + t * (35999.05029 - 0.0001537 * t)) * Math.PI / 180;
  const e = 0.016708634 - t * (0.000042037 + 0.0000001267 * t);
  const omega = 125.04 - 1934.136 * t;
  const eps0 = 23.0 + (26.0 + ((21.448 - t * (46.815 + t * (0.00059 - t * 0.001813)))) / 60.0) / 60.0;
  const epsRad = (eps0 + 0.00256 * Math.cos(omega * Math.PI / 180)) * Math.PI / 180;
  const y = Math.pow(Math.tan(epsRad / 2), 2);
  const l0Rad = l0 * Math.PI / 180;
  const eqTime = 4 * (180 / Math.PI) * (
    y * Math.sin(2 * l0Rad) - 2 * e * Math.sin(mRad) +
    4 * e * y * Math.sin(mRad) * Math.cos(2 * l0Rad) -
    0.5 * y * y * Math.sin(4 * l0Rad) - 1.25 * e * e * Math.sin(2 * mRad)
  );
  const solarNoonMin = 720.0 - 4.0 * lonDeg - eqTime + tzOffsetHours * 60.0;
  return ((solarNoonMin / 60.0) % 24 + 24) % 24;
}
function formatHourMin(hr) {
  if (hr == null || !Number.isFinite(hr)) return '--';
  const totalMin = ((Math.round(hr * 60) % 1440) + 1440) % 1440;
  const h = Math.floor(totalMin / 60), m = totalMin % 60;
  return `${String(h).padStart(2, '0')}:${String(m).padStart(2, '0')}`;
}
function moonPhaseInfo(nowMs) {
  const daysSinceRef = (nowMs / 86400000) - 10962.7597;
  const phaseFrac = ((daysSinceRef % SYNODIC_MONTH) + SYNODIC_MONTH) % SYNODIC_MONTH / SYNODIC_MONTH;
  const ageDays = phaseFrac * SYNODIC_MONTH;
  const illumPct = Math.round((1 - Math.cos(phaseFrac * 2 * Math.PI)) * 0.5 * 100);
  return { phaseFrac, ageDays, illumPct };
}

function isRedosProneRegex(pattern) {
  const pat = String(pattern || '');
  let i = 0;
  const parseAlt = () => {
    const branches = [parseSeq()];
    while (pat[i] === '|') { i++; branches.push(parseSeq()); }
    return { type: 'alt', branches };
  };
  const parseSeq = () => {
    const items = [];
    while (i < pat.length && pat[i] !== ')' && pat[i] !== '|') items.push(parseAtom());
    return { type: 'seq', items };
  };
  const parseAtom = () => {
    let atom;
    const c = pat[i];
    if (c === '(') {
      i++;
      let kind = 'group';
      if (pat[i] === '?') {
        if (pat[i + 1] === ':') i += 2;
        else if (pat[i + 1] === '=' || pat[i + 1] === '!') { i += 2; kind = 'look'; }
        else if (pat[i + 1] === '<' && (pat[i + 2] === '=' || pat[i + 2] === '!')) { i += 3; kind = 'look'; }
        else if (pat[i + 1] === '<') { const close = pat.indexOf('>', i + 2); i = close >= 0 ? close + 1 : i + 2; }
        else i += 1;
      }
      const body = parseAlt();
      if (pat[i] === ')') i++;
      atom = { type: kind, body };
    } else if (c === '[') {
      i++;
      let cls = '';
      if (pat[i] === '^') { cls += '^'; i++; }
      if (pat[i] === ']') { cls += ']'; i++; }
      while (i < pat.length && pat[i] !== ']') {
        if (pat[i] === '\\' && i + 1 < pat.length) { cls += pat[i] + pat[i + 1]; i += 2; }
        else { cls += pat[i]; i++; }
      }
      if (pat[i] === ']') i++;
      atom = { type: 'class', text: '[' + cls + ']' };
    } else if (c === '\\') {
      atom = { type: 'escape', text: pat.slice(i, i + 2) };
      i += Math.min(2, pat.length - i);
    } else if (c === '.') {
      i++;
      atom = { type: 'wild', text: '.' };
    } else if (c === '^' || c === '$') {
      i++;
      atom = { type: 'anchor', text: c };
    } else {
      i++;
      atom = { type: 'char', text: c };
    }
    let quant = null;
    if (i < pat.length) {
      const q = pat[i];
      if (q === '*' || q === '+' || q === '?') { quant = q; i++; }
      else if (q === '{') {
        const m = pat.slice(i).match(/^\{(\d+)(?:,(\d*))?\}/);
        if (m) { quant = m[0]; i += m[0].length; }
      }
      if (quant && pat[i] === '?') i++;
    }
    if (quant) atom.quant = quant;
    return atom;
  };
  const ast = parseAlt();
  const quantInfo = (q) => {
    if (!q) return { min: 1, max: 1, variable: false };
    if (q === '*') return { min: 0, max: Infinity, variable: true };
    if (q === '+') return { min: 1, max: Infinity, variable: true };
    if (q === '?') return { min: 0, max: 1, variable: true };
    const m = String(q).match(/^\{(\d+)(?:,(\d*))?\}$/);
    if (!m) return { min: 1, max: 1, variable: false };
    const min = parseInt(m[1], 10);
    const max = m[2] === undefined ? min : (m[2] === '' ? Infinity : parseInt(m[2], 10));
    return { min, max, variable: min !== max };
  };
  const hasQuantWhere = (node, pred) => {
    if (!node) return false;
    if (node.type === 'seq') return node.items.some(it => (it.quant && pred(it.quant)) || hasQuantWhere(it.body, pred));
    if (node.type === 'alt') return node.branches.some(b => hasQuantWhere(b, pred));
    return !!((node.quant && pred(node.quant)) || hasQuantWhere(node.body, pred));
  };
  const branchSig = (node) => {
    if (node.type === 'seq') return node.items.filter(a => a.type !== 'anchor').map(a => a.text);
    if (node.type === 'alt') return branchSig(node.branches[0]);
    return [node.text || ''];
  };
  const atomsOverlap = (a, b) => a === b || a === '.' || b === '.';
  const ambiguousAlt = (node) => {
    if (!node) return false;
    if (node.type === 'alt') {
      if (node.branches.length > 1) {
        const sigs = node.branches.map(branchSig);
        for (let x = 0; x < sigs.length; x++) {
          for (let y = x + 1; y < sigs.length; y++) {
            const a = sigs[x], b = sigs[y];
            const n = Math.min(a.length, b.length);
            if (n === 0) continue;
            let same = true;
            for (let k = 0; k < n; k++) if (!atomsOverlap(a[k], b[k])) { same = false; break; }
            if (same) return true;
          }
        }
      }
      return node.branches.some(b => ambiguousAlt(b));
    }
    if (node.type === 'seq') return node.items.some(it => ambiguousAlt(it.body));
    return ambiguousAlt(node.body);
  };
  const walk = (node) => {
    if (!node) return false;
    if (node.type === 'seq') {
      for (let idx = 0; idx < node.items.length; idx++) {
        const it = node.items[idx];
        if (it.quant) {
          const qo = quantInfo(it.quant);
          if (qo.max >= 2) {
            const innerUnbounded = hasQuantWhere(it.body, q => quantInfo(q).max === Infinity);
            const innerVariable = hasQuantWhere(it.body, q => quantInfo(q).variable);
            if (innerUnbounded || (qo.max === Infinity && innerVariable) || (qo.max >= 4 && innerVariable)) return true;
            if (ambiguousAlt(it.body)) return true;
          }
        }
        if (it.quant && idx + 1 < node.items.length) {
          const nx = node.items[idx + 1];
          if (nx.quant && (it.type === 'wild' || it.type === 'class') && (nx.type === 'wild' || nx.type === 'class')) {
            if (it.type === 'wild' && nx.type === 'wild') return true;
            if (it.type === 'class' && nx.type === 'class' && it.text === nx.text) return true;
          }
        }
        if (walk(it.body)) return true;
      }
      return false;
    }
    if (node.type === 'alt') return node.branches.some(walk);
    return walk(node.body);
  };
  return walk(ast);
}

function evalFormulaExpr(expr, extraGlobals, localVars, depth = 0, budget = null) {
  if (depth > 16) return '';
  const gMap = {};
  if (Array.isArray(doc?.globals)) { for (const g of doc.globals) if (g && g.name) gMap[g.name] = g.value; }
  if (Array.isArray(extraGlobals)) { for (const g of extraGlobals) if (g && g.name) gMap[g.name] = g.value; }
  const lvMap = localVars || {};
  const flBudget = budget || { steps: 0 };

  function evalNode(node, d) {
    if (!node || d > 24) return '';
    if (node.k === 'num') return node.v;
    if (node.k === 'str') return node.v;
    if (node.k === 'id') {
      const low = node.v.toLowerCase();
      if (low === 'true') return 1;
      if (low === 'false') return 0;
      if (Object.prototype.hasOwnProperty.call(lvMap, node.v)) return lvMap[node.v];
      return node.v;
    }
    if (node.k === 'un') {
      const v = evalNode(node.x, d + 1);
      if (node.op === '-') return -kwgtToNum(v);
      if (node.op === '!') return kwgtToBool(v) ? 0 : 1;
      return kwgtToNum(v);
    }
    if (node.k === 'bin') {
      if (node.op === '|') return kwgtToBool(evalNode(node.l, d+1)) || kwgtToBool(evalNode(node.r, d+1)) ? 1 : 0;
      if (node.op === '&') return kwgtToBool(evalNode(node.l, d+1)) && kwgtToBool(evalNode(node.r, d+1)) ? 1 : 0;
      const lv = evalNode(node.l, d+1), rv = evalNode(node.r, d+1);
      if (node.op === '+') {
        if (typeof lv === 'string' || typeof rv === 'string') {
          const ln = Number(lv), rn = Number(rv);
          if (String(lv).trim() !== '' && String(rv).trim() !== '' && Number.isFinite(ln) && Number.isFinite(rn)) return ln + rn;
          return String(lv) + String(rv);
        }
        return lv + rv;
      }
      if (node.op === '-') return kwgtToNum(lv) - kwgtToNum(rv);
      if (node.op === '*') return kwgtToNum(lv) * kwgtToNum(rv);
      if (node.op === '/') { const den = kwgtToNum(rv); return den === 0 ? 0 : kwgtToNum(lv) / den; }
      if (node.op === '%') { const den = kwgtToNum(rv); return den === 0 ? 0 : kwgtToNum(lv) % den; }
      if (node.op === '^') return Math.pow(kwgtToNum(lv), kwgtToNum(rv));
      if (node.op === '=' || node.op === '!=') {
        const bothNum = typeof lv === 'number' && typeof rv === 'number';
        const eq = bothNum ? Math.abs(lv - rv) < 1e-6 : String(lv).toLowerCase() === String(rv).toLowerCase();
        return (node.op === '=' ? eq : !eq) ? 1 : 0;
      }
      const ln = kwgtToNum(lv), rn = kwgtToNum(rv);
      if (node.op === '<') return ln < rn ? 1 : 0;
      if (node.op === '<=') return ln <= rn ? 1 : 0;
      if (node.op === '>') return ln > rn ? 1 : 0;
      if (node.op === '>=') return ln >= rn ? 1 : 0;
    }
    if (node.k === 'call') {
      const fn = node.name;
      // Lazy evaluation for if() and fl()
      if (fn === 'if') {
        const args = node.args;
        for (let i = 0; i + 1 < args.length; i += 2) {
          if (kwgtToBool(evalNode(args[i], d + 1))) return evalNode(args[i + 1], d + 1);
        }
        return args.length % 2 === 1 ? evalNode(args[args.length - 1], d + 1) : '';
      }
      if (fn === 'fl') {
        if (node.args.length < 4) return '';
        const init = kwgtToNum(evalNode(node.args[0], d + 1));
        const stop = kwgtToNum(evalNode(node.args[1], d + 1));
        const incRaw = String(evalNode(node.args[2], d + 1)).trim();
        const bodyRaw = String(evalNode(node.args[3], d + 1));
        const sep = node.args.length >= 5 ? String(evalNode(node.args[4], d + 1)) : '';
        const incNum = Number(incRaw);
        const isNumericStep = incRaw !== '' && Number.isFinite(incNum) && incNum !== 0;
        const incAst = isNumericStep ? null : kwgtParse(incRaw);
        const bodyAst = kwgtParse(bodyRaw);
        const ascending = stop >= init;
        const prevI = lvMap.i;
        const parts = [];
        let cur = init, iter = 0, outLen = 0;
        try {
          while (iter < 64 && flBudget.steps < 512 && (ascending ? cur <= stop : cur >= stop)) {
            flBudget.steps++;
            lvMap.i = cur;
            const outV = evalNode(bodyAst, d + 2);
            const piece = typeof outV === 'number' ? kwgtFormatNum(outV) : String(outV);
            parts.push(piece);
            outLen += piece.length + (parts.length > 1 ? sep.length : 0);
            if (outLen >= 4096) break;
            const nextVal = isNumericStep ? cur + (ascending ? Math.abs(incNum) : -Math.abs(incNum)) : kwgtToNum(evalNode(incAst, d + 2));
            if (nextVal === cur) break;
            cur = nextVal; iter++;
          }
        } finally {
          if (prevI !== undefined) lvMap.i = prevI; else delete lvMap.i;
        }
        return parts.join(sep).slice(0, 4096);
      }
      const a = node.args.map(arg => evalNode(arg, d + 1));
      const str = (idx, def = '') => idx < a.length && a[idx] != null ? (typeof a[idx] === 'number' ? kwgtFormatNum(a[idx]) : String(a[idx])) : def;
      const num = (idx, def = 0) => idx < a.length ? kwgtToNum(a[idx]) : def;
      switch (fn) {
        case 'gv': {
          const key = str(0);
          let raw;
          if (Object.prototype.hasOwnProperty.call(gMap, key)) raw = gMap[key];
          else {
            const lower = key.toLowerCase();
            const found = Object.keys(gMap).find(k => k.toLowerCase() === lower);
            if (found !== undefined) raw = gMap[found];
          }
          if (raw === undefined) raw = str(1);
          return typeof raw === 'string' && raw.includes('$') ? evalTpl(raw, extraGlobals, depth + 1, flBudget) : raw;
        }
        case 'lv': {
          const k = str(0);
          if (a.length >= 2) { lvMap[k] = a[1]; return ''; }
          return Object.prototype.hasOwnProperty.call(lvMap, k) ? lvMap[k] : '';
        }
        case 'df': return evalDate(str(0, 'HH:mm'), str(1));
        case 'tf': {
          const target = str(0);
          const shifted = applyDateOffset(new Date(), target);
          const tMs = /^[ar]\d+[yMdhms]/.test(target) ? shifted.getTime() : (Number(target) || Date.parse(target) || (Date.now() + 7200000));
          const diffMin = Math.round((tMs - Date.now()) / 60000);
          const fmt = str(1);
          if (fmt === 'H') return String(Math.floor(Math.abs(diffMin) / 60));
          if (fmt === 'M') return String(Math.abs(diffMin) % 60);
          const h = Math.floor(Math.abs(diffMin) / 60), m = Math.abs(diffMin) % 60;
          const body = h > 0 ? `${h}h ${m}m` : `${m}m`;
          return diffMin >= 0 ? `in ${body}` : `${body} ago`;
        }
        case 'dp': {
          const k = str(0).toLowerCase(), dt = simNow(), h = dt.getHours();
          if (k === 'year_day' || k === 'year_days') {
            const y = dt.getFullYear();
            const end = k === 'year_days' ? Date.UTC(y + 1, 0, 1) : Date.UTC(y, dt.getMonth(), dt.getDate() + 1);
            return (end - Date.UTC(y, 0, 1)) / 86400000;
          }
          if (k === 'greeting') return h < 12 ? 'Good morning' : h < 17 ? 'Good afternoon' : 'Good evening';
          if (k === 'day') return Math.round(((h*60 + dt.getMinutes()) / 1440) * 100);
          if (k === 'week') return Math.round((((dt.getDay() || 7) / 7) * 100));
          if (k === 'month') return Math.round((dt.getDate() / new Date(dt.getFullYear(), dt.getMonth()+1, 0).getDate()) * 100);
          if (k === 'year') { const st = new Date(dt.getFullYear(), 0, 1); return Math.round(((dt - st) / 86400000 / 365) * 100); }
          return '';
        }
        case 'countdown': {
          const target = Date.parse(str(0));
          return Number.isFinite(target) ? Math.max(0, Math.ceil((target - Date.now()) / 86400000)) : 0;
        }
        case 'since': {
          const target = Date.parse(str(0));
          return Number.isFinite(target) ? Math.max(0, Math.floor((Date.now() - target) / 86400000)) : 0;
        }
        case 'tz': {
          const offsets = { BLR: 5.5, NYC: -5, LON: 0, TYO: 9, SF: -8, SFO: -8, BER: 1, SYD: 11, DXB: 4, SIN: 8, SGP: 8, PAR: 1, TOR: -5, SEL: 9, UTC: 0 };
          const key = str(0, 'UTC').toUpperCase();
          const off = offsets[key] ?? offsets[key.slice(0,3)] ?? 0;
          const now = new Date(Date.now() + (off * 60 + new Date().getTimezoneOffset()) * 60000);
          const field = str(1, 'time').toLowerCase();
          if (field === 'code') return key;
          if (field === 'symbol') return now.getHours() >= 6 && now.getHours() <= 18 ? 'sun' : 'moon';
          return `${String(now.getHours()).padStart(2,'0')}:${String(now.getMinutes()).padStart(2,'0')}`;
        }
        case 'ai': {
          const nowD = simNow();
          const nowMs = nowD.getTime();
          const fld = str(0).toLowerCase();
          const lat = sim.latitude ?? 12.9716, lon = sim.longitude ?? 77.5946;
          const tzOffset = -nowD.getTimezoneOffset() / 60;
          const dayOfYear = Math.floor((Date.UTC(nowD.getFullYear(), nowD.getMonth(), nowD.getDate()) - Date.UTC(nowD.getFullYear(), 0, 0)) / 86400000);
          const riseStr = (sim.astro && sim.astro.sunrise) || '06:30';
          const setStr = (sim.astro && sim.astro.sunset) || '17:53';
          const parseHm = (s, fb) => { const p = String(s).split(':'); const h = parseInt(p[0], 10), m = parseInt(p[1], 10); return Number.isFinite(h) && Number.isFinite(m) ? h * 60 + m : fb; };
          const riseMin = parseHm(riseStr, 390), setMin = parseHm(setStr, 1073);
          const nowMin = nowD.getHours() * 60 + nowD.getMinutes();
          const isDay = (sim.astro && typeof sim.astro.isDay === 'boolean') ? (sim.astro.isDay ? 1 : 0) : (nowMin >= riseMin && nowMin < setMin ? 1 : 0);
          // NOAA solar position
          if (fld === 'sol_alt' || fld === 'sol_az') {
            const pos = noaaSolarPosition(nowMs, lat, lon);
            if (fld === 'sol_alt') return Math.round(pos.altDeg * 10) / 10;
            return Math.round(pos.azDeg);
          }
          if (fld === 'sol_noon') {
            return formatHourMin(noaaSolarNoonLocalHour(nowMs, lon, tzOffset));
          }
          if (fld === 'golden_am' || fld === 'golden_pm') {
            // Golden hour: sun at +6 degrees elevation above horizon (zenith 84), matching Astronomy.kt
            const rise = noaaSolarEventLocalHour(dayOfYear, lat, lon, tzOffset, 90.833, true);
            const set = noaaSolarEventLocalHour(dayOfYear, lat, lon, tzOffset, 90.833, false);
            const goldenRise = noaaSolarEventLocalHour(dayOfYear, lat, lon, tzOffset, 84.0, true);
            const goldenSet = noaaSolarEventLocalHour(dayOfYear, lat, lon, tzOffset, 84.0, false);
            if (fld === 'golden_am') return formatHourMin(goldenRise ?? rise ?? 6.0);
            return formatHourMin(goldenSet ?? set ?? 18.0);
          }
          if (fld === 'day_pct') {
            const rise = noaaSolarEventLocalHour(dayOfYear, lat, lon, tzOffset, 90.833, true) ?? 6.0;
            const set = noaaSolarEventLocalHour(dayOfYear, lat, lon, tzOffset, 90.833, false) ?? 18.0;
            const nowHr = nowD.getHours() + nowD.getMinutes() / 60;
            const pct = ((nowHr - rise) / Math.max(0.01, set - rise)) * 100;
            return Math.round(Math.max(0, Math.min(100, pct)));
          }
          if (fld === 'next_full' || fld === 'next_new') {
            const { phaseFrac } = moonPhaseInfo(nowMs);
            const targetFrac = fld === 'next_full' ? 0.5 : 0.0;
            let daysUntil = (targetFrac - phaseFrac) * SYNODIC_MONTH;
            if (daysUntil <= 0) daysUntil += SYNODIC_MONTH;
            return Math.round(daysUntil * 10) / 10;
          }
          const moon = moonPhaseInfo(nowMs);
          return ({ sunrise: riseStr, sunset: setStr, dawn: '06:04', dusk: '18:19', daylight: '11h 23m',
            mphase: 'Waxing Gibbous', millum: moon.illumPct, mage: Math.round(moon.ageDays * 10) / 10,
            season: 'Winter', isday: isDay }[fld] ?? '');
        }
        case 'sv': {
          // sv(name[, fallback]) — reads sim.sceneVars[name] (case-insensitive fallback)
          const name = str(0);
          const fb = str(1);
          if (!sim.sceneVars) return fb;
          if (Object.prototype.hasOwnProperty.call(sim.sceneVars, name)) return sim.sceneVars[name];
          const lower = name.toLowerCase();
          for (const k of Object.keys(sim.sceneVars)) {
            if (k.toLowerCase() === lower) return sim.sceneVars[k];
          }
          return fb;
        }
        case 'num': return num(0);
        case 'aq': return ({ aqi: sim.aqi, usaqi: sim.aqi, us_aqi: sim.aqi, euaqi: Math.round(sim.aqi * 0.8), eu_aqi: Math.round(sim.aqi * 0.8), pm25: 10.4, pm10: 18.2, label: sim.aqiLabel }[str(0).toLowerCase()] ?? '');
        case 'nc': {
          const k = str(0).toLowerCase();
          if (k === 'wlevel') return (sim.wifiLevel != null && Number.isFinite(Number(sim.wifiLevel)) && Number(sim.wifiLevel) >= 0 && Number(sim.wifiLevel) <= 4) ? Math.trunc(Number(sim.wifiLevel)) : '--';
          if (k === 'wrssi') return (sim.wifiRssi != null && Number.isFinite(Number(sim.wifiRssi)) && Number(sim.wifiRssi) > -127 && Number(sim.wifiRssi) <= 0) ? Math.trunc(Number(sim.wifiRssi)) : '--';
          if (k === 'csig' || k === 'clevel') return (sim.cellLevel != null && Number.isFinite(Number(sim.cellLevel)) && Number(sim.cellLevel) >= 0 && Number(sim.cellLevel) <= 4) ? Math.trunc(Number(sim.cellLevel)) : '--';
          return ({ wifi: 'CONNECTED', ssid: sim.wifiSsid, cell: 'ON', dtypes: sim.cellType, wsig: sim.wifiSignal, bt: 1, airplane: 0, operator: 'Jio 5G' }[k] ?? '');
        }
        case 'ts': {
          const du = sim.dataUsage || {};
          const toBytes = (v) => (v != null && typeof v === 'number' && Number.isFinite(v) && v >= 0) ? Math.trunc(v) : -1;
          const sumBytes = (a, b) => (a >= 0 && b >= 0) ? (a + b) : (a >= 0 ? a : (b >= 0 ? b : -1));
          const fmtBytes = (b) => {
            if (b < 0) return '--';
            if (b >= 1_000_000_000) {
              const t = Math.floor(b / 100_000_000 + 0.5), w = Math.floor(t / 10), f = t % 10;
              return f === 0 ? `${w} GB` : `${w}.${f} GB`;
            }
            if (b >= 1_000_000) {
              const t = Math.floor(b / 100_000 + 0.5), w = Math.floor(t / 10), f = t % 10;
              return f === 0 ? `${w} MB` : `${w}.${f} MB`;
            }
            if (b >= 1_000) return `${Math.floor(b / 1_000 + 0.5)} KB`;
            return `${b} B`;
          };
          const mt = toBytes(du.mobileTodayBytes), mm = toBytes(du.mobileMonthBytes);
          const wt = toBytes(du.wifiTodayBytes), wm = toBytes(du.wifiMonthBytes);
          const tt = sumBytes(mt, wt), tm = sumBytes(mm, wm);
          const k = str(0).toLowerCase();
          if (k === 'mobile_today' || k === 'mt') return fmtBytes(mt);
          if (k === 'mobile_month' || k === 'mm') return fmtBytes(mm);
          if (k === 'wifi_today' || k === 'wt') return fmtBytes(wt);
          if (k === 'wifi_month' || k === 'wm') return fmtBytes(wm);
          if (k === 'total_today' || k === 'tt') return fmtBytes(tt);
          if (k === 'total_month' || k === 'tm') return fmtBytes(tm);
          if (k === 'mobile_today_bytes' || k === 'mt_bytes') return mt >= 0 ? mt : '--';
          if (k === 'mobile_month_bytes' || k === 'mm_bytes') return mm >= 0 ? mm : '--';
          if (k === 'wifi_today_bytes' || k === 'wt_bytes') return wt >= 0 ? wt : '--';
          if (k === 'wifi_month_bytes' || k === 'wm_bytes') return wm >= 0 ? wm : '--';
          if (k === 'total_today_bytes' || k === 'tt_bytes') return tt >= 0 ? tt : '--';
          if (k === 'total_month_bytes' || k === 'tm_bytes') return tm >= 0 ? tm : '--';
          if (k === 'source') return du.source || 'boot';
          return '--';
        }
        case 'li': return ({ city: sim.city, locality: sim.city, country: sim.country, admin: 'Karnataka', lat: '12.9716', lon: '77.5946' }[str(0).toLowerCase()] ?? '');
        case 'br': return sim.tasker[str(1).toLowerCase()] ?? sim.tasker[str(1)] ?? '';
        case 'bi': {
          const k = str(0).toLowerCase();
          const fmtEta = (m) => { if (!Number.isFinite(m) || m <= 0) return ''; const h = Math.floor(m / 60), r = Math.floor(m) % 60; return h > 0 && r > 0 ? `${h}h ${r}m` : (h > 0 ? `${h}h` : `${r}m`); };
          if (k === 'eta' || k === 'fullempty') return fmtEta(Number(sim.batteryChargeEtaMin ?? 0));
          if (k === 'rem_min') { const eta = sim.charging ? Number(sim.batteryChargeEtaMin ?? 0) : Number(sim.batteryDischargeEtaMin ?? 0); return Math.max(0, Math.trunc(eta || 0)); }
          if (k === 'rem_str') { const eta = sim.charging ? Number(sim.batteryChargeEtaMin ?? 0) : Number(sim.batteryDischargeEtaMin ?? 0); return eta <= 0 ? '--' : fmtEta(eta); }
          if (k === 'cycles' || k === 'cycle_count') return (sim.batteryCycles != null && Number.isFinite(Number(sim.batteryCycles)) && Number(sim.batteryCycles) >= 0) ? Math.trunc(Number(sim.batteryCycles)) : '--';
          if (k === 'health') return (sim.batteryHealth && String(sim.batteryHealth).length) ? String(sim.batteryHealth) : '--';
          return ({ level: sim.battery, charging: sim.charging ? 1 : 0, status: sim.charging ? 'CHARGING' : 'DISCHARGING', bolt: sim.charging ? '⚡ ' : '', temp: sim.tempC, tempc: sim.tempC, volts: '4.12', volt: '4.12' }[k] ?? sim.battery);
        }
        case 'bt': {
          const list = Array.isArray(sim.bluetoothDevices) ? sim.bluetoothDevices : [];
          const k = str(0).toLowerCase();
          const dev = list[Math.max(0, Math.round(num(1, 0)))];
          if (k === 'count') return list.length;
          if (k === 'name') return dev?.name ?? '';
          if (k === 'bat' || k === 'level') return (dev && dev.batteryPct >= 0 && dev.batteryPct <= 100) ? dev.batteryPct : '';
          if (k === 'type') return dev?.deviceType ?? '';
          if (k === 'connected') return dev?.connected ? 1 : 0;
          if (k === 'summary') {
            const first = list.find(d => d.batteryPct >= 0 && d.batteryPct <= 100) || list[0];
            if (!first) return 'No BT devices';
            return (first.batteryPct >= 0 && first.batteryPct <= 100) ? `${first.name} ${first.batteryPct}%` : first.name;
          }
          return '';
        }
        case 'ut': {
          const st = sim.screenTime || { totalMinutes: 0, pickups: 0, topApps: [] };
          const fmtMin = (m) => { if (m <= 0) return '0m'; const h = Math.floor(m / 60), r = m % 60; return h > 0 && r > 0 ? `${h}h ${r}m` : (h > 0 ? `${h}h` : `${r}m`); };
          const k = str(0).toLowerCase();
          const app = (st.topApps || [])[Math.max(0, Math.round(num(1, 0)))];
          if (k === 'total' || k === 'time') return fmtMin(st.totalMinutes || 0);
          if (k === 'mins' || k === 'minutes') return st.totalMinutes || 0;
          if (k === 'hours') return Math.round(((st.totalMinutes || 0) / 60) * 10) / 10;
          if (k === 'pickups' || k === 'unlocks') return st.pickups || 0;
          if (k === 'count') return (st.topApps || []).length;
          if (k === 'app' || k === 'name') return app?.label ?? '';
          if (k === 'app_mins' || k === 'app_min') return app?.minutesToday ?? 0;
          if (k === 'app_time') return (app?.minutesToday > 0) ? fmtMin(app.minutesToday) : '';
          if (k === 'app_pct') return app?.pct ?? 0;
          return '';
        }
        case 'hc': {
          const h = sim.health || { stepsToday: 0, stepGoal: 10000, heartRateBpm: 0, sleepMinutes: 0, activeCalories: 0 };
          const goal = Math.max(1, h.stepGoal || 10000);
          const pct = Math.max(0, Math.min(100, Math.round(((h.stepsToday || 0) * 100) / goal)));
          const fmtMin = (m) => { if (m <= 0) return '0m'; const hr = Math.floor(m / 60), r = m % 60; return hr > 0 && r > 0 ? `${hr}h ${r}m` : (hr > 0 ? `${hr}h` : `${r}m`); };
          const k = str(0).toLowerCase();
          if (k === 'steps') return h.stepsToday || 0;
          if (k === 'goal') return goal;
          if (k === 'pct' || k === 'percent') return pct;
          if (k === 'hr' || k === 'bpm' || k === 'heart') return h.heartRateBpm || 0;
          if (k === 'sleep') return fmtMin(h.sleepMinutes || 0);
          if (k === 'sleep_min' || k === 'sleep_mins') return h.sleepMinutes || 0;
          if (k === 'cal' || k === 'kcal' || k === 'calories') return h.activeCalories || 0;
          return '';
        }
        case 'rm': return ({ mempct: sim.ramPct, mpct: sim.ramPct, memfree: '4.1', fmem: '4.1', memtot: '8.0', tmem: '8.0', memused: '3.9', stfree: '88.0', fsto: '88.0', sttot: '256', tsto: '256', stpct: sim.storagePct, model: 'Galaxy S23', cores: sim.cpuCores || 8 }[str(0).toLowerCase()] ?? '');
        case 'si': {
          const k = str(0).toLowerCase();
          const amb = sim.ambientSensors || {};
          if (k === 'lux') return (amb.lux != null && Number.isFinite(Number(amb.lux)) && Number(amb.lux) >= 0) ? Math.floor(Number(amb.lux) + 0.5) : '--';
          if (k === 'pressure' || k === 'baro') return (amb.pressureHpa != null && Number.isFinite(Number(amb.pressureHpa)) && Number(amb.pressureHpa) > 0) ? Number(amb.pressureHpa).toFixed(1) : '--';
          if (k === 'altitude' || k === 'alt') {
            const hasAlt = amb.altitudeM != null && Number.isFinite(Number(amb.altitudeM));
            const hasP = amb.pressureHpa != null && Number.isFinite(Number(amb.pressureHpa)) && Number(amb.pressureHpa) > 0;
            const a = hasAlt ? Number(amb.altitudeM) : (hasP ? 44330 * (1 - Math.pow(Number(amb.pressureHpa) / 1013.25, 1 / 5.255)) : NaN);
            return Number.isFinite(a) ? Math.floor(a + 0.5) : '--';
          }
          const sc = Math.max(1, Number(sim.screenCount) || 1);
          const sx = Math.max(0, Math.min(1, Number(sim.scrollX ?? 0.5)));
          const sIdx = Math.max(1, Math.min(sc, 1 + Math.round(sx * (sc - 1))));
          return ({
            accent: '#2563EB', mcolor: '#2563EB', surface: '#FFFFFF', dark: 0, darkmode: 0, vol: 65, wifi: 1, bt: 1, torch: sim.torch ? 1 : 0, flashlight: sim.torch ? 1 : 0, model: 'Galaxy S23',
            screen: sIdx, screenc: sc, scroll: Math.round(sx * 100),
            gyrox: Math.round(Math.max(-1, Math.min(1, Number(sim.gyroX) || 0)) * 100),
            gyroy: Math.round(Math.max(-1, Math.min(1, Number(sim.gyroY) || 0)) * 100),
            wp: (sim.isWallpaper || doc.kind === 'wallpaper') ? 1 : 0,
            dnd: sim.dndActive ? 1 : 0,
            dnd_mode: sim.dndMode || 'Off',
            audio_out: sim.audioOutput || 'Speaker',
            screen_w: sim.displayWidthPx || 1080,
            screen_h: sim.displayHeightPx || 2340,
            dpi: sim.displayDpi || 420,
            refresh: sim.displayRefreshHz || 60
          }[k] ?? '');
        }
        case 'sc': {
          const sc = sim.scene || {};
          const k = str(0).toLowerCase();
          const fb = str(1);
          const tapAge = (sc.tapAgeSec != null && Number.isFinite(Number(sc.tapAgeSec)) && Number(sc.tapAgeSec) >= 0)
            ? Math.min(9999, Math.floor(Number(sc.tapAgeSec) * 100 + 0.5) / 100)
            : ((sc.lastTapMs > 0) ? Math.min(9999, Math.floor(Math.max(0, Date.now() - sc.lastTapMs) / 10 + 0.5) / 100) : 9999);
          if (k === 'tap_age') return tapAge;
          if (k === 'tapped') {
            const winSec = (fb && Number.isFinite(Number(fb)) && Number(fb) > 0) ? Number(fb) : 1;
            return (tapAge >= 0 && tapAge < winSec) ? 1 : 0;
          }
          if (k === 'tap_x') return (sc.tapX != null && Number.isFinite(Number(sc.tapX))) ? Math.floor(Math.max(0, Math.min(1, Number(sc.tapX))) * 100 + 0.5) : (fb || '--');
          if (k === 'tap_y') return (sc.tapY != null && Number.isFinite(Number(sc.tapY))) ? Math.floor(Math.max(0, Math.min(1, Number(sc.tapY))) * 100 + 0.5) : (fb || '--');
          if (k === 'tap_has_pos') return (sc.tapX != null && Number.isFinite(Number(sc.tapX)) && sc.tapY != null && Number.isFinite(Number(sc.tapY))) ? 1 : 0;
          if (k === 'tap_widget') return (sc.tapWidgetId != null && Number.isFinite(Number(sc.tapWidgetId)) && Number(sc.tapWidgetId) >= 0) ? Math.trunc(Number(sc.tapWidgetId)) : (fb || '--');
          if (k === 'audio') {
            const lv = (sc.audioLevel != null && Number.isFinite(Number(sc.audioLevel))) ? Math.max(0, Math.min(1, Number(sc.audioLevel))) : 0;
            return Math.floor(lv * 100 + 0.5);
          }
          const wp1 = (sc.wallPrimaryHex && String(sc.wallPrimaryHex).trim()) || '';
          const wp2 = (sc.wallSecondaryHex && String(sc.wallSecondaryHex).trim()) || '';
          const wp3 = (sc.wallTertiaryHex && String(sc.wallTertiaryHex).trim()) || '';
          const acc = (sc.accentHex && String(sc.accentHex).trim()) || '';
          if (k === 'wall_primary' || k === 'wp_primary') return wp1 || fb || '#2563EB';
          if (k === 'wall_secondary' || k === 'wp_secondary') return wp2 || fb || wp1 || '#EDEAE4';
          if (k === 'wall_tertiary' || k === 'wp_tertiary') return wp3 || fb || wp2 || wp1 || '#FFFFFF';
          if (k === 'accent') return acc || wp1 || fb || '#2563EB';
          if (k === 'wp_active' || k === 'active') return sc.wallpaperActive ? 1 : 0;
          // Named events & scene variables
          if (k === 'event') return String(sim.lastEvent || '') || fb;
          if (k === 'event_payload') return String(sim.lastEventPayload || '') || fb;
          if (k === 'event_age') {
            const ms = Number(sim.lastEventMs) || 0;
            if (ms <= 0) return fb || '9999';
            return Math.min(9999, Math.floor(Math.max(0, Date.now() - ms) / 10 + 0.5) / 100);
          }
          if (k === 'var') {
            const varName = str(1);
            const varFb = str(2, '');
            if (!sim.sceneVars) return varFb;
            if (Object.prototype.hasOwnProperty.call(sim.sceneVars, varName)) return sim.sceneVars[varName];
            const lower = varName.toLowerCase();
            for (const key of Object.keys(sim.sceneVars)) {
              if (key.toLowerCase() === lower) return sim.sceneVars[key];
            }
            return varFb;
          }
          return fb;
        }
        case 'mi': {
          const fmtMs = (ms) => { const s = Math.max(0, Math.floor(ms / 1000)); return `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`; };
          // Android returns '' / 0 when nothing is playing (duration 0), so Studio must too.
          const hasMs = Number.isFinite(sim.mediaPosMs) && Number.isFinite(sim.mediaDurMs) && sim.mediaDurMs > 0;
          const posStr = hasMs ? fmtMs(sim.mediaPosMs) : '';
          const lenStr = hasMs ? fmtMs(sim.mediaDurMs) : '';
          const pctVal = hasMs ? Math.max(0, Math.min(100, Math.round((sim.mediaPosMs * 100) / sim.mediaDurMs))) : 0;
          const fld = str(0).toLowerCase();
          if (fld === 'fft' || fld === 'peak') {
            const bins = Array.isArray(sim.audioFft) && sim.audioFft.length
              ? sim.audioFft
              : synthesizeAudioSpectrum(32, Date.now(), sim.mediaState === 'PLAYING', 0.08);
            if (fld === 'peak') return Math.round(Math.max(0, ...bins) * 100);
            const bi = Math.max(0, Math.min(bins.length - 1, Math.round(num(1, 0))));
            return Math.round(Math.max(0, Math.min(1, bins[bi] || 0)) * 100);
          }
          return ({ title: sim.mediaTitle || 'Not playing', title_raw: sim.mediaTitle, artist: sim.mediaArtist, album: sim.mediaAlbum, state: sim.mediaState, playing: sim.mediaState === 'PLAYING' ? 1 : 0, icon: sim.mediaState === 'PLAYING' ? 'pause' : 'play', percent: pctVal, pos: posStr, len: lenStr, cover: 'media:cover' }[fld] ?? '');
        }
        case 'ni': return ({ count: sim.notifCount, scount: sim.notifCount, title: sim.notifTitle, text: 'See you at 4pm in Studio B', app: sim.notifApp }[str(0).toLowerCase()] ?? '');
        case 'ci': return ({ title: sim.calTitle, start: sim.calStart, end: '16:45', loc: sim.calLoc, count: sim.calCount, allday: 0 }[str(0).toLowerCase()] ?? '');
        case 'bp': {
          const key = str(0).toLowerCase();
          const palette = sim.palette || {};
          return Object.prototype.hasOwnProperty.call(palette, key) ? palette[key] : str(1, '#2563EB');
        }
        // wi/wf/wfh mirror FormulaEngine.evalWeatherCurrent/Daily/Hourly.
        case 'wi': {
          const fld = str(0).toLowerCase(), hr = simNow().getHours(), isDay = hr >= 6 && hr <= 18, d0 = sim.forecast[0] || {};
          const windDirDeg = Number(sim.weatherWindDirDeg) || 0;
          const cardinals = ['N', 'NNE', 'NE', 'ENE', 'E', 'ESE', 'SE', 'SSE', 'S', 'SSW', 'SW', 'WSW', 'W', 'WNW', 'NW', 'NNW'];
          const windCardinal = cardinals[Math.round(windDirDeg / 22.5) % 16];
          const v = { temp: Math.round(sim.weatherTemp), tempf: Math.round(sim.weatherTemp * 9 / 5 + 32), feels: Math.round(sim.weatherFeels), cond: sim.weatherCond,
            icon: sim.weatherIcon || weatherIconFor(sim.weatherCond, isDay), hum: sim.humidity, wind: Math.round(sim.windKmh), uv: Math.round(sim.uv),
            rain: d0.rain ?? 0, rain_pct: d0.rain ?? 0, hi: d0.max ?? sim.weatherTemp, max: d0.max ?? sim.weatherTemp, lo: d0.min ?? sim.weatherTemp, min: d0.min ?? sim.weatherTemp,
            sunrise: sim.astro?.sunrise || '06:15', sunset: sim.astro?.sunset || '18:30', city: sim.city || 'Local', is_day: isDay ? 1 : 0, updated: '',
            pressure: sim.weatherPressureHpa ?? 1013, wind_dir: windDirDeg, wind_cardinal: windCardinal, precip: sim.weatherPrecipMm ?? 0 }[fld];
          return v ?? sim.weatherCond;
        }
        case 'wf': {
          const d = sim.forecast[Math.max(0, Math.trunc(num(0)))], fld = str(1, 'max').toLowerCase();
          if (!d) return fld === 'icon' ? 'cloud' : '--';
          return ({ day: d.day, name: d.day, max: d.max, hi: d.max, min: d.min, lo: d.min, maxf: Math.round(d.max * 9 / 5 + 32), minf: Math.round(d.min * 9 / 5 + 32),
            cond: d.cond, icon: d.icon || weatherIconFor(d.cond, true), rain: d.rain, rain_pct: d.rain }[fld] ?? '');
        }
        case 'wfh': {
          const i = Math.max(0, Math.trunc(num(0))), h = sim.hourly[i], fld = str(1, 'temp').toLowerCase();
          if (!h) return '--';
          const hr = (simNow().getHours() + i) % 24;
          return ({ hour: `${String(hr).padStart(2, '0')}:00`, temp: Math.round(h.temp), rain: h.rain, rain_pct: h.rain, icon: h.icon || weatherIconFor(h.cond, hr >= 6 && hr <= 18) }[fld] ?? '');
        }
        case 'st': {
          const kind = str(0).toLowerCase(), key = str(1).toLowerCase();
          if (kind === 'counter') return sim.counters[key] ?? 0;
          if (kind === 'timer' || kind === 'timer_rem') return formatSimTimer(key);
          if (kind === 'timer_state') return getSimTimerStatus(key).state;
          if (kind === 'timer_running') return getSimTimerStatus(key).running ? 1 : 0;
          if (kind === 'streak') return 5;
          return 0;
        }
        case 'api': {
          const c = findApiConn(str(0));
          const v = c ? lookupJsonPath(c.data, str(1)) : '';
          return v === '' ? (str(2) || '--') : v;
        }
        case 'api_len': {
          const c = findApiConn(str(0));
          if (!c) return 0;
          const p = str(1);
          const target = p ? lookupJsonNode(c.data, p) : c.data;
          if (Array.isArray(target)) return target.length;
          if (target && typeof target === 'object') return Object.keys(target).length;
          return 0;
        }
        case 'api_age': {
          const c = findApiConn(str(0));
          if (!c) return '—';
          const mins = Math.max(0, Math.round((Date.now() - (c.updatedAt || Date.now())) / 60000));
          return mins < 1 ? 'just now' : `${mins}m ago`;
        }
        // JSON/Array aggregations (bounded to 128 items)
        case 'api_sum': case 'api_avg': case 'api_min': case 'api_max': {
          const c = findApiConn(str(0));
          if (!c) return 0;
          const node = lookupJsonNode(c.data, str(1));
          if (!Array.isArray(node)) return 0;
          const field = str(2);
          const vals = node.slice(0, 128).map(item => {
            const v = field ? lookupJsonNode(item, field) : item;
            return kwgtToNum(v);
          }).filter(v => Number.isFinite(v));
          if (!vals.length) return 0;
          if (fn === 'api_sum') return vals.reduce((a, b) => a + b, 0);
          if (fn === 'api_avg') return vals.reduce((a, b) => a + b, 0) / vals.length;
          if (fn === 'api_min') return Math.min(...vals);
          return Math.max(...vals);
        }
        case 'api_join': {
          const c = findApiConn(str(0));
          if (!c) return '';
          const node = lookupJsonNode(c.data, str(1));
          if (!Array.isArray(node)) return '';
          const field = str(2);
          const sep = str(3, ', ');
          return node.slice(0, 128).map(item => {
            const v = field ? lookupJsonNode(item, field) : item;
            return v == null ? '' : String(v);
          }).filter(Boolean).join(sep);
        }
        case 'api_find': {
          const c = findApiConn(str(0));
          if (!c) return '';
          const node = lookupJsonNode(c.data, str(1));
          if (!Array.isArray(node)) return '';
          const field = str(2), match = str(3), outField = str(4);
          const item = node.slice(0, 128).find(it => String(lookupJsonNode(it, field) ?? '').toLowerCase() === match.toLowerCase());
          if (!item) return '';
          const out = outField ? lookupJsonNode(item, outField) : item;
          return out == null ? '' : (typeof out === 'object' ? JSON.stringify(out) : String(out));
        }
        case 'api_count_where': {
          const c = findApiConn(str(0));
          if (!c) return 0;
          const node = lookupJsonNode(c.data, str(1));
          if (!Array.isArray(node)) return 0;
          const field = str(2), op = str(3).toLowerCase(), val = str(4);
          const numVal = kwgtToNum(val);
          return node.slice(0, 128).filter(item => {
            const v = lookupJsonNode(item, field);
            const rawV = v == null ? '' : String(v);
            const strV = rawV.toLowerCase();
            const strMatch = val.toLowerCase();
            const numV = kwgtToNum(v);
            const vIsNum = rawV.trim() !== '' && Number.isFinite(Number(rawV));
            const valIsNum = val.trim() !== '' && Number.isFinite(Number(val));
            if (op === 'eq' || op === '=') {
              if (vIsNum && valIsNum) return numV === numVal;
              return strV === strMatch;
            }
            if (op === 'ne' || op === '!=') {
              if (vIsNum && valIsNum) return numV !== numVal;
              return strV !== strMatch;
            }
            if (op === 'gt' || op === '>') return numV > numVal;
            if (op === 'gte' || op === '>=') return numV >= numVal;
            if (op === 'lt' || op === '<') return numV < numVal;
            if (op === 'lte' || op === '<=') return numV <= numVal;
            if (op === 'contains') return strV.includes(strMatch);
            return false;
          }).length;
        }
        case 'rss': return str(2, 'title').toLowerCase() === 'title' ? `Headline #${Math.round(num(1))+1} · Alloy RSS` : '2h ago';
        case 'wg': return str(1, 'json').toLowerCase() === 'json' ? lookupJsonPath(apiConns[0]?.data, str(2)) : 'Web Get Preview';
        case 'mu': {
          const op = str(0).toLowerCase();
          const nums = a.slice(1).map(kwgtToNum);
          if (op === 'round') return nums.length > 1 ? Number(nums[0].toFixed(nums[1])) : Math.round(nums[0]);
          if (op === 'floor') return Math.floor(nums[0]); if (op === 'ceil') return Math.ceil(nums[0]);
          if (op === 'abs') return Math.abs(nums[0]); if (op === 'min') return Math.min(...nums); if (op === 'max') return Math.max(...nums);
          if (op === 'sqrt') return Math.sqrt(Math.max(0, nums[0])); if (op === 'pow') return Math.pow(nums[0], nums[1] ?? 2);
          if (op === 'sin') return Math.sin(nums[0]*Math.PI/180); if (op === 'cos') return Math.cos(nums[0]*Math.PI/180);
          if (op === 'tan') return Math.tan(nums[0]*Math.PI/180); if (op === 'ln') return Math.log(Math.max(1e-9, nums[0]));
          if (op === 'log') return Math.log10(Math.max(1e-9, nums[0]));
          if (op === 'clamp') return Math.max(nums[1] ?? 0, Math.min(nums[2] ?? 100, nums[0]));
          if (op === 'h2d') return parseInt(str(1, '0').replace('#',''), 16) || 0;
          if (op === 'd2h') return Math.round(nums[0]).toString(16).toUpperCase();
          return nums[0] ?? 0;
        }
        case 'round': return a.length > 1 ? Number(num(0).toFixed(num(1))) : Math.round(num(0));
        case 'floor': return Math.floor(num(0));
        case 'ceil': return Math.ceil(num(0));
        case 'abs': return Math.abs(num(0));
        case 'min': return a.length ? Math.min(...a.map(kwgtToNum)) : 0;
        case 'max': return a.length ? Math.max(...a.map(kwgtToNum)) : 0;
        case 'clamp': return Math.max(num(1, 0), Math.min(num(2, 100), num(0)));
        case 'sqrt': return Math.sqrt(Math.max(0, num(0)));
        case 'sin': return Math.sin(num(0)*Math.PI/180);
        case 'cos': return Math.cos(num(0)*Math.PI/180);
        case 'lerp': return num(0) + (num(1) - num(0)) * num(2);
        case 'map': {
          const v = num(0), inMin = num(1), inMax = num(2), outMin = num(3), outMax = num(4);
          if (inMax === inMin) return outMin;
          const t = Math.max(0, Math.min(1, (v - inMin) / (inMax - inMin)));
          return outMin + t * (outMax - outMin);
        }
        case 'smoothstep': {
          const e0 = num(0), e1 = num(1), x = num(2);
          const t = Math.max(0, Math.min(1, (x - e0) / (e1 - e0 || 1e-9)));
          return t * t * (3 - 2 * t);
        }
        case 'unit': {
          const val = num(0), from = str(1).toLowerCase(), to = str(2).toLowerCase();
          if (from === to) return val;
          // Temperature
          const toC = { c: v => v, f: v => (v - 32) * 5 / 9, k: v => v - 273.15 };
          const fromC = { c: v => v, f: v => v * 9 / 5 + 32, k: v => v + 273.15 };
          if (toC[from] && fromC[to]) return fromC[to](toC[from](val));
          // Speed (kmh base)
          const toKmh = { kmh: v => v, mph: v => v * 1.609344, ms: v => v * 3.6, kt: v => v * 1.852 };
          const fromKmh = { kmh: v => v, mph: v => v / 1.609344, ms: v => v / 3.6, kt: v => v / 1.852 };
          if (toKmh[from] && fromKmh[to]) return fromKmh[to](toKmh[from](val));
          // Distance (km base)
          const toKm = { km: v => v, mi: v => v * 1.609344, m: v => v / 1000, ft: v => v * 0.0003048 };
          const fromKm = { km: v => v, mi: v => v / 1.609344, m: v => v * 1000, ft: v => v / 0.0003048 };
          if (toKm[from] && fromKm[to]) return fromKm[to](toKm[from](val));
          // Pressure (hpa base)
          const toHpa = { hpa: v => v, inhg: v => v * 33.8639, mmhg: v => v * 1.33322 };
          const fromHpa = { hpa: v => v, inhg: v => v / 33.8639, mmhg: v => v / 1.33322 };
          if (toHpa[from] && fromHpa[to]) return fromHpa[to](toHpa[from](val));
          // Bytes (b base)
          const toB = { b: v => v, kb: v => v * 1000, mb: v => v * 1000000, gb: v => v * 1000000000 };
          const fromB = { b: v => v, kb: v => v / 1000, mb: v => v / 1000000, gb: v => v / 1000000000 };
          if (toB[from] && fromB[to]) return fromB[to](toB[from](val));
          return val;
        }
        case 'fmt': {
          const n = num(0), decimals = Math.max(0, Math.min(6, Math.round(num(1, 0))));
          const grouping = str(2).toLowerCase() === 'true' || str(2) === '1';
          let s = n.toFixed(decimals);
          if (grouping) {
            const parts = s.split('.');
            parts[0] = parts[0].replace(/\B(?=(\d{3})+(?!\d))/g, ',');
            s = parts.join('.');
          }
          return s;
        }
        case 'compact': return formatCompactNum(num(0));
        case 'dur': {
          const sec = Math.max(0, Math.round(num(0)));
          const style = str(1, 'short').toLowerCase();
          const h = Math.floor(sec / 3600), m = Math.floor((sec % 3600) / 60), s = sec % 60;
          if (style === 'long') {
            const parts = [];
            if (h > 0) parts.push(h + (h === 1 ? ' hour' : ' hours'));
            if (m > 0) parts.push(m + (m === 1 ? ' minute' : ' minutes'));
            if (s > 0 || parts.length === 0) parts.push(s + (s === 1 ? ' second' : ' seconds'));
            return parts.join(' ');
          }
          if (style === 'clock') {
            return h > 0 ? `${h}:${String(m).padStart(2,'0')}:${String(s).padStart(2,'0')}` : `${m}:${String(s).padStart(2,'0')}`;
          }
          // short (default): 1h 2m 3s
          const parts = [];
          if (h > 0) parts.push(h + 'h');
          if (m > 0) parts.push(m + 'm');
          if (s > 0 || parts.length === 0) parts.push(s + 's');
          return parts.join(' ');
        }
        case 'tc': {
          const op = str(0).toLowerCase(), s = str(1);
          if (op === 'up') return s.toUpperCase();
          if (op === 'low') return s.toLowerCase();
          if (op === 'cap') return s.replace(/\b\w/g, c => c.toUpperCase());
          if (op === 'len') return s.length;
          // Match Android FormulaEngine.kt:1338 — tc(cut, text, n) keeps first n chars, or (start, count) when 4 args!
          if (op === 'cut') {
            if (a.length >= 4) { const st = Math.max(0, Math.round(num(2))); return s.slice(st, st + Math.max(0, Math.round(num(3)))); }
            const n = Math.round(num(2));
            return n >= 0 ? s.slice(0, n) : s.slice(Math.max(0, s.length + n));
          }
          if (op === 'ell') { const lim = Math.max(1, Math.round(num(2, 16))); return s.length > lim ? s.slice(0, lim - 1) + '…' : s; }
          if (op === 'n2w') return numToWords(s);
          if (op === 'ord') return ordinal(s);
          if (op === 'lpad') {
            const w = Math.max(0, Math.min(32, Number.isFinite(parseFloat(str(2))) ? Math.trunc(parseFloat(str(2))) : 2));
            return s.padStart(w, str(3, '0')[0] || '0');
          }
          if (op === 'rpad') {
            const w = Math.max(0, Math.min(32, Number.isFinite(parseFloat(str(2))) ? Math.trunc(parseFloat(str(2))) : 2));
            return s.padEnd(w, str(3, ' ')[0] || ' ');
          }
          if (op === 'split') return (s.split(str(2, ','))[Math.round(num(3, 0))] ?? '').trim();
          if (op === 'count') { const sub = str(2); return sub ? s.split(sub).length - 1 : 0; }
          if (op === 'slug') return s.toLowerCase().trim().replace(/[^a-z0-9]+/g, '-').replace(/^-+|-+$/g, '');
          if (op === 'reverse') return s.split('').reverse().join('');
          if (op === 'repeat') { const n = Math.max(0, Math.min(32, Math.round(num(2, 1)))); return s.repeat(n).slice(0, 4096); }
          if (op === 'contains') return s.includes(str(2)) ? 1 : 0;
          if (op === 'starts') return s.startsWith(str(2)) ? 1 : 0;
          if (op === 'ends') return s.endsWith(str(2)) ? 1 : 0;
          if (op === 'reg') {
            // ReDoS guard: max 512 input, max 128 pattern, reject nested quantifiers
            const input = s.slice(0, 512);
            const pattern = str(2).slice(0, 128);
            const replacement = str(3).slice(0, 128);
            if (!pattern) return input;
            // Reject nested quantifiers, ambiguous quantified alternations and adjacent wildcards.
            if (isRedosProneRegex(pattern)) return input;
            try { return input.replace(new RegExp(pattern, 'g'), replacement); } catch { return input; }
          }
          return s;
        }
        case 'upper': return str(0).toUpperCase();
        case 'lower': return str(0).toLowerCase();
        case 'trim': return str(0).trim();
        case 'ce': {
          const hex = str(0), op = str(1).toLowerCase(), arg = str(2);
          if (op === 'lighten' || op === 'darken' || op === 'shift_hue' || op === 'hue' || op === 'hsl_h' || op === 'hsl_s' || op === 'hsl_l' || op === 'comp' || op === 'lum' || op === 'sat') {
            const [r, g, b] = hexToRgb(hex);
            let [h, s, l] = rgbToHsl(r, g, b);
            const amt = parseFloat(arg) || 0;
            if (op === 'lighten') l = Math.min(1, l + Math.max(0, Math.min(100, amt)) / 100);
            else if (op === 'darken') l = Math.max(0, l - Math.max(0, Math.min(100, amt)) / 100);
            else if (op === 'lum') l = Math.max(0, Math.min(1, l + amt / 100));
            else if (op === 'sat') s = Math.max(0, Math.min(1, s + amt / 100));
            else if (op === 'comp') h = h + 180;
            else if (op === 'shift_hue' || op === 'hue') h = h + amt;
            else if (op === 'hsl_h') return Math.round(h);
            else if (op === 'hsl_s') return Math.round(s * 100);
            else if (op === 'hsl_l') return Math.round(l * 100);
            const [nr, ng, nb] = hslToRgb(h, s, l);
            return rgbToHex(nr, ng, nb);
          }
          return evalColorEdit(hex, op, arg, str(3));
        }
        case 'alpha': return evalColorEdit(str(0), 'alpha', str(1));
        case 'mix': return evalColorEdit(str(0), 'mix', str(1), str(2));
        case 'contrast': return evalColorEdit(str(0), 'contrast');
        default: return '';
      }
    }
    return '';
  }

  try {
    const ast = kwgtParse(String(expr || ''));
    const res = evalNode(ast, 0);
    return typeof res === 'number' ? kwgtFormatNum(res) : String(res ?? '');
  } catch {
    return '';
  }
}
const VWGT2_LIMITS = {
  maxNodes: 250, maxDepth: 12, maxPathOps: 256, maxTotalPathOps: 2000,
  maxBlurs: 4, maxBlurDp: 24, maxRepeat: 24, maxShaders: 2,
  maxPagerPages: 8, minPagerMs: 1500, maxPagerMs: 60000, defaultPagerMs: 4000,
  targetBytes: 128 * 1024, hardBytes: 256 * 1024,
  maxFonts: 4, maxFontBytes: 1024 * 1024, maxTotalFontBytes: 2 * 1024 * 1024
};
let lastRenderStats = { nodes: 0, blurs: 0, pathOps: 0, shaders: 0 };
let studioFonts = {};
const _loadedWebFonts = new Map();

function sanitizeFontFamily(raw) {
  return String(raw || '').trim().replace(/["']/g, '').replace(/[\u0000-\u001f\u007f]+/g, '').replace(/\s+/g, ' ').trim().slice(0, 64);
}
function normalizeFontBase64(raw) {
  const s = String(raw || '').trim();
  if (!s || /^https?:\/\//i.test(s)) return null;
  let payload = s;
  if (/^data:/i.test(s)) {
    const idx = s.toLowerCase().indexOf(';base64,');
    if (idx < 0) return null;
    payload = s.slice(idx + 8);
  }
  const clean = payload.replace(/\s+/g, '');
  if (!clean || !/^[A-Za-z0-9+/]+={0,2}$/.test(clean)) return null;
  return clean;
}
function base64DecodedBytes(cleanB64) {
  if (!cleanB64) return 0;
  const pad = cleanB64.endsWith('==') ? 2 : cleanB64.endsWith('=') ? 1 : 0;
  return Math.max(0, Math.floor((cleanB64.length * 3) / 4) - pad);
}
function base64ToBytes(cleanB64) {
  const bin = atob(cleanB64);
  const out = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) out[i] = bin.charCodeAt(i);
  return out;
}
function bytesToBase64(bytes) {
  let bin = '';
  const chunk = 0x8000;
  for (let i = 0; i < bytes.length; i += chunk) {
    bin += String.fromCharCode(...bytes.subarray(i, Math.min(bytes.length, i + chunk)));
  }
  return btoa(bin);
}
function detectFontFormat(bytes) {
  if (!bytes || bytes.length < 4) return null;
  const b0 = bytes[0], b1 = bytes[1], b2 = bytes[2], b3 = bytes[3];
  if ((b0 === 0x00 && b1 === 0x01 && b2 === 0x00 && b3 === 0x00) || (b0 === 0x74 && b1 === 0x72 && b2 === 0x75 && b3 === 0x65)) return 'ttf';
  if (b0 === 0x4F && b1 === 0x54 && b2 === 0x54 && b3 === 0x4F) return 'otf';
  if (b0 === 0x74 && b1 === 0x74 && b2 === 0x63 && b3 === 0x66) return 'ttc';
  if (b0 === 0x77 && b1 === 0x4F && b2 === 0x46 && b3 === 0x46) return 'woff';
  if (b0 === 0x77 && b1 === 0x4F && b2 === 0x46 && b3 === 0x32) return 'woff2';
  return null;
}
function fontMimeForFormat(fmt) {
  if (fmt === 'otf') return 'font/otf';
  if (fmt === 'ttc') return 'font/collection';
  return 'font/ttf';
}
function measureDocBytesWithoutFonts(targetDoc) {
  if (!targetDoc || typeof targetDoc !== 'object') return 0;
  if (!targetDoc.fonts) return new TextEncoder().encode(JSON.stringify(targetDoc)).length;
  const { fonts, ...rest } = targetDoc;
  return new TextEncoder().encode(JSON.stringify(rest)).length;
}
function measureFontsBytes(fontsMap) {
  if (!fontsMap || typeof fontsMap !== 'object') return { count: 0, bytes: 0 };
  let count = 0, bytes = 0;
  for (const [, val] of Object.entries(fontsMap)) {
    const clean = normalizeFontBase64(val);
    if (!clean) continue;
    count++;
    bytes += base64DecodedBytes(clean);
  }
  return { count, bytes };
}
function lookupStudioFont(srcRef, familyHint, localFonts) {
  const pool = localFonts || studioFonts || {};
  const entries = Object.entries(pool);
  if (!entries.length) return null;
  const cleanRef = String(srcRef || '').trim().replace(/^["']|["']$/g, '').replace(/^studio-font:\/\//i, '');
  const baseName = cleanRef.split(/[\\/]/).pop().toLowerCase();
  const stem = baseName.replace(/\.(ttf|otf|ttc)$/i, '');
  const famLow = sanitizeFontFamily(familyHint).toLowerCase();
  for (const [k, v] of entries) {
    if (!v || !v.b64) continue;
    const fn = String(v.fileName || '').toLowerCase();
    const fnStem = fn.replace(/\.(ttf|otf|ttc)$/i, '');
    if (fn && fn === baseName) return v;
    if (fnStem && fnStem === stem) return v;
    if (k.toLowerCase() === baseName || k.toLowerCase() === stem || (famLow && k.toLowerCase() === famLow)) return v;
  }
  return null;
}
function extractCssDecl(body, propName) {
  const re = new RegExp(`(?:^|[;\\s])${propName}\\s*:`, 'i');
  const m = re.exec(body);
  if (!m) return '';
  let i = m.index + m[0].length, quote = '', paren = 0, out = '';
  for (; i < body.length; i++) {
    const ch = body[i];
    if (quote) {
      out += ch;
      if (ch === '\\' && i + 1 < body.length) { out += body[++i]; continue; }
      if (ch === quote) quote = '';
    } else {
      if (ch === '"' || ch === "'") { quote = ch; out += ch; }
      else if (ch === '(') { paren++; out += ch; }
      else if (ch === ')') { if (paren > 0) paren--; out += ch; }
      else if (ch === ';' && paren === 0) break;
      else out += ch;
    }
  }
  return out.trim();
}
function extractFontFaces(cssText, localFonts = studioFonts, warnOnce = () => {}) {
  const stripped = String(cssText || '').replace(/\/\*[\s\S]*?\*\//g, '');
  const fonts = {};
  const inlineRules = [];
  let fontCount = 0, fontBytes = 0;
  const re = /@font-face\s*\{([^}]*)\}/gi;
  let m;
  while ((m = re.exec(stripped)) !== null) {
    const body = m[1] || '';
    const famRaw = extractCssDecl(body, 'font-family');
    const srcVal = extractCssDecl(body, 'src');
    if (!famRaw || !srcVal) continue;
    const family = sanitizeFontFamily(famRaw.split(',')[0]);
    if (!family) continue;
    const urls = [...srcVal.matchAll(/url\(\s*(?:"([^"]*)"|'([^']*)'|([^)\s]+))\s*\)/gi)]
      .map(u => (u[1] ?? u[2] ?? u[3] ?? '').trim())
      .filter(Boolean);
    if (!urls.length) continue;

    let resolvedB64 = null;
    let resolvedMime = 'font/ttf';
    for (const u of urls) {
      if (/^https?:\/\//i.test(u)) {
        warnOnce(`Remote font URL in @font-face ("${family}") is not fetched on Android — use a data: URL or drop a .ttf/.otf file`);
        continue;
      }
      if (/^data:/i.test(u)) {
        if (/^data:\s*font\/woff2?|^data:\s*application\/(?:x-)?font-woff/i.test(u)) {
          warnOnce(`Font "${family}" is WOFF/WOFF2 — Android Skia requires .ttf or .otf`);
          continue;
        }
        const clean = normalizeFontBase64(u);
        if (!clean) { warnOnce(`Invalid data: URL in @font-face ("${family}")`); continue; }
        const decBytes = base64DecodedBytes(clean);
        if (decBytes > VWGT2_LIMITS.maxFontBytes) {
          warnOnce(`Font "${family}" (${(decBytes / 1024).toFixed(0)} KB) exceeds ${(VWGT2_LIMITS.maxFontBytes / 1024).toFixed(0)} KB per-font cap`);
          continue;
        }
        try {
          const rawBytes = base64ToBytes(clean);
          const fmt = detectFontFormat(rawBytes);
          if (fmt === 'woff' || fmt === 'woff2') {
            warnOnce(`Font "${family}" is WOFF/WOFF2 — Android Skia requires .ttf or .otf`);
            continue;
          }
          resolvedB64 = clean;
          resolvedMime = fontMimeForFormat(fmt);
          break;
        } catch {
          warnOnce(`Could not decode base64 font "${family}"`);
        }
      } else {
        const hit = lookupStudioFont(u, family, localFonts);
        if (hit && hit.b64) {
          resolvedB64 = hit.b64;
          resolvedMime = hit.mime || 'font/ttf';
          break;
        } else if (/\.woff2?(?:$|\?)/i.test(u)) {
          warnOnce(`Font "${family}" is WOFF/WOFF2 — Android Skia requires .ttf or .otf`);
        } else {
          warnOnce(`Local font "${u}" not loaded — click "+ Font" or drop the .ttf/.otf file onto the editor`);
        }
      }
    }
    if (!resolvedB64) continue;
    const decLen = base64DecodedBytes(resolvedB64);
    if (decLen > VWGT2_LIMITS.maxFontBytes) {
      warnOnce(`Font "${family}" exceeds ${(VWGT2_LIMITS.maxFontBytes / 1024).toFixed(0)} KB per-font cap`);
      continue;
    }
    if (!fonts[family]) {
      if (fontCount >= VWGT2_LIMITS.maxFonts) {
        warnOnce(`Hit ${VWGT2_LIMITS.maxFonts}-font limit — skipping "${family}"`);
        continue;
      }
      if (fontBytes + decLen > VWGT2_LIMITS.maxTotalFontBytes) {
        warnOnce(`Total embedded fonts exceed ${(VWGT2_LIMITS.maxTotalFontBytes / 1024 / 1024).toFixed(0)} MB cap`);
        continue;
      }
      fonts[family] = resolvedB64;
      fontCount++;
      fontBytes += decLen;
      inlineRules.push(`@font-face { font-family: "${family.replace(/["\\]/g, '')}"; src: url("data:${resolvedMime};base64,${resolvedB64}"); }`);
    }
  }
  return { fonts, fontCount, fontBytes, inlineCss: inlineRules.join('\n') };
}
function resolveCompiledFontFamily(csFontFamily, embeddedFontNames) {
  const embedded = Array.isArray(embeddedFontNames) ? embeddedFontNames : [];
  if (embedded.length > 0 && csFontFamily) {
    const byLow = new Map(embedded.map(n => [n.toLowerCase(), n]));
    for (const part of String(csFontFamily).split(',')) {
      const clean = sanitizeFontFamily(part);
      if (clean && byLow.has(clean.toLowerCase())) return byLow.get(clean.toLowerCase());
    }
  }
  const fam = String(csFontFamily || '').toLowerCase();
  if (fam.includes('condensed')) return 'condensed';
  if (fam.includes('mono') || fam.includes('menlo') || fam.includes('consolas')) return 'mono';
  if (fam.includes('serif') && !fam.includes('sans')) return 'serif';
  return 'sans';
}
function ensureDocumentFontsLoaded(targetDoc) {
  if (typeof FontFace !== 'function' || typeof document === 'undefined' || !document.fonts) return;
  const fonts = targetDoc?.fonts;
  if (!fonts || typeof fonts !== 'object') return;
  for (const [family, b64] of Object.entries(fonts)) {
    const clean = normalizeFontBase64(b64);
    if (!clean) continue;
    const key = family + ':' + clean.length + ':' + clean.slice(0, 24) + ':' + clean.slice(-16);
    if (_loadedWebFonts.has(key)) continue;
    _loadedWebFonts.set(key, 'loading');
    try {
      const bytes = base64ToBytes(clean);
      const ff = new FontFace(family, bytes);
      ff.load().then(loaded => {
        document.fonts.add(loaded);
        _loadedWebFonts.set(key, loaded);
        renderNativeCanvas();
      }).catch(() => {
        _loadedWebFonts.set(key, 'error');
      });
    } catch {
      _loadedWebFonts.set(key, 'error');
    }
  }
}
const simScrollOffsets = {};
let renderedScrollBoxes = [];
const simPagerPages = {};
let renderPagerSlotSeq = 0;
let activeRenderPagerSlot = -1;
let pagerAnimRafId = 0;

function parsePagerInterval(pagerAttr, intervalAttr) {
  const rawInt = intervalAttr !== null && intervalAttr !== undefined && String(intervalAttr).trim() !== '' ? String(intervalAttr).trim().toLowerCase() : null;
  const rawPager = pagerAttr !== null && pagerAttr !== undefined && String(pagerAttr).trim() !== '' ? String(pagerAttr).trim().toLowerCase() : null;
  const chosen = rawInt !== null ? rawInt : rawPager;
  if (chosen === 'manual' || chosen === 'tap' || chosen === 'off' || chosen === '0') return 0;
  const n = parseInt(chosen || '', 10);
  if (!Number.isFinite(n)) return VWGT2_LIMITS.defaultPagerMs;
  if (n <= 0) return 0;
  return Math.max(VWGT2_LIMITS.minPagerMs, Math.min(VWGT2_LIMITS.maxPagerMs, n));
}
function parsePagerTransition(raw) {
  const s = String(raw || '').trim().toLowerCase();
  if (s === 'slide' || s === 'push') return 'slide';
  if (s === 'flip' || s === 'card' || s === 'turn') return 'flip';
  return 'fade';
}
function computeNextPagerPage(curPage, pageCount, targetRaw) {
  if (pageCount <= 1) return 0;
  const cur = ((curPage % pageCount) + pageCount) % pageCount;
  const cmd = String(targetRaw || '').trim().toLowerCase();
  if (!cmd || cmd === 'next' || cmd === '+1' || cmd === '+') return (cur + 1) % pageCount;
  if (cmd === 'prev' || cmd === 'previous' || cmd === '-1' || cmd === '-') return (cur - 1 + pageCount) % pageCount;
  const idx = parseInt(cmd, 10);
  if (Number.isFinite(idx)) return Math.max(0, Math.min(pageCount - 1, idx));
  return (cur + 1) % pageCount;
}
function collectDocPagers(node, out = []) {
  if (!node || typeof node !== 'object') return out;
  if (node.type === 'overlap' && node.pager) {
    const pages = (node.children || []).slice(0, VWGT2_LIMITS.maxPagerPages);
    if (pages.length > 0) {
      out.push({
        slot: out.length,
        id: node.id || '',
        name: node.name || '',
        pageCount: pages.length,
        interval: parsePagerInterval(null, node.interval),
        transition: parsePagerTransition(node.transition)
      });
    }
    return out;
  }
  if (Array.isArray(node.children)) {
    for (const c of node.children) collectDocPagers(c, out);
  }
  return out;
}
function resolveDocPagerTarget(slotQuery, fallbackSlot = 0) {
  const pagers = collectDocPagers(doc && doc.root);
  if (!pagers.length) return null;
  const q = String(slotQuery || '').trim();
  if (!q) return pagers.find(p => p.slot === fallbackSlot) || pagers[0];
  if (/^\d+$/.test(q)) {
    const idx = parseInt(q, 10);
    return pagers.find(p => p.slot === idx) || null;
  }
  const ql = q.toLowerCase();
  return pagers.find(p => p.id.toLowerCase() === ql || p.name.toLowerCase() === ql) || null;
}
function kickPagerAnimLoop() {
  if (typeof requestAnimationFrame !== 'function' || pagerAnimRafId) return;
  const tick = () => {
    pagerAnimRafId = 0;
    const now = Date.now();
    const stillAnimating = Object.values(simPagerPages).some(s => s && s.animStart && (now - s.animStart) < 340);
    renderNativeCanvas();
    if (stillAnimating) pagerAnimRafId = requestAnimationFrame(tick);
  };
  pagerAnimRafId = requestAnimationFrame(tick);
}
function renderPagerPreview(ctx, layer, pages, x, y, iw, ih, myTopId, mergedGlobals) {
  const slot = renderPagerSlotSeq++;
  const interval = parsePagerInterval(null, layer.interval);
  const transition = parsePagerTransition(layer.transition);
  const now = Date.now();
  const st = simPagerPages[slot] || { page: 0, prevPage: 0, animStart: 0, epoch: 0 };
  const animDur = transition === 'fade' ? 320 : (transition === 'slide' ? 260 : 300);
  let curIdx = ((st.page || 0) % pages.length + pages.length) % pages.length;
  let prevIdx = curIdx;
  let prog = 1;
  if (st.animStart && (now - st.animStart) < animDur) {
    prevIdx = ((st.prevPage || 0) % pages.length + pages.length) % pages.length;
    prog = Math.max(0, Math.min(1, (now - st.animStart) / animDur));
  } else if (interval > 0) {
    const elapsed = Math.max(0, now - (st.epoch || 0));
    const steps = Math.floor(elapsed / interval);
    curIdx = ((st.page || 0) + steps) % pages.length;
    const within = elapsed - steps * interval;
    if (steps > 0 && within < animDur) {
      prevIdx = (curIdx - 1 + pages.length) % pages.length;
      prog = within / animDur;
    }
  }
  const prevSlot = activeRenderPagerSlot;
  activeRenderPagerSlot = slot;
  if (prog >= 1 || prevIdx === curIdx) {
    drawLayer(ctx, pages[curIdx], x, y, iw, ih, myTopId, mergedGlobals);
  } else if (transition === 'slide') {
    const e = 1 - Math.pow(1 - prog, 2);
    ctx.save();
    ctx.beginPath(); ctx.rect(x, y, iw, ih); ctx.clip();
    ctx.save(); ctx.globalAlpha *= (1 - 0.75 * e); ctx.translate(-e * iw, 0);
    drawLayer(ctx, pages[prevIdx], x, y, iw, ih, myTopId, mergedGlobals);
    ctx.restore();
    ctx.save(); ctx.globalAlpha *= (0.25 + 0.75 * e); ctx.translate((1 - e) * iw, 0);
    drawLayer(ctx, pages[curIdx], x, y, iw, ih, myTopId, mergedGlobals);
    ctx.restore();
    ctx.restore();
  } else if (transition === 'flip') {
    const cx = x + iw / 2, cy = y + ih / 2;
    ctx.save();
    ctx.translate(cx, cy);
    if (prog < 0.5) {
      const k = prog * 2;
      ctx.scale(Math.max(0.01, 1 - k), 1 - 0.06 * k);
      ctx.translate(-cx, -cy);
      drawLayer(ctx, pages[prevIdx], x, y, iw, ih, myTopId, mergedGlobals);
    } else {
      const k = (prog - 0.5) * 2;
      ctx.scale(Math.max(0.01, k), 0.94 + 0.06 * k);
      ctx.translate(-cx, -cy);
      drawLayer(ctx, pages[curIdx], x, y, iw, ih, myTopId, mergedGlobals);
    }
    ctx.restore();
  } else {
    ctx.save(); ctx.globalAlpha *= (1 - prog);
    drawLayer(ctx, pages[prevIdx], x, y, iw, ih, myTopId, mergedGlobals);
    ctx.restore();
    ctx.save(); ctx.globalAlpha *= prog;
    drawLayer(ctx, pages[curIdx], x, y, iw, ih, myTopId, mergedGlobals);
    ctx.restore();
  }
  activeRenderPagerSlot = prevSlot;
}
function normalizeLiveTimerKey(raw) {
  return String(raw || '').trim().toLowerCase().replace(/[^a-z0-9_-]/g, '').slice(0, 64);
}
function shouldEnableRepeatScroll(scrollAttr, overflowCss, overflowYCss) {
  if (scrollAttr === 'false') return false;
  if (scrollAttr !== null && scrollAttr !== undefined) return true;
  const ov = String(overflowCss || '').toLowerCase();
  const ovy = String(overflowYCss || '').toLowerCase();
  return ov === 'scroll' || ov === 'auto' || ovy === 'scroll' || ovy === 'auto';
}
function getSimTimerStatus(key) {
  const k = normalizeLiveTimerKey(key);
  const st = sim.timerState && sim.timerState[k];
  if (!st) return { running: false, remMs: 0, state: 'IDLE' };
  const now = Date.now();
  if (st.running && st.targetMs > now) return { running: true, remMs: st.targetMs - now, state: 'RUNNING' };
  if (!st.running && st.remainingMs > 0) return { running: false, remMs: st.remainingMs, state: 'PAUSED' };
  return { running: false, remMs: 0, state: 'IDLE' };
}
function formatSimTimer(key) {
  const k = normalizeLiveTimerKey(key);
  const st = getSimTimerStatus(k);
  if (st.remMs > 0) {
    const sec = Math.ceil(st.remMs / 1000);
    const h = Math.floor(sec / 3600), m = Math.floor((sec % 3600) / 60), s = sec % 60;
    const pad2 = v => String(v).padStart(2, '0');
    return h > 0 ? `${h}:${pad2(m)}:${pad2(s)}` : `${pad2(m)}:${pad2(s)}`;
  }
  return (sim.timers && sim.timers[k]) ?? '25:00';
}
function docHasLiveMotion(node) {
  if (!node || typeof node !== 'object') return false;
  if (node.type === 'clock' && (node.live || node.showSec)) return true;
  if (node.type === 'text' && node.liveTimer) return true;
  if (node.type === 'overlap' && node.pager && Array.isArray(node.children) && node.children.length >= 2) {
    if (parsePagerInterval(null, node.interval) > 0) return true;
    const now = Date.now();
    if (Object.values(simPagerPages).some(s => s && s.animStart && (now - s.animStart) < 340)) return true;
  }
  if (node.type === 'shader' && isKnownShaderName(node.shader)) return true;
  if (node.type === 'particles') return true;
  if (Array.isArray(node.children)) return node.children.some(docHasLiveMotion);
  return false;
}

// ---- Built-in Live GPU Shaders (shared math with Android AGSL RuntimeShader) ----
const SHADER_DEFS = {
  'aurora':        { id: 'aurora',        defaults: ['#06101F', '#10B981', '#38BDF8', '#818CF8'], translucent: false, fallbackMode: 'linear', fallbackAngle: 160, fallbackAlpha: 1.0 },
  'liquid-metal':  { id: 'liquid-metal',  defaults: ['#0B1120', '#64748B', '#E2E8F0', '#38BDF8'], translucent: false, fallbackMode: 'linear', fallbackAngle: 135, fallbackAlpha: 1.0 },
  'mesh-gradient': { id: 'mesh-gradient', defaults: ['#1E1B4B', '#EC4899', '#38BDF8', '#F59E0B'], translucent: false, fallbackMode: 'radial', fallbackAngle: 125, fallbackAlpha: 1.0 },
  'glass':         { id: 'glass',         defaults: ['#FFFFFF', '#BAE6FD', '#E0E7FF', '#0F172A'], translucent: true,  fallbackMode: 'linear', fallbackAngle: 140, fallbackAlpha: 0.28 },
  'grain':         { id: 'grain',         defaults: ['#F8FAFC', '#1E293B', '#F59E0B', '#000000'], translucent: true,  fallbackMode: 'radial', fallbackAngle: 180, fallbackAlpha: 0.14 },
  'ripple':        { id: 'ripple',        defaults: ['#081020', '#38BDF8', '#818CF8', '#F472B6'], translucent: false, fallbackMode: 'radial', fallbackAngle: 135, fallbackAlpha: 1.0 },
  'starfield':     { id: 'starfield',     defaults: ['#030712', '#E2E8F0', '#38BDF8', '#FDE68A'], translucent: false, fallbackMode: 'radial', fallbackAngle: 150, fallbackAlpha: 1.0 },
  'nebula':        { id: 'nebula',        defaults: ['#070414', '#7C3AED', '#EC4899', '#38BDF8'], translucent: false, fallbackMode: 'radial', fallbackAngle: 130, fallbackAlpha: 1.0 },
  'plasma':        { id: 'plasma',        defaults: ['#0F172A', '#06B6D4', '#A855F7', '#F43F5E'], translucent: false, fallbackMode: 'linear', fallbackAngle: 120, fallbackAlpha: 1.0 },
  'dynamic-sky':   { id: 'dynamic-sky',   defaults: ['#0B1026', '#F97316', '#38BDF8', '#FEF08A'], translucent: false, fallbackMode: 'linear', fallbackAngle: 180, fallbackAlpha: 1.0 },
  'rain-glass':    { id: 'rain-glass',    defaults: ['#E0F2FE', '#38BDF8', '#FFFFFF', '#0F172A'], translucent: true,  fallbackMode: 'linear', fallbackAngle: 150, fallbackAlpha: 0.32 },
  'chromatic':     { id: 'chromatic',     defaults: ['#FF3B30', '#34C759', '#007AFF', '#FFFFFF'], translucent: true,  fallbackMode: 'linear', fallbackAngle: 90,  fallbackAlpha: 1.0 }
};
const BUILTIN_SHADER_NAMES = Object.keys(SHADER_DEFS);
const SHADER_GLSL_BODIES = {
  'aurora': `
float hash21(vec2 p) {
  p = fract(p * vec2(234.34, 435.345));
  p += dot(p, p + 34.23);
  return fract(p.x * p.y);
}
float vnoise(vec2 p) {
  vec2 i = floor(p); vec2 f = fract(p); vec2 u = f * f * (3.0 - 2.0 * f);
  return mix(mix(hash21(i), hash21(i + vec2(1.0, 0.0)), u.x), mix(hash21(i + vec2(0.0, 1.0)), hash21(i + vec2(1.0, 1.0)), u.x), u.y);
}
vec4 shade(vec2 fragCoord) {
  vec2 res = max(uResolution, vec2(1.0, 1.0));
  vec2 uv = fragCoord / res;
  float t = uTime * uSpeed * 0.45;
  float dayWarm = sin(uDayPhase * 6.2831853 - 1.5707963) * 0.5 + 0.5;
  vec3 sky = mix(uColor0.rgb * 0.72, uColor0.rgb * 1.18, uv.y * 0.8 + dayWarm * 0.25);
  vec2 p = vec2((uv.x - 0.5) * uScale * 2.2 + uTilt.x * 0.35, uv.y);
  vec3 glow = vec3(0.0);
  for (int i = 0; i < 3; i++) {
    float fi = float(i);
    float shift = t * (0.65 + fi * 0.22) + fi * 2.1;
    float wave = sin(p.x * (1.8 + fi * 0.7) + shift + vnoise(vec2(p.x * 1.6 + fi, t * 0.35)) * 2.4);
    float bandY = 0.28 + fi * 0.14 + wave * (0.09 + uAudio * 0.04) + uTilt.y * 0.08;
    float curtain = exp(-abs(uv.y - bandY) * (9.5 - fi * 1.4)) * smoothstep(0.95, 0.08, uv.y);
    float shimmer = 0.65 + 0.35 * vnoise(vec2(p.x * 5.0 + shift, uv.y * 3.0 - t * 0.8));
    float bandVal = curtain * shimmer * (0.85 + uSpectrum.x * 0.45 + uSpectrum.y * 0.3);
    vec3 bandCol = i == 0 ? uColor1.rgb : (i == 1 ? uColor2.rgb : uColor3.rgb);
    glow += bandCol * bandVal;
  }
  float touchGlow = exp(-distance(uv, uTouch) * 5.0) * exp(-uTouchAge * 1.6) * 0.55;
  glow += uColor2.rgb * touchGlow;
  vec2 starUv = uv * vec2(42.0, 72.0);
    vec2 starGrid = floor(starUv);
    float starDot = smoothstep(0.14, 0.0, distance(fract(starUv), vec2(0.5)));
  float starSeed = hash21(starGrid);
  float star = step(0.992, starSeed) * starDot * (0.55 + 0.45 * sin(uTime * 2.5 + starSeed * 40.0)) * smoothstep(0.65, 0.05, uv.y);
  vec3 col = clamp(sky + glow * (0.62 * uIntensity) + vec3(0.9, 0.95, 1.0) * star * 0.45, 0.0, 1.0);
  return vec4(col, 1.0);
}`,
  'liquid-metal': `
float lmHash(vec2 p) { p = fract(p * vec2(127.1, 311.7)); p += dot(p, p + 19.19); return fract(p.x * p.y); }
float lmNoise(vec2 p) {
  vec2 i = floor(p); vec2 f = fract(p); vec2 u = f * f * (3.0 - 2.0 * f);
  return mix(mix(lmHash(i), lmHash(i + vec2(1.0, 0.0)), u.x), mix(lmHash(i + vec2(0.0, 1.0)), lmHash(i + vec2(1.0, 1.0)), u.x), u.y);
}
float lmHeight(vec2 p, float t, vec2 touchUv, float touchAge, float audio) {
  vec2 q = vec2(lmNoise(p + vec2(t * 0.35, -t * 0.25)), lmNoise(p + vec2(-t * 0.28 + 4.1, t * 0.31)));
  vec2 r = p + q * 1.85;
  float h = lmNoise(r * 1.35 + vec2(t * 0.2, t * 0.15)) * 0.6 + lmNoise(r * 2.7 - vec2(t * 0.3, 0.0)) * 0.3;
  float td = length(p - touchUv);
  float pulse = sin(td * 16.0 - touchAge * 10.0) * exp(-td * 2.6) * exp(-touchAge * 1.7) * 0.32;
  return h + pulse + sin(p.x * 5.0 + t * 2.5) * audio * 0.05;
}
vec4 shade(vec2 fragCoord) {
  vec2 res = max(uResolution, vec2(1.0, 1.0));
  vec2 uv = fragCoord / res;
  float aspect = res.x / res.y;
  vec2 p = vec2((uv.x - 0.5) * aspect, uv.y - 0.5) * (2.6 * uScale);
  vec2 touchP = vec2((uTouch.x - 0.5) * aspect, uTouch.y - 0.5) * (2.6 * uScale);
  float t = uTime * uSpeed * 0.7;
  float eps = 0.035;
  float h0 = lmHeight(p, t, touchP, uTouchAge, uAudio);
  float hx = lmHeight(p + vec2(eps, 0.0), t, touchP, uTouchAge, uAudio);
  float hy = lmHeight(p + vec2(0.0, eps), t, touchP, uTouchAge, uAudio);
  vec3 nrm = normalize(vec3((h0 - hx) * (4.2 * uIntensity), (h0 - hy) * (4.2 * uIntensity), 0.38));
  vec3 lightDir = normalize(vec3(0.45 + uTilt.x * 0.85, -0.35 + uTilt.y * 0.85, 0.82));
  vec3 halfVec = normalize(lightDir + vec3(0.0, 0.0, 1.0));
  float diff = clamp(dot(nrm, lightDir), 0.0, 1.0);
  float spec = pow(max(dot(nrm, halfVec), 0.0001), 22.0);
  float fresnel = pow(max(1.0 - max(nrm.z, 0.0), 0.0001), 2.4);
  float dayShift = 0.85 + 0.15 * sin(uDayPhase * 6.2831853);
  vec3 col = mix(uColor0.rgb, uColor1.rgb, smoothstep(0.15, 0.85, diff * 0.75 + h0 * 0.45));
  col = mix(col, uColor2.rgb, clamp(spec * 1.15 * uIntensity, 0.0, 1.0));
  col += uColor3.rgb * fresnel * (0.45 + uSpectrum.z * 0.35) * uIntensity * dayShift;
  return vec4(clamp(col, 0.0, 1.0), 1.0);
}`,
  'mesh-gradient': `
vec4 shade(vec2 fragCoord) {
  vec2 res = max(uResolution, vec2(1.0, 1.0));
  vec2 uv = fragCoord / res;
  float t = uTime * uSpeed * 0.38;
  vec2 wUv = uv;
  wUv.x += sin(uv.y * 3.1 * uScale + t + uDayPhase * 1.5707963) * 0.06 * uIntensity;
  wUv.y += cos(uv.x * 2.9 * uScale - t * 0.85) * 0.06 * uIntensity;
  vec2 p0 = vec2(0.24 + 0.20 * sin(t * 0.8 + 0.2) + uTilt.x * 0.12, 0.24 + 0.18 * cos(t * 0.65) + uTilt.y * 0.12);
  vec2 p1 = vec2(0.76 + 0.18 * cos(t * 0.7 + 1.4) - uTilt.x * 0.10, 0.28 + 0.20 * sin(t * 0.85 + 0.8) + uTilt.y * 0.10);
  vec2 p2 = vec2(0.28 + 0.20 * cos(t * 0.6 + 2.6) + uTilt.x * 0.08, 0.76 + 0.18 * sin(t * 0.75 + 1.9) - uTilt.y * 0.10);
  vec2 p3 = vec2(0.74 + 0.18 * sin(t * 0.72 + 3.8) - uTilt.x * 0.12, 0.74 + 0.20 * cos(t * 0.62 + 2.5) - uTilt.y * 0.12);
  float sh = 2.4 * uScale;
  float w0 = exp(-dot(wUv - p0, wUv - p0) * (sh - uSpectrum.x * 0.45));
  float w1 = exp(-dot(wUv - p1, wUv - p1) * (sh - uSpectrum.y * 0.45));
  float w2 = exp(-dot(wUv - p2, wUv - p2) * (sh - uSpectrum.z * 0.45));
  float w3 = exp(-dot(wUv - p3, wUv - p3) * (sh - uSpectrum.w * 0.45));
  vec3 col = (uColor0.rgb * w0 + uColor1.rgb * w1 + uColor2.rgb * w2 + uColor3.rgb * w3) / max(w0 + w1 + w2 + w3, 0.0001);
  float touchLift = exp(-distance(uv, uTouch) * 4.5) * exp(-uTouchAge * 1.4) * 0.22 * uIntensity;
  col = mix(col, uColor2.rgb * 1.15, clamp(touchLift + uAudio * 0.08, 0.0, 0.55));
  return vec4(clamp(col, 0.0, 1.0), 1.0);
}`,
  'glass': `
float glHash(vec2 p) { p = fract(p * vec2(123.34, 456.21)); p += dot(p, p + 45.32); return fract(p.x * p.y); }
vec4 shade(vec2 fragCoord) {
  vec2 res = max(uResolution, vec2(1.0, 1.0));
  vec2 uv = fragCoord / res;
  float t = uTime * uSpeed * 0.5;
  float edge = min(min(uv.x, 1.0 - uv.x), min(uv.y, 1.0 - uv.y));
  float rim = smoothstep(0.14, 0.0, edge);
  float diag = uv.x * 0.72 + uv.y * 0.55 - 0.55 + uTilt.x * 0.38 + uTilt.y * 0.26;
  float sweep = exp(-pow(max(abs(diag - sin(t * 0.6) * 0.14), 0.0001), 1.6) * (9.0 * uScale));
  float caustic = sin((uv.x * 7.5 + uv.y * 5.0) * uScale + t * 1.4 + uTilt.x * 2.0) * 0.5 + 0.5;
  float causticBand = pow(max(caustic, 0.0001), 4.0) * 0.22;
  float frost = (glHash(floor(fragCoord * 0.65)) - 0.5) * 0.09;
  float touchSheen = exp(-distance(uv, uTouch) * 5.5) * exp(-uTouchAge * 1.8) * 0.35;
  float dayTint = sin(uDayPhase * 6.2831853) * 0.5 + 0.5;
  vec3 tint = mix(uColor1.rgb, uColor2.rgb, clamp(uv.x * 0.65 + dayTint * 0.35, 0.0, 1.0));
  vec3 col = clamp(mix(uColor3.rgb, tint, 0.62) + uColor0.rgb * (sweep * 0.52 + causticBand + rim * 0.48 + touchSheen + uAudio * 0.12) + frost, 0.0, 1.0);
  float a = clamp((0.20 + rim * 0.24 + sweep * 0.22 + causticBand * 0.35 + touchSheen * 0.25) * uIntensity, 0.06, 0.82);
  return vec4(col * a, a);
}`,
  'grain': `
float grHash(vec2 p) { p = fract(p * vec2(443.897, 441.423)); p += dot(p, p + 19.19); return fract(p.x * p.y); }
vec4 shade(vec2 fragCoord) {
  vec2 res = max(uResolution, vec2(1.0, 1.0));
  vec2 uv = fragCoord / res;
  float frame = floor(uTime * max(uSpeed, 0.1) * 24.0);
  vec2 cell = floor(fragCoord / max(uScale * 0.85, 0.35));
  float n1 = grHash(cell + vec2(frame * 17.3, frame * 9.1));
  float n2 = grHash(cell * 0.5 + vec2(-frame * 11.7, frame * 23.4));
  float grain = n1 * 0.68 + n2 * 0.32;
  float vig = smoothstep(0.35, 1.38, length((uv - 0.5) * 2.0 + uTilt * 0.15));
  float warm = sin(uDayPhase * 6.2831853) * 0.5 + 0.5;
  vec3 hiCol = mix(uColor0.rgb, uColor2.rgb, warm * 0.35 + uAudio * 0.2);
  vec3 col = clamp(mix(uColor1.rgb, hiCol, grain), 0.0, 1.0);
  float touchBurst = exp(-distance(uv, uTouch) * 4.5) * exp(-uTouchAge * 2.0) * 0.16;
  float a = clamp((0.12 + vig * 0.24 + abs(grain - 0.5) * 0.28 + touchBurst) * uIntensity, 0.03, 0.72);
  return vec4(col * a, a);
}`,
  'ripple': `
vec4 shade(vec2 fragCoord) {
  vec2 res = max(uResolution, vec2(1.0, 1.0));
  vec2 uv = fragCoord / res;
  float aspect = res.x / res.y;
  vec2 p = vec2((uv.x - 0.5) * aspect, uv.y - 0.5);
  vec2 tp = vec2((uTouch.x - 0.5) * aspect, uTouch.y - 0.5);
  float t = uTime * uSpeed;
  float dTouch = length(p - tp);
  float radius = uTouchAge * 0.52 * max(uSpeed, 0.35);
  float ringDiff = (dTouch - radius) * 5.2;
  float packet = exp(-(ringDiff * ringDiff)) * exp(-uTouchAge * 0.85);
  float touchWave = sin((dTouch * 28.0 * uScale) - uTouchAge * 12.0) * packet;
  float dAmb = length(p - vec2(uTilt.x * 0.14, uTilt.y * 0.14));
  float ambWave = sin(dAmb * (16.0 * uScale) - t * 2.4) * exp(-dAmb * 1.45) * (0.42 + uAudio * 0.55 + uSpectrum.x * 0.35);
  float w = (touchWave * 1.25 + ambWave * 0.72) * uIntensity;
  float crest = smoothstep(0.05, 0.85, w);
  float trough = smoothstep(-0.05, -0.85, w);
  float dayMix = 0.5 + 0.5 * sin(uDayPhase * 6.2831853);
  vec3 col = mix(uColor0.rgb, uColor0.rgb * 1.25 + uColor2.rgb * 0.12, dayMix * 0.5 + (1.0 - uv.y) * 0.35);
  col = mix(col, uColor1.rgb, clamp(crest * 0.85, 0.0, 1.0));
  col += uColor3.rgb * pow(max(crest, 0.0001), 3.0) * 0.65;
  col = mix(col, uColor2.rgb * 0.55, clamp(trough * 0.55, 0.0, 0.65));
  return vec4(clamp(col, 0.0, 1.0), 1.0);
}`,
  'starfield': `
float sfHash(vec2 p) { p = fract(p * vec2(234.34, 435.345)); p += dot(p, p + 34.23); return fract(p.x * p.y); }
vec4 shade(vec2 fragCoord) {
  vec2 res = max(uResolution, vec2(1.0, 1.0));
  vec2 uv = fragCoord / res;
  float t = uTime * uSpeed * 0.3;
  vec3 col = mix(uColor0.rgb * 0.6, uColor0.rgb, uv.y * 0.7 + 0.15);
  // Three parallax star layers drifting at different speeds
  for (int i = 0; i < 3; i++) {
    float fi = float(i);
    float depth = 0.4 + fi * 0.35;
    vec2 sp = uv * (18.0 + fi * 14.0) * uScale + vec2(t * depth * 2.0 + uTilt.x * fi * 0.8, t * depth + uTilt.y * fi * 0.5);
    vec2 cell = floor(sp);
    vec2 f = fract(sp) - 0.5;
    float seed = sfHash(cell + fi * 17.0);
    float star = step(0.82 - fi * 0.06, seed) * (1.0 - smoothstep(0.0, 0.22, length(f)));
    float twinkle = 0.55 + 0.45 * sin(uTime * (1.5 + fi) + seed * 40.0);
    vec3 starCol = i == 0 ? uColor2.rgb : (i == 1 ? uColor3.rgb : vec3(0.9, 0.95, 1.0));
    col += starCol * star * twinkle * (0.5 + uSpectrum.x * 0.3 + uAudio * 0.2) * (0.4 + fi * 0.3);
  }
  // Touch creates a brief supernova burst
  float td = distance(uv, uTouch);
  float burst = exp(-td * 6.0) * exp(-uTouchAge * 2.2) * 0.8;
  col += uColor3.rgb * burst * uIntensity;
  // Nebula haze near the bottom
  float haze = smoothstep(0.3, 1.0, uv.y) * 0.18 * uIntensity;
  col = mix(col, uColor1.rgb, haze);
  return vec4(clamp(col, 0.0, 1.0), 1.0);
}`,
  'nebula': `
float nbHash(vec2 p) { p = fract(p * vec2(127.1, 311.7)); p += dot(p, p + 19.19); return fract(p.x * p.y); }
float nbNoise(vec2 p) {
  vec2 i = floor(p); vec2 f = fract(p); vec2 u = f * f * (3.0 - 2.0 * f);
  return mix(mix(nbHash(i), nbHash(i + vec2(1.0, 0.0)), u.x), mix(nbHash(i + vec2(0.0, 1.0)), nbHash(i + vec2(1.0, 1.0)), u.x), u.y);
}
vec4 shade(vec2 fragCoord) {
  vec2 res = max(uResolution, vec2(1.0, 1.0));
  vec2 uv = fragCoord / res;
  float t = uTime * uSpeed * 0.15;
  vec2 p = uv * 3.0 * uScale + vec2(t + uTilt.x * 0.3, -t * 0.6 + uTilt.y * 0.2);
  // Domain-warped fbm for cloudy nebula structures
  vec2 q = vec2(nbNoise(p), nbNoise(p + vec2(5.2, 1.3)));
  vec2 r = vec2(nbNoise(p + 2.5 * q + vec2(1.7, 9.2) + t * 0.3), nbNoise(p + 2.5 * q + vec2(8.3, 2.8) - t * 0.2));
  float f = nbNoise(p + 3.0 * r);
  float f2 = nbNoise(p * 2.0 + 4.0 * r + t * 0.1);
  vec3 col = mix(uColor0.rgb, uColor1.rgb, clamp(f * f * 2.2, 0.0, 1.0));
  col = mix(col, uColor2.rgb, clamp(f2 * f2 * 1.8 * uIntensity, 0.0, 0.85));
  col = mix(col, uColor3.rgb, clamp(length(q) * 0.35 * uIntensity, 0.0, 0.5));
  // Bright core stars
  vec2 sp = uv * 28.0 * uScale;
  float starSeed = nbHash(floor(sp));
  float star = step(0.965, starSeed) * (1.0 - smoothstep(0.0, 0.3, length(fract(sp) - 0.5)));
  col += vec3(0.85, 0.9, 1.0) * star * (0.4 + 0.6 * sin(uTime * 2.0 + starSeed * 30.0)) * 0.5;
  // Touch sends a shockwave through the cloud
  float td = distance(uv, uTouch);
  float shock = sin(td * 20.0 - uTouchAge * 8.0) * exp(-td * 3.0) * exp(-uTouchAge * 1.5) * 0.3;
  col += uColor2.rgb * shock * uIntensity;
  col *= 0.85 + uAudio * 0.3 + uSpectrum.y * 0.15;
  return vec4(clamp(col, 0.0, 1.0), 1.0);
}`,
  'plasma': `
vec4 shade(vec2 fragCoord) {
  vec2 res = max(uResolution, vec2(1.0, 1.0));
  vec2 uv = fragCoord / res;
  float aspect = res.x / res.y;
  vec2 p = vec2((uv.x - 0.5) * aspect, uv.y - 0.5) * (3.0 * uScale);
  float t = uTime * uSpeed * 0.8;
  // Classic sine-field plasma
  float v = sin(p.x * 3.0 + t);
  v += sin((p.y * 3.0 + t) * 0.5);
  v += sin((p.x + p.y) * 2.0 + t * 0.7);
  vec2 cp = p + 1.5 * vec2(sin(p.x * 2.0 + t * 0.5), cos(p.y * 2.0 + t * 0.4));
  v += sin(sqrt(cp.x * cp.x + cp.y * cp.y) * 4.0 - t * 1.2);
  v *= 0.25;
  float v2 = sin(p.x * 5.0 - t * 1.3 + sin(p.y * 3.0 + t)) * 0.5 + 0.5;
  vec3 col = mix(uColor0.rgb, uColor1.rgb, clamp(v + 0.5, 0.0, 1.0));
  col = mix(col, uColor2.rgb, clamp(v2 * uIntensity * 0.7, 0.0, 1.0));
  col = mix(col, uColor3.rgb, clamp(pow(max(v + 0.5, 0.0001), 3.0) * uIntensity, 0.0, 0.8));
  // Audio pumps the plasma brightness
  col *= 0.8 + uAudio * 0.4 + uSpectrum.x * 0.2;
  // Touch creates a localized hot spot
  float td = distance(uv, uTouch);
  col += uColor3.rgb * exp(-td * 5.0) * exp(-uTouchAge * 2.0) * 0.5 * uIntensity;
  float dayShift = 0.9 + 0.1 * sin(uDayPhase * 6.2831853);
  return vec4(clamp(col * dayShift, 0.0, 1.0), 1.0);
}`,
  'dynamic-sky': `
vec4 shade(vec2 fragCoord) {
  vec2 res = max(uResolution, vec2(1.0, 1.0));
  vec2 uv = fragCoord / res;
  float t = uTime * uSpeed * 0.1;
  // Sun position driven by day phase: rises in the east, sets in the west
  float sunAngle = (uDayPhase - 0.25) * 6.2831853;
  vec2 sunPos = vec2(0.5 + cos(sunAngle) * 0.45, 0.75 - sin(sunAngle) * 0.55);
  float sunDist = distance(uv, sunPos);
  float dayAmt = smoothstep(-0.15, 0.25, sin(sunAngle));
  // Sky gradient shifts from night to day
  vec3 nightSky = mix(uColor0.rgb, uColor3.rgb, uv.y);
  vec3 daySky = mix(uColor1.rgb, uColor1.rgb * 1.3 + uColor2.rgb * 0.2, uv.y * 0.8);
  vec3 col = mix(nightSky, daySky, dayAmt);
  // Sun disc + glow
  float sunDisc = 1.0 - smoothstep(0.04, 0.08, sunDist);
  float sunGlow = exp(-sunDist * 4.0) * 0.6;
  col += uColor2.rgb * (sunDisc + sunGlow) * (0.3 + dayAmt * 0.7) * uIntensity;
  // Horizon warmth at dawn/dusk
  float horizon = exp(-abs(uv.y - 0.72) * 8.0);
  float goldenAmt = exp(-abs(sin(sunAngle)) * 4.0) * (1.0 - abs(sin(sunAngle)));
  col = mix(col, uColor2.rgb, horizon * goldenAmt * 0.5 * uIntensity);
  // Drifting clouds
  vec2 cp = uv * vec2(4.0, 8.0) * uScale + vec2(t * 2.0 + uTilt.x, t * 0.5);
  float cloud = sin(cp.x + sin(cp.y * 1.3 + t)) * sin(cp.y * 0.7 + cos(cp.x * 0.9 - t * 0.6));
  cloud = smoothstep(0.3, 0.9, cloud * 0.5 + 0.5) * (1.0 - smoothstep(0.3, 0.85, uv.y)) * 0.25;
  col = mix(col, mix(uColor1.rgb, vec3(1.0), 0.3), cloud * (0.3 + dayAmt * 0.5));
  // Stars fade in at night
  vec2 sp = uv * 36.0 * uScale;
  float starSeed = fract(sin(dot(floor(sp), vec2(12.9898, 78.233))) * 43758.5453);
  float star = step(0.97, starSeed) * (1.0 - smoothstep(0.0, 0.25, length(fract(sp) - 0.5))) * (1.0 - dayAmt);
  col += vec3(0.9, 0.95, 1.0) * star * 0.6;
  // Touch ripples the sky
  float td = distance(uv, uTouch);
  col += uColor2.rgb * exp(-td * 5.0) * exp(-uTouchAge * 1.8) * 0.25;
  return vec4(clamp(col, 0.0, 1.0), 1.0);
}`,
  'rain-glass': `
float rgHash(vec2 p) { p = fract(p * vec2(123.34, 456.21)); p += dot(p, p + 45.32); return fract(p.x * p.y); }
vec4 shade(vec2 fragCoord) {
  vec2 res = max(uResolution, vec2(1.0, 1.0));
  vec2 uv = fragCoord / res;
  float t = uTime * uSpeed * 0.6;
  // Base frosted glass tint
  vec3 col = mix(uColor3.rgb, uColor1.rgb, uv.y * 0.4 + 0.2);
  float alpha = 0.25;
  // Rain droplets: grid cells with random drop positions that slide down
  vec2 gp = uv * vec2(12.0, 20.0) * uScale;
  vec2 cell = floor(gp);
  vec2 f = fract(gp);
  float seed = rgHash(cell);
  // Drop slides down over time, resetting per cell
  float slide = fract(t * (0.3 + seed * 0.5) + seed * 7.0);
  vec2 dropPos = vec2(0.3 + seed * 0.4, slide);
  float dropDist = length((f - dropPos) * vec2(1.0, 0.6));
  float drop = 1.0 - smoothstep(0.05, 0.18, dropDist);
  // Droplet lens: bright rim, dark center, slight color refraction
  float rim = (1.0 - smoothstep(0.12, 0.18, dropDist)) - (1.0 - smoothstep(0.06, 0.12, dropDist));
  col += uColor2.rgb * rim * 0.5;
  col = mix(col, uColor2.rgb * 1.2, drop * 0.3);
  alpha += drop * 0.15 + rim * 0.1;
  // Static condensation droplets (smaller, non-moving)
  vec2 cp = uv * vec2(30.0, 50.0) * uScale;
  float cSeed = rgHash(floor(cp));
  float cond = step(0.88, cSeed) * (1.0 - smoothstep(0.0, 0.15, length(fract(cp) - 0.5)));
  col += uColor2.rgb * cond * 0.2;
  alpha += cond * 0.08;
  // Streaks left by sliding drops
  float streak = (1.0 - smoothstep(0.0, 0.05, abs(f.x - dropPos.x))) * (1.0 - smoothstep(dropPos.y - 0.3, dropPos.y, f.y)) * step(0.5, seed) * 0.15;
  col += uColor2.rgb * streak;
  // Touch creates a wipe/clear circle
  float td = distance(uv, uTouch);
  float wipe = (1.0 - smoothstep(0.15, 0.25, td)) * exp(-uTouchAge * 0.8);
  col = mix(col, uColor1.rgb * 0.8, wipe * 0.4);
  alpha = mix(alpha, 0.12, wipe * 0.6);
  // Audio adds subtle vibration shimmer
  col += uColor2.rgb * uAudio * 0.05 * sin(uv.y * 40.0 + uTime * 8.0);
  alpha = clamp(alpha * uIntensity, 0.06, 0.75);
  return vec4(clamp(col, 0.0, 1.0) * alpha, alpha);
}`,
  'chromatic': `
vec4 shade(vec2 fragCoord) {
  vec2 res = max(uResolution, vec2(1.0, 1.0));
  vec2 uv = fragCoord / res;
  vec2 p = uv - 0.5;
  float t = uTime * uSpeed * 0.5;
  float r = length(p);
  float a = atan(p.y, p.x);
  // Chromatic aberration: RGB channels sampled at slightly different radii/angles
  float aberration = 0.02 + 0.03 * uIntensity + r * 0.05;
  float ca = a + t * 0.3 + uTilt.x * 0.5;
  // RGB split rings emanating from center
  float ringR = sin(r * 20.0 * uScale - t * 3.0 + ca * 2.0) * 0.5 + 0.5;
  float ringG = sin(r * 20.0 * uScale - t * 3.0 + ca * 2.0 + 2.094) * 0.5 + 0.5;
  float ringB = sin(r * 20.0 * uScale - t * 3.0 + ca * 2.0 + 4.188) * 0.5 + 0.5;
  // Angular rainbow sweep
  float sweep = fract((ca / 6.2831853) + t * 0.1 + r * 0.5);
  vec3 rainbow = vec3(
    sin(sweep * 6.2831853) * 0.5 + 0.5,
    sin(sweep * 6.2831853 + 2.094) * 0.5 + 0.5,
    sin(sweep * 6.2831853 + 4.188) * 0.5 + 0.5
  );
  // Combine: channel-split rings modulated by rainbow sweep
  vec3 col = vec3(ringR, ringG, ringB) * 0.4 + rainbow * 0.3;
  col *= vec3(
    1.0 + sin(r * 15.0 - t * 2.0) * aberration * 10.0,
    1.0 + sin(r * 15.0 - t * 2.0 + 2.094) * aberration * 10.0,
    1.0 + sin(r * 15.0 - t * 2.0 + 4.188) * aberration * 10.0
  );
  // Mix in the user colors as channel tints
  col = mix(col, col * uColor1.rgb * 2.0, 0.3);
  col += uColor2.rgb * pow(max(1.0 - r * 2.0, 0.0001), 3.0) * 0.4 * uIntensity;
  col += uColor3.rgb * pow(max(sin(a * 3.0 + t), 0.0001), 8.0) * 0.3;
  // Vignette
  col *= 1.0 - r * 0.8;
  // Audio pulses the aberration
  col += rainbow * uAudio * 0.15;
  // Touch creates a chromatic burst
  float td = distance(uv, uTouch);
  float burst = exp(-td * 6.0) * exp(-uTouchAge * 2.5);
  col += vec3(burst * 0.5, burst * 0.3, burst * 0.6) * uIntensity;
  // Day phase subtly shifts the hue rotation speed
  col = mix(col, col.gbr, sin(uDayPhase * 6.2831853) * 0.15 + 0.15);
  return vec4(clamp(col, 0.0, 1.0), 1.0);
}`
};

function normalizeShaderName(raw) {
  return String(raw || '').trim().toLowerCase().replace(/[_\s]+/g, '-').replace(/[^a-z0-9-]/g, '').slice(0, 32);
}
function isKnownShaderName(raw) {
  return !!SHADER_DEFS[normalizeShaderName(raw)];
}
function splitShaderColors(raw) {
  if (!raw) return [];
  const s = String(raw);
  const out = [];
  let cur = '', inDollar = false, paren = 0, brace = 0, quote = '';
  for (let i = 0; i < s.length; i++) {
    const ch = s[i];
    if (quote) { cur += ch; if (ch === quote) quote = ''; continue; }
    if (ch === '"' || ch === "'") { quote = ch; cur += ch; }
    else if (ch === '$') { inDollar = !inDollar; cur += ch; }
    else if (ch === '(') { paren++; cur += ch; }
    else if (ch === ')') { if (paren > 0) paren--; cur += ch; }
    else if (ch === '{') { brace++; cur += ch; }
    else if (ch === '}') { if (brace > 0) brace--; cur += ch; }
    else if (ch === ',' && !inDollar && paren === 0 && brace === 0) {
      const tok = cur.trim(); if (tok) out.push(tok); cur = '';
      if (out.length >= 4) break;
    } else cur += ch;
  }
  if (out.length < 4 && cur.trim()) out.push(cur.trim());
  return out.slice(0, 4);
}
function clampShaderParam(raw, minV, maxV, defV) {
  const n = Number(raw);
  return Number.isFinite(n) ? Math.max(minV, Math.min(maxV, n)) : defV;
}
function parseShaderAttrs(attrs, warnFn) {
  const name = normalizeShaderName(attrs.shader);
  if (!isKnownShaderName(name)) {
    if (warnFn) warnFn(`Unknown shader "${name || '(empty)'}" — skipped (supported: ${BUILTIN_SHADER_NAMES.join(', ')})`);
    return null;
  }
  const colors = splitShaderColors(attrs.colors).map(c => resolveColorExpr(c, c)).filter(Boolean);
  const speed = String(attrs.speed ?? '1').trim() || '1';
  const intensity = String(attrs.intensity ?? '1').trim() || '1';
  const scale = String(attrs.scale ?? '1').trim() || '1';
  return { shader: name, colors, speed, intensity, scale };
}
function docHasLiveShader(node) {
  if (!node || typeof node !== 'object') return false;
  if (node.type === 'shader' && isKnownShaderName(node.shader)) return true;
  if (Array.isArray(node.children)) return node.children.some(docHasLiveShader);
  return false;
}

// ---- Native Composable ParticleLayer (mirrors Android ParticleSimulator) ----
const PARTICLE_EMITTERS = ['rain', 'snow', 'stars', 'embers', 'bubbles', 'confetti', 'fireflies', 'flow_field', 'custom'];
const PARTICLE_SHAPES = ['circle', 'line', 'star', 'square', 'ring'];
const PARTICLE_TOUCH_MODES = ['none', 'attract', 'repel', 'burst'];
const VWGT_MAX_PARTICLE_LAYERS = 2;
const VWGT_MAX_PARTICLES = 120;
const VWGT_MIN_PARTICLES = 4;

function normalizeParticleEmitter(raw) {
  const s = String(raw || 'snow').trim().toLowerCase().replace(/[\s_]+/g, '_');
  return PARTICLE_EMITTERS.includes(s) ? s : 'snow';
}
function normalizeParticleShape(raw) {
  const s = String(raw || 'circle').trim().toLowerCase();
  return PARTICLE_SHAPES.includes(s) ? s : 'circle';
}
function normalizeParticleTouch(raw) {
  const s = String(raw || 'repel').trim().toLowerCase();
  return PARTICLE_TOUCH_MODES.includes(s) ? s : 'repel';
}

// Deterministic integer hash -> [0,1). Same (seed, index, salt) always yields the same value,
// so every particle's initial state is reproducible across renders and platforms.
function particleHash01(seed, index, salt) {
  let h = (seed | 0) ^ Math.imul((index | 0) + 1, 0x9E3779B1) ^ Math.imul((salt | 0) + 0x632BE5AB, 0x85EBCA6B);
  h = Math.imul(h ^ (h >>> 16), 0x21F0AAAD);
  h = Math.imul(h ^ (h >>> 15), 0x735A2D97);
  h ^= h >>> 15;
  return (h >>> 0) / 4294967296;
}

function clampParticleCount(raw) {
  const n = Math.round(Number(raw));
  if (!Number.isFinite(n)) return 48;
  return Math.max(VWGT_MIN_PARTICLES, Math.min(VWGT_MAX_PARTICLES, n));
}

// Parse data-particles="..." attribute set into a normalized particle layer spec.
function parseParticleAttrs(attrs, warnFn) {
  const emitter = normalizeParticleEmitter(attrs.emitter);
  const count = clampParticleCount(attrs.count ?? 48);
  const speed = String(attrs.speed ?? '1').trim() || '1';
  const gx = clampShaderParam(attrs.gx ?? 0, -400, 400, 0);
  const gy = clampShaderParam(attrs.gy ?? 0, -400, 400, 0);
  const spread = clampShaderParam(attrs.spread ?? 360, 0, 360, 360);
  const sizeMin = clampShaderParam(attrs.sizeMin ?? 2, 1, 32, 2);
  const sizeMax = clampShaderParam(attrs.sizeMax ?? 6, 1, 48, 6);
  const shape = normalizeParticleShape(attrs.shape);
  const colors = splitShaderColors(attrs.colors).slice(0, 6).map(c => resolveColorExpr(c, c)).filter(Boolean);
  const turb = clampShaderParam(attrs.turb ?? 0.4, 0, 4, 0.4);
  const gyro = attrs.gyro == null ? true : (attrs.gyro === true || attrs.gyro === 'true' || attrs.gyro === '1');
  const touchReact = normalizeParticleTouch(attrs.touchReact ?? attrs.touch);
  const audio = attrs.audio === true || attrs.audio === 'true' || attrs.audio === '1';
  const bounce = attrs.bounce === true || attrs.bounce === 'true' || attrs.bounce === '1';
  const fade = attrs.fade == null ? true : (attrs.fade === true || attrs.fade === 'true' || attrs.fade === '1');
  const seed = Number.isFinite(Number(attrs.seed)) ? (Number(attrs.seed) | 0) : 1337;
  const blend = String(attrs.blend || 'normal').trim() || 'normal';
  if (emitter === 'custom' && gx === 0 && gy === 0 && warnFn) {
    warnFn('Particle emitter "custom" with zero gx/gy — particles will not drift. Set data-gx / data-gy.');
  }
  return { emitter, count, speed, gx, gy, spread, sizeMin, sizeMax: Math.max(sizeMin, sizeMax), shape, colors, turb, gyro, touchReact, audio, bounce, fade, seed, blend };
}

// Deterministic pure-JS particle evaluator. Given a normalized layer spec, the layer box
// (width/height), the current time in seconds, and reactive opts (tilt/touch/audio), returns
// an array of particle draw states. The same inputs always produce the same outputs.
// opts: { tiltX, tiltY, touchX, touchY, touchAgeSec, audioLevel }
function evaluateParticles(layer, width, height, timeSec, opts = {}) {
  const W = Math.max(1, width), H = Math.max(1, height);
  const emitter = normalizeParticleEmitter(layer.emitter);
  const rawCount = clampParticleCount(layer.count ?? 48);
  const count = opts.ecoMode ? Math.min(rawCount, 40) : rawCount;
  const speedRaw = Number(evalTpl(String(layer.speed ?? '1'), null));
  const speed = Number.isFinite(speedRaw) ? Math.max(0, Math.min(4, speedRaw)) : 1;
  const gx = clampShaderParam(layer.gx ?? 0, -400, 400, 0);
  const gy = clampShaderParam(layer.gy ?? 0, -400, 400, 0);
  const spread = clampShaderParam(layer.spread ?? 360, 0, 360, 360);
  const sizeMin = clampShaderParam(layer.sizeMin ?? 2, 1, 32, 2);
  const sizeMax = Math.max(sizeMin, clampShaderParam(layer.sizeMax ?? 6, 1, 48, 6));
  const turb = clampShaderParam(layer.turb ?? 0.4, 0, 4, 0.4);
  const gyro = layer.gyro !== false;
  const touchMode = normalizeParticleTouch(layer.touchReact ?? (typeof layer.touch === 'string' ? layer.touch : 'repel'));
  const audio = !!layer.audio;
  const bounce = !!layer.bounce;
  const fade = layer.fade !== false;
  const seed = Number.isFinite(Number(layer.seed)) ? (Number(layer.seed) | 0) : 1337;
  const colors = Array.isArray(layer.colors) && layer.colors.length ? layer.colors.slice(0, 6) : ['#FFFFFF'];
  const t = Math.max(0, Number(timeSec) || 0);
  const tiltX = gyro ? Math.max(-1, Math.min(1, Number(opts.tiltX) || 0)) : 0;
  const tiltY = gyro ? Math.max(-1, Math.min(1, Number(opts.tiltY) || 0)) : 0;
  const touchX = Number(opts.touchX);
  const touchY = Number(opts.touchY);
  const hasTouch = Number.isFinite(touchX) && Number.isFinite(touchY) && touchMode !== 'none';
  const touchAge = Math.max(0, Number(opts.touchAgeSec) || 0);
  const audioLevel = audio ? Math.max(0, Math.min(1, Number(opts.audioLevel) || 0)) : 0;
  const audioBoost = 1 + audioLevel * 1.5;
  const tSpeed = t * speed * audioBoost;

  // Custom emitter: convert gx/gy + spread into a base direction angle (degrees, 0 = right, 90 = down).
  const customAngle = Math.atan2(gy, gx) * 180 / Math.PI;
  const customMag = Math.min(400, Math.sqrt(gx * gx + gy * gy));

  const out = [];
  for (let i = 0; i < count; i++) {
    const r1 = particleHash01(seed, i, 1);
    const r2 = particleHash01(seed, i, 2);
    const r3 = particleHash01(seed, i, 3);
    const r4 = particleHash01(seed, i, 4);
    const r5 = particleHash01(seed, i, 5);
    const r6 = particleHash01(seed, i, 6);
    const r7 = particleHash01(seed, i, 7);
    const r8 = particleHash01(seed, i, 8);

    const phase = r3 * Math.PI * 2;
    const speedMul = 0.5 + r4 * 1.0;
    const size = sizeMin + r5 * (sizeMax - sizeMin);
    const rotSpeed = (r6 - 0.5) * 4;
    const colorIndex = Math.min(colors.length - 1, Math.floor(r7 * colors.length));
    let x0 = r1 * W, y0 = r2 * H;
    let x = x0, y = y0, rot = phase, alpha = 1;

    const wrapOrRaw = (v, span, pad) => bounce ? v : (((v % (span + pad * 2)) + span + pad * 2) % (span + pad * 2) - pad);
    switch (emitter) {
      case 'rain': {
        // Fast angled streaks falling down-left.
        const rawFall = tSpeed * (260 + r4 * 220) * speedMul + y0;
        y = wrapOrRaw(rawFall, H, 20);
        x = wrapOrRaw(x0 + rawFall * 0.18 + Math.sin(tSpeed * 0.7 + phase) * 4 * turb, W, 10);
        rot = Math.atan2(1, 0.18);
        alpha = 0.35 + r8 * 0.4;
        break;
      }
      case 'snow': {
        // Gentle drifting flakes: slow fall + sinusoidal sway.
        y = wrapOrRaw(tSpeed * (18 + r4 * 22) * speedMul + y0, H, 10);
        x = wrapOrRaw(x0 + Math.sin(tSpeed * (0.5 + r8 * 0.5) + phase) * (12 + turb * 20) + tiltX * 30, W, 10);
        alpha = 0.5 + r8 * 0.5;
        break;
      }
      case 'stars': {
        // Twinkling slow parallax: nearly static, alpha pulses, slight tilt drift.
        x = x0 + tiltX * 12 * (0.3 + r4);
        y = y0 + tiltY * 8 * (0.3 + r4) + Math.sin(tSpeed * 0.1 + phase) * 2;
        alpha = 0.25 + 0.75 * (0.5 + 0.5 * Math.sin(tSpeed * (0.8 + r8 * 1.5) + phase * 3));
        rot = phase + tSpeed * 0.05 * rotSpeed;
        break;
      }
      case 'embers': {
        // Rising glowing sparks: y decreases, x wobbles, fade near top.
        const rawRise = tSpeed * (30 + r4 * 50) * speedMul + (H - y0);
        y = bounce ? (H - rawRise) : (H - (rawRise % (H + 30)) + 15);
        x = wrapOrRaw(x0 + Math.sin(tSpeed * (1.2 + r8) + phase) * (8 + turb * 16) + tiltX * 20, W, 10);
        alpha = Math.max(0, Math.min(1, ((bounce ? reflectCoord(y, H) : y) / H) * 1.4)) * (0.5 + r8 * 0.5);
        break;
      }
      case 'bubbles': {
        // Buoyant wobbling rings rising slowly.
        const rawRise = tSpeed * (14 + r4 * 20) * speedMul + (H - y0);
        y = bounce ? (H - rawRise) : (H - (rawRise % (H + 30)) + 15);
        x = wrapOrRaw(x0 + Math.sin(tSpeed * (0.8 + r8 * 0.6) + phase) * (10 + turb * 14), W, 10);
        alpha = 0.3 + r8 * 0.4;
        break;
      }
      case 'confetti': {
        // Tumbling colorful squares falling with gravity and spin.
        const rawFall = tSpeed * (40 + r4 * 60) * speedMul + y0 + 0.5 * 30 * tSpeed * tSpeed * 0.02;
        y = wrapOrRaw(rawFall, H, 15);
        x = wrapOrRaw(x0 + Math.sin(tSpeed * (1.5 + r8) + phase) * (16 + turb * 24) + tiltX * 40, W, 15);
        rot = phase + tSpeed * rotSpeed * 2;
        alpha = 0.7 + r8 * 0.3;
        break;
      }
      case 'fireflies': {
        // Wandering pulsing glow dots: slow Lissajous drift + alpha pulse.
        x = x0 + Math.sin(tSpeed * (0.15 + r4 * 0.2) + phase) * W * 0.18
               + Math.sin(tSpeed * 0.07 + phase * 2.3) * W * 0.08 + tiltX * 24;
        y = y0 + Math.cos(tSpeed * (0.12 + r8 * 0.18) + phase * 1.7) * H * 0.15
               + Math.cos(tSpeed * 0.05 + phase) * H * 0.06 + tiltY * 18;
        if (!bounce) {
          x = Math.max(-10, Math.min(W + 10, x));
          y = Math.max(-10, Math.min(H + 10, y));
        }
        alpha = Math.max(0, Math.sin(tSpeed * (0.6 + r8 * 0.8) + phase * 4)) * 0.85 + 0.1;
        break;
      }
      case 'flow_field': {
        // Curl-noise streamlines: particles advect through a deterministic flow field.
        const fx = Math.sin((y0 / H) * 6.2831 + tSpeed * 0.2 + phase) + Math.sin((x0 / W) * 3.1415 - tSpeed * 0.13);
        const fy = Math.cos((x0 / W) * 6.2831 - tSpeed * 0.17 + phase) + Math.cos((y0 / H) * 3.1415 + tSpeed * 0.11);
        x = wrapOrRaw(x0 + fx * (20 + turb * 40) * speedMul + tiltX * 30, W, 10);
        y = wrapOrRaw(y0 + fy * (20 + turb * 40) * speedMul + tiltY * 30, H, 10);
        rot = Math.atan2(fy, fx);
        alpha = 0.3 + r8 * 0.5;
        break;
      }
      case 'custom': {
        // Explicit gx/gy direction with spread cone. Period-wrap t matching Android ParticleSimulator.kt.
        const angleJitter = spread >= 360 ? (r8 - 0.5) * 360 : (r8 - 0.5) * spread;
        const ang = (customAngle + angleJitter) * Math.PI / 180;
        const mag = customMag > 0 ? customMag : 40;
        const h3 = particleHash01(seed, i, 3);
        const period = 4 + h3 * 6;
        const lt = ((tSpeed + phase * period) % period + period) % period;
        const dist = (lt * mag * speedMul + r2 * Math.max(W, H)) % (Math.max(W, H) + 60);
        x = x0 + Math.cos(ang) * dist;
        y = y0 + Math.sin(ang) * dist;
        rot = ang;
        alpha = 0.5 + r8 * 0.5;
        break;
      }
      default: {
        y = (y0 + tSpeed * 20 * speedMul) % H;
        break;
      }
    }

    // Gyro tilt force (applied additively for emitters that did not already include it).
    if (gyro && emitter !== 'snow' && emitter !== 'stars' && emitter !== 'confetti' && emitter !== 'fireflies' && emitter !== 'flow_field' && emitter !== 'custom') {
      x += tiltX * 24;
      y += tiltY * 16;
    }

    // Touch interaction: attract / repel / burst from (touchX, touchY) in 0..1 normalized space.
    // dx = x - tx points AWAY from touch, so attract subtracts (pulls toward) and repel/burst add (pushes away).
    if (hasTouch) {
      const tx = touchX * W, ty = touchY * H;
      const dx = x - tx, dy = y - ty;
      const dist = Math.sqrt(dx * dx + dy * dy);
      const maxDist = Math.max(W, H) * 0.5;
      if (dist < maxDist && dist > 0.001) {
        const falloff = 1 - dist / maxDist;
        const ux = dx / dist, uy = dy / dist;
        if (touchMode === 'attract') {
          const pull = falloff * 60;
          x -= ux * pull;
          y -= uy * pull;
        } else if (touchMode === 'repel') {
          const push = falloff * 80;
          x += ux * push;
          y += uy * push;
        } else if (touchMode === 'burst') {
          const push = falloff * 160 * Math.max(0, 1 - touchAge * 1.5);
          x += ux * push;
          y += uy * push;
        }
      }
    }

    // Bounce vs wrap-around: bounce folds smoothly at boundaries for all emitters; wrap only when !bounce.
    if (bounce) {
      x = reflectCoord(x, W);
      y = reflectCoord(y, H);
    } else if (emitter !== 'custom') {
      // Wrap modulo for non-custom emitters that move continuously (custom handles its own period-wrap).
      x = ((x % (W + 20)) + W + 20) % (W + 20) - 10;
      y = ((y % (H + 20)) + H + 20) % (H + 20) - 10;
    }

    // Fade near edges.
    if (fade) {
      const edgeX = Math.min(x, W - x) / (W * 0.12);
      const edgeY = Math.min(y, H - y) / (H * 0.12);
      const edgeFade = Math.max(0, Math.min(1, Math.min(edgeX, edgeY)));
      alpha *= edgeFade;
    }

    out.push({
      x, y,
      size,
      rotation: rot,
      colorIndex,
      color: colors[colorIndex],
      alpha: Math.max(0, Math.min(1, alpha)),
    });
  }
  return out;
}

// Reflect a coordinate back into [0, size] (bounce off the walls).
function reflectCoord(v, size) {
  const s = Math.max(1, size);
  let x = v % (2 * s);
  if (x < 0) x += 2 * s;
  return x > s ? 2 * s - x : x;
}

function docHasLiveParticles(node) {
  if (!node || typeof node !== 'object') return false;
  if (node.type === 'particles') return true;
  if (Array.isArray(node.children)) return node.children.some(docHasLiveParticles);
  return false;
}

// Returns true when the document tree contains animations that need a fast rAF loop:
// continuous loop/loop_return/audio/time(second) triggers, or an event trigger within 3s of lastEventMs.
function docHasActiveLiveEffects(node, simRef) {
  if (!node || typeof node !== 'object') return false;
  const simObj = simRef || sim;
  const t = node.t || {};
  if (Array.isArray(t.anims)) {
    const nowMs = Date.now();
    const lastEventMs = Number(simObj.lastEventMs) || 0;
    for (const spec of t.anims) {
      if (!spec) continue;
      const trig = String(spec.trigger || '').toLowerCase();
      if (trig === 'loop' || trig === 'loop_return' || trig === 'audio') return true;
      if (trig === 'time') {
        const unit = String(spec.global || 'second').toLowerCase();
        if (unit === 'second') return true;
      }
      if (trig === 'event') {
        if (lastEventMs > 0 && nowMs - lastEventMs < 3000) return true;
      }
    }
  }
  if (Array.isArray(node.children)) return node.children.some((ch) => docHasActiveLiveEffects(ch, simRef));
  return false;
}

let _shaderGlCanvas = null, _shaderGl = null, _shaderGlProgs = new Map(), _shaderGlVbo = null, _shaderGlFailed = false;
const _shaderBootMs = Date.now();
function getShaderGl() {
  if (_shaderGlFailed || typeof document === 'undefined' || !document.createElement) return null;
  if (_shaderGl) return _shaderGl;
  try {
    _shaderGlCanvas = document.createElement('canvas');
    _shaderGl = _shaderGlCanvas.getContext('webgl', { alpha: true, premultipliedAlpha: true, antialias: false, preserveDrawingBuffer: true });
    if (!_shaderGl) { _shaderGlFailed = true; return null; }
    const gl = _shaderGl;
    _shaderGlVbo = gl.createBuffer();
    gl.bindBuffer(gl.ARRAY_BUFFER, _shaderGlVbo);
    gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1, -1, 1, -1, -1, 1, 1, 1]), gl.STATIC_DRAW);
    return gl;
  } catch {
    _shaderGlFailed = true;
    return null;
  }
}
function getShaderGlProgram(gl, shaderId) {
  if (_shaderGlProgs.has(shaderId)) return _shaderGlProgs.get(shaderId);
  const body = SHADER_GLSL_BODIES[shaderId];
  if (!body) return null;
  const vsSrc = `attribute vec2 aPos; void main() { gl_Position = vec4(aPos, 0.0, 1.0); }`;
  const fsSrc = `precision highp float;
uniform vec2 uResolution; uniform float uTime; uniform float uSpeed; uniform float uIntensity; uniform float uScale;
uniform vec2 uTilt; uniform vec2 uTouch; uniform float uTouchAge; uniform float uAudio; uniform vec4 uSpectrum; uniform float uDayPhase;
uniform vec4 uColor0; uniform vec4 uColor1; uniform vec4 uColor2; uniform vec4 uColor3;
${body}
void main() { vec2 fc = vec2(gl_FragCoord.x, uResolution.y - gl_FragCoord.y); gl_FragColor = shade(fc); }`;
  const compile = (type, src) => {
    const sh = gl.createShader(type);
    gl.shaderSource(sh, src);
    gl.compileShader(sh);
    if (!gl.getShaderParameter(sh, gl.COMPILE_STATUS)) { gl.deleteShader(sh); return null; }
    return sh;
  };
  const vs = compile(gl.VERTEX_SHADER, vsSrc), fs = compile(gl.FRAGMENT_SHADER, fsSrc);
  if (!vs || !fs) {
    if (vs) gl.deleteShader(vs);
    if (fs) gl.deleteShader(fs);
    _shaderGlProgs.set(shaderId, null);
    return null;
  }
  const prog = gl.createProgram();
  gl.attachShader(prog, vs); gl.attachShader(prog, fs); gl.linkProgram(prog);
  gl.deleteShader(vs); gl.deleteShader(fs);
  if (!gl.getProgramParameter(prog, gl.LINK_STATUS)) { gl.deleteProgram(prog); _shaderGlProgs.set(shaderId, null); return null; }
  const locs = { aPos: gl.getAttribLocation(prog, 'aPos') };
  for (const u of ['uResolution','uTime','uSpeed','uIntensity','uScale','uTilt','uTouch','uTouchAge','uAudio','uSpectrum','uDayPhase','uColor0','uColor1','uColor2','uColor3']) {
    locs[u] = gl.getUniformLocation(prog, u);
  }
  const entry = { prog, locs };
  _shaderGlProgs.set(shaderId, entry);
  return entry;
}
function hexToGlVec4(hex, fallbackHex) {
  const css = toCssColor(hex, fallbackHex);
  const m = css.match(/rgba?\((\d+),\s*(\d+),\s*(\d+)(?:,\s*([\d.]+))?\)/);
  if (!m) return [0.04, 0.07, 0.13, 1.0];
  return [Number(m[1]) / 255, Number(m[2]) / 255, Number(m[3]) / 255, m[4] != null ? Number(m[4]) : 1.0];
}
function drawWebShaderLayer(ctx, layer, x, y, iw, ih, mergedGlobals) {
  const def = SHADER_DEFS[normalizeShaderName(layer.shader)];
  if (!def || iw < 1 || ih < 1) return;
  const cols = [0, 1, 2, 3].map(i => {
    const raw = (Array.isArray(layer.colors) && layer.colors[i]) ? evalTpl(layer.colors[i], mergedGlobals) : def.defaults[i];
    return raw || def.defaults[i];
  });
  const speed = clampShaderParam(evalTpl(String(layer.speed ?? '1'), mergedGlobals), 0, 4, 1);
  const intensity = clampShaderParam(evalTpl(String(layer.intensity ?? '1'), mergedGlobals), 0, 2, 1);
  const scale = clampShaderParam(evalTpl(String(layer.scale ?? '1'), mergedGlobals), 0.25, 4, 1);
  const rad = Math.max(0, Number(layer.radius || 0));

  ctx.save();
  if (rad > 0.5) { roundRectPath(ctx, x, y, iw, ih, rad); ctx.clip(); }

  const gl = getShaderGl();
  const entry = gl ? getShaderGlProgram(gl, def.id) : null;
  if (gl && entry) {
    const maxDim = 420;
    const sc = Math.min(1, maxDim / Math.max(iw, ih, 1));
    const pw = Math.max(16, Math.round(iw * sc)), ph = Math.max(16, Math.round(ih * sc));
    if (_shaderGlCanvas.width !== pw || _shaderGlCanvas.height !== ph) { _shaderGlCanvas.width = pw; _shaderGlCanvas.height = ph; }
    gl.viewport(0, 0, pw, ph);
    gl.disable(gl.BLEND);
    gl.clearColor(0, 0, 0, 0);
    gl.clear(gl.COLOR_BUFFER_BIT);
    gl.useProgram(entry.prog);
    gl.bindBuffer(gl.ARRAY_BUFFER, _shaderGlVbo);
    gl.enableVertexAttribArray(entry.locs.aPos);
    gl.vertexAttribPointer(entry.locs.aPos, 2, gl.FLOAT, false, 0, 0);

    const nowMs = Date.now();
    const tSec = (nowMs - _shaderBootMs) / 1000;
    const dNow = new Date(nowMs);
    const dayPhase = (dNow.getHours() * 3600 + dNow.getMinutes() * 60 + dNow.getSeconds()) / 86400;
    const bins = (Array.isArray(sim.audioFft) && sim.audioFft.length) ? sim.audioFft
      : (sim.mediaState === 'PLAYING' ? synthesizeAudioSpectrum(16, nowMs, true, 0.08) : []);
    const avgB = (a, b) => bins.length ? bins.slice(a, b).reduce((s, v) => s + (Number(v) || 0), 0) / Math.max(1, b - a) : 0;
    const q = Math.max(1, Math.floor(bins.length / 4));
    const bass = avgB(0, q), lMid = avgB(q, q * 2), hMid = avgB(q * 2, q * 3), treb = avgB(q * 3, bins.length);
    const audioLvl = bins.length ? Math.min(1, (bass * 0.4 + lMid * 0.3 + hMid * 0.2 + treb * 0.1) * 0.5 + Math.max(...bins) * 0.5) : 0;
    const touchAge = sim.shaderTouchMs ? Math.max(0, (nowMs - sim.shaderTouchMs) / 1000) : 999;

    const L = entry.locs;
    gl.uniform2f(L.uResolution, pw, ph);
    gl.uniform1f(L.uTime, tSec);
    gl.uniform1f(L.uSpeed, speed);
    gl.uniform1f(L.uIntensity, intensity);
    gl.uniform1f(L.uScale, scale);
    gl.uniform2f(L.uTilt, Number(sim.gyroX || 0), Number(sim.gyroY || 0));
    gl.uniform2f(L.uTouch, Number(sim.shaderTouchX ?? 0.5), Number(sim.shaderTouchY ?? 0.5));
    gl.uniform1f(L.uTouchAge, Math.min(999, touchAge));
    gl.uniform1f(L.uAudio, audioLvl);
    gl.uniform4f(L.uSpectrum, bass, lMid, hMid, treb);
    gl.uniform1f(L.uDayPhase, dayPhase);
    gl.uniform4fv(L.uColor0, hexToGlVec4(cols[0], def.defaults[0]));
    gl.uniform4fv(L.uColor1, hexToGlVec4(cols[1], def.defaults[1]));
    gl.uniform4fv(L.uColor2, hexToGlVec4(cols[2], def.defaults[2]));
    gl.uniform4fv(L.uColor3, hexToGlVec4(cols[3], def.defaults[3]));
    gl.drawArrays(gl.TRIANGLE_STRIP, 0, 4);
    ctx.drawImage(_shaderGlCanvas, x, y, iw, ih);
  } else {
    // Static gradient fallback (mirrors Android < API 33 / widget bitmap fallback)
    const prevA = ctx.globalAlpha;
    if (def.translucent) ctx.globalAlpha = prevA * Math.max(0.04, Math.min(0.75, def.fallbackAlpha * intensity));
    const stops = def.translucent
      ? [{ color: cols[1], pos: 0 }, { color: cols[0], pos: 0.5 }, { color: cols[2], pos: 1 }]
      : [{ color: cols[0], pos: 0 }, { color: cols[1], pos: 0.38 }, { color: cols[2], pos: 0.72 }, { color: cols[3], pos: 1 }];
    const fs = makeFillStyle(ctx, { mode: def.fallbackMode, angle: def.fallbackAngle, stops, color: stops[0].color, endColor: stops[stops.length - 1].color }, x, y, iw, ih, mergedGlobals);
    ctx.fillStyle = fs || toCssColor(cols[0], '#0B1120');
    ctx.fillRect(x, y, iw, ih);
    ctx.globalAlpha = prevA;
  }
  ctx.restore();
}

// Canvas2D renderer for type:'particles' layers. Shapes: circle, line, star, square, ring.
function drawParticleLayer(ctx, layer, x, y, iw, ih, mergedGlobals) {
  if (iw < 1 || ih < 1) return;
  const nowMs = Date.now();
  const tSec = (nowMs - _shaderBootMs) / 1000;
  const bins = (Array.isArray(sim.audioFft) && sim.audioFft.length) ? sim.audioFft
    : (sim.mediaState === 'PLAYING' ? synthesizeAudioSpectrum(16, nowMs, true, 0.08) : []);
  const audioLevel = bins.length ? Math.min(1, bins.reduce((s, v) => s + (Number(v) || 0), 0) / bins.length * 2) : 0;
  const touchAge = sim.shaderTouchMs ? Math.max(0, (nowMs - sim.shaderTouchMs) / 1000) : 999;
  const opts = {
    tiltX: Number(sim.gyroX || 0),
    tiltY: Number(sim.gyroY || 0),
    touchX: sim.shaderTouchX,
    touchY: sim.shaderTouchY,
    touchAgeSec: Math.min(999, touchAge),
    audioLevel,
    ecoMode: doc?.scene?.battery === 'eco',
  };
  const particles = evaluateParticles(layer, iw, ih, tSec, opts);
  const shape = normalizeParticleShape(layer.shape);
  const blend = String(layer.blend || 'normal');
  const rad = Math.max(0, Number(layer.radius || 0));

  ctx.save();
  const baseAlpha = ctx.globalAlpha;
  if (rad > 0.5) { roundRectPath(ctx, x, y, iw, ih, rad); ctx.clip(); }
  if (blend !== 'normal') ctx.globalCompositeOperation = mapBlendMode(blend);

  for (const p of particles) {
    if (p.alpha <= 0.01) continue;
    const px = x + p.x, py = y + p.y;
    const col = toCssColor(evalTpl(p.color || '#FFFFFF', mergedGlobals), '#FFFFFF');
    ctx.globalAlpha = baseAlpha * p.alpha;
    ctx.fillStyle = col;
    ctx.strokeStyle = col;

    switch (shape) {
      case 'line': {
        const len = p.size * 3;
        const cosR = Math.cos(p.rotation), sinR = Math.sin(p.rotation);
        ctx.lineWidth = Math.max(1, p.size * 0.5);
        ctx.lineCap = 'round';
        ctx.beginPath();
        ctx.moveTo(px - cosR * len, py - sinR * len);
        ctx.lineTo(px + cosR * len, py + sinR * len);
        ctx.stroke();
        break;
      }
      case 'star': {
        const spikes = 5, outerR = p.size, innerR = p.size * 0.45;
        ctx.beginPath();
        for (let s = 0; s < spikes * 2; s++) {
          const r = s % 2 === 0 ? outerR : innerR;
          const a = p.rotation + (s * Math.PI) / spikes - Math.PI / 2;
          const sx = px + Math.cos(a) * r, sy = py + Math.sin(a) * r;
          if (s === 0) ctx.moveTo(sx, sy); else ctx.lineTo(sx, sy);
        }
        ctx.closePath();
        ctx.fill();
        break;
      }
      case 'square': {
        ctx.save();
        ctx.translate(px, py);
        ctx.rotate(p.rotation);
        ctx.fillRect(-p.size / 2, -p.size / 2, p.size, p.size);
        ctx.restore();
        break;
      }
      case 'ring': {
        ctx.lineWidth = Math.max(1, p.size * 0.3);
        ctx.beginPath();
        ctx.arc(px, py, p.size * 0.5, 0, Math.PI * 2);
        ctx.stroke();
        break;
      }
      case 'circle':
      default: {
        ctx.beginPath();
        ctx.arc(px, py, p.size * 0.5, 0, Math.PI * 2);
        ctx.fill();
        break;
      }
    }
  }
  ctx.restore();
}

// A Studio connection wins; otherwise a widget's own <Api> blueprint previews its sample data.
function findApiConn(id) {
  const k = String(id || '').trim().toLowerCase();
  const live = apiConns.find(c => String(c.id || '').toLowerCase() === k);
  if (live) return live;
  const spec = (doc && Array.isArray(doc.apiSpecs) ? doc.apiSpecs : []).find(s => String(s.id || '').toLowerCase() === k);
  return spec && spec.sample !== undefined ? { ...spec, data: spec.sample } : null;
}

// Dot path into API JSON; a `*` segment maps the rest of the path over an array and flattens one level
// (weeks.*.days -> every day of every week). Mirrors CanvasRenderer.resolveApiJsonNode on Android.
// Values of 0..4 are levels as given; raw counts (any value above 4) become levels by quartiles of the non-zero days, like GitHub's graph. Mirrors Kotlin heatLevels.
function heatLevels(vals) {
  if (vals.every(v => v <= 4)) return vals;
  const nz = vals.filter(v => v > 0).sort((a, b) => a - b);
  const q = [1, 2, 3].map(k => nz[Math.floor(nz.length * k / 4)]);
  return vals.map(v => (v <= 0 ? 0 : 1 + q.filter(t => v > t).length));
}
function walkApiPath(node, path) {
  const segs = String(path || '').split('.').map(x => x.trim()).filter(Boolean);
  let cur = node;
  for (let i = 0; i < segs.length; i++) {
    if (cur == null || typeof cur !== 'object') return null;
    if (segs[i] === '*') {
      if (!Array.isArray(cur)) return null;
      const rest = segs.slice(i + 1).join('.');
      return cur.flatMap(item => {
        const v = walkApiPath(item, rest);
        return v == null ? [] : v;
      });
    }
    cur = Array.isArray(cur) ? cur[parseInt(segs[i], 10)] : cur[segs[i]];
  }
  return cur === undefined ? null : cur;
}

// <Api> / <div data-api> marker -> apiSpecs blueprint. Header names only: secret values are entered on the phone.
function parseApiMarker(el) {
  const id = (el.getAttribute('data-api') || '').trim().toLowerCase().replace(/[^a-z0-9_-]/g, '');
  const url = (el.getAttribute('data-url') || '').trim();
  if (!id || !/^https?:\/\//i.test(url)) return null;
  let sample;
  if (el.hasAttribute('data-sample')) {
    try { sample = JSON.parse(el.getAttribute('data-sample')); } catch { sample = undefined; }
  }
  const body = el.getAttribute('data-body');
  return {
    id,
    name: el.getAttribute('data-label') || id,
    url,
    method: (el.getAttribute('data-method') || 'GET').toUpperCase(),
    ...(body ? { body } : {}),
    ...(el.getAttribute('data-lan') === 'true' ? { allowLocalLan: true } : {}),
    headerNames: (el.getAttribute('data-headers') || '').split(',').map(x => x.trim()).filter(Boolean),
    ...(sample !== undefined ? { sample } : {}),
  };
}

// What a flow may do without a tap (mirrors Kotlin FLOW_ACTIONS): opening apps or URLs is left to taps.
const FLOW_ACTIONS = new Set(['toggle_global', 'cycle_global', 'set_global', 'math_global', 'counter_step', 'counter_reset', 'timer_toggle', 'timer_reset', 'media', 'api_call', 'refresh', 'broadcast', 'set_scene_var', 'toggle_scene_var', 'cycle_scene_var', 'math_scene_var', 'emit_event']);
const MAX_FLOWS = 8;
// <Flow> / <div data-flow> marker -> flows entry: when `on` changes value and `if` holds, run `do`.
function parseFlowMarker(el, index, warn) {
  const id = String(el.getAttribute('data-flow') || '').trim().toLowerCase().replace(/[^a-z0-9_-]/g, '') || `flow${index + 1}`;
  const on = String(el.getAttribute('data-flow-on') || '').trim();
  const touch = parseDataTouch(el.getAttribute('data-flow-do'));
  const steps = touch ? [touch, ...(touch.chain || [])].map(({ chain, haptic, ...t }) => t) : [];
  for (const t of steps) if (!FLOW_ACTIONS.has(t.type)) warn(`<Flow id="${id}"> can't run "${t.type}" without a tap, so it was left out`);
  const kept = steps.filter(t => FLOW_ACTIONS.has(t.type));
  if (!on || !kept.length) { warn(`<Flow id="${id}"> needs on="$...$" and at least one do="..." action`); return null; }
  const cond = String(el.getAttribute('data-flow-if') || '').trim();
  return { id, on, ...(cond ? { if: cond } : {}), do: kept.length > 1 ? { ...kept[0], chain: kept.slice(1) } : kept[0] };
}

// Flows in the preview follow the phone's rule (FlowRunner.kt): the first value is a baseline, a flow fires when
// its value changes and `if` holds, and a pass that fired re-baselines every flow so flows never chain.
// Baselines are keyed by id + trigger so they survive recompiles (Studio recompiles after every tap).
const flowBaselines = new Map();
let flowListener = null;
function setFlowListener(fn) { flowListener = typeof fn === 'function' ? fn : null; }
function runDocFlows() {
  const flows = Array.isArray(doc?.flows) ? doc.flows : [];
  if (!flows.length) return;
  const key = f => f.id + '\u0000' + f.on;
  const fired = [];
  for (const f of flows) {
    const onStr = String(f.on || '');
    // Named event trigger: on="event:<name>" fires when sim.lastEvent matches
    if (onStr.toLowerCase().startsWith('event:')) {
      const eventName = onStr.slice(6).trim();
      const curEvent = String(sim.lastEvent || '');
      const curMs = Number(sim.lastEventMs) || 0;
      const baselineKey = key(f);
      const beforeMs = flowBaselines.get(baselineKey);
      flowBaselines.set(baselineKey, curMs);
      if (curEvent === eventName && curMs > 0 && (beforeMs === undefined || curMs !== beforeMs)) {
        if (!f.if || kwgtToBool(evalTpl(f.if))) fired.push(f);
      }
      continue;
    }
    const now = String(evalTpl(f.on));
    const before = flowBaselines.get(key(f));
    flowBaselines.set(key(f), now);
    if (before !== undefined && before !== now && (!f.if || kwgtToBool(evalTpl(f.if)))) fired.push(f);
  }
  for (const f of fired) {
    const msgs = [f.do, ...(f.do?.chain || [])].map(t => execSingleTap(t)).filter(Boolean);
    if (flowListener) flowListener(f, msgs);
  }
  if (fired.length) for (const f of flows) {
    const onStr = String(f.on || '');
    if (onStr.toLowerCase().startsWith('event:')) continue;
    flowBaselines.set(key(f), String(evalTpl(f.on)));
  }
}

function resolveApiRawNode(spec) {
  const s = String(spec || '').trim();
  const dot = s.indexOf('.');
  const conn = findApiConn(dot >= 0 ? s.slice(0, dot) : s);
  if (!conn || conn.data == null) return null;
  return walkApiPath(conn.data, dot >= 0 ? s.slice(dot + 1) : '');
}

function formatCompactNum(raw) {
  const n = parseFloat(String(raw).replace(/,/g, ''));
  if (!Number.isFinite(n)) return String(raw ?? '');
  const a = Math.abs(n);
  if (a >= 1e9) return (n / 1e9).toFixed(1).replace(/\.0$/, '') + 'B';
  if (a >= 1e6) return (n / 1e6).toFixed(1).replace(/\.0$/, '') + 'M';
  if (a >= 1e3) return (n / 1e3).toFixed(1).replace(/\.0$/, '') + 'k';
  return Number.isInteger(n) ? String(n) : String(Math.round(n * 10) / 10);
}

function evalMustacheExpr(raw, extraGlobals, depth, budget = null) {
  // Split top-level single pipes `|` (ignoring `||` and pipes inside quotes/parens)
  const parts = [];
  let cur = '', inQ = false, qCh = '"', parens = 0;
  for (let i = 0; i < raw.length; i++) {
    const c = raw[i];
    if (inQ) { cur += c; if (c === qCh) inQ = false; continue; }
    if (c === '"' || c === "'") { inQ = true; qCh = c; cur += c; continue; }
    if (c === '(') { parens++; cur += c; continue; }
    if (c === ')') { if (parens > 0) parens--; cur += c; continue; }
    if (c === '|' && parens === 0 && raw[i + 1] !== '|' && raw[i - 1] !== '|') {
      parts.push(cur.trim()); cur = ''; continue;
    }
    cur += c;
  }
  parts.push(cur.trim());
  const head = parts[0] || '';
  let val = '';
  const allGlobals = [...(doc.globals || []), ...(extraGlobals || [])];
  const lookupGlobal = (name) => {
    for (let k = allGlobals.length - 1; k >= 0; k--) {
      if (allGlobals[k] && allGlobals[k].name === name) return allGlobals[k].value;
    }
    return undefined;
  };
  if (/^vars\.[A-Za-z0-9_.-]+$/i.test(head)) {
    const v = lookupGlobal(head.slice(5));
    val = v !== undefined ? String(v) : '';
  } else if (/^scene\.[A-Za-z0-9_.-]+$/i.test(head)) {
    // {{ scene.<key> }} — reads sim.sceneVars, falls back to doc.globals (matching Android FormulaEngine.kt)
    const key = head.slice(6);
    if (sim.sceneVars && Object.prototype.hasOwnProperty.call(sim.sceneVars, key)) {
      val = String(sim.sceneVars[key]);
    } else {
      const lower = key.toLowerCase();
      const found = Object.keys(sim.sceneVars || {}).find(k => k.toLowerCase() === lower);
      if (found) { val = String(sim.sceneVars[found]); }
      else { const gv = lookupGlobal(key); val = gv !== undefined ? String(gv) : ''; }
    }
  } else if (/^state\.[A-Za-z0-9_.-]+$/i.test(head)) {
    // {{ state.<key> }} — reads doc.globals (widget state), falls back to sim.sceneVars
    const key = head.slice(6);
    const v = lookupGlobal(key);
    if (v !== undefined) { val = String(v); }
    else if (sim.sceneVars && Object.prototype.hasOwnProperty.call(sim.sceneVars, key)) { val = String(sim.sceneVars[key]); }
    else {
      const lower = key.toLowerCase();
      const found = Object.keys(sim.sceneVars || {}).find(k => k.toLowerCase() === lower);
      val = found ? String(sim.sceneVars[found]) : '';
    }
  } else if (/^api\.[A-Za-z0-9_-]+(\.[A-Za-z0-9_.-]+)?$/i.test(head)) {
    const node = resolveApiRawNode(head.slice(4));
    val = node == null ? '' : (typeof node === 'object' ? JSON.stringify(node) : String(node));
  } else if (/^[A-Za-z_][A-Za-z0-9_.-]*$/.test(head) && lookupGlobal(head) !== undefined) {
    val = String(lookupGlobal(head));
  } else {
    val = evalFormulaExpr(head, extraGlobals, null, depth, budget);
  }
  for (let p = 1; p < parts.length; p++) {
    const pipe = parts[p].toLowerCase();
    if (pipe === 'compact') val = formatCompactNum(val);
    else if (pipe === 'upper' || pipe === 'uppercase') val = String(val).toUpperCase();
    else if (pipe === 'lower' || pipe === 'lowercase') val = String(val).toLowerCase();
    else if (pipe === 'cap' || pipe === 'capitalize') val = String(val).replace(/\b\w/g, c => c.toUpperCase());
    else if (pipe === 'round' || pipe === 'int') {
      const n = parseFloat(val);
      if (Number.isFinite(n)) val = String(Math.round(n));
    }
    else if (pipe === 'floor') { const n = parseFloat(val); if (Number.isFinite(n)) val = String(Math.floor(n)); }
    else if (pipe === 'ceil') { const n = parseFloat(val); if (Number.isFinite(n)) val = String(Math.ceil(n)); }
    else if (pipe === 'abs') { const n = parseFloat(val); if (Number.isFinite(n)) val = String(Math.abs(n)); }
    else if (pipe === 'trim') val = String(val).trim();
    else if (pipe === 'percent') { const n = parseFloat(val); if (Number.isFinite(n)) val = String(Math.round(n)) + '%'; }
    else if (pipe === 'c2f') { const n = parseFloat(val); if (Number.isFinite(n)) val = String(Math.round(n * 9 / 5 + 32)); }
    else if (pipe === 'f2c') { const n = parseFloat(val); if (Number.isFinite(n)) val = String(Math.round((n - 32) * 5 / 9)); }
    else if (pipe === 'km2mi') { const n = parseFloat(val); if (Number.isFinite(n)) val = String(Math.round(n / 1.609344 * 10) / 10); }
    else if (pipe === 'mi2km') { const n = parseFloat(val); if (Number.isFinite(n)) val = String(Math.round(n * 1.609344 * 10) / 10); }
    else if (pipe === 'dur') {
      const sec = Math.max(0, Math.round(parseFloat(val) || 0));
      const h = Math.floor(sec / 3600), m = Math.floor((sec % 3600) / 60), s = sec % 60;
      const p = [];
      if (h > 0) p.push(h + 'h');
      if (m > 0) p.push(m + 'm');
      if (s > 0 || p.length === 0) p.push(s + 's');
      val = p.join(' ');
    }
    else if (pipe.startsWith('fixed:')) {
      const dec = Math.max(0, Math.min(6, parseInt(pipe.slice(6), 10) || 0));
      const n = parseFloat(val);
      if (Number.isFinite(n)) val = n.toFixed(dec);
    }
    else if (pipe.startsWith('pad:')) {
      const len = Math.max(0, Math.min(32, parseInt(pipe.slice(4), 10) || 0));
      val = String(val).padStart(len, '0');
    }
    else if (pipe.startsWith('truncate:')) {
      const len = Math.max(1, parseInt(pipe.slice(9), 10) || 16);
      const s = String(val);
      val = s.length > len ? s.slice(0, len - 1) + '…' : s;
    }
    else if (pipe.startsWith('default:')) {
      if (val === '' || val == null) val = parts[p].slice(8);
    }
  }
  return String(val ?? '');
}

function evalTpl(str, extraGlobals, depth = 0, budget = null) {
  if (str == null || depth > 8) return '';
  const flBudget = budget || { steps: 0 };
  str = String(str);
  if (str.includes('{{')) {
    let mOut = '', mi = 0, segs = 0;
    while (mi < str.length) {
      if (str[mi] === '{' && str[mi + 1] === '{' && segs < 48) {
        const end = str.indexOf('}}', mi + 2);
        if (end > mi + 2) {
          mOut += evalMustacheExpr(str.slice(mi + 2, end).trim(), extraGlobals, depth + 1, flBudget);
          segs++; mi = end + 2; continue;
        }
      }
      mOut += str[mi++];
    }
    str = mOut;
  }
  if (!str.includes('$')) return str;
  let out = '', i = 0;
  while (i < str.length) {
    if (str[i] === '$') {
      if (str[i+1] === '$') { out += '$'; i += 2; continue; }
      let j = i + 1, inQ = false, qChar = '"';
      while (j < str.length) {
        if (!inQ && (str[j] === '"' || str[j] === "'")) { inQ = true; qChar = str[j]; }
        else if (inQ && str[j] === qChar) { inQ = false; }
        else if (str[j] === '$' && !inQ) break;
        j++;
      }
      if (j < str.length && j > i + 1) { out += evalFormulaExpr(str.slice(i + 1, j), extraGlobals, null, depth, flBudget); i = j + 1; continue; }
    }
    out += str[i++];
  }
  return out;
}
function parseBbCode(input) {
  const runs = [], stack = [];
  let i = 0, buf = '';
  const flush = () => {
    if (!buf) return;
    const st = { bold: false, italic: false, underline: false, strike: false, sup: false, sub: false, color: null, scale: 1, bg: null, icon: null };
    for (const s of stack) {
      if (s.t==='b') st.bold=true;
      if (s.t==='i') st.italic=true;
      if (s.t==='u') st.underline=true;
      if (s.t==='s') st.strike=true;
      if (s.t==='sup') { st.sup=true; st.scale*=0.68; }
      if (s.t==='sub') { st.sub=true; st.scale*=0.68; }
      if (s.t==='c') st.color=s.v;
      if (s.t==='size') st.scale*=s.v;
      if (s.t==='bg') st.bg=s.v;
      if (s.t==='icon') st.icon=s.v;
    }
    runs.push({ text: buf, ...st }); buf = '';
  };
  while (i < input.length) {
    if (input[i] === '[') {
      const close = input.indexOf(']', i + 1);
      if (close > i + 1 && close - i <= 40) {
        const tag = input.slice(i + 1, close).trim(), low = tag.toLowerCase();
        if (low.startsWith('/')) {
          const idx = stack.map(x => x.t).lastIndexOf(low.slice(1));
          if (idx >= 0) { flush(); stack.splice(idx, 1); i = close + 1; continue; }
        } else if (['b','i','u','s','sup','sub'].includes(low)) { flush(); stack.push({ t: low }); i = close + 1; continue; }
        else if (low.startsWith('c=')) { flush(); stack.push({ t: 'c', v: tag.slice(2).trim() }); i = close + 1; continue; }
        else if (low.startsWith('size=')) { const sc = parseFloat(tag.slice(5)); if (Number.isFinite(sc) && sc > 0.2 && sc < 4) { flush(); stack.push({ t: 'size', v: sc }); i = close + 1; continue; } }
        else if (low.startsWith('bg=')) { flush(); stack.push({ t: 'bg', v: tag.slice(3).trim() }); i = close + 1; continue; }
        // [icon=name[:color]] is self-closing: emit an icon run immediately, do not wrap subsequent text
        else if (low.startsWith('icon=')) {
          flush();
          runs.push({ text: '', bold: false, italic: false, underline: false, strike: false, sup: false, sub: false, color: null, scale: 1, bg: null, icon: tag.slice(5).trim() });
          i = close + 1; continue;
        }
      }
    }
    buf += input[i++];
  }
  flush();
  return runs;
}


function esc(s) { return String(s ?? '').replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;').replace(/"/g,'&quot;'); }

// ---- HTML5 Canvas Renderer (Full 11-Layer KWGT Parity — 1:1 with Android CanvasRenderer.kt) ----
const ICON_PATHS = {
  sun: 'M12 7 A5 5 0 1 0 12 17 A5 5 0 1 0 12 7 M12 2 V4 M12 20 V22 M4.93 4.93 L6.34 6.34 M17.66 17.66 L19.07 19.07 M2 12 H4 M20 12 H22 M4.93 19.07 L6.34 17.66 M17.66 6.34 L19.07 4.93',
  moon: 'M20 14.5 A8 8 0 1 1 9.5 4 A6.5 6.5 0 0 0 20 14.5 Z',
  cloud: 'M6.5 19 H17.5 A4.5 4.5 0 0 0 18.2 10.1 A6 6 0 0 0 6.8 8.6 A4.5 4.5 0 0 0 6.5 19 Z',
  partly_cloudy: 'M12 3 V4.5 M5.6 5.6 L6.7 6.7 M18.4 5.6 L17.3 6.7 M8 11 A4 4 0 0 1 15.5 9.2 M7 19 H17.5 A4 4 0 0 0 18 11.1 A5.2 5.2 0 0 0 8.2 10.5 A3.8 3.8 0 0 0 7 19 Z',
  rain: 'M6.5 15 H17.5 A4 4 0 0 0 18 7.1 A5.5 5.5 0 0 0 7.2 6.2 A4 4 0 0 0 6.5 15 Z M8 18 L7 21 M12 18 L11 21 M16 18 L15 21',
  storm: 'M6.5 14 H17.5 A4 4 0 0 0 18 6.1 A5.5 5.5 0 0 0 7.2 5.2 A4 4 0 0 0 6.5 14 Z M13 14 L10 18.5 H13.5 L11 22',
  snow: 'M6.5 15 H17.5 A4 4 0 0 0 18 7.1 A5.5 5.5 0 0 0 7.2 6.2 A4 4 0 0 0 6.5 15 Z M8 18.5 H8.1 M12 19.5 H12.1 M16 18.5 H16.1',
  wind: 'M3 8 H15 A2.5 2.5 0 1 0 15 3 M3 13 H19 A2.5 2.5 0 1 1 19 18 M3 18 H11',
  droplet: 'M12 2.5 C12 2.5 5.5 10 5.5 14.5 A6.5 6.5 0 0 0 18.5 14.5 C18.5 10 12 2.5 12 2.5 Z',
  flame: 'M12 2.5 C14.5 6 18 9 18 14 A6 6 0 0 1 6 14 C6 11 7.5 8.5 9.5 6.5 C9.5 9 11 10 12 8.5 C12.5 6.5 12 2.5 12 2.5 Z',
  bolt: 'M13 2 L4.5 13.5 H11.5 L10.5 22 L19.5 10.5 H12.5 Z',
  battery: 'M3 7 H18 A1.5 1.5 0 0 1 19.5 8.5 V15.5 A1.5 1.5 0 0 1 18 17 H3 A1.5 1.5 0 0 1 1.5 15.5 V8.5 A1.5 1.5 0 0 1 3 7 Z M22 10.5 V13.5',
  clock: 'M12 3 A9 9 0 1 0 12 21 A9 9 0 1 0 12 3 M12 7 V12 L15.5 14',
  alarm: 'M12 5 A7.5 7.5 0 1 0 12 20 A7.5 7.5 0 1 0 12 5 M12 9 V12.5 L14.5 14 M5 3 L3 5 M19 3 L21 5',
  calendar: 'M4 5 H20 A1.5 1.5 0 0 1 21.5 6.5 V19.5 A1.5 1.5 0 0 1 20 21 H4 A1.5 1.5 0 0 1 2.5 19.5 V6.5 A1.5 1.5 0 0 1 4 5 Z M16 2.5 V6 M8 2.5 V6 M2.5 10 H21.5',
  play: 'M7 4.5 L19.5 12 L7 19.5 Z',
  pause: 'M7 5 H10 V19 H7 Z M14 5 H17 V19 H14 Z',
  prev: 'M18 5 L9 12 L18 19 Z M6 5 V19',
  next: 'M6 5 L15 12 L6 19 Z M18 5 V19',
  music: 'M9 18 A2.5 2.5 0 1 1 9 13 A2.5 2.5 0 1 1 9 18 M18 16 A2.5 2.5 0 1 1 18 11 A2.5 2.5 0 1 1 18 16 M11.5 15.5 V5 L20.5 3.5 V13.5',
  bell: 'M18 8 A6 6 0 0 0 6 8 C6 15 3 17 3 17 H21 C21 17 18 15 18 8 M10.3 20.5 A2 2 0 0 0 13.7 20.5',
  wifi: 'M2.5 8.5 A14 14 0 0 1 21.5 8.5 M6 12 A9 9 0 0 1 18 12 M9.5 15.5 A4.5 4.5 0 0 1 14.5 15.5 M12 19 H12.1',
  bluetooth: 'M7 7 L17 17 L12 21 V3 L17 7 L7 17',
  cpu: 'M7 7 H17 V17 H7 Z M9 2 V5 M15 2 V5 M9 19 V22 M15 19 V22 M2 9 H5 M2 15 H5 M19 9 H22 M19 15 H22',
  hard_drive: 'M3 13 H21 L19 5 H5 Z M3 13 V18 A1.5 1.5 0 0 0 4.5 19.5 H19.5 A1.5 1.5 0 0 0 21 18 V13 M7 16 H7.1 M11 16 H11.1',
  globe: 'M12 2.5 A9.5 9.5 0 1 0 12 21.5 A9.5 9.5 0 1 0 12 2.5 M2.5 12 H21.5 M12 2.5 A14 14 0 0 1 12 21.5 M12 2.5 A14 14 0 0 0 12 21.5',
  pin: 'M12 21 C12 21 18.5 14.5 18.5 9.5 A6.5 6.5 0 1 0 5.5 9.5 C5.5 14.5 12 21 12 21 Z M12 7 A2.5 2.5 0 1 0 12 12 A2.5 2.5 0 1 0 12 7',
  refresh: 'M20 12 A8 8 0 1 1 17.6 6.3 M20 4 V9 H15',
  plus: 'M12 5 V19 M5 12 H19',
  minus: 'M5 12 H19',
  check: 'M4.5 12.5 L9.5 17.5 L19.5 6.5',
  close: 'M6 6 L18 18 M18 6 L6 18',
  star: 'M12 3 L14.8 8.8 L21 9.7 L16.5 14.1 L17.6 20.4 L12 17.4 L6.4 20.4 L7.5 14.1 L3 9.7 L9.2 8.8 Z',
  heart: 'M12 20.5 C12 20.5 3.5 14.8 3.5 9 A4.5 4.5 0 0 1 12 6.8 A4.5 4.5 0 0 1 20.5 9 C20.5 14.8 12 20.5 12 20.5 Z',
  sparkle: 'M12 2 L14.5 9.5 L22 12 L14.5 14.5 L12 22 L9.5 14.5 L2 12 L9.5 9.5 Z',
  rss: 'M5 19 A1 1 0 1 0 5 17 A1 1 0 1 0 5 19 M4 11 A9 9 0 0 1 13 20 M4 4 A16 16 0 0 1 20 20',
  search: 'M10.5 4 A6.5 6.5 0 1 0 10.5 17 A6.5 6.5 0 1 0 10.5 4 M15.5 15.5 L20.5 20.5',
  home: 'M3.5 10.5 L12 3.5 L20.5 10.5 V20 H14.5 V14 H9.5 V20 H3.5 Z',
  settings: 'M12 8.5 A3.5 3.5 0 1 0 12 15.5 A3.5 3.5 0 1 0 12 8.5 M12 2.5 V5 M12 19 V21.5 M4.8 4.8 L6.6 6.6 M17.4 17.4 L19.2 19.2 M2.5 12 H5 M19 12 H21.5 M4.8 19.2 L6.6 17.4 M17.4 6.6 L19.2 4.8',
  edit: 'M4 20 H8 L19 9 L15 5 L4 16 Z M13.5 6.5 L17.5 10.5',
  link: 'M10 14 L14 10 M8.5 16.5 L6.5 18.5 A3.5 3.5 0 0 1 1.5 13.5 L4.5 10.5 A3.5 3.5 0 0 1 9.5 10.5 M15.5 7.5 L17.5 5.5 A3.5 3.5 0 0 1 22.5 10.5 L19.5 13.5 A3.5 3.5 0 0 1 14.5 13.5',
  arrow_up: 'M12 19 V5 M6 11 L12 5 L18 11',
  arrow_right: 'M5 12 H19 M13 6 L19 12 L13 18',
  timer: 'M9 2 H15 M12 6 A7.5 7.5 0 1 0 12 21 A7.5 7.5 0 1 0 12 6 M12 10 V13.5 L14.5 15',
  coffee: 'M4 8 H16 V15 A4 4 0 0 1 12 19 H8 A4 4 0 0 1 4 15 Z M16 9.5 H18.5 A2.5 2.5 0 0 1 18.5 14.5 H16 M7 4 V6 M11 4 V6',
  book: 'M4 4.5 A2.5 2.5 0 0 1 6.5 2 H20 V21 H6.5 A2.5 2.5 0 0 1 4 18.5 Z M4 18.5 A2.5 2.5 0 0 1 6.5 16 H20',
  apps: 'M4 4 H10 V10 H4 Z M14 4 H20 V10 H14 Z M4 14 H10 V20 H4 Z M14 14 H20 V20 H14 Z',
  lock: 'M5 11 H19 V20 H5 Z M8 11 V7.5 A4 4 0 0 1 16 7.5 V11',
  thermometer: 'M14 14.76 V5 A2 2 0 0 0 10 5 V14.76 A4 4 0 1 0 14 14.76 Z'
};
const imgCache = new Map();
// Only data:image/ URLs are loaded automatically. Remote http(s):// image URLs in shared/imported widget
// documents must NOT silently fire network requests on canvas render (tracking beacons, LAN probing, SSRF).
// Authors embedding images use data: URIs; the Android app fetches picture wallpapers separately via its
// own guarded network stack, never through this canvas path.
function isLoadableImageUrl(url) {
  return typeof url === 'string' && /^data:image\//i.test(url);
}
function getLoadedImg(url) {
  if (!isLoadableImageUrl(url)) return null;
  if (imgCache.has(url)) return imgCache.get(url);
  const im = new Image(); im.crossOrigin = 'anonymous';
  im.onload = () => { imgCache.set(url, im); renderCanvas(); };
  im.onerror = () => { imgCache.set(url, null); };
  imgCache.set(url, null); im.src = url;
  return null;
}

function roundRectRadiiPath(ctx, x, y, w, h, radii) {
  ctx.beginPath();
  if (!(w > 0) || !(h > 0)) return;
  const maxR = Math.max(0, Math.min(w, h) / 2);
  const [tl, tr, br, bl] = radii.map(r => Math.min(Math.max(0, Number(r) || 0), maxR));
  ctx.moveTo(x + tl, y);
  ctx.arcTo(x + w, y, x + w, y + h, tr);
  ctx.arcTo(x + w, y + h, x, y + h, br);
  ctx.arcTo(x, y + h, x, y, bl);
  ctx.arcTo(x, y, x + w, y, tl);
  ctx.closePath();
}
function roundRectPath(ctx, x, y, w, h, r) {
  roundRectRadiiPath(ctx, x, y, w, h, [r, r, r, r]);
}
function buildShapePath(ctx, layer, x, y, w, h, extraGlobals) {
  const k = layer.kind || 'round_rect';
  const cx = x + w/2, cy = y + h/2, rx = w/2, ry = h/2;
  // Wave 2A: superellipse squircle via exp — check BEFORE rect/squircle early returns so exp matches Android 1:1.
  // squircle kind OR (exp >= 1 && exp !== 4 && (round_rect || rect)) triggers the superellipse path.
  const expVal = layer.exp != null ? Number(layer.exp) : null;
  const isSuperellipse = k === 'squircle' || (expVal != null && Number.isFinite(expVal) && expVal >= 1 && expVal !== 4 && (k === 'round_rect' || k === 'rect'));
  if (isSuperellipse) {
    const n = (expVal != null && Number.isFinite(expVal)) ? Math.max(1, Math.min(12, expVal)) : 4;
    const steps = 64;
    ctx.beginPath();
    for (let i = 0; i <= steps; i++) {
      const a = (i / steps) * Math.PI * 2 - Math.PI / 2;
      const cosA = Math.cos(a), sinA = Math.sin(a);
      const px = cx + Math.sign(cosA) * Math.pow(Math.abs(cosA), 2 / n) * rx;
      const py = cy + Math.sign(sinA) * Math.pow(Math.abs(sinA), 2 / n) * ry;
      if (i === 0) ctx.moveTo(px, py); else ctx.lineTo(px, py);
    }
    ctx.closePath();
    return;
  }
  if (k === 'rect') { ctx.beginPath(); ctx.rect(x, y, w, h); return; }
  if (k === 'circle') { ctx.beginPath(); ctx.arc(cx, cy, Math.min(rx, ry), 0, Math.PI*2); return; }
  if (k === 'oval') { ctx.beginPath(); ctx.ellipse(cx, cy, rx, ry, 0, 0, Math.PI*2); return; }
  if (k === 'capsule') { roundRectPath(ctx, x, y, w, h, Math.min(w, h)/2); return; }
  if (k === 'squircle') { roundRectPath(ctx, x, y, w, h, Math.min(w, h)*0.28); return; }
  if (k === 'rhombus') { ctx.beginPath(); ctx.moveTo(cx,y); ctx.lineTo(x+w,cy); ctx.lineTo(cx,y+h); ctx.lineTo(x,cy); ctx.closePath(); return; }
  if (k === 'triangle') { ctx.beginPath(); ctx.moveTo(cx,y); ctx.lineTo(x+w,y+h); ctx.lineTo(x,y+h); ctx.closePath(); return; }
  if (k === 'polygon' || k === 'star') {
    const sides = Math.max(3, Math.min(16, layer.sides || (k === 'star' ? 5 : 6)));
    const pts = k === 'star' ? sides * 2 : sides;
    const rad = Math.min(rx, ry);
    // Wave 2A: innerRatio controls the inner radius of stars (default 0.44)
    const innerRatio = k === 'star' ? Math.max(0.05, Math.min(0.95, Number(layer.innerRatio) || 0.44)) : 1;
    ctx.beginPath();
    for (let i = 0; i < pts; i++) {
      const a = (i * Math.PI * 2 / pts) - Math.PI/2;
      const rr = (k === 'star' && i % 2 === 1) ? rad * innerRatio : rad;
      const px = cx + Math.cos(a)*rr, py = cy + Math.sin(a)*rr;
      if (i === 0) ctx.moveTo(px, py); else ctx.lineTo(px, py);
    }
    ctx.closePath(); return;
  }
  if (k === 'arc' || k === 'pie') {
    const rawSa = parseFloat(evalTpl(layer.startAngle ?? -90, extraGlobals));
    const rawSw = parseFloat(evalTpl(layer.sweepAngle ?? 270, extraGlobals));
    const sa = ((Number.isFinite(rawSa) ? rawSa : -90) * Math.PI) / 180;
    const sw = ((Number.isFinite(rawSw) ? rawSw : 270) * Math.PI) / 180;
    ctx.beginPath();
    if (k === 'pie') ctx.moveTo(cx, cy);
    ctx.arc(cx, cy, Math.min(rx, ry), sa, sa + sw);
    if (k === 'pie') ctx.closePath();
    return;
  }
  if (k === 'line') { ctx.beginPath(); ctx.moveTo(x, cy); ctx.lineTo(x+w, cy); return; }
  if (Array.isArray(layer.radii) && layer.radii.length === 4) { roundRectRadiiPath(ctx, x, y, w, h, layer.radii); return; }
  roundRectPath(ctx, x, y, w, h, layer.radius ?? 14);
}
function makeFillStyle(ctx, fill, x, y, w, h, extraGlobals) {
  if (!fill || fill.mode === 'none') return null;
  const stops = Array.isArray(fill.stops) && fill.stops.length >= 2 ? fill.stops : null;
  const addStops = (g) => {
    if (stops) {
      stops.forEach((st, idx) => {
        const pos = (st.pos != null && st.pos >= 0) ? Math.max(0, Math.min(1, Number(st.pos))) : (idx / Math.max(1, stops.length - 1));
        g.addColorStop(pos, toCssColor(evalTpl(st.color || '#FFFFFF', extraGlobals), '#FFFFFF'));
      });
    } else {
      const c1 = toCssColor(evalTpl(fill.color || '#FFFFFF', extraGlobals), '#FFFFFF');
      const c2 = fill.endColor ? toCssColor(evalTpl(fill.endColor, extraGlobals), c1) : c1;
      const cm = fill.midColor ? toCssColor(evalTpl(fill.midColor, extraGlobals), '') : '';
      g.addColorStop(0, c1); if (cm) g.addColorStop(0.5, cm); g.addColorStop(1, c2);
    }
  };
  const geo = Array.isArray(fill.geo) ? fill.geo : [];
  const geoFinite = (vals) => vals.every(v => Number.isFinite(Number(v)));
  if (fill.mode === 'linear') {
    if (geo.length === 4) {
      if (geoFinite(geo)) {
        const g = ctx.createLinearGradient(x + Number(geo[0]) * w, y + Number(geo[1]) * h, x + Number(geo[2]) * w, y + Number(geo[3]) * h);
        addStops(g); return g;
      }
    } else {
      const angleRaw = Number(fill.angle ?? 145);
      if (Number.isFinite(angleRaw)) {
        // CSS gradient line: through the centre, just long enough that the far corners land on 0% and 100%.
        const rad = (angleRaw * Math.PI) / 180, c = Math.cos(rad), s = Math.sin(rad);
        const half = (Math.abs(w * c) + Math.abs(h * s)) / 2, cx = x + w/2, cy = y + h/2;
        const g = ctx.createLinearGradient(cx - c * half, cy - s * half, cx + c * half, cy + s * half);
        addStops(g); return g;
      }
    }
  }
  if (fill.mode === 'radial') {
    const [gx, gy, gr] = geo.length === 3 ? geo : [0.5, 0.5, 0.6];
    if (geoFinite([gx, gy, gr])) {
      const g = ctx.createRadialGradient(x + Number(gx) * w, y + Number(gy) * h, 1, x + Number(gx) * w, y + Number(gy) * h, Math.max(1, Math.max(w, h) * Number(gr)));
      addStops(g); return g;
    }
  }
  if (fill.mode === 'sweep' && typeof ctx.createConicGradient === 'function') {
    const angleRaw = Number(fill.angle ?? 0);
    if (Number.isFinite(angleRaw)) {
      const g = ctx.createConicGradient((angleRaw * Math.PI) / 180, x + w/2, y + h/2);
      addStops(g); return g;
    }
  }
  return toCssColor(evalTpl(fill.color || '#FFFFFF', extraGlobals), '#FFFFFF');
}

const webTexCache = new Map();
function drawWebTexture(ctx, fill) {
  const kind = String(fill?.texture || '').trim().toLowerCase();
  if (!kind || typeof document === 'undefined') return;
  let patCanvas = webTexCache.get(kind);
  if (!patCanvas) {
    patCanvas = document.createElement('canvas');
    patCanvas.width = 16; patCanvas.height = 16;
    const tc = patCanvas.getContext('2d');
    if (kind === 'grain') {
      let seed = 0x517CC1B7;
      for (let py = 0; py < 16; py++) {
        for (let px = 0; px < 16; px++) {
          seed = (Math.imul(seed, 1664525) + 1013904223) | 0;
          const v = (seed >>> 24) & 0xFF;
          tc.fillStyle = v > 128 ? `rgba(255,255,255,${((v - 128) / 127).toFixed(2)})` : `rgba(0,0,0,${((128 - v) / 128).toFixed(2)})`;
          tc.fillRect(px, py, 1, 1);
        }
      }
    } else if (kind === 'dots') {
      tc.fillStyle = '#000000';
      tc.beginPath(); tc.arc(4, 4, 1.1, 0, Math.PI * 2); tc.arc(12, 12, 1.1, 0, Math.PI * 2); tc.fill();
    } else if (kind === 'grid') {
      tc.strokeStyle = '#000000'; tc.lineWidth = 1;
      tc.beginPath(); tc.moveTo(0, 0.5); tc.lineTo(16, 0.5); tc.moveTo(0.5, 0); tc.lineTo(0.5, 16); tc.stroke();
    } else if (kind === 'hatch') {
      tc.strokeStyle = '#000000'; tc.lineWidth = 1;
      tc.beginPath(); tc.moveTo(0, 16); tc.lineTo(16, 0); tc.stroke();
    } else if (kind === 'waves') {
      tc.strokeStyle = '#000000'; tc.lineWidth = 1;
      tc.beginPath();
      for (let px = 0; px <= 16; px++) {
        const py = 8 + Math.sin((px / 16) * Math.PI * 2) * 3;
        if (px === 0) tc.moveTo(px, py); else tc.lineTo(px, py);
      }
      tc.stroke();
      tc.beginPath();
      for (let px = 0; px <= 16; px++) {
        const py = 8 + Math.sin((px / 16) * Math.PI * 2 + Math.PI) * 3;
        if (px === 0) tc.moveTo(px, py); else tc.lineTo(px, py);
      }
      tc.stroke();
    } else if (kind === 'crosshatch') {
      tc.strokeStyle = '#000000'; tc.lineWidth = 1;
      tc.beginPath(); tc.moveTo(0, 16); tc.lineTo(16, 0); tc.stroke();
      tc.beginPath(); tc.moveTo(0, 0); tc.lineTo(16, 16); tc.stroke();
    } else if (kind === 'checker') {
      tc.fillStyle = '#000000';
      tc.fillRect(0, 0, 8, 8); tc.fillRect(8, 8, 8, 8);
    } else if (kind === 'scanlines') {
      tc.fillStyle = '#000000';
      for (let py = 0; py < 16; py += 2) tc.fillRect(0, py, 16, 1);
    } else if (kind === 'noise-color') {
      let seed = 0x9E3779B9;
      for (let py = 0; py < 16; py++) {
        for (let px = 0; px < 16; px++) {
          seed = (Math.imul(seed, 1664525) + 1013904223) | 0;
          const r = (seed >>> 16) & 0xFF, g = (seed >>> 8) & 0xFF, b = seed & 0xFF;
          tc.fillStyle = `rgba(${r},${g},${b},0.5)`;
          tc.fillRect(px, py, 1, 1);
        }
      }
    } else {
      return;
    }
    webTexCache.set(kind, patCanvas);
  }
  const pat = ctx.createPattern(patCanvas, 'repeat');
  if (!pat) return;
  ctx.save();
  ctx.globalAlpha *= Math.max(0.01, Math.min(0.5, Number(fill.textureAlpha) || 0.08));
  ctx.fillStyle = pat;
  ctx.fill();
  ctx.restore();
}

function applyShadow(ctx, shadow, extraGlobals) {
  if (!shadow || shadow.inset) return;
  const r = Number(shadow.r ?? shadow.blur) || 0;
  if (!(r > 0 || shadow.dx || shadow.dy)) return;
  ctx.shadowColor = toCssColor(evalTpl(shadow.color || '#38121417', extraGlobals), 'rgba(18,20,23,0.22)');
  ctx.shadowBlur = r;
  ctx.shadowOffsetX = Number(shadow.dx) || 0;
  ctx.shadowOffsetY = Number(shadow.dy) || 0;
}
function mapBlendMode(b) {
  const m = {
    multiply: 'multiply', screen: 'screen', overlay: 'overlay', darken: 'darken', lighten: 'lighten',
    soft_light: 'soft-light', color_dodge: 'color-dodge', dst_in: 'destination-in', dst_out: 'destination-out',
    add: 'lighter', xor: 'xor', src_in: 'source-in', src_atop: 'source-atop',
    difference: 'difference', exclusion: 'exclusion'
  };
  return m[String(b || '').toLowerCase()] || 'source-over';
}
function matchesWhenSize(whenSize, W, H) {
  const raw = String(whenSize || '').trim().toLowerCase();
  if (!raw) return true;
  const isCompact = W < 210, isTall = H >= 220, isLarge = W >= 260 && H >= 220, isWide = W >= 210;
  const aspect = H > 0 ? W / H : 1;

  // Evaluate a single condition token (keyword or numeric query like w>=280, h<100, aspect>=1.5)
  const evalToken = (tok) => {
    const neg = tok.startsWith('!');
    const k = neg ? tok.slice(1) : tok;
    let m = true;
    if (k === 'compact' || k === 'small') m = isCompact;
    else if (k === 'wide' || k === 'medium') m = isWide && !isLarge;
    else if (k === 'tall') m = isTall;
    else if (k === 'large') m = isLarge;
    else {
      // Numeric container queries: w>=280, w>200, w<=180, w<160, h>=150, h<100, aspect>=1.5, ar<1.0
      const nm = k.match(/^(w|h|aspect|ar)\s*(>=|<=|>|<|=)\s*(\d+(?:\.\d+)?)$/);
      if (nm) {
        const dim = nm[1] === 'w' ? W : nm[1] === 'h' ? H : aspect;
        const op = nm[2], val = parseFloat(nm[3]);
        if (op === '>=') m = dim >= val;
        else if (op === '<=') m = dim <= val;
        else if (op === '>') m = dim > val;
        else if (op === '<') m = dim < val;
        else m = Math.abs(dim - val) < 0.001;
      } else {
        m = false; // unknown token never matches
      }
    }
    return neg ? !m : m;
  };

  // Collapse whitespace inside numeric queries and around `&`, then split on `,`, `|`, and whitespace as OR separators (matches WidgetDocument.kt).
  const collapsed = raw
    .replace(/\b(w|h|aspect|ar)\s*(>=|<=|>|<|=)\s*([0-9.]+)/g, '$1$2$3')
    .replace(/\s*&\s*/g, '&');
  const orGroups = collapsed.split(/[,|\s]+/).filter(Boolean);
  if (!orGroups.length) return true;
  for (const group of orGroups) {
    const andTokens = group.split('&').map(s => s.trim()).filter(Boolean);
    if (!andTokens.length) continue;
    if (andTokens.every(evalToken)) return true;
  }
  return false;
}
function resolveRepeatItemsWeb(layer, extraGlobals) {
  // Fetch raw items up to 256, apply filter/sort FIRST, then slice to limit AFTER (matching Android).
  const limit = Math.max(1, Math.min(VWGT2_LIMITS.maxRepeat, Number(layer.limit) || 5));
  const cap = 256; // raw fetch cap before filter/sort
  const src = String(evalTpl(layer.source || '', extraGlobals)).trim();
  const low = src.toLowerCase();
  const out = [];
  if (low.startsWith('api.')) {
    const node = resolveApiRawNode(src.slice(4));
    if (Array.isArray(node)) {
      for (const el of node.slice(0, cap)) {
        const m = {};
        if (el && typeof el === 'object') {
          for (const [k, v] of Object.entries(el)) {
            if (v == null) continue;
            if (typeof v === 'object' && !Array.isArray(v)) {
              for (const [sk, sv] of Object.entries(v)) if (sv != null) m[k + '.' + sk] = String(sv);
              m[k] = JSON.stringify(v);
            } else {
              m[k] = String(v);
            }
          }
        } else if (el != null) {
          m.value = String(el);
        }
        out.push(m);
      }
    }
  } else if (low === 'calendar.events') {
    for (const ev of (sim.events || []).slice(0, cap)) {
      out.push({ title: ev.title || '', time: ev.time || '', location: ev.location || '' });
    }
  } else if (low === 'weather.daily' || low === 'weather.hourly') {
    // Same values as wf()/wfh(), so a repeat and a formula never disagree.
    const daily = low === 'weather.daily', n = Math.min(cap, (daily ? sim.forecast : sim.hourly).length);
    for (let i = 0; i < n; i++) {
      const f = (k) => String(evalTpl(`$${daily ? 'wf' : 'wfh'}(${i},${k})$`));
      out.push(daily
        ? { day: f('day'), max: f('max'), min: f('min'), condition: f('cond'), icon: f('icon'), rain: f('rain') }
        : { hour: f('hour'), temp: f('temp'), rain: f('rain'), icon: f('icon') });
    }
  } else if (low === 'bluetooth.devices') {
    for (const d of (sim.bluetoothDevices || []).slice(0, cap)) {
      out.push({ name: d.name || '', battery: (d.batteryPct >= 0 && d.batteryPct <= 100) ? `${d.batteryPct}%` : '—', level: String(d.batteryPct >= 0 ? d.batteryPct : 0), type: d.deviceType || 'audio', connected: d.connected ? '1' : '0' });
    }
  } else if (low === 'usage.topapps') {
    const fmtMin = (m) => { if (m <= 0) return '0m'; const h = Math.floor(m / 60), r = m % 60; return h > 0 && r > 0 ? `${h}h ${r}m` : (h > 0 ? `${h}h` : `${r}m`); };
    for (const a of (sim.screenTime?.topApps || []).slice(0, cap)) {
      out.push({ name: a.label || '', pkg: a.pkg || '', minutes: String(a.minutesToday || 0), time: fmtMin(a.minutesToday || 0), pct: String(a.pct || 0) });
    }
  }
  // Apply filter (data-filter): a formula evaluated per-item; truthy keeps the item
  const filterExpr = String(layer.filter || '').trim();
  let filtered = out;
  if (filterExpr) {
    filtered = out.filter((item, idx) => {
      const ig = buildRepeatItemGlobals(extraGlobals, layer.itemVar, idx, item);
      let result;
      if (filterExpr.includes('$') || filterExpr.includes('{')) {
        // Template expression: evalTpl handles $...$ and {{...}}
        result = evalTpl(filterExpr, ig);
        // If the result still contains comparison operators, evaluate as formula
        if (/[<>=!]/.test(result)) {
          result = evalFormulaExpr(result, ig);
        }
      } else {
        // Pure formula expression
        result = evalFormulaExpr(filterExpr, ig);
      }
      return kwgtToBool(result);
    });
  }
  // Apply sortBy (data-sort-by) + sortDir (data-sort-dir="asc|desc")
  const sortBy = String(layer.sortBy || '').trim();
  if (sortBy && filtered.length > 1) {
    const dir = String(layer.sortDir || 'asc').toLowerCase() === 'desc' ? -1 : 1;
    filtered = [...filtered].sort((a, b) => {
      const va = a[sortBy] ?? a[sortBy.toLowerCase()] ?? '';
      const vb = b[sortBy] ?? b[sortBy.toLowerCase()] ?? '';
      const na = parseFloat(va), nb = parseFloat(vb);
      if (Number.isFinite(na) && Number.isFinite(nb)) return (na - nb) * dir;
      return String(va).localeCompare(String(vb)) * dir;
    });
  }
  // Slice to limit AFTER filter/sort (matching Android R2)
  return filtered.slice(0, limit);
}
function buildRepeatItemGlobals(extraGlobals, itemVar, idx, fields) {
  const prefix = itemVar || 'item';
  const next = [...(extraGlobals || []), { name: 'index', value: String(idx) }, { name: 'index1', value: String(idx + 1) }];
  if (fields.value !== undefined) next.push({ name: prefix, value: fields.value });
  for (const [k, v] of Object.entries(fields)) next.push({ name: prefix + '.' + k, value: v });
  return next;
}
function resolveSize(spec, avail) {
  if (spec == null || spec === 'wrap') return null;
  if (spec === 'match') return avail;
  const s = String(spec).trim();
  if (s.endsWith('%')) {
    const pct = parseFloat(s.slice(0, -1));
    return Number.isFinite(pct) ? (pct / 100) * avail : null;
  }
  const n = parseFloat(s);
  return Number.isFinite(n) ? n : null;
}
function fontCss(layer, bold, italic, scale = 1, extraGlobals) {
  let rawFont = String(layer.font || 'sans');
  if (rawFont.includes('$') || rawFont.includes('{{')) rawFont = evalTpl(rawFont, extraGlobals).trim() || 'sans';
  const low = rawFont.toLowerCase();
  const fam = low === 'serif' ? 'Georgia, serif'
    : (low === 'mono' || low === 'monospace') ? 'ui-monospace, Menlo, monospace'
    : low === 'condensed' ? '"Roboto Condensed", "Arial Narrow", sans-serif'
    : low === 'sans' ? '-apple-system, Inter, Roboto, sans-serif'
    : `"${rawFont.replace(/["\\]/g, '')}", -apple-system, Inter, Roboto, sans-serif`;
  return `${italic || layer.italic ? 'italic ' : ''}${bold ? 700 : (layer.weight || 400)} ${((layer.size || 16) * scale).toFixed(1)}px ${fam}`;
}

let _letterSpacingProbe = null;
function ctxSupportsLetterSpacing(ctx) {
  if (_letterSpacingProbe !== null) return _letterSpacingProbe;
  try { _letterSpacingProbe = !!(ctx && 'letterSpacing' in ctx); } catch { _letterSpacingProbe = false; }
  return _letterSpacingProbe;
}
function layerLetterSpacingPx(layer) {
  return (Number(layer?.ls) || 0) * (Number(layer?.size) || 16);
}
function measureTextForLayer(ctx, text, layer) {
  const s = String(text ?? '');
  const lsPx = layerLetterSpacingPx(layer);
  if (!lsPx || ctxSupportsLetterSpacing(ctx)) return ctx.measureText(s).width;
  let w = 0;
  const chars = [...s];
  for (const ch of chars) w += ctx.measureText(ch).width;
  return w + Math.max(0, chars.length - 1) * lsPx;
}
function drawTextForLayer(ctx, text, x, y, layer, mode = 'fill') {
  const s = String(text ?? '');
  const lsPx = layerLetterSpacingPx(layer);
  if (!lsPx || ctxSupportsLetterSpacing(ctx)) {
    if (mode === 'stroke') ctx.strokeText(s, x, y); else ctx.fillText(s, x, y);
    return;
  }
  const chars = [...s];
  const widths = [];
  let total = 0;
  for (const ch of chars) { const w = ctx.measureText(ch).width; widths.push(w); total += w; }
  total += Math.max(0, chars.length - 1) * lsPx;
  let cx = ctx.textAlign === 'center' ? x - total / 2 : (ctx.textAlign === 'right' || ctx.textAlign === 'end') ? x - total : x;
  for (let i = 0; i < chars.length; i++) {
    if (mode === 'stroke') ctx.strokeText(chars[i], cx, y); else ctx.fillText(chars[i], cx, y);
    cx += widths[i] + lsPx;
  }
}
// Wave 2A: apply variable font axes + word/letter spacing to a canvas context when supported
function applyTextExtras(ctx, layer) {
  if (layer.axes && typeof layer.axes === 'object' && Object.keys(layer.axes).length > 0) {
    try {
      const parts = Object.entries(layer.axes).map(([k, v]) => `"${k}" ${v}`);
      ctx.fontVariationSettings = parts.join(', ');
    } catch {}
  }
  try { ctx.wordSpacing = `${Number(layer.wordSp) || 0}px`; } catch {}
  try { ctx.letterSpacing = `${layerLetterSpacingPx(layer)}px`; } catch {}
}
function measureLayer(ctx, layer, availW, availH, extraGlobals) {
  const t = layer.t || {};
  let ew = resolveSize(t.w, availW), eh = resolveSize(t.h, availH);
  // Apply LayerTransform clamping: minW/maxW/minH/maxH/ar
  const minW = Number(t.minW), maxW = Number(t.maxW), minH = Number(t.minH), maxH = Number(t.maxH), ar = Number(t.ar);
  const hasMinW = Number.isFinite(minW) && minW > 0;
  const hasMaxW = Number.isFinite(maxW) && maxW > 0;
  const hasMinH = Number.isFinite(minH) && minH > 0;
  const hasMaxH = Number.isFinite(maxH) && maxH > 0;
  const hasAr = Number.isFinite(ar) && ar > 0;
  if (ew != null && eh != null) {
    // Both explicit: apply clamping
    if (hasMinW) ew = Math.max(ew, minW);
    if (hasMaxW) ew = Math.min(ew, maxW);
    if (hasMinH) eh = Math.max(eh, minH);
    if (hasMaxH) eh = Math.min(eh, maxH);
    if (hasAr && !hasMinH && !hasMaxH) eh = ew / ar;
    else if (hasAr && !hasMinW && !hasMaxW) ew = eh * ar;
    return [ew, eh];
  }
  let iw = 80, ih = 32;
  if (layer.type === 'text') {
    let raw = evalTpl(layer.text || '', extraGlobals);
    if (layer.case === 'upper') raw = raw.toUpperCase();
    else if (layer.case === 'lower') raw = raw.toLowerCase();
    else if (layer.case === 'cap') raw = raw.replace(/\b\w/g, c => c.toUpperCase());
    const lines = raw.split('\n').slice(0, Math.max(1, layer.maxLines || 1));
    let maxW = 0;
    for (const line of lines) {
      let lw = 0;
      for (const r of parseBbCode(line)) { ctx.font = fontCss(layer, r.bold, r.italic, r.scale, extraGlobals); applyTextExtras(ctx, layer); lw += measureTextForLayer(ctx, r.text, layer); }
      maxW = Math.max(maxW, lw);
    }
    const lh = (layer.size || 16) * (layer.lh || 1.18);
    iw = Math.min(availW, Math.max(18, maxW + 6));
    ih = Math.max(14, lh * lines.length);
  } else if (layer.type === 'shape') { iw = 80; ih = 80; }
  else if (layer.type === 'progress') { iw = layer.kind === 'linear' || layer.kind === 'seg_bar' || layer.kind === 'dots' ? availW : 112; ih = layer.kind === 'dots' ? (layer.dotLabels?.length ? 28 : 14) : layer.kind === 'linear' || layer.kind === 'seg_bar' ? (layer.thickness || 8) : 112; }
  else if (layer.type === 'clock') { iw = 136; ih = 136; }
  else if (layer.type === 'chart') { iw = availW; ih = 48; }
  else if (layer.type === 'icon') { iw = 24; ih = 24; }
  else if (layer.type === 'image') { iw = 64; ih = 64; }
  else if (layer.type === 'calendar') { iw = availW; ih = 172; }
  else if (layer.type === 'path') { iw = 48; ih = 48; }
  else if (layer.type === 'heatmap') { iw = availW; ih = 72; }
  else if (layer.type === 'qr') { iw = 96; ih = 96; }
  else if (layer.type === 'visualizer') { iw = 220; ih = 56; }
  else if (layer.type === 'shader') { iw = availW; ih = availH; }
  else if (layer.type === 'particles') { iw = availW; ih = availH; }
  else if (layer.type === 'repeat') {
    const items = resolveRepeatItemsWeb(layer, extraGlobals);
    const ch = layer.children || [];
    if (!items.length || !ch.length) {
      // Empty state: data-empty text
      if (!items.length && layer.empty) {
        const emptyLayer = { type: 'text', text: String(layer.empty), size: 12, color: '#626B7A', align: 'center', t: { w: 'match', h: 'wrap' } };
        const [ew2, eh2] = measureLayer(ctx, emptyLayer, availW, availH, extraGlobals);
        return [ew ?? ew2, eh ?? eh2];
      }
      return [ew ?? 1, eh ?? 1];
    }
    const horiz = layer.dir === 'h', gap = layer.gap ?? 6;
    const cols = Math.max(1, Math.min(6, Number(layer.cols) || 0));
    const tpl = ch.length === 1 ? ch[0] : { type: 'stack', dir: 'h', align: layer.align || 'start', children: ch, t: { w: 'match', h: 'wrap' } };
    if (cols > 1) {
      // Grid layout: N columns
      const cellW = (availW - gap * (cols - 1)) / cols;
      let totalH = 0, rowH = 0, itemsInRow = 0;
      items.forEach((it, idx) => {
        const ig = buildRepeatItemGlobals(extraGlobals, layer.itemVar, idx, it);
        const [cw, chh] = measureLayer(ctx, tpl, cellW, availH, ig);
        rowH = Math.max(rowH, chh);
        itemsInRow++;
        if (itemsInRow >= cols || idx === items.length - 1) {
          totalH += rowH + (totalH > 0 ? gap : 0);
          rowH = 0; itemsInRow = 0;
        }
      });
      iw = availW; ih = totalH;
    } else {
      let main = 0, cross = 0;
      items.forEach((it, idx) => {
        const ig = buildRepeatItemGlobals(extraGlobals, layer.itemVar, idx, it);
        const [cw, chh] = measureLayer(ctx, tpl, availW, availH, ig);
        main += (horiz ? cw : chh) + (idx > 0 ? gap : 0);
        cross = Math.max(cross, horiz ? chh : cw);
      });
      iw = horiz ? main : cross; ih = horiz ? cross : main;
    }
  }
  else if (layer.type === 'overlap' || layer.type === 'komponent') { iw = availW; ih = availH; }
  else if (layer.type === 'stack') {
    const horiz = layer.dir === 'h', gap = layer.gap ?? 6, ch = (layer.children || []).filter(c => matchesWhenSize(c.t?.when, doc.w || widgetW || 336, doc.h || widgetH || 168));
    // StackGroup: wrap / cols / autoFit grid layout
    const wrap = !!layer.wrap;
    const cols = Math.max(1, Math.min(12, Number(layer.cols) || 0));
    const autoFit = Number(layer.autoFit) > 0 ? Number(layer.autoFit) : 0;
    const crossGap = (layer.crossGap != null && Number.isFinite(Number(layer.crossGap))) ? Number(layer.crossGap) : gap;
    if (cols > 1 || autoFit > 0) {
      // Grid layout: N columns or auto-fit columns. Advance rows every effectiveCols children.
      const effectiveCols = cols > 1 ? cols : Math.max(1, Math.floor((availW + gap) / (autoFit + gap)));
      const cellW = (availW - gap * (effectiveCols - 1)) / effectiveCols;
      let totalH = 0, rows = 0, curRowH = 0, itemsInRow = 0;
      for (let i = 0; i < ch.length; i++) {
        const [, chh] = measureLayer(ctx, ch[i], cellW, availH, extraGlobals);
        curRowH = Math.max(curRowH, chh);
        itemsInRow++;
        if (itemsInRow >= effectiveCols || i === ch.length - 1) {
          totalH += curRowH + (rows > 0 ? crossGap : 0);
          rows++;
          curRowH = 0;
          itemsInRow = 0;
        }
      }
      iw = availW;
      ih = totalH;
    } else if (wrap) {
      // Flex-wrap: flow children, wrapping to new rows when exceeding availW (horiz) or availH (vert)
      const mainAvail = horiz ? availW : availH;
      let main = 0, cross = 0, lineMain = 0, lineCross = 0, lines = 1;
      for (let i = 0; i < ch.length; i++) {
        const [cw, chh] = measureLayer(ctx, ch[i], availW, availH, extraGlobals);
        const childMain = horiz ? cw : chh;
        const childCross = horiz ? chh : cw;
        if (lineMain + childMain > mainAvail && lineMain > 0) {
          main = Math.max(main, lineMain);
          cross += lineCross + crossGap;
          lines++;
          lineMain = childMain;
          lineCross = childCross;
        } else {
          lineMain += childMain + (lineMain > 0 ? gap : 0);
          lineCross = Math.max(lineCross, childCross);
        }
      }
      main = Math.max(main, lineMain);
      cross += lineCross;
      iw = horiz ? Math.min(main, availW) : cross;
      ih = horiz ? cross : Math.min(main, availH);
    } else {
      let main = 0, cross = 0;
      for (let i = 0; i < ch.length; i++) {
        const [cw, chh] = measureLayer(ctx, ch[i], availW, availH, extraGlobals);
        main += (horiz ? cw : chh) + (i > 0 ? gap : 0);
        cross = Math.max(cross, horiz ? chh : cw);
      }
      iw = horiz ? main : cross; ih = horiz ? cross : main;
    }
  }
  // Apply clamping to computed intrinsic size
  let finalW = ew ?? iw, finalH = eh ?? ih;
  if (hasMinW) finalW = Math.max(finalW, minW);
  if (hasMaxW) finalW = Math.min(finalW, maxW);
  if (hasMinH) finalH = Math.max(finalH, minH);
  if (hasMaxH) finalH = Math.min(finalH, maxH);
  if (hasAr) {
    if (ew == null && eh != null) finalW = finalH * ar;
    else if (eh == null && ew != null) finalH = finalW / ar;
    else if (ew == null && eh == null) finalH = finalW / ar;
  }
  return [finalW, finalH];
}
function computeAnchoredPos(anchor, px, py, pw, ph, w, h, ox, oy) {
  let x = px, y = py;
  const a = anchor || 'c';
  if (a === 'tc' || a === 'c' || a === 'bc') x = px + (pw - w) / 2;
  else if (a === 'tr' || a === 'cr' || a === 'br') x = px + pw - w;
  if (a === 'cl' || a === 'c' || a === 'cr') y = py + (ph - h) / 2;
  else if (a === 'bl' || a === 'bc' || a === 'br') y = py + ph - h;
  return [x + ox, y + oy];
}
// ---- KLWP Animation Evaluator (1:1 parity with Kotlin AnimationEvaluator.kt) ----
// Cubic-bezier easing solver: given x1,y1,x2,y2 control points, returns y for input x (0..1).
// Uses Newton-Raphson with bisection fallback, matching Android's PathInterpolator behavior.
function solveCubicBezier(t, x1, y1, x2, y2) {
  const x = Math.max(0, Math.min(1, Number(t) || 0));
  if (x <= 0) return 0;
  if (x >= 1) return 1;
  const cx = 3 * x1, bx = 3 * (x2 - x1) - cx, ax = 1 - cx - bx;
  const cy = 3 * y1, by = 3 * (y2 - y1) - cy, ay = 1 - cy - by;
  const sampleX = (s) => ((ax * s + bx) * s + cx) * s;
  const sampleY = (s) => ((ay * s + by) * s + cy) * s;
  const sampleDX = (s) => (3 * ax * s + 2 * bx) * s + cx;
  // Newton-Raphson (clamped/bracketed to [0, 1] — fall back to bisection if iteration escapes)
  let s = x;
  for (let i = 0; i < 8; i++) {
    const xv = sampleX(s) - x;
    if (Math.abs(xv) < 1e-6) return sampleY(s);
    const d = sampleDX(s);
    if (Math.abs(d) < 1e-6) break;
    const next = s - xv / d;
    if (!Number.isFinite(next) || next < 0 || next > 1) break;
    s = next;
  }
  // Bisection fallback
  let lo = 0, hi = 1;
  s = 0.5;
  for (let i = 0; i < 24; i++) {
    const xv = sampleX(s);
    if (Math.abs(xv - x) < 1e-6) break;
    if (xv < x) lo = s; else hi = s;
    s = (lo + hi) / 2;
  }
  return sampleY(s);
}

// Spring easing evaluator: damped harmonic oscillator step response.
// stiffness (e.g. 240), damping (e.g. 16) — matches Android SpringAnimation defaults.
function evalSpring(t, stiffness, damping) {
  const x = Math.max(0, Math.min(1, Number(t) || 0));
  if (x <= 0) return 0;
  if (x >= 1) return 1;
  const k = Math.max(1, Number(stiffness) || 240);
  const c = Math.max(0, Number(damping) || 16);
  const omega0 = Math.sqrt(k);
  const zeta = c / (2 * Math.sqrt(k));
  if (zeta < 1) {
    // Underdamped
    const omegaD = omega0 * Math.sqrt(1 - zeta * zeta);
    return 1 - Math.exp(-zeta * omega0 * x) * (Math.cos(omegaD * x) + ((zeta * omega0) / omegaD) * Math.sin(omegaD * x));
  }
  // Critically/over-damped
  return 1 - Math.exp(-omega0 * x) * (1 + omega0 * x);
}

function applyAnimEase(t, ease, spec) {
  const x = Math.max(0, Math.min(1, Number(t) || 0));
  // Flat wire format: spec.ease='cubic' + spec.bezier=[x1,y1,x2,y2], or spec.ease='spring' + spec.stiff/spec.damp.
  // Legacy nested object { ease: 'cubic', bezier: [...] } / { ease: 'spring', stiff, damp } still supported.
  if (ease && typeof ease === 'object') {
    const kind = String(ease.ease || '').toLowerCase();
    if (kind === 'cubic' && Array.isArray(ease.bezier) && ease.bezier.length === 4) {
      return solveCubicBezier(x, ease.bezier[0], ease.bezier[1], ease.bezier[2], ease.bezier[3]);
    }
    if (kind === 'spring') {
      return evalSpring(x, ease.stiff, ease.damp);
    }
  }
  // Flat format on the spec object
  if (spec && typeof spec === 'object') {
    const kind = String(spec.ease || '').toLowerCase();
    if (kind === 'cubic' && Array.isArray(spec.bezier) && spec.bezier.length === 4) {
      return solveCubicBezier(x, spec.bezier[0], spec.bezier[1], spec.bezier[2], spec.bezier[3]);
    }
    if (kind === 'spring') {
      return evalSpring(x, spec.stiff ?? 180, spec.damp ?? 18);
    }
  }
  const e = String(ease || 'normal').toLowerCase();
  if (e === 'straight') return x;
  if (e === 'inverted') return 1 - x;
  if (e === 'overshoot') {
    const c1 = 1.70158, c3 = c1 + 1, u = x - 1;
    return 1 + c3 * u * u * u + c1 * u * u;
  }
  return x < 0.5 ? 4 * x * x * x : 1 - Math.pow(-2 * x + 2, 3) / 2;
}

function evalKeyframes(keyframes, progress01) {
  if (!Array.isArray(keyframes) || keyframes.length === 0) {
    return { dx: 0, dy: 0, sx: 1, sy: 1, rot: 0, rx: 0, ry: 0, alpha: 1, tintColor: null, pathTrim: null };
  }
  const sorted = [...keyframes].sort((a, b) => (Number(a.p) || 0) - (Number(b.p) || 0));
  const pct = Math.max(0, Math.min(1, Number(progress01) || 0)) * 100;
  const pick = (k) => ({
    dx: Number(k.x) || 0,
    dy: Number(k.y) || 0,
    sx: Number(k.sx ?? k.s ?? 1) || 1,
    sy: Number(k.sy ?? k.s ?? 1) || 1,
    rot: Number(k.rot) || 0,
    rx: Number(k.rx) || 0,
    ry: Number(k.ry) || 0,
    alpha: Math.max(0, Math.min(1, Number(k.a ?? 1))),
    tintColor: k.c != null ? String(k.c) : null,
    pathTrim: k.trim != null ? Math.max(0, Math.min(1, Number(k.trim))) : null,
  });
  if (pct <= (Number(sorted[0].p) || 0)) return pick(sorted[0]);
  if (pct >= (Number(sorted[sorted.length - 1].p) || 0)) return pick(sorted[sorted.length - 1]);
  let a = sorted[0], b = sorted[sorted.length - 1];
  for (let i = 0; i < sorted.length - 1; i++) {
    const p0 = Number(sorted[i].p) || 0, p1 = Number(sorted[i + 1].p) || 0;
    if (pct >= p0 && pct <= p1) { a = sorted[i]; b = sorted[i + 1]; break; }
  }
  const pa = pick(a), pb = pick(b);
  const span = Math.max(0.0001, (Number(b.p) || 0) - (Number(a.p) || 0));
  const localT = applyAnimEase(Math.max(0, Math.min(1, (pct - (Number(a.p) || 0)) / span)), b.ease || 'straight');
  const lerp = (v0, v1) => v0 + (v1 - v0) * localT;
  // Color interpolation across keyframes
  let tintColor = null;
  if (pa.tintColor != null || pb.tintColor != null) {
    const ca = pa.tintColor != null ? hexToRgbaParts(pa.tintColor) : hexToRgbaParts(pb.tintColor);
    const cb = pb.tintColor != null ? hexToRgbaParts(pb.tintColor) : hexToRgbaParts(pa.tintColor);
    tintColor = rgbToHex(lerp(ca[0], cb[0]), lerp(ca[1], cb[1]), lerp(ca[2], cb[2]), Math.round(lerp(ca[3], cb[3])));
  }
  // pathTrim interpolation across keyframes
  let pathTrim = null;
  if (pa.pathTrim != null || pb.pathTrim != null) {
    const ta = pa.pathTrim != null ? pa.pathTrim : (pb.pathTrim != null ? pb.pathTrim : 1);
    const tb = pb.pathTrim != null ? pb.pathTrim : (pa.pathTrim != null ? pa.pathTrim : 1);
    pathTrim = Math.max(0, Math.min(1, lerp(ta, tb)));
  }
  return {
    dx: lerp(pa.dx, pb.dx),
    dy: lerp(pa.dy, pb.dy),
    sx: Math.max(0.05, Math.min(8, lerp(pa.sx, pb.sx))),
    sy: Math.max(0.05, Math.min(8, lerp(pa.sy, pb.sy))),
    rot: lerp(pa.rot, pb.rot),
    rx: lerp(pa.rx, pb.rx),
    ry: lerp(pa.ry, pb.ry),
    alpha: Math.max(0, Math.min(1, lerp(pa.alpha, pb.alpha))),
    tintColor,
    pathTrim,
  };
}

function synthesizeAudioSpectrum(bars, nowMs, playing, minHeight = 0.08) {
  const count = Math.max(4, Math.min(48, Math.round(Number(bars) || 16)));
  const floor = Math.max(0.02, Math.min(0.5, Number(minHeight) || 0.08));
  if (!playing) return Array.from({ length: count }, () => floor);
  const t = ((Number(nowMs) || 0) % 600000) / 1000;
  const out = [];
  for (let i = 0; i < count; i++) {
    const norm = i / Math.max(1, count - 1);
    const env = 0.55 + 0.45 * Math.sin((0.15 + norm * 0.85) * Math.PI);
    const w1 = 0.5 + 0.5 * Math.sin(t * (3.4 + (i % 5) * 0.65) + i * 0.72);
    const w2 = 0.5 + 0.5 * Math.sin(t * (6.1 + (i % 3) * 1.15) - i * 1.18);
    const beat = 0.5 + 0.5 * Math.sin(t * 4.2 + norm * 1.4);
    const raw = (w1 * 0.46 + w2 * 0.32 + beat * 0.22) * env;
    out.push(Math.max(floor, Math.min(1, floor + raw * (1 - floor))));
  }
  return out;
}

function evalLayerAnimations(anims, extraGlobals) {
  if (!Array.isArray(anims) || anims.length === 0) return { dx: 0, dy: 0, sx: 1, sy: 1, rot: 0, rx: 0, ry: 0, alpha: 1, tintColor: null, pathTrim: null };
  let dx = 0, dy = 0, sx = 1, sy = 1, rot = 0, rx = 0, ry = 0, alpha = 1;
  let tintColor = null, pathTrim = null;
  const screens = Math.max(1, Number(sim.screenCount || doc.screens) || 1);
  const scrollX = Math.max(0, Math.min(1, Number(sim.scrollX ?? 0.5)));
  const curScreen = 1 + scrollX * (screens - 1);
  const nowMs = Date.now();
  const applyComplex = (spec, prog01) => {
    const kd = evalKeyframes(spec.kf || spec.keyframes, prog01);
    dx += kd.dx; dy += kd.dy; sx *= kd.sx; sy *= kd.sy;
    rot += kd.rot; rx += kd.rx; ry += kd.ry; alpha *= kd.alpha;
    if (kd.tintColor != null) tintColor = kd.tintColor;
    if (kd.pathTrim != null) pathTrim = kd.pathTrim;
  };
  for (const spec of anims) {
    if (!spec) continue;
    const trig = String(spec.trigger || 'bg_scroll').toLowerCase();
    const act = String(spec.action || 'scroll').toLowerCase();
    const ease = (spec.ease && typeof spec.ease === 'object') ? spec.ease : (spec.ease || 'normal');
    const rawAmount = Number(spec.amount ?? 100) || 0;
    const speedFactor = Math.max(0, Math.min(10, (Number(spec.speed ?? 100) || 100) / 100));
    const amt = rawAmount * speedFactor;
    const rad = ((Number(spec.angle) || 0) * Math.PI) / 180;
    const cosA = Math.cos(rad), sinA = Math.sin(rad);

    // Compute effective progress with repeatCount/alternate support
    const computeProgress = (basePhase) => {
      let p = basePhase;
      const rep = Math.max(0, Number(spec.rep ?? spec.repeatCount) || 0);
      const alt = spec.alt ?? spec.alternate;
      if (rep > 0) {
        const totalIter = rep + 1;
        const scaled = p * totalIter;
        const iter = Math.floor(scaled);
        let frac = scaled - iter;
        if (alt && iter % 2 === 1) frac = 1 - frac;
        p = frac;
      } else if (alt && trig !== 'loop_return') {
        // Infinite alternate: ping-pong based on time (loop_return already applies cosine ping-pong)
        p = (1 - Math.cos(p * Math.PI * 2)) * 0.5;
      }
      return p;
    };

    if (trig === 'bg_scroll' || trig === 'scroll') {
      const center = Math.max(1, Number(spec.center) || 2);
      const delta = curScreen - center;
      const absD = Math.abs(delta);
      const clampedMag = applyAnimEase(Math.min(1, absD), ease, spec);
      const mag = clampedMag + Math.max(0, absD - 1);
      const signed = Math.sign(delta) * mag;
      if (act === 'scroll') { dx += signed * amt * cosA; dy += signed * amt * sinA; }
      else if (act === 'rotate') rot += signed * amt;
      else if (act === 'rotate_3d_x') rx += signed * amt;
      else if (act === 'rotate_3d_y') ry += signed * amt;
      else if (act === 'complex') applyComplex(spec, clampedMag);
      else if (act === 'fade_out') alpha *= Math.max(0, Math.min(1, 1 - clampedMag * (Math.max(0, Math.min(100, rawAmount)) / 100)));
      else if (act === 'fade_in') alpha *= Math.max(0, Math.min(1, 1 - (1 - clampedMag) * (Math.max(0, Math.min(100, rawAmount)) / 100)));
      else if (act === 'scale_out') { const s = Math.max(0.05, 1 - clampedMag * (Math.max(0, Math.min(95, rawAmount)) / 100)); sx *= s; sy *= s; }
      else if (act === 'scale_in') { const s = Math.max(0.05, 1 + clampedMag * (Math.max(0, Math.min(300, rawAmount)) / 100)); sx *= s; sy *= s; }
    } else if (trig === 'gyro') {
      const gx = Math.max(-1, Math.min(1, Number(sim.gyroX) || 0));
      const gy = Math.max(-1, Math.min(1, Number(sim.gyroY) || 0));
      const m = Math.min(1, Math.hypot(gx, gy));
      if (act === 'scroll') { dx += gx * amt; dy += gy * amt; }
      else if (act === 'rotate') rot += gx * amt;
      else if (act === 'rotate_3d_x') rx += gy * amt;
      else if (act === 'rotate_3d_y') ry += gx * amt;
      else if (act === 'complex') applyComplex(spec, Math.max(0, Math.min(1, (gx + 1) * 0.5)));
      else if (act === 'fade_out') alpha *= Math.max(0, Math.min(1, 1 - m * (Math.max(0, Math.min(100, rawAmount)) / 100)));
      else if (act === 'fade_in') alpha *= Math.max(0, Math.min(1, 1 - (1 - m) * (Math.max(0, Math.min(100, rawAmount)) / 100)));
      else if (act === 'scale_out') { const s = Math.max(0.05, 1 - m * (Math.max(0, Math.min(95, rawAmount)) / 100)); sx *= s; sy *= s; }
      else if (act === 'scale_in') { const s = Math.max(0.05, 1 + m * (Math.max(0, Math.min(300, rawAmount)) / 100)); sx *= s; sy *= s; }
    } else if (trig === 'global' || trig === 'global_switch' || trig === 'formula') {
      const key = String(spec.global || '').trim();
      let rawP = 0;
      if (trig === 'formula') {
        const expr = (key.includes('$') || key.includes('{')) ? key : `$${key}$`;
        const out = evalTpl(expr, extraGlobals);
        const n = parseFloat(out);
        rawP = Number.isFinite(n) ? Math.max(0, Math.min(1, n > 1 ? n / 100 : n)) : (kwgtToBool(out) ? 1 : 0);
      } else {
        const expr = (key.includes('$') || key.includes('{')) ? key : `$gv(${key})$`;
        rawP = kwgtToBool(evalTpl(expr, extraGlobals)) ? 1 : 0;
      }
      const p = applyAnimEase(rawP, ease, spec);
      if (act === 'scroll') { dx += p * amt * cosA; dy += p * amt * sinA; }
      else if (act === 'rotate') rot += p * amt;
      else if (act === 'rotate_3d_x') rx += p * amt;
      else if (act === 'rotate_3d_y') ry += p * amt;
      else if (act === 'complex') applyComplex(spec, p);
      else if (act === 'fade_in') alpha *= Math.max(0, Math.min(1, 1 - (1 - p) * (Math.max(0, Math.min(100, rawAmount)) / 100)));
      else if (act === 'fade_out') alpha *= Math.max(0, Math.min(1, 1 - p * (Math.max(0, Math.min(100, rawAmount)) / 100)));
      else if (act === 'scale_in') { const f = Math.max(0, Math.min(100, rawAmount)) / 100; const s = Math.max(0.05, (1 - f) + p * f); sx *= s; sy *= s; }
      else if (act === 'scale_out') { const s = Math.max(0.05, 1 - p * (Math.max(0, Math.min(95, rawAmount)) / 100)); sx *= s; sy *= s; }
    } else if (trig === 'unlock') {
      const p = applyAnimEase(Math.max(0, Math.min(1, Number(sim.unlockProgress ?? 1))), ease, spec);
      const inv = 1 - p;
      if (act === 'scroll') { dx += inv * amt * cosA; dy += inv * amt * sinA; }
      else if (act === 'rotate') rot += inv * amt;
      else if (act === 'rotate_3d_x') rx += inv * amt;
      else if (act === 'rotate_3d_y') ry += inv * amt;
      else if (act === 'complex') applyComplex(spec, p);
      else if (act === 'fade_in') alpha *= Math.max(0, Math.min(1, 1 - inv * (Math.max(0, Math.min(100, rawAmount)) / 100)));
      else if (act === 'fade_out') alpha *= Math.max(0, Math.min(1, 1 - p * (Math.max(0, Math.min(100, rawAmount)) / 100)));
      else if (act === 'scale_in') { const s = Math.max(0.05, 1 - inv * (Math.max(0, Math.min(95, rawAmount)) / 100)); sx *= s; sy *= s; }
      else if (act === 'scale_out') { const s = Math.max(0.05, 1 + inv * (Math.max(0, Math.min(300, rawAmount)) / 100)); sx *= s; sy *= s; }
    } else if (trig === 'loop' || trig === 'loop_return') {
      const dur = Math.max(250, Number(spec.dur) || 600);
      const delay = Number(spec.delay) || 0;
      const phase = (((nowMs - delay) % dur) + dur) % dur / dur;
      const rawP = trig === 'loop_return' ? (1 - Math.cos(phase * Math.PI * 2)) * 0.5 : phase;
      const p = applyAnimEase(computeProgress(rawP), ease, spec);
      if (act === 'scroll') { dx += p * amt * cosA; dy += p * amt * sinA; }
      else if (act === 'rotate') rot += p * amt;
      else if (act === 'rotate_3d_x') rx += p * amt;
      else if (act === 'rotate_3d_y') ry += p * amt;
      else if (act === 'complex') applyComplex(spec, p);
      else if (act === 'fade_in') alpha *= Math.max(0, Math.min(1, 1 - (1 - p) * (Math.max(0, Math.min(100, rawAmount)) / 100)));
      else if (act === 'fade_out') alpha *= Math.max(0, Math.min(1, 1 - p * (Math.max(0, Math.min(100, rawAmount)) / 100)));
      else if (act === 'scale_in') { const s = Math.max(0.05, 1 + p * (Math.max(0, Math.min(300, rawAmount)) / 100)); sx *= s; sy *= s; }
      else if (act === 'scale_out') { const s = Math.max(0.05, 1 - p * (Math.max(0, Math.min(95, rawAmount)) / 100)); sx *= s; sy *= s; }
    } else if (trig === 'audio') {
      // audio:bass:scale_in:25 — audio level drives the animation
      // spec.global holds the band name (bass/mid/treble) or is empty for overall level
      const band = String(spec.global || '').toLowerCase();
      let level = 0;
      if (sim.scene && sim.scene.audioLevel != null) {
        level = Math.max(0, Math.min(1, Number(sim.scene.audioLevel) || 0));
      }
      // Band-specific adjustment: bass emphasizes lower frequencies
      if (band === 'bass') level = Math.min(1, level * 1.3);
      else if (band === 'treble') level = Math.min(1, level * 0.7 + 0.15);
      const p = applyAnimEase(computeProgress(level), ease, spec);
      if (act === 'scroll') { dx += p * amt * cosA; dy += p * amt * sinA; }
      else if (act === 'rotate') rot += p * amt;
      else if (act === 'rotate_3d_x') rx += p * amt;
      else if (act === 'rotate_3d_y') ry += p * amt;
      else if (act === 'complex') applyComplex(spec, p);
      else if (act === 'fade_in') alpha *= Math.max(0, Math.min(1, 1 - (1 - p) * (Math.max(0, Math.min(100, rawAmount)) / 100)));
      else if (act === 'fade_out') alpha *= Math.max(0, Math.min(1, 1 - p * (Math.max(0, Math.min(100, rawAmount)) / 100)));
      else if (act === 'scale_in') { const s = Math.max(0.05, 1 + p * (Math.max(0, Math.min(300, rawAmount)) / 100)); sx *= s; sy *= s; }
      else if (act === 'scale_out') { const s = Math.max(0.05, 1 - p * (Math.max(0, Math.min(95, rawAmount)) / 100)); sx *= s; sy *= s; }
    } else if (trig === 'time') {
      // time:second:rotate:360 — time unit drives continuous rotation
      // spec.global holds the unit: second/minute/hour/day
      const unit = String(spec.global || 'second').toLowerCase();
      const now = simNow();
      let phase = 0;
      if (unit === 'second') phase = (now.getSeconds() + now.getMilliseconds() / 1000) / 60;
      else if (unit === 'minute') phase = (now.getMinutes() + now.getSeconds() / 60) / 60;
      else if (unit === 'hour') phase = ((now.getHours() % 12) + now.getMinutes() / 60) / 12;
      else if (unit === 'day') phase = (now.getHours() * 60 + now.getMinutes()) / 1440;
      const p = applyAnimEase(computeProgress(phase), ease, spec);
      if (act === 'scroll') { dx += p * amt * cosA; dy += p * amt * sinA; }
      else if (act === 'rotate') rot += p * amt;
      else if (act === 'rotate_3d_x') rx += p * amt;
      else if (act === 'rotate_3d_y') ry += p * amt;
      else if (act === 'complex') applyComplex(spec, p);
      else if (act === 'fade_in') alpha *= Math.max(0, Math.min(1, 1 - (1 - p) * (Math.max(0, Math.min(100, rawAmount)) / 100)));
      else if (act === 'fade_out') alpha *= Math.max(0, Math.min(1, 1 - p * (Math.max(0, Math.min(100, rawAmount)) / 100)));
      else if (act === 'scale_in') { const s = Math.max(0.05, 1 + p * (Math.max(0, Math.min(300, rawAmount)) / 100)); sx *= s; sy *= s; }
      else if (act === 'scale_out') { const s = Math.max(0.05, 1 - p * (Math.max(0, Math.min(95, rawAmount)) / 100)); sx *= s; sy *= s; }
    } else if (trig === 'event') {
      // event:focus_done:scale_in:20:dur=500 — named event triggers a one-shot animation
      // spec.global holds the event name; animation progresses over spec.dur ms since the event fired
      const eventName = String(spec.global || '').trim();
      const dur = Math.max(80, Number(spec.dur) || 500);
      let p = 0;
      if (eventName && sim.lastEvent === eventName && sim.lastEventMs > 0) {
        const elapsed = nowMs - sim.lastEventMs;
        p = Math.max(0, Math.min(1, elapsed / dur));
      }
      p = applyAnimEase(computeProgress(p), ease, spec);
      if (act === 'scroll') { dx += p * amt * cosA; dy += p * amt * sinA; }
      else if (act === 'rotate') rot += p * amt;
      else if (act === 'rotate_3d_x') rx += p * amt;
      else if (act === 'rotate_3d_y') ry += p * amt;
      else if (act === 'complex') applyComplex(spec, p);
      else if (act === 'fade_in') alpha *= Math.max(0, Math.min(1, 1 - (1 - p) * (Math.max(0, Math.min(100, rawAmount)) / 100)));
      else if (act === 'fade_out') alpha *= Math.max(0, Math.min(1, 1 - p * (Math.max(0, Math.min(100, rawAmount)) / 100)));
      else if (act === 'scale_in') { const s = Math.max(0.05, 1 + p * (Math.max(0, Math.min(300, rawAmount)) / 100)); sx *= s; sy *= s; }
      else if (act === 'scale_out') { const s = Math.max(0.05, 1 - p * (Math.max(0, Math.min(95, rawAmount)) / 100)); sx *= s; sy *= s; }
    }
  }
  return { dx, dy, sx: Math.max(0.05, Math.min(8, sx)), sy: Math.max(0.05, Math.min(8, sy)), rot, rx, ry, alpha: Math.max(0, Math.min(1, alpha)), tintColor, pathTrim };
}

function parseKeyframeList(raw) {
  if (!raw) return [];
  const out = [];
  for (const tok of String(raw).split('|').map(s => s.trim()).filter(Boolean).slice(0, 16)) {
    const m = tok.match(/^(\d+(?:\.\d+)?)%?\s*\(([^)]*)\)$/);
    if (!m) continue;
    const kf = { p: Math.max(0, Math.min(100, parseFloat(m[1]))) };
    for (const pair of m[2].split(',').map(s => s.trim()).filter(Boolean)) {
      const eq = pair.indexOf('=');
      if (eq <= 0) continue;
      const k = pair.slice(0, eq).trim().toLowerCase(), v = pair.slice(eq + 1).trim();
      if (k === 'ease') kf.ease = v.toLowerCase();
      else if (k === 'c' || k === 'color') {
        // Color keyframe: c=#RRGGBB
        if (/^#?[0-9a-fA-F]{3,8}$/.test(v)) kf.c = v.startsWith('#') ? v : '#' + v;
      }
      else if (k === 'trim') {
        const n = parseFloat(v);
        if (Number.isFinite(n)) kf.trim = Math.max(0, Math.min(1, n));
      }
      else {
        const n = parseFloat(v);
        if (!Number.isFinite(n)) continue;
        if (k === 'x') kf.x = n;
        else if (k === 'y') kf.y = n;
        else if (k === 's') { kf.sx = n; kf.sy = n; }
        else if (k === 'sx') kf.sx = n;
        else if (k === 'sy') kf.sy = n;
        else if (k === 'rot' || k === 'r') kf.rot = n;
        else if (k === 'rx' || k === 'flipx') kf.rx = n;
        else if (k === 'ry' || k === 'flipy') kf.ry = n;
        else if (k === 'a' || k === 'alpha') kf.a = Math.max(0, Math.min(1, n));
      }
    }
    out.push(kf);
  }
  return out;
}

function parseDataAnim(raw) {
  if (!raw) return [];
  const ACTION_MAP = {
    scroll: 'scroll', move: 'scroll', translate: 'scroll',
    fade_in: 'fade_in', fadein: 'fade_in',
    fade_out: 'fade_out', fadeout: 'fade_out', fade: 'fade_out',
    scale_in: 'scale_in', scalein: 'scale_in', grow: 'scale_in',
    scale_out: 'scale_out', scaleout: 'scale_out', shrink: 'scale_out',
    rotate: 'rotate', spin: 'rotate',
    rotate_3d_x: 'rotate_3d_x', rot3dx: 'rotate_3d_x', flip_x: 'rotate_3d_x', flipx: 'rotate_3d_x', tilt_x: 'rotate_3d_x',
    rotate_3d_y: 'rotate_3d_y', rot3dy: 'rotate_3d_y', flip_y: 'rotate_3d_y', flipy: 'rotate_3d_y', tilt_y: 'rotate_3d_y',
    complex: 'complex', keyframes: 'complex', kf: 'complex',
  };
  const TRIGGER_MAP = {
    bg_scroll: 'bg_scroll', scroll: 'bg_scroll', bg: 'bg_scroll',
    gyro: 'gyro', tilt: 'gyro',
    global: 'global', switch: 'global', global_switch: 'global',
    formula: 'formula', expr: 'formula',
    loop: 'loop', loop_return: 'loop_return', breathe: 'loop_return', pingpong: 'loop_return',
    unlock: 'unlock',
    audio: 'audio', time: 'time', event: 'event',
  };
  const out = [];
  for (const seg of String(raw).split(';').map(s => s.trim()).filter(Boolean).slice(0, 8)) {
    const parts = seg.split(':').map(s => s.trim()).filter(Boolean);
    if (parts.length < 2) continue;
    const rawTrig = parts[0].toLowerCase();
    const trigger = TRIGGER_MAP[rawTrig] || 'bg_scroll';
    let idx = 1;
    let globalName = '';
    // For global/formula/audio/time/event triggers, the second part may be a key/name (not an action)
    if ((trigger === 'global' || trigger === 'formula' || trigger === 'audio' || trigger === 'time' || trigger === 'event') && parts.length >= 3 && !ACTION_MAP[parts[1].toLowerCase()]) {
      globalName = parts[1];
      idx = 2;
    }
    const action = ACTION_MAP[(parts[idx++] || 'scroll').toLowerCase()] || 'scroll';
    let amount = 100;
    if (parts[idx] && !parts[idx].includes('=') && Number.isFinite(parseFloat(parts[idx]))) {
      amount = parseFloat(parts[idx++]);
    }
    const spec = { trigger, action, ease: 'normal', amount };
    if (globalName) spec.global = globalName;
    if (trigger === 'bg_scroll') spec.center = 2;
    for (let k = idx; k < parts.length; k++) {
      const eq = parts[k].indexOf('=');
      if (eq <= 0) continue;
      const key = parts[k].slice(0, eq).trim().toLowerCase(), val = parts[k].slice(eq + 1).trim();
      if (key === 'ease') {
        // ease=cubic(x1,y1,x2,y2) or ease=spring(stiffness,damping) or plain keyword
        const cubicM = val.match(/^cubic\(([^)]*)\)$/i);
        const springM = val.match(/^spring\(([^)]*)\)$/i);
        if (cubicM) {
          const nums = cubicM[1].split(',').map(s => parseFloat(s.trim())).filter(Number.isFinite);
          if (nums.length === 4) { spec.ease = 'cubic'; spec.bezier = nums; }
          else spec.ease = val.toLowerCase();
        } else if (springM) {
          const nums = springM[1].split(',').map(s => parseFloat(s.trim())).filter(Number.isFinite);
          spec.ease = 'spring';
          spec.stiff = nums[0] ?? 180;
          spec.damp = nums[1] ?? 18;
        } else {
          spec.ease = val.toLowerCase();
        }
      }
      else if (key === 'speed' && Number.isFinite(parseFloat(val))) spec.speed = parseFloat(val);
      else if (key === 'angle' && Number.isFinite(parseFloat(val))) spec.angle = parseFloat(val);
      else if (key === 'center' && Number.isFinite(parseInt(val, 10))) spec.center = parseInt(val, 10);
      else if ((key === 'dur' || key === 'duration') && Number.isFinite(parseInt(val, 10))) spec.dur = parseInt(val, 10);
      else if (key === 'delay' && Number.isFinite(parseInt(val, 10))) spec.delay = parseInt(val, 10);
      else if (key === 'global') spec.global = val;
      else if (key === 'rep' && Number.isFinite(parseInt(val, 10))) spec.rep = Math.max(0, parseInt(val, 10));
      else if (key === 'alt') spec.alt = val === '1' || val === 'true';
      else if (key === 'kf' || key === 'keyframes') {
        const kfs = parseKeyframeList(val);
        if (kfs.length) spec.kf = kfs;
      }
    }
    out.push(spec);
  }
  return out;
}

// Serialize an anims array back to a data-anim string (inverse of parseDataAnim).
function formatDataAnim(anims) {
  if (!Array.isArray(anims) || !anims.length) return '';
  return anims.slice(0, 8).map(spec => {
    if (!spec) return '';
    const parts = [spec.trigger || 'bg_scroll'];
    if (spec.global) parts.push(spec.global);
    parts.push(spec.action || 'scroll');
    if (spec.amount != null && spec.amount !== 100) parts.push(String(spec.amount));
    const opts = [];
    if (spec.ease && spec.ease !== 'normal') {
      if (spec.ease === 'cubic' && Array.isArray(spec.bezier) && spec.bezier.length === 4) {
        opts.push(`ease=cubic(${spec.bezier.join(',')})`);
      } else if (spec.ease === 'spring') {
        opts.push(`ease=spring(${spec.stiff ?? 180},${spec.damp ?? 18})`);
      } else if (typeof spec.ease === 'string') {
        opts.push(`ease=${spec.ease}`);
      }
    }
    if (spec.speed != null) opts.push(`speed=${spec.speed}`);
    if (spec.angle != null) opts.push(`angle=${spec.angle}`);
    if (spec.center != null) opts.push(`center=${spec.center}`);
    if (spec.dur != null) opts.push(`dur=${spec.dur}`);
    if (spec.delay != null) opts.push(`delay=${spec.delay}`);
    if (spec.rep != null) opts.push(`rep=${spec.rep}`);
    else if (spec.repeatCount != null) opts.push(`rep=${spec.repeatCount}`);
    if (spec.alt) opts.push('alt=1');
    else if (spec.alternate) opts.push('alt=1');
    if (Array.isArray(spec.kf) && spec.kf.length) {
      const kfStr = spec.kf.map(kf => {
        const kp = [`${kf.p ?? 0}%`];
        const inner = [];
        if (kf.x != null) inner.push(`x=${kf.x}`);
        if (kf.y != null) inner.push(`y=${kf.y}`);
        if (kf.sx != null || kf.s != null) inner.push(`s=${kf.sx ?? kf.s}`);
        if (kf.sy != null) inner.push(`sy=${kf.sy}`);
        if (kf.rot != null) inner.push(`rot=${kf.rot}`);
        if (kf.rx != null) inner.push(`rx=${kf.rx}`);
        if (kf.ry != null) inner.push(`ry=${kf.ry}`);
        if (kf.a != null) inner.push(`a=${kf.a}`);
        if (kf.c != null) inner.push(`c=${kf.c}`);
        if (kf.trim != null) inner.push(`trim=${kf.trim}`);
        if (kf.ease) inner.push(`ease=${kf.ease}`);
        return `${kp[0]}(${inner.join(',')})`;
      }).join('|');
      opts.push(`kf=${kfStr}`);
    }
    return parts.join(':') + (opts.length ? ':' + opts.join(':') : '');
  }).filter(Boolean).join('; ');
}

function setWallpaperScroll(v) {
  sim.scrollX = Math.max(0, Math.min(1, Number(v) || 0));
  const sc = Math.max(1, Number(doc.screens || sim.screenCount) || 3);
  const pg = Math.max(1, Math.min(sc, 1 + Math.round(sim.scrollX * (sc - 1))));
  const lbl = typeof document !== 'undefined' ? document.getElementById('wpPageLbl') : null;
  if (lbl) lbl.textContent = `Page ${pg} / ${sc}`;
  renderNativeCanvas();
}

function drawLayer(ctx, layer, px, py, pw, ph, topId, extraGlobals) {
  if (lastRenderStats.nodes >= VWGT2_LIMITS.maxNodes) return;
  const t = layer.t || {};
  if (t.when && !matchesWhenSize(t.when, doc.w || widgetW || 336, doc.h || widgetH || 168)) return;
  if (t.vis != null && t.vis !== '' && t.vis !== '1' && t.vis !== true) {
    if (!kwgtToBool(evalTpl(t.vis, extraGlobals))) return;
  }
  const mergedGlobals = layer.type === 'komponent' ? [...(extraGlobals || []), ...(layer.globals || [])] : extraGlobals;
  const anim = evalLayerAnimations(t.anims, mergedGlobals);
  // Apply animated tintColor (overrides fill/stroke color) and pathTrim (overrides path trim)
  if (anim.tintColor != null || anim.pathTrim != null) {
    layer = { ...layer };
    if (anim.tintColor != null) {
      if (layer.fill && typeof layer.fill === 'object') layer.fill = { ...layer.fill, color: anim.tintColor };
      else if (typeof layer.fill === 'string') layer.fill = anim.tintColor;
      if (layer.stroke && typeof layer.stroke === 'object') layer.stroke = { ...layer.stroke, color: anim.tintColor };
      if (layer.color) layer.color = anim.tintColor;
    }
    if (anim.pathTrim != null && layer.type === 'path') {
      layer.trimStart = 0;
      layer.trimEnd = anim.pathTrim;
    }
  }
  const alphaVal = parseFloat(evalTpl(t.alpha ?? '100', mergedGlobals));
  const effectiveAlpha = (Number.isFinite(alphaVal) ? Math.max(0, Math.min(1, alphaVal / 100)) : 1) * anim.alpha;
  if (effectiveAlpha <= 0.005) return;
  lastRenderStats.nodes++;

  const [w, h] = measureLayer(ctx, layer, pw, ph, mergedGlobals);
  const ox = (parseFloat(evalTpl(t.x || '0', mergedGlobals)) || 0) + anim.dx;
  const oy = (parseFloat(evalTpl(t.y || '0', mergedGlobals)) || 0) + anim.dy;
  const [rawX, rawY] = computeAnchoredPos(t.anchor || 'c', px, py, pw, ph, w, h, ox, oy);
  const padIn = Number(t.pad) || 0;
  const x = rawX + padIn, y = rawY + padIn, iw = Math.max(2, w - padIn * 2), ih = Math.max(2, h - padIn * 2);
  const isTransparentRootWrapper = !topId && layer.id !== 'root' && doc.root?.children?.length === 1 && doc.root.children[0].id === layer.id && (layer.type === 'stack' || (layer.type === 'overlap' && layer.t?.w === 'match' && layer.t?.h === 'match' && !layer.blockKind));
  const myTopId = topId || (layer.id === 'root' || isTransparentRootWrapper ? null : layer.id);
  const boxPagerSlot = activeRenderPagerSlot >= 0 ? activeRenderPagerSlot : (layer.type === 'overlap' && layer.pager ? renderPagerSlotSeq : -1);
  renderedBoxes.push({ id: layer.id, topId: myTopId || layer.id, name: layer.name || layer.id, type: layer.type || 'layer', x: rawX, y: rawY, w, h, touch: layer.touch, pagerSlot: boxPagerSlot });

  ctx.save();
  if (effectiveAlpha < 1) ctx.globalAlpha *= effectiveAlpha;
  if (layer.blend && layer.blend !== 'normal') ctx.globalCompositeOperation = mapBlendMode(layer.blend);
  const rotDeg = (parseFloat(evalTpl(t.rot || '0', mergedGlobals)) || 0) + anim.rot;
  const sx = (Number(t.sx) || 1) * anim.sx, sy = (Number(t.sy) || 1) * anim.sy;
  // Wave 2A: static rx/ry from wire format combine with animated rx/ry
  const staticRxDeg = parseFloat(evalTpl(t.rx || '0', mergedGlobals)) || 0;
  const staticRyDeg = parseFloat(evalTpl(t.ry || '0', mergedGlobals)) || 0;
  const rxDeg = staticRxDeg + (anim.rx || 0), ryDeg = staticRyDeg + (anim.ry || 0);
  // Wave 2A: transform-origin (ox/oy, default 0.5/0.5)
  const originX = Number.isFinite(Number(t.ox)) ? Math.max(0, Math.min(1, Number(t.ox))) : 0.5;
  const originY = Number.isFinite(Number(t.oy)) ? Math.max(0, Math.min(1, Number(t.oy))) : 0.5;
  const pivotX = x + iw * originX, pivotY = y + ih * originY;
  if (rotDeg !== 0 || sx !== 1 || sy !== 1 || rxDeg !== 0 || ryDeg !== 0) {
    ctx.translate(pivotX, pivotY);
    if (rxDeg !== 0 || ryDeg !== 0) {
      // 3D perspective foreshortening + tilt shear matching Android Camera(rotateX, rotateY)
      const persp = Number(t.persp) || 600;
      const perspFactor = Math.max(0.1, Math.min(3, 600 / persp));
      const radX = (rxDeg * Math.PI) / 180, radY = (ryDeg * Math.PI) / 180;
      const cosX = Math.cos(radX), sinX = Math.sin(radX);
      const cosY = Math.cos(radY), sinY = Math.sin(radY);
      const scale3dX = Math.sign(cosY || 1) * Math.max(0.04, Math.abs(cosY));
      const scale3dY = Math.sign(cosX || 1) * Math.max(0.04, Math.abs(cosX));
      ctx.transform(scale3dX, -sinY * 0.14 * perspFactor, sinX * 0.14 * perspFactor, scale3dY, 0, 0);
    }
    if (rotDeg !== 0) ctx.rotate((rotDeg * Math.PI) / 180);
    if (sx !== 1 || sy !== 1) ctx.scale(sx, sy);
    ctx.translate(-pivotX, -pivotY);
  }

  if (layer.type === 'shape') {
    if (layer.clipMode === 'clear') {
      ctx.globalCompositeOperation = 'destination-out';
      buildShapePath(ctx, layer, x, y, iw, ih, mergedGlobals);
      ctx.fillStyle = '#000000'; ctx.fill();
      ctx.restore(); return;
    }
    if (layer.blurBehind > 0.5 && lastRenderStats.blurs < VWGT2_LIMITS.maxBlurs && typeof document !== 'undefined') {
      lastRenderStats.blurs++;
      const bRad = Math.min(VWGT2_LIMITS.maxBlurDp, Number(layer.blurBehind));
      try {
        const snap = document.createElement('canvas');
        snap.width = ctx.canvas.width; snap.height = ctx.canvas.height;
        const sc = snap.getContext('2d');
        sc.filter = `blur(${(bRad * zoom * (window.devicePixelRatio || 1)).toFixed(1)}px)`;
        sc.drawImage(ctx.canvas, 0, 0);
        ctx.save();
        buildShapePath(ctx, layer, x, y, iw, ih, mergedGlobals);
        ctx.clip();
        ctx.setTransform(1, 0, 0, 1, 0, 0);
        ctx.drawImage(snap, 0, 0);
        ctx.restore();
      } catch {}
    }
    const allSh = [...(layer.shadow ? [layer.shadow] : []), ...(Array.isArray(layer.shadows) ? layer.shadows : [])];
    const outerSh = allSh.filter(s => s && !s.inset && ((Number(s.r ?? s.blur) || 0) > 0 || s.dx || s.dy));
    const insetSh = allSh.filter(s => s && s.inset && ((Number(s.r ?? s.blur) || 0) > 0 || s.dx || s.dy));
    if (outerSh.length > 1 && layer.kind !== 'line' && layer.kind !== 'arc') {
      for (let si = 1; si < outerSh.length; si++) {
        ctx.save();
        applyShadow(ctx, outerSh[si], mergedGlobals);
        buildShapePath(ctx, layer, x, y, iw, ih, mergedGlobals);
        ctx.fillStyle = 'rgba(0,0,0,0.01)'; ctx.fill();
        ctx.restore();
      }
    }
    applyShadow(ctx, outerSh[0], mergedGlobals);
    buildShapePath(ctx, layer, x, y, iw, ih, mergedGlobals);
    if (layer.kind !== 'line' && layer.kind !== 'arc') {
      // Wave 2A: glowR/glowC — layered canvas shadowBlur bloom behind the shape
      const glowR = Number(layer.glowR) || 0;
      if (glowR > 0) {
        ctx.save();
        ctx.shadowColor = toCssColor(evalTpl(layer.glowC || '#38BDF8', mergedGlobals), '#38BDF8');
        ctx.shadowBlur = glowR * 2;
        ctx.fillStyle = ctx.shadowColor;
        buildShapePath(ctx, layer, x, y, iw, ih, mergedGlobals);
        ctx.fill();
        ctx.shadowBlur = glowR;
        ctx.fill();
        ctx.restore();
        buildShapePath(ctx, layer, x, y, iw, ih, mergedGlobals);
      }
      const fs = makeFillStyle(ctx, layer.fill, x, y, iw, ih, mergedGlobals);
      if (fs) { ctx.fillStyle = fs; ctx.fill(); }
      ctx.shadowBlur = 0; ctx.shadowOffsetX = 0; ctx.shadowOffsetY = 0;
      if (layer.fill?.texture) drawWebTexture(ctx, layer.fill);
      // Wave 2A: fills[] — up to 6 stacked gradient layers rendered on top of the base fill
      if (Array.isArray(layer.fills) && layer.fills.length > 0) {
        for (const f of layer.fills.slice(0, 6)) {
          ctx.save();
          buildShapePath(ctx, layer, x, y, iw, ih, mergedGlobals);
          ctx.clip();
          const lfs = makeFillStyle(ctx, f, x, y, iw, ih, mergedGlobals);
          if (lfs) { ctx.fillStyle = lfs; ctx.fillRect(x, y, iw, ih); }
          if (f?.texture) drawWebTexture(ctx, f);
          ctx.restore();
        }
        buildShapePath(ctx, layer, x, y, iw, ih, mergedGlobals);
      }
    }
    if (insetSh.length > 0) {
      ctx.save();
      buildShapePath(ctx, layer, x, y, iw, ih, mergedGlobals);
      ctx.clip();
      for (const sh of insetSh) {
        ctx.save();
        const r = Math.max(1, Number(sh.r ?? sh.blur) || 1);
        ctx.strokeStyle = toCssColor(evalTpl(sh.color || '#38121417', mergedGlobals), 'rgba(18,20,23,0.22)');
        ctx.shadowColor = ctx.strokeStyle;
        ctx.shadowBlur = r;
        ctx.shadowOffsetX = Number(sh.dx) || 0;
        ctx.shadowOffsetY = Number(sh.dy) || 0;
        ctx.lineWidth = r * 1.4;
        ctx.translate(Number(sh.dx) || 0, Number(sh.dy) || 0);
        buildShapePath(ctx, layer, x, y, iw, ih, mergedGlobals);
        ctx.stroke();
        ctx.restore();
      }
      ctx.restore();
    }
    if (layer.stroke && layer.stroke.w > 0) {
      ctx.shadowBlur = 0;
      if (layer.stroke.dash > 0) ctx.setLineDash([layer.stroke.dash, layer.stroke.gap || layer.stroke.dash]);
      // Wave 2A: gradient border via stroke.fill (FillSpec)
      if (layer.stroke.fill && layer.stroke.fill.mode && layer.stroke.fill.mode !== 'none') {
        const sfs = makeFillStyle(ctx, layer.stroke.fill, x, y, iw, ih, mergedGlobals);
        ctx.strokeStyle = sfs || toCssColor(evalTpl(layer.stroke.color || '#DDE2EC', mergedGlobals), '#DDE2EC');
      } else {
        ctx.strokeStyle = toCssColor(evalTpl(layer.stroke.color || '#DDE2EC', mergedGlobals), '#DDE2EC');
      }
      ctx.lineWidth = layer.stroke.w; ctx.stroke();
      ctx.setLineDash([]);
    } else if (layer.kind === 'line' || layer.kind === 'arc') {
      ctx.strokeStyle = toCssColor(evalTpl(layer.fill?.color || '#2563EB', mergedGlobals), '#2563EB'); ctx.lineWidth = 3; ctx.lineCap = 'round'; ctx.stroke();
    }
    if (layer.sideBorders) {
      ctx.save();
      buildShapePath(ctx, layer, x, y, iw, ih, mergedGlobals);
      ctx.clip();
      ctx.shadowBlur = 0;
      const drawSide = (sp, x1, y1, x2, y2) => {
        if (!sp || !(sp.w > 0)) return;
        ctx.beginPath(); ctx.moveTo(x1, y1); ctx.lineTo(x2, y2);
        if (sp.dash > 0) ctx.setLineDash([sp.dash, sp.gap || sp.dash]);
        ctx.strokeStyle = toCssColor(evalTpl(sp.color || '#DDE2EC', mergedGlobals), '#DDE2EC');
        ctx.lineWidth = sp.w; ctx.stroke(); ctx.setLineDash([]);
      };
      const sb = layer.sideBorders;
      if (sb.top) drawSide(sb.top, x, y + sb.top.w / 2, x + iw, y + sb.top.w / 2);
      if (sb.bottom) drawSide(sb.bottom, x, y + ih - sb.bottom.w / 2, x + iw, y + ih - sb.bottom.w / 2);
      if (sb.left) drawSide(sb.left, x + sb.left.w / 2, y, x + sb.left.w / 2, y + ih);
      if (sb.right) drawSide(sb.right, x + iw - sb.right.w / 2, y, x + iw - sb.right.w / 2, y + ih);
      ctx.restore();
    }
    if (layer.outline && layer.outline.w > 0) {
      const ol = layer.outline;
      const off = Number(layer.outlineOffset) || 0;
      const inflate = off + ol.w * 0.5;
      const ox2 = x - inflate, oy2 = y - inflate, ow2 = iw + inflate * 2, oh2 = ih + inflate * 2;
      if (ow2 > 0.5 && oh2 > 0.5) {
        ctx.save();
        ctx.shadowBlur = 0;
        if (layer.kind === 'circle') { ctx.beginPath(); ctx.arc(ox2 + ow2/2, oy2 + oh2/2, Math.min(ow2, oh2)/2, 0, Math.PI*2); }
        else if (layer.kind === 'oval') { ctx.beginPath(); ctx.ellipse(ox2 + ow2/2, oy2 + oh2/2, ow2/2, oh2/2, 0, 0, Math.PI*2); }
        else if (layer.kind === 'capsule') { roundRectPath(ctx, ox2, oy2, ow2, oh2, Math.min(ow2, oh2)/2); }
        else if (Array.isArray(layer.radii) && layer.radii.length === 4) { roundRectRadiiPath(ctx, ox2, oy2, ow2, oh2, layer.radii.map(v => Math.max(0, (Number(v) || 0) + inflate))); }
        else { roundRectPath(ctx, ox2, oy2, ow2, oh2, Math.max(0, (layer.kind === 'rect' ? 0 : (layer.radius ?? 16)) + inflate)); }
        if (ol.dash > 0) ctx.setLineDash([ol.dash, ol.gap || ol.dash]);
        ctx.strokeStyle = toCssColor(evalTpl(ol.color || '#2563EB', mergedGlobals), '#2563EB');
        ctx.lineWidth = ol.w;
        ctx.lineJoin = 'round';
        ctx.stroke();
        ctx.setLineDash([]);
        ctx.restore();
      }
    }
  } else if (layer.type === 'text') {
    // Wave 2A: multiple text shadows (up to 6)
    const textShadows = [
      ...(layer.shadow ? [layer.shadow] : []),
      ...(Array.isArray(layer.shadows) ? layer.shadows : [])
    ].filter(Boolean).slice(0, 6);
    if (textShadows.length > 0) applyShadow(ctx, textShadows[0], mergedGlobals);
    let raw = evalTpl(layer.text || '', mergedGlobals);
    if (layer.liveTimer) {
      const tVal = formatSimTimer(evalTpl(layer.liveTimer, mergedGlobals));
      if (layer.liveTimerFmt) raw = String(evalTpl(layer.liveTimerFmt, mergedGlobals)).replace('%s', tVal);
      else if (!raw) raw = tVal;
    }
    if (layer.case === 'upper') raw = raw.toUpperCase();
    else if (layer.case === 'lower') raw = raw.toLowerCase();
    else if (layer.case === 'cap') raw = raw.replace(/\b\w/g, c => c.toUpperCase());
    const baseColor = toCssColor(evalTpl(layer.color || '#121417', mergedGlobals), '#121417');
    const gradFill = (layer.textFill && layer.textFill.mode && layer.textFill.mode !== 'none')
      ? makeFillStyle(ctx, layer.textFill, x, y, iw, ih, mergedGlobals)
      : null;
    // Wave 2A: auto-fit size range (minSp/maxSp)
    let effectiveSize = layer.size || 16;
    if (layer.minSp != null || layer.maxSp != null) {
      const minS = Number(layer.minSp) || 6;
      const maxS = Number(layer.maxSp) || effectiveSize;
      effectiveSize = Math.max(minS, Math.min(maxS, effectiveSize));
      layer = { ...layer, size: effectiveSize };
    }
    const arcR = Number(layer.arcR) || 0;
    // Wave 2A: text along path (pathD/pathOff)
    const pathD = layer.pathD ? String(layer.pathD).trim() : '';
    if (pathD && typeof Path2D !== 'undefined') {
      // pathOff is interpreted as % of totalLen (matching Android), not absolute px.
      const pathOffPct = Number(layer.pathOff) || 0;
      const plain = raw.replace(/\[\/?[a-z=0-9#.]+\]/gi, '');
      ctx.font = fontCss(layer, false, false, 1, mergedGlobals);
      applyTextExtras(ctx, layer);
      ctx.fillStyle = gradFill || baseColor;
      ctx.textAlign = 'center'; ctx.textBaseline = 'middle';
      try {
        // Use SVG path sampling via a temporary SVG element when available
        if (typeof document !== 'undefined') {
          const svgNS = 'http://www.w3.org/2000/svg';
          const svgEl = document.createElementNS(svgNS, 'svg');
          const pathEl = document.createElementNS(svgNS, 'path');
          pathEl.setAttribute('d', pathD);
          svgEl.appendChild(pathEl);
          const totalLen = pathEl.getTotalLength ? pathEl.getTotalLength() : 0;
          if (totalLen > 0 && pathEl.getPointAtLength) {
            // Normalize pathD bounds to (x, y, w, h) — handle zero-height horizontal lines
            let minX = Infinity, minY = Infinity, maxX = -Infinity, maxY = -Infinity;
            const sampleN = 32;
            for (let si = 0; si <= sampleN; si++) {
              const sp = pathEl.getPointAtLength((si / sampleN) * totalLen);
              if (sp.x < minX) minX = sp.x;
              if (sp.y < minY) minY = sp.y;
              if (sp.x > maxX) maxX = sp.x;
              if (sp.y > maxY) maxY = sp.y;
            }
            const pbW = Math.max(0.001, maxX - minX);
            const pbH = Math.max(0.001, maxY - minY);
            const pathOff = (pathOffPct / 100) * totalLen;
            const step = totalLen / Math.max(1, plain.length);
            for (let i = 0; i < plain.length; i++) {
              const dist = pathOff + i * step;
              const pt = pathEl.getPointAtLength(Math.max(0, Math.min(totalLen, dist)));
              const pt2 = pathEl.getPointAtLength(Math.max(0, Math.min(totalLen, dist + 1)));
              const angle = Math.atan2(pt2.y - pt.y, pt2.x - pt.x);
              // Normalize point from path bounds to layer bounds (x, y, iw, ih)
              const nx = x + ((pt.x - minX) / pbW) * iw;
              const ny = y + ((pt.y - minY) / pbH) * ih;
              ctx.save();
              ctx.translate(nx, ny);
              ctx.rotate(angle);
              ctx.fillText(plain[i], 0, 0);
              ctx.restore();
            }
            ctx.restore();
            return;
          }
        }
      } catch {}
      // Linear fallback: distribute characters horizontally
      const step = iw / Math.max(1, plain.length);
      const pathOffPx = (pathOffPct / 100) * iw;
      for (let i = 0; i < plain.length; i++) {
        ctx.fillText(plain[i], x + pathOffPx + i * step + step / 2, y + ih / 2);
      }
    } else if (Math.abs(arcR) >= 12) {
      const plain = raw.replace(/\[\/?[a-z=0-9#.]+\]/gi, '');
      ctx.font = fontCss(layer, false, false, 1, mergedGlobals);
      applyTextExtras(ctx, layer);
      ctx.fillStyle = gradFill || baseColor; ctx.textAlign = 'center'; ctx.textBaseline = 'middle';
      const r = Math.abs(arcR), cx = x + iw/2, cy = y + ih/2 + (arcR > 0 ? r : -r);
      const rawArcStart = Number(layer.arcStart);
      const startRad = ((Number.isFinite(rawArcStart) ? rawArcStart : -90) * Math.PI) / 180;
      const step = (((layer.size || 16) * 0.62) + layerLetterSpacingPx(layer)) / r;
      const total = step * Math.max(0, plain.length - 1);
      for (let i = 0; i < plain.length; i++) {
        const a = startRad - total/2 + i * step;
        ctx.save();
        ctx.translate(cx + Math.cos(a)*r, cy + Math.sin(a)*r);
        ctx.rotate(a + Math.PI/2);
        ctx.fillText(plain[i], 0, 0);
        ctx.restore();
      }
    } else {
      const wsMode = parseCssWhiteSpace(layer.ws);
      const useEllipsis = layer.ellipsis !== false;
      const baseFont = fontCss(layer, false, false, 1, mergedGlobals);
      const measurePlain = (s) => { ctx.font = baseFont; applyTextExtras(ctx, layer); return measureTextForLayer(ctx, String(s || '').replace(/\[\/?[a-z=0-9#.]+\]/gi, ''), layer); };
      const lines = (layer.fitWidth && (layer.maxLines || 1) === 1)
        ? normalizeCanvasWhiteSpace(raw, wsMode).split('\n').slice(0, 1)
        : wrapAndClampCanvasLines(raw, iw, layer.maxLines || 1, wsMode, useEllipsis, measurePlain);
      const lh = (layer.size || 16) * (layer.lh || 1.18);
      const startY = y + (ih - lh * lines.length) / 2 + lh / 2;
      const clipText = !useEllipsis || wsMode === 'pre' || wsMode === 'nowrap';
      if (clipText) { ctx.save(); ctx.beginPath(); ctx.rect(x, y, iw, ih); ctx.clip(); }
      ctx.textBaseline = 'middle';
      // Wave 2A: textImg — image-filled text via offscreen canvas source-in composite
      const textImgSrc = layer.textImg ? String(evalTpl(layer.textImg, mergedGlobals)).trim() : '';
      const textImgLoaded = textImgSrc ? getLoadedImg(textImgSrc) : null;
      lines.forEach((lineStr, li) => {
        const runs = parseBbCode(lineStr);
        let totalW = 0;
        for (const r of runs) { ctx.font = fontCss(layer, r.bold, r.italic, r.scale, mergedGlobals); applyTextExtras(ctx, layer); totalW += measureTextForLayer(ctx, r.text, layer); }
        const fitScale = (layer.fitWidth && totalW > iw && iw > 4) ? Math.max(0.4, iw / totalW) : 1;
        const drawnW = totalW * fitScale;
        let cx = layer.align === 'center' ? x + (iw - drawnW) / 2 : layer.align === 'right' ? x + iw - drawnW : x;
        const lineStartX = cx;
        const cy = startY + li * lh;
        for (const r of runs) {
          ctx.font = fontCss(layer, r.bold, r.italic, r.scale * fitScale, mergedGlobals);
          applyTextExtras(ctx, layer);
          const rw = measureTextForLayer(ctx, r.text, layer);
          const dy = r.sup ? -(layer.size || 16) * 0.25 : r.sub ? (layer.size || 16) * 0.2 : 0;
          // Wave 2A: BBCode [bg=#...] — background highlight behind the run
          if (r.bg) {
            ctx.save();
            ctx.fillStyle = toCssColor(r.bg, 'transparent');
            ctx.fillRect(cx - 1, cy - (layer.size || 16) * 0.6, rw + 2, (layer.size || 16) * 1.2);
            ctx.restore();
          }
          // Wave 2A: additional text shadows beyond the first
          if (textShadows.length > 1) {
            for (let si = 1; si < textShadows.length; si++) {
              ctx.save();
              applyShadow(ctx, textShadows[si], mergedGlobals);
              ctx.fillStyle = r.color ? toCssColor(r.color, baseColor) : (gradFill || baseColor);
              drawTextForLayer(ctx, r.text, cx, cy + dy, layer);
              ctx.restore();
            }
          }
          if (layer.stroke && layer.stroke.w > 0) {
            ctx.strokeStyle = toCssColor(evalTpl(layer.stroke.color || '#FFFFFF', mergedGlobals), '#FFFFFF');
            ctx.lineWidth = layer.stroke.w * 2;
            ctx.lineJoin = 'round';
            drawTextForLayer(ctx, r.text, cx, cy + dy, layer, 'stroke');
          }
          // Wave 2A: textImg — fill text with image via offscreen source-in
          if (textImgLoaded && typeof document !== 'undefined') {
            try {
              const off = document.createElement('canvas');
              off.width = Math.max(1, Math.ceil(rw + 4)); off.height = Math.max(1, Math.ceil((layer.size || 16) * 1.5));
              const octx = off.getContext('2d');
              if (octx) {
                octx.font = ctx.font;
                octx.textBaseline = 'middle';
                octx.fillStyle = '#000';
                octx.fillText(r.text, 2, off.height / 2);
                octx.globalCompositeOperation = 'source-in';
                octx.drawImage(textImgLoaded, 0, 0, off.width, off.height);
                ctx.drawImage(off, cx - 2, cy + dy - off.height / 2);
              }
            } catch {
              ctx.fillStyle = r.color ? toCssColor(r.color, baseColor) : (gradFill || baseColor);
              drawTextForLayer(ctx, r.text, cx, cy + dy, layer);
            }
          } else {
            ctx.fillStyle = r.color ? toCssColor(r.color, baseColor) : (gradFill || baseColor);
            drawTextForLayer(ctx, r.text, cx, cy + dy, layer);
          }
          // Wave 2A: BBCode [icon=name[:color]] — inline icon after the run
          if (r.icon) {
            const iconParts = String(r.icon).split(':');
            const iconName = (iconParts[0] || 'sun').trim().toLowerCase();
            const iconColor = iconParts[1] ? toCssColor(iconParts[1].trim(), baseColor) : baseColor;
            const iconSize = (layer.size || 16) * 0.9;
            const iconD = ICON_PATHS[iconName] || ICON_PATHS.sparkle;
            ctx.save();
            ctx.translate(cx + rw + 2, cy + dy - iconSize / 2);
            ctx.scale(iconSize / 24, iconSize / 24);
            try {
              const ip2d = new Path2D(iconD);
              ctx.strokeStyle = iconColor; ctx.lineWidth = 1.9; ctx.lineCap = 'round'; ctx.lineJoin = 'round';
              ctx.stroke(ip2d);
            } catch {}
            ctx.restore();
            cx += iconSize + 2;
          }
          if (r.underline) { ctx.fillRect(cx, cy + (layer.size||16)*0.45, rw, 1); }
          if (r.strike) { ctx.fillRect(cx, cy, rw, 1); }
          cx += rw;
        }
        if (layer.decoration && layer.decoration.line) {
          drawCanvasTextDecoration(ctx, layer.decoration, lineStartX, cx, cy, (layer.size || 16) * fitScale, baseColor, mergedGlobals);
        }
      });
      if (clipText) ctx.restore();
    }
  } else if (layer.type === 'progress') {
    const val = parseFloat(evalTpl(layer.value || '50', mergedGlobals)) || 0;
    const minV = parseFloat(evalTpl(layer.min || '0', mergedGlobals)) || 0;
    const maxV = parseFloat(evalTpl(layer.max || '100', mergedGlobals)) || 100;
    const pct = Math.max(0, Math.min(1, (val - minV) / Math.max(0.001, maxV - minV)));
    const th = layer.thickness || 8;
    const track = toCssColor(evalTpl(layer.track || '#DDE4F0', mergedGlobals), '#DDE4F0');
    const fill = toCssColor(evalTpl(layer.fill || '#2563EB', mergedGlobals), '#2563EB');
    const pk = layer.kind === 'segmented' ? 'seg_bar' : (layer.kind || 'ring');

    // Multi-value support: data-values (vals), data-colors (colors), data-max-values (maxVals)
    // vals/maxVals may be string[] arrays (new wire format) or CSV strings (legacy tolerance).
    const valsList = Array.isArray(layer.vals) ? layer.vals : (layer.vals != null ? String(layer.vals).split(',') : (layer.value != null ? [String(layer.value)] : ['50']));
    const vals = valsList.map(s => parseFloat(evalTpl(String(s).trim(), mergedGlobals))).filter(Number.isFinite).slice(0, 5);
    const colorsRaw = layer.colors != null ? (Array.isArray(layer.colors) ? layer.colors : String(layer.colors).split(',')) : null;
    const progColors = colorsRaw ? colorsRaw.slice(0, 5).map(c => toCssColor(evalTpl(String(c).trim(), mergedGlobals), '#2563EB')) : [fill];
    const maxValsList = Array.isArray(layer.maxVals) ? layer.maxVals : (layer.maxVals != null ? String(layer.maxVals).split(',') : null);
    const maxVals = maxValsList ? maxValsList.map(s => parseFloat(evalTpl(String(s).trim(), mergedGlobals))).filter(Number.isFinite).slice(0, 5) : null;
    const ringGap = Number.isFinite(Number(layer.ringGap)) ? Math.max(0, Number(layer.ringGap)) : 4;
    const showTicks = !!layer.ticks;
    const needleC = layer.needleC ? toCssColor(evalTpl(layer.needleC, mergedGlobals), '#DC2626') : '#DC2626';

    if (pk === 'activity_rings' || pk === 'rings') {
      // Concentric nested tracks + rounded-cap progress arcs from outer to inner with ringGap
      const nRings = Math.max(1, vals.length);
      const cx = x + iw / 2, cy = y + ih / 2;
      const maxRadius = Math.min(iw, ih) / 2 - 2;
      const maxFitTh = Math.max(2, (maxRadius - ringGap * (nRings - 1)) / nRings);
      const ringTh = layer.thickness ? Math.max(2, Math.min(Number(layer.thickness), maxFitTh)) : Math.min(8, maxFitTh);
      ctx.lineCap = 'round';
      for (let i = 0; i < nRings; i++) {
        const r = maxRadius - i * (ringTh + ringGap) - ringTh / 2;
        if (r <= 0) break;
        const ringVal = vals[i] ?? 0;
        const ringMax = maxVals && maxVals[i] != null ? maxVals[i] : 100;
        const ringPct = Math.max(0, Math.min(1, ringVal / Math.max(0.001, ringMax)));
        const ringColor = progColors[i % progColors.length];
        ctx.lineWidth = ringTh;
        // Track
        ctx.beginPath(); ctx.arc(cx, cy, r, 0, Math.PI * 2); ctx.strokeStyle = track; ctx.stroke();
        // Progress arc from top (-90deg)
        if (ringPct > 0) {
          ctx.beginPath(); ctx.arc(cx, cy, r, -Math.PI / 2, -Math.PI / 2 + ringPct * Math.PI * 2); ctx.strokeStyle = ringColor; ctx.stroke();
        }
      }
    } else if (pk === 'gauge') {
      // Arc meter + optional tick marks + tapered needle pivoting from center to current value angle
      const cx = x + iw / 2, cy = y + ih / 2 + ih * 0.15;
      const r = Math.min(iw, ih * 1.2) / 2 - th;
      if (r < 2) { ctx.restore(); return; }
      const startAngle = Math.PI * 0.75; // 135 degrees (bottom-left)
      const sweepAngle = Math.PI * 1.5;  // 270 degrees
      const gaugeVal = vals[0] ?? val;
      const gaugeMax = maxVals && maxVals[0] != null ? maxVals[0] : maxV;
      const gaugeMin = minV;
      const gaugePct = Math.max(0, Math.min(1, (gaugeVal - gaugeMin) / Math.max(0.001, gaugeMax - gaugeMin)));
      // Track arc
      ctx.lineWidth = th; ctx.lineCap = 'round';
      ctx.beginPath(); ctx.arc(cx, cy, r, startAngle, startAngle + sweepAngle); ctx.strokeStyle = track; ctx.stroke();
      // Progress arc
      if (gaugePct > 0) {
        ctx.beginPath(); ctx.arc(cx, cy, r, startAngle, startAngle + sweepAngle * gaugePct); ctx.strokeStyle = progColors[0] || fill; ctx.stroke();
      }
      // Tick marks
      if (showTicks) {
        ctx.save();
        ctx.strokeStyle = track; ctx.lineWidth = 1;
        for (let i = 0; i <= 10; i++) {
          const a = startAngle + (i / 10) * sweepAngle;
          const inner = r - th - 2, outer = r - th - 6;
          ctx.beginPath();
          ctx.moveTo(cx + Math.cos(a) * inner, cy + Math.sin(a) * inner);
          ctx.lineTo(cx + Math.cos(a) * outer, cy + Math.sin(a) * outer);
          ctx.stroke();
        }
        ctx.restore();
      }
      // Tapered needle
      const needleAngle = startAngle + sweepAngle * gaugePct;
      const needleLen = r - th - 4;
      ctx.save();
      ctx.translate(cx, cy);
      ctx.rotate(needleAngle);
      ctx.beginPath();
      ctx.moveTo(-4, -2.5);
      ctx.lineTo(needleLen, 0);
      ctx.lineTo(-4, 2.5);
      ctx.closePath();
      ctx.fillStyle = needleC;
      ctx.fill();
      ctx.restore();
      // Center pivot dot
      ctx.beginPath(); ctx.arc(cx, cy, 4, 0, Math.PI * 2); ctx.fillStyle = needleC; ctx.fill();
      ctx.beginPath(); ctx.arc(cx, cy, 2, 0, Math.PI * 2); ctx.fillStyle = track; ctx.fill();
    } else if (pk === 'linear') {
      const capR = layer.roundCap === false ? 0 : th / 2;
      roundRectPath(ctx, x, y + ih/2 - th/2, iw, th, capR); ctx.fillStyle = track; ctx.fill();
      roundRectPath(ctx, x, y + ih/2 - th/2, Math.max(th, iw * pct), th, capR); ctx.fillStyle = fill; ctx.fill();
    } else if (pk === 'dots') {
      // Mirrors CanvasRenderer DOTS + resolveDotLevels: level 0 track, 1/2/3 fill at 45%/78%/100%.
      const levels = resolveDotLevels(String(evalTpl(layer.dotSeries || '', mergedGlobals)).trim().toLowerCase(), pct, layer.segments ?? 12);
      const labels = layer.dotLabels || [];
      const slotW = iw / levels.length;
      const dotR = Math.max(3, Math.min(9, Math.min(slotW * 0.34, labels.length ? ih * 0.28 : ih * 0.44)));
      const dotY = labels.length ? y + dotR + 1 : y + ih / 2;
      const ga = ctx.globalAlpha;
      ctx.font = '500 9px sans-serif'; ctx.textAlign = 'center'; ctx.textBaseline = 'alphabetic';
      levels.forEach((lv, i) => {
        const cx = x + slotW * (i + 0.5);
        ctx.fillStyle = lv > 0 ? fill : track;
        ctx.globalAlpha = ga * (lv === 1 ? 0.45 : lv === 2 ? 0.78 : 1);
        ctx.beginPath(); ctx.arc(cx, dotY, dotR, 0, Math.PI * 2); ctx.fill();
        ctx.globalAlpha = ga;
        if (i < labels.length) { ctx.fillStyle = '#62666D'; ctx.fillText(labels[i], cx, y + ih - 1); }
      });
    } else if (pk === 'seg_bar') {
      const segs = Math.max(3, Math.min(24, layer.segments || 8));
      const filled = Math.round(pct * segs);
      const gap = layer.gap ?? 4, sw = Math.max(0, (iw - gap * (segs - 1)) / segs);
      if (sw > 0.5) {
        for (let i = 0; i < segs; i++) {
          ctx.fillStyle = i < filled ? fill : track;
          roundRectPath(ctx, x + i*(sw+gap), y + ih/2 - th/2, sw, th, th/2); ctx.fill();
        }
      }
    } else if (pk === 'seg_ring') {
      const segs = Math.max(4, Math.min(36, layer.segments || 12));
      const filled = Math.round(pct * segs);
      const r = Math.max(1, Math.min(iw, ih) / 2 - th / 2);
      const stepA = (Math.PI * 2) / segs, gapA = 0.08;
      ctx.lineWidth = th; ctx.lineCap = layer.roundCap === false ? 'butt' : 'round';
      for (let i = 0; i < segs; i++) {
        const a0 = -Math.PI/2 + i * stepA + gapA/2, a1 = -Math.PI/2 + (i + 1) * stepA - gapA/2;
        ctx.beginPath(); ctx.arc(x+iw/2, y+ih/2, r, a0, a1);
        ctx.strokeStyle = i < filled ? fill : track; ctx.stroke();
      }
    } else {
      const r = Math.max(1, Math.min(iw, ih) / 2 - th / 2);
      const rawSa = Number(layer.startAngle), rawSw = Number(layer.sweepAngle);
      const sa = ((Number.isFinite(rawSa) ? rawSa : -90) * Math.PI) / 180;
      const sw = (((Number.isFinite(rawSw) ? rawSw : (pk === 'arc' ? 240 : 360))) * Math.PI) / 180;
      ctx.lineWidth = th; ctx.lineCap = layer.roundCap === false ? 'butt' : 'round';
      ctx.beginPath(); ctx.arc(x+iw/2, y+ih/2, r, sa, sa + sw); ctx.strokeStyle = track; ctx.stroke();
      ctx.beginPath(); ctx.arc(x+iw/2, y+ih/2, r, sa, sa + sw * pct); ctx.strokeStyle = fill; ctx.stroke();
    }
  } else if (layer.type === 'chart') {
    const rawSrc = String(evalTpl(layer.source || '', mergedGlobals)).trim();
    const srcKey = ({ 'weather.hourly': 'weather.hourly_temp', 'weather.rain': 'weather.hourly_rain', 'system.ram': 'ram.history' }[rawSrc] || rawSrc);
    let pts = sim.chartSeries[srcKey];
    if (!pts && rawSrc.toLowerCase().startsWith('api.')) {
      const arr = resolveApiRawNode(rawSrc.slice(4));
      if (Array.isArray(arr)) {
        pts = arr.map(v => typeof v === 'number' ? v : (v && typeof v === 'object' ? Number(v.value ?? v.y) : parseFloat(v))).filter(Number.isFinite);
      }
    }
    if ((!pts || pts.length < 2) && rawSrc.includes(',')) {
      pts = rawSrc.split(',').map(v => parseFloat(v.trim())).filter(Number.isFinite);
    }
    if (!pts || pts.length < 2) pts = sim.chartSeries['weather.hourly_temp'];
    const kind = String(layer.kind || 'area').toLowerCase();

    // Chart configuration from wire fields
    const colors = Array.isArray(layer.colors) && layer.colors.length > 0
      ? layer.colors.slice(0, 12).map(c => toCssColor(evalTpl(String(c), mergedGlobals), '#2563EB'))
      : null;
    const labels = Array.isArray(layer.labels) ? layer.labels.slice(0, 16).map(String) : null;
    const thresh = Number.isFinite(Number(layer.thresh)) ? Number(layer.thresh) : null;
    const threshC = layer.threshC ? toCssColor(evalTpl(layer.threshC, mergedGlobals), '#DC2626') : '#DC2626';
    const showMarkers = !!layer.markers;
    const showLabels = !!layer.showLabels;
    const showGrid = !!layer.grid;
    const minV = Number.isFinite(Number(layer.minV)) ? Number(layer.minV) : null;
    const maxV = Number.isFinite(Number(layer.maxV)) ? Number(layer.maxV) : null;
    const donutR = Number.isFinite(Number(layer.donutR)) ? Math.max(0.1, Math.min(0.95, Number(layer.donutR))) : 0.58;

    const strokeCol = (colors && colors[0]) || toCssColor(evalTpl(layer.stroke || '#2563EB', mergedGlobals), '#2563EB');
    const accCol = (colors && colors[1]) || (colors && colors[0]) || toCssColor(evalTpl(layer.accent || layer.stroke || '#2563EB', mergedGlobals), strokeCol);
    const palette = colors || [strokeCol, accCol, '#8B5CF6', '#EC4899', '#F59E0B', '#10B981', '#3B82F6', '#EF4444', '#14B8A6', '#F97316', '#6366F1', '#84CC16'];

    // Value scaling with explicit minV/maxV overrides
    const dataMin = minV != null ? minV : Math.min(...pts);
    const dataMax = maxV != null ? maxV : Math.max(...pts);
    const span = Math.max(0.001, dataMax - dataMin);
    const padX = 4, padY = 6, cw = Math.max(8, iw - padX*2), ch = Math.max(8, ih - padY*2);
    const normY = (v) => y + padY + ch - ((v - dataMin) / span) * ch;

    // Grid lines
    if (showGrid && !['pie', 'donut', 'radar'].includes(kind)) {
      ctx.save();
      ctx.strokeStyle = 'rgba(128,128,128,0.15)';
      ctx.lineWidth = 0.5;
      for (let gi = 0; gi <= 4; gi++) {
        const gy = y + padY + (gi / 4) * ch;
        ctx.beginPath(); ctx.moveTo(x + padX, gy); ctx.lineTo(x + padX + cw, gy); ctx.stroke();
      }
      ctx.restore();
    }

    // Threshold dashed reference line
    if (thresh != null && !['pie', 'donut', 'radar'].includes(kind)) {
      const ty = normY(thresh);
      if (ty >= y + padY - 2 && ty <= y + padY + ch + 2) {
        ctx.save();
        ctx.strokeStyle = threshC;
        ctx.lineWidth = 1;
        ctx.setLineDash([4, 3]);
        ctx.beginPath(); ctx.moveTo(x + padX, ty); ctx.lineTo(x + padX + cw, ty); ctx.stroke();
        ctx.setLineDash([]);
        ctx.restore();
      }
    }

    if (kind === 'pie' || kind === 'donut') {
      // Proportional slices with colors palette
      const total = pts.reduce((a, b) => a + Math.max(0, b), 0) || 1;
      const cx = x + iw / 2, cy = y + ih / 2;
      const radius = Math.min(iw, ih) / 2 - 4;
      let angle = -Math.PI / 2;
      for (let i = 0; i < pts.length; i++) {
        const sliceAngle = (Math.max(0, pts[i]) / total) * Math.PI * 2;
        ctx.beginPath();
        ctx.moveTo(cx, cy);
        ctx.arc(cx, cy, radius, angle, angle + sliceAngle);
        ctx.closePath();
        ctx.fillStyle = palette[i % palette.length];
        ctx.fill();
        if (showLabels && labels && labels[i]) {
          const midAngle = angle + sliceAngle / 2;
          const lx = cx + Math.cos(midAngle) * radius * 0.7;
          const ly = cy + Math.sin(midAngle) * radius * 0.7;
          ctx.fillStyle = '#FFFFFF';
          ctx.font = '600 9px sans-serif';
          ctx.textAlign = 'center'; ctx.textBaseline = 'middle';
          ctx.fillText(labels[i], lx, ly);
        }
        angle += sliceAngle;
      }
      if (kind === 'donut') {
        // Center hole
        ctx.beginPath();
        ctx.arc(cx, cy, radius * donutR, 0, Math.PI * 2);
        ctx.fillStyle = toCssColor(evalTpl(layer.track || '#FFFFFF', mergedGlobals), '#FFFFFF');
        ctx.fill();
      }
    } else if (kind === 'radar') {
      // N-spoke polygon web with filled/stroked data polygon
      const cx = x + iw / 2, cy = y + ih / 2;
      const radius = Math.min(iw, ih) / 2 - 8;
      const n = pts.length;
      const maxVal = dataMax || 1;
      // Rings
      ctx.save();
      ctx.strokeStyle = 'rgba(128,128,128,0.2)';
      ctx.lineWidth = 0.5;
      for (let ring = 1; ring <= 4; ring++) {
        const rr = (ring / 4) * radius;
        ctx.beginPath();
        for (let i = 0; i <= n; i++) {
          const a = -Math.PI / 2 + (i / n) * Math.PI * 2;
          const px2 = cx + Math.cos(a) * rr, py2 = cy + Math.sin(a) * rr;
          if (i === 0) ctx.moveTo(px2, py2); else ctx.lineTo(px2, py2);
        }
        ctx.stroke();
      }
      // Spokes
      for (let i = 0; i < n; i++) {
        const a = -Math.PI / 2 + (i / n) * Math.PI * 2;
        ctx.beginPath(); ctx.moveTo(cx, cy); ctx.lineTo(cx + Math.cos(a) * radius, cy + Math.sin(a) * radius); ctx.stroke();
      }
      ctx.restore();
      // Data polygon
      ctx.beginPath();
      for (let i = 0; i <= n; i++) {
        const idx = i % n;
        const a = -Math.PI / 2 + (i / n) * Math.PI * 2;
        const rr = (Math.max(0, pts[idx]) / maxVal) * radius;
        const px2 = cx + Math.cos(a) * rr, py2 = cy + Math.sin(a) * rr;
        if (i === 0) ctx.moveTo(px2, py2); else ctx.lineTo(px2, py2);
      }
      ctx.closePath();
      ctx.fillStyle = toCssColorAlpha(strokeCol, 0.25);
      ctx.fill();
      ctx.strokeStyle = strokeCol; ctx.lineWidth = 2; ctx.lineJoin = 'round'; ctx.stroke();
      // Vertex labels
      if (showLabels && labels) {
        ctx.fillStyle = '#626B7A';
        ctx.font = '500 8px sans-serif';
        ctx.textAlign = 'center'; ctx.textBaseline = 'middle';
        for (let i = 0; i < n; i++) {
          if (!labels[i]) continue;
          const a = -Math.PI / 2 + (i / n) * Math.PI * 2;
          const lx = cx + Math.cos(a) * (radius + 10);
          const ly = cy + Math.sin(a) * (radius + 10);
          ctx.fillText(labels[i], lx, ly);
        }
      }
    } else if (kind === 'stacked_bars') {
      // Multi-segment stacked vertical bars using colors palette (matching Android R2).
      // When colors.length >= 2 && pts.length >= colors.length * 2, partition flat pts into bars
      // of segCount = Math.min(colors.length, 4) segments; otherwise divide each bar into segments cleanly.
      const colorCount = (colors || []).length;
      let numBars, segCount;
      if (colorCount >= 2 && pts.length >= colorCount * 2) {
        segCount = Math.min(colorCount, 4);
        numBars = Math.max(1, Math.floor(pts.length / segCount));
      } else {
        numBars = labels && labels.length > 0 ? labels.length : Math.max(1, Math.floor(pts.length / Math.max(1, colorCount || 1)));
        segCount = Math.max(1, Math.floor(pts.length / numBars));
      }
      const barSums = [];
      for (let bar = 0; bar < numBars; bar++) {
        let sum = 0;
        for (let seg = 0; seg < segCount; seg++) {
          const idx = bar * segCount + seg;
          if (idx >= pts.length) break;
          sum += Math.max(0, pts[idx]);
        }
        barSums.push(sum);
      }
      const maxSum = (maxV != null && maxV > 0) ? maxV : Math.max(0.001, ...barSums);
      const barSlotW = cw / numBars;
      const bw = Math.max(4, barSlotW - 4);
      for (let bar = 0; bar < numBars; bar++) {
        let stackY = y + padY + ch;
        for (let seg = 0; seg < segCount; seg++) {
          const idx = bar * segCount + seg;
          if (idx >= pts.length) break;
          const val = Math.max(0, pts[idx]);
          const segH = (val / maxSum) * ch;
          ctx.fillStyle = palette[seg % palette.length];
          roundRectPath(ctx, x + padX + bar * barSlotW + (barSlotW - bw) / 2, stackY - segH, bw, segH, 2);
          ctx.fill();
          stackY -= segH;
        }
      }
    } else if (kind === 'sparkline') {
      // Clean minimal curve with highlighted end-dot & optional threshold line
      const coords = pts.map((v, i) => [x + padX + (i / Math.max(1, pts.length - 1)) * cw, normY(v)]);
      ctx.beginPath();
      coords.forEach(([px2, py2], i) => { if (i === 0) ctx.moveTo(px2, py2); else ctx.lineTo(px2, py2); });
      ctx.strokeStyle = strokeCol; ctx.lineWidth = 1.8; ctx.lineCap = 'round'; ctx.lineJoin = 'round'; ctx.stroke();
      // End dot
      const last = coords[coords.length - 1];
      ctx.beginPath(); ctx.arc(last[0], last[1], 3, 0, Math.PI * 2); ctx.fillStyle = accCol; ctx.fill();
      ctx.beginPath(); ctx.arc(last[0], last[1], 5, 0, Math.PI * 2); ctx.fillStyle = toCssColorAlpha(evalTpl(layer.accent || layer.stroke || '#2563EB', mergedGlobals), 0.25); ctx.fill();
    } else if (kind === 'bars') {
      const slotW = cw / pts.length;
      const coords = pts.map((v, i) => [x + padX + i * slotW, normY(v)]);
      const bw = Math.max(4, slotW - 4);
      const baseAlpha = ctx.globalAlpha;
      coords.forEach(([px2, py2], i) => {
        ctx.fillStyle = palette[i % palette.length];
        ctx.globalAlpha = baseAlpha * (i === pts.length - 1 ? 1 : 0.65);
        roundRectPath(ctx, px2, py2, bw, (y + ih - padY) - py2, 3);
        ctx.fill();
      });
      ctx.globalAlpha = baseAlpha;
      if (showMarkers) {
        coords.forEach(([px2, py2]) => {
          ctx.beginPath(); ctx.arc(px2 + bw / 2, py2, 2.5, 0, Math.PI * 2); ctx.fillStyle = accCol; ctx.fill();
        });
      }
    } else {
      // line / area / step
      const coords = pts.map((v, i) => [x + padX + (i / Math.max(1, pts.length - 1)) * cw, normY(v)]);
      ctx.beginPath();
      coords.forEach(([px2, py2], i) => {
        if (i === 0) ctx.moveTo(px2, py2);
        else if (kind === 'step') { ctx.lineTo(px2, coords[i-1][1]); ctx.lineTo(px2, py2); }
        else ctx.lineTo(px2, py2);
      });
      if (kind === 'area') {
        const g = ctx.createLinearGradient(0, y, 0, y + ih);
        g.addColorStop(0, toCssColorAlpha(evalTpl(layer.accent || layer.stroke || '#2563EB', mergedGlobals), 0.28));
        g.addColorStop(1, toCssColorAlpha(evalTpl(layer.accent || layer.stroke || '#2563EB', mergedGlobals), 0.02));
        ctx.save(); ctx.lineTo(coords[coords.length-1][0], y + ih - padY); ctx.lineTo(coords[0][0], y + ih - padY); ctx.closePath();
        ctx.fillStyle = g; ctx.fill(); ctx.restore();
        ctx.beginPath();
        coords.forEach(([px2, py2], i) => { if (i === 0) ctx.moveTo(px2, py2); else ctx.lineTo(px2, py2); });
      }
      ctx.strokeStyle = strokeCol; ctx.lineWidth = 2.2; ctx.lineCap = 'round'; ctx.lineJoin = 'round'; ctx.stroke();
      if (showMarkers) {
        coords.forEach(([px2, py2]) => {
          ctx.beginPath(); ctx.arc(px2, py2, 2.5, 0, Math.PI * 2); ctx.fillStyle = accCol; ctx.fill();
        });
      } else {
        const last = coords[coords.length - 1];
        ctx.beginPath(); ctx.arc(last[0], last[1], 3.5, 0, Math.PI*2); ctx.fillStyle = accCol; ctx.fill();
      }
    }

    // Axis labels
    if (showLabels && labels && !['pie', 'donut', 'radar'].includes(kind)) {
      ctx.fillStyle = '#626B7A';
      ctx.font = '500 8px sans-serif';
      ctx.textAlign = 'center'; ctx.textBaseline = 'top';
      const labelSlotW = cw / Math.max(1, labels.length);
      labels.forEach((lbl, i) => {
        if (i < pts.length) ctx.fillText(lbl, x + padX + labelSlotW * (i + 0.5), y + ih - padY + 2);
      });
    }
  } else if (layer.type === 'icon') {
    const rawIcon = String(evalTpl(layer.icon || 'sun', mergedGlobals)).trim();
    const isFilled = rawIcon.startsWith('svgf:');
    const cleanSpec = rawIcon.replace(/^svgf?:/i, '').trim();
    const dStr = ICON_PATHS[cleanSpec.toLowerCase()] || ((cleanSpec.startsWith('M') || cleanSpec.startsWith('m')) ? cleanSpec : ICON_PATHS.sparkle);
    const col = toCssColor(evalTpl(layer.color || '#121417', mergedGlobals), '#121417');
    const sc = Math.min(iw, ih) / 24;
    ctx.save();
    ctx.translate(x + (iw - 24*sc)/2, y + (ih - 24*sc)/2);
    ctx.scale(sc, sc);
    try {
      const p2d = new Path2D(dStr);
      if (isFilled) { ctx.fillStyle = col; ctx.fill(p2d); }
      else { ctx.strokeStyle = col; ctx.lineWidth = layer.sw || 1.9; ctx.lineCap = 'round'; ctx.lineJoin = 'round'; ctx.stroke(p2d); }
    } catch {}
    ctx.restore();
  } else if (layer.type === 'image') {
    const src = evalTpl(layer.source || '', mergedGlobals);
    const rad = layer.mask === 'none' ? 0 : layer.mask === 'circle' ? Math.min(iw, ih)/2 : layer.mask === 'squircle' ? Math.min(iw, ih)*0.28 : (layer.radius ?? 14);
    ctx.save();
    // Wave 2A: glowR/glowC on images — bloom behind the image bounds
    const imgGlowR = Number(layer.glowR) || 0;
    if (imgGlowR > 0) {
      ctx.save();
      ctx.shadowColor = toCssColor(evalTpl(layer.glowC || '#38BDF8', mergedGlobals), '#38BDF8');
      ctx.shadowBlur = imgGlowR * 2;
      ctx.fillStyle = ctx.shadowColor;
      roundRectPath(ctx, x, y, iw, ih, rad);
      ctx.fill();
      ctx.shadowBlur = imgGlowR;
      ctx.fill();
      ctx.restore();
    }
    if (layer.mask === 'round_rect' && Array.isArray(layer.radii) && layer.radii.length === 4) {
      roundRectRadiiPath(ctx, x, y, iw, ih, layer.radii);
    } else {
      roundRectPath(ctx, x, y, iw, ih, rad);
    }
    ctx.clip();
    const filters = [];
    if (layer.blur > 0) filters.push(`blur(${layer.blur}px)`);
    if (layer.gray) filters.push('grayscale(100%)');
    if (layer.sepia) filters.push('sepia(80%)');
    if (layer.invert) filters.push('invert(100%)');
    if (layer.sat != null && layer.sat !== 100) filters.push(`saturate(${layer.sat}%)`);
    if (layer.bright) filters.push(`brightness(${100 + Number(layer.bright)}%)`);
    if (layer.contrast != null && layer.contrast !== 100) filters.push(`contrast(${layer.contrast}%)`);
    // Wave 2A: hue rotation via ctx.filter
    if (layer.hue != null && Number(layer.hue) !== 0) filters.push(`hue-rotate(${Number(layer.hue)}deg)`);
    if (filters.length) ctx.filter = filters.join(' ');
    const img = getLoadedImg(src);
    if (img) {
      const posX = Math.max(0, Math.min(1, Number.isFinite(Number(layer.posX)) ? Number(layer.posX) : 0.5));
      const posY = Math.max(0, Math.min(1, Number.isFinite(Number(layer.posY)) ? Number(layer.posY) : 0.5));
      const tileW = Number(layer.tileW) || 0, tileH = Number(layer.tileH) || 0;
      let dw, dh;
      if (tileW > 0 && tileH > 0) { dw = tileW; dh = tileH; }
      else if (tileW > 0) { dw = tileW; dh = tileW * (img.height / Math.max(1, img.width)); }
      else if (tileH > 0) { dh = tileH; dw = tileH * (img.width / Math.max(1, img.height)); }
      else if (layer.scale === 'contain') { const sc = Math.min(iw / img.width, ih / img.height); dw = img.width * sc; dh = img.height * sc; }
      else if (layer.scale === 'fill') { dw = iw; dh = ih; }
      else if (layer.scale === 'none') { dw = img.width; dh = img.height; }
      else { const sc = Math.max(iw / img.width, ih / img.height); dw = img.width * sc; dh = img.height * sc; }
      const ox = (iw - dw) * posX, oy = (ih - dh) * posY;
      const rep = parseCssBgRepeat(layer.repeat);
      // Wave 2A: color matrix (cm) — 20 floats applied via offscreen canvas pixel manipulation.
      // Apply ctx.filter onto the offscreen canvas BEFORE pixel manipulation, and use ctx.createPattern
      // when rep !== 'no-repeat' (matching Android).
      if (Array.isArray(layer.cm) && layer.cm.length === 20 && typeof document !== 'undefined') {
        try {
          const off = document.createElement('canvas');
          off.width = Math.max(1, Math.round(dw)); off.height = Math.max(1, Math.round(dh));
          const octx = off.getContext('2d', { willReadFrequently: true });
          if (octx) {
            // Apply ctx.filter onto the offscreen BEFORE drawing the image for pixel manipulation
            if (filters.length) octx.filter = filters.join(' ');
            octx.drawImage(img, 0, 0, off.width, off.height);
            octx.filter = 'none';
            const imgData = octx.getImageData(0, 0, off.width, off.height);
            const d = imgData.data;
            const m = layer.cm;
            for (let i = 0; i < d.length; i += 4) {
              const r = d[i], g = d[i+1], b = d[i+2], a = d[i+3];
              d[i]   = Math.max(0, Math.min(255, m[0]*r + m[1]*g + m[2]*b + m[3]*a + m[4]*255));
              d[i+1] = Math.max(0, Math.min(255, m[5]*r + m[6]*g + m[7]*b + m[8]*a + m[9]*255));
              d[i+2] = Math.max(0, Math.min(255, m[10]*r + m[11]*g + m[12]*b + m[13]*a + m[14]*255));
              d[i+3] = Math.max(0, Math.min(255, m[15]*r + m[16]*g + m[17]*b + m[18]*a + m[19]*255));
            }
            octx.putImageData(imgData, 0, 0);
            ctx.filter = 'none';
            if (rep === 'no-repeat' || dw < 1 || dh < 1) {
              ctx.drawImage(off, x + ox, y + oy, dw, dh);
            } else {
              // Use createPattern for repeat modes
              const pattern = ctx.createPattern(off, rep === 'repeat-x' ? 'repeat-x' : rep === 'repeat-y' ? 'repeat-y' : 'repeat');
              if (pattern) {
                ctx.save();
                ctx.fillStyle = pattern;
                ctx.translate(x + ox, y + oy);
                ctx.fillRect(0, 0, iw - ox, ih - oy);
                ctx.restore();
              } else {
                ctx.drawImage(off, x + ox, y + oy, dw, dh);
              }
            }
          }
        } catch {}
      } else if (rep === 'no-repeat' || dw < 1 || dh < 1) {
        ctx.drawImage(img, x + ox, y + oy, dw, dh);
      } else {
        const startX = (rep === 'repeat' || rep === 'repeat-x') ? (x + ox - Math.ceil(Math.max(0, ox) / dw) * dw) : (x + ox);
        const startY = (rep === 'repeat' || rep === 'repeat-y') ? (y + oy - Math.ceil(Math.max(0, oy) / dh) * dh) : (y + oy);
        const endX = (rep === 'repeat' || rep === 'repeat-x') ? (x + iw) : (x + ox + 0.5);
        const endY = (rep === 'repeat' || rep === 'repeat-y') ? (y + ih) : (y + oy + 0.5);
        for (let ty = startY; ty < endY; ty += dh) {
          for (let tx = startX; tx < endX; tx += dw) {
            ctx.drawImage(img, tx, ty, dw, dh);
          }
        }
      }
    } else {
      const g = ctx.createLinearGradient(x, y, x+iw, y+ih);
      g.addColorStop(0, '#2563EB'); g.addColorStop(1, '#7C3AED');
      ctx.fillStyle = g; ctx.fillRect(x, y, iw, ih);
      ctx.filter = 'none'; ctx.fillStyle = 'rgba(255,255,255,0.92)';
      ctx.font = `700 ${Math.max(12, Math.min(iw, ih)*0.36)}px sans-serif`;
      ctx.textAlign = 'center'; ctx.textBaseline = 'middle';
      ctx.fillText(src.includes('cover') || (layer.source||'').includes('mi(') ? '♫' : 'IMG', x+iw/2, y+ih/2);
    }
    if (layer.tint) { ctx.filter = 'none'; ctx.fillStyle = toCssColorAlpha(evalTpl(layer.tint, mergedGlobals), 0.35); ctx.fillRect(x, y, iw, ih); }
    ctx.restore();
  } else if (layer.type === 'clock') {
    // Mirrors CanvasRenderer.drawClockLayer (sizes, styles, defaults) so Studio shows the device face.
    const side = Math.min(iw, ih);
    if (side > 8) {
      const cx = x + iw / 2, cy = y + ih / 2, r = side * 0.46, ga = ctx.globalAlpha;
      const tick = toCssColor(evalTpl(layer.tick || '#1A1B1D', mergedGlobals), '#1A1B1D');
      const hand = toCssColor(evalTpl(layer.hand || '#1A1B1D', mergedGlobals), '#1A1B1D');
      const acc = toCssColor(evalTpl(layer.accent || '#E8721C', mergedGlobals), '#E8721C');
      const withAlpha = (a, fn) => { ctx.globalAlpha = ga * a; fn(); ctx.globalAlpha = ga; };
      if (layer.dial) { ctx.beginPath(); ctx.arc(cx, cy, r, 0, Math.PI * 2); ctx.fillStyle = toCssColor(evalTpl(layer.dial, mergedGlobals), 'transparent'); ctx.fill(); }
      ctx.strokeStyle = tick; ctx.lineCap = 'round';
      withAlpha(0.2, () => { ctx.lineWidth = Math.max(side * 0.013, 1); ctx.beginPath(); ctx.arc(cx, cy, r, 0, Math.PI * 2); ctx.stroke(); });
      const style = ['braun', 'swiss', 'minimal', 'dots'].includes(layer.style) ? layer.style : 'braun';
      const majorW = Math.max(side * (style === 'swiss' ? 0.026 : 0.017), 1.3), minorW = Math.max(side * 0.008, 0.7), outerR = r * 0.94;
      const tickLine = (deg, r1, w) => { const a = deg * Math.PI / 180; ctx.lineWidth = w; ctx.beginPath(); ctx.moveTo(cx + Math.cos(a) * r1, cy + Math.sin(a) * r1); ctx.lineTo(cx + Math.cos(a) * outerR, cy + Math.sin(a) * outerR); ctx.stroke(); };
      if (style === 'dots') {
        ctx.fillStyle = tick;
        for (let i = 0; i < 12; i++) { const a = (i * 30 - 90) * Math.PI / 180; ctx.beginPath(); ctx.arc(cx + Math.cos(a) * r * 0.84, cy + Math.sin(a) * r * 0.84, side * (i % 3 === 0 ? 0.024 : 0.014), 0, Math.PI * 2); ctx.fill(); }
      } else if (style === 'minimal') {
        for (let i = 0; i < 4; i++) tickLine(i * 90 - 90, r * 0.8, majorW);
      } else {
        for (let i = 0; i < 60; i++) {
          if (i % 5 === 0) tickLine(i * 6 - 90, r * (style === 'swiss' ? 0.77 : 0.81), majorW);
          else withAlpha(0.42, () => tickLine(i * 6 - 90, r * 0.89, minorW));
        }
      }
      const fontMid = (cyy) => { const m = ctx.measureText('0'); return cyy + (m.fontBoundingBoxAscent - m.fontBoundingBoxDescent) / 2; };
      const brand = String(evalTpl(layer.brand || '', mergedGlobals)).toUpperCase();
      if (brand) {
        const bs = Math.max(6.5, Math.min(11, side * 0.066));
        ctx.font = `500 ${bs}px sans-serif`; ctx.letterSpacing = `${bs * 0.16}px`; ctx.textAlign = 'center'; ctx.textBaseline = 'alphabetic'; ctx.fillStyle = tick;
        withAlpha(0.55, () => ctx.fillText(brand, cx, cy - r * 0.34));
        ctx.letterSpacing = '0px';
      }
      const now = simNow();
      let ckHr = now.getHours(), ckMin = now.getMinutes(), ckSec = now.getSeconds(), ckDay = now.getDate();
      if (layer.tz) {
        const tzVal = String(evalTpl(layer.tz, mergedGlobals) || '').trim();
        const tzPreset = TZ_IANA_PRESETS[tzVal.toUpperCase()] || tzVal;
        if (tzPreset && typeof Intl !== 'undefined' && Intl.DateTimeFormat) {
          try {
            const parts = new Intl.DateTimeFormat('en-US', { timeZone: tzPreset, hour: 'numeric', minute: 'numeric', second: 'numeric', day: 'numeric', hour12: false }).formatToParts(now);
            const p = (t) => parseInt(parts.find(x => x.type === t)?.value || '0', 10);
            ckHr = p('hour') % 24; ckMin = p('minute'); ckSec = p('second'); ckDay = p('day') || ckDay;
          } catch {}
        }
      }
      if (layer.showDate) {
        const bw = r * 0.34, bh = r * 0.25, bx = cx + r * 0.45;
        ctx.fillStyle = tick;
        withAlpha(0.12, () => { roundRectPath(ctx, bx - bw / 2, cy - bh / 2, bw, bh, bh * 0.22); ctx.fill(); });
        ctx.font = `700 ${Math.max(7.5, Math.min(12, side * 0.078))}px sans-serif`; ctx.textAlign = 'center'; ctx.textBaseline = 'alphabetic';
        ctx.fillText(String(ckDay), bx, fontMid(cy));
      }
      const g = clockHandGeometry(side, 1, layer.handWidth, layer.hourLen, layer.minLen, layer.secLen);
      const shape = layer.handShape || 'round';
      drawClockHand(ctx, cx, cy, (ckHr % 12) * 30 + ckMin * 0.5 - 90, g.hourLen, 0, g.hourW, shape, hand);
      drawClockHand(ctx, cx, cy, ckMin * 6 - 90, g.minuteLen, 0, g.minuteW, shape, hand);
      if (layer.showSec) drawClockHand(ctx, cx, cy, ckSec * 6 - 90, g.secondLen, g.secondTail, g.secondW, shape, acc);
      ctx.beginPath(); ctx.arc(cx, cy, g.dotR, 0, Math.PI * 2); ctx.fillStyle = acc; ctx.fill();
    }
  } else if (layer.type === 'calendar') {
    // Same geometry, sizes and default colours as CanvasRenderer.drawCalendarLayer (via calendarGrid).
    const now = new Date(), yr = now.getFullYear(), mo = now.getMonth(), today = now.getDate();
    const acc = toCssColor(evalTpl(layer.accent || '#E8721C', mergedGlobals), '#E8721C');
    const txt = toCssColor(evalTpl(layer.text || '#1A1B1D', mergedGlobals), '#1A1B1D');
    const mut = toCssColor(evalTpl(layer.muted || '#8862666D', mergedGlobals), '#8862666D');
    const wknd = toCssColor(evalTpl(layer.weekend || '#62666D', mergedGlobals), '#62666D');
    const todayTxt = toCssColor(evalTpl(layer.todayText || '#FFFFFF', mergedGlobals), '#FFFFFF');
    const monday = layer.monday !== false, header = layer.header !== false;
    let lead = new Date(yr, mo, 1).getDay();
    if (monday) lead = (lead + 6) % 7;
    const dim = new Date(yr, mo + 1, 0).getDate();
    const g = calendarGrid(iw, ih, lead, dim, header);
    const baseline = (cy) => { const m = ctx.measureText('0'); return cy + (m.fontBoundingBoxAscent - m.fontBoundingBoxDescent) / 2; };
    ctx.textBaseline = 'alphabetic';
    if (header) {
      ctx.font = `700 ${g.dayText}px sans-serif`; ctx.fillStyle = txt; ctx.textAlign = 'left'; ctx.letterSpacing = `${g.dayText * 0.1}px`;
      ctx.fillText(String(evalDate(layer.headerFmt || 'MMMM yyyy')).toUpperCase(), x + 2, baseline(y + g.headerH / 2));
      ctx.letterSpacing = '0px';
    }
    const cols = monday ? ['M','T','W','T','F','S','S'] : ['S','M','T','W','T','F','S'];
    ctx.font = `500 ${g.dowText}px sans-serif`; ctx.textAlign = 'center'; ctx.fillStyle = mut;
    const dowY = baseline(y + g.headerH + g.dowH / 2);
    cols.forEach((d, idx) => ctx.fillText(d, x + g.colW * (idx + 0.5), dowY));
    const top = y + g.headerH + g.dowH;
    for (let d = 1; d <= dim; d++) {
      const slot = lead + d - 1, col = slot % 7, row = Math.floor(slot / 7);
      const isWeekend = monday ? (col >= 5) : (col === 0 || col === 6);
      const cx = x + g.colW * (col + 0.5), cy = top + g.rowH * (row + 0.5);
      ctx.font = `${d === today ? 700 : 500} ${g.dayText}px sans-serif`;
      if (d === today) { ctx.beginPath(); ctx.arc(cx, cy, Math.min(g.colW, g.rowH) * 0.42, 0, Math.PI * 2); ctx.fillStyle = acc; ctx.fill(); ctx.fillStyle = todayTxt; }
      else ctx.fillStyle = isWeekend ? wknd : txt;
      ctx.fillText(String(d), cx, baseline(cy));
    }
  } else if (layer.type === 'path') {
    const dStr = String(layer.d || '').trim();
    if (dStr && lastRenderStats.pathOps < VWGT2_LIMITS.maxTotalPathOps) {
      const opCount = (dStr.match(/[MLHVCSQTAZ]/gi) || []).length;
      lastRenderStats.pathOps += Math.min(VWGT2_LIMITS.maxPathOps, opCount);
      const vbW = Math.max(0.01, Number(layer.vbW) || 24);
      const vbH = Math.max(0.01, Number(layer.vbH) || 24);
      ctx.save();
      ctx.translate(x, y);
      ctx.scale(iw / vbW, ih / vbH);
      try {
        let p2d = new Path2D(dStr);
        const rule = layer.fillRule === 'evenodd' ? 'evenodd' : 'nonzero';
        // Wave 2A: boolean path operations (union/difference/intersect/xor) via local offscreen canvas.
        // NEVER call ctx.setTransform on the main canvas — render to an offscreen sized to (w*dpr, h*dpr),
        // combine ALL boolPaths, then fill using makeFillStyle and draw onto main ctx at (x, y).
        if (layer.boolOp && Array.isArray(layer.boolPaths) && layer.boolPaths.length > 0) {
          const boolOp = String(layer.boolOp).toLowerCase();
          const compositeMap = { union: 'source-over', difference: 'destination-out', intersect: 'source-in', xor: 'xor' };
          const dpr = (typeof window !== 'undefined' && window.devicePixelRatio) || 1;
          const offW = Math.max(1, Math.ceil(iw * dpr));
          const offH = Math.max(1, Math.ceil(ih * dpr));
          const off = typeof document !== 'undefined' ? document.createElement('canvas') : null;
          if (off) {
            off.width = offW; off.height = offH;
            const octx = off.getContext('2d');
            if (octx) {
              octx.scale(offW / vbW, offH / vbH);
              octx.fillStyle = '#000';
              octx.fill(p2d, rule);
              for (const bp of layer.boolPaths.slice(0, 8)) {
                try {
                  const bp2d = new Path2D(String(bp));
                  octx.globalCompositeOperation = compositeMap[boolOp] || 'source-over';
                  octx.fill(bp2d, rule);
                } catch {}
              }
              octx.globalCompositeOperation = 'source-over';
              // Fill the composited mask using makeFillStyle, then draw onto main ctx in viewBox coordinates
              // so zoom, DPR, translation, and rotation transforms stay intact.
              const fs = makeFillStyle(ctx, layer.fill, 0, 0, vbW, vbH, mergedGlobals);
              if (fs) {
                const fillCanvas = document.createElement('canvas');
                fillCanvas.width = offW; fillCanvas.height = offH;
                const fctx = fillCanvas.getContext('2d');
                if (fctx) {
                  fctx.drawImage(off, 0, 0);
                  fctx.globalCompositeOperation = 'source-in';
                  fctx.fillStyle = typeof fs === 'string' ? fs : '#000';
                  if (typeof fs !== 'string') {
                    const g = makeFillStyle(fctx, layer.fill, 0, 0, offW, offH, mergedGlobals);
                    if (g) fctx.fillStyle = g;
                  }
                  fctx.fillRect(0, 0, offW, offH);
                  ctx.drawImage(fillCanvas, 0, 0, vbW, vbH);
                }
              } else {
                ctx.drawImage(off, 0, 0, vbW, vbH);
              }
              ctx.restore();
              return;
            }
          }
        }
        // Wave 2A: trimStart/trimEnd via setLineDash path-length approximation.
        // trimStart/trimEnd are raw strings (may contain formulas like $bi(level)/100$) — evaluate at render time.
        const trimStart = Math.max(0, Math.min(1, parseFloat(evalTpl(String(layer.trimStart ?? '0'), mergedGlobals)) || 0));
        const trimEndRaw = layer.trimEnd != null ? parseFloat(evalTpl(String(layer.trimEnd), mergedGlobals)) : NaN;
        const trimEnd = Number.isFinite(trimEndRaw) ? Math.max(0, Math.min(1, trimEndRaw)) : NaN;
        const hasTrim = trimStart > 0 || (Number.isFinite(trimEnd) && trimEnd < 1);
        if (layer.clipMode === 'clear') {
          ctx.globalCompositeOperation = 'destination-out';
          ctx.fillStyle = '#000000'; ctx.fill(p2d, rule);
        } else {
          // Wave 2A: glowR/glowC on paths (stroke-only paths glow along stroke, filled paths glow along fill)
          const glowR = Number(layer.glowR) || 0;
          if (glowR > 0) {
            ctx.save();
            ctx.shadowColor = toCssColor(evalTpl(layer.glowC || '#38BDF8', mergedGlobals), '#38BDF8');
            const strokeOnly = (!layer.fill || layer.fill.mode === 'none') && layer.stroke && layer.stroke.w > 0;
            if (strokeOnly) {
              const avgSc = Math.max(0.01, ((iw / vbW) + (ih / vbH)) / 2);
              ctx.strokeStyle = ctx.shadowColor;
              ctx.lineWidth = layer.stroke.w / avgSc;
              ctx.lineCap = 'round'; ctx.lineJoin = 'round';
              ctx.shadowBlur = glowR * 2;
              ctx.stroke(p2d);
              ctx.shadowBlur = glowR;
              ctx.stroke(p2d);
            } else {
              ctx.shadowBlur = glowR * 2;
              ctx.fillStyle = ctx.shadowColor;
              ctx.fill(p2d, rule);
              ctx.shadowBlur = glowR;
              ctx.fill(p2d, rule);
            }
            ctx.restore();
          }
          applyShadow(ctx, layer.shadow, mergedGlobals);
          const fs = makeFillStyle(ctx, layer.fill, 0, 0, vbW, vbH, mergedGlobals);
          if (fs) { ctx.fillStyle = fs; ctx.fill(p2d, rule); }
          ctx.shadowBlur = 0;
          if (layer.stroke && layer.stroke.w > 0) {
            const avgSc = Math.max(0.01, ((iw / vbW) + (ih / vbH)) / 2);
            if (hasTrim) {
              // Approximate path length via sampling; setLineDash to show only [trimStart, trimEnd] segment
              const approxLen = Math.max(1, (vbW + vbH) * 2);
              const ts = trimStart;
              const te = Number.isFinite(trimEnd) ? Math.max(ts, trimEnd) : 1;
              const dashOn = (te - ts) * approxLen;
              const dashOff = approxLen - dashOn;
              ctx.setLineDash([dashOn / avgSc, dashOff / avgSc]);
              ctx.lineDashOffset = -ts * approxLen / avgSc;
            } else if (layer.stroke.dash > 0) {
              ctx.setLineDash([layer.stroke.dash / avgSc, (layer.stroke.gap || layer.stroke.dash) / avgSc]);
            }
            ctx.strokeStyle = toCssColor(evalTpl(layer.stroke.color || '#121417', mergedGlobals), '#121417');
            ctx.lineWidth = layer.stroke.w / avgSc;
            ctx.lineCap = 'round'; ctx.lineJoin = 'round';
            ctx.stroke(p2d);
            ctx.setLineDash([]);
            ctx.lineDashOffset = 0;
          }
        }
      } catch {}
      ctx.restore();
    }
  } else if (layer.type === 'repeat') {
    const items = resolveRepeatItemsWeb(layer, mergedGlobals);
    const ch = layer.children || [];
    if (!items.length && layer.empty) {
      // Empty state: render data-empty text
      const emptyLayer = { id: layer.id + '_empty', type: 'text', text: String(layer.empty), size: 12, color: '#626B7A', align: 'center', t: { anchor: 'c', w: 'match', h: 'match' } };
      drawLayer(ctx, emptyLayer, x, y, iw, ih, myTopId, mergedGlobals);
    } else if (items.length && ch.length) {
      const horiz = layer.dir === 'h', gap = layer.gap ?? 6, crossAlign = layer.align || 'start';
      const cols = Math.max(1, Math.min(6, Number(layer.cols) || 0));
      const tpl = ch.length === 1 ? ch[0] : { type: 'stack', dir: 'h', align: crossAlign, children: ch, t: { w: 'match', h: 'wrap' } };
      const isScrollable = !!layer.scroll && !horiz && cols <= 1;
      if (cols > 1) {
        // Grid layout: N columns
        const cellW = (iw - gap * (cols - 1)) / cols;
        let rowIdx = 0, colIdx = 0, rowY = y, rowH = 0;
        const rows = [];
        let curRow = [];
        for (let idx = 0; idx < items.length; idx++) {
          if (lastRenderStats.nodes >= VWGT2_LIMITS.maxNodes) break;
          const it = items[idx];
          const ig = buildRepeatItemGlobals(mergedGlobals, layer.itemVar, idx, it);
          const [cw, chh] = measureLayer(ctx, tpl, cellW, ih, ig);
          curRow.push({ ig, cw, chh, colIdx });
          rowH = Math.max(rowH, chh);
          colIdx++;
          if (colIdx >= cols || idx === items.length - 1) {
            rows.push({ items: curRow, rowH });
            curRow = []; colIdx = 0; rowH = 0;
          }
        }
        let cy = y;
        for (const row of rows) {
          let cx = x;
          for (const cell of row.items) {
            drawLayer(ctx, tpl, cx, cy, cell.cw, cell.chh, myTopId, cell.ig);
            cx += cell.cw + gap;
          }
          cy += row.rowH + gap;
        }
      } else {
        let totalContentH = 0;
        const measured = items.map((it, idx) => {
          const ig = buildRepeatItemGlobals(mergedGlobals, layer.itemVar, idx, it);
          const [cw, chh] = measureLayer(ctx, tpl, iw, ih, ig);
          if (isScrollable) totalContentH += chh + (idx > 0 ? gap : 0);
          return { ig, cw, chh };
        });
        const maxScroll = isScrollable ? Math.max(0, totalContentH - ih) : 0;
        const scrollOff = isScrollable ? Math.max(0, Math.min(maxScroll, simScrollOffsets[layer.id] || 0)) : 0;
        if (isScrollable) {
          simScrollOffsets[layer.id] = scrollOff;
          renderedScrollBoxes.push({ id: layer.id, x, y, w: iw, h: ih, maxScroll });
          ctx.save();
          ctx.beginPath(); ctx.rect(x, y, iw, ih); ctx.clip();
        }
        let cursor = (horiz ? x : y) - scrollOff;
        for (let idx = 0; idx < measured.length; idx++) {
          if (lastRenderStats.nodes >= VWGT2_LIMITS.maxNodes) break;
          const { ig, cw, chh } = measured[idx];
          let cx = horiz ? cursor : x, cy = horiz ? y : cursor;
          if (crossAlign === 'center') { if (horiz) cy = y + (ih - chh) / 2; else cx = x + (iw - cw) / 2; }
          else if (crossAlign === 'end') { if (horiz) cy = y + ih - chh; else cx = x + iw - cw; }
          if (!isScrollable || (cy + chh >= y - 2 && cy <= y + ih + 2)) {
            drawLayer(ctx, tpl, cx, cy, cw, chh, myTopId, ig);
          }
          cursor += (horiz ? cw : chh) + gap;
        }
        if (isScrollable) {
          if (maxScroll > 1) {
            const thumbH = Math.max(14, (ih / Math.max(ih + 1, totalContentH)) * ih);
            const thumbY = y + (scrollOff / maxScroll) * Math.max(0, ih - thumbH);
            ctx.fillStyle = 'rgba(100,116,139,0.42)';
            roundRectPath(ctx, x + iw - 3, thumbY, 2.5, thumbH, 1.5);
            ctx.fill();
          }
          ctx.restore();
        }
      }
    }
  } else if (layer.type === 'heatmap') {
    const cols = Math.max(2, Math.min(26, Number(layer.cols) || 12));
    const rows = Math.max(1, Math.min(7, Number(layer.rows) || 7));
    const total = cols * rows;
    const rawSrc = String(evalTpl(layer.source || '', mergedGlobals)).trim();
    const apiBound = rawSrc.toLowerCase().startsWith('api.');
    let vals = [];
    if (apiBound) {
      const arr = resolveApiRawNode(rawSrc.slice(4));
      if (Array.isArray(arr)) vals = arr.map(v => Math.max(0, parseInt(v, 10) || 0));
    } else if (rawSrc.includes(',')) {
      vals = rawSrc.split(',').map(v => Math.max(0, parseInt(v.trim(), 10) || 0));
    }
    vals = heatLevels(vals.slice(-total)); // time series run oldest -> newest: keep the latest
    const levels = [];
    for (let i = 0; i < total; i++) {
      if (vals.length) levels.push(vals[i % vals.length]);
      else if (apiBound) levels.push(0);
      else {
        const h = (((i * 37 + 11) ^ (i * 13)) & 0xFF);
        levels.push(h < 85 ? 0 : h < 145 ? 1 : h < 195 ? 2 : h < 232 ? 3 : 4);
      }
    }
    const gap = Number(layer.gap ?? 3);
    const cellW = Math.max(2, (iw - gap * (cols - 1)) / cols);
    const cellH = Math.max(2, (ih - gap * (rows - 1)) / rows);
    const cell = Math.min(cellW, cellH);
    const gridW = cell * cols + gap * (cols - 1), gridH = cell * rows + gap * (rows - 1);
    const sx0 = x + (iw - gridW) / 2, sy0 = y + (ih - gridH) / 2;
    const rad = Math.min(Number(layer.radius ?? 3), cell * 0.48);
    const emptyCol = toCssColor(evalTpl(layer.emptyColor || '#E5EAF2', mergedGlobals), '#E5EAF2');
    const accRaw = evalTpl(layer.accentColor || '#15803D', mergedGlobals);
    const alphas = [0, 0.28, 0.52, 0.78, 1];
    for (let c = 0; c < cols; c++) {
      for (let r = 0; r < rows; r++) {
        const lv = levels[c * rows + r];
        ctx.fillStyle = lv === 0 ? emptyCol : toCssColorAlpha(accRaw, alphas[lv]);
        roundRectPath(ctx, sx0 + c * (cell + gap), sy0 + r * (cell + gap), cell, cell, rad);
        ctx.fill();
      }
    }
  } else if (layer.type === 'qr') {
    const val = String(evalTpl(layer.value || 'https://vulcanlauncher.dev', mergedGlobals)).trim() || 'https://vulcanlauncher.dev';
    const qz = Math.max(0, Math.min(4, Number(layer.quietZone ?? 2)));
    const side = Math.max(8, Math.min(iw, ih));
    const qx = x + (iw - side) / 2, qy = y + (ih - side) / 2;
    const bgCol = toCssColor(evalTpl(layer.bg || '#FFFFFF', mergedGlobals), '#FFFFFF');
    const fgCol = toCssColor(evalTpl(layer.fg || '#14171D', mergedGlobals), '#14171D');
    roundRectPath(ctx, qx, qy, side, side, 6);
    ctx.fillStyle = bgCol; ctx.fill();
    if (typeof window !== 'undefined' && typeof window.qrcode === 'function') {
      try {
        const qr = window.qrcode(0, 'L');
        qr.addData(val.slice(0, 120), 'Byte');
        qr.make();
        const cnt = qr.getModuleCount();
        const cell = side / (cnt + qz * 2);
        ctx.fillStyle = fgCol;
        for (let r = 0; r < cnt; r++) {
          for (let c = 0; c < cnt; c++) {
            if (qr.isDark(r, c)) ctx.fillRect(qx + (c + qz) * cell, qy + (r + qz) * cell, cell + 0.35, cell + 0.35);
          }
        }
      } catch {}
    }
  } else if (layer.type === 'visualizer') {
    const n = Math.max(4, Math.min(48, Math.round(Number(layer.bars) || 18)));
    const floor = Math.max(0.02, Math.min(0.5, Number(layer.minH ?? 0.08)));
    const bins = Array.isArray(sim.audioFft) && sim.audioFft.length
      ? Array.from({ length: n }, (_, i) => {
          const si = Math.round((i / Math.max(1, n - 1)) * (sim.audioFft.length - 1));
          return Math.max(floor, Math.min(1, Number(sim.audioFft[si]) || floor));
        })
      : synthesizeAudioSpectrum(n, Date.now(), sim.mediaState === 'PLAYING', floor);
    const fillSpec = layer.fill || { mode: 'linear', color: '#38BDF8', endColor: '#818CF8', angle: 90 };
    const fs = makeFillStyle(ctx, fillSpec, x, y, iw, ih, mergedGlobals) || '#38BDF8';
    const gap = Math.max(0, Math.min(iw / (n * 2), Number(layer.gap ?? 3)));
    const rad = Math.max(0, Number(layer.radius ?? 3));
    const st = String(layer.style || 'bars').toLowerCase();
    if (st === 'radial') {
      const cx = x + iw / 2, cy = y + ih / 2;
      const maxR = Math.min(iw, ih) * 0.48, innerR = maxR * 0.48, span = Math.max(4, maxR - innerR);
      ctx.strokeStyle = fs;
      ctx.lineCap = 'round';
      ctx.lineWidth = Math.max(2, Math.min(12, ((2 * Math.PI * innerR) / n) * 0.52));
      for (let i = 0; i < n; i++) {
        const ang = -Math.PI / 2 + (i / n) * Math.PI * 2;
        const len = bins[i] * span;
        ctx.beginPath();
        ctx.moveTo(cx + Math.cos(ang) * innerR, cy + Math.sin(ang) * innerR);
        ctx.lineTo(cx + Math.cos(ang) * (innerR + len), cy + Math.sin(ang) * (innerR + len));
        ctx.stroke();
      }
    } else if (st === 'wave') {
      const step = iw / Math.max(1, n - 1);
      let prevX = x, prevY = y + ih - bins[0] * ih;
      ctx.beginPath();
      ctx.moveTo(x, y + ih);
      ctx.lineTo(prevX, prevY);
      for (let i = 1; i < n; i++) {
        const bx = x + i * step, by = y + ih - bins[i] * ih, midX = (prevX + bx) * 0.5;
        ctx.bezierCurveTo(midX, prevY, midX, by, bx, by);
        prevX = bx; prevY = by;
      }
      ctx.lineTo(x + iw, y + ih);
      ctx.closePath();
      ctx.fillStyle = fs;
      ctx.fill();
    } else if (st === 'mirror') {
      const barW = Math.max(1.5, (iw - gap * (n - 1)) / n);
      const midY = y + ih / 2;
      ctx.fillStyle = fs;
      for (let i = 0; i < n; i++) {
        const bh = Math.max(2, bins[i] * ih);
        roundRectPath(ctx, x + i * (barW + gap), midY - bh / 2, barW, bh, rad);
        ctx.fill();
      }
    } else {
      const barW = Math.max(1.5, (iw - gap * (n - 1)) / n);
      ctx.fillStyle = fs;
      for (let i = 0; i < n; i++) {
        const bh = Math.max(2, bins[i] * ih);
        roundRectPath(ctx, x + i * (barW + gap), y + ih - bh, barW, bh, rad);
        ctx.fill();
      }
    }
  } else if (layer.type === 'shader') {
    if (lastRenderStats.shaders < VWGT2_LIMITS.maxShaders && isKnownShaderName(layer.shader)) {
      lastRenderStats.shaders++;
      drawWebShaderLayer(ctx, layer, x, y, iw, ih, mergedGlobals);
    }
  } else if (layer.type === 'particles') {
    drawParticleLayer(ctx, layer, x, y, iw, ih, mergedGlobals);
  } else if (layer.type === 'overlap' || layer.type === 'komponent') {
    if (layer.clip) { roundRectPath(ctx, x, y, iw, ih, layer.clipRadius || 0); ctx.clip(); }
    const ch = layer.children || [];
    if (layer.type === 'overlap' && layer.pager) {
      const pages = ch.slice(0, VWGT2_LIMITS.maxPagerPages);
      if (pages.length === 1) {
        drawLayer(ctx, pages[0], x, y, iw, ih, myTopId, mergedGlobals);
      } else if (pages.length >= 2) {
        renderPagerPreview(ctx, layer, pages, x, y, iw, ih, myTopId, mergedGlobals);
      }
    } else for (let i = 0; i < ch.length; i++) {
      const c = ch[i];
      if ((c.type === 'shape' || c.type === 'path') && (c.clipMode === 'clip_next' || c.clipMode === 'clip_all') && i + 1 < ch.length) {
        const [cw, chh] = measureLayer(ctx, c, iw, ih, mergedGlobals);
        const [cx, cy] = computeAnchoredPos(c.t?.anchor || 'c', x, y, iw, ih, cw, chh, parseFloat(evalTpl(c.t?.x||'0', mergedGlobals))||0, parseFloat(evalTpl(c.t?.y||'0', mergedGlobals))||0);
        ctx.save();
        if (c.type === 'path' && c.d) {
          ctx.translate(cx, cy);
          ctx.scale(cw / Math.max(0.01, Number(c.vbW) || 24), chh / Math.max(0.01, Number(c.vbH) || 24));
          try { ctx.clip(new Path2D(c.d), c.fillRule === 'evenodd' ? 'evenodd' : 'nonzero'); } catch {}
          ctx.scale(Math.max(0.01, Number(c.vbW) || 24) / cw, Math.max(0.01, Number(c.vbH) || 24) / chh);
          ctx.translate(-cx, -cy);
        } else {
          buildShapePath(ctx, c, cx, cy, cw, chh, mergedGlobals); ctx.clip();
        }
        if (c.clipMode === 'clip_all') {
          for (let j = i + 1; j < ch.length; j++) drawLayer(ctx, ch[j], x, y, iw, ih, myTopId, mergedGlobals);
          ctx.restore(); break;
        } else {
          drawLayer(ctx, ch[++i], x, y, iw, ih, myTopId, mergedGlobals);
          ctx.restore();
        }
      } else {
        drawLayer(ctx, c, x, y, iw, ih, myTopId, mergedGlobals);
      }
    }
  } else if (layer.type === 'stack') {
    const horiz = layer.dir === 'h', gap = layer.gap ?? 6;
    const ch = (layer.children || []).filter(c => matchesWhenSize(c.t?.when, doc.w || widgetW || 336, doc.h || widgetH || 168));
    const crossAlign = layer.align || 'center';
    const wrap = !!layer.wrap;
    const cols = Math.max(1, Math.min(12, Number(layer.cols) || 0));
    const autoFit = Number(layer.autoFit) > 0 ? Number(layer.autoFit) : 0;
    const crossGap = (layer.crossGap != null && Number.isFinite(Number(layer.crossGap))) ? Number(layer.crossGap) : gap;

    // Grid layout: N columns or auto-fit
    if (cols > 1 || autoFit > 0) {
      const effectiveCols = cols > 1 ? cols : Math.max(1, Math.floor((iw + gap) / (autoFit + gap)));
      const cellW = (iw - gap * (effectiveCols - 1)) / effectiveCols;
      let cx = x, cy = y, rowH = 0, colIdx = 0;
      for (let i = 0; i < ch.length; i++) {
        if (lastRenderStats.nodes >= VWGT2_LIMITS.maxNodes) break;
        const [cw, chh] = measureLayer(ctx, ch[i], cellW, ih, mergedGlobals);
        if (colIdx >= effectiveCols) { cx = x; cy += rowH + crossGap; rowH = 0; colIdx = 0; }
        drawLayer(ctx, ch[i], cx, cy, Math.min(cw, cellW), chh, myTopId, mergedGlobals);
        rowH = Math.max(rowH, chh);
        cx += cellW + gap;
        colIdx++;
      }
      ctx.restore();
      return;
    }

    // Flex-wrap layout — two-pass: first group children into lines and finalize each line's cross size,
    // then draw with cross-axis alignment using each line's finalized cross size.
    if (wrap) {
      const mainAvail = horiz ? iw : ih;
      // Pass 1: group children into lines
      const lines = [];
      let curLine = [];
      let curMain = 0, curCross = 0;
      for (let i = 0; i < ch.length; i++) {
        const [cw, chh] = measureLayer(ctx, ch[i], iw, ih, mergedGlobals);
        const childMain = horiz ? cw : chh;
        const childCross = horiz ? chh : cw;
        if (curMain > 0 && curMain + childMain > mainAvail) {
          lines.push({ items: curLine, crossSize: curCross, mainSize: curMain });
          curLine = [];
          curMain = 0;
          curCross = 0;
        }
        curLine.push({ idx: i, cw, chh });
        curMain += childMain + (curLine.length > 1 ? gap : 0);
        curCross = Math.max(curCross, childCross);
      }
      if (curLine.length > 0) lines.push({ items: curLine, crossSize: curCross, mainSize: curMain });
      // Pass 2: draw each line with finalized cross size
      let cursorCross = horiz ? y : x;
      for (const line of lines) {
        let cursorMain = horiz ? x : y;
        for (const item of line.items) {
          if (lastRenderStats.nodes >= VWGT2_LIMITS.maxNodes) break;
          const childMain = horiz ? item.cw : item.chh;
          const childCross = horiz ? item.chh : item.cw;
          let cx = horiz ? cursorMain : cursorCross;
          let cy = horiz ? cursorCross : cursorMain;
          if (crossAlign === 'center') { if (horiz) cy += (line.crossSize - childCross) / 2; else cx += (line.crossSize - childCross) / 2; }
          else if (crossAlign === 'end') { if (horiz) cy += line.crossSize - childCross; else cx += line.crossSize - childCross; }
          drawLayer(ctx, ch[item.idx], cx, cy, item.cw, item.chh, myTopId, mergedGlobals);
          cursorMain += childMain + gap;
        }
        cursorCross += line.crossSize + crossGap;
      }
      ctx.restore();
      return;
    }

    const totalGrow = ch.reduce((s, c) => s + Math.max(0, Number(c.t?.grow) || 0), 0);
    let sizes;
    if (totalGrow > 0 && layer.dist !== 'equal') {
      const fixed = ch.map(c => (Number(c.t?.grow) || 0) > 0 ? [0, 0] : measureLayer(ctx, c, iw, ih, mergedGlobals));
      const usedMain = fixed.reduce((s, [cw, chh]) => s + (horiz ? cw : chh), 0) + gap * Math.max(0, ch.length - 1);
      const availMain = Math.max(0, (horiz ? iw : ih) - usedMain);
      sizes = ch.map((c, idx) => {
        const g = Number(c.t?.grow) || 0;
        if (g > 0) {
          const share = Math.max(1, availMain * (g / totalGrow));
          if (horiz) { const [, chh] = measureLayer(ctx, c, share, ih, mergedGlobals); return [share, chh]; }
          else { const [cw] = measureLayer(ctx, c, iw, share, mergedGlobals); return [cw, share]; }
        }
        return fixed[idx];
      });
    } else if (layer.dist === 'equal' && ch.length > 0) {
      sizes = ch.map(() => horiz ? [(iw - gap * (ch.length - 1)) / ch.length, ih] : [iw, (ih - gap * (ch.length - 1)) / ch.length]);
    } else {
      sizes = ch.map(c => measureLayer(ctx, c, iw, ih, mergedGlobals));
    }
    const totalMain = sizes.reduce((s, [cw, chh], i) => s + (horiz ? cw : chh) + (i > 0 ? gap : 0), 0);
    const extraGap = (layer.dist === 'between' && ch.length > 1) ? Math.max(0, ((horiz ? iw : ih) - totalMain) / (ch.length - 1)) : 0;
    let cursor = horiz ? x : y;
    for (let i = 0; i < ch.length; i++) {
      const [cw, chh] = sizes[i];
      let cx = horiz ? cursor : x, cy = horiz ? y : cursor;
      if (crossAlign === 'center') { if (horiz) cy = y + (ih - chh) / 2; else cx = x + (iw - cw) / 2; }
      else if (crossAlign === 'end') { if (horiz) cy = y + ih - chh; else cx = x + iw - cw; }
      drawLayer(ctx, ch[i], cx, cy, cw, chh, myTopId, mergedGlobals);
      cursor += (horiz ? cw : chh) + gap + extraGap;
    }
  }
  ctx.restore();
}

function toBase64Url(bytes) {
  let bin = ''; for (const b of bytes) bin += String.fromCharCode(b);
  return btoa(bin).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}
function fromBase64Url(str) {
  const b64 = str.replace(/-/g, '+').replace(/_/g, '/') + '==='.slice((str.length + 3) % 4);
  const bin = atob(b64), arr = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) arr[i] = bin.charCodeAt(i);
  return arr;
}
async function gzipBytes(bytes) {
  const cs = new CompressionStream('gzip'), w = cs.writable.getWriter();
  w.write(bytes); w.close();
  return new Uint8Array(await new Response(cs.readable).arrayBuffer());
}
// Strict cap on decompressed payload size to stop gzip/ZIP decompression bombs.
const MAX_DECOMPRESSED_BYTES = 1024 * 1024; // 1 MiB
const MAX_ZIP_ENTRIES = 512;
// Read a DecompressionStream to completion, throwing as soon as the output exceeds `limit` bytes.
async function readDecompressedLimited(readable, limit) {
  const reader = readable.getReader();
  const chunks = [];
  let total = 0;
  try {
    for (;;) {
      const { done, value } = await reader.read();
      if (done) break;
      total += value.byteLength;
      if (total > limit) {
        await reader.cancel();
        throw new Error(`Decompressed payload exceeds ${limit} byte limit`);
      }
      chunks.push(value);
    }
  } finally {
    reader.releaseLock();
  }
  const out = new Uint8Array(total);
  let off = 0;
  for (const c of chunks) { out.set(c, off); off += c.byteLength; }
  return out;
}
async function gunzipBytes(bytes) {
  const ds = new DecompressionStream('gzip'), w = ds.writable.getWriter();
  Promise.allSettled([w.write(bytes), w.close()]);
  return readDecompressedLimited(ds.readable, MAX_DECOMPRESSED_BYTES);
}
async function encodeDocPayload(widgetDoc) {
  const raw = new TextEncoder().encode(JSON.stringify(widgetDoc));
  try {
    const gz = await gzipBytes(raw);
    return toBase64Url(gz.length < raw.length ? gz : raw);
  } catch {
    return toBase64Url(raw);
  }
}
async function decodeWidgetPayload(rawInput) {
  const trimmed = String(rawInput || '').trim();
  if (!trimmed) throw new Error('Empty input');
  const linkMatch = trimmed.match(/(?:^|[#?&])[wc]=([A-Za-z0-9_-]{8,})/);
  if (linkMatch) {
    const payload = linkMatch[1];
    // Cap the encoded payload length before decoding to stop memory-exhaustion via huge base64 strings.
    // 1 MiB decompressed cap means the base64url encoding is at most ~1.4 MB; allow 2 MB encoded to be safe.
    if (payload.length > 2 * 1024 * 1024) throw new Error('Payload too large');
    const bytes = fromBase64Url(payload);
    const isGzip = bytes.length >= 2 && bytes[0] === 0x1f && bytes[1] === 0x8b;
    const text = new TextDecoder().decode(isGzip ? await gunzipBytes(bytes) : bytes);
    return JSON.parse(text);
  }
  const stripped = trimmed.replace(/^```(?:json)?\s*/i, '').replace(/\s*```$/i, '').trim();
  const firstBrace = stripped.indexOf('{');
  const lastBrace = stripped.lastIndexOf('}');
  const candidate = firstBrace >= 0 && lastBrace > firstBrace ? stripped.slice(firstBrace, lastBrace + 1) : stripped;
  return JSON.parse(candidate);
}

// ---- Import Validation, API Blueprint Handoff, Compact QR & Zero-Dependency .vwgt ZIP ----
function detectUsedApis(widgetDoc) {
  const str = JSON.stringify(widgetDoc || {});
  const ids = new Set();
  for (const m of str.matchAll(/api(?:_len|_age|_sum|_avg|_min|_max|_join|_find|_count_where)?\s*\(\s*(?:["']([A-Za-z0-9_-]+)["']|([A-Za-z0-9_-]+))/gi)) {
    const id = (m[1] || m[2] || '').trim().toLowerCase();
    if (id) ids.add(id);
  }
  for (const m of str.matchAll(/(?:\{\{\s*|"(?:source|value|text)"\s*:\s*")api\.([A-Za-z0-9_-]+)/gi)) {
    if (m[1]) ids.add(m[1].trim().toLowerCase());
  }
  for (const m of str.matchAll(/"type"\s*:\s*"api_call"[^}]*"target"\s*:\s*"([A-Za-z0-9_-]+)"/gi)) {
    ids.add(m[1].trim().toLowerCase());
  }
  return [...ids];
}

function prepareExportDoc(widgetDoc, compact = false) {
  const clone = JSON.parse(JSON.stringify(widgetDoc || doc));
  // Attach non-secret API blueprints so Android pre-fills URL/method/body/LAN (NEVER secret header values!)
  const used = detectUsedApis(clone);
  if (used.length > 0) {
    const existingSpecs = Array.isArray(clone.apiSpecs) ? clone.apiSpecs : [];
    const specs = [];
    for (const id of used) {
      const declared = existingSpecs.find(s => String(s.id || '').toLowerCase() === id);
      const live = apiConns.find(c => c.id.toLowerCase() === id);
      if (declared) {
        specs.push(declared);
      } else if (live) {
        specs.push({
          id: live.id,
          name: live.name,
          url: live.url,
          method: live.method || 'GET',
          ...(live.body ? { body: live.body } : {}),
          ...(live.allowLocalLan ? { allowLocalLan: true } : {}),
          headerNames: (live.headers || []).map(h => h.k).filter(Boolean)
        });
      }
    }
    if (specs.length > 0) clone.apiSpecs = specs;
  }
  // Preview samples stay in Studio; the phone fetches the real data.
  if (Array.isArray(clone.apiSpecs)) clone.apiSpecs = clone.apiSpecs.map(({ sample, ...blueprint }) => blueprint);
  if (compact) {
    const strip = (node) => {
      if (!node || typeof node !== 'object') return;
      delete node.role; delete node.blockKind;
      if (Array.isArray(node.children)) node.children.forEach(strip);
    };
    strip(clone.root);
  }
  return clone;
}

function importKustomPresetJson(obj, bundledFonts = {}) {
  const info = obj.preset_info || {};
  const rootObj = obj.preset_root;
  if (!rootObj || typeof rootObj !== 'object') throw new Error('Missing preset_root in Kustom preset');
  const fontByFamily = new Map();
  const fontLookup = new Map();
  const usedFonts = new Set();
  for (const [rawName, val] of Object.entries(bundledFonts || {})) {
    const cleanB64 = val instanceof Uint8Array ? bytesToBase64(val) : normalizeFontBase64(val);
    if (!cleanB64) continue;
    const decLen = base64DecodedBytes(cleanB64);
    if (decLen <= 0 || decLen > VWGT2_LIMITS.maxFontBytes) continue;
    const fileName = String(rawName).split(/[\\/]/).pop().trim();
    const stem = fileName.replace(/\.(ttf|otf|ttc)$/i, '');
    const fam = sanitizeFontFamily(stem);
    if (!fam) continue;
    const entry = fontByFamily.get(fam) || { fam, b64: cleanB64, bytes: decLen };
    fontByFamily.set(fam, entry);
    if (!fontLookup.has(fileName.toLowerCase())) fontLookup.set(fileName.toLowerCase(), entry);
    if (!fontLookup.has(stem.toLowerCase())) fontLookup.set(stem.toLowerCase(), entry);
    if (!fontLookup.has(fam.toLowerCase())) fontLookup.set(fam.toLowerCase(), entry);
  }
  const resolveBundledFont = (raw) => {
    const s = String(raw || '').trim();
    if (!s || !fontByFamily.size) return null;
    const fn = s.split(/[\\/]/).pop().trim();
    const stem = fn.replace(/\.(ttf|otf|ttc)$/i, '');
    const hit = fontLookup.get(fn.toLowerCase()) || fontLookup.get(stem.toLowerCase()) || fontLookup.get(sanitizeFontFamily(stem).toLowerCase());
    if (!hit) return null;
    usedFonts.add(hit.fam);
    return hit.fam;
  };
  const title = String(info.title || info.name || 'Imported Kustom').slice(0, 48);
  const rawW = Number(info.width) > 40 ? Number(info.width) : 720;
  const rawH = Number(info.height) > 40 ? Number(info.height) : 360;
  const xScreens = Math.max(1, Math.min(9, Number(info.xscreens) || 1));
  const isWp = xScreens > 1 || (rawH / rawW >= 1.45) || String(info.type || '').toUpperCase() === 'KLWP';
  const targetW = isWp ? 360 : 320;
  const scale = Math.max(0.2, Math.min(2.0, targetW / rawW));
  const targetH = Math.max(60, Math.min(1200, Math.round(rawH * scale)));
  const anchorMap = { TOPLEFT:'tl', TOP:'tc', TOPCENTER:'tc', TOPRIGHT:'tr', CENTERLEFT:'cl', LEFT:'cl', CENTERRIGHT:'cr', RIGHT:'cr', BOTTOMLEFT:'bl', BOTTOM:'bc', BOTTOMCENTER:'bc', BOTTOMRIGHT:'br', CENTER:'c' };
  const globals = [];
  if (rootObj.globals && typeof rootObj.globals === 'object') {
    for (const [k, g] of Object.entries(rootObj.globals)) {
      if (!g || globals.length >= 48) continue;
      const tMap = { COLOR:'color', SWITCH:'switch', NUMBER:'number', LIST:'list', FONT:'font', BITMAP:'image' };
      const type = tMap[String(g.type || '').toUpperCase()] || 'text';
      const rawVal = String(g.value ?? '');
      const val = type === 'switch' ? (rawVal === '1' || rawVal.toLowerCase() === 'true' ? 'true' : 'false')
        : type === 'font' ? (resolveBundledFont(rawVal) || rawVal)
        : rawVal;
      globals.push({ name: String(g.index || k).toLowerCase().replace(/[^a-z0-9_-]/g, ''), type, label: String(g.title || k), value: val, options: g.list_entries ? String(g.list_entries).split(',').map(s => s.trim()).filter(Boolean) : [] });
    }
  }
  let count = 0;
  const mapModule = (m, depth) => {
    if (!m || depth > 12 || count >= 250) return null;
    count++;
    const type = String(m.internal_type || '');
    const f = m.internal_formulas || {};
    const t = {
      anchor: anchorMap[String(m.position_anchor || 'CENTER').toUpperCase()] || 'c',
      x: f.position_offset_x || String(Math.round((Number(m.position_offset_x) || 0) * scale)),
      y: f.position_offset_y || String(Math.round((Number(m.position_offset_y) || 0) * scale)),
      rot: f.text_rotate_offset || f.shape_rotate_offset || String(Number(m.text_rotate_offset ?? m.shape_rotate_offset ?? 0)),
      alpha: f.paint_alpha || String(m.paint_alpha ?? 100),
      vis: f.config_visible || (['NEVER','REMOVE'].includes(String(m.config_visible || '').toUpperCase()) ? '0' : '1'),
      w: 'wrap', h: 'wrap'
    };
    const id = 'kw_' + count;
    const name = String(m.internal_title || type || 'Layer').slice(0, 36);
    if (type === 'OverlapLayerModule') {
      return { id, name, type: 'overlap', t, children: (m.viewgroup_items || []).map(c => mapModule(c, depth + 1)).filter(Boolean) };
    }
    if (type === 'StackLayerModule') {
      const stk = String(m.config_stacking || 'VERTICAL_CENTER').toUpperCase();
      return { id, name, type: 'stack', t, dir: stk.startsWith('HORIZONTAL') ? 'h' : 'v', gap: Math.round((Number(m.config_margin) || 6) * scale), children: (m.viewgroup_items || []).map(c => mapModule(c, depth + 1)).filter(Boolean) };
    }
    if (type === 'KomponentModule') {
      return { id, name, type: 'komponent', t, globals: [], children: (m.viewgroup_items || []).map(c => mapModule(c, depth + 1)).filter(Boolean) };
    }
    if (type === 'TextModule' || type === 'CurvedTextModule') {
      const rawFont = (f.text_family && String(f.text_family).trim()) || String(m.text_family || '');
      const font = (rawFont.startsWith('$') || rawFont.includes('{{')) ? rawFont
        : (resolveBundledFont(rawFont) || resolveCompiledFontFamily(rawFont, []));
      return { id, name, type: 'text', t, text: String(m.text_expression ?? ''), font, size: Math.max(7, Math.round((Number(m.text_size) || 24) * scale)), color: f.paint_color || String(m.paint_color || '#FFFFFF'), align: String(m.text_align || 'LEFT').toLowerCase() };
    }
    if (type === 'ShapeModule') {
      const sk = String(m.shape_type || 'RECT').toUpperCase();
      const wDp = Math.max(2, Math.round((Number(m.shape_width) || 120) * scale));
      const hDp = (sk === 'SQUARE' || sk === 'CIRCLE') ? wDp : Math.max(2, Math.round((Number(m.shape_height ?? m.shape_width ?? 120)) * scale));
      const rDp = Math.round((Number(m.shape_corners) || 0) * scale);
      const kind = sk === 'CIRCLE' ? 'circle' : sk === 'OVAL' ? 'oval' : sk === 'TRIANGLE' ? 'triangle' : sk === 'ARC' ? 'arc' : (rDp > 0 ? 'round_rect' : 'rect');
      return { id, name, type: 'shape', t: { ...t, w: String(wDp), h: String(hDp) }, kind, radius: rDp, fill: { mode: 'solid', color: f.paint_color || String(m.paint_color || '#E5EAF2') } };
    }
    if (type === 'ProgressModule') {
      const sz = Math.max(16, Math.round((Number(m.progress_size) || 180) * scale));
      const th = Math.max(2, Math.round((Number(m.progress_height) || 12) * scale));
      const isRing = String(m.progress_style || '').toUpperCase() === 'CIRCULAR';
      const pMap = { BATTERY:'$bi(level)$', MUSIC:'$mi(percent)$', VOLUME:'$si(vol)$', TIME:'$dp(day)$' };
      return { id, name, type: 'progress', t: { ...t, w: String(sz), h: String(isRing ? sz : th) }, kind: isRing ? 'ring' : 'linear', value: f.progress_level || String(m.progress_level ?? pMap[String(m.progress_progress || 'BATTERY').toUpperCase()] ?? 50), min: String(m.progress_min ?? 0), max: String(m.progress_max ?? 100), thickness: th, fill: String(m.color_fgcolor || '#2563EB'), track: String(m.color_bgcolor || '#33000000') };
    }
    return null;
  };
  const children = (rootObj.viewgroup_items || []).map(c => mapModule(c, 1)).filter(Boolean);
  const embeddedFonts = {};
  let fontTotal = 0, fontCnt = 0;
  const orderedFonts = [...[...usedFonts].map(f => fontByFamily.get(f)), ...[...fontByFamily.values()].filter(e => !usedFonts.has(e.fam))].filter(Boolean);
  for (const e of orderedFonts) {
    if (fontCnt >= VWGT2_LIMITS.maxFonts) break;
    if (e.bytes > VWGT2_LIMITS.maxFontBytes || fontTotal + e.bytes > VWGT2_LIMITS.maxTotalFontBytes) continue;
    embeddedFonts[e.fam] = e.b64;
    fontTotal += e.bytes;
    fontCnt++;
  }
  return {
    format: 'vwgt', v: 2,
    id: 'kw_' + title.toLowerCase().replace(/[^a-z0-9]+/g, '_').slice(0, 28),
    name: title, author: String(info.author || '').slice(0, 48),
    description: String(info.description || (isWp ? 'Imported from KLWP' : 'Imported from KWGT')).slice(0, 160),
    category: isWp ? 'Wallpaper' : 'Imported',
    kind: isWp ? 'wallpaper' : 'widget',
    screens: isWp ? xScreens : 1,
    defaultScreen: (isWp && xScreens >= 3) ? Math.ceil(xScreens / 2) : 1,
    w: targetW, h: targetH, scaleMode: isWp ? 'fill' : 'fit',
    bg: { fill: { mode: rootObj.background_color ? 'solid' : 'none', color: rootObj.background_color || '#00000000' }, radius: isWp ? 0 : 20, pad: 0 },
    globals,
    ...(fontCnt > 0 ? { fonts: embeddedFonts } : {}),
    root: { id: 'root', name: 'Root', type: 'overlap', t: { anchor: 'c', w: 'match', h: 'match' }, children },
    rootTouch: { type: 'none' }
  };
}

function parseSceneConfig(raw, fallbackColor, fallbackDur, fallbackFps, fallbackBattery) {
  if (!raw) return null;
  let ripple = false, color = '', dur = 750, fps = null, battery = null;
  if (typeof raw === 'string') {
    const s = raw.trim().toLowerCase();
    ripple = s === 'ripple' || s === 'pulse' || s === 'true' || s === '1';
    color = String(fallbackColor || '').trim();
    const d = parseInt(fallbackDur, 10);
    if (Number.isFinite(d)) dur = d;
  } else if (typeof raw === 'object') {
    ripple = !!raw.ripple;
    color = String(raw.color || fallbackColor || '').trim();
    const d = parseInt(raw.durationMs ?? fallbackDur, 10);
    if (Number.isFinite(d)) dur = d;
    if (raw.fps != null) fps = raw.fps;
    if (raw.battery != null) battery = raw.battery;
  }
  // Wave 2A SceneConfig: fps (clamped 10..60, default 30) and battery mode
  const fpsRaw = parseInt(fps ?? fallbackFps, 10);
  const fpsVal = Number.isFinite(fpsRaw) ? Math.max(10, Math.min(60, fpsRaw)) : null;
  const batteryRaw = String(battery ?? fallbackBattery ?? '').trim().toLowerCase();
  const batteryVal = ['auto','eco','full'].includes(batteryRaw) ? batteryRaw : null;
  if (!ripple && fpsVal == null && batteryVal == null) return null;
  dur = Math.max(250, Math.min(2000, dur || 750));
  return {
    ...(ripple ? { ripple: true } : {}),
    ...(color ? { color } : {}),
    ...(dur !== 750 ? { durationMs: dur } : {}),
    ...(fpsVal != null && fpsVal !== 30 ? { fps: fpsVal } : {}),
    ...(batteryVal ? { battery: batteryVal } : {})
  };
}

function validateImportedDoc(parsed, bundledFonts) {
  if (parsed && typeof parsed === 'object' && parsed.preset_root) {
    parsed = importKustomPresetJson(parsed, bundledFonts);
  }
  if (!parsed || typeof parsed !== 'object' || !parsed.root || typeof parsed.root !== 'object') {
    throw new Error('Not a valid Alloy vwgt document');
  }
  if (measureDocBytesWithoutFonts(parsed) > VWGT2_LIMITS.hardBytes) throw new Error('Widget exceeds 256 KB limit');
  if (parsed.fonts && typeof parsed.fonts === 'object' && !Array.isArray(parsed.fonts)) {
    const cleanFonts = {};
    const entries = Object.entries(parsed.fonts);
    if (entries.length > VWGT2_LIMITS.maxFonts) throw new Error(`Widget exceeds ${VWGT2_LIMITS.maxFonts}-font limit`);
    let totalFontBytes = 0;
    for (const [k, v] of entries) {
      const fam = sanitizeFontFamily(k);
      if (!fam) continue;
      const clean = normalizeFontBase64(v);
      if (!clean) continue;
      const decLen = base64DecodedBytes(clean);
      if (decLen > VWGT2_LIMITS.maxFontBytes) throw new Error(`Font "${fam}" exceeds ${(VWGT2_LIMITS.maxFontBytes / 1024).toFixed(0)} KB cap`);
      totalFontBytes += decLen;
      if (totalFontBytes > VWGT2_LIMITS.maxTotalFontBytes) throw new Error(`Total embedded fonts exceed ${(VWGT2_LIMITS.maxTotalFontBytes / 1024 / 1024).toFixed(0)} MB cap`);
      cleanFonts[fam] = clean;
    }
    if (Object.keys(cleanFonts).length > 0) parsed.fonts = cleanFonts;
    else delete parsed.fonts;
  }
  let count = 0, shaderCount = 0, particleLayerCount = 0;
  function check(node, depth) {
    if (depth > VWGT2_LIMITS.maxDepth) throw new Error('Layer tree exceeds max depth (12)');
    count++;
    if (count > VWGT2_LIMITS.maxNodes) throw new Error('Widget exceeds 250 layers limit');
    if (node.type === 'shader') {
      shaderCount++;
      if (shaderCount > VWGT2_LIMITS.maxShaders) throw new Error(`Widget exceeds ${VWGT2_LIMITS.maxShaders} GPU shader layer limit`);
      node.shader = normalizeShaderName(node.shader);
    }
    if (node.type === 'particles') {
      particleLayerCount++;
      if (particleLayerCount > VWGT_MAX_PARTICLE_LAYERS) throw new Error(`Widget exceeds ${VWGT_MAX_PARTICLE_LAYERS} particle layer limit`);
      node.emitter = normalizeParticleEmitter(node.emitter);
      node.count = clampParticleCount(node.count ?? 48);
      node.shape = normalizeParticleShape(node.shape);
      node.touchReact = normalizeParticleTouch(node.touchReact ?? (typeof node.touch === 'string' ? node.touch : undefined));
      if (typeof node.touch === 'string') delete node.touch;
    }
    if (node.children != null && !Array.isArray(node.children)) node.children = [];
    if (node.type === 'overlap' && node.pager) {
      node.interval = parsePagerInterval(null, node.interval);
      const tr = parsePagerTransition(node.transition);
      if (tr !== 'fade') node.transition = tr; else delete node.transition;
      if (Array.isArray(node.children) && node.children.length > VWGT2_LIMITS.maxPagerPages) {
        node.children = node.children.slice(0, VWGT2_LIMITS.maxPagerPages);
      }
    }
    if (Array.isArray(node.children)) node.children.forEach(c => check(c, depth + 1));
  }
  check(parsed.root, 0);
  if (parsed.scene !== undefined) {
    const normScene = parseSceneConfig(parsed.scene);
    if (normScene) parsed.scene = normScene;
    else delete parsed.scene;
  }
  if (!Array.isArray(parsed.globals)) parsed.globals = [];
  if (Array.isArray(parsed.apiSpecs)) {
    for (const bp of parsed.apiSpecs) {
      if (!bp?.id) continue;
      if (!apiConns.some(c => c.id.toLowerCase() === String(bp.id).toLowerCase())) {
        apiConns.push({
          id: String(bp.id).toLowerCase(),
          name: bp.name || bp.id,
          method: bp.method || 'GET',
          url: bp.url || '',
          headers: (bp.headerNames || []).map(k => ({ k, v: '' })),
          body: bp.body || '',
          // NEVER auto-trust allowLocalLan from an untrusted imported doc — force false.
          // The user must explicitly opt in per-connection in the Studio UI.
          allowLocalLan: false,
          data: {},
          status: 'sample',
          updatedAt: Date.now()
        });
      }
    }
  }
  return parsed;
}

// Zero-dependency .vwgt ZIP writer (Store method + CRC32) & reader (Store + Deflate via DecompressionStream)
const CRC32_TABLE = (() => {
  const t = new Uint32Array(256);
  for (let i = 0; i < 256; i++) {
    let c = i;
    for (let k = 0; k < 8; k++) c = (c & 1) ? (0xEDB88320 ^ (c >>> 1)) : (c >>> 1);
    t[i] = c >>> 0;
  }
  return t;
})();
function crc32Bytes(bytes) {
  let c = 0xFFFFFFFF;
  for (let i = 0; i < bytes.length; i++) c = CRC32_TABLE[(c ^ bytes[i]) & 0xFF] ^ (c >>> 8);
  return (c ^ 0xFFFFFFFF) >>> 0;
}
function buildVwgtZipBytes(jsonText) {
  const nameBytes = new TextEncoder().encode('widget.json');
  const data = new TextEncoder().encode(jsonText);
  const crc = crc32Bytes(data);
  const localLen = 30 + nameBytes.length;
  const cdLen = 46 + nameBytes.length;
  const out = new Uint8Array(localLen + data.length + cdLen + 22);
  const dv = new DataView(out.buffer);
  // Local file header
  dv.setUint32(0, 0x04034B50, true); dv.setUint16(4, 20, true); dv.setUint16(8, 0, true);
  dv.setUint32(14, crc, true); dv.setUint32(18, data.length, true); dv.setUint32(22, data.length, true);
  dv.setUint16(26, nameBytes.length, true); out.set(nameBytes, 30); out.set(data, localLen);
  // Central directory
  const cdOff = localLen + data.length;
  dv.setUint32(cdOff, 0x02014B50, true); dv.setUint16(cdOff+4, 20, true); dv.setUint16(cdOff+6, 20, true);
  dv.setUint32(cdOff+16, crc, true); dv.setUint32(cdOff+20, data.length, true); dv.setUint32(cdOff+24, data.length, true);
  dv.setUint16(cdOff+28, nameBytes.length, true); out.set(nameBytes, cdOff + 46);
  // End of central directory
  const eocd = cdOff + cdLen;
  dv.setUint32(eocd, 0x06054B50, true); dv.setUint16(eocd+8, 1, true); dv.setUint16(eocd+10, 1, true);
  dv.setUint32(eocd+12, cdLen, true); dv.setUint32(eocd+16, cdOff, true);
  return out;
}
async function inflateZipEntry(method, compData, limit = MAX_DECOMPRESSED_BYTES) {
  if (method === 0) {
    if (compData.length > limit) throw new Error(`ZIP entry exceeds ${limit} byte limit`);
    return compData;
  }
  if (method === 8 && typeof DecompressionStream === 'function') {
    const ds = new DecompressionStream('deflate-raw'), w = ds.writable.getWriter();
    Promise.allSettled([w.write(compData), w.close()]);
    return readDecompressedLimited(ds.readable, limit);
  }
  throw new Error('Unsupported ZIP compression method ' + method);
}
async function extractZipPackageFromBytes(bytes) {
  const dv = new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength);
  const dec = new TextDecoder();
  let jsonText = null;
  const fonts = {};
  const isWidgetJson = (name) => name === 'widget.json' || name.endsWith('/widget.json') || name === 'preset.json' || name.endsWith('/preset.json');
  const processEntry = async (nameRaw, method, compData) => {
    const name = nameRaw.replace(/\\/g, '/').replace(/^\/+/, '');
    if (name.includes('..')) return;
    if (isWidgetJson(name)) {
      // Cap decompressed widget.json at 1 MiB to stop ZIP bombs.
      jsonText = dec.decode(await inflateZipEntry(method, compData, MAX_DECOMPRESSED_BYTES));
    } else if (/^fonts\/.+\.(ttf|otf|ttc)$/i.test(name) && compData.length <= 2 * 1024 * 1024) {
      try {
        const raw = await inflateZipEntry(method, compData, VWGT2_LIMITS.maxFontBytes);
        if (raw.length > 0 && raw.length <= VWGT2_LIMITS.maxFontBytes) {
          fonts[name.split('/').pop()] = raw;
        }
      } catch {}
    }
  };

  // Prefer the Central Directory (handles Java ZipOutputStream data descriptors where local compSize = 0).
  let eocd = -1;
  const minEocd = Math.max(0, bytes.length - 65557);
  for (let i = bytes.length - 22; i >= minEocd; i--) {
    if (dv.getUint32(i, true) === 0x06054B50) {
      const commentLen = dv.getUint16(i + 20, true);
      if (i + 22 + commentLen <= bytes.length) { eocd = i; break; }
    }
  }
  if (eocd >= 0) {
    const totalEntries = dv.getUint16(eocd + 10, true);
    const cdSize = dv.getUint32(eocd + 12, true);
    const cdOffset = dv.getUint32(eocd + 16, true);
    if (totalEntries > MAX_ZIP_ENTRIES) throw new Error(`ZIP archive exceeds ${MAX_ZIP_ENTRIES} entry limit`);
    if (cdOffset <= bytes.length && cdSize <= bytes.length) {
      let cdOff = cdOffset, entryCount = 0;
      for (let idx = 0; idx < totalEntries; idx++) {
        if (cdOff + 46 > bytes.length || dv.getUint32(cdOff, true) !== 0x02014B50) break;
        if (++entryCount > MAX_ZIP_ENTRIES) throw new Error(`ZIP archive exceeds ${MAX_ZIP_ENTRIES} entry limit`);
        const cdMethod = dv.getUint16(cdOff + 10, true);
        const cdCompSize = dv.getUint32(cdOff + 20, true);
        const cdUncompSize = dv.getUint32(cdOff + 24, true);
        const cdNameLen = dv.getUint16(cdOff + 28, true);
        const cdExtraLen = dv.getUint16(cdOff + 30, true);
        const cdCommentLen = dv.getUint16(cdOff + 32, true);
        const localOffset = dv.getUint32(cdOff + 42, true);
        const nameStart = cdOff + 46;
        if (nameStart + cdNameLen > bytes.length) break;
        const name = dec.decode(bytes.subarray(nameStart, nameStart + cdNameLen));
        cdOff = nameStart + cdNameLen + cdExtraLen + cdCommentLen;
        if (localOffset + 30 > bytes.length || dv.getUint32(localOffset, true) !== 0x04034B50) continue;
        const localFlags = dv.getUint16(localOffset + 6, true);
        const localMethod = dv.getUint16(localOffset + 8, true);
        const localCompSize = dv.getUint32(localOffset + 18, true);
        const localNameLen = dv.getUint16(localOffset + 26, true);
        const localExtraLen = dv.getUint16(localOffset + 28, true);
        const dataStart = localOffset + 30 + localNameLen + localExtraLen;
        const usesDataDescriptor = (localFlags & 0x0008) !== 0;
        const compSize = usesDataDescriptor ? cdCompSize : localCompSize;
        const method = (cdMethod === 0 || cdMethod === 8) ? cdMethod : localMethod;
        if (dataStart > bytes.length || compSize > bytes.length - dataStart) continue;
        if (isWidgetJson(name) && cdUncompSize > MAX_DECOMPRESSED_BYTES) throw new Error(`ZIP entry exceeds ${MAX_DECOMPRESSED_BYTES} byte limit`);
        await processEntry(name, method, bytes.subarray(dataStart, dataStart + compSize));
      }
      if (!jsonText) throw new Error('widget.json or preset.json not found inside archive');
      return { jsonText, fonts };
    }
  }

  // Fallback: sequential local file header scan when no EOCD is present.
  let off = 0, entryCount = 0;
  while (off + 30 <= bytes.length && dv.getUint32(off, true) === 0x04034B50) {
    if (++entryCount > MAX_ZIP_ENTRIES) throw new Error(`ZIP archive exceeds ${MAX_ZIP_ENTRIES} entry limit`);
    const flags = dv.getUint16(off + 6, true);
    const method = dv.getUint16(off + 8, true);
    const compSize = dv.getUint32(off + 18, true);
    const nameLen = dv.getUint16(off + 26, true);
    const extraLen = dv.getUint16(off + 28, true);
    const dataStart = off + 30 + nameLen + extraLen;
    if ((flags & 0x0008) !== 0 && compSize === 0) break;
    if (dataStart > bytes.length || compSize > bytes.length - dataStart) break;
    const name = dec.decode(bytes.subarray(off + 30, off + 30 + nameLen));
    await processEntry(name, method, bytes.subarray(dataStart, dataStart + compSize));
    off = dataStart + compSize;
  }
  if (!jsonText) throw new Error('widget.json or preset.json not found inside archive');
  return { jsonText, fonts };
}
async function extractWidgetJsonFromZipBytes(bytes) {
  return (await extractZipPackageFromBytes(bytes)).jsonText;
}

// ---- Safe HTML / CSS Sanitizer + Live DOM -> Native vwgt-1 Compiler ----
const FORBIDDEN_TAGS = new Set(['SCRIPT','IFRAME','OBJECT','EMBED','APPLET','BASE','META','LINK','FORM']);

function sanitizeUserHtml(rawHtml) {
  if (typeof DOMParser === 'undefined') return String(rawHtml || '');
  const parser = new DOMParser();
  const parsed = parser.parseFromString('<div id="__san">' + String(rawHtml || '') + '</div>', 'text/html');
  const root = parsed.getElementById('__san');
  if (!root) return '';
  function clean(node) {
    for (const child of [...node.childNodes]) {
      if (child.nodeType === 1) {
        if (FORBIDDEN_TAGS.has(child.tagName.toUpperCase())) { child.remove(); continue; }
        for (const attr of [...child.attributes]) {
          const k = attr.name.toLowerCase();
          if (k.startsWith('on') || k === 'srcdoc') { child.removeAttribute(attr.name); continue; }
          // Strip ALL ASCII whitespace and control chars ([\u0000-\u0020]) before checking for
          // javascript:/vbscript: — otherwise java\x00script: or java\tscript: bypass the check.
          // Cover href, src, xlink:href and formaction.
          if (k === 'href' || k === 'src' || k === 'xlink:href' || k === 'formaction' || k === 'srcset') {
            const stripped = attr.value.replace(/[\u0000-\u0020]+/g, '');
            if (/^(javascript|vbscript|data:text\/html)/i.test(stripped)) {
              child.removeAttribute(attr.name);
            }
          }
        }
        clean(child);
      }
    }
  }
  clean(root);
  return root.innerHTML;
}

function sanitizeUserCss(rawCss) {
  return String(rawCss || '')
    .replace(/@import\b[^;]*;?/gi, '')
    .replace(/expression\s*\(/gi, '')
    .replace(/javascript:/gi, '')
    .replace(/url\(\s*(['"]?)(?:https?:)?\/\/[^)]*\)/gi, 'none');
}

let _colorProbeCtx = null;
const _colorHexCache = new Map();
function cssRgbToAndroidHex(raw) {
  if (!raw || raw === 'transparent' || raw === 'none') return null;
  const s = String(raw).trim();
  if (_colorHexCache.has(s)) return _colorHexCache.get(s);
  const m = s.match(/^rgba?\(\s*(\d+(?:\.\d+)?)[,\s]+(\d+(?:\.\d+)?)[,\s]+(\d+(?:\.\d+)?)(?:\s*[,\/]\s*(\d*(?:\.\d+)?)(%?))?\s*\)$/i);
  if (m) {
    const r = Math.max(0, Math.min(255, Math.round(Number(m[1]))));
    const g = Math.max(0, Math.min(255, Math.round(Number(m[2]))));
    const b = Math.max(0, Math.min(255, Math.round(Number(m[3]))));
    let aFrac = 1;
    if (m[4] !== undefined && m[4] !== '') aFrac = m[5] === '%' ? Number(m[4]) / 100 : Number(m[4]);
    const a = Math.max(0, Math.min(255, Math.round(aFrac * 255)));
    if (a === 0) { _colorHexCache.set(s, null); return null; }
    const h = (n) => n.toString(16).padStart(2, '0').toUpperCase();
    const out = a < 255 ? ('#' + h(a) + h(r) + h(g) + h(b)) : ('#' + h(r) + h(g) + h(b));
    _colorHexCache.set(s, out);
    return out;
  }
  if (/^#([0-9a-f]{3}|[0-9a-f]{4}|[0-9a-f]{6}|[0-9a-f]{8})$/i.test(s)) {
    let out;
    if (s.length === 4) out = ('#' + s[1]+s[1]+s[2]+s[2]+s[3]+s[3]).toUpperCase();
    else if (s.length === 5) out = ('#' + s[4]+s[4]+s[1]+s[1]+s[2]+s[2]+s[3]+s[3]).toUpperCase(); // #RGBA -> #AARRGGBB
    else if (s.length === 9) out = ('#' + s.slice(7, 9) + s.slice(1, 7)).toUpperCase(); // #RRGGBBAA -> #AARRGGBB
    else out = s.toUpperCase();
    _colorHexCache.set(s, out);
    return out;
  }
  // Universal CSS Color 4 fallback (oklch, hsl, hwb, color-mix, lab, named colors) via 1x1 canvas pixel probe
  if (typeof document !== 'undefined') {
    try {
      if (!_colorProbeCtx) {
        const c = document.createElement('canvas'); c.width = 1; c.height = 1;
        _colorProbeCtx = c.getContext('2d', { willReadFrequently: true });
      }
      _colorProbeCtx.clearRect(0, 0, 1, 1);
      _colorProbeCtx.fillStyle = 'rgba(0,0,0,0)';
      _colorProbeCtx.fillStyle = s;
      _colorProbeCtx.fillRect(0, 0, 1, 1);
      const d = _colorProbeCtx.getImageData(0, 0, 1, 1).data;
      if (d[3] === 0) { _colorHexCache.set(s, null); return null; }
      const h = (n) => n.toString(16).padStart(2, '0').toUpperCase();
      const out = d[3] < 255 ? ('#' + h(d[3]) + h(d[0]) + h(d[1]) + h(d[2])) : ('#' + h(d[0]) + h(d[1]) + h(d[2]));
      _colorHexCache.set(s, out);
      return out;
    } catch {}
  }
  return null;
}

function splitTopLevelCommas(str) {
  const out = [];
  let cur = '', depth = 0;
  for (let i = 0; i < str.length; i++) {
    const c = str[i];
    if (c === '(') depth++;
    else if (c === ')' && depth > 0) depth--;
    else if (c === ',' && depth === 0) { out.push(cur.trim()); cur = ''; continue; }
    cur += c;
  }
  if (cur.trim()) out.push(cur.trim());
  return out;
}

function extractCssFnBody(str, fnName) {
  const idx = str.toLowerCase().indexOf(fnName + '(');
  if (idx < 0) return null;
  let depth = 0, start = idx + fnName.length + 1;
  for (let i = start; i < str.length; i++) {
    if (str[i] === '(') depth++;
    else if (str[i] === ')') {
      if (depth === 0) return str.slice(start, i);
      depth--;
    }
  }
  return null;
}

// Gradient stops keep fully transparent colours that cssRgbToAndroidHex reports as "no paint" (null).
function gradientStopHex(raw) {
  const hex = cssRgbToAndroidHex(raw);
  if (hex) return hex;
  const s = String(raw || '').trim();
  const m = s.match(/^rgba?\(\s*(\d+(?:\.\d+)?)[,\s]+(\d+(?:\.\d+)?)[,\s]+(\d+(?:\.\d+)?)/i);
  if (m) return '#00' + m.slice(1, 4).map(v => Math.max(0, Math.min(255, Math.round(Number(v)))).toString(16).padStart(2, '0').toUpperCase()).join('');
  return /^transparent$/i.test(s) ? '#00000000' : null;
}

// lenPx: gradient line length, to place px stops (linear only).
function parseGradientStops(tokens, lenPx = 0) {
  const stops = [];
  let last = 0;
  for (const tok of tokens) {
    // Match color token (fn(...) or #hex or word) + optional position (conic stops come as deg)
    const m = tok.match(/^((?:rgba?|hsla?|oklch|oklab|lab|lch|hwb|color-mix|color)\([^)]*(?:\([^)]*\)[^)]*)*\)|#[0-9a-f]{3,8}|[a-z]+)(?:\s+(-?\d+(?:\.\d+)?)(%|deg|px))?/i);
    if (!m) continue;
    const hex = gradientStopHex(m[1]);
    if (!hex) continue;
    const raw = m[2] === undefined ? NaN : parseFloat(m[2]) / (m[3] === '%' ? 100 : m[3].toLowerCase() === 'deg' ? 360 : lenPx);
    // CSS moves a stop placed before an earlier one up to it (hard-stop idiom `red 50%, blue 0`).
    if (Number.isFinite(raw)) last = Math.max(last, Math.min(1, Math.max(0, raw)));
    stops.push({ color: hex, ...(Number.isFinite(raw) ? { pos: Math.round(last * 1000) / 1000 } : {}) });
  }
  // CSS interpolates premultiplied, so a transparent stop fades its neighbour's colour; canvas/Skia interpolate
  // unpremultiplied, so give it that neighbour's RGB.
  // shortcut: between two different colours it borrows only the next one's RGB, split it into two stops if fringes show.
  const isClear = (st) => st.color.length === 9 && st.color.startsWith('#00');
  stops.forEach((st, i) => {
    if (!isClear(st)) return;
    const nb = stops.slice(i + 1).find(o => !isClear(o)) || stops.slice(0, i).reverse().find(o => !isClear(o));
    if (nb) st.color = '#00' + nb.color.slice(-6);
  });
  return stops;
}

// w/h: the filled box, needed for corner keywords and px stops (defaults to a square).
function parseCssGradient(bgImg, w = 0, h = 0) {
  if (!bgImg || bgImg === 'none') return null;
  const linBody = extractCssFnBody(bgImg, 'linear-gradient');
  if (linBody) {
    const parts = splitTopLevelCommas(linBody);
    // vwgt angles: 0 = to right, 90 = to bottom. CSS angles: 0deg = to top, clockwise.
    let angle = 90, startIdx = 0;
    const first = (parts[0] || '').toLowerCase();
    const angM = first.match(/^(-?\d+(?:\.\d+)?)deg$/);
    if (angM) { angle = parseFloat(angM[1]) - 90; startIdx = 1; }
    else if (first.startsWith('to ')) {
      const sx = /\bright\b/.test(first) ? 1 : /\bleft\b/.test(first) ? -1 : 0;
      const sy = /\bbottom\b/.test(first) ? 1 : /\btop\b/.test(first) ? -1 : 0;
      // Per CSS Images 3, a corner keyword's gradient line is perpendicular to the anti-diagonal,
      // so dx scales with h and dy scales with w (atan2(sy * w, sx * h)).
      if (sx || sy) { angle = (Math.atan2(sy * (sx ? (w || 1) : 1), sx * (sy ? (h || 1) : 1)) * 180) / Math.PI; startIdx = 1; }
    }
    angle = Math.round((((angle % 360) + 360) % 360) * 10) / 10;
    const rad = (angle * Math.PI) / 180;
    const stops = parseGradientStops(parts.slice(startIdx), w && h ? Math.abs(w * Math.cos(rad)) + Math.abs(h * Math.sin(rad)) : 0);
    if (stops.length >= 2) {
      return {
        mode: 'linear', angle,
        color: stops[0].color,
        endColor: stops[stops.length - 1].color,
        ...(stops.length === 3 && stops.every(s => s.pos === undefined) ? { midColor: stops[1].color } : {}),
        ...(stops.length > 2 || stops.some(s => s.pos !== undefined) ? { stops } : {})
      };
    }
  }
  const radBody = extractCssFnBody(bgImg, 'radial-gradient');
  if (radBody) {
    const parts = splitTopLevelCommas(radBody);
    const startIdx = /^(circle|ellipse|closest|farthest|at\b)/i.test(parts[0] || '') ? 1 : 0;
    const atM = String(parts[0] || '').match(/\bat\s+(.+)$/i);
    const atPos = atM ? parseCssBgPosition(atM[1], null, null, w || 100, h || 100) : null;
    const stops = parseGradientStops(parts.slice(startIdx));
    if (stops.length >= 2) {
      return {
        mode: 'radial', color: stops[0].color, endColor: stops[stops.length - 1].color,
        ...(atPos ? { geo: [atPos.posX, atPos.posY, 0.6] } : {}),
        ...(stops.length > 2 || stops.some(s => s.pos !== undefined) ? { stops } : {})
      };
    }
  }
  const conBody = extractCssFnBody(bgImg, 'conic-gradient');
  if (conBody) {
    const parts = splitTopLevelCommas(conBody);
    let fromDeg = 0, startIdx = 0;
    const fromM = (parts[0] || '').match(/from\s+(-?\d+(?:\.\d+)?)deg/i);
    if (fromM) { fromDeg = parseFloat(fromM[1]); startIdx = 1; }
    else if (/^\s*at\b/i.test(parts[0] || '')) startIdx = 1;
    const angle = Math.round((((fromDeg - 90) % 360) + 360) % 360);
    const stops = parseGradientStops(parts.slice(startIdx));
    if (stops.length >= 2) {
      return {
        mode: 'sweep', angle, color: stops[0].color, endColor: stops[stops.length - 1].color,
        ...(stops.length > 2 || stops.some(s => s.pos !== undefined) ? { stops } : {})
      };
    }
  }
  return null;
}

function parseCssShadow(sh) {
  const list = parseCssShadows(sh);
  return list.length ? list[0] : null;
}

const CSS_NAMED_COLORS = {
  transparent: '#00000000', black: '#000000', white: '#FFFFFF', red: '#FF0000', green: '#008000',
  blue: '#0000FF', yellow: '#FFFF00', orange: '#FFA500', purple: '#800080', pink: '#FFC0CB',
  gray: '#808080', grey: '#808080', silver: '#C0C0C0', maroon: '#800000', olive: '#808000',
  lime: '#00FF00', aqua: '#00FFFF', cyan: '#00FFFF', teal: '#008080', navy: '#000080',
  fuchsia: '#FF00FF', magenta: '#FF00FF', brown: '#A52A2A', gold: '#FFD700', indigo: '#4B0082',
  violet: '#EE82EE', coral: '#FF7F50', crimson: '#DC143C', khaki: '#F0E68C', lavender: '#E6E6FA',
  salmon: '#FA8072', tomato: '#FF6347', turquoise: '#40E0D0', beige: '#F5F5DC', ivory: '#FFFFF0'
};
function resolveShadowColorToken(token) {
  const s = String(token || '').trim();
  if (!s) return null;
  const lower = s.toLowerCase();
  if (CSS_NAMED_COLORS[lower]) return CSS_NAMED_COLORS[lower];
  const hex = cssRgbToAndroidHex(s);
  if (hex) return hex;
  if (/^var\(/i.test(s)) {
    const vm = s.match(/^var\(\s*--([A-Za-z0-9_-]+)\s*(?:,\s*([\s\S]+))?\)$/i);
    if (vm) {
      const key = vm[1].toLowerCase().replace(/-/g, '_');
      const gs = Array.isArray(doc?.globals) ? doc.globals : [];
      const found = gs.find(g => g && String(g.name || '').toLowerCase() === key);
      if (found && found.value != null) {
        const gv = resolveShadowColorToken(String(found.value));
        if (gv) return gv;
      }
      if (vm[2]) return resolveShadowColorToken(vm[2]);
    }
    return null;
  }
  if (/^color-mix\(/i.test(s)) {
    const body = extractCssFnBody(s, 'color-mix');
    if (body) {
      const parts = splitTopLevelCommas(body);
      if (parts.length >= 3 && /^in\s+/i.test(parts[0])) {
        const parseStop = (p) => {
          const m = p.trim().match(/^([\s\S]+?)(?:\s+(\d+(?:\.\d+)?)%)?$/);
          if (!m) return null;
          const c = resolveShadowColorToken(m[1].trim());
          if (!c) return null;
          return { c, p: m[2] != null ? parseFloat(m[2]) : null };
        };
        const a = parseStop(parts[1]), b = parseStop(parts[2]);
        if (a && b) {
          let pa = a.p, pb = b.p;
          if (pa == null && pb == null) { pa = 50; pb = 50; }
          else if (pa == null) pa = 100 - pb;
          else if (pb == null) pb = 100 - pa;
          const sum = pa + pb;
          const t = sum > 0 ? Math.max(0, Math.min(1, pb / sum)) : 0.5;
          const [r1, g1, b1, a1] = hexToRgbaParts(a.c);
          const [r2, g2, b2, a2] = hexToRgbaParts(b.c);
          const lerp = (x, y) => Math.round(x + (y - x) * t);
          return rgbToHex(lerp(r1, r2), lerp(g1, g2), lerp(b1, b2), lerp(a1, a2));
        }
      }
    }
    return null;
  }
  return null;
}
function parseCssShadows(sh) {
  if (!sh || sh === 'none') return [];
  const items = splitTopLevelCommas(sh);
  const out = [];
  for (const item of items) {
    const toks = [];
    let cur = '', depth = 0, quote = '';
    for (let i = 0; i < item.length; i++) {
      const c = item[i];
      if (quote) { cur += c; if (c === quote) quote = ''; continue; }
      if (c === '"' || c === "'") { quote = c; cur += c; continue; }
      if (c === '(') depth++;
      else if (c === ')' && depth > 0) depth--;
      if (/\s/.test(c) && depth === 0) { if (cur) { toks.push(cur); cur = ''; } continue; }
      cur += c;
    }
    if (cur) toks.push(cur);
    let inset = false, colorToken = '';
    const nums = [];
    for (const tok of toks) {
      if (tok.toLowerCase() === 'inset') { inset = true; continue; }
      if (/^-?(?:\d+\.?\d*|\.\d+)(?:px|rem|em)?$/i.test(tok)) { nums.push(parseFloat(tok)); continue; }
      if (!colorToken) colorToken = tok;
    }
    if (nums.length < 2) continue;
    const dx = nums[0] || 0, dy = nums[1] || 0;
    const blur = Math.max(0, nums[2] || 0), spread = Math.max(0, nums[3] || 0);
    const r = blur || spread;
    if (!r && !dx && !dy) continue;
    const col = (colorToken && resolveShadowColorToken(colorToken)) || '#38121417';
    out.push({ r: Math.round(r * 10) / 10, dx: Math.round(dx * 10) / 10, dy: Math.round(dy * 10) / 10, color: col, ...(inset ? { inset: true } : {}) });
  }
  return out;
}

function clipPathToSvgD(clipPath, w, h) {
  if (!clipPath || clipPath === 'none') return null;
  const poly = extractCssFnBody(clipPath, 'polygon');
  if (poly) {
    const pts = splitTopLevelCommas(poly);
    const coords = [];
    for (const p of pts) {
      const toks = p.trim().split(/\s+/);
      if (toks.length < 2) continue;
      const toPct = (v, dim) => v.endsWith('%') ? parseFloat(v) : (parseFloat(v) / Math.max(1, dim)) * 100;
      const x = toPct(toks[0], w), y = toPct(toks[1], h);
      if (Number.isFinite(x) && Number.isFinite(y)) coords.push([x, y]);
    }
    if (coords.length >= 3) {
      return 'M ' + coords.map(([x, y]) => `${x.toFixed(1)} ${y.toFixed(1)}`).join(' L ') + ' Z';
    }
  }
  const circ = extractCssFnBody(clipPath, 'circle');
  if (circ) {
    const m = circ.match(/(\d+(?:\.\d+)?)(%|px)?(?:\s+at\s+(\d+(?:\.\d+)?)(%|px)?\s+(\d+(?:\.\d+)?)(%|px)?)?/i);
    if (m) {
      const r = m[2] === 'px' ? (parseFloat(m[1]) / Math.max(1, Math.min(w, h))) * 100 : parseFloat(m[1]);
      const cx = m[3] ? (m[4] === 'px' ? (parseFloat(m[3]) / Math.max(1, w)) * 100 : parseFloat(m[3])) : 50;
      const cy = m[5] ? (m[6] === 'px' ? (parseFloat(m[5]) / Math.max(1, h)) * 100 : parseFloat(m[5])) : 50;
      return `M ${(cx - r).toFixed(1)} ${cy.toFixed(1)} A ${r.toFixed(1)} ${r.toFixed(1)} 0 1 0 ${(cx + r).toFixed(1)} ${cy.toFixed(1)} A ${r.toFixed(1)} ${r.toFixed(1)} 0 1 0 ${(cx - r).toFixed(1)} ${cy.toFixed(1)} Z`;
    }
  }
  const ell = extractCssFnBody(clipPath, 'ellipse');
  if (ell) {
    const m = ell.match(/(\d+(?:\.\d+)?)(%|px)?\s+(\d+(?:\.\d+)?)(%|px)?(?:\s+at\s+(\d+(?:\.\d+)?)(%|px)?\s+(\d+(?:\.\d+)?)(%|px)?)?/i);
    if (m) {
      const rx = m[2] === 'px' ? (parseFloat(m[1]) / Math.max(1, w)) * 100 : parseFloat(m[1]);
      const ry = m[4] === 'px' ? (parseFloat(m[3]) / Math.max(1, h)) * 100 : parseFloat(m[3]);
      const cx = m[5] ? (m[6] === 'px' ? (parseFloat(m[5]) / Math.max(1, w)) * 100 : parseFloat(m[5])) : 50;
      const cy = m[7] ? (m[8] === 'px' ? (parseFloat(m[7]) / Math.max(1, h)) * 100 : parseFloat(m[7])) : 50;
      return `M ${(cx - rx).toFixed(1)} ${cy.toFixed(1)} A ${rx.toFixed(1)} ${ry.toFixed(1)} 0 1 0 ${(cx + rx).toFixed(1)} ${cy.toFixed(1)} A ${rx.toFixed(1)} ${ry.toFixed(1)} 0 1 0 ${(cx - rx).toFixed(1)} ${cy.toFixed(1)} Z`;
    }
  }
  return null;
}

function parseTransformMatrix(tr) {
  if (!tr || tr === 'none') return { rot: 0, sx: 1, sy: 1 };
  const m = tr.match(/matrix\(([^)]+)\)/);
  if (!m) return { rot: 0, sx: 1, sy: 1 };
  const p = m[1].split(',').map(Number);
  if (p.length < 4 || !Number.isFinite(p[0])) return { rot: 0, sx: 1, sy: 1 };
  const rot = Math.round(Math.atan2(p[1], p[0]) * (180 / Math.PI));
  const sx = Math.round(Math.hypot(p[0], p[1]) * 100) / 100;
  const sy = Math.round(Math.hypot(p[2], p[3]) * 100) / 100;
  return { rot, sx: sx || 1, sy: sy || 1 };
}

// Mirrors Android applyMathExpression: +N, -N, *N, /N, %N, or op:val[:min[:max]]
function applyMathExpression(current, expr) {
  const cur = kwgtToNum(current);
  const raw = String(expr || '').trim();
  if (!raw) return cur;
  // Shorthand: +N, -N, *N, /N, %N
  const short = raw.match(/^([+\-*/%])\s*(-?\d+(?:\.\d+)?)$/);
  if (short) {
    const op = short[1], val = parseFloat(short[2]);
    if (op === '+') return cur + val;
    if (op === '-') return cur - val;
    if (op === '*') return cur * val;
    if (op === '/') return val === 0 ? 0 : cur / val;
    if (op === '%') return val === 0 ? 0 : cur % val;
  }
  // Long form: op:val[:min[:max]]
  const parts = raw.split(':');
  const op = (parts[0] || '').toLowerCase();
  const val = parseFloat(parts[1]);
  if (!Number.isFinite(val)) return cur;
  let result = cur;
  if (op === 'set') result = val;
  else if (op === 'add' || op === '+') result = cur + val;
  else if (op === 'sub' || op === '-') result = cur - val;
  else if (op === 'mul' || op === '*') result = cur * val;
  else if (op === 'div' || op === '/') result = val === 0 ? 0 : cur / val;
  else if (op === 'mod' || op === '%') result = val === 0 ? 0 : cur % val;
  else if (op === 'min') result = Math.min(cur, val);
  else if (op === 'max') result = Math.max(cur, val);
  else return cur;
  // Optional clamping: op:val:min:max
  const min = parts.length > 2 ? parseFloat(parts[2]) : NaN;
  const max = parts.length > 3 ? parseFloat(parts[3]) : NaN;
  if (Number.isFinite(min)) result = Math.max(min, result);
  if (Number.isFinite(max)) result = Math.min(max, result);
  return result;
}

function parseSingleTouch(raw) {
  let s = String(raw || '').trim();
  if (!s || s === 'none') return null;
  let haptic = false;
  const hapticRe = /(?:^|(?<!\|)\|(?!\|))\s*haptic(?=\s*(?:(?<!\|)\|(?!\|)|$))/i;
  if (hapticRe.test(s)) {
    haptic = true;
    s = s.replace(hapticRe, '').replace(/(?<!\|)\|(?!\|)\s*$/, '').trim();
  }
  if (!s || s === 'none') return null;
  // Conditional guard: if:<expr>?<action> — compiles to { ..., if: "<expr>" } (condition on Android)
  if (s.toLowerCase().startsWith('if:')) {
    const qIdx = s.indexOf('?');
    if (qIdx > 3) {
      const cond = s.slice(3, qIdx).trim();
      const actionStr = s.slice(qIdx + 1).trim();
      const inner = actionStr ? parseSingleTouch(actionStr) : null;
      if (inner && cond) {
        return { ...inner, if: cond, ...(haptic ? { haptic: true } : {}) };
      }
    }
  }
  const idx = s.indexOf(':');
  if (idx < 0) {
    const t = s.toLowerCase();
    if (t === 'pager' || t === 'pager_next') return { type: 'pager', target: 'next', arg: '', ...(haptic ? { haptic: true } : {}) };
    if (t === 'pager_prev') return { type: 'pager', target: 'prev', arg: '', ...(haptic ? { haptic: true } : {}) };
    const type = t === 'flashlight' ? 'toggle_flashlight' : (t === 'intent' ? 'launch_intent' : t);
    return { type, target: '', arg: '', ...(haptic ? { haptic: true } : {}) };
  }
  const rawType = s.slice(0, idx).trim().toLowerCase();
  const rest = s.slice(idx + 1).trim();
  if (rawType === 'pager_next') return { type: 'pager', target: 'next', arg: rest, ...(haptic ? { haptic: true } : {}) };
  if (rawType === 'pager_prev') return { type: 'pager', target: 'prev', arg: rest, ...(haptic ? { haptic: true } : {}) };
  const type = rawType === 'flashlight' ? 'toggle_flashlight' : (rawType === 'intent' ? 'launch_intent' : (rawType === 'pager_set' || rawType === 'pager_go' ? 'pager' : rawType));
  // Scene variable & event actions carry their payload in `arg` (may itself contain colons).
  if (type === 'set_scene_var' || type === 'math_scene_var' || type === 'math_global') {
    const idx2 = rest.indexOf(':');
    if (idx2 < 0) return { type, target: rest, arg: '', ...(haptic ? { haptic: true } : {}) };
    return { type, target: rest.slice(0, idx2).trim(), arg: rest.slice(idx2 + 1).trim(), ...(haptic ? { haptic: true } : {}) };
  }
  if (type === 'cycle_scene_var') {
    // cycle_scene_var:<name>:<a|b|c> — options pipe-separated in arg
    const idx2 = rest.indexOf(':');
    if (idx2 < 0) return { type, target: rest, arg: '', ...(haptic ? { haptic: true } : {}) };
    return { type, target: rest.slice(0, idx2).trim(), arg: rest.slice(idx2 + 1).trim(), ...(haptic ? { haptic: true } : {}) };
  }
  if (type === 'emit_event') {
    // emit_event:<name>[:<payload>]
    const idx2 = rest.indexOf(':');
    if (idx2 < 0) return { type, target: rest, arg: '', ...(haptic ? { haptic: true } : {}) };
    return { type, target: rest.slice(0, idx2).trim(), arg: rest.slice(idx2 + 1).trim(), ...(haptic ? { haptic: true } : {}) };
  }
  if (type === 'open_url') return { type: 'open_url', target: rest, arg: '', ...(haptic ? { haptic: true } : {}) };
  if (type === 'launch_intent') {
    const segs = rest.split(/(?<!\|)\|(?!\|)/).map(x => x.trim()).filter(Boolean);
    const action = segs.shift() || '';
    const out = { type: 'launch_intent', target: action, arg: '', ...(haptic ? { haptic: true } : {}) };
    const extras = {};
    for (const seg of segs) {
      const eq = seg.indexOf('=');
      if (eq < 0) {
        if (seg.toLowerCase() === 'haptic') out.haptic = true;
        continue;
      }
      const k = seg.slice(0, eq).trim();
      const v = seg.slice(eq + 1).trim();
      const kl = k.toLowerCase();
      if (kl === 'data' && v) out.data = v;
      else if (kl === 'pkg' && v) out.pkg = v;
      else if (kl === 'cls' && v) out.cls = v;
      else if (kl.startsWith('extra.') && k.length > 6) extras[k.slice(6)] = v;
    }
    if (Object.keys(extras).length) out.extras = extras;
    return out;
  }
  const idx2 = rest.indexOf(':');
  if (idx2 < 0) return { type, target: rest, arg: '', ...(haptic ? { haptic: true } : {}) };
  return { type, target: rest.slice(0, idx2).trim(), arg: rest.slice(idx2 + 1).trim(), ...(haptic ? { haptic: true } : {}) };
}

function parseDataTouch(raw, hapticAttr = false) {
  if (!raw) return null;
  const parts = String(raw).split(';').map(parseSingleTouch).filter(Boolean);
  if (!parts.length) return null;
  const primary = parts[0];
  if (hapticAttr) primary.haptic = true;
  if (parts.length > 1) primary.chain = parts.slice(1, 5);
  return primary;
}

function resolveColorExpr(raw, fallback) {
  if (!raw) return fallback;
  const s = String(raw).trim();
  if (!s) return fallback;
  const vm = s.match(/^var\(--([a-zA-Z0-9_-]+)(?:\s*,\s*([^)]+))?\)$/);
  if (vm) {
    const key = vm[1].toLowerCase().replace(/-/g, '_');
    return vm[2] ? '$gv(' + key + ', "' + vm[2].trim().replace(/"/g, '') + '")$' : '$gv(' + key + ')$';
  }
  if (s.includes('$')) return s;
  return cssRgbToAndroidHex(s) || s;
}

function extractCssVarGlobals(cssText, htmlText) {
  const found = new Map();
  const combined = String(cssText || '') + '\n' + String(htmlText || '');
  // Supports optional typed annotations (quoted or unquoted values):
  // --goal: 8; /* @type:number @min:1 @max:20 @step:1 */
  // --next_task: "Design Review"; /* @type:text @label:Focus Task */
  for (const m of combined.matchAll(/--([a-zA-Z0-9_-]+)\s*:\s*([^;}\r\n]+);?(?:\s*\/\*\s*([^*]+)\*\/)?/g)) {
    const name = m[1].toLowerCase().replace(/-/g, '_');
    const rawVal = m[2].trim();
    let val = rawVal.replace(/^(['"])([\s\S]*)\1$/, '$2');
    const aliasM = val.match(/^var\(--([a-zA-Z0-9_-]+)(?:\s*,\s*([^)]+))?\)$/);
    let aliasType = null;
    if (aliasM) {
      const target = found.get(aliasM[1].toLowerCase().replace(/-/g, '_'));
      if (target) { val = target.value; aliasType = target.type; }
      else if (aliasM[2]) val = aliasM[2].trim();
    }
    const meta = m[3] || '';
    if (!found.has(name) && val) {
      const isCol = /^#([0-9a-f]{3}|[0-9a-f]{4}|[0-9a-f]{6}|[0-9a-f]{8})$/i.test(val) || /^rgba?\(/i.test(val);
      const tM = meta.match(/@type:(\w+)/i);
      const type = tM ? tM[1].toLowerCase() : (aliasType || (isCol ? 'color' : (val === 'true' || val === 'false' ? 'switch' : 'text')));
      const g = {
        name, type,
        label: (meta.match(/@label:([^@]+)/i)?.[1]?.trim()) || name.replace(/_/g, ' ').replace(/\b\w/g, c => c.toUpperCase()),
        value: type === 'color' ? (cssRgbToAndroidHex(val) || val) : val
      };
      const optsM = meta.match(/@options:([^\s@]+)/i);
      if (optsM) g.options = optsM[1].split(',').map(x => x.trim()).filter(Boolean);
      const minM = meta.match(/@min:(-?\d+(?:\.\d+)?)/i), maxM = meta.match(/@max:(-?\d+(?:\.\d+)?)/i), stepM = meta.match(/@step:(\d+(?:\.\d+)?)/i);
      if (minM) g.min = parseFloat(minM[1]);
      if (maxM) g.max = parseFloat(maxM[1]);
      if (stepM) g.step = parseFloat(stepM[1]);
      found.set(name, g);
    }
  }
  return [...found.values()];
}

function svgChildToPathD(child, vx, vy) {
  const tag = child.tagName.toLowerCase();
  if (tag === 'path') {
    const d = (child.getAttribute('d') || '').trim();
    return d || null;
  }
  if (tag === 'circle') {
    const cx = parseFloat(child.getAttribute('cx') || '12') - vx;
    const cy = parseFloat(child.getAttribute('cy') || '12') - vy;
    const r = parseFloat(child.getAttribute('r') || '6');
    return `M ${(cx-r).toFixed(2)} ${cy.toFixed(2)} A ${r.toFixed(2)} ${r.toFixed(2)} 0 1 0 ${(cx+r).toFixed(2)} ${cy.toFixed(2)} A ${r.toFixed(2)} ${r.toFixed(2)} 0 1 0 ${(cx-r).toFixed(2)} ${cy.toFixed(2)} Z`;
  }
  if (tag === 'ellipse') {
    const cx = parseFloat(child.getAttribute('cx') || '12') - vx;
    const cy = parseFloat(child.getAttribute('cy') || '12') - vy;
    const rx = parseFloat(child.getAttribute('rx') || '8');
    const ry = parseFloat(child.getAttribute('ry') || '5');
    return `M ${(cx-rx).toFixed(2)} ${cy.toFixed(2)} A ${rx.toFixed(2)} ${ry.toFixed(2)} 0 1 0 ${(cx+rx).toFixed(2)} ${cy.toFixed(2)} A ${rx.toFixed(2)} ${ry.toFixed(2)} 0 1 0 ${(cx-rx).toFixed(2)} ${cy.toFixed(2)} Z`;
  }
  if (tag === 'line') {
    const x1 = parseFloat(child.getAttribute('x1') || '0') - vx, y1 = parseFloat(child.getAttribute('y1') || '0') - vy;
    const x2 = parseFloat(child.getAttribute('x2') || '24') - vx, y2 = parseFloat(child.getAttribute('y2') || '24') - vy;
    return `M ${x1.toFixed(2)} ${y1.toFixed(2)} L ${x2.toFixed(2)} ${y2.toFixed(2)}`;
  }
  if (tag === 'rect') {
    const x = parseFloat(child.getAttribute('x') || '0') - vx, y = parseFloat(child.getAttribute('y') || '0') - vy;
    const w = parseFloat(child.getAttribute('width') || '16'), h = parseFloat(child.getAttribute('height') || '16');
    const rx = Math.min(w / 2, h / 2, parseFloat(child.getAttribute('rx') || child.getAttribute('ry') || '0') || 0);
    if (rx > 0.2) {
      return `M ${(x+rx).toFixed(2)} ${y.toFixed(2)} H ${(x+w-rx).toFixed(2)} A ${rx.toFixed(2)} ${rx.toFixed(2)} 0 0 1 ${(x+w).toFixed(2)} ${(y+rx).toFixed(2)} V ${(y+h-rx).toFixed(2)} A ${rx.toFixed(2)} ${rx.toFixed(2)} 0 0 1 ${(x+w-rx).toFixed(2)} ${(y+h).toFixed(2)} H ${(x+rx).toFixed(2)} A ${rx.toFixed(2)} ${rx.toFixed(2)} 0 0 1 ${x.toFixed(2)} ${(y+h-rx).toFixed(2)} V ${(y+rx).toFixed(2)} A ${rx.toFixed(2)} ${rx.toFixed(2)} 0 0 1 ${(x+rx).toFixed(2)} ${y.toFixed(2)} Z`;
    }
    return `M ${x.toFixed(2)} ${y.toFixed(2)} H ${(x+w).toFixed(2)} V ${(y+h).toFixed(2)} H ${x.toFixed(2)} Z`;
  }
  if (tag === 'polyline' || tag === 'polygon') {
    const pts = (child.getAttribute('points') || '').trim().split(/[\s,]+/).map(Number);
    if (pts.length >= 4) {
      let seg = `M ${(pts[0]-vx).toFixed(2)} ${(pts[1]-vy).toFixed(2)}`;
      for (let i = 2; i + 1 < pts.length; i += 2) seg += ` L ${(pts[i]-vx).toFixed(2)} ${(pts[i+1]-vy).toFixed(2)}`;
      if (tag === 'polygon') seg += ' Z';
      return seg;
    }
  }
  return null;
}

function resolveSvgPaintColor(rawAttr, computedVal, svgComputedColor) {
  const s = String(rawAttr || '').trim();
  if (s === 'none') return null;
  if (s === 'currentColor') return cssRgbToAndroidHex(svgComputedColor);
  if (s.includes('$') || s.includes('{{')) return s;
  if (s) {
    const hex = cssRgbToAndroidHex(s);
    if (hex) return hex;
  }
  if (computedVal && computedVal !== 'none') return cssRgbToAndroidHex(computedVal);
  return null;
}

// box: the shape's bounding box and vb: the viewBox size, both in viewBox-relative user units.
function resolveSvgGradientUrl(paintAttr, svg, svgColor, box, vb) {
  const m = String(paintAttr || '').trim().match(/^url\(\s*['"]?#([^'")\s]+)['"]?\s*\)$/i);
  if (!m) return null;
  const gradEl = svg.querySelector(`[id="${CSS.escape ? CSS.escape(m[1]) : m[1]}"]`);
  if (!gradEl) return null;
  const gTag = gradEl.tagName.toLowerCase();
  if (gTag !== 'lineargradient' && gTag !== 'radialgradient') return null;
  const stopEls = [...gradEl.querySelectorAll('stop')];
  if (stopEls.length < 2) return null;
  const stops = stopEls.map((st) => {
    const rawOff = (st.getAttribute('offset') || '').trim();
    let pos;
    if (rawOff.endsWith('%')) pos = Math.max(0, Math.min(1, parseFloat(rawOff) / 100));
    else if (rawOff !== '' && Number.isFinite(parseFloat(rawOff))) pos = Math.max(0, Math.min(1, parseFloat(rawOff)));
    const sc = st.getAttribute('stop-color') || st.style?.stopColor || '#000000';
    const baseHex = resolveSvgPaintColor(sc, sc, svgColor) || gradientStopHex(sc) || '#000000';
    const opRaw = st.getAttribute('stop-opacity') ?? st.style?.stopOpacity;
    let color = baseHex;
    if (opRaw != null && opRaw !== '' && Number.isFinite(parseFloat(opRaw))) {
      const op = Math.max(0, Math.min(1, parseFloat(opRaw)));
      const [r, g, b, a] = hexToRgbaParts(baseHex);
      const na = Math.round((a / 255) * op * 255);
      const hex2 = v => Math.max(0, Math.min(255, v)).toString(16).padStart(2, '0').toUpperCase();
      color = na >= 255 ? `#${hex2(r)}${hex2(g)}${hex2(b)}` : `#${hex2(na)}${hex2(r)}${hex2(g)}${hex2(b)}`;
    }
    return pos !== undefined ? { color, pos: Math.round(pos * 1000) / 1000 } : { color };
  });
  const stopFields = {
    color: stops[0].color,
    endColor: stops[stops.length - 1].color,
    ...(stops.length > 2 || stops.some(s => s.pos !== undefined) ? { stops } : {})
  };
  // SVG's default gradientUnits="objectBoundingBox" measures the gradient in the shape's box, userSpaceOnUse in
  // viewBox units. `geo` hands the renderers that geometry as fractions of the path layer (= the viewBox).
  const obb = gradEl.getAttribute('gradientUnits') !== 'userSpaceOnUse';
  const bw = obb ? (box.w || 1) : 1, bh = obb ? (box.h || 1) : 1, ox = obb ? box.x : -vb.vx, oy = obb ? box.y : -vb.vy;
  const coord = (name, fb, ref) => {
    const v = String(gradEl.getAttribute(name) ?? '').trim();
    if (!v) return fb;
    const n = parseFloat(v);
    if (!Number.isFinite(n)) return fb;
    return v.endsWith('%') ? (n / 100) * (obb ? 1 : ref) : n;
  };
  const r4 = (n) => Math.round(n * 10000) / 10000;
  if (gTag === 'radialgradient') {
    const cx = ox + coord('cx', obb ? 0.5 : vb.w / 2, vb.w) * bw, cy = oy + coord('cy', obb ? 0.5 : vb.h / 2, vb.h) * bh;
    // shortcut: an objectBoundingBox radius on a non-square shape is drawn as a circle on its larger side (SVG: an
    // ellipse), pass rx/ry and scale the shader if stretched radial fills show up.
    const r = coord('r', obb ? 0.5 : Math.hypot(vb.w, vb.h) / Math.SQRT2 / 2, Math.hypot(vb.w, vb.h) / Math.SQRT2) * Math.max(bw, bh);
    return { mode: 'radial', ...stopFields, geo: [r4(cx / vb.w), r4(cy / vb.h), r4(r / Math.max(vb.w, vb.h))] };
  }
  const x1 = coord('x1', 0, vb.w), y1 = coord('y1', 0, vb.h), x2 = coord('x2', obb ? 1 : vb.w, vb.w), y2 = coord('y2', 0, vb.h);
  const gx = x2 - x1, gy = y2 - y1, g2 = gx * gx + gy * gy;
  if (!g2) return { mode: 'solid', color: stopFields.endColor };
  // Isolines stay perpendicular to the vector in gradient space, which a non-square box skews in user space, so
  // the drawn line runs along the true colour slope n (offset per user unit), from the start point to 1/|n|.
  const nx = gx / bw / g2, ny = gy / bh / g2, n2 = nx * nx + ny * ny;
  const sx = ox + x1 * bw, sy = oy + y1 * bh;
  return {
    mode: 'linear',
    angle: Math.round(((Math.atan2(ny, nx) * 180) / Math.PI + 360) % 360),
    ...stopFields,
    geo: [r4(sx / vb.w), r4(sy / vb.h), r4((sx + nx / n2) / vb.w), r4((sy + ny / n2) / vb.h)]
  };
}

function svgElToPathSpecs(svg, win, warnOnce) {
  const vbRaw = svg.getAttribute('viewBox');
  const vb = vbRaw ? vbRaw.trim().split(/[\s,]+/).map(Number) : [0, 0, parseFloat(svg.getAttribute('width') || '24') || 24, parseFloat(svg.getAttribute('height') || '24') || 24];
  const vx = vb[0] || 0, vy = vb[1] || 0, vbW = Math.max(1, vb[2] || 24), vbH = Math.max(1, vb[3] || 24);
  const svgCs = win.getComputedStyle(svg);
  const svgColor = svgCs.color || '#14171D';
  const rootFill = svg.getAttribute('fill');
  const rootStroke = svg.getAttribute('stroke');
  const rootSw = parseFloat(svg.getAttribute('stroke-width') || '0') || 0;
  if (warnOnce && svg.querySelector('clipPath,mask,filter')) {
    warnOnce('SVG <clipPath>/<mask>/<filter> ignored (use data-clip or native layers)');
  }
  const specs = [];
  for (const child of svg.querySelectorAll('path,circle,ellipse,rect,line,polyline,polygon')) {
    // Never emit non-rendered definition shapes inside <defs>/<clipPath>/<mask>/<filter>/<symbol>/<pattern>.
    if (child.closest('defs,clipPath,mask,filter,symbol,pattern')) continue;
    const d = svgChildToPathD(child, vx, vy);
    if (!d) continue;
    const cCs = win.getComputedStyle(child);
    if (cCs.display === 'none' || cCs.visibility === 'hidden') continue;
    const fillAttr = child.hasAttribute('fill') ? child.getAttribute('fill') : (rootFill ?? '');
    const strokeAttr = child.hasAttribute('stroke') ? child.getAttribute('stroke') : (rootStroke ?? '');
    let box = { x: 0, y: 0, w: vbW, h: vbH };
    try { const b = child.getBBox(); box = { x: b.x - vx, y: b.y - vy, w: b.width, h: b.height }; } catch {}
    const gradFill = fillAttr && fillAttr.includes('url(') ? resolveSvgGradientUrl(fillAttr, svg, svgColor, box, { w: vbW, h: vbH, vx, vy }) : null;
    const fillHex = (fillAttr === 'none' || gradFill) ? null : resolveSvgPaintColor(fillAttr, cCs.fill, svgColor);
    const strokeHex = strokeAttr === 'none' ? null : resolveSvgPaintColor(strokeAttr, cCs.stroke, svgColor);
    const sw = strokeHex ? (parseFloat(child.getAttribute('stroke-width') || cCs.strokeWidth) || rootSw || 1.8) : 0;
    const dashRaw = (child.getAttribute('stroke-dasharray') || (cCs.strokeDasharray && cCs.strokeDasharray !== 'none' ? cCs.strokeDasharray : '') || '').trim();
    const dashNums = dashRaw ? dashRaw.split(/[\s,]+/).map(parseFloat).filter(n => Number.isFinite(n) && n > 0) : [];
    const fillRule = (child.getAttribute('fill-rule') || cCs.fillRule || 'nonzero').toLowerCase() === 'evenodd' ? 'evenodd' : 'nonzero';
    const opAttr = parseFloat(child.getAttribute('opacity') || cCs.opacity || '1');
    const opacity = Number.isFinite(opAttr) ? Math.round(opAttr * 100) : 100;
    const alpha = child.getAttribute('data-opacity') || (opacity < 100 ? String(opacity) : '');
    const vis = child.getAttribute('data-vis') || '';
    const opCount = (d.match(/[MLHVCSQTAZ]/gi) || []).length;
    specs.push({
      d, vbW, vbH, fillRule, opCount,
      ...(alpha || vis ? { t: { ...(alpha ? { alpha } : {}), ...(vis ? { vis } : {}) } } : {}),
      fill: gradFill || (fillHex ? { mode: 'solid', color: fillHex } : { mode: 'none', color: '#000000' }),
      stroke: strokeHex && sw > 0
        ? {
            w: Math.round(sw * 10) / 10,
            color: strokeHex,
            ...(dashNums.length ? { dash: Math.round(dashNums[0] * 10) / 10, gap: Math.round((dashNums[1] ?? dashNums[0]) * 10) / 10 } : {})
          }
        : null
    });
  }
  return specs;
}

const INLINE_BBCODE_TAGS = new Set(['v-txt','b','strong','i','em','u','s','del','sup','sub','span','br']);
const BBCODE_TAG_RE = /\[\/?(?:b|i|u|s|sup|sub|c|size|bg|icon)(?:=[^\]]*)?\]/i;
// collapseWs: white-space normal/nowrap, where CSS turns source newlines into spaces (only <br> breaks a line).
function serializeInlineToBbCode(el, rawTextMap, win, collapseWs = false) {
  // A v-txt is a live/markup run: emit its raw source, never the value it was measured with.
  if (el.tagName.toLowerCase() === 'v-txt') return rawTextMap.get(el.getAttribute('data-vraw')) || el.textContent || '';
  let out = '';
  for (const n of el.childNodes) {
    if (n.nodeType === 3) { out += collapseWs ? (n.nodeValue || '').replace(/[ \t\n\r\f]+/g, ' ') : (n.nodeValue || ''); continue; }
    if (n.nodeType !== 1) continue;
    const tag = n.tagName.toLowerCase();
    if (tag === 'br') { out += '\n'; continue; }
    const inner = serializeInlineToBbCode(n, rawTextMap, win, collapseWs);
    if (!inner) continue;
    if (tag === 'b' || tag === 'strong') out += `[b]${inner}[/b]`;
    else if (tag === 'i' || tag === 'em') out += `[i]${inner}[/i]`;
    else if (tag === 'u') out += `[u]${inner}[/u]`;
    else if (tag === 's' || tag === 'del') out += `[s]${inner}[/s]`;
    else if (tag === 'sup') out += `[sup]${inner}[/sup]`;
    else if (tag === 'sub') out += `[sub]${inner}[/sub]`;
    else if (tag === 'span') {
      let wrapped = inner;
      const dc = n.getAttribute('data-color');
      const sc = dc ? resolveColorExpr(dc, '') : (n.style?.color ? resolveColorExpr(n.style.color, cssRgbToAndroidHex(win.getComputedStyle(n).color)) : '');
      if (sc) wrapped = `[c=${sc}]${wrapped}[/c]`;
      if (parseInt(n.style?.fontWeight || '0', 10) >= 600) wrapped = `[b]${wrapped}[/b]`;
      if (n.style?.fontStyle === 'italic') wrapped = `[i]${wrapped}[/i]`;
      const nDec = String(n.style?.textDecorationLine || n.style?.textDecoration || '').toLowerCase();
      if (nDec.includes('underline')) wrapped = `[u]${wrapped}[/u]`;
      if (nDec.includes('line-through')) wrapped = `[s]${wrapped}[/s]`;
      out += wrapped;
    } else out += inner;
  }
  return out;
}

// ---- HTML/CSS Parity Helpers: Native Gap Parsers, @keyframes, Subtree Baking, No-Silent-Drop Diagnostics ----
function parseCssBgUrl(bgImg) {
  if (!bgImg || bgImg === 'none') return null;
  const parts = splitTopLevelCommas(String(bgImg));
  if (parts.length !== 1) return null;
  const m = parts[0].trim().match(/^url\(\s*(['"]?)(.*?)\1\s*\)$/i);
  if (!m || !m[2]) return null;
  const url = m[2].trim();
  if (!url) return null;
  return { url, isHttpInsecure: /^http:\/\//i.test(url) };
}

function parseCssPositionAxis(tok, axis, dim) {
  const t = String(tok || '').trim().toLowerCase();
  if (!t || t === 'center') return 0.5;
  if (axis === 'x') {
    if (t === 'left') return 0;
    if (t === 'right') return 1;
  } else {
    if (t === 'top') return 0;
    if (t === 'bottom') return 1;
  }
  if (t.endsWith('%')) {
    const v = parseFloat(t) / 100;
    return Number.isFinite(v) ? Math.max(0, Math.min(1, Math.round(v * 1000) / 1000)) : 0.5;
  }
  if (t.endsWith('px')) {
    const px = parseFloat(t);
    if (Number.isFinite(px) && dim > 0) return Math.max(0, Math.min(1, Math.round((px / dim) * 1000) / 1000));
  }
  return 0.5;
}

function parseCssPositionWithOffset(edgeTok, offTok, axis, dim) {
  const e = String(edgeTok || '').trim().toLowerCase();
  const isX = axis === 'x';
  let base;
  if (e === 'center' || !e) base = 0.5;
  else if (isX && e === 'left') base = 0;
  else if (isX && e === 'right') base = 1;
  else if (!isX && e === 'top') base = 0;
  else if (!isX && e === 'bottom') base = 1;
  else return parseCssPositionAxis(e, axis, dim);
  if (!offTok) return base;
  const t = String(offTok).trim().toLowerCase();
  let delta = 0;
  if (t.endsWith('%')) {
    const v = parseFloat(t);
    if (Number.isFinite(v)) delta = v / 100;
  } else {
    const v = parseFloat(t);
    if (Number.isFinite(v) && dim > 0) delta = v / dim;
  }
  const signed = (e === 'right' || e === 'bottom') ? -delta : delta;
  return Math.max(0, Math.min(1, Math.round((base + signed) * 1000) / 1000));
}
function parseCssBgPosition(posStr, posXStr, posYStr, boxW, boxH) {
  let rawX = posXStr, rawY = posYStr;
  if ((!rawX || !rawY) && posStr) {
    const toks = String(posStr).trim().split(/\s+/);
    if (toks.length === 1) {
      const k = toks[0].toLowerCase();
      if (k === 'top' || k === 'bottom') { rawX = 'center'; rawY = k; }
      else { rawX = toks[0]; rawY = 'center'; }
    } else if (toks.length >= 4) {
      let t0 = toks[0], t1 = toks[1], t2 = toks[2], t3 = toks[3];
      if (/^(top|bottom)$/i.test(t0) && /^(left|right)$/i.test(t2)) {
        [t0, t2] = [t2, t0]; [t1, t3] = [t3, t1];
      }
      return {
        posX: parseCssPositionWithOffset(t0, t1, 'x', boxW || 100),
        posY: parseCssPositionWithOffset(t2, t3, 'y', boxH || 100)
      };
    } else if (toks.length >= 2) {
      rawX = toks[0]; rawY = toks[1];
    }
  }
  return {
    posX: parseCssPositionAxis(rawX, 'x', boxW || 100),
    posY: parseCssPositionAxis(rawY, 'y', boxH || 100)
  };
}

function parseCssBgSize(sizeStr, boxW, boxH) {
  const s = String(sizeStr || '').trim().toLowerCase();
  if (!s || s === 'auto' || s === 'auto auto') return { scale: 'none', tileW: 0, tileH: 0 };
  if (s === 'cover') return { scale: 'cover', tileW: 0, tileH: 0 };
  if (s === 'contain') return { scale: 'contain', tileW: 0, tileH: 0 };
  const toks = s.split(/\s+/);
  const parseDim = (tok, ref) => {
    if (!tok || tok === 'auto') return 0;
    if (tok.endsWith('%')) {
      const p = parseFloat(tok);
      return Number.isFinite(p) && ref > 0 ? Math.round((ref * p / 100) * 10) / 10 : 0;
    }
    const v = parseFloat(tok);
    return Number.isFinite(v) && v > 0 ? Math.round(v * 10) / 10 : 0;
  };
  if (toks.length === 2 && toks[0] === '100%' && toks[1] === '100%') return { scale: 'fill', tileW: 0, tileH: 0 };
  const tileW = parseDim(toks[0], boxW);
  const tileH = toks.length >= 2 ? parseDim(toks[1], boxH) : 0;
  if (tileW > 0 || tileH > 0) return { scale: 'none', tileW, tileH };
  return { scale: 'cover', tileW: 0, tileH: 0 };
}

function parseCssBgRepeat(repStr) {
  const s = String(repStr || '').trim().toLowerCase();
  if (s === 'repeat' || s === 'repeat repeat') return 'repeat';
  if (s === 'repeat-x' || s === 'repeat no-repeat') return 'repeat-x';
  if (s === 'repeat-y' || s === 'no-repeat repeat') return 'repeat-y';
  return 'no-repeat';
}

function parseCssOutline(cs, el, resolveInlineVarColorFn) {
  const style = String(cs.outlineStyle || 'none').trim().toLowerCase();
  const bw = parseFloat(cs.outlineWidth) || 0;
  if (bw <= 0 || style === 'none' || style === 'hidden') return null;
  const col = (resolveInlineVarColorFn && el ? resolveInlineVarColorFn(el, 'outline-color', cs.outlineColor) : null) || cssRgbToAndroidHex(cs.outlineColor) || '#2563EB';
  const dash = style === 'dashed' ? 4 : style === 'dotted' ? 1.5 : 0;
  const outline = { w: Math.round(bw * 10) / 10, color: col, ...(dash > 0 ? { dash, gap: dash === 1.5 ? 2 : 3 } : {}) };
  const offRaw = parseFloat(cs.outlineOffset);
  const outlineOffset = Number.isFinite(offRaw) ? Math.max(-32, Math.min(64, Math.round(offRaw * 10) / 10)) : 0;
  return { outline, outlineOffset };
}

function parseCssTextDecoration(cs, el, resolveInlineVarColorFn) {
  const rawLine = String(cs.textDecorationLine || cs.textDecoration || '').toLowerCase();
  const lines = [];
  if (rawLine.includes('underline')) lines.push('underline');
  if (rawLine.includes('line-through')) lines.push('line-through');
  if (rawLine.includes('overline')) lines.push('overline');
  if (!lines.length) return null;
  const styleRaw = String(cs.textDecorationStyle || 'solid').trim().toLowerCase();
  const style = ['solid', 'dashed', 'dotted', 'double', 'wavy'].includes(styleRaw) ? styleRaw : 'solid';
  const decCol = (resolveInlineVarColorFn && el ? resolveInlineVarColorFn(el, 'text-decoration-color', cs.textDecorationColor) : null) || cssRgbToAndroidHex(cs.textDecorationColor);
  const textCol = cssRgbToAndroidHex(cs.color);
  const color = (decCol && decCol !== textCol) ? decCol : '';
  const thickRaw = parseFloat(cs.textDecorationThickness);
  const w = (Number.isFinite(thickRaw) && thickRaw > 0 && String(cs.textDecorationThickness || '').includes('px')) ? Math.max(0.5, Math.min(16, Math.round(thickRaw * 10) / 10)) : 0;
  return {
    line: lines.join(' '),
    ...(color ? { color } : {}),
    ...(style !== 'solid' ? { style } : {}),
    ...(w > 0 ? { w } : {})
  };
}

function parseCssWhiteSpace(raw) {
  const s = String(raw || 'normal').trim().toLowerCase();
  if (s === 'break-spaces') return 'pre-wrap';
  return ['normal', 'nowrap', 'pre', 'pre-wrap', 'pre-line'].includes(s) ? s : 'normal';
}

function parseCssLineClamp(cs) {
  const raw = cs.webkitLineClamp || cs.lineClamp || '';
  const n = parseInt(String(raw), 10);
  return Number.isFinite(n) && n > 0 ? Math.min(12, n) : 0;
}

function normalizeCanvasWhiteSpace(raw, ws) {
  const s = String(raw ?? '');
  if (!s) return '';
  const mode = parseCssWhiteSpace(ws);
  if (mode === 'pre' || mode === 'pre-wrap') return s.replace(/\r\n/g, '\n').replace(/\r/g, '\n');
  if (mode === 'nowrap') return s.replace(/[\r\n\t ]+/g, ' ').trim();
  return s.replace(/\r\n/g, '\n').replace(/\r/g, '\n').split('\n').map(l => l.replace(/[ \t]+/g, ' ').trim()).join('\n');
}

function truncateCanvasTextWithEllipsis(line, maxW, measureFn) {
  if (maxW <= 0 || !line) return '';
  const ell = '\u2026';
  if (measureFn(line) <= maxW) return line;
  if (measureFn(ell) >= maxW) return ell;
  let lo = 0, hi = line.length;
  while (lo < hi) {
    const mid = (lo + hi + 1) >>> 1;
    if (measureFn(line.slice(0, mid).trimEnd() + ell) <= maxW) lo = mid;
    else hi = mid - 1;
  }
  return line.slice(0, lo).trimEnd() + ell;
}

function wrapAndClampCanvasLines(raw, maxW, maxLines, ws, ellipsis, measureFn) {
  const mode = parseCssWhiteSpace(ws);
  const norm = normalizeCanvasWhiteSpace(raw, mode);
  if (!norm) return [];
  const limit = mode === 'nowrap' ? 1 : Math.max(1, Math.min(12, maxLines || 1));
  const shouldWrap = mode !== 'nowrap' && mode !== 'pre';
  const safeW = Math.max(1, maxW || 1);
  const paras = norm.split('\n');
  const out = [];
  let overflowed = false;
  for (let pi = 0; pi < paras.length; pi++) {
    const para = paras[pi];
    if (!shouldWrap) {
      if (out.length < limit) {
        out.push(ellipsis && measureFn(para) > safeW ? truncateCanvasTextWithEllipsis(para, safeW, measureFn) : para);
      } else { overflowed = true; break; }
      continue;
    }
    if (!para) {
      if (out.length < limit) out.push(''); else { overflowed = true; break; }
      continue;
    }
    const toks = mode === 'pre-wrap' ? (para.match(/\S+|\s+/g) || [para]) : para.split(' ');
    let cur = '';
    for (let ti = 0; ti < toks.length; ti++) {
      const tok = toks[ti];
      const cand = !cur ? tok : (mode === 'pre-wrap' ? cur + tok : cur + ' ' + tok);
      if (measureFn(cand) <= safeW || !cur) {
        cur = cand;
      } else {
        if (out.length + 1 < limit) {
          out.push(cur);
          cur = mode === 'pre-wrap' ? tok : tok.trimStart();
        } else {
          const rem = mode === 'pre-wrap' ? (cur + toks.slice(ti).join('')) : (cur + ' ' + toks.slice(ti).join(' '));
          out.push(ellipsis ? truncateCanvasTextWithEllipsis(rem, safeW, measureFn) : cur);
          cur = ''; overflowed = true; break;
        }
      }
    }
    if (overflowed) break;
    if (cur) {
      if (out.length + 1 >= limit && pi < paras.length - 1) {
        out.push(ellipsis ? truncateCanvasTextWithEllipsis(cur + '\u2026', safeW, measureFn) : cur);
        overflowed = true; break;
      }
      out.push(ellipsis && measureFn(cur) > safeW ? truncateCanvasTextWithEllipsis(cur, safeW, measureFn) : cur);
    }
  }
  return out.slice(0, limit);
}

function drawCanvasTextDecoration(ctx, dec, x1, x2, cy, fontSize, baseColor, extraGlobals) {
  if (!dec || !dec.line || x2 <= x1 + 0.5) return;
  const line = String(dec.line).toLowerCase();
  const style = String(dec.style || 'solid').toLowerCase();
  const thick = dec.w > 0 ? Number(dec.w) : Math.max(1, fontSize * 0.075);
  const col = dec.color ? toCssColor(evalTpl(dec.color, extraGlobals), baseColor) : baseColor;
  const drawStroke = (yPos) => {
    ctx.save();
    ctx.strokeStyle = col;
    ctx.lineWidth = thick;
    ctx.lineCap = style === 'dotted' ? 'round' : 'butt';
    if (style === 'dashed') ctx.setLineDash([thick * 3, thick * 2]);
    else if (style === 'dotted') ctx.setLineDash([Math.max(0.5, thick * 0.5), thick * 2]);
    if (style === 'double') {
      const off = Math.max(thick * 0.85, 1.2);
      ctx.beginPath(); ctx.moveTo(x1, yPos - off * 0.5); ctx.lineTo(x2, yPos - off * 0.5); ctx.stroke();
      ctx.beginPath(); ctx.moveTo(x1, yPos + off * 0.5); ctx.lineTo(x2, yPos + off * 0.5); ctx.stroke();
    } else if (style === 'wavy') {
      const step = Math.max(thick * 2.6, 4), amp = Math.max(thick * 0.9, 1.4);
      ctx.beginPath(); ctx.moveTo(x1, yPos);
      let cur = x1, up = true;
      while (cur < x2) {
        const next = Math.min(cur + step, x2), mid = (cur + next) * 0.5;
        ctx.quadraticCurveTo(mid, up ? yPos - amp : yPos + amp, next, yPos);
        cur = next; up = !up;
      }
      ctx.stroke();
    } else {
      ctx.beginPath(); ctx.moveTo(x1, yPos); ctx.lineTo(x2, yPos); ctx.stroke();
    }
    ctx.restore();
  };
  if (line.includes('underline')) drawStroke(cy + fontSize * 0.44);
  if (line.includes('line-through')) drawStroke(cy);
  if (line.includes('overline')) drawStroke(cy - fontSize * 0.46);
}

// Parse simple CSS @keyframes (opacity + transform translate/rotate/scale) into vwgt-2 AnimKeyframe stops
function parseCssTransformFns(raw) {
  const out = { x: 0, y: 0, sx: 1, sy: 1, rot: 0, unsupported: false };
  const s = String(raw || '').trim();
  if (!s || s === 'none') return out;
  const re = /([a-z0-9]+)\(([^)]*)\)/gi;
  let m, matched = 0;
  while ((m = re.exec(s)) !== null) {
    matched++;
    const fn = m[1].toLowerCase();
    const args = m[2].split(',').map(v => v.trim()).filter(Boolean);
    const num = (v, fb = 0) => { const n = parseFloat(v); return Number.isFinite(n) ? n : fb; };
    if (fn === 'translate') { out.x += num(args[0]); out.y += num(args[1] ?? '0'); }
    else if (fn === 'translatex') out.x += num(args[0]);
    else if (fn === 'translatey') out.y += num(args[0]);
    else if (fn === 'rotate' || fn === 'rotatez') {
      let deg = num(args[0]);
      if (/rad$/i.test(args[0] || '')) deg = deg * (180 / Math.PI);
      else if (/turn$/i.test(args[0] || '')) deg = deg * 360;
      out.rot += deg;
    } else if (fn === 'scale') {
      const s1 = num(args[0], 1);
      const s2 = args.length > 1 ? num(args[1], s1) : s1;
      out.sx *= s1; out.sy *= s2;
    } else if (fn === 'scalex') out.sx *= num(args[0], 1);
    else if (fn === 'scaley') out.sy *= num(args[0], 1);
    else out.unsupported = true;
  }
  if (!matched) out.unsupported = true;
  return out;
}

function parseCssKeyframes(cssText) {
  const map = new Map();
  const src = String(cssText || '').replace(/\/\*[\s\S]*?\*\//g, '');
  const re = /@(?:-\w+-)?keyframes\s+([a-zA-Z0-9_-]+)\s*\{/gi;
  let m;
  while ((m = re.exec(src)) !== null) {
    const name = m[1];
    let depth = 1, i = m.index + m[0].length;
    while (i < src.length && depth > 0) {
      if (src[i] === '{') depth++;
      else if (src[i] === '}') depth--;
      i++;
    }
    const body = src.slice(m.index + m[0].length, i - 1);
    const stops = [];
    const unsupportedProps = new Set();
    const stopRe = /([^{]+)\{([^}]*)\}/g;
    let sm;
    while ((sm = stopRe.exec(body)) !== null) {
      const selParts = sm[1].split(',').map(x => x.trim().toLowerCase()).filter(Boolean);
      const decls = sm[2].split(';').map(x => x.trim()).filter(Boolean);
      const stopProps = { x: 0, y: 0, sx: 1, sy: 1, rot: 0, a: 1 };
      let hasSupported = false;
      for (const d of decls) {
        const col = d.indexOf(':');
        if (col < 0) continue;
        const prop = d.slice(0, col).trim().toLowerCase();
        const val = d.slice(col + 1).trim();
        if (prop === 'opacity') {
          const a = parseFloat(val);
          if (Number.isFinite(a)) { stopProps.a = Math.max(0, Math.min(1, a)); hasSupported = true; }
        } else if (prop === 'transform') {
          const tf = parseCssTransformFns(val);
          stopProps.x = tf.x; stopProps.y = tf.y; stopProps.sx = tf.sx; stopProps.sy = tf.sy; stopProps.rot = tf.rot;
          if (tf.unsupported) unsupportedProps.add('transform(' + val.slice(0, 24) + ')');
          hasSupported = true;
        } else if (prop !== 'animation-timing-function') {
          unsupportedProps.add(prop);
        }
      }
      for (const sp of selParts) {
        let p = sp === 'from' ? 0 : sp === 'to' ? 100 : parseFloat(sp);
        if (!Number.isFinite(p)) continue;
        p = Math.max(0, Math.min(100, p));
        if (hasSupported || stops.length === 0) {
          stops.push({
            p,
            ...(stopProps.x ? { x: Math.round(stopProps.x * 10) / 10 } : {}),
            ...(stopProps.y ? { y: Math.round(stopProps.y * 10) / 10 } : {}),
            ...(stopProps.sx !== 1 ? { sx: Math.round(stopProps.sx * 1000) / 1000 } : {}),
            ...(stopProps.sy !== 1 ? { sy: Math.round(stopProps.sy * 1000) / 1000 } : {}),
            ...(stopProps.rot ? { rot: Math.round(stopProps.rot * 10) / 10 } : {}),
            ...(stopProps.a !== 1 ? { a: Math.round(stopProps.a * 1000) / 1000 } : {}),
          });
        }
      }
    }
    stops.sort((a, b) => a.p - b.p);
    map.set(name, { stops: stops.slice(0, 16), unsupportedProps: [...unsupportedProps] });
  }
  return map;
}

function parseCssTimeMs(raw) {
  const s = String(raw || '').trim().toLowerCase();
  if (!s) return 0;
  if (s.endsWith('ms')) return parseFloat(s) || 0;
  if (s.endsWith('s')) return (parseFloat(s) || 0) * 1000;
  return parseFloat(s) || 0;
}

function mapCssAnimationsToSpecs(cs, keyframesMap, docKind, warnOnce) {
  const namesRaw = String(cs.animationName || '').trim();
  if (!namesRaw || namesRaw === 'none' || !keyframesMap || !keyframesMap.size) return [];
  const names = namesRaw.split(',').map(s => s.trim()).filter(Boolean);
  const durs = String(cs.animationDuration || '0s').split(',').map(s => s.trim());
  const delays = String(cs.animationDelay || '0s').split(',').map(s => s.trim());
  const iters = String(cs.animationIterationCount || '1').split(',').map(s => s.trim().toLowerCase());
  const dirs = String(cs.animationDirection || 'normal').split(',').map(s => s.trim().toLowerCase());
  const eases = String(cs.animationTimingFunction || 'ease').split(',').map(s => s.trim().toLowerCase());
  const specs = [];
  for (let i = 0; i < names.length; i++) {
    const name = names[i];
    if (!name || name === 'none') continue;
    const kfDef = keyframesMap.get(name);
    if (!kfDef || kfDef.stops.length < 2) {
      warnOnce && warnOnce(`@keyframes "${name}" could not be mapped (needs at least 2 opacity/transform stops)`);
      continue;
    }
    if (kfDef.unsupportedProps.length > 0) {
      warnOnce && warnOnce(`@keyframes "${name}" animates unsupported CSS properties (${kfDef.unsupportedProps.join(', ')}); only opacity and translate/rotate/scale are mapped`);
    }
    const iter = iters[i % iters.length] || '1';
    if (iter !== 'infinite') {
      warnOnce && warnOnce(`@keyframes "${name}" uses finite iteration count (${iter}); only infinite loops map to native animation`);
      continue;
    }
    const dur = Math.max(250, Math.min(60000, Math.round(parseCssTimeMs(durs[i % durs.length]) || 1000)));
    const delay = Math.max(0, Math.min(10000, Math.round(parseCssTimeMs(delays[i % delays.length]) || 0)));
    const dir = dirs[i % dirs.length] || 'normal';
    const isAlt = dir === 'alternate' || dir === 'alternate-reverse';
    const easeRaw = eases[i % eases.length] || 'ease';
    const ease = easeRaw === 'linear' ? 'straight' : 'normal';
    const kf = kfDef.stops.map(st => ({ ...st, ...(ease !== 'straight' ? { ease } : {}) }));
    specs.push({
      trigger: isAlt ? 'loop_return' : 'loop',
      action: 'complex',
      ease,
      amount: 100,
      dur,
      ...(delay > 0 ? { delay } : {}),
      kf
    });
    if (docKind !== 'wallpaper') {
      warnOnce && warnOnce(`@keyframes "${name}" mapped to loop animation (animates in Wallpaper/StandBy & Studio; home-screen widgets render a static frame)`);
    }
  }
  return specs;
}

// ---- Layer 2: Automatic Subtree Baking (SVG <foreignObject> / <svg> / <canvas> -> Embedded WebP/PNG) ----
const LIVE_DATA_ATTRS = [
  'data-touch','data-clock','data-live','data-timer','data-pager','data-each',
  'data-progress','data-chart','data-calendar','data-heatmap','data-qr',
  'data-visualizer','data-icon','data-komponent','data-blur-behind',
  'data-anim','data-x','data-y','data-rot','data-vis','data-opacity','data-when',
  'data-bg','data-color','data-shader','data-scene','data-particles'
];

const SUPPORTED_BLEND_MODES = new Set(['normal','multiply','screen','overlay','darken','lighten','soft-light','color-dodge','add','lighter','xor','src_in','source-in','src_atop','source-atop','difference','exclusion']);

function hasLiveContent(el, rawTextMap) {
  if (!el) return { live: false, reason: '' };
  const checkNode = (node) => {
    if (!node || node.nodeType !== 1) return '';
    const tag = (node.tagName || '').toLowerCase();
    if (tag === 'v-txt') return 'live formula';
    for (const a of LIVE_DATA_ATTRS) {
      if (node.hasAttribute && node.hasAttribute(a)) return a;
    }
    const dsrc = node.getAttribute && node.getAttribute('data-src');
    if (dsrc && (dsrc.includes('$') || dsrc.includes('{{'))) return 'dynamic data-src';
    return '';
  };
  const selfReason = checkNode(el);
  if (selfReason) return { live: true, reason: selfReason };
  if (typeof el.querySelectorAll === 'function') {
    for (const desc of el.querySelectorAll('*')) {
      const r = checkNode(desc);
      if (r) return { live: true, reason: r };
    }
  }
  const txt = String(el.textContent || '');
  if (/\$[^$]+\$|\{\{[^}]+\}\}/.test(txt)) return { live: true, reason: 'live formula' };
  return { live: false, reason: '' };
}

function describeElementForNotice(el) {
  if (!el) return '<element>';
  const tag = (el.tagName || 'div').toLowerCase();
  const id = el.id ? '#' + el.id : '';
  const clsStr = typeof el.className === 'string' ? el.className.trim() : (el.getAttribute ? (el.getAttribute('class') || '').trim() : '');
  const cls = clsStr ? '.' + clsStr.split(/\s+/).slice(0, 2).join('.') : '';
  return `<${tag}${id}${cls}>`;
}

function detectBakeReason(el, cs, w, h) {
  if (!el || !cs) return null;
  const tag = (el.tagName || '').toLowerCase();
  if (tag === 'canvas') return 'canvas element';
  if (tag === 'input' || tag === 'select' || tag === 'textarea' || tag === 'progress' || tag === 'meter') {
    return `form control (<${tag}>)`;
  }
  if (tag === 'svg') {
    if (typeof el.querySelector === 'function') {
      if (el.querySelector('filter,mask,clipPath,pattern,foreignObject,text,image,use')) {
        return 'SVG filter/mask/clipPath/text';
      }
      if (el.querySelector('[transform]')) {
        return 'SVG child transforms';
      }
    }
    return null;
  }
  const maskImg = String(cs.maskImage || cs.webkitMaskImage || 'none').trim().toLowerCase();
  if (maskImg && maskImg !== 'none') return 'CSS mask-image';
  // Wave 2A: gradient border-image is now compiled natively via stroke.fill (data-border-gradient)
  const borderImg = String(cs.borderImageSource || 'none').trim().toLowerCase();
  if (borderImg && borderImg !== 'none' && !/gradient\(/i.test(borderImg)) return 'CSS border-image';
  const bgImg = String(cs.backgroundImage || 'none').trim();
  if (bgImg && bgImg !== 'none') {
    const bgLayers = splitTopLevelCommas(bgImg);
    // Wave 2A: multi-layer CSS gradients now compile natively to fills[] (up to 6 layers)
    if (bgLayers.length > 6) return 'layered CSS background-image (>6 layers)';
    if (bgLayers.length > 1) {
      // All layers must be parseable gradients to compile natively
      const allGradients = bgLayers.every(l => !!parseCssGradient(l, w || 100, h || 100));
      if (!allGradients) return 'layered CSS background-image (non-gradient layer)';
    }
    if (/repeating-(?:linear|radial|conic)-gradient\(/i.test(bgImg)) return 'repeating CSS gradient';
    if (/(?:radial|conic)-gradient\([^)]*\bat\b/i.test(bgImg) && !/\bat\s+(?:center|50%\s+50%)\b/i.test(bgImg)) {
      return 'positioned radial/conic gradient';
    }
    const isGrad = /gradient\(/i.test(bgImg);
    if (isGrad) {
      const bgSz = String(cs.backgroundSize || 'auto').trim().toLowerCase();
      if (bgSz && bgSz !== 'auto' && bgSz !== 'auto auto' && bgSz !== '100% 100%' && bgSz !== '100%' && bgSz !== 'cover') {
        return 'sized/tiled CSS gradient';
      }
    }
  }
  const flt = String(cs.filter || 'none').trim().toLowerCase();
  if (flt && flt !== 'none') {
    if (tag !== 'img') return 'CSS filter';
    // Wave 2A: hue-rotate on img now compiles natively; drop-shadow/opacity/url still need baking
    if (/(?:drop-shadow|opacity|url)\(/i.test(flt)) return 'complex CSS filter';
    // hue-rotate alone is fine (native), but combined with other unhandled filters still bakes
    const withoutHue = flt.replace(/hue-rotate\([^)]*\)/gi, '').trim();
    if (withoutHue && withoutHue !== 'none' && !/^(blur|saturate|brightness|contrast|grayscale|sepia|invert)\(/i.test(withoutHue)) {
      // Check if remaining filters are all natively handled
      const nativeFilters = ['blur','saturate','brightness','contrast','grayscale','sepia','invert'];
      const remaining = withoutHue.split(/\s+/).filter(f => f && f !== 'none');
      const allNative = remaining.every(f => nativeFilters.some(nf => f.startsWith(nf + '(')));
      if (!allNative) return 'complex CSS filter';
    }
  }
  const cp = String(cs.clipPath || 'none').trim();
  if (cp && cp !== 'none' && !clipPathToSvgD(cp, w || 100, h || 100)) {
    return 'complex CSS clip-path';
  }
  const tr = String(cs.transform || 'none').trim();
  if (tr && tr !== 'none') {
    if (tr.startsWith('matrix3d(')) return 'CSS 3D transform';
    // Wave 2A: static rotateX/rotateY/perspective now compile natively
    const withoutStatic3d = tr.replace(/(?:rotateX|rotateY|perspective)\([^)]*\)/gi, '').trim();
    if (withoutStatic3d && withoutStatic3d !== 'none') {
      const mm = withoutStatic3d.match(/^matrix\(([^)]+)\)/);
      if (mm) {
        const p = mm[1].split(',').map(Number);
        if (p.length >= 4 && Number.isFinite(p[0])) {
          const dot = Math.abs(p[0] * p[2] + p[1] * p[3]);
          const len = Math.max(1e-4, Math.hypot(p[0], p[1]) * Math.hypot(p[2], p[3]));
          if (dot / len > 0.05) return 'CSS skew transform';
        }
      }
    }
  }
  const wm = String(cs.writingMode || 'horizontal-tb').trim().toLowerCase();
  if (wm && wm !== 'horizontal-tb') return `CSS writing-mode (${wm})`;
  const bmRaw = String(cs.mixBlendMode || 'normal').trim().toLowerCase();
  const bm = bmRaw === 'lighter' ? 'add' : bmRaw === 'source-in' ? 'src_in' : bmRaw === 'source-atop' ? 'src_atop' : bmRaw;
  if (bm && bm !== 'normal' && !SUPPORTED_BLEND_MODES.has(bm)) return `CSS mix-blend-mode (${bmRaw})`;
  return null;
}

function selectBakeDensity(w, h, remainingBytes) {
  const area = Math.max(1, (w || 1) * (h || 1));
  if (remainingBytes < 28 * 1024 || area > 90000) return 1;
  if (remainingBytes < 64 * 1024 || area > 40000) return 1.5;
  return 2;
}

function computeBakeKey(str) {
  let h = 2166136261;
  for (let i = 0; i < str.length; i++) {
    h ^= str.charCodeAt(i);
    h = Math.imul(h, 16777619);
  }
  return (h >>> 0).toString(36) + '_' + str.length;
}

const BAKE_INLINE_PROPS = [
  'display','position','width','height','min-width','min-height','max-width','max-height',
  'box-sizing','padding','border','border-top','border-right','border-bottom','border-left',
  'border-radius','border-image','outline','outline-offset',
  'background','background-color','background-image','background-size','background-position','background-repeat','background-clip','-webkit-background-clip',
  'box-shadow','text-shadow','opacity','transform','transform-origin','filter','clip-path',
  'mask-image','-webkit-mask-image','mask-size','-webkit-mask-size','mask-position','-webkit-mask-position','mask-repeat','-webkit-mask-repeat',
  'mix-blend-mode','overflow','overflow-x','overflow-y','color','font-family','font-size','font-weight','font-style',
  'letter-spacing','line-height','text-align','text-transform','text-decoration','text-overflow','white-space','writing-mode',
  'flex','flex-direction','flex-wrap','justify-content','align-items','align-content','gap','row-gap','column-gap',
  'grid-template-columns','grid-template-rows','grid-column','grid-row','place-items','object-fit','object-position',
  'fill','stroke','stroke-width','stroke-dasharray','fill-rule','accent-color','appearance'
];

function buildBakeSvgMarkup(el, win, w, h) {
  const safeW = Math.max(1, Math.ceil(w));
  const safeH = Math.max(1, Math.ceil(h));
  const tag = (el.tagName || '').toLowerCase();
  let hasRemoteResource = false;
  if (tag === 'svg') {
    const clone = el.cloneNode(true);
    clone.setAttribute('xmlns', 'http://www.w3.org/2000/svg');
    clone.setAttribute('width', String(safeW));
    clone.setAttribute('height', String(safeH));
    const cs = win.getComputedStyle(el);
    if (cs.color) clone.style.color = cs.color;
    const raw = typeof XMLSerializer !== 'undefined' ? new XMLSerializer().serializeToString(clone) : clone.outerHTML;
    if (/https?:\/\//i.test(raw)) hasRemoteResource = true;
    return { svg: raw, w: safeW, h: safeH, hasRemoteResource };
  }
  const clone = el.cloneNode(true);
  const inlineTree = (srcNode, dstNode, isRoot) => {
    if (!srcNode || !dstNode || srcNode.nodeType !== 1) return;
    const ncs = win.getComputedStyle(srcNode);
    const parts = [];
    for (const p of BAKE_INLINE_PROPS) {
      const v = ncs.getPropertyValue(p);
      if (v) parts.push(`${p}:${v}`);
    }
    if (isRoot) {
      parts.push(`margin:0`, `position:static`, `left:auto`, `top:auto`, `width:${safeW}px`, `height:${safeH}px`, `box-sizing:border-box`);
    }
    dstNode.setAttribute('style', parts.join(';'));
    if (srcNode.tagName && srcNode.tagName.toLowerCase() === 'img') {
      const s = srcNode.getAttribute('src') || '';
      if (/^https?:\/\//i.test(s)) hasRemoteResource = true;
    }
    const bgI = ncs.backgroundImage || '';
    if (/url\(\s*['"]?https?:\/\//i.test(bgI)) hasRemoteResource = true;
    if (srcNode.tagName && /^(input|textarea|select)$/i.test(srcNode.tagName)) {
      if ('value' in srcNode && srcNode.value != null) dstNode.setAttribute('value', String(srcNode.value));
      if ('checked' in srcNode && srcNode.checked) dstNode.setAttribute('checked', 'checked');
    }
    const sc = srcNode.children || [];
    const dc = dstNode.children || [];
    for (let i = 0; i < sc.length && i < dc.length; i++) inlineTree(sc[i], dc[i], false);
  };
  inlineTree(el, clone, true);
  clone.setAttribute('xmlns', 'http://www.w3.org/1999/xhtml');
  const inner = typeof XMLSerializer !== 'undefined' ? new XMLSerializer().serializeToString(clone) : clone.outerHTML;
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="${safeW}" height="${safeH}"><foreignObject width="100%" height="100%" x="0" y="0">${inner}</foreignObject></svg>`;
  return { svg, w: safeW, h: safeH, hasRemoteResource };
}

const bakedImageCache = new Map();
const _pendingBakeKeys = new Set();
let _bakePassScheduled = false;

function encodeCanvasCompact(canvas, preferSmall) {
  const candidates = [];
  try {
    const webp = canvas.toDataURL('image/webp', preferSmall ? 0.78 : 0.88);
    if (webp && webp.startsWith('data:image/webp;base64,')) candidates.push(webp);
  } catch (e) { return { error: 'cross-origin resource tainted canvas' }; }
  try {
    const png = canvas.toDataURL('image/png');
    if (png && png.startsWith('data:image/png;base64,')) candidates.push(png);
  } catch (e) { return { error: 'cross-origin resource tainted canvas' }; }
  if (!candidates.length) return { error: 'browser canvas export returned empty image' };
  candidates.sort((a, b) => a.length - b.length);
  return { dataUrl: candidates[0], bytes: candidates[0].length };
}

function bakeElementAsync(job) {
  return new Promise((resolve) => {
    if (typeof document === 'undefined' || typeof Image === 'undefined') {
      resolve({ failed: true, reason: 'no browser canvas available' });
      return;
    }
    const img = new Image();
    img.onload = () => {
      try {
        const scales = [job.scale, ...(job.scale > 1 ? [1] : [])];
        let best = null;
        for (const sc of scales) {
          const c = document.createElement('canvas');
          c.width = Math.max(1, Math.round(job.w * sc));
          c.height = Math.max(1, Math.round(job.h * sc));
          const ctx = c.getContext('2d');
          ctx.scale(sc, sc);
          ctx.drawImage(img, 0, 0, job.w, job.h);
          const enc = encodeCanvasCompact(c, sc === 1);
          if (enc.error) { resolve({ failed: true, reason: enc.error }); return; }
          best = { dataUrl: enc.dataUrl, bytes: enc.bytes, scale: sc };
          if (enc.bytes <= job.maxBytes) break;
        }
        resolve(best || { failed: true, reason: 'could not encode baked bitmap' });
      } catch (e) {
        resolve({ failed: true, reason: e?.name === 'SecurityError' ? 'cross-origin resource tainted canvas' : (e?.message || 'canvas draw failed') });
      }
    };
    img.onerror = () => resolve({ failed: true, reason: job.hasRemoteResource ? 'remote resource could not be embedded into baked image' : 'SVG foreignObject rasterization failed' });
    img.src = 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(job.svg);
  });
}

function scheduleBakePass(jobs, onDone) {
  const fresh = (jobs || []).filter(j => !bakedImageCache.has(j.key) && !_pendingBakeKeys.has(j.key));
  if (!fresh.length || typeof document === 'undefined') return;
  for (const j of fresh) _pendingBakeKeys.add(j.key);
  Promise.all(fresh.map(async (j) => {
    const res = await bakeElementAsync(j);
    if (bakedImageCache.size >= 48) {
      const oldest = bakedImageCache.keys().next().value;
      if (oldest) bakedImageCache.delete(oldest);
    }
    bakedImageCache.set(j.key, res);
    _pendingBakeKeys.delete(j.key);
  })).then(() => {
    if (typeof onDone === 'function') onDone();
  });
}

async function compileHtmlToWidgetDocAsync(htmlInput, cssInput, opts = {}) {
  let res = compileHtmlToWidgetDoc(htmlInput, cssInput, opts);
  if (res.pendingBakes && res.pendingBakes.length > 0 && typeof document !== 'undefined') {
    await Promise.all(res.pendingBakes.map(async (j) => {
      if (!bakedImageCache.has(j.key)) {
        bakedImageCache.set(j.key, await bakeElementAsync(j));
      }
    }));
    res = compileHtmlToWidgetDoc(htmlInput, cssInput, opts);
  }
  // Headless callers capture a single frame, without the Studio's image-load redraw.
  if (res.bakedBytes) {
    const preload = async layer => {
      if (layer.type === 'image' && layer.source?.startsWith('data:image/') && !imgCache.get(layer.source)) {
        const image = new Image();
        image.src = layer.source;
        await image.decode();
        imgCache.set(layer.source, image);
      }
      if (layer.children) await Promise.all(layer.children.map(preload));
    };
    await preload(res.doc.root);
  }
  return res;
}

// ---- Layer 3: Plain-English Unsupported Input Diagnostics & No-Silent-Drop CSS Property Auditor ----
function inspectUnsupportedInput(rawHtml, rawCss, docKind) {
  const notices = [];
  const add = (msg) => { if (!notices.includes(msg)) notices.push(msg); };
  const html = String(rawHtml || '');
  const css = String(rawCss || '');
  if (/<script\b/i.test(html)) {
    add('<script> removed: Android widgets have no JavaScript engine (use $...$ / {{...}} formulas or data-touch actions)');
  }
  const eventMatches = [...html.matchAll(/\s(on[a-z]{2,20})\s*=/gi)].map(m => m[1].toLowerCase());
  if (eventMatches.length > 0) {
    const uniq = [...new Set(eventMatches)].slice(0, 4).join(', ');
    add(`Event handlers (${uniq}) removed: Android widgets cannot run JS events (use data-touch actions)`);
  }
  const mediaTags = [...html.matchAll(/<(video|audio|iframe|object|embed)\b/gi)].map(m => '<' + m[1].toLowerCase() + '>');
  if (mediaTags.length > 0) {
    add(`${[...new Set(mediaTags)].join('/')} unsupported: Android widgets cannot embed video, audio, or iframes`);
  }
  if (/<textarea\b/i.test(html) || /<input\b(?![^>]*type\s*=\s*['"]?(?:hidden|button|submit|reset|checkbox|radio|range|color)['"]?)/i.test(html)) {
    add('Text inputs (<input>/<textarea>) cannot accept typing in an Android widget (use data-touch actions or Quick Globals)');
  }
  if (/@import\b/i.test(css) || /<link\b[^>]*stylesheet/i.test(html)) {
    add('External stylesheets (@import / <link>) removed: Android widgets cannot fetch external CSS at runtime; paste styles into the CSS tab');
  }
  const pseudoMatches = [...css.matchAll(/:(hover|focus|active|focus-within|focus-visible)\b/gi)].map(m => ':' + m[1].toLowerCase());
  if (pseudoMatches.length > 0) {
    add(`CSS ${[...new Set(pseudoMatches)].join('/')} states ignored: home-screen widgets have no pointer hover or keyboard focus`);
  }
  if (docKind !== 'wallpaper' && /(?:^|[;{]\s*)transition(?:-[a-z]+)?\s*:\s*(?!none\b|0s?\b)/im.test(css + '\n' + html)) {
    add('CSS transitions ignored on widgets: Android home-screen widgets are static bitmaps between updates');
  }
  if (/@(?:media|container)\b/i.test(css)) {
    add('@media/@container queries evaluate at the current Studio size only (vwgt-2 uses data-when="compact|wide|tall|large" for per-size visibility)');
  }
  if (/(?:src\s*=\s*['"]http:\/\/|url\(\s*['"]?http:\/\/)/i.test(html + '\n' + css)) {
    add('Insecure http:// remote resource blocked on Android (use https:// or an embedded data: URI)');
  }
  return notices;
}

const HANDLED_CSS_PROPS = new Set([
  // Layout & sizing (resolved automatically by browser layout engine via getBoundingClientRect)
  'display','position','top','right','bottom','left','inset','inset-block','inset-inline','inset-block-start','inset-block-end','inset-inline-start','inset-inline-end',
  'width','height','min-width','min-height','max-width','max-height','inline-size','block-size','aspect-ratio','box-sizing',
  'margin','margin-top','margin-right','margin-bottom','margin-left','margin-block','margin-inline',
  'padding','padding-top','padding-right','padding-bottom','padding-left','padding-block','padding-inline',
  'flex','flex-grow','flex-shrink','flex-basis','flex-direction','flex-wrap','flex-flow','order',
  'align-items','align-self','align-content','justify-content','justify-items','justify-self','place-items','place-content','place-self',
  'gap','row-gap','column-gap','grid','grid-template','grid-template-columns','grid-template-rows','grid-template-areas',
  'grid-auto-columns','grid-auto-rows','grid-auto-flow','grid-column','grid-column-start','grid-column-end','grid-row','grid-row-start','grid-row-end','grid-area',
  'float','clear','vertical-align','z-index','contain','container','container-type','container-name','direction','table-layout','border-collapse','border-spacing','empty-cells',
  // Natively mapped visual, typography, border, outline, shadow, transform, clipping, and SVG properties
  'background','background-color','background-image','background-size','background-position','background-position-x','background-position-y','background-repeat','background-clip','-webkit-background-clip',
  'border','border-width','border-style','border-color','border-top','border-right','border-bottom','border-left',
  'border-top-width','border-right-width','border-bottom-width','border-left-width',
  'border-top-style','border-right-style','border-bottom-style','border-left-style',
  'border-top-color','border-right-color','border-bottom-color','border-left-color',
  'border-radius','border-top-left-radius','border-top-right-radius','border-bottom-right-radius','border-bottom-left-radius',
  'outline','outline-width','outline-style','outline-color','outline-offset',
  'box-shadow','text-shadow','opacity','transform','clip-path','mix-blend-mode','overflow','overflow-x','overflow-y','visibility',
  'color','font','font-family','font-size','font-weight','font-style','letter-spacing','line-height','word-spacing','font-variation-settings','font-optical-sizing',
  'text-align','text-transform','text-overflow','-webkit-line-clamp','line-clamp','-webkit-box-orient','white-space',
  'text-decoration','text-decoration-line','text-decoration-color','text-decoration-style','text-decoration-thickness',
  'object-fit','object-position','content','fill','stroke','stroke-width','stroke-dasharray','fill-rule','transform-origin','perspective',
  // Non-visual browser UI hints
  'cursor','user-select','-webkit-user-select','pointer-events','touch-action','-webkit-font-smoothing','-moz-osx-font-smoothing','-webkit-tap-highlight-color',
  // Separately handled / specifically warned
  'transition','transition-property','transition-duration','transition-timing-function','transition-delay',
  'animation','animation-name','animation-duration','animation-delay','animation-iteration-count','animation-direction','animation-timing-function','animation-fill-mode','animation-play-state',
  'backdrop-filter','-webkit-backdrop-filter'
]);

const BAKED_CSS_PROPS = new Set([
  'mask','mask-image','-webkit-mask-image','mask-size','-webkit-mask-size','mask-position','-webkit-mask-position','mask-repeat','-webkit-mask-repeat',
  'filter','border-image','border-image-source','border-image-slice','border-image-width','border-image-repeat','writing-mode'
]);

function extractAuthoredCssProperties(cssText, htmlText) {
  const props = new Set();
  // Strip comments, @font-face blocks, and @keyframes blocks before scanning property names
  let cleaned = String(cssText || '').replace(/\/\*[\s\S]*?\*\//g, '');
  cleaned = cleaned.replace(/@(?:font-face|(?:-\w+-)?keyframes)\s*[^{]*\{(?:[^{}]*|\{[^{}]*\})*\}/gi, '');
  for (const m of cleaned.matchAll(/(?:^|[;{\s])([a-z-]+)\s*:/gi)) {
    const p = m[1].toLowerCase();
    if (!p.startsWith('--') && p.length > 1) props.add(p);
  }
  const html = String(htmlText || '');
  for (const sm of html.matchAll(/\bstyle\s*=\s*(?:"([^"]*)"|'([^']*)')/gi)) {
    const body = sm[1] ?? sm[2] ?? '';
    for (const pm of body.matchAll(/(?:^|[;\s])([a-z-]+)\s*:/gi)) {
      const p = pm[1].toLowerCase();
      if (!p.startsWith('--') && p.length > 1) props.add(p);
    }
  }
  return props;
}

function auditUnsupportedComputedStyles(el, cs, wasBaked, droppedProps) {
  if (!el || !cs || wasBaked) return;
  const tag = (el.tagName || '').toLowerCase();
  if (cs.backgroundBlendMode && cs.backgroundBlendMode !== 'normal') droppedProps.add('background-blend-mode');
  if (cs.backgroundAttachment && cs.backgroundAttachment !== 'scroll') droppedProps.add('background-attachment');
  if (cs.textIndent && cs.textIndent !== '0px') droppedProps.add('text-indent');
  // Wave 2A: word-spacing now compiles natively to TextLayer.wordSp
  if (cs.fontVariantCaps && cs.fontVariantCaps !== 'normal') droppedProps.add('font-variant-caps');
  if (cs.textAlign === 'justify') droppedProps.add('text-align: justify');
  if (cs.columnCount && cs.columnCount !== 'auto') droppedProps.add('column-count');
  // Wave 2A: perspective now compiles natively to LayerTransform.persp
  if (cs.webkitTextStrokeWidth && cs.webkitTextStrokeWidth !== '0px') droppedProps.add('-webkit-text-stroke');
  if (cs.textUnderlineOffset && cs.textUnderlineOffset !== 'auto' && cs.textUnderlineOffset !== '0px') droppedProps.add('text-underline-offset');
  if (tag === 'li' && cs.listStyleType && cs.listStyleType !== 'none') droppedProps.add('list-style-type');
  for (const side of ['borderTopStyle','borderRightStyle','borderBottomStyle','borderLeftStyle']) {
    const st = cs[side];
    if (st === 'double' || st === 'groove' || st === 'ridge' || st === 'inset' || st === 'outset') {
      droppedProps.add(`border-style: ${st}`);
    }
  }
  // If an element needed baking (e.g. mask-image / non-img filter) but was skipped (live content or cap), flag those props too
  const maskImg = String(cs.maskImage || cs.webkitMaskImage || 'none').trim().toLowerCase();
  if (maskImg && maskImg !== 'none') droppedProps.add('mask-image');
  const borderImg = String(cs.borderImageSource || 'none').trim().toLowerCase();
  if (borderImg && borderImg !== 'none') droppedProps.add('border-image');
  if (tag !== 'img' && cs.filter && cs.filter !== 'none') droppedProps.add('filter');
  const wm = String(cs.writingMode || 'horizontal-tb').trim().toLowerCase();
  if (wm && wm !== 'horizontal-tb') droppedProps.add('writing-mode');
  const bmRaw2 = String(cs.mixBlendMode || 'normal').trim().toLowerCase();
  const bm2 = bmRaw2 === 'lighter' ? 'add' : bmRaw2 === 'source-in' ? 'src_in' : bmRaw2 === 'source-atop' ? 'src_atop' : bmRaw2;
  if (bm2 && bm2 !== 'normal' && !SUPPORTED_BLEND_MODES.has(bm2)) droppedProps.add(`mix-blend-mode: ${bmRaw2}`);
}

/**
 * Universal client-side vhtml-2 (HTML/CSS + data-*) -> Native Android Skia IR (vwgt-2) Compiler.
 * Compiles Flexbox/Grid, CSS Color 4, N-stop gradients, multi-color SVG paths, clip-path,
 * per-side borders, multi/inset shadows, gradient text, ::before/::after, data-each RepeatLayer,
 * data-heatmap, data-qr, data-texture, data-blur-behind, data-when, plus enforced budgets.
 */
function compileHtmlToWidgetDoc(htmlInput, cssInput, opts = {}) {
  const W = opts.w || widgetW || 336;
  const H = opts.h || widgetH || 168;
  let frame = typeof document !== 'undefined' ? document.getElementById('compileFrame') : null;
  if (!frame && typeof document !== 'undefined' && document.body && typeof document.createElement === 'function') {
    frame = document.createElement('iframe');
    frame.id = 'compileFrame';
    frame.setAttribute('sandbox', 'allow-same-origin');
    frame.style.cssText = 'position:fixed;left:-9999px;top:-9999px;width:400px;height:400px;border:0;visibility:hidden;pointer-events:none;';
    document.body.appendChild(frame);
  }
  if (frame) {
    frame.style.width = Math.max(W + 32, 420) + 'px';
    frame.style.height = Math.max(H + 32, 420) + 'px';
  }
  const warnings = [];
  const warnOnce = (msg) => { if (!warnings.includes(msg)) warnings.push(msg); };
  const docKind = (opts.kind || (H >= 560 && W <= 480 ? 'wallpaper' : (doc.kind || 'widget'))).toLowerCase() === 'wallpaper' ? 'wallpaper' : 'widget';
  for (const n of inspectUnsupportedInput(htmlInput, cssInput, docKind)) warnOnce(n);
  const safeHtml = sanitizeUserHtml(htmlInput);
  const safeCss = sanitizeUserCss(cssInput);
  let sceneConfig = parseSceneConfig(opts.scene);
  if (typeof htmlInput === 'string') {
    // Wave 2A SceneConfig: <meta name="alloy-fps"> and <meta name="alloy-battery-mode">
    const mFps = htmlInput.match(/<meta\b[^>]*name=["']alloy-fps["'][^>]*content=["']([^"']+)["'][^>]*>/i)
      || htmlInput.match(/<meta\b[^>]*content=["']([^"']+)["'][^>]*name=["']alloy-fps["'][^>]*>/i);
    const mBattery = htmlInput.match(/<meta\b[^>]*name=["']alloy-battery-mode["'][^>]*content=["']([^"']+)["'][^>]*>/i)
      || htmlInput.match(/<meta\b[^>]*content=["']([^"']+)["'][^>]*name=["']alloy-battery-mode["'][^>]*>/i);
    const metaFps = mFps ? mFps[1] : undefined;
    const metaBattery = mBattery ? mBattery[1] : undefined;
    if (!sceneConfig) {
      const mScene = htmlInput.match(/<meta\b[^>]*name=["']alloy-scene["'][^>]*content=["']([^"']+)["'][^>]*>/i)
        || htmlInput.match(/<meta\b[^>]*content=["']([^"']+)["'][^>]*name=["']alloy-scene["'][^>]*>/i);
      if (mScene) sceneConfig = parseSceneConfig(mScene[1], undefined, undefined, metaFps, metaBattery);
    }
    if (!sceneConfig && (metaFps != null || metaBattery != null)) {
      sceneConfig = parseSceneConfig({ ripple: false }, undefined, undefined, metaFps, metaBattery);
    }
  }
  const fontResult = extractFontFaces(safeCss, studioFonts, warnOnce);
  const embeddedFontNames = Object.keys(fontResult.fonts);
  const keyframesMap = parseCssKeyframes(safeCss);
  const authoredProps = extractAuthoredCssProperties(safeCss, safeHtml);
  const droppedProps = new Set();
  const bakedElements = [];
  const pendingBakes = [];
  let bakedBytesTotal = 0;

  if (/backdrop-filter/i.test(safeHtml + safeCss)) warnOnce('Use data-blur-behind="12" for intra-widget glass (Android widgets cannot blur the OS wallpaper)');

  // Extract typed CSS variables + explicit [data-global] declarations -> mergedGlobals
  const cssVarGlobals = extractCssVarGlobals(safeCss, safeHtml);
  const mergedGlobals = [...(doc.globals || [])];
  for (const g of cssVarGlobals) {
    const idx = mergedGlobals.findIndex(x => x.name === g.name);
    if (idx < 0) mergedGlobals.push(g);
    else if (g.options || g.min !== undefined) Object.assign(mergedGlobals[idx], g, { value: mergedGlobals[idx].value || g.value });
  }

  // Formula-aware pre-pass + [data-global] extraction (preserves both $...$ AND {{ ... }})
  const rawTextMap = new Map();
  let rawCounter = 0;
  const apiSpecs = [];
  const flows = [];
  const parser = new DOMParser();
  const tempDoc = parser.parseFromString('<div id="__pre">' + safeHtml + '</div>', 'text/html');
  const preRoot = tempDoc.getElementById('__pre');
  if (preRoot) {
    for (const gel of [...preRoot.querySelectorAll('[data-global]')]) {
      const gname = (gel.getAttribute('data-global') || '').trim().toLowerCase().replace(/[^a-z0-9_]/g, '');
      if (gname) {
        const gobj = {
          name: gname,
          type: (gel.getAttribute('data-type') || 'text').toLowerCase(),
          label: gel.getAttribute('data-label') || gname,
          value: gel.getAttribute('data-value') ?? '',
          ...(gel.hasAttribute('data-options') ? { options: gel.getAttribute('data-options').split(',').map(s => s.trim()).filter(Boolean) } : {}),
          ...(gel.hasAttribute('data-min') ? { min: parseFloat(gel.getAttribute('data-min')) } : {}),
          ...(gel.hasAttribute('data-max') ? { max: parseFloat(gel.getAttribute('data-max')) } : {}),
          ...(gel.hasAttribute('data-step') ? { step: parseFloat(gel.getAttribute('data-step')) } : {})
        };
        const exIdx = mergedGlobals.findIndex(x => x.name === gname);
        if (exIdx < 0) mergedGlobals.push(gobj); else Object.assign(mergedGlobals[exIdx], gobj, { value: mergedGlobals[exIdx].value || gobj.value });
      }
      gel.remove();
    }
    // [data-state] declarations: scoped state (widget|scene) with persist flag -> doc.globals
    for (const sel of [...preRoot.querySelectorAll('[data-state]')]) {
      const sname = (sel.getAttribute('data-state') || '').trim().toLowerCase().replace(/[^a-z0-9_]/g, '');
      if (sname) {
        const scope = (sel.getAttribute('data-scope') || 'widget').toLowerCase() === 'scene' ? 'scene' : 'widget';
        const gobj = {
          name: sname,
          type: (sel.getAttribute('data-type') || 'text').toLowerCase(),
          label: sel.getAttribute('data-label') || sname,
          value: sel.getAttribute('data-default') ?? sel.getAttribute('data-value') ?? '',
          scope,
          persist: (sel.getAttribute('data-persist') || 'true').toLowerCase() !== 'false',
          ...(sel.hasAttribute('data-options') ? { options: sel.getAttribute('data-options').split(',').map(s => s.trim()).filter(Boolean) } : {}),
          ...(sel.hasAttribute('data-min') ? { min: parseFloat(sel.getAttribute('data-min')) } : {}),
          ...(sel.hasAttribute('data-max') ? { max: parseFloat(sel.getAttribute('data-max')) } : {}),
          ...(sel.hasAttribute('data-step') ? { step: parseFloat(sel.getAttribute('data-step')) } : {})
        };
        const exIdx = mergedGlobals.findIndex(x => x.name === sname);
        if (exIdx < 0) mergedGlobals.push(gobj); else Object.assign(mergedGlobals[exIdx], gobj, { value: mergedGlobals[exIdx].value || gobj.value });
        // Seed sim.sceneVars for scene-scoped state that isn't set yet
        if (scope === 'scene') {
          if (!sim.sceneVars) sim.sceneVars = {};
          if (sim.sceneVars[sname] === undefined) sim.sceneVars[sname] = gobj.value;
        }
      }
      sel.remove();
    }
    for (const ael of [...preRoot.querySelectorAll('[data-api]')]) {
      const spec = parseApiMarker(ael);
      if (!spec) warnOnce(`<Api id="${ael.getAttribute('data-api') || ''}"> needs an id and an http(s) url`);
      else if (apiSpecs.some(x => x.id === spec.id)) warnOnce(`<Api id="${spec.id}"> is declared twice`);
      else apiSpecs.push(spec);
      ael.remove();
    }
    for (const fel of [...preRoot.querySelectorAll('[data-flow]')]) {
      const flow = parseFlowMarker(fel, flows.length, warnOnce);
      if (flow && flows.some(x => x.id === flow.id)) warnOnce(`<Flow id="${flow.id}"> is declared twice`);
      else if (flow && flows.length >= MAX_FLOWS) warnOnce(`A widget can have at most ${MAX_FLOWS} flows`);
      else if (flow) flows.push(flow);
      fel.remove();
    }
  }
  const activeVarOverrides = mergedGlobals.map(g => `--${g.name.replace(/_/g, '-')}: ${g.value};`).join('\n');

  // Measure BBCode as the runs it draws ([size=0.6]%[/size] is a 0.6em "%"), not as literal markup.
  function setMeasuredText(span, value) {
    if (!BBCODE_TAG_RE.test(value)) { span.textContent = value; return; }
    for (const run of parseBbCode(value)) {
      const s = tempDoc.createElement('span');
      s.textContent = run.text;
      s.style.cssText = `font-size:${run.scale}em;${run.bold ? 'font-weight:700;' : ''}${run.italic ? 'font-style:italic;' : ''}`;
      span.appendChild(s);
    }
  }
  function preWalk(node, scopedGlobals) {
    for (const child of [...node.childNodes]) {
      if (child.nodeType === 3) {
        const [, lead, core, trail] = (child.nodeValue || '').match(/^([ \t\n\r\f]*)([\s\S]*?)([ \t\n\r\f]*)$/);
        if (core && (core.includes('$') || core.includes('{{') || BBCODE_TAG_RE.test(core))) {
          const rid = 'r' + (++rawCounter);
          rawTextMap.set(rid, core);
          const span = tempDoc.createElement('v-txt');
          span.setAttribute('data-vraw', rid);
          setMeasuredText(span, evalTpl(core, scopedGlobals) || 'Sample');
          // Keep the surrounding spaces so they collapse against the neighbouring runs like CSS does.
          child.replaceWith(lead, span, trail);
        }
      } else if (child.nodeType === 1 && child.tagName.toLowerCase() !== 'svg') {
        let nextGlobals = scopedGlobals;
        if (child.hasAttribute('data-each')) {
          const sampleItems = resolveRepeatItemsWeb({ source: child.getAttribute('data-each'), limit: 1 }, scopedGlobals);
          if (sampleItems.length > 0) {
            nextGlobals = buildRepeatItemGlobals(scopedGlobals, child.getAttribute('data-as') || 'item', 0, sampleItems[0]);
          }
        }
        preWalk(child, nextGlobals);
      }
    }
  }
  if (preRoot) preWalk(preRoot, mergedGlobals);
  // Keep remote <img> sources out of the hidden compile iframe's network stack while preserving them
  // as data-alloy-remote-src for compileElement (the iframe CSP also blocks remote images).
  if (preRoot) {
    for (const imgEl of [...preRoot.querySelectorAll('img')]) {
      const rawSrc = imgEl.getAttribute('src');
      if (rawSrc && /^(?:https?:)?\/\//i.test(rawSrc.replace(/[\u0000-\u0020]+/g, ''))) {
        imgEl.setAttribute('data-alloy-remote-src', rawSrc);
        imgEl.removeAttribute('src');
      }
    }
  }
  const measuredHtml = preRoot ? preRoot.innerHTML : safeHtml;

  if (!frame || !frame.contentDocument) {
    return {
      doc: {
        format: 'vwgt', v: 2, id: doc.id || newId('vw'), name: opts.name || doc.name || 'Widget',
        category: doc.category || 'Custom', w: W, h: H, scaleMode: 'fit',
        bg: { fill: { mode: 'solid', color: '#FFFFFF' }, radius: 26, stroke: { w: 1, color: '#DCE2EC' }, pad: 0 },
        globals: mergedGlobals,
        ...(apiSpecs.length ? { apiSpecs } : {}),
        ...(flows.length ? { flows } : {}),
        ...(fontResult.fontCount > 0 ? { fonts: fontResult.fonts } : {}),
        root: { id: 'root', type: 'overlap', name: 'Root', t: { anchor: 'c', w: 'match', h: 'match' }, children: [] },
        rootTouch: { type: 'open_editor' }
      },
      layerCount: 0, pathOps: 0, blurCount: 0, bytes: 0, fontCount: fontResult.fontCount, fontBytes: fontResult.fontBytes, globalCount: mergedGlobals.length, warnings
    };
  }

  frame.style.width = W + 'px';
  frame.style.height = H + 'px';
  const idoc = frame.contentDocument;
  idoc.open();
  idoc.write(`<!doctype html><html><head><meta charset="utf-8"><meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'unsafe-inline'; img-src data:; font-src data:;"><style>
    * { box-sizing: border-box; margin: 0; padding: 0; }
    img, svg { display: block; vertical-align: middle; } /* Tailwind preflight: no inline baseline/descender gap under icons */
    html, body { width: ${W}px; height: ${H}px; overflow: hidden; background: transparent; font-family: -apple-system, BlinkMacSystemFont, "Inter", "Segoe UI", Roboto, sans-serif; }
    v-txt { display: inline; font: inherit; color: inherit; }
    ${safeCss}
    ${fontResult.inlineCss}
    :root { ${activeVarOverrides} }
  </style></head><body><div id="__vroot" style="position:relative;width:${W}px;height:${H}px;overflow:hidden;">${measuredHtml}</div></body></html>`);
  idoc.close();

  const win = frame.contentWindow;
  const vroot = idoc.getElementById('__vroot');
  const rootRect = vroot.getBoundingClientRect();

  let bgSpec = { fill: { mode: 'solid', color: '#FFFFFF' }, radius: 26, stroke: { w: 1, color: '#DCE2EC' }, pad: 0 };
  let rootTouch = { type: 'open_editor' };
  const rootLayers = [];
  let seq = 0, totalCount = 0, totalPathOps = 0, totalBlurs = 0, totalShaders = 0, totalParticleLayers = 0;

  function resolveInlineVarColor(el, propName, computedCssColor) {
    const inlineVal = el.style?.getPropertyValue?.(propName) || '';
    const vm = inlineVal.match(/var\(--([a-zA-Z0-9_-]+)(?:\s*,\s*([^)]+))?\)/);
    if (vm) {
      const key = vm[1].toLowerCase().replace(/-/g, '_');
      return vm[2] ? '$gv(' + key + ', "' + vm[2].trim().replace(/"/g, '') + '")$' : '$gv(' + key + ')$';
    }
    return cssRgbToAndroidHex(computedCssColor);
  }

  function extractBoxStyle(el, cs) {
    const grad = parseCssGradient(cs.backgroundImage, el.offsetWidth, el.offsetHeight);
    const dataBg = el.getAttribute('data-bg');
    const bgHex = dataBg ? resolveColorExpr(dataBg, null) : (resolveInlineVarColor(el, 'background-color', cs.backgroundColor) || resolveInlineVarColor(el, 'background', cs.backgroundColor));
    let fill = grad || (bgHex ? { mode: 'solid', color: bgHex } : { mode: 'none', color: '#000000' });
    if (dataBg && fill.mode !== 'none') fill = { ...fill, color: resolveColorExpr(dataBg, fill.color) };
    if (el.hasAttribute('data-bg-end')) fill = { ...fill, mode: fill.mode === 'solid' ? 'linear' : fill.mode, endColor: resolveColorExpr(el.getAttribute('data-bg-end'), fill.color) };
    if (el.hasAttribute('data-bg-mid')) fill = { ...fill, midColor: resolveColorExpr(el.getAttribute('data-bg-mid'), '') };
    const tex = (el.getAttribute('data-texture') || '').trim().toLowerCase();
    if (tex && ['grain','dots','grid','hatch','waves','crosshatch','checker','scanlines','noise-color'].includes(tex)) {
      if (fill.mode === 'none') fill = { mode: 'solid', color: '#01000000' };
      fill = { ...fill, texture: tex, textureAlpha: Math.max(0.01, Math.min(0.5, parseFloat(el.getAttribute('data-texture-alpha') || '0.08') || 0.08)) };
    }

    // Multi-layer CSS background-image -> fills[] (up to 6 stacked gradient layers, compiled natively)
    let fills = null;
    const bgImgRaw = String(cs.backgroundImage || 'none').trim();
    if (bgImgRaw && bgImgRaw !== 'none') {
      const bgLayers = splitTopLevelCommas(bgImgRaw).slice(0, 6);
      if (bgLayers.length > 1) {
        const parsed = bgLayers.map(layer => parseCssGradient(layer, el.offsetWidth, el.offsetHeight)).filter(Boolean);
        if (parsed.length > 1) fills = parsed;
      }
    }

    // Gradient border: data-border-gradient="linear-gradient(...)" -> stroke.fill
    let strokeFill = null;
    const borderGradAttr = el.getAttribute('data-border-gradient');
    if (borderGradAttr) {
      strokeFill = parseCssGradient(borderGradAttr, el.offsetWidth, el.offsetHeight);
    }

    const sideSpec = (wStr, colStr, styStr) => {
      const bw = parseFloat(wStr) || 0;
      if (bw <= 0 || styStr === 'none') return null;
      const col = cssRgbToAndroidHex(colStr) || '#DDE2EC';
      const dash = styStr === 'dashed' ? 4 : styStr === 'dotted' ? 1.5 : 0;
      return { w: Math.round(bw * 10) / 10, color: col, ...(dash > 0 ? { dash, gap: dash === 1.5 ? 2 : 3 } : {}) };
    };
    const sTop = sideSpec(cs.borderTopWidth, cs.borderTopColor, cs.borderTopStyle);
    const sRight = sideSpec(cs.borderRightWidth, cs.borderRightColor, cs.borderRightStyle);
    const sBottom = sideSpec(cs.borderBottomWidth, cs.borderBottomColor, cs.borderBottomStyle);
    const sLeft = sideSpec(cs.borderLeftWidth, cs.borderLeftColor, cs.borderLeftStyle);
    const allSidesEqual = sTop && sRight && sBottom && sLeft &&
      sTop.w === sRight.w && sTop.w === sBottom.w && sTop.w === sLeft.w &&
      sTop.color === sRight.color && sTop.color === sBottom.color && sTop.color === sLeft.color;
    let stroke = undefined, sideBorders = undefined;
    if (allSidesEqual) {
      const dataBorder = el.getAttribute('data-border-color');
      const dash = parseFloat(el.getAttribute('data-dash') || '0') || sTop.dash || 0;
      const gap = parseFloat(el.getAttribute('data-gap') || '0') || (dash > 0 ? 3 : 0);
      stroke = { w: sTop.w, color: dataBorder ? resolveColorExpr(dataBorder, sTop.color) : (resolveInlineVarColor(el, 'border-color', cs.borderTopColor) || sTop.color), ...(dash > 0 ? { dash, gap } : {}) };
      if (strokeFill) stroke = { ...stroke, fill: strokeFill };
    } else if (sTop || sRight || sBottom || sLeft) {
      sideBorders = { ...(sTop ? { top: sTop } : {}), ...(sRight ? { right: sRight } : {}), ...(sBottom ? { bottom: sBottom } : {}), ...(sLeft ? { left: sLeft } : {}) };
    }

    const rTL = parseFloat(cs.borderTopLeftRadius) || 0, rTR = parseFloat(cs.borderTopRightRadius) || 0;
    const rBR = parseFloat(cs.borderBottomRightRadius) || 0, rBL = parseFloat(cs.borderBottomLeftRadius) || 0;
    const shadows = parseCssShadows(cs.boxShadow);
    const blurBehindRaw = parseFloat(el.getAttribute('data-blur-behind') || '0') || 0;
    const blurBehind = blurBehindRaw > 0 ? Math.min(VWGT2_LIMITS.maxBlurDp, blurBehindRaw) : 0;
    const outlineInfo = parseCssOutline(cs, el, resolveInlineVarColor);
    const bgUrlInfo = parseCssBgUrl(cs.backgroundImage);
    // New Wave 2A wire fields: innerRatio, exp (superellipse), glowR/glowC
    const innerRatioRaw = parseFloat(el.getAttribute('data-inner-ratio') || '');
    const innerRatio = Number.isFinite(innerRatioRaw) ? Math.max(0, Math.min(1, innerRatioRaw)) : null;
    const expRaw = parseFloat(el.getAttribute('data-exp') || '');
    const expVal = Number.isFinite(expRaw) ? Math.max(1, Math.min(12, expRaw)) : null;
    const glowRRaw = parseFloat(el.getAttribute('data-glow') || '');
    const glowR = Number.isFinite(glowRRaw) && glowRRaw > 0 ? Math.min(64, glowRRaw) : null;
    const glowCAttr = el.getAttribute('data-glow-color');
    const glowC = glowCAttr ? resolveColorExpr(glowCAttr, '#38BDF8') : null;
    return {
      fill, stroke, sideBorders, radii: [rTL, rTR, rBR, rBL], radius: Math.round(rTL),
      shadows, shadow: shadows[0] || null, blurBehind,
      outline: outlineInfo ? outlineInfo.outline : null,
      outlineOffset: outlineInfo ? outlineInfo.outlineOffset : 0,
      bgUrl: bgUrlInfo && !bgUrlInfo.isHttpInsecure ? bgUrlInfo.url : null,
      ...(fills ? { fills } : {}),
      ...(innerRatio != null ? { innerRatio } : {}),
      ...(expVal != null ? { exp: expVal } : {}),
      ...(glowR != null ? { glowR } : {}),
      ...(glowC ? { glowC } : {})
    };
  }

  let startRoot = vroot;
  const directEls = [...vroot.children].filter(e => e.nodeType === 1 && e.tagName !== 'STYLE');
  if (directEls.length === 1 && !directEls[0].hasAttribute('data-komponent') && !directEls[0].hasAttribute('data-shape') && !directEls[0].hasAttribute('data-each') && !directEls[0].hasAttribute('data-pager') && !directEls[0].hasAttribute('data-shader')) {
    const first = directEls[0];
    const r = first.getBoundingClientRect();
    if (r.width >= W - 4 && r.height >= H - 4) {
      const cs = win.getComputedStyle(first);
      const bx = extractBoxStyle(first, cs);
      bgSpec = { fill: bx.fill.mode === 'none' ? { mode: 'solid', color: '#FFFFFF' } : bx.fill, radius: bx.radius, stroke: bx.stroke || { w: 0, color: '#000000' }, pad: 0 };
      if (bx.bgUrl) {
        const bgSz = parseCssBgSize(cs.backgroundSize, r.width, r.height);
        const bgPos = parseCssBgPosition(cs.backgroundPosition, cs.backgroundPositionX, cs.backgroundPositionY, r.width, r.height);
        const bgRep = parseCssBgRepeat(cs.backgroundRepeat);
        rootLayers.push({
          id: 'im_' + (++seq), type: 'image', name: 'Background Image',
          source: bx.bgUrl, scale: bgSz.scale, mask: 'none', radius: 0,
          ...(bgPos.posX !== 0.5 ? { posX: bgPos.posX } : {}),
          ...(bgPos.posY !== 0.5 ? { posY: bgPos.posY } : {}),
          ...(bgRep !== 'no-repeat' ? { repeat: bgRep } : {}),
          ...(bgSz.tileW > 0 ? { tileW: bgSz.tileW } : {}),
          ...(bgSz.tileH > 0 ? { tileH: bgSz.tileH } : {}),
          t: { anchor: 'tl', x: '0', y: '0', w: String(Math.max(1, Math.round(r.width * 10) / 10)), h: String(Math.max(1, Math.round(r.height * 10) / 10)) }
        });
      }
      const rtHaptic = first.hasAttribute('data-haptic') && first.getAttribute('data-haptic') !== 'false';
      const rt = parseDataTouch(first.getAttribute('data-touch'), rtHaptic);
      if (rt) rootTouch = rt;
      if (first.hasAttribute('data-scene')) {
        const scColorAttr = first.getAttribute('data-scene-color') || first.getAttribute('data-color') || '';
        const parsedRootSc = parseSceneConfig(first.getAttribute('data-scene'), scColorAttr ? resolveColorExpr(scColorAttr, '') : '', first.getAttribute('data-scene-duration') || first.getAttribute('data-duration') || '', first.getAttribute('data-fps') || undefined, first.getAttribute('data-battery-mode') || undefined);
        if (parsedRootSc) sceneConfig = parsedRootSc;
      }
      startRoot = first;
    }
  }

  function pushTo(targetList, layer) {
    if (totalCount >= VWGT2_LIMITS.maxNodes) {
      warnOnce(`Hit ${VWGT2_LIMITS.maxNodes}-node render budget`);
      return;
    }
    totalCount++;
    targetList.push(layer);
  }

  function compilePseudo(el, pseudoName, parentRect, originRect, targetList) {
    const pcs = win.getComputedStyle(el, pseudoName);
    const content = pcs.content;
    if (!content || content === 'none' || content === 'normal') return;
    const pw = parseFloat(pcs.width) || 0, ph = parseFloat(pcs.height) || 0;
    const bgHex = cssRgbToAndroidHex(pcs.backgroundColor);
    const grad = parseCssGradient(pcs.backgroundImage, pw, ph);
    const fill = grad || (bgHex ? { mode: 'solid', color: bgHex } : null);
    const cleanTxt = content.replace(/^["']|["']$/g, '');
    const px = Math.round((parentRect.left - originRect.left + (parseFloat(pcs.left) || 0)) * 10) / 10;
    const py = Math.round((parentRect.top - originRect.top + (parseFloat(pcs.top) || 0)) * 10) / 10;
    if (fill && pw > 0 && ph > 0) {
      const rad = parseFloat(pcs.borderTopLeftRadius) || 0;
      pushTo(targetList, {
        id: 'sh_' + (++seq), type: 'shape', name: pseudoName,
        kind: rad >= Math.min(pw, ph) / 2 ? 'circle' : 'round_rect',
        radius: Math.round(rad), fill,
        t: { anchor: 'tl', x: String(px), y: String(py), w: String(Math.max(1, Math.round(pw))), h: String(Math.max(1, Math.round(ph))) }
      });
    } else if (cleanTxt.trim()) {
      const fs = Math.round((parseFloat(pcs.fontSize) || 12) * 10) / 10;
      pushTo(targetList, {
        id: 'tx_' + (++seq), type: 'text', name: pseudoName,
        text: cleanTxt, font: resolveCompiledFontFamily(pcs.fontFamily, embeddedFontNames), weight: parseInt(pcs.fontWeight, 10) || 400,
        size: fs, color: cssRgbToAndroidHex(pcs.color) || '#14171D', align: 'left',
        t: { anchor: 'tl', x: String(px), y: String(py), w: String(Math.max(10, Math.round(pw || cleanTxt.length * fs * 0.7))), h: String(Math.max(12, Math.round(ph || fs * 1.2))) }
      });
    }
  }

  function compileElement(el, depth, originRect, targetList) {
    if (depth > VWGT2_LIMITS.maxDepth || totalCount >= VWGT2_LIMITS.maxNodes) return;
    const tag = el.tagName.toLowerCase();
    // A bare formula/markup run (v-txt) takes its text attributes (data-color, fit, stroke, timer) from the element holding it.
    const attrEl = tag === 'v-txt' ? el.parentElement : el;
    if (tag === 'style' || tag === 'script') return;
    const cs = win.getComputedStyle(el);
    if (cs.display === 'none' || cs.visibility === 'hidden') return;
    const rawOpacityAttr = el.getAttribute('data-opacity');
    const alphaNum = Math.round(parseFloat(cs.opacity) * 100);
    const mappedCssAnims = mapCssAnimationsToSpecs(cs, keyframesMap, docKind, warnOnce);
    if (!rawOpacityAttr && alphaNum === 0 && !mappedCssAnims.length) return;

    const r = el.getBoundingClientRect();
    const tr = parseTransformMatrix(cs.transform);
    const hasCssTransform = tr.rot !== 0 || tr.sx !== 1 || tr.sy !== 1;
    // getBoundingClientRect includes CSS rotate/scale, so read the untransformed layout box for the layer size.
    const layoutW = hasCssTransform && el.offsetWidth > 0 ? el.offsetWidth : r.width;
    const layoutH = hasCssTransform && el.offsetHeight > 0 ? el.offsetHeight : r.height;
    const w = Math.round(layoutW * 10) / 10;
    const h = Math.round(layoutH * 10) / 10;
    // Wave 2A LayerTransform: transform-origin (ox/oy), static rotateX/rotateY (rx/ry), perspective (persp)
    const transformCss = String(cs.transform || 'none');
    const rxM = transformCss.match(/rotateX\((-?\d+(?:\.\d+)?)deg\)/);
    const ryM = transformCss.match(/rotateY\((-?\d+(?:\.\d+)?)deg\)/);
    const perspM = transformCss.match(/perspective\((\d+(?:\.\d+)?)px\)/);
    const staticRx = rxM ? parseFloat(rxM[1]) : 0;
    const staticRy = ryM ? parseFloat(ryM[1]) : 0;
    const staticPersp = perspM ? Math.max(1, parseFloat(perspM[1])) : 600;
    const toRaw = String(cs.transformOrigin || '50% 50%').trim();
    const toParts = toRaw.split(/\s+/);
    const parseOriginPart = (part, size) => {
      if (!part) return 0.5;
      if (part.endsWith('%')) { const n = parseFloat(part); return Number.isFinite(n) ? n / 100 : 0.5; }
      if (part === 'left' || part === 'top') return 0;
      if (part === 'right' || part === 'bottom') return 1;
      if (part === 'center') return 0.5;
      const n = parseFloat(part);
      return Number.isFinite(n) && size > 0 ? n / size : 0.5;
    };
    const originX = parseOriginPart(toParts[0], w);
    const originY = parseOriginPart(toParts[1] || toParts[0], h);
    let x, y;
    if (hasCssTransform) {
      // Recover the untransformed layout position from the transformed AABB centre and transform-origin.
      const rad = tr.rot * Math.PI / 180, cos = Math.cos(rad), sin = Math.sin(rad);
      const a = cos * tr.sx, b = sin * tr.sx, c = -sin * tr.sy, d = cos * tr.sy;
      const dx = (0.5 - originX) * w, dy = (0.5 - originY) * h;
      const cx = r.left + r.width / 2, cy = r.top + r.height / 2;
      const layoutLeft = cx - originX * w - (a * dx + c * dy);
      const layoutTop = cy - originY * h - (b * dx + d * dy);
      x = Math.round((layoutLeft - originRect.left) * 10) / 10;
      y = Math.round((layoutTop - originRect.top) * 10) / 10;
    } else {
      x = Math.round((r.left - originRect.left) * 10) / 10;
      y = Math.round((r.top - originRect.top) * 10) / 10;
    }
    const xExpr = (el.getAttribute('data-x') || '').trim();
    const yExpr = (el.getAttribute('data-y') || '').trim();
    const anims = [...parseDataAnim(el.getAttribute('data-anim')), ...mappedCssAnims].slice(0, 8);
    const rotStr = el.getAttribute('data-rot') || (tr.rot && !mappedCssAnims.length ? String(tr.rot) : '');
    const visStr = el.getAttribute('data-vis') || '';
    const whenStr = (el.getAttribute('data-when') || '').trim();
    const hapticAttr = el.hasAttribute('data-haptic') && el.getAttribute('data-haptic') !== 'false';
    const touch = parseDataTouch(el.getAttribute('data-touch'), hapticAttr);
    const csBlendRaw = (cs.mixBlendMode || '').toLowerCase();
    const csBlendNorm = csBlendRaw === 'lighter' ? 'add' : csBlendRaw === 'source-in' ? 'src_in' : csBlendRaw === 'source-atop' ? 'src_atop' : csBlendRaw.replace('-', '_');
    const blend = (el.getAttribute('data-blend') || (csBlendNorm && csBlendNorm !== 'normal' && SUPPORTED_BLEND_MODES.has(csBlendNorm) ? csBlendNorm : '')).toLowerCase();
    const customName = el.getAttribute('data-name') || '';
    const baseT = {
      anchor: 'tl',
      x: xExpr || String(x),
      y: yExpr || String(y),
      w: String(Math.max(1, w)), h: String(Math.max(1, h)),
      ...(rawOpacityAttr ? { alpha: rawOpacityAttr } : (alphaNum < 100 && !mappedCssAnims.length ? { alpha: String(alphaNum) } : {})),
      ...(rotStr ? { rot: rotStr } : {}),
      ...(tr.sx !== 1 && !mappedCssAnims.length ? { sx: tr.sx } : {}),
      ...(tr.sy !== 1 && !mappedCssAnims.length ? { sy: tr.sy } : {}),
      ...(Math.abs(originX - 0.5) > 0.001 ? { ox: Math.round(originX * 1000) / 1000 } : {}),
      ...(Math.abs(originY - 0.5) > 0.001 ? { oy: Math.round(originY * 1000) / 1000 } : {}),
      ...(staticRx !== 0 && !mappedCssAnims.length ? { rx: String(staticRx) } : {}),
      ...(staticRy !== 0 && !mappedCssAnims.length ? { ry: String(staticRy) } : {}),
      ...(staticPersp !== 600 && (staticRx !== 0 || staticRy !== 0) ? { persp: staticPersp } : {}),
      ...(visStr ? { vis: visStr } : {}),
      ...(whenStr ? { when: whenStr } : {}),
      ...(anims.length ? { anims } : {}),
      // Wave 3C: LayerTransform size clamping from CSS min/max-width/height/aspect-ratio + data-* attrs
      ...(() => {
        const clamp = {};
        const minWD = el.getAttribute('data-min-w'), maxWD = el.getAttribute('data-max-w');
        const minHD = el.getAttribute('data-min-h'), maxHD = el.getAttribute('data-max-h');
        const arD = el.getAttribute('data-aspect');
        const cssMinW = parseFloat(cs.minWidth), cssMaxW = parseFloat(cs.maxWidth);
        const cssMinH = parseFloat(cs.minHeight), cssMaxH = parseFloat(cs.maxHeight);
        const cssAr = cs.aspectRatio && cs.aspectRatio !== 'auto' ? (() => {
          const parts = String(cs.aspectRatio).split('/').map(s => parseFloat(s.trim()));
          return parts.length === 2 && parts[0] > 0 && parts[1] > 0 ? parts[0] / parts[1] : (parts.length === 1 && parts[0] > 0 ? parts[0] : null);
        })() : null;
        const minW = minWD != null ? parseFloat(minWD) : (Number.isFinite(cssMinW) && cssMinW > 0 ? cssMinW : null);
        const maxW = maxWD != null ? parseFloat(maxWD) : (Number.isFinite(cssMaxW) && cssMaxW > 0 && cssMaxW < 99999 ? cssMaxW : null);
        const minH = minHD != null ? parseFloat(minHD) : (Number.isFinite(cssMinH) && cssMinH > 0 ? cssMinH : null);
        const maxH = maxHD != null ? parseFloat(maxHD) : (Number.isFinite(cssMaxH) && cssMaxH > 0 && cssMaxH < 99999 ? cssMaxH : null);
        const ar = arD != null ? parseFloat(arD) : cssAr;
        if (Number.isFinite(minW) && minW > 0) clamp.minW = minW;
        if (Number.isFinite(maxW) && maxW > 0) clamp.maxW = maxW;
        if (Number.isFinite(minH) && minH > 0) clamp.minH = minH;
        if (Number.isFinite(maxH) && maxH > 0) clamp.maxH = maxH;
        if (Number.isFinite(ar) && ar > 0) clamp.ar = Math.round(ar * 1000) / 1000;
        return clamp;
      })()
    };
    const dataCol = attrEl.getAttribute('data-color');
    const resolvedCol = (def) => dataCol ? resolveColorExpr(dataCol, def) : (resolveInlineVarColor(attrEl, 'color', cs.color) || def);

    // 0. Layer 2 Baking: rasterize smallest element that depends on unsupported visual features (never bake live content!)
    if (el !== startRoot && w > 0 && h > 0) {
      const bakeReason = detectBakeReason(el, cs, w, h);
      if (bakeReason) {
        const desc = describeElementForNotice(el);
        const liveCheck = hasLiveContent(el, rawTextMap);
        if (liveCheck.live) {
          warnOnce(`Skipped baking ${desc} (${bakeReason}): contains ${liveCheck.reason}`);
        } else {
          const remainingHard = Math.max(0, VWGT2_LIMITS.hardBytes - 12288 - bakedBytesTotal);
          let bakedResult = null;
          if (tag === 'canvas') {
            const enc = encodeCanvasCompact(el, remainingHard < 32 * 1024);
            bakedResult = enc.error ? { failed: true, reason: enc.error } : { dataUrl: enc.dataUrl, bytes: enc.bytes };
          } else {
            const built = buildBakeSvgMarkup(el, win, w, h);
            const bKey = computeBakeKey(built.w + 'x' + built.h + ':' + built.svg);
            if (bakedImageCache.has(bKey)) {
              bakedResult = bakedImageCache.get(bKey);
            } else {
              pendingBakes.push({
                key: bKey, svg: built.svg, w: built.w, h: built.h,
                scale: selectBakeDensity(w, h, remainingHard),
                maxBytes: Math.min(remainingHard, 96 * 1024),
                hasRemoteResource: built.hasRemoteResource
              });
            }
          }
          if (bakedResult && !bakedResult.failed) {
            if (bakedResult.bytes <= remainingHard) {
              bakedBytesTotal += bakedResult.bytes;
              bakedElements.push({ el: desc, tag, reason: bakeReason, bytes: bakedResult.bytes });
              pushTo(targetList, {
                id: 'im_' + (++seq), type: 'image', name: customName || `Baked ${tag}`,
                source: bakedResult.dataUrl, scale: 'fill', mask: 'none', radius: 0,
                t: { anchor: 'tl', x: xExpr || String(x), y: yExpr || String(y), w: String(Math.max(1, w)), h: String(Math.max(1, h)), ...(visStr ? { vis: visStr } : {}), ...(whenStr ? { when: whenStr } : {}), ...(anims.length ? { anims } : {}) }
              });
              return;
            } else {
              warnOnce(`Skipped baking ${desc} (${(bakedResult.bytes / 1024).toFixed(1)} KB): would exceed 256 KB hard cap`);
            }
          } else if (bakedResult && bakedResult.failed) {
            warnOnce(`Could not bake ${desc} (${bakeReason}): ${bakedResult.reason} — using native fallback`);
          }
        }
      }
    }
    auditUnsupportedComputedStyles(el, cs, false, droppedProps);

    // 0a. Native RepeatLayer (data-each="api.hn.items" data-limit="4" data-as="item")
    if (el.hasAttribute('data-each')) {
      const tplEl = el.children[0];
      if (tplEl) {
        const tplR = tplEl.getBoundingClientRect();
        const tplLayers = [];
        const tplW = Math.max(8, Math.round(tplR.width * 10) / 10);
        const tplH = Math.max(8, Math.round(tplR.height * 10) / 10);
        compileElement(tplEl, depth + 1, tplR, tplLayers);
        const rowGroup = {
          id: 'ov_' + (++seq), type: 'overlap', name: 'Row Template',
          children: tplLayers,
          t: { anchor: 'tl', x: '0', y: '0', w: String(tplW), h: String(tplH) }
        };
        const dir = el.getAttribute('data-dir') || (cs.flexDirection === 'row' ? 'h' : 'v');
        const rawRepeatGap = el.hasAttribute('data-gap') ? parseFloat(el.getAttribute('data-gap')) : parseFloat(cs.rowGap || cs.gap);
        const gapVal = Number.isFinite(rawRepeatGap) ? rawRepeatGap : 6;
        const limit = Math.max(1, Math.min(VWGT2_LIMITS.maxRepeat, parseInt(el.getAttribute('data-limit') || '5', 10) || 5));
        const isScroll = shouldEnableRepeatScroll(el.getAttribute('data-scroll'), cs.overflow, cs.overflowY);
        const repeatCols = Math.max(1, Math.min(6, parseInt(el.getAttribute('data-cols') || '0', 10) || 0));
        pushTo(targetList, {
          id: 'rp_' + (++seq), type: 'repeat', name: customName || 'Repeat List',
          source: el.getAttribute('data-each') || '',
          itemVar: el.getAttribute('data-as') || 'item',
          limit, dir, align: 'start', gap: Math.round(gapVal * 10) / 10,
          ...(isScroll ? { scroll: true } : {}),
          ...(el.hasAttribute('data-filter') ? { filter: el.getAttribute('data-filter') } : {}),
          ...(el.hasAttribute('data-sort-by') ? { sortBy: el.getAttribute('data-sort-by') } : {}),
          ...(el.hasAttribute('data-sort-dir') ? { sortDir: el.getAttribute('data-sort-dir') } : {}),
          ...(repeatCols > 1 ? { cols: repeatCols } : {}),
          ...(el.hasAttribute('data-empty') ? { empty: el.getAttribute('data-empty') } : {}),
          children: [rowGroup],
          t: baseT, ...(touch ? { touch } : {})
        });
      }
      return;
    }

    // 0a2. Pager Group (data-pager="4000" | data-pager="manual" | data-interval="0", optional data-transition="fade|slide|flip")
    if (el.hasAttribute('data-pager')) {
      const interval = parsePagerInterval(el.getAttribute('data-pager'), el.getAttribute('data-interval'));
      const transition = parsePagerTransition(el.getAttribute('data-transition'));
      const bx = extractBoxStyle(el, cs);
      const clipRad = parseFloat(cs.borderTopLeftRadius) || 0;
      const hasSurface = bx.fill.mode !== 'none' || !!bx.stroke || !!bx.sideBorders || bx.shadows.length > 0 || !!bx.fills || bx.glowR != null;
      if (hasSurface && w > 0 && h > 0) {
        pushTo(targetList, {
          id: 'sh_' + (++seq), type: 'shape', name: (customName || 'Pager') + ' Surface',
          kind: 'round_rect', radius: bx.radius, fill: bx.fill,
          ...(bx.fills ? { fills: bx.fills } : {}),
          ...(bx.stroke ? { stroke: bx.stroke } : {}),
          ...(bx.sideBorders ? { sideBorders: bx.sideBorders } : {}),
          ...(bx.shadows.length === 1 && !bx.shadows[0].inset ? { shadow: bx.shadows[0] } : bx.shadows.length ? { shadows: bx.shadows } : {}),
          ...(bx.glowR != null ? { glowR: bx.glowR } : {}),
          ...(bx.glowC ? { glowC: bx.glowC } : {}),
          t: baseT
        });
      }
      const rawPages = [...el.children].filter(c => c.nodeType === 1 && c.tagName !== 'STYLE' && c.tagName !== 'SCRIPT');
      if (rawPages.length > VWGT2_LIMITS.maxPagerPages) warnOnce(`Pager capped at ${VWGT2_LIMITS.maxPagerPages} pages`);
      const pageGroups = [];
      for (const pageEl of rawPages.slice(0, VWGT2_LIMITS.maxPagerPages)) {
        const pageR = pageEl.getBoundingClientRect();
        const pageLayers = [];
        compileElement(pageEl, depth + 2, pageR, pageLayers);
        const pageHaptic = pageEl.hasAttribute('data-haptic') && pageEl.getAttribute('data-haptic') !== 'false';
        const pageTouch = parseDataTouch(pageEl.getAttribute('data-touch'), pageHaptic);
        pageGroups.push({
          id: 'pg_' + (++seq), type: 'overlap', name: pageEl.getAttribute('data-name') || `Page ${pageGroups.length + 1}`,
          children: pageLayers,
          t: { anchor: 'tl', x: '0', y: '0', w: String(Math.max(1, w)), h: String(Math.max(1, h)) },
          ...(pageTouch ? { touch: pageTouch } : {})
        });
      }
      if (pageGroups.length > 0) {
        pushTo(targetList, {
          id: 'ov_' + (++seq), type: 'overlap', name: customName || 'Pager',
          pager: true, interval,
          ...(transition !== 'fade' ? { transition } : {}),
          ...(cs.overflow === 'hidden' ? { clip: true, clipRadius: Math.round(clipRad) } : {}),
          children: pageGroups, t: baseT, ...(touch ? { touch } : {})
        });
      }
      return;
    }

    if ((cs.overflow === 'scroll' || cs.overflow === 'auto' || cs.overflowY === 'scroll' || cs.overflowY === 'auto') && !el.hasAttribute('data-each')) {
      warnOnce('overflow: scroll is only supported on data-each lists (add data-each + data-scroll="true")');
    }

    // 0b. Native HeatmapLayer (data-heatmap="habit" data-cols="12" data-rows="7")
    if (el.hasAttribute('data-heatmap')) {
      pushTo(targetList, {
        id: 'hm_' + (++seq), type: 'heatmap', name: customName || 'Heatmap',
        source: el.getAttribute('data-heatmap') || 'habit',
        cols: Math.max(2, Math.min(26, parseInt(el.getAttribute('data-cols') || '12', 10) || 12)),
        rows: Math.max(1, Math.min(7, parseInt(el.getAttribute('data-rows') || '7', 10) || 7)),
        gap: (() => { const g = parseFloat(el.getAttribute('data-gap')); return Number.isFinite(g) ? g : 3; })(),
        radius: (() => { const rad = parseFloat(el.getAttribute('data-radius')); return Number.isFinite(rad) ? rad : 3; })(),
        emptyColor: resolveColorExpr(el.getAttribute('data-empty') || '#E5EAF2', '#E5EAF2'),
        accentColor: resolveColorExpr(el.getAttribute('data-accent') || resolvedCol('#15803D'), '#15803D'),
        t: baseT, ...(touch ? { touch } : {})
      });
      return;
    }

    // 0c. Native QrLayer (data-qr="https://...")
    if (el.hasAttribute('data-qr')) {
      pushTo(targetList, {
        id: 'qr_' + (++seq), type: 'qr', name: customName || 'QR Code',
        value: el.getAttribute('data-qr') || 'https://vulcanlauncher.dev',
        fg: resolveColorExpr(el.getAttribute('data-fg') || resolvedCol('#14171D'), '#14171D'),
        bg: resolveColorExpr(el.getAttribute('data-bg') || cssRgbToAndroidHex(cs.backgroundColor) || '#FFFFFF', '#FFFFFF'),
        quietZone: Math.max(0, Math.min(4, parseInt(el.getAttribute('data-quiet') || '2', 10) || 2)),
        t: baseT, ...(touch ? { touch } : {})
      });
      return;
    }

    // 0d. <hr> horizontal divider -> ShapeLayer(line)
    if (tag === 'hr') {
      const col = cssRgbToAndroidHex(cs.borderTopColor) || cssRgbToAndroidHex(cs.backgroundColor) || '#DDE2EC';
      const sw = Math.max(1, parseFloat(cs.borderTopWidth) || parseFloat(cs.height) || 1);
      pushTo(targetList, {
        id: 'sh_' + (++seq), type: 'shape', name: customName || 'Divider',
        kind: 'line', fill: { mode: 'none', color: '#000000' },
        stroke: { w: Math.round(sw * 10) / 10, color: col },
        t: { ...baseT, h: String(Math.max(2, h)) }
      });
      return;
    }

    // 0e. Nested Reusable KomponentLayer (data-komponent="Name")
    if (el.hasAttribute('data-komponent')) {
      const kChildren = [];
      const kGlobals = extractCssVarGlobals('', el.getAttribute('style') || '');
      const bx = extractBoxStyle(el, cs);
      if (bx.fill.mode !== 'none' || bx.stroke || bx.sideBorders || bx.shadows.length || bx.fills || bx.glowR != null) {
        pushTo(kChildren, {
          id: 'sh_' + (++seq), type: 'shape', name: 'Surface', kind: 'round_rect',
          radius: bx.radius, fill: bx.fill,
          ...(bx.fills ? { fills: bx.fills } : {}),
          ...(bx.stroke ? { stroke: bx.stroke } : {}),
          ...(bx.sideBorders ? { sideBorders: bx.sideBorders } : {}),
          ...(bx.shadows.length === 1 && !bx.shadows[0].inset ? { shadow: bx.shadows[0] } : bx.shadows.length ? { shadows: bx.shadows } : {}),
          ...(bx.glowR != null ? { glowR: bx.glowR } : {}),
          ...(bx.glowC ? { glowC: bx.glowC } : {}),
          t: { anchor: 'tl', x: '0', y: '0', w: String(Math.max(1, w)), h: String(Math.max(1, h)) }
        });
      }
      for (const ch of el.children) compileElement(ch, depth + 1, r, kChildren);
      pushTo(targetList, {
        id: 'kp_' + (++seq), type: 'komponent', name: el.getAttribute('data-komponent') || customName || 'Komponent',
        globals: kGlobals, children: kChildren, t: baseT, ...(touch ? { touch } : {})
      });
      return;
    }

    // 1. Native Primitive Hooks (progress, chart, clock, calendar, icon)
    if (el.hasAttribute('data-progress')) {
      const fillCol = el.hasAttribute('data-fill') ? resolveColorExpr(el.getAttribute('data-fill'), '#2563EB') : resolvedCol('#2563EB');
      const trackCol = el.hasAttribute('data-track') ? resolveColorExpr(el.getAttribute('data-track'), '#DCE3F0') : (resolveInlineVarColor(el, 'background-color', cs.backgroundColor) || '#DCE3F0');
      const endFill = el.hasAttribute('data-end-fill') ? resolveColorExpr(el.getAttribute('data-end-fill'), '') : '';
      const dotLabelsRaw = el.getAttribute('data-dot-labels');
      const valsRaw = el.getAttribute('data-values');
      const colorsRaw = el.getAttribute('data-colors');
      const maxValsRaw = el.getAttribute('data-max-values');
      pushTo(targetList, {
        id: 'pg_' + (++seq), type: 'progress', name: customName || 'Progress',
        kind: el.getAttribute('data-progress-kind') || 'ring',
        value: el.getAttribute('data-progress') || '$bi(level)$',
        min: el.getAttribute('data-min') || '0', max: el.getAttribute('data-max') || '100',
        ...(el.hasAttribute('data-start') ? { startAngle: parseFloat(el.getAttribute('data-start')) } : {}),
        ...(el.hasAttribute('data-sweep') ? { sweepAngle: parseFloat(el.getAttribute('data-sweep')) } : {}),
        thickness: parseFloat(el.getAttribute('data-thickness') || '6') || 6,
        ...(el.getAttribute('data-round-cap') === 'false' ? { roundCap: false } : {}),
        segments: parseInt(el.getAttribute('data-segments') || '8', 10) || 8,
        ...(el.hasAttribute('data-gap') ? { gap: parseFloat(el.getAttribute('data-gap')) } : {}),
        fill: fillCol, track: trackCol,
        ...(endFill ? { endFill } : {}),
        ...(el.hasAttribute('data-dot-series') ? { dotSeries: el.getAttribute('data-dot-series') } : {}),
        ...(dotLabelsRaw ? { dotLabels: dotLabelsRaw.split(',').map(s => s.trim()) } : {}),
        ...(valsRaw ? { vals: valsRaw.split(',').map(s => s.trim()).filter(Boolean).slice(0, 5) } : {}),
        ...(colorsRaw ? { colors: colorsRaw.split(',').map(s => s.trim()).filter(Boolean).slice(0, 5) } : {}),
        ...(maxValsRaw ? { maxVals: maxValsRaw.split(',').map(s => s.trim()).filter(Boolean).slice(0, 5) } : {}),
        ...(el.hasAttribute('data-ring-gap') ? { ringGap: parseFloat(el.getAttribute('data-ring-gap')) } : {}),
        ...(el.getAttribute('data-ticks') === 'true' ? { ticks: true } : {}),
        ...(el.hasAttribute('data-needle-color') ? { needleC: resolveColorExpr(el.getAttribute('data-needle-color'), '#DC2626') } : {}),
        t: baseT, ...(touch ? { touch } : {})
      });
      return;
    }
    if (el.hasAttribute('data-chart')) {
      const col = resolvedCol('#2563EB');
      const acc = el.hasAttribute('data-accent') ? resolveColorExpr(el.getAttribute('data-accent'), col) : col;
      const chartColorsRaw = el.getAttribute('data-chart-colors');
      const chartLabelsRaw = el.getAttribute('data-chart-labels');
      pushTo(targetList, {
        id: 'ch_' + (++seq), type: 'chart', name: customName || 'Chart',
        kind: el.getAttribute('data-chart-kind') || 'area',
        source: el.getAttribute('data-chart') || 'weather.hourly_temp',
        stroke: col, accent: acc, smooth: el.getAttribute('data-smooth') !== 'false',
        ...(el.hasAttribute('data-min-label') ? { minLabel: el.getAttribute('data-min-label') } : {}),
        ...(el.hasAttribute('data-max-label') ? { maxLabel: el.getAttribute('data-max-label') } : {}),
        ...(chartColorsRaw ? { colors: chartColorsRaw.split(',').map(s => s.trim()).filter(Boolean).slice(0, 12) } : {}),
        ...(chartLabelsRaw ? { labels: chartLabelsRaw.split(',').map(s => s.trim()).slice(0, 16) } : {}),
        ...(el.hasAttribute('data-threshold') ? { thresh: parseFloat(el.getAttribute('data-threshold')) } : {}),
        ...(el.hasAttribute('data-threshold-color') ? { threshC: resolveColorExpr(el.getAttribute('data-threshold-color'), '#DC2626') } : {}),
        ...(el.getAttribute('data-markers') === 'true' ? { markers: true } : {}),
        ...(el.getAttribute('data-show-labels') === 'true' ? { showLabels: true } : {}),
        ...(el.getAttribute('data-grid') === 'true' ? { grid: true } : {}),
        ...(el.hasAttribute('data-min') ? { minV: parseFloat(el.getAttribute('data-min')) } : {}),
        ...(el.hasAttribute('data-max') ? { maxV: parseFloat(el.getAttribute('data-max')) } : {}),
        ...(el.hasAttribute('data-donut-ratio') ? { donutR: parseFloat(el.getAttribute('data-donut-ratio')) } : {}),
        t: baseT, ...(touch ? { touch } : {})
      });
      return;
    }
    if (el.hasAttribute('data-clock')) {
      const col = resolvedCol('#14171D');
      const liveAttr = el.getAttribute('data-live');
      const isLiveClock = liveAttr === 'true' || (el.hasAttribute('data-live') && liveAttr !== 'false');
      pushTo(targetList, {
        id: 'ck_' + (++seq), type: 'clock', name: customName || 'Analog Watch',
        style: el.getAttribute('data-clock') || 'braun',
        ...(el.hasAttribute('data-tz') ? { tz: el.getAttribute('data-tz') } : {}),
        brand: el.getAttribute('data-brand') ?? 'ALLOY',
        showDate: el.getAttribute('data-show-date') !== 'false',
        showSec: el.getAttribute('data-show-sec') === 'true',
        ...(isLiveClock ? { live: true } : {}),
        ...(el.hasAttribute('data-dial') ? { dial: resolveColorExpr(el.getAttribute('data-dial'), '#00000000') } : {}),
        tick: el.hasAttribute('data-tick') ? resolveColorExpr(el.getAttribute('data-tick'), col) : col,
        hand: el.hasAttribute('data-hand') ? resolveColorExpr(el.getAttribute('data-hand'), col) : col,
        accent: resolveColorExpr(el.getAttribute('data-accent') || '$gv(accent)$', '#2563EB'),
        ...(['round', 'square', 'taper'].includes(el.getAttribute('data-hands')) ? { handShape: el.getAttribute('data-hands') } : {}),
        ...Object.fromEntries([['handWidth', 'data-hand-width'], ['hourLen', 'data-hour-len'], ['minLen', 'data-min-len'], ['secLen', 'data-sec-len']]
          .map(([k, a]) => [k, parseFloat(el.getAttribute(a))]).filter(([, v]) => Number.isFinite(v))),
        t: baseT, ...(touch ? { touch } : {})
      });
      return;
    }
    if (el.hasAttribute('data-calendar')) {
      const col = resolvedCol('#14171D');
      pushTo(targetList, {
        id: 'cal_' + (++seq), type: 'calendar', name: customName || 'Calendar',
        monday: el.getAttribute('data-monday') !== 'false',
        header: el.getAttribute('data-header') !== 'false',
        ...(el.hasAttribute('data-header-fmt') ? { headerFmt: el.getAttribute('data-header-fmt') } : {}),
        text: col,
        muted: resolveColorExpr(el.getAttribute('data-muted') || '#626B7A', '#626B7A'),
        accent: resolveColorExpr(el.getAttribute('data-accent') || '$gv(accent)$', '#2563EB'),
        todayText: resolveColorExpr(el.getAttribute('data-today-text') || '#FFFFFF', '#FFFFFF'),
        weekend: resolveColorExpr(el.getAttribute('data-weekend') || '#626B7A', '#626B7A'),
        t: baseT, ...(touch ? { touch } : {})
      });
      return;
    }
    if (el.hasAttribute('data-scene')) {
      const scColorAttr = el.getAttribute('data-scene-color') || el.getAttribute('data-color') || '';
      const scColor = scColorAttr ? resolveColorExpr(scColorAttr, '') : (el.style?.color ? resolveColorExpr(el.style.color, '') : '');
      const scDur = el.getAttribute('data-scene-duration') || el.getAttribute('data-duration') || '';
      const parsedSc = parseSceneConfig(el.getAttribute('data-scene'), scColor, scDur, el.getAttribute('data-fps') || undefined, el.getAttribute('data-battery-mode') || undefined);
      if (parsedSc) sceneConfig = parsedSc;
      const isHookOnly = el !== startRoot && el.children.length === 0 && !(el.textContent && el.textContent.trim()) &&
        !el.hasAttribute('data-shape') && !el.hasAttribute('data-clock') && !el.hasAttribute('data-progress') &&
        !el.hasAttribute('data-chart') && !el.hasAttribute('data-icon') && !el.hasAttribute('data-visualizer');
      if (isHookOnly) return;
    }
    if (el.hasAttribute('data-visualizer')) {
      const bx = extractBoxStyle(el, cs);
      const fill = bx.fill.mode !== 'none'
        ? bx.fill
        : { mode: 'linear', color: resolvedCol('#38BDF8'), endColor: resolveColorExpr(el.getAttribute('data-end-color') || '#818CF8', '#818CF8'), angle: 90 };
      const st = (el.getAttribute('data-visualizer') || 'bars').toLowerCase();
      pushTo(targetList, {
        id: 'vz_' + (++seq), type: 'visualizer', name: customName || 'Audio Visualizer',
        style: ['bars', 'mirror', 'wave', 'radial'].includes(st) ? st : 'bars',
        bars: Math.max(4, Math.min(48, parseInt(el.getAttribute('data-bars') || '18', 10) || 18)),
        gap: Math.max(0, Math.min(16, (() => { const g = parseFloat(el.getAttribute('data-gap')); return Number.isFinite(g) ? g : 3; })())),
        radius: Math.max(0, Math.min(24, (() => { const rad = parseFloat(el.getAttribute('data-radius')); return Number.isFinite(rad) ? rad : 3; })())),
        minH: Math.max(0.02, Math.min(0.5, parseFloat(el.getAttribute('data-min-h') || '0.08') || 0.08)),
        fill,
        t: baseT, ...(touch ? { touch } : {})
      });
      return;
    }
    if (el.hasAttribute('data-shader')) {
      const parsedSh = parseShaderAttrs({
        shader: el.getAttribute('data-shader'),
        colors: el.getAttribute('data-shader-colors') || '',
        speed: el.getAttribute('data-shader-speed') ?? '1',
        intensity: el.getAttribute('data-shader-intensity') ?? '1',
        scale: el.getAttribute('data-shader-scale') ?? '1'
      }, warnOnce);
      if (!parsedSh) return;
      if (totalShaders >= VWGT2_LIMITS.maxShaders) {
        warnOnce(`Hit ${VWGT2_LIMITS.maxShaders} GPU shader layer cap — skipping "${parsedSh.shader}"`);
        return;
      }
      totalShaders++;
      const bx = extractBoxStyle(el, cs);
      pushTo(targetList, {
        id: 'shd_' + (++seq), type: 'shader', name: customName || ('Shader: ' + parsedSh.shader),
        shader: parsedSh.shader,
        ...(parsedSh.colors.length ? { colors: parsedSh.colors } : {}),
        ...(parsedSh.speed !== '1' ? { speed: parsedSh.speed } : {}),
        ...(parsedSh.intensity !== '1' ? { intensity: parsedSh.intensity } : {}),
        ...(parsedSh.scale !== '1' ? { scale: parsedSh.scale } : {}),
        ...(bx.radius > 0 ? { radius: bx.radius } : {}),
        ...(blend ? { blend } : {}),
        t: baseT, ...(touch ? { touch } : {})
      });
      return;
    }
    if (el.hasAttribute('data-particles')) {
      const parsedP = parseParticleAttrs({
        emitter: el.getAttribute('data-particles'),
        count: el.getAttribute('data-count'),
        speed: el.getAttribute('data-speed'),
        gx: el.getAttribute('data-gx'),
        gy: el.getAttribute('data-gy'),
        spread: el.getAttribute('data-spread'),
        sizeMin: el.getAttribute('data-size-min'),
        sizeMax: el.getAttribute('data-size-max'),
        shape: el.getAttribute('data-shape'),
        colors: el.getAttribute('data-colors') || '',
        turb: el.getAttribute('data-turbulence'),
        gyro: el.getAttribute('data-gyro'),
        touchReact: el.getAttribute('data-touch-react'),
        audio: el.getAttribute('data-audio-react'),
        bounce: el.getAttribute('data-bounce'),
        fade: el.getAttribute('data-fade'),
        seed: el.getAttribute('data-seed'),
        blend: el.getAttribute('data-blend') || blend || 'normal',
      }, warnOnce);
      if (totalParticleLayers >= VWGT_MAX_PARTICLE_LAYERS) {
        warnOnce(`Hit ${VWGT_MAX_PARTICLE_LAYERS} particle layer cap — skipping "${parsedP.emitter}"`);
        return;
      }
      totalParticleLayers++;
      const bx = extractBoxStyle(el, cs);
      pushTo(targetList, {
        id: 'prt_' + (++seq), type: 'particles', name: customName || ('Particles: ' + parsedP.emitter),
        emitter: parsedP.emitter,
        count: parsedP.count,
        ...(parsedP.speed !== '1' ? { speed: parsedP.speed } : {}),
        ...(parsedP.gx !== 0 ? { gx: parsedP.gx } : {}),
        ...(parsedP.gy !== 0 ? { gy: parsedP.gy } : {}),
        ...(parsedP.spread !== 360 ? { spread: parsedP.spread } : {}),
        ...(parsedP.sizeMin !== 2 ? { sizeMin: parsedP.sizeMin } : {}),
        ...(parsedP.sizeMax !== 6 ? { sizeMax: parsedP.sizeMax } : {}),
        ...(parsedP.shape !== 'circle' ? { shape: parsedP.shape } : {}),
        ...(parsedP.colors.length ? { colors: parsedP.colors } : {}),
        ...(parsedP.turb !== 0.4 ? { turb: parsedP.turb } : {}),
        ...(parsedP.gyro === false ? { gyro: false } : {}),
        ...(parsedP.touchReact !== 'repel' ? { touchReact: parsedP.touchReact } : {}),
        ...(parsedP.audio ? { audio: true } : {}),
        ...(parsedP.bounce ? { bounce: true } : {}),
        ...(parsedP.fade === false ? { fade: false } : {}),
        ...(parsedP.seed !== 1337 ? { seed: parsedP.seed } : {}),
        ...(parsedP.blend !== 'normal' ? { blend: parsedP.blend } : {}),
        ...(bx.radius > 0 ? { radius: bx.radius } : {}),
        t: baseT, ...(touch ? { touch } : {})
      });
      return;
    }
    if (el.hasAttribute('data-icon')) {
      pushTo(targetList, {
        id: 'ic_' + (++seq), type: 'icon', name: customName || 'Icon',
        icon: el.getAttribute('data-icon') || 'sun',
        color: resolvedCol('#2563EB'),
        sw: parseFloat(el.getAttribute('data-sw') || '2') || 2,
        t: baseT, ...(touch ? { touch } : {})
      });
      return;
    }

    // 2. Inline <svg> -> Multi-Color, Multi-Path Native PathLayers (vwgt-2!)
    if (tag === 'svg') {
      const specs = svgElToPathSpecs(el, win, warnOnce);
      const clipMode = el.getAttribute('data-clip') || '';
      // Wave 2A path fields: boolean ops, trim, glow
      const boolOpAttr = (el.getAttribute('data-boolean-op') || '').trim().toLowerCase();
      const boolOp = ['union','difference','intersect','xor'].includes(boolOpAttr) ? boolOpAttr : '';
      const boolPathsAttr = (el.getAttribute('data-boolean-paths') || '').trim();
      const boolPaths = boolPathsAttr ? boolPathsAttr.split('||').map(s => s.trim()).filter(Boolean).slice(0, 8) : null;
      const trimStartAttr = el.getAttribute('data-trim-start');
      const trimStart = trimStartAttr != null && trimStartAttr !== '' ? trimStartAttr : null;
      const trimEndAttr = el.getAttribute('data-trim-end');
      const trimEnd = trimEndAttr != null && trimEndAttr !== '' ? trimEndAttr : null;
      const pathGlowRRaw = parseFloat(el.getAttribute('data-glow') || '');
      const pathGlowR = Number.isFinite(pathGlowRRaw) && pathGlowRRaw > 0 ? Math.min(32, pathGlowRRaw) : null;
      const pathGlowCAttr = el.getAttribute('data-glow-color');
      const pathGlowC = pathGlowCAttr ? resolveColorExpr(pathGlowCAttr, '#38BDF8') : null;
      // A path's own opacity/visibility composes with the svg's, so nest the paths in a group carrying the svg's.
      const nest = specs.some(sp => sp.t) && !!(baseT.alpha || baseT.vis);
      const pathList = nest ? [] : targetList;
      const pathBaseT = nest ? { anchor: 'tl', x: '0', y: '0', w: baseT.w, h: baseT.h } : baseT;
      for (const sp of specs) {
        if (sp.opCount > VWGT2_LIMITS.maxPathOps) warnOnce(`SVG path exceeds ${VWGT2_LIMITS.maxPathOps} ops`);
        if (totalPathOps + sp.opCount > VWGT2_LIMITS.maxTotalPathOps) {
          warnOnce(`Hit ${VWGT2_LIMITS.maxTotalPathOps} total SVG path ops budget`);
          break;
        }
        totalPathOps += sp.opCount;
        const pT = sp.t ? { ...pathBaseT, ...sp.t } : pathBaseT;
        pushTo(pathList, {
          id: 'pt_' + (++seq), type: 'path', name: customName || 'SVG Path',
          d: sp.d, vbW: sp.vbW, vbH: sp.vbH,
          ...(sp.fillRule === 'evenodd' ? { fillRule: 'evenodd' } : {}),
          fill: sp.fill,
          ...(sp.stroke ? { stroke: sp.stroke } : {}),
          ...(clipMode ? { clipMode } : {}),
          ...(blend ? { blend } : {}),
          ...(boolOp ? { boolOp } : {}),
          ...(boolPaths ? { boolPaths } : {}),
          ...(trimStart != null ? { trimStart } : {}),
          ...(trimEnd != null ? { trimEnd } : {}),
          ...(pathGlowR != null ? { glowR: pathGlowR } : {}),
          ...(pathGlowC ? { glowC: pathGlowC } : {}),
          t: pT, ...(touch ? { touch } : {})
        });
      }
      if (nest && pathList.length) {
        pushTo(targetList, { id: 'ov_' + (++seq), type: 'overlap', name: customName || 'SVG', children: pathList, t: baseT });
      }
      return;
    }

    // 3. <img> -> ImageLayer (all 7 image FX + mask + radii + object-position + tint + blend)
    if (tag === 'img') {
      const src = el.getAttribute('data-alloy-remote-src') || el.getAttribute('data-src') || el.getAttribute('src') || '$mi(cover)$';
      const rTL = parseFloat(cs.borderTopLeftRadius) || 0, rTR = parseFloat(cs.borderTopRightRadius) || 0;
      const rBR = parseFloat(cs.borderBottomRightRadius) || 0, rBL = parseFloat(cs.borderBottomLeftRadius) || 0;
      const allSameR = [rTL, rTR, rBR, rBL].every(v => Math.abs(v - rTL) < 0.5);
      const rad = rTL;
      const mask = el.getAttribute('data-mask') || ((allSameR && rad >= Math.min(w, h) / 2) ? 'circle' : (rTL > 0 || rTR > 0 || rBR > 0 || rBL > 0) ? 'round_rect' : 'none');
      const objPos = parseCssBgPosition(cs.objectPosition, null, null, w, h);
      const flt = cs.filter || '';
      const blurM = flt.match(/blur\((\d+(?:\.\d+)?)px\)/);
      const satM = flt.match(/saturate\((\d+(?:\.\d+)?)(%?)\)/);
      const briM = flt.match(/brightness\((\d+(?:\.\d+)?)(%?)\)/);
      const conM = flt.match(/contrast\((\d+(?:\.\d+)?)(%?)\)/);
      const hueM = flt.match(/hue-rotate\((-?\d+(?:\.\d+)?)(deg)?\)/);
      const satVal = satM ? (satM[2] ? parseFloat(satM[1]) : parseFloat(satM[1]) * 100) : 100;
      const briVal = briM ? ((briM[2] ? parseFloat(briM[1]) : parseFloat(briM[1]) * 100) - 100) : 0;
      const conVal = conM ? (conM[2] ? parseFloat(conM[1]) : parseFloat(conM[1]) * 100) : 100;
      // Wave 2A image fields: hue rotation, color matrix, glow
      const hueAttrRaw = parseFloat(el.getAttribute('data-hue') || '');
      const hueVal = Number.isFinite(hueAttrRaw) ? ((hueAttrRaw % 360) + 360) % 360 : (hueM ? ((parseFloat(hueM[1]) % 360) + 360) % 360 : null);
      const cmAttr = (el.getAttribute('data-color-matrix') || '').trim();
      const cmVals = cmAttr ? cmAttr.split(',').map(s => parseFloat(s.trim())).filter(Number.isFinite).slice(0, 20) : null;
      const cm = cmVals && cmVals.length === 20 ? cmVals : null;
      const imgGlowRRaw = parseFloat(el.getAttribute('data-glow') || '');
      const imgGlowR = Number.isFinite(imgGlowRRaw) && imgGlowRRaw > 0 ? Math.min(64, imgGlowRRaw) : null;
      const imgGlowCAttr = el.getAttribute('data-glow-color');
      const imgGlowC = imgGlowCAttr ? resolveColorExpr(imgGlowCAttr, '#38BDF8') : null;
      pushTo(targetList, {
        id: 'im_' + (++seq), type: 'image', name: customName || 'Image',
        source: src, scale: cs.objectFit === 'contain' ? 'contain' : cs.objectFit === 'fill' ? 'fill' : cs.objectFit === 'none' ? 'none' : 'cover',
        mask, radius: Math.round(rad),
        ...(!allSameR && mask === 'round_rect' ? { radii: [rTL, rTR, rBR, rBL].map(v => Math.round(v)) } : {}),
        ...(objPos.posX !== 0.5 ? { posX: objPos.posX } : {}),
        ...(objPos.posY !== 0.5 ? { posY: objPos.posY } : {}),
        ...(el.hasAttribute('data-tint') ? { tint: resolveColorExpr(el.getAttribute('data-tint'), '') } : {}),
        ...(blurM ? { blur: parseFloat(blurM[1]) } : {}),
        ...(flt.includes('grayscale') ? { gray: true } : {}),
        ...(flt.includes('sepia') ? { sepia: true } : {}),
        ...(flt.includes('invert') ? { invert: true } : {}),
        ...(satVal !== 100 ? { sat: Math.round(satVal) } : {}),
        ...(briVal !== 0 ? { bright: Math.round(briVal) } : {}),
        ...(conVal !== 100 ? { contrast: Math.round(conVal) } : {}),
        ...(hueVal != null ? { hue: Math.round(hueVal * 10) / 10 } : {}),
        ...(cm ? { cm } : {}),
        ...(imgGlowR != null ? { glowR: imgGlowR } : {}),
        ...(imgGlowC ? { glowC: imgGlowC } : {}),
        ...(blend ? { blend } : {}),
        t: baseT, ...(touch ? { touch } : {})
      });
      return;
    }

    // 3b. CSS background-clip: text detection (gradient text!)
    const isTextClip = (cs.webkitBackgroundClip === 'text' || cs.backgroundClip === 'text') && cs.backgroundImage && cs.backgroundImage !== 'none';
    const textGradFill = isTextClip ? parseCssGradient(cs.backgroundImage, w, h) : null;

    // 3c. CSS clip-path: polygon(...) / circle(...) / ellipse(...) -> native PathLayer!
    const clipD = clipPathToSvgD(cs.clipPath, w, h);
    if (clipD && w > 0 && h > 0) {
      const bx = extractBoxStyle(el, cs);
      const opCount = (clipD.match(/[MLHVCSQTAZ]/gi) || []).length;
      totalPathOps += opCount;
      if (el.children.length === 0 && !el.textContent.trim()) {
        pushTo(targetList, {
          id: 'pt_' + (++seq), type: 'path', name: customName || 'Clipped Shape',
          d: clipD, vbW: 100, vbH: 100,
          fill: bx.fill, ...(bx.stroke ? { stroke: bx.stroke } : {}),
          ...(bx.shadow ? { shadow: bx.shadow } : {}), ...(blend ? { blend } : {}),
          t: baseT, ...(touch ? { touch } : {})
        });
        return;
      } else {
        const clipChildren = [];
        pushTo(clipChildren, {
          id: 'pt_' + (++seq), type: 'path', name: 'Clip Mask',
          d: clipD, vbW: 100, vbH: 100, clipMode: 'clip_all',
          fill: { mode: 'none', color: '#000000' },
          t: { anchor: 'tl', x: '0', y: '0', w: String(Math.max(1, w)), h: String(Math.max(1, h)) }
        });
        if (bx.fill.mode !== 'none' || bx.stroke || bx.fills || bx.glowR != null) {
          pushTo(clipChildren, {
            id: 'sh_' + (++seq), type: 'shape', name: 'Surface', kind: 'rect', radius: 0, fill: bx.fill,
            ...(bx.fills ? { fills: bx.fills } : {}),
            ...(bx.stroke ? { stroke: bx.stroke } : {}),
            ...(bx.glowR != null ? { glowR: bx.glowR } : {}),
            ...(bx.glowC ? { glowC: bx.glowC } : {}),
            t: { anchor: 'tl', x: '0', y: '0', w: String(Math.max(1, w)), h: String(Math.max(1, h)) }
          });
        }
        const textCompiled = compileTextForElement(el, cs, attrEl, r, clipChildren, false, true);
        if (!textCompiled) for (const ch of el.children) compileElement(ch, depth + 1, r, clipChildren);
        pushTo(targetList, {
          id: 'ov_' + (++seq), type: 'overlap', name: customName || 'Clip-Path Group',
          children: clipChildren, t: baseT, ...(touch ? { touch } : {})
        });
        return;
      }
    }

    // ::before decorative pseudo-element
    if (el !== startRoot) compilePseudo(el, '::before', r, originRect, targetList);

    // 4. Explicit Shape OR Visual Box (with per-side borders, multi/inset shadows, texture, blurBehind)
    const explicitShape = el.getAttribute('data-shape');
    if (!isTextClip && (explicitShape || el !== startRoot) && w > 0 && h > 0) {
      const bx = extractBoxStyle(el, cs);
      const clipMode = el.getAttribute('data-clip') || '';
      const hasBlur = bx.blurBehind > 0;
      if (hasBlur) {
        if (totalBlurs >= VWGT2_LIMITS.maxBlurs) warnOnce(`Hit ${VWGT2_LIMITS.maxBlurs} intra-widget blur cap`);
        totalBlurs++;
      }
      const hasVisual = !!explicitShape || bx.fill.mode !== 'none' || !!bx.stroke || !!bx.sideBorders || !!bx.outline || bx.shadows.length > 0 || !!clipMode || hasBlur || !!bx.fills || bx.innerRatio != null || bx.exp != null || bx.glowR != null;
      const hasLeafTextOnly = el.children.length === 0 && ((el.textContent && el.textContent.trim().length > 0) || el.hasAttribute('data-timer'));
      if (hasVisual || (touch && !hasLeafTextOnly && !bx.bgUrl)) {
        const minDim = Math.min(w, h);
        const allSame = bx.radii.every(v => Math.abs(v - bx.radii[0]) < 0.5);
        const kind = explicitShape || ((allSame && Math.abs(w - h) < 2 && bx.radii[0] >= minDim / 2 - 1) ? 'circle'
          : (allSame && bx.radii[0] >= minDim / 2 - 1) ? 'capsule' : 'round_rect');
        pushTo(targetList, {
          id: 'sh_' + (++seq), type: 'shape', name: customName || (explicitShape ? explicitShape : 'Box'),
          kind, fill: bx.fill,
          ...(bx.fills ? { fills: bx.fills } : {}),
          ...(bx.stroke ? { stroke: bx.stroke } : {}),
          ...(bx.sideBorders ? { sideBorders: bx.sideBorders } : {}),
          ...(bx.outline ? { outline: bx.outline, ...(bx.outlineOffset ? { outlineOffset: bx.outlineOffset } : {}) } : {}),
          ...(bx.shadows.length === 1 && !bx.shadows[0].inset ? { shadow: bx.shadows[0] } : bx.shadows.length ? { shadows: bx.shadows } : {}),
          ...(hasBlur && totalBlurs <= VWGT2_LIMITS.maxBlurs ? { blurBehind: bx.blurBehind } : {}),
          ...(bx.innerRatio != null ? { innerRatio: bx.innerRatio } : {}),
          ...(bx.exp != null ? { exp: bx.exp } : {}),
          ...(bx.glowR != null ? { glowR: bx.glowR } : {}),
          ...(bx.glowC ? { glowC: bx.glowC } : {}),
          ...(el.hasAttribute('data-sides') ? { sides: parseInt(el.getAttribute('data-sides'), 10) } : {}),
          ...(el.hasAttribute('data-start') ? { startAngle: el.getAttribute('data-start') } : {}),
          ...(el.hasAttribute('data-sweep') ? { sweepAngle: el.getAttribute('data-sweep') } : {}),
          ...(clipMode ? { clipMode } : {}),
          ...(blend ? { blend } : {}),
          ...(allSame ? { radius: Math.round(bx.radii[0]) } : { radii: bx.radii.map(v => Math.round(v)) }),
          t: baseT, ...(touch ? { touch } : {})
        });
        if (explicitShape && !bx.bgUrl && el.children.length === 0 && !el.textContent.trim()) return;
      }
      if (bx.bgUrl) {
        const bgSz = parseCssBgSize(cs.backgroundSize, w, h);
        const bgPos = parseCssBgPosition(cs.backgroundPosition, cs.backgroundPositionX, cs.backgroundPositionY, w, h);
        const bgRep = parseCssBgRepeat(cs.backgroundRepeat);
        const allSameR = bx.radii.every(v => Math.abs(v - bx.radii[0]) < 0.5);
        const imgMask = (allSameR && bx.radii[0] >= Math.min(w, h) / 2 - 1) ? 'circle' : bx.radii.some(v => v > 0) ? 'round_rect' : 'none';
        pushTo(targetList, {
          id: 'im_' + (++seq), type: 'image', name: (customName || 'Box') + ' Bg',
          source: bx.bgUrl, scale: bgSz.scale, mask: imgMask, radius: Math.round(bx.radii[0]),
          ...(!allSameR && imgMask === 'round_rect' ? { radii: bx.radii.map(v => Math.round(v)) } : {}),
          ...(bgPos.posX !== 0.5 ? { posX: bgPos.posX } : {}),
          ...(bgPos.posY !== 0.5 ? { posY: bgPos.posY } : {}),
          ...(bgRep !== 'no-repeat' ? { repeat: bgRep } : {}),
          ...(bgSz.tileW > 0 ? { tileW: bgSz.tileW } : {}),
          ...(bgSz.tileH > 0 ? { tileH: bgSz.tileH } : {}),
          ...(blend ? { blend } : {}),
          t: baseT, ...(touch && !hasVisual ? { touch } : {})
        });
      }
    }

    // 5. Leaf or Inline-Formatted Text -> Single TextLayer (BBCode + Arc + Stroke + Gradient textFill!)
    if (compileTextForElement(el, cs, attrEl, r, targetList)) return;

    function compileTextForElement(el, cs, attrEl, r, targetList, withPseudo = true, clipGroup = false) {
    const childNodes = [...el.childNodes];
    const isFlexOrGrid = cs.display.includes('flex') || cs.display.includes('grid');
    const hasBlockChild = childNodes.some(n => {
      if (n.nodeType !== 1) return false;
      if (isFlexOrGrid) return true;
      if (n.hasAttribute('data-touch') || n.hasAttribute('data-anim') || n.hasAttribute('data-vis') || n.hasAttribute('data-x') || n.hasAttribute('data-y')) return true;
      const ncs = win.getComputedStyle(n);
      if (ncs.display !== 'inline') return true;
      if ((ncs.backgroundColor && ncs.backgroundColor !== 'rgba(0, 0, 0, 0)' && ncs.backgroundColor !== 'transparent') || (parseFloat(ncs.borderTopWidth) || 0) > 0) return true;
      return !INLINE_BBCODE_TAGS.has(n.tagName.toLowerCase());
    });
    const liveTimerKey = normalizeLiveTimerKey(attrEl.getAttribute('data-timer'));
    const liveTimerFmt = (attrEl.getAttribute('data-timer-format') || '').trim();
    const hasAnyText = (el.textContent && el.textContent.trim().length > 0) || !!liveTimerKey;
    if (!hasBlockChild && hasAnyText) {
      const ws = parseCssWhiteSpace(cs.whiteSpace);
      const rawSerialized = serializeInlineToBbCode(el, rawTextMap, win, ws === 'normal' || ws === 'nowrap');
      const serialized = (ws === 'pre' || ws === 'pre-wrap')
        ? rawSerialized.replace(/\r\n/g, '\n').replace(/\r/g, '\n')
        : rawSerialized.replace(/[ \t]+/g, ' ').replace(/ *\n */g, '\n').trim();
      const rawStr = serialized || (liveTimerKey ? `$st(timer, ${liveTimerKey})$` : '');
      if (rawStr) {
        const font = resolveCompiledFontFamily(cs.fontFamily, embeddedFontNames);
        const col = resolvedCol('#14171D');
        const tCase = cs.textTransform === 'uppercase' ? 'upper' : cs.textTransform === 'lowercase' ? 'lower' : cs.textTransform === 'capitalize' ? 'cap' : 'none';
        const align = cs.textAlign === 'center' || cs.justifyContent === 'center' ? 'center' : (cs.textAlign === 'right' || cs.textAlign === 'end') ? 'right' : 'left';
        const tShadow = parseCssShadow(cs.textShadow);
        const tShadowsAll = parseCssShadows(cs.textShadow).slice(0, 6);
        const tDecoration = parseCssTextDecoration(cs, el, resolveInlineVarColor);
        const fontSize = Math.round((parseFloat(cs.fontSize) || 14) * 10) / 10;
        const lsPx = parseFloat(cs.letterSpacing);
        const lsEm = Number.isFinite(lsPx) && lsPx !== 0 ? Math.round((lsPx / fontSize) * 100) / 100 : 0;
        const lhPx = parseFloat(cs.lineHeight);
        const lhMult = Number.isFinite(lhPx) && lhPx > 0 ? Math.round((lhPx / fontSize) * 100) / 100 : 1.15;
        // Wave 2A text fields: variable font axes, word spacing, multi-shadow, text image, text path, auto-fit range
        const axesAttr = (attrEl.getAttribute('data-font-axes') || '').trim();
        const fvsCss = String(cs.fontVariationSettings || 'normal').trim();
        const axesSrc = axesAttr || (fvsCss !== 'normal' ? fvsCss : '');
        const axes = {};
        if (axesSrc) {
          for (const m of axesSrc.matchAll(/["']?([a-zA-Z]{4})["']?\s+(-?\d+(?:\.\d+)?)/g)) {
            axes[m[1]] = parseFloat(m[2]);
          }
        }
        const axesObj = Object.keys(axes).length > 0 ? axes : null;
        const wordSpAttrRaw = parseFloat(attrEl.getAttribute('data-word-spacing') || '');
        const wordSpCss = parseFloat(cs.wordSpacing);
        const wordSpVal = Number.isFinite(wordSpAttrRaw) ? wordSpAttrRaw : (Number.isFinite(wordSpCss) && wordSpCss !== 0 ? wordSpCss : null);
        const textImgAttr = (attrEl.getAttribute('data-text-image') || '').trim();
        const textImg = textImgAttr || null;
        const pathDAttr = (attrEl.getAttribute('data-text-path') || '').trim();
        const pathD = pathDAttr || null;
        const pathOffRaw = parseFloat(attrEl.getAttribute('data-text-path-offset') || '');
        const pathOff = Number.isFinite(pathOffRaw) ? pathOffRaw : null;
        const minSpRaw = parseFloat(attrEl.getAttribute('data-min-size') || '');
        const minSp = Number.isFinite(minSpRaw) && minSpRaw > 0 ? minSpRaw : null;
        const maxSpRaw = parseFloat(attrEl.getAttribute('data-max-size') || '');
        const maxSp = Number.isFinite(maxSpRaw) && maxSpRaw > 0 ? maxSpRaw : null;
        const padL = parseFloat(cs.paddingLeft) || 0, padR = parseFloat(cs.paddingRight) || 0;
        const padT = parseFloat(cs.paddingTop) || 0, padB = parseFloat(cs.paddingBottom) || 0;
        const txW = Math.max(8, Math.round((w - padL - padR) * 10) / 10);
        const txH = Math.max(10, Math.round((h - padT - padB) * 10) / 10);
        const strokeW = parseFloat(attrEl.getAttribute('data-stroke-w') || '0') || 0;
        const strokeCol = strokeW > 0 ? resolveColorExpr(attrEl.getAttribute('data-stroke-color') || '#FFFFFF', '#FFFFFF') : '';
        const textFillAttr = (attrEl.getAttribute('data-text-fill') || '').trim();
        const textFillAttrGrad = textFillAttr ? parseCssGradient(textFillAttr, w, h) : null;
        const estLines = Math.max(1, Math.round(txH / Math.max(10, fontSize * lhMult)));
        const lineClamp = parseCssLineClamp(cs);
        const maxLines = parseInt(
          attrEl.getAttribute('data-max-lines') ||
          String(lineClamp > 0 ? lineClamp : (ws === 'nowrap' ? 1 : Math.max(rawStr.split('\n').length, estLines > 1 ? estLines : 1))),
          10
        ) || 1;
        const explicitEllipsis = cs.textOverflow === 'ellipsis' || lineClamp > 0;
        const explicitClip = !explicitEllipsis && (cs.overflow === 'hidden' || cs.overflowX === 'hidden') && cs.textOverflow === 'clip';
        const isDynamicFormula = rawStr.includes('$') || rawStr.includes('{{');
        const fitAttr = attrEl.getAttribute('data-fit');
        // Auto-fit single-line dynamic formulas unless text-overflow: ellipsis was explicitly requested
        const autoFit = fitAttr === 'true' || (fitAttr !== 'false' && !explicitEllipsis && isDynamicFormula && maxLines === 1);
        // Live single-line text in a box that hugs it can outgrow its compile-time sample (and Roboto runs wider than
        // desktop fonts). A hugging box grows the way its parent placed it (centred, pushed to the end, or from the
        // start), so give it ~8% headroom on that side, kept inside the parent's content box. A wider box has its own
        // slack, and a sample that overflows a fixed box (an empty value measured as "Sample") is fitted, not grown.
        const baseX = clipGroup ? 0 : x, baseY = clipGroup ? 0 : y;
        let txAlign = align, txX = baseX + padL, safeTxW = txW;
        const par = el.parentElement;
        const textRange = idoc.createRange();
        textRange.selectNodeContents(el);
        if (!clipGroup && isDynamicFormula && maxLines === 1 && !explicitEllipsis && par && Math.abs(textRange.getBoundingClientRect().width - txW) <= 1) {
          const pr = par.getBoundingClientRect(), pcs = win.getComputedStyle(par);
          const cL = pr.left + (parseFloat(pcs.borderLeftWidth) || 0) + (parseFloat(pcs.paddingLeft) || 0) - originRect.left;
          const cR = pr.right - (parseFloat(pcs.borderRightWidth) || 0) - (parseFloat(pcs.paddingRight) || 0) - originRect.left;
          const gapL = x - cL, gapR = cR - (x + w);
          if (align === 'left' && gapL > 1) txAlign = Math.abs(gapL - gapR) <= 1 ? 'center' : gapR <= 1 ? 'right' : 'left';
          const grow = txW * 0.08 + 2;
          const roomL = xExpr ? 0 : Math.max(0, txX - cL), roomR = Math.max(0, cR - (txX + txW));
          const growL = txAlign === 'right' ? Math.min(grow, roomL) : txAlign === 'center' ? Math.min(grow / 2, roomL, roomR) : 0;
          const growR = txAlign === 'left' ? Math.min(grow, roomR) : txAlign === 'center' ? growL : 0;
          txX -= growL;
          safeTxW = Math.round((txW + growL + growR) * 10) / 10;
        }
        pushTo(targetList, {
          id: 'tx_' + (++seq), type: 'text', name: customName || rawStr.replace(/\[\/?[a-z=0-9#.]+\]/gi, '').slice(0, 18),
          text: rawStr, font, weight: parseInt(cs.fontWeight, 10) || 400,
          ...(cs.fontStyle === 'italic' ? { italic: true } : {}),
          size: fontSize, color: col, align: txAlign,
          ...((textFillAttrGrad || textGradFill) ? { textFill: textFillAttrGrad || textGradFill } : {}),
          ...(lsEm ? { ls: lsEm } : {}),
          ...(lhMult !== 1.15 ? { lh: lhMult } : {}),
          ...(maxLines > 1 ? { maxLines } : {}),
          ...(explicitClip ? { ellipsis: false } : {}),
          ...(ws !== 'normal' ? { ws } : {}),
          ...(tDecoration ? { decoration: tDecoration } : {}),
          ...(tCase !== 'none' ? { case: tCase } : {}),
          ...(autoFit ? { fitWidth: true } : {}),
          ...(strokeW > 0 ? { stroke: { w: strokeW, color: strokeCol } } : {}),
          ...(tShadow ? { shadow: tShadow } : {}),
          ...(tShadowsAll.length > 1 ? { shadows: tShadowsAll } : {}),
          ...(axesObj ? { axes: axesObj } : {}),
          ...(wordSpVal != null ? { wordSp: Math.round(wordSpVal * 10) / 10 } : {}),
          ...(textImg ? { textImg } : {}),
          ...(pathD ? { pathD } : {}),
          ...(pathOff != null ? { pathOff } : {}),
          ...(minSp != null ? { minSp } : {}),
          ...(maxSp != null ? { maxSp } : {}),
          ...(attrEl.hasAttribute('data-arc') ? { arcR: parseFloat(attrEl.getAttribute('data-arc')) || 0 } : {}),
          ...(attrEl.hasAttribute('data-arc-start') ? { arcStart: parseFloat(attrEl.getAttribute('data-arc-start')) } : {}),
          ...(liveTimerKey ? { liveTimer: liveTimerKey } : {}),
          ...(liveTimerKey && liveTimerFmt ? { liveTimerFmt } : {}),
          t: clipGroup
            ? { anchor: 'tl', x: String(Math.round(txX * 10) / 10), y: String(Math.round((baseY + padT) * 10) / 10), w: String(safeTxW), h: String(txH) }
            : { ...baseT, x: xExpr || String(Math.round(txX * 10) / 10), y: yExpr || String(Math.round((baseY + padT) * 10) / 10), w: String(safeTxW), h: String(txH) },
          ...(touch ? { touch } : {})
        });
      }
      if (withPseudo && el !== startRoot) compilePseudo(el, '::after', r, originRect, targetList);
      return true;
    }
    return false;
    }

    // 6. Clipped or dynamically-transformed container -> OverlapGroup (preserves clip / data-x / data-y / data-vis / data-rot / data-opacity / data-anim!)
    const clipRad = parseFloat(cs.borderTopLeftRadius) || 0;
    const isClippedContainer = cs.overflow === 'hidden';
    const hasDynamicGroupTransform = !!(xExpr || yExpr || visStr || rawOpacityAttr || rotStr || whenStr || anims.length);
    if (el !== startRoot && (isClippedContainer || hasDynamicGroupTransform) && el.children.length > 0) {
      const ovChildren = [];
      for (const ch of el.children) compileElement(ch, depth + 1, r, ovChildren);
      if (ovChildren.length > 0) {
        pushTo(targetList, {
          id: 'ov_' + (++seq), type: 'overlap', name: customName || (isClippedContainer ? 'Clipped Group' : 'Dynamic Group'),
          ...(isClippedContainer ? { clip: true, clipRadius: Math.round(clipRad) } : {}),
          children: ovChildren, t: baseT
        });
      }
      compilePseudo(el, '::after', r, originRect, targetList);
      return;
    }

    // 6b. StackGroup: opt-in native wrapping/grid/autoFit containers -> native StackLayer
    const isFlexContainer = cs.display.includes('flex') || cs.display.includes('grid');
    const hasWrapAttr = el.getAttribute('data-wrap') === 'true';
    const hasWrap = hasWrapAttr || cs.flexWrap === 'wrap' || cs.flexWrap === 'wrap-reverse';
    const hasCols = el.hasAttribute('data-cols') && parseInt(el.getAttribute('data-cols'), 10) > 1;
    const hasAutoFit = el.hasAttribute('data-auto-fit') && parseFloat(el.getAttribute('data-auto-fit')) > 0;
    const hasCrossGap = el.hasAttribute('data-cross-gap');
    const gridColsM = cs.gridTemplateColumns && cs.gridTemplateColumns !== 'none' ? cs.gridTemplateColumns.match(/repeat\((\d+)/) : null;
    const hasGridCols = gridColsM && parseInt(gridColsM[1], 10) > 1;
    // Also detect explicit layout data-attrs even if computed display isn't reliable (happy-dom)
    const hasLayoutAttrs = hasWrapAttr || el.hasAttribute('data-cols') || el.hasAttribute('data-auto-fit') || hasCrossGap;
    if (el !== startRoot && (isFlexContainer || hasLayoutAttrs) && el.children.length > 0 && (hasWrap || hasCols || hasAutoFit || hasCrossGap || hasGridCols)) {
      const stackChildren = [];
      for (const ch of el.children) {
        const chRect = ch.getBoundingClientRect();
        const itemLayers = [];
        compileElement(ch, depth + 1, chRect, itemLayers);
        if (itemLayers.length === 1) {
          const item = itemLayers[0];
          item.t = { ...(item.t || {}), anchor: 'tl', x: '0', y: '0' };
          stackChildren.push(item);
        } else if (itemLayers.length > 1) {
          stackChildren.push({
            id: 'ov_' + (++seq), type: 'overlap', name: ch.getAttribute('data-name') || 'Item',
            children: itemLayers,
            t: { anchor: 'tl', x: '0', y: '0', w: String(Math.max(1, Math.round(chRect.width * 10) / 10)), h: String(Math.max(1, Math.round(chRect.height * 10) / 10)) }
          });
        }
      }
      if (stackChildren.length > 0) {
        const dir = cs.flexDirection === 'row' || cs.flexDirection === 'row-reverse' ? 'h' : 'v';
        const rawStackGap = parseFloat(cs.gap || cs.columnGap);
        const gapVal = Number.isFinite(rawStackGap) ? rawStackGap : 6;
        const rawCrossGap = el.hasAttribute('data-cross-gap') ? parseFloat(el.getAttribute('data-cross-gap')) : parseFloat(cs.rowGap);
        const crossGapVal = Number.isFinite(rawCrossGap) ? rawCrossGap : gapVal;
        const colsVal = el.hasAttribute('data-cols') ? parseInt(el.getAttribute('data-cols'), 10) : (hasGridCols ? parseInt(gridColsM[1], 10) : 0);
        const autoFitVal = el.hasAttribute('data-auto-fit') ? parseFloat(el.getAttribute('data-auto-fit')) : 0;
        const alignVal = cs.alignItems === 'center' ? 'center' : cs.alignItems === 'flex-end' ? 'end' : 'start';
        pushTo(targetList, {
          id: 'st_' + (++seq), type: 'stack', name: customName || 'Stack',
          dir, gap: Math.round(gapVal * 10) / 10, align: alignVal,
          ...(hasWrap ? { wrap: true } : {}),
          ...(crossGapVal !== gapVal ? { crossGap: Math.round(crossGapVal * 10) / 10 } : {}),
          ...(colsVal > 1 ? { cols: Math.min(12, colsVal) } : {}),
          ...(autoFitVal > 0 ? { autoFit: autoFitVal } : {}),
          children: stackChildren,
          t: baseT, ...(touch ? { touch } : {})
        });
      }
      return;
    }

    // 7. Recurse into child elements (prunes pure Flexbox/Grid layout wrappers!)
    for (const child of el.children) compileElement(child, depth + 1, originRect, targetList);
    if (el !== startRoot) compilePseudo(el, '::after', r, originRect, targetList);
  }

  for (const child of startRoot.children) compileElement(child, 1, rootRect, rootLayers);

  // Any authored CSS property that was neither natively mapped nor baked produces one grouped warning (no silent drops)
  const anyBaked = bakedElements.length > 0 || pendingBakes.length > 0;
  for (const p of authoredProps) {
    if (HANDLED_CSS_PROPS.has(p)) continue;
    if (anyBaked && BAKED_CSS_PROPS.has(p)) continue;
    droppedProps.add(p);
  }
  if (droppedProps.size > 0) {
    warnOnce(`Unsupported CSS properties ignored: ${[...droppedProps].sort().join(', ')}`);
  }

  const docScreens = Math.max(1, Math.min(9, parseInt(opts.screens || (docKind === 'wallpaper' ? (doc.screens || 3) : 1), 10) || 1));
  const docDefaultScreen = Math.max(1, Math.min(docScreens, parseInt(opts.defaultScreen || (docScreens >= 3 ? 2 : 1), 10) || 1));
  const compiledDoc = {
    format: 'vwgt', v: 2,
    id: opts.id || doc.id || newId('vw'),
    name: opts.name || doc.name || (docKind === 'wallpaper' ? 'Custom Wallpaper' : 'Custom Widget'),
    category: doc.category || (docKind === 'wallpaper' ? 'Wallpaper' : 'Custom'),
    ...(docKind === 'wallpaper' ? { kind: 'wallpaper', screens: docScreens, defaultScreen: docDefaultScreen } : {}),
    ...(sceneConfig ? { scene: sceneConfig } : {}),
    w: W, h: H, scaleMode: docKind === 'wallpaper' ? 'fill' : 'fit',
    bg: bgSpec,
    globals: mergedGlobals,
    ...(apiSpecs.length ? { apiSpecs } : {}),
    ...(flows.length ? { flows } : {}),
    ...(fontResult.fontCount > 0 ? { fonts: fontResult.fonts } : {}),
    root: { id: 'root', type: 'overlap', name: 'Root', t: { anchor: 'c', w: 'match', h: 'match' }, children: rootLayers },
    rootTouch
  };
  const wpWrap = typeof document !== 'undefined' ? document.getElementById('wpScrollWrap') : null;
  if (wpWrap) wpWrap.style.display = (docKind === 'wallpaper' || docScreens > 1) ? 'flex' : 'none';
  const bytes = measureDocBytesWithoutFonts(compiledDoc);
  if (bytes > VWGT2_LIMITS.hardBytes) warnOnce(`JSON size ${(bytes/1024).toFixed(1)} KB exceeds 256 KB hard cap`);
  else if (bytes > VWGT2_LIMITS.targetBytes) warnOnce(`JSON size ${(bytes/1024).toFixed(1)} KB exceeds 128 KB budget`);
  return {
    doc: compiledDoc, layerCount: totalCount, pathOps: totalPathOps, blurCount: totalBlurs, shaderCount: totalShaders,
    bytes, fontCount: fontResult.fontCount, fontBytes: fontResult.fontBytes, globalCount: mergedGlobals.length,
    warnings, bakedElements, bakedBytes: bakedBytesTotal, pendingBakes, droppedProperties: [...droppedProps].sort()
  };
}

/**
 * Lightweight vwgt-1 -> clean HTML decompiler so Marketplace items and Android #w= links
 * open seamlessly in the HTML Builder!
 */
// Touch object -> data-touch text (one step; chains join with "; ").
function formatTouchPart(t) {
  if (!t || !t.type || t.type === 'none') return '';
  let s = t.type;
  if (t.type === 'launch_intent') {
    if (t.target) s += ':' + t.target;
    if (t.data) s += '|data=' + t.data;
    if (t.pkg) s += '|pkg=' + t.pkg;
    if (t.cls) s += '|cls=' + t.cls;
    if (t.extras && typeof t.extras === 'object') {
      for (const [ek, ev] of Object.entries(t.extras)) s += `|extra.${ek}=${ev}`;
    }
  } else {
    if (t.target) s += ':' + t.target;
    if (t.arg) s += ':' + t.arg;
  }
  if (t.haptic) s += '|haptic';
  if (t.if) s = 'if:' + t.if + '?' + s;
  return s;
}

function decompileDocToHtml(wDoc) {
  const W = wDoc.w || 336, H = wDoc.h || 168;
  const bg = wDoc.bg || { fill: { mode: 'solid', color: '#FFFFFF' }, radius: 26, stroke: { w: 1, color: '#DCE2EC' }, pad: 14 };
  const pad = bg.pad ?? 14;
  const bgStyle = bg.fill?.mode === 'linear'
    ? `linear-gradient(${(bg.fill.angle ?? 145) + 90}deg, ${toCssColor(evalTpl(bg.fill.color||'#FFFFFF'))}, ${toCssColor(evalTpl(bg.fill.endColor||'#F7F9FC'))})`
    : toCssColor(evalTpl(bg.fill?.color || '#FFFFFF'));
  const borderCss = bg.stroke?.w > 0 ? `border:${bg.stroke.w}px solid ${toCssColor(evalTpl(bg.stroke.color||'#DCE2EC'))};` : '';
  const cssVars = ':root {\n' + (wDoc.globals || []).map(g => `  --${g.name.replace(/_/g,'-')}: ${g.value};`).join('\n') + '\n}';
  const fontFaceRules = [];
  if (wDoc.fonts && typeof wDoc.fonts === 'object') {
    for (const [fam, b64] of Object.entries(wDoc.fonts)) {
      const cleanFam = sanitizeFontFamily(fam);
      const cleanB64 = normalizeFontBase64(b64);
      if (!cleanFam || !cleanB64) continue;
      const safeFile = cleanFam.replace(/[^a-zA-Z0-9._-]+/g, '_') + '.ttf';
      studioFonts[cleanFam] = { b64: cleanB64, fileName: safeFile, bytes: base64DecodedBytes(cleanB64), mime: 'font/ttf' };
      fontFaceRules.push(`@font-face {\n  font-family: '${cleanFam.replace(/'/g, '')}';\n  src: url('fonts/${safeFile}');\n}`);
    }
  }

  // Measure via native renderer pass to grab exact renderedBoxes for lossless decompilation!
  // The pass skips layers hidden right now (vis/alpha/when), so measure a copy with those (and anims) left out;
  // they go back on as data-* attributes below.
  const measureNode = (n) => {
    if (!n || typeof n !== 'object') return n;
    const { vis, alpha, when, anims, ...t } = n.t || {};
    return { ...n, ...(n.t ? { t } : {}), ...(Array.isArray(n.children) ? { children: n.children.map(measureNode) } : {}) };
  };
  const prevDoc = doc, prevBoxes = renderedBoxes;
  let pieces = [];
  try {
    const measureRoot = measureNode(wDoc.root);
    doc = { ...wDoc, root: measureRoot }; renderedBoxes = [];
    const tmpC = document.createElement('canvas');
    tmpC.width = W; tmpC.height = H;
    const ctx = tmpC.getContext('2d');
    if (ctx) drawLayer(ctx, measureRoot, pad, pad, Math.max(10, W - pad*2), Math.max(10, H - pad*2), null);
    const boxMap = new Map();
    for (const b of renderedBoxes) boxMap.set(b.id, b);
    const r1 = (v) => Math.round(v * 10) / 10;
    const cssStops = (f) => (Array.isArray(f.stops) && f.stops.length >= 2 ? f.stops : [{ color: f.color }, ...(f.midColor ? [{ color: f.midColor }] : []), { color: f.endColor }])
      .map(st => toCssColor(evalTpl(st.color || '#000000')) + (st.pos != null ? ` ${r1(st.pos * 100)}%` : '')).join(', ');
    const cssFill = (f) => !f ? ''
      : f.mode === 'solid' ? toCssColor(evalTpl(f.color))
      : f.mode === 'linear' ? `linear-gradient(${(f.angle ?? 90) + 90}deg, ${cssStops(f)})`
      : f.mode === 'radial' ? `radial-gradient(circle, ${cssStops(f)})`
      : f.mode === 'sweep' ? `conic-gradient(from ${(f.angle ?? 0) + 90}deg, ${cssStops(f)})` : '';
    const cssShadow = (list) => list.filter(Boolean).map(sh => `${sh.inset ? 'inset ' : ''}${sh.dx || 0}px ${sh.dy || 0}px ${sh.r ?? sh.blur ?? 0}px ${toCssColor(evalTpl(sh.color || '#38121417'))}`).join(', ');
    // SVG gradient in viewBox units, the inverse of resolveSvgGradientUrl's userSpaceOnUse branch.
    const svgGradient = (gid, f, vbW, vbH) => {
      const g = f.geo || [];
      const stops = (Array.isArray(f.stops) && f.stops.length >= 2 ? f.stops : [{ color: f.color, pos: 0 }, { color: f.endColor, pos: 1 }])
        .map(st => `<stop${st.pos != null ? ` offset="${st.pos}"` : ''} stop-color="${toCssColor(evalTpl(st.color || '#000000'))}"></stop>`).join('');
      return f.mode === 'radial'
        ? `<defs><radialGradient id="${gid}" gradientUnits="userSpaceOnUse" cx="${r1((g[0] ?? 0.5) * vbW * 1000) / 1000}" cy="${r1((g[1] ?? 0.5) * vbH * 1000) / 1000}" r="${r1((g[2] ?? 0.5) * Math.max(vbW, vbH) * 1000) / 1000}">${stops}</radialGradient></defs>`
        : `<defs><linearGradient id="${gid}" gradientUnits="userSpaceOnUse" x1="${r1((g[0] ?? 0) * vbW * 1000) / 1000}" y1="${r1((g[1] ?? 0) * vbH * 1000) / 1000}" x2="${r1((g[2] ?? 1) * vbW * 1000) / 1000}" y2="${r1((g[3] ?? 0) * vbH * 1000) / 1000}">${stops}</linearGradient></defs>`;
    };

    // The compiler adds an empty tap-target box in front of tappable live text; the text div below brings it back.
    const same = (a, b) => JSON.stringify(a) === JSON.stringify(b);
    const textTapBoxes = new Set();
    (function findTapBoxes(n) {
      (n?.children || []).forEach((c, i, arr) => {
        const next = arr[i + 1];
        if (c.type === 'shape' && c.fill?.mode === 'none' && !c.stroke && !c.shadow && !c.shadows && c.touch
          && next?.type === 'text' && same(c.t, next.t) && same(c.touch, next.touch)) textTapBoxes.add(c.id);
        findTapBoxes(c);
      });
    })(wDoc.root);

    function emit(node, ox = 0, oy = 0) {
      if (!node || node.id === 'root') { (node?.children || []).forEach(c => emit(c, ox, oy)); return; }
      if (textTapBoxes.has(node.id)) return;
      const b = boxMap.get(node.id);
      let pos = b ? `position:absolute;left:${r1(b.x - ox)}px;top:${r1(b.y - oy)}px;width:${r1(b.w)}px;height:${r1(b.h)}px;` : '';
      const nt = node.t || {};
      const touchAttr = (node.touch?.type && node.touch.type !== 'none'
        ? ` data-touch="${esc([formatTouchPart(node.touch), ...(node.touch.chain || []).map(formatTouchPart)].filter(Boolean).join('; '))}"` : '')
        + [['vis', 'data-vis'], ['alpha', 'data-opacity'], ['rot', 'data-rot'], ['when', 'data-when']]
          .filter(([k]) => nt[k] != null && nt[k] !== '' && !(k === 'alpha' && String(nt[k]) === '100') && !(k === 'rot' && String(nt[k]) === '0'))
          .map(([k, a]) => ` ${a}="${esc(String(nt[k]))}"`).join('')
        + (Array.isArray(nt.anims) && nt.anims.length ? ` data-anim="${esc(formatDataAnim(nt.anims))}"` : '')
        + [['minW', 'data-min-w'], ['maxW', 'data-max-w'], ['minH', 'data-min-h'], ['maxH', 'data-max-h'], ['ar', 'data-aspect']]
          .filter(([k]) => nt[k] != null && Number.isFinite(Number(nt[k])) && Number(nt[k]) > 0)
          .map(([k, a]) => ` ${a}="${esc(String(nt[k]))}"`).join('');
      // Wave 2A: emit transform-origin + static 3D as CSS so the compiler round-trips them
      const transformCss = [
        (nt.ox != null || nt.oy != null) ? `transform-origin:${Math.round((Number(nt.ox ?? 0.5)) * 100)}% ${Math.round((Number(nt.oy ?? 0.5)) * 100)}%;` : '',
        (nt.rx != null && Number(nt.rx) !== 0) || (nt.ry != null && Number(nt.ry) !== 0)
          ? `transform:${nt.persp != null ? `perspective(${nt.persp}px) ` : ''}${nt.rx != null && Number(nt.rx) !== 0 ? `rotateX(${nt.rx}deg) ` : ''}${nt.ry != null && Number(nt.ry) !== 0 ? `rotateY(${nt.ry}deg)` : ''};`
          : ''
      ].filter(Boolean).join('');
      if (transformCss) pos += transformCss;
      if (node.type === 'overlap' && node.pager) {
        const interval = node.interval != null ? Number(node.interval) : VWGT2_LIMITS.defaultPagerMs;
        const pagerVal = interval > 0 ? String(Math.round(interval)) : 'manual';
        const pagerAttrs = ` data-pager="${esc(pagerVal)}"` + (node.transition && node.transition !== 'fade' ? ` data-transition="${esc(String(node.transition))}"` : '');
        const clipCss = node.clip ? `overflow:hidden;border-radius:${node.clipRadius || 0}px;` : '';
        pieces.push(`  <div style="${pos}${clipCss}"${pagerAttrs}${touchAttr}>`);
        (node.children || []).forEach(c => emit(c, b ? b.x : ox, b ? b.y : oy));
        pieces.push('  </div>');
        return;
      }
      if (node.type === 'overlap' && b && (node.clip || touchAttr)) {
        // A group that clips or carries vis/opacity/rotation stays a group; its children are placed inside it.
        const clipCss = node.clip ? `overflow:hidden;border-radius:${node.clipRadius || 0}px;` : '';
        pieces.push(`  <div style="${pos}${clipCss}"${touchAttr}>`);
        (node.children || []).forEach(c => emit(c, b.x, b.y));
        pieces.push('  </div>');
        return;
      }
      if (node.type === 'path') {
        const vbW = Number(node.vbW) || 24, vbH = Number(node.vbH) || 24;
        const gid = 'g-' + String(node.id).replace(/[^\w-]/g, '');
        const f = node.fill || {};
        const grad = f.mode === 'linear' || f.mode === 'radial';
        const fillAttr = grad ? `url(#${gid})` : f.mode === 'solid' ? toCssColor(evalTpl(f.color)) : 'none';
        const st = node.stroke?.w > 0 ? ` stroke="${toCssColor(evalTpl(node.stroke.color))}" stroke-width="${node.stroke.w}"${node.stroke.dash ? ` stroke-dasharray="${node.stroke.dash} ${node.stroke.gap ?? node.stroke.dash}"` : ''}` : '';
        // Wave 2A: preserve boolOp/boolPaths/trim/glow
        const svgAttrs = (node.clipMode ? ` data-clip="${esc(node.clipMode)}"` : '')
          + (node.blend ? ` data-blend="${esc(node.blend)}"` : '')
          + (node.boolOp ? ` data-boolean-op="${esc(node.boolOp)}"` : '')
          + (Array.isArray(node.boolPaths) && node.boolPaths.length ? ` data-boolean-paths="${esc(node.boolPaths.join('||'))}"` : '')
          + (node.trimStart != null ? ` data-trim-start="${esc(String(node.trimStart))}"` : '')
          + (node.trimEnd != null ? ` data-trim-end="${esc(String(node.trimEnd))}"` : '')
          + (node.glowR != null ? ` data-glow="${esc(String(node.glowR))}"` : '')
          + (node.glowC ? ` data-glow-color="${esc(node.glowC)}"` : '');
        pieces.push(`  <svg style="${pos}" viewBox="0 0 ${vbW} ${vbH}" preserveAspectRatio="none"${svgAttrs}${touchAttr}>${grad ? svgGradient(gid, f, vbW, vbH) : ''}<path d="${esc(node.d || '')}" fill="${fillAttr}"${node.fillRule === 'evenodd' ? ' fill-rule="evenodd"' : ''}${st}></path></svg>`);
        return;
      }
      if (node.type === 'text') {
        const col = node.color?.startsWith('$gv(') ? 'var(--' + node.color.slice(4, -2).replace(/_/g,'-') + ')' : toCssColor(evalTpl(node.color || '#14171D'));
        const fam = node.font === 'mono' ? 'font-family:monospace;'
          : node.font === 'serif' ? 'font-family:Georgia,serif;'
          : node.font === 'condensed' ? 'font-family:sans-serif-condensed,sans-serif;'
          : (node.font && node.font !== 'sans') ? `font-family:'${esc(String(node.font).replace(/'/g, ''))}',sans-serif;`
          : '';
        const timerAttr = node.liveTimer ? ` data-timer="${esc(node.liveTimer)}"${node.liveTimerFmt ? ` data-timer-format="${esc(node.liveTimerFmt)}"` : ''}` : '';
        const caseCss = { upper: 'uppercase', lower: 'lowercase', cap: 'capitalize' }[node.case] || '';
        const allTextShadows = [node.shadow, ...(Array.isArray(node.shadows) ? node.shadows : [])].filter(Boolean);
        const decColor = node.decoration?.color ? toCssColor(evalTpl(node.decoration.color)) : '';
        const decCss = node.decoration && node.decoration.line
          ? `text-decoration:${node.decoration.line}${node.decoration.style ? ' ' + node.decoration.style : ''}${decColor ? ' ' + decColor : ''};`
            + `text-decoration-line:${node.decoration.line};text-decoration-style:${node.decoration.style || 'solid'};`
            + (decColor ? `text-decoration-color:${decColor};` : '')
            + (node.decoration.w ? `text-decoration-thickness:${node.decoration.w}px;` : '')
          : '';
        const textCss = (node.lh ? `line-height:${node.lh};` : '') + (node.ls ? `letter-spacing:${node.ls}em;` : '')
          + (caseCss ? `text-transform:${caseCss};` : '') + (node.ws ? `white-space:${node.ws};` : '')
          + decCss
          + (allTextShadows.length ? `text-shadow:${cssShadow(allTextShadows)};` : '')
          + (node.wordSp != null ? `word-spacing:${node.wordSp}px;` : '')
          + (node.axes && Object.keys(node.axes).length ? `font-variation-settings:${Object.entries(node.axes).map(([k,v]) => `'${k}' ${v}`).join(', ')};` : '');
        const fitAttr = node.fitWidth ? ' data-fit="true"' : /\$|\{\{/.test(node.text || '') ? ' data-fit="false"' : '';
        // Wave 2A: preserve axes/wordSp/shadows/textImg/pathD/pathOff/minSp/maxSp
        const extraAttrs =
          (node.axes && Object.keys(node.axes).length ? ` data-font-axes="${esc(Object.entries(node.axes).map(([k,v]) => `"${k}" ${v}`).join(', '))}"` : '')
          + (node.wordSp != null ? ` data-word-spacing="${esc(String(node.wordSp))}"` : '')
          + (node.textImg ? ` data-text-image="${esc(node.textImg)}"` : '')
          + (node.pathD ? ` data-text-path="${esc(node.pathD)}"` : '')
          + (node.pathOff != null ? ` data-text-path-offset="${esc(String(node.pathOff))}"` : '')
          + (node.minSp != null ? ` data-min-size="${esc(String(node.minSp))}"` : '')
          + (node.maxSp != null ? ` data-max-size="${esc(String(node.maxSp))}"` : '')
          + (node.arcR != null ? ` data-arc="${esc(String(node.arcR))}"` : '')
          + (node.arcStart != null ? ` data-arc-start="${esc(String(node.arcStart))}"` : '')
          + (node.stroke?.w > 0 ? ` data-stroke-w="${esc(String(node.stroke.w))}" data-stroke-color="${esc(toCssColor(evalTpl(node.stroke.color || '#FFFFFF')))}"` : '')
          + (node.textFill ? ` data-text-fill="${esc(cssFill(node.textFill))}"` : '');
        pieces.push(`  <div style="${pos}font-size:${node.size||14}px;font-weight:${node.weight||400};${node.italic?'font-style:italic;':''}color:${col};text-align:${node.align||'left'};${fam}${textCss}" data-max-lines="${node.maxLines || 1}"${fitAttr}${timerAttr}${extraAttrs}${touchAttr}>${esc(node.text||'')}</div>`);
      } else if (node.type === 'shape') {
        const bgFill = cssFill(node.fill);
        const bgC = bgFill ? `background:${bgFill};` : '';
        const shadows = cssShadow([node.shadow, ...(Array.isArray(node.shadows) ? node.shadows : [])]);
        const strokeDash = node.stroke?.dash > 0;
        const stC = node.stroke?.w > 0 ? `border:${node.stroke.w}px ${strokeDash ? 'dashed' : 'solid'} ${toCssColor(evalTpl(node.stroke.color))};${strokeDash ? 'border-style:dashed;' : ''}` : '';
        const sideBorderCss = node.sideBorders ? ['top', 'right', 'bottom', 'left'].map(side => {
          const sb = node.sideBorders[side];
          if (!sb || !(sb.w > 0)) return '';
          return `border-${side}:${sb.w}px ${sb.dash > 0 ? 'dashed' : 'solid'} ${toCssColor(evalTpl(sb.color || '#DDE2EC'))};`;
        }).join('') : '';
        const outlineCss = node.outline?.w > 0
          ? `outline:${node.outline.w}px ${node.outline.dash > 0 ? 'dashed' : 'solid'} ${toCssColor(evalTpl(node.outline.color || '#2563EB'))};outline-width:${node.outline.w}px;outline-style:${node.outline.dash > 0 ? 'dashed' : 'solid'};outline-color:${toCssColor(evalTpl(node.outline.color || '#2563EB'))};outline-offset:${node.outlineOffset || 0}px;`
          : '';
        const rad = Array.isArray(node.radii) && node.radii.length === 4
          ? `${r1(node.radii[0])}px ${r1(node.radii[1])}px ${r1(node.radii[2])}px ${r1(node.radii[3])}px`
          : node.radius != null ? node.radius + 'px' : node.kind === 'circle' ? '50%' : '14px';
        // Wave 2A: preserve fills/innerRatio/exp/glowR/glowC/stroke.fill
        const shapeAttrs =
          (node.kind && node.kind !== 'round_rect' ? ` data-shape="${esc(node.kind)}"` : '')
          + (node.innerRatio != null ? ` data-inner-ratio="${esc(String(node.innerRatio))}"` : '')
          + (node.exp != null ? ` data-exp="${esc(String(node.exp))}"` : '')
          + (node.glowR != null ? ` data-glow="${esc(String(node.glowR))}"` : '')
          + (node.glowC ? ` data-glow-color="${esc(node.glowC)}"` : '')
          + (node.stroke?.fill ? ` data-border-gradient="${esc(cssFill(node.stroke.fill))}"` : '')
          + (node.sides != null ? ` data-sides="${esc(String(node.sides))}"` : '')
          + (node.startAngle != null ? ` data-start="${esc(String(node.startAngle))}"` : '')
          + (node.sweepAngle != null ? ` data-sweep="${esc(String(node.sweepAngle))}"` : '')
          + (node.clipMode ? ` data-clip="${esc(node.clipMode)}"` : '')
          + (node.blend && node.blend !== 'normal' ? ` data-blend="${esc(node.blend)}"` : '')
          + (node.blurBehind > 0 ? ` data-blur-behind="${esc(String(node.blurBehind))}"` : '')
          + (strokeDash ? ` data-dash="${esc(String(node.stroke.dash))}" data-gap="${esc(String(node.stroke.gap ?? 3))}"` : '');
        // Multi-layer fills -> stacked CSS background-image
        const fillsCss = Array.isArray(node.fills) && node.fills.length > 0
          ? `background-image:${node.fills.map(f => cssFill(f)).filter(Boolean).join(', ')};`
          : '';
        pieces.push(`  <div style="${pos}${bgC}${fillsCss}${stC}${sideBorderCss}${outlineCss}border-radius:${rad};${shadows ? `box-shadow:${shadows};` : ''}"${shapeAttrs}${touchAttr}></div>`);
      } else if (node.type === 'progress') {
        const progAttrs =
          (node.vals != null ? ` data-values="${esc(Array.isArray(node.vals) ? node.vals.join(',') : String(node.vals))}"` : '')
          + (Array.isArray(node.colors) && node.colors.length ? ` data-colors="${esc(node.colors.join(','))}"` : '')
          + (node.maxVals != null ? ` data-max-values="${esc(Array.isArray(node.maxVals) ? node.maxVals.join(',') : String(node.maxVals))}"` : '')
          + (node.ringGap != null ? ` data-ring-gap="${esc(String(node.ringGap))}"` : '')
          + (node.ticks ? ` data-ticks="true"` : '')
          + (node.needleC ? ` data-needle-color="${esc(node.needleC)}"` : '')
          + (node.min != null && node.min !== '0' ? ` data-min="${esc(String(node.min))}"` : '')
          + (node.max != null && node.max !== '100' ? ` data-max="${esc(String(node.max))}"` : '')
          + (node.startAngle != null ? ` data-start="${esc(String(node.startAngle))}"` : '')
          + (node.sweepAngle != null ? ` data-sweep="${esc(String(node.sweepAngle))}"` : '')
          + (node.roundCap === false ? ` data-round-cap="false"` : '')
          + (node.segments != null ? ` data-segments="${esc(String(node.segments))}"` : '')
          + (node.gap != null ? ` data-gap="${esc(String(node.gap))}"` : '')
          + (node.endFill ? ` data-end-fill="${esc(node.endFill)}"` : '')
          + (node.dotSeries ? ` data-dot-series="${esc(node.dotSeries)}"` : '')
          + (Array.isArray(node.dotLabels) && node.dotLabels.length ? ` data-dot-labels="${esc(node.dotLabels.join(','))}"` : '');
        pieces.push(`  <div style="${pos}color:${toCssColor(evalTpl(node.fill||'#2563EB'))};background:${toCssColor(evalTpl(node.track||'#DCE3F0'))};" data-progress="${esc(node.value||'$bi(level)$')}" data-progress-kind="${esc(node.kind||'ring')}" data-thickness="${node.thickness||6}"${progAttrs}${touchAttr}></div>`);
      } else if (node.type === 'chart') {
        const chartAttrs =
          (Array.isArray(node.colors) && node.colors.length ? ` data-chart-colors="${esc(node.colors.join(','))}"` : '')
          + (Array.isArray(node.labels) && node.labels.length ? ` data-chart-labels="${esc(node.labels.join(','))}"` : '')
          + (node.thresh != null ? ` data-threshold="${esc(String(node.thresh))}"` : '')
          + (node.threshC ? ` data-threshold-color="${esc(node.threshC)}"` : '')
          + (node.markers ? ` data-markers="true"` : '')
          + (node.showLabels ? ` data-show-labels="true"` : '')
          + (node.grid ? ` data-grid="true"` : '')
          + (node.minV != null ? ` data-min="${esc(String(node.minV))}"` : '')
          + (node.maxV != null ? ` data-max="${esc(String(node.maxV))}"` : '')
          + (node.donutR != null ? ` data-donut-ratio="${esc(String(node.donutR))}"` : '')
          + (node.minLabel ? ` data-min-label="${esc(node.minLabel)}"` : '')
          + (node.maxLabel ? ` data-max-label="${esc(node.maxLabel)}"` : '')
          + (node.smooth === false ? ` data-smooth="false"` : '');
        pieces.push(`  <div style="${pos}color:${toCssColor(evalTpl(node.stroke||'#2563EB'))};" data-chart="${esc(node.source||'weather.hourly_temp')}" data-chart-kind="${esc(node.kind||'area')}"${chartAttrs}${touchAttr}></div>`);
      } else if (node.type === 'repeat') {
        const repeatAttrs =
          (node.filter ? ` data-filter="${esc(node.filter)}"` : '')
          + (node.sortBy ? ` data-sort-by="${esc(node.sortBy)}"` : '')
          + (node.sortDir ? ` data-sort-dir="${esc(node.sortDir)}"` : '')
          + (node.cols > 1 ? ` data-cols="${esc(String(node.cols))}"` : '')
          + (node.empty ? ` data-empty="${esc(node.empty)}"` : '')
          + (node.scroll ? ` data-scroll="true"` : '');
        pieces.push(`  <div style="${pos}" data-each="${esc(node.source||'')}" data-as="${esc(node.itemVar||'item')}" data-limit="${node.limit||5}" data-dir="${esc(node.dir||'v')}" data-gap="${node.gap??6}"${repeatAttrs}${touchAttr}>`);
        (node.children || []).forEach(c => emit(c, b ? b.x : ox, b ? b.y : oy));
        pieces.push('  </div>');
      } else if (node.type === 'stack') {
        const stackAttrs =
          (node.wrap ? ` data-wrap="true"` : '')
          + (node.crossGap != null ? ` data-cross-gap="${esc(String(node.crossGap))}"` : '')
          + (node.cols > 1 ? ` data-cols="${esc(String(node.cols))}"` : '')
          + (node.autoFit > 0 ? ` data-auto-fit="${esc(String(node.autoFit))}"` : '');
        const stackStyle = `display:flex;flex-direction:${node.dir === 'h' ? 'row' : 'column'};gap:${node.gap ?? 6}px;${node.wrap ? 'flex-wrap:wrap;' : ''}align-items:${node.align === 'center' ? 'center' : node.align === 'end' ? 'flex-end' : 'flex-start'};`;
        pieces.push(`  <div style="${pos}${stackStyle}"${stackAttrs}${touchAttr}>`);
        (node.children || []).forEach(c => emit(c, b ? b.x : ox, b ? b.y : oy));
        pieces.push('  </div>');
      } else if (node.type === 'clock') {
        const liveAttr = node.live ? ' data-live="true"' : '';
        const secAttr = node.showSec ? ' data-show-sec="true"' : '';
        const extraAttr = [['tz', 'data-tz'], ['handShape', 'data-hands'], ['handWidth', 'data-hand-width'], ['hourLen', 'data-hour-len'], ['minLen', 'data-min-len'], ['secLen', 'data-sec-len']]
          .filter(([k]) => node[k] != null).map(([k, a]) => ` ${a}="${esc(String(node[k]))}"`).join('')
          + (node.dial ? ` data-dial="${esc(toCssColor(evalTpl(node.dial)))}"` : '')
          + (node.tick ? ` data-tick="${esc(toCssColor(evalTpl(node.tick)))}"` : '')
          + (node.accent ? ` data-accent="${esc(toCssColor(evalTpl(node.accent)))}"` : '')
          + (node.showDate === false ? ' data-show-date="false"' : '');
        pieces.push(`  <div style="${pos}color:${toCssColor(evalTpl(node.hand||'#14171D'))};" data-clock="${esc(node.style||'braun')}" data-brand="${esc(node.brand||'ALLOY')}"${liveAttr}${secAttr}${extraAttr}${touchAttr}></div>`);
      } else if (node.type === 'calendar') {
        const calAttrs = ` data-calendar="true"`
          + ` data-monday="${node.monday !== false}"`
          + ` data-header="${node.header !== false}"`
          + (node.headerFmt ? ` data-header-fmt="${esc(String(node.headerFmt))}"` : '')
          + (node.muted ? ` data-muted="${esc(toCssColor(evalTpl(node.muted)))}"` : '')
          + (node.accent ? ` data-accent="${esc(toCssColor(evalTpl(node.accent)))}"` : '')
          + (node.todayText ? ` data-today-text="${esc(toCssColor(evalTpl(node.todayText)))}"` : '')
          + (node.weekend ? ` data-weekend="${esc(toCssColor(evalTpl(node.weekend)))}"` : '');
        pieces.push(`  <div style="${pos}color:${toCssColor(evalTpl(node.text||'#14171D'))};"${calAttrs}${touchAttr}></div>`);
      } else if (node.type === 'icon') {
        pieces.push(`  <div style="${pos}color:${toCssColor(evalTpl(node.color||'#2563EB'))};" data-icon="${esc(node.icon||'sun')}" data-sw="${node.sw||2}"${touchAttr}></div>`);
      } else if (node.type === 'image') {
        // Wave 2A: preserve hue/cm/glowR/glowC + mask/tint/filters/position/blend
        const imgAttrs =
          (node.mask ? ` data-mask="${esc(String(node.mask))}"` : '')
          + (node.tint ? ` data-tint="${esc(toCssColor(evalTpl(node.tint)))}"` : '')
          + (node.hue != null ? ` data-hue="${esc(String(node.hue))}"` : '')
          + (Array.isArray(node.cm) && node.cm.length === 20 ? ` data-color-matrix="${esc(node.cm.join(','))}"` : '')
          + (node.glowR != null ? ` data-glow="${esc(String(node.glowR))}"` : '')
          + (node.glowC ? ` data-glow-color="${esc(node.glowC)}"` : '')
          + (node.blend && node.blend !== 'normal' ? ` data-blend="${esc(String(node.blend))}"` : '');
        const filters = [];
        if (node.blur != null && Number(node.blur) > 0) filters.push(`blur(${node.blur}px)`);
        if (node.gray) filters.push('grayscale(1)');
        if (node.sepia) filters.push('sepia(1)');
        if (node.invert) filters.push('invert(1)');
        if (node.sat != null && Number(node.sat) !== 100) filters.push(`saturate(${node.sat}%)`);
        if (node.bright != null && Number(node.bright) !== 0) filters.push(`brightness(${100 + Number(node.bright)}%)`);
        if (node.contrast != null && Number(node.contrast) !== 100) filters.push(`contrast(${node.contrast}%)`);
        if (node.hue != null && Number(node.hue) !== 0) filters.push(`hue-rotate(${node.hue}deg)`);
        const imgFilter = filters.length ? `filter:${filters.join(' ')};` : '';
        const objPos = (node.posX != null || node.posY != null)
          ? `object-position:${Number((Number(node.posX ?? 0.5) * 100).toFixed(3))}% ${Number((Number(node.posY ?? 0.5) * 100).toFixed(3))}%;`
          : '';
        const imgRad = Array.isArray(node.radii) && node.radii.length === 4
          ? `${r1(node.radii[0])}px ${r1(node.radii[1])}px ${r1(node.radii[2])}px ${r1(node.radii[3])}px`
          : `${node.radius ?? 12}px`;
        pieces.push(`  <img data-src="${esc(node.source||'$mi(cover)$')}" style="${pos}border-radius:${imgRad};object-fit:${node.scale||'cover'};${objPos}${imgFilter}"${imgAttrs}${touchAttr}>`);
      } else if (node.type === 'shader') {
        const cAttr = Array.isArray(node.colors) && node.colors.length ? ` data-shader-colors="${esc(node.colors.join(','))}"` : '';
        const sAttr = node.speed && node.speed !== '1' ? ` data-shader-speed="${esc(String(node.speed))}"` : '';
        const iAttr = node.intensity && node.intensity !== '1' ? ` data-shader-intensity="${esc(String(node.intensity))}"` : '';
        const scAttr = node.scale && node.scale !== '1' ? ` data-shader-scale="${esc(String(node.scale))}"` : '';
        const radCss = node.radius ? `border-radius:${node.radius}px;` : '';
        pieces.push(`  <div style="${pos}${radCss}" data-shader="${esc(node.shader||'aurora')}"${cAttr}${sAttr}${iAttr}${scAttr}${touchAttr}></div>`);
      } else if (node.type === 'particles') {
        const pAttrs =
          (node.count != null && node.count !== 48 ? ` data-count="${esc(String(node.count))}"` : '')
          + (node.speed && node.speed !== '1' ? ` data-speed="${esc(String(node.speed))}"` : '')
          + (node.gx ? ` data-gx="${esc(String(node.gx))}"` : '')
          + (node.gy ? ` data-gy="${esc(String(node.gy))}"` : '')
          + (node.spread != null && node.spread !== 360 ? ` data-spread="${esc(String(node.spread))}"` : '')
          + (node.sizeMin != null && node.sizeMin !== 2 ? ` data-size-min="${esc(String(node.sizeMin))}"` : '')
          + (node.sizeMax != null && node.sizeMax !== 6 ? ` data-size-max="${esc(String(node.sizeMax))}"` : '')
          + (node.shape && node.shape !== 'circle' ? ` data-shape="${esc(String(node.shape))}"` : '')
          + (Array.isArray(node.colors) && node.colors.length ? ` data-colors="${esc(node.colors.join(','))}"` : '')
          + (node.turb != null && node.turb !== 0.4 ? ` data-turbulence="${esc(String(node.turb))}"` : '')
          + (node.gyro === false ? ` data-gyro="false"` : '')
          + (node.touchReact && node.touchReact !== 'repel' ? ` data-touch-react="${esc(String(node.touchReact))}"` : '')
          + (node.audio ? ` data-audio-react="true"` : '')
          + (node.bounce ? ` data-bounce="true"` : '')
          + (node.fade === false ? ` data-fade="false"` : '')
          + (node.seed != null && node.seed !== 1337 ? ` data-seed="${esc(String(node.seed))}"` : '')
          + (node.blend && node.blend !== 'normal' ? ` data-blend="${esc(String(node.blend))}"` : '');
        const radCss = node.radius ? `border-radius:${node.radius}px;` : '';
        pieces.push(`  <div style="${pos}${radCss}" data-particles="${esc(node.emitter||'snow')}"${pAttrs}${touchAttr}></div>`);
      } else if (node.type === 'heatmap') {
        const hmAttrs = ` data-heatmap="${esc(node.source || 'habit')}"`
          + ` data-cols="${Number(node.cols) || 12}"`
          + ` data-rows="${Number(node.rows) || 7}"`
          + (node.gap != null && Number(node.gap) !== 3 ? ` data-gap="${esc(String(node.gap))}"` : '')
          + (node.radius != null && Number(node.radius) !== 3 ? ` data-radius="${esc(String(node.radius))}"` : '')
          + (node.emptyColor ? ` data-empty="${esc(toCssColor(evalTpl(node.emptyColor)))}"` : '')
          + (node.accentColor ? ` data-accent="${esc(toCssColor(evalTpl(node.accentColor)))}"` : '');
        pieces.push(`  <div style="${pos}"${hmAttrs}${touchAttr}></div>`);
      } else if (node.type === 'qr') {
        const qrAttrs = ` data-qr="${esc(node.value || 'https://vulcanlauncher.dev')}"`
          + (node.fg ? ` data-fg="${esc(toCssColor(evalTpl(node.fg)))}"` : '')
          + (node.bg ? ` data-bg="${esc(toCssColor(evalTpl(node.bg)))}"` : '')
          + (node.quietZone != null && Number(node.quietZone) !== 2 ? ` data-quiet="${esc(String(node.quietZone))}"` : '');
        pieces.push(`  <div style="${pos}"${qrAttrs}${touchAttr}></div>`);
      } else if (node.type === 'visualizer') {
        const vzAttrs = ` data-visualizer="${esc(node.style || 'bars')}"`
          + (node.bars != null && Number(node.bars) !== 18 ? ` data-bars="${esc(String(node.bars))}"` : '')
          + (node.gap != null && Number(node.gap) !== 3 ? ` data-gap="${esc(String(node.gap))}"` : '')
          + (node.radius != null && Number(node.radius) !== 3 ? ` data-radius="${esc(String(node.radius))}"` : '')
          + (node.minH != null && Number(node.minH) !== 0.08 ? ` data-min-h="${esc(String(node.minH))}"` : '');
        const vzBg = cssFill(node.fill);
        pieces.push(`  <div style="${pos}${vzBg ? `background:${vzBg};` : ''}"${vzAttrs}${touchAttr}></div>`);
      } else if (node.type === 'komponent') {
        const kvars = (Array.isArray(node.globals) ? node.globals : []).map(g => {
          if (!g || !g.name) return '';
          const isCol = String(g.type || '').toLowerCase() === 'color';
          const val = g.value != null ? (isCol ? toCssColor(String(g.value)) : String(g.value)) : '';
          const meta = [
            g.type ? `@type:${g.type}` : '',
            Array.isArray(g.options) && g.options.length ? `@options:${g.options.join(',')}` : '',
            g.min != null ? `@min:${g.min}` : '',
            g.max != null ? `@max:${g.max}` : '',
            g.step != null ? `@step:${g.step}` : ''
          ].filter(Boolean).join(' ').replace(/\*\//g, '');
          return `--${String(g.name).replace(/_/g, '-')}: ${val};${meta ? ` /* ${meta} */` : ''}`;
        }).join('');
        pieces.push(`  <div style="${esc(pos + kvars)}" data-komponent="${esc(node.name || 'Komponent')}"${touchAttr}>`);
        (node.children || []).forEach(c => emit(c, b ? b.x : ox, b ? b.y : oy));
        pieces.push('  </div>');
      } else {
        (node.children || []).forEach(c => emit(c, ox, oy));
      }
    }
    emit(wDoc.root);
    if (wDoc.scene && (wDoc.scene.ripple || (wDoc.scene.fps != null && wDoc.scene.fps !== 30) || (wDoc.scene.battery && wDoc.scene.battery !== 'auto'))) {
      const scAttrs = [
        `data-scene="${wDoc.scene.ripple ? 'ripple' : 'none'}"`,
        wDoc.scene.color ? `data-color="${esc(wDoc.scene.color)}"` : '',
        wDoc.scene.durationMs != null && wDoc.scene.durationMs !== 750 ? `data-duration="${esc(String(wDoc.scene.durationMs))}"` : '',
        wDoc.scene.fps != null && wDoc.scene.fps !== 30 ? `data-fps="${esc(String(wDoc.scene.fps))}"` : '',
        wDoc.scene.battery && wDoc.scene.battery !== 'auto' ? `data-battery-mode="${esc(String(wDoc.scene.battery))}"` : '',
      ].filter(Boolean).join(' ');
      pieces.push(`  <div ${scAttrs}></div>`);
    }
    for (const g of Array.isArray(wDoc.globals) ? wDoc.globals : []) {
      if (g.scope === 'scene' || g.persist === false) {
        const stAttrs = [
          `data-state="${esc(g.name)}"`,
          g.type ? `data-type="${esc(g.type)}"` : '',
          g.value != null ? `data-default="${esc(String(g.value))}"` : '',
          g.scope === 'scene' ? `data-scope="scene"` : '',
          g.persist === false ? `data-persist="false"` : '',
        ].filter(Boolean).join(' ');
        pieces.push(`  <div ${stAttrs}></div>`);
      }
    }
    for (const f of Array.isArray(wDoc.flows) ? wDoc.flows : []) {
      const act = [f.do, ...(f.do?.chain || [])].map(formatTouchPart).filter(Boolean).join('; ');
      pieces.push(`  <div data-flow="${esc(f.id)}" data-flow-on="${esc(f.on)}"${f.if ? ` data-flow-if="${esc(f.if)}"` : ''} data-flow-do="${esc(act)}"></div>`);
    }
  } finally {
    doc = prevDoc; renderedBoxes = prevBoxes;
  }

  return {
    css: (fontFaceRules.length ? fontFaceRules.join('\n') + '\n\n' : '') + cssVars,
    html: `<div style="position:relative;width:100%;height:100%;border-radius:${bg.radius??26}px;background:${bgStyle};${borderCss}overflow:hidden;">\n${pieces.join('\n')}\n</div>`
  };
}


function sizeLabel(w, h, kind) {
  if (kind === 'wallpaper') return 'Wallpaper';
  if (w <= 180) return '2×2';
  if (h <= 96) return '4×1';
  if (h >= 600 && kind !== 'widget') return 'Wallpaper';
  return h >= 260 ? '4×4' : '4×2';
}
function execSingleTap(t, defaultPagerSlot = 0) {
  if (!t || !t.type || t.type === 'none') return '';
  // Conditional guard: evaluate `if` expression before executing
  if (t.if) {
    const condVal = evalTpl(t.if.includes('$') ? t.if : '$' + t.if + '$');
    if (!kwgtToBool(condVal)) return '';
  }
  if (t.type === 'pager') {
    const pager = resolveDocPagerTarget(t.arg, defaultPagerSlot >= 0 ? defaultPagerSlot : 0);
    if (!pager || pager.pageCount <= 1) return '';
    const st = simPagerPages[pager.slot] || { page: 0, prevPage: 0, animStart: 0, epoch: 0 };
    const now = Date.now();
    const curPage = pager.interval > 0
      ? ((st.page || 0) + Math.floor(Math.max(0, now - (st.epoch || 0)) / pager.interval)) % pager.pageCount
      : ((st.page || 0) % pager.pageCount + pager.pageCount) % pager.pageCount;
    const nextPage = computeNextPagerPage(curPage, pager.pageCount, t.target);
    simPagerPages[pager.slot] = { page: nextPage, prevPage: curPage, animStart: nextPage === curPage ? 0 : now, epoch: now };
    kickPagerAnimLoop();
    return `${pager.name || 'Pager'} → Page ${nextPage + 1}/${pager.pageCount}`;
  }
  if (t.type === 'toggle_global') {
    const g = (doc.globals || []).find(x => x.name === t.target);
    if (g) { g.value = (g.value === 'true' || g.value === '1') ? 'false' : 'true'; return (g.label || g.name) + ' → ' + (g.value === 'true' ? 'ON' : 'OFF'); }
  } else if (t.type === 'cycle_global') {
    const g = (doc.globals || []).find(x => x.name === t.target);
    if (g && Array.isArray(g.options) && g.options.length) {
      g.value = g.options[(g.options.indexOf(g.value) + 1) % g.options.length];
      return (g.label || g.name) + ' → ' + g.value;
    }
  } else if (t.type === 'set_global') {
    const g = (doc.globals || []).find(x => x.name === t.target);
    if (g) { g.value = evalTpl(t.arg || ''); return (g.label || g.name) + ' → ' + g.value; }
  } else if (t.type === 'math_global') {
    const g = (doc.globals || []).find(x => x.name === t.target);
    if (g) { g.value = String(applyMathExpression(g.value, evalTpl(t.arg || ''))); return (g.label || g.name) + ' → ' + g.value; }
  } else if (t.type === 'set_scene_var') {
    if (!sim.sceneVars) sim.sceneVars = {};
    sim.sceneVars[t.target] = evalTpl(t.arg || '');
    return t.target + ' → ' + sim.sceneVars[t.target];
  } else if (t.type === 'toggle_scene_var') {
    if (!sim.sceneVars) sim.sceneVars = {};
    const cur = sim.sceneVars[t.target];
    sim.sceneVars[t.target] = (cur === 'true' || cur === '1') ? 'false' : 'true';
    return t.target + ' → ' + (sim.sceneVars[t.target] === 'true' ? 'ON' : 'OFF');
  } else if (t.type === 'cycle_scene_var') {
    if (!sim.sceneVars) sim.sceneVars = {};
    const rawArg = String(t.arg || '');
    const opts = (rawArg.includes('|') ? rawArg.split('|') : rawArg.split(',')).map(s => s.trim()).filter(Boolean);
    if (opts.length) {
      const cur = sim.sceneVars[t.target];
      const idx = opts.indexOf(cur);
      sim.sceneVars[t.target] = opts[(idx + 1) % opts.length];
      return t.target + ' → ' + sim.sceneVars[t.target];
    }
  } else if (t.type === 'math_scene_var') {
    if (!sim.sceneVars) sim.sceneVars = {};
    const cur = sim.sceneVars[t.target] ?? '0';
    sim.sceneVars[t.target] = String(applyMathExpression(cur, evalTpl(t.arg || '')));
    return t.target + ' → ' + sim.sceneVars[t.target];
  } else if (t.type === 'emit_event') {
    sim.lastEvent = t.target || '';
    sim.lastEventPayload = evalTpl(t.arg || '');
    sim.lastEventMs = Date.now();
    return 'event:' + sim.lastEvent + (sim.lastEventPayload ? ' (' + sim.lastEventPayload + ')' : '');
  } else if (t.type === 'counter_step') {
    const k = (t.target || 'habit').toLowerCase();
    sim.counters[k] = (sim.counters[k] || 0) + (parseInt(t.arg || '1', 10) || 1);
    return k + ' → ' + sim.counters[k];
  } else if (t.type === 'counter_reset') {
    const k = (t.target || 'habit').toLowerCase();
    sim.counters[k] = 0; return k + ' reset → 0';
  } else if (t.type === 'toggle_flashlight') {
    const mode = String(t.target || 'toggle').toLowerCase();
    sim.torch = mode === 'on' || mode === '1' || mode === 'true' ? true : (mode === 'off' || mode === '0' || mode === 'false' ? false : !sim.torch);
    return 'Flashlight → ' + (sim.torch ? 'ON' : 'OFF');
  } else if (t.type === 'launch_intent') {
    return 'Intent: ' + (t.target || '(none)') + (t.data ? ' (' + t.data + ')' : '');
  } else if (t.type === 'timer_toggle') {
    const k = normalizeLiveTimerKey(t.target || 'focus') || 'focus';
    const mins = Math.max(1, Math.min(180, parseInt(t.arg || '25', 10) || 25));
    if (!sim.timerState) sim.timerState = {};
    const cur = sim.timerState[k];
    const now = Date.now();
    if (cur && cur.running && cur.targetMs > now) {
      sim.timerState[k] = { targetMs: 0, remainingMs: cur.targetMs - now, running: false };
      return k + ' paused (' + formatSimTimer(k) + ')';
    } else if (cur && !cur.running && cur.remainingMs > 0) {
      sim.timerState[k] = { targetMs: now + cur.remainingMs, remainingMs: cur.remainingMs, running: true };
      return k + ' resumed';
    } else {
      const dur = mins * 60000;
      sim.timerState[k] = { targetMs: now + dur, remainingMs: dur, running: true };
      return k + ' started (' + mins + 'm)';
    }
  } else if (t.type === 'timer_reset') {
    const k = normalizeLiveTimerKey(t.target || 'focus') || 'focus';
    if (sim.timerState) delete sim.timerState[k];
    return k + ' reset';
  } else if (t.type === 'api_call') {
    return '⚡ API: ' + (t.target || 'webhook');
  } else if (t.type === 'refresh') {
    return 'Refreshed';
  }
  return 'Android: ' + t.type + (t.target ? ' (' + t.target + ')' : '');
}

function renderNativeCanvas(target) {
  const isCustomTarget = !!(target && target.getContext);
  const canvas = isCustomTarget ? target : (typeof document !== 'undefined' ? document.getElementById('nativeCanvas') : null);
  if (!canvas || typeof canvas.getContext !== 'function') return;
  runDocFlows();
  const W = doc.w || widgetW || 336, H = doc.h || widgetH || 168;
  if (!isCustomTarget && canvas && canvas.parentElement) {
    const box = canvas.parentElement.getBoundingClientRect();
    if (box.width > 40 && box.height > 40) {
      zoom = Math.max(0.25, Math.min(1.35, (box.width - 32) / W, (box.height - 32) / H));
    }
  }
  const dpr = (typeof window !== 'undefined' && window.devicePixelRatio) || 1;
  canvas.width = Math.round(W * zoom * dpr); canvas.height = Math.round(H * zoom * dpr);
  canvas.style.width = (W * zoom) + 'px'; canvas.style.height = (H * zoom) + 'px';
  const ctx = canvas.getContext('2d');
  ctx.setTransform(zoom * dpr, 0, 0, zoom * dpr, 0, 0);
  ctx.clearRect(0, 0, W, H);
  renderedBoxes = [];
  renderedScrollBoxes = [];
  renderPagerSlotSeq = 0;
  activeRenderPagerSlot = -1;
  lastRenderStats = { nodes: 0, blurs: 0, pathOps: 0, shaders: 0 };

  const bg = doc.bg || { fill: { mode: 'solid', color: '#FFFFFF' }, radius: 26, stroke: { w: 1, color: '#DCE2EC' }, pad: 0 };
  const rad = bg.radius ?? 26;
  canvas.style.borderRadius = (rad * zoom) + 'px';
  ctx.save();
  roundRectPath(ctx, 0, 0, W, H, rad);
  const fs = makeFillStyle(ctx, bg.fill, 0, 0, W, H);
  if (fs) { ctx.fillStyle = fs; ctx.fill(); }
  if (bg.fill?.texture) drawWebTexture(ctx, bg.fill);
  ctx.clip();
  const pad = bg.pad ?? 0;
  drawLayer(ctx, doc.root, pad, pad, Math.max(10, W - pad*2), Math.max(10, H - pad*2), null);
  ctx.restore();
  if (bg.stroke && bg.stroke.w > 0) {
    roundRectPath(ctx, 0.5, 0.5, W - 1, H - 1, rad);
    ctx.strokeStyle = toCssColor(evalTpl(bg.stroke.color || '#DCE2EC'), '#DCE2EC'); ctx.lineWidth = bg.stroke.w; ctx.stroke();
  }
}

function renderCanvas() { renderNativeCanvas(); }

const SPEC_SECTIONS = [
  { group: 'vwgt-2 Beyond-KWGT Superpowers (Zero WebView)', items: [
    ['Dynamic Repeat List (Static or Scrollable)', '<div data-each="api.hn.items" data-limit="12" data-scroll="true" data-as="item" data-gap="6"><div style="width:300px;height:30px;">{{ item.title }} · {{ item.points | compact }}</div></div>', 'Native RepeatLayer (≤24 items). Add data-scroll="true" or CSS overflow:scroll for API 31+ ListView scrolling + per-row taps (static fallback on API <31)'],
    ['Animated Pager (Auto or Tap-Driven ViewFlipper)', '<div data-pager="manual" data-transition="flip" data-touch="pager:next" style="width:300px;height:80px;"><div>Face 1</div><div>Face 2</div></div>', 'Auto-cycling (1500–60000 ms) or manual tap-only (data-pager="manual" / data-interval="0") ViewFlipper on API 31+ with data-transition="fade|slide|flip" (≤8 pages; bitmap redraw fallback on API <31)'],
    ['Launcher-Ticked Live Analog Clock', '<div style="width:120px;height:120px;color:#14171D;" data-clock="braun" data-live="true" data-show-sec="true" data-tz="Asia/Tokyo"></div>', 'API 31+ RemoteViews AnalogClock hands with zero wakeups & live second hand (static bitmap fallback on API <31)'],
    ['Launcher-Ticked Live Digital Timer', '<div data-timer="focus" data-timer-format="Focus %s" data-touch="timer_toggle:focus:25">$st(timer, focus)$</div>', 'API 31+ RemoteViews Chronometer driven by timer_toggle/timer_reset with zero wakeups (color/size/align/letter-spacing/format only; system sans-serif)'],
    ['Native 7×12 Heatmap', '<div style="width:200px;height:84px;" data-heatmap="habit" data-cols="12" data-rows="7" data-empty="#E4ECE7" data-accent="#15803D"></div>', 'GitHub-style contribution grid from counters or API arrays'],
    ['Native Scannable QR Code', '<div style="width:94px;height:94px;" data-qr="https://vulcanlauncher.dev" data-fg="#14171D" data-bg="#FFFFFF" data-quiet="2"></div>', 'Zero-dependency ISO QR code (Wi-Fi, links, vCard, dynamic formulas)'],
    ['Intra-Widget Glass Blur', '<div data-blur-behind="12" style="background:rgba(255,255,255,0.68);border-radius:16px;">...</div>', 'Blurs layers drawn behind this surface inside the widget (≤4 blurs, ≤24dp)'],
    ['Gradient Text (background-clip: text)', '<div style="background:linear-gradient(to right,#2563EB,#EA580C);-webkit-background-clip:text;background-clip:text;color:transparent;font-size:32px;font-weight:800;">$df("HH:mm")$</div>', 'Compiles to TextLayer.textFill native Skia shader'],
    ['Procedural Surface Texture', '<div data-texture="grain" data-texture-alpha="0.07" style="background:#F8FAFC;border-radius:20px;">...</div>', 'grain | dots | grid | hatch tiled BitmapShader'],
    ['Multi-Color Inline SVG & clip-path', '<svg width="24" height="24" viewBox="0 0 24 24"><circle cx="12" cy="12" r="10" fill="#2563EB"/><path d="M12 6 L16 18 H8 Z" fill="#FDE047"/></svg>', 'Every SVG child & CSS clip-path: polygon()/circle()/ellipse() compiles to native PathLayer'],
    ['Mustache Expressions + Pipes', '{{ api.github.stargazers_count | compact }} · {{ item.title | upper }}', 'Readable {{ expr | compact|upper|lower|round }} alongside $...$'],
    ['Responsive Size Classes', ' data-when="wide,large"', 'Show/hide by widget size: compact | wide | tall | large (supports !compact negation)'],
    ['Per-Side Borders & Inset Shadows', ' style="border-left:3px solid #2563EB;box-shadow:0 6px 18px rgba(0,0,0,0.08), inset 0 1px 0 rgba(255,255,255,0.9);"', 'Compiles to sideBorders + multi/inset shadows + <hr> dividers']
  ]},
  { group: 'Universal Attributes & Enforced Budgets', items: [
    ['Enforced Android Budgets', '/* Nodes ≤250 · Depth ≤12 · SVG ops ≤256/path (2000 total) · Blurs ≤4 (≤24dp) · Repeat ≤24 · JSON ≤128KB · Fonts ≤4 (≤1MB/font, ≤2MB total) */', 'Guaranteed <16ms Skia render & <1MB memory on Android'],
    ['Dynamic Visibility', ' data-vis="$if(gv(focus_mode), 1, 0)$"', 'Show/hide layer with formula'],
    ['Dynamic Color / Fill', ' data-color="$if(bi(level)<20, \'#DC2626\', gv(accent))$" data-bg="$gv(accent)$"', 'Formula text/icon/stroke/fill colors + CSS Color 4 (oklch, hsl, color-mix)'],
    ['Dynamic Rotation / Opacity', ' data-rot="$df(s) * 6$" data-opacity="85"', 'Formula rotation deg & opacity 0..100'],
    ['Blend & Clip Masks', ' data-blend="soft_light" data-clip="clip_next"', 'blend: multiply|screen|overlay|darken|lighten|soft_light|color_dodge|dst_in|dst_out · clip: clip_next|clip_all|clear'],
    ['Nested Komponent', '<div data-komponent="Badge" style="--k-accent:#2563EB;">...</div>', 'Scoped reusable KomponentLayer'],
    ['Typed Quick Global', '<div data-global="city" data-type="tz" data-label="City" data-value="TYO" data-options="BLR,NYC,LON,TYO"></div>', 'types: color|switch|text|number|list|tz (with data-min/max/step)']
  ]},
  { group: 'Text, Custom Fonts, BBCode & Curved Arc Text', items: [
    ['Embedded Custom Font (@font-face)', '@font-face { font-family: "Display"; src: url("data:font/ttf;base64,..."); }', 'Embed .ttf/.otf (static or variable wght axis) via data: URL or "+ Font" / drag-drop (≤4 fonts, ≤1 MB/font)'],
    ['Inline BBCode Rich Text', '<div><b>Bold</b> <i>Italic</i> <u>Line</u> <span style="color:#2563EB;">Accent</span></div>', 'Auto-compiles to [b][i][u][s][sup][sub][c=...]'],
    ['Curved Arc Text', '<div style="font-size:12px;color:#2563EB;" data-arc="90" data-arc-start="-90">ALLOY STUDIO</div>', 'Renders text along circular arc (arcR dp, arcStart deg)'],
    ['Auto-Fit & Text Stroke', '<div data-fit="true" data-max-lines="2" data-stroke-w="1.5" data-stroke-color="#FFFFFF">Headline</div>', 'Shrinks to fit box + crisp text outline']
  ]},
  { group: 'All 13 Native Shapes (data-shape)', items: [
    ['Star / Polygon', '<div style="width:28px;height:28px;background:#F59E0B;" data-shape="star" data-sides="5"></div>', 'rect|round_rect|circle|oval|capsule|squircle|rhombus|triangle|polygon|star|arc|pie|line'],
    ['Formula Arc / Pie', '<div style="width:64px;height:64px;background:#2563EB;" data-shape="pie" data-start="-90" data-sweep="$bi(level)*3.6$"></div>', 'Formula-driven startAngle & sweepAngle'],
    ['N-Stop Gradients & Dashed Strokes', '<div style="border:2px dashed #2563EB;background:linear-gradient(to right,#2563EB 0%,#7C3AED 50%,#EA580C 100%);" data-dash="6" data-gap="4"></div>', 'N-stop linear/radial/conic gradients + direction keywords + 4-corner radii']
  ]},
  { group: 'All 6 Progress Kinds (data-progress)', items: [
    ['Ring / Arc / Segmented Ring', '<div style="width:72px;height:72px;color:var(--accent);background:#E2E7F0;" data-progress="$bi(level)$" data-progress-kind="seg_ring" data-segments="12" data-thickness="6"></div>', 'ring | arc (data-start/sweep) | seg_ring | linear | seg_bar | dots'],
    ['7-Day Habit Dots', '<div style="width:100%;height:16px;color:#15803D;background:#E2E7F0;" data-progress="$st(counter,habit)$" data-progress-kind="dots" data-max="7" data-segments="7" data-dot-series="habit" data-dot-labels="M,T,W,T,F,S,S"></div>', 'Native habit streak dot bar']
  ]},
  { group: 'Clocks, Charts, Calendar, Icons & Images', items: [
    ['Analog Clock (4 styles)', '<div style="width:120px;height:120px;color:#14171D;" data-clock="braun" data-tz="Asia/Tokyo" data-brand="TOKYO" data-show-sec="true"></div>', 'braun | swiss | minimal | dots + data-tz, data-dial, data-hand, data-accent'],
    ['Live Chart (built-in OR any API array!)', '<div style="width:140px;height:52px;color:#2563EB;" data-chart="weather.hourly_temp" data-chart-kind="area"></div>', 'area|line|bars|step · weather.* | battery.history | ram.history | api.<id>.<path>'],
    ['Native Monthly Calendar', '<div style="width:100%;height:180px;color:#14171D;" data-calendar="true" data-monday="true" data-accent="var(--accent)"></div>', 'data-monday, data-header, data-header-fmt, data-weekend, data-today-text'],
    ['49 Built-in Icons', '<div style="width:24px;height:24px;color:var(--accent);" data-icon="sun" data-sw="2"></div>', 'sun,moon,cloud,rain,storm,bolt,battery,clock,music,bell,wifi,cpu,globe,star,heart,sparkle,home,lock'],
    ['Image + 7 FX', '<img data-src="$mi(cover)$" style="width:60px;height:60px;border-radius:14px;object-fit:cover;filter:saturate(120%);" data-mask="squircle">', 'mask: none|round_rect|circle|squircle · blur/grayscale/sepia/invert/saturate/brightness/contrast + data-tint']
  ]},
  { group: 'All 20 Touch Actions + Haptics & Chaining (data-touch)', items: [
    ['Chained Multi-Action Tap', ' data-touch="toggle_global:focus_mode; api_call:home_assistant; refresh"', 'Separate up to 5 sequential actions with ;'],
    ['Globals & Counters', ' data-touch="cycle_global:city"', 'toggle_global:k · cycle_global:k · set_global:k:v · counter_step:k:1 · counter_reset:k · timer_toggle:k · timer_reset:k'],
    ['Flashlight Toggle + State', ' data-touch="toggle_flashlight|haptic"', 'Toggles camera torch (optional :on/:off); read live state via $si(torch)$ or $si(flashlight)$'],
    ['Generic Intent (Dial / Navigate / Settings)', ' data-touch="launch_intent:android.intent.action.DIAL|data=tel:5550199|haptic"', 'Action + optional |data=, |pkg=, |cls=, |extra.<key>= (activities only; refuses dangerous actions & private components)'],
    ['Haptic Feedback on Tap', ' data-haptic="true"', 'Optional per-action tap click via |haptic modifier in data-touch or data-haptic="true"'],
    ['Pager Flip / Slide / Jump', ' data-touch="pager:next|haptic"', 'Moves a data-pager face: pager:next · pager:prev · pager:<0-based-index> (optional :slot or :name, e.g. pager:next:1) with launcher-animated ViewFlipper partial update on API 31+'],
    ['System, Media, APIs & Apps', ' data-touch="api_call:home_assistant"', 'open_clock · open_calendar · refresh · media:toggle|next|prev · volume_step:+1|-1 · api_call:id · open_url:https://... · launch_app:pkg · copy:txt · broadcast:act:arg']
  ]},
  { group: 'Live Formula Namespaces', items: [
    ['Time, Astro & World TZ', '$df("EEE, MMM d")$ · ↑$ai(sunrise)$ · $tz(NYC, time)$', 'df(fmt,off) · dp(day|year|greeting) · ai(sunrise|sunset|mphase|millum) · tz(city,time|date)'],
    ['Weather & AQI', '$wi(temp)$° $wi(cond)$ · $wf(0,max)$°/$wf(0,min)$° · AQI $aq(aqi)$', 'wi(temp|cond|feels|hum|wind|uv) · wf(day,max|min|rain|cond) · aq(aqi|label) · li(city)'],
    ['Device, Media, Cal, Notifs & Tasker', '$bi(level)$% · $rm(mpct)$% · $mi(title)$ ($mi(percent)$%) · $ci(title,0)$ · $ni(count)$', 'bi(level|charging|temp|eta|cycles|health) · rm() · si(accent|vol|model|torch|lux|pressure|altitude) · nc(ssid|cell|wsig|wlevel|wrssi|csig) · ts(mobile_today|mobile_month|wifi_today|wifi_month) · mi() · ci() · ni() · br(tasker,k)'],
    ['Data Usage, Signal & Ambient Sensors', '$ts(mobile_today)$ / $ts(wifi_today)$ · $nc(wlevel)$/4 ($nc(wrssi)$ dBm) · $si(lux)$ lx · $si(pressure)$ hPa', 'ts(mt|mm|wt|wm|tt|tm|*_bytes|source) · nc(csig|clevel|wlevel|wrssi|wsig) · si(lux|pressure|altitude) · bi(eta|cycles|health)'],
    ['3rd-Party APIs, Math, Text, Color & Loops', '{{ api.github.stargazers_count | compact }} · $ce(gv(accent),lum,25)$', 'api(id,path) · api_len(id,path) · api_age(id) · wg(url,path) · rss(url,i,field) · if() · fl() · tc() · mu() · ce() · gv() · sv() · lerp() · map() · smoothstep() · unit() · fmt() · dur()']
  ]},
  { group: 'Shaders, Particles, Charts & Progress', items: [
    ['12 Built-in GPU Shaders', '<div data-shader="aurora|liquid-metal|mesh-gradient|glass|grain|ripple|starfield|nebula|plasma|dynamic-sky|rain-glass|chromatic" data-fps="30" data-battery-mode="auto|eco|full"></div>', '12 built-in AGSL/WebGL shaders + data-fps (10–60) & data-battery-mode (auto|eco|full); static gradient fallback on widgets/API <33'],
    ['Native Particle Engine', '<ParticleLayer emitter="snow|rain|stars|embers|bubbles|confetti|fireflies|flow_field|custom" shape="circle|line|star|square|ring" count={48} touchReact="attract|repel|burst" gyro audio bounce fade />', 'data-particles + data-count/shape/touch-react/gyro/audio-react/bounce/fade · 9 emitters · 5 shapes · caps: ≤2 layers, ≤120 particles (40 eco)'],
    ['9 Chart Kinds + Markers/Grid/Threshold', '<div data-chart="weather.hourly_temp" data-chart-kind="area|line|bars|step|pie|donut|radar|stacked_bars|sparkline" data-markers="true" data-grid="true" data-threshold="25" data-show-labels="true" data-donut-ratio="0.6"></div>', 'area · line · bars · step · pie · donut · radar · stacked_bars · sparkline + data-chart-colors/labels/min/max/markers/grid/threshold'],
    ['Activity Rings & Gauge Progress', '<ActivityRing values={["$hc(pct)$","$bi(level)$"]} colors={["#F43F5E","#10B981"]} /> · <BatteryGauge ticks />', 'activity_rings (up to 5 concentric rings via data-values/max-values/colors/ring-gap) · gauge (ticks + needle via data-ticks/needle-color)']
  ]},
  { group: 'Universal State, Events & Flows', items: [
    ['Scene & Widget State', '<State scope="widget|scene" name="focus" default="false" type="switch" persist={true} /> · $sv(focus)$ · {{ scene.focus }}', 'Persistent cross-widget/wallpaper scene state via $sv(name, fallback)$ & {{ scene.* }} · set/toggle/cycle/math_scene_var & math_global actions'],
    ['Named Events & Wallpaper Flows', 'on="event:warp_boost" · data-touch="if:bi(level)>20?emit_event:warp_boost:fast" · $sc(event|event_payload|event_age)$', 'Named cross-surface events · conditional action guards (if:<expr>?<action>) · Flows run on both widgets and Live Wallpapers'],
    ['Math, Units & API Aggregations', '$lerp(a,b,t)$ · $map(v,0,100,0,1)$ · $unit(24,c,f)$ · $api_sum("gh","items","stars")$', 'lerp · map · smoothstep · unit(val,from,to) · fmt(n,dec,grp) · compact · dur(sec,style) · api_sum/avg/min/max/join/find/count_where']
  ]},
  { group: 'Advanced Graphics & Typography', items: [
    ['Gradient Borders, Multi-Fills & Glow', 'data-border-gradient="linear-gradient(90deg,#38BDF8,#818CF8)" data-glow="12" data-glow-color="#38BDF8"', 'Gradient borders · up to 6 stacked CSS gradient fills · outer glow (≤32 dp) · star data-inner-ratio · superellipse data-exp'],
    ['16 Blend Modes, 9 Textures & Boolean Paths', 'data-blend="add|xor|src_in|src_atop|difference|exclusion|..." data-texture="waves|crosshatch|checker|scanlines|noise-color" data-boolean-op="difference"', '16 blend modes · 9 textures · PathLayer boolean ops (union/difference/intersect/xor, ≤8 paths) · formula path trim (data-trim-start/end)'],
    ['Hue/ColorMatrix & 3D Transform-Origin', 'style="filter:hue-rotate(90deg);transform:perspective(600px) rotateX(12deg);transform-origin:25% 75%;"', 'hue-rotate + 20-float data-color-matrix · transform-origin · static 3D rotateX/rotateY/perspective'],
    ['Variable Axes, Multi-Shadow, Image & Path Text', 'data-font-axes="\'wdth\' 115, \'wght\' 650" data-text-image="$mi(cover)$" data-text-path="M 0 20 Q 100 0 200 20"', 'Up to 8 variable font axes · word-spacing · up to 6 text shadows · image-filled text · text along SVG path · auto-fit min/max · BBCode [bg] & [icon]']
  ]},
  { group: 'Responsive Layout & Physics Motion', items: [
    ['Numeric Container Queries & Constraints', 'data-when="w>=260&h>=120" data-min-w="64" data-max-w="240" data-aspect="1.5"', 'Numeric width/height/aspect queries (w>=, h<, aspect>=, &, ,) + legacy compact/wide/tall/large · runtime min/max/aspectRatio'],
    ['Wrap/Grid/AutoFit Stacks & Repeat Filter/Sort', 'data-wrap="true" data-cols="3" data-auto-fit="90" · data-each="..." data-filter="item.points>100" data-sort-by="points" data-sort-dir="desc" data-empty="None"', 'Native flex-wrap, N-column & auto-fit grids · RepeatLayer filter, sortBy/sortDir, multi-column cols, and empty fallback'],
    ['Cubic-Bézier, Spring Physics & Triggers', 'data-anim="loop:rotate:360:dur=4000:ease=spring(180,18):rep=3:alt=1; audio:bass:scale_in:25; time:second:rotate:360; event:done:fade_in:dur=500"', 'ease=cubic(x1,y1,x2,y2) · ease=spring(stiff,damp) · audio/time/event triggers · rep/alt · keyframe c=#hex & trim=0..1']
  ]},
  { group: 'Design Tokens, Components & Solar Telemetry', items: [
    ['Design Tokens', '<Tokens colors={{ accent: "#B8501A", surface: "#FCF9F2" }} dark={{ surface: "#14171D" }} dynamic="material-you|wallpaper" /> · tok("accent")', '<Tokens> emits :root CSS tokens + dark-mode formula overrides + Material You/wallpaper dynamic palette sync'],
    ['26 Built-in Composable JSX Components', '<DigitalClock> <AnalogClock> <FlipClock> <WorldClock> <WeatherForecast> <Agenda> <MediaPlayer> <BatteryGauge> <ActivityRing> <GlassPanel> ...', 'AnalogClock · DigitalClock · FlipClock · WorldClock · WeatherIcon · WeatherForecast · Calendar · Agenda · MediaPlayer · AlbumArtwork · AudioVisualizer · BatteryGauge · ActivityRing · Countdown · Stopwatch · ProgressBar · CircularProgress · Chart · Heatmap · Pager · Carousel · DynamicList · GlassPanel · ParticleLayer · ShaderLayer · SceneController'],
    ['NOAA Solar & Extended Telemetry', '$ai(sol_alt|sol_az|sol_noon|golden_am|golden_pm|day_pct|next_full|next_new)$ · $si(dnd|dnd_mode|audio_out|dpi|refresh)$ · $rm(cores)$', 'Solar altitude/azimuth/golden hour/daylight % · DND active/mode · CPU cores · audio output · display metrics · battery discharge ETA']
  ]}
];

function getAlloyAiSpecText() {
  return `ENFORCED ANDROID BUDGETS (validated live by compiler + Android renderer):
- Max 250 rendered nodes (post-repeat), max depth 12, max 256 SVG ops/path (2000 total), max 4 intra-widget blur layers (≤24dp), max 2 live GPU shader layers (10–60 fps, built-in names only), max 2 particle layers (≤120 particles, 40 in eco), max 24 repeat items, max 64 scene vars, max JSON 128 KB (hard cap 256 KB, excluding embedded fonts), max 4 embedded .ttf/.otf fonts (≤1 MB/font, ≤2 MB total; remote font URLs are never fetched by Android).
- Forbidden/ignored: <script>, <iframe>, <input>/<select>, overflow:scroll on non-list containers (allowed on data-each lists!), OS-wallpaper backdrop-filter (use data-blur-behind="12" for intra-widget glass instead).

UNIVERSAL HTML + CSS SUPPORTED:
- Single root <div style="width:100%;height:100%;..."> with Flexbox/Grid, flex-wrap, min/max/aspect-ratio, per-corner border-radius, CSS Color 4 (hex/rgb/hsl/oklch/color-mix), N-stop linear/radial/conic gradients, stacked multi-layer fills (≤6), gradient borders (data-border-gradient / border-image), per-side borders + <hr>, multiple & inset box-shadows, outer glow (data-glow ≤32dp, data-glow-color), opacity, transform-origin + 2D/3D rotate/scale/perspective, mix-blend-mode (16 modes), overflow:hidden clipping, ::before/::after, gradient & image-filled text (background-clip:text / data-text-image), variable font axes (font-variation-settings / data-font-axes), multi text-shadow (≤6), word-spacing, text-on-path (data-text-path / data-arc), clip-path, multi-color multi-path inline <svg> + boolean ops (data-boolean-op="union|difference|intersect|xor") & formula path trim (data-trim-start/end).
- CSS vars in :root (--accent: #2563EB; /* @type:color */), <div data-global="...">, or <State name="..." scope="widget|scene" default="..." /> auto-become Android Quick Globals / persistent Scene Variables.

BEYOND-KWGT VWGT-2 PRIMITIVES:
- Dynamic Repeat List: <div data-each="api.hn.items" data-filter="item.points>100" data-sort-by="points" data-sort-dir="desc" data-cols="2" data-limit="12" data-scroll="true" data-empty="No items" data-as="item" data-gap="6">...</div> (supports api.<id>.<path>, calendar.events, weather.daily, weather.hourly, rss.<url>; scrollable ListView on API 31+).
- Animated Pager (Auto or Tap-Driven): <div data-pager="manual" data-transition="flip" data-touch="pager:next"><div>Face 1</div><div>Face 2</div></div> (≤8 pages; 1500–60000 ms auto or 0/manual; fade|slide|flip; zero wakeups via API 31+ ViewFlipper).
- Live Clocks & Timers (zero wakeups on API 31+): data-live="true" on data-clock (data-show-sec, data-tz, data-hands="round|square|taper"), or data-timer="focus" paired with timer_toggle / timer_reset.
- Native Heatmap & QR: data-heatmap="habit|api.<id>.<path>" (cols/rows/gap/radius/empty/accent) and data-qr="https://..." (fg/bg/quiet).
- Intra-Widget Glass & 9 Textures: data-blur-behind="12" (≤24dp, ≤4 layers), data-texture="grain|dots|grid|hatch|waves|crosshatch|checker|scanlines|noise-color" data-texture-alpha="0.06".
- Shared Wallpaper ↔ Widget Scene: <div data-scene="ripple" data-color="$gv(accent)$" data-duration="750" data-fps="30" data-battery-mode="auto|eco|full"></div> (or <SceneController>); reacts to widget taps, persistent scene vars ($sv), and named events (emit_event).
- 12 Built-in Live GPU Shaders (API 33+ AGSL on Wallpaper & StandBy, static gradient fallback on widgets/API <33, ≤2 layers): data-shader="aurora|liquid-metal|mesh-gradient|glass|grain|ripple|starfield|nebula|plasma|dynamic-sky|rain-glass|chromatic" + data-shader-colors/speed/intensity/scale.
- Native Particle Engine (≤2 layers, 4–120 particles, 40 in eco; static snapshot on widgets): <div data-particles="rain|snow|stars|embers|bubbles|confetti|fireflies|flow_field|custom" data-count="48" data-shape="circle|line|star|square|ring" data-colors="#FFF,#BAE6FD" data-gyro="true" data-touch-react="none|attract|repel|burst" data-audio-react="false" data-bounce="false" data-fade="true"></div> or <ParticleLayer ... />.
- Responsive Visibility & Layout: data-when="compact|wide|tall|large|w>=260&h>=120|aspect>1.5" (supports !, &, ,), data-min-w/max-w/min-h/max-h/aspect, StackGroup data-wrap/cross-gap/cols/auto-fit.
- 16 Blend Modes & Masks: data-blend="normal|multiply|screen|overlay|darken|lighten|soft_light|color_dodge|dst_in|dst_out|add|xor|src_in|src_atop|difference|exclusion", data-clip="clip_next|clip_all|clear".
- Animations (data-anim): triggers bg_scroll|gyro|global:<k>|formula:<e>|loop|loop_return|unlock|audio:<peak|bass|low_mid|high_mid|treble>|time:<second|minute|hour|day>|event:<name>; easing straight|normal|inverted|overshoot|cubic(x1,y1,x2,y2)|spring(stiff,damp); rep=<N>, alt=1; keyframes kf=0(x,y,s,rot,rx,ry,a,c=#hex,trim=0..1)|100(...).

OTHER NATIVE PRIMITIVES & 26 JSX COMPONENTS:
- Rich Text: <b>, <i>, <u>, <s>, <sup>, <sub>, <span style="color:...">, BBCode [bg=#...] and [icon=sun:#F0A030]; data-arc, data-text-path, data-fit, data-min-size, data-max-size, data-max-lines, data-stroke-w/color.
- Shapes: data-shape="rect|round_rect|circle|oval|capsule|squircle|rhombus|triangle|polygon|star|arc|pie|line" + data-sides/inner-ratio/exp/start/sweep/dash/gap.
- Progress: data-progress="$bi(level)$" data-progress-kind="ring|arc|linear|seg_bar|seg_ring|dots|activity_rings|gauge" + data-values/max-values/colors/ring-gap/ticks/needle-color/min/max/start/sweep/thickness/segments/gap/round-cap/fill/end-fill/track/dot-series/dot-labels.
- Charts (9 kinds): data-chart="weather.hourly_temp|battery.history|ram.history|api.<id>.<path>" data-chart-kind="area|line|bars|step|pie|donut|radar|stacked_bars|sparkline" + data-chart-colors/labels/threshold/threshold-color/markers/show-labels/grid/min/max/donut-ratio.
- Design Tokens: <Tokens colors={{ accent: "#B8501A", surface: "#FCF9F2" }} spacing={{ sm: "8px" }} radii={{ card: "24px" }} dark={{ surface: "#14171D" }} dynamic="material-you|wallpaper" /> + tok("accent").
- 26 Composable Built-in JSX Components: AnalogClock, DigitalClock, FlipClock, WorldClock, WeatherIcon, WeatherForecast, Calendar, Agenda, MediaPlayer, AlbumArtwork, AudioVisualizer, BatteryGauge, ActivityRing, Countdown, Stopwatch, ProgressBar, CircularProgress, Chart, Heatmap, Pager, Carousel, DynamicList, GlassPanel, ParticleLayer (Particles), ShaderLayer, SceneController (plus Widget, Global, State, Tokens, Api, Flow, Icon, Qr, Shape, Visualizer, Each, Pager/Page, Progress, Clock, Timer, Shader, Scene).
- Touch Actions (up to 5 ;-chained steps, optional |haptic, optional conditional guard if:<expr>?<action>): toggle_global, cycle_global, set_global, math_global:<k>:<+1|-5|*2>, set_scene_var:<k>:<v>, toggle_scene_var:<k>, cycle_scene_var:<k>:<a|b|c>, math_scene_var:<k>:<expr>, emit_event:<name>[:<payload>], counter_step/reset, timer_toggle/reset, pager:next|prev|<idx>[:slot], media:toggle|next|prev, volume_step, toggle_flashlight, launch_intent, api_call, open_url, open_clock, open_calendar, launch_app, copy, broadcast, refresh.
- Flows (<Flow id="..." on="event:<name>|$formula$" if="..." do="..." />): run on both widgets and Live Wallpapers with tap-free actions.

EXPRESSIONS (both {{ expr | pipe }} AND $...$):
- 19 Chained Mustache Pipes: compact, upper, lower, cap, round, floor, ceil, abs, trim, percent, c2f, f2c, km2mi, mi2km, dur, fixed:N, pad:N, truncate:N, default:fallback (e.g. {{ api.gh.stars | compact | upper }}, {{ scene.mode | default:Idle }}).
- Built-in tokens: $df("HH:mm")$, $dp(day|year|greeting)$, $ai(sunrise|sunset|mphase|millum|sol_alt|sol_az|sol_noon|golden_am|golden_pm|day_pct|next_full|next_new)$, $tz(NYC,time)$, $wi(temp|cond|feels|hum|wind|uv|pressure|wind_dir|wind_cardinal|precip)$, $wf(0,max)$, $wfh(0,temp)$, $aq(aqi)$, $li(city)$, $bi(level|charging|temp|eta|rem_min|rem_str|cycles|health)$, $rm(mpct|cores)$, $si(accent|torch|lux|pressure|altitude|dnd|dnd_mode|audio_out|screen_w|screen_h|dpi|refresh)$, $sc(tap_age|tapped|tap_x|tap_y|tap_has_pos|tap_widget|audio|wall_primary|wall_secondary|wall_tertiary|accent|wp_active|event|event_payload|event_age|var)$, $sv(name,fallback)$, $nc(ssid|cell|wsig|wlevel|wrssi|csig)$, $ts(mobile_today|wifi_today|source)$, $mi(title|artist|pos|len|percent|cover|fft|peak)$, $ci(title,0)$, $ni(count)$, $st(counter,k)$, $api("id","path")$, $api_len/age/sum/avg/min/max/join/find/count_where(...)$, $gv(name)$, $if(cond,a,b)$, $lerp(a,b,t)$, $map(v,inMin,inMax,outMin,outMax)$, $smoothstep(e0,e1,x)$, $unit(val,from,to)$, $fmt(n,dec,grp)$, $compact(n)$, $dur(sec,style)$, $tc(...)$, $mu(...)$, $ce(...)$.`;
}

// presetId: an unchanged built-in widget (see builtinPresetIdFor) is sent as a short `#p=<id>` link the app resolves from its own gallery.
async function buildSendInfo(exportDoc, presetId = null) {
  const usedApis = detectUsedApis(exportDoc);
  const hash = presetId ? `p=${encodeURIComponent(presetId)}` : `w=${await encodeDocPayload(exportDoc)}`;
  const widSuffix = roundTripWidgetId ? `?wid=${encodeURIComponent(roundTripWidgetId)}` : '';
  const basePrefix = getEffectiveLinkPrefix().replace(/#w=$/, '');
  return {
    name: exportDoc.name || 'Widget',
    size: sizeLabel(exportDoc.w || widgetW, exportDoc.h || widgetH, exportDoc.kind || 'widget'),
    link: `${basePrefix}open${widSuffix}#${hash}`,
    deepLink: `alloy://import${widSuffix}#${hash}`,
    note: usedApis.length ? `Uses ${usedApis.length > 1 ? 'the APIs' : 'the API'} ${usedApis.join(', ')}. The URL and method go to the phone; tokens stay in this browser, so add them again in the app.` : '',
  };
}

function buildKomponentFromDoc(targetDoc) {
  const d = targetDoc || doc;
  const W = d.w || widgetW || 336, H = d.h || widgetH || 168;
  const children = [];
  const bg = d.bg;
  if (bg && (bg.fill?.mode !== 'none' || (bg.stroke && bg.stroke.w > 0))) {
    children.push({
      id: 'sh_bg', type: 'shape', name: 'Component Surface', kind: 'round_rect',
      radius: bg.radius ?? 24,
      fill: bg.fill || { mode: 'solid', color: '#FFFFFF' },
      ...(bg.stroke && bg.stroke.w > 0 ? { stroke: bg.stroke } : {}),
      t: { anchor: 'tl', x: '0', y: '0', w: String(W), h: String(H) }
    });
  }
  for (const ch of (d.root?.children || [])) children.push(ch);
  return {
    id: newId('kp'),
    type: 'komponent',
    name: d.name || 'Component',
    globals: d.globals || [],
    t: { anchor: 'c', w: String(W), h: String(H) },
    children
  };
}


const STORAGE_KEY = 'alloy_minimal_html_v1';
const CUSTOM_PRESETS_KEY = 'alloy_custom_presets_v1';

function loadCustomPresets() {
  try {
    const raw = typeof localStorage !== 'undefined' ? localStorage.getItem(CUSTOM_PRESETS_KEY) : null;
    if (raw) {
      const parsed = JSON.parse(raw);
      if (Array.isArray(parsed)) customPresets = parsed;
    }
  } catch {}
  return customPresets;
}

function saveCustomPresets(list) {
  if (Array.isArray(list)) customPresets = list;
  try {
    if (typeof localStorage !== 'undefined') {
      localStorage.setItem(CUSTOM_PRESETS_KEY, JSON.stringify(customPresets));
    }
  } catch {}
  return customPresets;
}

function saveWorkspaceState(extra = {}) {
  try {
    if (typeof localStorage === 'undefined') return;
    const safeApis = apiConns.map(c => ({
      id: c.id, name: c.name, method: c.method, url: c.url,
      headers: (c.headers || []).map(h => ({ k: h.k, v: '' })),
      body: c.body || '', allowLocalLan: !!c.allowLocalLan,
      data: c.data, status: c.status, updatedAt: c.updatedAt
    }));
    const payload = {
      html: widgetHtml, css: widgetCss, w: widgetW, h: widgetH,
      name: doc.name, activePresetId, apiConns: safeApis, studioFonts,
      ...extra
    };
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(payload));
    } catch {
      delete payload.studioFonts;
      localStorage.setItem(STORAGE_KEY, JSON.stringify(payload));
    }
  } catch {}
}

function readWorkspaceState() {
  loadCustomPresets();
  try {
    const raw = typeof localStorage !== 'undefined' ? localStorage.getItem(STORAGE_KEY) : null;
    if (!raw) return null;
    return JSON.parse(raw);
  } catch {
    return null;
  }
}

function withPresetDoc(presetOrId, zoomFor, fn) {
  const p = typeof presetOrId === 'string'
    ? [...PRESETS, ...customPresets].find(x => x.id === presetOrId)
    : presetOrId;
  if (!p) return null;
  const keep = { doc, zoom, boxes: renderedBoxes, scroll: renderedScrollBoxes, stats: lastRenderStats };
  try {
    const w = p.w || 336, h = p.h || 168;
    doc = { ...keep.doc, globals: [] }; // the open widget's globals must not leak into this preset
    doc = compileHtmlToWidgetDoc(p.html, p.css || '', { w, h, name: p.name, id: 'thumb', kind: p.kind }).doc;
    ensureDocumentFontsLoaded(doc);
    zoom = zoomFor(w, h);
    return fn(p, doc);
  } finally {
    doc = keep.doc; zoom = keep.zoom; renderedBoxes = keep.boxes; renderedScrollBoxes = keep.scroll; lastRenderStats = keep.stats;
  }
}

function listGalleryWidgets(extraPresets = []) {
  loadCustomPresets();
  const builtins = [...PRESETS, ...extraPresets];
  return [...builtins, ...customPresets]
    .map((p, i) => ({
      id: p.id,
      name: p.name,
      w: p.w || 336,
      h: p.h || 168,
      size: sizeLabel(p.w || 336, p.h || 168, p.kind),
      desc: p.desc || '',
      mode: p.mode || 'html',
      mine: i >= builtins.length,
    }))
    .filter(x => x.id !== 'blank')
    .sort((a, b) => Number(a.mine) - Number(b.mine));
}

function paintPresetToCanvas(canvas, presetOrId, maxW, maxH) {
  try {
    withPresetDoc(presetOrId, (w, h) => Math.min(maxW / w, maxH / h, 1.3), () => renderNativeCanvas(canvas));
  } catch {}
}

function getEngineState() {
  return {
    get doc() { return doc; },
    set doc(v) { doc = v; },
    get sim() { return sim; },
    get apiConns() { return apiConns; },
    set apiConns(v) { apiConns = v; },
    get studioFonts() { return studioFonts; },
    set studioFonts(v) { studioFonts = v; },
    get customPresets() { return customPresets; },
    set customPresets(v) { customPresets = v; },
    get widgetHtml() { return widgetHtml; },
    set widgetHtml(v) { widgetHtml = v; },
    get widgetCss() { return widgetCss; },
    set widgetCss(v) { widgetCss = v; },
    get widgetW() { return widgetW; },
    set widgetW(v) { widgetW = v; },
    get widgetH() { return widgetH; },
    set widgetH(v) { widgetH = v; },
    get activePresetId() { return activePresetId; },
    set activePresetId(v) { activePresetId = v; },
    get zoom() { return zoom; },
    set zoom(v) { zoom = v; },
    get playMode() { return playMode; },
    set playMode(v) { playMode = v; },
    get roundTripWidgetId() { return roundTripWidgetId; },
    set roundTripWidgetId(v) { roundTripWidgetId = v; },
    get renderedBoxes() { return renderedBoxes; },
    get renderedScrollBoxes() { return renderedScrollBoxes; },
    get simScrollOffsets() { return simScrollOffsets; },
    get lastRenderStats() { return lastRenderStats; },
  };
}

// Twin of ClockHands.kt clockHandGeometry (lengths in % of the dial radius, width as a multiplier).
function clockHandGeometry(side, dp, widthMul = 1, hourPct = 52, minPct = 76, secPct = 80) {
  const r = side * 0.46, mul = Math.max(0.25, Math.min(4, widthMul ?? 1));
  const len = (pct, def) => r * Math.max(10, Math.min(100, pct ?? def)) / 100;
  return {
    hourLen: len(hourPct, 52), minuteLen: len(minPct, 76), secondLen: len(secPct, 80), secondTail: r * 0.18,
    hourW: Math.max(side * 0.032, 2.4 * dp) * mul, minuteW: Math.max(side * 0.020, 1.6 * dp) * mul,
    secondW: Math.max(side * 0.011, dp) * mul, dotR: Math.max(side * 0.036, 2.8 * dp),
  };
}

// Twin of CanvasRenderer.drawClockHand: round/square stroke caps, or a 'taper' needle.
function drawClockHand(ctx, cx, cy, angleDeg, len, tail, width, shape, color) {
  const a = angleDeg * Math.PI / 180, c = Math.cos(a), s = Math.sin(a);
  ctx.fillStyle = color; ctx.strokeStyle = color;
  ctx.beginPath();
  if (shape === 'taper') {
    const hw = width / 2, back = Math.max(tail, hw), bx = cx - c * back, by = cy - s * back, tx = cx + c * len, ty = cy + s * len;
    ctx.moveTo(bx - s * hw, by + c * hw); ctx.lineTo(tx - s * hw * 0.2, ty + c * hw * 0.2);
    ctx.lineTo(tx + s * hw * 0.2, ty - c * hw * 0.2); ctx.lineTo(bx + s * hw, by - c * hw); ctx.closePath(); ctx.fill();
  } else {
    ctx.lineWidth = width; ctx.lineCap = shape === 'square' ? 'butt' : 'round';
    ctx.moveTo(cx - c * tail, cy - s * tail); ctx.lineTo(cx + c * len, cy + s * len); ctx.stroke();
  }
}

// Twin of CalendarGrid.kt calendarGrid: month rows, bands and text sizes scale with the box.
function calendarGrid(width, height, leadBlanks, daysInMonth, showHeader) {
  const rows = Math.max(4, Math.min(6, Math.floor((leadBlanks + daysInMonth + 6) / 7)));
  const headerUnits = showHeader ? 1.1 : 0;
  const rowH = height / (rows + 0.75 + headerUnits), colW = width / 7;
  const dayText = Math.min(rowH * 0.5, colW * 0.42);
  return { rows, headerH: rowH * headerUnits, dowH: rowH * 0.75, rowH, colW, dayText, dowText: dayText * 0.8 };
}

// CanvasRenderer.resolveDotLevels: one 0..3 level per dot.
function resolveDotLevels(src, frac, segments) {
  const now = new Date();
  const ramp = (n, cur) => Array.from({ length: n }, (_, i) => i < cur ? 3 : i === cur ? 2 : 0);
  if (src === 'year.months') return ramp(12, now.getMonth());
  if (src === 'week.days') return ramp(7, (now.getDay() + 6) % 7);
  const key = src.startsWith('counter.week:') ? src.slice(13) : (src.startsWith('counter.') && src.endsWith('.week') ? src.slice(8, -5) : null);
  if (key !== null) return sim.counterWeeks?.[key] || [0, 0, 0, 0, 0, 0, 0];
  const n = Math.max(3, Math.min(16, segments)), filled = Math.round(frac * n);
  return Array.from({ length: n }, (_, i) => i < filled ? 3 : 0);
}

// Keyword mirror of FormulaData.wmoWeatherInfo's condition → icon mapping (the sim has no WMO codes).
function weatherIconFor(cond, isDay) {
  const c = String(cond || '').toLowerCase();
  if (/thunder|storm/.test(c)) return 'storm';
  if (/snow|freez/.test(c)) return 'snow';
  if (/rain|drizzle|shower/.test(c)) return 'rain';
  if (/partly/.test(c)) return isDay ? 'partly_cloudy' : 'cloud';
  if (/clear|sun/.test(c)) return isDay ? 'sun' : 'moon';
  return 'cloud';
}

function setState(nextDoc, nextSim, nextApis) {
  if (nextDoc !== undefined) doc = nextDoc;
  if (nextSim !== undefined) Object.assign(sim, nextSim);
  if (nextApis !== undefined) apiConns = nextApis;
}



export {
  PRESETS, API_TEMPLATES, SPEC_SECTIONS, VWGT2_LIMITS, walkApiPath, heatLevels,
  BUILTIN_SHADER_NAMES, SHADER_GLSL_BODIES, HANDLED_CSS_PROPS, BAKED_CSS_PROPS,
  STORAGE_KEY, CUSTOM_PRESETS_KEY,
  newId, sizeLabel, esc,
  evalTpl, evalFormulaExpr, applyMathExpression, toCssColor, toCssColorAlpha, resolveDotLevels, calendarGrid, clockHandGeometry,
  prepareExportDoc, validateImportedDoc, importKustomPresetJson,
  buildVwgtZipBytes, extractWidgetJsonFromZipBytes, extractZipPackageFromBytes,
  encodeDocPayload, decodeWidgetPayload, buildSendInfo, buildKomponentFromDoc,
  flattenJsonFields, detectUsedApis, lookupJsonNode, lookupJsonPath,
  extractFontFaces, resolveCompiledFontFamily, ensureDocumentFontsLoaded,
  measureDocBytesWithoutFonts, measureFontsBytes, fontCss, sanitizeFontFamily,
  normalizeFontBase64, bytesToBase64, detectFontFormat,
  cssRgbToAndroidHex, parseCssGradient, resolveSvgGradientUrl, parseCssShadow, parseCssShadows,
  clipPathToSvgD, matchesWhenSize, parseDataTouch, parseDataAnim, applyAnimEase,
  solveCubicBezier, evalSpring,
  evalKeyframes, synthesizeAudioSpectrum, evalLayerAnimations, extractCssVarGlobals,
  resolveRepeatItemsWeb, measureLayer, drawLayer,
  resolveColorExpr, parseTransformMatrix,
  parsePagerInterval, parsePagerTransition, computeNextPagerPage, collectDocPagers,
  simPagerPages, normalizeLiveTimerKey, shouldEnableRepeatScroll, docHasLiveMotion,
  formatSimTimer, execSingleTap, formatTouchPart, parseSceneConfig, setFlowListener, runDocFlows,
  normalizeShaderName, isKnownShaderName, splitShaderColors, clampShaderParam,
  parseShaderAttrs, docHasLiveShader,
  evaluateParticles, parseParticleAttrs, docHasLiveParticles, docHasActiveLiveEffects,
  PARTICLE_EMITTERS, PARTICLE_SHAPES, PARTICLE_TOUCH_MODES,
  VWGT_MAX_PARTICLE_LAYERS, VWGT_MAX_PARTICLES, VWGT_MIN_PARTICLES,
  normalizeParticleEmitter, normalizeParticleShape, normalizeParticleTouch,
  parseBbCode, mapBlendMode, applyTextExtras,
  parseCssBgUrl, parseCssBgPosition, parseCssBgSize, parseCssBgRepeat,
  parseCssOutline, parseCssTextDecoration, parseCssWhiteSpace, parseCssLineClamp,
  wrapAndClampCanvasLines, parseCssKeyframes, mapCssAnimationsToSpecs,
  hasLiveContent, detectBakeReason, selectBakeDensity, inspectUnsupportedInput,
  extractAuthoredCssProperties, auditUnsupportedComputedStyles,
  sanitizeUserHtml, sanitizeUserCss, scheduleBakePass,
  isLoadableImageUrl,
  compileHtmlToWidgetDoc, compileHtmlToWidgetDocAsync, decompileDocToHtml,
  renderNativeCanvas, setWallpaperScroll,
  getAlloyAiSpecText,
  loadCustomPresets, saveCustomPresets, saveWorkspaceState, readWorkspaceState,
  withPresetDoc, listGalleryWidgets, paintPresetToCanvas,
  getEngineState, setState,
};

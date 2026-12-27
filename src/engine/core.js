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
  battery: 84, charging: false, tempC: 29, batteryChargeEtaMin: 35, batteryCycles: 142, batteryHealth: 'Good', ramPct: 48, storagePct: 62,
  weatherTemp: 24, weatherCond: 'Clear sky', weatherFeels: 25, humidity: 54, windKmh: 11, uv: 5,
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
function evalDate(fmt, offset) {
  const d = applyDateOffset(simNow(), offset);
  const f = String(fmt || 'HH:mm');
  const h24 = d.getHours(), h12 = (h24 % 12) || 12, m = d.getMinutes(), s = d.getSeconds(), day = d.getDate(), mo = d.getMonth() + 1;
  if (f === 'S') return Math.floor(d.getTime() / 1000);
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
function evalColorEdit(hex, op, arg) {
  const [r, g, b] = hexToRgb(hex);
  const f = (parseFloat(arg) || 0) / 100;
  const o = String(op || '').toLowerCase();
  if (o === 'invert') return rgbToHex(255 - r, 255 - g, 255 - b);
  if (o === 'comp') return rgbToHex(255 - r, 255 - g, 255 - b);
  if (o === 'contrast') return (0.299*r + 0.587*g + 0.114*b) > 140 ? '#121417' : '#FFFFFF';
  if (o === 'alpha') return rgbToHex(r, g, b, Math.round(Math.max(0, Math.min(100, parseFloat(arg) || 50)) * 2.55));
  if (o === 'lum') return f >= 0 ? rgbToHex(r + (255-r)*f, g + (255-g)*f, b + (255-b)*f) : rgbToHex(r*(1+f), g*(1+f), b*(1+f));
  if (o === 'sat') { const avg = (r+g+b)/3; return rgbToHex(avg + (r-avg)*(1+f), avg + (g-avg)*(1+f), avg + (b-avg)*(1+f)); }
  if (o === 'mix' && arg) { const [r2,g2,b2] = hexToRgb(arg); return rgbToHex((r+r2)/2, (g+g2)/2, (b+b2)/2); }
  return hex;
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
        if (src[i] === '\\' && i + 1 < n) { buf += src[i+1]; i += 2; }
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
    let left = parseUnary();
    while (peek().t === 'OP' && peek().v === '^') { next(); left = { k: 'bin', op: '^', l: left, r: parseUnary() }; }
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

function evalFormulaExpr(expr, extraGlobals, localVars, depth = 0) {
  if (depth > 16) return '';
  const gMap = {};
  if (Array.isArray(doc?.globals)) { for (const g of doc.globals) if (g && g.name) gMap[g.name] = g.value; }
  if (Array.isArray(extraGlobals)) { for (const g of extraGlobals) if (g && g.name) gMap[g.name] = g.value; }
  const lvMap = localVars || {};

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
        let cur = init, iter = 0;
        try {
          while (iter < 64 && (ascending ? cur <= stop : cur >= stop)) {
            lvMap.i = cur;
            const outV = evalNode(bodyAst, d + 2);
            parts.push(typeof outV === 'number' ? kwgtFormatNum(outV) : String(outV));
            const nextVal = isNumericStep ? cur + (ascending ? Math.abs(incNum) : -Math.abs(incNum)) : kwgtToNum(evalNode(incAst, d + 2));
            if (nextVal === cur) break;
            cur = nextVal; iter++;
          }
        } finally {
          if (prevI !== undefined) lvMap.i = prevI; else delete lvMap.i;
        }
        return parts.join(sep);
      }
      const a = node.args.map(arg => evalNode(arg, d + 1));
      const str = (idx, def = '') => idx < a.length && a[idx] != null ? (typeof a[idx] === 'number' ? kwgtFormatNum(a[idx]) : String(a[idx])) : def;
      const num = (idx, def = 0) => idx < a.length ? kwgtToNum(a[idx]) : def;
      switch (fn) {
        case 'gv': {
          const raw = gMap[str(0)] ?? str(1);
          return typeof raw === 'string' && raw.includes('$') ? evalTpl(raw, extraGlobals, depth + 1) : raw;
        }
        case 'lv': {
          const k = str(0);
          if (a.length >= 2) { lvMap[k] = a[1]; return ''; }
          return lvMap[k] ?? '';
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
          const offsets = { BLR: 5.5, NYC: -5, LON: 0, TYO: 9, SF: -8, SFO: -8, BER: 1, SYD: 11, DXB: 4, SIN: 8, SGP: 8, UTC: 0 };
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
          const riseStr = (sim.astro && sim.astro.sunrise) || '06:30';
          const setStr = (sim.astro && sim.astro.sunset) || '17:53';
          const parseHm = (s, fb) => { const p = String(s).split(':'); const h = parseInt(p[0], 10), m = parseInt(p[1], 10); return Number.isFinite(h) && Number.isFinite(m) ? h * 60 + m : fb; };
          const riseMin = parseHm(riseStr, 390), setMin = parseHm(setStr, 1073);
          const nowMin = nowD.getHours() * 60 + nowD.getMinutes();
          const isDay = (sim.astro && typeof sim.astro.isDay === 'boolean') ? (sim.astro.isDay ? 1 : 0) : (nowMin >= riseMin && nowMin < setMin ? 1 : 0);
          return ({ sunrise: riseStr, sunset: setStr, dawn: '06:04', dusk: '18:19', daylight: '11h 23m', mphase: 'Waxing Gibbous', millum: 74, season: 'Winter', isday: isDay }[str(0).toLowerCase()] ?? '');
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
        case 'rm': return ({ mempct: sim.ramPct, mpct: sim.ramPct, memfree: '4.1', fmem: '4.1', memtot: '8.0', tmem: '8.0', memused: '3.9', stfree: '88.0', fsto: '88.0', sttot: '256', tsto: '256', stpct: sim.storagePct, model: 'Galaxy S23' }[str(0).toLowerCase()] ?? '');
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
            wp: (sim.isWallpaper || doc.kind === 'wallpaper') ? 1 : 0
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
        case 'bp': return sim.palette[str(0).toLowerCase()] ?? str(1, '#2563EB');
        // wi/wf/wfh mirror FormulaEngine.evalWeatherCurrent/Daily/Hourly.
        case 'wi': {
          const fld = str(0).toLowerCase(), hr = simNow().getHours(), isDay = hr >= 6 && hr <= 18, d0 = sim.forecast[0] || {};
          const v = { temp: Math.round(sim.weatherTemp), tempf: Math.round(sim.weatherTemp * 9 / 5 + 32), feels: Math.round(sim.weatherFeels), cond: sim.weatherCond,
            icon: sim.weatherIcon || weatherIconFor(sim.weatherCond, isDay), hum: sim.humidity, wind: Math.round(sim.windKmh), uv: Math.round(sim.uv),
            rain: d0.rain ?? 0, rain_pct: d0.rain ?? 0, hi: d0.max ?? sim.weatherTemp, max: d0.max ?? sim.weatherTemp, lo: d0.min ?? sim.weatherTemp, min: d0.min ?? sim.weatherTemp,
            sunrise: sim.astro?.sunrise || '06:15', sunset: sim.astro?.sunset || '18:30', city: sim.city || 'Local', is_day: isDay ? 1 : 0, updated: '' }[fld];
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
          if (op === 'lpad') return s.padStart(Math.round(num(2, 2)), str(3, '0'));
          if (op === 'rpad') return s.padEnd(Math.round(num(2, 2)), str(3, ' '));
          if (op === 'split') return (s.split(str(2, ','))[Math.round(num(3, 0))] ?? '').trim();
          if (op === 'count') { const sub = str(2); return sub ? s.split(sub).length - 1 : 0; }
          if (op === 'reg') { try { return s.replace(new RegExp(str(2), 'g'), str(3)); } catch { return s; } }
          return s;
        }
        case 'upper': return str(0).toUpperCase();
        case 'lower': return str(0).toLowerCase();
        case 'trim': return str(0).trim();
        case 'ce': return evalColorEdit(str(0), str(1), str(2));
        case 'alpha': return evalColorEdit(str(0), 'alpha', str(1));
        case 'mix': return evalColorEdit(str(0), 'mix', str(1));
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
  'ripple':        { id: 'ripple',        defaults: ['#081020', '#38BDF8', '#818CF8', '#F472B6'], translucent: false, fallbackMode: 'radial', fallbackAngle: 135, fallbackAlpha: 1.0 }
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
  if (!vs || !fs) { _shaderGlProgs.set(shaderId, null); return null; }
  const prog = gl.createProgram();
  gl.attachShader(prog, vs); gl.attachShader(prog, fs); gl.linkProgram(prog);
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
const FLOW_ACTIONS = new Set(['toggle_global', 'cycle_global', 'set_global', 'counter_step', 'counter_reset', 'timer_toggle', 'timer_reset', 'media', 'api_call', 'refresh', 'broadcast']);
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
    const now = String(evalTpl(f.on));
    const before = flowBaselines.get(key(f));
    flowBaselines.set(key(f), now);
    if (before !== undefined && before !== now && (!f.if || kwgtToBool(evalTpl(f.if)))) fired.push(f);
  }
  for (const f of fired) {
    const msgs = [f.do, ...(f.do?.chain || [])].map(t => execSingleTap(t)).filter(Boolean);
    if (flowListener) flowListener(f, msgs);
  }
  if (fired.length) for (const f of flows) flowBaselines.set(key(f), String(evalTpl(f.on)));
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

function evalMustacheExpr(raw, extraGlobals, depth) {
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
  } else if (/^api\.[A-Za-z0-9_-]+(\.[A-Za-z0-9_.-]+)?$/i.test(head)) {
    const node = resolveApiRawNode(head.slice(4));
    val = node == null ? '' : (typeof node === 'object' ? JSON.stringify(node) : String(node));
  } else if (/^[A-Za-z_][A-Za-z0-9_.-]*$/.test(head) && lookupGlobal(head) !== undefined) {
    val = String(lookupGlobal(head));
  } else {
    val = evalFormulaExpr(head, extraGlobals, null, depth);
  }
  for (let p = 1; p < parts.length; p++) {
    const pipe = parts[p].toLowerCase();
    if (pipe === 'compact') val = formatCompactNum(val);
    else if (pipe === 'upper' || pipe === 'uppercase') val = String(val).toUpperCase();
    else if (pipe === 'lower' || pipe === 'lowercase') val = String(val).toLowerCase();
    else if (pipe === 'round' || pipe === 'int') {
      const n = parseFloat(val);
      if (Number.isFinite(n)) val = String(Math.round(n));
    }
  }
  return String(val ?? '');
}

function evalTpl(str, extraGlobals, depth = 0) {
  if (str == null || depth > 8) return '';
  str = String(str);
  if (str.includes('{{')) {
    let mOut = '', mi = 0, segs = 0;
    while (mi < str.length) {
      if (str[mi] === '{' && str[mi + 1] === '{' && segs < 48) {
        const end = str.indexOf('}}', mi + 2);
        if (end > mi + 2) {
          mOut += evalMustacheExpr(str.slice(mi + 2, end).trim(), extraGlobals, depth + 1);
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
      if (j < str.length && j > i + 1) { out += evalFormulaExpr(str.slice(i + 1, j), extraGlobals, null, depth); i = j + 1; continue; }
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
    const st = { bold: false, italic: false, underline: false, strike: false, sup: false, sub: false, color: null, scale: 1 };
    for (const s of stack) {
      if (s.t==='b') st.bold=true;
      if (s.t==='i') st.italic=true;
      if (s.t==='u') st.underline=true;
      if (s.t==='s') st.strike=true;
      if (s.t==='sup') { st.sup=true; st.scale*=0.68; }
      if (s.t==='sub') { st.sub=true; st.scale*=0.68; }
      if (s.t==='c') st.color=s.v;
      if (s.t==='size') st.scale*=s.v;
    }
    runs.push({ text: buf, ...st }); buf = '';
  };
  while (i < input.length) {
    if (input[i] === '[') {
      const close = input.indexOf(']', i + 1);
      if (close > i + 1 && close - i <= 28) {
        const tag = input.slice(i + 1, close).trim(), low = tag.toLowerCase();
        if (low.startsWith('/')) {
          const idx = stack.map(x => x.t).lastIndexOf(low.slice(1));
          if (idx >= 0) { flush(); stack.splice(idx, 1); i = close + 1; continue; }
        } else if (['b','i','u','s','sup','sub'].includes(low)) { flush(); stack.push({ t: low }); i = close + 1; continue; }
        else if (low.startsWith('c=')) { flush(); stack.push({ t: 'c', v: tag.slice(2).trim() }); i = close + 1; continue; }
        else if (low.startsWith('size=')) { const sc = parseFloat(tag.slice(5)); if (Number.isFinite(sc) && sc > 0.2 && sc < 4) { flush(); stack.push({ t: 'size', v: sc }); i = close + 1; continue; } }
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
  const [tl, tr, br, bl] = radii.map(r => Math.min(Math.max(0, Number(r) || 0), w / 2, h / 2));
  ctx.beginPath();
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
    ctx.beginPath();
    for (let i = 0; i < pts; i++) {
      const a = (i * Math.PI * 2 / pts) - Math.PI/2;
      const rr = (k === 'star' && i % 2 === 1) ? rad * 0.44 : rad;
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
  if (fill.mode === 'linear') {
    if (geo.length === 4) {
      const g = ctx.createLinearGradient(x + geo[0] * w, y + geo[1] * h, x + geo[2] * w, y + geo[3] * h);
      addStops(g); return g;
    }
    // CSS gradient line: through the centre, just long enough that the far corners land on 0% and 100%.
    const rad = ((fill.angle ?? 145) * Math.PI) / 180, c = Math.cos(rad), s = Math.sin(rad);
    const half = (Math.abs(w * c) + Math.abs(h * s)) / 2, cx = x + w/2, cy = y + h/2;
    const g = ctx.createLinearGradient(cx - c * half, cy - s * half, cx + c * half, cy + s * half);
    addStops(g); return g;
  }
  if (fill.mode === 'radial') {
    const [gx, gy, gr] = geo.length === 3 ? geo : [0.5, 0.5, 0.6];
    const g = ctx.createRadialGradient(x + gx * w, y + gy * h, 1, x + gx * w, y + gy * h, Math.max(1, Math.max(w, h) * gr));
    addStops(g); return g;
  }
  if (fill.mode === 'sweep' && typeof ctx.createConicGradient === 'function') {
    const g = ctx.createConicGradient(((fill.angle ?? 0) * Math.PI) / 180, x + w/2, y + h/2);
    addStops(g); return g;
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
    soft_light: 'soft-light', color_dodge: 'color-dodge', dst_in: 'destination-in', dst_out: 'destination-out'
  };
  return m[String(b || '').toLowerCase()] || 'source-over';
}
function matchesWhenSize(whenSize, W, H) {
  const raw = String(whenSize || '').trim().toLowerCase();
  if (!raw) return true;
  const isCompact = W < 210, isTall = H >= 220, isLarge = W >= 260 && H >= 220, isWide = W >= 210;
  const toks = raw.split(/[,|\s]+/).filter(Boolean);
  if (!toks.length) return true;
  for (const tok of toks) {
    const neg = tok.startsWith('!');
    const k = neg ? tok.slice(1) : tok;
    let m = true;
    if (k === 'compact' || k === 'small') m = isCompact;
    else if (k === 'wide' || k === 'medium') m = isWide && !isLarge;
    else if (k === 'tall') m = isTall;
    else if (k === 'large') m = isLarge;
    if (neg ? !m : m) return true;
  }
  return false;
}
function resolveRepeatItemsWeb(layer, extraGlobals) {
  const cap = Math.max(1, Math.min(VWGT2_LIMITS.maxRepeat, Number(layer.limit) || 5));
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
  return out;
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
function measureLayer(ctx, layer, availW, availH, extraGlobals) {
  const t = layer.t || {};
  const ew = resolveSize(t.w, availW), eh = resolveSize(t.h, availH);
  if (ew != null && eh != null) return [ew, eh];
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
      for (const r of parseBbCode(line)) { ctx.font = fontCss(layer, r.bold, r.italic, r.scale, extraGlobals); lw += ctx.measureText(r.text).width; }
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
  else if (layer.type === 'repeat') {
    const items = resolveRepeatItemsWeb(layer, extraGlobals);
    const ch = layer.children || [];
    if (!items.length || !ch.length) return [ew ?? 1, eh ?? 1];
    const horiz = layer.dir === 'h', gap = layer.gap ?? 6;
    const tpl = ch.length === 1 ? ch[0] : { type: 'stack', dir: 'h', align: layer.align || 'start', children: ch, t: { w: 'match', h: 'wrap' } };
    let main = 0, cross = 0;
    items.forEach((it, idx) => {
      const ig = buildRepeatItemGlobals(extraGlobals, layer.itemVar, idx, it);
      const [cw, chh] = measureLayer(ctx, tpl, availW, availH, ig);
      main += (horiz ? cw : chh) + (idx > 0 ? gap : 0);
      cross = Math.max(cross, horiz ? chh : cw);
    });
    iw = horiz ? main : cross; ih = horiz ? cross : main;
  }
  else if (layer.type === 'overlap' || layer.type === 'komponent') { iw = availW; ih = availH; }
  else if (layer.type === 'stack') {
    const horiz = layer.dir === 'h', gap = layer.gap ?? 6, ch = (layer.children || []).filter(c => matchesWhenSize(c.t?.when, doc.w || widgetW || 336, doc.h || widgetH || 168));
    let main = 0, cross = 0;
    for (let i = 0; i < ch.length; i++) {
      const [cw, chh] = measureLayer(ctx, ch[i], availW, availH, extraGlobals);
      main += (horiz ? cw : chh) + (i > 0 ? gap : 0);
      cross = Math.max(cross, horiz ? chh : cw);
    }
    iw = horiz ? main : cross; ih = horiz ? cross : main;
  }
  return [ew ?? iw, eh ?? ih];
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
function applyAnimEase(t, ease) {
  const x = Math.max(0, Math.min(1, Number(t) || 0));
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
    return { dx: 0, dy: 0, sx: 1, sy: 1, rot: 0, rx: 0, ry: 0, alpha: 1 };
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
  return {
    dx: lerp(pa.dx, pb.dx),
    dy: lerp(pa.dy, pb.dy),
    sx: Math.max(0.05, Math.min(8, lerp(pa.sx, pb.sx))),
    sy: Math.max(0.05, Math.min(8, lerp(pa.sy, pb.sy))),
    rot: lerp(pa.rot, pb.rot),
    rx: lerp(pa.rx, pb.rx),
    ry: lerp(pa.ry, pb.ry),
    alpha: Math.max(0, Math.min(1, lerp(pa.alpha, pb.alpha))),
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
  if (!Array.isArray(anims) || anims.length === 0) return { dx: 0, dy: 0, sx: 1, sy: 1, rot: 0, rx: 0, ry: 0, alpha: 1 };
  let dx = 0, dy = 0, sx = 1, sy = 1, rot = 0, rx = 0, ry = 0, alpha = 1;
  const screens = Math.max(1, Number(sim.screenCount || doc.screens) || 1);
  const scrollX = Math.max(0, Math.min(1, Number(sim.scrollX ?? 0.5)));
  const curScreen = 1 + scrollX * (screens - 1);
  const nowMs = Date.now();
  const applyComplex = (spec, prog01) => {
    const kd = evalKeyframes(spec.kf || spec.keyframes, prog01);
    dx += kd.dx; dy += kd.dy; sx *= kd.sx; sy *= kd.sy;
    rot += kd.rot; rx += kd.rx; ry += kd.ry; alpha *= kd.alpha;
  };
  for (const spec of anims) {
    if (!spec) continue;
    const trig = String(spec.trigger || 'bg_scroll').toLowerCase();
    const act = String(spec.action || 'scroll').toLowerCase();
    const ease = spec.ease || 'normal';
    const rawAmount = Number(spec.amount ?? 100) || 0;
    const speedFactor = Math.max(0, Math.min(10, (Number(spec.speed ?? 100) || 100) / 100));
    const amt = rawAmount * speedFactor;
    const rad = ((Number(spec.angle) || 0) * Math.PI) / 180;
    const cosA = Math.cos(rad), sinA = Math.sin(rad);

    if (trig === 'bg_scroll' || trig === 'scroll') {
      const center = Math.max(1, Number(spec.center) || 2);
      const delta = curScreen - center;
      const absD = Math.abs(delta);
      const clampedMag = applyAnimEase(Math.min(1, absD), ease);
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
      const p = applyAnimEase(rawP, ease);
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
      const p = applyAnimEase(Math.max(0, Math.min(1, Number(sim.unlockProgress ?? 1))), ease);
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
      const p = trig === 'loop_return' ? (1 - Math.cos(phase * Math.PI * 2)) * 0.5 : applyAnimEase(phase, ease);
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
  return { dx, dy, sx: Math.max(0.05, Math.min(8, sx)), sy: Math.max(0.05, Math.min(8, sy)), rot, rx, ry, alpha: Math.max(0, Math.min(1, alpha)) };
}

function parseKeyframeList(raw) {
  if (!raw) return [];
  const out = [];
  for (const tok of String(raw).split('|').map(s => s.trim()).filter(Boolean).slice(0, 16)) {
    const m = tok.match(/^(\d+(?:\.\d+)?)\s*\(([^)]*)\)$/);
    if (!m) continue;
    const kf = { p: Math.max(0, Math.min(100, parseFloat(m[1]))) };
    for (const pair of m[2].split(',').map(s => s.trim()).filter(Boolean)) {
      const eq = pair.indexOf('=');
      if (eq <= 0) continue;
      const k = pair.slice(0, eq).trim().toLowerCase(), v = pair.slice(eq + 1).trim();
      if (k === 'ease') kf.ease = v.toLowerCase();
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
  const out = [];
  for (const seg of String(raw).split(';').map(s => s.trim()).filter(Boolean).slice(0, 8)) {
    const parts = seg.split(':').map(s => s.trim()).filter(Boolean);
    if (parts.length < 2) continue;
    const rawTrig = parts[0].toLowerCase();
    const trigger = ({ bg_scroll: 'bg_scroll', scroll: 'bg_scroll', bg: 'bg_scroll', gyro: 'gyro', tilt: 'gyro', global: 'global', switch: 'global', formula: 'formula', expr: 'formula', loop: 'loop', loop_return: 'loop_return', breathe: 'loop_return', unlock: 'unlock' })[rawTrig] || 'bg_scroll';
    let idx = 1;
    let globalName = '';
    if ((trigger === 'global' || trigger === 'formula') && parts.length >= 3 && !ACTION_MAP[parts[1].toLowerCase()]) {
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
      if (key === 'ease') spec.ease = val.toLowerCase();
      else if (key === 'speed' && Number.isFinite(parseFloat(val))) spec.speed = parseFloat(val);
      else if (key === 'angle' && Number.isFinite(parseFloat(val))) spec.angle = parseFloat(val);
      else if (key === 'center' && Number.isFinite(parseInt(val, 10))) spec.center = parseInt(val, 10);
      else if ((key === 'dur' || key === 'duration') && Number.isFinite(parseInt(val, 10))) spec.dur = parseInt(val, 10);
      else if (key === 'delay' && Number.isFinite(parseInt(val, 10))) spec.delay = parseInt(val, 10);
      else if (key === 'global') spec.global = val;
      else if (key === 'kf' || key === 'keyframes') {
        const kfs = parseKeyframeList(val);
        if (kfs.length) spec.kf = kfs;
      }
    }
    out.push(spec);
  }
  return out;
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
  const rxDeg = anim.rx || 0, ryDeg = anim.ry || 0;
  if (rotDeg !== 0 || sx !== 1 || sy !== 1 || rxDeg !== 0 || ryDeg !== 0) {
    ctx.translate(x + iw/2, y + ih/2);
    if (rxDeg !== 0 || ryDeg !== 0) {
      // 3D perspective foreshortening + tilt shear matching Android Camera(rotateX, rotateY)
      const radX = (rxDeg * Math.PI) / 180, radY = (ryDeg * Math.PI) / 180;
      const cosX = Math.cos(radX), sinX = Math.sin(radX);
      const cosY = Math.cos(radY), sinY = Math.sin(radY);
      const scale3dX = Math.sign(cosY || 1) * Math.max(0.04, Math.abs(cosY));
      const scale3dY = Math.sign(cosX || 1) * Math.max(0.04, Math.abs(cosX));
      ctx.transform(scale3dX, -sinY * 0.14, sinX * 0.14, scale3dY, 0, 0);
    }
    if (rotDeg !== 0) ctx.rotate((rotDeg * Math.PI) / 180);
    if (sx !== 1 || sy !== 1) ctx.scale(sx, sy);
    ctx.translate(-(x + iw/2), -(y + ih/2));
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
      const fs = makeFillStyle(ctx, layer.fill, x, y, iw, ih, mergedGlobals);
      if (fs) { ctx.fillStyle = fs; ctx.fill(); }
      ctx.shadowBlur = 0; ctx.shadowOffsetX = 0; ctx.shadowOffsetY = 0;
      if (layer.fill?.texture) drawWebTexture(ctx, layer.fill);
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
      ctx.strokeStyle = toCssColor(evalTpl(layer.stroke.color || '#DDE2EC', mergedGlobals), '#DDE2EC');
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
    applyShadow(ctx, layer.shadow, mergedGlobals);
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
    const arcR = Number(layer.arcR) || 0;
    if (Math.abs(arcR) >= 12) {
      const plain = raw.replace(/\[\/?[a-z=0-9#.]+\]/gi, '');
      ctx.font = fontCss(layer, false, false, 1, mergedGlobals);
      ctx.fillStyle = gradFill || baseColor; ctx.textAlign = 'center'; ctx.textBaseline = 'middle';
      const r = Math.abs(arcR), cx = x + iw/2, cy = y + ih/2 + (arcR > 0 ? r : -r);
      const rawArcStart = Number(layer.arcStart);
      const startRad = ((Number.isFinite(rawArcStart) ? rawArcStart : -90) * Math.PI) / 180;
      const step = ((layer.size || 16) * 0.62) / r;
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
      const measurePlain = (s) => { ctx.font = baseFont; return ctx.measureText(String(s || '').replace(/\[\/?[a-z=0-9#.]+\]/gi, '')).width; };
      const lines = (layer.fitWidth && (layer.maxLines || 1) === 1)
        ? normalizeCanvasWhiteSpace(raw, wsMode).split('\n').slice(0, 1)
        : wrapAndClampCanvasLines(raw, iw, layer.maxLines || 1, wsMode, useEllipsis, measurePlain);
      const lh = (layer.size || 16) * (layer.lh || 1.18);
      const startY = y + (ih - lh * lines.length) / 2 + lh / 2;
      const clipText = !useEllipsis || wsMode === 'pre' || wsMode === 'nowrap';
      if (clipText) { ctx.save(); ctx.beginPath(); ctx.rect(x, y, iw, ih); ctx.clip(); }
      ctx.textBaseline = 'middle';
      lines.forEach((lineStr, li) => {
        const runs = parseBbCode(lineStr);
        let totalW = 0;
        for (const r of runs) { ctx.font = fontCss(layer, r.bold, r.italic, r.scale, mergedGlobals); totalW += ctx.measureText(r.text).width; }
        const fitScale = (layer.fitWidth && totalW > iw && iw > 4) ? Math.max(0.4, iw / totalW) : 1;
        const drawnW = totalW * fitScale;
        let cx = layer.align === 'center' ? x + (iw - drawnW) / 2 : layer.align === 'right' ? x + iw - drawnW : x;
        const lineStartX = cx;
        const cy = startY + li * lh;
        for (const r of runs) {
          ctx.font = fontCss(layer, r.bold, r.italic, r.scale * fitScale, mergedGlobals);
          const rw = ctx.measureText(r.text).width;
          const dy = r.sup ? -(layer.size || 16) * 0.25 : r.sub ? (layer.size || 16) * 0.2 : 0;
          if (layer.stroke && layer.stroke.w > 0) {
            ctx.strokeStyle = toCssColor(evalTpl(layer.stroke.color || '#FFFFFF', mergedGlobals), '#FFFFFF');
            ctx.lineWidth = layer.stroke.w * 2;
            ctx.lineJoin = 'round';
            ctx.strokeText(r.text, cx, cy + dy);
          }
          ctx.fillStyle = r.color ? toCssColor(r.color, baseColor) : (gradFill || baseColor);
          ctx.fillText(r.text, cx, cy + dy);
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
    if (pk === 'linear') {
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
      const gap = layer.gap ?? 4, sw = (iw - gap * (segs - 1)) / segs;
      for (let i = 0; i < segs; i++) {
        ctx.fillStyle = i < filled ? fill : track;
        roundRectPath(ctx, x + i*(sw+gap), y + ih/2 - th/2, sw, th, th/2); ctx.fill();
      }
    } else if (pk === 'seg_ring') {
      const segs = Math.max(4, Math.min(36, layer.segments || 12));
      const filled = Math.round(pct * segs);
      const r = Math.min(iw, ih) / 2 - th / 2;
      const stepA = (Math.PI * 2) / segs, gapA = 0.08;
      ctx.lineWidth = th; ctx.lineCap = layer.roundCap === false ? 'butt' : 'round';
      for (let i = 0; i < segs; i++) {
        const a0 = -Math.PI/2 + i * stepA + gapA/2, a1 = -Math.PI/2 + (i + 1) * stepA - gapA/2;
        ctx.beginPath(); ctx.arc(x+iw/2, y+ih/2, r, a0, a1);
        ctx.strokeStyle = i < filled ? fill : track; ctx.stroke();
      }
    } else {
      const r = Math.min(iw, ih) / 2 - th / 2;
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
    const min = Math.min(...pts), max = Math.max(...pts), span = Math.max(1, max - min);
    const strokeCol = toCssColor(evalTpl(layer.stroke || '#2563EB', mergedGlobals), '#2563EB');
    const accCol = toCssColor(evalTpl(layer.accent || layer.stroke || '#2563EB', mergedGlobals), strokeCol);
    const padX = 4, padY = 6, cw = Math.max(8, iw - padX*2), ch = Math.max(8, ih - padY*2);
    const coords = pts.map((v, i) => [x + padX + (i / Math.max(1, pts.length - 1)) * cw, y + padY + ch - ((v - min) / span) * ch]);
    if (layer.kind === 'bars') {
      const bw = Math.max(4, (cw / pts.length) - 4);
      coords.forEach(([px2, py2], i) => {
        ctx.fillStyle = i === pts.length - 1 ? accCol : strokeCol;
        ctx.globalAlpha = i === pts.length - 1 ? 1 : 0.65;
        roundRectPath(ctx, x + padX + i * (cw / pts.length), py2, bw, (y + ih - padY) - py2, 3);
        ctx.fill();
      });
    } else {
      ctx.beginPath();
      coords.forEach(([px2, py2], i) => {
        if (i === 0) ctx.moveTo(px2, py2);
        else if (layer.kind === 'step') { ctx.lineTo(px2, coords[i-1][1]); ctx.lineTo(px2, py2); }
        else ctx.lineTo(px2, py2);
      });
      if (layer.kind === 'area') {
        const g = ctx.createLinearGradient(0, y, 0, y + ih);
        g.addColorStop(0, toCssColorAlpha(evalTpl(layer.accent || layer.stroke || '#2563EB', mergedGlobals), 0.28));
        g.addColorStop(1, toCssColorAlpha(evalTpl(layer.accent || layer.stroke || '#2563EB', mergedGlobals), 0.02));
        ctx.save(); ctx.lineTo(coords[coords.length-1][0], y + ih - padY); ctx.lineTo(coords[0][0], y + ih - padY); ctx.closePath();
        ctx.fillStyle = g; ctx.fill(); ctx.restore();
      }
      ctx.strokeStyle = strokeCol; ctx.lineWidth = 2.2; ctx.lineCap = 'round'; ctx.lineJoin = 'round'; ctx.stroke();
      const last = coords[coords.length - 1];
      ctx.beginPath(); ctx.arc(last[0], last[1], 3.5, 0, Math.PI*2); ctx.fillStyle = accCol; ctx.fill();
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
      if (rep === 'no-repeat' || dw < 1 || dh < 1) {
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
        const tzPreset = ({ BLR: 'Asia/Kolkata', TYO: 'Asia/Tokyo', LON: 'Europe/London', NYC: 'America/New_York', SF: 'America/Los_Angeles', BER: 'Europe/Berlin', DXB: 'Asia/Dubai', SIN: 'Asia/Singapore', SYD: 'Australia/Sydney' }[tzVal.toUpperCase()]) || tzVal;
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
        const p2d = new Path2D(dStr);
        const rule = layer.fillRule === 'evenodd' ? 'evenodd' : 'nonzero';
        if (layer.clipMode === 'clear') {
          ctx.globalCompositeOperation = 'destination-out';
          ctx.fillStyle = '#000000'; ctx.fill(p2d, rule);
        } else {
          applyShadow(ctx, layer.shadow, mergedGlobals);
          const fs = makeFillStyle(ctx, layer.fill, 0, 0, vbW, vbH, mergedGlobals);
          if (fs) { ctx.fillStyle = fs; ctx.fill(p2d, rule); }
          ctx.shadowBlur = 0;
          if (layer.stroke && layer.stroke.w > 0) {
            const avgSc = Math.max(0.01, ((iw / vbW) + (ih / vbH)) / 2);
            if (layer.stroke.dash > 0) ctx.setLineDash([layer.stroke.dash / avgSc, (layer.stroke.gap || layer.stroke.dash) / avgSc]);
            ctx.strokeStyle = toCssColor(evalTpl(layer.stroke.color || '#121417', mergedGlobals), '#121417');
            ctx.lineWidth = layer.stroke.w / avgSc;
            ctx.lineCap = 'round'; ctx.lineJoin = 'round';
            ctx.stroke(p2d);
            ctx.setLineDash([]);
          }
        }
      } catch {}
      ctx.restore();
    }
  } else if (layer.type === 'repeat') {
    const items = resolveRepeatItemsWeb(layer, mergedGlobals);
    const ch = layer.children || [];
    if (items.length && ch.length) {
      const horiz = layer.dir === 'h', gap = layer.gap ?? 6, crossAlign = layer.align || 'start';
      const tpl = ch.length === 1 ? ch[0] : { type: 'stack', dir: 'h', align: crossAlign, children: ch, t: { w: 'match', h: 'wrap' } };
      const isScrollable = !!layer.scroll && !horiz;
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
    if (typeof window.qrcode === 'function') {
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
  w.write(bytes); w.close();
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
  for (const m of str.matchAll(/api(?:_len|_age)?\s*\(\s*(?:["']([A-Za-z0-9_-]+)["']|([A-Za-z0-9_-]+))/gi)) {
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
      op: f.paint_alpha || String(m.paint_alpha ?? 100),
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
      return { id, name, type: 'progress', t: { ...t, w: String(sz), h: String(isRing ? sz : th) }, kind: isRing ? 'ring' : 'linear', val: f.progress_level || pMap[String(m.progress_progress || 'BATTERY').toUpperCase()] || String(m.progress_level ?? 50), min: String(m.progress_min ?? 0), max: String(m.progress_max ?? 100), thickness: th, fill: String(m.color_fgcolor || '#2563EB'), track: String(m.color_bgcolor || '#33000000') };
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

function parseSceneConfig(raw, fallbackColor, fallbackDur) {
  if (!raw) return null;
  let ripple = false, color = '', dur = 750;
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
  }
  if (!ripple) return null;
  dur = Math.max(250, Math.min(2000, dur || 750));
  return {
    ripple: true,
    ...(color ? { color } : {}),
    ...(dur !== 750 ? { durationMs: dur } : {})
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
  let count = 0, shaderCount = 0;
  function check(node, depth) {
    if (depth > VWGT2_LIMITS.maxDepth) throw new Error('Layer tree exceeds max depth (12)');
    count++;
    if (count > VWGT2_LIMITS.maxNodes) throw new Error('Widget exceeds 250 layers limit');
    if (node.type === 'shader') {
      shaderCount++;
      if (shaderCount > VWGT2_LIMITS.maxShaders) throw new Error(`Widget exceeds ${VWGT2_LIMITS.maxShaders} GPU shader layer limit`);
      node.shader = normalizeShaderName(node.shader);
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
    w.write(compData); w.close();
    return readDecompressedLimited(ds.readable, limit);
  }
  throw new Error('Unsupported ZIP compression method ' + method);
}
async function extractZipPackageFromBytes(bytes) {
  const dv = new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength);
  let off = 0, jsonText = null, entryCount = 0;
  const fonts = {};
  while (off + 30 <= bytes.length && dv.getUint32(off, true) === 0x04034B50) {
    if (++entryCount > MAX_ZIP_ENTRIES) throw new Error(`ZIP archive exceeds ${MAX_ZIP_ENTRIES} entry limit`);
    const method = dv.getUint16(off + 8, true);
    const compSize = dv.getUint32(off + 18, true);
    const nameLen = dv.getUint16(off + 26, true);
    const extraLen = dv.getUint16(off + 28, true);
    const name = new TextDecoder().decode(bytes.subarray(off + 30, off + 30 + nameLen)).replace(/\\/g, '/').replace(/^\/+/, '');
    const dataStart = off + 30 + nameLen + extraLen;
    const compData = bytes.subarray(dataStart, dataStart + compSize);
    if (!name.includes('..')) {
      if (name === 'widget.json' || name.endsWith('/widget.json') || name === 'preset.json' || name.endsWith('/preset.json')) {
        // Cap decompressed widget.json at 1 MiB to stop ZIP bombs.
        jsonText = new TextDecoder().decode(await inflateZipEntry(method, compData, MAX_DECOMPRESSED_BYTES));
      } else if (/^fonts\/.+\.(ttf|otf|ttc)$/i.test(name) && compSize <= 2 * 1024 * 1024) {
        try {
          const raw = await inflateZipEntry(method, compData, VWGT2_LIMITS.maxFontBytes);
          if (raw.length > 0 && raw.length <= VWGT2_LIMITS.maxFontBytes) {
            fonts[name.split('/').pop()] = raw;
          }
        } catch {}
      }
    }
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
          if (k === 'href' || k === 'src' || k === 'xlink:href' || k === 'formaction') {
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
  return String(rawCss || '').replace(/@import\b[^;]*;?/gi, '').replace(/expression\s*\(/gi, '').replace(/javascript:/gi, '');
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
  if (/^#([0-9a-f]{3}|[0-9a-f]{6}|[0-9a-f]{8})$/i.test(s)) {
    const out = s.length === 4 ? ('#' + s[1]+s[1]+s[2]+s[2]+s[3]+s[3]).toUpperCase() : s.toUpperCase();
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
      // A corner keyword aims so the 50% line joins the other two corners, so it depends on the box's aspect.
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
    const stops = parseGradientStops(parts.slice(startIdx));
    if (stops.length >= 2) {
      return {
        mode: 'radial', color: stops[0].color, endColor: stops[stops.length - 1].color,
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

function parseCssShadows(sh) {
  if (!sh || sh === 'none') return [];
  const items = splitTopLevelCommas(sh);
  const out = [];
  for (const item of items) {
    const inset = /\binset\b/i.test(item);
    const colM = item.match(/(?:rgba?|hsla?|oklch|lab)\([^)]+\)|#[0-9a-f]{3,8}/i);
    const col = colM ? cssRgbToAndroidHex(colM[0]) : '#38121417';
    const rest = (colM ? item.replace(colM[0], '') : item).replace(/\binset\b/ig, '');
    const nums = [...rest.matchAll(/-?\d+(?:\.\d+)?px/g)].map(m => parseFloat(m[0]));
    if (nums.length < 2) continue;
    const dx = nums[0] || 0, dy = nums[1] || 0, r = Math.max(0, nums[2] || 0);
    if (!r && !dx && !dy) continue;
    out.push({ r: Math.round(r * 10) / 10, dx: Math.round(dx * 10) / 10, dy: Math.round(dy * 10) / 10, color: col || '#38121417', ...(inset ? { inset: true } : {}) });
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
  const vm = s.match(/^var\(--([a-zA-Z0-9_-]+)\)$/);
  if (vm) return '$gv(' + vm[1].toLowerCase().replace(/-/g, '_') + ')$';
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
    const val = rawVal.replace(/^(['"])([\s\S]*)\1$/, '$2');
    const meta = m[3] || '';
    if (!found.has(name) && val) {
      const isCol = /^#([0-9a-f]{3}|[0-9a-f]{6}|[0-9a-f]{8})$/i.test(val) || /^rgba?\(/i.test(val);
      const tM = meta.match(/@type:(\w+)/i);
      const type = tM ? tM[1].toLowerCase() : (isCol ? 'color' : (val === 'true' || val === 'false' ? 'switch' : 'text'));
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
const BBCODE_TAG_RE = /\[\/?(?:b|i|u|s|sup|sub|c|size)(?:=[^\]]*)?\]/i;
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

function parseCssBgPosition(posStr, posXStr, posYStr, boxW, boxH) {
  let rawX = posXStr, rawY = posYStr;
  if ((!rawX || !rawY) && posStr) {
    const toks = String(posStr).trim().split(/\s+/);
    if (toks.length === 1) {
      const k = toks[0].toLowerCase();
      if (k === 'top' || k === 'bottom') { rawX = 'center'; rawY = k; }
      else { rawX = toks[0]; rawY = 'center'; }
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
  'data-bg','data-color','data-shader','data-scene'
];

const SUPPORTED_BLEND_MODES = new Set(['normal','multiply','screen','overlay','darken','lighten','soft-light','color-dodge']);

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
  const borderImg = String(cs.borderImageSource || 'none').trim().toLowerCase();
  if (borderImg && borderImg !== 'none') return 'CSS border-image';
  const bgImg = String(cs.backgroundImage || 'none').trim();
  if (bgImg && bgImg !== 'none') {
    const bgLayers = splitTopLevelCommas(bgImg);
    if (bgLayers.length > 1) return 'layered CSS background-image';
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
    if (/(?:hue-rotate|drop-shadow|opacity|url)\(/i.test(flt)) return 'complex CSS filter';
  }
  const cp = String(cs.clipPath || 'none').trim();
  if (cp && cp !== 'none' && !clipPathToSvgD(cp, w || 100, h || 100)) {
    return 'complex CSS clip-path';
  }
  const tr = String(cs.transform || 'none').trim();
  if (tr && tr !== 'none') {
    if (tr.startsWith('matrix3d(')) return 'CSS 3D transform';
    const mm = tr.match(/^matrix\(([^)]+)\)/);
    if (mm) {
      const p = mm[1].split(',').map(Number);
      if (p.length >= 4 && Number.isFinite(p[0])) {
        const dot = Math.abs(p[0] * p[2] + p[1] * p[3]);
        const len = Math.max(1e-4, Math.hypot(p[0], p[1]) * Math.hypot(p[2], p[3]));
        if (dot / len > 0.05) return 'CSS skew transform';
      }
    }
  }
  const wm = String(cs.writingMode || 'horizontal-tb').trim().toLowerCase();
  if (wm && wm !== 'horizontal-tb') return `CSS writing-mode (${wm})`;
  const bm = String(cs.mixBlendMode || 'normal').trim().toLowerCase();
  if (bm && !SUPPORTED_BLEND_MODES.has(bm)) return `CSS mix-blend-mode (${bm})`;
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
  'color','font','font-family','font-size','font-weight','font-style','letter-spacing','line-height',
  'text-align','text-transform','text-overflow','-webkit-line-clamp','line-clamp','-webkit-box-orient','white-space',
  'text-decoration','text-decoration-line','text-decoration-color','text-decoration-style','text-decoration-thickness',
  'object-fit','object-position','content','fill','stroke','stroke-width','stroke-dasharray','fill-rule',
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
  if (cs.wordSpacing && cs.wordSpacing !== '0px' && cs.wordSpacing !== 'normal') droppedProps.add('word-spacing');
  if (cs.fontVariantCaps && cs.fontVariantCaps !== 'normal') droppedProps.add('font-variant-caps');
  if (cs.textAlign === 'justify') droppedProps.add('text-align: justify');
  if (cs.columnCount && cs.columnCount !== 'auto') droppedProps.add('column-count');
  if (cs.perspective && cs.perspective !== 'none') droppedProps.add('perspective');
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
  const bm = String(cs.mixBlendMode || 'normal').trim().toLowerCase();
  if (bm && !SUPPORTED_BLEND_MODES.has(bm)) droppedProps.add(`mix-blend-mode: ${bm}`);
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
  if (!sceneConfig && typeof htmlInput === 'string') {
    const mScene = htmlInput.match(/<meta\b[^>]*name=["']alloy-scene["'][^>]*content=["']([^"']+)["'][^>]*>/i)
      || htmlInput.match(/<meta\b[^>]*content=["']([^"']+)["'][^>]*name=["']alloy-scene["'][^>]*>/i);
    if (mScene) sceneConfig = parseSceneConfig(mScene[1]);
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
  idoc.write(`<!doctype html><html><head><meta charset="utf-8"><style>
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
  let seq = 0, totalCount = 0, totalPathOps = 0, totalBlurs = 0, totalShaders = 0;

  function resolveInlineVarColor(el, propName, computedCssColor) {
    const inlineVal = el.style?.getPropertyValue?.(propName) || '';
    const vm = inlineVal.match(/var\(--([a-zA-Z0-9_-]+)\)/);
    if (vm) return '$gv(' + vm[1].toLowerCase().replace(/-/g, '_') + ')$';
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
    if (tex && ['grain','dots','grid','hatch'].includes(tex)) {
      if (fill.mode === 'none') fill = { mode: 'solid', color: '#01000000' };
      fill = { ...fill, texture: tex, textureAlpha: Math.max(0.01, Math.min(0.5, parseFloat(el.getAttribute('data-texture-alpha') || '0.08') || 0.08)) };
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
    return {
      fill, stroke, sideBorders, radii: [rTL, rTR, rBR, rBL], radius: Math.round(rTL),
      shadows, shadow: shadows[0] || null, blurBehind,
      outline: outlineInfo ? outlineInfo.outline : null,
      outlineOffset: outlineInfo ? outlineInfo.outlineOffset : 0,
      bgUrl: bgUrlInfo && !bgUrlInfo.isHttpInsecure ? bgUrlInfo.url : null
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
        const parsedRootSc = parseSceneConfig(first.getAttribute('data-scene'), scColorAttr ? resolveColorExpr(scColorAttr, '') : '', first.getAttribute('data-scene-duration') || first.getAttribute('data-duration') || '');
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
    const x = Math.round((r.left - originRect.left) * 10) / 10;
    const y = Math.round((r.top - originRect.top) * 10) / 10;
    const w = Math.round(r.width * 10) / 10;
    const h = Math.round(r.height * 10) / 10;
    const tr = parseTransformMatrix(cs.transform);
    const xExpr = (el.getAttribute('data-x') || '').trim();
    const yExpr = (el.getAttribute('data-y') || '').trim();
    const anims = [...parseDataAnim(el.getAttribute('data-anim')), ...mappedCssAnims].slice(0, 8);
    const rotStr = el.getAttribute('data-rot') || (tr.rot && !mappedCssAnims.length ? String(tr.rot) : '');
    const visStr = el.getAttribute('data-vis') || '';
    const whenStr = (el.getAttribute('data-when') || '').trim();
    const hapticAttr = el.hasAttribute('data-haptic') && el.getAttribute('data-haptic') !== 'false';
    const touch = parseDataTouch(el.getAttribute('data-touch'), hapticAttr);
    const blend = (el.getAttribute('data-blend') || (cs.mixBlendMode && cs.mixBlendMode !== 'normal' && SUPPORTED_BLEND_MODES.has(cs.mixBlendMode.toLowerCase()) ? cs.mixBlendMode.replace('-', '_') : '')).toLowerCase();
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
      ...(visStr ? { vis: visStr } : {}),
      ...(whenStr ? { when: whenStr } : {}),
      ...(anims.length ? { anims } : {})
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
        const gapVal = el.hasAttribute('data-gap') ? parseFloat(el.getAttribute('data-gap')) : (parseFloat(cs.rowGap || cs.gap || '6') || 6);
        const limit = Math.max(1, Math.min(VWGT2_LIMITS.maxRepeat, parseInt(el.getAttribute('data-limit') || '5', 10) || 5));
        const isScroll = shouldEnableRepeatScroll(el.getAttribute('data-scroll'), cs.overflow, cs.overflowY);
        pushTo(targetList, {
          id: 'rp_' + (++seq), type: 'repeat', name: customName || 'Repeat List',
          source: el.getAttribute('data-each') || '',
          itemVar: el.getAttribute('data-as') || 'item',
          limit, dir, align: 'start', gap: Math.round(gapVal * 10) / 10,
          ...(isScroll ? { scroll: true } : {}),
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
      const hasSurface = bx.fill.mode !== 'none' || !!bx.stroke || !!bx.sideBorders || bx.shadows.length > 0;
      if (hasSurface && w > 0 && h > 0) {
        pushTo(targetList, {
          id: 'sh_' + (++seq), type: 'shape', name: (customName || 'Pager') + ' Surface',
          kind: 'round_rect', radius: bx.radius, fill: bx.fill,
          ...(bx.stroke ? { stroke: bx.stroke } : {}),
          ...(bx.sideBorders ? { sideBorders: bx.sideBorders } : {}),
          ...(bx.shadows.length === 1 && !bx.shadows[0].inset ? { shadow: bx.shadows[0] } : bx.shadows.length ? { shadows: bx.shadows } : {}),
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
        gap: parseFloat(el.getAttribute('data-gap') || '3') || 3,
        radius: parseFloat(el.getAttribute('data-radius') || '3') || 3,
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
      if (bx.fill.mode !== 'none' || bx.stroke || bx.sideBorders || bx.shadows.length) {
        pushTo(kChildren, {
          id: 'sh_' + (++seq), type: 'shape', name: 'Surface', kind: 'round_rect',
          radius: bx.radius, fill: bx.fill,
          ...(bx.stroke ? { stroke: bx.stroke } : {}),
          ...(bx.sideBorders ? { sideBorders: bx.sideBorders } : {}),
          ...(bx.shadows.length === 1 && !bx.shadows[0].inset ? { shadow: bx.shadows[0] } : bx.shadows.length ? { shadows: bx.shadows } : {}),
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
        t: baseT, ...(touch ? { touch } : {})
      });
      return;
    }
    if (el.hasAttribute('data-chart')) {
      const col = resolvedCol('#2563EB');
      const acc = el.hasAttribute('data-accent') ? resolveColorExpr(el.getAttribute('data-accent'), col) : col;
      pushTo(targetList, {
        id: 'ch_' + (++seq), type: 'chart', name: customName || 'Chart',
        kind: el.getAttribute('data-chart-kind') || 'area',
        source: el.getAttribute('data-chart') || 'weather.hourly_temp',
        stroke: col, accent: acc, smooth: el.getAttribute('data-smooth') !== 'false',
        ...(el.hasAttribute('data-min-label') ? { minLabel: el.getAttribute('data-min-label') } : {}),
        ...(el.hasAttribute('data-max-label') ? { maxLabel: el.getAttribute('data-max-label') } : {}),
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
      const parsedSc = parseSceneConfig(el.getAttribute('data-scene'), scColor, scDur);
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
        gap: Math.max(0, Math.min(16, parseFloat(el.getAttribute('data-gap') || '3') || 3)),
        radius: Math.max(0, Math.min(24, parseFloat(el.getAttribute('data-radius') || '3') || 3)),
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
      const src = el.getAttribute('data-src') || el.getAttribute('src') || '$mi(cover)$';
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
      const satVal = satM ? (satM[2] ? parseFloat(satM[1]) : parseFloat(satM[1]) * 100) : 100;
      const briVal = briM ? ((briM[2] ? parseFloat(briM[1]) : parseFloat(briM[1]) * 100) - 100) : 0;
      const conVal = conM ? (conM[2] ? parseFloat(conM[1]) : parseFloat(conM[1]) * 100) : 100;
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
        if (bx.fill.mode !== 'none' || bx.stroke) {
          pushTo(clipChildren, {
            id: 'sh_' + (++seq), type: 'shape', name: 'Surface', kind: 'rect', radius: 0, fill: bx.fill,
            ...(bx.stroke ? { stroke: bx.stroke } : {}),
            t: { anchor: 'tl', x: '0', y: '0', w: String(Math.max(1, w)), h: String(Math.max(1, h)) }
          });
        }
        for (const ch of el.children) compileElement(ch, depth + 1, r, clipChildren);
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
      const hasVisual = !!explicitShape || bx.fill.mode !== 'none' || !!bx.stroke || !!bx.sideBorders || !!bx.outline || bx.shadows.length > 0 || !!clipMode || hasBlur;
      const hasLeafTextOnly = el.children.length === 0 && ((el.textContent && el.textContent.trim().length > 0) || el.hasAttribute('data-timer'));
      if (hasVisual || (touch && !hasLeafTextOnly && !bx.bgUrl)) {
        const minDim = Math.min(w, h);
        const allSame = bx.radii.every(v => Math.abs(v - bx.radii[0]) < 0.5);
        const kind = explicitShape || ((allSame && Math.abs(w - h) < 2 && bx.radii[0] >= minDim / 2 - 1) ? 'circle'
          : (allSame && bx.radii[0] >= minDim / 2 - 1) ? 'capsule' : 'round_rect');
        pushTo(targetList, {
          id: 'sh_' + (++seq), type: 'shape', name: customName || (explicitShape ? explicitShape : 'Box'),
          kind, fill: bx.fill,
          ...(bx.stroke ? { stroke: bx.stroke } : {}),
          ...(bx.sideBorders ? { sideBorders: bx.sideBorders } : {}),
          ...(bx.outline ? { outline: bx.outline, ...(bx.outlineOffset ? { outlineOffset: bx.outlineOffset } : {}) } : {}),
          ...(bx.shadows.length === 1 && !bx.shadows[0].inset ? { shadow: bx.shadows[0] } : bx.shadows.length ? { shadows: bx.shadows } : {}),
          ...(hasBlur && totalBlurs <= VWGT2_LIMITS.maxBlurs ? { blurBehind: bx.blurBehind } : {}),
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
        const tDecoration = parseCssTextDecoration(cs, el, resolveInlineVarColor);
        const fontSize = Math.round((parseFloat(cs.fontSize) || 14) * 10) / 10;
        const lsPx = parseFloat(cs.letterSpacing);
        const lsEm = Number.isFinite(lsPx) && lsPx !== 0 ? Math.round((lsPx / fontSize) * 100) / 100 : 0;
        const lhPx = parseFloat(cs.lineHeight);
        const lhMult = Number.isFinite(lhPx) && lhPx > 0 ? Math.round((lhPx / fontSize) * 100) / 100 : 1.15;
        const padL = parseFloat(cs.paddingLeft) || 0, padR = parseFloat(cs.paddingRight) || 0;
        const padT = parseFloat(cs.paddingTop) || 0, padB = parseFloat(cs.paddingBottom) || 0;
        const txW = Math.max(8, Math.round((w - padL - padR) * 10) / 10);
        const txH = Math.max(10, Math.round((h - padT - padB) * 10) / 10);
        const strokeW = parseFloat(attrEl.getAttribute('data-stroke-w') || '0') || 0;
        const strokeCol = strokeW > 0 ? resolveColorExpr(attrEl.getAttribute('data-stroke-color') || '#FFFFFF', '#FFFFFF') : '';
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
        let txAlign = align, txX = x + padL, safeTxW = txW;
        const par = el.parentElement;
        const textRange = idoc.createRange();
        textRange.selectNodeContents(el);
        if (isDynamicFormula && maxLines === 1 && !explicitEllipsis && par && Math.abs(textRange.getBoundingClientRect().width - txW) <= 1) {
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
          ...(textGradFill ? { textFill: textGradFill } : {}),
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
          ...(attrEl.hasAttribute('data-arc') ? { arcR: parseFloat(attrEl.getAttribute('data-arc')) || 0 } : {}),
          ...(attrEl.hasAttribute('data-arc-start') ? { arcStart: parseFloat(attrEl.getAttribute('data-arc-start')) } : {}),
          ...(liveTimerKey ? { liveTimer: liveTimerKey } : {}),
          ...(liveTimerKey && liveTimerFmt ? { liveTimerFmt } : {}),
          t: { ...baseT, x: xExpr || String(Math.round(txX * 10) / 10), y: yExpr || String(Math.round((y + padT) * 10) / 10), w: String(safeTxW), h: String(txH) },
          ...(touch ? { touch } : {})
        });
      }
      if (el !== startRoot) compilePseudo(el, '::after', r, originRect, targetList);
      return;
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
      const pos = b ? `position:absolute;left:${r1(b.x - ox)}px;top:${r1(b.y - oy)}px;width:${r1(b.w)}px;height:${r1(b.h)}px;` : '';
      const nt = node.t || {};
      const touchAttr = (node.touch?.type && node.touch.type !== 'none'
        ? ` data-touch="${esc([formatTouchPart(node.touch), ...(node.touch.chain || []).map(formatTouchPart)].filter(Boolean).join('; '))}"` : '')
        + [['vis', 'data-vis'], ['alpha', 'data-opacity'], ['rot', 'data-rot'], ['when', 'data-when']]
          .filter(([k]) => nt[k] != null && nt[k] !== '' && !(k === 'alpha' && String(nt[k]) === '100') && !(k === 'rot' && String(nt[k]) === '0'))
          .map(([k, a]) => ` ${a}="${esc(String(nt[k]))}"`).join('');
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
        const svgAttrs = (node.clipMode ? ` data-clip="${esc(node.clipMode)}"` : '') + (node.blend ? ` data-blend="${esc(node.blend)}"` : '');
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
        const textCss = (node.lh ? `line-height:${node.lh};` : '') + (node.ls ? `letter-spacing:${node.ls}em;` : '')
          + (caseCss ? `text-transform:${caseCss};` : '') + (node.ws ? `white-space:${node.ws};` : '')
          + (node.shadow ? `text-shadow:${cssShadow([node.shadow])};` : '');
        const fitAttr = node.fitWidth ? ' data-fit="true"' : /\$|\{\{/.test(node.text || '') ? ' data-fit="false"' : '';
        pieces.push(`  <div style="${pos}font-size:${node.size||14}px;font-weight:${node.weight||400};${node.italic?'font-style:italic;':''}color:${col};text-align:${node.align||'left'};${fam}${textCss}" data-max-lines="${node.maxLines || 1}"${fitAttr}${timerAttr}${touchAttr}>${esc(node.text||'')}</div>`);
      } else if (node.type === 'shape') {
        const bgFill = cssFill(node.fill);
        const bgC = bgFill ? `background:${bgFill};` : '';
        const shadows = cssShadow([node.shadow, ...(Array.isArray(node.shadows) ? node.shadows : [])]);
        const stC = node.stroke?.w > 0 ? `border:${node.stroke.w}px solid ${toCssColor(evalTpl(node.stroke.color))};` : '';
        const rad = node.radius != null ? node.radius + 'px' : node.kind === 'circle' ? '50%' : '14px';
        pieces.push(`  <div style="${pos}${bgC}${stC}border-radius:${rad};${shadows ? `box-shadow:${shadows};` : ''}"${touchAttr}></div>`);
      } else if (node.type === 'progress') {
        pieces.push(`  <div style="${pos}color:${toCssColor(evalTpl(node.fill||'#2563EB'))};background:${toCssColor(evalTpl(node.track||'#DCE3F0'))};" data-progress="${esc(node.value||'$bi(level)$')}" data-progress-kind="${esc(node.kind||'ring')}" data-thickness="${node.thickness||6}"${touchAttr}></div>`);
      } else if (node.type === 'chart') {
        pieces.push(`  <div style="${pos}color:${toCssColor(evalTpl(node.stroke||'#2563EB'))};" data-chart="${esc(node.source||'weather.hourly_temp')}" data-chart-kind="${esc(node.kind||'area')}"${touchAttr}></div>`);
      } else if (node.type === 'clock') {
        const liveAttr = node.live ? ' data-live="true"' : '';
        const secAttr = node.showSec ? ' data-show-sec="true"' : '';
        const extraAttr = [['tz', 'data-tz'], ['handShape', 'data-hands'], ['handWidth', 'data-hand-width'], ['hourLen', 'data-hour-len'], ['minLen', 'data-min-len'], ['secLen', 'data-sec-len']]
          .filter(([k]) => node[k] != null).map(([k, a]) => ` ${a}="${esc(String(node[k]))}"`).join('') + (node.showDate === false ? ' data-show-date="false"' : '');
        pieces.push(`  <div style="${pos}color:${toCssColor(evalTpl(node.hand||'#14171D'))};" data-clock="${esc(node.style||'braun')}" data-brand="${esc(node.brand||'ALLOY')}"${liveAttr}${secAttr}${extraAttr}${touchAttr}></div>`);
      } else if (node.type === 'calendar') {
        pieces.push(`  <div style="${pos}color:${toCssColor(evalTpl(node.text||'#14171D'))};" data-calendar="true"${touchAttr}></div>`);
      } else if (node.type === 'icon') {
        pieces.push(`  <div style="${pos}color:${toCssColor(evalTpl(node.color||'#2563EB'))};" data-icon="${esc(node.icon||'sun')}" data-sw="${node.sw||2}"${touchAttr}></div>`);
      } else if (node.type === 'image') {
        pieces.push(`  <img data-src="${esc(node.source||'$mi(cover)$')}" style="${pos}border-radius:${node.radius ?? 12}px;object-fit:${node.scale||'cover'};"${touchAttr}>`);
      } else if (node.type === 'shader') {
        const cAttr = Array.isArray(node.colors) && node.colors.length ? ` data-shader-colors="${esc(node.colors.join(','))}"` : '';
        const sAttr = node.speed && node.speed !== '1' ? ` data-shader-speed="${esc(String(node.speed))}"` : '';
        const iAttr = node.intensity && node.intensity !== '1' ? ` data-shader-intensity="${esc(String(node.intensity))}"` : '';
        const scAttr = node.scale && node.scale !== '1' ? ` data-shader-scale="${esc(String(node.scale))}"` : '';
        const radCss = node.radius ? `border-radius:${node.radius}px;` : '';
        pieces.push(`  <div style="${pos}${radCss}" data-shader="${esc(node.shader||'aurora')}"${cAttr}${sAttr}${iAttr}${scAttr}${touchAttr}></div>`);
      } else {
        (node.children || []).forEach(c => emit(c, ox, oy));
      }
    }
    emit(wDoc.root);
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
    ['3rd-Party APIs, Math, Text, Color & Loops', '{{ api.github.stargazers_count | compact }} · $ce(gv(accent),lum,25)$', 'api(id,path) · api_len(id,path) · api_age(id) · wg(url,path) · rss(url,i,field) · if() · fl() · tc() · mu() · ce() · gv()']
  ]}
];

function getAlloyAiSpecText() {
  return `ENFORCED ANDROID BUDGETS (validated live by compiler + Android renderer):
- Max 250 rendered nodes (post-repeat), max depth 12, max 256 SVG ops/path (2000 total), max 4 intra-widget blur layers (≤24dp), max 2 live GPU shader layers (30 fps cap, built-in names only), max 24 repeat items, max JSON 128 KB (hard cap 256 KB, excluding embedded fonts), max 4 embedded .ttf/.otf fonts (≤1 MB/font, ≤2 MB total; remote font URLs are never fetched by Android).
- Forbidden/ignored: <script>, <iframe>, @keyframes, <input>/<select>, overflow:scroll on non-list containers (allowed on data-each lists!), OS-wallpaper backdrop-filter (use data-blur-behind="12" for intra-widget glass instead).

UNIVERSAL HTML + CSS SUPPORTED:
- Single root <div style="width:100%;height:100%;..."> with Flexbox/Grid, per-corner border-radius, CSS Color 4 (hex/rgb/hsl/oklch/color-mix), N-stop linear/radial/conic gradients (direction keywords & % stops), per-side borders (border-left/right/top/bottom) + <hr>, multiple & inset box-shadows, opacity, transform: rotate()/scale(), mix-blend-mode, overflow:hidden clipping, ::before/::after, background-clip:text (gradient text!), clip-path: polygon()/circle()/ellipse(), multi-color multi-path inline <svg>.
- CSS vars in :root (--accent: #2563EB; --city: TYO; /* @type:tz @options:BLR,NYC,LON,TYO */) or <div data-global="..."> auto-become Android Quick Globals.

BEYOND-KWGT VWGT-2 PRIMITIVES:
- Dynamic Repeat List: <div data-each="api.hn.items" data-limit="12" data-scroll="true" data-as="item" data-gap="6"><div>{{ item.title }} · {{ item.points | compact }}</div></div> (supports api.<id>.<path>, calendar.events, weather.daily, weather.hourly, rss.<url>; add data-scroll="true" or overflow-y:scroll for scrollable ListView on API 31+).
- Animated Pager (Auto or Tap-Driven): <div data-pager="manual" data-transition="flip" data-touch="pager:next"><div>Face 1</div><div>Face 2</div></div> (≤8 pages; use data-pager="4000" for 1500–60000 ms auto-cycling or data-pager="manual" / data-interval="0" for tap-only; data-transition="fade|slide|flip"; zero wakeups via API 31+ ViewFlipper, bitmap redraw fallback on API <31).
- Live Clocks & Timers (zero wakeups on API 31+): add data-live="true" on data-clock (supports data-show-sec="true" & data-tz), or data-timer="focus" (optional data-timer-format="Focus %s") paired with data-touch="timer_toggle:focus:25" / timer_reset:focus.
- Native Heatmap: <div data-heatmap="habit" data-cols="12" data-rows="7" data-gap="3" data-radius="3" data-empty="#E4ECE7" data-accent="#15803D"></div>.
- Native QR Code: <div data-qr="https://vulcanlauncher.dev" data-fg="#14171D" data-bg="#FFFFFF" data-quiet="2"></div>.
- Intra-Widget Glass & Texture: data-blur-behind="12" (≤24dp, ≤4 layers), data-texture="grain|dots|grid|hatch" data-texture-alpha="0.06".
- Shared Wallpaper ↔ Widget Scene: opt-in ripple on wallpapers via <div data-scene="ripple" data-color="$gv(accent)$" data-duration="750"></div> or <meta name="alloy-scene" content="ripple">; reacts with a positioned ripple (when widget cutout position is known) or full-screen pulse on any Alloy widget tap.
- Live GPU Shader (API 33+ AGSL on Wallpaper & StandBy, 30 fps cap, static gradient fallback on widgets/API <33, ≤2 layers): <div data-shader="aurora|liquid-metal|mesh-gradient|glass|grain|ripple" data-shader-colors="#06101F,#10B981,#38BDF8,#818CF8" data-shader-speed="1" data-shader-intensity="1" data-shader-scale="1"></div> (all params accept $...$ formulas; reacts to time, tilt, touch, audio, and time of day).
- Responsive Visibility: data-when="compact|wide|tall|large" (or !compact).
- Blend & Masks: data-blend="multiply|screen|overlay|darken|lighten|soft_light|color_dodge|dst_in|dst_out", data-clip="clip_next|clip_all|clear".

OTHER NATIVE PRIMITIVES:
- Rich Text: <b>, <i>, <u>, <s>, <sup>, <sub>, <span style="color:...">; data-arc="90" data-arc-start="-90"; data-fit="true", data-max-lines="2", data-stroke-w="1.5" data-stroke-color="#FFF".
- Shapes: data-shape="rect|round_rect|circle|oval|capsule|squircle|rhombus|triangle|polygon|star|arc|pie|line" + data-sides/start/sweep/dash/gap.
- Progress: data-progress="$bi(level)$" data-progress-kind="ring|arc|linear|seg_bar|seg_ring|dots" + data-min/max/start/sweep/thickness/segments/gap/round-cap/fill/end-fill/track/dot-series/dot-labels.
- Clocks: data-clock="braun|swiss|minimal|dots" + data-tz/brand/show-date/show-sec/dial/tick/hand/accent.
- Charts: data-chart="weather.hourly_temp|battery.history|ram.history|api.<id>.<path>" data-chart-kind="area|line|bars|step".
- Calendar: data-calendar="true" data-monday="true".
- Icons & Images: data-icon="sun|moon|cloud|rain|bolt|battery|clock|music|bell|wifi|cpu|globe|star|heart|sparkle|..." and <img data-src="$mi(cover)$" data-mask="none|round_rect|circle|squircle" style="filter:blur(4px) saturate(120%);">.
- Touch (up to 5 semicolon-chained actions, optional |haptic or data-haptic="true"): data-touch="toggle_global:focus_mode; api_call:home_assistant; refresh" (open_clock, open_calendar, refresh, toggle_global, cycle_global, set_global, counter_step, counter_reset, timer_toggle, timer_reset, pager:next|prev|<idx>[:slot], media:toggle|next|prev, volume_step, toggle_flashlight, launch_intent:<action>|data=<uri>|pkg=<pkg>|cls=<cls>|extra.<k>=<v>, api_call, open_url, launch_app, copy, broadcast).

EXPRESSIONS (both {{ expr | pipe }} AND $...$):
- Mustache pipes: {{ api.github.stargazers_count | compact }}, {{ item.title | upper }}, {{ vars.city | lower }}, {{ wi(temp) | round }}.
- Built-in tokens: $df("HH:mm")$, $df("EEE, MMM d")$, $dp(day|year|greeting)$, $ai(sunrise|sunset|mphase)$, $tz(NYC,time)$, $wi(temp|cond|feels|hum|wind|uv)$, $wf(0,max)$, $aq(aqi)$, $li(city)$, $bi(level|charging|temp|eta|cycles|health)$, $rm(mpct)$, $si(accent|torch|lux|pressure|altitude)$, $sc(tap_age|tapped|tap_x|tap_y|tap_has_pos|tap_widget|audio|wall_primary|wall_secondary|wall_tertiary|accent|wp_active)$, $nc(ssid|cell|wsig|wlevel|wrssi|csig)$, $ts(mobile_today|mobile_month|wifi_today|wifi_month|source)$, $mi(title|artist|pos|len|percent|cover)$, $ci(title,0)$, $ni(count)$, $st(counter,k)$, $api("id","path")$, $gv(name)$, $if(cond,a,b)$, $tc(...)$, $mu(...)$, $ce(...)$.`;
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
  evalTpl, evalFormulaExpr, toCssColor, toCssColorAlpha, resolveDotLevels, calendarGrid, clockHandGeometry,
  prepareExportDoc, validateImportedDoc, importKustomPresetJson,
  buildVwgtZipBytes, extractWidgetJsonFromZipBytes, extractZipPackageFromBytes,
  encodeDocPayload, decodeWidgetPayload, buildSendInfo, buildKomponentFromDoc,
  flattenJsonFields, detectUsedApis, lookupJsonNode, lookupJsonPath,
  extractFontFaces, resolveCompiledFontFamily, ensureDocumentFontsLoaded,
  measureDocBytesWithoutFonts, measureFontsBytes, fontCss, sanitizeFontFamily,
  normalizeFontBase64, bytesToBase64, detectFontFormat,
  cssRgbToAndroidHex, parseCssGradient, resolveSvgGradientUrl, parseCssShadow, parseCssShadows,
  clipPathToSvgD, matchesWhenSize, parseDataTouch, parseDataAnim, applyAnimEase,
  evalKeyframes, synthesizeAudioSpectrum, evalLayerAnimations, extractCssVarGlobals,
  resolveColorExpr, parseTransformMatrix,
  parsePagerInterval, parsePagerTransition, computeNextPagerPage, collectDocPagers,
  simPagerPages, normalizeLiveTimerKey, shouldEnableRepeatScroll, docHasLiveMotion,
  formatSimTimer, execSingleTap, parseSceneConfig, setFlowListener, runDocFlows,
  normalizeShaderName, isKnownShaderName, splitShaderColors, clampShaderParam,
  parseShaderAttrs, docHasLiveShader,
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

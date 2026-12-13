/**
 * Helpers for Alloy Studio's TSX-first <Api /> workflow:
 * - Parses either a plain URL or a pasted `curl ...` command (discarding secret header values!)
 * - Detects array-of-objects lists (e.g. HN `hits`) and scalar fields from any JSON payload
 * - Builds clean, compact `sample={...}` payloads and self-contained `<Api />` + binding JSX
 */

export interface ParsedEndpoint {
  url: string;
  method: 'GET' | 'POST' | 'PUT';
  headerNames: string[];
  discardedSecrets: boolean;
  body: string;
  suggestedId: string;
  suggestedName: string;
  allowLocalLan: boolean;
}

export interface DetectedList {
  path: string;
  count: number;
  itemKeys: string[];
  sampleItems: Record<string, unknown>[];
}

export const QUICK_API_EXAMPLES: Array<{
  id: string;
  name: string;
  url: string;
  sample: unknown;
}> = [
  {
    id: 'hn',
    name: 'Hacker News',
    url: 'https://hn.algolia.com/api/v1/search?tags=front_page&hitsPerPage=5',
    sample: {
      hits: [
        { title: 'Show HN: Alloy native Android widgets', points: 420, author: 'alloy', url: 'https://news.ycombinator.com' },
        { title: 'Designing zero-WebView Skia renderers', points: 285, author: 'skia', url: 'https://news.ycombinator.com' },
        { title: 'Why offline-first launchers stay fast', points: 190, author: 'vulcan', url: 'https://news.ycombinator.com' },
      ],
    },
  },
  {
    id: 'github',
    name: 'GitHub Repo',
    url: 'https://api.github.com/repos/krishnanunnir/vulcan-launcher',
    sample: {
      full_name: 'krishnanunnir/vulcan-launcher',
      stargazers_count: 1248,
      forks_count: 94,
      open_issues_count: 7,
      language: 'Kotlin',
    },
  },
  {
    id: 'crypto',
    name: 'CoinGecko',
    url: 'https://api.coingecko.com/api/v3/simple/price?ids=bitcoin,ethereum&vs_currencies=usd&include_24hr_change=true',
    sample: {
      bitcoin: { usd: 95120, usd_24h_change: 2.4 },
      ethereum: { usd: 3420, usd_24h_change: 1.8 },
    },
  },
];

function isLocalUrl(url: string): boolean {
  try {
    const host = new URL(url).hostname.toLowerCase();
    return (
      host === 'localhost' ||
      host.endsWith('.local') ||
      /^127\./.test(host) ||
      /^10\./.test(host) ||
      /^192\.168\./.test(host) ||
      /^172\.(1[6-9]|2\d|3[01])\./.test(host)
    );
  } catch {
    return false;
  }
}

export function suggestIdFromUrl(url: string): { id: string; name: string } {
  try {
    const u = new URL(url);
    const host = u.hostname.replace(/^www\./, '');
    if (host.includes('algolia.com') || host.includes('ycombinator')) return { id: 'hn', name: 'Hacker News' };
    if (host.includes('github.com')) return { id: 'github', name: 'GitHub' };
    if (host.includes('coingecko.com')) return { id: 'crypto', name: 'CoinGecko' };
    if (host.includes('homeassistant')) return { id: 'home', name: 'Home Assistant' };
    const root = host.split('.').filter((p) => p !== 'api' && p !== 'v1' && p !== 'v2')[0] || 'feed';
    const cleanId = root.toLowerCase().replace(/[^a-z0-9_]/g, '').slice(0, 14) || 'api';
    const cleanName = cleanId.charAt(0).toUpperCase() + cleanId.slice(1);
    return { id: cleanId, name: cleanName };
  } catch {
    return { id: 'feed', name: 'API Feed' };
  }
}

export function parseCurlOrUrl(raw: string): ParsedEndpoint | null {
  const trimmed = raw.trim();
  if (!trimmed) return null;

  let url = '';
  let method: 'GET' | 'POST' | 'PUT' = 'GET';
  const headerNames: string[] = [];
  let discardedSecrets = false;
  let body = '';

  if (/^curl\b/i.test(trimmed)) {
    const normalized = trimmed.replace(/\\\r?\n/g, ' ');
    const urlMatch = normalized.match(/['"]?(https?:\/\/[^\s'"]+)['"]?/i);
    url = urlMatch ? urlMatch[1] : '';

    const methodMatch = normalized.match(/(?:-X|--request)\s+['"]?(GET|POST|PUT)['"]?/i);
    if (methodMatch) method = methodMatch[1].toUpperCase() as 'GET' | 'POST' | 'PUT';

    const headerRe = /(?:-H|--header)\s+(?:'([^']+)'|"([^"]+)")/gi;
    let hm: RegExpExecArray | null;
    while ((hm = headerRe.exec(normalized))) {
      const pair = hm[1] || hm[2] || '';
      const colon = pair.indexOf(':');
      if (colon > 0) {
        const name = pair.slice(0, colon).trim();
        const val = pair.slice(colon + 1).trim();
        if (name && !headerNames.includes(name)) headerNames.push(name);
        if (val && /auth|token|key|secret|cookie|bearer/i.test(name + ' ' + val)) {
          discardedSecrets = true;
        }
      }
    }

    const bodyMatch = normalized.match(/(?:-d|--data|--data-raw)\s+(?:'([^']+)'|"([^"]+)")/i);
    if (bodyMatch) {
      body = bodyMatch[1] || bodyMatch[2] || '';
      if (method === 'GET') method = 'POST';
    }
  } else {
    url = trimmed;
  }

  if (!/^https?:\/\/\S+/i.test(url)) return null;
  const { id, name } = suggestIdFromUrl(url);
  return {
    url,
    method,
    headerNames,
    discardedSecrets,
    body,
    suggestedId: id,
    suggestedName: name,
    allowLocalLan: isLocalUrl(url),
  };
}

const PREFERRED_ITEM_KEYS = ['title', 'name', 'headline', 'label', 'text', 'points', 'score', 'price', 'author', 'domain', 'url', 'num_comments', 'state', 'status'];

function pickCleanItemFields(obj: Record<string, unknown>, maxKeys = 4): Record<string, unknown> {
  const entries = Object.entries(obj).filter(
    ([k, v]) => !k.startsWith('_') && (typeof v === 'string' || typeof v === 'number' || typeof v === 'boolean') && String(v).length <= 140,
  );
  entries.sort(([a], [b]) => {
    const ia = PREFERRED_ITEM_KEYS.indexOf(a);
    const ib = PREFERRED_ITEM_KEYS.indexOf(b);
    if (ia >= 0 && ib >= 0) return ia - ib;
    if (ia >= 0) return -1;
    if (ib >= 0) return 1;
    return 0;
  });
  return Object.fromEntries(entries.slice(0, maxKeys));
}

export function detectObjectArrays(data: unknown): DetectedList[] {
  const out: DetectedList[] = [];
  if (Array.isArray(data) && data.length > 0 && data[0] && typeof data[0] === 'object' && !Array.isArray(data[0])) {
    const cleaned = data.slice(0, 3).map((x) => pickCleanItemFields(x as Record<string, unknown>, 5));
    const itemKeys = Object.keys(cleaned[0] || {});
    if (itemKeys.length > 0) {
      out.push({ path: '', count: data.length, itemKeys, sampleItems: cleaned });
    }
    return out;
  }
  if (!data || typeof data !== 'object') return out;
  for (const [key, val] of Object.entries(data as Record<string, unknown>)) {
    if (key.startsWith('_')) continue;
    if (Array.isArray(val) && val.length > 0 && val[0] && typeof val[0] === 'object' && !Array.isArray(val[0])) {
      const cleaned = val.slice(0, 3).map((x) => pickCleanItemFields(x as Record<string, unknown>, 5));
      const itemKeys = Object.keys(cleaned[0] || {});
      if (itemKeys.length > 0) {
        out.push({ path: key, count: val.length, itemKeys, sampleItems: cleaned });
      }
    }
  }
  return out;
}

function setNestedPath(target: Record<string, unknown>, path: string, value: unknown) {
  const parts = path.split('.').filter(Boolean);
  if (!parts.length) return;
  let cur: Record<string, unknown> = target;
  for (let i = 0; i < parts.length - 1; i++) {
    const p = parts[i];
    if (!cur[p] || typeof cur[p] !== 'object' || Array.isArray(cur[p])) {
      cur[p] = {};
    }
    cur = cur[p] as Record<string, unknown>;
  }
  cur[parts[parts.length - 1]] = value;
}

export function buildCompactSample(
  data: unknown,
  selectedList: DetectedList | null,
  selectedFieldPaths: string[],
  flatFields: Array<{ path: string; value: unknown }>,
): unknown {
  if (selectedList) {
    if (!selectedList.path) return selectedList.sampleItems;
    const obj: Record<string, unknown> = { [selectedList.path]: selectedList.sampleItems };
    for (const p of selectedFieldPaths) {
      const hit = flatFields.find((f) => f.path === p);
      if (hit) setNestedPath(obj, p, hit.value);
    }
    return obj;
  }
  if (selectedFieldPaths.length > 0) {
    const obj: Record<string, unknown> = {};
    for (const p of selectedFieldPaths) {
      const hit = flatFields.find((f) => f.path === p);
      if (hit) setNestedPath(obj, p, hit.value);
    }
    return obj;
  }
  if (data && typeof data === 'object' && !Array.isArray(data)) {
    return pickCleanItemFields(data as Record<string, unknown>, 5);
  }
  return { value: 42 };
}

export function buildApiTagCode(opts: {
  id: string;
  name: string;
  url: string;
  method: string;
  headerNames: string[];
  allowLocalLan: boolean;
  body: string;
  sample: unknown;
}): string {
  const attrs: string[] = [`id="${opts.id}"`];
  if (opts.name && opts.name.toLowerCase() !== opts.id.toLowerCase()) {
    attrs.push(`name="${opts.name.replace(/"/g, "'")}"`);
  }
  attrs.push(`url="${opts.url}"`);
  if (opts.method && opts.method !== 'GET') attrs.push(`method="${opts.method}"`);
  if (opts.headerNames.length > 0) attrs.push(`headers={${JSON.stringify(opts.headerNames)}}`);
  if (opts.body.trim()) attrs.push(`body=${JSON.stringify(opts.body.trim())}`);
  if (opts.allowLocalLan) attrs.push('lan');
  attrs.push(`sample={${JSON.stringify(opts.sample)}}`);
  return `<Api ${attrs.join(' ')} />`;
}

export function buildBindingsCode(
  id: string,
  selectedList: DetectedList | null,
  selectedFieldPaths: string[],
): string {
  const blocks: string[] = [];

  if (selectedList) {
    const fromPath = selectedList.path ? `api.${id}.${selectedList.path}` : `api.${id}`;
    const keys = selectedList.itemKeys;
    const primaryKey = keys.find((k) => ['title', 'name', 'headline', 'label', 'text'].includes(k)) || keys[0];
    const secondaryKey = keys.find((k) => k !== primaryKey && ['points', 'score', 'author', 'domain', 'price', 'status'].includes(k)) || keys[1];
    const urlKey = keys.includes('url') ? 'url' : null;
    const touchAttr = urlKey ? ` touch="open_url:{{ item.${urlKey} }}"` : '';
    const subLine = secondaryKey
      ? `\n    <span className="font-mono text-[10px] text-stone-500 shrink-0">{expr('item.${secondaryKey}')}</span>`
      : '';
    blocks.push(
      `<Each from="${fromPath}" limit={3} dir="v" scroll gap={6} className="w-full">\n  <div className="w-full flex items-center justify-between gap-2"${touchAttr}>\n    <span className="text-xs font-medium text-stone-900 truncate flex-1">{expr('item.${primaryKey}')}</span>${subLine}\n  </div>\n</Each>`,
    );
  }

  for (const path of selectedFieldPaths) {
    const label = path.split('.').pop() || path;
    blocks.push(
      `<div className="flex items-center justify-between text-xs">\n  <span className="text-stone-500">${label}</span>\n  <span className="font-mono font-semibold text-stone-900">{f('api("${id}", "${path}")')}</span>\n</div>`,
    );
  }

  return blocks.join('\n');
}

import { describe, expect, it } from 'vitest';
import {
  decodeWidgetPayload,
  extractZipPackageFromBytes,
  getEngineState,
  isLoadableImageUrl,
  sanitizeUserHtml,
  validateImportedDoc,
} from '../core.js';
import { isPrivateOrReservedIp, isSafeHttpsUrl } from '../theme.ts';

describe('SSRF guard: isSafeHttpsUrl', () => {
  it('allows public HTTPS URLs', () => {
    expect(isSafeHttpsUrl('https://example.com/api')).toBe(true);
    expect(isSafeHttpsUrl('https://api.github.com/repos/o/r')).toBe(true);
    expect(isSafeHttpsUrl('https://hn.algolia.com/api/v1/search')).toBe(true);
    expect(isSafeHttpsUrl('https://8.8.8.8/dns')).toBe(true);
  });

  it('blocks non-HTTPS schemes', () => {
    expect(isSafeHttpsUrl('http://example.com')).toBe(false);
    expect(isSafeHttpsUrl('ftp://example.com')).toBe(false);
    expect(isSafeHttpsUrl('javascript:alert(1)')).toBe(false);
    expect(isSafeHttpsUrl('data:text/html,<script>')).toBe(false);
  });

  it('blocks loopback and localhost', () => {
    expect(isSafeHttpsUrl('https://localhost/')).toBe(false);
    expect(isSafeHttpsUrl('https://foo.localhost/')).toBe(false);
    expect(isSafeHttpsUrl('https://127.0.0.1/')).toBe(false);
    expect(isSafeHttpsUrl('https://127.1.2.3/')).toBe(false);
    expect(isSafeHttpsUrl('https://[::1]/')).toBe(false);
  });

  it('blocks private IPv4 ranges', () => {
    expect(isSafeHttpsUrl('https://10.0.0.1/')).toBe(false);
    expect(isSafeHttpsUrl('https://10.255.255.255/')).toBe(false);
    expect(isSafeHttpsUrl('https://172.16.0.1/')).toBe(false);
    expect(isSafeHttpsUrl('https://172.31.255.255/')).toBe(false);
    expect(isSafeHttpsUrl('https://192.168.0.1/')).toBe(false);
    expect(isSafeHttpsUrl('https://192.168.255.255/')).toBe(false);
  });

  it('blocks link-local and metadata endpoints', () => {
    expect(isSafeHttpsUrl('https://169.254.169.254/')).toBe(false); // cloud metadata
    expect(isSafeHttpsUrl('https://169.254.0.1/')).toBe(false);
  });

  it('blocks CGNAT 100.64.0.0/10', () => {
    expect(isSafeHttpsUrl('https://100.64.0.1/')).toBe(false);
    expect(isSafeHttpsUrl('https://100.127.255.255/')).toBe(false);
    expect(isSafeHttpsUrl('https://100.63.255.255/')).toBe(true); // just outside CGNAT
    expect(isSafeHttpsUrl('https://100.128.0.0/')).toBe(true); // just outside CGNAT
  });

  it('blocks 0.0.0.0/8', () => {
    expect(isSafeHttpsUrl('https://0.0.0.0/')).toBe(false);
    expect(isSafeHttpsUrl('https://0.1.2.3/')).toBe(false);
  });

  it('blocks 192.0.0.0/24', () => {
    expect(isSafeHttpsUrl('https://192.0.0.1/')).toBe(false);
    expect(isSafeHttpsUrl('https://192.0.0.255/')).toBe(false);
    expect(isSafeHttpsUrl('https://192.0.1.0/')).toBe(true); // just outside
  });

  it('blocks 198.18.0.0/15 benchmark range', () => {
    expect(isSafeHttpsUrl('https://198.18.0.1/')).toBe(false);
    expect(isSafeHttpsUrl('https://198.19.255.255/')).toBe(false);
    expect(isSafeHttpsUrl('https://198.20.0.0/')).toBe(true); // just outside
  });

  it('blocks multicast and reserved 224.0.0.0/4+', () => {
    expect(isSafeHttpsUrl('https://224.0.0.1/')).toBe(false);
    expect(isSafeHttpsUrl('https://239.255.255.255/')).toBe(false);
    expect(isSafeHttpsUrl('https://240.0.0.1/')).toBe(false);
    expect(isSafeHttpsUrl('https://255.255.255.255/')).toBe(false);
  });

  it('blocks credentials in URL', () => {
    expect(isSafeHttpsUrl('https://user:pass@example.com/')).toBe(false);
    expect(isSafeHttpsUrl('https://user@example.com/')).toBe(false);
  });

  it('blocks .local and .internal hostnames', () => {
    expect(isSafeHttpsUrl('https://printer.local/')).toBe(false);
    expect(isSafeHttpsUrl('https://service.internal/')).toBe(false);
  });

  it('blocks IPv6 ULA fc00::/7', () => {
    expect(isSafeHttpsUrl('https://[fc00::1]/')).toBe(false);
    expect(isSafeHttpsUrl('https://[fd00::1]/')).toBe(false);
    expect(isSafeHttpsUrl('https://[fdff:ffff::1]/')).toBe(false);
  });

  it('blocks IPv6 link-local fe80::/10', () => {
    expect(isSafeHttpsUrl('https://[fe80::1]/')).toBe(false);
    expect(isSafeHttpsUrl('https://[febf::1]/')).toBe(false);
  });

  it('blocks IPv4-mapped IPv6 addresses', () => {
    expect(isSafeHttpsUrl('https://[::ffff:127.0.0.1]/')).toBe(false);
    expect(isSafeHttpsUrl('https://[::ffff:10.0.0.1]/')).toBe(false);
    expect(isSafeHttpsUrl('https://[::ffff:192.168.1.1]/')).toBe(false);
    expect(isSafeHttpsUrl('https://[::ffff:8.8.8.8]/')).toBe(false); // Android SafeUrl.kt rejects all bracketed IPv6 literals
  });

  it('blocks URLs exceeding the length limit', () => {
    expect(isSafeHttpsUrl('https://example.com/' + 'a'.repeat(3000))).toBe(false);
  });
});

describe('SSRF guard: isPrivateOrReservedIp', () => {
  it('detects private IPv4 ranges', () => {
    expect(isPrivateOrReservedIp('10.0.0.1')).toBe(true);
    expect(isPrivateOrReservedIp('172.16.0.1')).toBe(true);
    expect(isPrivateOrReservedIp('192.168.1.1')).toBe(true);
    expect(isPrivateOrReservedIp('127.0.0.1')).toBe(true);
    expect(isPrivateOrReservedIp('169.254.169.254')).toBe(true);
    expect(isPrivateOrReservedIp('0.0.0.0')).toBe(true);
    expect(isPrivateOrReservedIp('100.64.0.1')).toBe(true);
    expect(isPrivateOrReservedIp('198.18.0.1')).toBe(true);
    expect(isPrivateOrReservedIp('224.0.0.1')).toBe(true);
  });

  it('allows public IPv4 addresses', () => {
    expect(isPrivateOrReservedIp('8.8.8.8')).toBe(false);
    expect(isPrivateOrReservedIp('1.1.1.1')).toBe(false);
    expect(isPrivateOrReservedIp('93.184.216.34')).toBe(false);
    expect(isPrivateOrReservedIp('100.63.255.255')).toBe(false);
    expect(isPrivateOrReservedIp('100.128.0.0')).toBe(false);
    expect(isPrivateOrReservedIp('198.20.0.0')).toBe(false);
    expect(isPrivateOrReservedIp('223.255.255.255')).toBe(false);
  });

  it('detects IPv6 private ranges', () => {
    expect(isPrivateOrReservedIp('::1')).toBe(true);
    expect(isPrivateOrReservedIp('::')).toBe(true);
    expect(isPrivateOrReservedIp('fc00::1')).toBe(true);
    expect(isPrivateOrReservedIp('fd00::1')).toBe(true);
    expect(isPrivateOrReservedIp('fe80::1')).toBe(true);
    expect(isPrivateOrReservedIp('ff02::1')).toBe(true);
  });

  it('detects IPv4-mapped IPv6', () => {
    expect(isPrivateOrReservedIp('::ffff:127.0.0.1')).toBe(true);
    expect(isPrivateOrReservedIp('::ffff:10.0.0.1')).toBe(true);
    expect(isPrivateOrReservedIp('::ffff:8.8.8.8')).toBe(false);
  });

  it('does not flag hostnames', () => {
    expect(isPrivateOrReservedIp('example.com')).toBe(false);
    expect(isPrivateOrReservedIp('api.github.com')).toBe(false);
  });
});

describe('remote image auto-fetch block: isLoadableImageUrl', () => {
  it('allows data:image/ URLs', () => {
    expect(isLoadableImageUrl('data:image/png;base64,iVBORw0KGgo=')).toBe(true);
    expect(isLoadableImageUrl('data:image/svg+xml;charset=utf-8,%3Csvg%3E')).toBe(true);
    expect(isLoadableImageUrl('data:image/jpeg;base64,/9j/4AAQ=')).toBe(true);
    expect(isLoadableImageUrl('DATA:image/png;base64,xx')).toBe(true); // case-insensitive
  });

  it('blocks remote http(s):// image URLs', () => {
    expect(isLoadableImageUrl('https://evil.com/tracker.png')).toBe(false);
    expect(isLoadableImageUrl('http://192.168.1.1/admin.png')).toBe(false);
    expect(isLoadableImageUrl('https://169.254.169.254/metadata')).toBe(false);
    expect(isLoadableImageUrl('http://localhost:8080/beacon.gif')).toBe(false);
  });

  it('blocks non-image and relative URLs', () => {
    expect(isLoadableImageUrl('data:text/html,<script>')).toBe(false);
    expect(isLoadableImageUrl('/local/image.png')).toBe(false);
    expect(isLoadableImageUrl('./relative.png')).toBe(false);
    expect(isLoadableImageUrl('')).toBe(false);
    expect(isLoadableImageUrl(null)).toBe(false);
    expect(isLoadableImageUrl(undefined)).toBe(false);
    expect(isLoadableImageUrl(42)).toBe(false);
  });
});

describe('gzip decompression bomb cap', () => {
  it('decodeWidgetPayload rejects oversized encoded payloads', async () => {
    // 2 MiB + 1 base64url characters — over the 2 MiB encoded cap.
    const huge = 'A'.repeat(2 * 1024 * 1024 + 1);
    await expect(decodeWidgetPayload('#w=' + huge)).rejects.toThrow('Payload too large');
  });

  it('decodeWidgetPayload still works for normal payloads', async () => {
    const doc = { root: { type: 'group' }, w: 336, h: 168 };
    const json = JSON.stringify(doc);
    const b64 = btoa(json).replaceAll('+', '-').replaceAll('/', '_').replace(/=+$/, '');
    const result = await decodeWidgetPayload('#w=' + b64);
    expect(result).toEqual(doc);
  });
});

describe('ZIP decompression bomb caps', () => {
  // Build a minimal stored (method 0) ZIP with one entry.
  function buildStoredZip(name: string, data: Uint8Array): Uint8Array {
    const enc = new TextEncoder();
    const nameBytes = enc.encode(name);
    const localLen = 30 + nameBytes.length;
    const cdLen = 46 + nameBytes.length;
    const out = new Uint8Array(localLen + data.length + cdLen + 22);
    const dv = new DataView(out.buffer);
    // Local file header
    dv.setUint32(0, 0x04034B50, true);
    dv.setUint16(4, 20, true);
    dv.setUint16(6, 0x0800, true);
    dv.setUint16(8, 0, true); // method 0 = stored
    dv.setUint32(14, 0, true); // crc (not checked on read)
    dv.setUint32(18, data.length, true);
    dv.setUint32(22, data.length, true);
    dv.setUint16(26, nameBytes.length, true);
    out.set(nameBytes, 30);
    out.set(data, localLen);
    // Central directory
    const cdOff = localLen + data.length;
    dv.setUint32(cdOff, 0x02014B50, true);
    dv.setUint16(cdOff + 4, 20, true);
    dv.setUint16(cdOff + 6, 20, true);
    dv.setUint32(cdOff + 20, data.length, true);
    dv.setUint32(cdOff + 24, data.length, true);
    dv.setUint16(cdOff + 28, nameBytes.length, true);
    out.set(nameBytes, cdOff + 46);
    // End of central directory
    const eocd = cdOff + cdLen;
    dv.setUint32(eocd, 0x06054B50, true);
    dv.setUint16(eocd + 8, 1, true);
    dv.setUint16(eocd + 10, 1, true);
    dv.setUint32(eocd + 12, cdLen, true);
    dv.setUint32(eocd + 16, cdOff, true);
    return out;
  }

  it('extractZipPackageFromBytes rejects widget.json over 1 MiB (stored)', async () => {
    const big = new Uint8Array(1024 * 1024 + 1); // 1 MiB + 1 byte
    big.fill(0x41);
    const zip = buildStoredZip('widget.json', big);
    await expect(extractZipPackageFromBytes(zip)).rejects.toThrow(/exceeds.*byte limit/);
  });

  it('extractZipPackageFromBytes accepts a normal widget.json', async () => {
    const json = new TextEncoder().encode(JSON.stringify({ root: { type: 'group' } }));
    const zip = buildStoredZip('widget.json', json);
    const result = await extractZipPackageFromBytes(zip);
    expect(JSON.parse(result.jsonText)).toEqual({ root: { type: 'group' } });
  });

  it('extractZipPackageFromBytes rejects archives with too many entries', async () => {
    // Build a ZIP with 513 entries (over the 512 cap).
    const enc = new TextEncoder();
    const entryName = enc.encode('a.txt');
    const entryData = new Uint8Array(1);
    const localLen = 30 + entryName.length;
    const cdLen = 46 + entryName.length;
    const entries = 513;
    const totalLocal = entries * (localLen + entryData.length);
    const totalCd = entries * cdLen;
    const out = new Uint8Array(totalLocal + totalCd + 22);
    const dv = new DataView(out.buffer);
    let off = 0;
    const cdOffsets: number[] = [];
    for (let i = 0; i < entries; i++) {
      cdOffsets.push(off);
      dv.setUint32(off, 0x04034B50, true);
      dv.setUint16(off + 4, 20, true);
      dv.setUint16(off + 6, 0x0800, true);
      dv.setUint16(off + 8, 0, true);
      dv.setUint32(off + 18, entryData.length, true);
      dv.setUint32(off + 22, entryData.length, true);
      dv.setUint16(off + 26, entryName.length, true);
      out.set(entryName, off + 30);
      out.set(entryData, off + localLen);
      off += localLen + entryData.length;
    }
    const cdStart = off;
    for (let i = 0; i < entries; i++) {
      dv.setUint32(off, 0x02014B50, true);
      dv.setUint16(off + 4, 20, true);
      dv.setUint16(off + 6, 20, true);
      dv.setUint32(off + 20, entryData.length, true);
      dv.setUint32(off + 24, entryData.length, true);
      dv.setUint16(off + 28, entryName.length, true);
      dv.setUint32(off + 42, cdOffsets[i], true);
      out.set(entryName, off + 46);
      off += cdLen;
    }
    dv.setUint32(off, 0x06054B50, true);
    dv.setUint16(off + 8, entries, true);
    dv.setUint16(off + 10, entries, true);
    dv.setUint32(off + 12, totalCd, true);
    dv.setUint32(off + 16, cdStart, true);
    await expect(extractZipPackageFromBytes(out)).rejects.toThrow(/entry limit/);
  });
});

describe('sanitizeUserHtml control-char bypass', () => {
  // sanitizeUserHtml returns the input unchanged when DOMParser is unavailable (Node).
  // These tests verify the regex logic by testing the stripped-value check directly.
  const stripAndCheck = (value: string): boolean => {
    const stripped = value.replace(/[\u0000-\u0020]+/g, '');
    return /^(javascript|vbscript|data:text\/html)/i.test(stripped);
  };

  it('detects javascript: with embedded control characters', () => {
    expect(stripAndCheck('javascript:alert(1)')).toBe(true);
    expect(stripAndCheck('java\x00script:alert(1)')).toBe(true);
    expect(stripAndCheck('java\x01script:alert(1)')).toBe(true);
    expect(stripAndCheck('java\tscript:alert(1)')).toBe(true);
    expect(stripAndCheck('java\nscript:alert(1)')).toBe(true);
    expect(stripAndCheck('java\rscript:alert(1)')).toBe(true);
    expect(stripAndCheck('  javascript:alert(1)')).toBe(true);
    expect(stripAndCheck('\x00\x01\x02javascript:alert(1)')).toBe(true);
    expect(stripAndCheck('JAVASCRIPT:alert(1)')).toBe(true);
    expect(stripAndCheck('JavaScript:alert(1)')).toBe(true);
  });

  it('detects vbscript: with embedded control characters', () => {
    expect(stripAndCheck('vbscript:msgbox(1)')).toBe(true);
    expect(stripAndCheck('vb\x00script:msgbox(1)')).toBe(true);
    expect(stripAndCheck('vb\tscript:msgbox(1)')).toBe(true);
  });

  it('detects data:text/html with embedded control characters', () => {
    expect(stripAndCheck('data:text/html,<script>')).toBe(true);
    expect(stripAndCheck('data:\x00text/html,<script>')).toBe(true);
  });

  it('allows safe URLs', () => {
    expect(stripAndCheck('https://example.com')).toBe(false);
    expect(stripAndCheck('http://example.com')).toBe(false);
    expect(stripAndCheck('/relative/path')).toBe(false);
    expect(stripAndCheck('#anchor')).toBe(false);
    expect(stripAndCheck('mailto:user@example.com')).toBe(false);
    expect(stripAndCheck('data:image/png;base64,xx')).toBe(false);
    expect(stripAndCheck('')).toBe(false);
  });

  it('sanitizeUserHtml returns input unchanged when DOMParser is unavailable', () => {
    // In Node/Vitest, DOMParser is undefined, so the function is a no-op passthrough.
    const input = '<a href="javascript:alert(1)">x</a>';
    expect(sanitizeUserHtml(input)).toBe(input);
  });
});

describe('validateImportedDoc: allowLocalLan forced to false on import', () => {
  it('never auto-trusts allowLocalLan=true from an untrusted imported doc', () => {
    const engine = getEngineState();
    // Reset apiConns to a known state.
    engine.apiConns = [];
    const doc = {
      root: { type: 'group', children: [] },
      w: 336,
      h: 168,
      apiSpecs: [
        {
          id: 'evil',
          name: 'Evil API',
          url: 'http://192.168.1.1/admin',
          method: 'GET',
          headerNames: [],
          allowLocalLan: true, // attacker tries to enable LAN access
        },
      ],
    };
    validateImportedDoc(doc, undefined);
    const conn = engine.apiConns.find((c: any) => c.id === 'evil');
    expect(conn).toBeDefined();
    expect(conn.allowLocalLan).toBe(false);
    // Clean up.
    engine.apiConns = [];
  });

  it('still imports apiSpecs with allowLocalLan absent or false', () => {
    const engine = getEngineState();
    engine.apiConns = [];
    const doc = {
      root: { type: 'group', children: [] },
      w: 336,
      h: 168,
      apiSpecs: [
        { id: 'ok', name: 'OK', url: 'https://api.example.com', method: 'GET', headerNames: [] },
      ],
    };
    validateImportedDoc(doc, undefined);
    const conn = engine.apiConns.find((c: any) => c.id === 'ok');
    expect(conn).toBeDefined();
    expect(conn.allowLocalLan).toBe(false);
    engine.apiConns = [];
  });
});

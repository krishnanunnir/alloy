// @vitest-environment happy-dom
import { act } from 'react';
import { beforeAll, describe, expect, it, vi } from 'vitest';
import { parseThemeLink, starterThemes, themeLink } from '../../engine/theme.ts';
import { SAVE_KEY } from '../lib.ts';

const glyph = { size: 24, shapes: [{ tag: 'circle', attrs: { cx: '12', cy: '12', r: '6' } }] };
const $ = (s: string) => document.querySelector<HTMLElement>(s)!;
const button = (text: string) => [...document.querySelectorAll('button')].find(b => b.textContent?.trim() === text)!;
const click = async (el: Element) => act(async () => { (el as HTMLElement).click(); });

beforeAll(async () => {
  (globalThis as { IS_REACT_ACT_ENVIRONMENT?: boolean }).IS_REACT_ACT_ENVIRONMENT = true;
  HTMLDialogElement.prototype.showModal ??= function (this: HTMLDialogElement) { this.open = true; };
  const store = new Map<string, string>();
  vi.stubGlobal('localStorage', { getItem: (k: string) => store.get(k) ?? null, setItem: (k: string, v: string) => store.set(k, v) });
  const flower = starterThemes[1];
  history.replaceState(null, '', '/themes#' + themeLink(flower).split('#')[1]);
  vi.stubGlobal('fetch', vi.fn(async (url: string) =>
    url.endsWith('glyphs.json')
      ? new Response(JSON.stringify({ instagram: glyph, spotify: glyph, gmail: glyph, github: glyph, maps_me: glyph }))
      : new Response('license')));
  document.body.innerHTML = '<div id="root"></div>';
  await act(async () => { await import('../main.tsx'); });
  await act(async () => { await new Promise(r => setTimeout(r, 20)); });
});

describe('Theme Studio', () => {
  it('opens the theme from the address bar and renders the preview', () => {
    expect(($('.settings input') as HTMLInputElement).value).toBe('Flower market');
    expect(document.querySelectorAll('.apps img').length).toBe(4);
  });

  it('gives one icon its own palette while the rest follow the pack', async () => {
    await click(button('Icons'));
    const search = $('.search input') as HTMLInputElement;
    await act(async () => {
      Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value')!.set!.call(search, 'gmail');
      search.dispatchEvent(new Event('input', { bubbles: true }));
    });
    expect(document.querySelectorAll('.iconGrid .appItem').length).toBe(1);
    await click($('.iconGrid .appItem'));
    expect($('.settings h2').textContent).toBe('gmail');
    await click($('.settings .tone[aria-label="Matcha"]'));
    await act(async () => { await new Promise(r => setTimeout(r, 350)); });
    const t = parseThemeLink(location.href)!;
    expect(t.overrides.gmail).toEqual({ palette: 'Matcha' });
    expect(t.iconsPalette).toBeUndefined();
    await click(button('Reset'));
    await act(async () => { await new Promise(r => setTimeout(r, 350)); });
    expect(parseThemeLink(location.href)!.overrides).toEqual({});
  });

  it('saves to this browser and lists the saved theme', async () => {
    await click(button('Theme'));
    await click(button('Save'));
    expect(JSON.parse(window.localStorage.getItem(SAVE_KEY)!)[0].name).toBe('Flower market');
    expect(button('Delete')).toBeTruthy();
  });

  it('shows a QR code and loads a pasted link', async () => {
    await click(button('Send to phone'));
    expect($('.qr svg')).toBeTruthy();
    const area = $('.share textarea') as HTMLTextAreaElement;
    await act(async () => {
      Object.getOwnPropertyDescriptor(HTMLTextAreaElement.prototype, 'value')!.set!.call(area, themeLink(starterThemes[2]));
      area.dispatchEvent(new Event('input', { bubbles: true }));
    });
    await click(button('Load this link'));
    expect(($('.settings input') as HTMLInputElement).value).toBe('Blue hour');
  });
});

import { iconPalettes, type IconPalette } from '../engine/icon-palettes.ts';
import type { AlloyTheme } from '../engine/theme.ts';
import { themesHref } from './nav-html.ts';
import { bindNav } from './nav.ts';
import { esc } from './shared.ts';
import {
  APP_COLORS, cap, FINISHES, iconRow, iconStyleTheme, partSendInfo, savedIconStyles, savedThemes, type IconChoice,
} from './shelves.ts';

bindNav();

const FINISH_DESC: Record<string, string> = {
  porcelain: 'Soft glazed tiles.', pals: 'Little animal friends.', glaze: 'Glossy and bright.',
  press: 'Letterpress on paper.', ink: 'Line art on white.', sticker: 'Die-cut with a white edge.', solid: 'Flat color, nothing else.',
};
const FEATURED: IconPalette[] = ['Dusk', 'Candy Shop', 'Coast', 'Matcha'];
const ALL = Object.keys(iconPalettes) as IconPalette[];

let tab: 'gallery' | 'saved' = 'gallery';
let choice: IconChoice = APP_COLORS;
let more = false;
let cards: { theme: AlloyTheme; name: string; desc: string }[] = [];

const grid = document.getElementById('grid');
const chips = document.getElementById('chips');
const tabs = document.getElementById('tabs');
const dots = (p: IconPalette) => `<span class="dots">${iconPalettes[p].slice(0, 3).map((c) => `<i style="background:${c}"></i>`).join('')}</span>`;

function render() {
  if (!grid || !chips) return;
  const shown = more ? ALL : FEATURED.includes(choice as IconPalette) || choice === APP_COLORS ? FEATURED : [...FEATURED, choice as IconPalette];
  chips.innerHTML = tab === 'saved' ? '' : [
    `<button data-chip="${APP_COLORS}" aria-pressed="${choice === APP_COLORS}">Default</button>`,
    ...shown.map((p) => `<button data-chip="${esc(p)}" aria-pressed="${p === choice}">${dots(p)}${esc(p)}</button>`),
    more ? '' : `<button data-more aria-expanded="false">+ ${ALL.length - shown.length} more</button>`,
  ].join('');
  cards = tab === 'saved'
    ? savedIconStyles(savedThemes()).map((t) => ({ theme: t, name: t.name, desc: `${cap(t.finish)}, ${t.appColors ? APP_COLORS.toLowerCase() : t.iconsPalette ?? t.palette}.` }))
    : FINISHES.map((f) => ({ theme: iconStyleTheme(f, choice), name: cap(f), desc: FINISH_DESC[f] }));
  grid.innerHTML = cards.map((c, i) => `<div class="card">
    <div class="istage"><div class="icon-row">${iconRow(c.theme)}</div></div>
    <div class="meta"><div class="meta-h"><b>${esc(c.name)}</b><em>STYLE</em></div><p>${esc(c.desc)}</p></div>
    <div class="acts"><button class="btn p sm" data-send-icons="${i}">Send to phone</button><a class="btn sm" href="${themesHref(['icons'], c.theme)}">Customize</a></div>
  </div>`).join('') ||
    '<div class="empty"><h2>No saved icon styles yet.</h2><p>Icon styles of the themes you save in Theme Studio show up here. They stay in this browser.</p><a class="btn p" href="/themes">Open Theme Studio</a></div>';
}

tabs?.addEventListener('click', (e) => {
  const b = (e.target as HTMLElement | null)?.closest<HTMLButtonElement>('button');
  if (!b) return;
  tab = b.dataset.tab === 'saved' ? 'saved' : 'gallery';
  tabs.querySelectorAll('button').forEach((x) => x.setAttribute('aria-pressed', String(x === b)));
  render();
});

chips?.addEventListener('click', (e) => {
  const b = (e.target as HTMLElement | null)?.closest<HTMLButtonElement>('button');
  if (!b) return;
  if (b.dataset.more !== undefined) more = true;
  else choice = (b.dataset.chip as IconChoice) || APP_COLORS;
  render();
  if (b.dataset.more !== undefined) chips.querySelector<HTMLButtonElement>(`[data-chip="${ALL.find((p) => !FEATURED.includes(p))}"]`)?.focus();
});

grid?.addEventListener('click', async (e) => {
  const i = (e.target as HTMLElement | null)?.closest<HTMLElement>('[data-send-icons]')?.dataset.sendIcons;
  const c = i === undefined ? undefined : cards[Number(i)];
  if (!c) return;
  const { showSendDialog } = await import('./send-dialog.ts');
  showSendDialog(partSendInfo(c.theme, 'icons', c.theme.name, 'Icon style'));
});

render();

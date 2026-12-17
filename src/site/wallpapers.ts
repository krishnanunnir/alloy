import { themeWallpaper } from '../engine/theme.ts';
import { themesHref } from './nav-html.ts';
import { bindNav } from './nav.ts';
import { bindSiteInteractions, esc, listWidgets, paintWidgetsSoon, removeSavedWidget } from './shared.ts';
import {
  chipsFor, filterChip, galleryWallpapers, partSendInfo, savedThemes, savedWallpapers, svgUri, wallKind, type WallItem,
} from './shelves.ts';

bindNav();
bindSiteInteractions();

const gallery = galleryWallpapers();
const loadSaved = () => savedWallpapers(listWidgets().filter((w) => w.mine), savedThemes());
let saved = loadSaved();
let tab: 'gallery' | 'saved' = 'gallery';
let chip = 'All';

const grid = document.getElementById('grid');
const chips = document.getElementById('chips');
const tabs = document.getElementById('tabs');

function card(w: WallItem, i: number): string {
  const id = encodeURIComponent(w.id);
  const img = w.theme
    ? `<img class="wimg" src="${svgUri(themeWallpaper(w.theme))}" alt="${esc(w.name)}">`
    : w.mine
      ? `<div class="wimg"><canvas data-widget="${esc(w.id)}" data-pad="0" role="img" aria-label="${esc(w.name)}"></canvas></div>`
      : `<img class="wimg" src="widget-thumbs/${id}.webp" width="360" height="780"${i < 5 ? '' : ' loading="lazy"'} decoding="async" alt="${esc(w.name)}">`;
  const rm = w.mine && w.live ? `<button class="rm" data-remove="${esc(w.id)}">Remove</button>` : '';
  const send = w.live ? `data-send="${esc(w.id)}"` : `data-send-still="${esc(w.id)}"`;
  const edit = w.theme ? themesHref(['wallpaper'], w.theme) : `/studio#preset=${id}`;
  return `<div class="card wall">${img}
    <div class="meta"><div class="meta-h"><b>${esc(w.name)}</b><em class="${w.live ? 'live' : ''}">${w.live ? 'LIVE' : 'STILL'}</em>${rm}</div>${w.desc ? `<p>${esc(w.desc)}</p>` : ''}</div>
    <div class="acts"><button class="btn p sm" ${send} aria-label="Send ${esc(w.name)} to phone">Send</button><a class="btn sm" href="${edit}" aria-label="Edit ${esc(w.name)}">Edit</a></div></div>`;
}

function render() {
  if (!grid || !chips) return;
  const inTab = tab === 'saved' ? saved : gallery;
  const counts = chipsFor(inTab, wallKind);
  if (!counts.some((c) => c.label === chip)) chip = 'All';
  chips.innerHTML = counts.length > 2
    ? counts.map((c) => `<button data-chip="${c.label}" aria-pressed="${c.label === chip}">${c.label} <span>${c.count}</span></button>`).join('')
    : '';
  grid.innerHTML = filterChip(inTab, wallKind, chip).map(card).join('') ||
    '<div class="empty"><h2>No saved wallpapers yet.</h2><p>Live wallpapers you save in Studio and the wallpapers of themes you save in Theme Studio show up here. They stay in this browser.</p></div>';
  paintWidgetsSoon();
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
  chip = b.dataset.chip || 'All';
  render();
});

grid?.addEventListener('click', async (e) => {
  const el = e.target as HTMLElement | null;
  const rm = el?.closest<HTMLElement>('[data-remove]')?.dataset.remove;
  if (rm && removeSavedWidget(rm)) {
    saved = loadSaved();
    render();
    return;
  }
  const still = el?.closest<HTMLElement>('[data-send-still]')?.dataset.sendStill;
  const w = [...gallery, ...saved].find((x) => x.id === still);
  if (!w?.theme) return;
  const { showSendDialog } = await import('./send-dialog.ts');
  showSendDialog(partSendInfo(w.theme, 'wallpaper', w.name, 'Still wallpaper'));
});

render();

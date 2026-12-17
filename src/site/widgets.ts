import { bindNav } from './nav.ts';
import {
  bindSiteInteractions,
  cardHtml,
  listWidgets,
  paintWidgetsSoon,
  removeSavedWidget,
  type GalleryCardItem,
} from './shared.ts';
import { chipsFor, filterChip, isWallpaper } from './shelves.ts';

bindNav();
bindSiteInteractions();

// Live wallpapers have their own shelf on /wallpapers.
const load = () => listWidgets().filter((w) => !isWallpaper(w));
let widgets: GalleryCardItem[] = load();
let tab: 'gallery' | 'saved' = 'gallery';
let size = 'All';
const bySize = (w: GalleryCardItem) => w.size;

const grid = document.getElementById('grid');
const chips = document.getElementById('chips');
const tabs = document.getElementById('tabs');

function render() {
  if (!grid || !chips) return;
  const inTab = widgets.filter((w) => w.mine === (tab === 'saved'));
  const sizes = chipsFor(inTab, bySize);
  if (!sizes.some((c) => c.label === size)) size = 'All';
  chips.innerHTML = sizes.length > 2
    ? sizes.map((c) => `<button data-chip="${c.label}" aria-pressed="${c.label === size}">${c.label}${c.label === 'All' ? ` <span>${c.count}</span>` : ''}</button>`).join('')
    : '';
  const shown = filterChip(inTab, bySize, size);
  grid.innerHTML =
    shown.map((w, i) => cardHtml(w, true, { eager: i < 6 })).join('') ||
    (tab === 'saved'
      ? '<div class="empty"><h2>No saved widgets yet.</h2><p>Open a widget in Studio, change it, and press Save. It shows up here. Saved widgets stay in this browser.</p><a class="btn p" href="/studio#new=widget">New widget</a></div>'
      : '');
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
  size = b.dataset.chip || 'All';
  render();
});

grid?.addEventListener('click', (e) => {
  const b = (e.target as HTMLElement | null)?.closest<HTMLElement>('[data-remove]');
  if (!b || !b.dataset.remove) return;
  if (removeSavedWidget(b.dataset.remove)) {
    widgets = load();
    render();
  }
});

render();

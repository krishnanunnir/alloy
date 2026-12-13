import {
  bindSiteInteractions,
  cardHtml,
  listWidgets,
  paintWidgetsSoon,
  removeSavedWidget,
  type GalleryCardItem,
} from './shared.ts';

bindSiteInteractions();

let widgets: GalleryCardItem[] = listWidgets();
let tab: 'all' | 'mine' = 'all';
let size = 'All';

const grid = document.getElementById('grid');
const chips = document.getElementById('chips');
const tabs = document.getElementById('tabs');

function render() {
  if (!grid || !chips) return;
  const inTab = widgets.filter((w) => w.mine === (tab === 'mine'));
  const sizes = ['All', ...new Set(inTab.map((w) => w.size))];
  if (!sizes.includes(size)) size = 'All';
  chips.innerHTML = sizes.length > 2
    ? sizes.map((s) => `<button aria-pressed="${s === size}">${s}</button>`).join('')
    : '';
  const shown = inTab.filter((w) => size === 'All' || w.size === size);
  grid.innerHTML =
    shown.map((w, i) => cardHtml(w, true, { eager: i < 6 })).join('') ||
    (tab === 'mine'
      ? '<div class="empty"><h2>Nothing saved yet.</h2><p>Open a widget in Studio, change it, and press Save. It will show up here. Saved widgets are kept in this browser.</p><a class="btn p" href="studio.html">Open Studio</a></div>'
      : '');
  paintWidgetsSoon();
}

tabs?.addEventListener('click', (e) => {
  const b = (e.target as HTMLElement | null)?.closest<HTMLButtonElement>('button');
  if (!b) return;
  tab = b.dataset.tab === 'mine' ? 'mine' : 'all';
  tabs.querySelectorAll('button').forEach((x) => x.setAttribute('aria-pressed', String(x === b)));
  render();
});

chips?.addEventListener('click', (e) => {
  const b = (e.target as HTMLElement | null)?.closest<HTMLButtonElement>('button');
  if (!b) return;
  size = b.textContent || 'All';
  render();
});

grid?.addEventListener('click', (e) => {
  const b = (e.target as HTMLElement | null)?.closest<HTMLElement>('[data-remove]');
  if (!b || !b.dataset.remove) return;
  if (removeSavedWidget(b.dataset.remove)) {
    widgets = listWidgets();
    render();
  }
});

render();

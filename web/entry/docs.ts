/**
 * Interactive helpers for web/docs.html:
 * - Instant search filter across all reference items
 * - One-click Copy buttons on code snippets and reference rows
 * - Active section highlight in the sticky sidebar nav
 */
import './nav.ts';

const filterInput = document.getElementById('refSearch') as HTMLInputElement | null;
const filterCount = document.getElementById('refSearchCount');
const emptyNotice = document.getElementById('refEmpty');
const refSections = Array.from(document.querySelectorAll<HTMLElement>('[data-ref-section]'));
const refItems = Array.from(document.querySelectorAll<HTMLElement>('[data-ref-item]'));

function applyFilter(rawQuery: string) {
  const q = rawQuery.trim().toLowerCase();
  let visibleTotal = 0;

  for (const item of refItems) {
    const hay = (item.dataset.search || item.textContent || '').toLowerCase();
    const match = !q || hay.includes(q);
    item.hidden = !match;
    if (match) visibleTotal++;
  }

  for (const sec of refSections) {
    const hasVisible = sec.querySelector('[data-ref-item]:not([hidden])') !== null;
    sec.hidden = Boolean(q && !hasVisible);
  }

  if (emptyNotice) {
    emptyNotice.hidden = !(q && visibleTotal === 0);
  }
  if (filterCount) {
    filterCount.textContent = q ? `${visibleTotal} match${visibleTotal === 1 ? '' : 'es'}` : '';
  }
}

filterInput?.addEventListener('input', () => applyFilter(filterInput.value));

// Press "/" outside an input to focus the reference search box
window.addEventListener('keydown', (e) => {
  if (e.key === '/' && document.activeElement?.tagName !== 'INPUT' && document.activeElement?.tagName !== 'TEXTAREA') {
    if (!filterInput) return;
    e.preventDefault();
    filterInput.focus();
    filterInput.scrollIntoView({ behavior: 'smooth', block: 'center' });
  } else if (e.key === 'Escape' && document.activeElement === filterInput) {
    filterInput.value = '';
    applyFilter('');
    filterInput.blur();
  }
});

// One-click copy for every [data-copy] button
document.addEventListener('click', async (e) => {
  const btn = (e.target as HTMLElement | null)?.closest<HTMLButtonElement>('[data-copy]');
  if (!btn) return;
  const text = btn.dataset.copy || '';
  if (!text) return;
  try {
    await navigator.clipboard.writeText(text);
    const prev = btn.textContent;
    btn.textContent = 'Copied';
    btn.dataset.copied = 'true';
    window.setTimeout(() => {
      btn.textContent = prev;
      delete btn.dataset.copied;
    }, 1400);
  } catch {
    // Clipboard unavailable
  }
});

// Highlight current sidebar section on scroll
const sideLinks = Array.from(document.querySelectorAll<HTMLAnchorElement>('.docs-side a[href^="#"]'));
const trackedTargets = sideLinks
  .map((link) => {
    const id = link.getAttribute('href')?.slice(1) || '';
    const el = id ? document.getElementById(id) : null;
    return el ? { id, el, link } : null;
  })
  .filter((x): x is { id: string; el: HTMLElement; link: HTMLAnchorElement } => x !== null);

if (trackedTargets.length > 0 && typeof IntersectionObserver !== 'undefined') {
  const setActive = (id: string) => {
    for (const item of trackedTargets) {
      item.link.setAttribute('aria-current', item.id === id ? 'true' : 'false');
    }
  };
  const io = new IntersectionObserver(
    (entries) => {
      const visible = entries
        .filter((en) => en.isIntersecting)
        .sort((a, b) => a.boundingClientRect.top - b.boundingClientRect.top);
      if (visible[0]?.target.id) {
        setActive(visible[0].target.id);
      }
    },
    { rootMargin: '-12% 0px -70% 0px', threshold: 0 },
  );
  trackedTargets.forEach((t) => io.observe(t.el));
}

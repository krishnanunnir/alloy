/** The New menu behaviour and the shelf icons. The markup is in nav-html.ts (pasted in at build time). */
const svg = (body: string) =>
  `<svg class="i" viewBox="0 0 24 24" aria-hidden="true">${body}</svg>`;
export const ICON = {
  wall: svg('<rect x="5" y="2.5" width="14" height="19" rx="3"/><path d="M5 16.5l4-4 3 3 2.2-2.2L19 18"/><circle cx="14.6" cy="7.6" r="1.5"/>'),
  widget: svg('<rect x="3" y="3" width="8" height="8" rx="2"/><rect x="13" y="3" width="8" height="8" rx="2"/><rect x="3" y="13" width="18" height="8" rx="2"/>'),
  icons: svg('<circle cx="7" cy="7" r="3"/><circle cx="17" cy="7" r="3"/><circle cx="7" cy="17" r="3"/><circle cx="17" cy="17" r="3"/>'),
  theme: svg('<circle cx="9" cy="9" r="5"/><circle cx="15" cy="9" r="5"/><circle cx="12" cy="15" r="5"/>'),
  down: svg('<path d="M6 9l6 6 6-6"/>'),
};

/** Menu button: click or arrow keys open it, arrows move, Esc/Tab/click outside close. */
export function bindNav(): void {
  const btn = document.getElementById('newBtn');
  const menu = document.getElementById('newMenu');
  if (!btn || !menu) return;
  const items = () => [...menu.querySelectorAll<HTMLElement>('[role="menuitem"]')];
  const open = (focus?: 'first' | 'last') => {
    menu.hidden = false;
    btn.setAttribute('aria-expanded', 'true');
    if (focus) items()[focus === 'first' ? 0 : items().length - 1]?.focus();
  };
  const close = (refocus = false) => {
    if (menu.hidden) return;
    menu.hidden = true;
    btn.setAttribute('aria-expanded', 'false');
    if (refocus) btn.focus();
  };
  btn.addEventListener('click', () => (menu.hidden ? open('first') : close()));
  btn.addEventListener('keydown', (e) => {
    if (e.key === 'ArrowDown') { e.preventDefault(); open('first'); }
    if (e.key === 'ArrowUp') { e.preventDefault(); open('last'); }
  });
  menu.addEventListener('keydown', (e) => {
    const list = items();
    const i = list.indexOf(document.activeElement as HTMLElement);
    const to = (n: number) => { e.preventDefault(); list[(n + list.length) % list.length]?.focus(); };
    if (e.key === 'ArrowDown') to(i + 1);
    else if (e.key === 'ArrowUp') to(i - 1);
    else if (e.key === 'Home') to(0);
    else if (e.key === 'End') to(list.length - 1);
    else if (e.key === 'Escape') { e.preventDefault(); close(true); }
    else if (e.key === 'Tab') close();
  });
  document.addEventListener('keydown', (e) => { if (e.key === 'Escape') close(btn === document.activeElement); });
  document.addEventListener('click', (e) => {
    if (!(e.target instanceof Node) || !btn.parentElement?.contains(e.target)) close();
  });
}

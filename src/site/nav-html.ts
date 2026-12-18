/**
 * The one site nav. The Vite plugin in vite.config.ts pastes `navHtml` into every page at build time
 * (`<!-- site-nav:<page> -->`), so it works without JS; nav.ts adds the New menu behaviour.
 */
import { starterThemes, themeLink } from '../engine/theme.ts';
import { ICON } from './nav.ts';

export type NavPage = 'home' | 'themes' | 'docs' | 'other';

/** Theme Studio on a theme (the default starter unless given), opened in that part's mode. */
export const themesHref = (parts: Parameters<typeof themeLink>[1], t = starterThemes[0]) => {
  const u = new URL(themeLink(t, parts));
  return '/themes' + u.search + u.hash;
};

export function navHtml(page: NavPage): string {
  const cur = (p: NavPage) => (p === page ? ' aria-current="page"' : '');
  const item = (href: string, icon: string, title: string, sub: string) =>
    `<a role="menuitem" href="${href}">${icon}<span><b>${title}</b><small>${sub}</small></span></a>`;
  return `<nav class="nav" aria-label="Main">
  <a class="brand" href="/"><img src="icon.svg" alt="">Alloy</a>
  <span class="nl">
    <a class="l" href="/studio">${ICON.widget}Studio</a>
    <a class="l" href="/themes"${cur('themes')}>${ICON.theme}Theme Studio</a>
    <a class="l" href="/docs"${cur('docs')}>Docs</a>
  </span>
  <span class="sp"></span>
  <a class="l gh" href="https://github.com/krishnanunnir/alloy">GitHub</a>
  <div class="new">
    <button class="btn p" type="button" id="newBtn" aria-haspopup="menu" aria-expanded="false" aria-controls="newMenu">New${ICON.down}</button>
    <div class="menu" id="newMenu" role="menu" aria-labelledby="newBtn" hidden>
      ${item('/studio#new=widget', ICON.widget, 'Widget', 'HTML or JSX in Studio, any size')}
      ${item('/studio#new=wallpaper', ICON.wall, 'Live wallpaper', 'HTML or JSX in Studio, full screen')}
      ${item('/themes', ICON.theme, 'Theme', 'Wallpaper, widgets and icons from one palette')}
      ${item(themesHref(['icons']), ICON.icons, 'Icon pack', 'Style 11,460 icons in Theme Studio')}
    </div>
  </div>
</nav>`;
}

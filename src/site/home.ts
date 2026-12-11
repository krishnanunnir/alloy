import { bindSiteInteractions, cardHtml, listWidgets, paintWidgetsSoon } from './shared.ts';

bindSiteInteractions();

const grid = document.getElementById('homeGrid');
if (grid) {
  const all = listWidgets().filter((w) => !w.mine);
  grid.innerHTML = all.slice(0, 4).map((w) => cardHtml(w, false)).join('');
  paintWidgetsSoon();
}

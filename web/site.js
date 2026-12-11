// Shared by the Home and Gallery pages: lists and draws widgets with the Studio's own renderer.
// shortcut: loads studio.html (about 520 KB) in a hidden iframe to reuse its engine; move the engine
// into its own script if these pages must load faster. Needs http(s): file:// blocks the iframe.
const engine = new Promise(resolve => {
  const f = document.createElement('iframe');
  f.src = 'studio.html';
  f.setAttribute('aria-hidden', 'true');
  f.tabIndex = -1;
  // Off-screen but laid out: the compiler measures HTML, which a display:none frame cannot do.
  f.style.cssText = 'position:fixed;left:-9999px;top:0;width:1280px;height:800px;border:0;visibility:hidden';
  f.onload = () => resolve(f.contentWindow.alloyGallery);
  document.body.append(f);
});

const esc = s => String(s).replace(/[&<>"]/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));

// withActions: Gallery cards get Send / Open buttons; Home cards are one link to the Studio.
function cardHtml(w, withActions) {
  const id = encodeURIComponent(w.id);
  const rm = withActions && w.mine ? `<button class="rm" data-remove="${esc(w.id)}">Remove</button>` : '';
  const body = `<div class="stage"><canvas data-widget="${esc(w.id)}" aria-label="${esc(w.name)}" role="img"></canvas></div>
    <div class="meta"><div class="meta-h"><b>${esc(w.name)}</b><em>${w.size}</em>${rm}</div>${w.desc ? `<p>${esc(w.desc)}</p>` : ''}</div>`;
  return withActions
    ? `<div class="card">${body}<div class="acts"><button class="btn p sm" data-send="${esc(w.id)}">Send to phone</button><a class="btn sm" href="studio.html#preset=${id}">Open in Studio</a></div></div>`
    : `<a class="card" href="studio.html#preset=${id}">${body}</a>`;
}

// Draws every <canvas data-widget="id"> as large as fits its parent, minus data-pad (default 56px).
async function paintWidgets() {
  const api = await engine;
  document.querySelectorAll('canvas[data-widget]').forEach(c => {
    const box = c.parentElement.getBoundingClientRect(), pad = Number(c.dataset.pad ?? 56);
    if (box.width) api.paint(c, c.dataset.widget, box.width - pad, box.height - pad);
  });
}
// Fonts and images inside widgets load late, so paint again shortly after.
function paintWidgetsSoon() { paintWidgets(); setTimeout(paintWidgets, 900); }

let resizeTimer;
addEventListener('resize', () => { clearTimeout(resizeTimer); resizeTimer = setTimeout(paintWidgets, 150); });
document.addEventListener('click', async e => {
  const b = e.target.closest('[data-send]');
  if (b) showSendDialog(await (await engine).send(b.dataset.send));
});

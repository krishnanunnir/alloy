import qrcode from 'qrcode-generator';
import { ICON } from './nav.ts';

export type SendKind = 'Widget' | 'Wallpaper' | 'Icons' | 'Theme';
// Where each kind lands in the app, and the last step there.
const KINDS: Record<SendKind, { icon: string; where: string; last: string }> = {
  Widget: { icon: ICON.widget, where: 'Opens in the Widgets tab in Alloy.', last: 'Tap <b>Add to Home</b>.' },
  Wallpaper: { icon: ICON.wall, where: 'Opens in the Wallpapers tab in Alloy, ready to set.', last: 'Set it as your wallpaper.' },
  Icons: { icon: ICON.icons, where: 'Opens in the Icons tab in Alloy.', last: 'Pick <b>Alloy</b> in your launcher’s icon settings.' },
  Theme: { icon: ICON.theme, where: 'Opens in Alloy, which asks which parts to add.', last: 'Choose the parts you want.' },
};

export interface SendDialogInfo {
  /** Defaults to Wallpaper for a "Wallpaper" size, else Widget. */
  kind?: SendKind;
  name: string;
  /** A size such as 4×2, or a short detail line. */
  size: string;
  link: string;
  deepLink: string;
  note?: string;
}

export function showSendDialog({ kind, name, size, link, deepLink, note }: SendDialogInfo): void {
  const tag = kind ?? (size === 'Wallpaper' ? 'Wallpaper' : 'Widget');
  const k = KINDS[tag];
  let d = document.getElementById('sendDialog') as HTMLDialogElement | null;
  if (!d) {
    document.head.insertAdjacentHTML(
      'beforeend',
      `<style>
      #sendDialog { border: 1px solid var(--line); border-radius: 26px; background: var(--surface); color: var(--ink); padding: 0; margin: auto; width: min(600px, calc(100vw - 32px)); box-shadow: 0 30px 80px rgba(42,33,27,.3); font-size: 14.5px; line-height: 1.5; }
      #sendDialog::backdrop { background: rgba(42,33,27,.45); }
      .send-grid { display: grid; grid-template-columns: 216px 1fr; gap: 26px; padding: 28px; }
      .send-qr { background: #fff; border: 1px solid var(--line); border-radius: 18px; padding: 14px; align-self: start; font-size: 13px; color: var(--muted); }
      .send-qr svg { display: block; width: 100%; height: auto; }
      #sendDialog h2 { font-family: var(--serif); font-weight: 600; font-size: 25px; margin: 8px 0 0; padding-right: 30px; }
      .send-tag { display: inline-flex; align-items: center; gap: 6px; font: 600 11px var(--mono); letter-spacing: .1em; text-transform: uppercase; color: var(--copper-hover); background: var(--copper-soft); border: 1px solid var(--copper-line); border-radius: 99px; padding: 3px 10px; }
      .send-tag svg { width: 13px; height: 13px; fill: none; stroke: currentColor; stroke-width: 1.8; stroke-linecap: round; stroke-linejoin: round; }
      .send-sub { color: var(--muted); font-size: 13.5px; margin: 2px 0 14px; }
      #sendDialog ol { margin: 0 0 16px; padding-left: 20px; }
      #sendDialog li { margin: 5px 0; }
      #sendDialog li::marker { color: var(--copper); font-weight: 700; }
      .send-acts { display: flex; gap: 8px 14px; align-items: center; flex-wrap: wrap; font-size: 13px; }
      .send-acts a { color: var(--muted); }
      .send-btn { border: 1px solid var(--line); background: var(--surface); color: var(--ink); border-radius: 99px; padding: 5px 13px; font: inherit; font-size: 13px; font-weight: 600; cursor: pointer; text-decoration: none; }
      .send-x { position: absolute; right: 14px; top: 12px; border: 0; background: none; font-size: 18px; cursor: pointer; color: var(--muted); padding: 6px 10px; border-radius: 99px; }
      .send-note { margin: -8px 28px 22px; background: var(--copper-soft); border: 1px solid var(--copper-line); border-radius: 12px; padding: 9px 13px; font-size: 13px; }
      @media (max-width: 560px) { .send-grid { grid-template-columns: 1fr; } .send-qr { width: 220px; margin: 0 auto; } }
    </style>`,
    );
    d = document.createElement('dialog');
    d.id = 'sendDialog';
    d.setAttribute('aria-labelledby', 'sendTitle');
    d.innerHTML = `<button class="send-x" aria-label="Close">✕</button>
      <div class="send-grid"><div class="send-qr"></div><div>
        <span class="send-tag"></span><h2 id="sendTitle"></h2><div class="send-sub"></div>
        <ol></ol>
        <div class="send-acts"><button class="send-btn send-copy"></button><a class="send-btn send-deep">Open in Alloy app</a><a href="./#app" target="_blank" rel="noopener noreferrer">Don't have the app?</a></div>
      </div></div><div class="send-note"></div>`;
    d.addEventListener('click', (e) => {
      if (e.target === d || (e.target as HTMLElement | null)?.closest('.send-x')) d?.close();
    });
    document.body.append(d);
  }
  const $ = <T extends HTMLElement>(s: string) => d!.querySelector<T>(s)!;
  $('.send-tag').innerHTML = k.icon + tag;
  $('#sendTitle').textContent = `Send “${name}” to your phone`;
  $('.send-sub').textContent = (size && size !== 'Wallpaper' ? `${size} · ` : '') + k.where;
  const noteEl = $('.send-note');
  noteEl.textContent = note || '';
  noteEl.style.display = note ? '' : 'none';
  const deepEl = $<HTMLAnchorElement>('.send-deep');
  const safeDeepLink = /^(?:alloy|https):\/\//i.test(deepLink) ? deepLink : '';
  if (safeDeepLink) deepEl.href = safeDeepLink;
  else deepEl.removeAttribute('href');
  deepEl.style.display = safeDeepLink && /Android/i.test(navigator.userAgent) ? '' : 'none';
  const copy = $<HTMLButtonElement>('.send-copy');
  copy.onclick = () => {
    if (!navigator.clipboard?.writeText) {
      copy.textContent = 'Copy unavailable';
      return;
    }
    navigator.clipboard.writeText(link).then(
      () => { copy.textContent = 'Link copied'; },
      () => { copy.textContent = 'Copy failed'; },
    );
  };
  const frame = $('.send-qr');
  let qrShown = false;
  const linkBytes = new TextEncoder().encode(link).length;
  if (linkBytes > 2300) {
    frame.textContent = 'This is too large for a QR code. Copy the link and open it on your phone.';
  } else {
    try {
      // Encode UTF-8 bytes to match the byte-length check above (default is Latin-1).
      qrcode.stringToBytes = qrcode.stringToBytesFuncs['UTF-8'];
      const qr = qrcode(0, 'L');
      qr.addData(link, 'Byte');
      qr.make();
      frame.innerHTML = qr.createSvgTag({ cellSize: 4, margin: 0, scalable: true });
      qrShown = true;
    } catch {
      frame.textContent = 'Could not generate QR code. Copy the link and open it on your phone.';
    }
  }
  // Only tell people to scan when there is a code to scan.
  $('ol').innerHTML = qrShown
    ? `<li>Open <b>Alloy</b> on your phone.</li><li>Tap <b>Scan</b> and point it at this code.</li><li>${k.last}</li>`
    : `<li>Copy the link and open it on your phone.</li><li>It opens in <b>Alloy</b>.</li><li>${k.last}</li>`;
  copy.textContent = qrShown ? 'Copy link instead' : 'Copy link';
  if (!d.open) d.showModal();
}

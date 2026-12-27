// @vitest-environment happy-dom
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { showSendDialog } from '../send-dialog.ts';

describe('showSendDialog', () => {
  beforeEach(() => {
    document.head.innerHTML = '';
    document.body.innerHTML = '';
    if (!HTMLDialogElement.prototype.showModal) {
      HTMLDialogElement.prototype.showModal = function () { this.open = true; };
    }
    if (!HTMLDialogElement.prototype.close) {
      HTMLDialogElement.prototype.close = function () { this.open = false; };
    }
  });

  it('rejects unsafe deepLink schemes', () => {
    showSendDialog({
      name: 'Test',
      size: '4×2',
      link: 'https://alloy.vulcanlauncher.dev/open#p=horizon',
      deepLink: 'javascript:alert(1)',
    });
    const deep = document.querySelector<HTMLAnchorElement>('.send-deep')!;
    expect(deep.getAttribute('href')).toBeNull();
    expect(deep.style.display).toBe('none');
  });

  it('handles clipboard rejection gracefully without unhandled errors', async () => {
    const writeText = vi.fn(() => Promise.reject(new Error('denied')));
    Object.defineProperty(navigator, 'clipboard', {
      configurable: true,
      value: { writeText },
    });
    showSendDialog({
      name: 'Test',
      size: '4×2',
      link: 'https://alloy.vulcanlauncher.dev/open#p=horizon',
      deepLink: 'alloy://import#p=horizon',
    });
    const copyBtn = document.querySelector<HTMLButtonElement>('.send-copy')!;
    copyBtn.click();
    await new Promise((r) => setTimeout(r, 0));
    expect(writeText).toHaveBeenCalledOnce();
    expect(copyBtn.textContent).toBe('Copy failed');
  });

  it('uses UTF-8 byte length for the QR size limit', () => {
    // 1200 two-byte chars (~1238 UTF-16 code units, ~2438 UTF-8 bytes > 2300 byte cap).
    const link = 'https://alloy.vulcanlauncher.dev/open#' + 'é'.repeat(1200);
    showSendDialog({
      name: 'Big',
      size: '4×2',
      link,
      deepLink: 'alloy://import#x',
    });
    expect(document.querySelector('.send-qr')?.textContent).toContain('too large for a QR code');
  });
});

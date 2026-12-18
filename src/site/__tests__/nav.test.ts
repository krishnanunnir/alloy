import { describe, expect, it } from 'vitest';
import { lookHref, navHtml } from '../nav-html.ts';

describe('site nav', () => {
  it('marks the current page and exposes only engine routes', () => {
    const html = navHtml('docs');
    expect(html.match(/aria-current/g)).toHaveLength(1);
    expect(html).toMatch(/href="\/docs" aria-current="page"/);
    expect(html).not.toContain('/themes');
    expect(html).toContain('href="/studio"');
    expect(html).toContain('href="/docs"');
    expect(html).not.toMatch(/href="\/(wallpapers|widgets|icons)"/);
    expect(navHtml('home')).not.toMatch(/aria-current/);
    expect(lookHref(['icons'])).toMatch(/^\/studio\?parts=icons#theme=/);
  });
});

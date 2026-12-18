import { describe, expect, it } from 'vitest';
import { navHtml, themesHref } from '../nav-html.ts';

describe('site nav', () => {
  it('marks the current page and exposes only engine routes', () => {
    const html = navHtml('themes');
    expect(html.match(/aria-current/g)).toHaveLength(1);
    expect(html).toMatch(/href="\/themes" aria-current="page"/);
    expect(html).toContain('href="/studio"');
    expect(html).toContain('href="/docs"');
    expect(html).not.toMatch(/href="\/(wallpapers|widgets|icons)"/);
    expect(navHtml('home')).not.toMatch(/aria-current/);
    expect(themesHref(['icons'])).toMatch(/^\/themes\?parts=icons#theme=/);
  });
});

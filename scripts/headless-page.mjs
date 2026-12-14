// Chromium can announce DevTools before its initial about:blank page exists.
export async function waitForPageTarget(browserUrl) {
  const { port } = new URL(browserUrl);
  for (let attempt = 0; attempt < 50; attempt++) {
    const targets = await (await fetch(`http://127.0.0.1:${port}/json/list`)).json();
    const page = targets.find(t => t.type === 'page' && t.webSocketDebuggerUrl);
    if (page) return page;
    await new Promise(resolve => setTimeout(resolve, 100));
  }
  throw new Error('Could not find a page target in headless browser');
}

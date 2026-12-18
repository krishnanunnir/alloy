// CHROME=/path/to/chrome-headless-shell node scripts/build-style-filter-fixtures.mjs
import { execFileSync } from 'node:child_process'
import { mkdirSync, writeFileSync } from 'node:fs'
import { fileURLToPath, pathToFileURL } from 'node:url'

const chrome = process.env.CHROME || '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome'
const dir = fileURLToPath(new URL('../app/src/test/resources/style-filters/', import.meta.url))
mkdirSync(dir, { recursive: true })
const source = '<rect x="12" y="0" width="54" height="68" fill="#ea4526" opacity=".8"/><rect x="72" y="36" width="36" height="60" fill="#54c6bf"/>'
const flood = '<feFlood flood-color="#3261cc" flood-opacity=".6" result="ink"/>'
const filters = {
  turbulence: '<feTurbulence type="turbulence" baseFrequency=".55" numOctaves="2" seed="7"/>',
  fractal: '<feTurbulence type="fractalNoise" baseFrequency=".75" numOctaves="3" seed="4"/>',
  streak: '<feTurbulence type="fractalNoise" baseFrequency=".03 .55" numOctaves="2" seed="11"/>',
  matrix: '<feColorMatrix values="0 0 0 0 .45  0 0 0 0 .36  0 0 0 0 .22  0 0 0 -.9 .62"/>',
  lighting: '<feDiffuseLighting in="SourceAlpha" surfaceScale="1.4" lighting-color="#fff"><feDistantLight azimuth="235" elevation="55"/></feDiffuseLighting>',
  displacement: flood + '<feDisplacementMap in="SourceGraphic" in2="ink" scale="1.3" xChannelSelector="R" yChannelSelector="G"/>',
  ragged: '<feTurbulence type="turbulence" baseFrequency=".55" numOctaves="2" seed="7" result="n"/><feDisplacementMap in="SourceGraphic" in2="n" scale="1.3" xChannelSelector="R" yChannelSelector="G"/>',
  hide: '<feTurbulence type="fractalNoise" baseFrequency=".75" numOctaves="3" seed="4" result="n"/><feDiffuseLighting in="n" surfaceScale="1.4" lighting-color="#fff"><feDistantLight azimuth="235" elevation="55"/></feDiffuseLighting>',
  offset: '<feOffset dx="0" dy="1"/>',
  flood,
  multiply: flood + '<feBlend in="SourceGraphic" in2="ink" mode="multiply"/>',
}
for (const op of ['over', 'in', 'out', 'arithmetic']) {
  const k = op === 'arithmetic' ? ' k1="1.25"' : ''
  filters[op] = flood + `<feComposite in="SourceGraphic" in2="ink" operator="${op}"${k}/>`
}
function render(name, content) {
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="216" height="216" viewBox="0 0 108 108" color-interpolation-filters="sRGB">
${content}
</svg>\n`
  const file = dir + name + '.svg'
  writeFileSync(file, svg)
  execFileSync(chrome, ['--headless', '--disable-gpu', '--disable-background-networking',
    '--no-first-run', '--no-proxy-server', '--host-resolver-rules=MAP * ~NOTFOUND',
    '--default-background-color=00000000', '--force-device-scale-factor=1', '--window-size=216,216',
    '--screenshot=' + dir + name + '.png', pathToFileURL(file).href])
}
for (const [name, steps] of Object.entries(filters)) {
  render(name, `<defs><filter id="f" filterUnits="userSpaceOnUse" x="0" y="0" width="108" height="108">${steps}</filter></defs>
<g filter="url(#f)">${source}</g>`)
}
for (const [name, pitch, angle, shape] of [
  ['dots', 2.835, 45, '<circle cx="1.4175" cy="1.4175" r=".8505" fill="#5a1a00"/>'],
  ['bars', 1.3, 40, '<rect width=".45" height="1.3" fill="#a08a5e" fill-opacity=".22"/>'],
]) {
  render(name, `<defs><pattern id="p" width="${pitch}" height="${pitch}" patternUnits="userSpaceOnUse" patternTransform="rotate(${angle})">${shape}</pattern></defs>
<rect width="108" height="108" fill="url(#p)"/>`)
}
// Blurs keep their content off the region's edges (StyleFilters.blur matches Chrome there only).
const inner = '<rect x="12" y="10" width="54" height="58" fill="#ea4526" opacity=".8"/><rect x="72" y="36" width="26" height="60" fill="#54c6bf"/>'
for (const [name, sd] of [['blur', 2.2], ['blur-odd', 1.4]]) {
  render(name, `<defs><filter id="f" filterUnits="userSpaceOnUse" x="0" y="0" width="108" height="108"><feGaussianBlur stdDeviation="${sd}"/></filter></defs>
<g filter="url(#f)">${inner}</g>`)
}

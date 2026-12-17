// Build a resource-only, debug-signed Android icon pack from a Theme Studio export.
import { execFileSync } from 'node:child_process';
import { mkdtempSync, mkdirSync, copyFileSync, readFileSync, writeFileSync, rmSync, existsSync } from 'node:fs';
import { homedir } from 'node:os';
import { join, dirname, resolve } from 'node:path';
import { Resvg } from '@resvg/resvg-js';
import { normalizeTheme, themedIcon, themeLink } from '../src/engine/theme.ts';

const [recipe, output] = process.argv.slice(2);
const sdk = process.env.ANDROID_HOME || process.env.ANDROID_SDK_ROOT;
if (!recipe || !output || !sdk) throw Error('Set ANDROID_HOME and run node scripts/build-icon-pack.mjs theme.json new-pack.apk');
if (existsSync(output)) throw Error('Choose a new output path');
const tools = join(sdk, 'build-tools/36.0.0');
const key = join(homedir(), '.android/debug.keystore');
if (!existsSync(key)) throw Error('Run ./gradlew assembleDebug to create the Android debug key');
const raw = JSON.parse(readFileSync(recipe, 'utf8'));
themeLink(raw); // Strict validation before generating resources.
const theme = normalizeTheme(raw);
const slug = theme.name.toLowerCase().replace(/[^a-z0-9]+/g, '_');
const xml = s => s.replaceAll('&', '&amp;').replaceAll('"', '&quot;').replaceAll('<', '&lt;').replaceAll('>', '&gt;');
const source = new URL('../app/src/main/assets/icons/', import.meta.url);
const json = name => JSON.parse(readFileSync(new URL(name, source), 'utf8'));
const glyphs = json('glyphs.json');
const { components, calendars } = json('mappings.json');
const dir = mkdtempSync(join(dirname(resolve(output)), 'alloy-pack-'));
const run = (name, ...args) => execFileSync(join(tools, name), args, { cwd: dir, stdio: 'inherit' });
try {
  mkdirSync(join(dir, 'res/drawable-nodpi'), { recursive: true });
  mkdirSync(join(dir, 'assets'));
  for (const file of ['LICENSE', 'SOURCE.txt']) copyFileSync(new URL(file, source), join(dir, 'assets', file));
  const filter = ['<resources>'];
  for (const [component, ids] of Object.entries(components)) {
    const id = ids.find(id => Object.hasOwn(glyphs, id));
    if (id) filter.push(`<item component="ComponentInfo{${xml(component)}}" drawable="a_${id}"/>`);
  }
  for (const [component, prefix] of Object.entries(calendars)) {
    filter.push(`<calendar component="ComponentInfo{${xml(component)}}" prefix="a_${prefix}"/>`);
  }
  writeFileSync(join(dir, 'assets/appfilter.xml'), [...filter, '</resources>'].join('\n'));
  writeFileSync(join(dir, 'AndroidManifest.xml'), `<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    package="dev.vulcanlauncher.alloy.pack.t_${slug}" android:versionCode="1" android:versionName="1">
    <uses-sdk android:minSdkVersion="26" android:targetSdkVersion="36"/>
    <application android:hasCode="false" android:label="Alloy · ${xml(theme.name)}">
      <activity android:name="android.app.Activity" android:exported="true">
        <intent-filter>
          <action android:name="org.adw.launcher.THEMES"/>
          <action android:name="com.novalauncher.THEME"/>
          <category android:name="android.intent.category.DEFAULT"/>
        </intent-filter>
      </activity>
    </application>
  </manifest>`);
  for (const [id, glyph] of Object.entries(glyphs)) {
    if (!/^[a-z0-9_]+$/.test(id)) throw Error('Invalid resource name ' + id);
    const svg = themedIcon(theme, id, glyph);
    const image = new Resvg(svg, { font: { loadSystemFonts: false }, fitTo: { mode: 'width', value: 192 } }).render();
    writeFileSync(join(dir, 'res/drawable-nodpi', 'a_' + id + '.png'), image.asPng());
  }
  run('aapt2', 'compile', '--no-crunch', '--dir', 'res', '-o', 'compiled.zip');
  run('aapt2', 'link', '-I', join(sdk, 'platforms/android-36/android.jar'), '--manifest', 'AndroidManifest.xml', '-A', 'assets', '-o', 'pack.apk', 'compiled.zip');
  run('zipalign', '-p', '4', 'pack.apk', 'aligned.apk');
  run('apksigner', 'sign', '--ks', key, '--ks-pass', 'pass:android', '--out', 'signed.apk', 'aligned.apk');
  run('apksigner', 'verify', 'signed.apk');
  copyFileSync(join(dir, 'signed.apk'), output);
  console.log(theme.name, Object.keys(glyphs).length, 'icons in', output);
} finally {
  rmSync(dir, { recursive: true, force: true });
}

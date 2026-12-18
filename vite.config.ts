import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { defineConfig, type Plugin } from 'vite';
import react from '@vitejs/plugin-react';
import { navHtml, type NavPage } from './src/site/nav-html.ts';

const rootDir = path.dirname(fileURLToPath(import.meta.url));
const webDir = path.resolve(rootDir, 'web');

const STATIC_WEB_ASSETS = [
  'apple-touch-icon.png',
  'catalog.json',
  'favicon.ico',
  'icon-512.png',
  'icon.svg',
  'meridian-alloy.html',
  'meridian-alloy.vwgt',
  'meridian-wallpaper.html',
  'meridian-wallpaper.vwgt',
  'orbital-extreme-wallpaper.html',
  'orbital-extreme-wallpaper.vwgt',
];

// One offline glyph library is shared by the APK and the web editor.
const iconDir = path.join(rootDir, 'app/src/main/assets/icons');
const iconFiles = ['glyphs.json', 'mappings.json', 'LICENSE', 'SOURCE.txt'];
const noticesFile = path.join(rootDir, 'THIRD-PARTY-NOTICES.txt');
function copyWebStaticAssets(): Plugin {
  return {
    name: 'alloy-copy-web-assets',
    configureServer(server) {
      server.middlewares.use('/THIRD-PARTY-NOTICES.txt', (_req, res, next) => {
        res.setHeader('Content-Type', 'text/plain; charset=utf-8');
        fs.createReadStream(noticesFile).on('error', next).pipe(res);
      });
      server.middlewares.use('/icons', (req, res, next) => {
        const filename = req.url?.split('?')[0].slice(1);
        if (!filename || !iconFiles.includes(filename)) return next();
        res.setHeader('Content-Type', filename.endsWith('.json') ? 'application/json' : 'text/plain');
        fs.createReadStream(path.join(iconDir, filename)).on('error', next).pipe(res);
      });
    },
    closeBundle() {
      fs.cpSync(iconDir, path.join(rootDir, 'dist/icons'), { recursive: true });
      const outDir = path.resolve(rootDir, 'dist');
      if (fs.existsSync(noticesFile)) {
        fs.copyFileSync(noticesFile, path.join(outDir, 'THIRD-PARTY-NOTICES.txt'));
      }
      for (const file of STATIC_WEB_ASSETS) {
        const src = path.join(webDir, file);
        const dest = path.join(outDir, file);
        if (fs.existsSync(src)) {
          fs.copyFileSync(src, dest);
        }
      }
    },
  };
}

// Every page writes `<!-- site-nav:<page> -->` and gets the same nav, so it works without JS.
function siteNav(): Plugin {
  return {
    name: 'alloy-site-nav',
    transformIndexHtml: {
      order: 'pre',
      handler: (html) => html.replace(/<!-- site-nav:(\w+) -->/, (_, page: NavPage) => navHtml(page)),
    },
  };
}

export default defineConfig({
  root: webDir,
  base: './',
  plugins: [react(), siteNav(), copyWebStaticAssets()],
  resolve: {
    alias: {
      '/src': path.resolve(rootDir, 'src'),
      '@engine': path.resolve(rootDir, 'src/engine'),
      '@studio': path.resolve(rootDir, 'src/studio'),
      '@site': path.resolve(rootDir, 'src/site'),
    },
  },
  server: {
    fs: {
      allow: [rootDir],
    },
  },
  build: {
    outDir: path.resolve(rootDir, 'dist'),
    emptyOutDir: true,
    rollupOptions: {
      input: {
        index: path.resolve(webDir, 'index.html'),
        themes: path.resolve(webDir, 'themes.html'),
        wallpapers: path.resolve(webDir, 'wallpapers.html'),
        widgets: path.resolve(webDir, 'widgets.html'),
        icons: path.resolve(webDir, 'icons.html'),
        studio: path.resolve(webDir, 'studio.html'),
        docs: path.resolve(webDir, 'docs.html'),
        open: path.resolve(webDir, 'open.html'),
      },
    },
  },
});

import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { defineConfig, type Plugin } from 'vite';
import react from '@vitejs/plugin-react';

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

function copyWebStaticAssets(): Plugin {
  return {
    name: 'alloy-copy-web-assets',
    closeBundle() {
      const outDir = path.resolve(rootDir, 'dist');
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

export default defineConfig({
  root: webDir,
  base: './',
  plugins: [react(), copyWebStaticAssets()],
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
        gallery: path.resolve(webDir, 'gallery.html'),
        studio: path.resolve(webDir, 'studio.html'),
        docs: path.resolve(webDir, 'docs.html'),
        open: path.resolve(webDir, 'open.html'),
      },
    },
  },
});

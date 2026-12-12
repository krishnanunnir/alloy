# Alloy

Make Android widgets and live wallpapers in your browser, or pick a ready-made widget on your phone. Alloy renders them natively on Android 8 and up.

[Open Studio](https://alloy.vulcanlauncher.dev/studio#preset=horizon) · [Browse the gallery](https://alloy.vulcanlauncher.dev/gallery) · [Read the guide](https://alloy.vulcanlauncher.dev/docs)

<p align="center">
  <img src="docs/screenshots/morning.jpg" width="32%" alt="Horizon at 08:16 above the Dunes wallpaper">
  <img src="docs/screenshots/home.jpg" width="32%" alt="Horizon at 18:40 above the Ridge sunset">
</p>

**Horizon** follows the sun and moon throughout the day. Shown on [Vulcan Launcher](https://vulcanlauncher.dev) with [Dunes and Ridge](https://vulcanlauncher.dev/wallpapers.html). Alloy works with other Android widget launchers too.

## Add your first widget

1. Open **Gallery** in Alloy and tap **Horizon**.
2. Tap **Add to Home** and confirm in your launcher.
3. Open **My widgets** to change the size or fill the available width.

<p align="center">
  <img src="docs/screenshots/gallery.jpg" width="31%" alt="Horizon preview with the Add to Home button">
  <img src="docs/screenshots/add-to-home.jpg" width="31%" alt="Horizon added, with buttons to go Home or customize">
  <img src="docs/screenshots/customize.jpg" width="31%" alt="Horizon size slider and Fill cell width switch">
</p>

If a widget needs calendar events or music information, open **Settings → Widget access** and enable only what you use. **Offline-only mode** pauses weather, feeds and other web requests. No ads or analytics.

## Make your own

Open [Horizon in Studio](https://alloy.vulcanlauncher.dev/studio#preset=horizon), edit the JSX or CSS and watch the preview change. Choose **Send to phone**, then tap **Scan** in Alloy to read the QR code or paste the link.

![Horizon in Alloy Studio with a night sky preview beside the JSX editor](docs/screenshots/studio.jpg)

Studio compiles the design in your browser. Your phone draws it without a WebView or JavaScript runtime.

<details>
<summary>Build and install from source</summary>

For Android, use JDK 21 and Android SDK 36. Connect your phone with USB debugging enabled.

```sh
./gradlew testDebugUnitTest installDebug
```

For the web editor, use Node.js and npm.

```sh
npm ci
npm run dev
# Run the production build and tests
npm run build
npm test
```

[JSX guide](docs/JSX-AUTHORING.md) · [HTML format](docs/HTML-COMPONENT-FORMAT.md) · [Schema](docs/schema/alloy-1.json) · [Design](DESIGN.md) · [Product](PRODUCT.md)
</details>

# Alloy

Alloy is an engine for Android widgets, live wallpapers and icon themes. Put them together or write them in your browser with Studio, and Alloy renders them natively on Android 8 and up, with no WebView.

<p align="center">
  <a href="https://github.com/krishnanunnir/alloy/releases/latest/download/alloy.apk"><img src="docs/buttons/download.svg" alt="Download APK"></a>
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/krishnanunnir/alloy"><img src="docs/buttons/obtainium.svg" alt="Use Obtainium"></a>
  <a href="https://alloy.vulcanlauncher.dev/studio#preset=horizon"><img src="docs/buttons/design.svg" alt="Design your widget"></a>
</p>

<p align="center">
  <a href="https://github.com/krishnanunnir/alloy/releases/latest">Latest release</a> ·
  <a href="https://alloy.vulcanlauncher.dev/studio">Studio</a> ·
  <a href="https://alloy.vulcanlauncher.dev/docs">Guide</a>
</p>

<p align="center">
  <img src="docs/screenshots/morning.jpg" width="32%" alt="Horizon at 08:16 above the Dunes wallpaper">
  <img src="docs/screenshots/home.jpg" width="32%" alt="Horizon at 18:40 above the Ridge sunset">
</p>

**Horizon** follows the sun and moon throughout the day. Shown on [Vulcan Launcher](https://vulcanlauncher.dev) with [Dunes and Ridge](https://vulcanlauncher.dev/wallpapers.html). Alloy works with other Android widget launchers too.

## Studio

Start the website with `npm run dev` and open `/studio`. Studio opens in **Look** mode on a built-in look: a wallpaper, widgets and icons on one palette. The left panel lists the pieces; add built-in widgets and live wallpapers, remove them or drag them into order, and pick any piece to change its options on the right. **Looks** starts again from any of the 12 built-in looks or from a blank one. Choose **Edit code** on a widget, or **+ New widget in code**, to switch to **Code** mode and write HTML or JSX while the preview stays beside the editor; **Back to look** puts your changes into the look. In the Android app, choose **Themes**.

New sets use **App defaults** for icons. Choose **Icons → Palette** to match them to your theme. You can customize up to 64 individual icons per set. See [how icon colors work](docs/ICON-ENGINE.md).

Use **Send to phone** to share the whole look as a link or QR code, or **Send just this** for one piece. Review the preview in Alloy and choose **Use this set**. Home screen setup lets you apply the static wallpaper, add widgets and pin themed shortcuts. Your launcher controls shortcut placement and may add a badge. The web editor also exports wallpapers and SVG icons.

## Add your first widget

1. Open **Widgets** in Alloy, choose **Starters** and tap **Horizon**.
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

## License

Alloy, including the source released as [v0.1.0](https://github.com/krishnanunnir/alloy/tree/v0.1.0), is free software under the [GNU General Public License](LICENSE), version 3 or (at your option) any later version (GPL-3.0-or-later). See [CONTRIBUTING.md](CONTRIBUTING.md) before opening a pull request.

Third-party assets retain their original licenses (see [THIRD-PARTY-NOTICES.txt](THIRD-PARTY-NOTICES.txt)):

- **Mona Sans** (subset, renamed Alloy UI), **Fredoka**, and **Shrikhand** fonts: [SIL Open Font License 1.1](app/src/main/MonaSans-OFL.txt)
- **Lawnicons** vector icons: [Apache License 2.0](app/src/main/assets/icons/LICENSE)
- **Simple Icons** brand color data: CC0-1.0

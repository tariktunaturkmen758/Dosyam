<p align="center">
  <img src="docs/banner.svg" alt="Dosyam — the ad-free, offline file manager for Android" width="100%">
</p>

<p align="center">
  <a href="../../releases/latest"><img src="https://img.shields.io/github/v/release/tariktunaturkmen758/Dosyam?label=release&color=2F7BF6" alt="Latest release"></a>
  <img src="https://img.shields.io/badge/Android-11%2B-3DDC84?logo=android&logoColor=white" alt="Android 11+">
  <img src="https://img.shields.io/badge/ads-none-2FBF8F" alt="No ads">
  <img src="https://img.shields.io/badge/internet%20permission-none-2FBF8F" alt="No internet permission">
  <img src="https://img.shields.io/badge/languages-8-F2B33D" alt="8 languages">
  <img src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin, Jetpack Compose">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-GPL%20v3-blue" alt="GPL v3"></a>
</p>

<p align="center">
  <b>English</b> · <a href="README.tr.md">Türkçe</a>
</p>

**Dosyam** is a file manager, media player, document viewer, PDF toolkit and encrypted vault in one ad-free app.
It has **no internet permission**: your files, data and usage never leave your phone.

> Built for everyday use on Xiaomi, Redmi and POCO phones (HyperOS, MIUI) as an ad-free alternative to the built-in
> file manager, gallery and video player — and it works on any Android 11+ phone.

<p align="center">
  <img src="docs/ekran/en/home.png" width="23%" alt="Home">
  <img src="docs/ekran/en/duplicates.png" width="23%" alt="Duplicate files">
  <img src="docs/ekran/en/similar-shots.png" width="23%" alt="Similar shots">
  <img src="docs/ekran/en/gallery.png" width="23%" alt="Gallery">
</p>
<p align="center">
  <img src="docs/ekran/en/player.png" width="23%" alt="Video player">
  <img src="docs/ekran/en/pdf-tools.png" width="23%" alt="PDF tools">
  <img src="docs/ekran/en/vault.png" width="23%" alt="Private vault">
  <img src="docs/ekran/en/settings.png" width="23%" alt="Settings: app icons and accent colors">
</p>

## ✨ Highlights

### 🧹 Storage cleanup that finds what others miss
- **Duplicate photos and videos** — even the copies WhatsApp re-compressed under a different name and size.
  Videos are matched by duration and frames from inside the clip, not just by file size.
- **Similar shots** — burst photos that look almost the same are grouped, so you keep the best and free the rest.
  Notebook pages and documents are left out on purpose, so different pages are never grouped as one.
- Large files, leftover APK installers, empty folders. Everything you delete waits **30 days in the trash**.
- The first scan reads every photo once; after that results are cached and **a rescan takes seconds**.

### 🔐 Private vault
- Files are encrypted (AES-256-GCM, streaming, via Google Tink) and hidden from the gallery and other apps.
- Unlock with a PIN/password or your fingerprint. The vault survives reinstalling the app.

### 🎬 Built-in player and viewer
- Video player with gestures (brightness, volume, seek), subtitles, playback speed, resume and picture-in-picture.
  Plays MKV files with AC3/DTS audio that some built-in players play silently.
- Background music player, photo viewer and editor (crop, adjust, filters, drawing, text), video trimming and merging.
- PDF, Word, Excel, PowerPoint, text and CSV open inside the app.

### 📄 PDF tools
- Images to PDF, scan paper to PDF with the camera (document mode), PDF to images.
- Merge, split, reorder, rotate and delete pages — lossless, text stays selectable, the original is never overwritten.

### 🎨 Make it yours

<p align="center">
  <img src="docs/simgeler.svg" alt="Six app icon colors: Navy, Sunset, Forest, Night, Light, Amber" width="85%">
</p>

- **Six app icons** with matching accent colors, or take the colors from your wallpaper (Android 12+).
- Light, dark (pure black) and system theme.
- **Home screen widget** with storage usage and a one-tap cleanup button, a **Quick Settings tile**, and app shortcuts
  (long-press the icon: cleanup, search, trash, vault).

### 🌍 8 languages
English · Türkçe · Español · Português · Русский · हिन्दी · Bahasa Indonesia · 中文（简体）

The app follows your phone's language; you can also pick one in **Settings → Language**
(or, on Android 13+, in the phone's per-app language settings). Dates and numbers follow the chosen language too.

## 📲 Install

1. Download the latest `Dosyam-vX.Y.Z.apk` from [Releases](../../releases/latest).
2. Open it on your phone and allow "Install unknown apps" when asked.
3. Open Dosyam → **Allow** → turn on Dosyam in the "All files access" list.

To get updates automatically, add this repository to [Obtainium](https://github.com/ImranR98/Obtainium).

Dosyam asks for "All files access" because a file manager needs it to browse and copy folders.
With no internet permission, that access can't leave your phone.

## 🛡️ Privacy and security

- No internet permission. No ads, analytics or crash-reporting libraries. App data is excluded from cloud backup.
- Documents from other apps open in a locked-down viewer: no network, no JavaScript in untrusted HTML, no file access.
- Vault: AES-256-GCM with a 1 MB streaming segment size; the master key is wrapped with a key derived from your
  password (PBKDF2-HMAC-SHA256, 300,000 iterations). If you forget the password, the files can't be recovered.
  Vault files live on shared storage, so someone who copies them can try passwords offline — **a short PIN can be
  guessed; use a long password** for anything important.
- Found a vulnerability? Please report it privately (GitHub → Security → Report a vulnerability) instead of opening a public issue.

## 🛠️ Build

Requirements: JDK 17+ (Android Studio's bundled JDK works) and the Android SDK.

```bash
./gradlew testDebugUnitTest   # unit tests
./gradlew assembleDebug       # app/build/outputs/apk/debug/app-debug.apk
```

For a signed release, put a `keystore.properties` file (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`)
in the project root and run `./gradlew assembleRelease`. That file and the key are never committed.

Translations live in [`tools/ceviri/`](tools/ceviri) as simple `key|text` lines;
`python tools/ceviri_uret.py` turns them into Android resources and checks for missing keys and broken placeholders.
App icons and README images are generated by [`tools/simge_uret.py`](tools/simge_uret.py) and
[`tools/gorsel_uret.py`](tools/gorsel_uret.py).

## 📜 License

[GNU GPL v3.0](LICENSE). You may use, modify and redistribute Dosyam; if you distribute a modified version,
you must publish its source under the same license.

Libraries: AndroidX / Jetpack Compose, Media3 (Apache-2.0), Jellyfin media3-ffmpeg-decoder (GPL-3.0), Coil, Telephoto,
Google Tink, PdfBox-Android (Apache-2.0). The document viewer bundles JSZip, docx-preview, SheetJS CE and pptx-preview
(licenses in `app/src/main/assets/belge/LICENSES.txt`). Photo enlarging uses LiteRT (Apache-2.0) with the
Real-ESRGAN realesr-general-x4v3 model by Xintao Wang, converted to TFLite (BSD-3-Clause, `app/src/main/assets/LICENSE-Real-ESRGAN.txt`).

*"Dosyam" means "my file" in Turkish. Dosyam is an independent project and is not affiliated with Xiaomi.*

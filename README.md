# KuttiPetti (കുട്ടിപ്പെട്ടി)

A kid-friendly, ad-free Android TV video app (**KuttiPetti** = "Little Box" / TV for Kids in Malayalam). Curated videos are downloaded locally into app-private storage (zero storage permissions needed), organized by kid profile or **Common (all kids)**, and framed by live 2.5D parallax nature themes (**Enchanted Forest** & **Sunny Beach** with animated ocean waves).

## Features
- **Kid Profiles & Photos**: Separate profiles with custom uploaded photos, daily watch-time goals, and per-profile or **Common** videos.
- **2.5D Multi-Layer Parallax Themes**: **Enchanted Forest** & **Sunny Beach** (with animated rolling ocean waves, shoreline foam, and sunlit water shimmer) driven smoothly by D-pad focus.
- **Watch-Time Report with Ollie the Owl**: Tracks real daily & 7-day watch time per profile and displays encouraging feedback from Ollie.
- **Parent-Gated About & QR Remote**: Long-press **🔒 Hold for Parent** (or press **Menu**) to open the QR code, view disk usage, exit the app, or check for GitHub Release updates. Back button is locked inside the app so kids can't accidentally exit.
- **Powered by `yt-dlp` + `ffmpeg`** (`youtubedl-android:0.18.1`, `armeabi-v7a`):
  - Auto-updates `yt-dlp` on startup (plus manual **Update yt-dlp** button in the Phone Web UI)
  - Supports **4K / HDR (Best for OLED)**, **1080p**, **720p**, and **480p**
  - Visual disk usage & free space warnings (`< 2 GB` / `< 1 GB`) in both the TV dialog and Phone Web UI
- **In-App GitHub Release Auto-Updater**: Checks `ranjandas/KuttiPetti` latest release inside the parent-only About dialog and downloads/installs the `.apk` directly via `FileProvider`.

## Build & Deploy
- Build & run tests (standard):
  ```bash
  ./gradlew testDebugUnitTest assembleDebug
  ```
- Local self-contained toolchain helper (ARM64 Linux / Google TV Streamer):
  ```bash
  ./build.sh build
  ./build.sh install
  ```

## Cutting a Release (GitHub Actions)
Push a `v*` tag to trigger `.github/workflows/release.yml`, which runs unit tests, builds a versioned APK, and publishes a GitHub Release with release notes:
```bash
git tag v1.0.1
git push origin v1.0.1
```
Once published, parents opening **🔒 Hold for Parent** on the TV will see **`New release v1.0.1 available!`** with a one-click **`Update Now`** button.

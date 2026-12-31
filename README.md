<div align="center">

<img src="app/src/main/res/drawable-nodpi/kuttipetti_logo.webp" width="128" alt="KuttiPetti logo" />

# KuttiPetti (കുട്ടിപ്പെട്ടി)

**A calm, parent-curated, ad-free Android TV video app for kids.**

*KuttiPetti* (Malayalam: *കുട്ടിപ്പെട്ടി*) translates to **"Little Box"** — a cozy TV just for kids.

[![CI](https://github.com/Ranjandas/KuttiPetti/actions/workflows/ci.yml/badge.svg)](https://github.com/Ranjandas/KuttiPetti/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/Ranjandas/KuttiPetti?include_prereleases)](https://github.com/Ranjandas/KuttiPetti/releases)
[![License](https://img.shields.io/github/license/Ranjandas/KuttiPetti)](LICENSE)
[![Platform](https://img.shields.io/badge/platform-Android%20TV%208.0%2B-10b981)](#)

</div>

---

## Why KuttiPetti?

Regular YouTube makes it nearly impossible to stop autoplay rabbit holes, ads, and distracting recommendations on the living room TV. **KuttiPetti** replaces that with a simple parent-curated library stored right inside your Android TV streamer:

- **Zero ads, zero recommendations, zero rabbit holes** — kids only see the videos you chose for them.
- **No separate server or NAS required** — everything lives inside the TV app, including the embedded remote Web UI and video downloader.
- **Made to feel alive, not sterile** — layered 2.5D parallax nature themes (**Enchanted Forest**, **Sunny Beach**, & **Wildflower Meadow**) with friendly wildlife and **Ollie the Owl** encouraging healthy screen-time balance.

---

## Screenshots

| Profile Switcher & Watching Together | Home Video Library |
| --- | --- |
| ![Profile Switcher](docs/screenshots/profile-picker.png) | ![Home Video Library](docs/screenshots/home-videos.png) |
| **Ollie's Watch-Time Report** | **Parent Gate & QR Pairing** |
| ![Watch-Time Report](docs/screenshots/watch-report.png) | ![Parent Gate and QR Pairing](docs/screenshots/parent-dialog.png) |

---

## Features

| Area | What's included |
| --- | --- |
| **Kid Profiles** | Multiple profiles with custom **uploaded photos** (or emoji avatars), individual daily watch-time goals, and per-profile or **Common (all kids)** video assignment. |
| **2.5D Parallax Themes** | **Enchanted Forest**, **Sunny Beach** (with animated rolling ocean waves, shoreline foam, and sunlit water shimmer), & **Wildflower Meadow** — smoothly panned by D-pad focus and gentle ambient drift. |
| **Watch-Time Report** | Tracks real daily & 7-day watch time per profile in Room DB. **Ollie the Owl** gives warm, encouraging feedback to celebrate balance or suggest outdoor play. |
| **Parent Gate & Exit Lock** | Back button navigates inside the app and stops at the Profile Picker so kids can't accidentally exit. Long-press the circular **🔒** button (or press **Menu**) to open the Parent & Pairing dialog or click **Exit App**. |
| **Always-On Phone Web UI + PIN Pairing** | Runs an embedded **Ktor** HTTP server in a lightweight background Foreground Service (auto-starts on TV boot; optional Dialog-Only toggle) with **4-digit PIN pairing**. Scan the QR code once (or enter the PIN on any phone/laptop) to pair multiple parent devices and manage videos silently—even while kids are watching or the TV is in standby. |
| **`yt-dlp` + `ffmpeg` Engine** | Bundled via [`youtubedl-android`](https://github.com/junkfood02/youtubedl-android) (`armeabi-v7a` lean build, ~70 MB). Auto-updates `yt-dlp` on startup so *Made for Kids* videos, movie clips, and playlists keep working without rebuilding the app. |
| **4K / HDR & Disk Monitor** | Supports **4K / HDR (Best for OLED)**, **1080p**, **720p**, and **480p**, with visual disk usage & free space bars (`< 2 GB` / `< 1 GB` warnings) on both the TV and Phone Web UI. |
| **In-App Updates** | Checks `Ranjandas/KuttiPetti` releases inside the parent-only About dialog and offers one-click **Update Now** download & install via `FileProvider`. |

---

## Tech Stack

- **UI**: Kotlin · Jetpack Compose · Rounded **Fredoka** & **Nunito** typography · Custom 2.5D parallax `Canvas` + `graphicsLayer` stage
- **Playback**: AndroidX Media3 (`ExoPlayer`) with hardware `SurfaceView` rendering and automatic watch-time tracking
- **Storage**: Room Database + app-private internal storage (`filesDir/videos`, `thumbnails`, `profiles`) — **zero storage permissions required**
- **Downloader**: `io.github.junkfood02.youtubedl-android:0.18.1` (`yt-dlp` + `ffmpeg`, `armeabi-v7a`) with `--concurrent-fragments 16` and `--http-chunk-size 10M`
- **Remote Server**: Embedded Ktor (CIO) HTTP server + ZXing QR code generator + mobile-friendly HTML/JS single-page Web UI

---

## Project Structure

```text
app/src/main/
├── assets/web/index.html               # Mobile Phone Web UI served by Ktor
├── java/com/utube/tv/
│   ├── MainActivity.kt                 # Screen state machine & Back-button lock
│   ├── UTubeApp.kt                     # Initializes DB, server & yt-dlp auto-update
│   ├── data/                           # Room entities, DAOs, AppSettings & AppStorage
│   ├── download/VideoDownloadManager.kt# yt-dlp + ffmpeg download queue & oEmbed preview
│   ├── server/
│   │   ├── EmbeddedRemoteServer.kt     # Ktor CIO REST API, PIN pairing & static PWA host
│   │   ├── RemoteServerService.kt      # Always-On background Foreground Service
│   │   └── BootReceiver.kt             # Auto-starts server on TV boot / app upgrade
│   ├── ui/
│   │   ├── BrandTheme.kt               # Fredoka/Nunito fonts & KuttiPetti logo
│   │   ├── ParallaxBackground.kt       # 2.5D Forest & Beach themes + animated ocean waves
│   │   └── Screens.kt                  # Profile Picker, Home, Report, Player & About/QR
│   └── util/                           # UpdateChecker, NetworkUtils, QrCodeUtils, TimeUtils
└── res/
    ├── drawable-nodpi/                 # Parallax WebP plates, logo, TV banner & Ollie mascot
    └── font/                           # Fredoka & Nunito TTFs
```

---

## Building & Deploying

### Standard Gradle
```bash
./gradlew testDebugUnitTest assembleDebug
```

### Self-Contained Local Toolchain (ARM64 Linux)
If you keep JDK 17, Gradle, Android SDK 35, and ARM64 `aapt2`/`adb` inside `.toolchain/` (gitignored):
```bash
./build.sh build      # Build debug APK
./build.sh install    # Build & install to connected Android TV
./build.sh adb <...>  # Run local adb
```

### Wireless Debugging (Google TV Streamer)
```bash
adb connect <tv-ip>:5555
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.utube.tv/.MainActivity
```

> **Note on the physical `HOME` button:** Android OS doesn't allow standard apps to intercept the hardware `HOME` button. Pair KuttiPetti with Google TV's **Apps Only mode / Kids Profile** if you want to restrict switching back to the system home screen.

---

## Release Signing & GitHub Actions

To allow seamless in-app upgrades without losing downloaded videos or kid profiles, every release APK should be signed with the **same keystore**.

### 1. Add GitHub Actions Secrets
Encode your `.jks` keystore and add these 4 repository secrets (**Settings → Secrets and variables → Actions**):

| Secret | Value |
| --- | --- |
| `KEYSTORE_BASE64` | Output of `base64 -w 0 .toolchain/signing/kuttipetti-release.jks` |
| `RELEASE_STORE_PASSWORD` | Keystore password |
| `RELEASE_KEY_ALIAS` | Key alias (e.g. `kuttipetti`) |
| `RELEASE_KEY_PASSWORD` | Key password |

### 2. Cut a Release
Push a `v*` tag to trigger [`.github/workflows/release.yml`](.github/workflows/release.yml). Tags starting with `v0.` are automatically marked as **pre-releases**:
```bash
git tag v0.1.0
git push origin v0.1.0
```
Once published, opening **🔒 Hold for Parent** on the TV will show **`New release v0.1.0 available!`** with a one-click **`Update Now`** button.

---

## License

See [LICENSE](LICENSE).

# KuttiPetti — Agent Guide

Android TV app (**KuttiPetti** / കുട്ടിപ്പെട്ടി — "Little Box" for kids) replacing YouTube with a parent-curated local library, 2.5D parallax nature themes, kid profiles, Ollie the Owl watch-time reports, and an embedded Ktor Phone Web UI PWA.

## Key Invariants
- **Package ID**: Keep `applicationId = "com.utube.tv"` (required for in-place upgrades without losing videos, profiles, or watch history).
- **Local Toolchain (`aarch64` Linux)**: Never use global `java`/`gradle`/`adb`. Use `./build.sh`:
  - Build: `./build.sh build --offline --no-daemon`
  - Unit tests + debug APK: `./build.sh gradle testDebugUnitTest assembleDebug --offline --no-daemon`
  - ADB: `./build.sh adb <args...>`
- **Secrets & Toolchain**: Never search, list, or read `.toolchain/` (contains JDK, SDK, Gradle cache, and signing keystore/credentials).
- **Target Device**: Google TV Streamer (`armeabi-v7a`, `192.168.4.48:5555`). Always check `dumpsys audio | grep 'state:started'` before reinstalling so active kids' playback isn't interrupted.
- **Git Workflow**: Never push directly to `main`. Create a feature/fix branch, open a PR, and squash-merge it into `main` (delete the branch after merging).
- **Releases**: Push a `v*` tag to trigger `.github/workflows/release.yml` (`v0.*` tags auto-mark as pre-releases). Release signing uses GitHub secrets (`KEYSTORE_BASE64`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`).
- **Response Style**: Be concise, use micro-edits over full-file rewrites, and pipe verbose Gradle/logcat commands through `tail`.

## Architecture Map
- `app/src/main/java/com/utube/tv/MainActivity.kt` — Screen state machine & Back-button lock (`ProfilePicker` ignores Back).
- `app/src/main/java/com/utube/tv/UTubeApp.kt` — Initializes Room DB, storage, server, and background `yt-dlp` auto-update.
- `app/src/main/java/com/utube/tv/data/` — Room entities (`ProfileEntity`, `CategoryEntity`, `VideoEntity`, `WatchDailyEntity`), DAOs, `AppSettings`, `AppStorage`.
- `app/src/main/java/com/utube/tv/download/VideoDownloadManager.kt` — `youtubedl-android` (`yt-dlp` + `ffmpeg`) queue & oEmbed fast preview.
- `app/src/main/java/com/utube/tv/server/EmbeddedRemoteServer.kt` — Ktor CIO server with 4-digit PIN pairing (`kp_auth` cookie, multi-device) + PWA asset routes.
- `app/src/main/java/com/utube/tv/server/RemoteServerService.kt` — Always-On background Foreground Service (`dataSync`, auto-started by `BootReceiver`, toggleable to Dialog-Only).
- `app/src/main/java/com/utube/tv/ui/BrandTheme.kt` — `FredokaFont`, `NunitoFont`, `UTubeBrandLogo`.
- `app/src/main/java/com/utube/tv/ui/ParallaxBackground.kt` — `ParallaxTheme` enum & 2.5D layered `Canvas` + `graphicsLayer` stage.
- `app/src/main/java/com/utube/tv/ui/Screens.kt` — Profile Picker, Home, Watch Report (Ollie), Media3 Player, About/Pairing dialog, `GlassIconCircle`, `ParentGateCircle`.
- `app/src/main/java/com/utube/tv/util/UpdateChecker.kt` — GitHub Releases checker & `FileProvider` APK installer.
- `app/src/main/assets/web/index.html` — Single-file themed PWA Phone Web UI.

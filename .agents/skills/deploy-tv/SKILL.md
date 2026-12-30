---
name: deploy-tv
description: Safely build and deploy KuttiPetti APK to the Google TV Streamer over wireless ADB without interrupting active kids' video/audio playback.
---

# Deploy KuttiPetti to Android TV

1. Check connectivity (target: `192.168.4.48:5555`):
   ```bash
   ./build.sh adb connect 192.168.4.48:5555
   ./build.sh adb devices -l
   ```
2. **Check active playback before installing** (never interrupt a kid watching):
   ```bash
   ./build.sh adb -s 192.168.4.48:5555 shell "dumpsys audio | grep 'state:started'" || echo "NO_ACTIVE_AUDIO"
   ```
   - If active audio is found, **stop and ask the user** before reinstalling.
3. Build offline if installing local changes:
   ```bash
   ./build.sh build --offline --no-daemon
   ```
4. Install and launch:
   ```bash
   ./build.sh adb -s 192.168.4.48:5555 install -r app/build/outputs/apk/debug/app-debug.apk
   ./build.sh adb -s 192.168.4.48:5555 shell am start -S -n com.utube.tv/.MainActivity
   ```
   *(If upgrading to a signed GitHub Release APK, download it via `gh release download <tag> -R Ranjandas/KuttiPetti -p '*.apk' -D .toolchain/releases` first. Never switch between debug-signed and release-signed without confirming, as Android requires uninstalling first.)*
5. Verify zero startup crashes:
   ```bash
   ./build.sh adb -s 192.168.4.48:5555 logcat -d -t 40 AndroidRuntime:E *:S
   ```

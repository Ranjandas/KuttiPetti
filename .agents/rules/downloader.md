---
trigger: glob
globs:
  - "app/src/main/java/com/utube/tv/download/**"
---

# Downloader Rules (`yt-dlp` + `ffmpeg`)
- Keep `io.github.junkfood02.youtubedl-android:0.18.1` (`library` + `ffmpeg`) with `abiFilters += listOf("armeabi-v7a")` in `app/build.gradle.kts` and `useLegacyPackaging = true`.
- Do NOT call `YoutubeDL.getInstance().getInfo()` before `execute()` on single videos — use `fetchOEmbedPreview()` so Python isn't spawned twice.
- Keep `--concurrent-fragments 16 --http-chunk-size 10M --buffer-size 1M --no-update` for speed (startup already runs `updateYtDlp()` once).
- For `4k`/`best`, prefer HDR streams and merge to `.mkv`; for `1080p`/`720p`/`480p`, prefer `avc1` + `m4a` and merge to `.mp4`.
- Log extraction failures under tag `KuttiPettiDL` for easy `logcat -d -s KuttiPettiDL:*` inspection.

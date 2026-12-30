---
trigger: glob
globs: "app/src/main/assets/web/**"
---

# Phone Web UI (PWA) Rules
- Keep the Phone Web UI as a single self-contained `index.html` served by `EmbeddedRemoteServer`, gated behind 4-digit PIN pairing (`POST /api/auth/pair`, `kp_auth` cookie, QR `?pin=` auto-pair).
- Patch live download progress and TV storage in-place during background polling (`updateStorageBarInPlace`, `updateJobsInPlace`) so cards never re-animate or lose input focus.
- Use the real KuttiPetti logo (`/logo.webp`), bundled TV fonts (`/fonts/fredoka.ttf`, `/fonts/nunito.ttf`), `/manifest.json`, and `/sw.js`.
- Keep CSS theme tokens in sync with `ParallaxTheme` (`data-theme="forest|beach|meadow"` and `THEME_META`).
- Preserve the fixed bottom navigation bar with `env(safe-area-inset-bottom)` padding and rounded pill controls.
- Always syntax-check the extracted `<script>` block with `node --check` before committing.

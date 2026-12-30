---
name: add-parallax-theme
description: Generate and wire a new 2-layer 2.5D parallax nature theme (Layer 1 opaque horizon + Layer 2 transparent foreground/wildlife) into KuttiPetti TV and Phone Web UI.
---

# Add a 2.5D Parallax Nature Theme

Generate **one plate at a time** (avoids Nano Banana concurrency 503/429 limits):

1. **Layer 1 (Opaque Deep Background, 16:9)**:
   - Match the painterly animated storybook art style and warm golden sunlight of `forest_layer1_bg_1798616567201.jpg`.
   - Include only distant sky, clouds, sun rays, and far horizon. Keep edges and foreground empty.
2. **Layer 2 (Cutout Foreground/Midground, 16:9 on flat `#FF00FF`)**:
   - Require a completely flat, solid, unlit `#FF00FF` background everywhere sky/open space shows.
   - Forbid magenta/pink flowers, shells, or fish inside the artwork.
   - Frame left/right/bottom corners with rich nature + friendly animals, leaving a wide open center gap so Layer 1 shines through.
3. **Chroma-key & Convert to WebP**:
   ```bash
   ffmpeg -y -i <layer1>.jpg -c:v libwebp -quality 84 -frames:v 1 app/src/main/res/drawable-nodpi/<slug>_layer1_bg.webp
   ffmpeg -y -i <layer2>.jpg -vf "format=rgba,colorkey=0xFF00FF:0.32:0.15,erosion=coordinates=15:threshold0=0:threshold1=0:threshold2=0:threshold3=255" -frames:v 1 -update 1 /tmp/<slug>_l2.png
   magick /tmp/<slug>_l2.png -channel A -morphology Erode Disk:1.2 -blur 0x0.7 +channel /tmp/<slug>_l2.png
   ffmpeg -y -i /tmp/<slug>_l2.png -c:v libwebp -quality 86 -frames:v 1 app/src/main/res/drawable-nodpi/<slug>_layer2_mid.webp
   ```
   Visually inspect an overlaid composite before wiring in to confirm zero magenta halo.
4. **Wire into App & Web UI**:
   - Add entry to `ParallaxTheme` enum in `ParallaxBackground.kt`.
   - Add `body[data-theme="<slug>"]`, `THEME_META`, and selector button in `app/src/main/assets/web/index.html`.
   - Verify with `node --check` (Web UI JS) and `./build.sh gradle testDebugUnitTest assembleDebug --offline --no-daemon`.

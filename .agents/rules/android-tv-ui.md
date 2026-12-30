---
trigger: glob
globs: "app/src/main/java/com/utube/tv/ui/**"
---

# Android TV UI Rules
- **Buttons & Pills**: Use `44.dp` `CircleShape` icon buttons (`GlassIconCircle`, `ParentGateCircle` with radial hold fill and focus caption) for the top-bar theme switcher, `Watch Report`, and `Hold for Parent`; use `CircleShape` pills for dialog buttons and `← Back`.
- **Typography**: Use `FredokaFont` for display headings, brand wordmark, and profile names; use `NunitoFont` for body, labels, and pills.
- **D-Pad Focus**: Highlight focused interactive surfaces with a `2–3.dp` amber border (`Color(0xFFFDE047)`).
- **Hardware Long-Press**: Never rely on `combinedClickable(onLongClick = ...)` alone on Android TV. Handle `Key.DirectionCenter` / `Key.Enter` / `Key.NumPadEnter` via `onKeyEvent`, latch `triggeredForPress` so repeated `KeyDown` events are consumed, and keep the dialog input guard (~450ms) so held keys don't leak into `Exit App`.
- **Safe Area & Open Stage**: Keep the middle of the screen open on `ProfilePicker` and `Home` so parallax nature scenes and wildlife remain unobstructed.

# Buttons and icons: style A, "Clean line"

The user chose this style on 2026-12-23. It **replaces** the button and icon style in the older reference images. Layout, sizes and features stay the same.

- Picture to match: `reference/style-A.jpg`
- All four options, for comparison: `reference/PresetCam-button-styles.jpg`

## Paste this to start

> On branch `claude/v2-plus-redesign`, read `docs/v2-plus/STYLE-A.md` and `docs/v2-plus/HANDOFF.md`. Change all buttons and icons in the app to style A, on every screen. Match `reference/style-A.jpg`. Keep every feature that works today. Then run the tests and build a new APK.

## What the user did not like

Two-colour icons, pink and yellow buttons, a dark disc with an outline around everything, the icon inside the shutter, and the coloured badges on preset cards.

## Rules

1. **Icons:** Phosphor **Light**, white, one colour, 28 dp in bars and on the photo, 22 dp on cards. No second colour and no accent tint.
2. **No disc, no outline, no box** behind single icon buttons: flash, controls, camera flip, search, add, more, back, grid, heart. The touch area stays 48 dp.
3. **Icons on a photo** get a soft shadow so they stay readable: y 1, blur 5, black 80 %. They must also be readable on a white sky. If the shadow isn't enough there, darken the photo's edge softly; don't bring the discs back.
4. **Active item:** white pill (`#FFFFFF`) with near-black text (`#111111`). This covers zoom, modes, chips, tabs and segments. Items that aren't active are white text with no background.
5. **Main action** (Use, Try, Allow, Save, Use again): white pill, near-black text.
6. **Second action** (Not now, Cancel): white text only.
7. **Shutter:** white ring 3 dp, white centre, nothing inside. No coloured ring and no glow. While recording, the centre is red.
8. **Zoom row, mode row and action bar:** no background and no border.
9. **Preset cards:** no coloured badge. Only the photo, name, one line and a thin heart. The heart is filled white when it is a favourite.
10. **Preset name on the camera:** white, not coloured.
11. **Colour** comes from the photos and the soft light around them. The one exception is red for recording. Selected thumbnails get a white border.
12. **Text:** Figtree, SemiBold for labels. Nothing heavier on buttons.

These rules also apply to sliders and dials: white track and white value, no accent colour.

## Where to change it

Start with the shared parts, so most screens change at once:

- `ui/halo/DuoIcon.kt`, `DuoIcons.kt`: draw one path in one colour, from the Light icon set. The set is in the npm package `@phosphor-icons/core` 2.1.1, folder `assets/light`. Keep the MIT notice.
- `ui/halo/GlassControls.kt`: `GlassButton`, `ModeDock`.
- `ui/halo/HaloUi.kt`: `AccentButton`, `HaloChip`, `GlassTag`, `PlainIconButton`.
- `ui/components/CameraControls.kt`: `ShutterButton`, zoom row, gallery thumbnail.
- `ui/components/ThinSlider.kt`, `ui/halo/ArcDial.kt`, `ui/halo/ControlsSheet.kt`.
- `ui/theme/Theme.kt` and `LocalAccent`: white for controls.
- Then check every screen for its own colours, badges and outlines.

## Two bugs to fix at the same time

Both are visible in the user's phone screenshot of Photo mode:

- The preset name sits across the lower edge of the photo. It must be fully below it.
- "Pro" is cut off in the mode row, next to the dots button. Every mode name must be whole, or the row must scroll.

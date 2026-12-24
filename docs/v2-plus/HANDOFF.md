# PresetCam V2 Plus: handoff

Written 2026-12-23. Continue from here in a new session.

> **New style, chosen by the user:** buttons and icons now follow [`STYLE-A.md`](STYLE-A.md). Where this file or an older picture shows two-colour icons, accent buttons or glass discs, STYLE-A wins.

## Paste this to start

> Continue the PresetCam V2 Plus redesign. Work on branch `claude/v2-plus-redesign` and read `docs/v2-plus/HANDOFF.md` first. Finish every remaining screen, compare each with the reference images, then run the tests and build a new APK.

## What the user asked for

1. **First: put the complete V2 Plus design into the real app.** Every screen and every small detail. The first test APK had only part of it, and the user was not happy with that.
2. **Then: improve photo quality** in repeated cycles of change, measure and review, until the ratings are as high as they can honestly go. Nothing that works today may break.
3. Preset choosers use sample photos, not the live camera picture. (Done.)

The user prefers simple English and short, direct messages.

## Source of truth for the design

| What | Where |
|---|---|
| Reference pictures | `docs/v2-plus/reference/*.jpg` |
| Prototype (open `index.html`; 412 x 892) | `docs/v2-plus/prototype/` |
| Layout numbers per screen | `prototype/screens.js` |
| Behaviour | `prototype/app.js` |
| Colours and type | `prototype/lib.js` |

## Status

| Part | State |
|---|---|
| Camera, preset ring, ambient light, controls | Done, pushed |
| Presets page with sample photos | Done, pushed |
| Pro dial, Portrait knobs, Night hold still, Video details | Done, pushed |
| Viewer, Looks, gallery grid | **Started**: shared parts only, screens still have the old look |
| Editor and Compare | Not started |
| Make a preset, Settings, Welcome | Not started |
| Camera detail check (Controls sheet) | Not started |
| Tests, lint, new APK | Not run on the latest commits |
| Photo quality, cycle 1 | Half done on branch `claude/photo-quality` |

## Next: viewer, Looks and grid

Ready but not used by any screen yet (they compile; no tests yet):
- `ui/halo/PhotoStage.kt`: `PhotoFit.size`, `rememberPhotoLight(bitmap)`, `HaloMessages`.
- `ui/gallery/PhotoRecipe.kt` and `MediaLibrary.recipe(item)`: what a photo was made with, read from its EXIF.
- `GalleryDays.moment(...)`: "Just now", "5 min ago", "Today, 14:32".
- 52 more two-tone icons in `ui/halo/DuoIcons.kt`.

### Viewer (`ui/gallery/ViewerScreen.kt`, reference `3-gallery.jpg`)
- Soft light from the photo behind it: `Ambience(light, opening = { Rect.Zero }, corner = 0.dp)`.
- Top: 44 dp back disc, centred moment and "1 of 8", grid disc ("All photos"), dots disc.
- Photo 388 x 517, corner 36, at y 102. Other shapes fit inside that place. A tap hides the bars and the photo fills the screen; zooming does the same.
- Recipe card 364 x 68, corner 28, over the photo's lower edge: 44 dp picture with accent border, name, detail, "Use again" (40 dp high). Show "Use again" only when the preset name is known and still exists. It needs `presets` and `onUsePreset` passed from `MainActivity` through `GalleryScreen`; call `selectPreset(id)` and go to the camera.
- Filmstrip: tiles 48, corner 16; the selected one 64, corner 20, 3 dp accent border; starts at the left. Planned: scroll position maps to the photo number so dragging still scrubs. `FilmstripMathTest` in `GalleryAccessTest.kt` must change with it.
- Action pill 380 x 80, corner 36, icons with labels: Favourite, Edit, Looks, Share, Delete.
- In landscape: photo fills the height, no filmstrip or card.
- Keep zoom, double tap, video play, favourites, delete with Undo, Details, "Open in phone's gallery".

### Looks (`ui/gallery/LooksSwipeView.kt`, reference `4-looks.jpg`)
- Photo 412 x 549, corner 36, y 64. Before/after split with a white line and a 44 dp handle, tags "Before" and "After", look name bottom right in Display.
- Chips All, Warm, Vivid, Soft, Cinematic, B&W. Strip 60 x 80, selected 72 x 96 with a gold border.
- Bottom row: X (48), drop icon, strength slider, percent, gold tick (48).
- A swipe on the photo changes the look; a drag on the line moves the split.
- Strength goes to 150 % in the design. Today it stops at 100 % in `LooksSwipeMath`, `LookCopySaver.gradeFor`, `PhotoDocument.withLook` and `EditorLookMath`. Raise all four together, with their tests, or the editor will quietly lower a saved look. Above 100 % blend towards a second render at 150 %.
- Planned: the tick saves a copy and returns to the viewer on that copy.

### Grid (`ui/gallery/GalleryScreen.kt`)
The prototype has no grid. Use the same language: `PageTop`, `GlassButton`, `HaloChip`, `HaloType`, rounded cells. Keep search, albums, select, scan, join, paste edits and the pinch for columns.

## After that

**Editor** (`5-editor.jpg`; `ui/editor/EditorScreen.kt`)
- X, undo, redo (44) and gold Save. Photo 340 x 453, corner 32, with an Auto pill and a 48 dp hold-to-compare button.
- Tabs Light, Colour, Effects, Detail with a gold 18 x 3 underline. 56 dp knobs with value rings (reuse `ValueRing`), value in Title, arc dial radius 286 (`ArcDial`, `DialShape.EDITOR`).
- Bottom pill 380 x 64: Looks, Adjust, Compare, Crop.
- Compare: split view and a card listing the changes.
- The app has more tools than the prototype (Portrait, AI, curves, masks). Keep them all reachable.

**Make a preset** (`7-make-preset.jpg`; `ui/PresetEditorSheet.kt`)
- Live photo 380 x 300 with a "Live" tag, icon, name, "Starts from ...". 8 colour swatches, look strip 64 x 80, sliders Strength, Light, Warmth, Grain, and "Save preset" 380 x 56.

**Settings** (aqua): "Your camera" title, wide presets tile, four 184 x 124 tiles (Photo, Video, Gestures, Backup), then a card of rows.

**Welcome** (`ui/onboarding/FirstRunTour.kt`): "What do you love to shoot?", six picture tiles, "Start shooting"; the picks reorder the ring.

**Controls sheet**: Flash tile 380 x 96 with a line of explanation, Timer tile, Frame tile with drawn shapes, 60 dp discs, "All camera settings" row. Its background is too transparent now: the ring shows through.

**Icons**: replace the remaining Material `Icons.*` under `ui/` with `Duo.*`. `docs/v2-plus/add-icons.py` adds more from `icons.json` (fix the paths inside it first).

## Rules in this code

- Under `ui/`, no raw `tween`, `spring` or `keyframes` outside `Motion.kt` (a test checks this).
- Text contrast 4.5:1 over a white sky; touch targets at least 48 dp; respect reduced motion.
- Keep content descriptions, or update the `androidTest` files that look for them.
- Never use a bare `git stash`. Work only on the `claude/...` branches, never `main`. No pull request unless the user asks.
- Keep the licence notes for Phosphor (MIT), Figtree (OFL) and the HDR+ photos (CC BY-SA) in `res/raw/third_party_notices.txt`.
- Never commit the owner's face photos or phone screenshots.

## Checks before the next APK

- `./gradlew :app:testDebugUnitTest :app:lintDebug :app:compileDebugAndroidTestKotlin :app:assembleDebug`
- Tests may still look for removed parts: `ProPanel`, `RetouchBar`, "Show looks".
- Add tests for `HoldProgress`, `ProScale`, `ArcDial`, `PhotoRecipes`, `PhotoFit`, `GalleryDays.moment`.
- UI pictures without a phone: `docs/v2-plus/ui-simulator/`. It ran as a unit test with Robolectric. Its paths point to the old container, so change them.
- CI run 51410710883 (on bf160aaf) was not looked at.
- `ui-tests.yml` uses the user's Actions minutes: ask before starting it.
- Look at `sample_townhall.webp`, and check the sentence "one brand logo was blurred" in the notices, or remove it.
- Nothing here has been tested on a phone or an emulator by Claude.

## Photo quality (branch `claude/photo-quality`)

Full review: `docs/v2-plus/photo-quality-review.md` (5.5 out of 10 before the work).

On the tuning photos, cycle 1 lowered the mean colour error from 8.64 to 4.78. The noise figure for flat areas rose from 1.21 to 2.15, so that needs a look. The church photo is still too dark.

Left in cycle 1:
- Pass `effectiveFrames` in `CameraEngine.developRawFusion`. Until then the app doesn't get that part.
- Unit tests, an off switch, a softer start for night brightening, keep the colour space in `PhotoFilter.kt`, an honest label in `MultiFrame.kt`.
- Unit tests and a build have not been run on this branch.

Later: lens-aware ISO, RAW merge for Night and Smart, better alignment, a true gain map, 0.6x distortion.

The bench is in `docs/v2-plus/photo-bench/`. The photos are not included (2 GB): `fetch.py` is the download script; its paths also point to the old container. Keep the 10 judge photos for judging only and never tune on them.

Photos from the user's phone would help most: daylight 1x, a dim room at 1x and 5x, a person by a window, a bright window from inside, a street at night. Each one with PresetCam, then with the Samsung camera.

Be honest about limits: other apps can't use Samsung's own multi-frame processing, 50/200 MP, 4K60 or 8K.

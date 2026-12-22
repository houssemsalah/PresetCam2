# PresetCam UX, UI and feature analysis

22 December 2026 · branch `claude/presetcam-0.14.0-auto-colour` · evidence: the code (file:line in each section) and screenshots from the Android 17 emulator (API 37.2) test runs.

Effort figures are estimates. "Emulator" means the item can be tested on the Android 17 emulator in CI; "phone" means it needs the real device.

## Summary

### Bugs found while analysing (fix first, small)

| Bug | Where | Section |
|---|---|---|
| Permission screen title is black on black, unreadable | PermissionScreen.kt:38 | 4 §0 |
| Quick shutter never works with the default "Hold the shutter = Record a video" (fire-on-press is turned off silently) | CameraScreen / CameraControls | 1 §11, 4 §0 |
| No global flash row in Settings; flash is stored per preset, so changing preset can switch it back on | SettingsScreen, presets | 1 §12, 4 §0 |
| "Shutter speed priority" row actually chooses quality vs speed | SettingsScreen | 4 §0 |
| Five rows greyed out with no reason given | SettingsScreen | 4 §0 |
| The recording start beep plays before the recorder starts and may be recorded into the video (phone check) | CameraEngine sound paths | 1 §10 |
| TalkBack can lose the Stop button and the thumbnail: the recording timer changes the spoken label every second, and the whole camera screen recomposes about 30 times a second because live sensor info is read at the top level | CameraScreen.kt:203 | 1 §13, X9 |
| The Lightroom importer is finished but nothing calls it; importing a .cube LUT ends in a message pointing to a feature that doesn't exist | presetimport/, SettingsScreen | 2 §B6 |
| The editor has no looks and no crop/rotate screen, although the crop engine exists | ui/editor | 3 §0 |
| The editor keeps the full-size photo in memory (up to 256 MB) | EditorViewModel | 3 other findings |
| Tapping a preset row in Settings exports it instead of opening it | SettingsScreen ~520 | 2 §B5 |

### Root causes behind most of the "doesn't feel right" items

1. **Camera screen:** the bottom controls and chip rows stack upwards into the preview, so chips sit half on the image and half on black and the view feels small. Fix: fixed zones with a measured height budget, preview centred in what is left (1 §0, §1).
2. **Presets and looks:** categories exist in the data but no screen uses them; 51 presets and 20 looks sit in flat strips (12 presets unreachable from the camera strip in the emulator test) (2 §0, §B1).
3. **Settings:** about 115 rows in one list (64 settings + 51 presets), Backup at the top, Camera Lab and Diagnostics at the bottom (4 §1).
4. **Editor:** tools in one long row (20 portrait tools), the photo resizes on every tab switch, no Share (3 §F9, other findings).

### Your requests: where each is answered

| Request | Proposal in short | Section |
|---|---|---|
| Gallery access (thumbnail opens the editor today) | Tap opens a PresetCam viewer of recent shots (own photos need no permission; the system photo picker for others); Edit, Share, delete with Undo, open in phone gallery | 1 §8, 3 §B7 |
| Apply presets/filters to a gallery photo by swiping | One GPU view blends the current and next look along the finger; under 20 MB extra; save as copy at full size. An **Intensity slider (0–100 %, can only reduce the look, never add more)** sets how strong the chosen look is, live, and is saved with the photo. Looks, grade, retouch and finish apply to a taken photo; exposure, ISO, lens, HDR and RAW cannot | 3 §B8 |
| Presets and filters fill the screen | One strip of favourites with a colour preview dot, an "All" sheet with category tabs, search and cards; filters move into an "Adjust" sheet | 1 §7, 2 §B1 |
| Camera view looks small / black around it | Zone layout and centred preview; mockups | 1 §0, §1 |
| Icons on presets and filters | Category icons from the icon set already in the app; live mini previews for looks | 2 §B3 |
| Group by category | Preset groups (about 10 misfiled presets listed, fixed without changing saved presets) and look groups | 2 §B2 |
| Settings preset list closed by default | One "Presets" row opening a preset manager with search | 2 §B5, 4 §1.3 |
| Create presets by importing files | Import first: files, folder or zip; Lightroom .xmp/.lrtemplate/DNG and .cube; preview before keeping; auto category; duplicates handled | 2 §B6 |
| Turn off camera sounds | Separate photo / recording switches, quick toggle on the camera screen, follow silent mode, keep the beep out of the video; greyed with the reason where the law forces it | 1 §10, 4 §5 |
| A cool, pro app icon | Three vector concepts (A "Graded aperture" recommended), monochrome layer for themed icons, splash screen, shortcuts | 4 §3 |
| Other UX and UI improvements | Top bar with overflow, mode row, "Before" label, notices, one-handed reach, start frame, zoom, video time left, editor tool tabs, named history, settings home, first run, empty states, undo instead of confirm, accessibility (14 issues), motion system, light theme for non-camera screens | 1, 3, 4 |

### Decisions needed from you

1. Swiping on a taken photo: looks only (recommended), or presets too?
2. Name for looks + imported styles shown to users: "Filters"?
3. Favourites on the strip: limit 8, or unlimited?
4. Presets that only add a colour (Vivid, Muted fade, Vivid everyday, True tone): rename, keep, or remove?
5. Camera sound quick toggle: mute everything, or only the photo click?
6. App icon: concept A, B or C (section 4 §3.2)?
7. Skin protection in looks: always on (today), or a per-look option?

### Plan (phases, each tested on the Android 17 emulator, with screenshots)

| Phase | Content | Estimate |
|---|---|---|
| 1. Fixes and declutter | The bugs above; sounds split and toggle; global flash; quick shutter; TalkBack stability; favourites strip + All sheet with categories, icons and search; Settings preset list closed; undo snackbars | about 60–70 h |
| 2. Import and identity | Import-first presets and styles with preview; new app icon, splash, shortcuts; first run and empty states | about 45–55 h |
| 3. Gallery | Viewer of recent shots, swipe between looks, save as copy, share, delete with undo; looks and crop in the editor; editor tool tabs | about 80–100 h |
| 4. Layout and polish | Camera zone layout (two options to pick from screenshots), Pro layout, rotation of icons, settings home with sections, motion system, accessibility pass, optional light theme | about 90–110 h |

The four detailed sections follow.

# 1. Camera screen: deep UX/UI analysis (Android 17)

Evidence:
- **Code:**
  - `app/src/main/java/com/presetcam/ui/CameraScreen.kt` (CS)
  - `ui/components/CameraControls.kt` (CC)
  - `ui/components/ModeCarousel.kt` (MC)
  - `camera/CameraEngine.kt` (CE)
  - `AssistantSettings.kt`, `CameraExtras.kt`
- **Screenshots:** emulator API 37.2 tour, in `scratchpad/r/tour/ui-gallery/screens/`. Abbreviated below as `015`, `011`, `008`, `009`, `022`, `004`, `002`. There is also `005-FAIL-editor-survives-turning.jpg` (rotation run) and `008-P25-recording.jpg` (front camera).

Effort scale:
- S = 2 h or less
- M = 2–8 h
- L = more than 8 h

Each estimate includes the emulator check.

Who this affects:
- **casual:** point-and-shoot users
- **creator:** preset and look users
- **pro:** PRO / PRO VIDEO users
- **a11y:** TalkBack users

---

## 0. Root cause behind most items: one vertical stack fights the preview

The screen is a `Box(fillMaxSize, Black)` with three layers:

1. **The viewfinder** (CS:431–437):
   - In 3:4 it is top-aligned under `statusBarsPadding + QUICK_BAR_HEIGHT (56dp)`.
   - In 9:16 ("tall") it is centred and full-bleed.
2. **ViewfinderCluster** (CS:609–701, 1283–1345): a vertical Column of chips pinned above the bottom controls.
3. **The bottom controls Column** (CS:702–883), from top to bottom:
   - ProPanel / ProMonitorToggles / ZoomPills (Pro)
   - LookStrip + FilterPanel, **or** PresetStrip
   - VideoKindChips
   - ModeCarousel
   - the shutter row (36dp horizontal padding, 14dp vertical)

The bottom column measures its own height. The cluster sits on top of it, and the viewfinder ignores both. So every extra row:

- pushes the cluster **up into the preview** (chips straddle the preview's bottom edge in `015`, `004`, `002`, `011`);
- and, in 3:4, never uses the black band under the preview for anything but chips.

Most of the layout items below (C1, B1, F2, F5, F4, the Pro crowding) are symptoms of this. The fix is a **zoned layout with a budget** (section 1). The per-item fixes assume it.

---

## 1. #6 / C1: viewfinder small, black space

**1. Current state**
- CS:431–437: `aspectRatio(viewfinderRatio)`, top-aligned at `statusBars + 56dp`.
- On a 1080×2400 emulator in 3:4, the preview spans y≈275–1715, which is 60% of the screen height.
- **`015-looks-open.jpg`:** the bottom ≈685 px is black. It holds three chip rows (looks, filters, modes). Single/Smart/HDR chips and the status line sit across the preview's bottom edge.
- **`004`:** "Before" floats in the black band.
- The bottom column's background is an opaque gradient: alpha 1.0 in 3:4, 0.75 only when tall (CS:~705).

**2. Problem and who it hurts**
- *Everyone.*
- The preview looks "small in a black frame". The user said: "between the black and the cadre … not user friendly".
- Controls are not aligned with the frame: chips half on the image, half on black. This looks broken, not designed.
- *Creators* cannot judge a look because the chips cover the bottom 15% of the image.
- 3:4 on a 20:9 phone always leaves about 40% of the height outside the frame. The question is only how that space is used.

**3. Proposal: three fixed zones, one rule each**

```
 ┌──────────────────────────────┐  status bar
 │ ⚙  ⚡A  ⏱  3:4  12M  ✦  ⓘ  ☰ │  Zone T: quick bar 48dp, transparent over black
 ├──────────────────────────────┤ ← preview top (3:4)
 │ [Mirrored][HD 30]   ● 00:03  │  Zone P-top: tags (max 1 row)
 │                              │
 │           PREVIEW            │  Zone P: only transient overlays
 │                              │  (reticle, level, toast-chips)
 │  ⚠ 4K→720p                 ›  │  Zone P-bottom: ONE status pill row, max 1 line,
 │ ISO 200 · 1/100 · f/1.8 · 58°│  12dp above the preview edge, never crosses it
 ├──────────────────────────────┤ ← preview bottom
 │ (Single)(Smart)(HDR)   .5 1 2│  Zone B1: context row (mode chips OR zoom)  44dp
 │ ★Portrait  Street  Film ▸All │  Zone B2: shelf (presets OR looks)          52dp
 │   PHOTO  · VIDEO · PRO  ·  … │  Zone B3: mode carousel                     40dp
 │  ▣        ( ◯ )        ⟲     │  Zone B4: shutter row                       96dp
 └──────────────────────────────┘  nav bar
```

**Rules**
- **Measured budget.** Use `BoxWithConstraints` and compute `bandH = screenH − topInset − 48dp − previewH − navInset`.
  - If `bandH ≥ B1+B2+B3+B4` (232dp), lay the zones out in the black band and keep the preview clear.
  - If not (small screens, 9:16, Pro), the zones **overlay the preview** on a 0.55-alpha scrim. Only B3 and B4 get the scrim; B1 and B2 sit on a translucent pill.
- **Never two chip rows in B1/B2.** The filter row (`015`) moves into a sheet (B1 item).
- **Preview position, 3:4 option** ("centre in available space"): instead of pinning the preview to the top, vertically centre it between the quick bar and B3. This gives balanced black above and below, the way Samsung and Pixel do it at 3:4. Offer it as the default; keep a top-aligned fallback when `bandH` is tight.
- **Full-screen 3:4 option** (stretch goal): Settings › Viewfinder › "Fill screen", meaning FILL_CENTER with crop guides showing the 3:4 capture area. Pixel does this for 9:16 only. Not recommended as the default because it misrepresents framing.

**Edge cases**
- Landscape device rotation (see C5): the zones stay put and only the icons rotate.
- Fold or tablet widths: `bandH` grows, so everything fits.
- 1:1: a big band. Put the cluster inside the band.
- 16:9 photo: `aspectRatio(9/16)` already goes "tall".
- Gesture nav versus 3-button nav: `navigationBarsPadding` must be applied once, on B4 only.

**4. Implementation**
- `CameraScreen.kt`:
  - extract the `CameraLayout(budget)` composable;
  - replace the `align(TopCenter)/padding(top=QUICK_BAR_HEIGHT)` branch with a `Layout {}` that measures the bottom column first, then places the preview centred in the remaining space;
  - pass `overlay: Boolean` down to ViewfinderCluster and the bottom column so they pick the scrim.
- **ViewfinderCluster:** constrain it to `previewRect` (pass the preview `Rect` via `onGloballyPositioned`) and clamp its bottom to `previewBottom − 12dp`.
- **Risks:**
  - The `PreviewView` must not be re-created when its parent re-measures. Keep the same `AndroidView` key, or a black flash appears (F7).
  - Tap-to-focus coordinates: these use the PreviewView's own coordinates, so they are safe. The overlays (GridOverlay, SafeZoneGuides, FocusReticle, TrackingOverlay) are children of the preview box and move with it.
  - The UI tests that look for elements by y-position must be re-baselined.

**5. Effort:** L (10–14 h): layout 6 h, cluster clamp 2 h, test fixes and baselines 3 h.

**6. Testing**
- **Emulator:** run the screen tour in 3:4, 1:1, 9:16 and 16:9.
  - Assert by screenshot that no chip bounds intersect the preview edge. Use UiAutomator bounds: each chip's `bottom < previewBottom` or `top > previewBottom`.
  - Run at font scale 1.3 and at display size "Large".
- **Phone:** perceived balance on the real panel, and the gesture nav inset.

---

## 2. F3: top bar icons (QuickBar)

**1. Current state**
- CS:1000–1102 has 9 controls in 56dp: Settings, Flash ("$label for this preset", CS:1041), Timer, aspect *text*, resolution text "12M", Ultra HDR, Looks ✦ (1088–1098), Info ⓘ (1099), Tune "Edit preset" (1100).
- `QUICK_ICON_SIZE = 40.dp` (CS:925): the comment says "all nine fit on 360dp".
- QuickIcon (CS:1160–1176): a bare IconButton. Accent tint when active; no label, no tooltip.
- **`008`:** only 4 icons in Video, so the bar shifts and icons change position between modes.
- **`022`:** ⓘ in the accent colour is the only sign of state.

**2. Problem and who it hurts**
- *Casual:*
  - ✦, ⓘ and ☰ (Tune) are not self-explanatory.
  - "Edit preset" behind a tune icon is the most powerful control, but it is unlabelled.
  - Positions jump between modes, which hurts muscle memory.
- *Pro:* 40dp targets are under the 48dp minimum, and they sit 8dp apart (mis-taps).
- *a11y:* fine (each has a contentDescription), but none have `stateDescription` (flash mode, timer value).

**3. Proposal**

```
 ⚙   ⚡A   ⏱3   3:4   12M   HDR   ✦   ⋯
```
- **Fixed slots.** Left to right: Settings, Flash, Timer, Ratio, Resolution, HDR. Then the mode-specific slot (Looks in photo modes, Mic in video) and the overflow ⋯.
  - A control that doesn't apply in a mode is **disabled at 38% alpha** instead of removed, so nothing jumps.
- **Move Info ⓘ and Tune** into ⋯, which opens a small menu:
  - "Sensor info" (toggle)
  - "Edit this preset"
  - "Grid & level"
  - "Arrange modes"
- **Values as glyph badges:** "⚡A", "⏱3", "12M". This is already done for ratio and resolution; extend it to flash and timer.
- **First-run coach mark:** a one-time tooltip row the first time the camera opens. Store `seenQuickBarTips` in DataStore.
- **Long-press** any icon shows a `PlainTooltip` (Material3) with its name.

**Edge cases**
- 360dp width: 8 slots × 44dp = 352dp. It fits with 48dp touch targets via `minimumInteractiveComponentSize` and 44dp visuals.
- RTL: slot order mirrors automatically (Row). Make sure the timer glyph doesn't mirror.

**4. Implementation**
- QuickBar (CS:1000–1102):
  - convert it to a slot list `List<QuickSlot(id, enabled, icon, badge, onClick, onLongClick)>`;
  - QuickIcon gets `Modifier.minimumInteractiveComponentSize()` and `TooltipBox`;
  - semantics get `stateDescription`.
- Overflow: `DropdownMenu` anchored to ⋯.
- **Risk:** tests that tap "Show live sensor info" or "Edit preset" by description must go via the overflow. Update `tools/ui-tests` selectors.

**5. Effort:** M (5–6 h).

**6. Testing**
- **Emulator:**
  - In each mode, dump the UiAutomator tree and assert that the slot x-positions are identical across modes and every bound is ≥48dp.
  - Long-press shows a tooltip.
  - TalkBack: in the accessibility-tree dump, flash reads "Flash, Auto".
- **Phone:** thumb reach in one hand (F6).

---

## 3. F1: mode row clipping ("PRO" / "PR" / "V")

**1. Current state**
- MC:77: a `LazyRow` with snap fling, `contentPadding = maxWidth/2 − 44dp`, uppercase 14sp labels.
- No edge fade, so labels are cut hard at the screen edge.
- **`015` / `011`:** "PRO" is shown where the label is "PRO VIDEO", and "PR" or "V" fragments appear at the edges. The user reads "PRO PRO" because one "PRO" is cut from "PRO VIDEO" next to the full "PRO".

**2. Problem and who it hurts**
- *Everyone:* the clipped labels read as duplicates or garbage, and "PRO" vs "PRO VIDEO" cannot be told apart.

**3. Proposal**
- **Horizontal fade mask** on the row: `graphicsLayer { compositingStrategy = Offscreen }` plus `drawWithContent { drawRect(Brush.horizontalGradient(0→1 over 32dp … 1→0), blendMode = DstIn) }`. A partly visible label then reads as "more this way", not as a cut word.
- **Rename the long label:** "PRO VIDEO" becomes "PRO ▶" or "CINE". Alternatively use two-line labels capped at 10 characters. Recommended: **"PRO VIDEO" → "CINE"** (short and distinct). Also cap every label at 9 characters in `Arrange modes`.
- The selected item is bold, accent colour, 15sp. Unselected items are 13sp at 70% white.
- A small dot under the selected label.

```
  ░PHOTO   VIDEO   [ PRO ]   CINE   NIGHT░
              ˙˙˙       •
```

**Edge cases**
- RTL: the snap direction mirrors (LazyRow does this).
- With 2 modes enabled the content padding still centres them.
- Font scale 1.3: the 9-character cap keeps them single-line.

**4. Implementation:** `ModeCarousel.kt`, about 30 lines, plus the mode label strings (`strings.xml`). Low risk.

**5. Effort:** S (1.5 h).

**6. Testing**
- **Emulator:**
  - Screenshot every mode selected. OCR or visual check that no partial word is shown at full opacity.
  - UiAutomator: the label text "CINE" exists.
- **Phone:** nothing specific.

---

## 4. F2: "Before" label

**1. Current state**
- CS:~1330: `HoldChip("Before")`, shown when a look, filter or retouch is active (`showBefore`, CS:609–701).
- **`004` / `002`:** plain "Before" text in the black band with no affordance.
- **`005-FAIL…`:** visible next to the thumbnail's edit badge.

**2. Problem and who it hurts**
- *Casual / creator:* it is unclear that you must **press and hold** it, or what "before" refers to.
- It is a text button with no border, so it looks like a caption.

**3. Proposal**
- Replace it with a **compare icon (◐) inside the preview's top-right corner**, labelled "Hold to compare". When pressed, the chip shows "Original" and the preview drops the look. Release restores it.
- Extend the gesture: **press-and-hold anywhere on the preview with two fingers**, or long-press the active look chip in the shelf. Both are compare gestures (Lightroom and VSCO convention).
- On the first use, a coach toast: "Hold ◐ to see without the look".

```
 ┌──────────────────────────── ◐ ┐   pressed:  ┌─────────────── ORIGINAL ◐ ┐
```

**Edge cases**
- Only show it when there is a difference (`lookActive || filterActive || retouch`). This is already the case.
- While recording: hide it (compare during recording is confusing).
- TalkBack: double-tap-and-hold works with a custom action "Show original", toggled.

**4. Implementation**
- Move the HoldChip from the cluster to the preview's top-end overlay. Keep the existing `onBefore(pressed)` callback.
- Add `semantics { customActions = [Show original / Show look] }`, because TalkBack cannot "hold".

**5. Effort:** S (2 h).

**6. Testing**
- **Emulator:** UiAutomator `longClick` on ◐, then screenshot. The mean colour differs from the release frame (the emulator's virtual scene is enough). Check the TalkBack custom action through `AccessibilityNodeInfo.actionList`.
- **Phone:** none.

---

## 5. F5: info line (StatusLine and Live3A duplication)

**1. Current state**
- StatusLine: "Auto lens ISO 200 1/100 58° f/4.0" (`008`).
- Live3AOverlay (CC:322–343) when ⓘ is on: "ISO 200 1/100 F 0.50m 1.0mm" plus "AE … AF … AWB …" (`022`).
- **"F 0.50m" means focus distance**, but it reads as an f-number. "1.0mm" is the focal length, which StatusLine shows as an angle (58°).
- **Live3A update rate:** `_live3A.value = Live3AState(…)` at CE:3785 runs per capture result (30 Hz). The whole CameraScreen collects it at the top level (CS:203), so it recomposes the whole screen per frame.

**2. Problem and who it hurts**
- *Pro:* duplicated, inconsistent units; "F" is ambiguous.
- *Everyone:* the always-on status line adds a row over the preview.
- *Performance:* 30 Hz recomposition of the root composable can cost battery and drop frames. This needs verifying with Layout Inspector recomposition counts.

**3. Proposal**
- **One line, one place.** The StatusLine shows ISO, shutter, aperture, focal length *only* in PRO/CINE or when ⓘ is on. In auto modes it shows **nothing** unless something is notable (for example "Night 3 s" or "Macro").
- **Live3A** (ⓘ on) becomes a compact two-row HUD in the top-left. It uses its own units and never repeats StatusLine:

```
 ISO 200   1/100   ƒ1.8   24mm
 ⌖ 0.50 m   AE ✓   AF ⟳   AWB 5200K
```
  - Focus distance uses ⌖ (or "Focus 0.50 m").
  - Focal length is "24mm (35mm-eq)", computed from `LENS_INFO_AVAILABLE_FOCAL_LENGTHS × crop factor`.
- **Performance:** read `live3A` only inside the HUD composable (pass the `StateFlow`, collect it there). Also sample it at 10 Hz (`sample(100)`) for display.

**4. Implementation**
- CS:203: drop the root collect. Pass `viewModel.live3A` to `Live3AOverlay` and the StatusLine.
- CC:322–343: change the format.
- Add a crop-factor helper in CameraEngine (sensor physical size `SENSOR_INFO_PHYSICAL_SIZE`).
- **Risk:** the emulator reports a fake focal length. Units are only verifiable on the phone.

**5. Effort:** M (4 h, including the recomposition fix).

**6. Testing**
- **Emulator:**
  - Layout Inspector recomposition counts before and after (the root should be at 0 per second when idle).
  - Screenshot `022` shows no duplicate ISO.
  - Unit-test the formatter (`FocusDistanceFormatTest`).
- **Phone:** the real focal length and the 35mm-equivalent values.

---

## 6. F4 / A1: notices "(+1)" and limits before the shot

**1. Current state**
- **WarningChip** (CS:1484–1498):
  - shows the first warning plus " (+N)";
  - `liveRegion = Polite`;
  - its click label is "Open preset editor";
  - `onWarnings = viewModel::openEditor` (CS:697), so a tap opens the **preset editor**.
- **LimitsCard** (CS:1454–1479): opens by default and lists every limit; `liveRegion = Polite`.
- **`008`:** "4K isn't available here, so it records 720p (+1)" stays during recording (`009`) and in P25 ("1080p isn't available … (+1)").

**2. Problem and who it hurts**
- *Everyone:*
  - "(+1)" hides the second notice, and there is no way to read it except opening the editor, which is a surprising destination.
  - The chip stays forever during recording and covers the preview.
- *a11y:* polite live regions re-announce on every recomposition when the text object changes (see A4).
- *Creator:* the warning is right (the preset asks for 4K, the device gives 720p) but it offers no action ("use best available" or "switch lens").

**3. Proposal**
- **Notice pill plus count badge:** `⚠ 720p instead of 4K  ·  2 ›`. A tap opens a **bottom sheet "Before you shoot"** (not the editor). It lists every limit. Each row has:
  - an icon;
  - a one-line reason;
  - an optional fix button ("Use 1080p", "Switch to main lens", "Edit preset ›").
- **Lifecycle:**
  - show it for 4 s when the preset or mode changes, then collapse it to a small ⚠ dot next to the mode name;
  - hide it while recording;
  - re-show it only when the set of warnings changes. Compare via a `warnings.hashCode()` key.
- **Severity:**
  - *blocking* (the shot will be wrong): amber;
  - *info* (a minor substitution): grey;
  - the LimitsCard is merged into the sheet and is no longer open by default.

```
 Before you shoot                                  ✕
 ⚠  Records 720p — this lens can't do 4K    [Use main lens]
 ⓘ  Ultra HDR off — not with this filter     [Why?]
                                            Edit preset ›
```

**Edge cases**
- Warnings that appear mid-recording (thermal) need their own non-blocking toast.
- TalkBack: announce once, using `LiveRegion` only on the collapsed pill, with **stable text**.

**4. Implementation**
- `ViewfinderCluster` (CS:1283–1345):
  - replace WarningChip and LimitsCard with `NoticePill` and `NoticeSheet` (ModalBottomSheet);
  - state: `noticeExpandedKey` in `rememberSaveable`.
- Re-route `onWarnings` from `openEditor` to the sheet.
- The fix actions call the existing ViewModel setters (resolution and lens). Map each warning type to an optional action; this needs a `Warning.fix` field, which is a data-model change in the warnings producer.

**5. Effort:** M–L (8 h).

**6. Testing**
- **Emulator:**
  - In Video mode a 4K preset gives the 720p warning, the same as `008`.
  - Assert the pill auto-collapses after 4 s, the sheet lists 2 rows, "Use main lens" changes the session tag, and the pill is absent during recording.
- **Phone:** real lens and resolution limits per lens.

---

## 7. B1 / #3: preset and look strips crowding (and the filter row)

**1. Current state**
- **PresetStrip** (CS:1215–1263):
  - favourites plus the selected preset; "All N" expands *inline* to every preset (a very long row);
  - text only;
  - label `"★ "+name+" •"` when modified (CS:1231; the "•" is unexplained);
  - no edge fade (CS:1225).
- **LookStrip** (CS:1426–1447): all 20 `Look.entries` as text chips, no grouping (CS:1429). FilterPanel adds a second chip row (B&W, Intensity, Warmth, Tint, Saturation, Vibrance) right under it (`015`).
- **`008`:** the preset strip is cut ("Slov").
- **`011`:** the preset strip plus monitor toggles plus the mode row.

**2. Problem and who it hurts**
- *Creators* (the main audience):
  - names alone don't tell what a preset does;
  - 20 looks in one row means a lot of scrolling;
  - two chip rows plus modes fill the screen ("making screen full" — the user).
- *Casual:* "•" is meaningless.

**3. Proposal: one shelf row with visual swatches and categories**

```
 Zone B2 (52dp):
 ┌────────────────────────────────────────────────┐
 │ [Fav▾] ◐Portrait  ▦Street  🎞Film•  ☀Warm  ▸ All│
 └────────────────────────────────────────────────┘
   swatch = 28dp circle rendered from the preset LUT on a fixed reference image
```
- **Category selector** as the first chip ("Fav ▾"). Tapping it opens a tiny segmented picker: Favourites · Portrait · Street · Film · B&W · Food · Night · Video · My imports. The row then shows that category only.
- **Swatch icon per preset and look.** This is a 28dp circle showing the preset applied to a built-in reference thumbnail, rendered once and cached on disk (`cacheDir/swatches/<presetId>-<hash>.webp`). It is more useful than a glyph icon because it shows the *result*. A category glyph is the fallback until the swatch is rendered.
- **"All"** opens a **bottom sheet browser**, not an inline row:
  - a grid of swatch tiles (3 columns);
  - a search field;
  - category tabs;
  - long-press to favourite.
- **"•"** becomes a small "edited" pencil dot, with the TalkBack description "modified".
- **Looks:** the same row component (`ShelfRow`) with look categories (Colour, Mono, Film, Mood).
- **Filters:** the FilterPanel becomes a **single "Adjust ⚙" chip at the row end**. It opens a compact slider sheet (intensity, warmth, tint, saturation, vibrance), *not* a second row.
- **Swipe-to-switch** (from the user's request, also feature F-gallery): a horizontal swipe on the preview currently changes **mode** (CS:438–482). Proposal:
  - a horizontal swipe changes **preset/look within the current category**, and the name flashes in the centre;
  - the mode changes via the carousel only (its tap targets are big enough).
  - This needs a setting: "Swipe on viewfinder: Mode / Preset" (default Preset in photo modes, Mode in video).

**Edge cases**
- Swatch rendering cost: 60+ presets × a 64 px render on a background dispatcher at first launch is under 1 s. Invalidate when the preset is edited.
- LazyRow edge fade, as in F1.
- Imported presets get the "My imports" category automatically.
- Empty category: show "No presets here — Import ›".

**4. Implementation**
- A new `ui/components/ShelfRow.kt` (generic: items, swatch provider, category). Replace PresetStrip and LookStrip with it.
- `PresetSwatchCache` (render via the existing CPU look pipeline used by the editor).
- `PresetBrowserSheet.kt`.
- **Data change:** a `Preset.category` field. Infer it from the name or tags for built-ins; the user sets it on import. DataStore migration with a default of "Uncategorised".
- **Gesture change:** in CS:438–482 the swipe handler branches on the setting.
- **Risks:**
  - test selectors that tap "All N" or "Fewer";
  - swipe conflicts with pinch zoom (already handled by the pointer-count check);
  - the swatch render must use the *same* pipeline as capture, or the swatches will mislead.

**5. Effort:** L (16–20 h): ShelfRow 4 h, swatches 5 h, browser sheet 5 h, categories data 3 h, swipe 2 h.

**6. Testing**
- **Emulator:**
  - Tour screenshots with every category.
  - Swipe left on the preview: the preset name changes and the preview tint changes.
  - Open the "All" sheet and search "film".
  - Swatch cache: a unit test that the hash changes when the preset is edited.
- **Phone:** the swatches' look accuracy versus the real capture.

---

## 8. #1: gallery thumbnail behaviour

**1. Current state**
- GalleryThumbnail (CC:260–318), wired at CS:805–829:
  - a tap opens the **editor** on the last photo (`onOpenEditor(last)`);
  - with nothing to show, `onOpenEditor(null)` (a picker);
  - for a video it opens the phone gallery;
  - a long-press does `ACTION_VIEW` in the phone gallery;
  - there is an Edit badge on the thumbnail.
- **`002`:** the gallery icon is shown with **no thumbnail** in Beauty, even after earlier shots. The last-photo state is probably not loaded or is mode-scoped. Investigate: `lastCapture` reset on mode change.

**2. Problem and who it hurts**
- *Everyone:* every camera app's thumbnail opens a **viewer/gallery** (swipe through recent shots). Here it opens the editor ("the edit photo is taking its place" — the user). There is no in-app way to browse recent shots or delete a bad one quickly.

**3. Proposal**
- **Tap:** the in-app **Recent viewer**, a full-screen pager of this app's captures (MediaStore query `RELATIVE_PATH LIKE 'DCIM/PresetCam%'`), newest first, with a bottom action bar:

```
 ┌──────────────────────────────┐
 │ ‹                      ⋯     │
 │          PHOTO               │
 │  ← swipe between shots →     │
 │ [Edit] [Looks ▸] [Share] [🗑] │
 └──────────────────────────────┘
```
- **"Looks ▸"** opens the swipeable preset/look strip *on the photo* (the user's request: apply presets to an existing photo and swipe to see results). It reuses `ShelfRow` from B1 and renders through the editor pipeline at preview resolution.
- **Long-press:** the system gallery (keep it).
- **The thumbnail** always shows the last capture from any mode. The capture animation flies into it (C3).
- **Empty state:** a gallery glyph. A tap opens the Photo Picker (`PickVisualMedia`) to import a photo to edit. No storage permission is needed on Android 17.

**Edge cases**
- The last photo was deleted outside the app: the MediaStore observer refreshes the thumbnail.
- Videos in the pager: a play button and an inline ExoPlayer, or hand off to the system.
- Pending captures (`finishing > 0`): show the placeholder tile with a spinner as the first page.
- Scoped storage: the app's own files can be read without permission; deleting needs `MediaStore.createDeleteRequest` (a system confirm dialog).

**4. Implementation**
- New `ui/gallery/RecentViewer.kt` (`HorizontalPager` plus Coil).
- `RecentMediaRepository` (MediaStore + `ContentObserver`).
- Navigation route `recent/{startId}`.
- CS:805–829: re-wire the tap.
- **Risk:** memory with full-res decodes. Use Coil's size-constrained requests.
- This item overlaps with the separate gallery analysis (sections 2 and 3 of the UX set); only the camera-side wiring is counted here.

**5. Effort:** camera side S (2 h); viewer M–L (10 h, counted in the gallery section).

**6. Testing**
- **Emulator:**
  - Take 3 shots, tap the thumbnail: the pager shows 3 pages, newest first.
  - Delete one: the system dialog appears (UiAutomator clicks "Allow").
  - Beauty mode: the thumbnail is present after a shot (regression for `002`).
- **Phone:** heavy galleries (thousands of items), HEIC/DNG decode.

---

## 9. C2 / C3: shutter and capture animations

**1. Current state**
- ShutterButton (CC:75–201): the inner size and corner animate between photo and record, and a progress arc shows vendor processing.
- `CaptureBlink(state.captureFlash)` (CS:~528) gives the blink.
- There is no press-scale feedback beyond the ripple, and no thumbnail fly-in.
- The thumbnail spinner (CC:~300) shows while `finishing > 0`.

**2. Problem and who it hurts**
- *Everyone:* captures feel flat. It is hard to tell *when* the shot was taken, especially with sound off by default (D1). Polish signals "pro app".

**3. Proposal** (budget: every animation ≤ 250 ms, honouring `Settings.Global.ANIMATOR_DURATION_SCALE`)
- **Press:** the inner disc scales to 0.9 on down (spring, stiffness Medium) and back on up. Haptic `CONFIRM` (API 30+) at the moment the shutter actually fires, not on press.
- **Capture moment:**
  - a 90 ms dim of the preview to 40% black (not white; white blinding at night is bad);
  - the shutter ring does a quick 1-turn sweep when processing exceeds 300 ms.
- **Fly-in:**
  - grab the postview or the last preview `Bitmap` (already in `postview` StateFlow, CS:210);
  - animate a 0.25-scale copy from the preview centre to the thumbnail (`Animatable` offset and scale, 220 ms, FastOutSlowIn);
  - the thumbnail crossfades.
- **Mode morph:** photo ⇄ video already morphs. Add a colour morph, white to red, 150 ms.
- **Recording:** a pulsing red dot in the timer (1 s period) and the stop square.
- **Reduced motion:** if the system "Remove animations" flag is set (`animatorDurationScale == 0`), skip fly-in and dim, and keep a 1-frame blink.

**4. Implementation**
- CC ShutterButton: add an `interactionSource` press scale.
- New `CaptureFlyIn` overlay in CameraScreen, driven by `captureEvents: SharedFlow<CaptureEvent(bitmap)>` from the ViewModel.
- Haptics: in CameraViewModel at capture-started, gated by `assistant.haptics`.
- **Risk:** bitmap memory. Downscale the postview to ≤ 256 px before animating.

**5. Effort:** M (6 h).

**6. Testing**
- **Emulator:**
  - Screen record (`adb shell screenrecord`) at 60 fps; check the frames for the dim and fly-in.
  - Animator scale 0: no fly-in.
- **Phone:** the haptic feel and the real processing time.

---

## 10. D1–D5: sounds

**1. Current state**
- CE:649–653 loads `MediaActionSound` (SHUTTER_CLICK, START, STOP). It plays at:
  - CE:2441 (photo)
  - CE:3403 and 3452 (START_VIDEO_RECORDING, **before** `prepareRecording … start`)
  - CE:3634 (quick take)
  - CE:3672 (STOP)
- All are gated by `sound && !CameraInfo.mustPlayShutterSound()`.
- AssistantSettings:97–98: `shutterSound = false` by default, covering photo and recording together.
- No `AudioManager.ringerMode` check exists anywhere.

**2. Problems**
- **D1:** there is no quick toggle. The setting is buried in Settings ("disabling sound of camera recording or taking pic" — the user).
- **D2:** the photo and video sounds are one switch. Many users want a silent photo but an audible record start.
- **D3:** the START beep plays before the recorder starts. With the mic enabled it can be recorded into the first ~200 ms of audio. Needs a phone check; the emulator mic is virtual.
- **D4:** silent/vibrate ringer mode is not respected when sound is on.
- **D5:** in regions where the shutter sound is mandatory (Japan, Korea), `mustPlayShutterSound()` is true. In that case the gate is `!mustPlay…`, so this code **skips** the app's own sound and relies on the system or CameraX playing it. The UI still offers "Shutter sound: off" and gives no explanation.
  - **Check the semantics:** the code plays only when it is *not* mandatory. When it *is* mandatory, CameraX `ImageCapture` plays it itself (CameraX 1.4+ honours `mustPlayShutterSound` for `takePicture`). For video, nothing plays START when it is mandatory. **That is a legal-compliance gap in JP/KR for video start.** Verify on the CameraX version used.

**3. Proposal**
- **Settings › Sounds** with three rows:
  - Shutter sound (photo)
  - Recording start/stop sound
  - "Follow ringer (silent = no sound)", default on
- **Quick toggle:** in the ⋯ overflow (F3), "Sound: On / Off" with a 🔇 badge on ⋯ when off.
- **D3 ordering:** play START, wait for `onPlaybackComplete` (≈150 ms) or use `VideoRecordEvent.Start`, then audio is captured.
  - Better: play START **after** `VideoRecordEvent.Start` and ask the encoder to skip the first 300 ms. That is not trivial.
  - **Recommended:** play it before, and delay `start()` by 250 ms when the sound is on and the mic is on, showing "3-2-1" style feedback via the morphing shutter.
- **D5:** when `mustPlayShutterSound()`, disable the toggles and show the caption "Required by law in your region". Always play START/STOP for video too.

**4. Implementation**
- `AssistantSettings`: split `shutterSound` into `photoSound` and `videoSound`, plus `followRinger`. DataStore migration copies the old value to both.
- CE sound helper `playIfAllowed(kind)`: checks the settings, `ringerMode`, and `mustPlay`.
- **Risk:** migration bugs, so add a unit test.

**5. Effort:** M (5 h); D3 delay +1 h.

**6. Testing**
- **Emulator:**
  - Unit tests for `playIfAllowed` truth table (6 cases).
  - `adb shell cmd audio set-ringer-mode SILENT` (or `media volume`), then capture and check `dumpsys audio` for no playback event.
  - The toggle UI.
- **Phone:**
  - D3: record with mic, inspect the waveform start.
  - D5 can only be simulated (`mustPlayShutterSound` follows the SIM/region `config_camera_sound_forced`). **Phone with a JP config or test override needed.**

---

## 11. A3: hold-shutter vs quick shutter

**1. Current state**
- CameraExtras.kt:13: `holdShutter = HoldShutter.RECORD_VIDEO` by default.
- CS:830–870: `fireOnPress = !isVideo && !holdRecords && assistant.quickShutter && timer==0`.
- `quickShutter = true` (AssistantSettings:90), but **it is silently disabled** by the default hold-to-record, so the photo fires on *release* (about 100–300 ms later than on press). The quick-shutter setting has no effect in the default configuration.

**2. Problem and who it hurts**
- *Everyone:* shutter lag on every photo.
- *Pro:* the "Quick shutter" setting appears broken.

**3. Proposal: the Samsung/Pixel model**
- **On press:** fire the photo **immediately** (quick shutter).
- **If the finger is still down after 450 ms:** start a video ("QuickTake"). The photo already taken stays (Pixel keeps it; Samsung discards it). Recommended: **keep the photo**; avoiding a lost photo matters more.
- **Slide the finger right to the 🔒** to lock recording. This already exists if `quickTake` does; verify it.
- The settings become one row "Hold shutter to: Record video / Burst / Nothing". Quick shutter becomes an implementation detail, always on except with a timer. Remove the contradicting setting, or label it "Take photo on press (faster)", and disable it when Burst is chosen. Burst needs press-to-start detection.

**Edge cases**
- With a timer the press starts the countdown, and hold does nothing.
- Pro manual long exposures: fire on press anyway.
- Accidental pocket touches are not a concern (the screen is off).

**4. Implementation**
- CS:830–870: change the `fireOnPress` logic.
- ShutterButton (CC:75–201): emit `onPress` immediately and `onHoldStart` after 450 ms in the gesture loop.
- ViewModel: `quickTakeStart` must not cancel the in-flight photo.
- **Risk:** CameraX use-case binding. The photo (ImageCapture) and QuickTake (VideoCapture) must both be bound. Check the existing `quickTake` path (CE:3634) for whether it rebinds; a rebind cancels the in-flight photo. **Highest-risk item in this section.**

**5. Effort:** M (6 h) including the rebinding investigation.

**6. Testing**
- **Emulator:**
  - `input touchscreen swipe x y x y 100` (tap): 1 photo saved, and the photo timestamp is within 150 ms of the down event (logcat timestamps).
  - `swipe … 1500` (hold): 1 photo plus 1 video.
- **Phone:** the real lag (the emulator HAL is too fast to show it).

---

## 12. A2: global flash

**1. Current state**
- The Flash label reads "$label for this preset" (CS:1041), and flash is stored per preset. The default is AUTO (AssistantSettings:64).
- There is no global flash state, so switching preset changes the flash silently.

**2. Problem and who it hurts**
- *Casual:* turning the flash off, then switching preset, brings it back to Auto. This is the classic "flash fired at the concert" bug, which is socially costly.

**3. Proposal**
- **The flash is global by default**, persisted in the camera session state.
- A preset *may* pin a flash mode via an explicit "This preset forces flash: …" setting in the preset editor. Only then does it override, and the flash icon shows a small 📌 badge with the description "Flash on, set by preset Party".
- A flash toggle by the user while a pinned preset is active overrides it for the session.

**4. Implementation**
- `CameraViewModel`: add `globalFlash: StateFlow<FlashMode>`. `Preset.flash` becomes `FlashMode?` (null = follow global). Migration: existing presets with a non-AUTO flash keep it as pinned, the rest become null.
- QuickBar flash reads `effectiveFlash = preset.flash ?: globalFlash`.

**5. Effort:** S–M (3 h).

**6. Testing**
- **Emulator:**
  - Set the flash off, switch through 3 presets: the icon stays off (UiAutomator description).
  - Pinned preset: the icon shows the pin.
  - Unit test of the migration.
- **Phone:** the actual torch or flash firing.

---

## 13. A4: TalkBack, why the Stop button and thumbnail go missing

**1. Current state**
- RecordingTimer (CS:1501–1515): `semantics(mergeDescendants = true) { contentDescription = "Recording $text" }`. **The description changes every second.**
- Live regions (`liveRegion = Polite`): LimitsCard (CS:1454–1479), WarningChip (CS:1484–1498), and the suggestion chip.
- The GalleryThumbnail (CC:260–318) shows an **indeterminate** `CircularProgressIndicator` with its own description while `finishing > 0`. Indeterminate progress emits continuous `TYPE_WINDOW_CONTENT_CHANGED` / `RANGE_INFO` events on some versions.
- ShutterButton semantics (CC:170–177): `contentDescription`, `role = Button` and `onClick` are attached on a node that uses a custom `pointerInput` (no `clickable`). The node is valid, but its description changes ("Start recording" to "Stop recording"), and the whole subtree is invalidated with each arc and progress frame.
- Live3A at 30 Hz (CE:3785) recomposes the root (CS:203), which invalidates the semantics tree constantly.

**2. Why the nodes go missing**
- UiAutomator's `waitForIdle` and TalkBack's node cache both need a quiet window. At 30 Hz semantics churn plus a per-second description change, `AccessibilityNodeInfo` snapshots are frequently *stale*: the node exists, but `findObject` hits a refreshed tree mid-update and returns null.
- The **Stop** button's description changes exactly when recording starts. Combined with the timer appearing (a new node with a live description), that is the worst moment, which matches the "Stop is missing" observation.
- The thumbnail goes missing while the indeterminate ring is shown (`finishing > 0` right after a capture), which matches it disappearing just after shots.
- **Confidence:** high that churn is the cause (consistent with the symptom timing). **To confirm:**
  - `adb shell uiautomator events` while recording and count the events per second;
  - then apply fix (a) below and recount.

**3. Proposal (fixes)**
- **a)** RecordingTimer: a **stable** `contentDescription = "Recording"`; the time goes in `stateDescription` (read on focus, not announced). Announce once at start ("Recording started") and stop via `View.announceForAccessibility` replacements (`LiveRegion` on a one-shot node).
- **b)** Live3A: the root does not collect it (see F5). Wrap the HUD in `clearAndSetSemantics { contentDescription = "Sensor info" }` and expose values on focus only.
- **c)** Thumbnail ring: `Modifier.clearAndSetSemantics {}` on the ring. The thumbnail itself gets `stateDescription = "Saving photo"`.
- **d)** Live regions: only on the collapsed notice pill (F4), with stable text keyed by the set of warnings.
- **e)** Shutter: switch to `Modifier.semantics(mergeDescendants = true)` with a **stable** `testTag("shutter")` and `contentDescription` per state. Add `customActions` for "Take photo", "Start/Stop recording" and "Hold to record", because TalkBack users cannot do the 450 ms hold (A3).
- **f)** Add `testTag`s to the shutter, thumbnail, stop and mode items, and enable `testTagsAsResourceId = true` on the root so UiAutomator can use `By.res(...)`, which is stable regardless of descriptions.

**4. Implementation:** CS:1501–1515, CS:203, CC:170–177, CC:~300, CS:1454–1498, plus the root `Modifier.semantics { testTagsAsResourceId = true }`. Low risk.

**5. Effort:** M (4 h), plus 1 h for test updates to use `By.res`.

**6. Testing**
- **Emulator** (TalkBack can be installed on the emulator image):
  - (1) The event-rate count before and after: target < 2 events per second idle, < 3 while recording.
  - (2) The tour's recording step finds "shutter" by res-id on 20 out of 20 runs.
  - (3) Enable TalkBack (`settings put secure enabled_accessibility_services …`), swipe through: the order is quick bar → preview → shelf → modes → thumbnail → shutter → switch.
- **Phone:** a real TalkBack walkthrough (the gold standard).

---

## 14. C5: rotation lock and icon rotation

**1. Current state**
- The activity is portrait-locked (camera screens normally are).
- Icon rotation is unclear from the code read. The `005-FAIL-editor-survives-turning.jpg` run shows the editor surviving rotation (config-change handling), but no **icon** rotation on the camera screen was observed in the tour screenshots.
- Labels such as "Before", chips and the QuickBar text stay upright in portrait only.

**2. Problem and who it hurts**
- *Everyone shooting landscape:* text runs sideways, and the thumbnail and badges don't turn. Expected camera-app behaviour is fixed layout with **icons counter-rotating**.

**3. Proposal**
- Keep the layout portrait-fixed.
- Use an `OrientationEventListener` (snapped to 0/90/180/270 with 20° hysteresis) to set `uiRotation` as a `State<Float>`. Apply `graphicsLayer { rotationZ = animated(uiRotation) }` (200 ms) to:
  - the QuickBar icons and the thumbnail;
  - the switch button and the zoom pills;
  - the timer and the notice pill. In landscape the pill relocates to the left edge, vertical; the simplest option is to hide it in landscape and keep only the ⚠ dot.
- Do **not** rotate the mode carousel or the shelf; they are horizontal lists, as on Samsung and Pixel.
- Saved image orientation must use the same snapped value. Verify that `ImageCapture.targetRotation` is updated from this listener.

**4. Implementation:** `rememberDeviceRotation()` helper, about 10 call sites. **Risk:** low. Also check `targetRotation` in CE; a mismatch means sideways photos.

**5. Effort:** M (4 h).

**6. Testing**
- **Emulator:**
  - Use the rotation controls or `adb emu sensor set acceleration 9.8:0:0` (landscape): the screenshot shows the icons rotated.
  - Capture, then read EXIF orientation via `adb shell content query` / `exiftool` pulled: it must be 90.
- **Phone:** real sensor hysteresis.

---

## 15. F6: one-handed reach

**1. Current state**
- The QuickBar sits at the very top, about 2200 px from the thumb on a 6.7" phone.
- The settings, flash, timer and ⓘ controls are unreachable one-handed.
- `floatingShutter = false` (AssistantSettings:117).

**2. Problem and who it hurts**
- *Everyone on a large phone:* every flash or timer change needs two hands or a regrip.

**3. Proposal**
- **Swipe up on the shelf area** (B2), or long-press the mode name, to open a **bottom "Quick settings" sheet** that mirrors the quick bar. Pixel's "swipe down on viewfinder" is an equivalent pattern; choose swipe-up from the bottom because swipe-down conflicts with the notification shade on the top half.

```
 ┌──────────────────────────────┐
 │  ⚡ Flash   Off  Auto  On  ⚡︎  │
 │  ⏱ Timer   Off  3s   10s     │
 │  ▭ Ratio   3:4  1:1  9:16 Full│
 │  ⓘ Info  ◻  # Grid ◻  ⬚ Level◻│
 └──────────────────────────────┘
```
- The quick bar stays for discoverability; the sheet is the ergonomic path.
- Floating shutter: keep it off by default, but surface it in this sheet.

**4. Implementation:** `QuickSettingsSheet.kt` (ModalBottomSheet) reusing the slot model from F3. A vertical drag detector on B2 that doesn't conflict with the LazyRow's horizontal scroll (direction lock at 12dp).

**5. Effort:** M (5 h).

**6. Testing**
- **Emulator:** `input swipe 540 1900 540 1300`: the sheet appears; set the timer to 3s and assert the QuickBar badge "⏱3".
- **Phone:** the real thumb ergonomics.

---

## 16. F7: camera-start black frame

**1. Current state**
- The preview is a `PreviewView` in PERFORMANCE mode (SurfaceView). On open, the screen is black until the first frame (typically 300–800 ms).
- There is an existing `frozenFrame` blur (CS:492–499), used on switches.

**2. Problem and who it hurts**
- *Everyone:* the black flash at start and on lens or mode switches feels slow and cheap.

**3. Proposal**
- **Cold start:**
  - show the **last frame of the previous session**: save a 1/8-resolution blurred bitmap to `cacheDir/last_preview.webp` in `onStop`;
  - display it with the existing frozenFrame blur, then crossfade 150 ms to live on `PreviewView.previewStreamState == STREAMING`.
- **Switches:** grab `previewView.bitmap` (PERFORMANCE mode does support it on API 24+ for SurfaceView via PixelCopy) **before** unbinding. Blur it, scale-animate it to the new aspect, and crossfade. This extends the frozenFrame mechanism to every rebind.
- **Never show pure black** for more than 1 frame.

**4. Implementation**
- CS:492–499: generalise it.
- CameraViewModel: `onBeforeRebind()` captures the bitmap.
- **Risk:** `PreviewView.getBitmap()` cost (~10–20 ms) on the main thread. Acceptable at rebind time.
- Privacy: the cached last frame is an image of the user's last scene in app-private cache, which is acceptable. Delete it if a "secure/incognito" mode exists.

**5. Effort:** M (4 h).

**6. Testing**
- **Emulator:**
  - `screenrecord` the app cold start: no frame with mean luminance < 3% after the first 2 frames.
  - The same for a lens switch.
- **Phone:** the real HAL start latency.

---

## 17. F8: zoom UI

**1. Current state**
- ZoomPills (CC:208–250) inside ViewfinderCluster, hidden in Pro (`zoomStops`). In Pro they are in the bottom column instead.
- P25 shows 1x / 1.6 / 2 / 3.
- Pinch zooms (CS:438–482).
- There is no zoom value readout during a pinch and no slider.

**2. Problem and who it hurts**
- *Everyone:*
  - The pills move between modes.
  - "1.6" is an odd stop; it is the emulator's physical lens list, but on the phone the stops should be 0.6/1/2/3/10.
  - Pinch has no feedback.
- *Pro:* no fine zoom control.

**3. Proposal**
- The pills live in **Zone B1**, right side, always in the same place.
- The current value is shown in the selected pill ("1.4×" while between stops).
- **Long-press or drag on the pills** turns them into an arc or horizontal **zoom slider**, with tick marks at the lens stops and haptic ticks at each stop.
- **During a pinch:** a large centred "2.3×" readout, which fades 600 ms after release.
- Stops come from the actual physical lenses (`CameraInfo.zoomState` min/max plus the logical-multi-camera physical focal lengths), rounded to 1 decimal place. Hide the stops a device can't reach.

**4. Implementation:** CC ZoomPills plus a new `ZoomSlider`. CS:438–482 exposes `pinchActive`. **Risk:** low.

**5. Effort:** M (5 h).

**6. Testing**
- **Emulator:**
  - UiAutomator pinch (`UiObject2.pinchOpen`): the readout appears, and the selected pill text updates.
  - Drag the slider to the far end: the zoom ratio equals max (logcat `zoomState`).
- **Phone:** the real lens switch points.

---

## 18. C7: video time left

**1. Current state**
- The storage InfoTag "%.1f GB free · about %d photos" (CS:541) is shown for **photos only**, when low or ⓘ is on (`022`: "4.4 GB free · about 905 photos").
- In video modes the user has no idea how many minutes are left.
- The RecordingTimer shows elapsed time only.

**2. Problem and who it hurts**
- *Creators and pros* recording long takes get a surprise stop at full storage. The thermal limit has the same problem.

**3. Proposal**
- Video modes show "≈ 42 min left". The estimate is `freeBytes / bitrate(resolution, fps, codec)`, using the encoder target bitrate from the recorder's `QualitySelector` profile (`EncoderProfiles.getVideoProfiles()[0].bitrate` plus the audio bitrate).
- While recording: the timer shows `● 00:03 · 41:57 left`. The remaining time turns amber under 5 min and red under 1 min.
- Thermal: if `thermal ≥ MODERATE`, add "may stop early (hot)".

**4. Implementation:** a ViewModel helper `estimateVideoMinutes(profile, free)`; RecordingTimer gets a `remaining` parameter; the CS:541 condition extends to video. Low risk.

**5. Effort:** S (2–3 h).

**6. Testing**
- **Emulator:**
  - Unit-test the estimator.
  - Fill storage with `adb shell fallocate -l 3G /sdcard/fill.bin`: the minutes drop accordingly.
  - Record: the timer shows "left".
- **Phone:** the actual bitrates on the device.

---

## 19. Extra findings

### X1: snapshot button overlaps the mode row while recording (`009`)
- **State:** the SnapshotButton (CS:572–577) is aligned bottom-end with a fixed offset. In `009` it sits at y≈2050, on top of the carousel area.
- **Fix:**
  - while recording, the carousel and shelf are hidden (they cannot be used anyway);
  - Zone B4 becomes `[snapshot] ( ■ ) [pause]`, with the snapshot taking the thumbnail's slot and pause taking the switch slot (if pause is supported: `Recording.pause()` is CameraX 1.1+).
- **Effort:** S (2 h).
- **Test:** emulator recording screenshot shows no overlap (UiAutomator bounds).

### X2: WarningChip tap opens the preset editor (CS:697, 1489)
- Covered by F4. The sheet replaces it.

### X3: "•" modified marker unexplained (CS:1231)
- Covered by B1 (a pencil dot plus "modified" semantics).
- Also add a "Reset to saved" action in the preset chip's long-press menu.
- **Effort:** S (1 h).

### X4: no edge fades on any strip (CS:1225, 1429; MC:77)
- A shared `Modifier.horizontalFadingEdge(32.dp)` used by all three.
- **Effort:** S (1 h).
- Included in F1 and B1.

### X5: Pro screen with about 7 stacked rows (`011`)
- **State:**
  - multi-frame chips (Single/Smart/HDR/AEB 3/5/7);
  - C1–C3;
  - the status line;
  - EV/FOCUS/WB (cut by the preview edge);
  - the monitor toggles row (Zebra 95, False colour, Waveform, RGB, Frame lines, M…);
  - the preset strip; the mode row.
- **Fix: a Pro "dial" layout** in zone B1/B2:

```
  EV  ISO  S   F   WB  ⌖      ← one row of parameter tabs (tap = select)
 ──────|────|────|──●──|────   ← one shared ruler/dial for the selected parameter
  [Monitors ▾] [C1 C2 C3] [AEB ▾]   ← one row: pop-up menus, not chip rows
```
  - Monitors (zebra, false colour, waveform, RGB, frame lines) go into a menu with checkmarks.
  - Multi-frame becomes one "AEB ▾" chip.
  - The preset strip is hidden in Pro (Pro *is* the preset); "Load preset" lives in the ⋯ menu.
- **Effort:** L (10 h).
- **Test:** emulator tour `011` again; no element crosses the preview edge; every parameter is reachable.

### X6: gallery thumbnail empty in Beauty (`002`)
- Covered in #1; it is a regression check.
- **Investigate:** whether `lastCapture` is mode-filtered or cleared on rebind.
- **Effort:** S (1–2 h).

### X7: two chip rows when Looks is open (`015`)
- Covered in B1 (filters become an "Adjust" sheet).

### X8: SnackbarHost fixed at 210dp bottom padding (CS:912)
- It overlaps the shelf or carousel when the bottom column is taller (Pro, Looks), and floats too high when it is shorter.
- **Fix:** anchor it to the measured top of the bottom column (from the C1 layout) minus 8dp.
- **Effort:** S (1 h).

### X9: Live3A root recomposition at 30 Hz (CS:203, CE:3785)
- A performance and accessibility root cause. Covered in F5 and A4; listed separately because it is cheap and high-impact.
- **Effort:** S (1.5 h).

### X10: Mic-off tag and session tags all in the top-left with no priority (CS:534–548, 578, 1180–1207)
- **State:** lens locked, Close-up, Mirrored, Ultra HDR, RAW, "HD 30", HLG, plus histogram, power/thermal and storage can stack into a tall column over the preview.
- **Fix:**
  - a single row of compact tags (max 3 visible, then "+2" opens a popover);
  - power and thermal are promoted into the notice pill (F4).
- **Effort:** S–M (3 h).

### X11: horizontal swipe on the viewfinder changes mode by accident (CS:438–482)
- When framing, a sloppy drag switches mode.
- With B1's swipe-for-preset proposal, require a minimum velocity (≥ 1200 dp/s) or a distance of at least 25% of the width, so slow drags never trigger.
- **Effort:** S (1 h).

### X12: first-run discoverability
- Gestures (pinch, swipe, hold-to-record, two-finger compare) are only described in the viewfinder semantics (CS:486).
- Add a 3-card first-run overlay (skip-able, stored in DataStore).
- **Effort:** S (2 h).

---

## 20. Prioritised plan with dependencies

| # | Item | Why now | Effort | Depends on |
|---|------|---------|--------|------------|
| 1 | **X9 + A4** Live3A collect scope, stable semantics, testTags/res-ids | Fixes the TalkBack and test flakiness root cause; cheap; unblocks reliable emulator runs for everything below | S+M (5.5 h) | — |
| 2 | **A3** quick shutter on press plus hold → QuickTake | Shutter lag on every photo; a setting that does nothing | M (6 h) | 1 (tests use res-ids) |
| 3 | **A2** global flash | Social and safety bug | S–M (3 h) | — |
| 4 | **F1 + X4** mode row fade and rename | "PRO PRO" is visible to everyone; tiny | S (2.5 h) | — |
| 5 | **C1** zoned layout and budget | Fixes chips across the preview edge; the base for 6–10 | L (12 h) | 1 |
| 6 | **F4 + X2** notice pill plus "Before you shoot" sheet | Removes a permanent overlay; fixes the surprising editor jump | M–L (8 h) | 5 |
| 7 | **F3 + F6** fixed quick-bar slots, overflow, quick-settings sheet | Discoverability and reach; hosts the sound toggle | M+M (10 h) | 5 |
| 8 | **D1–D5** split sounds, ringer, JP/KR rule, start-beep timing | User request; compliance gap for video start in forced-sound regions | M (6 h) | 7 (toggle in overflow) |
| 9 | **B1 + X3 + X7** ShelfRow, categories, swatches, browser sheet, Adjust sheet, swipe presets | The user's main request; biggest creator-value item | L (18 h) | 5; categories data shared with the Settings/presets analysis |
| 10 | **#1 + X6** thumbnail opens the Recent viewer; Looks-on-photo | User request; needs the gallery section | S (camera) + L (gallery) | 9 (ShelfRow reused) |
| 11 | **F2** compare ◐ | Clarity; small | S (2 h) | 5 |
| 12 | **F5** single info line and units | Pro clarity | M (4 h) | 1 |
| 13 | **C7** video time left | Creator safety | S (3 h) | 12 (same HUD) |
| 14 | **X1** recording layout (snapshot and pause) | Overlap bug | S (2 h) | 5 |
| 15 | **X5** Pro dial layout | Pro crowding | L (10 h) | 5, 7 |
| 16 | **C2/C3** shutter press, dim, fly-in, haptics | Polish | M (6 h) | 10 (thumbnail target), 2 |
| 17 | **F7** no black frames (cached last frame, rebind crossfade) | Polish and perceived speed | M (4 h) | 5 |
| 18 | **F8** zoom readout and slider | Polish and pro | M (5 h) | 5 |
| 19 | **C5** icon counter-rotation plus targetRotation check | Landscape polish; verify EXIF | M (4 h) | 7 |
| 20 | **X8, X10, X11, X12** snackbar anchor, tag row, swipe threshold, first-run cards | Small fixes | S each (7 h) | 5 (X8, X10), 9 (X11) |

**Totals:** about 140 h camera-side (the gallery viewer is excluded and counted in its own section).

**Suggested batches** (per the user's "batch, then one phone test" preference):
- **Batch A (fixes):** items 1–4, about 17 h. Emulator-verifiable and low risk. Run first.
- **Batch B (layout):** items 5–8, 11, 14, about 41 h.
- **Batch C (creator features):** items 9, 10, 12, 13, about 30 h plus the gallery.
- **Batch D (polish):** items 15–20, about 36 h.

**Needs the physical phone:**
- A3 lag
- D3 (beep in audio)
- D5 forced-sound region
- C5 sensor feel and EXIF on real HAL
- F5 focal units
- F7 real start latency
- B1 swatch accuracy
- a real TalkBack walkthrough

Everything else is verifiable on the Android 17 (API 37.2) emulator with UiAutomator bounds, `screenrecord` and logcat.

# 2. Presets and looks — deep UX/UI analysis

Scope: the camera preset strip, the look strip, favourites, categories, icons, search, the
Settings preset list, preset creation and import (PresetCam JSON, Lightroom, LUT), and the
"On this phone" compatibility notes. Evidence is the code at branch
`claude/presetcam-0.14.0-auto-colour` (HEAD d51306a) and the Android 17 emulator screenshots
(`scratchpad/r4/ui-gallery/preset-captures/*`, `scratchpad/r/**`).

Terms used below (they are not obvious to users today, see N1):
- **Preset** = a camera set-up (`CameraPreset`, CameraPreset.kt:19): lens/zoom, format, exposure,
  merge, video, plus a look and a filter.
- **Look** = a colour style baked into a 33³ LUT (`Look`, Look.kt:20; 20 looks).
- **Filter** = the extra colour controls of the preset (`FilterSettings`: warmth, tint, mono,
  grain …), shown as `FilterPanel` under the look strip (CameraScreen.kt:759).
- **Lightroom preset** = develop settings for the photo editor (`PresetImportResult.settings`,
  PresetImportResult.kt:60). Today these are *not* a camera preset and not a look.

---

## 0. Inventory (facts the rest relies on)

**51 built-in presets** (DefaultPresets.kt). By camera and mode:

| Camera / mode | Count | Examples |
|---|---|---|
| Back, photo | 31 | Daily, Smart photo, Night, Night stack, HDR merge, Moon, Food … |
| Back, video | 12 | Video 4K30, Reels 1080p, Cinematic 24/flat/night/B&W/film, Smooth 60, Slow-mo 120/240, HDR 60, Vlog walk |
| Front, photo | 7 | Selfie natural/bright/warm glow/portrait/beauty/night/B&W |
| Front, video | 1 | Vlog selfie |

**By category** (`PresetCategory`, CameraPreset.kt:112 — 13 values):

| Category | n | Presets |
|---|---|---|
| NATURAL | 8 | Daily, Daylight RAW, Action, Zoom 5x, Close-up / macro, Vivid everyday, True tone, Smart photo |
| CINEMATIC | 7 | Video 4K30, Cinematic 24, Cinematic flat, Cinematic night, Smooth 60, Cinematic B&W, Cinematic film |
| SELFIE | 7 | all 7 front photo presets |
| NIGHT | 5 | Night, Tripod night RAW, Night city, Moon, Night stack |
| SPORT | 5 | Concert, Kids & pets, Slow-mo 240, Slow-mo 120, Sport 5x |
| SOCIAL | 5 | Reels 1080p, Vlog selfie, Vivid, Muted fade, Vlog walk |
| PORTRAIT | 4 | Portrait 3x, Portrait 3x warm, Beauty portrait, Backlit portrait |
| LANDSCAPE | 4 | Golden hour, Landscape, Architecture 0.6x, Snow & beach |
| FILM | 3 | Mono street, Film 400, Street zone focus |
| HDR | 2 | HDR 60 (video), HDR merge (photo) |
| FOOD | 1 | Food |
| IPHONE_STYLE | 0 | — (unused; a trademark-adjacent name, against the rule in Look.kt:17) |
| CUSTOM | 0 built-in | default for every user preset (CameraPreset.kt:22) |

**The category is never shown or used anywhere in the UI** (no `category` reference under `ui/`).

**20 looks** (Look.kt:22-43), shown as one flat text-chip row (`LookStrip`, CameraScreen.kt:1426-1447).

**Strip mechanics today** (three overlapping concepts):
1. *Favourites*: max 5 per camera+mode, silently truncated (`FAVOURITE_LIMIT = 5`,
   CameraViewModel.kt:171; `.take(5)` at :312-313).
2. *Shelf*: ~20 "suggested" built-ins plus favourites plus your own, with per-preset
   shown/hidden overrides (`PresetShelf`, PresetShelf.kt:14-74), edited in a separate dialog
   "Presets on the strip" (`PresetShelfDialog`, CameraExtrasUi.kt:219-260).
3. *All N*: a text chip at the end of the strip that **expands the same horizontal row inline**
   to every shelf preset (CameraScreen.kt:1216-1260). Presets off the shelf are not reachable
   from the camera screen at all.

**Emulator finding (Android 17):** in `PhotoPresetCaptureTest`, 12 of the presets under test
were "not reachable in the strip" and had to be selected programmatically. The screenshot
`r4/.../011-P11-ready.jpg` shows why: the strip shows `★ Daily ★ Portrait 3x ★ Night Daylight RAW Actio…`
cut at the edge with no affordance, and the selected preset (Architecture 0.6x) isn't visible.

---

## B1. Strip crowding

**Current state.**
- In PRO mode the screenshot `011-P11-ready.jpg` stacks **eight rows** between the viewfinder
  and the shutter:
  1. merge chips (Single, Smart, HDR merge, AEB 3/5/7);
  2. C1 C2 C3;
  3. a warning chip "(+1)";
  4. the status line;
  5. a "Before" chip, hidden under the toast;
  6. the "On this phone…" toast;
  7. Pro tools (Zebra, False colour, Waveform …);
  8. the preset strip; then the mode row.
- Chips are 12 sp text with 6 dp vertical padding, so the touch height is about 30 dp, under
  the 48 dp minimum (CameraScreen.kt:1235-1246, :1436-1443).
- The look strip *replaces* the preset strip when looks are open (CameraScreen.kt:744-783) and
  brings the FilterPanel with it, so the user flips between two strips that look the same.

**Problem.**
- Choice overload, and no way to see what's off-screen.
- Three overlapping ideas: favourite, shelf and All.
- Expanding inline makes the row longer, not easier to scan.
- Presets off the shelf can't be reached from the camera at all.

**Proposal.** One rule: *the strip shows favourites; everything else lives in one sheet.*

```
 ┌───────────────────────────────────────────────┐
 │  ☀ Daily   👤 Portrait 3x   🌙 Night   ▸ All 31 │   ← strip: favourites (+ selected), 44 dp chips, edge fade
 └───────────────────────────────────────────────┘
        PHOTO   VIDEO   [PRO]   PRO VIDEO   PANO
```
"All 31" opens a bottom sheet (B2/B4) instead of expanding the row. A preset chosen from the
sheet that isn't a favourite shows at the strip's start, as "selected, not starred" (outlined
chip), so it never disappears.

- Show the edge fade and a small "›" hint when the row overflows.
- Chip height 40–44 dp, icon plus name. Truncate names at 14 characters and put the full name
  in the semantics.
- Favourites limit: raise it to 8, and **never truncate silently**. Starring a 9th says
  "8 favourites max — remove one first", with an Undo snackbar.

**Implementation.**
- `CameraScreen.PresetStrip` becomes strip plus `PresetSheet` (new file `ui/presets/PresetSheet.kt`).
- Retire the shelf: keep `CameraExtras.shownPresets/hiddenPresets` readable (no migration
  break), but stop using them; `PresetShelfDialog` is deleted.
- Migration: a first run after the update converts "shown on the shelf, not favourite" into
  nothing. Favourites are unchanged; there is no data loss, because shelf state was only visibility.
- Risk: users who relied on ~20 shelf chips get 3–8 favourites. Mitigation: if a user has
  fewer than 3 favourites, seed them with the default favourites of that camera and mode, as
  DefaultPresets already marks.

**Effort:** M, about 10 h (strip 3 h, sheet shell 4 h, shelf retirement and migration 1 h, tests 2 h).

**Tests (Android 17 emulator):**
- every preset of each camera and mode is selectable through the sheet;
- the strip never shows more than favourites plus 1;
- the selected preset is always visible;
- favourite limit message;
- touch target ≥ 44 dp (UiAutomator bounds).

**Phone:** one-handed reach, glare readability outdoors.

---

## B2. Categories (presets and looks)

**Current state.** `PresetCategory` exists (CameraPreset.kt:112) and every built-in has one, but
the UI never uses it. User presets are always `CUSTOM` (CameraPreset.kt:22): there is no picker
in `PresetEditorSheet` (the "Save as new" name dialog asks only the name, PresetEditorSheet.kt:246, :686-700).

**Misfiled or ambiguous built-ins** (from the inventory):

| Preset | Now | Proposed | Why |
|---|---|---|---|
| Action | NATURAL | ACTION | It is the action preset |
| Concert | SPORT | NIGHT ("Night & stage") | A low-light stage, not sport |
| Kids & pets | SPORT | ACTION | Motion, not sport |
| Close-up / macro | NATURAL | FOOD → "Food & close-up" | Same shooting distance, and FOOD has 1 item |
| Video 4K30 | CINEMATIC | EVERYDAY (video) | It's the plain default video |
| Smooth 60 | CINEMATIC | ACTION (video) | 60 fps for motion |
| Vivid, Muted fade | SOCIAL | COLOUR ("Colour styles") | They are colour styles, not social formats |
| Vivid everyday, True tone | NATURAL | COLOUR | Look wrappers |
| Zoom 5x, Sport 5x | NATURAL / SPORT | ACTION / EVERYDAY + a "5x" badge | Zoom is an attribute, not a subject |
| IPHONE_STYLE | (empty) | remove from the UI; keep the enum value for decoding, mapped to EVERYDAY | trademark, unused |

**User-facing groups** (labels; enum names stay for saved JSON):

| Group (label) | Enum values | Back photo | Back video | Front |
|---|---|---|---|---|
| Everyday | NATURAL | Daily, Smart photo, Daylight RAW, Zoom 5x | Video 4K30 | Selfie natural |
| Portrait | PORTRAIT | Portrait 3x, Portrait 3x warm, Beauty, Backlit | — | Selfie portrait, Selfie beauty |
| Night | NIGHT | Night, Night stack, Tripod night RAW, Night city, Moon, Concert | Cinematic night | Selfie night |
| Landscape | LANDSCAPE | Landscape, Golden hour, Architecture, Snow & beach | — | — |
| Action | SPORT (renamed) | Action, Kids & pets, Sport 5x | Smooth 60, Slow-mo 120/240 | — |
| Food & close-up | FOOD | Food, Close-up | — | — |
| Colour & film | FILM | Film 400, Mono street, Street zone focus, Vivid, Muted fade, Vivid everyday, True tone | — | Selfie B&W, Selfie bright, Selfie warm glow |
| Cinematic | CINEMATIC | — | Cinematic 24, flat, film, B&W | — |
| Social | SOCIAL | — | Reels 1080p, Vlog walk | Vlog selfie |
| HDR | HDR | HDR merge | HDR 60 | — |
| Mine | CUSTOM + imported | user presets | user presets | user presets |

The sheet shows only groups that have ≥1 preset for the current camera and mode. The front
camera has 7 or 8 presets, so it shows **no tabs, just a grid**: tabs with one item are noise.

**Look groups** (20 looks; check of each assignment):

| Group | Looks | Note |
|---|---|---|
| Natural | Original, Natural, True tone | Original and Natural have no LUT (Look.kt:16) |
| Vivid | Rich contrast, Vivid pop, Bright & airy | |
| Warm | Warm film, Golden hour, Soft glow, Fresh food | Fresh food is warm and saturated |
| Soft | Soft pastel, Matte fade | low contrast, lifted blacks |
| Cinematic | Teal & orange, Tungsten cinema, Night tungsten, Cool, Bleach bypass | Cool fits here (blue-steel shadows) |
| Black & white | Mono red filter, Toned mono | Note: B&W also exists as a *filter* (`FilterSettings(monochrome = true)`, DefaultPresets.kt:469, :509, :522). See N2. |
| Pro | Flat | a grading base, not a style; keep it last with a "for grading" caption |

**Implementation.**
- `PresetGroups.kt` (domain, pure): `group(preset)`. It uses a built-in id→group override
  table first (fixes the misfiles **without changing saved presets**), then the category map.
  No serialisation change and no migration.
- `LookGroups.kt` (domain, pure): `Look → LookGroup`.
- `PresetEditorSheet`: add a group picker to "Save as new", stored in the existing `category` field.

**Effort:** S, about 5 h (tables and unit tests 2 h, editor picker 1 h, sheet tabs 2 h).

**Tests:**
- unit: every built-in maps to exactly one group, no group is empty for the back camera, and
  IPHONE_STYLE decodes;
- emulator: tab counts per camera and mode.

---

## B3. Icons and look thumbnails

**Current state.** Text-only chips. The star is a text prefix `"★ "` (CameraScreen.kt:1231,
CameraExtrasUi.kt:243). `material-icons-extended` is already a dependency (app/build.gradle.kts:137).

**Proposal: a per-preset icon,** falling back to the group icon. Icon names are from
`androidx.compose.material.icons.Icons.Outlined.*`; check each exists in the pinned version
(the names marked † start with a digit in the source set and may be `FourK`/`SixtyFps`):

| Preset / group | Icon |
|---|---|
| Everyday group / Daily | `PhotoCamera` |
| Smart photo | `AutoAwesome` |
| Daylight RAW, Tripod night RAW | `RawOn` |
| Portrait group, Portrait 3x | `Portrait` |
| Beauty portrait, Selfie beauty | `Face` (`FaceRetouchingNatural`) |
| Backlit portrait | `Brightness6` |
| Night group / Night | `NightsStay` |
| Night stack | `Layers` |
| Moon | `DarkMode` |
| Night city | `LocationCity` |
| Concert | `MusicNote` |
| Landscape group / Landscape | `Landscape` |
| Golden hour | `WbTwilight` |
| Architecture 0.6x | `Apartment` |
| Snow & beach | `AcUnit` |
| Action group / Action | `DirectionsRun` |
| Kids & pets | `Pets` |
| Sport 5x, Zoom 5x | `ZoomIn` |
| Slow-mo 120/240 | `SlowMotionVideo` |
| Smooth 60 | `SixtyFps`† |
| Food | `Restaurant` |
| Close-up / macro | `FilterVintage` (flower) |
| Colour & film group / Film 400 | `CameraRoll` |
| Mono street, Selfie B&W | `FilterBAndW` |
| Street zone focus | `DirectionsWalk` |
| Vivid, Vivid everyday | `Palette` |
| Cinematic group | `Movie` |
| Video 4K30 | `FourK`† |
| Social group / Reels | `SmartDisplay` |
| Vlog walk, Vlog selfie | `VideoCameraFront` |
| HDR group | `HdrOn` |
| Selfie group | `CameraFront` |
| Mine | `Person`; imported: `FileDownload` |

Plus small **badges** on the right of a card, never on strip chips (too small): `RAW`, `4K`, `60`,
`HDR`, a lens badge "0.6x", "3x" or "5x", and the compatibility mark (A1).

**Look thumbnails, not icons.** An icon can't tell Warm film from Golden hour; a 56–64 dp swatch
of the *live scene* in that look can.

Feasibility and cost:
- Source: `PreviewView.bitmap` is already sampled for the smart scene (CameraScreen.kt:425-427).
  Downscale to 96×128 (12 288 px).
- Grade: `LookLuts` caches each baked LUT (`getOrPut`, LookLuts.kt:41), and `GradeCpu` applies
  it per pixel (GradeCpu.kt:58-70). That's 20 looks × 12 288 px ≈ 246 k trilinear lookups, about
  20–60 ms on a modern ARM core, plus a one-off LUT bake of the 20 looks (≈ 33³ evaluations
  each) on first open.
- Run it on `Dispatchers.Default` only while the look strip or sheet is visible, at most every
  1.5 s, and drop frames while the user scrolls. Memory: 20 × 96×128×4 B ≈ 1 MB.
- The GPU path (`FilterProgram` atlas, FilterProgram.kt:54) isn't needed for thumbnails. The
  CPU is cheaper to wire, and keeps the live GL pipeline unchanged.
- Fallback when there is no frame yet (camera starting, slow motion, vendor extension): a
  bundled 96×128 sample image (a neutral scene with skin, sky and foliage) graded once and cached.

```
 Looks ───────────────────────────────────────────────────────────
 NATURAL        VIVID                  WARM
 ┌────┐┌────┐  ┌────┐┌────┐┌────┐    ┌────┐┌────┐ …
 │img ││img │  │img ││img ││img │    │img ││img │
 └────┘└────┘  └────┘└────┘└────┘    └────┘└────┘
 Original Natural Rich  Vivid  Bright  Warm   Golden
```

**Effort:** icons S, about 4 h (map plus chip and card rendering); thumbnails M, about 8 h
(sampler, cache, fallback asset, lifecycle, tests).

**Tests:**
- unit: the icon map covers all 51 built-ins and the fallback works;
- emulator: the look strip renders 20 thumbnails and they differ pairwise (mean ΔE > 3 on
  the sample image, reusing the LookLutTest metric);
- no frame stalls: preview fps doesn't drop > 10 % with the sheet open.

**Phone:** thermal and frame pacing with thumbnails live; how they read in daylight.

---

## B4. Search

**Current state.** None. Finding "Slow-mo 240" today: switch to Video, tap All, then scroll a
single row.

**Proposal.** A search field at the top of the preset sheet and the look sheet. It matches the
name, group, look name and keywords derived from the preset:
- `raw` → photoFormat includes RAW;
- `4k` / `1080` → video quality;
- `60` / `slow` → fps;
- `night`, `zoom`, `tripod`;
- `hdr` → multiFrame HDR or hdrVideo.

Search covers **all cameras and modes**: a result for another mode shows "Video · back" and
switches mode on tap. That answers "where is it?" in one step.

```
 ┌ 🔍 slow                                   ✕ ┐
 │ ▶ Slow-mo 240   Video · back · 240 fps   ⚠  │
 │ ▶ Slow-mo 120   Video · back · 120 fps   ⚠  │
 └─────────────────────────────────────────────┘
```

**Implementation.** `PresetSearch.kt` (domain, pure): `keywords(preset)` and `score(query, preset)`
(prefix > word start > contains). Selecting a result in another mode calls
`setShootingMode`/`switchCamera` then `selectPreset`.

**Effort:** S, about 4 h. **Tests:** unit scoring; emulator: search "macro" from the Video mode
selects Close-up / macro on the back photo camera.

---

## B5. Settings preset list collapsed (a preset manager)

**Current state.**
- Settings renders **every preset (51+) inline** in one group
  (`SettingsGroup("Presets")`, SettingsScreen.kt:519-533). That pushes Editing, Diagnostics
  and About (536-621) far down.
- The tour test couldn't reach Camera Lab with fling scrolling for this reason.
- `PresetRow` summary is only "Built-in / Built-in, edited / Custom" (SettingsScreen.kt:695-699).
- **Tapping a row exports the preset** (`onClick = onExport`, SettingsScreen.kt:712), which is
  surprising and creates a file picker on an accidental tap.
- Delete or reset uses a confirm dialog (SettingsScreen.kt:714-727).
- Strip visibility is managed somewhere else entirely: `PresetShelfDialog` on the camera screen.

**Proposal.** One row in Settings opens a dedicated manager:

```
 Presets ─────────────────────────────────────
 ▸ Presets                         51 · 2 yours
   Manage, import, export and favourites
 ▸ Import presets                    (B6)
```
```
 ← Presets                               ⋮ (Export all · Reset all)
 🔍 Search presets
 [All] [Yours] [Edited] [Favourites]          ← filter chips
 EVERYDAY ─────────────────────────────────
 📷 Daily            Photo · back   ★   ⋮
 ✨ Smart photo      Photo · back   ☆   ⋮      ⋮ = Details · Duplicate · Export · Reset/Delete
 NIGHT ────────────────────────────────────
 🌙 Night            Photo · back   ★   ⋮
 …
 [ + Import presets ]   [ + New from current ]
```
- Tapping a row opens the **details** (the editor in read mode with "Use now"), not an export.
- Delete gives an Undo snackbar instead of a dialog (restore from memory for 6 s).
- Favourites can be reordered here: a long-press drag handle, and the order is stored.
- Strip visibility comes from favourites alone (B1), so the separate shelf dialog goes.

**Data.** Favourite order needs a `favouriteOrder: Int?` on `CameraPreset`. It's a nullable
default, so stored JSON still decodes. Or keep a list of ids in `CameraExtras`: preferred,
because presets aren't rewritten.

**Effort:** M, about 8 h. **Tests:**
- emulator: Settings shows one Presets row and Camera Lab is reachable within 2 swipes;
- the manager lists 51 presets grouped;
- tapping a row opens details, not the system file picker;
- delete then Undo restores it.

---

## B6. Import-first creation

**Current state: two importers, only one is wired.**
1. **PresetCam JSON:** `ConfigTransfer.importMany` (ConfigTransfer.kt:60-77).
   - It is reached from Settings → backup card "Import"
     (`importLauncher.launch(arrayOf(JSON_MIME, "text/plain", "application/octet-stream"))`, SettingsScreen.kt:179).
   - It takes several files, each limited to 4 MB, and refuses self-contradicting presets
     (`PresetCompatibility.screen`, PresetCompatibility.kt:75).
   - A `.json` shared into the app is accepted (AndroidManifest.xml:53-62).
2. **Lightroom (.xmp, .lrtemplate, DNG with XMP):** `LightroomPresetImporter`
   (domain/presetimport, LightroomPresetImporter.kt:37-116).
   - It's complete: parsers, mapper, an import report with
     approximated/kept/not-supported notes, and an amount slider (`settingsAt`, PresetImportResult.kt:101).
   - **It is referenced from no UI or data class.** It's dead code to the user.
   - Its output is `DevelopSettings` (editor sliders), **not** a `CameraPreset`. There's no store
     for named edit styles either.
3. **.cube LUT:** the Lightroom importer refuses it with "import it as a LUT"
   (LightroomPresetImporter.kt:97-99), **but no LUT import exists**. That message is a dead end.
4. There's no zip or folder import. "Create" today means editing the current set-up and
   "Save as new" with a name only (PresetEditorSheet.kt:246, :686-700).

**What "a preset" means after import.** The user downloads "presets" from the web. These are
almost always Lightroom presets or LUTs, i.e. *colour styles*. They belong next to looks, not
camera presets.

Proposal: a new user-facing kind, **Styles**: named, imported or saved colour and tone settings that:
- appear in the **look strip and look sheet**, in their own group "Mine", with a thumbnail;
- apply in the editor and the gallery swipe (gallery section) at full fidelity (`DevelopSettings`);
- apply **live in the camera** where possible: the global, per-pixel parts (white balance,
  exposure, contrast, tone curve, HSL, colour grading, saturation, vibrance, B&W mix) bake
  into a 33³ LUT, with the same pipeline as looks. Local parts (clarity, texture, dehaze,
  sharpening, noise, vignette, grain) apply after capture, with a note
  "Some parts apply to the saved photo".

Camera presets stay importable from PresetCam JSON as today.

**Flow:**

```
 Import presets
 ┌──────────────────────────────────────────────┐
 │  📄 Files (.xmp .lrtemplate .dng .cube .json) │  ← OpenMultipleDocuments
 │  📁 A folder                                 │  ← OpenDocumentTree (recursive, depth ≤ 3)
 │  🗜  A .zip                                   │  ← same picker; detected by magic bytes
 └──────────────────────────────────────────────┘
          ↓ read on IO, parse each file independently
 Review 14 styles                         [Keep all 12]
 ┌──────────────────────────────────────────────┐
 │ [before│after slider on sample photo]        │  ← last capture, or a bundled sample
 │ Moody Film 02         group: Film ▾          │  ← name editable; group prefilled
 │ 28 settings applied, 2 approximated,         │  ← PresetImportResult.summaryLine()
 │ 1 not applied (Tone curve)   ⓘ details       │
 │ Amount ━━━━━●━━━━ 100%                        │  ← settingsAt(amount)
 │        [Skip]            [Keep]               │
 └──────────────────────────────────────────────┘
  ‹ 3 of 14 ›  swipe between files
  2 files skipped: "readme.txt" (not a preset), "big.dng" (too large)
```

**Auto-categorise** (pure function over `DevelopSettings`, with group names in the B2 look groups):
- If the Lightroom group (`PresetImportResult.group`) matches a known word (film, B&W, mono,
  warm, cinematic, portrait, food, travel), use it.
- Otherwise, from the settings:
  - BW on → Black & white;
  - temperature shift > +8 or a warm split tone → Warm;
  - < −8 → Cinematic (cool);
  - saturation < −25 or blacks lifted (curve point 0 > 0.08) → Soft;
  - contrast > +25 or vibrance > +25 → Vivid;
  - grain > 0 → Film;
  - else Natural.
- The user can change it in review; the choice is stored.

**Duplicates:**
- the same `uuid` (PresetImportResult.kt:63) or the same name with equal settings → "Already imported";
- the same name with different settings → offer "Replace", "Keep both (name 2)" or "Skip".
- The default for batch import is "Keep both", never a silent overwrite.

**Limits and safety:**
- Zip: `java.util.zip.ZipInputStream`, ≤ 500 entries, ≤ 64 MB uncompressed in total, each
  entry ≤ the importer's existing caps (4 MB text, 64 MB DNG); skip `__MACOSX/` and dotfiles.
  Reject path traversal (no files are written anyway, only bytes read).
- Folder: `DocumentsContract.buildChildDocumentsUriUsingTree` (no new dependency), with depth
  ≤ 3 and ≤ 500 files.
- .cube: parse `LUT_3D_SIZE` (2–65), resample to 33³, and store as a style with a "LUT" badge.
  Live in the camera, since it's a LUT already. A 1D LUT or a `DOMAIN_MIN/MAX` ≠ 0/1 →
  per-file error, not a crash.

**Errors.** Each file gets a reason from `ImportFailure` (LightroomPresetImporter.kt:11-19), in
plain words, and a summary "12 kept, 2 skipped". One bad file never stops the batch: the
importer already works file by file (`importAll`, :81).

**Entry points.**
- Settings → "Import presets" as a top-level row (not inside the backup card).
- The look sheet "+ Import".
- The preset manager "+ Import".
- **Share or open-with** from Files, Drive or WhatsApp: extend the intent filters
  (AndroidManifest.xml:53-62) with `application/octet-stream` and `application/zip`, plus
  path patterns `.*\\.xmp`, `.*\\.cube`, `.*\\.lrtemplate`. Mime types for these are inconsistent
  across providers, so detect them by content, as the importer already does.

**"Create from scratch"** stays, as secondary.
- In the editor: "Save as style" saves the current `DevelopSettings` with a name and group.
- In the camera: "Save set-up as preset" (the existing flow) now asks the group too.

**Data model:**
- A new `UserStyle(id, name, group, source: LIGHTROOM|CUBE|EDITOR, settings: DevelopSettings, toneCurve, lut: FloatArray?, createdAt, uuid?)`.
- It's stored in a new `StyleRepository` (DataStore or a JSON file in `filesDir/styles/`),
  with LUT blobs as separate binary files.
- No migration: this is new data.
- `CameraPreset.look` stays an enum. To let a preset use a style, add `styleId: String? = null`
  (a nullable default, so decoding is safe). When both are set, the style wins, and an absent
  style falls back to `look`.

**Risks:**
- *Fidelity*: Lightroom profiles and calibration aren't applied (`missesImportantParts`,
  PresetImportResult.kt:78). This must be shown honestly in review, as the summary line already does.
- *Live LUT for local adjustments*: not possible. Communicate "applies after capture".
- *Storage*: 33³×3 floats ≈ 431 KB per LUT style. Store as 16-bit for ≈ 216 KB, or bake on
  demand from the settings and cache.

**Effort:** L, about 32 h.
- Import UI and review: 10 h.
- Zip and folder: 4 h.
- Style store: 5 h.
- Auto-categorise and duplicates: 4 h.
- .cube: 4 h.
- Live LUT bake of the global develop settings: 5 h. This depends on whether `DevelopKernel`
  can evaluate a pixel without neighbours; the global ops can.

**Tests:**
- unit: categoriser, duplicate rules, zip guard (bomb, traversal, too many entries), .cube
  parser (sizes 17/33/65, malformed), style serialisation;
- emulator: import fixtures from test assets through an import API (`StyleImporter.import(uris)`),
  because DocumentsUI automation is fragile; review screen keep/skip/rename; the style appears
  in the look sheet with a thumbnail; it applies in the editor and the saved file matches the
  preview (reuse `EditorQualityTest#previewDetailAndSaveAgree`);
- one UiAutomator smoke through the real system picker, as a separate, allowed-to-flake job.

**Phone:** real preset packs from your own files (zip with xmp and dng), Google Drive and
WhatsApp shares, and big-pack performance.

---

## A1. Compatibility shown before selection

**Current state.**
- `PresetCompatibility.check(preset, caps, context)` is pure and runs the planner with
  `metering = null` (PresetCompatibility.kt:67-72).
- It runs **only after selection** (`compatibilityNote`, CameraViewModel.kt:599-606), as a long
  toast that covers the controls.
  - Screenshot 011: "On this phone "Architecture 0.6x" changes: This camera doesn't give RAW…;
    0.6x is outside this camera's range…"
  - Meanwhile the warning chip under the viewfinder repeats the first line with "(+1)"
    (CameraScreen.kt:1329-1335).
- Since the RAW fix (d51306a), a camera that fails to write DNG stops offering RAW for the
  session, so the report also changes after the first shot.

**Proposal.**
- Compute a report for every preset of the current camera and mode when the capabilities are
  known: 31 plans at most, cached by `(preset hash, caps, planContext)`.
- Show a **badge level**:
  - **⊘ red**: blocked (conflicts), "can't work as saved";
  - **⚠ amber**: hardware adjustments;
  - nothing: clean.
- The sheet card lists the adjustments under the name, in one line each. The strip chip gets
  only a 6 dp amber dot.
- On selection there's no toast; it's replaced by a one-line chip "Changed on this phone (2) ›"
  that opens the same list. That removes the toast and the "(+1)" duplicate.

```
 🏛 Architecture 0.6x                         ⚠
    On this phone: JPEG instead of RAW · 1x instead of 0.6x
```

**Implementation.**
- The `CameraUiState` gets `compat: Map<String, CompatLevel>` computed in the same combine as
  `visiblePresets` (CameraViewModel.kt:~290), on `Dispatchers.Default`, debounced.
- Cost: `ExposurePlanner.plan` × 31. It's pure arithmetic, at most a few ms, and
  recomputed only when caps or settings change.

**Effort:** S–M, about 5 h. **Tests:**
- unit: the level mapping;
- emulator (Android 17 has no RAW and 1x only): Daylight RAW, Landscape, Architecture and
  Concert show ⚠ before selection; Daily shows none; no toast covers the controls after
  selection; the chip opens the list.

**Phone (S25 Ultra):** most badges should disappear (RAW, 0.6x, 3x and 5x exist). That is the
real proof the badge isn't noise.

---

## Favourites and reorder

**Current state.**
- Long-press is the only way to star, and it's undiscoverable.
- The star is a text glyph.
- The limit is 5, truncated silently (CameraViewModel.kt:312-313).
- There's no ordering: favourites keep the repository order.
- Favourites are per camera and mode, implicitly, because the list is filtered.

**Proposal.**
- A ☆/★ toggle on every sheet card.
- Long-press on a strip chip keeps working, with a tick and a snackbar "Daily removed from favourites · Undo".
- The limit is 8, with a message, not a silent cut (B1).
- Drag to reorder in the manager (B5) and in a sheet "Edit favourites" mode.
- First run seeds the built-in favourites (Daily, Portrait 3x, Night are already marked).

**Effort:** S–M, about 5 h (order store, drag list, snackbar). **Tests:** emulator: star from
the sheet, reorder, limit message, Undo; C17 already covers the long-press both ways.

---

## Naming and descriptions

**Current state.**
- Presets have **no description**. The shelf dialog only says "Photo · back" (`describe`,
  CameraExtrasUi.kt:262-267).
- Looks have good descriptions, but only as an accessibility label (CameraScreen.kt:1442).
- Name collisions confuse the preset/look distinction:
  - "True tone" is both a preset and a look;
  - "Vivid" and "Vivid everyday" are presets, and "Vivid pop" is a look;
  - "Soft glow" is a look, and "Selfie warm glow" is a preset;
  - "Cinematic flat" is a preset and "Flat" is a look;
  - "Golden hour" is both a preset and a look.

**Proposal.**
- Naming rule: **a preset names the situation, a look names the colour.**
  - Rename the colour-only presets or fold them into looks: "Vivid", "Muted fade",
    "Vivid everyday" and "True tone" are Daily plus a look.
  - Remove them from the defaults, with migration: keep a stored copy if the user edited or
    starred one. Or rename them "Daily · Vivid".
  - **This is a product decision for you.**
- One-line taglines for every built-in, in a UI map (no model change). For example:
  - "Night: several frames merged for clean handheld night shots";
  - "Food: close focus, warm appetising colour";
  - "Slow-mo 240: 240 fps, plays 8× slower".
- Show them on the sheet cards and in the preset info sheet. Show the look descriptions
  (Look.kt:22-43) under the look thumbnails in the look sheet.

**Effort:** S, about 3 h (taglines 1.5 h, sheet and info wiring 1.5 h), plus the rename
decision. **Tests:** unit: every built-in has a tagline ≤ 70 characters, and preset names and
look names don't collide (after the decision).

---

## N. Other findings

- **N1 — Preset, Look, Filter, Style vocabulary.** The UI uses "preset", "look" and "filter"
  (FilterPanel) with no explanation. The user's own words in this project are "presets and
  filters". Recommendation:
  - camera set-ups = **Presets**;
  - looks and imported styles together = **Filters** (user-facing label; the code names stay);
  - today's FilterPanel controls = **Adjust**.
  - One label change, in the strings only.
- **N2 — Two black-and-white systems.**
  - Looks: Mono red filter and Toned mono.
  - The filter's `monochrome` with a colour filter: Mono street, Selfie B&W, Cinematic B&W
    (DefaultPresets.kt:469, :509, :522).
  - Choosing a colour look on a mono preset gives B&W anyway, which is confusing.
  - Recommendation: in the look sheet, show the mono filter as part of the B&W group ("B&W · yellow
    filter"), and disable colour looks while monochrome is on, with a note.
- **N3 — The toast covers the controls** (screenshot 011): the "On this phone" toast sits over
  the Before chip and the zoom pills. It's fixed by A1; also clamp all toasts above the strip.
- **N4 — The modified marker " •"** (CameraScreen.kt:1231) is cryptic. Replace it with an
  "Edited" dot plus a long-press menu "Save changes · Save as new · Reset".
- **N5 — Pro tools and multi-frame rows push the strip down.** In PRO, the merge row and the
  C1–C3 row could fold into one "Shot ▾" chip. That's camera layout, left to the camera-screen section.
- **N6 — Accessibility.** Chips under 48 dp. The star is read as "black star Daily", so use
  semantics "Daily, favourite". The look strip `clickable(enabled = !selected)` makes the
  selected look un-focusable for TalkBack; it should stay focusable with `selected = true` semantics.

---

## Prioritised list and dependencies

| # | Item | Effort | Depends on | Why this order |
|---|---|---|---|---|
| 1 | B2 groups (pure tables, misfile overrides, look groups) | S 5 h | — | Everything below uses them |
| 2 | B3a icons and badges | S 4 h | 1 | Cheap, big clarity gain |
| 3 | B1 strip = favourites + "All" sheet, and shelf retired | M 10 h | 1, 2 | Fixes crowding and the 12 unreachable presets |
| 4 | A1 compatibility badges, toast removed | S–M 5 h | 3 (sheet cards) | Honest before the shot; removes the toast covering controls |
| 5 | B4 search | S 4 h | 3 | Sheet header |
| 6 | Favourites limit, star toggle, Undo | S 3 h | 3 | |
| 7 | B5 Settings → preset manager (tap = details, Undo delete, reorder) | M 8 h | 1, 2, 6 | Clears Settings; Camera Lab reachable |
| 8 | Naming taglines (+ rename decision) | S 3 h | your decision | |
| 9 | B3b live look thumbnails | M 8 h | 1 | Needed before styles look good in the sheet |
| 10 | B6 import-first Styles (Lightroom wired, zip, folder, .cube, review, categorise, duplicates, share-to-app) | L 32 h | 1, 9 | Biggest value for "I import files", and unlocks the gallery swipe |
| 11 | N1/N2 vocabulary and B&W consolidation | S 3 h | 1 | |

**Total:** about 85 h. Items 1–7 (about 39 h) are one release, "presets you can find".
Items 9–10 (about 40 h) are a second, "your own styles".

**Decisions needed from you:**
1. Rename or remove the colour-only presets (Vivid, Muted fade, Vivid everyday, True tone)?
2. User-facing word for looks plus imported styles: "Filters" (recommended) or "Looks"?
3. Favourites limit: 8 (recommended) or unlimited with scrolling?

# 3 · Gallery and Editor — deep UX/UI analysis

Scope: the in-app gallery (new), trying looks on a taken photo, and the photo editor.
Evidence: source as of `f5cc636`/`d51306a`, and Android 17 emulator screenshots from today's tour
(`scratchpad/r/tour/ui-gallery/screens/*`, `captures/*`) and processing/editor tests
(`scratchpad/r/ui-gallery-*`). File refs are `path:line` under `app/src/main/java/com/presetcam/`.

---

## 0. What exists today (facts the proposals build on)

| Area | Today | Ref |
|---|---|---|
| Way into photos | Camera thumbnail: **tap = editor on the last photo**, long press = phone gallery (ACTION_VIEW), video = phone gallery, nothing yet = editor picker | `ui/CameraScreen.kt:805-829`, `ui/components/CameraControls.kt:260-283` |
| Navigation | One `screen` enum in `MainActivity` (CAMERA, SETTINGS, LAB, EDITOR); no back stack, no Navigation library | `MainActivity.kt:55-110` |
| Opening other photos | Editor "add photo" icon → system **Photo Picker** (`PickVisualMedia`, single image) | `ui/editor/EditorScreen.kt:229-232` |
| Incoming | VIEW/EDIT/SEND `image/*` → editor ("Edit in PresetCam") | `MainActivity.kt:144-160`, manifest :64-74 |
| Media permissions | **None** (no READ_MEDIA_*). The app can still list photos it created itself (MediaStore owner) | `AndroidManifest.xml:9-17` |
| Where photos go | `Pictures/PresetCam`, videos `Movies/PresetCam` (13 writers) | `camera/CameraEngine.kt:3194,3444,3909`, `processing/PhotoEditor.kt:571` … |
| Editor tabs | Light, Colour, Effects, Detail, Portrait, AI (6, equal width) | `domain/edit/EditModel.kt:16`, `EditorScreen.kt:1029-1062` |
| Editor tools | 20 Portrait/Reshape tools in one `LazyRow` of 70 dp items (≈ 3.5 screen widths), plus local tools under each slider tab | `EditModel.kt:57-77`, `EditorScreen.kt:992-1025` |
| **Looks in the editor** | **None.** The 20 looks (`domain/Look.kt:20`) are only applied at capture (`processing/PhotoFilter.kt`). A taken photo cannot get a look afterwards | grep: no `Look` in `ui/editor/*` |
| **Crop / rotate / straighten** | **No UI**, although `domain/geometry/{CropSolver,GeometrySettings,Upright,GeometryTransform}` exist | grep: no crop in `ui/editor/*` |
| Preview | 2048 px long side, GPU develop (passes on Android 17 today), full-size save in 1024 px tiles | `EditorViewModel.kt:1196,1204,1018` |
| Save | Always **"Save a copy"** into Pictures/PresetCam with EXIF summary + XMP provenance; original untouched | `EditorViewModel.kt:1086-1136`, `PhotoEditor.kt:560-578` |
| Edits memory | Per-photo JSON (settings, history, named versions) keyed by URI hash, 500 docs | `data/EditStore.kt` |
| History | Already **named steps with times**, jump-to-step, plus named **Versions** (save/compare/restore, max 30) | `ui/editor/HistorySheet.kt:43-147` |
| Compare | Hold-to-compare button + cycle Split → Side by side → Off | `EditorScreen.kt:588-681` |
| Child sliders | Fixed today: children appear on finger-up (`ChildSliders`) | `ui/editor/DevelopPanel.kt:133-160` |
| Look engine | Baked 33³ LUT per look, prewarmed on a background thread; GPU program shared with viewfinder | `domain/look/LookLuts.kt:13-64`, `PhotoFilter.kt:54-75` |

Screens observed (Android 17, 1080×2400):
- `052-editor-loaded.jpg`: photo gets ~35 % of the height (y 275→1105); panel + local tools + tabs ~55 %.
- `085-editor-color-tab.jpg`: photo shrinks further (y 275→1010); WB chip row is cut ("Tu…"); global sliders **and** a "Local tools" row with the **same names** (Temperature, Tint, Vibrance, Saturation).
- `053-editor-portrait-tab.jpg`: photo jumps to ~70 % height — **photo size changes on every tab switch**.
- Histogram overlay covers the photo's top-right corner in every tab.
- `051-editor-intro.jpg`: while a photo loads the area is plain black with all controls live — no progress feedback.
- `captures/editor-saved-copy.jpg`: save result OK.

---

## B7 · In-app gallery

**Problem.** There is no place to *see* your PresetCam photos. The thumbnail jumps straight into the
editor (user feedback: "the edit photo is taking its place"); browsing needs the phone's gallery via
a hidden long press; videos can't be reviewed in the app at all.

**Proposal.**
```
 Camera ── tap thumbnail ──►  VIEWER (last shot, full screen)
                               ┌─────────────────────────────┐
                               │ ←  12 Mar · 14:05   ⓘ  ⋮   │
                               │                             │
                               │        [ photo ]            │  ← swipe ◄ ► between shots
                               │                             │     pinch/double-tap zoom
                               │   Daily · Warm film         │  ← preset + look chip
                               ├─────────────────────────────┤
                               │ Share  Looks  Edit  Delete  │
                               └─────────────────────────────┘
                     swipe down ▼ or tap ⊞
                               ┌─────────────────────────────┐
                               │ PresetCam      All photos ▸ │
                               │ Today                        │
                               │ ▢ ▢ ▢ ▢                      │  grid 4 cols, date headers,
                               │ Yesterday                    │  ▶ badge on videos,
                               │ ▢ ▢ ▢ ▢ ▢ ▢ ▢ ▢              │  long-press = multi-select
                               └─────────────────────────────┘
```
- Tap thumbnail → **viewer** on the last shot (not the editor). Edit is one tap away.
- Grid with date headers, video badge + duration, multi-select (share / delete / apply look to many).
- ⓘ sheet: preset, look, lens, ISO/shutter, size, "edited copy of …" (from the EXIF summary + XMP).
- "Open in phone gallery" in ⋮ for Samsung features (Motion photo playback, Remaster).
- Video: tap plays inline (Media3 ExoPlayer or `VideoView`), Motion Photo plays on long press.

**Permissions (careful).**
| Option | Sees | Permission | Risk |
|---|---|---|---|
| A. Own photos only | everything PresetCam saved (MediaStore `OWNER_PACKAGE_NAME`/`RELATIVE_PATH LIKE 'Pictures/PresetCam%'`) | **none** (Android 10+) | After uninstall/reinstall or "clear data", old photos are no longer "owned" and disappear from the grid |
| B. A + "All photos ▸" | the system **Photo Picker** (multi-select) for anything else | none | Picker is a separate UI; fine for "pick photos to edit/apply look" |
| C. Full gallery | every photo on the phone | `READ_MEDIA_IMAGES/VIDEO`; on Android 14+ the user may grant **Selected photos only** (`READ_MEDIA_VISUAL_USER_SELECTED`) → must handle partial access + "Manage selection" | Google Play photo/video permission policy: allowed only when media access is core; a camera app's own gallery is accepted only with a declaration; extra review |

**Recommendation:** A + B now. Mitigate A's reinstall gap with a "Find my older PresetCam photos"
action that runs the Photo Picker pre-filtered to the folder (the user picks; we remember the URIs
with `takePersistableUriPermission` where the picker grants it). Re-evaluate C only if users ask.
(Option: Android's embedded photo picker — `androidx.photopicker` — can show the picker *inside* our
"All photos" tab on recent Android versions; verify availability on the Android 17 phone before relying on it.)

**Delete with undo.** Own items: `update(IS_TRASHED=1)` (Android 11+) → snackbar "Moved to trash · Undo"
→ `IS_TRASHED=0`. No system dialog for owned items; trash auto-empties after 30 days, and Samsung
Gallery's Recycle bin shows them. Non-owned (picked) items: `MediaStore.createTrashRequest` → one
system dialog for the batch. Never hard-delete.

**Implementation.**
- New `ui/gallery/{GalleryScreen, ViewerScreen, GalleryViewModel}.kt`, `data/MediaLibrary.kt`
  (Paging over a MediaStore cursor; `ContentObserver` for live updates after a capture).
- Thumbnails: `ContentResolver.loadThumbnail(uri, 320×320)` + `LruCache` (≈ 24 MB) — no new library;
  or Coil 3 if we want disk caching/crossfade for free (+1 dependency).
- Viewer: `HorizontalPager` (Compose 1.9 via BOM 2025.09.01); subsampled decode for zoom
  (`ImageDecoder` with `setTargetSize`, region decode on zoom > 1× via `BitmapRegionDecoder`) so a
  50 MP shot never decodes whole (50 MP ARGB = 200 MB).
- Navigation: add `Screen.GALLERY`/`VIEWER` to the enum and give the editor a "return to viewer"
  target (same pattern as `editorReturn`, `MainActivity.kt:55,106-110`).
- Thumbnail tap behaviour change in `CameraScreen.kt:816-829` (keep long press = phone gallery).

**Effort:** L (≈ 24-32 h: library + grid 8, viewer/zoom 8, video 4, delete/undo + share 4, tests 6).

**Tests (Android 17 emulator):** take 5 photos + 1 video → grid shows 6 with correct order/badges;
swipe in viewer; delete → undo restores (MediaStore row back, IS_TRASHED=0); delete → not undone →
row has IS_TRASHED=1; share intent fired with right URI; 50 MP synthetic JPEG opens without OOM
(memory < 300 MB, `Debug.getNativeHeapAllocatedSize`). **Phone:** Samsung Gallery shows the trashed
item in Recycle bin; Motion Photo playback; real 50/200 MP files; scroll smoothness at 2 000 photos.

---

## B8 · Swipe between looks on a taken photo (live)

**Problem.** Looks are camera-only. A user who shot in Natural cannot later try Warm film, and must
re-shoot. The editor has 6 tabs of sliders but **no looks at all**.

**What a preset can and cannot change after the shot.**
| Part of a preset | After capture? | How |
|---|---|---|
| Look (LUT) + strength | **Yes, exactly** | same baked LUT/shader as the viewfinder (`LookLuts`, `PhotoFilter`) |
| Filter grade (warmth, tint, split toning, skin protection) | **Yes** | `GradeParams.combine(look, filter, protectSkin)` (as `ProcessingGalleryTest.kt:62-66`) |
| Retouch Studio (face) | **Yes** | `PhotoRetoucher` path in `PhotoFilter.apply` |
| Capture finish (detail, natural skin, highlight roll-off) | Partly | runs on a JPEG, but noise/detail are best at capture |
| Exposure, ISO, shutter, lens/zoom, focus, flash, HDR/Night merge, RAW, stabilisation, frame rate | **No** | physically decided at capture → show as "camera-only" greyed in the preset sheet |

So the gallery offers **Looks** (and "Apply preset's look"), not whole presets. Honest labelling:
"Applies Concert's look and colour; camera settings only apply when shooting."

**Proposal.**
```
 ┌───────────────────────────────┐
 │ ←            Looks       Save │
 │                               │
 │   Natural │ Warm film         │  ← the split follows the finger: left = current look,
 │   [photo  │  photo   ]        │     right = next look; release past 30 % = commit
 │           │                   │
 │        Warm film  ●●●○○       │  ← name + strength dots (tap to show slider)
 ├───────────────────────────────┤
 │ Natural  Warm   Cool  Film … │  ← categories (Natural, Warm, Cool, Film, Cinematic, B&W)
 │ [▣]     [▣]    [▣]    [▣]    │  ← live mini-previews of THIS photo in each look
 └───────────────────────────────┘
```

**Architecture (instant, low memory).**
1. Decode a **display-size preview** once (long side = screen height, ≈ 1440×1080 = 6 MB ARGB).
2. One GL surface; shader samples the photo texture and **two LUT atlases** (current, next) and
   mixes by the swipe position (`x < split ? lutA : lutB`). Swiping costs one draw (~1-3 ms on an
   Adreno-class GPU at 1.5 MP; slower on SwiftShader but still interactive). No per-look bitmaps.
3. LUT atlases are already prewarmed for all looks (`LookLuts.prewarm`, `LookLuts.kt:30-33`); keep
   the 20 atlases on the GPU (33³ RGBA ≈ 144 KB each → ~2.9 MB total).
4. Mini-previews: one 160×213 downscale rendered once per look into a small atlas (20 × 136 KB ≈ 2.7 MB),
   lazily as the strip scrolls.
5. Save → full resolution through the **existing** `PhotoFilter.apply` pipeline (GPU with CPU
   fallback, keeps EXIF + Ultra HDR gain map), **but writing a copy**: today `apply` rewrites the
   file in place (`PhotoFilter.kt:42-53,100-118`) — add `applyToCopy(source, destName)` or let the
   viewer save through `PhotoEditor.saveCopy` (`PhotoEditor.kt:560`). Tag EXIF "PresetCam look: …".
6. Batch: multi-select in the grid → "Apply look to 12 photos" → foreground WorkManager job with
   progress notification; each output a copy.

Memory budget: preview 6 MB + mini atlas 3 MB + LUTs 3 MB + GL ≈ **< 20 MB** extra. Full-size save
peaks at decode size (12 MP ≈ 48 MB; 50 MP ≈ 200 MB → tile like the editor's 1024 px tiles).

**Also in the editor:** add a **Looks** tab (first tab) using the same component, so a look stacks
with slider edits (look applied after develop, matching camera order). Store `look` + `strength`
in `PhotoDocument` so it is part of history/versions.

**Intensity slider (requested 22 Dec).** Under the photo, while a look or preset style is shown, an
**Intensity** slider runs from **0 % to 100 %**, starting at 100 % (the designed look). It can only
**reduce** the look towards the original photo, never push it past the designed amount, so a
style can't be overdone and skin can't be pushed beyond what the look was tuned for.

```
┌─────────────────────────────┐
│                             │
│        (photo, live)        │
│                             │
│   ‹  Warm film · Film   ›   │   ← swipe changes look; name + group
├─────────────────────────────┤
│ Intensity  ────────●  100 % │   ← 0–100 %, double tap = 100 %
│ [mini previews of looks …]  │
│        Cancel     Save copy │
└─────────────────────────────┘
```

- **Behaviour:** dragging updates the photo live (GPU mix of original and look, same as the camera's
  strength). Double tap resets to 100 %. Swiping to another look keeps the chosen intensity,
  so comparing looks at 60 % compares like with like; a "reset to 100 % on each look" option is not
  needed. The value is shown while dragging and read out by TalkBack ("Intensity 60 percent").
- **Saved with the photo:** `look` + `strength` (0–1) are stored in `PhotoDocument`, so the edit
  can be reopened and changed later, and the saved copy's EXIF/XMP records "Warm film 60 %".
- **Existing engine:** looks already have a strength from 0 to 1.5 (`LookLuts.kt:16`, applied per
  pixel by `effectiveStrength`, `LookLuts.kt:60`, which already holds skin at the designed amount).
  This screen just clamps the range to 0–1; the camera's 0–150 % slider is unchanged unless you
  want it capped too (open question).
- **Imported styles (Lightroom/.cube):** same slider; 100 % = the style as imported, lower values mix
  towards the original. For Lightroom presets the mix is done on the result (not by scaling each
  slider), so every kind of style behaves the same.
- **Tests (Android 17):** at 0 % the saved copy equals the original (ΔE < 0.5); at 100 % it equals the
  look at full strength (ΔE < 2, as today's preview-vs-save test); values in between are monotonic
  (ΔE from the original grows with intensity); the slider cannot go above 100 %; the value survives
  reopening the photo.
- **Effort:** S (≈ 4–5 h on top of B8).

**Effort:** L (≈ 28-36 h: GL split-swipe view 10, mini-previews 5, save-as-copy path 5, editor Looks
tab + document field 8, batch job 6, tests 6).

**Tests (Android 17):** for 4 sample photos × 20 looks: on-screen frame (GL readback) vs saved
full-size copy mean ΔE < 2 (same as today's preview-vs-save test); swipe gesture commits at > 30 %
and cancels below; copy has EXIF look tag, original byte-identical; 20 looks rendered in < N s on the
emulator. **Phone:** swipe smoothness (frame time < 16 ms), thermal on batch of 50, Ultra HDR gain map
kept on Samsung Gallery.

---

## C6 · Thumbnail → viewer shared-element transition

Today the screen switch is instant (enum swap, `MainActivity.kt:71-95`). Proposal: wrap CAMERA/VIEWER
in `SharedTransitionLayout` (Compose 1.9) — thumbnail circle grows into the photo (300 ms,
emphasized-decelerate); back reverses it; swipe-down on the viewer drags it back to the thumbnail
(predictive back, Android 14+ `PredictiveBackHandler`). Reduced-motion setting → plain fade.
Effort S-M (6-8 h). Test: transition completes and viewer shows the same URI; with animator scale 0
no crash. Phone: feel.

---

## F9 · Editor tool rows

**Problems** (`053`, `052`, `085`):
1. 20 Portrait tools in one row (≈ 1 440 dp wide vs 411 dp screen); the tour skipped "Slim".
2. Slider tabs show a second row "Local tools" whose items **share the slider names**
   (Exposure…, Temperature…) — two controls named the same with different behaviour.
3. Photo size **jumps** between tabs (35 % → 70 % of height).
4. No crop/rotate even though the geometry engine exists.

**Proposal.**
```
 Tabs:  Looks | Adjust | Portrait | AI | Crop
 Adjust ▸ segmented:  Light · Colour · Effects · Detail       (sliders, as today)
          "Area…" button (not a second row) → opens local tools as a sheet:
             Brush · Radial · Linear · Sky · Subject · Defringe · Moiré · Halation
 Portrait ▸ segmented:  Skin · Face shape · Makeup · Body
          Skin: Retouch(one tap) Smooth Acne Skin tone Redness Dark circles Whiten Eyes Face light
          Face shape: Slim Eye size Chin Nose Volume Head Firm Contour
          Makeup: Makeup Teeth fix Hair
          Body: Body
 Crop ▸ aspect chips (Free 1:1 4:5 3:4 9:16 16:9) · straighten dial · rotate 90° · flip · Upright(auto)
```
- Fixed panel height (≈ 38 % of screen) for every tab → the photo never jumps; panel scrolls inside.
- Rename local tools ("Brush exposure", "Area colour") or move them behind "Area…".
- Wire Crop to `domain/geometry/*` (CropSolver/Upright) — store in `PhotoDocument`, render in the
  develop pass, include in save.

Effort M (≈ 12-16 h without crop; crop UI +12 h). Tests: every tool reachable in ≤ 2 taps (tour
asserts by name without scrolling); photo rect identical across tabs (bounds check); crop save
dimensions = chosen aspect. Phone: reach/ergonomics.

---

## F10 · Colour panel decluttering

`085`: segmented (Basic/Mix/Grading/B&W) + WB chips row (Pick, As shot, Auto, Daylight, Cloudy, Shade,
Tungsten… cut off) + 4 sliders + local tools row + tabs = 5 stacked strips.
Proposal: WB presets collapse into one "White balance: As shot ▾" chip with the eyedropper beside it;
Temp/Tint/Vibrance/Saturation below; Mix/Grading/B&W stay as the segmented row. Gain: one strip,
photo +90 px. Effort S (4 h). Test: all WB presets selectable from the dropdown; values unchanged.

---

## F11 · Compare

Exists (hold button, split, side by side — `EditorScreen.kt:588-681`). Gaps: the hold button is a
small icon among 3 others over the photo; no **press-and-hold on the photo itself**; split line not
draggable? (check) ; label "Original" only in some modes. Proposal: long-press anywhere on the photo =
original (haptic tick, "Original" chip); keep split/side-by-side in a ⋯ menu; draggable split line.
Effort S (3-4 h). Test: long-press shows the original bitmap (pixel compare), release restores.

---

## F12 · Save: copy vs replace (recoverable)

Today: always a copy (`EditorViewModel.kt:1086-1136`), message is long and auto-dismissed in 3.5 s
(`EditorScreen.kt:234-238`), no way to open the result.
Proposal:
```
 Save ▾  →  [ Save copy ]  (default)
            [ Save over original ]  – only for photos PresetCam created; original bytes kept
                                      in app storage → "Revert to original" in ⓘ for 30 days
            [ Share without saving ]
 After save: snackbar "Saved · Open · Share" (6 s, actionable, TalkBack-announced)
```
Overwriting non-owned photos needs `MediaStore.createWriteRequest` (system dialog) — offer only
"Save copy" for those. EditStore must re-key the document to the new URI (copy) or keep it (replace).
Effort M (8-10 h). Tests: replace keeps the same URI and `DATE_MODIFIED` changes; revert restores
byte-identical original; non-owned photo shows no "Save over" option. Phone: Samsung Gallery shows
the replaced photo, not a stale thumbnail.

---

## F13 · Named undo history

**Already done** (`HistorySheet.kt:108-143`: named, timed steps, jump-to, plus named Versions).
Remaining polish: show the step name in the undo/redo buttons' toast ("Undo: Exposure +0.5"),
thumbnails per version (128 px) in the Versions list, and a long-press on Undo opens History.
Effort S (3-4 h).

---

## C4 · Slider animations

Child-slider jump fixed (`DevelopPanel.kt:133-160`). Next: `AnimatedVisibility(expandVertically +
fadeIn, 180 ms)` for children appearing after finger-up; haptic `CLOCK_TICK` when crossing 0/default;
value bubble above the thumb while dragging; double-tap reset animates the thumb back (spring).
Effort S (4-5 h). Test: child rows appear only after `dragging == null` (already unit-tested) and
the panel height animates (no layout jump > 1 frame).

---

## Other findings (editor)

| # | Finding | Proposal | Effort |
|---|---|---|---|
| E-a | Loading a photo shows a black area with every control enabled (`051`) | Skeleton + progress ("Opening 50 MP photo…"), disable controls until `preview != null` | S 2 h |
| E-b | Histogram overlay hides the photo corner in every tab (`052`, `085`, `053`) | Off by default; show on demand (button) or dock it in the panel header | S 2 h |
| E-c | No **Share** in the editor top bar | Add Share (shares a rendered copy without saving to gallery, cache file + FileProvider) | S 3 h |
| E-d | "add photo" icon meaning unclear (`052`) | Label "Open photo"; long-press tooltips on every top-bar icon | S 1 h |
| E-e | Editor photo loaded **full size** in memory (`EditorViewModel.kt:354`, cap 64 MP = 256 MB ARGB, `PhotoEditor.kt:641`) | Keep preview-size in memory, decode full size only for save (tiled) — protects 200 MP Samsung shots and low-RAM phones | M 8 h |
| E-f | HEIC / 10-bit / Ultra HDR input | Verify HEIC opens (ImageDecoder), keep gain map on save copy (the capture path already does) | S-M 4 h + phone |
| E-g | RAW (DNG) opened via our own developer (`PhotoEditor.kt:122-157`) | Show "RAW" badge + a "RAW develop" header (exposure latitude explained); fall back clearly when the DNG can't be read (today's emulator DNG failure shows the risk) | S 3 h |
| E-h | Accessibility: sliders announce value? tabs are `clickable` Columns without `Role.Tab`/selected state (`EditorScreen.kt:1035-1040`) | `Modifier.selectable(role = Role.Tab)`, slider `progressSemantics`/`setProgress`, 48 dp targets (tab indicator 18×3 dp) | S 4 h |
| E-i | Toast messages auto-hide after 3.5 s regardless of length (`EditorScreen.kt:234-238`) | Duration by length (≥ 6 s for long), actionable snackbars, `LiveRegion` | S 2 h |
| E-j | Provenance | Keep XMP provenance on look-only copies too (B8); show "Edited with PresetCam: …" in the viewer ⓘ | S 2 h |

---

## Prioritised plan and dependencies

| Order | Item | Why first | Depends on | Effort |
|---|---|---|---|---|
| 1 | **B7 gallery (own photos) + viewer + delete/undo** | The user's #1 complaint; unlocks B8 and C6 | — | L |
| 2 | **B8 looks on taken photos** (viewer + editor Looks tab) | Biggest product gap: looks only exist at capture | B7 viewer; `PhotoFilter` copy mode | L |
| 3 | F9 tool rows + fixed panel height | Removes duplicate names and the jumping photo | — (Crop part independent) | M |
| 4 | F12 save options + snackbar, E-c Share | Everyday flow | B7 (Open → viewer) | M |
| 5 | F10 colour panel, F11 compare, E-a, E-b, E-d, E-i | Quick polish | F9 layout | S each |
| 6 | C6 transitions, C4 slider animation | Feel | B7 | S-M |
| 7 | Crop/rotate UI on existing geometry engine | Missing basic tool | F9 tab | M |
| 8 | E-e memory, E-f HEIC/Ultra HDR, E-g RAW, E-h a11y | Robustness | — | S-M |

Totals ≈ 110-140 h. Emulator (Android 17) covers function, pixels (preview vs save), memory and
accessibility tree; the phone round covers feel (swipe frame time, transitions), Samsung Gallery
interplay (trash, replaced photos, Motion photo, Ultra HDR), 200 MP files and thermal on batches.

Out of scope here but noticed: camera thumbnail long-press is the only path to the phone gallery and
is undiscoverable (belongs to the camera-screen analysis).

# 4. Settings, onboarding, app icon, accessibility, theme and motion

Scope: everything outside the camera screen, editor and gallery. These are the Settings and Backup screens, the first run and permissions, the launcher icon and its shortcuts, theme and colour, type, accessibility, motion, sounds and haptics.

Evidence comes from the code on branch `claude/presetcam-0.14.0-auto-colour` (HEAD d51306a), plus Android 17 emulator screenshots in the scratchpad:
- `set2/ui-gallery/settings-effect/001…021`
- `sys2/firstLaunchPermissions/ui-gallery/system-permissions/001…005`
- `sys/locationTags/ui-gallery/system-location/001`
- `r/tour/ui-gallery/**`

Effort: S is under 4 h, M is 4–12 h, L is over 12 h. Hours are engineering time including tests.

---

## 0. Findings that are bugs, not taste (fix first)

| # | Finding | Evidence | Fix | Effort |
|---|---|---|---|---|
| 0.1 | **The permission screen title is invisible.** "PresetCam needs the camera" is drawn black on black. `Text(...)` gets no colour and sits outside any `Surface`, so `LocalContentColor` falls back to black. | `ui/PermissionScreen.kt:38`; screenshot `sys2/firstLaunchPermissions/.../003-explanation.jpg` shows the icon, body text and buttons but no title | Set `color = Color.White` or wrap the screen in `Surface(color = Black)`. Mark the title `semantics { heading() }`. | S, 0.5 h |
| 0.2 | **"Shutter speed priority" is the wrong name.** The row picks *Prioritise quality / Prioritise speed* (the CameraX capture mode: zero shutter lag vs maximum quality). It has nothing to do with shutter speed, and it sits next to "Slowest auto shutter", which *is* about shutter speed. | `SettingsScreen.kt:233-239` | Rename it "Capture priority" with the summary "Quality: best detail, slower · Speed: shortest delay" | S, 0.5 h |
| 0.3 | **Disabled rows don't say why.** "Auto lens switching" (`:222-231`) and "Focus enhancer" (`:310-315`) keep their normal text when greyed out. "Auto ISO limit" and "Slowest auto shutter" (`:353-381`) show "Camera decides" greyed with no reason. "Ultra HDR priority" and "Keep Ultra HDR with looks" (`:248-273`) are greyed when Auto HDR is off, but don't say "Turn on Auto HDR first". The emulator settings test (screenshots `002-FAIL-ST03`, `006-FAIL-ST08`, `009-FAIL-ST28`) shows these rows looking broken. | as listed | Pass a `disabledReason: String?` to `SwitchRow`/`ChoiceRow` (`SettingsComponents.kt:73-166`). When disabled, show it in place of the summary at ≥4.5:1 contrast (see 0.4), and set `stateDescription`. Reasons: "This phone has one back lens", "Needs manual sensor control, which this camera doesn't offer", "Turn on Auto HDR first". | S, 3 h |
| 0.4 | **Disabled summary text is too faint:** `CamColors.Secondary` at 60% on `#1C1C1E` is about 3.0:1 | `SettingsComponents.kt:84` | The disabled *title* can stay dim (WCAG exempts it), but the *reason* line must be readable. Use `Secondary` at 100% (6.1:1). | S |
| 0.5 | **Global flash has a stored setting but no Settings row.** `AssistantSettings.flash` (default AUTO, `AssistantSettings.kt:64`) is only reachable per preset from the camera screen. The settings test reported ST12 as "set through the store". | `AssistantSettings.kt:64`, missing in `SettingsScreen.kt` | Add a "Flash" `ChoiceRow` (Auto / On / Off / Torch where supported) in Capture → Photo. Summary: "Presets with their own flash setting override this". When the bound camera has no flash: "This camera has no flash; the front camera lights the screen". | S, 2 h |
| 0.6 | **Quick shutter is silently cancelled by "Hold the shutter → Record video"**, the default (`CameraExtrasUi.kt:82-102`). Quick shutter only works when holding does nothing; the settings test had to set Hold = Nothing to prove it. | `SettingsScreen.kt:345`, `CameraExtrasUi.kt:87-102` | Put both rows next to each other. When Hold = Record video or Burst, Quick shutter shows "Off while holding the shutter records video. Change ‘Hold the shutter’ to use it", with an inline action that opens that row. | S, 2 h |
| 0.7 | **"Send device profile" duplicates "Camera Lab":** both call `onOpenLab` | `SettingsScreen.kt:546-552` | Remove the duplicate row; Camera Lab's own screen already has Share | S |
| 0.8 | **The first real setting is below the fold.** A 34 sp title with 56 + 40 dp padding plus the Backup card (export, import, extract, two notes) fills the first screen; "Sharpening" only appears at the very bottom | `SettingsScreen.kt:165-189`; screenshot `set2/.../001-settings-before.jpg` | Covered by the new structure (§1) | — |

---

## 1. Settings: current inventory (F14, B4, B5)

### 1.1 Every row today (one scrolling list)

| Group (file:line) | Rows | Count |
|---|---|---|
| Backup & restore card (`SettingsComponents.kt:172-238`) | Export all · Import all · Extract everything (plus 3 explanatory paragraphs) | 3 actions |
| (untitled) `:183` | Backup, sharing and battery → BackupScreen | 1 |
| Camera Assistant `:191-316` | Sharpening · Noise reduction · Auto lens switching · Shutter speed priority (0.2) · Auto HDR · Ultra HDR priority · Keep Ultra HDR with looks · Looks on Night and Portrait photos · Protect skin tones · Anti-flicker · Focus enhancer | 11 |
| Shooting `:319-414` + `CameraExtrasUi.kt:79-138` | Photo aspect ratio · Volume keys · Hold the shutter · Presets on the strip · Arrange modes · Multiple exposure (→ Shots, Blend when on) · Quick shutter · Focus before each photo · Auto ISO limit · Slowest auto shutter · Shutter sound · Save selfies as previewed · Keep original of retouched photos · Location tags | 14 (+2) |
| Video `:417-446` + `CameraExtrasUi.kt:142-212` | Video stabilisation · HDR10-bit video (HLG) · Video type · Time-lapse speed · Dual recording inset · Front camera as the main picture · Steadier selfie video · Auto frame rate · Photos while recording · Wind filter · Voice isolation | 11 |
| Viewfinder `:449-490` | Grid lines · Horizon level · Histogram · Floating shutter · Motion photos · Palm shutter · Voice shutter · Haptic feedback | 8 |
| Smart camera `:494-505` | Tap to track · Scene suggestions · Group portraits | 3 |
| Reset `:509-517` | Reset settings · Reset built-in presets | 2 |
| Presets `:520-533` | **One row per preset, 51 on this build** ("All 51 presets" in screenshot 001), each with Export and Delete/Reset | 51 |
| Editing `:536-541` | Photo editor (a way into the editor, not a setting) | 1 |
| Diagnostics `:545-617` | Camera Lab · Send device profile (dup) · Share error report with AI · Save error report as file · Save Flat to standard LUT (.cube) · PresetCam RAW developer (lab) · Smart photo super-resolution (lab) · Keep RAW bursts (lab) · Clear diagnostics log | 9 |
| About `:621` | Version (a tap does nothing) | 1 |
| BackupScreen (`BackupScreen.kt:161-212`) | Back up now · Keep a backup up to date · Restore from a backup · Undo the last restore · Share presets · Scan a code · Read a code from a picture · Battery and heat care (+ live status) | 8 |

**Total: 64 rows on the main list (66 with multiple exposure), plus 51 preset rows, makes 115–117 rows in one scroll, plus 8 on a sub-screen.**

### 1.2 Problems with the current grouping
- **Grouped by where it came from, not by what the user wants to do.** "Camera Assistant" is borrowed from Samsung. Its rows are photo processing (sharpening, noise), lens choice, HDR format and look behaviour.
- **Wrong homes:**
  - Motion photos, palm shutter, voice shutter and haptics are capture or controls, not "Viewfinder".
  - "Save Flat to standard LUT" is a video and looks tool, not Diagnostics.
  - Video type, time-lapse speed and dual inset are *modes* chosen on the camera screen; in Settings they duplicate the mode UI.
  - "Photo editor" is a way into the editor, not a setting.
  - Battery and heat care is hidden inside "Backup, sharing and battery".
- **Sound is split across two places:** shutter sound sits in Shooting, while wind filter and voice isolation sit in Video. Haptics is in Viewfinder.
- **Lab switches sit among support actions.** Users can't tell experimental features from bug reporting.
- **The 51-row preset list** pushes Diagnostics and About roughly 6 screens down (the tour's Camera Lab step failed for this reason; tour screenshot `048-FAIL-camera-lab.jpg`).
- **No search and no summaries:** you can't see "what's on" without opening every group.
- **Long descriptions** (Looks on Night and Portrait photos: 2 sentences; Motion photos: 2; Keep Ultra HDR: 2; Super-resolution: 3) make rows 4–5 lines tall at 1.0 font scale and 8–10 lines at 2.0.

### 1.3 Proposed structure: settings home with sections (F14)

Home shows 8 section rows with icons and a **live summary** (what's on). Search sits at the top. Each section opens its own screen of 3–14 rows.

```
Settings                                   [🔍 Search settings]
├─ 📷 Photo            "Light sharpening · Adaptive NR · Ultra HDR on"
│   ├─ Processing
│   │   ├─ Sharpening                       (was Camera Assistant)
│   │   ├─ Noise reduction
│   │   ├─ Capture priority                 (renamed, 0.2)
│   │   ├─ Focus before each photo
│   │   ├─ Auto ISO limit                   (disabled reason, 0.3)
│   │   └─ Slowest auto shutter
│   ├─ Format
│   │   ├─ Photo aspect ratio
│   │   ├─ Auto HDR (Ultra HDR photos)
│   │   ├─ Ultra HDR priority               ("Turn on Auto HDR first")
│   │   └─ Keep Ultra HDR with looks
│   ├─ Flash                                (NEW row, 0.5)
│   ├─ Motion photos                        (from Viewfinder)
│   ├─ Multiple exposure → Shots, Blend
│   ├─ Save selfies as previewed
│   └─ Keep original of retouched photos
├─ 🎥 Video            "Standard stabilisation · SDR · Auto frame rate"
│   ├─ Video stabilisation
│   ├─ HDR10-bit video (HLG)
│   ├─ Steadier selfie video
│   ├─ Auto frame rate
│   ├─ Photos while recording
│   ├─ Time-lapse speed                     (Video type & dual moved to the camera's mode UI;
│   ├─ Dual recording: inset · front as main  kept here only as defaults)
│   └─ Save Flat to standard LUT (.cube)    (from Diagnostics)
├─ 🎨 Looks & colour   "Skin protection on · Looks on Night/Portrait off"
│   ├─ Protect skin tones
│   ├─ Looks on Night and Portrait photos
│   ├─ Anti-flicker                         (it's exposure, but users meet it as "bands")
│   └─ (later) default look for new presets
├─ 🔭 Lenses & focus   "Auto lens switching on · Focus enhancer on"
│   ├─ Auto lens switching                  (disabled reason)
│   ├─ Focus enhancer
│   └─ Tap to track · Group portraits       (from Smart camera)
├─ 🖐 Controls         "Volume keys: shutter · Hold: record video"
│   ├─ Hold the shutter
│   ├─ Quick shutter                        (directly under Hold, with conflict text, 0.6)
│   ├─ Volume keys
│   ├─ Floating shutter
│   ├─ Palm shutter · Voice shutter
│   ├─ Presets on the strip · Arrange modes
│   └─ Scene suggestions
├─ 🖼 Viewfinder       "Grid 3×3 · Level · Histogram off"
│   ├─ Grid lines · Horizon level · Histogram
├─ 🔊 Sound & haptics  "Silent · Haptics on"
│   ├─ Photo sound            (NEW split, §5)
│   ├─ Recording sounds       (NEW split)
│   ├─ Follow phone's silent mode (NEW)
│   ├─ Haptic feedback        (from Viewfinder)
│   ├─ Wind filter · Voice isolation        (from Video: audio processing)
├─ 📁 Presets          "51 presets · 3 custom · 2 imported"   ← collapsed list (B5)
│   ├─ [Import presets]  [Create]  [Share]  (Import is the main action, B6)
│   ├─ Search / category tabs
│   ├─ preset rows (Export · Delete/Reset)
│   └─ Reset built-in presets
├─ 💾 Backup & storage "Last backup 2 days ago · Auto-backup on"
│   ├─ Back up now · Keep a backup up to date
│   ├─ Restore · Undo the last restore
│   ├─ Export all · Import all (config .json)
│   ├─ Share presets · Scan a code · Read a code from a picture
│   └─ Location tags                        (privacy; asks permission)
├─ 🔋 Battery & heat   "Care on · 31 °C"
│   └─ Battery and heat care + live status
├─ 🧪 Labs             "2 of 3 on"           (clearly experimental)
│   ├─ PresetCam RAW developer
│   ├─ Smart photo super-resolution
│   └─ Keep RAW bursts
├─ 🩺 Help & diagnostics
│   ├─ Camera Lab (with Share device profile inside)
│   ├─ Share error report with AI · Save error report as file
│   ├─ Extract everything
│   └─ Clear diagnostics log  (snackbar undo, §4)
├─ ↺ Reset settings
└─ ℹ About  (version · licences · privacy · "What's new")
```

**Home screen mock-up (dark, One UI-like):**
```
┌──────────────────────────────────────┐
│ ←  Settings                          │  ← small top bar; large title collapses on scroll
│ ┌──────────────────────────────────┐ │
│ │ 🔍 Search settings               │ │
│ └──────────────────────────────────┘ │
│ ╭──────────────────────────────────╮ │
│ │ 📷 Photo                       › │ │
│ │    Light sharpening · Ultra HDR  │ │
│ │ 🎥 Video                       › │ │
│ │    Standard stabilisation · SDR  │ │
│ │ 🎨 Looks & colour              › │ │
│ │ 🔭 Lenses & focus              › │ │
│ │ 🖐 Controls                    › │ │
│ │ 🖼 Viewfinder                  › │ │
│ │ 🔊 Sound & haptics             › │ │
│ │    Silent                        │ │
│ ╰──────────────────────────────────╯ │
│ ╭──────────────────────────────────╮ │
│ │ 📁 Presets              51     › │ │
│ │ 💾 Backup & storage            › │ │
│ │ 🔋 Battery & heat              › │ │
│ ╰──────────────────────────────────╯ │
│ ╭──────────────────────────────────╮ │
│ │ 🧪 Labs · 🩺 Help · ℹ About    › │ │
│ ╰──────────────────────────────────╯ │
└──────────────────────────────────────┘
```

**Implementation:**
- **Navigation.** Settings is a single composable today, with `showBackup` as a boolean sub-screen. Add a small `SettingsRoute` sealed class plus `AnimatedContent` (or Navigation-Compose, already a likely dependency; check `build.gradle`) in `SettingsScreen.kt`. Split the file into `SettingsHome.kt`, `PhotoSettings.kt`, `VideoSettings.kt` and so on. The rows' `update { … }` lambdas move unchanged.
- **Summaries.** A pure `SettingsSummary.of(settings, extras, caps): Map<Section, String>`, unit-tested.
- **Search (B4).** A static index `SettingsIndex: List<Entry(title, keywords, section, anchorKey)>` built from the same row titles; pure, so unit-testable. Selecting a result opens the section and scrolls with `LazyListState.animateScrollToItem` to the row, then flashes it (§6 motion). Keywords give synonyms: "beep → sound", "mute", "stabiliser", "HDR", "LUT", "GPS".
- **Collapsed presets (B5).** The section is its own screen, so nothing is listed on the home screen.
- **No DataStore migration needed:** the same fields, only moved. New fields (`photoSound`, `videoSound`, `followSilentMode`) are in §5.
- **Risk.** Every emulator test that scrolls Settings (SettingsEffectTest, SystemBehaviourTest.locationTags, ScreenTourTest) finds rows by title on one list. Give them an `openSettingsRow(section, title)` helper that uses search, which also makes them faster and stops fling misses.
- **Effort:** L, about 16–20 h (navigation 4, split files 3, summaries and search 5, disabled reasons 3, tests 4).
- **Tests on the Android 17 emulator:**
  - every row reachable from search;
  - every section opens;
  - each summary matches its stored values;
  - a disabled row shows its reason (the emulator has no manual sensor, one lens and no Ultra HDR, an ideal case);
  - font scale 2.0 renders without clipping.
- **Needs the phone:** that the summaries feel right on a real Samsung, which has more capabilities.

---

## 2. First run (F15) and empty states (F16)

### 2.1 Current
- There's no onboarding: grepping for onboarding, firstRun or tutorial finds nothing.
- First launch goes system camera dialog, then `PermissionScreen` if refused (title invisible, 0.1), then the camera.
- The emulator test (`SystemBehaviourTest#firstLaunchPermissions`) confirms the flow works: screenshots `001-dialog-first`, `003-explanation`, `005-viewfinder`.
- The microphone is asked together with the camera, and location only from Settings, which is good.
- Nothing explains presets vs looks vs modes, the favourites long-press, swipe gestures, or the thumbnail tap (editor) vs long-press (gallery). The tour's script needed several tries to find these, and so will people.

### 2.2 Proposal: 3 cards plus 1 optional step, shown once after the camera permission is granted, skippable

```
┌─────────────────────────┐ ┌─────────────────────────┐ ┌─────────────────────────┐
│   [animated strip]      │ │  [photo cross-fading    │ │  [grid of photos]       │
│                         │ │   through 3 looks]      │ │                         │
│  Presets set up the     │ │  Looks are the colour.  │ │  Your photos, edited    │
│  camera for the shot.   │ │  Swipe to try them —    │ │  in one tap. Long-press │
│  Long-press ★ to keep   │ │  on the camera or on    │ │  the thumbnail for the  │
│  your favourites here.  │ │  any photo later.       │ │  phone's gallery.       │
│        ● ○ ○  Skip  Next│ │        ○ ● ○  Skip  Next│ │        ○ ○ ●   Start    │
└─────────────────────────┘ └─────────────────────────┘ └─────────────────────────┘
Optional 4th: "Make it yours": grid 3×3 on/off · shutter sound on/off · import Lightroom presets
```

**Implementation:**
- `OnboardingScreen.kt` with a `HorizontalPager`, and an `onboardingSeenVersion: Int` in DataStore. Bumping the version reshows only *new* cards, the same mechanism as "What's new".
- The illustrations are the app's own sample photos (ProcessingGallery assets) run through real looks, so there are no new art assets.
- Respect reduce motion (§6).

**Effort:** M, 8 h. **Emulator test:** fresh install → the cards show → Skip → the camera; a relaunch doesn't show them; font scale 2.0. **Phone:** nothing specific.

### 2.3 Empty states (F16)

| Where | Today | Proposed |
|---|---|---|
| Thumbnail before any photo | Shows a photo-library icon; a tap opens the picker (`CameraControls.kt:290`, `CameraScreen.kt:824`) | Keep it, and add the label "Open a photo to edit" (it's already the content description) as a one-time tooltip |
| Presets section with no custom presets | — (only built-ins listed) | Card: "Bring your Lightroom presets: .xmp, .lrtemplate, DNG, several at once" [Import] |
| Favourites empty | The strip shows everything (`CameraScreen.kt:1218`) | Fine; add a one-time tip on the first long-press |
| Diagnostics with 0 errors | Shows "0 errors, 0 crashes saved" | "No problems recorded 🎉" and dim the share actions |
| Gallery (new feature) | n/a | "Take your first photo", with a shutter button |

Effort S, 3 h.

---

## 3. App icon (E1–E4)

### 3.1 Current
- **Adaptive icon** (`res/mipmap-anydpi-v26/ic_launcher.xml`):
  - background is the colour `#111114` (`values/colors.xml`);
  - foreground is `drawable/ic_launcher_foreground.xml`, a **white rounded camera body with a viewfinder hump, a gold (`#FFC94A`) lens ring, a white glint and a small gold flash window**, inside the 66 dp safe zone;
  - monochrome is the **same foreground**, so Android's themed icon works.
- **Weaknesses:**
  - It's a generic "camera" glyph. It looks like a stock or emulator camera icon and says nothing about presets or looks.
  - In monochrome, the lens ring fills the evenOdd cut-out, so the lens becomes one solid blob at small size.
  - `roundIcon` points to the same adaptive icon (fine).
- **No branded splash:** the default Android 12+ splash shows the launcher icon on a black window (`themes.xml`, no `windowSplashScreen*`). No `core-splashscreen` is used.
- **Shortcuts:** one dynamic shortcut, "Edit a photo", using the full launcher mipmap as its icon (`MainActivity.kt:115-121`). Shortcut icons should be simple glyphs on the theme circle.
- **No notifications exist**, so no notification icon is needed yet. If a background save or download notification is added later, a white-only `ic_stat_presetcam` will be required.

### 3.2 Three concepts (108×108 dp canvas, 66 dp safe circle centred at 54,54, keylines r = 33)

**Concept A, "Graded aperture" (recommended).**
- **Background:** a vertical linear gradient, `#0E1116` at the top to `#05070A` at the bottom.
- **Foreground:** a 6-blade aperture, outer radius 26 dp and inner opening radius 9 dp, centred (54,54). Each blade is a path rotated 60° from the one before, so there are 6 paths.
- **Blade fills step through the "look" gradient, clockwise from the top:**

  | Blade | Colour |
  |---|---|
  | 1 | `#2EC4B6` teal |
  | 2 | `#3FA7D6` |
  | 3 | `#6C8EF5` |
  | 4 | `#F25F5C` |
  | 5 | `#FF9F43` |
  | 6 | `#FFC94A` amber (the existing accent, for continuity) |

- **Detail:** a 1.5 dp gap between blades (the background shows through), and a centre opening drawn as `#05070A`.
- **Optional:** a 2 dp white arc on the upper-left of the outer edge at 35% opacity, as a highlight.
- **Monochrome:** the same 6 blades as one solid colour with the 1.5 dp gaps kept, so the glyph still reads as an aperture when themed.
- **Why it works:**
  - it reads as "camera" through the aperture;
  - the colour sweep says "looks and colour grading";
  - it's distinctive next to Samsung Camera (white or blue) and the Pixel camera;
  - it stays legible at 24 dp.

**Concept B, "Preset dial".**
- **Background:** `#111114`.
- **Foreground:** a camera mode-dial seen from the top: a circle of radius 24 dp, 3 dp stroke `#E8E8EA`, with 12 tick marks every 30°. The tick at 12 o'clock is longer (6 dp) and amber `#FFC94A`.
- **Centre:** a filled circle of radius 11 dp in amber, with a "P" glyph cut out (evenOdd, geometric sans, about 12 dp tall).
- **Monochrome:** the stroke circle, the ticks and the P disc.
- **Says:** presets and pro control. More "tool", less "colour".

**Concept C, "Frame + swatch".**
- **Background:** `#0B0B0D`.
- **Foreground:** a rounded viewfinder frame drawn as 4 corner brackets, each arm 14 dp with a 3.5 dp stroke, white, framing a 36×36 dp area.
- **Inside:** 3 diagonal colour bands clipped to a rounded square (radius 8): `#2EC4B6`, `#FFC94A` and `#F25F5C`, each a parallelogram at 30°.
- **Monochrome:** the brackets plus the bands as one tone, with 2 dp gaps between bands.
- **Says:** framing plus colour. The closest to "preset filters" apps, the least "camera".

**Recommendation: A.** I'll draw all 3 as vectors and render previews (adaptive circle, squircle, themed monochrome, 48 dp and 24 dp) so you can choose.

### 3.3 Delivery (E2–E4)
- **E1/E2.** New `ic_launcher_foreground.xml`, a new `ic_launcher_background.xml` (gradient `<shape>` or vector), and a dedicated `ic_launcher_monochrome.xml`. `<monochrome>` points to the new file.
- **Fallback PNGs:** for API < 26. The app's minSdk is likely 26+ (check `build.gradle`); if so, the vectors are enough.
- **Play Store:** a 512×512 PNG is exported from the same vector.
- **E3 splash.**
  - Add `androidx.core:core-splashscreen`.
  - Style `Theme.PresetCam.Starting` with:
    - `windowSplashScreenBackground` `#05070A`;
    - `windowSplashScreenAnimatedIcon` set to the aperture, optionally as an `AnimatedVectorDrawable` whose blades rotate 30° and open over 450 ms;
    - `postSplashScreenTheme`.
  - Call `installSplashScreen()` in `MainActivity` before `enableEdgeToEdge()` (`MainActivity.kt:58`).
  - Keep the splash on screen until the camera is bound (`setKeepOnScreenCondition { !cameraReady }`, with a 1.5 s cap), which also hides the black start (F7).
- **E4 shortcuts.**
  - Static `res/xml/shortcuts.xml`, each with a 24 dp monochrome glyph:
    - "Selfie": a front-camera intent extra;
    - "Video": a mode extra;
    - "Gallery": once it exists;
    - "Edit a photo": existing, re-iconed.
  - `MainActivity` already parses intents (`:141-151`).
- **Effort:** E1 drawing plus previews M (6 h); E2 S (1 h); E3 S–M (4 h); E4 S (3 h).
- **Emulator test:** the launcher shows the new icon; themed icons turned on (Android 13+ `Wallpaper & style`, scriptable via `cmd overlay`, or by checking the resource) render the monochrome layer; the splash shows; each shortcut opens the right mode (`adb shell am start -n …/.MainActivity --es …` and through the `ShortcutManager` list).
- **Phone:** how it looks on the One UI 8 home screen (squircle mask), and with themed icons on.

---

## 4. Confirm dialogs vs undo (F17)

**Existing dialogs and their verdicts:**

| Dialog | file:line | Destructive? | Verdict |
|---|---|---|---|
| Clear diagnostics log? | `SettingsScreen.kt:630-643` | Yes, data lost | **Replace with undo:** keep the log in a `.bak` for 10 s, then show a snackbar "Log cleared · Undo" |
| Import config: Presets and settings / Presets only | `:645-670` | Changes settings | Keep as a choice dialog, but rename it to "Add presets" with clear buttons, and preview the count ("12 presets, 1 settings file") |
| Reset built-in presets? | `:672-686` | Yes | **Undo:** snapshot the preset list, then snackbar "Built-in presets reset · Undo" |
| Delete / Reset “preset”? | `:714-727` | Yes | **Undo:** delete straight away, then snackbar "Deleted ‘Daily copy’ · Undo" (5 s) |
| Reset settings | `:510` (runs immediately?) | Yes | Snapshot, then snackbar Undo |
| Restore this backup? | `BackupScreen.kt:297` | Already makes a safety copy, plus "Undo the last restore" | Keep the dialog (it has real options to choose), but it's fine because undo exists |
| Add scanned presets? | `BackupScreen.kt:236` | Additive | Fine; could add directly, then snackbar "Added 3 · Undo" |
| New preset (name) | `PresetEditorSheet.kt:688` | Input | Fine |

**Implementation:**
- A shared `UndoSnackbar` helper: the ViewModel exposes `undoable(message, undo: suspend () -> Unit)`.
- Settings already has a `SnackbarHost` (`SettingsScreen.kt:627`).
- Repositories need `snapshot()` / `restore(snapshot)` functions; presets and settings are JSON, so cheap.
- **Effort:** M, 6 h.
- **Emulator test:** delete a custom preset, tap Undo, and the preset is back with the same id and favourite flag; let the snackbar expire, and it's gone after a relaunch.

---

## 5. Sounds and haptics (D1–D5, plus haptics review)

### 5.1 Current
- **One switch, "Shutter sound"** (`SettingsScreen.kt:383-389`): `AssistantSettings.shutterSound`, default **false** (`AssistantSettings.kt:98`). It covers the photo click *and* the recording start/stop beeps.
- **When forced:** where `CameraInfo.mustPlayShutterSound()` is true, the row is disabled with "Required in this region", which is good.
- **Where the sounds play:** `CameraEngine.kt:2441, 3403, 3452, 3634, 3672`, all through `MediaActionSound`.
- **Not handled today:**
  - the ringer mode: there's no `AudioManager.getRingerMode` use;
  - the start beep plays at recording start, so it can be recorded into the clip's audio.
- **Haptics:**
  - a single switch, default on (`AssistantSettings.kt:77`), sitting under "Viewfinder";
  - uses `TextHandleMove` for ticks and `LongPress` for the shutter, hold and lock (`CameraScreen.kt:299, 839, 849, 865`; `DevelopPanel.kt:314, 329`);
  - preset change, mode change, level reached and the end of a timer have no haptics.

### 5.2 Proposal

| # | Row (in Sound & haptics) | Values | Store |
|---|---|---|---|
| D1 | **Quick toggle on the camera top bar:** a speaker icon (🔈 or 🔇), shown only when the region doesn't force the sound | on / off | maps to D2 fields |
| D2 | Photo sound | On / Off | new `photoSound: Boolean`; migrated from `shutterSound` |
| D2 | Recording sounds (start/stop) | On / Off | new `videoSound: Boolean`; migrated from `shutterSound` |
| D3 | Follow phone's silent mode | On (default) | new `followRingerMode: Boolean`. When the ringer is SILENT or VIBRATE, play nothing; with VIBRATE, give a haptic tick instead |
| D4 | (no row) Don't record the start beep | — | Engine: play `START_VIDEO_RECORDING`, wait about 350 ms or for its completion, *then* start the audio source; or start the recording first and play the beep after the audio track starts muted for 400 ms. Unit-test the ordering logic as a pure `RecordingStartSequence`. |
| D5 | Forced region | row disabled, with the reason "Required by law in this region (Japan, Korea): Android always plays it"; the D1 icon hidden | existing |
| — | Haptic feedback | On / Off | existing `haptics`, moved |
| — | **New haptic moments** | preset change (`CLOCK_TICK`), mode change, level reached (`CONFIRM`), timer last second, slider snapping to default (already there) | no store |

- **Migration.** `AssistantSettings` is JSON (`assistant_json`, read in SettingsEffectTest via `PresetCodec`). Add the fields with `@SerialName` defaults of `null`. In the repository's `map {}`, if `photoSound == null`, use `shutterSound` (and the same for `videoSound`), then write back. Keep `shutterSound` for one version for downgrades. Unit-test: old JSON gives both new fields equal to the old value.
- **Effort:** D1 S (2 h), D2 S (2 h), D3 S (2 h), D4 M (5 h including the test), D5 S (0.5 h), haptics S (2 h).
- **Emulator tests:**
  - the toggle changes both stored fields;
  - `cmd audio set-ringer-mode SILENT` (adb) results in no `MediaActionSound.play` call. Check this through an engine event log line "Shutter sound skipped: silent mode".
  - D4: record 3 s with the sound on, then decode the audio track and check that the first 300 ms are below −50 dBFS. The emulator mic is silent, so the beep, if leaked, is the only energy. That makes this a strong emulator test.
- **Phone:** actually hearing it; Samsung's own system shutter sound settings; behaviour in vibrate mode.

---

## 6. Motion system (F19)

### 6.1 Current motion specs (all of them)

| Where | Spec |
|---|---|
| Shutter inner colour, size and corner (`CameraControls.kt:93-102`) | default spring (`animate*AsState` with no spec) |
| Lens pill size (`CameraControls.kt:223`) | default spring |
| Mode carousel colour (`ModeCarousel.kt:86`) | default |
| Auto chip expand (`AutoChip.kt:47`) | `AnimatedVisibility` default (expand + fade) |
| Panorama guide dot (`CaptureExtrasOverlay.kt:99-101`) | `tween(90)` |
| Tracking box alpha (`SceneChip.kt:128`) | `tween(150)` |
| Focus ring (`ViewfinderOverlays.kt:100-101`) | `tween(220)` scale, then a `tween(600, delay 1400)` fade |
| Flash overlay (`ViewfinderOverlays.kt:162`) | `tween(260)` |
| Settings, editor, sheets, dialogs | **none**: screens swap instantly; `showBackup` toggles with no transition |

Five different ad-hoc durations, no shared easing, no reduce-motion handling (grepping for `ANIMATOR_DURATION_SCALE` and reduce-motion finds nothing).

### 6.2 Proposal: `ui/theme/Motion.kt`

```kotlin
object Motion {
    // durations (ms): Material 3 short/medium/long, trimmed for a camera
    const val Instant = 90      // trackers, guides (keep existing 90)
    const val Short = 150       // chips, toggles, colour changes
    const val Medium = 250      // panels, sheets, focus ring scale
    const val Long = 400        // screen transitions, onboarding
    val Standard = CubicBezierEasing(0.2f, 0f, 0f, 1f)        // M3 emphasized-decelerate-ish
    val Exit = CubicBezierEasing(0.3f, 0f, 1f, 1f)
    val Bouncy = spring<Float>(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow) // shutter, thumbnail fly-in
    fun <T> tween(ms: Int) = androidx.compose.animation.core.tween<T>(scaled(ms), easing = Standard)
}
```

- `scaled(ms)` reads `Settings.Global.ANIMATOR_DURATION_SCALE` once at start (0 means remove-animations mode) and returns 0 for decorative motion, keeping only state-carrying fades at about 100 ms.
- Expose it through a `LocalMotion` composition local so tests can force it to 0.
- Apply it to the existing 8 call sites, plus the new transitions in the other sections: settings sections slide horizontally (`Long`); sheets slide up with a spring (`Bouncy`); a row found by search flashes 2× over `Medium`.

**Effort:** S–M, 5 h. **Emulator test:** `settings put global animator_duration_scale 0` gives no crash, and the UI is reachable without waiting. The screenshot tests can set the scale to 0 for determinism, which also speeds up and steadies the tour. **Phone:** feel.

---

## 7. Accessibility audit (F18): concrete violations

| # | Violation | file:line | Fix | Effort |
|---|---|---|---|---|
| 1 | Invisible title (0.1); not a heading | `PermissionScreen.kt:38` | colour + `heading()` | S |
| 2 | **Touch targets under 48 dp:** preset chips are 12 sp text + 6 dp vertical padding, about 30 dp tall | `CameraScreen.kt:1232-1247` (presets), `:1250-1259` (All/Fewer), look chips around `:1442`, suggestion chip `:1266-1277`, info and limit chips `:1461, 1489` | Keep the visual size; add `Modifier.minimumInteractiveComponentSize()` or `sizeIn(minHeight = 48.dp)` on the clickable with the visual padding inside | S, 2 h |
| 3 | **"★" is read aloud** ("black star Daily"), and the selected state isn't announced | `CameraScreen.kt:1231` | `semantics(mergeDescendants) { contentDescription = name; selected = isSelected; stateDescription = if (favourite) "Favourite" else null }`; keep ★ visual only | S |
| 4 | **The selected look chip is `enabled = !selected`**, so TalkBack says "disabled" for the active look | around `CameraScreen.kt:1442` | Keep it clickable as a no-op, with `selected = true` | S |
| 5 | **Settings group titles aren't headings,** so there's no heading navigation | `SettingsComponents.kt:53-58` | `Modifier.semantics { heading() }` | S |
| 6 | **Disabled rows have no reason** (0.3); contrast 3.0:1 (0.4) | `SettingsComponents.kt:73-112` | `disabledReason` + `stateDescription` | S |
| 7 | **Viewfinder gestures have no accessible alternative:** tap-to-focus, pinch zoom and swipe-to-switch are only in `pointerInput` | `CameraScreen.kt:438-…` | `semantics { customActions = listOf("Focus on centre", "Zoom in", "Zoom out", "Next mode", "Previous mode") }` on the viewfinder box, plus a description "Viewfinder, double-tap and hold for actions" | M, 4 h |
| 8 | **Live controls drop out of the accessibility tree:** the Stop button while recording and the edit thumbnail after rotation (seen on the emulator, where the tests needed fallbacks) | `CameraControls.kt:103-107, ~170` (the shutter description changes every recomposition with the hold hint), `CameraControls.kt:283` | Keep `contentDescription` stable (no counters inside it). Put the elapsed time in a *separate* polite `liveRegion` node, announced every 10 s at most. Use `Modifier.testTag` too, for the tests. | S–M, 3 h |
| 9 | **Colour-only cues:** the horizon level "turns yellow when level"; histogram clipping warnings; the accent-only "modified •" | `SettingsScreen.kt:464` (description); `ViewfinderOverlays`; `CameraScreen.kt:1231` | Add a shape change (the level line thickens and shows "0°") and a `stateDescription` "Level"; "Modified" in the semantics | S |
| 10 | **Fixed small text:** chips at 12 sp, settings summaries at 13 sp, notes at 12 sp; many single-line labels (`ProPanel.kt:109, 226`, `ViewfinderExtras.kt:194`, `EditorScreen.kt:1046, 1094`, `ColourPanels.kt:422`) | listed | Use the typography tokens (`labelMedium` etc.) so they scale; test at font scale 2.0 (Android 14+ non-linear scaling); let chips wrap to 2 lines in sheets, not on the camera | M, 4 h |
| 11 | **The first-run permission icon is decorative** (null is correct), but the screen has no heading and no focus order | `PermissionScreen.kt:36-48` | Covered by 1 | — |
| 12 | **Dialogs:** `ChoiceRow` options are announced well (Role.RadioButton), but option descriptions say "Not supported on this camera" with no reason | `SettingsComponents.kt:154` | Per-option reason, as in 0.3 | S |
| 13 | **No `testTag`s anywhere,** so the tests find things by text and description, which is brittle (a cause of several emulator script failures today) | all UI | Add `testTag` on the key controls (shutter, thumbnail, strip, settings rows) with `testTagsAsResourceId = true` at the root | S, 2 h |
| 14 | **Reduce motion isn't honoured** | — | §6 | S |

**Automated check:** Android's Accessibility Test Framework runs through Espresso's `AccessibilityChecks.enable()`, or through `UiAutomator` plus the ATF `AccessibilityCheckResult` on the camera, settings and editor screens. It catches #2, #3, #10 and contrast on the Android 17 emulator. Effort M, 4 h, for a new `AccessibilityAuditTest` with one method per screen. **Phone:** a real TalkBack walk-through (10 min).

---

## 8. Theme and light theme (F20)

- **Current state:**
  - dark only: `darkColorScheme` (`theme/Theme.kt:28-44`);
  - the window background is black (`themes.xml`);
  - **about 193 hard-coded `Color.White`, `Color.Black` and `Color(0x…)` uses across 27 UI files** (excluding Theme.kt);
  - `EditorColors` aliases `CamColors` (`EditorScreen.kt:187-200`);
  - no dynamic colour (Material You), which is right for a camera's brand.
- **Feasibility:**
  - The camera and the editor's photo area must stay dark: colour judgement and glare.
  - A light theme makes sense only for Settings, Backup, Camera Lab, the gallery grid and onboarding.
  - That needs semantic tokens first: `Surface`, `OnSurface`, `Card`, `Muted`, `Accent`, `OnAccent`, `Divider`. Then replace the hard-coded colours in the settings, lab and backup files (about 30 uses), not the camera.
- **Proposal:**
  - Step 1 (do it regardless): token-ise the colours, so later visual work is cheap.
  - Step 2 (optional): a "Theme: Dark / Follow phone" setting that applies only to the non-camera screens.
  - The accent `#FFC94A` on white fails contrast (about 1.6:1), so light mode needs a darker accent `#B07A00` for text, keeping yellow for fills.
- **Effort:** tokens M (8 h); light theme for non-camera screens M (8 h). **Emulator test:** screenshot both themes; an ATF contrast check. **Phone:** looks.

---

## 9. Other findings

1. **The top of Settings is about backup, not settings:** export, import and extract are the first things a user sees. They move to Backup & storage (§1).
2. **"Extract everything" is a developer export** shown to everyone, with a long technical description. Move it to Help & diagnostics.
3. **About does nothing when tapped** (`SettingsScreen.kt:622`, empty lambda). Add licences (open-source notices are required for the ML Kit, LiteRT and CameraX dependencies), privacy, "What's new" and the version. Effort S, 3 h.
4. **No in-app "What's new"** after an update. Use the onboarding mechanism (§2) with `onboardingSeenVersion`.
5. **Settings text tone is technical in places:** "MediaActionSound", "CameraX" and similar don't appear, but "HDR gain map", "edge mode" and "ISO and face rules of Adaptive" do. Offer a one-line plain summary, with the technical detail in the option dialog only.
6. **Camera settings title:** the screen is titled "Camera settings" (`:162, :167`) but holds editor, backup and diagnostics. Rename it "Settings".
7. **Location tags** asks for permission correctly. When permission is denied it only shows a message (`SettingsScreen.kt:109`). Offer an "Open app settings" action when permanently denied.

---

## 10. Priority and dependencies

| Order | Items | Why first | Depends on | Effort |
|---|---|---|---|---|
| 1 | 0.1 invisible title, 0.2 rename, 0.4 contrast, 0.7 duplicate row, a11y #3, #4, #5 | Bugs and cheap wins | — | S, about 4 h total |
| 2 | 0.3 disabled reasons, 0.5 Flash row, 0.6 quick-shutter conflict | Fixes things that look broken (emulator ST03/08/12/20/28) | — | S, about 7 h |
| 3 | D1–D5 sounds and haptics | User request; small; D4 is a quality fix | migration unit test | M, about 13 h |
| 4 | Motion tokens (§6) + reduce motion | Every later animation uses them | — | S–M, 5 h |
| 5 | Settings home + sections + search + collapsed presets (§1, B4, B5) | The big clean-up | 2, 3 (rows to place), 4 (transitions) | L, 16–20 h |
| 6 | Undo snackbars (F17) | Safer deletes; fits the new Presets section | 5 | M, 6 h |
| 7 | A11y #2, #7, #8, #10, #13 + `AccessibilityAuditTest` | Before broad visual work, so it doesn't regress | 4 | M, about 15 h |
| 8 | App icon A/B/C previews, then the chosen icon, monochrome, splash and shortcuts (E1–E4) | Needs your choice; the splash also covers the camera start | your choice | M, about 14 h |
| 9 | First-run cards + empty states + What's new (F15, F16, §9.4) | Best after the gallery and import exist, so the cards show the real features | gallery, import (other sections) | M, about 11 h |
| 10 | Colour tokens, then an optional light theme for non-camera screens (F20) | Optional | 5 | M, 8–16 h |

**Total for this section: about 100–115 h.** Items 1–4 (about 30 h) can ship as one batch with emulator tests. Item 5 is the largest single piece.

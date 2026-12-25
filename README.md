# Lumora

(Called PresetCam until 1.23.16. The code keeps the com.presetcam package so updates install over earlier builds.)

A native pro camera for the Galaxy S25 Ultra (minSdk 29, target/compile SDK 36), built on CameraX
with Camera2 interop where CameraX has no API. Every control maps to a real camera parameter;
anything the phone does not expose to third-party apps is detected and labelled, never faked.

## Status: v0.14.0

The project's reference and goal is [docs/IMAGING_SPEC.md](docs/IMAGING_SPEC.md): what exists, what
is missing, the backlog and how each change is checked. The table below is the original v0.2
checklist, kept for history.

| Area | State |
| --- | --- |
| Build (Gradle 8.14.3 wrapper, AGP 8.11.2, Kotlin 2.2.21) | ✅ compiles, lint clean |
| Beauty mode: the phone's own face retouch with a live strength slider (also Portrait blur and Night strength); Soft glow, Vivid pop and True tone looks | ✅ |
| Slow motion: 1080p/720p at 120/240 fps via CameraX high-speed sessions, only when the camera lists the mode | ✅ |
| Deep probe: scans hidden camera ids 0-99 (tries a real open) and lists vendor keys, to find any larger sensor mode | ✅ |
| Unit tests (planner incl. per-lens limits, looks/grade, close-up detector, histogram, preset store, codecs, extract, feature matrix) | ✅ 163 passing |
| Camera Lab probe + JSON export + FEATURE_MATRIX.md generator | ✅ run on the S25 Ultra (`device-profiles/`) |
| Debug + release APK | ✅ built in CI (`presetcam-apks` artifact) |

### Extract everything

Settings → Backup & restore → **Extract everything** writes one `presetcam-extract-<date>.json`
(format version 2):

- **Settings:** every setting with its current value, its default, the allowed options, the
  Camera2 / CameraX control behind it and `perPreset` (whether a preset's options can override it).
  Every listed setting is live; nothing in the file is a placeholder.
- **Presets:**
  - each one as stored;
  - `resolvedChanges`: only the fields the planner changed on this phone (zoom snapped to the real
    lens, fallbacks, clamps);
  - `plan`: the locked lens id, Ultra HDR, GPU stage, HDR video, stabilisation and focal length;
  - the warnings text and the manual sensor values in reference daylight;
  - the GPU shader parameters, or the reason the GPU stage is blocked.
- **Looks:** the 17-point luminance tone curve (empty for "Original", which keeps the camera's
  own tone map) and the colour-grade numbers.
- **Rules:** the filter slider ranges and their shader uniforms, the shooting modes per camera,
  and the adaptive rules: handheld, subject, video shutter, skin protection and exposure-warning threshold.
- **Camera:**
  - back and front capabilities: aperture, focal length, zoom stops marked lens or crop;
  - per physical lens: id, base zoom, equivalent focal length, closest focus, ISO and exposure
    range, OIS and Ultra HDR;
  - the full Camera Lab hardware probe, with an "In app" column (shipped / planned / not used).

The same file can be imported to restore presets and settings. Settings → **Import** accepts several
files at once: config, single presets, preset bundles and extracts. Settings → **Reset built-in
presets** removes your edits of the built-ins (your own presets stay). The format is described in
[`docs/presetcam-config.schema.json`](docs/presetcam-config.schema.json).

### Camera Lab (Step 1)

The flask icon opens Camera Lab. It dumps every logical **and physical** camera: sensors, focal lengths,
apertures, pixel arrays (including maximum-resolution mode), JPEG/RAW sizes, ISO and exposure ranges,
zoom range, OIS/EIS/preview stabilization, max fps per video size, constrained high-speed configs,
10-bit profiles, output formats (JPEG_R, HEIC, HEIC_ULTRAHDR, P010), Android 16 CCT white balance,
tonemap modes, colour spaces, stream use cases, Camera2 extensions, concurrent camera sets, and CameraX's own
view (extensions per lens, SDR/HLG qualities, feature-group queries such as HLG10 + 60 fps + preview stabilization).
It shows the results as an on-screen table, writes `device_profile.json` and `FEATURE_MATRIX.md`, and
shares both. Settings → **Send device profile** opens it.

### What the app does

- **Photo:** JPEG (Ultra HDR where the lens supports it), RAW (DNG), RAW + JPEG, saved to `Pictures/PresetCam`.
  - Optional location tags (off by default; permission is asked only when you turn them on).
  - Mirrored selfies, the preset name in EXIF, and shutter sound control (forced on where the law requires it).
  - Volume keys as shutter or zoom, and hold-to-burst (up to 50).
  - Screen flash on the front camera, and a postview while the vendor modes process.
- **Video:** 480p–4K, 24/30/60 fps with a 60 → 30 fallback, 10-bit HLG, Standard / Super steady
  stabilisation (with a notice where the camera has none), mirrored front video, saved to `Movies/PresetCam`.
- **Vendor processing** through CameraX Extensions (Auto, HDR, Night, Portrait, Face retouch): offered only
  for the ones the phone reports, and photo-only. Strength is a preset option where the phone allows it.
- **Manual:** ISO, shutter, EV, AWB illuminant presets, AWB lock, manual focus, infinity or hyperfocal
  (computed from the lens's focal length, aperture and sensor), via Camera2 interop.
- **Focus enhancer** (Settings → Camera assistant, on by default):
  - It watches the lens's focus distance. When the subject stays closer than the lens can focus, it
    releases the lens lock, so the camera switches to the ultra-wide (5 cm), and shows "Close-up".
  - It switches back once you move away.
  - The **Focus enhancer** chip above the zoom pills shows its state and cycles it with a tap:
    Auto → Close-up on → Off. The **Close-up / macro** preset starts with focus peaking on.
- **Photo size:** the "12M" button in the top bar lists every JPEG size the camera driver offers
  apps at the current aspect (high-resolution sizes too, when a phone lists them). On the S25 Ultra
  the largest is 4080×3060 (12 MP) on every lens. The driver reports no larger mode for apps, even
  in its maximum-resolution sensor mode, so 50 and 200 MP are not offered, and the menu says why.
- **ExposurePlanner:** resolves every preset against the real per-lens capabilities and shows each
  adjustment in plain words:
  - ISO ≤ 400 on the main sensor;
  - the handheld shutter limit, 1/(2 × focal), relaxed two stops when OIS is on;
  - 1/125 for people;
  - zoom stops 0.6 / 1 / 3 / 5 with 2x and 10x marked as crops;
  - "too dark / too bright by N stops", and an ND filter suggestion for video.
- **Presets:** 51 built-ins and 20 looks (see [PRESETS.md](PRESETS.md)). Edit, save, save as new, save as a file, revert,
  delete. Up to 5 favourites sit first in the strip; the rest is one tap away.
  Per-preset options: timer, capture priority, flash, stabilisation, HDR video, level, safe zones,
  peaking, vendor strength, lens choice.
- **Viewfinder:** grid (thirds / square / golden), level, live histogram with clipping, social safe zones,
  focus peaking, a status line with the lens really in use, a hold-to-compare "Before" chip, a floating
  shutter, and scene suggestions (Night in the dark, Macro when too close).
- **Phone health:** thermal warnings from the system and a storage meter ("about N shots left").

Rebind rules: a CameraX rebind happens only when mode / extension / format / quality / fps / lens /
Ultra HDR / stabilisation / mirroring changes. Camera2 overrides are cleared on every new session.
Zoom, ISO, shutter, WB, focus, EV and looks are applied live.

## Layout

```
app/src/main/java/com/presetcam/
  domain/       pure Kotlin: presets, planner, looks (LUT recipes), multi-frame merge (stack/),
                RAW (raw/), develop maths (develop/), masks, retouch, inpaint, upscale, AI manifests
  data/         PresetCodec (versioned JSON), repositories (DataStore), extract, backup
  camera/       CameraEngine (CameraX + Camera2 interop), probes and benches
  processing/   GPU develop engine, filters, multi-frame processor, Ultra HDR, editor
  ai/           LiteRT sessions, model store, tiled runners
  ui/           MainActivity gate, CameraViewModel, CameraScreen, PresetEditorSheet
  ui/components shutter, zoom pills, mode selector, gallery thumbnail, 3A overlay
```

## Build

```bash
cd PresetCam
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### Release signing

CI signs the release APK when these repository secrets exist. Without them the APK is left
unsigned, never debug-signed.

| Secret | Value |
| --- | --- |
| `PRESETCAM_KEYSTORE_BASE64` | `base64 -w0 release.jks` |
| `PRESETCAM_KEYSTORE_PASSWORD` | keystore password |
| `PRESETCAM_KEY_ALIAS` | key alias |
| `PRESETCAM_KEY_PASSWORD` | key password |

Create a keystore once with
`keytool -genkeypair -v -keystore release.jks -keyalg RSA -keysize 4096 -validity 10000 -alias presetcam`.
For a local release build, put the same values in a git-ignored `PresetCam/keystore.properties`
(`storeFile`, `storePassword`, `keyAlias`, `keyPassword`).

## Honest limits (verified per device by the Step 1 probe)

A third-party app cannot use Samsung's internal ISP pipeline, Space Zoom AI or 960 fps super slow-mo.
Where Samsung's processing is better, PresetCam uses the CameraX extensions Samsung exposes. Where an
app can do better (RAW, manual control, presets, pro video tools, multi-frame merge), PresetCam builds it.

Limits found while building v0.2, each shown in the app rather than worked around with a fake:

- **OIS** can be read per lens (`LENS_OPTICAL_STABILIZATION_MODE` in the capture result), not
  switched per lens by an app. The planner uses the reading for its handheld rule.
- **Ultra HDR** is in the stream map of the ultra-wide (and the logical camera) only. A preset locked
  to the main, 3x or 5x lens saves a standard JPEG and says so. "Follow setting" presets give up
  the lock instead, to keep the gain map.
- **The GPU colour stage and Ultra HDR / RAW** cannot share a CameraX session. A look that needs the
  colour stage turns Ultra HDR off for that preset, and the info sheet says why.
- **Vendor modes (Night, Portrait, HDR):**
  - Strength applies only where the phone reports it.
  - The look's tone curve applies only where the vendor lists `TONEMAP_CURVE` among its request keys.
- **External microphones** can't be chosen in CameraX Recorder: the system picks the input.
- **Highlight-weighted metering** and **HEIC from the camera** are not exposed to apps on this phone.
- **Close-up with the lens unlocked:** the camera decides which lens it uses. The status line shows
  the lens really in use, never an assumed one.

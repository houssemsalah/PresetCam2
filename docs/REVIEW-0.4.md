# PresetCam 0.4 — deep review and super-app plan

Reviewed: PresetCam 0.4.0 (code 5) on samsung SM-S938B, Android 17, from the app extract of
2026-12-18 17:51 (48 presets, 7 modes, 20 looks, 7 filter controls, 50-row feature matrix,
56 vendor request keys) and the code at that commit.

Ground rule, unchanged: every feature is real. Anything the phone does not expose is detected
and labelled, never faked. "Perfect" below means *the best this phone lets a third-party app do*,
and the review says where that line is.

---

## 1. Verdict

| Area | Today | Ceiling on this phone | Gap |
|---|---|---|---|
| Manual control | Strong (per-lens limits, planner, hyperfocal) | Very high | Kelvin WB, Pro Video tools |
| Everyday photo quality | Single frame + Samsung ISP | High (own multi-frame merge) | **Largest gap** |
| Night | Samsung Night extension only | High (own stacking + extension) | Own stacking |
| HDR | Ultra HDR, single frame | High (bracket merge, sensor HDR keys) | Merge |
| Portrait / Beauty | Samsung extensions, basic | High (own face-aware engine) | **Beauty is not professional** |
| Auto intelligence | 2 suggestions (Night, Macro) | High (on-device ML + 3A + motion) | **Large gap** |
| Video | 4K30, HLG, slow-mo 240, EIS | 4K30 / 1080p60 / 240 slow-mo | Pro Video screen, Log, LUT |
| Colour science | 20 looks + GPU filter | Kelvin, P3, LUT, HEIF | Most still to build |
| Resolution | 12 MP | 12 MP unless a vendor key unlocks more | Vendor Lab test |
| Transparency / workflow | Best in class | — | Polish |

---

## 2. Beauty: why it was not good, and the professional replacement

### What was wrong
Beauty mode used Samsung's `FACE_RETOUCH` camera extension, the only retouch the phone gives
apps. What third-party apps get is a single global smoothing pass:
- it blurs skin texture uniformly, so pores vanish and the face looks plastic;
- there is one slider, no control over areas (under-eye, blemishes, tone);
- it cannot be combined with our looks, lens lock, RAW or Ultra HDR;
- the original photo is not kept.

That cannot become professional by tuning. It has to be replaced by our own engine.

### Retouch Studio (own engine, on-device)
| Stage | How | Result |
|---|---|---|
| Face geometry | ML Kit Face Mesh (468 points per face, bundled model, no network) | Exact regions: skin, eyes, brows, lips, teeth, nostrils, under-eye |
| Skin mask | Mesh polygons + selfie segmentation + skin-colour check, feathered | Retouch never touches hair, eyes, lips, background |
| Smoothing with texture | Frequency separation: smooth the low-frequency layer (edge-aware guided filter), keep a chosen share of the high-frequency layer | Even skin **with pores kept** — the professional look |
| Blemish heal | Small dark/red outliers inside the skin mask replaced from surrounding skin | Spots removed, not blurred |
| Even tone | Reduce redness and blotches in the chroma channels only | Even complexion without changing skin colour |
| Under-eye | Lift luminance in the under-eye crescent, slightly | Less tired look |
| Eyes | Local contrast and sharpening on iris/lashes only | Clear eyes |
| Teeth | Desaturate yellow inside the teeth mask when smiling | Natural white, not bleached |
| Shape (opt-in, labelled) | Mesh-guided warp (slim face, enlarge eyes), off by default | Available but never silent |

- **Controls:** Smooth, Texture kept, Even tone, Blemish, Under-eye, Eyes, Teeth, Shape. Styles: Natural / Soft / Glam.
- **Live preview:** GPU shader at preview resolution, using the face mesh from preview frames.
- **Full quality:** applied at full resolution on the captured image, on every lens, front and back, together with looks, Ultra HDR and RAW+JPEG.
- **The original is always kept** (also answers review item R3), with before/after in the viewer.
- **Several faces:** each face is handled separately; a per-face on/off is planned.

---

## 3. Unlocking the hardware: the 56 Qualcomm keys

The deep probe found 56 vendor session parameters on camera 0. They are real keys of the
Snapdragon camera driver. Whether Samsung's driver **honours** them for an app other than its
own camera is unknown, and only a controlled test can tell.

### Candidates worth testing
| Key | What it could give |
|---|---|
| `enableMFNR` | The driver's own multi-frame noise reduction: cleaner photos, as in the stock app |
| `enableQLL` | Quad low-light mode |
| `EnableMFHDR`, `EnableSHDR`, `inSensorSHDRMode`, `EnableHDRDCGMode`, `EnableQHDR`, `EnableXHDR`, `numHDRexposure`, `SnapshotHDRMode`, `HDRMode` | Sensor-level HDR (staggered or dual-gain) for photos |
| `HDRVideoMode` | Sensor HDR in video |
| `EnableInsensorZoom`, `EnableSnapshotOnlyInsensorZoom`, `ExtendedMaxZoom` | In-sensor (remosaic) crop: real-detail 2x/4x from the 200 MP sensor |
| `EnableXCFAOptimization` | Quad-Bayer remosaic path, possibly larger output |
| `EnableIdealRAW` | Cleaner RAW |
| `EnableVSR` | Video super-resolution |
| `AICameraMode`, `EnableSalinet`, `BlurMode`, `DepthMode`, `EnableCinematicMode`, `EISMode` | Driver AI scene mode, saliency, depth/blur, stabilisation |

### Never touched
`Induce*` (fault injection: deliberately crash the pipeline), `enableSecureMode`,
`overrideResourceCostValidation`, `enableStatsVisualizer`, `numPCRsBeforeStreamOn`,
`ExtraPreviewMaxBuffers`, `HALOutputBufferCombined`, `Mcx*CallbackInfo`, `RawCbSourceType`,
`contour_version`, `dynamicFPSConfig`, `MultiCameraMode`. These are debug, fault or
resource-control keys and can crash or lock up the camera service.

### Vendor Lab (Camera Lab test)
For each candidate key, in its own session:
1. Find the key's type by trying int32 then byte (a wrong type is refused when the value is set, which is harmless).
2. Bind a session with the key as a session parameter; record whether it configures.
3. Take a YUV frame and a JPEG; measure noise (standard deviation in flat areas), clipped highlights/shadows, sharpness, output size and crop, and which result keys echo back.
4. Compare with the same scene with the key off; revert on any error.

Only keys that make a measurable, repeatable difference become features, and the report says so
with numbers. If in-sensor zoom works, a real-detail 2x/4x appears in the zoom bar.

---

## 4. Auto intelligence ("auto everything", like Samsung and iPhone)

### Signals (all on-device)
| Signal | Source |
|---|---|
| Light level | ISO × exposure time from capture results (scene lux) |
| Contrast / backlight | Live histogram: clipped highlights and crushed shadows |
| Faces | Camera face detection, ML Kit face detection |
| Scene type | ML Kit image labelling (food, sky, plant, pet, document, text, snow, beach, sunset, night, fireworks, building, …) |
| Handheld vs tripod | Gyroscope and accelerometer |
| Subject motion | Frame-to-frame difference |
| Distance | Focus distance (close-up / macro) |
| Flicker | Anti-banding 50/60 Hz |

### Decisions
| Situation | Auto action |
|---|---|
| Dark, handheld | Night stack: frame count and exposure chosen from light level and shake |
| Dark, on tripod | Long stack (up to ~10–30 s total) |
| High contrast / backlit | HDR bracket merge; face exposure prioritised |
| Close subject | Macro lens (focus enhancer, already built) |
| Person 0.5–3 m | Portrait suggestion; shutter floor for people |
| Fast motion | Shutter floor 1/500 s, burst |
| Food / snow / sunset / sky | Matching WB bias and look (e.g. Fresh food, neutral snow) |
| Document / text | Document mode: perspective, contrast, sharp |
| Group photo | Best frame from the buffer: eyes open, sharpest |

- **Smart Auto** becomes the default photo mode: the full chain runs automatically on every shot.
- **Transparency stays:** a chip says what Auto chose ("Auto: Night · 12 frames · 1.2 s"), and one tap overrides it or locks it into a preset.

---

## 5. Computational photography core (the biggest quality jump)

The phone gives apps fast YUV and RAW bursts with full manual control (MANUAL_SENSOR +
BURST_CAPTURE). That is enough to build our own multi-frame pipeline at 12 MP.

| Stage | Method |
|---|---|
| Zero-shutter-lag buffer | Ring buffer of the last 8–15 full-size frames, so the shot is the moment you pressed |
| Alignment | Coarse-to-fine tile alignment (image pyramid), robust to hand shake |
| Merge | Robust temporal merge that rejects moving objects (no ghosts) |
| HDR | Underexposed burst + exposure fusion / local tone mapping |
| Detail | Edge-aware denoise + adaptive sharpening tuned by ISO |
| Output | JPEG / Ultra HDR (our own gain map from the merged highlights) / HEIF / merged 16-bit DNG |

**Uses:**
- **Smart Photo:** 3–8 frames on every shot, cleaner and with more dynamic range.
- **Night:** up to ~30 frames handheld, longer on a tripod.
- **HDR merge:** for high-contrast scenes.
- **Super-resolution 24 / 48 MP:** handheld micro-shift merge; real recovered detail, labelled honestly.
- **Long exposure:** light trails (lighten), silky water (average), stars (aligned stack).
- **Merged RAW:** multi-frame DNG, like Expert RAW at 12 MP.

Implementation: GPU compute shaders for merge and tone mapping, native code for alignment.
This is the largest item and is delivered in steps, each measurable (noise, dynamic range).

---

## 6. Every existing feature: current state and "perfect" target

### Photo modes
| Feature | Today | Problems | Target |
|---|---|---|---|
| Photo | Single frame, ISP processing | Noisier than stock in dim light; less dynamic range | Smart Photo multi-frame (§5) as the default |
| Night | Samsung Night extension | No control; looks off; sensor values hidden | Own stack + extension as an option; look applied after merge |
| Portrait | Samsung Bokeh extension | Blur edges vendor-only; looks off | Keep extension; add own depth (segmentation) blur with adjustable aperture and light effects |
| Beauty | Samsung Face Retouch | **Not professional** (§2) | Retouch Studio (§2) |
| Pro | Manual ISO/shutter/focus/WB presets | No Kelvin, no exposure bracketing, no focus bracketing | Kelvin + tint, AEB 3/5/7, focus stacking, live clipping warnings |
| Burst | Hold shutter, up to 50 | Sequential takePicture, not true high-speed | ZSL-buffer burst at sensor speed, best-shot pick |
| Macro / Focus enhancer | Auto lens switch | — | Keep; add focus stacking for macro |
| Timer | 0/3/10 s | — | Add gesture/palm and interval (time-lapse photo) |

### Lenses and zoom
| Feature | Today | Problems | Target |
|---|---|---|---|
| Lens map 0.6/1/3/5x | Real lenses, lockable | — | Keep |
| 2x / 10x | Crops, labelled | Crop = less detail | In-sensor zoom if a vendor key works (§3); else super-res crop |
| Zoom bar | Pills | No smooth zoom wheel | Pinch + wheel with lens boundaries marked |
| Auto lens switching | Setting | Logical camera may pick a crop in low light | Auto decides by light and distance, shown in status line |

### Exposure, focus, colour
| Feature | Today | Problems | Target |
|---|---|---|---|
| Planner (warnings, ND advice, handheld rules) | Strong | Some warnings verbose | Shorter chips, tap for detail |
| White balance | Auto, 7 presets, lock | No Kelvin/tint | Kelvin 2000–10000 K + tint from sensor calibration |
| Manual focus / hyperfocal / zone | Strong | No focus peaking colour choice | Peaking colours, focus pull A→B for video |
| Looks (20) | ISP tone curve + GPU grade | No strength per look; no custom curve | Look strength, curve editor, LUT import, per-scene auto look |
| GPU filter (7 controls) | Saturation, warmth, tint, vibrance, mono, grain, intensity | Grain not ISO-aware | Film grain matched to ISO and size; clarity, texture, dehaze |
| Skin protection | Hue band | Colour-based only | Face-mask based (from Retouch Studio) |
| Ultra HDR | Where lens supports | Not on main 1x lens; off with GPU look | Own gain map from merge on all lenses, with looks |

### Formats
| Feature | Today | Target |
|---|---|---|
| JPEG / Ultra HDR | ✅ | Keep |
| RAW / RAW+JPEG | Single frame | Merged DNG + per-lens RAW |
| HEIF | ❌ | HEIF (HEVC encoder), 8-bit; 10-bit not exposed by the phone |
| Display P3 | ❌ | P3 capture where the phone allows (it does) |
| Photo size | Picker up to 12 MP | + 24/48 MP super-res (labelled) |
| Aspect | 4:3, 16:9, 1:1, 3:2 | + 9:16 full screen |

### Video
| Feature | Today | Target |
|---|---|---|
| 4K30 / 1080p60 | ✅ | Bitrate choice, 24/25/30 fps |
| Slow motion 120/240 | ✅ (1080p) | Speed ramps in-app, 720p 240 |
| HLG 10-bit | ✅ | + sensor HDR video key if it works |
| Stabilisation | Standard / Super steady | + horizon lock (crop) |
| Shutter angle / ND | ✅ | Lock 180° automatically |
| Pro Video screen | ❌ | Zebras, false colour, waveform, audio meters, mic select, timecode, focus pull |
| Log | "Flat" look | Log-style curve on HLG + LUT preview + LUT burn-in option |
| Front + back recording | ❌ | Concurrent cameras (supported: [0,1], [0,3]) |
| Live looks in video | ✅ GPU | + LUT |

### Interface and workflow
| Feature | Today | Target |
|---|---|---|
| Quick bar, mode bar, preset strip | Works; crowded | One UI-style tidy: fewer icons, swipe modes, long-press for details |
| Presets (48) | Strong | Preset thumbnails with sample photo, favourites, folders, share as file/QR |
| Before view | Hold to compare | + split-screen compare |
| Gallery | Opens system gallery | In-app viewer: before/after, retouch, look change after shot (stored original) |
| Settings | Complete | Search, explanations, reset per section |
| Export/import, extract, diagnostics | Best in class | + R2 imports: XMP, .cube, DNG profile, batch |
| Translations | English only | Arabic (RTL) and French |
| Accessibility | Partial | Full TalkBack labels, large text, colour-blind-safe overlays |
| Speed | First frame 350–650 ms after bind | Faster cold start, shot-to-shot under 300 ms with ZSL |

---

## 7. Known bugs and fixes in this review

| Issue | Status |
|---|---|
| Feature matrix called 4K60 / 8K / CameraX HDR / AUTO "shipped" although this phone does not expose them | **Fixed now:** new status "waits for phone" |
| Feature matrix still listed slow motion as planned | **Fixed now:** shipped |
| Looks icon lit in Night/Portrait | Fixed in 0.3.1 |
| Stale lens/ISO readout in extension modes | Fixed in 0.3.1 |
| Shutter sound on by default | Fixed in 0.4.0 |
| Beauty mode not professional | Replaced by Retouch Studio (§2) |

---

## 8. Hard limits (only a working vendor key could change these)

- 50 / 200 MP photos (hidden camera id 4 refuses this app).
- 4K60 / 4K120 / 8K video.
- Samsung Log, Expert RAW, 100x AI zoom, 960 fps super slow-mo.
- 10-bit HEIF / Ultra HDR HEIF.

---

## 9. Roadmap (in order)

| Phase | Content | Why this order |
|---|---|---|
| 1 | Vendor Lab (§3) + Retouch Studio (§2) | Beauty was the main complaint; the vendor test decides what hardware paths exist before building on them |
| 2 | Computational core: ZSL buffer, Smart Photo, Night stack, HDR merge (§5) | Biggest everyday quality jump |
| 3 | Smart Auto: scene engine and auto decisions (§4) | Needs phase 2 to have real actions to choose |
| 4 | Colour science: Kelvin, P3, HEIF, LUT, look strength, own Ultra HDR gain map | |
| 5 | Pro Video screen, Log, dual recording | |
| 6 | Long exposure modes, super-res 24/48 MP, merged RAW | Builds on phase 2 |
| 7 | In-app viewer, UI tidy, translations, R2 imports, accessibility | |

Each phase ships as a tested APK with CI green, and every new capability is measured on the
phone before it is called done.
